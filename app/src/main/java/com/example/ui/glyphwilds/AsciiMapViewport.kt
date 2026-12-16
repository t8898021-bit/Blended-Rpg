package com.example.ui.glyphwilds

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.glyphwilds.ChunkData
import com.example.domain.glyphwilds.FovAndLighting
import com.example.domain.glyphwilds.TileType
import com.example.domain.glyphwilds.WorldState
import com.example.ui.theme.ArcaneAmber
import com.example.ui.theme.AsciiRenderPreset
import com.example.ui.theme.CrtAmberBg
import com.example.ui.theme.CrtAmberDim
import com.example.ui.theme.CrtAmberFg
import com.example.ui.theme.CrtGreenBg
import com.example.ui.theme.CrtGreenDim
import com.example.ui.theme.CrtGreenFg
import com.example.ui.theme.ObsidianBg
import kotlin.math.floor

@Composable
fun AsciiMapViewport(
    state: WorldState,
    chunks: Map<Pair<Int, Int>, ChunkData>,
    preset: AsciiRenderPreset,
    zoom: Float,
    onTileTapStep: (dx: Int, dy: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val monoTypeface = remember {
        ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE
    }
    val textPaint = remember(monoTypeface) {
        Paint().apply {
            isAntiAlias = true
            typeface = monoTypeface
            textAlign = Paint.Align.CENTER
        }
    }
    val popupPaint = remember(monoTypeface) {
        Paint().apply {
            isAntiAlias = true
            typeface = monoTypeface
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
    }

    val telepathy = remember(state.activeHero.equipment, state.inventory) {
        FovAndLighting.hasTelepathy(state)
    }

    val bgColor = when (preset) {
        AsciiRenderPreset.CRT_AMBER -> CrtAmberBg
        AsciiRenderPreset.CRT_GREEN -> CrtGreenBg
        else -> ObsidianBg
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "ASCII world and dungeon map" }
            .pointerInput(state.playerX, state.playerY, zoom) {
                detectTapGestures { offset ->
                    val cellPx = (34f * density / 2.5f * zoom).coerceIn(28f, 92f)
                    val cols = (size.width / cellPx).toInt().coerceAtLeast(7)
                    val rows = (size.height / cellPx).toInt().coerceAtLeast(7)
                    val startX = state.playerX - cols / 2
                    val startY = state.playerY - rows / 2
                    val tappedWorldX = startX + floor(offset.x / cellPx).toInt()
                    val tappedWorldY = startY + floor(offset.y / cellPx).toInt()
                    val dx = (tappedWorldX - state.playerX).coerceIn(-1, 1)
                    val dy = (tappedWorldY - state.playerY).coerceIn(-1, 1)
                    onTileTapStep(dx, dy)
                }
            }
    ) {
        drawRect(color = bgColor)

        val cellPx = (34f * density / 2.5f * zoom).coerceIn(28f, 92f)
        val cols = (size.width / cellPx).toInt() + 2
        val rows = (size.height / cellPx).toInt() + 2
        val offsetX = (size.width - cols * cellPx) / 2f
        val offsetY = (size.height - rows * cellPx) / 2f
        val startX = state.playerX - cols / 2
        val startY = state.playerY - rows / 2

        textPaint.textSize = cellPx * 0.72f
        popupPaint.textSize = cellPx * 0.48f

        val monsterMap = state.monsters.associateBy { it.x to it.y }
        val lootMap = state.groundLoot.associateBy { it.x to it.y }

        for (ry in 0 until rows) {
            for (rx in 0 until cols) {
                val wx = startX + rx
                val wy = startY + ry
                val px = offsetX + rx * cellPx
                val py = offsetY + ry * cellPx

                val tile = FovAndLighting.getTile(chunks, wx, wy)
                if (tile == null || !tile.explored) {
                    if (preset == AsciiRenderPreset.FRAMED_TILES) {
                        drawRect(
                            color = Color(0xFF0E131B),
                            topLeft = Offset(px + 1f, py + 1f),
                            size = Size(cellPx - 2f, cellPx - 2f)
                        )
                    }
                    continue
                }

                // Framed tile background
                if (preset == AsciiRenderPreset.FRAMED_TILES) {
                    val frameFill = if (tile.visible) {
                        Color(tile.biome.primaryColorHex).copy(alpha = 0.13f)
                    } else {
                        Color(0xFF141923).copy(alpha = 0.75f)
                    }
                    val frameBorder = if (tile.visible) {
                        Color(tile.biome.primaryColorHex).copy(alpha = 0.32f)
                    } else {
                        Color(0xFF1E2634)
                    }
                    drawRoundRect(
                        color = frameFill,
                        topLeft = Offset(px + 1.5f, py + 1.5f),
                        size = Size(cellPx - 3f, cellPx - 3f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                        color = frameBorder,
                        topLeft = Offset(px + 1.5f, py + 1.5f),
                        size = Size(cellPx - 3f, cellPx - 3f),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = 1f)
                    )
                }

                val isPlayer = (wx == state.playerX && wy == state.playerY)
                val monster = monsterMap[wx to wy]
                val loot = lootMap[wx to wy]

                val (glyphChar, rawColor) = when {
                    isPlayer -> '@' to ArcaneAmber
                    monster != null && (tile.visible || telepathy) -> {
                        monster.glyph to Color(monster.element.glyphColorHex)
                    }
                    loot != null && tile.visible -> {
                        (loot.item?.glyph ?: '$') to Color(loot.item?.colorHex ?: 0xFFFACC15)
                    }
                    else -> {
                        val c = tileColor(tile.type, Color(tile.biome.primaryColorHex))
                        tile.type.glyph to c
                    }
                }

                val finalColor = when (preset) {
                    AsciiRenderPreset.CRT_AMBER -> if (tile.visible || isPlayer) CrtAmberFg else CrtAmberDim
                    AsciiRenderPreset.CRT_GREEN -> if (tile.visible || isPlayer) CrtGreenFg else CrtGreenDim
                    else -> if (tile.visible || isPlayer || (monster != null && telepathy)) {
                        rawColor
                    } else {
                        rawColor.copy(alpha = 0.30f)
                    }
                }

                if (isPlayer) {
                    drawCircle(
                        color = finalColor.copy(alpha = 0.20f),
                        radius = cellPx * 0.52f,
                        center = Offset(px + cellPx / 2f, py + cellPx / 2f)
                    )
                }

                textPaint.color = finalColor.toArgb()
                val textY = py + cellPx / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
                drawContext.canvas.nativeCanvas.drawText(
                    glyphChar.toString(),
                    px + cellPx / 2f,
                    textY,
                    textPaint
                )
            }
        }

        // Floating damage/loot popups
        for (popup in state.popups) {
            val rx = popup.x - startX
            val ry = popup.y - startY
            if (rx in 0 until cols && ry in 0 until rows) {
                val px = offsetX + rx * cellPx + cellPx / 2f
                val py = offsetY + ry * cellPx - 4f
                popupPaint.color = Color(popup.colorHex).toArgb()
                drawContext.canvas.nativeCanvas.drawText(popup.text, px, py, popupPaint)
            }
        }
    }
}

private fun tileColor(type: TileType, biomeColor: Color): Color {
    return when (type) {
        TileType.GRASS -> biomeColor
        TileType.TREE -> Color(0xFF22C55E)
        TileType.WATER -> Color(0xFF38BDF8)
        TileType.LAVA -> Color(0xFFEF4444)
        TileType.ACID -> Color(0xFF84CC16)
        TileType.WALL, TileType.SECRET_DOOR -> Color(0xFF64748B)
        TileType.FLOOR, TileType.ROAD -> Color(0xFF475569)
        TileType.OPEN_DOOR -> Color(0xFFD97706)
        TileType.ORE_VEIN -> Color(0xFFF5A623)
        TileType.CRYSTAL_VEIN -> Color(0xFFA78BFA)
        TileType.STAIRS_DOWN, TileType.DUNGEON_GATE -> Color(0xFFF5A623)
        TileType.STAIRS_UP -> Color(0xFF38BDF8)
        TileType.OUTPOST_ANVIL -> Color(0xFFFACC15)
        TileType.SHRINE -> Color(0xFFA78BFA)
        TileType.WAYSTONE -> Color(0xFF38BDF8)
        TileType.CHEST -> Color(0xFFFACC15)
        TileType.TRAP -> Color(0xFFEF4444)
        TileType.CAMPFIRE -> Color(0xFFF97316)
    }
}
