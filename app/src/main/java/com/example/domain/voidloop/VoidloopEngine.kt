package com.example.domain.voidloop

import com.example.data.local.VoidloopMetaEntity
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

object VoidloopEngine {

    fun startNewSurge(meta: VoidloopMetaEntity): VoidSurgeState {
        val hull = ShipHull.entries.firstOrNull { it.name == meta.activeHull } ?: ShipHull.INTERCEPTOR
        val maxHp = hull.baseHp + meta.hullArmorLevel * 20
        return VoidSurgeState(
            isRunning = true,
            hp = maxHp,
            maxHp = maxHp,
            weapons = mapOf(hull.startWeapon to 1)
        )
    }

    fun stepSurge(state: VoidSurgeState, meta: VoidloopMetaEntity, dt: Float): VoidSurgeState {
        if (!state.isRunning || state.isPausedForDraft || state.isGameOver) return state

        val hull = ShipHull.entries.firstOrNull { it.name == meta.activeHull } ?: ShipHull.INTERCEPTOR
        val elapsed = state.elapsedSec + dt
        val newWave = (1 + (elapsed / 16f).toInt()).coerceAtLeast(1)
        val hazard = if (newWave % 3 == 0) {
            VoidHazardType.entries[(newWave / 3) % VoidHazardType.entries.size]
        } else VoidHazardType.NONE

        // Smooth ship motion toward target
        val dx = state.targetX - state.shipX
        val dy = state.targetY - state.shipY
        val dist = hypot(dx, dy)
        val moveSpeed = 0.55f * hull.speedMult
        val (nx, ny) = if (dist > 0.01f) {
            val step = minOf(dist, moveSpeed * dt)
            (state.shipX + (dx / dist) * step).coerceIn(0.06f, 0.94f) to
                (state.shipY + (dy / dist) * step).coerceIn(0.06f, 0.94f)
        } else {
            state.shipX to state.shipY
        }

        // Gravity well subtle drift
        val finalX = if (hazard == VoidHazardType.GRAVITY_WELL) {
            (nx + (0.5f - nx) * 0.14f * dt).coerceIn(0.06f, 0.94f)
        } else nx
        val finalY = if (hazard == VoidHazardType.GRAVITY_WELL) {
            (ny + (0.5f - ny) * 0.14f * dt).coerceIn(0.06f, 0.94f)
        } else ny

        val orbitAngle = (state.orbitAngle + dt * 3.4f) % (Math.PI.toFloat() * 2f)

        // Spawn enemies
        val enemies = state.enemies.toMutableList()
        var spawnCd = state.spawnCooldown - dt
        if (spawnCd <= 0f && enemies.size < 18 + newWave * 2) {
            val angle = Random.nextFloat() * 6.283f
            val ex = 0.5f + cos(angle) * 0.56f
            val ey = 0.5f + sin(angle) * 0.56f
            val isBoss = newWave % 4 == 0 && enemies.none { it.isBoss }
            val role = when {
                isBoss -> VoidEnemyRole.DREADNOUGHT
                newWave >= 2 && Random.nextInt(100) < 30 -> VoidEnemyRole.SNIPER
                Random.nextInt(100) < 35 -> VoidEnemyRole.FLANKER
                else -> VoidEnemyRole.CHASER
            }
            val hp = (10 + newWave * 6) * (if (isBoss) 5 else 1)
            val glyph = when (role) {
                VoidEnemyRole.DREADNOUGHT -> 'X'
                VoidEnemyRole.SNIPER -> 's'
                VoidEnemyRole.FLANKER -> 'f'
                VoidEnemyRole.CHASER -> listOf('v', 'c', 'a', 'r').random()
            }
            val color = when (role) {
                VoidEnemyRole.DREADNOUGHT -> 0xFFEF4444
                VoidEnemyRole.SNIPER -> 0xFFFACC15
                VoidEnemyRole.FLANKER -> 0xFFF472B6
                VoidEnemyRole.CHASER -> 0xFFA78BFA
            }
            enemies.add(
                VoidEnemy(
                    id = System.nanoTime() + Random.nextInt(999),
                    x = ex,
                    y = ey,
                    hp = hp,
                    maxHp = hp,
                    speed = if (isBoss) 0.08f else (0.12f + newWave * 0.012f).coerceAtMost(0.28f),
                    glyph = glyph,
                    isBoss = isBoss,
                    colorHex = color,
                    role = role,
                    fireCooldown = if (isBoss) 2.2f else 2.6f
                )
            )
            spawnCd = (1.15f - newWave * 0.05f).coerceAtLeast(0.28f)
        }

        // Auto-fire weapons
        val projectiles = state.projectiles.toMutableList()
        var fireCd = state.fireCooldown - dt
        val empSlow = if (hazard == VoidHazardType.EMP_NEBULA) 1.35f else 1.0f
        if (fireCd <= 0f && enemies.isNotEmpty()) {
            val dmgScale = 1.0f + meta.turretPowerLevel * 0.18f
            val nearest = enemies.minByOrNull { hypot(it.x - finalX, it.y - finalY) }
            state.weapons.forEach { (wType, lvl) ->
                val evolved = wType in state.evolvedWeapons
                val baseDmg = ((8 + lvl * 4) * dmgScale * (if (evolved) 1.6f else 1.0f)).toInt()
                when (wType) {
                    VoidWeaponType.PULSE_REPEATER, VoidWeaponType.HOMING_MISSILES -> if (nearest != null) {
                        val a = atan2(nearest.y - finalY, nearest.x - finalX)
                        val count = if (evolved) 3 else 1
                        for (c in 0 until count) {
                            val spread = (c - (count - 1) / 2f) * 0.18f
                            projectiles.add(
                                VoidProjectile(
                                    id = System.nanoTime() + c + wType.ordinal,
                                    x = finalX,
                                    y = finalY,
                                    vx = cos(a + spread) * 0.85f,
                                    vy = sin(a + spread) * 0.85f,
                                    damage = baseDmg,
                                    colorHex = if (wType == VoidWeaponType.HOMING_MISSILES) 0xFFFACC15 else 0xFF38BDF8,
                                    life = 1.2f
                                )
                            )
                        }
                    }
                    VoidWeaponType.FLAK_RING -> {
                        val bolts = 4 + lvl + if (evolved) 4 else 0
                        for (b in 0 until bolts) {
                            val a = (6.283f * b) / bolts
                            projectiles.add(
                                VoidProjectile(
                                    id = System.nanoTime() + b * 17,
                                    x = finalX,
                                    y = finalY,
                                    vx = cos(a) * 0.65f,
                                    vy = sin(a) * 0.65f,
                                    damage = baseDmg,
                                    colorHex = 0xFFF5A623,
                                    life = 0.7f
                                )
                            )
                        }
                    }
                    VoidWeaponType.ARC_TESLA -> {
                        enemies.filter { hypot(it.x - finalX, it.y - finalY) < 0.28f }
                            .take(2 + lvl)
                            .forEach { target ->
                                val idx = enemies.indexOfFirst { it.id == target.id }
                                if (idx >= 0) {
                                    enemies[idx] = enemies[idx].copy(hp = enemies[idx].hp - baseDmg)
                                }
                            }
                    }
                    VoidWeaponType.ORBITAL_SAW -> {
                        val sawX = finalX + cos(orbitAngle) * 0.11f
                        val sawY = finalY + sin(orbitAngle) * 0.11f
                        enemies.forEachIndexed { idx, e ->
                            if (hypot(e.x - sawX, e.y - sawY) < 0.07f) {
                                enemies[idx] = e.copy(hp = e.hp - baseDmg)
                            }
                        }
                    }
                }
            }
            // Wingman drone assist
            if (state.wingmenCount > 0 && nearest != null) {
                val a = atan2(nearest.y - finalY, nearest.x - finalX)
                projectiles.add(
                    VoidProjectile(
                        id = System.nanoTime() + 7777,
                        x = finalX + 0.04f,
                        y = finalY - 0.04f,
                        vx = cos(a) * 0.9f,
                        vy = sin(a) * 0.9f,
                        damage = 7 * state.wingmenCount,
                        colorHex = 0xFF34D399,
                        life = 1.1f
                    )
                )
            }
            fireCd = 0.42f * empSlow
        }

        // Move projectiles & resolve collisions
        var hp = state.hp
        val activeProjectiles = mutableListOf<VoidProjectile>()
        for (p in projectiles) {
            val nl = p.life - dt
            if (nl <= 0f) continue
            val px = p.x + p.vx * dt
            val py = p.y + p.vy * dt
            if (p.isEnemy) {
                if (hypot(px - finalX, py - finalY) < 0.036f) {
                    hp -= p.damage
                } else if (px in -0.1f..1.1f && py in -0.1f..1.1f) {
                    activeProjectiles.add(p.copy(x = px, y = py, life = nl))
                }
            } else {
                val hitIdx = enemies.indexOfFirst { hypot(it.x - px, it.y - py) < if (it.isBoss) 0.06f else 0.042f }
                if (hitIdx >= 0) {
                    val target = enemies[hitIdx]
                    enemies[hitIdx] = target.copy(hp = target.hp - p.damage)
                } else if (px in -0.1f..1.1f && py in -0.1f..1.1f) {
                    activeProjectiles.add(p.copy(x = px, y = py, life = nl))
                }
            }
        }

        // Remove dead enemies & drop Star-Shards
        val shards = state.shards.toMutableList()
        var kills = state.kills
        var score = state.score
        val survivingEnemies = mutableListOf<VoidEnemy>()
        for (e in enemies) {
            if (e.hp <= 0) {
                kills++
                score += if (e.isBoss) 250 else 35
                shards.add(
                    VoidShard(
                        id = System.nanoTime() + Random.nextInt(9999),
                        x = e.x,
                        y = e.y,
                        valueXp = if (e.isBoss) 30 else 8,
                        dust = if (e.isBoss) 35 else 4
                    )
                )
            } else {
                val ex = finalX - e.x
                val ey = finalY - e.y
                val ed = hypot(ex, ey).coerceAtLeast(0.001f)
                val nxDir = ex / ed
                val nyDir = ey / ed
                var nextFireCd = e.fireCooldown - dt
                val (moveX, moveY) = when (e.role) {
                    VoidEnemyRole.FLANKER -> {
                        val weave = (nxDir * 0.72f - nyDir * 0.68f) to (nyDir * 0.72f + nxDir * 0.68f)
                        (e.x + weave.first * e.speed * dt) to (e.y + weave.second * e.speed * dt)
                    }
                    VoidEnemyRole.SNIPER -> {
                        if (nextFireCd <= 0f && ed < 0.65f) {
                            activeProjectiles.add(
                                VoidProjectile(
                                    id = System.nanoTime() + e.id.toInt(),
                                    x = e.x,
                                    y = e.y,
                                    vx = nxDir * 0.44f,
                                    vy = nyDir * 0.44f,
                                    damage = 9,
                                    colorHex = 0xFFEF4444,
                                    life = 2.0f,
                                    isEnemy = true
                                )
                            )
                            nextFireCd = 2.8f
                        }
                        if (ed < 0.28f) {
                            (e.x - nyDir * e.speed * 0.75f * dt) to (e.y + nxDir * e.speed * 0.75f * dt)
                        } else {
                            (e.x + nxDir * e.speed * 0.85f * dt) to (e.y + nyDir * e.speed * 0.85f * dt)
                        }
                    }
                    VoidEnemyRole.DREADNOUGHT -> {
                        if (nextFireCd <= 0f) {
                            for (b in 0 until 6) {
                                val ang = (6.283f * b) / 6f
                                activeProjectiles.add(
                                    VoidProjectile(
                                        id = System.nanoTime() + b * 31,
                                        x = e.x,
                                        y = e.y,
                                        vx = cos(ang) * 0.34f,
                                        vy = sin(ang) * 0.34f,
                                        damage = 11,
                                        colorHex = 0xFFEF4444,
                                        life = 2.2f,
                                        isEnemy = true
                                    )
                                )
                            }
                            nextFireCd = 2.6f
                        }
                        (e.x + nxDir * e.speed * dt) to (e.y + nyDir * e.speed * dt)
                    }
                    VoidEnemyRole.CHASER -> (e.x + nxDir * e.speed * dt) to (e.y + nyDir * e.speed * dt)
                }
                survivingEnemies.add(e.copy(x = moveX, y = moveY, fireCooldown = nextFireCd))
            }
        }

        // Enemy collision damage
        val afterHitEnemies = mutableListOf<VoidEnemy>()
        for (e in survivingEnemies) {
            if (hypot(e.x - finalX, e.y - finalY) < 0.042f) {
                hp -= if (e.isBoss) 28 else 14
            } else {
                afterHitEnemies.add(e)
            }
        }

        // Collect shards within magnet radius
        val magnet = 0.09f + meta.magnetRadiusLevel * 0.035f + (if (hull == ShipHull.ECHO_SKIFF) 0.04f else 0f)
        var xp = state.xp
        var level = state.level
        var nextXp = state.nextXp
        var dustEarned = state.dustEarned
        var openDraft = false
        val remainingShards = mutableListOf<VoidShard>()
        for (s in shards) {
            val sd = hypot(s.x - finalX, s.y - finalY)
            if (sd < magnet) {
                xp += s.valueXp
                dustEarned += s.dust
                score += 10
                if (xp >= nextXp) {
                    xp -= nextXp
                    level++
                    nextXp = 25 + level * 18
                    openDraft = true
                }
            } else {
                remainingShards.add(s)
            }
        }

        val dead = hp <= 0
        val draftOptions = if (openDraft && !dead) generateDraftChoices(state.weapons, state.evolvedWeapons) else emptyList()

        return state.copy(
            isPausedForDraft = openDraft && !dead,
            isGameOver = dead,
            shipX = finalX,
            shipY = finalY,
            orbitAngle = orbitAngle,
            hp = hp.coerceAtLeast(0),
            level = level,
            xp = xp,
            nextXp = nextXp,
            wave = newWave,
            score = score,
            dustEarned = dustEarned,
            kills = kills,
            hazard = hazard,
            enemies = afterHitEnemies,
            projectiles = activeProjectiles,
            shards = remainingShards,
            draftChoices = draftOptions,
            fireCooldown = fireCd,
            spawnCooldown = spawnCd,
            elapsedSec = elapsed
        )
    }

