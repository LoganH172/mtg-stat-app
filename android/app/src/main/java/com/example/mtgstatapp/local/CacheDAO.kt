package com.example.mtgstatapp.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface CacheDAO {
    @Upsert
    suspend fun cachePlayerInformation(player: cPlayerEntity)

    @Query("SELECT * FROM players WHERE id = :playerId")
    suspend fun getPlayer(playerId: String): cPlayerEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ensureSnapshot(snapshot: ProfileSnapshot)

    @Query("SELECT * FROM profile_snapshots WHERE playerId = :playerId")
    suspend fun getSnapshot(playerId: String): ProfileSnapshot?

    @Query("UPDATE profile_snapshots SET stats = :stats WHERE playerId = :playerId")
    suspend fun saveStats(playerId: String, stats: ByteArray)

    @Query("UPDATE profile_snapshots SET activeRoom = :room WHERE playerId = :playerId")
    suspend fun saveRoom(playerId: String, room: ByteArray)

    @Query("UPDATE profile_snapshots SET leaderboard = :leaderboard WHERE playerId = :playerId")
    suspend fun saveLeaderboard(playerId: String, leaderboard: ByteArray)

    @Query("SELECT * FROM history_snapshots WHERE playerId = :playerId ORDER BY recordedAt DESC, matchId DESC")
    suspend fun getHistory(playerId: String): List<HistorySnapshot>

    @Upsert
    suspend fun saveHistory(matches: List<HistorySnapshot>)

    @Upsert
    suspend fun saveCard(card: CardSnapshot)

    @Query("SELECT * FROM card_snapshots WHERE printingId = :printingId")
    suspend fun getCard(printingId: String): CardSnapshot?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueueResult(result: PendingResult)

    @Query("SELECT * FROM pending_results WHERE playerId = :playerId ORDER BY queuedAt, matchId")
    suspend fun pendingResults(playerId: String): List<PendingResult>

    @Query("UPDATE pending_results SET error = :error WHERE playerId = :playerId AND matchId = :matchId")
    suspend fun setResultError(playerId: String, matchId: String, error: String)

    @Query("DELETE FROM pending_results WHERE playerId = :playerId AND matchId = :matchId")
    suspend fun removeResult(playerId: String, matchId: String)
}
