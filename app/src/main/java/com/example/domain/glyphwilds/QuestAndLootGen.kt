package com.example.domain.glyphwilds

import kotlin.random.Random

object QuestAndLootGen {

    fun generateQuestBoard(rng: Random, partyLevel: Int, deepestDepth: Int): List<QuestEntity> {
        return List(3) { idx -> generateQuest(rng, partyLevel, deepestDepth, idx) }
    }

    fun generateQuest(rng: Random, partyLevel: Int, deepestDepth: Int, salt: Int = 0): QuestEntity {
        val tierRoll = (partyLevel / 2 + rng.nextInt(0, 3)).coerceIn(0, QuestTier.entries.lastIndex)
        val tier = QuestTier.entries[tierRoll]
        val type = QuestType.entries.random(rng)
        val targetDepth = (deepestDepth + rng.nextInt(1, 3)).coerceAtLeast(1)
        val challenge = if (rng.nextInt(100) < 40) {
            listOf("Speed-Delve Bonus", "No-Tonic Honor", "Elemental Surge").random(rng)
        } else null

        val rewardPool = QuestRewardType.entries.shuffled(rng).take(3)
        val baseGold = (90 * tier.multiplier).toInt()
        val baseXp = (110 * tier.multiplier).toInt()
        val baseCap = (65 * tier.multiplier).toInt()

        val (title, desc, count, label) = when (type) {
            QuestType.BOUNTY_HUNT -> {
                val target = listOf("Vault Overlords", "Mutant Raiders", "Dungeon Stalkers").random(rng)
                val cnt = (2 + tier.ordinal).coerceAtMost(7)
                Quad("Purge $target", "Slay $cnt hostile dungeon foes or vault guardians.", cnt, "Hostiles Slain")
            }
            QuestType.EXTRACTION -> {
                val cnt = (3 + tier.ordinal * 2).coerceAtMost(12)
                Quad("Crystal & Ore Quota", "Mine $cnt mineral or crystal seams across wilds or vaults.", cnt, "Seams Mined")
            }
            QuestType.RELIC_RECOVERY -> {
                Quad("Delve Depth $targetDepth", "Descend into Dungeon Depth $targetDepth and survive its vaults.", 1, "Reach Depth $targetDepth")
            }
            QuestType.CREATURE_RESONANCE -> {
                val cnt = (1 + tier.ordinal / 2).coerceAtMost(4)
                Quad("Elemental Resonance", "Tame $cnt wild creature(s) using Resonance Chimes.", cnt, "Creatures Tamed")
            }
            QuestType.SHRINE_CLEANSING -> {
                val cnt = (1 + tier.ordinal / 2).coerceAtMost(3)
                Quad("Attune Ancient Shrines", "Discover and attune $cnt Elemental Shrine(s) or Waystones.", cnt, "Shrines Attuned")
            }
        }

        return QuestEntity(
            id = "quest_${System.nanoTime()}_$salt",
            title = title,
            tier = tier,
            type = type,
            description = desc,
            challengeModifier = challenge,
            targetCount = count,
            targetDepth = targetDepth,
            targetLabel = label,
            rewardChoices = rewardPool,
            goldBonus = baseGold,
            xpBonus = baseXp,
            capBonus = baseCap
        )
    }

    private data class Quad(val a: String, val b: String, val c: Int, val d: String)

    fun generateLootItem(rng: Random, depth: Int, autoIdentify: Boolean): ItemEntity {
        val roll = rng.nextInt(100)
        return when {
            roll < 28 -> generateEquipment(rng, depth, autoIdentify)
            roll < 56 -> generateConsumable(rng, depth, autoIdentify)
            roll < 74 -> generateCrystalBundle(rng)
            roll < 88 -> generateOreOrReagent(rng, depth)
            else -> generateWandOrTool(rng, depth, autoIdentify)
        }
    }

