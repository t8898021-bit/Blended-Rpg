package com.example.domain.glyphwilds

import com.example.data.local.AiFeedVerbosity
import com.example.data.local.CompanionAutonomy
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

object CombatAndTurnEngine {

    data class TurnOutcome(
        val state: WorldState,
        val zoneChangedToDepth: Int? = null,
        val newFloorChunks: MutableMap<Pair<Int, Int>, ChunkData>? = null,
        val newlyDiscoveredCodex: List<MonsterEntity> = emptyList(),
        val triggeredPermadeath: Boolean = false
    )

    fun ensureChunksAround(
        config: WorldConfig,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        depth: Int,
        px: Int,
        py: Int
    ) {
        if (depth > 0) return
        val pcx = ProceduralGen.chunkCoord(px)
        val pcy = ProceduralGen.chunkCoord(py)
        for (cy in (pcy - 1)..(pcy + 1)) {
            for (cx in (pcx - 1)..(pcx + 1)) {
                if ((cx to cy) !in chunks) {
                    chunks[cx to cy] = ProceduralGen.generateOverworldChunk(config, cx, cy)
                }
            }
        }
    }

    fun stepOrAct(
        currentState: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        dx: Int,
        dy: Int,
        companionAutonomy: CompanionAutonomy = CompanionAutonomy.SMART_ASSIST,
        aiVerbosity: AiFeedVerbosity = AiFeedVerbosity.BLENDED
    ): TurnOutcome {
        if (currentState.isGameOver) return TurnOutcome(currentState)
        if (currentState.battleView != null) return TurnOutcome(currentState)

        var state = currentState.copy(popups = emptyList())
        val rng = Random(state.config.seed xor state.turnCount)

        if (dx == 0 && dy == 0) {
            // Wait / Rest slightly
            state = appendLog(state, "You hold position and observe your surroundings.", 0xFF94A3B8)
            return advanceWorldTurn(state, chunks, rng, companionAutonomy = companionAutonomy, aiVerbosity = aiVerbosity)
        }

        val targetX = state.playerX + dx
        val targetY = state.playerY + dy
        ensureChunksAround(state.config, chunks, state.currentDepth, targetX, targetY)

        // Check if monster occupies target tile
        val monster = state.monsters.firstOrNull { it.x == targetX && it.y == targetY }
        if (monster != null) {
            return if (state.config.combatMode == CombatMode.BATTLE_VIEW) {
                val (intentLbl, intentWhy) = predictMonsterIntent(monster, state, 1)
                val taggedMonster = monster.copy(lastIntentLabel = intentLbl, intentReason = intentWhy)
                val battle = BattleViewState(
                    enemies = listOf(taggedMonster),
                    lastActionLog = "Encountered ${monster.name} (${monster.element.label} Lv.${monster.level})!",
                    enemyIntentLabel = intentLbl,
                    enemyIntentReason = intentWhy
                )
                TurnOutcome(
                    state = appendLog(state.copy(battleView = battle), "Engaged ${monster.name} in Tactical Battle-View!", 0xFFEF4444),
                    newlyDiscoveredCodex = listOf(taggedMonster)
                )
            } else {
                val (afterHit, deadMonster) = performGridHeroAttack(state, monster, rng)
                val finalState = if (deadMonster != null) {
                    handleMonsterDefeated(afterHit, deadMonster, rng)
                } else {
                    afterHit
                }
                advanceWorldTurn(finalState, chunks, rng, discovered = listOf(monster), companionAutonomy = companionAutonomy, aiVerbosity = aiVerbosity)
            }
        }

        val targetTile = FovAndLighting.getTile(chunks, targetX, targetY)
            ?: return TurnOutcome(appendLog(state, "An impassable void blocks the edge of the world.", 0xFF94A3B8))

        // Secret door discovery on bump
        if (targetTile.type == TileType.SECRET_DOOR) {
            FovAndLighting.setTile(chunks, targetTile.copy(type = TileType.OPEN_DOOR))
            val (updHero, leveled) = CraftingAndCrystals.gainSkillXp(state.activeHero, SkillType.PERCEPTION, 28)
            state = updateActiveHero(state, updHero)
            state = appendLog(state, "You discovered a hidden Secret Door!${if (leveled) " Perception leveled up!" else ""}", 0xFFF5A623)
            FovAndLighting.updateVisibility(chunks, state.playerX, state.playerY, FovAndLighting.calculateLightRadius(state))
            return advanceWorldTurn(state, chunks, rng)
        }

        // Bump-to-mine Ore/Crystal Vein!
        if (targetTile.type == TileType.ORE_VEIN || targetTile.type == TileType.CRYSTAL_VEIN) {
            state = mineTile(state, chunks, targetTile, rng)
            return advanceWorldTurn(state, chunks, rng)
        }

        if (!targetTile.type.walkable) {
            state = appendLog(state, "Blocked by ${targetTile.type.label}. (Use Mine/Dig action to carve stone)", 0xFF94A3B8)
            return TurnOutcome(state)
        }

        // Move player
        state = state.copy(playerX = targetX, playerY = targetY)
        ensureChunksAround(state.config, chunks, state.currentDepth, targetX, targetY)

        // Pick up ground loot automatically
        val lootHere = state.groundLoot.filter { it.x == targetX && it.y == targetY }
        if (lootHere.isNotEmpty()) {
            val addedItems = lootHere.mapNotNull { it.item }
            val goldGain = lootHere.sumOf { it.goldAmount }
            state = state.copy(
                inventory = state.inventory + addedItems,
                gold = state.gold + goldGain,
                groundLoot = state.groundLoot.filterNot { it.x == targetX && it.y == targetY }
            )
            addedItems.forEach { item ->
                state = appendLog(state, "Picked up ${item.displayName()}.", item.colorHex)
            }
            if (goldGain > 0) state = appendLog(state, "Collected $goldGain Gold.", 0xFFFACC15)
        }

        // Handle tile hazards or interactive notifications
        state = processStepTileEffects(state, chunks, targetTile, rng)
        FovAndLighting.updateVisibility(chunks, state.playerX, state.playerY, FovAndLighting.calculateLightRadius(state))

        return advanceWorldTurn(state, chunks, rng)
    }

    private fun processStepTileEffects(
        initialState: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        tile: MapTile,
        rng: Random
    ): WorldState {
        var state = initialState
        when (tile.type) {
            TileType.TRAP -> if (!tile.trapDisarmed && !tile.trapTriggered) {
                val trapSkill = state.activeHero.skills[SkillType.TRAPCRAFT] ?: 1
                val hasFeather = hasEgoPower(state, EgoPower.FREE_ACTION)
                if (hasFeather || rng.nextInt(100) < 25 + trapSkill * 6) {
                    FovAndLighting.setTile(chunks, tile.copy(trapDisarmed = true, type = TileType.FLOOR))
                    val (uh, _) = CraftingAndCrystals.gainSkillXp(state.activeHero, SkillType.TRAPCRAFT, 25)
                    state = updateActiveHero(state, uh)
                    state = appendLog(state, "Deftly disarmed a hidden snare!", 0xFF34D399)
                } else {
                    val dmg = (6 + state.currentDepth * 3).coerceAtLeast(5)
                    FovAndLighting.setTile(chunks, tile.copy(trapTriggered = true, type = TileType.FLOOR))
                    val h = state.activeHero
                    val nh = h.copy(
                        hp = (h.hp - dmg).coerceAtLeast(0),
                        statuses = (h.statuses + StatusEffect.POISON).distinct(),
                        statusDurations = h.statusDurations + (StatusEffect.POISON to 5)
                    )
                    state = updateActiveHero(state, nh)
                    state = addPopup(state, tile.x, tile.y, "-$dmg TRAP!", 0xFFEF4444)
                    state = appendLog(state, "Triggered a Poison Dart Trap for $dmg damage!", 0xFFEF4444)
                }
            }
            TileType.CHEST -> {
                FovAndLighting.setTile(chunks, tile.copy(type = TileType.FLOOR))
                val autoId = state.config.identificationMode == IdentificationMode.AUTO_APPRAISE
                val loot = QuestAndLootGen.generateLootItem(rng, state.currentDepth + 1, autoId)
                val bonusGold = rng.nextInt(25, 70) + state.currentDepth * 15
                state = state.copy(inventory = state.inventory + loot, gold = state.gold + bonusGold)
                state = addPopup(state, tile.x, tile.y, "+${loot.name}", loot.colorHex)
                state = appendLog(state, "Opened Chest: found ${loot.displayName()} & $bonusGold Gold!", 0xFFFACC15)
            }
            TileType.LAVA -> {
                val dmg = 8
                val nh = state.activeHero.copy(hp = (state.activeHero.hp - dmg).coerceAtLeast(0))
                state = updateActiveHero(state, nh)
                state = appendLog(state, "Molten lava sears you for $dmg Pyro damage!", 0xFFEF4444)
            }
            TileType.ACID -> {
                val dmg = 6
                val nh = state.activeHero.copy(hp = (state.activeHero.hp - dmg).coerceAtLeast(0))
                state = updateActiveHero(state, nh)
                state = appendLog(state, "Caustic mire burns you for $dmg damage!", 0xFF34D399)
            }
            TileType.WAYSTONE -> {
                val coord = tile.x to tile.y
                if (state.currentDepth == 0 && coord !in state.waystones) {
                    state = state.copy(waystones = state.waystones + coord)
                    state = progressQuests(state, QuestType.SHRINE_CLEANSING, 1)
                    state = appendLog(state, "Attuned new Recall Waystone at (${tile.x}, ${tile.y})!", 0xFF38BDF8)
                }
            }
            TileType.OUTPOST_ANVIL -> {
                state = appendLog(state, "Entered Sanctuary Outpost (&). Open Forge/Quests to craft & claim bounties.", 0xFFF5A623)
            }
            TileType.DUNGEON_GATE, TileType.STAIRS_DOWN -> {
                state = appendLog(state, "Standing on ${tile.type.label} (>). Tap 'Descend' in the action strip.", 0xFFF5A623)
            }
            TileType.STAIRS_UP -> {
                state = appendLog(state, "Standing on Stairs Up (<). Tap 'Ascend' in the action strip.", 0xFF38BDF8)
            }
            else -> Unit
        }
        return state
    }

