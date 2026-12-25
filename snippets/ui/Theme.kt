package com.appfitness.android.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val Pink = Color(0xFFF7A8D8)
val Cyan = Color(0xFF9EE7FF)

val DarkScheme = darkColorScheme(
    primary = Pink, onPrimary = Color(0xFF1A1D2B),
    secondary = Cyan, onSecondary = Color(0xFF1A1D2B),
    background = Color(0xFF0E1018), onBackground = Color(0xFFF4F6FB),
    surface = Color(0xFF161A26), onSurface = Color(0xFFF4F6FB),
    surfaceVariant = Color(0xFF1F2433), onSurfaceVariant = Color(0xFFA5AEBF),
)

val LightScheme = lightColorScheme(
    primary = Color(0xFFA8347A), onPrimary = Color.White,
    secondary = Color(0xFF0B6A8C), onSecondary = Color.White,
    background = Color(0xFFF6F8FC), onBackground = Color(0xFF1A1D2B),
    surface = Color.White, onSurface = Color(0xFF1A1D2B),
    surfaceVariant = Color(0xFFEDF0F7), onSurfaceVariant = Color(0xFF5B6478),
)

/** Soft outline glow from three strokes. No blur. */
fun Modifier.glow(color: Color, radius: Dp = 20.dp) = drawWithCache {
    val r = CornerRadius(radius.toPx())
    val strokes = listOf(10.dp to 0.06f, 5.dp to 0.12f, 1.5.dp to 0.9f).map { (w, a) -> Stroke(w.toPx()) to a }
    onDrawBehind { strokes.forEach { (s, a) -> drawRoundRect(color, cornerRadius = r, alpha = a, style = s) } }
}
