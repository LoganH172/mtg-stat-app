package com.example.mtgstatapp.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profile_snapshots")
data class ProfileSnapshot(
    @PrimaryKey val playerId: String,
    val stats: ByteArray? = null,
    val activeRoom: ByteArray? = null,
    val leaderboard: ByteArray? = null
)

@Entity(
    tableName = "history_snapshots",
    primaryKeys = ["playerId", "matchId"],
    indices = [Index(value = ["playerId", "recordedAt"])]
)
data class HistorySnapshot(
    val playerId: String,
    val matchId: String,
    val recordedAt: Long,
    val match: ByteArray
)

@Entity(tableName = "pending_results", primaryKeys = ["playerId", "matchId"])
data class PendingResult(
    val playerId: String,
    val matchId: String,
    val queuedAt: Long,
    val request: ByteArray,
    val error: String? = null
)

@Entity(tableName = "card_snapshots")
data class CardSnapshot(
    @PrimaryKey val printingId: String,
    val card: ByteArray
)
