package com.example.mtgstatapp.local

import edu.csci4420.commander.proto.LosingCard
import edu.csci4420.commander.proto.Match
import edu.csci4420.commander.proto.SubmitMatchResultRequest

internal fun buildResultSubmission(
    match: Match,
    playerId: String,
    winnerId: String,
    selectedCards: Map<String, String>
): SubmitMatchResultRequest? {
    if (match.matchId.isBlank() || match.createdByPlayerId != playerId || match.hasResult()) {
        return null
    }
    val participants = match.participantsList
    if (participants.none { it.player.playerId == winnerId } || participants.any { !it.hasCommander() }) {
        return null
    }

    return SubmitMatchResultRequest.newBuilder()
        .setMatchId(match.matchId)
        .setWinnerPlayerId(winnerId)
        .apply {
            selectedCards[winnerId]?.takeIf(String::isNotBlank)?.let(::setMostValuableCardScryfallId)
            for (participant in participants) {
                val eliminatedId = participant.player.playerId
                val cardId = selectedCards[eliminatedId]
                if (eliminatedId != winnerId && !cardId.isNullOrBlank()) {
                    addLosingCards(
                        LosingCard.newBuilder().setPlayerId(eliminatedId).setScryfallId(cardId)
                    )
                }
            }
        }
        .build()
}
