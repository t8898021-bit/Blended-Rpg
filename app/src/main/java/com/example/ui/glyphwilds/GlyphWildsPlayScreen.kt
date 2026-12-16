package com.example.ui.glyphwilds

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CatchingPokemon
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.glyphwilds.BattleViewState
import com.example.domain.glyphwilds.FovAndLighting
import com.example.domain.glyphwilds.OracleAlertBadge
import com.example.domain.glyphwilds.TileType
import com.example.domain.glyphwilds.WorldState
import com.example.ui.theme.ArcaneAmber
import com.example.ui.theme.AsciiRenderPreset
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
import com.example.viewmodel.GlyphSheetTab
import com.example.viewmodel.GlyphWildsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlyphWildsPlayScreen(
    viewModel: GlyphWildsViewModel,
    onExitToHub: () -> Unit,
    onOpenLegends: () -> Unit
) {
    val state by viewModel.worldState.collectAsStateWithLifecycle()
    val chunks by viewModel.loadedChunks.collectAsStateWithLifecycle()
    val visual by viewModel.visualSettings.collectAsStateWithLifecycle()
    val activeSheet by viewModel.activeSheet.collectAsStateWithLifecycle()
    val banner by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isOracleOpen by viewModel.isOracleOpen.collectAsStateWithLifecycle()
    val oracleTopic by viewModel.oracleTopic.collectAsStateWithLifecycle()
    val oracleAlerts by viewModel.oracleAlerts.collectAsStateWithLifecycle()
    val oracleBriefing by viewModel.oracleBriefing.collectAsStateWithLifecycle()
    val oracleQueryAnswer by viewModel.oracleQueryAnswer.collectAsStateWithLifecycle()

    BackHandler {
        if (isOracleOpen) {
            viewModel.closeOracle()
        } else if (activeSheet != null) {
            viewModel.openSheet(null)
        } else {
            viewModel.saveAndExitToHub(onExitToHub)
        }
    }

    val currentState = state
    if (currentState == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            Text("Generating procedural world...", style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val isExpanded = maxWidth >= 720.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // Top Telemetry Header
                TopWorldBar(
                    state = currentState,
                    preset = visual.asciiPreset,
                    onOpenOracle = { viewModel.openOracle("SITUATION") },
                    onCyclePreset = {
                        val all = AsciiRenderPreset.entries
                        val next = all[(all.indexOf(visual.asciiPreset) + 1) % all.size]
                        viewModel.setAsciiPreset(next)
                    },
                    onZoomIn = { viewModel.setMapZoom(visual.mapZoom + 0.15f) },
                    onZoomOut = { viewModel.setMapZoom(visual.mapZoom - 0.15f) },
                    onBack = { viewModel.saveAndExitToHub(onExitToHub) }
                )

                if (isExpanded) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Box(modifier = Modifier.weight(1.35f).fillMaxHeight()) {
                            AsciiMapViewport(
                                state = currentState,
                                chunks = chunks,
                                preset = visual.asciiPreset,
                                zoom = visual.mapZoom,
                                onTileTapStep = { dx, dy -> viewModel.moveOrAct(dx, dy) }
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(CharcoalSurface)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PartyHudStrip(
                                state = currentState,
                                onSwitchHero = { viewModel.switchActiveHero(it) }
                            )
                            OracleHudBadgeStrip(
                                state = currentState,
                                alerts = oracleAlerts,
                                onBadgeClick = { viewModel.openOracle(it) }
                            )
                            CombatLogBox(state = currentState, modifier = Modifier.weight(1f))
                            ActionAndControlDock(
                                state = currentState,
                                currentTileType = FovAndLighting.getTile(chunks, currentState.playerX, currentState.playerY)?.type,
                                leftHanded = visual.leftHandedDpad,
                                viewModel = viewModel
                            )
                        }
                    }
                } else {
                    PartyHudStrip(
                        state = currentState,
                        onSwitchHero = { viewModel.switchActiveHero(it) }
                    )
                    OracleHudBadgeStrip(
                        state = currentState,
                        alerts = oracleAlerts,
                        onBadgeClick = { viewModel.openOracle(it) }
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AsciiMapViewport(
                            state = currentState,
                            chunks = chunks,
                            preset = visual.asciiPreset,
                            zoom = visual.mapZoom,
                            onTileTapStep = { dx, dy -> viewModel.moveOrAct(dx, dy) }
                        )
                        // Subtle Preset Tag Badge
                        Surface(
                            color = CharcoalSurface.copy(alpha = 0.82f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = visual.asciiPreset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = ArcaneAmber,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    CombatLogBox(
                        state = currentState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .background(CharcoalSurface)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                    ActionAndControlDock(
                        state = currentState,
                        currentTileType = FovAndLighting.getTile(chunks, currentState.playerX, currentState.playerY)?.type,
                        leftHanded = visual.leftHandedDpad,
                        viewModel = viewModel
                    )
                }
            }

            // Battle-View Overlay when CombatMode == BATTLE_VIEW
            val bv = currentState.battleView
            if (bv != null && !currentState.isGameOver) {
                BattleViewOverlay(
                    state = currentState,
                    battle = bv,
                    onAction = { act, crystId -> viewModel.battleViewAction(act, crystId) }
                )
            }

            // Permadeath Morgue Overlay
            if (currentState.isGameOver) {
                PermadeathMorgueOverlay(
                    state = currentState,
                    onViewLegends = onOpenLegends,
                    onExitHub = onExitToHub
                )
            }

            // Feedback Banner
            if (banner != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateCard),
                    border = BorderStroke(1.dp, ArcaneAmber),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 64.dp, start = 16.dp, end = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(banner ?: "", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { viewModel.dismissBanner() }) {
                            Text("OK")
                        }
                    }
                }
            }
        }
    }

    if (activeSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.openSheet(null) },
            containerColor = CharcoalSurface
        ) {
            GlyphWildsSheetContainer(
                tab = activeSheet!!,
                state = currentState,
                onSelectTab = { viewModel.openSheet(it) },
                viewModel = viewModel
            )
        }
    }
    if (isOracleOpen) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeOracle() },
            containerColor = CharcoalSurface
        ) {
            OracleAdvisorSheet(
                briefing = oracleBriefing,
                activeTopic = oracleTopic,
                visual = visual,
                queryAnswer = oracleQueryAnswer,
                onSelectPersona = { viewModel.setAdvisorPersona(it) },
                onSelectTopic = { viewModel.selectOracleTopic(it) },
                onAskQuery = { viewModel.askOracle(it) },
                onSelectVerbosity = { viewModel.setAiFeedVerbosity(it) },
                onSelectAutonomy = { viewModel.setCompanionAutonomy(it) }
            )
        }
    }
}