    fun mineAdjacentOrHere(
        currentState: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        companionAutonomy: CompanionAutonomy = CompanionAutonomy.SMART_ASSIST,
        aiVerbosity: AiFeedVerbosity = AiFeedVerbosity.BLENDED
    ): TurnOutcome {
        val rng = Random(currentState.config.seed xor currentState.turnCount)
        val dirs = listOf(0 to -1, 1 to 0, 0 to 1, -1 to 0, -1 to -1, 1 to -1, -1 to 1, 1 to 1)
        for ((dx, dy) in dirs) {
            val t = FovAndLighting.getTile(chunks, currentState.playerX + dx, currentState.playerY + dy)
            if (t != null && (t.type == TileType.ORE_VEIN || t.type == TileType.CRYSTAL_VEIN || t.type == TileType.WALL)) {
                val afterMine = mineTile(currentState, chunks, t, rng)
                FovAndLighting.updateVisibility(chunks, afterMine.playerX, afterMine.playerY, FovAndLighting.calculateLightRadius(afterMine))
                return advanceWorldTurn(afterMine, chunks, rng, companionAutonomy = companionAutonomy, aiVerbosity = aiVerbosity)
            }
        }
        return TurnOutcome(appendLog(currentState, "No adjacent mineral seam or rock wall to mine.", 0xFF94A3B8))
    }

    private fun mineTile(
        initialState: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        tile: MapTile,
        rng: Random
    ): WorldState {
        var state = initialState
        val hero = state.activeHero
        val pickId = hero.equipment[EquipSlot.PICKAXE]
        val pickPower = state.inventory.firstOrNull { it.id == pickId }?.miningPower ?: 1
        val mineSkill = hero.skills[SkillType.MINING] ?: 1

        FovAndLighting.setTile(chunks, tile.copy(type = TileType.FLOOR))

        val (uh, leveled) = CraftingAndCrystals.gainSkillXp(hero, SkillType.MINING, 24)
        state = updateActiveHero(state, uh)

        when (tile.type) {
            TileType.CRYSTAL_VEIN -> {
                val aspect = tile.crystalAspect ?: CrystalAspect.entries.random(rng)
                val newCrystal = CrystalItem(
                    id = "cryst_mined_${System.nanoTime()}_${rng.nextInt(9999)}",
                    aspect = aspect,
                    rank = 1,
                    currentCap = (mineSkill * 8).coerceAtMost(45),
                    nextRankCap = 100
                )
                state = state.copy(
                    crystals = state.crystals + newCrystal,
                    minedCount = state.minedCount + 1
                )
                val (afterCap, capLogs) = CraftingAndCrystals.grantCapToCrystals(state, 18)
                state = afterCap
                capLogs.forEach { state = appendLog(state, it, 0xFFA78BFA) }
                state = progressQuests(state, QuestType.EXTRACTION, 1)
                state = addPopup(state, tile.x, tile.y, "+${aspect.label}", aspect.colorHex)
                state = appendLog(state, "Mined raw ${aspect.label} (no soul required)!${if (leveled) " Mining Lv.${uh.skills[SkillType.MINING]}!" else ""}", aspect.colorHex)
            }
            TileType.ORE_VEIN -> {
                val tiers = listOf("Copper Ore", "Iron Ore", "Silver Ore", "Mithril Ore", "Sunsteel Ingot", "Void-Obsidian", "Adamantite Ore")
                val tierIdx = (tile.oreTier - 1 + if (pickPower >= 4) 1 else 0).coerceIn(0, tiers.lastIndex)
                val oreName = tiers[tierIdx]
                val qty = 1 + (mineSkill + pickPower) / 5
                val oreItem = ItemEntity(
                    id = "ore_${System.nanoTime()}_${rng.nextInt(9999)}",
                    name = oreName,
                    category = ItemCategory.ORE,
                    rarity = if (tierIdx >= 4) ItemRarity.RUNIC else ItemRarity.COMMON,
                    glyph = '*',
                    colorHex = if (tierIdx >= 3) 0xFF38BDF8 else 0xFFD97706,
                    weight = 1.4f,
                    quantity = qty,
                    valueGold = 15 * (tierIdx + 1),
                    description = "Mined ore ready for Smithing."
                )
                state = state.copy(inventory = state.inventory + oreItem, minedCount = state.minedCount + 1)
                state = progressQuests(state, QuestType.EXTRACTION, 1)
                state = addPopup(state, tile.x, tile.y, "+${qty}× $oreName", 0xFFF5A623)
                state = appendLog(state, "Mined ${qty}× $oreName.${if (leveled) " Mining leveled up!" else ""}", 0xFFF5A623)
            }
            else -> {
                state = state.copy(minedCount = state.minedCount + 1)
                if (rng.nextInt(100) < 25 + mineSkill * 3) {
                    val stoneOre = ItemEntity(
                        id = "ore_rock_${System.nanoTime()}",
                        name = "Iron Ore",
                        category = ItemCategory.ORE,
                        glyph = '*',
                        colorHex = 0xFF94A3B8,
                        weight = 1.4f,
                        quantity = 1,
                        valueGold = 18
                    )
                    state = state.copy(inventory = state.inventory + stoneOre)
                    state = appendLog(state, "Carved through stone wall & uncovered Iron Ore!", 0xFFCBD5E1)
                } else {
                    state = appendLog(state, "Carved a passage through the rock wall.", 0xFF94A3B8)
                }
            }
        }
        return state
    }

