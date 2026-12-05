package com.example.mtgstatapp.local

import edu.csci4420.commander.proto.Card
import edu.csci4420.commander.proto.Match
import edu.csci4420.commander.proto.MatchParticipant
import edu.csci4420.commander.proto.MatchResult
import edu.csci4420.commander.proto.PlayerProfile
import edu.csci4420.commander.proto.SubmitMatchResultRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ResultSubmissionTest {
    private val room = Match.newBuilder()
        .setMatchId("room")
        .setCreatedByPlayerId("host")
        .addParticipants(participant("host", hasCommander = true))
        .addParticipants(participant("guest", hasCommander = true))
        .build()

    @Test
    fun savedRequestPreservesWinnerAndOptionalCardsAcrossRetries() {
        val request = checkNotNull(buildResultSubmission(
            room, "host", "guest", mapOf("host" to "losing-card", "guest" to "valuable-card", "other" to "ignore")
        ))
        val replayed = SubmitMatchResultRequest.parseFrom(request.toByteArray())

        assertEquals(request, replayed)
        assertEquals("guest", replayed.winnerPlayerId)
        assertEquals("valuable-card", replayed.mostValuableCardScryfallId)
        assertEquals(1, replayed.losingCardsCount)
        assertEquals("host", replayed.getLosingCards(0).playerId)
        assertEquals("losing-card", replayed.getLosingCards(0).scryfallId)
    }

    @Test
    fun optionalCardsCanBeOmitted() {
        val request = checkNotNull(buildResultSubmission(room, "host", "host", emptyMap()))
        assertFalse(request.hasMostValuableCardScryfallId())
        assertEquals(0, request.losingCardsCount)
    }

    @Test
    fun rejectsNonHostInvalidWinnerIncompleteRosterAndFinishedRoom() {
        assertNull(buildResultSubmission(room, "guest", "guest", emptyMap()))
        assertNull(buildResultSubmission(room, "host", "unknown", emptyMap()))
        val missingCommander = room.toBuilder().setParticipants(1, participant("guest", false)).build()
        assertNull(buildResultSubmission(missingCommander, "host", "host", emptyMap()))
        val finished = room.toBuilder().setResult(MatchResult.newBuilder().setWinnerPlayerId("host")).build()
        assertNull(buildResultSubmission(finished, "host", "host", emptyMap()))
    }

    private fun participant(id: String, hasCommander: Boolean) = MatchParticipant.newBuilder()
        .setPlayer(PlayerProfile.newBuilder().setPlayerId(id))
        .apply { if (hasCommander) setCommander(Card.newBuilder().setScryfallId("$id-card")) }
        .build()
}
