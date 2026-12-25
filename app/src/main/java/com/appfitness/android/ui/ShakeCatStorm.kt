package com.appfitness.android.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.appfitness.android.R
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** Lightweight SoundPool wrapper for overlapping cat meows (storm + rest timer). */
class MeowPlayer(ctx: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(5)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val ids = listOf(
        pool.load(ctx, R.raw.meow_1, 1),
        pool.load(ctx, R.raw.meow_2, 1),
        pool.load(ctx, R.raw.meow_3, 1),
    )

    fun play(rate: Float = Random.nextFloat() * 0.25f + 0.9f) {
        val id = ids[Random.nextInt(ids.size)]
        pool.play(id, 0.7f, 0.7f, 1, 0, rate)
    }

    fun release() {
        runCatching { pool.release() }
    }
}

/** Listens for a firm phone shake (2.5G threshold + 2.5s cooldown so walking doesn't trigger it). */
@Composable
fun ShakeDetectorEffect(enabled: Boolean, onShake: () -> Unit) {
    val ctx = LocalContext.current
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || accel == null) return@DisposableEffect onDispose {}

        var lastShakeMs = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val gx = e.values[0] / SensorManager.GRAVITY_EARTH
                val gy = e.values[1] / SensorManager.GRAVITY_EARTH
                val gz = e.values[2] / SensorManager.GRAVITY_EARTH
                val gForce = sqrt((gx * gx + gy * gy + gz * gz).toDouble())
                val now = System.currentTimeMillis()
                if (gForce > 2.55 && now - lastShakeMs > 2500L) {
                    lastShakeMs = now
                    onShake()
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
}

private data class StormCat(
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var landed: Boolean = false,
    var lifeSec: Float = 0f,
    var maxLifeSec: Float = 5.5f,
    var bolted: Boolean = false,
)

/**
 * Full-screen overlay where pixel cats rain down from the top, bounce, and sprint around
 * with meows when the user shakes the phone. Tapping any cat makes it meow & bolt off-screen.
 */
@Composable
fun CatStormOverlay(
    burstId: Int,
    onMeow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (burstId <= 0) return
    val cats = remember { mutableStateListOf<StormCat>() }
    var tick by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    BoxWithConstraints(modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val catPx = with(density) { 44.dp.toPx() }

        LaunchedEffect(burstId) {
            val baseId = burstId * 100
            val count = 6
            repeat(count) { idx ->
                val startX = Random.nextFloat() * (widthPx - catPx).coerceAtLeast(1f)
                val dir = if (Random.nextBoolean()) 1f else -1f
                cats.add(
                    StormCat(
                        id = baseId + idx,
                        x = startX,
                        y = -catPx - Random.nextFloat() * 240f,
                        vx = dir * (160f + Random.nextFloat() * 220f),
                        vy = 80f + Random.nextFloat() * 140f,
                        maxLifeSec = 4.5f + Random.nextFloat() * 2.5f,
                    )
                )
            }
            // Staggered meows as the cats fall in!
            onMeow()
            delay(180)
            onMeow()
            delay(220)
            onMeow()
        }

        LaunchedEffect(burstId, cats.size) {
            if (cats.isEmpty()) return@LaunchedEffect
            var lastNanos = 0L
            val gravity = 1600f
            val floorY = (heightPx - catPx - 12f).coerceAtLeast(0f)
            while (cats.isNotEmpty()) {
                withFrameNanos { now ->
                    val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos).coerceAtMost(50_000_000L) / 1_000_000_000f)
                    lastNanos = now
                    val iter = cats.listIterator()
                    while (iter.hasNext()) {
                        val c = iter.next()
                        c.lifeSec += dt
                        c.vy += gravity * dt
                        c.x += c.vx * dt
                        c.y += c.vy * dt

                        if (c.y >= floorY) {
                            c.y = floorY
                            if (!c.landed) {
                                c.landed = true
                                c.vy = -abs(c.vy) * 0.42f
                            } else if (abs(c.vy) > 90f) {
                                c.vy = -abs(c.vy) * 0.35f
                            } else {
                                c.vy = 0f
                            }
                        }

                        // Bounce off left/right walls until life expires or bolted, then run off-screen!
                        if (!c.bolted && c.lifeSec < c.maxLifeSec) {
                            if (c.x < 0f) {
                                c.x = 0f
                                c.vx = abs(c.vx)
                            } else if (c.x > widthPx - catPx) {
                                c.x = widthPx - catPx
                                c.vx = -abs(c.vx)
                            }
                        } else if (c.x < -catPx * 1.5f || c.x > widthPx + catPx * 1.5f) {
                            iter.remove()
                        }
                    }
                    tick++
                }
            }
        }

        // Read tick so Compose redraws cat positions each frame
        if (tick >= 0) {
            cats.forEach { c ->
                val facingRight = c.vx >= 0f
                val step = ((c.lifeSec * 10f).toInt() % 2 == 0)
                Box(
                    Modifier
                        .offset { IntOffset(c.x.roundToInt(), c.y.roundToInt()) }
                        .size(44.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!c.bolted) {
                                c.bolted = true
                                c.vx = (if (facingRight) 1f else -1f) * 900f
                                c.vy = -320f
                                onMeow()
                            }
                        },
                ) {
                    StormPixelCat(facingRight = facingRight, step = step, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun StormPixelCat(facingRight: Boolean, step: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val px = size.minDimension / 12f
        fun p(gx: Int, gy: Int, w: Int = 1, h: Int = 1, c: Color) {
            val rx = if (facingRight) gx else (12 - gx - w)
            drawRect(c, Offset(rx * px, gy * px), Size(w * px, h * px))
        }
        val fur = Color(0xFF7B5335)
        val dark = Color(0xFF3E2616)
        val belly = Color(0xFFD5A97A)
        val eye = Color(0xFFFFD54F)
        val nose = Color(0xFFFF9EB5)
        // Ears
        p(7, 2, 1, 1, dark); p(10, 2, 1, 1, dark)
        // Head
        p(7, 3, 4, 3, fur); p(8, 4, 1, 1, eye); p(10, 4, 1, 1, eye); p(9, 5, 1, 1, nose)
        // Body
        p(3, 5, 5, 4, fur); p(4, 6, 3, 2, belly); p(4, 5, 1, 1, dark); p(6, 5, 1, 1, dark)
        // Tail up!
        p(1, if (step) 3 else 4, 2, 1, dark); p(2, 5, 1, 1, fur)
        // Running legs
        if (step) {
            p(3, 9, 1, 2, dark); p(7, 9, 1, 2, dark)
        } else {
            p(4, 9, 1, 2, dark); p(6, 9, 1, 2, dark)
        }
    }
}

/**
 * Bangchot's 3-hour Marvin quote card: tiny pixel cat + glowing speech bubble.
 * Tapping the cat/card plays a meow and lets the user collapse it for now.
 */
@Composable
fun MarvinCatQuoteCard(
    quote: String,
    onMeow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var dismissed by remember(quote) { mutableStateOf(false) }
    var step by remember { mutableStateOf(false) }
    LaunchedEffect(quote) {
        while (true) {
            delay(420)
            step = !step
        }
    }
    if (dismissed) return
    val style = LocalAppThemeStyle.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .glow(style.glowSecondary, radius = 14.dp)
            .clickable {
                onMeow()
                dismissed = true
            },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StormPixelCat(facingRight = true, step = step, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "“$quote”",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
