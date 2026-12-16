package com.example.ui.hub

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AdvisorPersona
import com.example.data.local.AiFeedVerbosity
import com.example.data.local.CompanionAutonomy
import com.example.data.local.VoidloopVoice
import com.example.ui.theme.ArcaneAmber
import com.example.ui.theme.AsciiRenderPreset
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CyanAether
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.EmeraldMoss
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletRune
import com.example.viewmodel.GlyphWildsViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HubScreen(
    viewModel: GlyphWildsViewModel,
    onNewWorld: () -> Unit,
    onResumeWorld: (String) -> Unit,
    onOpenLegends: () -> Unit,
    onOpenCodex: () -> Unit,
    onOpenVoidloop: () -> Unit,
    onOpenMeridian: () -> Unit
) {
    val worlds by viewModel.savedWorlds.collectAsStateWithLifecycle()
    val visual by viewModel.visualSettings.collectAsStateWithLifecycle()
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("GLYPHWILDS", style = MaterialTheme.typography.titleLarge, color = ArcaneAmber)
                        Text("100% Offline • Single-Device RPG Sandbox", style = MaterialTheme.typography.labelSmall, color = EmeraldMoss)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CharcoalSurface),
                actions = {
                    IconButton(onClick = { showSettings = true }, modifier = Modifier.testTag("hub_settings_btn")) {
                        Icon(Icons.Default.Settings, contentDescription = "Visual and control settings")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Spacer(Modifier.height(6.dp))
                    // Hero ASCII Banner Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateCard),
                        border = BorderStroke(1.dp, ArcaneAmber.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .background(
                                    Brush.verticalGradient(
                                        listOf(CharcoalSurface, SlateCard)
                                    )
                                )
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "@  #  *  &  >  D",
                                style = MaterialTheme.typography.headlineSmall,
                                color = ArcaneAmber
                            )
                            Text("Angband-Variant Procedural Sandbox", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Delve infinite or finite ASCII wilds, mine ores & soulless FF7-style leveling crystals, forge custom Morrowind enchantments, tame elemental creatures, and brave Permadeath.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Button(
                                onClick = onNewWorld,
                                colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmber),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("hub_new_world_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Text("  Forge New GlyphWilds World", style = MaterialTheme.typography.titleMedium)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = onOpenLegends,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("hub_legends_btn")
                                ) {
                                    Icon(Icons.Default.HistoryEdu, contentDescription = null)
                                    Text("  Fallen Legends")
                                }
                                OutlinedButton(
                                    onClick = onOpenCodex,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("hub_codex_btn")
                                ) {
                                    Icon(Icons.Default.Book, contentDescription = null)
                                    Text("  GlyphDex")
                                }
                            }
                        }
                    }
                }

                if (worlds.isNotEmpty()) {
                    item {
                        Text("Active Expeditions", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
                    }
                    items(worlds, key = { it.worldId }) { save ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SlateCard),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(save.worldName, style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
                                    Text(save.leaderSummary, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${save.currentLocationLabel} • ${save.combatModeLabel} • ${save.permadeathLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanAether
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteWorld(save.worldId) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete world", tint = EmberCrimson)
                                }
                                Button(
                                    onClick = { onResumeWorld(save.worldId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldMoss)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Resume")
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Standalone Side Expeditions", style = MaterialTheme.typography.titleMedium, color = CyanAether)
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateCard),
                        border = BorderStroke(1.dp, VioletRune.copy(alpha = 0.7f)),
                        onClick = onOpenVoidloop,
                        modifier = Modifier.fillMaxWidth().testTag("hub_voidloop_card")
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Surface(color = CharcoalSurface, shape = MaterialTheme.shapes.medium) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VioletRune, modifier = Modifier.padding(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Voidloop: Orbital Drift", style = MaterialTheme.typography.titleMedium, color = VioletRune)
                                Text("Astro-Loop likeness • Auto-firing orbital survival, weapon synergy evolutions, Chrono-Echo time loops & Black-Market Hangar.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            Icon(Icons.Default.PlayArrow, contentDescription = "Play Voidloop", tint = VioletRune)
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateCard),
                        border = BorderStroke(1.dp, CyanAether.copy(alpha = 0.7f)),
                        onClick = onOpenMeridian,
                        modifier = Modifier.fillMaxWidth().testTag("hub_meridian_card")
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Surface(color = CharcoalSurface, shape = MaterialTheme.shapes.medium) {
                                Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = CyanAether, modifier = Modifier.padding(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Meridian Guild: Sector Ledger", style = MaterialTheme.typography.titleMedium, color = CyanAether)
                                Text("Star Trader Classic likeness • Quadrant markets, Trade Laws & Permits, contraband smuggling, Rare Trade Goods, crew talents & broadsides.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            Icon(Icons.Default.Explore, contentDescription = "Play Meridian Guild", tint = CyanAether)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            containerColor = CharcoalSurface
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("ASCII Tile & Control Presets", style = MaterialTheme.typography.titleLarge, color = ArcaneAmber)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsciiRenderPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = visual.asciiPreset == preset,
                            onClick = { viewModel.setAsciiPreset(preset) },
                            label = { Text(preset.label) }
                        )
                    }
                }
                Text(visual.asciiPreset.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text("Default Map Zoom: ${String.format("%.2fx", visual.mapZoom)}", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = visual.mapZoom,
                    onValueChange = { viewModel.setMapZoom(it) },
                    valueRange = 0.7f..1.8f
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Left-Handed D-Pad Layout", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = visual.leftHandedDpad, onCheckedChange = { viewModel.setLeftHandedDpad(it) })
                }

                Text("Offline AI Advisor Persona", style = MaterialTheme.typography.titleMedium, color = VioletRune)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdvisorPersona.entries.forEach { persona ->
                        FilterChip(
                            selected = visual.advisorPersona == persona,
                            onClick = { viewModel.setAdvisorPersona(persona) },
                            label = { Text(persona.label) }
                        )
                    }
                }
                Text(visual.advisorPersona.desc, style = MaterialTheme.typography.bodySmall, color = TextSecondary)

                Text("AI Feed Verbosity", style = MaterialTheme.typography.labelLarge, color = CyanAether)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AiFeedVerbosity.entries.forEach { verb ->
                        FilterChip(
                            selected = visual.aiFeedVerbosity == verb,
                            onClick = { viewModel.setAiFeedVerbosity(verb) },
                            label = { Text(verb.label) }
                        )
                    }
                }

                Text("Companion Auto-Assist AI", style = MaterialTheme.typography.labelLarge, color = EmeraldMoss)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompanionAutonomy.entries.forEach { auto ->
                        FilterChip(
                            selected = visual.companionAutonomy == auto,
                            onClick = { viewModel.setCompanionAutonomy(auto) },
                            label = { Text(auto.label) }
                        )
                    }
                }

                Text("Voidloop ASTRID-7 Voice", style = MaterialTheme.typography.labelLarge, color = ArcaneAmber)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    VoidloopVoice.entries.forEach { voice ->
                        FilterChip(
                            selected = visual.voidloopVoice == voice,
                            onClick = { viewModel.setVoidloopVoice(voice) },
                            label = { Text(voice.label) }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
