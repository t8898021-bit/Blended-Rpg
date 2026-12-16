package com.example.domain.glyphwilds

import com.example.data.local.AdvisorPersona
import com.example.data.local.AiFeedVerbosity
import kotlin.math.max
import kotlin.math.roundToInt

data class OracleAlertBadge(
    val id: String,
    val label: String,
    val colorHex: Long,
    val topicKey: String
)

data class OracleBriefing(
    val personaName: String,
    val personaRole: String,
    val headline: String,
    val immersiveVoice: String,
    val telemetryLines: List<String>,
    val recommendedAction: String,
    val alerts: List<OracleAlertBadge>
)

object GlyphOracleEngine {

    fun computeHudAlerts(state: WorldState, chunks: Map<Pair<Int, Int>, ChunkData>): List<OracleAlertBadge> {
        val alerts = mutableListOf<OracleAlertBadge>()
        val hero = state.activeHero
        if (hero.hp <= hero.maxHp * 0.35f) {
            alerts.add(OracleAlertBadge("low_hp", "! Low HP (${hero.hp}/${hero.maxHp})", 0xFFEF4444, "SITUATION"))
        }
        val nearest = state.monsters
            .filter { FovAndLighting.distance(state.playerX, state.playerY, it.x, it.y) <= 6 }
            .minByOrNull { FovAndLighting.distance(state.playerX, state.playerY, it.x, it.y) }

        if (nearest != null) {
            val bestEl = bestCounterElement(state, nearest)
            if (bestEl != null) {
                alerts.add(OracleAlertBadge("counter", "1.8x ${bestEl.shortTag} vs ${nearest.glyph}", bestEl.glyphColorHex, "THREAT"))
            }
            if (nearest.isTamable && (nearest.hp.toFloat() / max(1, nearest.maxHp)) <= 0.5f) {
                val chance = estimateTameChance(state, nearest)
                alerts.add(OracleAlertBadge("tame", "Tame ${nearest.glyph}: $chance%", 0xFFFACC15, "THREAT"))
            }
        }
        if (state.quests.any { it.isCompleted && !it.isClaimed }) {
            alerts.add(OracleAlertBadge("quest", "Quest Reward Ready!", 0xFF34D399, "QUESTS"))
        }
        val nearMaster = state.crystals.firstOrNull { it.rank == 4 && it.currentCap >= it.nextRankCap * 0.7f }
        if (nearMaster != null) {
            alerts.add(OracleAlertBadge("cryst", "${nearMaster.aspect.label} Near Master!", nearMaster.aspect.colorHex, "CRYSTALS"))
        }
        val curTile = FovAndLighting.getTile(chunks, state.playerX, state.playerY)
        if (curTile?.type == TileType.DUNGEON_GATE || curTile?.type == TileType.STAIRS_DOWN) {
            alerts.add(OracleAlertBadge("stairs", "Vault Stairs (>)", 0xFFF5A623, "SITUATION"))
        }
        return alerts.take(4)
    }

    fun buildBriefing(
        state: WorldState,
        chunks: Map<Pair<Int, Int>, ChunkData>,
        persona: AdvisorPersona,
        verbosity: AiFeedVerbosity,
        topic: String = "SITUATION"
    ): OracleBriefing {
        return when (topic) {
            "THREAT" -> buildThreatBriefing(state, persona, verbosity)
            "CRYSTALS" -> buildCrystalEnchantBriefing(state, persona, verbosity)
            "RECIPES" -> buildCraftingBriefing(state, persona)
            else -> buildSituationBriefing(state, chunks, persona, verbosity)
        }
    }

