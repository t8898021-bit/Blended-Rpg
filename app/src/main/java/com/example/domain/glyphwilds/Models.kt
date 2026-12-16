package com.example.domain.glyphwilds

import kotlin.math.max

enum class WildernessSize(val label: String, val width: Int?, val height: Int?, val desc: String) {
    SMALL("Small (64×64)", 64, 64, "Compact island realm with dense landmarks"),
    MEDIUM("Medium (128×128)", 128, 128, "Balanced continent with multiple biomes"),
    LARGE("Large (256×256)", 256, 256, "Vast uncharted expanse for long sandboxes"),
    INFINITE("Infinite World", null, null, "Endless chunk-streamed procedural frontier")
}

enum class CombatMode(val label: String, val desc: String) {
    GRID("Angband Grid", "Seamless turn-based combat & taming right on the ASCII map"),
    BATTLE_VIEW("Tactical Battle-View", "Explore on the map; hostiles open a tactical RPG arena")
}

enum class PermadeathMode(val label: String, val desc: String) {
    IRONMAN("Classic Permadeath", "Party wipe deletes active save & records a Hall of Legends epitaph"),
    SHRINE_REVIVAL("Shrine Revival", "Revive at nearest sanctuary losing 25% gold & durability"),
    SANDBOX("Sandbox Free-Save", "Reload freely anytime with zero death penalties")
}

enum class IdentificationMode(val label: String, val desc: String) {
    CLASSIC("Classic Unidentified", "Appraise, drink, or read unknown scrolls & runic items"),
    AUTO_APPRAISE("Auto-Appraise", "All loot reveals its full stats and ego powers immediately")
}

enum class AiTacticalComplexity(val label: String, val desc: String) {
    CLASSIC("Classic Angband AI", "Monsters chase & strike directly with simple behaviors"),
    ADAPTIVE("Adaptive Tactical AI", "Foes choose elemental skills, kite, guard & telegraph intent"),
    RUTHLESS("Ruthless Pack AI", "Coordinated flanking, weakness targeting, healing & calls")
}

enum class PartyArchetype(val label: String, val desc: String, val defaultHeroCount: Int, val startsWithCreature: Boolean) {
    LONE_WANDERER("Lone Wanderer", "One deeply specialized main hero", 1, false),
    BEASTMASTER_KIN("Hero + Creature", "One hero bonded with a starter elemental companion", 1, true),
    VANGUARD_COMPANY("Vanguard Company (2–4)", "Command a multi-hero party and swap leaders freely", 3, false),
    MIXED_CARAVAN("Mixed Caravan", "Two main heroes + two tamed elemental companions", 2, true)
}

enum class ElementType(val label: String, val glyphColorHex: Long, val shortTag: String) {
    PYRO("Pyro", 0xFFEF4444, "PYR"),
    FROST("Frost", 0xFF38BDF8, "FRS"),
    STORM("Storm", 0xFFFACC15, "STM"),
    GEO("Geo", 0xFFD97706, "GEO"),
    BIO("Bio", 0xFF34D399, "BIO"),
    SHADOW("Shadow", 0xFFA78BFA, "SHD"),
    ARCANE("Arcane", 0xFFF472B6, "ARC"),
    STEEL("Steel", 0xFFCBD5E1, "STL");

    fun effectivenessAgainst(defender: ElementType): Float = when (this) {
        PYRO -> when (defender) {
            FROST, BIO, STEEL -> 1.8f
            PYRO, GEO -> 0.6f
            else -> 1.0f
        }
        FROST -> when (defender) {
            GEO, BIO, STORM -> 1.8f
            FROST, PYRO, STEEL -> 0.6f
            else -> 1.0f
        }
        STORM -> when (defender) {
            FROST, STEEL, ARCANE -> 1.8f
            GEO -> 0.4f
            STORM -> 0.6f
            else -> 1.0f
        }
        GEO -> when (defender) {
            PYRO, STORM, STEEL -> 1.8f
            BIO, FROST -> 0.6f
            else -> 1.0f
        }
        BIO -> when (defender) {
            GEO, FROST -> 1.8f
            PYRO, STEEL, SHADOW -> 0.6f
            else -> 1.0f
        }
        SHADOW -> when (defender) {
            ARCANE, BIO -> 1.8f
            STEEL, SHADOW -> 0.6f
            else -> 1.0f
        }
        ARCANE -> when (defender) {
            ARCANE, GEO, SHADOW -> 1.6f
            STEEL -> 0.7f
            else -> 1.0f
        }
        STEEL -> when (defender) {
            FROST, BIO, ARCANE -> 1.7f
            PYRO, STORM, STEEL -> 0.6f
            else -> 1.0f
        }
    }
}

