package edu.csci4420.commander;

import edu.csci4420.commander.proto.ColorIdentity;
import edu.csci4420.commander.proto.ColorIdentityRecord;
import edu.csci4420.commander.proto.GetProfileStatsReply;
import edu.csci4420.commander.proto.GetProfileStatsRequest;
import edu.csci4420.commander.proto.LeaderboardEntry;
import edu.csci4420.commander.proto.ListLeaderboardReply;
import edu.csci4420.commander.proto.ListLeaderboardRequest;
import edu.csci4420.commander.proto.PlayerProfile;
import edu.csci4420.commander.proto.StatsServiceGrpc;
import edu.csci4420.commander.proto.WinLossRecord;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import java.nio.ByteBuffer;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

final class ProfileStatsService extends StatsServiceGrpc.StatsServiceImplBase {
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int LEADERBOARD_TOKEN_LENGTH = 11; // Unpadded Base64 for an eight-byte offset.
    private static final String COMPLETED_GAME_ROWS = """
            FROM game_members member
            JOIN games game ON game.uuid = member.game_id
            JOIN commander_card_data card ON card.uuid = member.commander_id
            WHERE EXISTS (
                SELECT 1 FROM game_members winner
                WHERE winner.game_id = game.uuid AND winner.won_game = b'1'
            )
            """;
    private static final String SELECT_LEADERBOARD = """
            WITH totals AS (
                SELECT member.player_id, SUM(member.won_game = b'1') AS wins, COUNT(*) AS games_played
                %s
                GROUP BY member.player_id
            )
            SELECT player.uuid, player.username, totals.wins, totals.games_played
            FROM totals
            JOIN players player ON player.uuid = totals.player_id
            ORDER BY totals.wins DESC,
                     CASE WHEN totals.wins = 0 THEN 0 ELSE totals.games_played END,
                     player.uuid
            LIMIT ? OFFSET ?
            """.formatted(COMPLETED_GAME_ROWS);

    private final Database database;

    ProfileStatsService(Database database) {
        this.database = database;
    }

    @Override
    public void getProfileStats(GetProfileStatsRequest request, StreamObserver<GetProfileStatsReply> response) {
        PlayerProfile player = SessionAuthInterceptor.CURRENT_PLAYER.get();
        if (player == null) {
            response.onError(Status.UNAUTHENTICATED.asRuntimeException());
            return;
        }

        GetProfileStatsReply reply;
        try {
            reply = loadStats(player);
        } catch (SQLException e) {
            response.onError(Database.failure("Profile stats", e).asRuntimeException());
            return;
        }
        response.onNext(reply);
        response.onCompleted();
    }

    @Override
    public void listLeaderboard(ListLeaderboardRequest request, StreamObserver<ListLeaderboardReply> response) {
        if (SessionAuthInterceptor.CURRENT_PLAYER.get() == null) {
            response.onError(Status.UNAUTHENTICATED.asRuntimeException());
            return;
        }

        ListLeaderboardReply reply;
        try {
            long requested = Integer.toUnsignedLong(request.getPageSize());
            int pageSize = requested == 0 ? DEFAULT_PAGE_SIZE : (int) Math.min(requested, MAX_PAGE_SIZE);
            reply = loadLeaderboard(pageSize, decodeLeaderboardOffset(request.getPageToken()));
        } catch (StatusRuntimeException e) {
            response.onError(e);
            return;
        } catch (SQLException e) {
            response.onError(Database.failure("Leaderboard", e).asRuntimeException());
            return;
        }
        response.onNext(reply);
        response.onCompleted();
    }

    private ListLeaderboardReply loadLeaderboard(int pageSize, long offset) throws SQLException {
        ListLeaderboardReply.Builder reply = ListLeaderboardReply.newBuilder();
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement(SELECT_LEADERBOARD)) {
            // At equal positive win totals, fewer games means a higher win percentage.
            select.setInt(1, pageSize + 1);
            select.setLong(2, offset);
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) {
                    long position = offset + reply.getEntriesCount();
                    if (reply.getEntriesCount() == pageSize) {
                        byte[] token = ByteBuffer.allocate(Long.BYTES).putLong(position).array();
                        reply.setNextPageToken(Base64.getUrlEncoder().withoutPadding().encodeToString(token));
                        break;
                    }
                    reply.addEntries(LeaderboardEntry.newBuilder()
                            .setRank(position + 1)
                            .setPlayer(PlayerProfile.newBuilder().setPlayerId(rows.getString("uuid"))
                                    .setUsername(rows.getString("username")))
                            .setOverall(winLossRecord(rows.getLong("wins"), rows.getLong("games_played"))));
                }
            }
        }
        return reply.build();
    }

    private static long decodeLeaderboardOffset(String token) {
        if (token.isEmpty()) {
            return 0;
        }
        if (token.length() == LEADERBOARD_TOKEN_LENGTH) {
            try {
                long offset = ByteBuffer.wrap(Base64.getUrlDecoder().decode(token)).getLong();
                if (offset > 0) {
                    return offset;
                }
            } catch (IllegalArgumentException ignored) {
                // An invalid token uses the same status as an invalid offset.
            }
        }
        throw Status.INVALID_ARGUMENT.withDescription("Invalid leaderboard page token.").asRuntimeException();
    }

    private GetProfileStatsReply loadStats(PlayerProfile player) throws SQLException {
        GameCounts overall = new GameCounts();
        // The query reads newest matches first, so insertion order breaks color-identity ties.
        Map<ColorIdentity, GameCounts> byIdentity = new LinkedHashMap<>();
        try (Connection connection = database.open();
             PreparedStatement select = connection.prepareStatement("""
                     SELECT member.won_game, card.color_identity
                     %s
                       AND member.player_id = ?
                     ORDER BY game.timestamp DESC, game.uuid
                     """.formatted(COMPLETED_GAME_ROWS))) {
            select.setString(1, player.getPlayerId());
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) {
                    boolean won = rows.getBoolean("won_game");
                    overall.add(won);
                    ColorIdentity identity = CardColors.parse(rows.getString("color_identity"));
                    if (identity != null) {
                        byIdentity.computeIfAbsent(identity, ignored -> new GameCounts()).add(won);
                    }
                }
            }
        }

        GetProfileStatsReply.Builder reply = GetProfileStatsReply.newBuilder()
                .setPlayer(player)
                .setOverall(overall.toProto());
        long mostPlayedGames = 0;
        for (var entry : byIdentity.entrySet()) {
            ColorIdentity identity = entry.getKey();
            WinLossRecord record = entry.getValue().toProto();
            reply.addRecordsByColorIdentity(ColorIdentityRecord.newBuilder()
                    .setColorIdentity(identity)
                    .setRecord(record));
            if (record.getGamesPlayed() > mostPlayedGames) {
                mostPlayedGames = record.getGamesPlayed();
                reply.setMostPlayedColorIdentity(identity);
            }
        }
        return reply.build();
    }

    private static WinLossRecord winLossRecord(long wins, long games) {
        return WinLossRecord.newBuilder()
                .setWins(wins)
                .setLosses(games - wins)
                .setGamesPlayed(games)
                .setWinPercentage(games == 0 ? 0 : 100.0 * wins / games)
                .build();
    }

    private static final class GameCounts {
        private long wins;
        private long losses;

        void add(boolean won) {
            if (won) {
                wins++;
            } else {
                losses++;
            }
        }

        WinLossRecord toProto() {
            return winLossRecord(wins, wins + losses);
        }
    }
}
