package com.appfitness.android.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val Pink = Color(0xFFF7A8D8)
val Cyan = Color(0xFF9EE7FF)

/**
 * Four selectable theme styles matching the reference folder (/Downloads/fitnessAPP):
 * - PASTEL_GLOW: Soft glowing pastel pink + light cyan/baby blue wireframe (default)
 * - CYBER_NEON: Deeper dark glow with vibrant neon magenta + electric cyan (Screenshot 174427)
 * - COTTON_CANDY: Dreamy baby-blue <-> baby-pink pastel palette (Screenshots 165240 & 173207)
 * - PINK_CRYSTAL: Glossy crystal pink + pearl rose accents (Screenshot 164245)
 */
enum class AppThemeStyle(
    val key: String,
    val labelEn: String,
    val labelSv: String,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val glowBoost: Float = 1.0f,
) {
    PASTEL_GLOW(
        key = "pastel_glow",
        labelEn = "Pastel Glow",
        labelSv = "Pastell-glow",
        glowPrimary = Color(0xFFF9A8D8),
        glowSecondary = Color(0xFF9EE7FF),
        glowBoost = 1.0f,
    ),
    CYBER_NEON(
        key = "cyber_neon",
        labelEn = "Cyber Neon",
        labelSv = "Cyber Neon",
        glowPrimary = Color(0xFFFF4FD8),
        glowSecondary = Color(0xFF38D9FF),
        glowBoost = 1.45f,
    ),
    COTTON_CANDY(
        key = "cotton_candy",
        labelEn = "Cotton Candy",
        labelSv = "Sockervadd",
        glowPrimary = Color(0xFFFFB8E2),
        glowSecondary = Color(0xFF7CE8EE),
        glowBoost = 0.9f,
    ),
    PINK_CRYSTAL(
        key = "pink_crystal",
        labelEn = "Pink Crystal",
        labelSv = "Rosa Kristall",
        glowPrimary = Color(0xFFF472C4),
        glowSecondary = Color(0xFFFFC1E3),
        glowBoost = 1.1f,
    );

    fun next(): AppThemeStyle = entries[(ordinal + 1) % entries.size]

    fun scheme(dark: Boolean): ColorScheme = when (this) {
        PASTEL_GLOW -> if (dark) darkColorScheme(
            primary = Color(0xFFF9A8D8), onPrimary = Color(0xFF1A1020),
            primaryContainer = Color(0xFF3A1F34), onPrimaryContainer = Color(0xFFFFD8EE),
            secondary = Color(0xFF9EE7FF), onSecondary = Color(0xFF0A1D26),
            secondaryContainer = Color(0xFF15313E), onSecondaryContainer = Color(0xFFD2F4FF),
            background = Color(0xFF0C0F1A), onBackground = Color(0xFFF5F7FF),
            surface = Color(0xFF131826), onSurface = Color(0xFFF5F7FF),
            surfaceVariant = Color(0xFF1E2538), onSurfaceVariant = Color(0xFFB0BCD4),
            surfaceContainerLowest = Color(0xFF090C14),
            surfaceContainerLow = Color(0xFF111624),
            surfaceContainer = Color(0xFF161C2E),
            surfaceContainerHigh = Color(0xFF1B2338),
            surfaceContainerHighest = Color(0xFF1F2840),
            outline = Color(0xFF4A5675), outlineVariant = Color(0xFF28324B),
        ) else lightColorScheme(
            primary = Color(0xFFC03A8C), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFE2F3), onPrimaryContainer = Color(0xFF470B31),
            secondary = Color(0xFF0B7EA3), onSecondary = Color.White,
            secondaryContainer = Color(0xFFD8F5FF), onSecondaryContainer = Color(0xFF053344),
            background = Color(0xFFF8F6FD), onBackground = Color(0xFF1A1826),
            surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1A1826),
            surfaceVariant = Color(0xFFECE9F5), onSurfaceVariant = Color(0xFF5A566E),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFDFBFF),
            surfaceContainer = Color(0xFFF6F2FB),
            surfaceContainerHigh = Color(0xFFF2ECF9),
            surfaceContainerHighest = Color(0xFFFFFBFE),
            outline = Color(0xFFC8BDD9), outlineVariant = Color(0xFFE6DCF0),
        )

        CYBER_NEON -> if (dark) darkColorScheme(
            primary = Color(0xFFFF5CE1), onPrimary = Color(0xFF1A0518),
            primaryContainer = Color(0xFF470C3D), onPrimaryContainer = Color(0xFFFFC9F5),
            secondary = Color(0xFF38D9FF), onSecondary = Color(0xFF031D26),
            secondaryContainer = Color(0xFF093142), onSecondaryContainer = Color(0xFFC4F3FF),
            background = Color(0xFF060711), onBackground = Color(0xFFF5F8FF),
            surface = Color(0xFF0D1021), onSurface = Color(0xFFF5F8FF),
            surfaceVariant = Color(0xFF161B36), onSurfaceVariant = Color(0xFFA8B5D9),
            surfaceContainerLowest = Color(0xFF04050C),
            surfaceContainerLow = Color(0xFF0A0D1C),
            surfaceContainer = Color(0xFF0F1429),
            surfaceContainerHigh = Color(0xFF141A33),
            surfaceContainerHighest = Color(0xFF18203D),
            outline = Color(0xFF3E4C7A), outlineVariant = Color(0xFF212B4D),
        ) else lightColorScheme(
            primary = Color(0xFFB81296), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFD8F7), onPrimaryContainer = Color(0xFF3E0032),
            secondary = Color(0xFF006D94), onSecondary = Color.White,
            secondaryContainer = Color(0xFFCBEFFF), onSecondaryContainer = Color(0xFF002738),
            background = Color(0xFFF4F7FF), onBackground = Color(0xFF101526),
            surface = Color(0xFFFFFFFF), onSurface = Color(0xFF101526),
            surfaceVariant = Color(0xFFE5ECFA), onSurfaceVariant = Color(0xFF4C5775),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF8FAFF),
            surfaceContainer = Color(0xFFF0F4FF),
            surfaceContainerHigh = Color(0xFFEAEFFF),
            surfaceContainerHighest = Color(0xFFFFFFFF),
            outline = Color(0xFFB3C2E3), outlineVariant = Color(0xFFDCE4F7),
        )

        COTTON_CANDY -> if (dark) darkColorScheme(
            primary = Color(0xFFFFB5E0), onPrimary = Color(0xFF26101E),
            primaryContainer = Color(0xFF442238), onPrimaryContainer = Color(0xFFFFE0F2),
            secondary = Color(0xFF7CE8EE), onSecondary = Color(0xFF082124),
            secondaryContainer = Color(0xFF163A3E), onSecondaryContainer = Color(0xFFC9FAFC),
            background = Color(0xFF121521), onBackground = Color(0xFFF9F6FA),
            surface = Color(0xFF1A1E2E), onSurface = Color(0xFFF9F6FA),
            surfaceVariant = Color(0xFF252B3F), onSurfaceVariant = Color(0xFFC2BED1),
            surfaceContainerLowest = Color(0xFF0E1019),
            surfaceContainerLow = Color(0xFF161A28),
            surfaceContainer = Color(0xFF1D2234),
            surfaceContainerHigh = Color(0xFF23293D),
            surfaceContainerHighest = Color(0xFF272E44),
            outline = Color(0xFF59607D), outlineVariant = Color(0xFF323952),
        ) else lightColorScheme(
            primary = Color(0xFFBF448D), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFE5F4), onPrimaryContainer = Color(0xFF470D30),
            secondary = Color(0xFF0A858E), onSecondary = Color.White,
            secondaryContainer = Color(0xFFD4F9FB), onSecondaryContainer = Color(0xFF04363A),
            background = Color(0xFFFFF6FA), onBackground = Color(0xFF241926),
            surface = Color(0xFFFFFFFF), onSurface = Color(0xFF241926),
            surfaceVariant = Color(0xFFF5E9F1), onSurfaceVariant = Color(0xFF6B596A),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFFFAFC),
            surfaceContainer = Color(0xFFFDF2F7),
            surfaceContainerHigh = Color(0xFFFAECF3),
            surfaceContainerHighest = Color(0xFFFFFFFF),
            outline = Color(0xFFDFC4D6), outlineVariant = Color(0xFFF2DFEC),
        )

        PINK_CRYSTAL -> if (dark) darkColorScheme(
            primary = Color(0xFFFF82CF), onPrimary = Color(0xFF29071D),
            primaryContainer = Color(0xFF4F173A), onPrimaryContainer = Color(0xFFFFD8EE),
            secondary = Color(0xFFFFC1E3), onSecondary = Color(0xFF2A0D1E),
            secondaryContainer = Color(0xFF421C32), onSecondaryContainer = Color(0xFFFFE6F4),
            background = Color(0xFF150C14), onBackground = Color(0xFFFFF5FA),
            surface = Color(0xFF20131E), onSurface = Color(0xFFFFF5FA),
            surfaceVariant = Color(0xFF2E1C2B), onSurfaceVariant = Color(0xFFD4B4C9),
            surfaceContainerLowest = Color(0xFF10080F),
            surfaceContainerLow = Color(0xFF1B1019),
            surfaceContainer = Color(0xFF241522),
            surfaceContainerHigh = Color(0xFF2C1A29),
            surfaceContainerHighest = Color(0xFF321E2F),
            outline = Color(0xFF6E4764), outlineVariant = Color(0xFF40263B),
        ) else lightColorScheme(
            primary = Color(0xFFC22D8A), onPrimary = Color.White,
            primaryContainer = Color(0xFFFFDDF0), onPrimaryContainer = Color(0xFF490630),
            secondary = Color(0xFF8C3B70), onSecondary = Color.White,
            secondaryContainer = Color(0xFFFBE6F2), onSecondaryContainer = Color(0xFF3A102B),
            background = Color(0xFFFFF4F9), onBackground = Color(0xFF281522),
            surface = Color(0xFFFFFFFF), onSurface = Color(0xFF281522),
            surfaceVariant = Color(0xFFF7E4EF), onSurfaceVariant = Color(0xFF735267),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFFFF9FC),
            surfaceContainer = Color(0xFFFEEFF7),
            surfaceContainerHigh = Color(0xFFFCE6F2),
            surfaceContainerHighest = Color(0xFFFFFFFF),
            outline = Color(0xFFE3BCD3), outlineVariant = Color(0xFFF5D8E9),
        )
    }

    companion object {
        fun byKey(k: String?) = entries.firstOrNull { it.key == k } ?: PASTEL_GLOW
    }
}

val LocalAppThemeStyle = compositionLocalOf { AppThemeStyle.PASTEL_GLOW }

/** Soft outline glow from three strokes (no blur). Uses active theme gradient when colors match. */
fun Modifier.glow(color: Color, radius: Dp = 20.dp, secondary: Color? = null) = drawWithCache {
    val r = CornerRadius(radius.toPx())
    val strokes = listOf(10.dp to 0.08f, 5.dp to 0.16f, 1.5.dp to 0.92f).map { (w, a) -> Stroke(w.toPx()) to a }
    val brush = if (secondary != null) Brush.linearGradient(listOf(color, secondary)) else null
    onDrawBehind {
        strokes.forEach { (s, a) ->
            if (brush != null) {
                drawRoundRect(brush, cornerRadius = r, alpha = a, style = s)
            } else {
                drawRoundRect(color, cornerRadius = r, alpha = a, style = s)
            }
        }
    }
}