enum class HeroRace(
    val label: String,
    val desc: String,
    val strMod: Int,
    val intMod: Int,
    val wisMod: Int,
    val dexMod: Int,
    val conMod: Int,
    val chaMod: Int,
    val speedMod: Int,
    val innateResist: ElementType
) {
    OUTLANDER("Outlander", "Adaptable wanderers; +15% skill learning speed", 1, 1, 1, 1, 1, 2, 0, ElementType.STEEL),
    STONEBORN("Stoneborn Dwarf", "Master miners & smiths; resistant to poison/earth", 2, 0, 1, -1, 3, 0, -4, ElementType.GEO),
    STARLIT_ELF("Starlit Elf", "High perception, arcana & +2 night FOV radius", -1, 3, 2, 2, -1, 1, 8, ElementType.ARCANE),
    ASHSCALE("Ashscale Drakeling", "Natural scaly armor & fire breath affinity", 2, 0, 0, 1, 2, -1, 4, ElementType.PYRO),
    CLOCKWORK("Clockwork Construct", "Immune to hunger; +35% item enchant capacity", 2, 2, -1, 0, 3, -2, -2, ElementType.STORM),
    THORNKIN("Thornkin Fey", "Nature-born tamers with innate stealth & bio affinity", -1, 1, 2, 3, 0, 2, 6, ElementType.BIO)
}

enum class HeroClass(
    val label: String,
    val desc: String,
    val baseHp: Int,
    val baseMp: Int,
    val primaryElement: ElementType,
    val startingSkills: Map<SkillType, Int>
) {
    RUNEBLADE("Runeblade", "Martial sword-mage weaving crystal strikes", 36, 20, ElementType.ARCANE, mapOf(SkillType.MELEE to 4, SkillType.CRYSTAL_MASTERY to 3, SkillType.ENCHANTING to 2)),
    GEOMANCER("Geomancer", "Earth-shaper who mines deep seams & calls stone", 30, 30, ElementType.GEO, mapOf(SkillType.MINING to 4, SkillType.CRYSTAL_MASTERY to 4, SkillType.PERCEPTION to 2)),
    BEASTWARDEN("Beastwarden", "Expert creature tamer & wilderness tracker", 32, 22, ElementType.BIO, mapOf(SkillType.BEAST_TAMING to 5, SkillType.MARKSMAN to 3, SkillType.ALCHEMY to 2)),
    ARTIFICER("Artificer-Smith", "Morrowind-style crafter, trapsmith & custom enchanter", 34, 22, ElementType.STEEL, mapOf(SkillType.SMITHING to 5, SkillType.ENCHANTING to 4, SkillType.MINING to 3)),
    SHADOWSTALKER("Shadowstalker", "High-speed scout, thief & lethal backstabber", 28, 18, ElementType.SHADOW, mapOf(SkillType.STEALTH to 5, SkillType.TRAPCRAFT to 4, SkillType.MELEE to 3)),
    CHRONO_SCHOLAR("Chrono-Scholar", "Master of speed energy, recall runes & crystal AP", 26, 36, ElementType.STORM, mapOf(SkillType.CRYSTAL_MASTERY to 5, SkillType.ALCHEMY to 3, SkillType.PERCEPTION to 4))
}

enum class Birthsign(val label: String, val bonusSummary: String, val speedBonus: Int = 0, val hpBonus: Int = 0, val mpBonus: Int = 0, val capBonusPct: Int = 0) {
    THE_ANVIL("The Anvil", "+10 Max HP, +15% Mining/Smithing XP", hpBonus = 10),
    THE_COMET("The Comet", "+12 Base Speed Energy per turn", speedBonus = 12),
    THE_PRISM("The Prism", "+14 Max MP & +25% Crystal AP gain", mpBonus = 14, capBonusPct = 25),
    THE_SHEPHERD("The Shepherd", "+20% Creature Taming & +2 Bond gain", hpBonus = 4, mpBonus = 6),
    THE_SHADOW("The Shadow", "+15% Crit & Trap Evasion", speedBonus = 5),
    THE_FORGEFIRE("The Forgefire", "+8 Max HP, +8 Max MP, +15% Enchant Magnitude", hpBonus = 8, mpBonus = 8)
}

