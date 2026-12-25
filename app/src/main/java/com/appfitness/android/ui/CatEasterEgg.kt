package com.appfitness.android.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

/** Pixel-art palette matching her fluffy brown tabby cat with amber eyes & tiny fangs. */
private object CatPalette {
    val FurDark = Color(0xFF3E2719)
    val FurMid = Color(0xFF6B4429)
    val FurWarm = Color(0xFF9C663B)
    val FurLight = Color(0xFFC99362)
    val EarInner = Color(0xFFEBA8B8)
    val EyeAmber = Color(0xFFFFB732)
    val Pupil = Color(0xFF1A120E)
    val Nose = Color(0xFFD9726A)
    val Fang = Color(0xFFFFFFFF)
}

private enum class CatMode { HIDDEN, WALKING, SLEEPING, PEEKING, RUNNING }

/**
 * Subtle, tiny interactive pixel cat that occasionally appears along the bottom edge above the
 * navigation bar (walking across, napping with zZz, or peeking up). Tap it to startle it with
 * tiny fangs + "Mjau!"/"Meow!" and watch it sprint off screen.
 */
@Composable
fun BottomCatEasterEgg(
    triggerKey: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val sv = Locale.getDefault().language == "sv"
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(CatMode.HIDDEN) }
    var facingRight by remember { mutableStateOf(true) }
    var bubble by remember { mutableStateOf<String?>(null) }
    val xFrac = remember { Animatable(-0.15f) }

    // Occasionally spawn a tiny cat appearance when switching screens.
    LaunchedEffect(triggerKey) {
        if (mode != CatMode.HIDDEN) return@LaunchedEffect
        // First tab switch or ~45% chance on subsequent switches
        val shouldSpawn = triggerKey == 0 || Random.nextFloat() < 0.45f
        if (!shouldSpawn) return@LaunchedEffect
        delay(if (triggerKey == 0) 2500L else 1200L)
        if (mode != CatMode.HIDDEN) return@LaunchedEffect
        when (Random.nextInt(3)) {
            0 -> {
                facingRight = Random.nextBoolean()
                mode = CatMode.WALKING
                xFrac.snapTo(if (facingRight) -0.15f else 1.15f)
                xFrac.animateTo(
                    targetValue = if (facingRight) 1.15f else -0.15f,
                    animationSpec = tween(durationMillis = 8500, easing = LinearEasing),
                )
                if (mode == CatMode.WALKING) mode = CatMode.HIDDEN
            }
            1 -> {
                facingRight = false
                xFrac.snapTo(0.76f)
                mode = CatMode.SLEEPING
                delay(14_000L)
                if (mode == CatMode.SLEEPING) mode = CatMode.HIDDEN
            }
            else -> {
                facingRight = true
                xFrac.snapTo(0.18f + Random.nextFloat() * 0.55f)
                mode = CatMode.PEEKING
                delay(9_000L)
                if (mode == CatMode.PEEKING) mode = CatMode.HIDDEN
            }
        }
    }

    if (mode == CatMode.HIDDEN) return

    val inf = rememberInfiniteTransition(label = "catAnim")
    val frameTick by inf.animateFloat(
        initialValue = 0f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Restart),
        label = "catFrame",
    )
    val frame = frameTick.toInt() % 2

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val catPx = (xFrac.value * wPx).roundToInt()

        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .offset { IntOffset(catPx, 0) }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    if (mode == CatMode.RUNNING) return@clickable
                    val wasSleeping = mode == CatMode.SLEEPING
                    mode = CatMode.RUNNING
                    bubble = if (sv) {
                        if (wasSleeping) "Mjau?!" else "Mjau!"
                    } else {
                        if (wasSleeping) "Meow?!" else "Meow!"
                    }
                    val runRight = xFrac.value < 0.5f
                    facingRight = runRight
                    scope.launch {
                        xFrac.animateTo(
                            targetValue = if (runRight) 1.25f else -0.25f,
                            animationSpec = tween(durationMillis = 650, easing = LinearEasing),
                        )
                        bubble = null
                        mode = CatMode.HIDDEN
                    }
                },
        ) {
            PixelCatSprite(
                mode = mode,
                frame = frame,
                facingRight = facingRight,
                size = 38.dp,
            )
            bubble?.let { msg ->
                Text(
                    msg,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 22.dp),
                )
            }
            if (mode == CatMode.SLEEPING) {
                Text(
                    if (frame == 0) "z" else "zZ",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(bottom = 18.dp),
                )
            }
        }
    }
}

/**
 * Tiny curious pixel cat shown while searching for food or waiting for Gemini calorie analysis.
 * Tap it for a little fang reaction ("Gott?" / "Nom?").
 */