    fun interactCurrentTile(
        currentState: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>
    ): TurnOutcome {
        val tile = FovAndLighting.getTile(chunks, currentState.playerX, currentState.playerY)
            ?: return TurnOutcome(currentState)
        val rng = Random(currentState.config.seed xor currentState.turnCount)

        return when (tile.type) {
            TileType.DUNGEON_GATE, TileType.STAIRS_DOWN -> {
                val nextDepth = currentState.currentDepth + 1
                val floor = ProceduralGen.generateDungeonFloor(currentState.config, nextDepth)
                val newState = currentState.copy(
                    overworldReturnX = if (currentState.currentDepth == 0) currentState.playerX else currentState.overworldReturnX,
                    overworldReturnY = if (currentState.currentDepth == 0) currentState.playerY else currentState.overworldReturnY,
                    playerX = floor.spawnX,
                    playerY = floor.spawnY,
                    currentDepth = nextDepth,
                    deepestDepth = max(currentState.deepestDepth, nextDepth),
                    recallBoundDepth = max(currentState.recallBoundDepth, nextDepth),
                    monsters = floor.monsters,
                    groundLoot = floor.groundLoot
                ).let { st ->
                    val updatedQuests = st.quests.map { q ->
                        if (q.type == QuestType.RELIC_RECOVERY && nextDepth >= q.targetDepth) {
                            q.copy(progressCount = q.targetCount, isCompleted = true)
                        } else q
                    }
                    st.copy(quests = updatedQuests)
                }
                FovAndLighting.updateVisibility(floor.chunks, floor.spawnX, floor.spawnY, FovAndLighting.calculateLightRadius(newState))
                TurnOutcome(
                    state = appendLog(newState, "Descended into Dungeon Depth $nextDepth!", 0xFFF5A623),
                    zoneChangedToDepth = nextDepth,
                    newFloorChunks = floor.chunks
                )
            }
            TileType.STAIRS_UP -> {
                val prevDepth = (currentState.currentDepth - 1).coerceAtLeast(0)
                if (prevDepth == 0) {
                    val overworldChunks = mutableMapOf<Pair<Int, Int>, ChunkData>()
                    ensureChunksAround(currentState.config, overworldChunks, 0, currentState.overworldReturnX, currentState.overworldReturnY)
                    val newState = currentState.copy(
                        currentDepth = 0,
                        playerX = currentState.overworldReturnX,
                        playerY = currentState.overworldReturnY,
                        monsters = spawnOverworldPack(rng, currentState.overworldReturnX, currentState.overworldReturnY, overworldChunks, currentState.config),
                        groundLoot = emptyList()
                    )
                    FovAndLighting.updateVisibility(overworldChunks, newState.playerX, newState.playerY, FovAndLighting.calculateLightRadius(newState))
                    TurnOutcome(
                        state = appendLog(newState, "Emerged into the Wilderness!", 0xFF34D399),
                        zoneChangedToDepth = 0,
                        newFloorChunks = overworldChunks
                    )
                } else {
                    val floor = ProceduralGen.generateDungeonFloor(currentState.config, prevDepth)
                    val newState = currentState.copy(
                        currentDepth = prevDepth,
                        playerX = floor.spawnX,
                        playerY = floor.spawnY,
                        monsters = floor.monsters,
                        groundLoot = floor.groundLoot
                    )
                    FovAndLighting.updateVisibility(floor.chunks, floor.spawnX, floor.spawnY, FovAndLighting.calculateLightRadius(newState))
                    TurnOutcome(
                        state = appendLog(newState, "Ascended to Dungeon Depth $prevDepth.", 0xFF38BDF8),
                        zoneChangedToDepth = prevDepth,
                        newFloorChunks = floor.chunks
                    )
                }
            }
            TileType.SHRINE -> {
                val aspect = tile.crystalAspect ?: CrystalAspect.VITA
                FovAndLighting.setTile(chunks, tile.copy(type = TileType.FLOOR))
                val restoredHeroes = currentState.heroes.map { h -> h.copy(hp = h.maxHp, mp = h.maxMp, statuses = emptyList()) }
                val (afterCap, capLogs) = CraftingAndCrystals.grantCapToCrystals(
                    currentState.copy(heroes = restoredHeroes),
                    35
                )
                var st = progressQuests(afterCap, QuestType.SHRINE_CLEANSING, 1)
                capLogs.forEach { st = appendLog(st, it, 0xFFA78BFA) }
                st = appendLog(st, "Attuned ${aspect.label} Shrine! Party restored & +35 CAP granted.", aspect.colorHex)
                TurnOutcome(st)
            }
            TileType.CAMPFIRE -> {
                val rested = currentState.heroes.map { h ->
                    h.copy(
                        hp = (h.hp + h.maxHp / 2).coerceAtMost(h.maxHp),
                        mp = (h.mp + h.maxMp / 2).coerceAtMost(h.maxMp),
                        stamina = h.maxStamina
                    )
                }
                TurnOutcome(appendLog(currentState.copy(heroes = rested), "Rested by the Sanctuary Campfire. Party HP & MP recovered.", 0xFF34D399))
            }
            else -> TurnOutcome(appendLog(currentState, "Nothing to activate directly on this tile.", 0xFF94A3B8))
        }
    }

    private fun spawnOverworldPack(
        rng: Random,
        px: Int,
        py: Int,
        chunks: Map<Pair<Int, Int>, ChunkData>,
        config: WorldConfig
    ): List<MonsterEntity> {
        val list = mutableListOf<MonsterEntity>()
        repeat(6) {
            val mx = px + rng.nextInt(-10, 11)
            val my = py + rng.nextInt(-10, 11)
            if (mx != px || my != py) {
                val t = FovAndLighting.getTile(chunks, mx, my)
                if (t != null && t.type.walkable) {
                    list.add(ProceduralGen.spawnMonster(rng, mx, my, 0, false, config.mutantVariants && rng.nextInt(100) < 12, t.biome))
                }
            }
        }
        return list
    }

    fun castCrystalSpellOnGrid(
        currentState: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        crystalId: String,
        companionAutonomy: CompanionAutonomy = CompanionAutonomy.SMART_ASSIST,
        aiVerbosity: AiFeedVerbosity = AiFeedVerbosity.BLENDED
    ): TurnOutcome {
        val crystal = currentState.crystals.firstOrNull { it.id == crystalId }
            ?: return TurnOutcome(currentState)
        val rng = Random(currentState.config.seed xor currentState.turnCount)
        val hero = currentState.activeHero
        val mpCost = (4 + crystal.rank * 3)
        if (hero.mp < mpCost) {
            return TurnOutcome(appendLog(currentState, "Not enough MP ($mpCost required for ${crystal.activeSpellName}).", 0xFFEF4444))
        }

        var state = updateActiveHero(currentState, hero.copy(mp = hero.mp - mpCost))
        val (uh, _) = CraftingAndCrystals.gainSkillXp(state.activeHero, SkillType.CRYSTAL_MASTERY, 28)
        state = updateActiveHero(state, uh)

        if (crystal.aspect == CrystalAspect.VITA || crystal.aspect == CrystalAspect.CHRONO) {
            val heal = (16 * crystal.potencyMultiplier + uh.intel).roundToInt()
            val updatedHeroes = state.heroes.map { h ->
                val addStatus = if (crystal.aspect == CrystalAspect.CHRONO) h.statuses + StatusEffect.HASTED else h.statuses
                h.copy(hp = (h.hp + heal).coerceAtMost(h.maxHp), statuses = addStatus.distinct())
            }
            state = appendLog(state.copy(heroes = updatedHeroes), "Cast ${crystal.activeSpellName}! Party healed $heal HP.", crystal.aspect.colorHex)
            return advanceWorldTurn(state, chunks, rng, companionAutonomy = companionAutonomy, aiVerbosity = aiVerbosity)
        }

        val nearest = state.monsters
            .filter { FovAndLighting.distance(state.playerX, state.playerY, it.x, it.y) <= 6 }
            .minByOrNull { FovAndLighting.distance(state.playerX, state.playerY, it.x, it.y) }
            ?: return TurnOutcome(appendLog(state, "Cast ${crystal.activeSpellName} into empty air (no foes within 6 tiles).", 0xFF94A3B8))

        val spellElement = crystal.aspect.element ?: ElementType.ARCANE
        val mult = spellElement.effectivenessAgainst(nearest.element)
        val baseDmg = ((14 + uh.intel * 1.4f + getMagicBonus(state)) * crystal.potencyMultiplier * mult).roundToInt()
        val newHp = nearest.hp - baseDmg
        state = addPopup(state, nearest.x, nearest.y, "-$baseDmg ${spellElement.shortTag}", crystal.aspect.colorHex)
        val effNote = if (mult > 1.3f) " (SUPER EFFECTIVE!)" else if (mult < 0.8f) " (Resisted)" else ""
        state = appendLog(state, "Cast ${crystal.activeSpellName} at ${nearest.name} for $baseDmg dmg!$effNote", crystal.aspect.colorHex)

        state = if (newHp <= 0) {
            handleMonsterDefeated(state, nearest, rng)
        } else {
            state.copy(monsters = state.monsters.map { if (it.id == nearest.id) it.copy(hp = newHp) else it })
        }
        return advanceWorldTurn(state, chunks, rng, companionAutonomy = companionAutonomy, aiVerbosity = aiVerbosity)
    }

    fun tameAdjacentOnGrid(
        currentState: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        companionAutonomy: CompanionAutonomy = CompanionAutonomy.SMART_ASSIST,
        aiVerbosity: AiFeedVerbosity = AiFeedVerbosity.BLENDED
    ): TurnOutcome {
        val rng = Random(currentState.config.seed xor currentState.turnCount)
        val target = currentState.monsters.firstOrNull {
            FovAndLighting.distance(currentState.playerX, currentState.playerY, it.x, it.y) <= 2 && it.isTamable
        } ?: return TurnOutcome(appendLog(currentState, "No tamable creature within 2 tiles.", 0xFF94A3B8))

        val (afterTame, msg) = attemptTameMonster(currentState, target, rng)
        val state = appendLog(afterTame, msg, 0xFFFACC15)
        return advanceWorldTurn(state, chunks, rng, companionAutonomy = companionAutonomy, aiVerbosity = aiVerbosity)
    }