    private fun buildSituationBriefing(
        state: WorldState,
        chunks: Map<Pair<Int, Int>, ChunkData>,
        persona: AdvisorPersona,
        verbosity: AiFeedVerbosity
    ): OracleBriefing {
        val hero = state.activeHero
        val carry = state.inventory.sumOf { (it.weight * it.quantity).toDouble() }.toFloat()
        val maxCarry = hero.maxCarryCapacity()
        val nearbyMonsters = state.monsters.filter { FovAndLighting.distance(state.playerX, state.playerY, it.x, it.y) <= 6 }
        val tile = FovAndLighting.getTile(chunks, state.playerX, state.playerY)
        val lightRadius = FovAndLighting.calculateLightRadius(state)

        val dangerScore = nearbyMonsters.sumOf { it.level * if (it.isBoss) 3 else 1 }
        val dangerLabel = when {
            dangerScore == 0 -> "Calm"
            dangerScore <= 4 -> "Moderate"
            dangerScore <= 10 -> "High Risk"
            else -> "Lethal"
        }

        val narrative = when (persona) {
            AdvisorPersona.ARCHIVIST_VAELEN ->
                "\"The ink of your chronicle holds steady in ${tile?.biome?.label ?: "these stones"}. Keep your lantern trimmed ($lightRadius-tile aura) and watch for hidden seams.\""
            AdvisorPersona.TACTICIAN_KORR ->
                "\"Sector danger reads $dangerLabel ($dangerScore threat). ${if (carry > maxCarry) "You're over-encumbered—drop dead weight!" else "Stance & speed energy are solid."}\""
            AdvisorPersona.BEAST_SPEAKER_LYRA ->
                "\"I feel ${nearbyMonsters.count { it.isTamable }} untamed resonance(s) nearby. Weaken wild beasts below 45% HP before sounding your Chime.\""
            AdvisorPersona.UNIFIED_ORACLE ->
                "\"All threads converge at ${if (state.currentDepth == 0) "Wilderness" else "Depth ${state.currentDepth}"}: danger is $dangerLabel, weather is ${state.weather.label}, and ${state.crystals.size} crystal(s) resonate.\""
        }

        val telemetry = buildList {
            add("Zone: ${if (state.currentDepth == 0) tile?.biome?.label ?: "Wilderness" else "Vault Depth ${state.currentDepth}"} • Weather: ${state.weather.label}")
            add("Active Leader: ${hero.name} (HP ${hero.hp}/${hero.maxHp}, MP ${hero.mp}/${hero.maxMp}, Spd ${hero.effectiveSpeed(carry, maxCarry)})")
            add("FOV Light Radius: $lightRadius tiles • Encumbrance: ${carry.toInt()}/${maxCarry.toInt()} wt")
            add("Nearby Threats: ${nearbyMonsters.size} • Active Quests: ${state.quests.count { !it.isClaimed }} (${state.quests.count { it.isCompleted && !it.isClaimed }} ready)")
            if (verbosity != AiFeedVerbosity.TELEMETRY) {
                state.weather.favoredElement?.let { el ->
                    add("Weather Synergy: ${state.weather.label} empowers ${el.label} abilities (+20%).")
                }
            }
        }

        val rec = when {
            hero.hp <= hero.maxHp * 0.35f -> "Priority: Drink Vitality Elixir, cast Vita Mend, or step onto a Campfire."
            state.quests.any { it.isCompleted && !it.isClaimed } -> "Priority: Open Quests tab to claim your completed tier reward package!"
            nearbyMonsters.isNotEmpty() -> {
                val n = nearbyMonsters.minBy { FovAndLighting.distance(state.playerX, state.playerY, it.x, it.y) }
                val bestEl = bestCounterElement(state, n)
                "Engage ${n.name} (${n.lastIntentLabel}) using ${bestEl?.label ?: "physical"} attacks."
            }
            tile?.type == TileType.ORE_VEIN || tile?.type == TileType.CRYSTAL_VEIN -> "Mine adjacent seam to harvest ores or raw crystals."
            else -> "Explore outward, mine crystal seams (*), or descend Dungeon Gates (>)."
        }

        return OracleBriefing(
            personaName = persona.label,
            personaRole = persona.roleTitle,
            headline = "Expedition Tactical Briefing ($dangerLabel)",
            immersiveVoice = narrative,
            telemetryLines = telemetry,
            recommendedAction = rec,
            alerts = computeHudAlerts(state, chunks)
        )
    }

