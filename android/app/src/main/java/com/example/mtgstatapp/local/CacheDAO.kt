package com.example.mtgstatapp.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface CacheDAO {
    //TODO - Implement final local queries (queries present are for testing and demonstrating a local cache)

    @Upsert
    suspend fun cachePlayerInformation(player : cPlayerEntity)

    @Upsert
    suspend fun cachePlayerSession(session : cSessionEntity)

    @Query("DELETE FROM sessions WHERE sessionExpiration < NOW()")
    suspend fun purgeExpiredSessions()

    @Upsert
    suspend fun cacheCommander(commander : cCommanderCardEntity)

    @Upsert
    suspend fun linkPlayers2CommandersInCache(link : cCommander2PlayerEntity)



}