    fun attemptTameMonster(
        initialState: WorldState,
        target: MonsterEntity,
        rng: Random
    ): Pair<WorldState, String> {
        val chime = initialState.inventory.firstOrNull { it.consumableKind == "RESONANCE_CHIME" && it.quantity > 0 }
            ?: return initialState to "Need a Resonance Chime in your pack to tame creatures!"

        // Consume 1 chime
        val newInv = initialState.inventory.mapNotNull { item ->
            if (item.id == chime.id) {
                if (item.quantity > 1) item.copy(quantity = item.quantity - 1) else null
            } else item
        }

        val hero = initialState.activeHero
        val tameSkill = hero.skills[SkillType.BEAST_TAMING] ?: 1
        val hpRatio = target.hp.toFloat() / max(1, target.maxHp).toFloat()
        val baseChance = (85 - hpRatio * 65 + tameSkill * 5 + if (hero.birthsign == Birthsign.THE_SHEPHERD) 15 else 0)
            .toInt()
            .coerceIn(15, 95)

        val (uh, leveled) = CraftingAndCrystals.gainSkillXp(hero, SkillType.BEAST_TAMING, 34)
        var state = updateActiveHero(initialState.copy(inventory = newInv), uh)

        return if (rng.nextInt(100) < baseChance) {
            val newCreature = WorldInitializer.createStarterCreature(target.element, rng).copy(
                speciesId = target.name.lowercase().replace(" ", "_"),
                speciesName = target.name,
                nickname = target.name,
                glyph = target.glyph,
                level = target.level,
                maxHp = max(24, target.maxHp),
                hp = max(24, target.maxHp),
                attack = target.attack,
                defense = target.defense,
                speed = target.speed
            )
            state = state.copy(
                creatures = state.creatures + newCreature,
                activeCreatureId = state.activeCreatureId ?: newCreature.id,
                monsters = state.monsters.filterNot { it.id == target.id },
                tamedCount = state.tamedCount + 1
            )
            state = progressQuests(state, QuestType.CREATURE_RESONANCE, 1)
            state to "Resonance Bound! ${target.name} (${target.element.label}) joined your roster!${if (leveled) " Beast Taming leveled up!" else ""}"
        } else {
            state to "Resonance Chime missed ($baseChance% chance)! Weaken ${target.name} further first."
        }
    }

    fun performBattleViewAction(
        currentState: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        action: String,
        crystalId: String? = null
    ): TurnOutcome {
        val bv = currentState.battleView ?: return TurnOutcome(currentState)
        val enemy = bv.enemies.firstOrNull() ?: return TurnOutcome(currentState.copy(battleView = null))
        val rng = Random(currentState.config.seed xor currentState.turnCount)
        var state = currentState
        var logLine = ""

        when (action) {
            "ATTACK" -> {
                val (afterHit, dead) = performGridHeroAttack(state, enemy, rng)
                state = afterHit
                if (dead != null) {
                    state = handleMonsterDefeated(state, dead, rng)
                    return TurnOutcome(
                        state = appendLog(state.copy(battleView = null), "Victory! Defeated ${dead.name}!", 0xFF34D399)
                    )
                }
                val updatedEnemy = state.monsters.firstOrNull { it.id == enemy.id } ?: enemy
                logLine = "${state.activeHero.name} struck ${updatedEnemy.name}!"
                state = state.copy(battleView = bv.copy(enemies = listOf(updatedEnemy), lastActionLog = logLine))
            }
            "CREATURE_MOVE" -> {
                val pet = state.creatures.firstOrNull { it.id == state.activeCreatureId } ?: state.creatures.firstOrNull()
                if (pet == null) {
                    logLine = "No tamed creature in squad!"
                    state = state.copy(battleView = bv.copy(lastActionLog = logLine))
                } else {
                    val move = pet.moves.first()
                    val mult = move.element.effectivenessAgainst(enemy.element)
                    val dmg = ((pet.attack + move.power) * mult).roundToInt()
                    val newHp = enemy.hp - dmg
                    logLine = "${pet.nickname} used ${move.name} (${move.element.shortTag}) for $dmg dmg!"
                    if (newHp <= 0) {
                        state = handleMonsterDefeated(state, enemy, rng)
                        return TurnOutcome(state = appendLog(state.copy(battleView = null), "$logLine Victory!", 0xFF34D399))
                    } else {
                        val updEnemy = enemy.copy(hp = newHp)
                        state = state.copy(
                            monsters = state.monsters.map { if (it.id == enemy.id) updEnemy else it },
                            battleView = bv.copy(enemies = listOf(updEnemy), lastActionLog = logLine)
                        )
                    }
                }
            }
            "CRYSTAL_CAST" -> {
                val cryst = state.crystals.firstOrNull { it.id == crystalId } ?: state.crystals.firstOrNull()
                if (cryst != null) {
                    val el = cryst.aspect.element ?: ElementType.ARCANE
                    val mult = el.effectivenessAgainst(enemy.element)
                    val dmg = ((16 + state.activeHero.intel + getMagicBonus(state)) * cryst.potencyMultiplier * mult).roundToInt()
                    val newHp = enemy.hp - dmg
                    logLine = "Cast ${cryst.activeSpellName} for $dmg ${el.shortTag} dmg!"
                    if (newHp <= 0) {
                        state = handleMonsterDefeated(state, enemy, rng)
                        return TurnOutcome(state = appendLog(state.copy(battleView = null), "$logLine Victory!", 0xFF38BDF8))
                    } else {
                        val updEnemy = enemy.copy(hp = newHp)
                        state = state.copy(
                            monsters = state.monsters.map { if (it.id == enemy.id) updEnemy else it },
                            battleView = bv.copy(enemies = listOf(updEnemy), lastActionLog = logLine)
                        )
                    }
                }
            }
            "TAME" -> {
                val (afterTame, msg) = attemptTameMonster(state, enemy, rng)
                state = afterTame
                if (state.monsters.none { it.id == enemy.id }) {
                    return TurnOutcome(state = appendLog(state.copy(battleView = null), msg, 0xFFFACC15))
                }
                state = state.copy(battleView = bv.copy(lastActionLog = msg))
                logLine = msg
            }
            "FLEE" -> {
                return TurnOutcome(
                    state = appendLog(state.copy(battleView = null), "Disengaged from ${enemy.name}.", 0xFF94A3B8)
                )
            }
        }

        // Enemy counter-turn in Battle-View
        val curEnemy = state.battleView?.enemies?.firstOrNull()
        if (curEnemy != null) {
            val hero = state.activeHero
            val def = hero.con / 2 + getDefenseBonus(state)
            val prevLog = state.battleView?.lastActionLog ?: ""
            val complexity = state.config.aiComplexity
            var updatedEnemy = curEnemy.copy(abilityCooldown = (curEnemy.abilityCooldown - 1).coerceAtLeast(0))
            val counterLine: String

            if (complexity != AiTacticalComplexity.CLASSIC &&
                curEnemy.hp <= (curEnemy.maxHp * 0.30f).roundToInt() &&
                curEnemy.abilityCooldown <= 0
            ) {
                val heal = (curEnemy.maxHp * 0.22f).roundToInt().coerceAtLeast(6)
                updatedEnemy = updatedEnemy.copy(
                    hp = (curEnemy.hp + heal).coerceAtMost(curEnemy.maxHp),
                    abilityCooldown = 3
                )
                counterLine = "${curEnemy.name} channeled ${curEnemy.element.label} Mend (+$heal HP)!"
            } else if (complexity != AiTacticalComplexity.CLASSIC &&
                curEnemy.abilityCooldown <= 0 &&
                (state.turnCount % 2L == 0L || complexity == AiTacticalComplexity.RUTHLESS)
            ) {
                val surgeDmg = max(2, (curEnemy.attack * 1.25f - def / 2f).roundToInt())
                val statusToApply = statusForElement(curEnemy.element)
                val immune = hasEgoPower(state, EgoPower.FREE_ACTION) &&
                    (statusToApply == StatusEffect.FROST_SLOW || statusToApply == StatusEffect.SHOCKED)
                val nextStatuses = if (statusToApply != null && !immune) (hero.statuses + statusToApply).distinct() else hero.statuses
                val nextDur = if (statusToApply != null && !immune) hero.statusDurations + (statusToApply to 3) else hero.statusDurations
                val updatedHero = hero.copy(
                    hp = (hero.hp - surgeDmg).coerceAtLeast(0),
                    statuses = nextStatuses,
                    statusDurations = nextDur
                )
                state = updateActiveHero(state, updatedHero)
                updatedEnemy = updatedEnemy.copy(abilityCooldown = 2)
                val stNote = if (statusToApply != null && !immune) " + ${statusToApply.label}" else ""
                counterLine = "${curEnemy.name} unleashed ${curEnemy.element.label} Surge for $surgeDmg dmg$stNote!"
            } else {
                val dmg = max(1, curEnemy.attack - def / 2)
                val updatedHero = hero.copy(hp = (hero.hp - dmg).coerceAtLeast(0))
                state = updateActiveHero(state, updatedHero)
                counterLine = "${curEnemy.name} hit ${hero.name} for $dmg dmg!"
            }

            val (nextIntent, nextReason) = predictMonsterIntent(updatedEnemy, state, 1)
            updatedEnemy = updatedEnemy.copy(lastIntentLabel = nextIntent, intentReason = nextReason)

            state = state.copy(
                turnCount = state.turnCount + 1,
                monsters = state.monsters.map { if (it.id == updatedEnemy.id) updatedEnemy else it },
                battleView = state.battleView?.copy(
                    enemies = listOf(updatedEnemy),
                    lastActionLog = "$prevLog\n$counterLine",
                    enemyIntentLabel = nextIntent,
                    enemyIntentReason = nextReason
                )
            )
            if (state.heroes.all { it.hp <= 0 }) {
                return resolvePartyWipe(state, chunks, "Slain by ${curEnemy.name} at Depth ${state.currentDepth}")
            }
        }
        return TurnOutcome(state)
    }