    private fun buildThreatBriefing(
        state: WorldState,
        persona: AdvisorPersona,
        verbosity: AiFeedVerbosity
    ): OracleBriefing {
        val nearest = state.monsters
            .minByOrNull { FovAndLighting.distance(state.playerX, state.playerY, it.x, it.y) }
        if (nearest == null) {
            return OracleBriefing(
                personaName = persona.label,
                personaRole = persona.roleTitle,
                headline = "No Hostile Signatures in Range",
                immersiveVoice = "\"The horizon is quiet for now. A prime moment to smith gear, brew tonics, or slot crystals.\"",
                telemetryLines = listOf("0 active threats tracked on this floor/region."),
                recommendedAction = "Advance deeper or inspect your Pack & Crystals.",
                alerts = emptyList()
            )
        }

        val dist = FovAndLighting.distance(state.playerX, state.playerY, nearest.x, nearest.y)
        val weaknesses = ElementType.entries.filter { it.effectivenessAgainst(nearest.element) >= 1.5f }
        val resistances = ElementType.entries.filter { it.effectivenessAgainst(nearest.element) <= 0.7f }
        val tamePct = if (nearest.isTamable) estimateTameChance(state, nearest) else 0

        val narrative = when (persona) {
            AdvisorPersona.BEAST_SPEAKER_LYRA ->
                "\"${nearest.name} pulses with ${nearest.element.label} energy. ${if (nearest.isTamable) "Current Resonance Bind odds: $tamePct%." else "Its boss aura resists taming!"}\""
            AdvisorPersona.TACTICIAN_KORR ->
                "\"Target locked at range $dist. AI reads '${nearest.lastIntentLabel}' (${nearest.intentReason}). Strike its ${weaknesses.firstOrNull()?.label ?: "flank"}!\""
            else ->
                "\"${nearest.name} (${nearest.element.label} Lv.${nearest.level}) stands $dist tiles away. Watch its ${nearest.lastIntentLabel} intent.\""
        }

        val lines = buildList {
            add("Target: ${nearest.name} [${nearest.glyph}] • Lv.${nearest.level} ${nearest.element.label}")
            add("Vitals: HP ${nearest.hp}/${nearest.maxHp} • ATK ${nearest.attack} • DEF ${nearest.defense} • SPD ${nearest.speed}")
            add("AI Intent: ${nearest.lastIntentLabel} — ${nearest.intentReason}")
            add("Weak To (1.8×): ${weaknesses.joinToString(", ") { it.label }.ifEmpty { "None" }}")
            add("Resists (0.6×): ${resistances.joinToString(", ") { it.label }.ifEmpty { "None" }}")
            if (nearest.isTamable) add("Resonance Taming Chance: $tamePct% (improves as HP drops)")
        }

        val rec = if (nearest.isTamable && tamePct >= 65) {
            "Use Resonance Chime (&) now for a $tamePct% capture!"
        } else if (weaknesses.isNotEmpty()) {
            "Strike with ${weaknesses.first().label} crystal spells or companion moves for 1.8× damage!"
        } else {
            "Exchange strikes while guarding HP above 35%."
        }

        return OracleBriefing(
            personaName = persona.label,
            personaRole = persona.roleTitle,
            headline = "Threat Analysis: ${nearest.name}",
            immersiveVoice = if (verbosity == AiFeedVerbosity.TELEMETRY) "Target telemetry locked." else narrative,
            telemetryLines = lines,
            recommendedAction = rec,
            alerts = emptyList()
        )
    }

