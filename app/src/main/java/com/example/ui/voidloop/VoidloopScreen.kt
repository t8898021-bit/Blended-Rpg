package com.example.ui.voidloop

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.VoidloopMetaEntity
import com.example.data.local.VoidloopVoice
import com.example.domain.voidloop.EchoGridState
import com.example.domain.voidloop.ShipHull
import com.example.domain.voidloop.VoidDraftRecommendation
import com.example.domain.voidloop.VoidSurgeState
import com.example.domain.voidloop.VoidWeaponType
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
import com.example.viewmodel.VoidloopMode
import com.example.viewmodel.VoidloopViewModel
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoidloopScreen(
    viewModel: VoidloopViewModel,
    onBack: () -> Unit
) {
    val mode by viewModel.mode.collectAsStateWithLifecycle()
    val meta by viewModel.meta.collectAsStateWithLifecycle()
    val surge by viewModel.surgeState.collectAsStateWithLifecycle()
    val echo by viewModel.echoState.collectAsStateWithLifecycle()
    val voice by viewModel.voidloopVoice.collectAsStateWithLifecycle()
    val surgeAdvice by viewModel.surgeAdvice.collectAsStateWithLifecycle()
    val draftRec by viewModel.draftRecommendation.collectAsStateWithLifecycle()
    val echoHint by viewModel.echoHint.collectAsStateWithLifecycle()

    BackHandler {
        viewModel.stopSurge()
        onBack()
    }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Voidloop: Orbital Drift", style = MaterialTheme.typography.titleLarge)
                        Text("Void-Dust: ${meta.voidDust} • Best Wave ${meta.bestWave}", style = MaterialTheme.typography.labelSmall, color = CyanAether)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CharcoalSurface),
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.stopSurge()
                        onBack()
                    }, modifier = Modifier.testTag("voidloop_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(
                selectedTabIndex = mode.ordinal,
                containerColor = CharcoalSurface
            ) {
                Tab(selected = mode == VoidloopMode.SURGE, onClick = { viewModel.setMode(VoidloopMode.SURGE) }, text = { Text("Orbital Surge") })
                Tab(selected = mode == VoidloopMode.CHRONO_ECHO, onClick = { viewModel.setMode(VoidloopMode.CHRONO_ECHO) }, text = { Text("Chrono-Echo") })
                Tab(selected = mode == VoidloopMode.HANGAR, onClick = { viewModel.setMode(VoidloopMode.HANGAR) }, text = { Text("Hangar") })
            }

            when (mode) {
                VoidloopMode.SURGE -> OrbitalSurgeContent(surge, meta, voice, surgeAdvice, draftRec, viewModel)
                VoidloopMode.CHRONO_ECHO -> ChronoEchoContent(echo, echoHint, viewModel)
                VoidloopMode.HANGAR -> BlackMarketHangarContent(meta, viewModel)
            }
        }
    }
}