    private fun performGridHeroAttack(
        initialState: WorldState,
        monster: MonsterEntity,
        rng: Random
    ): Pair<WorldState, MonsterEntity?> {
        var state = initialState
        val hero = state.activeHero
        val (uh, leveled) = CraftingAndCrystals.gainSkillXp(hero, SkillType.MELEE, 22)
        state = updateActiveHero(state, uh)

        val wpnAtk = getAttackBonus(state)
        val hasVorpal = hasEgoPower(state, EgoPower.VORPAL)
        val isCrit = rng.nextInt(100) < (10 + uh.dex + if (hasVorpal) 25 else 0)
        val baseDmg = max(2, (uh.str / 2 + wpnAtk - monster.defense / 3))
        val dmg = if (isCrit) (baseDmg * 1.75f).roundToInt() else baseDmg

        // Companion assist attack if active creature exists
        val pet = state.creatures.firstOrNull { it.id == state.activeCreatureId }
        val petDmg = if (pet != null) max(1, (pet.attack * pet.primaryElement.effectivenessAgainst(monster.element) * 0.55f).roundToInt()) else 0

        val totalDmg = dmg + petDmg
        val newHp = monster.hp - totalDmg

        // Ego Vampiric lifesteal
        if (hasEgoPower(state, EgoPower.VAMPIRIC)) {
            val steal = max(1, totalDmg / 5)
            state = updateActiveHero(state, state.activeHero.copy(hp = (state.activeHero.hp + steal).coerceAtMost(state.activeHero.maxHp)))
        }

        state = addPopup(state, monster.x, monster.y, "-$totalDmg${if (isCrit) "!" else ""}", if (isCrit) 0xFFF5A623 else 0xFFEF4444)
        val petNote = if (petDmg > 0 && pet != null) " (+${pet.nickname} $petDmg)" else ""
        state = appendLog(
            state,
            "${uh.name} hits ${monster.name} for $dmg$petNote${if (isCrit) " CRITICAL!" else ""}${if (leveled) " Melee leveled!" else ""}",
            0xFFF5A623
        )

        return if (newHp <= 0) {
            state to monster
        } else {
            state.copy(monsters = state.monsters.map { if (it.id == monster.id) it.copy(hp = newHp) else it }) to null
        }
    }

    private fun handleMonsterDefeated(initialState: WorldState, dead: MonsterEntity, rng: Random): WorldState {
        var state = initialState.copy(
            monsters = initialState.monsters.filterNot { it.id == dead.id },
            killsCount = initialState.killsCount + 1,
            gold = initialState.gold + 12 + dead.level * 6
        )

        // Grant XP to party & active creature
        val updatedHeroes = state.heroes.map { h ->
            var xp = h.xp + dead.xpReward
            var lvl = h.level
            var next = h.nextXp
            var maxHp = h.maxHp
            var maxMp = h.maxMp
            var str = h.str
            var intel = h.intel
            while (xp >= next) {
                xp -= next
                lvl++
                next = lvl * 130
                maxHp += 6 + h.con / 3
                maxMp += 4 + h.intel / 3
                str += 1
                intel += 1
            }
            h.copy(level = lvl, xp = xp, nextXp = next, maxHp = maxHp, hp = if (lvl > h.level) maxHp else h.hp, maxMp = maxMp, mp = if (lvl > h.level) maxMp else h.mp, str = str, intel = intel)
        }
        state = state.copy(heroes = updatedHeroes)

        // Creature XP & Crystal-independent milestone growth
        val updatedCreatures = state.creatures.map { c ->
            var cxp = c.xp + dead.xpReward
            var clvl = c.level
            var cnext = c.nextXp
            var mhp = c.maxHp
            var atk = c.attack
            while (cxp >= cnext) {
                cxp -= cnext
                clvl++
                cnext = clvl * 90
                mhp += 5
                atk += 2
            }
            c.copy(level = clvl, xp = cxp, nextXp = cnext, maxHp = mhp, hp = if (clvl > c.level) mhp else c.hp, attack = atk)
        }
        state = state.copy(creatures = updatedCreatures)

        // FF7-style Crystal AP gain!
        val (afterCap, capLogs) = CraftingAndCrystals.grantCapToCrystals(state, dead.capReward)
        state = afterCap
        capLogs.forEach { state = appendLog(state, it, 0xFFA78BFA) }

        // Loot drop roll
        if (dead.isBoss || dead.isMutant || rng.nextInt(100) < 42) {
            val autoId = state.config.identificationMode == IdentificationMode.AUTO_APPRAISE
            val drop = if (dead.isBoss) {
                QuestAndLootGen.generateEquipment(rng, state.currentDepth + 2, autoId, ItemRarity.EXOTIC)
            } else {
                QuestAndLootGen.generateLootItem(rng, state.currentDepth, autoId)
            }
            state = state.copy(
                groundLoot = state.groundLoot + GroundLoot("drop_${System.nanoTime()}", dead.x, dead.y, item = drop)
            )
            state = appendLog(state, "${dead.name} dropped ${drop.displayName()}!", drop.colorHex)
        }

        state = progressQuests(state, QuestType.BOUNTY_HUNT, 1)
        return state
    }

