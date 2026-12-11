package com.hisokadrip.spacegoat.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object C {
    val bg = Color(0xFF08090E)
    val panel = Color(0xFF11131C)
    val panel2 = Color(0xFF181B27)
    val line = Color(0x14FFFFFF)
    val text = Color(0xFFECEEF6)
    val muted = Color(0xFF8A8FA6)
    val accent = Color(0xFF8B7BFF)
    val blue = Color(0xFF5AA8FF)
    val cyan = Color(0xFF22D3EE)
    val good = Color(0xFF4ADE80)
    val warn = Color(0xFFFBBF24)
    val bad = Color(0xFFFB7185)
    val grad = Brush.horizontalGradient(listOf(accent, blue, cyan))

    /** Colours for chart slices, in order. */
    val slices = listOf(
        Color(0xFF8B7BFF), Color(0xFF5AA8FF), Color(0xFF22D3EE), Color(0xFF4ADE80), Color(0xFFFBBF24),
        Color(0xFFFB923C), Color(0xFFFB7185), Color(0xFFF472B6), Color(0xFFC084FC), Color(0xFF2DD4BF),
    )
}

@Composable
fun SpaceGoatTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.accent,
            onPrimary = Color.White,
            secondary = C.cyan,
            background = C.bg,
            onBackground = C.text,
            surface = C.panel,
            onSurface = C.text,
            surfaceVariant = C.panel2,
            onSurfaceVariant = C.muted,
            surfaceContainer = C.panel,
            error = C.bad,
            outline = C.muted,
        ),
        content = content,
    )
}
