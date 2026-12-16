package com.example.domain.voidloop

enum class ShipHull(
    val label: String,
    val baseHp: Int,
    val speedMult: Float,
    val startWeapon: VoidWeaponType,
    val costDust: Int,
    val desc: String
) {
    INTERCEPTOR("Valkyrie Interceptor", 100, 1.05f, VoidWeaponType.PULSE_REPEATER, 0, "Agile orbital skiff with rapid pulse cannons"),
    DREADNOUGHT("Bastion Dreadnought", 165, 0.85f, VoidWeaponType.FLAK_RING, 150, "Heavily armored hull with 360° flak burst"),
    ECHO_SKIFF("Chrono Echo-Skiff", 115, 1.22f, VoidWeaponType.ARC_TESLA, 260, "High-velocity arc vessel with wide shard magnet")
}

enum class VoidWeaponType(val label: String, val synergyName: String, val desc: String) {
    PULSE_REPEATER("Pulse Repeater", "Solar Gatling", "Auto-fires bolts toward nearest threat"),
    ORBITAL_SAW("Orbital Saw", "Plasma Buzz-Ring", "Rotating blade orbiting your hull"),
    ARC_TESLA("Arc-Tesla Coil", "Tempest Spire", "Zaps nearby raiders with chain arcs"),
    FLAK_RING("Flak Burst", "Nova Shrapnel", "Fires radial shrapnel bursts"),
    HOMING_MISSILES("Homing Swarm", "Swarm Barrage", "Launches tracking micro-missiles")
}

enum class VoidHazardType(val label: String, val colorHex: Long) {
    NONE("Clear Sector", 0xFF38BDF8),
    SOLAR_FLARE("Solar Flare (+Heat)", 0xFFEF4444),
    GRAVITY_WELL("Gravity Pull", 0xFFA78BFA),
    EMP_NEBULA("EMP Static (-Fire Rate)", 0xFFFACC15)
}

enum class VoidEnemyRole(val label: String) {
    CHASER("Interceptor"),
    FLANKER("Orbital Flanker"),
    SNIPER("Range Sniper"),
    DREADNOUGHT("Shielded Dreadnought")
}

data class VoidEnemy(
    val id: Long,
    val x: Float,
    val y: Float,
    val hp: Int,
    val maxHp: Int,
    val speed: Float,
    val glyph: Char,
    val isBoss: Boolean,
    val colorHex: Long,
    val role: VoidEnemyRole = VoidEnemyRole.CHASER,
    val fireCooldown: Float = 2.5f
)

data class VoidProjectile(
    val id: Long,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val damage: Int,
    val colorHex: Long,
    val life: Float,
    val isEnemy: Boolean = false
)

data class VoidShard(
    val id: Long,
    val x: Float,
    val y: Float,
    val valueXp: Int,
    val dust: Int
)

data class VoidDraftOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val weaponType: VoidWeaponType? = null,
    val passiveKind: String? = null
)

data class VoidSurgeState(
    val isRunning: Boolean = false,
    val isPausedForDraft: Boolean = false,
    val isGameOver: Boolean = false,
    val shipX: Float = 0.5f,
    val shipY: Float = 0.5f,
    val targetX: Float = 0.5f,
    val targetY: Float = 0.5f,
    val orbitAngle: Float = 0f,
    val hp: Int = 100,
    val maxHp: Int = 100,
    val level: Int = 1,
    val xp: Int = 0,
    val nextXp: Int = 25,
    val wave: Int = 1,
    val score: Int = 0,
    val dustEarned: Int = 0,
    val kills: Int = 0,
    val wingmenCount: Int = 0,
    val weapons: Map<VoidWeaponType, Int> = mapOf(VoidWeaponType.PULSE_REPEATER to 1),
    val evolvedWeapons: Set<VoidWeaponType> = emptySet(),
    val hazard: VoidHazardType = VoidHazardType.NONE,
    val enemies: List<VoidEnemy> = emptyList(),
    val projectiles: List<VoidProjectile> = emptyList(),
    val shards: List<VoidShard> = emptyList(),
    val draftChoices: List<VoidDraftOption> = emptyList(),
    val fireCooldown: Float = 0f,
    val spawnCooldown: Float = 0.5f,
    val elapsedSec: Float = 0f
)

// Chrono-Echo 9x9 Time-Loop Puzzle/Tactics Mode
data class EchoAction(val dx: Int, val dy: Int, val fire: Boolean)

data class EchoGridState(
    val stage: Int = 1,
    val turnInLoop: Int = 0,
    val maxTurnsPerLoop: Int = 12,
    val playerX: Int = 1,
    val playerY: Int = 4,
    val gateSwitches: List<Pair<Int, Int>> = listOf(4 to 1, 4 to 7),
    val coreX: Int = 7,
    val coreY: Int = 4,
    val coreHp: Int = 6,
    val currentRecording: List<EchoAction> = emptyList(),
    val pastRecordings: List<List<EchoAction>> = emptyList(),
    val statusNote: String = "Step onto both Gate Switches (G) across loops & fire at the Void Core (X)!",
    val stageCleared: Boolean = false
)