    private fun advanceWorldTurn(
        initialState: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        rng: Random,
        discovered: List<MonsterEntity> = emptyList(),
        companionAutonomy: CompanionAutonomy = CompanionAutonomy.SMART_ASSIST,
        aiVerbosity: AiFeedVerbosity = AiFeedVerbosity.BLENDED
    ): TurnOutcome {
        var state = initialState.copy(turnCount = initialState.turnCount + 1)

        // Tick hero status effects & passive regen
        val tickedHeroes = state.heroes.map { h ->
            var hp = h.hp
            var mp = (h.mp + if (state.turnCount % 4L == 0L) 1 else 0).coerceAtMost(h.maxMp)
            if (StatusEffect.POISON in h.statuses || StatusEffect.BURN in h.statuses) {
                hp = (hp - 2).coerceAtLeast(0)
            }
            if (StatusEffect.REGEN in h.statuses) {
                hp = (hp + 3).coerceAtMost(h.maxHp)
            }
            val newDur = h.statusDurations.mapValues { it.value - 1 }.filterValues { it > 0 }
            h.copy(hp = hp, mp = mp, statusDurations = newDur, statuses = newDur.keys.toList())
        }
        state = state.copy(heroes = tickedHeroes)

        // Smart Companion / Multi-Hero Auto-Assist
        if (companionAutonomy != CompanionAutonomy.MANUAL && state.partyStance != "Hold Position") {
            val leader = state.activeHero
            val pet = state.creatures.firstOrNull { it.id == state.activeCreatureId } ?: state.creatures.firstOrNull()
            if (leader.hp > 0 && leader.hp < (leader.maxHp * 0.42f).roundToInt() &&
                (companionAutonomy == CompanionAutonomy.SMART_ASSIST || state.partyStance == "Ranged Support" || state.partyStance == "Guard Leader") &&
                state.turnCount % 2L == 0L
            ) {
                val allyCaster = state.heroes.withIndex().firstOrNull { (idx, h) -> idx != state.activeHeroIndex && h.hp > 0 && h.mp >= 5 }
                if (allyCaster != null) {
                    val heal = 10 + allyCaster.value.wis / 2
                    val updatedList = state.heroes.mapIndexed { idx, h ->
                        when (idx) {
                            state.activeHeroIndex -> h.copy(hp = (h.hp + heal).coerceAtMost(h.maxHp))
                            allyCaster.index -> h.copy(mp = h.mp - 5)
                            else -> h
                        }
                    }
                    state = state.copy(heroes = updatedList)
                    state = addPopup(state, state.playerX, state.playerY, "+$heal AI Heal", 0xFF34D399)
                    if (aiVerbosity != AiFeedVerbosity.ON_DEMAND) {
                        state = appendLog(state, "${allyCaster.value.name} auto-cast Mend on ${leader.name} (+$heal HP)!", 0xFF34D399)
                    }
                } else if (pet != null && pet.hp > 0 && pet.moves.any { it.healsUser }) {
                    val heal = 8 + pet.level * 2
                    state = updateActiveHero(state, leader.copy(hp = (leader.hp + heal).coerceAtMost(leader.maxHp)))
                    if (aiVerbosity != AiFeedVerbosity.ON_DEMAND) {
                        state = appendLog(state, "${pet.nickname} soothed ${leader.name}'s wounds (+$heal HP).", 0xFF34D399)
                    }
                }
            } else if (pet != null && pet.hp > 0 &&
                (companionAutonomy == CompanionAutonomy.SMART_ASSIST || state.partyStance == "Aggressive") &&
                state.turnCount % 2L == 1L
            ) {
                val nearbyTarget = state.monsters
                    .filter { FovAndLighting.distance(state.playerX, state.playerY, it.x, it.y) <= 2 }
                    .minByOrNull { it.hp }
                if (nearbyTarget != null) {
                    val bestMove = pet.moves.maxByOrNull { it.power * it.element.effectivenessAgainst(nearbyTarget.element) }
                        ?: pet.moves.first()
                    val mult = bestMove.element.effectivenessAgainst(nearbyTarget.element)
                    val assistDmg = max(2, ((pet.attack * 0.45f + bestMove.power * 0.25f) * mult).roundToInt())
                    state = addPopup(state, nearbyTarget.x, nearbyTarget.y, "-$assistDmg ${bestMove.element.shortTag}", bestMove.element.glyphColorHex)
                    if (aiVerbosity != AiFeedVerbosity.ON_DEMAND) {
                        val eff = if (mult >= 1.5f) " (Weakness!)" else ""
                        state = appendLog(state, "${pet.nickname} auto-used ${bestMove.name} on ${nearbyTarget.name} for $assistDmg dmg$eff", bestMove.element.glyphColorHex)
                    }
                    state = if (nearbyTarget.hp - assistDmg <= 0) {
                        handleMonsterDefeated(state, nearbyTarget, rng)
                    } else {
                        state.copy(monsters = state.monsters.map { if (it.id == nearbyTarget.id) it.copy(hp = it.hp - assistDmg) else it })
                    }
                }
            }
        }

        // Monster AI turns (Classic / Adaptive / Ruthless)
        val complexity = state.config.aiComplexity
        val updatedMonsters = state.monsters.toMutableList()
        for (i in updatedMonsters.indices) {
            var m = updatedMonsters[i]
            val dist = FovAndLighting.distance(m.x, m.y, state.playerX, state.playerY)
            val nextCd = (m.abilityCooldown - 1).coerceAtLeast(0)
            m = m.copy(abilityCooldown = nextCd)

            if (complexity != AiTacticalComplexity.CLASSIC &&
                dist <= 5 &&
                m.hp <= (m.maxHp * 0.28f).roundToInt() &&
                nextCd == 0 &&
                (m.isBoss || m.behavior == MonsterBehavior.RANGED_CASTER || complexity == AiTacticalComplexity.RUTHLESS)
            ) {
                val heal = (m.maxHp * 0.20f).roundToInt().coerceAtLeast(5)
                val (intentLbl, intentWhy) = predictMonsterIntent(m.copy(hp = (m.hp + heal).coerceAtMost(m.maxHp), abilityCooldown = 3), state, dist)
                updatedMonsters[i] = m.copy(
                    hp = (m.hp + heal).coerceAtMost(m.maxHp),
                    abilityCooldown = 3,
                    lastIntentLabel = intentLbl,
                    intentReason = intentWhy
                )
                state = addPopup(state, m.x, m.y, "+$heal Mend", 0xFF34D399)
                state = appendLog(state, "${m.name} triggered ${m.element.label} Mend (+$heal HP) [low HP]!", m.element.glyphColorHex)
            } else if (dist <= 1) {
                val hero = state.activeHero
                val def = hero.con / 2 + getDefenseBonus(state)
                val useSurge = complexity != AiTacticalComplexity.CLASSIC && nextCd == 0 && (state.turnCount % 3L == 0L || complexity == AiTacticalComplexity.RUTHLESS)
                val dmg = if (useSurge) max(2, (m.attack * 1.22f - def / 2f).roundToInt()) else max(1, m.attack - def / 2)
                val thornsDmg = if (hasEgoPower(state, EgoPower.THORNS)) max(1, dmg / 4) else 0
                val newHeroHp = (hero.hp - dmg).coerceAtLeast(0)
                val applied = if (useSurge) statusForElement(m.element) else null
                val immune = hasEgoPower(state, EgoPower.FREE_ACTION) &&
                    (applied == StatusEffect.FROST_SLOW || applied == StatusEffect.SHOCKED)
                val nextStatuses = if (applied != null && !immune) (hero.statuses + applied).distinct() else hero.statuses
                val nextDurs = if (applied != null && !immune) hero.statusDurations + (applied to 3) else hero.statusDurations
                state = updateActiveHero(state, hero.copy(hp = newHeroHp, statuses = nextStatuses, statusDurations = nextDurs))
                state = addPopup(state, state.playerX, state.playerY, "-$dmg", 0xFFEF4444)
                val surgeNote = if (useSurge) " [${m.element.label} Surge${if (applied != null && !immune) " + ${applied.label}" else ""}]" else ""
                state = appendLog(state, "${m.name} strikes ${hero.name} for $dmg damage!$surgeNote", 0xFFEF4444)
                val afterThornsHp = if (thornsDmg > 0) max(1, m.hp - thornsDmg) else m.hp
                val afterCd = if (useSurge) 2 else nextCd
                val (intentLbl, intentWhy) = predictMonsterIntent(m.copy(hp = afterThornsHp, abilityCooldown = afterCd), state, dist)
                updatedMonsters[i] = m.copy(
                    hp = afterThornsHp,
                    abilityCooldown = afterCd,
                    lastIntentLabel = intentLbl,
                    intentReason = intentWhy
                )
            } else if (complexity != AiTacticalComplexity.CLASSIC &&
                dist in 2..4 &&
                nextCd == 0 &&
                (m.behavior == MonsterBehavior.RANGED_CASTER || m.isBoss || (complexity == AiTacticalComplexity.RUTHLESS && m.element != ElementType.STEEL))
            ) {
                val hero = state.activeHero
                val def = hero.con / 2 + getDefenseBonus(state)
                val dmg = max(1, (m.attack * 0.78f - def / 3f).roundToInt())
                state = updateActiveHero(state, hero.copy(hp = (hero.hp - dmg).coerceAtLeast(0)))
                state = addPopup(state, state.playerX, state.playerY, "-$dmg ${m.element.shortTag}", m.element.glyphColorHex)
                state = appendLog(state, "${m.name} casts ${m.element.label} Bolt from range $dist for $dmg dmg!", m.element.glyphColorHex)
                val (intentLbl, intentWhy) = predictMonsterIntent(m.copy(abilityCooldown = 2), state, dist)
                updatedMonsters[i] = m.copy(abilityCooldown = 2, lastIntentLabel = intentLbl, intentReason = intentWhy)
            } else if (dist in 2..7 && m.behavior != MonsterBehavior.GUARDIAN) {
                val stepCandidates = if (complexity == AiTacticalComplexity.RUTHLESS) {
                    val dxSign = (state.playerX - m.x).coerceIn(-1, 1)
                    val dySign = (state.playerY - m.y).coerceIn(-1, 1)
                    listOf(
                        dxSign to dySign,
                        dxSign to 0,
                        0 to dySign,
                        (if (dxSign == 0) 1 else dxSign) to dySign,
                        dxSign to (if (dySign == 0) 1 else dySign)
                    ).distinct()
                } else {
                    listOf((state.playerX - m.x).coerceIn(-1, 1) to (state.playerY - m.y).coerceIn(-1, 1))
                }
                var moved = m
                for ((sx, sy) in stepCandidates) {
                    val stepX = m.x + sx
                    val stepY = m.y + sy
                    val destTile = FovAndLighting.getTile(chunks, stepX, stepY)
                    val occupied = updatedMonsters.any { it.id != m.id && it.x == stepX && it.y == stepY } ||
                        (stepX == state.playerX && stepY == state.playerY)
                    if (destTile != null && destTile.type.walkable && !occupied) {
                        val newDist = FovAndLighting.distance(stepX, stepY, state.playerX, state.playerY)
                        val (intentLbl, intentWhy) = predictMonsterIntent(m, state, newDist)
                        moved = m.copy(x = stepX, y = stepY, lastIntentLabel = intentLbl, intentReason = intentWhy)
                        break
                    }
                }
                updatedMonsters[i] = moved
            } else {
                val (intentLbl, intentWhy) = predictMonsterIntent(m, state, dist)
                updatedMonsters[i] = m.copy(lastIntentLabel = intentLbl, intentReason = intentWhy)
            }
        }
        state = state.copy(monsters = updatedMonsters)

        // Weather shift every 45 turns in wilderness
        if (state.currentDepth == 0 && state.turnCount % 45L == 0L) {
            val nextWeather = WeatherType.entries.random(rng)
            if (nextWeather != state.weather) {
                state = state.copy(weather = nextWeather)
                state = appendLog(state, "Weather shifted to ${nextWeather.label}: ${nextWeather.desc}", 0xFF38BDF8)
            }
        }

        // Check party wipe / Permadeath
        if (state.heroes.all { it.hp <= 0 }) {
            return resolvePartyWipe(state, chunks, "Fell in ${if (state.currentDepth == 0) "the Wilderness" else "Dungeon Depth ${state.currentDepth}"}")
        }

        return TurnOutcome(state = state, newlyDiscoveredCodex = discovered)
    }

    private fun statusForElement(element: ElementType): StatusEffect? = when (element) {
        ElementType.PYRO -> StatusEffect.BURN
        ElementType.FROST -> StatusEffect.FROST_SLOW
        ElementType.BIO -> StatusEffect.POISON
        ElementType.STORM -> StatusEffect.SHOCKED
        ElementType.SHADOW -> StatusEffect.CONFUSED
        else -> null
    }

