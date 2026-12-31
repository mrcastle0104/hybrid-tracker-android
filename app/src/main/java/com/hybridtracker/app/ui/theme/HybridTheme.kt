package com.hybridtracker.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class HybridPalette(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val card2: Color,
    val bdr: Color,
    val bdr2: Color,
    val txt: Color,
    val sub: Color,
    val mut: Color,
    val ind: Color,
    val indL: Color,
    val grn: Color,
    val pur: Color,
    val amb: Color,
    val red: Color,
    val ceilTxt: Color
)

val DarkHybridPalette = HybridPalette(
    isDark = true,
    bg = Color(0xFF0B0F19),
    card = Color(0xFF131A2A),
    card2 = Color(0xFF192236),
    bdr = Color(0xFF243049),
    bdr2 = Color(0xFF314163),
    txt = Color(0xFFF1F5F9),
    sub = Color(0xFF94A3B8),
    mut = Color(0xFF64748B),
    ind = Color(0xFF4F46E5),
    indL = Color(0xFF818CF8),
    grn = Color(0xFF22C55E),
    pur = Color(0xFFA855F7),
    amb = Color(0xFFF59E0B),
    red = Color(0xFFEF4444),
    ceilTxt = Color(0xFFFCA5A5)
)

val LightHybridPalette = HybridPalette(
    isDark = false,
    bg = Color(0xFFF1F5F9),
    card = Color(0xFFFFFFFF),
    card2 = Color(0xFFF8FAFC),
    bdr = Color(0xFFE2E8F0),
    bdr2 = Color(0xFFCBD5E1),
    txt = Color(0xFF0F172A),
    sub = Color(0xFF475569),
    mut = Color(0xFF64748B),
    ind = Color(0xFF4F46E5),
    indL = Color(0xFF6366F1),
    grn = Color(0xFF16A34A),
    pur = Color(0xFF9333EA),
    amb = Color(0xFFD97706),
    red = Color(0xFFDC2626),
    ceilTxt = Color(0xFFB91C1C)
)

val LocalHybridColors = staticCompositionLocalOf { DarkHybridPalette }

fun parseHexColor(hex: String, fallback: Color = Color(0xFF4F46E5)): Color {
    return runCatching {
        val clean = hex.trim().removePrefix("#")
        when (clean.length) {
            6 -> Color(("FF$clean").toLong(16))
            8 -> Color(clean.toLong(16))
            else -> fallback
        }
    }.getOrDefault(fallback)
}

@Composable
fun HybridTrackerTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkHybridPalette else LightHybridPalette
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.ind,
            secondary = palette.indL,
            background = palette.bg,
            surface = palette.card,
            surfaceVariant = palette.card2,
            onPrimary = Color.White,
            onBackground = palette.txt,
            onSurface = palette.txt,
            outline = palette.bdr
        )
    } else {
        lightColorScheme(
            primary = palette.ind,
            secondary = palette.indL,
            background = palette.bg,
            surface = palette.card,
            surfaceVariant = palette.card2,
            onPrimary = Color.White,
            onBackground = palette.txt,
            onSurface = palette.txt,
            outline = palette.bdr
        )
    }

    CompositionLocalProvider(LocalHybridColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
