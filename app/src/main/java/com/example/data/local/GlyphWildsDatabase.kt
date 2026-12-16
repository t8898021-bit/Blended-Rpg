package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorldSaveEntity::class,
        ChunkDeltaEntity::class,
        HallOfLegendsEntity::class,
        CodexEntryEntity::class,
        VoidloopMetaEntity::class,
        MeridianCaptainEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GlyphWildsDatabase : RoomDatabase() {
    abstract fun glyphWildsDao(): GlyphWildsDao
    abstract fun sideGamesDao(): SideGamesDao

    companion object {
        @Volatile
        private var instance: GlyphWildsDatabase? = null

        fun getInstance(context: Context): GlyphWildsDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GlyphWildsDatabase::class.java,
                    "glyphwilds_offline.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
