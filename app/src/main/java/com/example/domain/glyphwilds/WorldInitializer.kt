package com.example.domain.glyphwilds

import kotlin.random.Random

data class HeroDraft(
    val name: String,
    val race: HeroRace,
    val heroClass: HeroClass,
    val birthsign: Birthsign
)

object WorldInitializer {

    fun createHero(draft: HeroDraft, index: Int): HeroCharacter {
        val str = 10 + draft.race.strMod + (if (draft.heroClass == HeroClass.RUNEBLADE || draft.heroClass == HeroClass.ARTIFICER) 2 else 0)
        val intel = 10 + draft.race.intMod + (if (draft.heroClass == HeroClass.CHRONO_SCHOLAR || draft.heroClass == HeroClass.GEOMANCER) 2 else 0)
        val wis = 10 + draft.race.wisMod + (if (draft.heroClass == HeroClass.BEASTWARDEN) 2 else 0)
        val dex = 10 + draft.race.dexMod + (if (draft.heroClass == HeroClass.SHADOWSTALKER) 3 else 0)
        val con = 10 + draft.race.conMod
        val cha = 10 + draft.race.chaMod

        val maxHp = draft.heroClass.baseHp + con * 2 + draft.birthsign.hpBonus
        val maxMp = draft.heroClass.baseMp + intel * 2 + draft.birthsign.mpBonus

        val baseSkills = SkillType.entries.associateWith { 1 }.toMutableMap()
        draft.heroClass.startingSkills.forEach { (k, v) -> baseSkills[k] = v }

        return HeroCharacter(
            id = "hero_${index}_${System.nanoTime()}",
            name = draft.name.ifBlank { "Wanderer ${index + 1}" },
            race = draft.race,
            heroClass = draft.heroClass,
            birthsign = draft.birthsign,
            str = str,
            intel = intel,
            wis = wis,
            dex = dex,
            con = con,
            cha = cha,
            maxHp = maxHp,
            hp = maxHp,
            maxMp = maxMp,
            mp = maxMp,
            skills = baseSkills
        )
    }

    fun createStarterCreature(element: ElementType, rng: Random): CreatureEntity {
        val (species, glyph, evoName, move1, move2) = when (element) {
            ElementType.PYRO -> Tuple5("Emberling", 'e', "Magma Wyrm", CreatureMove("Cinder Bite", ElementType.PYRO, 14, 4, StatusEffect.BURN), CreatureMove("Flame Howl", ElementType.PYRO, 18, 7))
            ElementType.FROST -> Tuple5("Rime Fox", 'c', "Glacier Kitsune", CreatureMove("Frost Fang", ElementType.FROST, 13, 4, StatusEffect.FROST_SLOW), CreatureMove("Hail Veil", ElementType.FROST, 16, 6))
            ElementType.STORM -> Tuple5("Spark Wisp", 'W', "Tempest Djinn", CreatureMove("Volt Pulse", ElementType.STORM, 15, 5, StatusEffect.SHOCKED), CreatureMove("Gale Surge", ElementType.STORM, 18, 7))
            ElementType.GEO -> Tuple5("Obsidian Beetle", 'B', "Titan Scarab", CreatureMove("Crag Slam", ElementType.GEO, 15, 4), CreatureMove("Stone Shell", ElementType.GEO, 10, 5, healsUser = true))
            ElementType.BIO -> Tuple5("Bramble Pup", 'w', "Elder Thornhound", CreatureMove("Briar Snap", ElementType.BIO, 13, 3, StatusEffect.POISON), CreatureMove("Sap Mend", ElementType.BIO, 14, 5, healsUser = true))
            ElementType.SHADOW -> Tuple5("Gloom Hound", 'C', "Umbral Cerberus", CreatureMove("Night Rend", ElementType.SHADOW, 15, 4, StatusEffect.BLEED), CreatureMove("Dusk Gaze", ElementType.SHADOW, 17, 6, StatusEffect.CONFUSED))
            ElementType.ARCANE -> Tuple5("Prism Moth", 'm', "Aether Seraph", CreatureMove("Glyph Beam", ElementType.ARCANE, 15, 5), CreatureMove("Starlight Dust", ElementType.ARCANE, 14, 6, StatusEffect.HASTED))
            ElementType.STEEL -> Tuple5("Clockwork Drake", 'a', "Adamant Leviathan", CreatureMove("Piston Claw", ElementType.STEEL, 16, 4), CreatureMove("Iron Guard", ElementType.STEEL, 12, 5, healsUser = true))
        }
        val temp = CreatureTemperament.entries.random(rng)
        return CreatureEntity(
            id = "cre_${System.nanoTime()}_${rng.nextInt(9999)}",
            speciesId = species.lowercase().replace(" ", "_"),
            speciesName = species,
            nickname = species,
            glyph = glyph,
            primaryElement = element,
            temperament = temp,
            maxHp = (34 * temp.defMult).toInt(),
            hp = (34 * temp.defMult).toInt(),
            maxMp = 24,
            mp = 24,
            attack = (10 * temp.atkMult).toInt(),
            defense = (6 * temp.defMult).toInt(),
            speed = (105 * temp.spdMult).toInt(),
            bond = 25,
            evolvedSpeciesName = evoName,
            moves = listOf(
                move1,
                move2,
                CreatureMove("Tackle", ElementType.STEEL, 10, 0),
                CreatureMove("Resonant Roar", element, 12, 4)
            ),
            passiveTrait = "${temp.label} Instinct"
        )
    }