    private fun buildCrystalEnchantBriefing(
        state: WorldState,
        persona: AdvisorPersona,
        verbosity: AiFeedVerbosity
    ): OracleBriefing {
        val hero = state.activeHero
        val enchSkill = hero.skills[SkillType.ENCHANTING] ?: 1
        val slottedIds = state.inventory.flatMap { it.slottedCrystalIds }.toSet()
        val unslotted = state.crystals.filter { it.id !in slottedIds }
        val topCrystal = state.crystals.maxByOrNull { it.rank * 1000 + it.currentCap }
        val weapon = state.inventory.firstOrNull { it.id == hero.equipment[EquipSlot.MAIN_HAND] }
        val maxCap = if (weapon != null && topCrystal != null) {
            val raceMult = if (hero.race == HeroRace.CLOCKWORK) 1.35f else 1.0f
            ((weapon.enchantCapacity + enchSkill * 6) * topCrystal.potencyMultiplier * raceMult).roundToInt()
        } else 0

        val lines = buildList {
            add("Total Crystals: ${state.crystals.size} (${slottedIds.size} slotted, ${unslotted.size} idle in pouch)")
            if (topCrystal != null) {
                add("Strongest Crystal: ${topCrystal.aspect.label} Rank ${topCrystal.rank}/5 (${topCrystal.currentCap}/${topCrystal.nextRankCap} CAP)")
            }
            if (weapon != null) {
                add("Weapon '${weapon.name}': ${weapon.slottedCrystalIds.size}/${weapon.socketCount} sockets • ${weapon.linkedPairs} linked pair(s)")
                add("Max Morrowind Enchant Budget on Weapon: $maxCap pts (Enchanting Lv.$enchSkill)")
            }
            add("Synergy Tip: Pair 'All-Target Support' + 'Vita' in linked sockets for party healing, or 'Elemental-Link' + 'Ignis/Fulmen' for elemental strikes.")
        }

        return OracleBriefing(
            personaName = persona.label,
            personaRole = persona.roleTitle,
            headline = "Crystal Growth & Enchanting Planner",
            immersiveVoice = if (verbosity == AiFeedVerbosity.TELEMETRY) {
                "Crystal & enchant budget computed."
            } else {
                "\"Remember: GlyphWilds crystals bind no souls—they awaken purely through CAP earned in battle and mining, splitting a Rank 1 twin upon reaching Rank 5 Master.\""
            },
            telemetryLines = lines,
            recommendedAction = if (unslotted.isNotEmpty()) {
                "Slot ${unslotted.first().aspect.label} into open gear sockets so it gains CAP!"
            } else {
                "Keep fighting & mining to push crystals toward Rank 5 Master Split!"
            },
            alerts = emptyList()
        )
    }

    private fun buildCraftingBriefing(state: WorldState, persona: AdvisorPersona): OracleBriefing {
        val hero = state.activeHero
        val smithLv = hero.skills[SkillType.SMITHING] ?: 1
        val ores = state.inventory.filter { it.category == ItemCategory.ORE }
        val reagents = state.inventory.filter { it.category == ItemCategory.REAGENT }.sumOf { it.quantity }
        val craftable = CraftingAndCrystals.smithingRecipes.filter { rec ->
            smithLv >= rec.requiredSkill && ores.filter { it.name == rec.requiredOreName }.sumOf { it.quantity } >= rec.oreQty
        }

        val lines = listOf(
            "Smithing Lv.$smithLv • Alchemy Lv.${hero.skills[SkillType.ALCHEMY] ?: 1} • Mining Lv.${hero.skills[SkillType.MINING] ?: 1}",
            "Ores Held: ${ores.joinToString { "${it.quantity}× ${it.name}" }.ifEmpty { "None — mine '*' veins!" }}",
            "Herbs & Reagents: $reagents (2 needed per Elixir or Camp Meal)",
            "Ready to Forge Now: ${craftable.joinToString { it.name }.ifEmpty { "Gather more ore or raise Smithing" }}"
        )

        return OracleBriefing(
            personaName = persona.label,
            personaRole = persona.roleTitle,
            headline = "Forge, Alchemy & Campfire Ledger",
            immersiveVoice = "\"Every swing of your hammer and pick sharpens your craft—Morrowind-style learn-by-doing rewards persistence.\"",
            telemetryLines = lines,
            recommendedAction = if (craftable.isNotEmpty()) "Open Forge tab to craft ${craftable.first().name}!" else "Mine mineral seams (*) and gather herbs.",
            alerts = emptyList()
        )
    }

