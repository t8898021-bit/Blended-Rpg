package com.example.ui.glyphwilds

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AdvisorPersona
import com.example.data.local.AiFeedVerbosity
import com.example.data.local.CompanionAutonomy
import com.example.data.local.VisualSettings
import com.example.domain.glyphwilds.OracleBriefing
import com.example.ui.theme.ArcaneAmber
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CyanAether
import com.example.ui.theme.EmeraldMoss
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletRune

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OracleAdvisorSheet(
    briefing: OracleBriefing?,
    activeTopic: String,
    visual: VisualSettings,
    queryAnswer: String?,
    onSelectPersona: (AdvisorPersona) -> Unit,
    onSelectTopic: (String) -> Unit,
    onAskQuery: (String) -> Unit,
    onSelectVerbosity: (AiFeedVerbosity) -> Unit,
    onSelectAutonomy: (CompanionAutonomy) -> Unit
) {
    var queryText by remember { mutableStateOf("") }
    val topics = listOf(
        "SITUATION" to "Situation",
        "THREAT" to "Inspect Threat",
        "CRYSTALS" to "Crystals & Enchant",
        "RECIPES" to "Forge & Recipes"
    )
    val quickPrompts = listOf("Crystal Split?", "Morrowind Enchant?", "Creature Taming?", "Curses & Recall?", "Quests?")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 580.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = VioletRune)
            Column {
                Text("GLYPHWILDS OFFLINE ORACLE", style = MaterialTheme.typography.titleLarge, color = VioletRune)
                Text("Informative & Immersive AI • 100% On-Device", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }

        // Persona Switcher
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AdvisorPersona.entries.forEach { persona ->
                FilterChip(
                    selected = visual.advisorPersona == persona,
                    onClick = { onSelectPersona(persona) },
                    label = { Text(persona.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // Topic Switcher
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            topics.forEach { (key, label) ->
                FilterChip(
                    selected = activeTopic == key,
                    onClick = { onSelectTopic(key) },
                    label = { Text(label) }
                )
            }
        }

        // Active Briefing Card
        if (briefing != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, CyanAether.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${briefing.personaName} • ${briefing.personaRole}", style = MaterialTheme.typography.labelMedium, color = ArcaneAmber)
                    Text(briefing.headline, style = MaterialTheme.typography.titleMedium)
                    Text(briefing.immersiveVoice, style = MaterialTheme.typography.bodyMedium, color = CyanAether)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        briefing.telemetryLines.forEach { line ->
                            Text("• $line", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = CharcoalSurface), border = BorderStroke(1.dp, EmeraldMoss.copy(alpha = 0.6f))) {
                        Text(
                            text = "Recommended: ${briefing.recommendedAction}",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldMoss,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Offline Q&A Input + Quick Chips
        Text("Consult the Oracle (Offline Q&A)", style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            quickPrompts.forEach { prompt ->
                AssistChip(
                    onClick = {
                        queryText = prompt
                        onAskQuery(prompt)
                    },
                    label = { Text(prompt, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = queryText,
                onValueChange = { queryText = it },
                placeholder = { Text("Ask about crystals, enchanting, taming, mining...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("oracle_query_input")
            )
            Button(
                onClick = { onAskQuery(queryText) },
                colors = ButtonDefaults.buttonColors(containerColor = VioletRune),
                modifier = Modifier.height(52.dp).testTag("oracle_ask_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Ask Oracle")
            }
        }

        if (queryAnswer != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, VioletRune),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = queryAnswer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // AI Behavior Controls
        Text("AI Verbosity & Companion Autonomy", style = MaterialTheme.typography.titleMedium, color = CyanAether)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AiFeedVerbosity.entries.forEach { v ->
                FilterChip(
                    selected = visual.aiFeedVerbosity == v,
                    onClick = { onSelectVerbosity(v) },
                    label = { Text(v.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CompanionAutonomy.entries.forEach { a ->
                FilterChip(
                    selected = visual.companionAutonomy == a,
                    onClick = { onSelectAutonomy(a) },
                    label = { Text(a.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        Spacer(Modifier.height(14.dp))
    }
}
