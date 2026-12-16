package com.example.domain.meridian

import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

object MeridianEngine {

    fun createNewCaptain(captainName: String, shipName: String, seed: Long): MeridianState {
        val rng = Random(seed)
        val portSpecs = listOf(
            QuadSpec("New Ceres", "Core Rim", 0.18f, 0.22f, PortEconomy.AGRI, MeridianFaction.SOLARI, 2, "Golden Silks"),
            QuadSpec("Hephaestus IV", "Core Rim", 0.36f, 0.30f, PortEconomy.FORGE, MeridianFaction.VANGUARD, 2, null),
            QuadSpec("Aether Spire", "High Reach", 0.56f, 0.18f, PortEconomy.TECH, MeridianFaction.AEGIS, 4, "Chrono-Lenses"),
            QuadSpec("Kestrel Deep", "Belt Sector", 0.72f, 0.40f, PortEconomy.MINING, MeridianFaction.VANGUARD, 2, null),
            QuadSpec("Vesper Drift", "Shadow Fringe", 0.85f, 0.22f, PortEconomy.BLACK_MARKET, MeridianFaction.FREEHAVEN, 5, "Void Amber"),
            QuadSpec("Solace Prime", "Core Rim", 0.22f, 0.58f, PortEconomy.AGRI, MeridianFaction.SOLARI, 3, null),
            QuadSpec("Foundry Nine", "Belt Sector", 0.48f, 0.65f, PortEconomy.FORGE, MeridianFaction.VANGUARD, 3, "Sunsteel Slabs"),
            QuadSpec("Cygnus Station", "High Reach", 0.75f, 0.72f, PortEconomy.TECH, MeridianFaction.AEGIS, 4, null),
            QuadSpec("Null Haven", "Shadow Fringe", 0.32f, 0.84f, PortEconomy.BLACK_MARKET, MeridianFaction.FREEHAVEN, 5, "Smuggled Relics"),
            QuadSpec("Meridian Exchange", "Central Axis", 0.52f, 0.45f, PortEconomy.TECH, MeridianFaction.SOLARI, 3, "Imperial Charter")
        )

        val rumors = listOf("Ore Shortage (+Alloys)", "Harvest Surplus (-Food)", "Guild Embargo (+Munitions)", "Tech Boom (+Pulse)", "Calm Lanes")
        val ports = portSpecs.mapIndexed { idx, spec ->
            val prices = buildPortPrices(spec.econ, rng)
            StarPort(
                id = "port_$idx",
                name = spec.name,
                quadrant = spec.quadrant,
                x = spec.x,
                y = spec.y,
                economy = spec.econ,
                faction = spec.faction,
                tradeLaw = spec.law,
                activeRumor = rumors.random(rng),
                priceMap = prices,
                rareTradeGood = spec.rtg
            )
        }

        val starterOfficer = CrewOfficer("off_0", "Vex Lorne", "Quartermaster", CrewTalent.MARKET_CONFIDANT, 0)
        val initialContracts = generateContracts(ports, "port_9", rng)

        return MeridianState(
            captainId = "cap_${System.nanoTime()}",
            captainName = captainName.ifBlank { "Capt. Mercer" },
            shipName = shipName.ifBlank { "SS Starlark" },
            seed = seed,
            crew = listOf(starterOfficer),
            ports = ports,
            currentPortId = "port_9",
            contracts = initialContracts,
            captainLog = listOf("Docked at Meridian Exchange. Check Markets, Permits, & Contracts before jumping.")
        )
    }

    private data class QuadSpec(
        val name: String,
        val quadrant: String,
        val x: Float,
        val y: Float,
        val econ: PortEconomy,
        val faction: MeridianFaction,
        val law: Int,
        val rtg: String?
    )

