package com.example.domain.voidloop

import com.example.data.local.VoidloopVoice
import kotlin.math.abs

data class VoidDraftRecommendation(
    val bestOptionId: String,
    val reason: String,
    val personaCommentary: String
)

object VoidloopCopilot {

    fun liveSurgeAdvice(surge: VoidSurgeState, voice: VoidloopVoice): String {
        val hpRatio = surge.hp.toFloat() / surge.maxHp.coerceAtLeast(1)
        val bossPresent = surge.enemies.any { it.isBoss }
        val snipers = surge.enemies.count { it.role == VoidEnemyRole.SNIPER }

        val coreTip = when {
            hpRatio < 0.35f -> "Hull critical (${surge.hp}/${surge.maxHp})! Orbit wide to dodge snipers and grab Star-Shards for Nano-Repair."
            bossPresent -> "Dreadnought Boss locked! Keep moving tangentially to avoid radial void pulses."
            surge.hazard == VoidHazardType.GRAVITY_WELL -> "Gravity Well active — counter-steer outward from sector center!"
            surge.hazard == VoidHazardType.EMP_NEBULA -> "EMP Static slowing fire rate (-35%). Rely on Orbital Saw & Arc-Tesla proximity."
            surge.hazard == VoidHazardType.SOLAR_FLARE -> "Solar Flare amplifying heat! Collect shards quickly between bursts."
            snipers >= 2 -> "$snipers Sniper skiffs holding range — weave laterally across crimson bolts."
            else -> {
                val nearSynergy = surge.weapons.entries.firstOrNull { it.value >= 3 && it.key !in surge.evolvedWeapons }
                if (nearSynergy != null) {
                    "${nearSynergy.key.label} Lv.${nearSynergy.value} ready for ${nearSynergy.key.synergyName} Synergy on next level-up!"
                } else {
                    "Wave ${surge.wave}: ${surge.enemies.size} bogeys tracked • ${surge.evolvedWeapons.size} synergy evolved."
                }
            }
        }

        return when (voice) {
            VoidloopVoice.TACTICAL_CPU -> "[ASTRID-7 CPU] $coreTip"
            VoidloopVoice.SALVAGE_ACE -> "[ASTRID-7 Ace] \"Keep the thrusters hot, pilot!\" $coreTip"
            VoidloopVoice.CHRONO_SCIENTIST -> "[ASTRID-7 Chrono] \"Orbital vectors nominal.\" $coreTip"
        }
    }

    fun recommendDraftChoice(
        surge: VoidSurgeState,
        options: List<VoidDraftOption>,
        voice: VoidloopVoice
    ): VoidDraftRecommendation? {
        if (options.isEmpty()) return null
        val hpRatio = surge.hp.toFloat() / surge.maxHp.coerceAtLeast(1)

        var best = options.first()
        var bestScore = Int.MIN_VALUE
        var bestReason = ""

        for (opt in options) {
            var score = 0
            var reason = ""
            when {
                opt.passiveKind == "EVOLVE" -> {
                    score = 120
                    reason = "Overclocks ${opt.weaponType?.label ?: "weapon"} into ${opt.weaponType?.synergyName ?: "super-weapon"} (+60% DPS)."
                }
                opt.passiveKind == "REPAIR" -> {
                    score = if (hpRatio < 0.45f) 135 else if (hpRatio < 0.70f) 75 else 35
                    reason = if (hpRatio < 0.45f) "Emergency +40 HP & +15 Max HP stabilizes failing hull." else "Permanent +15 Max Hull buffer."
                }
                opt.passiveKind == "WINGMAN" -> {
                    score = 82 - surge.wingmenCount * 10
                    reason = "Adds autonomous escort fire that ignores EMP slowdown."
                }
                opt.weaponType != null -> {
                    val curLv = surge.weapons[opt.weaponType] ?: 0
                    score = when {
                        curLv == 2 -> 105 // pushes to Lv.3, unlocking Synergy next!
                        curLv >= 1 -> 80 + curLv * 5
                        else -> 65
                    }
                    if (surge.hazard == VoidHazardType.EMP_NEBULA &&
                        (opt.weaponType == VoidWeaponType.ORBITAL_SAW || opt.weaponType == VoidWeaponType.ARC_TESLA)
                    ) {
                        score += 18
                    }
                    reason = when {
                        curLv == 2 -> "Reaches Lv.3 to unlock ${opt.weaponType.synergyName} Synergy next draft!"
                        curLv > 0 -> "Scales existing ${opt.weaponType.label} to Lv.${curLv + 1}."
                        else -> "Adds new ${opt.weaponType.label} coverage."
                    }
                }
            }
            if (score > bestScore) {
                bestScore = score
                best = opt
                bestReason = reason
            }
        }

        val personaLine = when (voice) {
            VoidloopVoice.TACTICAL_CPU -> "Optimal DPS/survival vector: ${best.title}."
            VoidloopVoice.SALVAGE_ACE -> "Grab ${best.title} and shred the swarm!"
            VoidloopVoice.CHRONO_SCIENTIST -> "Phase resonance favors ${best.title} for wave ${surge.wave}."
        }
        return VoidDraftRecommendation(
            bestOptionId = best.id,
            reason = bestReason,
            personaCommentary = personaLine
        )
    }

    fun echoGridHint(echo: EchoGridState, voice: VoidloopVoice): String {
        if (echo.stageCleared) return "Stage ${echo.stage} synchronized! Advance to Stage ${echo.stage + 1}."
        val gateDist = echo.gateSwitches.minOfOrNull { (gx, gy) -> abs(gx - echo.playerX) + abs(gy - echo.playerY) } ?: 0
        val aligned = echo.playerX == echo.coreX || echo.playerY == echo.coreY
        val tip = when {
            echo.pastRecordings.isEmpty() ->
                "Loop 1: Walk onto one Gate Switch (G, nearest $gateDist steps away) and hold or fire along Core row/col."
            echo.pastRecordings.size == 1 ->
                "Loop 2: Let your Ghost Echo hold Gate 1 while you step onto Gate 2 and fire!"
            aligned ->
                "Row/column aligned with Void Core (X)! Fire Beam when both Gates (G) glow!"
            else ->
                "Align onto row y=${echo.coreY} or col x=${echo.coreX} during Gate lock to crossfire Core (${echo.coreHp} HP left)."
        }
        return when (voice) {
            VoidloopVoice.CHRONO_SCIENTIST -> "[Chrono-Lab] $tip"
            VoidloopVoice.SALVAGE_ACE -> "[ASTRID-7] $tip"
            VoidloopVoice.TACTICAL_CPU -> "[ASTRID-7] $tip"
        }
    }
}