@Composable
private fun OrbitalSurgeContent(
    surge: VoidSurgeState,
    meta: VoidloopMetaEntity,
    voice: VoidloopVoice,
    surgeAdvice: String,
    draftRec: VoidDraftRecommendation?,
    viewModel: VoidloopViewModel
) {
    val context = LocalContext.current
    val mono = remember { ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE }
    val paint = remember(mono) {
        Paint().apply {
            isAntiAlias = true
            typeface = mono
            textAlign = Paint.Align.CENTER
            textSize = 42f
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!surge.isRunning && !surge.isGameOver) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("ORBITAL SURGE", style = MaterialTheme.typography.headlineSmall, color = ArcaneAmber)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Drag anywhere to steer your star-skiff. Modular turrets fire automatically! Collect Star-Shards (o) to draft upgrades & trigger Weapon Synergies.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
                Spacer(Modifier.height(14.dp))
                Text("ASTRID-7 Co-Pilot Voice", style = MaterialTheme.typography.labelLarge, color = CyanAether)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoidloopVoice.entries.forEach { v ->
                        FilterChip(
                            selected = voice == v,
                            onClick = { viewModel.setVoidloopVoice(v) },
                            label = { Text(v.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { viewModel.startSurgeRun() },
                    colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmber),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_voidloop_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text("  Launch Orbital Sortie")
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(SlateCard).padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Wave ${surge.wave} • ${surge.hazard.label}", style = MaterialTheme.typography.labelLarge, color = Color(surge.hazard.colorHex))
                    Text("HP ${surge.hp}/${surge.maxHp}", style = MaterialTheme.typography.labelLarge, color = EmberCrimson)
                    Text("Score ${surge.score} • +${surge.dustEarned} Dust", style = MaterialTheme.typography.labelMedium, color = GoldCoin)
                }
                if (surgeAdvice.isNotBlank()) {
                    Text(
                        text = surgeAdvice,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanAether,
                        modifier = Modifier.fillMaxWidth().background(CharcoalSurface).padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                LinearProgressIndicator(
                    progress = { (surge.xp.toFloat() / surge.nextXp.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    color = CyanAether,
                    modifier = Modifier.fillMaxWidth().height(5.dp)
                )

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                viewModel.steerShip(pos.x / size.width, pos.y / size.height)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                viewModel.steerShip(change.position.x / size.width, change.position.y / size.height)
                            }
                        }
                ) {
                    drawRect(ObsidianBg)
                    // Draw subtle orbital grid rings
                    drawCircle(
                        color = SlateBorder.copy(alpha = 0.35f),
                        radius = size.minDimension * 0.25f,
                        center = Offset(size.width / 2f, size.height / 2f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
                    )
                    drawCircle(
                        color = SlateBorder.copy(alpha = 0.25f),
                        radius = size.minDimension * 0.44f,
                        center = Offset(size.width / 2f, size.height / 2f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
                    )

                    // Shards
                    for (s in surge.shards) {
                        paint.color = GoldCoin.toArgb()
                        paint.textSize = 28f
                        drawContext.canvas.nativeCanvas.drawText("o", s.x * size.width, s.y * size.height, paint)
                    }

                    // Projectiles
                    for (p in surge.projectiles) {
                        drawCircle(
                            color = Color(p.colorHex),
                            radius = if (p.isEnemy) 9f else 6f,
                            center = Offset(p.x * size.width, p.y * size.height)
                        )
                    }

                    // Enemies
                    for (e in surge.enemies) {
                        paint.color = Color(e.colorHex).toArgb()
                        paint.textSize = if (e.isBoss) 56f else 36f
                        drawContext.canvas.nativeCanvas.drawText(e.glyph.toString(), e.x * size.width, e.y * size.height, paint)
                    }

                    // Orbital Saw visual if equipped
                    if (VoidWeaponType.ORBITAL_SAW in surge.weapons) {
                        val sx = (surge.shipX + cos(surge.orbitAngle) * 0.11f) * size.width
                        val sy = (surge.shipY + sin(surge.orbitAngle) * 0.11f) * size.height
                        paint.color = ArcaneAmber.toArgb()
                        paint.textSize = 36f
                        drawContext.canvas.nativeCanvas.drawText("*", sx, sy, paint)
                    }

                    // Player ship
                    paint.color = CyanAether.toArgb()
                    paint.textSize = 46f
                    drawContext.canvas.nativeCanvas.drawText("^", surge.shipX * size.width, surge.shipY * size.height, paint)
                }
            }
        }

        if (surge.isPausedForDraft) {
            Box(
                modifier = Modifier.fillMaxSize().background(ObsidianBg.copy(alpha = 0.9f)).padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("LEVEL ${surge.level} • DRAFT MODULE", style = MaterialTheme.typography.headlineSmall, color = ArcaneAmber)
                    if (draftRec != null) {
                        Text(draftRec.personaCommentary, style = MaterialTheme.typography.bodyMedium, color = CyanAether)
                    }
                    surge.draftChoices.forEach { opt ->
                        val isPick = draftRec?.bestOptionId == opt.id
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SlateCard),
                            border = BorderStroke(if (isPick) 2.dp else 1.dp, if (isPick) ArcaneAmber else CyanAether),
                            onClick = { viewModel.pickDraft(opt) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text(opt.title, style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
                                    if (isPick) {
                                        Surface(color = CharcoalSurface, shape = MaterialTheme.shapes.small) {
                                            Text("★ ASTRID-7 Pick", style = MaterialTheme.typography.labelSmall, color = EmeraldMoss, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                        }
                                    }
                                }
                                Text(opt.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                if (isPick) {
                                    Text(draftRec.reason, style = MaterialTheme.typography.labelSmall, color = CyanAether)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (surge.isGameOver) {
            Box(
                modifier = Modifier.fillMaxSize().background(ObsidianBg.copy(alpha = 0.94f)).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(colors = CardDefaults.cardColors(containerColor = SlateCard), border = BorderStroke(1.5.dp, EmberCrimson)) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("HULL BREACHED", style = MaterialTheme.typography.headlineSmall, color = EmberCrimson)
                        Text("Wave ${surge.wave} • Score ${surge.score} • Kills ${surge.kills}", style = MaterialTheme.typography.titleMedium)
                        Text("Salvaged +${surge.dustEarned} Void-Dust for Hangar!", style = MaterialTheme.typography.bodyLarge, color = GoldCoin)
                        Button(onClick = { viewModel.startSurgeRun() }, colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmber), modifier = Modifier.fillMaxWidth()) {
                            Text("Sortie Again")
                        }
                        OutlinedButton(onClick = { viewModel.setMode(VoidloopMode.HANGAR) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Open Black-Market Hangar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChronoEchoContent(echo: EchoGridState, echoHint: String, viewModel: VoidloopViewModel) {
    val context = LocalContext.current
    val mono = remember { ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE }
    val paint = remember(mono) {
        Paint().apply {
            isAntiAlias = true
            typeface = mono
            textAlign = Paint.Align.CENTER
            textSize = 46f
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = SlateCard), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("CHRONO-ECHO STAGE ${echo.stage} • Loop Turn ${echo.turnInLoop}/${echo.maxTurnsPerLoop}", style = MaterialTheme.typography.titleMedium, color = VioletRune)
                Text("Active Ghost Echoes: ${echo.pastRecordings.size}/3 • Void Core HP: ${echo.coreHp}", style = MaterialTheme.typography.labelLarge, color = EmberCrimson)
                Text(echo.statusNote, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                if (echoHint.isNotBlank()) {
                    Text(echoHint, style = MaterialTheme.typography.labelSmall, color = CyanAether)
                }
            }
        }

        Canvas(modifier = Modifier.weight(1f).fillMaxWidth()) {
            drawRect(ObsidianBg)
            val cell = (minOf(size.width, size.height) / 9.4f)
            val ox = (size.width - cell * 9) / 2f
            val oy = (size.height - cell * 9) / 2f
            paint.textSize = cell * 0.62f

            // Compute current ghost echo positions
            val echoes = echo.pastRecordings.map { rec ->
                var ex = 1
                var ey = 4
                for (i in 0 until echo.turnInLoop.coerceAtMost(rec.size)) {
                    ex = (ex + rec[i].dx).coerceIn(0, 8)
                    ey = (ey + rec[i].dy).coerceIn(0, 8)
                }
                ex to ey
            }

            for (y in 0 until 9) {
                for (x in 0 until 9) {
                    val px = ox + x * cell
                    val py = oy + y * cell
                    drawRect(
                        color = SlateBorder.copy(alpha = 0.45f),
                        topLeft = Offset(px + 2f, py + 2f),
                        size = androidx.compose.ui.geometry.Size(cell - 4f, cell - 4f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
                    )
                    val ch = when {
                        x == echo.playerX && y == echo.playerY -> '@' to ArcaneAmber
                        echoes.any { it.first == x && it.second == y } -> 'e' to VioletRune
                        x == echo.coreX && y == echo.coreY -> 'X' to EmberCrimson
                        (x to y) in echo.gateSwitches -> 'G' to EmeraldMoss
                        else -> '.' to TextSecondary.copy(alpha = 0.35f)
                    }
                    paint.color = ch.second.toArgb()
                    val ty = py + cell / 2f - (paint.descent() + paint.ascent()) / 2f
                    drawContext.canvas.nativeCanvas.drawText(ch.first.toString(), px + cell / 2f, ty, paint)
                }
            }
        }

        if (echo.stageCleared) {
            Button(
                onClick = { viewModel.nextOrResetEchoStage(true) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldMoss),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Stage Cleared! (+80 Dust) → Next Stage") }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledTonalButton(onClick = { viewModel.stepEcho(0, -1, false) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Up")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalButton(onClick = { viewModel.stepEcho(-1, 0, false) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Left")
                        }
                        FilledTonalButton(onClick = { viewModel.stepEcho(0, 1, false) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Down")
                        }
                        FilledTonalButton(onClick = { viewModel.stepEcho(1, 0, false) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Right")
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { viewModel.stepEcho(0, 0, true) }, colors = ButtonDefaults.buttonColors(containerColor = EmberCrimson), modifier = Modifier.height(48.dp)) {
                        Text("Fire Beam")
                    }
                    OutlinedButton(onClick = { viewModel.nextOrResetEchoStage(false) }, modifier = Modifier.height(48.dp)) {
                        Text("Reset Loops")
                    }
                }
            }
        }
    }
}

@Composable
private fun BlackMarketHangarContent(meta: VoidloopMetaEntity, viewModel: VoidloopViewModel) {
    val unlocked = meta.unlockedHullsCsv.split(",").toSet()
    LazyColumn(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("BLACK-MARKET HANGAR • ${meta.voidDust} Void-Dust", style = MaterialTheme.typography.titleLarge, color = ArcaneAmber)
        }
        items(ShipHull.entries) { hull ->
            val isUnlocked = hull.name in unlocked
            val isActive = hull.name == meta.activeHull
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateCard),
                border = BorderStroke(1.dp, if (isActive) CyanAether else SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(hull.label, style = MaterialTheme.typography.titleMedium, color = ArcaneAmber)
                        Text("HP ${hull.baseHp} • ${hull.startWeapon.label}", style = MaterialTheme.typography.labelSmall, color = CyanAether)
                        Text(hull.desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Button(
                        onClick = { viewModel.unlockOrSelectHull(hull) },
                        enabled = isUnlocked || meta.voidDust >= hull.costDust
                    ) {
                        Text(if (isActive) "Active" else if (isUnlocked) "Select" else "${hull.costDust} Dust")
                    }
                }
            }
        }
        item {
            Text("Permanent Chassis Tuning (75 Dust each)", style = MaterialTheme.typography.titleMedium, color = CyanAether)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { viewModel.upgradeHangarStat("TURRET") }, enabled = meta.voidDust >= 75, modifier = Modifier.weight(1f)) {
                    Text("Turrets Lv.${meta.turretPowerLevel}")
                }
                Button(onClick = { viewModel.upgradeHangarStat("ARMOR") }, enabled = meta.voidDust >= 75, modifier = Modifier.weight(1f)) {
                    Text("Armor Lv.${meta.hullArmorLevel}")
                }
                Button(onClick = { viewModel.upgradeHangarStat("MAGNET") }, enabled = meta.voidDust >= 75, modifier = Modifier.weight(1f)) {
                    Text("Magnet Lv.${meta.magnetRadiusLevel}")
                }
            }
        }
    }
}
