package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AsciiRenderPreset(val label: String, val subtitle: String) {
    GLOWING_TERMINAL("Glowing Terminal", "Pure luminous glyphs on obsidian"),
    FRAMED_TILES("Framed Biome Tiles", "Crisp glyphs in subtle bordered cells"),
    CRT_AMBER("Retro CRT Amber", "Warm monochrome phosphor amber"),
    CRT_GREEN("Retro CRT Green", "Classic emerald terminal phosphor")
}

private val GlyphWildsColorScheme = darkColorScheme(
    primary = ArcaneAmber,
    onPrimary = Color(0xFF1A1100),
    primaryContainer = ArcaneAmberDim,
    onPrimaryContainer = TextPrimary,
    secondary = CyanAether,
    onSecondary = Color(0xFF001E2E),
    secondaryContainer = CyanAetherDeep,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldMoss,
    onTertiary = Color(0xFF002114),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CharcoalSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondary,
    outline = SlateBorder,
    error = EmberCrimson,
    onError = Color.White
)

@Composable
fun GlyphWildsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GlyphWildsColorScheme,
        typography = Typography,
        content = content
    )
}
