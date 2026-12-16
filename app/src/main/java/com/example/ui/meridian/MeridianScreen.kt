package com.example.ui.meridian

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.meridian.Commodity
import com.example.domain.meridian.MeridianAnalysisSummary
import com.example.domain.meridian.MeridianState
import com.example.ui.theme.ArcaneAmber
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CyanAether
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.EmeraldMoss
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletRune
import com.example.viewmodel.MeridianTab
import com.example.viewmodel.MeridianViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeridianScreen(
    viewModel: MeridianViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val analysis by viewModel.analysis.collectAsStateWithLifecycle()
    val captains by viewModel.savedCaptains.collectAsStateWithLifecycle()
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()

    BackHandler {
        if (state != null) viewModel.exitCareer() else onBack()
    }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Meridian Guild: Sector Ledger", style = MaterialTheme.typography.titleLarge)
                        state?.let {
                            Text("Day ${it.day} • ${it.credits}cr • Fuel ${it.fuel}/${it.maxFuel} • Cargo ${it.usedCargo}/${it.cargoCapacity}", style = MaterialTheme.typography.labelSmall, color = GoldCoin)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CharcoalSurface),
                navigationIcon = {
                    IconButton(onClick = {
                        if (state != null) viewModel.exitCareer() else onBack()
                    }, modifier = Modifier.testTag("meridian_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        val cur = state
        if (cur == null) {
            MeridianCareerLobby(
                captains = captains,
                onNewCareer = { cap, ship -> viewModel.newCareer(cap, ship) },
                onLoadCareer = { viewModel.loadCareer(it) },
                modifier = Modifier.padding(padding)
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    ScrollableTabRow(selectedTabIndex = tab.ordinal, containerColor = CharcoalSurface, edgePadding = 6.dp) {
                        MeridianTab.entries.forEach { t ->
                            Tab(selected = tab == t, onClick = { viewModel.selectTab(t) }, text = { Text(t.label) })
                        }
                    }

                    when (tab) {
                        MeridianTab.SECTOR_MAP -> SectorMapTab(cur, viewModel)
                        MeridianTab.MARKET -> MarketAndPermitsTab(cur, viewModel)
                        MeridianTab.LEDGER_AI -> LedgerAiTab(cur, analysis, viewModel)
                        MeridianTab.CONTRACTS -> ContractsAndRtgTab(cur, viewModel)
                        MeridianTab.SHIP_CREW -> ShipAndCrewTab(cur, viewModel)
                    }
                }

                // Interdiction Encounter Overlay
                val enc = cur.interdiction
                if (enc != null) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(ObsidianBg.copy(alpha = 0.94f)).padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(colors = CardDefaults.cardColors(containerColor = SlateCard), border = BorderStroke(1.5.dp, EmberCrimson)) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("WARP INTERDICTION!", style = MaterialTheme.typography.headlineSmall, color = EmberCrimson)
                                Text("${enc.enemyName} (${enc.enemyFaction})", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
                                Text("Enemy Hull: ${enc.enemyHull}/${enc.enemyMaxHull} • Your Hull: ${cur.hull}/${cur.maxHull}", style = MaterialTheme.typography.labelLarge)
                                Text("Enemy Stance: ${enc.enemyStance} — ${enc.enemyIntentReason}", style = MaterialTheme.typography.labelMedium, color = CyanAether)
                                Text(enc.log, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                analysis?.interdictionAdvice?.let { advice ->
                                    Card(colors = CardDefaults.cardColors(containerColor = CharcoalSurface), border = BorderStroke(1.dp, EmeraldMoss.copy(alpha = 0.6f))) {
                                        Text(advice, style = MaterialTheme.typography.labelMedium, color = EmeraldMoss, modifier = Modifier.padding(10.dp))
                                    }
                                }
                                Button(onClick = { viewModel.resolveInterdiction("BROADSIDE") }, colors = ButtonDefaults.buttonColors(containerColor = EmberCrimson), modifier = Modifier.fillMaxWidth()) {
                                    Text("Fire Plasma Broadsides")
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { viewModel.resolveInterdiction("BRIBE") }, modifier = Modifier.weight(1f)) {
                                        Text("Bribe (180cr)")
                                    }
                                    OutlinedButton(onClick = { viewModel.resolveInterdiction("FLEE") }, modifier = Modifier.weight(1f)) {
                                        Text("Burn & Flee")
                                    }
                                }
                            }
                        }
                    }
                }

                if (toast != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateCard),
                        border = BorderStroke(1.dp, ArcaneAmber),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(toast ?: "", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = { viewModel.dismissToast() }) { Text("OK") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MeridianCareerLobby(
    captains: List<com.example.data.local.MeridianCaptainEntity>,
    onNewCareer: (String, String) -> Unit,
    onLoadCareer: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var capName by remember { mutableStateOf("Capt. Mercer") }
    var shipName by remember { mutableStateOf("SS Starlark") }

    LazyColumn(modifier = modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), border = BorderStroke(1.dp, CyanAether)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Commission New Star Trader", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
                    OutlinedTextField(value = capName, onValueChange = { capName = it }, label = { Text("Captain Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = shipName, onValueChange = { shipName = it }, label = { Text("Vessel Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onNewCareer(capName, shipName) },
                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmber),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("new_meridian_btn")
                    ) { Text("Launch Sector Ledger") }
                }
            }
        }
        if (captains.isNotEmpty()) {
            item { Text("Active Captain Ledgers", style = MaterialTheme.typography.titleMedium, color = CyanAether) }
            items(captains, key = { it.captainId }) { cap ->
                Card(colors = CardDefaults.cardColors(containerColor = SlateCard), onClick = { onLoadCareer(cap.captainId) }, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("${cap.captainName} • ${cap.shipName}", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
                            Text("Docked: ${cap.currentPortName} • Day ${cap.turnDay}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Text("${cap.credits}cr", style = MaterialTheme.typography.labelLarge, color = GoldCoin)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectorMapTab(state: MeridianState, viewModel: MeridianViewModel) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), border = BorderStroke(1.dp, SlateBorder)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Docked: ${state.currentPort.name} (${state.currentPort.economy.label})", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
                    Text("Faction: ${state.currentPort.faction.label} • Trade Law ${state.currentPort.tradeLaw} • Rumor: ${state.currentPort.activeRumor}", style = MaterialTheme.typography.labelMedium, color = CyanAether)
                    Spacer(Modifier.height(8.dp))
                    Canvas(modifier = Modifier.fillMaxWidth().height(170.dp).background(ObsidianBg)) {
                        for (p in state.ports) {
                            val cx = p.x * size.width
                            val cy = p.y * size.height
                            val isHere = p.id == state.currentPortId
                            drawCircle(
                                color = if (isHere) ArcaneAmber else Color(p.economy.colorHex),
                                radius = if (isHere) 12f else 8f,
                                center = Offset(cx, cy)
                            )
                            if (state.activeContract?.targetPortId == p.id) {
                                drawCircle(
                                    color = GoldCoin,
                                    radius = 16f,
                                    center = Offset(cx, cy),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f)
                                )
                            }
                        }
                    }
                }
            }
        }
        items(state.ports.filter { it.id != state.currentPortId }, key = { it.id }) { port ->
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${port.name} • ${port.quadrant}", style = MaterialTheme.typography.titleMedium, color = Color(port.economy.colorHex))
                        Text("${port.economy.label} • ${port.faction.label} (Law ${port.tradeLaw})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Text("Rumor: ${port.activeRumor}", style = MaterialTheme.typography.bodyMedium, color = ArcaneAmber)
                    }
                    Button(onClick = { viewModel.warpTo(port) }) { Text("Warp") }
                }
            }
        }
    }
}

