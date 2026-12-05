package com.example.mtgstatapp.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        cPlayerEntity::class,
        cGameEntity::class,
        cPlaygroupEntity::class,
        cCommanderCardEntity::class,
        cGameDataEnity::class,
        cCommander2PlayerEntity::class,
        cPlaygroupDataEntity::class,
        ProfileSnapshot::class,
        HistorySnapshot::class,
        PendingResult::class,
        CardSnapshot::class
    ],
    version = 2,
    exportSchema = false
)
abstract class  LocalCache : RoomDatabase() {
    abstract fun cacheDAO() : CacheDAO
    companion object {
        private val migrateOneToTwo = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE profile_snapshots (playerId TEXT NOT NULL PRIMARY KEY, " +
                        "stats BLOB, activeRoom BLOB, leaderboard BLOB)"
                )
                db.execSQL(
                    "CREATE TABLE history_snapshots (playerId TEXT NOT NULL, matchId TEXT NOT NULL, " +
                        "recordedAt INTEGER NOT NULL, `match` BLOB NOT NULL, PRIMARY KEY(playerId, matchId))"
                )
                db.execSQL(
                    "CREATE INDEX index_history_snapshots_playerId_recordedAt " +
                        "ON history_snapshots(playerId, recordedAt)"
                )
                db.execSQL(
                    "CREATE TABLE card_snapshots (printingId TEXT NOT NULL PRIMARY KEY, card BLOB NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE pending_results (playerId TEXT NOT NULL, matchId TEXT NOT NULL, " +
                        "queuedAt INTEGER NOT NULL, request BLOB NOT NULL, error TEXT, " +
                        "PRIMARY KEY(playerId, matchId))"
                )
            }
        }

        @Volatile private var INSTANCE: LocalCache? = null

        fun getInstance(context: Context): LocalCache {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalCache::class.java,
                    "local_cache"
                ).addMigrations(migrateOneToTwo).build().also { INSTANCE = it }
            }
        }
    }
}