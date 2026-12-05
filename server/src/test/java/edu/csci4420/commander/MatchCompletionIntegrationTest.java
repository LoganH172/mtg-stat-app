package edu.csci4420.commander;

import edu.csci4420.commander.proto.AuthServiceGrpc;
import edu.csci4420.commander.proto.Card;
import edu.csci4420.commander.proto.CardFinish;
import edu.csci4420.commander.proto.CardServiceGrpc;
import edu.csci4420.commander.proto.CreateMatchRequest;
import edu.csci4420.commander.proto.GetCardRequest;
import edu.csci4420.commander.proto.GetMatchRequest;
import edu.csci4420.commander.proto.GetProfileStatsRequest;
import edu.csci4420.commander.proto.JoinMatchRequest;
import edu.csci4420.commander.proto.ListLeaderboardRequest;
import edu.csci4420.commander.proto.ListMatchHistoryRequest;
import edu.csci4420.commander.proto.LoginRequest;
import edu.csci4420.commander.proto.LosingCard;
import edu.csci4420.commander.proto.Match;
import edu.csci4420.commander.proto.MatchServiceGrpc;
import edu.csci4420.commander.proto.RegisterRequest;
import edu.csci4420.commander.proto.SearchCardsRequest;
import edu.csci4420.commander.proto.SelectCommanderRequest;
import edu.csci4420.commander.proto.StatsServiceGrpc;
import edu.csci4420.commander.proto.SubmitMatchResultRequest;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Metadata;
import io.grpc.ServerBuilder;
import io.grpc.ServerInterceptors;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.MetadataUtils;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class MatchCompletionIntegrationTest {
    private static final String PASSWORD = "test-password-only";

    @Test
    public void concurrentSubmissionsKeepOneResultAndSharedStats() throws Exception {
        String jdbcUrl = System.getenv("COMMANDER_TEST_DB_URL");
        assumeTrue("Set COMMANDER_TEST_DB_URL to a disposable initialized MySQL database", jdbcUrl != null);
        var database = new Database(jdbcUrl, System.getenv("COMMANDER_TEST_DB_USER"),
                System.getenv("COMMANDER_TEST_DB_PASSWORD"));
        var scryfall = new ScryfallClient();
        var auth = new SessionAuthInterceptor(database);
        var server = ServerBuilder.forPort(0)
                .addService(new AuthService(database))
                .addService(ServerInterceptors.intercept(new MatchRoomService(database,
                        new MatchCardCatalog(database, scryfall)), auth))
                .addService(ServerInterceptors.intercept(new ProfileStatsService(database), auth))
                .addService(ServerInterceptors.intercept(new ScryfallCardService(scryfall), auth))
                .build().start();
        ManagedChannel channel = ManagedChannelBuilder.forAddress("127.0.0.1", server.getPort())
                .usePlaintext().build();
        var workers = Executors.newFixedThreadPool(2);
        try {
            var host = register(channel);
            var guest = register(channel);
            assertEquals(Status.Code.UNAUTHENTICATED, assertThrows(StatusRuntimeException.class,
                    () -> MatchServiceGrpc.newBlockingStub(channel)
                            .createMatch(CreateMatchRequest.getDefaultInstance())).getStatus().getCode());

            var hostCard = findCard(host.cards(), "Atraxa");
            var guestCard = findCard(guest.cards(), "Alela");
            var create = CreateMatchRequest.newBuilder().setRequestId(UUID.randomUUID().toString()).build();
            var room = host.matches().createMatch(create);
            assertEquals(room.getMatchId(), host.matches().createMatch(create).getMatchId());
            var join = JoinMatchRequest.newBuilder().setRoomCode(room.getRoomCode()).build();
            assertEquals(2, guest.matches().joinMatch(join).getParticipantsCount());
            assertEquals(2, guest.matches().joinMatch(join).getParticipantsCount());
            chooseCommander(host, room, hostCard);
            chooseCommander(guest, room, guestCard);

            var submission = SubmitMatchResultRequest.newBuilder()
                    .setMatchId(room.getMatchId()).setWinnerPlayerId(host.id())
                    .setMostValuableCardScryfallId(hostCard)
                    .addLosingCards(LosingCard.newBuilder().setPlayerId(guest.id()).setScryfallId(guestCard))
                    .build();
            assertEquals(Status.Code.PERMISSION_DENIED, assertThrows(StatusRuntimeException.class,
                    () -> guest.matches().submitMatchResult(submission)).getStatus().getCode());

            Callable<Match> submit = () -> host.matches().submitMatchResult(submission);
            var first = workers.submit(submit);
            var retry = workers.submit(submit);
            var result = first.get(15, TimeUnit.SECONDS);
            assertEquals(result, retry.get(15, TimeUnit.SECONDS));
            assertEquals(hostCard, result.getResult().getMostValuableCardScryfallId());
            assertEquals(guestCard, result.getResult().getLosingCards(0).getScryfallId());
            assertEquals(result, guest.matches().getMatch(GetMatchRequest.newBuilder()
                    .setMatchId(room.getMatchId()).build()));
            for (var player : new Player[] {host, guest}) {
                var history = player.matches().listMatchHistory(ListMatchHistoryRequest.getDefaultInstance());
                assertEquals(1, history.getMatchesCount());
                assertEquals(result, history.getMatches(0));
                var stats = player.stats().getProfileStats(GetProfileStatsRequest.getDefaultInstance());
                assertEquals(1, stats.getOverall().getGamesPlayed());
                assertEquals(1, stats.getRecordsByColorIdentityCount());
                assertTrue(stats.hasMostPlayedColorIdentity());
            }
            assertEquals(1, host.stats().getProfileStats(GetProfileStatsRequest.getDefaultInstance()).getOverall().getWins());
            assertEquals(1, guest.stats().getProfileStats(GetProfileStatsRequest.getDefaultInstance()).getOverall().getLosses());
            var page = host.stats().listLeaderboard(ListLeaderboardRequest.newBuilder().setPageSize(1).build());
            assertEquals(1, page.getEntriesCount());
            assertFalse(page.getNextPageToken().isBlank());
            var second = guest.stats().listLeaderboard(ListLeaderboardRequest.newBuilder()
                    .setPageSize(1).setPageToken(page.getNextPageToken()).build());
            assertEquals(2, second.getEntries(0).getRank());
            assertNotEquals(page.getEntries(0).getPlayer().getPlayerId(), second.getEntries(0).getPlayer().getPlayerId());
        } finally {
            workers.shutdownNow();
            channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
            server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    private static Player register(ManagedChannel channel) {
        String username = "test-" + UUID.randomUUID().toString().substring(0, 12);
        var accounts = AuthServiceGrpc.newBlockingStub(channel).withDeadlineAfter(10, TimeUnit.SECONDS);
        var initial = accounts.register(RegisterRequest.newBuilder().setUsername(username).setPassword(PASSWORD).build());
        var login = accounts.login(LoginRequest.newBuilder().setUsername(username).setPassword(PASSWORD).build());
        assertEquals(initial.getPlayer(), login.getPlayer());
        var headers = new Metadata();
        headers.put(Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER), "Bearer " + login.getSessionToken());
        var interceptor = MetadataUtils.newAttachHeadersInterceptor(headers);
        return new Player(login.getPlayer().getPlayerId(),
                MatchServiceGrpc.newBlockingStub(channel).withInterceptors(interceptor).withDeadlineAfter(12, TimeUnit.SECONDS),
                StatsServiceGrpc.newBlockingStub(channel).withInterceptors(interceptor).withDeadlineAfter(10, TimeUnit.SECONDS),
                CardServiceGrpc.newBlockingStub(channel).withInterceptors(interceptor).withDeadlineAfter(10, TimeUnit.SECONDS));
    }

    private static String findCard(CardServiceGrpc.CardServiceBlockingStub cards, String query) {
        var search = cards.searchCards(SearchCardsRequest.newBuilder()
                .setQuery(query).setCommandersOnly(true).setLimit(1).build());
        assertTrue(search.hasNext());
        Card card = search.next();
        assertFalse(search.hasNext());
        var details = cards.getCard(GetCardRequest.newBuilder().setScryfallId(card.getScryfallId())
                .setFinish(CardFinish.CARD_FINISH_NONFOIL).build());
        assertEquals(card.getName(), details.getCard().getName());
        assertFalse(details.getCard().getImageUrlsList().isEmpty());
        if (details.hasPrice()) {
            assertFalse(details.getPrice().getCurrencyCode().isBlank());
            assertTrue(details.getPrice().getRetrievedAtUnixSeconds() > 0);
        }
        return card.getScryfallId();
    }

    private static void chooseCommander(Player player, Match room, String cardId) {
        player.matches().selectCommander(SelectCommanderRequest.newBuilder()
                .setMatchId(room.getMatchId()).setCommanderScryfallId(cardId).build());
    }

    private record Player(String id, MatchServiceGrpc.MatchServiceBlockingStub matches,
                          StatsServiceGrpc.StatsServiceBlockingStub stats, CardServiceGrpc.CardServiceBlockingStub cards) {}
}