enum class SkillType(val label: String) {
    MELEE("Melee"),
    MARKSMAN("Marksman"),
    MINING("Mining"),
    SMITHING("Smithing"),
    ALCHEMY("Alchemy"),
    ENCHANTING("Enchanting"),
    CRYSTAL_MASTERY("Crystal Mastery"),
    BEAST_TAMING("Beast Taming"),
    STEALTH("Stealth"),
    TRAPCRAFT("Trapcraft"),
    PERCEPTION("Perception"),
    MERCANTILE("Mercantile")
}

enum class StatusEffect(val label: String, val glyph: String, val colorHex: Long, val isHarmful: Boolean) {
    POISON("Poisoned", "p", 0xFF34D399, true),
    BURN("Burning", "b", 0xFFEF4444, true),
    FROST_SLOW("Chilled", "f", 0xFF38BDF8, true),
    SHOCKED("Shocked", "z", 0xFFFACC15, true),
    BLEED("Bleeding", "r", 0xFFDC2626, true),
    CONFUSED("Confused", "?", 0xFFF472B6, true),
    HALLUCINATING("Hallucinating", "~", 0xFFA78BFA, true),
    HASTED("Hasted", "+", 0xFFF5A623, false),
    SHIELDED("Arcane Ward", "O", 0xFF38BDF8, false),
    REGEN("Regenerating", "*", 0xFF34D399, false),
    INVISIBLE("Shadow-Veiled", "i", 0xFF94A3B8, false)
}

enum class BiomeType(val label: String, val primaryColorHex: Long, val floorGlyph: Char) {
    WHISPERING_WOODS("Whispering Woods", 0xFF34D399, ','),
    ASH_WASTES("Ash Wastes", 0xFFEF4444, '.'),
    FROSTCRAG_PEAKS("Frostcrag Peaks", 0xFF38BDF8, '^'),
    CRYSTAL_BADLANDS("Crystal Badlands", 0xFFA78BFA, ':'),
    MIRELANDS("Sunken Mirelands", 0xFF10B981, ';'),
    ANCIENT_RUINS("Ancient Ruins", 0xFFF5A623, '.'),
    DUNGEON_STONE("Deep Vaults", 0xFF94A3B8, '.')
}

enum class WeatherType(val label: String, val desc: String, val favoredElement: ElementType?) {
    CLEAR("Clear Skies", "Standard visibility and neutral elements", null),
    ASH_STORM("Ash Storm", "-1 FOV radius, Pyro abilities +20% power", ElementType.PYRO),
    BLIZZARD("Rime Blizzard", "-15% Speed outdoors, Frost abilities +20%", ElementType.FROST),
    ARCANE_RAIN("Aether Rain", "+2 MP regen/turn, Storm & Arcane +20%", ElementType.STORM),
    SPORE_MIST("Bio-Spore Mist", "+15% Taming resonance, Bio abilities +20%", ElementType.BIO)
}

enum class TileType(val glyph: Char, val walkable: Boolean, val blocksSight: Boolean, val minable: Boolean, val label: String) {
    GRASS(',', true, false, false, "Wild Grass"),
    TREE('T', true, true, false, "Dense Timber"),
    WATER('~', true, false, false, "Deep Water"),
    LAVA('^', true, false, false, "Molten Lava"),
    ACID('=', true, false, false, "Caustic Pool"),
    FLOOR('.', true, false, false, "Stone Floor"),
    ROAD(':', true, false, false, "Worn Trail"),
    WALL('#', false, true, true, "Solid Rock"),
    SECRET_DOOR('#', false, true, true, "Suspicious Wall"),
    OPEN_DOOR('/', true, false, false, "Open Door"),
    ORE_VEIN('*', false, true, true, "Mineral Seam"),
    CRYSTAL_VEIN('*', false, true, true, "Crystal Seam"),
    STAIRS_DOWN('>', true, false, false, "Stairs Down"),
    STAIRS_UP('<', true, false, false, "Stairs Up"),
    DUNGEON_GATE('>', true, false, false, "Dungeon Entrance"),
    OUTPOST_ANVIL('&', true, false, false, "Town Forge & Guild"),
    SHRINE('_', true, false, false, "Elemental Shrine"),
    WAYSTONE('I', true, false, false, "Recall Waystone"),
    CHEST('$', true, false, false, "Locked Chest"),
    TRAP('^', true, false, false, "Hidden Snare"),
    CAMPFIRE('+', true, false, false, "Sanctuary Campfire")
}