    private fun generateDraftChoices(
        weapons: Map<VoidWeaponType, Int>,
        evolved: Set<VoidWeaponType>
    ): List<VoidDraftOption> {
        val options = mutableListOf<VoidDraftOption>()
        VoidWeaponType.entries.shuffled().take(2).forEach { w ->
            val cur = weapons[w] ?: 0
            if (cur >= 3 && w !in evolved) {
                options.add(
                    VoidDraftOption(
                        id = "evo_${w.name}",
                        title = "SYNERGY: ${w.synergyName}",
                        subtitle = "Evolve ${w.label} into overclocked super-weapon!",
                        weaponType = w,
                        passiveKind = "EVOLVE"
                    )
                )
            } else {
                options.add(
                    VoidDraftOption(
                        id = "wpn_${w.name}",
                        title = "${w.label} Lv.${cur + 1}",
                        subtitle = w.desc,
                        weaponType = w
                    )
                )
            }
        }
        options.add(
            listOf(
                VoidDraftOption("wingman", "Recruit Wingman Drone", "Adds +1 autonomous firing escort drone", passiveKind = "WINGMAN"),
                VoidDraftOption("repair", "Hull Nano-Repair", "Restores +40 HP & boosts Max HP by +15", passiveKind = "REPAIR")
            ).random()
        )
        return options
    }

