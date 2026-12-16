package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GlyphWildsDao {
    @Query("SELECT * FROM world_saves ORDER BY updatedAtMillis DESC")
    fun observeAllWorlds(): Flow<List<WorldSaveEntity>>

    @Query("SELECT * FROM world_saves WHERE worldId = :worldId LIMIT 1")
    suspend fun getWorldById(worldId: String): WorldSaveEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveWorld(entity: WorldSaveEntity)

    @Query("DELETE FROM world_saves WHERE worldId = :worldId")
    suspend fun deleteWorld(worldId: String)

    @Query("SELECT * FROM chunk_deltas WHERE worldId = :worldId AND zoneId = :zoneId")
    suspend fun getChunksForZone(worldId: String, zoneId: String): List<ChunkDeltaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveChunks(chunks: List<ChunkDeltaEntity>)

    @Query("DELETE FROM chunk_deltas WHERE worldId = :worldId")
    suspend fun deleteChunksForWorld(worldId: String)

    @Query("SELECT * FROM hall_of_legends ORDER BY recordedAtMillis DESC")
    fun observeHallOfLegends(): Flow<List<HallOfLegendsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLegend(entry: HallOfLegendsEntity)

    @Query("SELECT * FROM codex_entries ORDER BY category ASC, title ASC")
    fun observeCodexEntries(): Flow<List<CodexEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCodexEntries(entries: List<CodexEntryEntity>)
}

@Dao
interface SideGamesDao {
    @Query("SELECT * FROM voidloop_meta WHERE id = 1")
    fun observeVoidloopMeta(): Flow<VoidloopMetaEntity?>

    @Query("SELECT * FROM voidloop_meta WHERE id = 1")
    suspend fun getVoidloopMeta(): VoidloopMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveVoidloopMeta(meta: VoidloopMetaEntity)

    @Query("SELECT * FROM meridian_captains ORDER BY updatedAtMillis DESC")
    fun observeMeridianCaptains(): Flow<List<MeridianCaptainEntity>>

    @Query("SELECT * FROM meridian_captains WHERE captainId = :captainId LIMIT 1")
    suspend fun getMeridianCaptain(captainId: String): MeridianCaptainEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMeridianCaptain(captain: MeridianCaptainEntity)

    @Query("DELETE FROM meridian_captains WHERE captainId = :captainId")
    suspend fun deleteMeridianCaptain(captainId: String)
}