    private fun predictMonsterIntent(
        m: MonsterEntity,
        state: WorldState,
        dist: Int
    ): Pair<String, String> {
        val complexity = state.config.aiComplexity
        if (complexity == AiTacticalComplexity.CLASSIC) {
            return if (dist <= 1) "Melee Strike" to "Locked in close combat"
            else "Chasing" to "Advancing on leader"
        }
        if (m.hp <= (m.maxHp * 0.28f).roundToInt() && m.abilityCooldown == 0) {
            return "Self-Mend Ready" to "HP below 28%; likely to heal +20%"
        }
        if (dist <= 1) {
            return if (m.abilityCooldown == 0) {
                "${m.element.label} Surge" to "Charging heavy elemental strike"
            } else {
                "Melee Clash" to "Trading direct blows at range 1"
            }
        }
        if (dist in 2..4 && m.abilityCooldown == 0 &&
            (m.behavior == MonsterBehavior.RANGED_CASTER || m.isBoss || complexity == AiTacticalComplexity.RUTHLESS)
        ) {
            return "${m.element.shortTag} Volley" to "Targeting from range $dist"
        }
        return if (m.behavior == MonsterBehavior.GUARDIAN) {
            "Holding Watch" to "Guarding vault perimeter"
        } else if (complexity == AiTacticalComplexity.RUTHLESS) {
            "Flanking Advance" to "Seeking flank angle (range $dist)"
        } else {
            "Closing Range" to "Moving into strike range ($dist tiles)"
        }
    }

    private fun resolvePartyWipe(
        state: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        cause: String
    ): TurnOutcome {
        return when (state.config.permadeathMode) {
            PermadeathMode.IRONMAN -> {
                val deadState = state.copy(
                    isGameOver = true,
                    battleView = null,
                    deathSummary = "$cause after ${state.turnCount} turns (Deepest Depth: ${state.deepestDepth})."
                )
                TurnOutcome(state = deadState, triggeredPermadeath = true)
            }
            PermadeathMode.SHRINE_REVIVAL -> {
                val revivedHeroes = state.heroes.map { it.copy(hp = it.maxHp, mp = it.maxMp, statuses = emptyList()) }
                val revived = state.copy(
                    heroes = revivedHeroes,
                    gold = (state.gold * 0.75f).toInt(),
                    playerX = if (state.currentDepth == 0) 8 else state.playerX,
                    playerY = if (state.currentDepth == 0) 9 else state.playerY,
                    battleView = null
                )
                FovAndLighting.updateVisibility(chunks, revived.playerX, revived.playerY, FovAndLighting.calculateLightRadius(revived))
                TurnOutcome(appendLog(revived, "Shrine Revival saved your party! (Lost 25% Gold)", 0xFFF5A623))
            }
            PermadeathMode.SANDBOX -> {
                val revivedHeroes = state.heroes.map { it.copy(hp = it.maxHp, mp = it.maxMp, statuses = emptyList()) }
                TurnOutcome(
                    appendLog(state.copy(heroes = revivedHeroes, battleView = null), "Sandbox Revival restored your party at full strength!", 0xFF34D399)
                )
            }
        }
    }

    fun useInventoryItem(
        currentState: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        itemId: String
    ): TurnOutcome {
        val item = currentState.inventory.firstOrNull { it.id == itemId } ?: return TurnOutcome(currentState)
        val rng = Random(currentState.config.seed xor currentState.turnCount)

        if (item.equipSlot != null) {
            val hero = currentState.activeHero
            val prevId = hero.equipment[item.equipSlot]
            val prevItem = currentState.inventory.firstOrNull { it.id == prevId }
            if (prevItem != null && prevItem.isCursed) {
                return TurnOutcome(appendLog(currentState, "${prevItem.displayName()} is CURSED and cannot be removed! Use Remove Curse.", 0xFFEF4444))
            }
            val newEquip = hero.equipment.toMutableMap().apply { put(item.equipSlot, item.id) }
            val updated = updateActiveHero(currentState, hero.copy(equipment = newEquip))
            FovAndLighting.updateVisibility(chunks, updated.playerX, updated.playerY, FovAndLighting.calculateLightRadius(updated))
            return TurnOutcome(appendLog(updated, "${hero.name} equipped ${item.displayName()}.", item.colorHex))
        }

        val kind = item.consumableKind ?: return TurnOutcome(currentState)
        var state = currentState
        var consume = true

        when {
            kind == "HEAL_POTION" -> {
                val h = state.activeHero
                val heal = (h.maxHp * 0.45f).roundToInt().coerceAtLeast(15)
                state = updateActiveHero(state, h.copy(hp = (h.hp + heal).coerceAtMost(h.maxHp), statuses = h.statuses.filterNot { it == StatusEffect.BLEED }))
                state = appendLog(state, "Drank ${item.name}: recovered $heal HP!", 0xFF34D399)
            }
            kind == "MANA_POTION" -> {
                val h = state.activeHero
                val gain = (h.maxMp * 0.50f).roundToInt().coerceAtLeast(12)
                state = updateActiveHero(state, h.copy(mp = (h.mp + gain).coerceAtMost(h.maxMp)))
                state = appendLog(state, "Drank ${item.name}: recovered $gain MP!", 0xFF38BDF8)
            }
            kind == "CURE_POTION" -> {
                val h = state.activeHero
                state = updateActiveHero(state, h.copy(statuses = h.statuses.filterNot { it.isHarmful }, statusDurations = emptyMap()))
                state = appendLog(state, "Panacea Tonic purified all harmful ailments!", 0xFF34D399)
            }
            kind == "CAP_POTION" -> {
                val (afterCap, capLogs) = CraftingAndCrystals.grantCapToCrystals(state, 75)
                state = afterCap
                state = appendLog(state, "Crystal Growth Serum infused +75 CAP into all slotted crystals!", 0xFFA78BFA)
                capLogs.forEach { state = appendLog(state, it, 0xFFA78BFA) }
            }
            kind == "SCROLL_IDENTIFY" -> {
                val identifiedInv = state.inventory.map { it.copy(isIdentified = true) }
                state = appendLog(state.copy(inventory = identifiedInv), "Scroll of Identify revealed every hidden property in your pack!", 0xFFCBD5E1)
            }
            kind == "SCROLL_UNCURSE" -> {
                val cleansed = state.inventory.map { it.copy(isCursed = false) }
                state = appendLog(state.copy(inventory = cleansed), "Golden light purged all item curses!", 0xFF34D399)
            }
            kind == "SCROLL_ENCHANT" -> {
                val wpnId = state.activeHero.equipment[EquipSlot.MAIN_HAND]
                val boosted = state.inventory.map {
                    if (it.id == wpnId) it.copy(attackBonus = it.attackBonus + 3, isIdentified = true) else it
                }
                state = appendLog(state.copy(inventory = boosted), "Enchant Armament permanently empowered your weapon (+3 ATK)!", 0xFFF5A623)
            }
            kind == "SCROLL_RECALL" -> {
                consume = true
                state = removeOneItem(state, item.id)
                return triggerWordOfRecall(state, chunks, rng)
            }
            kind == "WAND_PHASE" -> {
                val nx = state.playerX + rng.nextInt(-5, 6)
                val ny = state.playerY + rng.nextInt(-5, 6)
                ensureChunksAround(state.config, chunks, state.currentDepth, nx, ny)
                val dest = FovAndLighting.getTile(chunks, nx, ny)
                if (dest != null && dest.type.walkable) {
                    state = state.copy(playerX = nx, playerY = ny)
                    FovAndLighting.updateVisibility(chunks, nx, ny, FovAndLighting.calculateLightRadius(state))
                    state = appendLog(state, "Phase Door warped you to ($nx, $ny)!", 0xFFA78BFA)
                }
                consume = false
            }
            kind.startsWith("BIND_CRYSTAL:") -> {
                val aspectName = kind.removePrefix("BIND_CRYSTAL:")
                val aspect = CrystalAspect.entries.firstOrNull { it.name == aspectName } ?: CrystalAspect.IGNIS
                val newC = CrystalItem("cryst_${System.nanoTime()}", aspect)
                state = appendLog(state.copy(crystals = state.crystals + newC), "Attuned ${aspect.label} into your Crystal Pouch!", aspect.colorHex)
            }
            kind == "RESONANCE_CHIME" -> {
                return tameAdjacentOnGrid(state, chunks)
            }
        }

        if (consume) {
            state = removeOneItem(state, item.id)
        }
        return TurnOutcome(state)
    }