    fun generateEquipment(rng: Random, depth: Int, autoIdentify: Boolean, minRarity: ItemRarity? = null): ItemEntity {
        val rarityRoll = rng.nextInt(100) + depth * 4
        var rarity = when {
            rarityRoll > 122 -> ItemRarity.ARTIFACT
            rarityRoll > 102 -> ItemRarity.MYTHIC
            rarityRoll > 84 -> ItemRarity.EXOTIC
            rarityRoll > 62 -> ItemRarity.RUNIC
            rarityRoll > 35 -> ItemRarity.FINE
            else -> ItemRarity.COMMON
        }
        if (minRarity != null && rarity.ordinal < minRarity.ordinal) {
            rarity = minRarity
        }

        val slot = listOf(
            EquipSlot.MAIN_HAND, EquipSlot.OFF_HAND, EquipSlot.HELM, EquipSlot.CHEST,
            EquipSlot.CLOAK, EquipSlot.GLOVES, EquipSlot.BOOTS, EquipSlot.RING_1,
            EquipSlot.AMULET, EquipSlot.LIGHT, EquipSlot.PICKAXE
        ).random(rng)

        val baseMat = listOf("Iron", "Steel", "Mithril", "Sunsteel", "Obsidian", "Adamantite")
            .getOrElse((depth / 2 + rarity.ordinal / 2).coerceAtMost(5)) { "Iron" }

        val ego = if (rarity.ordinal >= ItemRarity.RUNIC.ordinal) {
            EgoPower.entries.filter { it != EgoPower.NONE }.random(rng)
        } else EgoPower.NONE

        val isCursed = rarity.ordinal >= ItemRarity.RUNIC.ordinal && rng.nextInt(100) < 15
        val element = if (rarity.ordinal >= ItemRarity.FINE.ordinal) ElementType.entries.random(rng) else null

        val sockets = when (rarity) {
            ItemRarity.COMMON -> if (rng.nextBoolean()) 1 else 0
            ItemRarity.FINE -> rng.nextInt(1, 3)
            ItemRarity.RUNIC -> 2
            ItemRarity.EXOTIC -> 3
            ItemRarity.MYTHIC, ItemRarity.ARTIFACT -> 4
        }
        val linkedPairs = (sockets / 2).coerceAtMost(2)

        val (baseName, glyph, cat, atk, def, mag, light, mine) = when (slot) {
            EquipSlot.MAIN_HAND -> listOf(
                Oct("$baseMat Longblade", '/', ItemCategory.WEAPON, 6 + depth * 2, 0, 1, 0, 0),
                Oct("$baseMat War-Axe", '(', ItemCategory.WEAPON, 8 + depth * 2, 0, 0, 0, 0),
                Oct("$baseMat Runestaff", '|', ItemCategory.WEAPON, 4 + depth, 1, 6 + depth * 2, 0, 0)
            ).random(rng)
            EquipSlot.OFF_HAND -> Oct("$baseMat Kite Shield", ')', ItemCategory.ARMOR, 0, 5 + depth * 2, 0, 0, 0)
            EquipSlot.HELM -> Oct("$baseMat Greathelm", ']', ItemCategory.ARMOR, 0, 3 + depth, 1, 0, 0)
            EquipSlot.CHEST -> Oct("$baseMat Brigandine", '[', ItemCategory.ARMOR, 0, 6 + depth * 2, 0, 0, 0)
            EquipSlot.CLOAK -> Oct("Woven Shadow Cloak", '(', ItemCategory.ARMOR, 0, 2 + depth, 2, 0, 0)
            EquipSlot.GLOVES -> Oct("$baseMat Gauntlets", ']', ItemCategory.ARMOR, 2 + depth / 2, 2 + depth, 0, 0, 0)
            EquipSlot.BOOTS -> Oct("$baseMat Greaves", ']', ItemCategory.ARMOR, 0, 2 + depth, 0, 0, 0)
            EquipSlot.RING_1, EquipSlot.RING_2 -> Oct("Runed Signet Ring", '=', ItemCategory.ARMOR, 1, 1, 3 + depth, 0, 0)
            EquipSlot.AMULET -> Oct("Crystal Talisman", '"', ItemCategory.ARMOR, 0, 2, 4 + depth, 0, 0)
            EquipSlot.LIGHT -> Oct("Aether Lantern", '~', ItemCategory.TOOL, 0, 0, 2, 7 + rarity.ordinal, 0)
            EquipSlot.PICKAXE -> Oct("$baseMat Delver Pick", '\\', ItemCategory.TOOL, 3 + depth, 0, 0, 0, 2 + rarity.ordinal)
        }

        val artifactTitle = if (rarity == ItemRarity.ARTIFACT) {
            listOf("Dawnbreaker", "Starweaver", "Ashfang", "Deepheart", "Chronospire").random(rng) + " $baseName"
        } else if (ego != EgoPower.NONE) {
            "$baseName ${ego.label}"
        } else {
            "${rarity.label} $baseName"
        }

        val unidName = when (cat) {
            ItemCategory.WEAPON -> "Unappraised Weapon"
            ItemCategory.ARMOR -> "Unappraised ${slot.label}"
            else -> "Unappraised Relic"
        }

        val mult = rarity.powerMult
        return ItemEntity(
            id = "eq_${System.nanoTime()}_${rng.nextInt(99999)}",
            name = artifactTitle,
            unidentifiedName = unidName,
            isIdentified = autoIdentify || rarity == ItemRarity.COMMON,
            category = cat,
            equipSlot = slot,
            rarity = rarity,
            glyph = glyph,
            colorHex = rarity.colorHex,
            weight = if (slot == EquipSlot.RING_1 || slot == EquipSlot.AMULET) 0.4f else 3.2f,
            valueGold = (25 * (depth + 1) * mult).toInt(),
            attackBonus = (atk * mult).toInt(),
            defenseBonus = (def * mult).toInt(),
            magicBonus = (mag * mult).toInt(),
            lightRadius = light,
            miningPower = mine,
            enchantCapacity = 25 + rarity.ordinal * 20,
            socketCount = sockets,
            linkedPairs = linkedPairs,
            egoPower = ego,
            element = element,
            isCursed = isCursed,
            description = buildString {
                if (ego != EgoPower.NONE) append("${ego.desc}. ")
                if (sockets > 0) append("Sockets: $sockets ($linkedPairs linked). ")
                if (isCursed) append("Emits a dark binding curse.")
            }
        )
    }