    private fun buildPortPrices(econ: PortEconomy, rng: Random): Map<String, Int> {
        return Commodity.entries.associate { comm ->
            val mult = when (econ) {
                PortEconomy.AGRI -> when (comm) {
                    Commodity.FOOD_RATIONS, Commodity.BIO_MEDS -> 0.65f
                    Commodity.PULSE_COMPONENTS, Commodity.RESTRICTED_MUNITIONS -> 1.38f
                    else -> 1.05f
                }
                PortEconomy.FORGE -> when (comm) {
                    Commodity.REFINED_ALLOYS, Commodity.RESTRICTED_MUNITIONS -> 0.68f
                    Commodity.FOOD_RATIONS, Commodity.LUXURY_SILKS -> 1.42f
                    else -> 1.0f
                }
                PortEconomy.TECH -> when (comm) {
                    Commodity.PULSE_COMPONENTS, Commodity.BIO_MEDS -> 0.72f
                    Commodity.VOID_CRYSTALS, Commodity.LUXURY_SILKS -> 1.40f
                    else -> 1.0f
                }
                PortEconomy.MINING -> when (comm) {
                    Commodity.VOID_CRYSTALS, Commodity.REFINED_ALLOYS -> 0.65f
                    Commodity.FOOD_RATIONS, Commodity.BIO_MEDS -> 1.45f
                    else -> 1.05f
                }
                PortEconomy.BLACK_MARKET -> when (comm) {
                    Commodity.SHADOW_SPICE -> 0.72f
                    Commodity.RESTRICTED_MUNITIONS -> 1.35f
                    else -> 1.15f
                }
            }
            val jitter = 0.88f + rng.nextFloat() * 0.24f
            comm.name to (comm.basePrice * mult * jitter).roundToInt().coerceAtLeast(10)
        }
    }

    private fun generateContracts(ports: List<StarPort>, currentPortId: String, rng: Random): List<SectorContract> {
        val others = ports.filter { it.id != currentPortId }.shuffled(rng).take(3)
        val types = listOf("Urgent Freight", "Blockade Runner", "Bounty Recon", "Diplomatic Courier")
        return others.mapIndexed { idx, dest ->
            val type = types[idx % types.size]
            val reward = 240 + rng.nextInt(120, 420)
            SectorContract(
                id = "ctr_${System.nanoTime()}_$idx",
                title = "$type → ${dest.name}",
                contractType = type,
                targetPortId = dest.id,
                targetPortName = dest.name,
                faction = dest.faction,
                rewardCredits = reward,
                repGain = 15 + idx * 5,
                desc = "Deliver guild dispatch & manifest to ${dest.name} (${dest.quadrant})."
            )
        }
    }

    fun buyCommodity(state: MeridianState, comm: Commodity, qty: Int): Pair<MeridianState, String> {
        val port = state.currentPort
        val price = port.priceMap[comm.name] ?: comm.basePrice
        val total = price * qty
        if (state.usedCargo + qty > state.cargoCapacity) return state to "Cargo hold full! Upgrade ship cargo bay."
        if (state.credits < total) return state to "Need $total credits (have ${state.credits})."

        val newCargo = state.cargo.toMutableMap()
        newCargo[comm.name] = (newCargo[comm.name] ?: 0) + qty
        val msg = "Purchased ${qty}× ${comm.label} for ${total}cr."
        return state.copy(credits = state.credits - total, cargo = newCargo, captainLog = (listOf(msg) + state.captainLog).take(25)) to msg
    }

    fun sellCommodity(state: MeridianState, comm: Commodity, qty: Int): Pair<MeridianState, String> {
        val held = state.cargo[comm.name] ?: 0
        if (held < qty) return state to "You only hold $held× ${comm.label}."
        val port = state.currentPort
        val permit = state.factionPermits[port.faction.name] ?: 1

        // Trade Law check (Star Trader classic legality!)
        if (port.economy != PortEconomy.BLACK_MARKET && comm.legalityLevel > permit && comm.legalityLevel >= port.tradeLaw) {
            return state to "Restricted by ${port.faction.label} Trade Law! Need Permit Rank ${comm.legalityLevel} or sell at a Black Market."
        }

        val confidantBonus = if (state.crew.any { it.talent == CrewTalent.MARKET_CONFIDANT }) 1.12f else 1.0f
        val blackBonus = if (comm.isContraband && port.economy == PortEconomy.BLACK_MARKET) 1.35f else 1.0f
        val price = ((port.priceMap[comm.name] ?: comm.basePrice) * confidantBonus * blackBonus).roundToInt()
        val payout = price * qty

        val newCargo = state.cargo.toMutableMap()
        if (held - qty <= 0) newCargo.remove(comm.name) else newCargo[comm.name] = held - qty

        val newRep = state.factionRep.toMutableMap()
        newRep[port.faction.name] = (newRep[port.faction.name] ?: 10) + (if (comm.isContraband) -5 else 2)

        val msg = "Sold ${qty}× ${comm.label} for +${payout}cr!"
        return state.copy(
            credits = state.credits + payout,
            cargo = newCargo,
            factionRep = newRep,
            captainLog = (listOf(msg) + state.captainLog).take(25)
        ) to msg
    }