enum class EquipSlot(val label: String) {
    MAIN_HAND("Main Hand"),
    OFF_HAND("Off-Hand"),
    HELM("Helm"),
    CHEST("Armor"),
    CLOAK("Cloak"),
    GLOVES("Gloves"),
    BOOTS("Boots"),
    RING_1("Ring 1"),
    RING_2("Ring 2"),
    AMULET("Amulet"),
    LIGHT("Light Source"),
    PICKAXE("Pickaxe / Tool")
}

enum class ItemCategory(val label: String) {
    WEAPON("Weapons"),
    ARMOR("Armor & Gear"),
    CONSUMABLE("Potions & Scrolls"),
    ORE("Ores & Ingots"),
    CRYSTAL("Crystals"),
    REAGENT("Herbs & Reagents"),
    TOOL("Tools & Wands")
}

enum class ItemRarity(val label: String, val colorHex: Long, val powerMult: Float) {
    COMMON("Common", 0xFFCBD5E1, 1.0f),
    FINE("Fine", 0xFF34D399, 1.2f),
    RUNIC("Runic", 0xFF38BDF8, 1.45f),
    EXOTIC("Exotic", 0xFFA78BFA, 1.75f),
    MYTHIC("Mythic", 0xFFF5A623, 2.15f),
    ARTIFACT("Unique Artifact", 0xFFEF4444, 2.6f)
}

enum class EgoPower(val label: String, val desc: String) {
    NONE("Standard", "No special ego modifier"),
    VAMPIRIC("of Bloodthirst", "Heals 20% of melee damage dealt"),
    VORPAL("Vorpal", "+25% Critical Strike chance & armor pierce"),
    CHAIN_ARC("Storm-Chained", "Strikes bounce 40% Storm damage to nearby foe"),
    SEISMIC("Earthshaker", "Chance to stun target and knock back"),
    PHASE_BLINK("Phase-Stepping", "Critical hits grant brief evasion/blink"),
    THORNS("of Retribution", "Reflects 25% melee damage back at attackers"),
    ABSORB_ELEMENT("of Elemental Ward", "Absorbs 30% elemental damage as MP/HP"),
    TELEPATHY("of Mind-Sight", "Senses monsters through stone walls"),
    FREE_ACTION("of Unbound Will", "Immunity to Chill, Shock, and Paralysis"),
    SPEED_STRIDE("of Alacrity", "+12 Speed Energy per turn"),
    SHADOW_VEIL("of Dusk", "Reduces enemy detection range by 3 tiles")
}

enum class EnchantTrigger(val label: String, val desc: String) {
    CONSTANT("Constant Effect", "Always active while equipped"),
    ON_STRIKE("Cast on Strike", "Triggers automatically when landing attacks"),
    ON_USE("Cast on Use", "Activated manually for charged burst effects")
}

data class CustomEnchantment(
    val customName: String,
    val trigger: EnchantTrigger,
    val element: ElementType,
    val magnitude: Int,
    val durationTurns: Int,
    val areaRadius: Int,
    val bonusStatLabel: String,
    val chargesMax: Int,
    val chargesLeft: Int
)