    private data class Tuple5(
        val a: String,
        val b: Char,
        val c: String,
        val d: CreatureMove,
        val e: CreatureMove
    )

    fun createNewWorld(config: WorldConfig, drafts: List<HeroDraft>): Pair<WorldState, MutableMap<Pair<Int, Int>, ChunkData>> {
        val rng = Random(config.seed)
        val initialInventory = mutableListOf<ItemEntity>()
        val initialCrystals = mutableListOf<CrystalItem>()

        val heroes = drafts.mapIndexed { idx, draft ->
            val hero = createHero(draft, idx)
            val weapon = ItemEntity(
                id = "start_wpn_$idx",
                name = "${draft.heroClass.label}'s Runeblade",
                category = ItemCategory.WEAPON,
                equipSlot = EquipSlot.MAIN_HAND,
                rarity = ItemRarity.FINE,
                glyph = '/',
                colorHex = ItemRarity.FINE.colorHex,
                weight = 3.0f,
                valueGold = 45,
                attackBonus = 7,
                magicBonus = 3,
                enchantCapacity = 35,
                socketCount = 2,
                linkedPairs = 1,
                element = draft.heroClass.primaryElement,
                description = "Balanced starter weapon with 1 linked crystal socket pair (O==O)."
            )
            val armor = ItemEntity(
                id = "start_arm_$idx",
                name = "Outlander Brigandine",
                category = ItemCategory.ARMOR,
                equipSlot = EquipSlot.CHEST,
                rarity = ItemRarity.COMMON,
                glyph = '[',
                colorHex = ItemRarity.COMMON.colorHex,
                weight = 4.5f,
                valueGold = 35,
                defenseBonus = 5,
                enchantCapacity = 30,
                socketCount = 1,
                description = "Sturdy traveling armor."
            )
            val light = ItemEntity(
                id = "start_light_$idx",
                name = "Brass Delver Lantern",
                category = ItemCategory.TOOL,
                equipSlot = EquipSlot.LIGHT,
                rarity = ItemRarity.COMMON,
                glyph = '~',
                colorHex = 0xFFF5A623,
                weight = 1.0f,
                valueGold = 25,
                lightRadius = 7,
                description = "Illuminates 7 tiles through darkness."
            )
            val pick = ItemEntity(
                id = "start_pick_$idx",
                name = "Iron Prospector Pick",
                category = ItemCategory.TOOL,
                equipSlot = EquipSlot.PICKAXE,
                rarity = ItemRarity.COMMON,
                glyph = '\\',
                colorHex = 0xFF94A3B8,
                weight = 3.2f,
                valueGold = 30,
                attackBonus = 3,
                miningPower = 3,
                description = "Mines mineral seams & cavern walls."
            )
            val starterAspect = CrystalAspect.entries.firstOrNull {
                !it.isSupport && it.element == draft.heroClass.primaryElement
            } ?: CrystalAspect.IGNIS
            val starterCrystal = CrystalItem(
                id = "start_cryst_$idx",
                aspect = starterAspect,
                rank = 1,
                currentCap = 0,
                nextRankCap = 100
            )
            val slottedWeapon = weapon.copy(slottedCrystalIds = listOf(starterCrystal.id))
            initialCrystals.add(starterCrystal)
            initialInventory.addAll(listOf(slottedWeapon, armor, light, pick))

            hero.copy(
                equipment = mapOf(
                    EquipSlot.MAIN_HAND to slottedWeapon.id,
                    EquipSlot.CHEST to armor.id,
                    EquipSlot.LIGHT to light.id,
                    EquipSlot.PICKAXE to pick.id
                )
            )
        }

        // Add a bonus Linked Support Crystal & starter consumables
        initialCrystals.add(
            CrystalItem(
                id = "start_support_cryst",
                aspect = CrystalAspect.LINK_ELEMENTAL,
                rank = 1,
                currentCap = 0,
                nextRankCap = 100
            )
        )
        initialInventory.add(
            ItemEntity(
                id = "start_chimes",
                name = "Resonance Chime",
                category = ItemCategory.CONSUMABLE,
                rarity = ItemRarity.FINE,
                glyph = '&',
                colorHex = 0xFFFACC15,
                weight = 0.4f,
                quantity = 5,
                valueGold = 25,
                consumableKind = "RESONANCE_CHIME",
                description = "Use on weakened wild creatures to tame them."
            )
        )
        initialInventory.add(
            ItemEntity(
                id = "start_heals",
                name = "Elixir of Vitality",
                category = ItemCategory.CONSUMABLE,
                rarity = ItemRarity.COMMON,
                glyph = '!',
                colorHex = 0xFFEF4444,
                weight = 0.5f,
                quantity = 3,
                valueGold = 20,
                consumableKind = "HEAL_POTION",
                description = "Restores 45% HP and cures Bleed."
            )
        )
        initialInventory.add(
            ItemEntity(
                id = "start_recall",
                name = "Scroll of Word of Recall",
                category = ItemCategory.CONSUMABLE,
                rarity = ItemRarity.RUNIC,
                glyph = '?',
                colorHex = 0xFFF5A623,
                weight = 0.2f,
                quantity = 2,
                valueGold = 45,
                consumableKind = "SCROLL_RECALL",
                description = "Warps between Wilderness Sanctuary & deepest Dungeon."
            )
        )

        val starterCreatures = mutableListOf<CreatureEntity>()
        if (config.partyArchetype.startsWithCreature) {
            val count = if (config.partyArchetype == PartyArchetype.MIXED_CARAVAN) 2 else 1
            repeat(count) { i ->
                val el = if (i == 0) heroes.first().heroClass.primaryElement else ElementType.entries.random(rng)
                starterCreatures.add(createStarterCreature(el, rng))
            }
        }

        // Generate 3x3 starting chunks around (8,8)
        val chunks = mutableMapOf<Pair<Int, Int>, ChunkData>()
        for (cy in -1..1) {
            for (cx in -1..1) {
                chunks[cx to cy] = ProceduralGen.generateOverworldChunk(config, cx, cy)
            }
        }

        // Spawn initial wild creatures in nearby overworld
        val initialMonsters = mutableListOf<MonsterEntity>()
        repeat(8) {
            val mx = rng.nextInt(-8, 24)
            val my = rng.nextInt(-8, 24)
            if (kotlin.math.abs(mx - 8) > 4 || kotlin.math.abs(my - 8) > 4) {
                val tile = FovAndLighting.getTile(chunks, mx, my)
                if (tile != null && tile.type.walkable) {
                    initialMonsters.add(
                        ProceduralGen.spawnMonster(
                            rng = rng,
                            x = mx,
                            y = my,
                            depth = 0,
                            isBoss = false,
                            isMutant = config.mutantVariants && rng.nextInt(100) < 12,
                            biome = tile.biome
                        )
                    )
                }
            }
        }

        val initialQuests = QuestAndLootGen.generateQuestBoard(rng, partyLevel = 1, deepestDepth = 0)
        val initialState = WorldState(
            config = config,
            heroes = heroes,
            creatures = starterCreatures,
            activeCreatureId = starterCreatures.firstOrNull()?.id,
            inventory = initialInventory,
            crystals = initialCrystals,
            playerX = 8,
            playerY = 9,
            overworldReturnX = 8,
            overworldReturnY = 9,
            monsters = initialMonsters,
            quests = initialQuests,
            waystones = listOf(10 to 8),
            combatLog = listOf(
                CombatLogEntry(1L, 1L, "Welcome to ${config.worldName}! Sanctuary Anvil (&), Shrine (_), and Vault Gate (>) lie nearby.", 0xFFF5A623),
                CombatLogEntry(2L, 1L, "Combat Mode: ${config.combatMode.label} • Wilderness: ${config.wildernessSize.label}", 0xFF38BDF8)
            )
        )

        FovAndLighting.updateVisibility(chunks, initialState.playerX, initialState.playerY, FovAndLighting.calculateLightRadius(initialState))
        return initialState to chunks
    }
}