    fun buyRareTradeGood(state: MeridianState): Pair<MeridianState, String> {
        val port = state.currentPort
        val rtg = port.rareTradeGood ?: return state to "No Rare Trade Good available at ${port.name}."
        val entry = "$rtg|${port.id}"
        if (entry in state.rareGoodsCarried) return state to "Already carrying $rtg from ${port.name}."
        if (state.usedCargo + 2 > state.cargoCapacity) return state to "Need 2 free cargo space for $rtg."
        val cost = 450
        if (state.credits < cost) return state to "Need ${cost}cr to acquire $rtg."
        val msg = "Acquired Rare Trade Good: $rtg! Haul to distant ports for massive profit."
        return state.copy(
            credits = state.credits - cost,
            rareGoodsCarried = state.rareGoodsCarried + entry,
            captainLog = (listOf(msg) + state.captainLog).take(25)
        ) to msg
    }

    fun sellRareTradeGood(state: MeridianState, entry: String): Pair<MeridianState, String> {
        val parts = entry.split("|")
        val name = parts.firstOrNull() ?: entry
        val originId = parts.getOrNull(1)
        if (originId == state.currentPortId) return state to "Sell $name at a DIFFERENT port for profit!"
        val origin = state.ports.firstOrNull { it.id == originId }
        val dist = if (origin != null) hypot(origin.x - state.currentPort.x, origin.y - state.currentPort.y) else 0.5f
        val payout = (650 + dist * 950).roundToInt()
        val msg = "Delivered Rare Trade Good $name for +${payout}cr!"
        return state.copy(
            credits = state.credits + payout,
            rareGoodsCarried = state.rareGoodsCarried - entry,
            captainLog = (listOf(msg) + state.captainLog).take(25)
        ) to msg
    }

    fun buyFactionPermit(state: MeridianState): Pair<MeridianState, String> {
        val fac = state.currentPort.faction
        val cur = state.factionPermits[fac.name] ?: 1
        if (cur >= 4) return state to "Already hold maximum Rank 4 Permit with ${fac.label}."
        val cost = cur * 350
        if (state.credits < cost) return state to "Permit Rank ${cur + 1} costs ${cost}cr."
        val newPermits = state.factionPermits.toMutableMap().apply { put(fac.name, cur + 1) }
        val msg = "Issued ${fac.label} Trade Permit Rank ${cur + 1}!"
        return state.copy(credits = state.credits - cost, factionPermits = newPermits, captainLog = (listOf(msg) + state.captainLog).take(25)) to msg
    }

    fun warpToPort(state: MeridianState, targetPort: StarPort): MeridianState {
        if (targetPort.id == state.currentPortId) return state
        val dist = hypot(targetPort.x - state.currentPort.x, targetPort.y - state.currentPort.y)
        val navDiscount = if (state.crew.any { it.talent == CrewTalent.NAVIGATOR }) 0.8f else 1.0f
        val fuelCost = ((10 + dist * 42) * navDiscount).roundToInt().coerceAtLeast(6)
        if (state.fuel < fuelCost) {
            return state.copy(captainLog = (listOf("Insufficient fuel ($fuelCost needed)! Refuel at current port.") + state.captainLog).take(25))
        }

        val rng = Random(state.seed xor state.day.toLong())
        val hasContraband = state.cargo.keys.any { k -> Commodity.valueOf(k).isContraband }
        val smugglerBonus = if (state.crew.any { it.talent == CrewTalent.SMUGGLERS_EYE }) 25 else 0
        val interdictRoll = rng.nextInt(100) + (if (hasContraband) 18 else 0) - smugglerBonus

        // Check if interdicted mid-warp
        if (interdictRoll > 62) {
            val isPatrol = hasContraband && rng.nextBoolean()
            val enc = InterdictionEncounter(
                enemyName = if (isPatrol) "${targetPort.faction.label} Customs Cutter" else listOf("Void Corsair Raider", "Xeno Stalker Skiff", "Syndicate Interceptor").random(rng),
                enemyFaction = if (isPatrol) targetPort.faction.label else "Deep Void Pirates",
                isPatrol = isPatrol,
                enemyHull = 75 + state.day * 2,
                enemyMaxHull = 75 + state.day * 2,
                enemyAttack = 14 + state.day / 2,
                log = if (isPatrol) "Customs Patrol hailing! Contraband scan imminent!" else "Hostile raiders emerged from warp wake!"
            )
            return state.copy(
                fuel = state.fuel - fuelCost,
                day = state.day + 2,
                currentPortId = targetPort.id,
                interdiction = enc
            )
        }

        return finishArrival(state, targetPort, fuelCost, rng)
    }

