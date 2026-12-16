package com.example.ui.glyphwilds

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.glyphwilds.AiTacticalComplexity
import com.example.domain.glyphwilds.Birthsign
import com.example.domain.glyphwilds.CombatMode
import com.example.domain.glyphwilds.HeroClass
import com.example.domain.glyphwilds.HeroDraft
import com.example.domain.glyphwilds.HeroRace
import com.example.domain.glyphwilds.IdentificationMode
import com.example.domain.glyphwilds.PartyArchetype
import com.example.domain.glyphwilds.PermadeathMode
import com.example.domain.glyphwilds.WildernessSize
import com.example.domain.glyphwilds.WorldConfig
import com.example.ui.theme.ArcaneAmber
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorldForgeScreen(
    onBack: () -> Unit,
    onCreateWorld: (WorldConfig, List<HeroDraft>) -> Unit
) {
    var worldName by remember { mutableStateOf("Aethelgard Wilds") }
    var seedText by remember { mutableStateOf(Random.nextInt(100000, 999999).toString()) }
    var wildernessSize by remember { mutableStateOf(WildernessSize.INFINITE) }
    var combatMode by remember { mutableStateOf(CombatMode.GRID) }
    var permadeathMode by remember { mutableStateOf(PermadeathMode.IRONMAN) }
    var idMode by remember { mutableStateOf(IdentificationMode.CLASSIC) }
    var aiComplexity by remember { mutableStateOf(AiTacticalComplexity.ADAPTIVE) }
    var partyArchetype by remember { mutableStateOf(PartyArchetype.BEASTMASTER_KIN) }
    var dungeonDensity by remember { mutableIntStateOf(2) }
    var elementalChaos by remember { mutableIntStateOf(2) }
    var mineralAbundance by remember { mutableIntStateOf(2) }
    var mutantVariants by remember { mutableStateOf(true) }

    val heroDrafts = remember {
        mutableStateListOf(
            HeroDraft("Kaelen", HeroRace.OUTLANDER, HeroClass.RUNEBLADE, Birthsign.THE_PRISM),
            HeroDraft("Thrain", HeroRace.STONEBORN, HeroClass.ARTIFICER, Birthsign.THE_ANVIL),
            HeroDraft("Lyra", HeroRace.STARLIT_ELF, HeroClass.CHRONO_SCHOLAR, Birthsign.THE_COMET),
            HeroDraft("Sylva", HeroRace.THORNKIN, HeroClass.BEASTWARDEN, Birthsign.THE_SHEPHERD)
        )
    }

    fun randomizeAll() {
        val prefixes = listOf("Cinder", "Star", "Frost", "Ash", "Runic", "Gloom", "Aether", "Crystal")
        val suffixes = listOf("Wilds", "Reach", "Deep", "Marches", "Crown", "Vaults", "Expanse")
        worldName = "${prefixes.random()} ${suffixes.random()}"
        seedText = Random.nextInt(100000, 999999).toString()
        wildernessSize = WildernessSize.entries.random()
        combatMode = CombatMode.entries.random()
        aiComplexity = AiTacticalComplexity.entries.random()
        partyArchetype = PartyArchetype.entries.random()
        dungeonDensity = Random.nextInt(1, 4)
        elementalChaos = Random.nextInt(1, 4)
        mineralAbundance = Random.nextInt(1, 4)
        for (i in heroDrafts.indices) {
            heroDrafts[i] = heroDrafts[i].copy(
                race = HeroRace.entries.random(),
                heroClass = HeroClass.entries.random(),
                birthsign = Birthsign.entries.random()
            )
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                title = { Text("World & Party Forge") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CharcoalSurface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("world_forge_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { randomizeAll() },
                        modifier = Modifier.testTag("randomize_world_btn")
                    ) {
                        Icon(Icons.Default.Casino, contentDescription = "Randomize World Rules", tint = ArcaneAmber)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // World Identity & Seed
                ForgeSectionCard("1. Realm & Seed") {
                    OutlinedTextField(
                        value = worldName,
                        onValueChange = { worldName = it },
                        label = { Text("World Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("world_name_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = seedText,
                        onValueChange = { seedText = it.filter { ch -> ch.isDigit() }.take(12) },
                        label = { Text("Deterministic World Seed") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("world_seed_input")
                    )
                }

                // Wilderness Size
                ForgeSectionCard("2. Wilderness Size Choice") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WildernessSize.entries.forEach { size ->
                            FilterChip(
                                selected = wildernessSize == size,
                                onClick = { wildernessSize = size },
                                label = { Text(size.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(wildernessSize.desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }

                // Combat, Permadeath & ID Modes
                ForgeSectionCard("3. Combat, Permadeath & Identification") {
                    Text("Combat & Taming View", style = MaterialTheme.typography.labelLarge, color = ArcaneAmber)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CombatMode.entries.forEach { mode ->
                            FilterChip(
                                selected = combatMode == mode,
                                onClick = { combatMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Text(combatMode.desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(Modifier.height(10.dp))

                    Text("Permadeath Policy", style = MaterialTheme.typography.labelLarge, color = ArcaneAmber)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PermadeathMode.entries.forEach { pm ->
                            FilterChip(
                                selected = permadeathMode == pm,
                                onClick = { permadeathMode = pm },
                                label = { Text(pm.label) }
                            )
                        }
                    }
                    Text(permadeathMode.desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(Modifier.height(10.dp))

                    Text("Loot Appraisal", style = MaterialTheme.typography.labelLarge, color = ArcaneAmber)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IdentificationMode.entries.forEach { im ->
                            FilterChip(
                                selected = idMode == im,
                                onClick = { idMode = im },
                                label = { Text(im.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))

                    Text("Offline Enemy Tactical AI", style = MaterialTheme.typography.labelLarge, color = ArcaneAmber)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AiTacticalComplexity.entries.forEach { ai ->
                            FilterChip(
                                selected = aiComplexity == ai,
                                onClick = { aiComplexity = ai },
                                label = { Text(ai.label) }
                            )
                        }
                    }
                    Text(aiComplexity.desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }

                // Randomization Mutators
                ForgeSectionCard("4. World Randomization Mutators") {
                    Text("Dungeon & Vault Density: $dungeonDensity", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = dungeonDensity.toFloat(),
                        onValueChange = { dungeonDensity = it.roundToInt().coerceIn(1, 3) },
                        valueRange = 1f..3f,
                        steps = 1
                    )
                    Text("Elemental Surge Chaos: $elementalChaos", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = elementalChaos.toFloat(),
                        onValueChange = { elementalChaos = it.roundToInt().coerceIn(1, 3) },
                        valueRange = 1f..3f,
                        steps = 1
                    )
                    Text("Mineral & Crystal Vein Abundance: $mineralAbundance", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = mineralAbundance.toFloat(),
                        onValueChange = { mineralAbundance = it.roundToInt().coerceAtMost(3) },
                        valueRange = 1f..3f,
                        steps = 1
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mutant Elite Variants", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = mutantVariants, onCheckedChange = { mutantVariants = it })
                    }
                }

                // Party Archetype & Multi-Hero Customization
                ForgeSectionCard("5. Party Composition & Main Heroes") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PartyArchetype.entries.forEach { arch ->
                            FilterChip(
                                selected = partyArchetype == arch,
                                onClick = { partyArchetype = arch },
                                label = { Text(arch.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(partyArchetype.desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(Modifier.height(12.dp))

                    val activeCount = partyArchetype.defaultHeroCount
                    for (i in 0 until activeCount) {
                        val draft = heroDrafts[i]
                        HeroDraftEditor(
                            index = i,
                            draft = draft,
                            onChange = { heroDrafts[i] = it }
                        )
                        if (i < activeCount - 1) Spacer(Modifier.height(10.dp))
                    }
                }

                Button(
                    onClick = {
                        val seed = seedText.toLongOrNull() ?: System.currentTimeMillis()
                        val config = WorldConfig(
                            worldId = "world_${System.nanoTime()}",
                            worldName = worldName.ifBlank { "GlyphWilds Realm" },
                            seed = seed,
                            wildernessSize = wildernessSize,
                            combatMode = combatMode,
                            permadeathMode = permadeathMode,
                            identificationMode = idMode,
                            partyArchetype = partyArchetype,
                            dungeonDensity = dungeonDensity,
                            elementalChaos = elementalChaos,
                            mineralAbundance = mineralAbundance,
                            mutantVariants = mutantVariants,
                            aiComplexity = aiComplexity
                        )
                        onCreateWorld(config, heroDrafts.take(partyArchetype.defaultHeroCount))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmber),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("launch_new_world_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text("  Forge World & Enter Expedition", style = MaterialTheme.typography.titleMedium)
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ForgeSectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateCard),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroDraftEditor(
    index: Int,
    draft: HeroDraft,
    onChange: (HeroDraft) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CharcoalSurface, MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Main Hero #${index + 1}", style = MaterialTheme.typography.labelLarge, color = ArcaneAmber)
        OutlinedTextField(
            value = draft.name,
            onValueChange = { onChange(draft.copy(name = it)) },
            label = { Text("Hero Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text("Race: ${draft.race.label} — ${draft.race.desc}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HeroRace.entries.forEach { r ->
                FilterChip(
                    selected = draft.race == r,
                    onClick = { onChange(draft.copy(race = r)) },
                    label = { Text(r.label) }
                )
            }
        }
        Text("Class: ${draft.heroClass.label} — ${draft.heroClass.desc}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HeroClass.entries.forEach { c ->
                FilterChip(
                    selected = draft.heroClass == c,
                    onClick = { onChange(draft.copy(heroClass = c)) },
                    label = { Text(c.label) }
                )
            }
        }
        Text("Birthsign: ${draft.birthsign.label} (${draft.birthsign.bonusSummary})", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Birthsign.entries.forEach { b ->
                FilterChip(
                    selected = draft.birthsign == b,
                    onClick = { onChange(draft.copy(birthsign = b)) },
                    label = { Text(b.label) }
                )
            }
        }
    }
}
