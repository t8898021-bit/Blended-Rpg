package com.example.domain.meridian

import kotlin.math.hypot
import kotlin.math.roundToInt

data class TradeRouteRecommendation(
    val fromPortName: String,
    val toPort: StarPort,
    val commodity: Commodity,
    val buyPrice: Int,
    val sellPrice: Int,
    val netProfitPerUnit: Int,
    val fuelCost: Int,
    val patrolRiskPct: Int,
    val isLegal: Boolean,
    val note: String
)

data class MeridianAnalysisSummary(
    val topRoutes: List<TradeRouteRecommendation>,
    val contrabandRiskPct: Int,
    val rtgAdvice: String,
    val crewAdvice: String,
    val interdictionAdvice: String
)

object MeridianAnalyst {

    fun analyzeSector(state: MeridianState): MeridianAnalysisSummary {
        val origin = state.currentPort
        val navDiscount = if (state.crew.any { it.talent == CrewTalent.NAVIGATOR }) 0.8f else 1.0f
        val confidantMult = if (state.crew.any { it.talent == CrewTalent.MARKET_CONFIDANT }) 1.12f else 1.0f
        val hasContraband = state.cargo.keys.any { k ->
            Commodity.entries.firstOrNull { it.name == k }?.isContraband == true
        }
        val contrabandRisk = computePatrolRiskPct(state, hasContraband)

        val routes = mutableListOf<TradeRouteRecommendation>()
        for (dest in state.ports) {
            if (dest.id == origin.id) continue
            val dist = hypot(dest.x - origin.x, dest.y - origin.y)
            val fuelCost = ((10 + dist * 42) * navDiscount).roundToInt().coerceAtLeast(6)
            val permit = state.factionPermits[dest.faction.name] ?: 1

            for (comm in Commodity.entries) {
                val buyPrice = origin.priceMap[comm.name] ?: comm.basePrice
                val legalAtDest = dest.economy == PortEconomy.BLACK_MARKET ||
                    !(comm.legalityLevel > permit && comm.legalityLevel >= dest.tradeLaw)
                if (!legalAtDest) continue

                val blackMult = if (comm.isContraband && dest.economy == PortEconomy.BLACK_MARKET) 1.35f else 1.0f
                val sellPrice = ((dest.priceMap[comm.name] ?: comm.basePrice) * confidantMult * blackMult).roundToInt()
                val margin = sellPrice - buyPrice
                if (margin > 8) {
                    val risk = computePatrolRiskPct(state, comm.isContraband || hasContraband)
                    val rumorNote = if (dest.activeRumor.isNotBlank()) "Rumor: ${dest.activeRumor}" else dest.economy.label
                    routes.add(
                        TradeRouteRecommendation(
                            fromPortName = origin.name,
                            toPort = dest,
                            commodity = comm,
                            buyPrice = buyPrice,
                            sellPrice = sellPrice,
                            netProfitPerUnit = margin,
                            fuelCost = fuelCost,
                            patrolRiskPct = risk,
                            isLegal = !comm.isContraband,
                            note = rumorNote
                        )
                    )
                }
            }
        }

        val ranked = routes.sortedByDescending { it.netProfitPerUnit * 10 - it.fuelCost * 2 }.take(4)

        val rtgTip = when {
            state.rareGoodsCarried.isNotEmpty() -> {
                val entry = state.rareGoodsCarried.first()
                val rtgName = entry.substringBefore("|")
                val origId = entry.substringAfter("|", origin.id)
                val origPort = state.ports.firstOrNull { it.id == origId }
                val farthest = state.ports.maxByOrNull { p ->
                    if (origPort != null) hypot(p.x - origPort.x, p.y - origPort.y) else 0f
                }
                if (farthest != null && farthest.id != origin.id) {
                    "Haul $rtgName to ${farthest.name} (${farthest.quadrant}) for maximum distance payout (~${(650 + hypot(farthest.x - (origPort?.x ?: origin.x), farthest.y - (origPort?.y ?: origin.y)) * 950).roundToInt()}cr)."
                } else {
                    "Sell carried Rare Trade Good $rtgName right here for peak distance bonus!"
                }
            }
            origin.rareTradeGood != null ->
                "${origin.name} stocks Rare Trade Good '${origin.rareTradeGood}' (450cr) — flip at an opposite quadrant for 1,200cr+!"
            else -> "No Rare Trade Good stocked here; look for ports with RTG charters."
        }

        val missingTalent = CrewTalent.entries.firstOrNull { t -> state.crew.none { it.talent == t } }
        val crewTip = if (missingTalent != null) {
            "Next high-value hire: ${missingTalent.label} (${missingTalent.desc}) in Ship & Crew (300cr)."
        } else {
            "Full specialist officer roster active — every ship & market modifier engaged!"
        }

        val interdictTip = analyzeInterdiction(state)

        return MeridianAnalysisSummary(
            topRoutes = ranked,
            contrabandRiskPct = contrabandRisk,
            rtgAdvice = rtgTip,
            crewAdvice = crewTip,
            interdictionAdvice = interdictTip
        )
    }

    fun computePatrolRiskPct(state: MeridianState, carryingContraband: Boolean): Int {
        val smugglerReduction = if (state.crew.any { it.talent == CrewTalent.SMUGGLERS_EYE }) 25 else 0
        val base = 38 + (if (carryingContraband) 18 else 0) - smugglerReduction
        return base.coerceIn(10, 78)
    }

    fun analyzeInterdiction(state: MeridianState): String {
        val enc = state.interdiction ?: return "Hyperspace lanes clear. Fuel ${state.fuel}/${state.maxFuel} • Hull ${state.hull}/${state.maxHull}."
        val gunMult = if (state.crew.any { it.talent == CrewTalent.MASTER_GUNNER }) 1.25f else 1.0f
        val estDmg = (state.cannonPower * gunMult + 8).roundToInt().coerceAtLeast(1)
        val turnsToKill = ((enc.enemyHull + estDmg - 1) / estDmg).coerceAtLeast(1)
        val incoming = (enc.enemyAttack - state.shields / 5).coerceAtLeast(4)
        val projectedDamage = incoming * (turnsToKill - 1)

        return when {
            turnsToKill <= 2 && state.hull > projectedDamage + 15 ->
                "Recommendation: BROADSIDE (~$estDmg dmg/salvo, $turnsToKill volley(s) to salvage +260cr). Stance: ${enc.enemyStance}."
            state.credits >= 180 && enc.isPatrol ->
                "Recommendation: BRIBE (180cr) — guarantees zero hull damage vs ${enc.enemyName}."
            else ->
                "Recommendation: BURN & FLEE (55% escape chance) or chip first since hull is ${state.hull}/${state.maxHull}."
        }
    }
}
