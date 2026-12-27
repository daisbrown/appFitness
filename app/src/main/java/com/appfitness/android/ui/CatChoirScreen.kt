package com.appfitness.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.appfitness.android.data.CatChoirPlayer
import com.appfitness.android.data.CatSong
import com.appfitness.android.data.CatVoice
import com.appfitness.android.data.MeowPad
import com.appfitness.android.data.SongGroup
import java.util.Locale

@Composable
fun CatChoirOverlay(
    onClose: () -> Unit,
) {
    BackHandler {
        CatChoirPlayer.stop()
        onClose()
    }
    DisposableEffect(Unit) {
        onDispose { CatChoirPlayer.stop() }
    }

    val sv = Locale.getDefault().language == "sv"
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val appStyle = LocalAppThemeStyle.current

    var voice by remember { mutableStateOf(CatVoice.BANGCHOT) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var playingSongId by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var singing by remember { mutableStateOf(false) }
    var beatTick by remember { mutableIntStateOf(0) }

    fun playWithCurrent(song: CatSong) {
        playingSongId = song.id
        progress = 0f
        CatChoirPlayer.playSong(
            scope = scope,
            song = song,
            voice = voice,
            speed = speed.toDouble(),
            onBeat = { idx, total, isNote ->
                progress = (idx + 1).toFloat() / total.coerceAtLeast(1)
                singing = isNote
                beatTick++
            },
            onFinished = {
                if (playingSongId == song.id) {
                    playingSongId = null
                    singing = false
                    progress = 0f
                }
            },
        )
    }

    fun toggleSong(song: CatSong) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (playingSongId == song.id) {
            CatChoirPlayer.stop()
            playingSongId = null
            singing = false
            progress = 0f
        } else {
            playWithCurrent(song)
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    CatChoirPlayer.stop()
                    onClose()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (sv) "Tillbaka" else "Back")
                }
                Text(
                    if (sv) "🐱 Kattkör & Mjau" else "🐱 Cat Choir & Meows",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (playingSongId != null) {
                    OutlinedButton(onClick = {
                        CatChoirPlayer.stop()
                        playingSongId = null
                        singing = false
                        progress = 0f
                    }) {
                        Text(if (sv) "Stopp" else "Stop", maxLines = 1)
                    }
                } else {
                    OutlinedButton(onClick = {
                        val pick = CatChoirPlayer.SONGS.random()
                        playWithCurrent(pick)
                    }) {
                        Text(if (sv) "🎲 Slumpa" else "🎲 Surprise", maxLines = 1)
                    }
                }
            }

            // Animated singing cat stage (tap any cat to make it meow!)
            Card(
                Modifier.fillMaxWidth().glow(appStyle.glowPrimary, secondary = appStyle.glowSecondary),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (singing) {
                        val notes = listOf("♪", "♫", "🐾", "🎵")
                        Text(
                            "${notes[beatTick % notes.size]}   ${notes[(beatTick + 1) % notes.size]}   ${notes[(beatTick + 2) % notes.size]}",
                            style = MaterialTheme.typography.titleMedium,
                            color = appStyle.glowPrimary,
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        val bounceA = if (singing && beatTick % 2 == 0) (-6).dp else 0.dp
                        val bounceB = if (singing && beatTick % 2 == 1) (-8).dp else 0.dp
                        SingingCatAvatar(
                            fur = Color(0xFFFF8EC4),
                            dark = Color(0xFFD84B8E),
                            eye = Color(0xFF5CE1E6),
                            mouthOpen = singing && (voice == CatVoice.CHOIR || voice == CatVoice.KITTEN),
                            modifier = Modifier
                                .size(54.dp)
                                .offset(y = bounceA)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    playingSongId = null
                                    singing = true
                                    beatTick++
                                    CatChoirPlayer.playPad(scope, MeowPad.KITTEN) { singing = false }
                                },
                        )
                        SingingCatAvatar(
                            fur = Color(0xFF7B5335),
                            dark = Color(0xFF3E2616),
                            eye = Color(0xFFFFD54F),
                            mouthOpen = singing,
                            modifier = Modifier
                                .size(68.dp)
                                .offset(y = bounceB)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    playingSongId = null
                                    singing = true
                                    beatTick++
                                    CatChoirPlayer.playPad(scope, MeowPad.CLASSIC) { singing = false }
                                },
                        )
                        SingingCatAvatar(
                            fur = Color(0xFF5CE1E6),
                            dark = Color(0xFF1F9CA8),
                            eye = Color(0xFFFF8EC4),
                            mouthOpen = singing && (voice == CatVoice.CHOIR || voice == CatVoice.CHONKY || voice == CatVoice.CYBER),
                            modifier = Modifier
                                .size(54.dp)
                                .offset(y = bounceA)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    playingSongId = null
                                    singing = true
                                    beatTick++
                                    CatChoirPlayer.playPad(scope, MeowPad.GRUMPY) { singing = false }
                                },
                        )
                    }
                    Text(
                        if (playingSongId != null) {
                            val active = CatChoirPlayer.SONGS.firstOrNull { it.id == playingSongId }
                            val title = active?.let { if (sv) it.titleSv else it.titleEn } ?: ""
                            "♪ $title ♫"
                        } else {
                            if (sv) "Välj röst och en sång nedan!" else "Pick a cat voice and tap a song below!"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (playingSongId != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = appStyle.glowPrimary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }
            }

            // Cat voice picker + Tempo (Slow / Normal / Zoomies!)
            Text(
                if (sv) "Kattröst & Tempo" else "Cat Voice & Tempo",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CatVoice.entries.forEach { v ->
                    FilterChip(
                        selected = voice == v,
                        onClick = {
                            voice = v
                            playingSongId?.let { id ->
                                CatChoirPlayer.SONGS.firstOrNull { it.id == id }?.let { playWithCurrent(it) }
                            }
                        },
                        label = { Text(if (sv) v.labelSv else v.labelEn, maxLines = 1) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val speeds = listOf(
                    0.8f to (if (sv) "🐢 0.8× Långsam" else "🐢 0.8× Slow"),
                    1.0f to (if (sv) "1.0× Normal" else "1.0× Normal"),
                    1.35f to (if (sv) "⚡ 1.35× Zoomies!" else "⚡ 1.35× Zoomies!"),
                )
                speeds.forEach { (sp, label) ->
                    FilterChip(
                        selected = speed == sp,
                        onClick = {
                            speed = sp
                            playingSongId?.let { id ->
                                CatChoirPlayer.SONGS.firstOrNull { it.id == id }?.let { playWithCurrent(it) }
                            }
                        },
                        label = { Text(label, maxLines = 1) },
                    )
                }
            }

            // Christmas Songs section
            Text(
                if (sv) "🎄 Julsånger (Mjau-version)" else "🎄 Christmas Songs (Meow Edition)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            CatChoirPlayer.SONGS.filter { it.group == SongGroup.CHRISTMAS }.forEach { song ->
                SongRow(
                    title = if (sv) song.titleSv else song.titleEn,
                    playing = playingSongId == song.id,
                    onClick = { toggleSong(song) },
                )
            }

            // Popular Swedish Songs section
            Text(
                if (sv) "🇸🇪 Svenska klassiker (Mjau-version)" else "🇸🇪 Popular Swedish Songs (Meow Edition)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            CatChoirPlayer.SONGS.filter { it.group == SongGroup.SWEDISH }.forEach { song ->
                SongRow(
                    title = if (sv) song.titleSv else song.titleEn,
                    playing = playingSongId == song.id,
                    onClick = { toggleSong(song) },
                )
            }

            // Quick Meow Soundboard
            Text(
                if (sv) "🐾 Mjau-knappar" else "🐾 Meow Soundboard",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            MeowPad.entries.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { pad ->
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                playingSongId = null
                                singing = true
                                beatTick++
                                CatChoirPlayer.playPad(scope, pad) { singing = false }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(if (sv) pad.labelSv else pad.labelEn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SongRow(title: String, playing: Boolean, onClick: () -> Unit) {
    val style = LocalAppThemeStyle.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (playing) Modifier.glow(style.glowPrimary, radius = 14.dp) else Modifier)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (playing) "⏹" else "▶",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 12.dp),
            )
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (playing) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (playing) {
                Text("🎵", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun SingingCatAvatar(
    fur: Color,
    dark: Color,
    eye: Color,
    mouthOpen: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val px = size.minDimension / 12f
            fun p(gx: Int, gy: Int, w: Int = 1, h: Int = 1, c: Color) {
                drawRect(c, Offset(gx * px, gy * px), Size(w * px, h * px))
            }
            // Ears
            p(2, 1, 2, 2, dark); p(8, 1, 2, 2, dark)
            p(3, 2, 1, 1, Color(0xFFFF9EB5)); p(8, 2, 1, 1, Color(0xFFFF9EB5))
            // Face
            p(2, 3, 8, 6, fur)
            // Stripes
            p(5, 3, 2, 1, dark)
            // Eyes
            p(3, 5, 2, 1, eye); p(7, 5, 2, 1, eye)
            // Nose
            p(5, 6, 2, 1, Color(0xFFFF9EB5))
            // Mouth (opens into a cute singing "O" when meowing!)
            if (mouthOpen) {
                p(5, 7, 2, 2, Color(0xFFD81B60))
            } else {
                p(5, 7, 2, 1, dark)
            }
            // Whiskers
            p(0, 6, 2, 1, dark); p(10, 6, 2, 1, dark)
            // Paws
            p(3, 9, 2, 2, dark); p(7, 9, 2, 2, dark)
        }
    }
}
