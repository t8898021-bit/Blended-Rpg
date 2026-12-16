package com.example.domain.meridian

enum class PortEconomy(val label: String, val colorHex: Long) {
    AGRI("Agri-World", 0xFF34D399),
    FORGE("Forge Foundry", 0xFFF5A623),
    TECH("High-Tech Orbital", 0xFF38BDF8),
    MINING("Mining Colony", 0xFFD97706),
    BLACK_MARKET("Hidden Black Market", 0xFFA78BFA)
}

enum class MeridianFaction(val label: String, val colorHex: Long) {
    SOLARI("Solari Consortium", 0xFFF5A623),
    AEGIS("Aegis Syndicate", 0xFF38BDF8),
    VANGUARD("Vanguard Mining Union", 0xFF34D399),
    FREEHAVEN("Freehaven Drift", 0xFFA78BFA)
}

enum class Commodity(
    val label: String,
    val basePrice: Int,
    val legalityLevel: Int, // 1 = always legal, 3 = needs Permit, 5 = Contraband
    val isContraband: Boolean
) {
    FOOD_RATIONS("Food Rations", 24, 1, false),
    REFINED_ALLOYS("Refined Alloys", 45, 1, false),
    BIO_MEDS("Bio-Medicals", 68, 2, false),
    VOID_CRYSTALS("Void Crystals", 110, 2, false),
    PULSE_COMPONENTS("Pulse Components", 145, 3, false),
    LUXURY_SILKS("Nebula Silks", 180, 3, false),
    RESTRICTED_MUNITIONS("Plasma Munitions", 240, 4, false),
    SHADOW_SPICE("Shadow Spice", 320, 5, true)
}

enum class CrewTalent(val label: String, val desc: String) {
    MARKET_CONFIDANT("Market Confidant", "+12% trade profit margins"),
    NAVIGATOR("Void Navigator", "-20% warp fuel consumption"),
    SMUGGLERS_EYE("Smuggler's Eye", "+25% patrol evasion with contraband"),
    MASTER_GUNNER("Master Gunner", "+25% broadside cannon damage"),
    CHIEF_ENGINEER("Chief Engineer", "Auto-repairs +6% Hull/Engines on arrival")
}

data class CrewOfficer(
    val id: String,
    val name: String,
    val role: String,
    val talent: CrewTalent,
    val hireCost: Int
)

data class StarPort(
    val id: String,
    val name: String,
    val quadrant: String,
    val x: Float,
    val y: Float,
    val economy: PortEconomy,
    val faction: MeridianFaction,
    val tradeLaw: Int, // 1..5
    val activeRumor: String,
    val priceMap: Map<String, Int>,
    val rareTradeGood: String? = null
)

data class SectorContract(
    val id: String,
    val title: String,
    val contractType: String,
    val targetPortId: String,
    val targetPortName: String,
    val faction: MeridianFaction,
    val rewardCredits: Int,
    val repGain: Int,
    val desc: String
)

data class InterdictionEncounter(
    val enemyName: String,
    val enemyFaction: String,
    val isPatrol: Boolean,
    val enemyHull: Int,
    val enemyMaxHull: Int,
    val enemyAttack: Int,
    val log: String,
    val enemyStance: String = "Broadside Ready",
    val enemyIntentReason: String = "Targeting your cargo lanes"
)

data class MeridianState(
    val captainId: String,
    val captainName: String,
    val shipName: String,
    val seed: Long,
    val day: Int = 1,
    val credits: Int = 1200,
    val fuel: Int = 100,
    val maxFuel: Int = 100,
    val hull: Int = 100,
    val maxHull: Int = 100,
    val shields: Int = 60,
    val maxShields: Int = 60,
    val engineIntegrity: Int = 100,
    val cargoCapacity: Int = 30,
    val cannonPower: Int = 18,
    val cargo: Map<String, Int> = emptyMap(),
    val rareGoodsCarried: List<String> = emptyList(),
    val factionRep: Map<String, Int> = MeridianFaction.entries.associate { it.name to 10 },
    val factionPermits: Map<String, Int> = MeridianFaction.entries.associate { it.name to 1 },
    val crew: List<CrewOfficer> = emptyList(),
    val ports: List<StarPort> = emptyList(),
    val currentPortId: String = "",
    val contracts: List<SectorContract> = emptyList(),
    val activeContract: SectorContract? = null,
    val interdiction: InterdictionEncounter? = null,
    val captainLog: List<String> = emptyList()
) {
    val currentPort: StarPort
        get() = ports.firstOrNull { it.id == currentPortId } ?: ports.first()

    val usedCargo: Int
        get() = cargo.values.sum() + rareGoodsCarried.size * 2
}