enum class CrystalAspect(
    val label: String,
    val element: ElementType?,
    val isSupport: Boolean,
    val colorHex: Long,
    val tier1Spell: String,
    val tier3Spell: String,
    val tier5Spell: String
) {
    IGNIS("Ignis Crystal", ElementType.PYRO, false, 0xFFEF4444, "Ember Spark", "Fireball", "Solar Inferno"),
    GLACIES("Glacies Crystal", ElementType.FROST, false, 0xFF38BDF8, "Rime Shard", "Frost Nova", "Absolute Zero"),
    FULMEN("Fulmen Crystal", ElementType.STORM, false, 0xFFFACC15, "Arc Jolt", "Chain Lightning", "Tempest Call"),
    TERRA("Terra Crystal", ElementType.GEO, false, 0xFFD97706, "Stone Spike", "Quake", "Titan Crag"),
    VITA("Vita Crystal", ElementType.BIO, false, 0xFF34D399, "Mend", "Greater Cure", "Aether Revival"),
    UMBRA("Umbra Crystal", ElementType.SHADOW, false, 0xFFA78BFA, "Hex Bolt", "Drain Essence", "Void Eclipse"),
    AETHER("Aether Crystal", ElementType.ARCANE, false, 0xFFF472B6, "Magic Missile", "Prism Beam", "Starfall"),
    CHRONO("Chrono Crystal", ElementType.ARCANE, false, 0xFFF5A623, "Haste Step", "Time Dilate", "Temporal Surge"),
    LINK_ALL("All-Target Support", null, true, 0xFF38BDF8, "Spread I", "Spread II", "Total AoE"),
    LINK_ELEMENTAL("Elemental-Link Support", null, true, 0xFFF5A623, "Imbue 15%", "Imbue 30%", "Imbue 50%"),
    LINK_COUNTER("Counter-Link Support", null, true, 0xFFEF4444, "Riposte 35%", "Riposte 65%", "Riposte 100%"),
    LINK_AMPLIFY("Potency-Link Support", null, true, 0xFFA78BFA, "Boost +20%", "Boost +40%", "Boost +75%")
}

data class CrystalItem(
    val id: String,
    val aspect: CrystalAspect,
    val rank: Int = 1,
    val currentCap: Int = 0,
    val nextRankCap: Int = 100,
    val masteredSplitDone: Boolean = false
) {
    val activeSpellName: String
        get() = when {
            rank >= 5 -> aspect.tier5Spell
            rank >= 3 -> aspect.tier3Spell
            else -> aspect.tier1Spell
        }
    val potencyMultiplier: Float
        get() = 1.0f + (rank - 1) * 0.35f
}

data class ItemEntity(
    val id: String,
    val name: String,
    val unidentifiedName: String = name,
    val isIdentified: Boolean = true,
    val category: ItemCategory,
    val equipSlot: EquipSlot? = null,
    val rarity: ItemRarity = ItemRarity.COMMON,
    val glyph: Char,
    val colorHex: Long,
    val weight: Float,
    val quantity: Int = 1,
    val valueGold: Int = 10,
    val attackBonus: Int = 0,
    val defenseBonus: Int = 0,
    val magicBonus: Int = 0,
    val lightRadius: Int = 0,
    val miningPower: Int = 0,
    val enchantCapacity: Int = 0,
    val socketCount: Int = 0,
    val linkedPairs: Int = 0,
    val slottedCrystalIds: List<String> = emptyList(),
    val egoPower: EgoPower = EgoPower.NONE,
    val element: ElementType? = null,
    val isCursed: Boolean = false,
    val enchantment: CustomEnchantment? = null,
    val consumableKind: String? = null,
    val description: String = ""
) {
    fun displayName(): String {
        val base = if (isIdentified) name else unidentifiedName
        val prefix = if (isIdentified && isCursed) "[Cursed] " else ""
        val ench = if (isIdentified && enchantment != null) " {${enchantment.customName}}" else ""
        return "$prefix$base$ench"
    }
}

enum class CreatureTemperament(val label: String, val atkMult: Float, val defMult: Float, val spdMult: Float) {
    FIERCE("Fierce", 1.15f, 0.95f, 1.0f),
    BASTION("Bastion", 0.9f, 1.2f, 0.95f),
    NIMBLE("Nimble", 1.0f, 0.9f, 1.2f),
    MYSTIC("Mystic", 1.12f, 1.05f, 1.05f),
    STOIC("Stoic", 1.0f, 1.0f, 1.0f)
}

data class CreatureMove(
    val name: String,
    val element: ElementType,
    val power: Int,
    val mpCost: Int,
    val statusApplied: StatusEffect? = null,
    val healsUser: Boolean = false
)

data class CreatureEntity(
    val id: String,
    val speciesId: String,
    val speciesName: String,
    val nickname: String,
    val glyph: Char,
    val primaryElement: ElementType,
    val secondaryElement: ElementType? = null,
    val temperament: CreatureTemperament,
    val level: Int = 1,
    val xp: Int = 0,
    val nextXp: Int = 80,
    val maxHp: Int,
    val hp: Int,
    val maxMp: Int,
    val mp: Int,
    val attack: Int,
    val defense: Int,
    val speed: Int,
    val bond: Int = 10,
    val evolutionStage: Int = 1,
    val evolvedSpeciesName: String? = null,
    val moves: List<CreatureMove>,
    val passiveTrait: String,
    val heldCrystalId: String? = null,
    val statuses: List<StatusEffect> = emptyList()
)

