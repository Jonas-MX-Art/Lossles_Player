package com.audiopuro.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class OledPalette(
    val id: String,
    val label: String,
    val accent: Color,
    val accentDim: Color,
    val secondary: Color
) {
    PURPLE("purple", "Negro con Morado", Color(0xFFA855F7), Color(0xFF4C1D95), Color(0xFFC084FC)),
    RED("red", "Negro con Rojo", Color(0xFFEF4444), Color(0xFF7F1D1D), Color(0xFFF87171)),
    NAVY("navy", "Negro con Azul Marino", Color(0xFF3B82F6), Color(0xFF1E3A8A), Color(0xFF60A5FA)),
    EMERALD("emerald", "Negro con Verde Esmeralda", Color(0xFF10B981), Color(0xFF064E3B), Color(0xFF34D399)),
    GRAPHITE_AMBER("amber", "Negro con Grafito / Ámbar", Color(0xFFF59E0B), Color(0xFF3F3F46), Color(0xFFA1A1AA));

    companion object {
        fun fromId(id: String?): OledPalette = entries.firstOrNull { it.id == id } ?: PURPLE
    }
}

val PureBlack = Color(0xFF000000)
val PanelDark = Color(0xFF0A0A0D)
val PanelElevated = Color(0xFF141418)
val HairlineBorder = Color(0xFF232329)
val InkPrimary = Color(0xFFF4F4F5)
val InkMuted = Color(0xFF9CA3AF)

val LocalPalette = staticCompositionLocalOf { OledPalette.PURPLE }

@Composable
fun AudioPuroTheme(palette: OledPalette, content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = palette.accent,
        onPrimary = PureBlack,
        primaryContainer = palette.accentDim,
        onPrimaryContainer = InkPrimary,
        secondary = palette.secondary,
        background = PureBlack,
        onBackground = InkPrimary,
        surface = PanelDark,
        onSurface = InkPrimary,
        surfaceVariant = PanelElevated,
        onSurfaceVariant = InkMuted,
        outline = HairlineBorder
    )
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