    fun applyDraftChoice(state: VoidSurgeState, option: VoidDraftOption): VoidSurgeState {
        var newWeapons = state.weapons.toMutableMap()
        var newEvolved = state.evolvedWeapons
        var wingmen = state.wingmenCount
        var hp = state.hp
        var maxHp = state.maxHp

        when {
            option.passiveKind == "EVOLVE" && option.weaponType != null -> {
                newEvolved = newEvolved + option.weaponType
            }
            option.weaponType != null -> {
                newWeapons[option.weaponType] = (newWeapons[option.weaponType] ?: 0) + 1
            }
            option.passiveKind == "WINGMAN" -> wingmen++
            option.passiveKind == "REPAIR" -> {
                maxHp += 15
                hp = (hp + 40).coerceAtMost(maxHp)
            }
        }
        return state.copy(
            isPausedForDraft = false,
            weapons = newWeapons,
            evolvedWeapons = newEvolved,
            wingmenCount = wingmen,
            hp = hp,
            maxHp = maxHp,
            draftChoices = emptyList()
        )
    }

    // Chrono-Echo Time-Loop Mode logic
    fun stepEchoGrid(state: EchoGridState, dx: Int, dy: Int, fire: Boolean): EchoGridState {
        if (state.stageCleared) return state
        val nx = (state.playerX + dx).coerceIn(0, 8)
        val ny = (state.playerY + dy).coerceIn(0, 8)
        val newRec = state.currentRecording + EchoAction(nx - state.playerX, ny - state.playerY, fire)
        val turn = state.turnInLoop + 1

        // Compute echo positions at this turn
        val echoPositions = state.pastRecordings.map { rec ->
            var ex = 1
            var ey = 4
            for (i in 0 until turn.coerceAtMost(rec.size)) {
                ex = (ex + rec[i].dx).coerceIn(0, 8)
                ey = (ey + rec[i].dy).coerceIn(0, 8)
            }
            val echoFired = turn - 1 in rec.indices && rec[turn - 1].fire
            Triple(ex, ey, echoFired)
        }

        val allShips = listOf(Triple(nx, ny, fire)) + echoPositions
        val gatesHeld = state.gateSwitches.all { gate -> allShips.any { it.first == gate.first && it.second == gate.second } }

        var coreHp = state.coreHp
        var note = "Turn $turn/${state.maxTurnsPerLoop}. Hold both Gates (G) simultaneously & fire!"
        if (gatesHeld) {
            val shots = allShips.count { (sx, sy, fired) ->
                fired && (sx == state.coreX || sy == state.coreY)
            }
            if (shots > 0) {
                coreHp = (coreHp - shots).coerceAtLeast(0)
                note = "Gates unlocked! Crossfire struck Void Core for $shots damage!"
            } else {
                note = "Both Gates unlocked! Fire along row/col of Void Core (X)!"
            }
        }

        if (coreHp <= 0) {
            return state.copy(
                playerX = nx,
                playerY = ny,
                coreHp = 0,
                stageCleared = true,
                statusNote = "STAGE ${state.stage} CLEARED! Chrono-Echo synchronization complete!"
            )
        }

        if (turn >= state.maxTurnsPerLoop) {
            // Loop rewind! Keep up to 3 echoes
            val updatedPast = (state.pastRecordings + listOf(newRec)).takeLast(3)
            return state.copy(
                turnInLoop = 0,
                playerX = 1,
                playerY = 4,
                currentRecording = emptyList(),
                pastRecordings = updatedPast,
                statusNote = "TIME LOOP REWIND! ${updatedPast.size} Chrono-Echo(es) now replay alongside you!"
            )
        }

        return state.copy(
            turnInLoop = turn,
            playerX = nx,
            playerY = ny,
            currentRecording = newRec,
            coreHp = coreHp,
            statusNote = note
        )
    }
}