data class HeroCharacter(
    val id: String,
    val name: String,
    val race: HeroRace,
    val heroClass: HeroClass,
    val birthsign: Birthsign,
    val level: Int = 1,
    val xp: Int = 0,
    val nextXp: Int = 120,
    val str: Int,
    val intel: Int,
    val wis: Int,
    val dex: Int,
    val con: Int,
    val cha: Int,
    val maxHp: Int,
    val hp: Int,
    val maxMp: Int,
    val mp: Int,
    val maxStamina: Int = 100,
    val stamina: Int = 100,
    val hunger: Int = 100,
    val baseSpeed: Int = 100,
    val energy: Int = 100,
    val skills: Map<SkillType, Int> = emptyMap(),
    val skillProgress: Map<SkillType, Int> = emptyMap(),
    val perks: List<String> = emptyList(),
    val statuses: List<StatusEffect> = emptyList(),
    val statusDurations: Map<StatusEffect, Int> = emptyMap(),
    val equipment: Map<EquipSlot, String> = emptyMap()
) {
    fun effectiveSpeed(carryWeight: Float, maxCarry: Float): Int {
        val encPenalty = if (carryWeight > maxCarry) -22 else 0
        val slowPenalty = if (StatusEffect.FROST_SLOW in statuses) -25 else 0
        val hasteBonus = if (StatusEffect.HASTED in statuses) 35 else 0
        return max(40, baseSpeed + race.speedMod + birthsign.speedBonus + encPenalty + slowPenalty + hasteBonus)
    }

    fun maxCarryCapacity(): Float = 45f + str * 5.5f + (skills[SkillType.MINING] ?: 1) * 1.5f
}

enum class MonsterBehavior {
    AGGRESSIVE,
    WANDERING,
    RANGED_CASTER,
    GUARDIAN,
    TAMABLE_WILD
}

data class MonsterEntity(
    val id: String,
    val name: String,
    val glyph: Char,
    val element: ElementType,
    val secondaryElement: ElementType? = null,
    val level: Int,
    val maxHp: Int,
    val hp: Int,
    val attack: Int,
    val defense: Int,
    val speed: Int,
    val energy: Int = 50,
    val x: Int,
    val y: Int,
    val isBoss: Boolean = false,
    val isMutant: Boolean = false,
    val isTamable: Boolean = true,
    val behavior: MonsterBehavior = MonsterBehavior.AGGRESSIVE,
    val xpReward: Int = 25,
    val capReward: Int = 12,
    val statuses: List<StatusEffect> = emptyList(),
    val passiveNote: String = "",
    val lastIntentLabel: String = "Stalking",
    val intentReason: String = "Scanning surrounding tiles",
    val abilityCooldown: Int = 0
)

enum class QuestTier(val label: String, val multiplier: Float, val colorHex: Long) {
    TIER_1("Tier I • Novice", 1.0f, 0xFF34D399),
    TIER_2("Tier II • Veteran", 1.5f, 0xFF38BDF8),
    TIER_3("Tier III • Champion", 2.1f, 0xFFA78BFA),
    TIER_4("Tier IV • Master", 2.9f, 0xFFF5A623),
    TIER_5("Tier V • Mythic", 4.0f, 0xFFEF4444)
}

enum class QuestType(val label: String) {
    BOUNTY_HUNT("Bounty Hunt"),
    EXTRACTION("Mineral & Crystal Quota"),
    RELIC_RECOVERY("Vault Relic Recovery"),
    CREATURE_RESONANCE("Creature Resonance"),
    SHRINE_CLEANSING("Shrine Purification")
}

enum class QuestRewardType(val label: String) {
    GOLD_SCRIP("Guild Gold Cache"),
    RUNIC_LOOT("Runic/Mythic Gear"),
    RARE_CRYSTAL("Leveled / Linked Crystal"),
    CREATURE_EGG("Rare Elemental Companion"),
    SKILL_TOME("Morrowind Skill Tome"),
    BLUEPRINT_CATALYST("Master Forge Catalysts"),
    SANCTUARY_BLESSING("Sanctuary Blessing & Stats")
}

