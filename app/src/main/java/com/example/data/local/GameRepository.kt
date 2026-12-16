package com.example.data.local

import com.example.domain.glyphwilds.ChunkData
import com.example.domain.glyphwilds.WorldState
import com.example.domain.meridian.MeridianState
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow

object GameMoshi {
    private class CharAdapter {
        @com.squareup.moshi.ToJson
        fun toJson(value: Char): String = value.toString()

        @com.squareup.moshi.FromJson
        fun fromJson(json: String): Char = json.firstOrNull() ?: '?'
    }

    private class IntPairAdapter {
        @com.squareup.moshi.ToJson
        fun toJson(pair: Pair<Int, Int>): List<Int> = listOf(pair.first, pair.second)

        @com.squareup.moshi.FromJson
        fun fromJson(list: List<Int>): Pair<Int, Int> =
            (list.getOrElse(0) { 0 }) to (list.getOrElse(1) { 0 })
    }

    val moshi: Moshi = Moshi.Builder()
        .add(CharAdapter())
        .add(IntPairAdapter())
        .addLast(KotlinJsonAdapterFactory())
        .build()
}

class GameRepository(
    private val glyphWildsDao: GlyphWildsDao,
    private val sideGamesDao: SideGamesDao
) {
    private val worldAdapter = GameMoshi.moshi.adapter(WorldState::class.java)
    private val chunkAdapter = GameMoshi.moshi.adapter(ChunkData::class.java)
    private val meridianAdapter = GameMoshi.moshi.adapter(MeridianState::class.java)

    val allWorlds: Flow<List<WorldSaveEntity>> = glyphWildsDao.observeAllWorlds()
    val hallOfLegends: Flow<List<HallOfLegendsEntity>> = glyphWildsDao.observeHallOfLegends()
    val codexEntries: Flow<List<CodexEntryEntity>> = glyphWildsDao.observeCodexEntries()
    val voidloopMeta: Flow<VoidloopMetaEntity?> = sideGamesDao.observeVoidloopMeta()
    val meridianCaptains: Flow<List<MeridianCaptainEntity>> = sideGamesDao.observeMeridianCaptains()

    suspend fun saveWorldState(state: WorldState, modifiedChunks: Map<Pair<Int, Int>, ChunkData>, zoneId: String) {
        val leader = state.activeHero
        val locLabel = if (state.currentDepth == 0) "Wilderness (${state.playerX}, ${state.playerY})" else "Vault Depth ${state.currentDepth}"
        val entity = WorldSaveEntity(
            worldId = state.config.worldId,
            worldName = state.config.worldName,
            seed = state.config.seed,
            wildernessModeLabel = state.config.wildernessSize.label,
            combatModeLabel = state.config.combatMode.label,
            permadeathLabel = state.config.permadeathMode.label,
            leaderSummary = "${leader.name} • Lv.${leader.level} ${leader.race.label} ${leader.heroClass.label}",
            currentLocationLabel = locLabel,
            deepestDepth = state.deepestDepth,
            turnCount = state.turnCount,
            updatedAtMillis = System.currentTimeMillis(),
            serializedWorldJson = worldAdapter.toJson(state)
        )
        glyphWildsDao.saveWorld(entity)
        if (modifiedChunks.isNotEmpty()) {
            val chunkEntities = modifiedChunks.map { (coords, chunk) ->
                ChunkDeltaEntity(
                    worldId = state.config.worldId,
                    zoneId = zoneId,
                    chunkX = coords.first,
                    chunkY = coords.second,
                    serializedChunkJson = chunkAdapter.toJson(chunk)
                )
            }
            glyphWildsDao.saveChunks(chunkEntities)
        }
    }

    suspend fun loadWorldState(worldId: String): WorldState? {
        val entity = glyphWildsDao.getWorldById(worldId) ?: return null
        return runCatching { worldAdapter.fromJson(entity.serializedWorldJson) }.getOrNull()
    }

    suspend fun loadZoneChunks(worldId: String, zoneId: String): MutableMap<Pair<Int, Int>, ChunkData> {
        val rows = glyphWildsDao.getChunksForZone(worldId, zoneId)
        val result = mutableMapOf<Pair<Int, Int>, ChunkData>()
        for (row in rows) {
            val chunk = runCatching { chunkAdapter.fromJson(row.serializedChunkJson) }.getOrNull()
            if (chunk != null) {
                result[row.chunkX to row.chunkY] = chunk
            }
        }
        return result
    }

    suspend fun deleteWorldAndChunks(worldId: String) {
        glyphWildsDao.deleteWorld(worldId)
        glyphWildsDao.deleteChunksForWorld(worldId)
    }

    suspend fun recordLegend(entry: HallOfLegendsEntity) {
        glyphWildsDao.insertLegend(entry)
    }

    suspend fun recordCodexDiscoveries(entries: List<CodexEntryEntity>) {
        if (entries.isNotEmpty()) {
            glyphWildsDao.insertCodexEntries(entries)
        }
    }

    suspend fun getOrCreateVoidloopMeta(): VoidloopMetaEntity {
        val existing = sideGamesDao.getVoidloopMeta()
        if (existing != null) return existing
        val fresh = VoidloopMetaEntity()
        sideGamesDao.saveVoidloopMeta(fresh)
        return fresh
    }

    suspend fun saveVoidloopMeta(meta: VoidloopMetaEntity) {
        sideGamesDao.saveVoidloopMeta(meta)
    }

    suspend fun saveMeridianState(state: MeridianState) {
        val entity = MeridianCaptainEntity(
            captainId = state.captainId,
            captainName = state.captainName,
            shipName = state.shipName,
            credits = state.credits,
            currentPortName = state.currentPort.name,
            turnDay = state.day,
            updatedAtMillis = System.currentTimeMillis(),
            serializedStateJson = meridianAdapter.toJson(state)
        )
        sideGamesDao.saveMeridianCaptain(entity)
    }

    suspend fun loadMeridianState(captainId: String): MeridianState? {
        val entity = sideGamesDao.getMeridianCaptain(captainId) ?: return null
        return runCatching { meridianAdapter.fromJson(entity.serializedStateJson) }.getOrNull()
    }

    suspend fun deleteMeridianCaptain(captainId: String) {
        sideGamesDao.deleteMeridianCaptain(captainId)
    }
}