@Composable
private fun MarketAndPermitsTab(state: MeridianState, viewModel: MeridianViewModel) {
    val port = state.currentPort
    val permit = state.factionPermits[port.faction.name] ?: 1
    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), border = BorderStroke(1.dp, CyanAether)) {
                Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${port.faction.label} Permit: Rank $permit/4", style = MaterialTheme.typography.titleMedium, color = CyanAether)
                        Text("Trade Law ${port.tradeLaw} • Rep ${state.factionRep[port.faction.name] ?: 10}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Button(onClick = { viewModel.buyPermit() }, enabled = permit < 4) {
                        Text(if (permit >= 4) "Max" else "Upgrade (${permit * 350}cr)")
                    }
                }
            }
        }
        items(Commodity.entries) { comm ->
            val price = port.priceMap[comm.name] ?: comm.basePrice
            val held = state.cargo[comm.name] ?: 0
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${comm.label}${if (comm.isContraband) " [CONTRABAND]" else ""}", style = MaterialTheme.typography.titleMedium, color = if (comm.isContraband) VioletRune else ArcaneAmber)
                        Text("Price: ${price}cr • Held: $held • Law Req: Lv.${comm.legalityLevel}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { viewModel.buy(comm, 1) }) { Text("+1") }
                        OutlinedButton(onClick = { viewModel.buy(comm, 5) }) { Text("+5") }
                        Button(onClick = { viewModel.sell(comm, 1) }, enabled = held > 0, colors = ButtonDefaults.buttonColors(containerColor = EmeraldMoss)) { Text("Sell") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContractsAndRtgTab(state: MeridianState, viewModel: MeridianViewModel) {
    val port = state.currentPort
    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), border = BorderStroke(1.dp, GoldCoin)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Rare Trade Goods (RTGs)", style = MaterialTheme.typography.titleMedium, color = GoldCoin)
                    if (port.rareTradeGood != null) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Available: ${port.rareTradeGood} (450cr)", style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = { viewModel.buyRtg() }) { Text("Acquire") }
                        }
                    }
                    state.rareGoodsCarried.forEach { entry ->
                        val name = entry.substringBefore("|")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Carrying: $name", style = MaterialTheme.typography.bodyMedium, color = EmeraldMoss)
                            Button(onClick = { viewModel.sellRtg(entry) }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldMoss)) { Text("Sell Here") }
                        }
                    }
                }
            }
        }
        if (state.activeContract != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = SlateCard), border = BorderStroke(1.dp, EmeraldMoss)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("ACTIVE CONTRACT: ${state.activeContract.title}", style = MaterialTheme.typography.titleMedium, color = EmeraldMoss)
                        Text(state.activeContract.desc, style = MaterialTheme.typography.bodyMedium)
                        Text("Reward: ${state.activeContract.rewardCredits}cr • +${state.activeContract.repGain} Rep", style = MaterialTheme.typography.labelSmall, color = GoldCoin)
                    }
                }
            }
        }
        item { Text("Port Guild Contracts", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber) }
        items(state.contracts, key = { it.id }) { ctr ->
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ctr.title, style = MaterialTheme.typography.titleMedium)
                        Text(ctr.desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Text("Pay: ${ctr.rewardCredits}cr • +${ctr.repGain} ${ctr.faction.label} Rep", style = MaterialTheme.typography.labelSmall, color = GoldCoin)
                    }
                    Button(onClick = { viewModel.acceptContract(ctr) }, enabled = state.activeContract == null) {
                        Text("Accept")
                    }
                }
            }
        }
    }
}