data class QuestEntity(
    val id: String,
    val title: String,
    val tier: QuestTier,
    val type: QuestType,
    val description: String,
    val challengeModifier: String? = null,
    val targetCount: Int,
    val progressCount: Int = 0,
    val targetDepth: Int = 0,
    val targetLabel: String,
    val rewardChoices: List<QuestRewardType>,
    val goldBonus: Int,
    val xpBonus: Int,
    val capBonus: Int,
    val isCompleted: Boolean = false,
    val isClaimed: Boolean = false
)

data class GroundLoot(
    val id: String,
    val x: Int,
    val y: Int,
    val item: ItemEntity? = null,
    val goldAmount: Int = 0
)

data class MapTile(
    val x: Int,
    val y: Int,
    val type: TileType,
    val biome: BiomeType,
    val oreTier: Int = 0,
    val crystalAspect: CrystalAspect? = null,
    val explored: Boolean = false,
    val visible: Boolean = false,
    val trapDisarmed: Boolean = false,
    val trapTriggered: Boolean = false,
    val customLabel: String? = null
)

data class ChunkData(
    val chunkX: Int,
    val chunkY: Int,
    val tiles: MutableList<MapTile>
)

data class CombatLogEntry(
    val id: Long,
    val turn: Long,
    val message: String,
    val colorHex: Long = 0xFFE6EDF7
)

data class FloatingPopup(
    val id: Long,
    val x: Int,
    val y: Int,
    val text: String,
    val colorHex: Long
)

data class WorldConfig(
    val worldId: String,
    val worldName: String,
    val seed: Long,
    val wildernessSize: WildernessSize,
    val combatMode: CombatMode,
    val permadeathMode: PermadeathMode,
    val identificationMode: IdentificationMode,
    val partyArchetype: PartyArchetype,
    val dungeonDensity: Int = 2,      // 1..3
    val elementalChaos: Int = 2,      // 1..3
    val mineralAbundance: Int = 2,    // 1..3
    val questFrequency: Int = 2,      // 1..3
    val mutantVariants: Boolean = true,
    val aiComplexity: AiTacticalComplexity = AiTacticalComplexity.ADAPTIVE
)

data class BattleViewState(
    val enemies: List<MonsterEntity>,
    val activePartyIndex: Int = 0,
    val isCreatureTurn: Boolean = false,
    val lastActionLog: String = "Encounter engaged! Choose your tactical action.",
    val tamingProgress: Map<String, Int> = emptyMap(),
    val enemyIntentLabel: String = "Strike Ready",
    val enemyIntentReason: String = "Assessing your active hero's guard"
)

data class WorldState(
    val config: WorldConfig,
    val heroes: List<HeroCharacter>,
    val activeHeroIndex: Int = 0,
    val creatures: List<CreatureEntity> = emptyList(),
    val activeCreatureId: String? = null,
    val partyStance: String = "Guard Leader",
    val inventory: List<ItemEntity> = emptyList(),
    val crystals: List<CrystalItem> = emptyList(),
    val gold: Int = 150,
    val factionFavor: Int = 0,
    val playerX: Int = 8,
    val playerY: Int = 8,
    val overworldReturnX: Int = 8,
    val overworldReturnY: Int = 8,
    val currentDepth: Int = 0, // 0 = Wilderness, 1+ = Dungeon floor
    val deepestDepth: Int = 0,
    val recallBoundDepth: Int = 1,
    val turnCount: Long = 1,
    val weather: WeatherType = WeatherType.CLEAR,
    val monsters: List<MonsterEntity> = emptyList(),
    val groundLoot: List<GroundLoot> = emptyList(),
    val quests: List<QuestEntity> = emptyList(),
    val combatLog: List<CombatLogEntry> = emptyList(),
    val popups: List<FloatingPopup> = emptyList(),
    val battleView: BattleViewState? = null,
    val waystones: List<Pair<Int, Int>> = emptyList(),
    val killsCount: Int = 0,
    val minedCount: Int = 0,
    val tamedCount: Int = 0,
    val forgedCount: Int = 0,
    val questsCompletedCount: Int = 0,
    val isGameOver: Boolean = false,
    val deathSummary: String? = null
) {
    val activeHero: HeroCharacter
        get() = heroes.getOrElse(activeHeroIndex) { heroes.first() }
}