    private data class Oct(
        val name: String,
        val glyph: Char,
        val cat: ItemCategory,
        val atk: Int,
        val def: Int,
        val mag: Int,
        val light: Int,
        val mine: Int
    )

    fun generateConsumable(rng: Random, depth: Int, autoIdentify: Boolean): ItemEntity {
        data class CSpec(val name: String, val unid: String, val glyph: Char, val kind: String, val color: Long, val desc: String)
        val specs = listOf(
            CSpec("Elixir of Vitality", "Crimson Vial", '!', "HEAL_POTION", 0xFFEF4444, "Restores 45% HP and cures Bleed"),
            CSpec("Aether Draught", "Azure Vial", '!', "MANA_POTION", 0xFF38BDF8, "Restores 50% MP"),
            CSpec("Panacea Tonic", "Emerald Vial", '!', "CURE_POTION", 0xFF34D399, "Cures Poison, Burn, Chill & Confusion"),
            CSpec("Crystal Growth Serum", "Iridescent Vial", '!', "CAP_POTION", 0xFFA78BFA, "Grants +75 Crystal AP to all slotted crystals"),
            CSpec("Scroll of Word of Recall", "Rune Parchment", '?', "SCROLL_RECALL", 0xFFF5A623, "Warps between Wilderness & deepest Dungeon"),
            CSpec("Scroll of Identify", "Silver Parchment", '?', "SCROLL_IDENTIFY", 0xFFCBD5E1, "Identifies all unappraised items in your pack"),
            CSpec("Scroll of Remove Curse", "White Parchment", '?', "SCROLL_UNCURSE", 0xFF34D399, "Purifies curses from equipped & carried gear"),
            CSpec("Scroll of Enchant Armament", "Amber Parchment", '?', "SCROLL_ENCHANT", 0xFFF5A623, "Permanently boosts equipped weapon/armor"),
            CSpec("Resonance Chime", "Harmonic Bell", '&', "RESONANCE_CHIME", 0xFFFACC15, "Binds weakened elemental creatures (+Taming bonus)")
        )
        val spec = specs.random(rng)
        return ItemEntity(
            id = "cons_${System.nanoTime()}_${rng.nextInt(99999)}",
            name = spec.name,
            unidentifiedName = spec.unid,
            isIdentified = autoIdentify || spec.kind == "RESONANCE_CHIME" || spec.kind == "HEAL_POTION",
            category = ItemCategory.CONSUMABLE,
            rarity = if (spec.kind == "CAP_POTION" || spec.kind == "SCROLL_ENCHANT") ItemRarity.RUNIC else ItemRarity.COMMON,
            glyph = spec.glyph,
            colorHex = spec.color,
            weight = 0.5f,
            quantity = if (spec.kind == "RESONANCE_CHIME") 2 else 1,
            valueGold = 18 + depth * 6,
            consumableKind = spec.kind,
            description = spec.desc
        )
    }