@Composable
private fun OracleHudBadgeStrip(
    state: WorldState,
    alerts: List<OracleAlertBadge>,
    onBadgeClick: (String) -> Unit
) {
    val nearest = state.monsters
        .filter { FovAndLighting.distance(state.playerX, state.playerY, it.x, it.y) <= 6 }
        .minByOrNull { FovAndLighting.distance(state.playerX, state.playerY, it.x, it.y) }

    if (alerts.isEmpty() && nearest == null) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CharcoalSurface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (nearest != null) {
            AssistChip(
                onClick = { onBadgeClick("THREAT") },
                label = {
                    Text(
                        "${nearest.glyph} ${nearest.name}: ${nearest.lastIntentLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(nearest.element.glyphColorHex)
                    )
                },
                modifier = Modifier.testTag("nearest_intent_chip")
            )
        }
        alerts.forEach { badge ->
            AssistChip(
                onClick = { onBadgeClick(badge.topicKey) },
                label = {
                    Text(
                        badge.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(badge.colorHex)
                    )
                }
            )
        }
    }
}

@Composable
private fun TopWorldBar(
    state: WorldState,
    preset: AsciiRenderPreset,
    onOpenOracle: () -> Unit,
    onCyclePreset: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CharcoalSurface)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("play_save_exit_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Save and exit")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (state.currentDepth == 0) {
                    "${state.config.worldName} • Wild (${state.playerX},${state.playerY})"
                } else {
                    "${state.config.worldName} • Depth ${state.currentDepth}"
                },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Turn ${state.turnCount} • ${state.weather.label} • ${state.gold}g",
                style = MaterialTheme.typography.labelSmall,
                color = GoldCoin
            )
        }
        IconButton(onClick = onOpenOracle, modifier = Modifier.testTag("quick_oracle_btn")) {
            Icon(Icons.Default.Psychology, contentDescription = "Consult Offline Oracle", tint = VioletRune)
        }
        IconButton(onClick = onZoomOut, modifier = Modifier.testTag("zoom_out_btn")) {
            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out")
        }
        IconButton(onClick = onZoomIn, modifier = Modifier.testTag("zoom_in_btn")) {
            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in")
        }
        IconButton(onClick = onCyclePreset, modifier = Modifier.testTag("cycle_ascii_preset_btn")) {
            Icon(Icons.Default.Palette, contentDescription = "Switch ASCII preset (${preset.label})", tint = ArcaneAmber)
        }
    }
}