    private fun finishArrival(state: MeridianState, targetPort: StarPort, fuelCost: Int, rng: Random): MeridianState {
        val engHeal = if (state.crew.any { it.talent == CrewTalent.CHIEF_ENGINEER }) 6 else 0
        var credits = state.credits
        var activeCtr = state.activeContract
        val repMap = state.factionRep.toMutableMap()
        val logs = state.captainLog.toMutableList()

        if (activeCtr != null && activeCtr.targetPortId == targetPort.id) {
            credits += activeCtr.rewardCredits
            repMap[activeCtr.faction.name] = (repMap[activeCtr.faction.name] ?: 10) + activeCtr.repGain
            logs.add(0, "Contract Complete: ${activeCtr.title}! +${activeCtr.rewardCredits}cr & +${activeCtr.repGain} Rep!")
            activeCtr = null
        }

        // Refresh prices & contracts on arrival
        val refreshedPorts = state.ports.map { p ->
            if (p.id == targetPort.id) p.copy(priceMap = buildPortPrices(p.economy, rng)) else p
        }
        val newContracts = generateContracts(refreshedPorts, targetPort.id, rng)
        logs.add(0, "Arrived at ${targetPort.name} (${targetPort.economy.label}, Law ${targetPort.tradeLaw}). Fuel -$fuelCost.")

        return state.copy(
            day = state.day + 2,
            credits = credits,
            fuel = (state.fuel - fuelCost).coerceAtLeast(0),
            hull = (state.hull + engHeal).coerceAtMost(state.maxHull),
            shields = state.maxShields,
            ports = refreshedPorts,
            currentPortId = targetPort.id,
            contracts = newContracts,
            activeContract = activeCtr,
            factionRep = repMap,
            captainLog = logs.take(25)
        )
    }

