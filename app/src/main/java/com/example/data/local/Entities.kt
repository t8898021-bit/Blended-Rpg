package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "world_saves")
data class WorldSaveEntity(
    @PrimaryKey val worldId: String,
    val worldName: String,
    val seed: Long,
    val wildernessModeLabel: String,
    val combatModeLabel: String,
    val permadeathLabel: String,
    val leaderSummary: String,
    val currentLocationLabel: String,
    val deepestDepth: Int,
    val turnCount: Long,
    val updatedAtMillis: Long,
    val serializedWorldJson: String
)

@Entity(
    tableName = "chunk_deltas",
    primaryKeys = ["worldId", "zoneId", "chunkX", "chunkY"]
)
data class ChunkDeltaEntity(
    val worldId: String,
    val zoneId: String,
    val chunkX: Int,
    val chunkY: Int,
    val serializedChunkJson: String
)

@Entity(tableName = "hall_of_legends")
data class HallOfLegendsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val worldName: String,
    val seed: Long,
    val partySummary: String,
    val causeOfEnd: String,
    val isVictory: Boolean,
    val deepestDepth: Int,
    val turnsSurvived: Long,
    val questsCompleted: Int,
    val crystalsMastered: Int,
    val creaturesTamed: Int,
    val recordedAtMillis: Long
)

@Entity(tableName = "codex_entries")
data class CodexEntryEntity(
    @PrimaryKey val entryKey: String,
    val category: String,
    val title: String,
    val glyph: String,
    val colorHex: Long,
    val summary: String,
    val details: String,
    val discoveredAtMillis: Long
)

@Entity(tableName = "voidloop_meta")
data class VoidloopMetaEntity(
    @PrimaryKey val id: Int = 1,
    val voidDust: Int = 120,
    val bestWave: Int = 0,
    val bestScore: Int = 0,
    val unlockedHullsCsv: String = "INTERCEPTOR",
    val activeHull: String = "INTERCEPTOR",
    val turretPowerLevel: Int = 0,
    val hullArmorLevel: Int = 0,
    val magnetRadiusLevel: Int = 0,
    val echoStagesCleared: Int = 0,
    val completedBountiesCsv: String = ""
)

@Entity(tableName = "meridian_captains")
data class MeridianCaptainEntity(
    @PrimaryKey val captainId: String,
    val captainName: String,
    val shipName: String,
    val credits: Int,
    val currentPortName: String,
    val turnDay: Int,
    val updatedAtMillis: Long,
    val serializedStateJson: String
)
