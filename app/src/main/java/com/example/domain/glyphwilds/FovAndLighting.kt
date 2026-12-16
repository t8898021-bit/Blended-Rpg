package com.example.domain.glyphwilds

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

object FovAndLighting {

    fun calculateLightRadius(state: WorldState): Int {
        val hero = state.activeHero
        val lightId = hero.equipment[EquipSlot.LIGHT]
        val lightItem = state.inventory.firstOrNull { it.id == lightId }
        val baseLight = lightItem?.lightRadius ?: 4
        val raceBonus = if (hero.race == HeroRace.STARLIT_ELF) 2 else 0
        val weatherPenalty = if (state.currentDepth == 0 && state.weather == WeatherType.ASH_STORM) -1 else 0
        val perceptionBonus = (hero.skills[SkillType.PERCEPTION] ?: 1) / 5
        return max(3, baseLight + raceBonus + weatherPenalty + perceptionBonus)
    }

    fun hasTelepathy(state: WorldState): Boolean {
        val equippedIds = state.activeHero.equipment.values.toSet()
        return state.inventory.any { it.id in equippedIds && it.egoPower == EgoPower.TELEPATHY }
    }

    fun updateVisibility(
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        originX: Int,
        originY: Int,
        radius: Int
    ) {
        // Clear previous visible flags on currently loaded chunks
        for ((key, chunk) in chunks) {
            var changed = false
            val updated = chunk.tiles.map { t ->
                if (t.visible) {
                    changed = true
                    t.copy(visible = false)
                } else t
            }.toMutableList()
            if (changed) {
                chunks[key] = chunk.copy(tiles = updated)
            }
        }

        // Cast 360-degree stepped rays for clean, reliable mobile roguelike FOV
        val steps = 180
        markVisible(chunks, originX, originY)
        for (i in 0 until steps) {
            val angle = (2.0 * Math.PI * i) / steps
            val dx = kotlin.math.cos(angle)
            val dy = kotlin.math.sin(angle)
            var rx = originX + 0.5
            var ry = originY + 0.5
            for (d in 1..radius) {
                rx += dx
                ry += dy
                val tx = kotlin.math.floor(rx).toInt()
                val ty = kotlin.math.floor(ry).toInt()
                val dist = sqrt(((tx - originX) * (tx - originX) + (ty - originY) * (ty - originY)).toDouble())
                if (dist > radius + 0.5) break
                val tile = markVisible(chunks, tx, ty) ?: break
                if (tile.type.blocksSight && !(tx == originX && ty == originY)) {
                    break
                }
            }
        }
    }

    private fun markVisible(
        chunks: MutableMap<Pair<Int, Int>, ChunkData>,
        wx: Int,
        wy: Int
    ): MapTile? {
        val cx = ProceduralGen.chunkCoord(wx)
        val cy = ProceduralGen.chunkCoord(wy)
        val chunk = chunks[cx to cy] ?: return null
        val lx = ProceduralGen.localCoord(wx)
        val ly = ProceduralGen.localCoord(wy)
        val idx = ly * ProceduralGen.CHUNK_SIZE + lx
        val old = chunk.tiles[idx]
        val updated = old.copy(visible = true, explored = true)
        chunk.tiles[idx] = updated
        return updated
    }

    fun getTile(chunks: Map<Pair<Int, Int>, ChunkData>, wx: Int, wy: Int): MapTile? {
        val cx = ProceduralGen.chunkCoord(wx)
        val cy = ProceduralGen.chunkCoord(wy)
        val chunk = chunks[cx to cy] ?: return null
        val lx = ProceduralGen.localCoord(wx)
        val ly = ProceduralGen.localCoord(wy)
        return chunk.tiles[ly * ProceduralGen.CHUNK_SIZE + lx]
    }

    fun setTile(chunks: MutableMap<Pair<Int, Int>, ChunkData>, updatedTile: MapTile) {
        val cx = ProceduralGen.chunkCoord(updatedTile.x)
        val cy = ProceduralGen.chunkCoord(updatedTile.y)
        val chunk = chunks[cx to cy] ?: return
        val lx = ProceduralGen.localCoord(updatedTile.x)
        val ly = ProceduralGen.localCoord(updatedTile.y)
        chunk.tiles[ly * ProceduralGen.CHUNK_SIZE + lx] = updatedTile
    }

    fun distance(x1: Int, y1: Int, x2: Int, y2: Int): Int {
        return max(abs(x1 - x2), abs(y1 - y2))
    }
}