    private fun triggerWordOfRecall(
        state: WorldState,
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        rng: Random
    ): TurnOutcome {
        return if (state.currentDepth > 0) {
            val owChunks = mutableMapOf<Pair<Int, Int>, ChunkData>()
            ensureChunksAround(state.config, owChunks, 0, 8, 9)
            val ns = state.copy(
                currentDepth = 0,
                playerX = 8,
                playerY = 9,
                monsters = spawnOverworldPack(rng, 8, 9, owChunks, state.config)
            )
            FovAndLighting.updateVisibility(owChunks, 8, 9, FovAndLighting.calculateLightRadius(ns))
            TurnOutcome(appendLog(ns, "Word of Recall warped you back to Sanctuary Outpost!", 0xFFF5A623), 0, owChunks)
        } else {
            val targetDepth = state.recallBoundDepth.coerceAtLeast(1)
            val floor = ProceduralGen.generateDungeonFloor(state.config, targetDepth)
            val ns = state.copy(
                currentDepth = targetDepth,
                playerX = floor.spawnX,
                playerY = floor.spawnY,
                monsters = floor.monsters,
                groundLoot = floor.groundLoot
            )
            FovAndLighting.updateVisibility(floor.chunks, floor.spawnX, floor.spawnY, FovAndLighting.calculateLightRadius(ns))
            TurnOutcome(appendLog(ns, "Word of Recall plunged you to Vault Depth $targetDepth!", 0xFFF5A623), targetDepth, floor.chunks)
        }
    }

    fun evolveCreatureWithCrystal(
        state: WorldState,
        creatureId: String,
        crystalId: String
    ): Pair<WorldState, String> {
        val creature = state.creatures.firstOrNull { it.id == creatureId } ?: return state to "Creature not found."
        val crystal = state.crystals.firstOrNull { it.id == crystalId } ?: return state to "Crystal not found."
        if (creature.evolutionStage >= 2) return state to "${creature.nickname} has already ascended!"
        if (crystal.rank < 2 && creature.level < 4) {
            return state to "Requires Crystal Rank 2+ or Creature Level 4+ to catalyze evolution."
        }
        val evolvedName = creature.evolvedSpeciesName ?: "Ascended ${creature.speciesName}"
        val evolved = creature.copy(
            speciesName = evolvedName,
            nickname = if (creature.nickname == creature.speciesName) evolvedName else creature.nickname,
            glyph = creature.glyph.uppercaseChar(),
            evolutionStage = 2,
            maxHp = (creature.maxHp * 1.45f).roundToInt(),
            hp = (creature.maxHp * 1.45f).roundToInt(),
            attack = (creature.attack * 1.4f).roundToInt(),
            defense = (creature.defense * 1.35f).roundToInt(),
            bond = creature.bond + 20,
            heldCrystalId = crystal.id
        )
        val updated = state.copy(creatures = state.creatures.map { if (it.id == creatureId) evolved else it })
        return appendLog(updated, "EVOLUTION! ${creature.nickname} ascended into $evolvedName via ${crystal.aspect.label}!", crystal.aspect.colorHex) to
            "${creature.nickname} evolved into $evolvedName!"
    }

    fun claimQuestReward(
        initialState: WorldState,
        questId: String,
        rewardType: QuestRewardType
    ): Pair<WorldState, String> {
        val quest = initialState.quests.firstOrNull { it.id == questId } ?: return initialState to "Quest not found."
        if (!quest.isCompleted || quest.isClaimed) return initialState to "Quest is not ready to claim."

        val rng = Random(initialState.config.seed xor System.nanoTime())
        var state = initialState.copy(
            gold = initialState.gold + quest.goldBonus,
            questsCompletedCount = initialState.questsCompletedCount + 1,
            quests = initialState.quests.map { if (it.id == questId) it.copy(isClaimed = true) else it }
        )

        val rewardDesc = when (rewardType) {
            QuestRewardType.GOLD_SCRIP -> {
                val extra = quest.goldBonus * 2
                state = state.copy(gold = state.gold + extra)
                "+$extra Bonus Gold Scrip!"
            }
            QuestRewardType.RUNIC_LOOT -> {
                val eq = QuestAndLootGen.generateEquipment(rng, state.deepestDepth + 2, true, ItemRarity.RUNIC)
                state = state.copy(inventory = state.inventory + eq)
                "Awarded ${eq.displayName()}!"
            }
            QuestRewardType.RARE_CRYSTAL -> {
                val aspect = CrystalAspect.entries.filter { it.isSupport || rng.nextBoolean() }.random(rng)
                val cryst = CrystalItem("cryst_q_${System.nanoTime()}", aspect, rank = (1 + quest.tier.ordinal / 2).coerceAtMost(3))
                state = state.copy(crystals = state.crystals + cryst)
                "Awarded Rank ${cryst.rank} ${aspect.label}!"
            }
            QuestRewardType.CREATURE_EGG -> {
                val el = ElementType.entries.random(rng)
                val pet = WorldInitializer.createStarterCreature(el, rng).copy(level = state.activeHero.level)
                state = state.copy(creatures = state.creatures + pet, activeCreatureId = state.activeCreatureId ?: pet.id)
                "Hatched ${pet.speciesName} (${el.label})!"
            }
            QuestRewardType.SKILL_TOME -> {
                val sk = SkillType.entries.random(rng)
                val h = state.activeHero
                val upd = h.copy(skills = h.skills.toMutableMap().apply { put(sk, (this[sk] ?: 1) + 2) })
                state = updateActiveHero(state, upd)
                "Read Skill Tome: ${sk.label} +2!"
            }
            QuestRewardType.BLUEPRINT_CATALYST -> {
                val ore = ItemEntity("q_ore_${System.nanoTime()}", "Mithril Ore", category = ItemCategory.ORE, rarity = ItemRarity.RUNIC, glyph = '*', colorHex = 0xFF38BDF8, weight = 1.2f, quantity = 3, valueGold = 45)
                state = state.copy(inventory = state.inventory + ore)
                "Awarded 3× Mithril Ore!"
            }
            QuestRewardType.SANCTUARY_BLESSING -> {
                val h = state.activeHero.copy(maxHp = state.activeHero.maxHp + 8, hp = state.activeHero.maxHp + 8, maxMp = state.activeHero.maxMp + 6, mp = state.activeHero.maxMp + 6)
                state = updateActiveHero(state, h).copy(factionFavor = state.factionFavor + 15)
                "Sanctuary Blessing: +8 Max HP, +6 Max MP, +15 Favor!"
            }
        }

        // Refresh board with a new quest so sandbox quests never dry up
        val replacement = QuestAndLootGen.generateQuest(rng, state.activeHero.level, state.deepestDepth)
        val cleanQuests = state.quests.filterNot { it.isClaimed } + replacement
        state = appendLog(state.copy(quests = cleanQuests), "Quest Complete: ${quest.title} — $rewardDesc", 0xFF34D399)
        return state to rewardDesc
    }

    private fun progressQuests(state: WorldState, type: QuestType, delta: Int): WorldState {
        val updated = state.quests.map { q ->
            if (!q.isCompleted && q.type == type) {
                val next = (q.progressCount + delta).coerceAtMost(q.targetCount)
                q.copy(progressCount = next, isCompleted = next >= q.targetCount)
            } else q
        }
        return state.copy(quests = updated)
    }

    private fun removeOneItem(state: WorldState, itemId: String): WorldState {
        val newInv = state.inventory.mapNotNull { item ->
            if (item.id == itemId) {
                if (item.quantity > 1) item.copy(quantity = item.quantity - 1) else null
            } else item
        }
        return state.copy(inventory = newInv)
    }

    private fun updateActiveHero(state: WorldState, updated: HeroCharacter): WorldState {
        return state.copy(heroes = state.heroes.mapIndexed { i, h -> if (i == state.activeHeroIndex) updated else h })
    }

    private fun getAttackBonus(state: WorldState): Int {
        val ids = state.activeHero.equipment.values.toSet()
        return state.inventory.filter { it.id in ids }.sumOf { it.attackBonus + (it.enchantment?.magnitude ?: 0) }
    }

    private fun getDefenseBonus(state: WorldState): Int {
        val ids = state.activeHero.equipment.values.toSet()
        return state.inventory.filter { it.id in ids }.sumOf { it.defenseBonus }
    }

    private fun getMagicBonus(state: WorldState): Int {
        val ids = state.activeHero.equipment.values.toSet()
        return state.inventory.filter { it.id in ids }.sumOf { it.magicBonus }
    }

    private fun hasEgoPower(state: WorldState, ego: EgoPower): Boolean {
        val ids = state.activeHero.equipment.values.toSet()
        return state.inventory.any { it.id in ids && it.egoPower == ego }
    }

    fun appendLog(state: WorldState, msg: String, colorHex: Long): WorldState {
        val entry = CombatLogEntry(System.nanoTime(), state.turnCount, msg, colorHex)
        return state.copy(combatLog = (listOf(entry) + state.combatLog).take(35))
    }

    private fun addPopup(state: WorldState, x: Int, y: Int, text: String, colorHex: Long): WorldState {
        val popup = FloatingPopup(System.nanoTime(), x, y, text, colorHex)
        return state.copy(popups = (state.popups + popup).takeLast(6))
    }
}