@Composable
fun FoodSniffingCat(
    enabled: Boolean,
    searching: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val sv = Locale.getDefault().language == "sv"
    var reaction by remember { mutableStateOf<String?>(null) }
    var tapCount by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    val inf = rememberInfiniteTransition(label = "sniffCat")
    val tick by inf.animateFloat(
        initialValue = 0f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(if (searching) 280 else 650, easing = LinearEasing), RepeatMode.Restart),
        label = "sniffFrame",
    )
    val frame = tick.toInt() % 2

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
        ) {
            tapCount++
            val wordsSv = listOf("Gott?", "Mjau!", "Mat?!", "Nom!")
            val wordsEn = listOf("Nom?", "Meow!", "Food?!", "Yum!")
            reaction = (if (sv) wordsSv else wordsEn)[tapCount % 4]
            scope.launch {
                delay(1400L)
                reaction = null
            }
        },
    ) {
        PixelCatSprite(
            mode = if (reaction != null) CatMode.RUNNING else if (searching) CatMode.WALKING else CatMode.PEEKING,
            frame = frame,
            facingRight = true,
            size = 32.dp,
        )
        reaction?.let { msg ->
            Text(
                msg,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

@Composable
private fun PixelCatSprite(
    mode: CatMode,
    frame: Int,
    facingRight: Boolean,
    size: Dp,
) {
    Canvas(Modifier.size(size)) {
        val grid = 14
        val px = this.size.width / grid
        fun p(x: Int, y: Int, c: Color) {
            val rx = if (facingRight) x else (grid - 1 - x)
            drawRect(c, Offset(rx * px, y * px), Size(px + 0.5f, px + 0.5f))
        }

        when (mode) {
            CatMode.SLEEPING -> {
                // Curled fluffy brown tabby ball + tucked tail
                for (x in 3..10) for (y in 8..11) p(x, y, if ((x + y) % 3 == 0) CatPalette.FurDark else CatPalette.FurMid)
                for (x in 4..9) p(x, 7, CatPalette.FurWarm)
                // Head tucked on left
                for (x in 2..5) for (y in 8..10) p(x, y, CatPalette.FurWarm)
                p(2, 7, CatPalette.FurDark); p(5, 7, CatPalette.FurDark) // ears
                p(3, 9, CatPalette.Pupil); p(4, 9, CatPalette.Pupil) // closed eyes
                // Fluffy tail tip breathing
                p(11, if (frame == 0) 10 else 9, CatPalette.FurLight)
                p(12, if (frame == 0) 9 else 8, CatPalette.FurDark)
            }
            CatMode.PEEKING -> {
                // Ears & amber eyes peeking up from bottom
                val yOff = if (frame == 0) 0 else 1
                p(4, 7 + yOff, CatPalette.FurDark); p(5, 8 + yOff, CatPalette.EarInner)
                p(9, 7 + yOff, CatPalette.FurDark); p(8, 8 + yOff, CatPalette.EarInner)
                for (x in 4..9) for (y in 9 + yOff..12) p(x, y, if (x % 2 == 0) CatPalette.FurWarm else CatPalette.FurMid)
                p(5, 10 + yOff, CatPalette.EyeAmber); p(8, 10 + yOff, CatPalette.EyeAmber)
                p(6, 11 + yOff, CatPalette.Nose); p(7, 11 + yOff, CatPalette.Nose)
                // Little paws gripping edge
                p(3, 12, CatPalette.FurLight); p(10, 12, CatPalette.FurLight)
            }
            CatMode.WALKING, CatMode.RUNNING -> {
                val startled = mode == CatMode.RUNNING
                // Fluffy tail up behind
                p(1, if (frame == 0) 5 else 4, CatPalette.FurDark)
                p(2, 6, CatPalette.FurWarm)
                p(3, 7, CatPalette.FurMid)
                // Fluffy body with tabby stripes
                for (x in 3..8) for (y in 7..10) {
                    val col = when {
                        x == 4 || x == 7 -> CatPalette.FurDark
                        y == 10 -> CatPalette.FurLight
                        else -> CatPalette.FurMid
                    }
                    p(x, y, col)
                }
                // Fluffy mane & head
                for (x in 7..11) for (y in 4..8) p(x, y, if (y == 8) CatPalette.FurLight else CatPalette.FurWarm)
                // Ears with tufts
                p(7, 3, CatPalette.FurDark); p(8, 3, CatPalette.EarInner)
                p(10, 3, CatPalette.EarInner); p(11, 3, CatPalette.FurDark)
                // Amber eyes
                p(8, 5, CatPalette.EyeAmber); p(10, 5, CatPalette.EyeAmber)
                // Nose
                p(9, 6, CatPalette.Nose)
                // Iconic tiny white fangs when startled/running!
                if (startled) {
                    p(8, 7, CatPalette.Fang)
                    p(10, 7, CatPalette.Fang)
                }
                // Walking / sprinting legs (2-frame)
                val step = if (frame == 0) 0 else 1
                p(3 + step, 11, CatPalette.FurDark); p(3 + step, 12, CatPalette.FurLight)
                p(5 - step, 11, CatPalette.FurMid); p(5 - step, 12, CatPalette.FurLight)
                p(7 + step, 11, CatPalette.FurDark); p(7 + step, 12, CatPalette.FurLight)
                p(9 - step, 11, CatPalette.FurMid); p(9 - step, 12, CatPalette.FurLight)
            }
            CatMode.HIDDEN -> {}
        }
    }
}
