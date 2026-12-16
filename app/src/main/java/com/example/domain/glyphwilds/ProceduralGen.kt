package com.example.domain.glyphwilds

import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random

object ProceduralGen {
    const val CHUNK_SIZE = 16
    const val DUNGEON_WIDTH = 48
    const val DUNGEON_HEIGHT = 48

    fun chunkCoord(worldCoord: Int): Int = Math.floorDiv(worldCoord, CHUNK_SIZE)

    fun localCoord(worldCoord: Int): Int = Math.floorMod(worldCoord, CHUNK_SIZE)

    private fun hash2D(seed: Long, x: Int, y: Int): Long {
        var h = seed xor (x.toLong() * 0x9E3779B97F4A7C15UL.toLong()) xor (y.toLong() * 0xC2B2AE3D27D4EB4FUL.toLong())
        h = (h xor (h ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        h = (h xor (h ushr 27)) * 0x94D049BB133111EBUL.toLong()
        return h xor (h ushr 31)
    }

    private fun valueNoise(seed: Long, x: Double, y: Double): Double {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val xf = x - xi
        val yf = y - yi
        fun corner(cx: Int, cy: Int): Double {
            val h = hash2D(seed, cx, cy) and 0xFFFFL
            return h.toDouble() / 65535.0
        }
        val u = xf * xf * (3.0 - 2.0 * xf)
        val v = yf * yf * (3.0 - 2.0 * yf)
        val a = corner(xi, yi)
        val b = corner(xi + 1, yi)
        val c = corner(xi, yi + 1)
        val d = corner(xi + 1, yi + 1)
        val x1 = a + u * (b - a)
        val x2 = c + u * (d - c)
        return x1 + v * (x2 - x1)
    }

    fun biomeAt(seed: Long, x: Int, y: Int, elementalChaos: Int): BiomeType {
        if (abs(x - 8) <= 6 && abs(y - 8) <= 6) return BiomeType.WHISPERING_WOODS
        val scale = if (elementalChaos >= 3) 0.065 else 0.04
        val temp = valueNoise(seed + 101L, x * scale, y * scale)
        val moisture = valueNoise(seed + 709L, x * scale, y * scale)
        val arcane = valueNoise(seed + 3037L, x * (scale * 1.4), y * (scale * 1.4))
        return when {
            arcane > 0.76 -> BiomeType.CRYSTAL_BADLANDS
            arcane < 0.19 -> BiomeType.ANCIENT_RUINS
            temp > 0.68 && moisture < 0.42 -> BiomeType.ASH_WASTES
            temp < 0.34 -> BiomeType.FROSTCRAG_PEAKS
            moisture > 0.68 -> BiomeType.MIRELANDS
            else -> BiomeType.WHISPERING_WOODS
        }
    }

    fun generateOverworldChunk(config: WorldConfig, chunkX: Int, chunkY: Int): ChunkData {
        val tiles = ArrayList<MapTile>(CHUNK_SIZE * CHUNK_SIZE)
        val boundW = config.wildernessSize.width
        val boundH = config.wildernessSize.height

        for (ly in 0 until CHUNK_SIZE) {
            for (lx in 0 until CHUNK_SIZE) {
                val wx = chunkX * CHUNK_SIZE + lx
                val wy = chunkY * CHUNK_SIZE + ly

                // Finite world edge border
                if (boundW != null && boundH != null) {
                    val halfW = boundW / 2
                    val halfH = boundH / 2
                    if (wx <= -halfW + 8 || wx >= halfW + 8 || wy <= -halfH + 8 || wy >= halfH + 8) {
                        tiles.add(
                            MapTile(
                                x = wx,
                                y = wy,
                                type = TileType.WALL,
                                biome = BiomeType.FROSTCRAG_PEAKS,
                                customLabel = "World Edge Cliff"
                            )
                        )
                        continue
                    }
                }

                // Starting Sanctuary Outpost at (8, 8)
                if (wx in 5..11 && wy in 5..11) {
                    val t = when {
                        wx == 8 && wy == 8 -> TileType.OUTPOST_ANVIL
                        wx == 10 && wy == 8 -> TileType.WAYSTONE
                        wx == 6 && wy == 8 -> TileType.SHRINE
                        wx == 8 && wy == 10 -> TileType.DUNGEON_GATE
                        wx == 8 && wy == 6 -> TileType.CAMPFIRE
                        else -> TileType.ROAD
                    }
                    tiles.add(MapTile(x = wx, y = wy, type = t, biome = BiomeType.WHISPERING_WOODS))
                    continue
                }

                val biome = biomeAt(config.seed, wx, wy, config.elementalChaos)
                val rng = Random(hash2D(config.seed, wx, wy))
                val roll = rng.nextInt(1000)

                val veinThreshold = 14 * config.mineralAbundance
                val gateThreshold = veinThreshold + 5 * config.dungeonDensity

                val (tileType, oreTier, aspect) = when {
                    roll < 6 -> Triple(TileType.OUTPOST_ANVIL, 0, null)
                    roll < 12 -> Triple(TileType.SHRINE, 0, CrystalAspect.entries.filter { !it.isSupport }.random(rng))
                    roll < 16 -> Triple(TileType.WAYSTONE, 0, null)
                    roll < 16 + veinThreshold / 2 -> {
                        val tier = (1 + (abs(wx) + abs(wy)) / 35).coerceIn(1, 6)
                        Triple(TileType.ORE_VEIN, tier, null)
                    }
                    roll < 16 + veinThreshold -> {
                        val cAspect = CrystalAspect.entries.random(rng)
                        Triple(TileType.CRYSTAL_VEIN, 2, cAspect)
                    }
                    roll < 16 + gateThreshold -> Triple(TileType.DUNGEON_GATE, 0, null)
                    roll < 42 -> Triple(TileType.CHEST, 0, null)
                    roll < 52 -> Triple(TileType.CAMPFIRE, 0, null)
                    else -> {
                        val terrainRoll = rng.nextInt(100)
                        val base = when (biome) {
                            BiomeType.WHISPERING_WOODS -> when {
                                terrainRoll < 22 -> TileType.TREE
                                terrainRoll < 28 -> TileType.WATER
                                else -> TileType.GRASS
                            }
                            BiomeType.ASH_WASTES -> when {
                                terrainRoll < 10 -> TileType.LAVA
                                terrainRoll < 24 -> TileType.WALL
                                else -> TileType.FLOOR
                            }
                            BiomeType.FROSTCRAG_PEAKS -> when {
                                terrainRoll < 28 -> TileType.WALL
                                terrainRoll < 35 -> TileType.WATER
                                else -> TileType.FLOOR
                            }
                            BiomeType.CRYSTAL_BADLANDS -> when {
                                terrainRoll < 15 -> TileType.WALL
                                terrainRoll < 20 -> TileType.CRYSTAL_VEIN
                                else -> TileType.ROAD
                            }
                            BiomeType.MIRELANDS -> when {
                                terrainRoll < 26 -> TileType.WATER
                                terrainRoll < 34 -> TileType.ACID
                                terrainRoll < 44 -> TileType.TREE
                                else -> TileType.GRASS
                            }
                            BiomeType.ANCIENT_RUINS -> when {
                                terrainRoll < 18 -> TileType.WALL
                                terrainRoll < 22 -> TileType.TRAP
                                else -> TileType.ROAD
                            }
                            BiomeType.DUNGEON_STONE -> TileType.FLOOR
                        }
                        val autoTier = if (base == TileType.CRYSTAL_VEIN) 2 else 0
                        val autoAspect = if (base == TileType.CRYSTAL_VEIN) CrystalAspect.entries.random(rng) else null
                        Triple(base, autoTier, autoAspect)
                    }
                }

                tiles.add(
                    MapTile(
                        x = wx,
                        y = wy,
                        type = tileType,
                        biome = biome,
                        oreTier = oreTier,
                        crystalAspect = aspect
                    )
                )
            }
        }
        return ChunkData(chunkX = chunkX, chunkY = chunkY, tiles = tiles)
    }

    data class DungeonFloorResult(
        val chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        val spawnX: Int,
        val spawnY: Int,
        val monsters: List<MonsterEntity>,
        val groundLoot: List<GroundLoot>
    )

    private data class RectRoom(val x1: Int, val y1: Int, val x2: Int, val y2: Int) {
        val cx: Int get() = (x1 + x2) / 2
        val cy: Int get() = (y1 + y2) / 2
        fun overlaps(other: RectRoom): Boolean =
            x1 <= other.x2 + 1 && x2 + 1 >= other.x1 && y1 <= other.y2 + 1 && y2 + 1 >= other.y1
    }

    fun generateDungeonFloor(config: WorldConfig, depth: Int): DungeonFloorResult {
        val rng = Random(config.seed xor (depth.toLong() * 0x517cc1b727220a95L))
        val grid = Array(DUNGEON_HEIGHT) { y ->
            Array(DUNGEON_WIDTH) { x ->
                MapTile(x = x, y = y, type = TileType.WALL, biome = BiomeType.DUNGEON_STONE)
            }
        }

        val rooms = mutableListOf<RectRoom>()
        val targetRooms = (8 + config.dungeonDensity * 2).coerceAtMost(14)
        repeat(45) {
            if (rooms.size >= targetRooms) return@repeat
            val w = rng.nextInt(5, 10)
            val h = rng.nextInt(5, 9)
            val x1 = rng.nextInt(2, DUNGEON_WIDTH - w - 2)
            val y1 = rng.nextInt(2, DUNGEON_HEIGHT - h - 2)
            val candidate = RectRoom(x1, y1, x1 + w, y1 + h)
            if (rooms.none { it.overlaps(candidate) }) {
                rooms.add(candidate)
                for (yy in candidate.y1..candidate.y2) {
                    for (xx in candidate.x1..candidate.x2) {
                        grid[yy][xx] = MapTile(x = xx, y = yy, type = TileType.FLOOR, biome = BiomeType.DUNGEON_STONE)
                    }
                }
            }
        }

        // Fallback room if needed
        if (rooms.isEmpty()) {
            val fallback = RectRoom(6, 6, 16, 16)
            rooms.add(fallback)
            for (yy in fallback.y1..fallback.y2) {
                for (xx in fallback.x1..fallback.x2) {
                    grid[yy][xx] = MapTile(x = xx, y = yy, type = TileType.FLOOR, biome = BiomeType.DUNGEON_STONE)
                }
            }
        }

        // Carve corridors
        for (i in 1 until rooms.size) {
            val prev = rooms[i - 1]
            val curr = rooms[i]
            var cx = prev.cx
            var cy = prev.cy
            while (cx != curr.cx) {
                grid[cy][cx] = MapTile(x = cx, y = cy, type = TileType.FLOOR, biome = BiomeType.DUNGEON_STONE)
                cx += if (curr.cx > cx) 1 else -1
            }
            while (cy != curr.cy) {
                grid[cy][cx] = MapTile(x = cx, y = cy, type = TileType.FLOOR, biome = BiomeType.DUNGEON_STONE)
                cy += if (curr.cy > cy) 1 else -1
            }
        }

        // Stairs up in first room, stairs down in last room
        val startRoom = rooms.first()
        val endRoom = rooms.last()
        grid[startRoom.cy][startRoom.cx] = MapTile(x = startRoom.cx, y = startRoom.cy, type = TileType.STAIRS_UP, biome = BiomeType.DUNGEON_STONE)
        grid[endRoom.cy][endRoom.cx] = MapTile(x = endRoom.cx, y = endRoom.cy, type = TileType.STAIRS_DOWN, biome = BiomeType.DUNGEON_STONE)

        // Add veins along walls, traps, chests, shrines, secret doors
        for (y in 2 until DUNGEON_HEIGHT - 2) {
            for (x in 2 until DUNGEON_WIDTH - 2) {
                val t = grid[y][x]
                if (t.type == TileType.WALL) {
                    val hasAdjFloor = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1).any { (dx, dy) ->
                        grid[y + dy][x + dx].type == TileType.FLOOR
                    }
                    if (hasAdjFloor) {
                        val r = rng.nextInt(100)
                        if (r < 4 * config.mineralAbundance) {
                            grid[y][x] = t.copy(
                                type = if (rng.nextInt(100) < 40) TileType.CRYSTAL_VEIN else TileType.ORE_VEIN,
                                oreTier = (1 + depth / 2).coerceIn(1, 7),
                                crystalAspect = CrystalAspect.entries.random(rng)
                            )
                        } else if (r in 20..22) {
                            grid[y][x] = t.copy(type = TileType.SECRET_DOOR)
                        }
                    }
                } else if (t.type == TileType.FLOOR && !(x == startRoom.cx && y == startRoom.cy)) {
                    val r = rng.nextInt(250)
                    when {
                        r < 3 -> grid[y][x] = t.copy(type = TileType.TRAP)
                        r == 4 -> grid[y][x] = t.copy(type = TileType.CHEST)
                        r == 5 -> grid[y][x] = t.copy(type = TileType.SHRINE, crystalAspect = CrystalAspect.entries.filter { !it.isSupport }.random(rng))
                        r == 6 && depth >= 2 -> grid[y][x] = t.copy(type = TileType.LAVA)
                        r == 7 && depth >= 2 -> grid[y][x] = t.copy(type = TileType.ACID)
                    }
                }
            }
        }

        // Populate monsters & a Vault Boss in endRoom
        val monsters = mutableListOf<MonsterEntity>()
        val loot = mutableListOf<GroundLoot>()

        for ((idx, room) in rooms.withIndex()) {
            if (idx == 0) continue
            val count = rng.nextInt(1, 3)
            repeat(count) {
                val mx = rng.nextInt(room.x1, room.x2 + 1)
                val my = rng.nextInt(room.y1, room.y2 + 1)
                if (mx != endRoom.cx || my != endRoom.cy) {
                    val isMutant = config.mutantVariants && rng.nextInt(100) < 16
                    monsters.add(spawnMonster(rng, mx, my, depth, isBoss = false, isMutant = isMutant))
                }
            }
            if (rng.nextInt(100) < 55) {
                val lx = rng.nextInt(room.x1, room.x2 + 1)
                val ly = rng.nextInt(room.y1, room.y2 + 1)
                loot.add(
                    GroundLoot(
                        id = "loot_${depth}_${lx}_${ly}_${rng.nextInt(9999)}",
                        x = lx,
                        y = ly,
                        item = QuestAndLootGen.generateLootItem(rng, depth, config.identificationMode == IdentificationMode.AUTO_APPRAISE)
                    )
                )
            }
        }

        // Boss guardian near stairs down
        val bossX = (endRoom.cx - 1).coerceIn(endRoom.x1, endRoom.x2)
        val bossY = endRoom.cy
        monsters.add(spawnMonster(rng, bossX, bossY, depth, isBoss = true, isMutant = false))

        // Pack grid into ChunkData map
        val chunkMap = mutableMapOf<Pair<Int, Int>, ChunkData>()
        val chunksX = DUNGEON_WIDTH / CHUNK_SIZE
        val chunksY = DUNGEON_HEIGHT / CHUNK_SIZE
        for (cy in 0 until chunksY) {
            for (cx in 0 until chunksX) {
                val list = ArrayList<MapTile>(CHUNK_SIZE * CHUNK_SIZE)
                for (ly in 0 until CHUNK_SIZE) {
                    for (lx in 0 until CHUNK_SIZE) {
                        list.add(grid[cy * CHUNK_SIZE + ly][cx * CHUNK_SIZE + lx])
                    }
                }
                chunkMap[cx to cy] = ChunkData(cx, cy, list)
            }
        }

        return DungeonFloorResult(
            chunks = chunkMap,
            spawnX = startRoom.cx,
            spawnY = startRoom.cy,
            monsters = monsters,
            groundLoot = loot
        )
    }

    fun spawnMonster(
        rng: Random,
        x: Int,
        y: Int,
        depth: Int,
        isBoss: Boolean,
        isMutant: Boolean,
        biome: BiomeType? = null
    ): MonsterEntity {
        data class Template(val name: String, val glyph: Char, val el: ElementType, val behavior: MonsterBehavior, val spd: Int)
        val pool = when {
            isBoss -> listOf(
                Template("Vorgath the Ash-Warden", 'D', ElementType.PYRO, MonsterBehavior.GUARDIAN, 105),
                Template("Xyris Prism-Reaver", 'U', ElementType.ARCANE, MonsterBehavior.RANGED_CASTER, 115),
                Template("Kaelor Frost-Titan", 'G', ElementType.FROST, MonsterBehavior.GUARDIAN, 92),
                Template("Morgul Iron-Lich", 'L', ElementType.SHADOW, MonsterBehavior.RANGED_CASTER, 110)
            )
            biome == BiomeType.WHISPERING_WOODS -> listOf(
                Template("Bramble Pup", 'w', ElementType.BIO, MonsterBehavior.TAMABLE_WILD, 108),
                Template("Fern Sprite", 'f', ElementType.BIO, MonsterBehavior.TAMABLE_WILD, 115),
                Template("Timber Stalker", 'h', ElementType.GEO, MonsterBehavior.WANDERING, 100)
            )
            biome == BiomeType.ASH_WASTES -> listOf(
                Template("Emberling", 'e', ElementType.PYRO, MonsterBehavior.TAMABLE_WILD, 105),
                Template("Cinder Drake", 'd', ElementType.PYRO, MonsterBehavior.AGGRESSIVE, 112),
                Template("Obsidian Beetle", 'B', ElementType.GEO, MonsterBehavior.TAMABLE_WILD, 88)
            )
            biome == BiomeType.FROSTCRAG_PEAKS -> listOf(
                Template("Rime Fox", 'c', ElementType.FROST, MonsterBehavior.TAMABLE_WILD, 114),
                Template("Glacier Yeti", 'Y', ElementType.FROST, MonsterBehavior.AGGRESSIVE, 92),
                Template("Storm Roc", 'R', ElementType.STORM, MonsterBehavior.TAMABLE_WILD, 120)
            )
            biome == BiomeType.CRYSTAL_BADLANDS -> listOf(
                Template("Prism Moth", 'm', ElementType.ARCANE, MonsterBehavior.TAMABLE_WILD, 118),
                Template("Aether Construct", 'A', ElementType.STEEL, MonsterBehavior.GUARDIAN, 96),
                Template("Spark Wisp", 'W', ElementType.STORM, MonsterBehavior.RANGED_CASTER, 122)
            )
            else -> listOf(
                Template("Cave Kobold", 'k', ElementType.GEO, MonsterBehavior.WANDERING, 102),
                Template("Orc Marauder", 'o', ElementType.STEEL, MonsterBehavior.AGGRESSIVE, 98),
                Template("Gloom Hound", 'C', ElementType.SHADOW, MonsterBehavior.TAMABLE_WILD, 112),
                Template("Arcane Imp", 'i', ElementType.ARCANE, MonsterBehavior.RANGED_CASTER, 110),
                Template("Magma Salamander", 's', ElementType.PYRO, MonsterBehavior.TAMABLE_WILD, 104),
                Template("Spore Hydra", 'M', ElementType.BIO, MonsterBehavior.AGGRESSIVE, 90),
                Template("Frost Wraith", 'W', ElementType.FROST, MonsterBehavior.RANGED_CASTER, 114)
            )
        }
        val base = pool.random(rng)
        val level = (1 + depth + if (isBoss) 3 else 0).coerceAtLeast(1)
        val mult = (if (isBoss) 2.2f else 1.0f) * (if (isMutant) 1.45f else 1.0f)
        val hp = ((16 + level * 8) * mult).toInt()
        val atk = ((5 + level * 2.5f) * mult).toInt()
        val def = ((2 + level * 1.3f) * mult).toInt()
        val prefix = when {
            isBoss -> "Overlord "
            isMutant -> "Mutant "
            else -> ""
        }
        return MonsterEntity(
            id = "mon_${x}_${y}_${rng.nextInt(100000)}",
            name = "$prefix${base.name}",
            glyph = if (isBoss) base.glyph.uppercaseChar() else base.glyph,
            element = base.el,
            level = level,
            maxHp = hp,
            hp = hp,
            attack = atk,
            defense = def,
            speed = base.spd + if (isMutant) 12 else 0,
            x = x,
            y = y,
            isBoss = isBoss,
            isMutant = isMutant,
            isTamable = !isBoss,
            behavior = base.behavior,
            xpReward = (22 * level * mult).toInt(),
            capReward = (12 * level * mult).toInt(),
            passiveNote = if (isMutant) "Volatile Surge" else if (isBoss) "Vault Guardian" else ""
        )
    }
}