@Composable
private fun ShipAndCrewTab(state: MeridianState, viewModel: MeridianViewModel) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), border = BorderStroke(1.dp, CyanAether)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${state.shipName} • Hull ${state.hull}/${state.maxHull} • Shields ${state.shields}", style = MaterialTheme.typography.titleMedium, color = CyanAether)
                    Text("Cargo ${state.usedCargo}/${state.cargoCapacity} • Broadside Power ${state.cannonPower}", style = MaterialTheme.typography.labelLarge)
                    Button(onClick = { viewModel.refuelRepair() }, modifier = Modifier.fillMaxWidth()) { Text("Refuel & Repair Ship") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { viewModel.upgradeModule("CARGO") }, modifier = Modifier.weight(1f)) { Text("+Cargo 350cr") }
                        OutlinedButton(onClick = { viewModel.upgradeModule("CANNON") }, modifier = Modifier.weight(1f)) { Text("+Guns 400cr") }
                        OutlinedButton(onClick = { viewModel.upgradeModule("CREW") }, modifier = Modifier.weight(1f)) { Text("+Crew 300cr") }
                    }
                }
            }
        }
        item { Text("Recruited Officers & Talents", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber) }
        items(state.crew, key = { it.id }) { officer ->
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${officer.name} — ${officer.role}", style = MaterialTheme.typography.titleMedium)
                    Text("${officer.talent.label}: ${officer.talent.desc}", style = MaterialTheme.typography.bodyMedium, color = EmeraldMoss)
                }
            }
        }
    }
}

@Composable
private fun LedgerAiTab(
    state: MeridianState,
    analysis: MeridianAnalysisSummary?,
    viewModel: MeridianViewModel
) {
    if (analysis == null) return
    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), border = BorderStroke(1.dp, CyanAether)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("MERIDIAN LEDGER AI ANALYST", style = MaterialTheme.typography.titleMedium, color = CyanAether)
                    Text("Docked: ${state.currentPort.name} • Contraband Patrol Risk: ${analysis.contrabandRiskPct}%", style = MaterialTheme.typography.labelLarge, color = if (analysis.contrabandRiskPct > 45) EmberCrimson else EmeraldMoss)
                    Text("RTG Advisory: ${analysis.rtgAdvice}", style = MaterialTheme.typography.bodyMedium, color = GoldCoin)
                    Text("Crew Synergy: ${analysis.crewAdvice}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
        item {
            Text("Top Profitable Trade Routes from ${state.currentPort.name}", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
        }
        items(analysis.topRoutes, key = { "${it.toPort.id}_${it.commodity.name}" }) { route ->
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "${route.commodity.label} → ${route.toPort.name}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (route.isLegal) ArcaneAmber else VioletRune
                        )
                        Text(
                            "Buy ${route.buyPrice}cr → Sell ${route.sellPrice}cr (+${route.netProfitPerUnit}cr/unit)",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldMoss
                        )
                        Text(
                            "Fuel -${route.fuelCost} • Patrol Risk ${route.patrolRiskPct}% • ${route.note}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Button(onClick = { viewModel.warpTo(route.toPort) }) {
                        Text("Warp")
                    }
                }
            }
        }
    }
}