    fun answerOfflineQuery(state: WorldState, rawQuery: String, persona: AdvisorPersona): String {
        val q = rawQuery.trim().lowercase()
        if (q.isBlank()) return "Ask me about crystals, enchanting, taming, combat weaknesses, mining, curses, recall, quests, or permadeath."
        return when {
            "crystal" in q || "cap" in q || "ff7" in q || "split" in q || "socket" in q ->
                "[${persona.label}] Crystals level from Rank 1 to Rank 5 (Master) as you earn CAP from kills, mining crystal seams, and shrines—zero souls needed! Slot them into gear (especially linked O==O pairs) so they gain CAP. At Rank 5, a crystal automatically births a fresh Rank 1 duplicate."
            "enchant" in q || "morrowind" in q || "soul" in q ->
                "[${persona.label}] To enchant Morrowind-style without souls: open Crystals & Enchant, pick a gear item and a leveled Elemental Crystal, name your enchantment, and choose Constant Effect, Cast on Strike, or Cast on Use. Higher Crystal Rank & Enchanting skill raise your max capacity."
            "tame" in q || "creature" in q || "evolv" in q || "pet" in q || "pokemon" in q ->
                "[${persona.label}] Weaken wild creatures below 45% HP, exploit their 1.8× elemental weakness, and use a Resonance Chime (&). Once tamed, fight together or feed a Rank 2+ Crystal in Squad tab to trigger Crystal Evolution!"
            "curse" in q || "identif" in q || "recall" in q ->
                "[${persona.label}] Classic scrolls: 'Word of Recall' warps between Sanctuary Outpost and your deepest dungeon depth; 'Remove Curse' purifies sticky cursed gear; 'Identify' reveals hidden Ego Powers and stats."
            "mine" in q || "ore" in q || "craft" in q || "smith" in q || "cook" in q || "meal" in q ->
                "[${persona.label}] Bump into '*' seams or tap Mine/Dig to harvest 7 ore tiers and raw crystals. Use 2+ ores in Forge to smith socketed gear, or 2 reagents to brew Vitality/CAP elixirs or cook Camp Meals."
            "quest" in q || "reward" in q ->
                "[${persona.label}] Procedural Tier I–V quests track kills, mining, taming, depths, and shrines automatically. Once complete, open Quests to pick your preferred reward crate (Gold, Runic Gear, Linked Crystals, Creature Eggs, Skill Tomes, or Sanctuary Blessings)."
            "permadeath" in q || "die" in q || "death" in q || "save" in q ->
                "[${persona.label}] Your world uses ${state.config.permadeathMode.label}. In Classic Permadeath, a party wipe clears the active save and permanently inscribes your run in the Hall of Fallen Legends."
            else -> {
                val nearest = state.monsters.minByOrNull { FovAndLighting.distance(state.playerX, state.playerY, it.x, it.y) }
                val hint = if (nearest != null) {
                    val weak = ElementType.entries.firstOrNull { it.effectivenessAgainst(nearest.element) >= 1.5f }
                    "Nearest threat: ${nearest.name} (${nearest.element.label}), weak to ${weak?.label ?: "balanced strikes"}, intent: ${nearest.lastIntentLabel}."
                } else "No immediate threats nearby."
                "[${persona.label}] $hint Ask about crystals, enchanting, taming, mining, curses, recall, or quests for detailed breakdowns."
            }
        }
    }

    fun bestCounterElement(state: WorldState, monster: MonsterEntity): ElementType? {
        val playerElements = buildSet {
            state.crystals.filter { !it.aspect.isSupport }.mapNotNullTo(this) { it.aspect.element }
            state.creatures.mapTo(this) { it.primaryElement }
            add(state.activeHero.heroClass.primaryElement)
        }
        return playerElements.firstOrNull { it.effectivenessAgainst(monster.element) >= 1.5f }
    }

    fun estimateTameChance(state: WorldState, target: MonsterEntity): Int {
        val hero = state.activeHero
        val tameSkill = hero.skills[SkillType.BEAST_TAMING] ?: 1
        val hpRatio = target.hp.toFloat() / max(1, target.maxHp).toFloat()
        return (85 - hpRatio * 65 + tameSkill * 5 + if (hero.birthsign == Birthsign.THE_SHEPHERD) 15 else 0)
            .toInt()
            .coerceIn(15, 95)
    }
}
