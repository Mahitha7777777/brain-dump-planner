package com.scheduler.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

@Immutable
data class Palette(
    val id: String,
    val name: String,
    val bg: Color,
    val surface: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val isLight: Boolean = false,
)

/** Colors whose meaning must not change with the theme. */
object Semantic {
    val TaskGreen = Color(0xFF33B679)
    val OnTask = Color(0xFF04210F)
    val ReminderBlue = Color(0xFF7CC8F5)
    val OnReminder = Color(0xFF04202E)
    val Ok = Color(0xFF81C995)
    val OnOk = Color(0xFF0B2E18)
    val Danger = Color(0xFFF28B82)
}

private fun dark(id: String, name: String, bg: Long, surface: Long, accent: Long): Palette {
    val s = Color(surface)
    return Palette(
        id = id, name = name, bg = Color(bg), surface = s,
        border = lerp(s, Color.White, 0.14f),
        text = Color(0xFFE8EAED), muted = Color(0xFF9AA0A6),
        accent = Color(accent), onAccent = Color.Black,
    )
}

val Palettes: List<Palette> = listOf(
    dark("charcoal", "Charcoal", 0xFF202124, 0xFF2D2E31, 0xFFFFFFFF),
    dark("midnight", "Midnight", 0xFF0D1B2A, 0xFF1B263B, 0xFF90CAF9),
    dark("forest", "Forest", 0xFF14231B, 0xFF1F3A2B, 0xFFA5D6A7),
    dark("plum", "Plum", 0xFF231A2E, 0xFF37274A, 0xFFCE93D8),
    dark("ocean", "Ocean", 0xFF0B2A33, 0xFF134552, 0xFF80DEEA),
    dark("sunset", "Sunset", 0xFF2B1A17, 0xFF472B25, 0xFFFFAB91),
    dark("rose", "Rose", 0xFF2D1A22, 0xFF47293A, 0xFFF48FB1),
    dark("slate", "Slate", 0xFF263238, 0xFF37474F, 0xFFB0BEC5),
    dark("mocha", "Mocha", 0xFF2A211C, 0xFF41332A, 0xFFD7B899),
    Palette(
        id = "paper", name = "Paper (light)",
        bg = Color(0xFFF6F4EF), surface = Color.White, border = Color(0xFFDAD6CC),
        text = Color(0xFF202124), muted = Color(0xFF5F6368),
        accent = Color(0xFF202124), onAccent = Color.White, isLight = true,
    ),
)

fun paletteFor(id: String): Palette = Palettes.firstOrNull { it.id == id } ?: Palettes.first()

val LocalPalette = staticCompositionLocalOf { Palettes.first() }

@Composable
fun SchedulerTheme(palette: Palette, content: @Composable () -> Unit) {
    val base = if (palette.isLight) lightColorScheme() else darkColorScheme()
    val scheme = base.copy(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        background = palette.bg,
        onBackground = palette.text,
        surface = palette.bg,
        onSurface = palette.text,
        onSurfaceVariant = palette.muted,
        surfaceVariant = palette.surface,
        surfaceContainerLowest = palette.bg,
        surfaceContainerLow = palette.surface,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.surface,
        surfaceContainerHighest = palette.border,
        outline = palette.muted,
        outlineVariant = palette.border,
        secondaryContainer = palette.border,
        onSecondaryContainer = palette.text,
    )
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