    fun generateWandOrTool(rng: Random, depth: Int, autoIdentify: Boolean): ItemEntity {
        val kinds = listOf(
            Triple("Wand of Digging", "WAND_DIG", "Carves rock walls and mineral veins at range"),
            Triple("Staff of Phase Door", "WAND_PHASE", "Teleports party short distances out of danger"),
            Triple("Wand of Polymorph", "WAND_POLY", "Transmutes hostile monster into another species")
        )
        val (name, kind, desc) = kinds.random(rng)
        return ItemEntity(
            id = "tool_${System.nanoTime()}_${rng.nextInt(99999)}",
            name = name,
            unidentifiedName = "Carved Ash Wand",
            isIdentified = autoIdentify,
            category = ItemCategory.TOOL,
            rarity = ItemRarity.FINE,
            glyph = '-',
            colorHex = 0xFFA78BFA,
            weight = 1.1f,
            valueGold = 45 + depth * 10,
            consumableKind = kind,
            description = desc
        )
    }

    fun generateOreOrReagent(rng: Random, depth: Int): ItemEntity {
        val isOre = rng.nextBoolean()
        if (isOre) {
            val tiers = listOf(
                Triple("Copper Ore", 0xFFD97706, 12),
                Triple("Iron Ore", 0xFF94A3B8, 18),
                Triple("Silver Ore", 0xFFE2E8F0, 28),
                Triple("Mithril Ore", 0xFF38BDF8, 45),
                Triple("Sunsteel Ingot", 0xFFF5A623, 65),
                Triple("Void-Obsidian", 0xFFA78BFA, 85),
                Triple("Adamantite Ore", 0xFF34D399, 120)
            )
            val idx = rng.nextInt(0, (2 + depth).coerceAtMost(tiers.size))
            val (name, col, valG) = tiers[idx]
            return ItemEntity(
                id = "ore_${System.nanoTime()}_${rng.nextInt(99999)}",
                name = name,
                category = ItemCategory.ORE,
                rarity = if (idx >= 4) ItemRarity.RUNIC else ItemRarity.COMMON,
                glyph = '*',
                colorHex = col,
                weight = 1.4f,
                quantity = rng.nextInt(1, 3),
                valueGold = valG,
                description = "Smelt & forge into superior weapons, armor, or tools."
            )
        } else {
            val herbs = listOf("Sunleaf Herb", "Frostcap Shroom", "Aether Essence", "Drakeling Scale", "Wild Berry Meat")
            val name = herbs.random(rng)
            return ItemEntity(
                id = "reag_${System.nanoTime()}_${rng.nextInt(99999)}",
                name = name,
                category = ItemCategory.REAGENT,
                rarity = ItemRarity.COMMON,
                glyph = ',',
                colorHex = 0xFF34D399,
                weight = 0.3f,
                quantity = rng.nextInt(1, 3),
                valueGold = 14 + depth * 3,
                description = "Used in Alchemy brewing, Camp Cooking, or Enchanting catalysis."
            )
        }
    }

    private fun generateCrystalBundle(rng: Random): ItemEntity {
        val aspect = CrystalAspect.entries.random(rng)
        return ItemEntity(
            id = "cryst_pack_${System.nanoTime()}_${rng.nextInt(99999)}",
            name = "Unbound ${aspect.label}",
            category = ItemCategory.CRYSTAL,
            rarity = if (aspect.isSupport) ItemRarity.EXOTIC else ItemRarity.RUNIC,
            glyph = '*',
            colorHex = aspect.colorHex,
            weight = 0.2f,
            valueGold = 55,
            consumableKind = "BIND_CRYSTAL:${aspect.name}",
            description = "Tap to attune this ${aspect.label} into your Crystal Pouch."
        )
    }
}