@Composable
private fun PartyHudStrip(
    state: WorldState,
    onSwitchHero: (Int) -> Unit
) {
    val hero = state.activeHero
    val carry = state.inventory.sumOf { (it.weight * it.quantity).toDouble() }.toFloat()
    val maxCarry = hero.maxCarryCapacity()
    val pet = state.creatures.firstOrNull { it.id == state.activeCreatureId }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SlateCard)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${hero.name} Lv.${hero.level} ${hero.heroClass.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArcaneAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("HP ${hero.hp}/${hero.maxHp}", style = MaterialTheme.typography.labelMedium, color = EmberCrimson)
                    Text("MP ${hero.mp}/${hero.maxMp}", style = MaterialTheme.typography.labelMedium, color = CyanAether)
                    Text(
                        "Wt ${carry.toInt()}/${maxCarry.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (carry > maxCarry) EmberCrimson else TextSecondary
                    )
                }
            }
            if (pet != null) {
                Surface(
                    color = CharcoalSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(pet.primaryElement.glyphColorHex))
                ) {
                    Text(
                        "${pet.glyph} ${pet.nickname} ${pet.hp}/${pet.maxHp}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(pet.primaryElement.glyphColorHex),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        if (state.heroes.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.heroes.forEachIndexed { idx, h ->
                    FilterChip(
                        selected = idx == state.activeHeroIndex,
                        onClick = { onSwitchHero(idx) },
                        label = { Text("${h.name} (${h.hp}/${h.maxHp})", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CombatLogBox(state: WorldState, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        state.combatLog.take(3).forEach { entry ->
            Text(
                text = "[${entry.turn}] ${entry.message}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(entry.colorHex),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActionAndControlDock(
    state: WorldState,
    currentTileType: TileType?,
    leftHanded: Boolean,
    viewModel: GlyphWildsViewModel
) {
    val activeCrystals = state.crystals.filter { !it.aspect.isSupport }.take(2)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CharcoalSurface)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Contextual smart action chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (currentTileType == TileType.DUNGEON_GATE || currentTileType == TileType.STAIRS_DOWN) {
                Button(
                    onClick = { viewModel.interactTile() },
                    colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmber),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("descend_btn")
                ) {
                    Text("Descend (>)", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (currentTileType == TileType.STAIRS_UP) {
                Button(
                    onClick = { viewModel.interactTile() },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAether),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("ascend_btn")
                ) {
                    Text("Ascend (<)", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (currentTileType == TileType.SHRINE || currentTileType == TileType.CAMPFIRE) {
                AssistChip(
                    onClick = { viewModel.interactTile() },
                    label = { Text(if (currentTileType == TileType.SHRINE) "Attune Shrine" else "Campfire Rest") }
                )
            }
            AssistChip(
                onClick = { viewModel.mineAdjacent() },
                label = { Text("Mine / Dig") },
                modifier = Modifier.testTag("mine_action_chip")
            )
            AssistChip(
                onClick = { viewModel.tameAdjacent() },
                label = { Text("Tame (&)") },
                modifier = Modifier.testTag("tame_action_chip")
            )
            activeCrystals.forEach { cryst ->
                AssistChip(
                    onClick = { viewModel.castCrystal(cryst.id) },
                    label = { Text(cryst.activeSpellName, color = Color(cryst.aspect.colorHex)) }
                )
            }
            if (state.waystones.isNotEmpty() && state.currentDepth == 0) {
                AssistChip(
                    onClick = { viewModel.fastTravelWaystone(state.waystones.first()) },
                    label = { Text("Waystone") }
                )
            }
        }

        // D-Pad + Sheet Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val dpadBlock: @Composable () -> Unit = {
                DpadCluster(
                    onMove = { dx, dy -> viewModel.moveOrAct(dx, dy) }
                )
            }
            val tabsBlock: @Composable () -> Unit = {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SheetButton("Pack", Icons.Default.Backpack, "sheet_pack_btn") { viewModel.openSheet(GlyphSheetTab.INVENTORY) }
                    SheetButton("Hero", Icons.Default.Person, "sheet_hero_btn") { viewModel.openSheet(GlyphSheetTab.CHARACTER) }
                    SheetButton("Crystals", Icons.Default.AutoAwesome, "sheet_crystals_btn") { viewModel.openSheet(GlyphSheetTab.CRYSTALS) }
                    SheetButton("Forge", Icons.Default.Build, "sheet_forge_btn") { viewModel.openSheet(GlyphSheetTab.FORGE) }
                    SheetButton("Squad", Icons.Default.Pets, "sheet_creatures_btn") { viewModel.openSheet(GlyphSheetTab.CREATURES) }
                    SheetButton("Quests", Icons.Default.TaskAlt, "sheet_quests_btn") { viewModel.openSheet(GlyphSheetTab.QUESTS) }
                }
            }

            if (leftHanded) {
                dpadBlock()
                Spacer(Modifier.width(8.dp))
                tabsBlock()
            } else {
                tabsBlock()
                Spacer(Modifier.width(8.dp))
                dpadBlock()
            }
        }
    }
}

@Composable
private fun SheetButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = Modifier.height(48.dp).testTag(tag)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun DpadCluster(onMove: (dx: Int, dy: Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalButton(
            onClick = { onMove(0, -1) },
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(48.dp).testTag("dpad_up")
        ) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move North") }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            FilledTonalButton(
                onClick = { onMove(-1, 0) },
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(48.dp).testTag("dpad_left")
            ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move West") }
            FilledTonalButton(
                onClick = { onMove(0, 0) },
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(48.dp).testTag("dpad_wait")
            ) { Text(".", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            FilledTonalButton(
                onClick = { onMove(1, 0) },
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(48.dp).testTag("dpad_right")
            ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move East") }
        }
        FilledTonalButton(
            onClick = { onMove(0, 1) },
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(48.dp).testTag("dpad_down")
        ) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move South") }
    }
}

@Composable
private fun BattleViewOverlay(
    state: WorldState,
    battle: BattleViewState,
    onAction: (String, String?) -> Unit
) {
    val enemy = battle.enemies.firstOrNull() ?: return
    val hero = state.activeHero
    val pet = state.creatures.firstOrNull { it.id == state.activeCreatureId } ?: state.creatures.firstOrNull()
    val firstCrystal = state.crystals.firstOrNull { !it.aspect.isSupport }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.94f))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateCard),
            border = BorderStroke(1.5.dp, Color(enemy.element.glyphColorHex)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("TACTICAL BATTLE-VIEW", style = MaterialTheme.typography.labelLarge, color = ArcaneAmber)
                    Text("${enemy.element.label} • Lv.${enemy.level}", style = MaterialTheme.typography.labelMedium, color = Color(enemy.element.glyphColorHex))
                }

                // Enemy Card
                Card(colors = CardDefaults.cardColors(containerColor = CharcoalSurface), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(enemy.glyph.toString(), style = MaterialTheme.typography.displaySmall, color = Color(enemy.element.glyphColorHex))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(enemy.name, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { (enemy.hp.toFloat() / enemy.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                color = Color(enemy.element.glyphColorHex),
                                modifier = Modifier.fillMaxWidth().height(8.dp)
                            )
                            Text("HP ${enemy.hp} / ${enemy.maxHp}  •  ATK ${enemy.attack}  DEF ${enemy.defense}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Spacer(Modifier.height(4.dp))
                            Text("AI Intent: ${battle.enemyIntentLabel} — ${battle.enemyIntentReason}", style = MaterialTheme.typography.labelSmall, color = ArcaneAmber)
                        }
                    }
                }

                Text(battle.lastActionLog, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

                // Hero & Companion status
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(colors = CardDefaults.cardColors(containerColor = CharcoalSurface), modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("@ ${hero.name}", style = MaterialTheme.typography.labelLarge, color = ArcaneAmber)
                            Text("HP ${hero.hp}/${hero.maxHp} • MP ${hero.mp}/${hero.maxMp}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (pet != null) {
                        Card(colors = CardDefaults.cardColors(containerColor = CharcoalSurface), modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${pet.glyph} ${pet.nickname}", style = MaterialTheme.typography.labelLarge, color = Color(pet.primaryElement.glyphColorHex))
                                Text("HP ${pet.hp}/${pet.maxHp} • ${pet.primaryElement.shortTag}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Actions
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onAction("ATTACK", null) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmberCrimson),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Strike") }

                    Button(
                        onClick = { onAction("CREATURE_MOVE", null) },
                        enabled = pet != null,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldMoss),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text(pet?.moves?.firstOrNull()?.name ?: "No Pet", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onAction("CRYSTAL_CAST", firstCrystal?.id) },
                        enabled = firstCrystal != null,
                        colors = ButtonDefaults.buttonColors(containerColor = VioletRune),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text(firstCrystal?.activeSpellName ?: "No Crystal", maxLines = 1, overflow = TextOverflow.Ellipsis) }

                    Button(
                        onClick = { onAction("TAME", null) },
                        enabled = enemy.isTamable,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldCoin),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.CatchingPokemon, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tame")
                    }
                }

                OutlinedButton(
                    onClick = { onAction("FLEE", null) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Explore, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Disengage / Flee")
                }
            }
        }
    }
}

@Composable
private fun PermadeathMorgueOverlay(
    state: WorldState,
    onViewLegends: () -> Unit,
    onExitHub: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.96f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateCard),
            border = BorderStroke(1.5.dp, EmberCrimson),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("† PERMADEATH CHRONICLE †", style = MaterialTheme.typography.headlineSmall, color = EmberCrimson)
                Text(state.config.worldName, style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
                Text(state.deathSummary ?: "Your expedition has fallen.", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Deepest Depth: ${state.deepestDepth}  •  Turns: ${state.turnCount}  •  Quests: ${state.questsCompletedCount}  •  Tamed: ${state.tamedCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Button(
                    onClick = onViewLegends,
                    colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmber),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Inspect Hall of Fallen Legends") }
                OutlinedButton(
                    onClick = onExitHub,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Return to Hub") }
            }
        }
    }
}