    fun resolveInterdictionAction(state: MeridianState, action: String): MeridianState {
        val enc = state.interdiction ?: return state
        val rng = Random(state.seed xor System.nanoTime())
        when (action) {
            "BRIBE" -> {
                val cost = 180
                if (state.credits < cost) {
                    return state.copy(interdiction = enc.copy(log = "Need ${cost}cr to bribe! Fight or flee!"))
                }
                return state.copy(
                    credits = state.credits - cost,
                    interdiction = null,
                    captainLog = (listOf("Bribed ${enc.enemyName} (${cost}cr) and slipped into ${state.currentPort.name}.") + state.captainLog).take(25)
                )
            }
            "FLEE" -> {
                return if (rng.nextInt(100) < 55) {
                    state.copy(
                        interdiction = null,
                        captainLog = (listOf("Burned thrusters and escaped ${enc.enemyName}!") + state.captainLog).take(25)
                    )
                } else {
                    val dmg = enc.enemyAttack
                    state.copy(
                        hull = (state.hull - dmg).coerceAtLeast(10),
                        interdiction = enc.copy(log = "Escape failed! Took $dmg hull damage!")
                    )
                }
            }
            "BROADSIDE" -> {
                val gunMult = if (state.crew.any { it.talent == CrewTalent.MASTER_GUNNER }) 1.25f else 1.0f
                val dmg = (state.cannonPower * gunMult + rng.nextInt(4, 12)).roundToInt()
                var newEnemyHull = enc.enemyHull - dmg
                if (newEnemyHull <= 0) {
                    val bounty = 220 + rng.nextInt(40, 140)
                    return state.copy(
                        credits = state.credits + bounty,
                        interdiction = null,
                        captainLog = (listOf("Destroyed ${enc.enemyName} in broadside duel! Salvaged +${bounty}cr!") + state.captainLog).take(25)
                    )
                }

                val lowEnemy = newEnemyHull <= (enc.enemyMaxHull * 0.35f).roundToInt()
                val nextStance: String
                val nextReason: String
                val incoming: Int
                val extraNote: String

                if (lowEnemy && rng.nextBoolean()) {
                    val repair = 10
                    newEnemyHull = (newEnemyHull + repair).coerceAtMost(enc.enemyMaxHull)
                    incoming = ((enc.enemyAttack * 0.65f) - state.shields / 5f).roundToInt().coerceAtLeast(3)
                    nextStance = "Emergency Shield Repair"
                    nextReason = "Enemy hull critical (<35%); diverting power to emergency repairs (+10 hull)"
                    extraNote = " Enemy diverted power to +10 emergency repair!"
                } else if (!enc.isPatrol && lowEnemy) {
                    incoming = ((enc.enemyAttack * 1.25f) - state.shields / 5f).roundToInt().coerceAtLeast(5)
                    nextStance = "Desperate Ram & Barrage"
                    nextReason = "Corsair captain risking all-out heavy broadsides"
                    extraNote = " Enemy triggered Desperate Barrage!"
                } else {
                    incoming = (enc.enemyAttack - state.shields / 5).coerceAtLeast(4)
                    nextStance = if (enc.isPatrol) "Customs Lockdown" else "Broadside Ready"
                    nextReason = if (enc.isPatrol) "Scanning cargo while firing warning salvos" else "Maintaining broadside battery cadence"
                    extraNote = ""
                }

                return state.copy(
                    hull = (state.hull - incoming).coerceAtLeast(5),
                    interdiction = enc.copy(
                        enemyHull = newEnemyHull,
                        enemyStance = nextStance,
                        enemyIntentReason = nextReason,
                        log = "Broadside hit for $dmg dmg!$extraNote Countered for $incoming hull dmg!"
                    )
                )
            }
        }
        return state
    }

    fun refuelAndRepair(state: MeridianState): Pair<MeridianState, String> {
        val fuelNeed = state.maxFuel - state.fuel
        val hullNeed = state.maxHull - state.hull
        val cost = (fuelNeed * 2 + hullNeed * 3).coerceAtLeast(0)
        if (cost == 0) return state to "Ship fuel and hull already at 100%."
        if (state.credits < cost) return state to "Full refuel & repair costs ${cost}cr."
        val msg = "Refueled & repaired ship to 100% (-${cost}cr)."
        return state.copy(credits = state.credits - cost, fuel = state.maxFuel, hull = state.maxHull, captainLog = (listOf(msg) + state.captainLog).take(25)) to msg
    }

    fun upgradeShipModule(state: MeridianState, kind: String): Pair<MeridianState, String> {
        return when (kind) {
            "CARGO" -> {
                if (state.credits < 350) return state to "Cargo expansion costs 350cr."
                state.copy(credits = state.credits - 350, cargoCapacity = state.cargoCapacity + 12) to "Expanded Cargo Hold (+12 capacity)!"
            }
            "CANNON" -> {
                if (state.credits < 400) return state to "Plasma Broadside upgrade costs 400cr."
                state.copy(credits = state.credits - 400, cannonPower = state.cannonPower + 8) to "Upgraded Pulse Cannons (+8 Broadside Power)!"
            }
            "CREW" -> {
                val talent = CrewTalent.entries.firstOrNull { t -> state.crew.none { it.talent == t } }
                    ?: return state to "All specialist crew roles already filled!"
                if (state.credits < 300) return state to "Recruiting ${talent.label} costs 300cr."
                val officer = CrewOfficer("off_${System.nanoTime()}", listOf("Kira Vance", "Doran Kade", "Sora Tane", "Mako Wren").random(), talent.label, talent, 300)
                state.copy(credits = state.credits - 300, crew = state.crew + officer) to "Recruited ${officer.name} (${talent.label})!"
            }
            else -> state to "Unknown upgrade."
        }
    }
}
