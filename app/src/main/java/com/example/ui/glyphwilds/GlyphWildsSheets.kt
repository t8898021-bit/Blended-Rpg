package com.example.ui.glyphwilds

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.glyphwilds.CraftingAndCrystals
import com.example.domain.glyphwilds.EnchantTrigger
import com.example.domain.glyphwilds.EquipSlot
import com.example.domain.glyphwilds.ItemCategory
import com.example.domain.glyphwilds.SkillType
import com.example.domain.glyphwilds.WorldState
import com.example.ui.theme.ArcaneAmber
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CyanAether
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.EmeraldMoss
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletRune
import com.example.viewmodel.GlyphSheetTab
import com.example.viewmodel.GlyphWildsViewModel
import kotlin.math.roundToInt

@Composable
fun GlyphWildsSheetContainer(
    tab: GlyphSheetTab,
    state: WorldState,
    onSelectTab: (GlyphSheetTab) -> Unit,
    viewModel: GlyphWildsViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(540.dp)
            .padding(horizontal = 12.dp)
    ) {
        ScrollableTabRow(
            selectedTabIndex = GlyphSheetTab.entries.indexOf(tab),
            containerColor = CharcoalSurface,
            edgePadding = 4.dp
        ) {
            GlyphSheetTab.entries.forEach { t ->
                Tab(
                    selected = t == tab,
                    onClick = { onSelectTab(t) },
                    text = { Text(t.label, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        when (tab) {
            GlyphSheetTab.INVENTORY -> InventorySheetTab(state, viewModel)
            GlyphSheetTab.CHARACTER -> CharacterSheetTab(state)
            GlyphSheetTab.CRYSTALS -> CrystalsAndEnchantTab(state, viewModel)
            GlyphSheetTab.FORGE -> ForgeAndBrewTab(state, viewModel)
            GlyphSheetTab.CREATURES -> CreatureSquadTab(state, viewModel)
            GlyphSheetTab.QUESTS -> QuestsTab(state, viewModel)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InventorySheetTab(state: WorldState, viewModel: GlyphWildsViewModel) {
    var selectedCategory by remember { mutableStateOf<ItemCategory?>(null) }
    val hero = state.activeHero
    val equippedIds = hero.equipment.values.toSet()

    val filtered = state.inventory.filter { selectedCategory == null || it.category == selectedCategory }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Equipped 12-Slot Paper Doll (${hero.name})", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EquipSlot.entries.forEach { slot ->
                    val eq = state.inventory.firstOrNull { it.id == hero.equipment[slot] }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateCard),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(slot.label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(
                                eq?.displayName() ?: "Empty",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (eq != null) Color(eq.colorHex) else TextSecondary
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All (${state.inventory.size})") }
                )
                ItemCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { item ->
            val isEquipped = item.id in equippedIds
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, if (isEquipped) ArcaneAmber else SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(item.glyph.toString(), style = MaterialTheme.typography.titleLarge, color = Color(item.colorHex))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${item.displayName()}${if (item.quantity > 1) " ×${item.quantity}" else ""}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(item.colorHex)
                        )
                        if (item.isIdentified) {
                            val stats = buildList {
                                if (item.attackBonus > 0) add("ATK +${item.attackBonus}")
                                if (item.defenseBonus > 0) add("DEF +${item.defenseBonus}")
                                if (item.magicBonus > 0) add("MAG +${item.magicBonus}")
                                if (item.socketCount > 0) add("${item.slottedCrystalIds.size}/${item.socketCount} Sockets")
                                if (item.egoPower.name != "NONE") add(item.egoPower.label)
                            }.joinToString(" • ")
                            if (stats.isNotBlank()) Text(stats, style = MaterialTheme.typography.labelSmall, color = CyanAether)
                            if (item.description.isNotBlank()) Text(item.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        } else {
                            Text("Unappraised item — use Scroll of Identify or equip at risk.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    if (item.equipSlot != null || item.consumableKind != null) {
                        Button(
                            onClick = { viewModel.useItem(item.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isEquipped) SlateBorder else ArcaneAmber)
                        ) {
                            Text(if (isEquipped) "Equipped" else if (item.equipSlot != null) "Equip" else "Use")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterSheetTab(state: WorldState) {
    val hero = state.activeHero
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${hero.name} • Lv.${hero.level} ${hero.race.label} ${hero.heroClass.label}", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
                    Text("Birthsign: ${hero.birthsign.label} (${hero.birthsign.bonusSummary})", style = MaterialTheme.typography.bodyMedium, color = CyanAether)
                    Text("XP: ${hero.xp} / ${hero.nextXp}  •  Base Speed: ${hero.effectiveSpeed(0f, 100f)}  •  Innate Resist: ${hero.race.innateResist.label}", style = MaterialTheme.typography.labelMedium)
                    Text("STR ${hero.str}  |  INT ${hero.intel}  |  WIS ${hero.wis}  |  DEX ${hero.dex}  |  CON ${hero.con}  |  CHA ${hero.cha}", style = MaterialTheme.typography.labelLarge, color = GoldCoin)
                }
            }
        }
        item {
            Text("Morrowind-Style Learn-by-Doing Skills", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
        }
        items(SkillType.entries) { sk ->
            val lvl = hero.skills[sk] ?: 1
            val prog = hero.skillProgress[sk] ?: 0
            val threshold = 40 + lvl * 25
            Row(
                modifier = Modifier.fillMaxWidth().background(SlateCard, MaterialTheme.shapes.small).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${sk.label} (Lv.$lvl)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                LinearProgressIndicator(
                    progress = { (prog.toFloat() / threshold).coerceIn(0f, 1f) },
                    color = EmeraldMoss,
                    modifier = Modifier.weight(1f).height(6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CrystalsAndEnchantTab(state: WorldState, viewModel: GlyphWildsViewModel) {
    var selectedCrystalId by remember { mutableStateOf(state.crystals.firstOrNull()?.id) }
    var selectedItemId by remember {
        mutableStateOf(state.inventory.firstOrNull { it.equipSlot != null }?.id)
    }
    var customName by remember { mutableStateOf("Solar Edge") }
    var trigger by remember { mutableStateOf(EnchantTrigger.ON_STRIKE) }
    var magnitude by remember { mutableIntStateOf(8) }
    var duration by remember { mutableIntStateOf(4) }
    var area by remember { mutableIntStateOf(1) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("FF7-Style Leveling Crystals (No Souls!)", style = MaterialTheme.typography.titleMedium, color = VioletRune)
            Text("Slotted crystals earn CAP in combat & mining, advancing Rank 1 → 5 (Master) and splitting a new Rank 1 crystal at Master.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        items(state.crystals, key = { it.id }) { cryst ->
            val isSel = cryst.id == selectedCrystalId
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, if (isSel) Color(cryst.aspect.colorHex) else SlateBorder),
                onClick = { selectedCrystalId = cryst.id },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${cryst.aspect.label} • Rank ${cryst.rank}/5", style = MaterialTheme.typography.titleMedium, color = Color(cryst.aspect.colorHex))
                        Text(cryst.activeSpellName, style = MaterialTheme.typography.labelMedium, color = ArcaneAmber)
                    }
                    LinearProgressIndicator(
                        progress = { (cryst.currentCap.toFloat() / cryst.nextRankCap.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = Color(cryst.aspect.colorHex),
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                    Text("CAP ${cryst.currentCap}/${cryst.nextRankCap}  •  Potency ${(cryst.potencyMultiplier * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
        item {
            val gear = state.inventory.filter { it.equipSlot != null }
            Text("Target Gear for Slotting / Custom Enchanting", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                gear.forEach { item ->
                    FilterChip(
                        selected = item.id == selectedItemId,
                        onClick = { selectedItemId = item.id },
                        label = { Text("${item.name} (${item.slottedCrystalIds.size}/${item.socketCount} O)") }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val iId = selectedItemId
                        val cId = selectedCrystalId
                        if (iId != null && cId != null) viewModel.slotCrystal(iId, cId)
                    },
                    enabled = selectedItemId != null && selectedCrystalId != null,
                    colors = ButtonDefaults.buttonColors(containerColor = VioletRune),
                    modifier = Modifier.weight(1f)
                ) { Text("Slot Crystal (FF7)") }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), border = BorderStroke(1.dp, ArcaneAmber)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Morrowind-Style Custom Enchanting (Crystal-Powered)", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Custom Enchantment Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EnchantTrigger.entries.forEach { tr ->
                            FilterChip(
                                selected = trigger == tr,
                                onClick = { trigger = tr },
                                label = { Text(tr.label) }
                            )
                        }
                    }
                    Text("Magnitude: $magnitude", style = MaterialTheme.typography.labelMedium)
                    Slider(value = magnitude.toFloat(), onValueChange = { magnitude = it.roundToInt().coerceIn(3, 25) }, valueRange = 3f..25f)
                    Text("Duration Turns: $duration  •  Area Radius: $area", style = MaterialTheme.typography.labelMedium)
                    Slider(value = duration.toFloat(), onValueChange = { duration = it.roundToInt().coerceIn(1, 12) }, valueRange = 1f..12f)
                    Slider(value = area.toFloat(), onValueChange = { area = it.roundToInt().coerceIn(0, 4) }, valueRange = 0f..4f)
                    Button(
                        onClick = {
                            val iId = selectedItemId
                            val cId = selectedCrystalId
                            if (iId != null && cId != null) {
                                viewModel.enchantItem(iId, cId, customName, trigger, magnitude, duration, area)
                            }
                        },
                        enabled = selectedItemId != null && selectedCrystalId != null,
                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmber),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Imprint Custom Enchantment") }
                }
            }
        }
    }
}

@Composable
private fun ForgeAndBrewTab(state: WorldState, viewModel: GlyphWildsViewModel) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Smithing Anvil (Uses Mined Ores)", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
        }
        items(CraftingAndCrystals.smithingRecipes, key = { it.id }) { recipe ->
            Card(colors = CardDefaults.cardColors(containerColor = SlateCard), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(recipe.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Needs ${recipe.oreQty}× ${recipe.requiredOreName} • Smithing Lv.${recipe.requiredSkill} • ${recipe.socketCount} Sockets",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Button(
                        onClick = { viewModel.forgeRecipe(recipe) },
                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmber)
                    ) { Text("Forge") }
                }
            }
        }
        item {
            Spacer(Modifier.height(6.dp))
            Text("Alchemy & Camp Cooking (Uses 2× Reagents)", style = MaterialTheme.typography.titleMedium, color = EmeraldMoss)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { viewModel.brewOrCook("HEAL_ELIXIR") },
                    colors = ButtonDefaults.buttonColors(containerColor = EmberCrimson),
                    modifier = Modifier.weight(1f)
                ) { Text("Brew Vitality") }
                Button(
                    onClick = { viewModel.brewOrCook("CAP_SERUM") },
                    colors = ButtonDefaults.buttonColors(containerColor = VioletRune),
                    modifier = Modifier.weight(1f)
                ) { Text("Brew +CAP") }
                Button(
                    onClick = { viewModel.brewOrCook("CAMP_MEAL") },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldMoss),
                    modifier = Modifier.weight(1f)
                ) { Text("Cook Meal") }
            }
        }
    }
}

@Composable
private fun CreatureSquadTab(state: WorldState, viewModel: GlyphWildsViewModel) {
    val firstCrystal = state.crystals.firstOrNull { !it.aspect.isSupport }
    if (state.creatures.isEmpty()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("No Creature Companions Yet", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
            Text("Weaken wild creatures in the wilds or dungeons and use a Resonance Chime (&) to tame them!", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(state.creatures, key = { it.id }) { pet ->
            val isActive = pet.id == state.activeCreatureId
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, if (isActive) Color(pet.primaryElement.glyphColorHex) else SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${pet.glyph} ${pet.nickname} (${pet.primaryElement.label} Lv.${pet.level})",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(pet.primaryElement.glyphColorHex)
                        )
                        Text(pet.temperament.label, style = MaterialTheme.typography.labelMedium, color = GoldCoin)
                    }
                    Text("HP ${pet.hp}/${pet.maxHp} • ATK ${pet.attack} • DEF ${pet.defense} • SPD ${pet.speed} • Bond ${pet.bond}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text("Moves: ${pet.moves.joinToString(" | ") { "${it.name} (${it.element.shortTag})" }}", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.setActiveCreature(pet.id) }) {
                            Text(if (isActive) "Active Companion" else "Set Active")
                        }
                        if (pet.evolutionStage < 2 && firstCrystal != null) {
                            Button(
                                onClick = { viewModel.evolveCreature(pet.id, firstCrystal.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = VioletRune)
                            ) { Text("Crystal Evolve") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestsTab(state: WorldState, viewModel: GlyphWildsViewModel) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(state.quests, key = { it.id }) { q ->
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, Color(q.tier.colorHex)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(q.title, style = MaterialTheme.typography.titleMedium)
                        Text(q.tier.label, style = MaterialTheme.typography.labelMedium, color = Color(q.tier.colorHex))
                    }
                    Text(q.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    if (q.challengeModifier != null) {
                        Text("Challenge Modifier: ${q.challengeModifier}", style = MaterialTheme.typography.labelSmall, color = GoldCoin)
                    }
                    LinearProgressIndicator(
                        progress = { (q.progressCount.toFloat() / q.targetCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        color = Color(q.tier.colorHex),
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                    Text("${q.targetLabel}: ${q.progressCount} / ${q.targetCount}  (+${q.goldBonus}g)", style = MaterialTheme.typography.labelSmall)
                    if (q.isCompleted && !q.isClaimed) {
                        Text("Choose Reward Package:", style = MaterialTheme.typography.labelLarge, color = EmeraldMoss)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            q.rewardChoices.forEach { reward ->
                                Button(
                                    onClick = { viewModel.claimQuest(q.id, reward) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldMoss)
                                ) {
                                    Text(reward.label, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
