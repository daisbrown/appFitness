package com.appfitness.android.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

enum class CatVoice(val labelEn: String, val labelSv: String, val octaveShift: Double, val choir: Boolean = false, val cyber: Boolean = false) {
    BANGCHOT("Bangchot", "Bangchot", 1.0),
    KITTEN("Kitten", "Kattunge", 1.5),
    CHONKY("Chonky", "Tjockis", 0.65),
    CYBER("Cyber Cat", "Cyberkatt", 1.0, cyber = true),
    CHOIR("Cat Choir", "Kattkör", 1.0, choir = true),
}

enum class SongGroup { CHRISTMAS, SWEDISH }

/** A note in MIDI semitones (0 = rest) and duration in beats. */
data class CatNote(val midi: Int, val beats: Double)

data class CatSong(
    val id: String,
    val titleEn: String,
    val titleSv: String,
    val group: SongGroup,
    val bpm: Int,
    val notes: List<CatNote>,
)

enum class MeowPad(val labelEn: String, val labelSv: String, val startHz: Double, val peakHz: Double, val endHz: Double, val durSec: Double, val purr: Boolean = false) {
    CLASSIC("Meow", "Mjau", 520.0, 820.0, 440.0, 0.50),
    KITTEN("Squeak", "Pip", 880.0, 1320.0, 960.0, 0.30),
    GRUMPY("Grumpy", "Sur", 290.0, 380.0, 220.0, 0.65),
    TRILL("Trill!", "Prrr-mjau", 460.0, 920.0, 740.0, 0.42),
    PURR("Purr", "Spinn", 110.0, 120.0, 105.0, 0.85, purr = true),
    DRAMA("Drama!", "Drama!", 480.0, 1050.0, 340.0, 0.78),
}

/**
 * Real-time PCM Meow Synthesizer & Song Player using Android AudioTrack.
 * Plays pitched cat meows across 9 traditional Christmas & Swedish melodies + 6 soundboard meows.
 */
object CatChoirPlayer {
    private const val SR = 22050

    // MIDI note helpers: C4=60, D4=62, E4=64, F4=65, G4=67, A4=69, Bb4=70, B4=71, C5=72, D5=74, E5=76, F5=77, G5=79
    private const val R = 0
    private const val G3 = 55; private const val A3 = 57; private const val B3 = 59
    private const val C4 = 60; private const val Cs4 = 61; private const val D4 = 62; private const val Eb4 = 63
    private const val E4 = 64; private const val F4 = 65; private const val Fs4 = 66; private const val G4 = 67
    private const val Gs4 = 68; private const val A4 = 69; private const val Bb4 = 70; private const val B4 = 71
    private const val C5 = 72; private const val D5 = 74; private const val E5 = 76; private const val F5 = 77
    private const val G5 = 79

    val SONGS: List<CatSong> = listOf(
        // --- CHRISTMAS ---
        CatSong(
            id = "jingle-bells",
            titleEn = "Jingle Bells",
            titleSv = "Bjällerklang",
            group = SongGroup.CHRISTMAS,
            bpm = 165,
            notes = listOf(
                CatNote(E4, 1.0), CatNote(E4, 1.0), CatNote(E4, 2.0),
                CatNote(E4, 1.0), CatNote(E4, 1.0), CatNote(E4, 2.0),
                CatNote(E4, 1.0), CatNote(G4, 1.0), CatNote(C4, 1.5), CatNote(D4, 0.5), CatNote(E4, 3.0), CatNote(R, 1.0),
                CatNote(F4, 1.0), CatNote(F4, 1.0), CatNote(F4, 1.5), CatNote(F4, 0.5),
                CatNote(F4, 1.0), CatNote(E4, 1.0), CatNote(E4, 1.0), CatNote(E4, 1.0),
                CatNote(E4, 1.0), CatNote(D4, 1.0), CatNote(D4, 1.0), CatNote(E4, 1.0), CatNote(D4, 2.0), CatNote(G4, 2.0),
                CatNote(E4, 1.0), CatNote(E4, 1.0), CatNote(E4, 2.0),
                CatNote(E4, 1.0), CatNote(E4, 1.0), CatNote(E4, 2.0),
                CatNote(E4, 1.0), CatNote(G4, 1.0), CatNote(C4, 1.5), CatNote(D4, 0.5), CatNote(E4, 3.0), CatNote(R, 1.0),
                CatNote(F4, 1.0), CatNote(F4, 1.0), CatNote(F4, 1.5), CatNote(F4, 0.5),
                CatNote(F4, 1.0), CatNote(E4, 1.0), CatNote(E4, 1.0), CatNote(E4, 1.0),
                CatNote(G4, 1.0), CatNote(G4, 1.0), CatNote(F4, 1.0), CatNote(D4, 1.0), CatNote(C4, 3.5),
            ),
        ),
        CatSong(
            id = "merry-christmas",
            titleEn = "We Wish You a Merry Christmas",
            titleSv = "We Wish You a Merry Christmas",
            group = SongGroup.CHRISTMAS,
            bpm = 150,
            notes = listOf(
                CatNote(G4, 1.0),
                CatNote(C5, 1.0), CatNote(C5, 0.5), CatNote(D5, 0.5), CatNote(C5, 0.5), CatNote(B4, 0.5),
                CatNote(A4, 1.0), CatNote(A4, 1.0), CatNote(A4, 1.0),
                CatNote(D5, 1.0), CatNote(D5, 0.5), CatNote(E5, 0.5), CatNote(D5, 0.5), CatNote(C5, 0.5),
                CatNote(B4, 1.0), CatNote(G4, 1.0), CatNote(G4, 1.0),
                CatNote(E5, 1.0), CatNote(E5, 0.5), CatNote(F5, 0.5), CatNote(E5, 0.5), CatNote(D5, 0.5),
                CatNote(C5, 1.0), CatNote(A4, 1.0), CatNote(G4, 0.5), CatNote(G4, 0.5),
                CatNote(A4, 1.0), CatNote(D5, 1.0), CatNote(B4, 1.0), CatNote(C5, 2.5),
            ),
        ),
        CatSong(
            id = "silent-night",
            titleEn = "Silent Night",
            titleSv = "Stilla Natt",
            group = SongGroup.CHRISTMAS,
            bpm = 105,
            notes = listOf(
                CatNote(G4, 1.5), CatNote(A4, 0.5), CatNote(G4, 1.0), CatNote(E4, 3.0),
                CatNote(G4, 1.5), CatNote(A4, 0.5), CatNote(G4, 1.0), CatNote(E4, 3.0),
                CatNote(D5, 2.0), CatNote(D5, 1.0), CatNote(B4, 3.0),
                CatNote(C5, 2.0), CatNote(C5, 1.0), CatNote(G4, 3.0),
                CatNote(A4, 2.0), CatNote(A4, 1.0), CatNote(C5, 1.5), CatNote(B4, 0.5), CatNote(A4, 1.0),
                CatNote(G4, 1.5), CatNote(A4, 0.5), CatNote(G4, 1.0), CatNote(E4, 3.0),
                CatNote(D5, 2.0), CatNote(D5, 1.0), CatNote(F5, 1.5), CatNote(D5, 0.5), CatNote(B4, 1.0),
                CatNote(C5, 3.0), CatNote(E5, 3.0),
                CatNote(C5, 1.0), CatNote(G4, 1.0), CatNote(E4, 1.0), CatNote(G4, 1.5), CatNote(F4, 0.5), CatNote(D4, 1.0), CatNote(C4, 3.5),
            ),
        ),
        CatSong(
            id = "tusen-juleljus",
            titleEn = "Nu tändas tusen juleljus",
            titleSv = "Nu tändas tusen juleljus",
            group = SongGroup.CHRISTMAS,
            bpm = 115,
            notes = listOf(
                CatNote(C4, 1.0), CatNote(E4, 1.0), CatNote(G4, 1.0), CatNote(G4, 1.5), CatNote(F4, 0.5), CatNote(E4, 1.0), CatNote(D4, 2.0),
                CatNote(D4, 1.0), CatNote(F4, 1.0), CatNote(A4, 1.0), CatNote(A4, 1.5), CatNote(G4, 0.5), CatNote(F4, 1.0), CatNote(E4, 2.0),
                CatNote(G4, 1.0), CatNote(C5, 1.0), CatNote(B4, 1.0), CatNote(A4, 1.0), CatNote(G4, 1.0), CatNote(F4, 1.0), CatNote(E4, 2.0),
                CatNote(D4, 1.0), CatNote(E4, 1.0), CatNote(F4, 1.0), CatNote(E4, 1.0), CatNote(D4, 1.0), CatNote(C4, 3.0),
            ),
        ),
        CatSong(
            id = "hej-tomtegubbar",
            titleEn = "Hej tomtegubbar",
            titleSv = "Hej tomtegubbar",
            group = SongGroup.CHRISTMAS,
            bpm = 148,
            notes = listOf(
                CatNote(G4, 1.0), CatNote(C5, 1.0), CatNote(C5, 1.0), CatNote(C5, 1.0),
                CatNote(E5, 1.0), CatNote(D5, 1.0), CatNote(C5, 1.0), CatNote(B4, 1.0),
                CatNote(A4, 1.0), CatNote(D5, 1.0), CatNote(D5, 1.0), CatNote(D5, 1.0),
                CatNote(F5, 1.0), CatNote(E5, 1.0), CatNote(D5, 1.0), CatNote(C5, 1.0),
                CatNote(B4, 1.0), CatNote(G4, 1.0), CatNote(G4, 1.0), CatNote(A4, 0.5), CatNote(B4, 0.5),
                CatNote(C5, 1.0), CatNote(A4, 1.0), CatNote(G4, 2.0),
                CatNote(E5, 1.0), CatNote(D5, 1.0), CatNote(C5, 1.0), CatNote(B4, 1.0),
                CatNote(C5, 3.0),
            ),
        ),

        // --- POPULAR SWEDISH SONGS ---
        CatSong(
            id = "sma-grodorna",
            titleEn = "Små grodorna (Little Frogs)",
            titleSv = "Små grodorna",
            group = SongGroup.SWEDISH,
            bpm = 152,
            notes = listOf(
                CatNote(C4, 1.0), CatNote(E4, 1.0), CatNote(G4, 1.0), CatNote(G4, 1.0),
                CatNote(G4, 0.5), CatNote(A4, 0.5), CatNote(G4, 0.5), CatNote(F4, 0.5), CatNote(E4, 1.0), CatNote(C4, 1.0),
                CatNote(D4, 1.0), CatNote(F4, 1.0), CatNote(A4, 1.0), CatNote(G4, 1.0),
                CatNote(F4, 1.0), CatNote(D4, 1.0), CatNote(C4, 2.0),
                CatNote(E4, 1.0), CatNote(E4, 1.0), CatNote(G4, 1.0), CatNote(G4, 1.0),
                CatNote(F4, 1.0), CatNote(D4, 1.0), CatNote(C4, 2.0),
                // Ko-ack-ack-ack -> Meow-ack-ack-ack!
                CatNote(G4, 0.5), CatNote(G4, 0.5), CatNote(G4, 0.5), CatNote(G4, 0.5), CatNote(E4, 1.0), CatNote(C4, 1.0),
                CatNote(F4, 0.5), CatNote(F4, 0.5), CatNote(F4, 0.5), CatNote(F4, 0.5), CatNote(D4, 1.0), CatNote(C4, 2.5),
            ),
        ),
        CatSong(
            id = "sankta-lucia",
            titleEn = "Sankta Lucia",
            titleSv = "Sankta Lucia (Natten går tunga fjät)",
            group = SongGroup.SWEDISH,
            bpm = 112,
            notes = listOf(
                CatNote(G4, 1.0), CatNote(G4, 1.5), CatNote(C5, 0.5), CatNote(C5, 1.0), CatNote(B4, 1.0), CatNote(B4, 2.0),
                CatNote(F4, 1.0), CatNote(F4, 1.5), CatNote(A4, 0.5), CatNote(A4, 1.0), CatNote(G4, 1.0), CatNote(G4, 2.0),
                CatNote(E4, 1.0), CatNote(A4, 1.0), CatNote(G4, 1.0), CatNote(F4, 1.5), CatNote(E4, 0.5), CatNote(D4, 2.0),
                CatNote(D4, 1.0), CatNote(G4, 1.0), CatNote(F4, 1.0), CatNote(E4, 1.5), CatNote(D4, 0.5), CatNote(C4, 2.5),
                CatNote(E5, 1.0), CatNote(D5, 1.0), CatNote(C5, 1.0), CatNote(B4, 1.0), CatNote(A4, 2.0),
                CatNote(D5, 1.0), CatNote(C5, 1.0), CatNote(B4, 1.0), CatNote(A4, 1.0), CatNote(G4, 2.0),
                CatNote(E5, 1.0), CatNote(D5, 1.0), CatNote(C5, 1.0), CatNote(G4, 1.5), CatNote(F4, 0.5), CatNote(E4, 1.0), CatNote(D4, 1.0), CatNote(C4, 3.0),
            ),
        ),
        CatSong(
            id = "ja-ma-hon-leva",
            titleEn = "Ja, må hon leva! (Swedish Birthday)",
            titleSv = "Ja, må hon leva!",
            group = SongGroup.SWEDISH,
            bpm = 138,
            notes = listOf(
                CatNote(C4, 1.0), CatNote(E4, 1.0), CatNote(G4, 1.5), CatNote(E4, 0.5), CatNote(C4, 1.0), CatNote(E4, 1.0), CatNote(G4, 2.0),
                CatNote(F4, 1.0), CatNote(A4, 1.0), CatNote(G4, 1.5), CatNote(E4, 0.5), CatNote(D4, 1.0), CatNote(F4, 1.0), CatNote(E4, 2.0),
                CatNote(G4, 1.0), CatNote(C5, 1.0), CatNote(B4, 1.0), CatNote(A4, 1.0), CatNote(G4, 1.0), CatNote(F4, 1.0), CatNote(E4, 2.0),
                CatNote(D4, 1.0), CatNote(E4, 1.0), CatNote(F4, 1.0), CatNote(D4, 1.0), CatNote(C4, 3.0),
            ),
        ),
        CatSong(
            id = "imse-vimse",
            titleEn = "Imse Vimse Spindel",
            titleSv = "Imse Vimse Spindel",
            group = SongGroup.SWEDISH,
            bpm = 135,
            notes = listOf(
                CatNote(G3, 0.5),
                CatNote(C4, 1.0), CatNote(C4, 0.5), CatNote(C4, 1.0), CatNote(D4, 0.5), CatNote(E4, 1.5), CatNote(E4, 1.0),
                CatNote(E4, 0.5), CatNote(D4, 1.0), CatNote(C4, 0.5), CatNote(D4, 1.0), CatNote(E4, 0.5), CatNote(C4, 2.5),
                CatNote(E4, 1.0), CatNote(E4, 0.5), CatNote(F4, 1.0), CatNote(G4, 1.5), CatNote(G4, 1.0),
                CatNote(F4, 0.5), CatNote(E4, 1.0), CatNote(F4, 0.5), CatNote(G4, 1.0), CatNote(E4, 2.5),
                CatNote(C4, 1.0), CatNote(C4, 0.5), CatNote(D4, 1.0), CatNote(E4, 1.5), CatNote(E4, 1.0),
                CatNote(D4, 0.5), CatNote(C4, 1.0), CatNote(D4, 0.5), CatNote(E4, 1.0), CatNote(C4, 2.5),
            ),
        ),
        CatSong(
            id = "blinka-lilla-stjarna",
            titleEn = "Blinka lilla stjärna (Twinkle Twinkle)",
            titleSv = "Blinka lilla stjärna",
            group = SongGroup.SWEDISH,
            bpm = 128,
            notes = listOf(
                CatNote(C4, 1.0), CatNote(C4, 1.0), CatNote(G4, 1.0), CatNote(G4, 1.0),
                CatNote(A4, 1.0), CatNote(A4, 1.0), CatNote(G4, 2.0),
                CatNote(F4, 1.0), CatNote(F4, 1.0), CatNote(E4, 1.0), CatNote(E4, 1.0),
                CatNote(D4, 1.0), CatNote(D4, 1.0), CatNote(C4, 2.0),
                CatNote(G4, 1.0), CatNote(G4, 1.0), CatNote(F4, 1.0), CatNote(F4, 1.0),
                CatNote(E4, 1.0), CatNote(E4, 1.0), CatNote(D4, 2.0),
                CatNote(G4, 1.0), CatNote(G4, 1.0), CatNote(F4, 1.0), CatNote(F4, 1.0),
                CatNote(E4, 1.0), CatNote(E4, 1.0), CatNote(D4, 2.0),
                CatNote(C4, 1.0), CatNote(C4, 1.0), CatNote(G4, 1.0), CatNote(G4, 1.0),
                CatNote(A4, 1.0), CatNote(A4, 1.0), CatNote(G4, 2.0),
                CatNote(F4, 1.0), CatNote(F4, 1.0), CatNote(E4, 1.0), CatNote(E4, 1.0),
                CatNote(D4, 1.0), CatNote(D4, 1.0), CatNote(C4, 2.5),
            ),
        ),
        CatSong(
            id = "ba-ba-vita-lamm",
            titleEn = "Bä, bä, vita lamm",
            titleSv = "Bä, bä, vita lamm",
            group = SongGroup.SWEDISH,
            bpm = 132,
            notes = listOf(
                CatNote(C4, 1.0), CatNote(G4, 1.0), CatNote(G4, 1.0), CatNote(E4, 1.0),
                CatNote(A4, 0.5), CatNote(A4, 0.5), CatNote(A4, 0.5), CatNote(A4, 0.5), CatNote(G4, 2.0),
                CatNote(F4, 1.0), CatNote(F4, 1.0), CatNote(E4, 1.0), CatNote(E4, 1.0),
                CatNote(D4, 1.0), CatNote(D4, 1.0), CatNote(C4, 2.0),
                CatNote(G4, 1.0), CatNote(G4, 0.5), CatNote(G4, 0.5), CatNote(F4, 1.0), CatNote(F4, 1.0),
                CatNote(E4, 1.0), CatNote(E4, 0.5), CatNote(E4, 0.5), CatNote(D4, 2.0),
                CatNote(G4, 1.0), CatNote(G4, 0.5), CatNote(G4, 0.5), CatNote(F4, 0.5), CatNote(F4, 0.5), CatNote(F4, 0.5), CatNote(F4, 0.5),
                CatNote(E4, 1.0), CatNote(E4, 1.0), CatNote(D4, 2.0),
                CatNote(C4, 1.0), CatNote(G4, 1.0), CatNote(G4, 1.0), CatNote(E4, 1.0),
                CatNote(A4, 0.5), CatNote(A4, 0.5), CatNote(A4, 0.5), CatNote(A4, 0.5), CatNote(G4, 2.0),
                CatNote(F4, 1.0), CatNote(F4, 1.0), CatNote(E4, 1.0), CatNote(E4, 1.0),
                CatNote(D4, 1.0), CatNote(D4, 1.0), CatNote(C4, 2.5),
            ),
        ),
    )

    private var playJob: Job? = null
    @Volatile private var activeTrack: AudioTrack? = null

    fun stop() {
        playJob?.cancel()
        playJob = null
        runCatching {
            activeTrack?.pause()
            activeTrack?.flush()
            activeTrack?.stop()
            activeTrack?.release()
        }
        activeTrack = null
    }

    /** Play a single soundboard meow pad immediately. */
    fun playPad(scope: CoroutineScope, pad: MeowPad, onDone: () -> Unit = {}) {
        stop()
        playJob = scope.launch(Dispatchers.Default) {
            try {
                val pcm = synthMeow(
                    startHz = pad.startHz,
                    peakHz = pad.peakHz,
                    endHz = pad.endHz,
                    durSec = pad.durSec,
                    cyber = false,
                    choir = false,
                    purr = pad.purr,
                )
                streamPcm(pcm)
            } catch (_: CancellationException) {
                // normal cancel
            } finally {
                onDone()
            }
        }
    }

    /** Play an entire CatSong note-by-note with live progress, speed multiplier & mouth-open callbacks! */
    fun playSong(
        scope: CoroutineScope,
        song: CatSong,
        voice: CatVoice,
        speed: Double = 1.0,
        onBeat: (noteIndex: Int, totalNotes: Int, singing: Boolean) -> Unit,
        onFinished: () -> Unit,
    ) {
        stop()
        playJob = scope.launch(Dispatchers.Default) {
            val beatSec = 60.0 / (song.bpm * speed.coerceIn(0.5, 2.0))
            val minBuf = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SR)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf * 2, SR))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            activeTrack = track
            try {
                track.play()
                song.notes.forEachIndexed { idx, note ->
                    if (!isActive) return@launch
                    val dur = (note.beats * beatSec).coerceAtLeast(0.08)
                    val isRest = note.midi == 0
                    onBeat(idx, song.notes.size, !isRest)
                    val pcm = if (isRest) {
                        ShortArray((SR * dur).toInt())
                    } else {
                        val hz = midiToHz(note.midi) * voice.octaveShift
                        // Authentic meow contour around the target melody pitch!
                        synthMeow(
                            startHz = hz * 0.86,
                            peakHz = hz * 1.04,
                            endHz = hz * 0.94,
                            durSec = dur * 0.92,
                            cyber = voice.cyber,
                            choir = voice.choir,
                            purr = false,
                        )
                    }
                    track.write(pcm, 0, pcm.size)
                    // Tiny articulation gap between notes
                    if (!isRest) {
                        val gap = ShortArray((SR * (dur * 0.08)).toInt().coerceAtLeast(1))
                        track.write(gap, 0, gap.size)
                    }
                }
            } catch (_: CancellationException) {
                // stopped cleanly
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
                if (activeTrack === track) activeTrack = null
                onFinished()
            }
        }
    }

    private fun streamPcm(pcm: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SR)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, pcm.size * 2))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        activeTrack = track
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val sleepMs = (pcm.size * 1000L / SR) + 40L
            Thread.sleep(sleepMs)
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
            if (activeTrack === track) activeTrack = null
        }
    }

    private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private fun synthMeow(
        startHz: Double,
        peakHz: Double,
        endHz: Double,
        durSec: Double,
        cyber: Boolean,
        choir: Boolean,
        purr: Boolean,
    ): ShortArray {
        val n = (SR * durSec).toInt().coerceAtLeast(1)
        val out = ShortArray(n)
        var phase1 = 0.0
        var phase2 = 0.0
        var phase3 = 0.0
        for (i in 0 until n) {
            val u = i.toDouble() / n
            val t = i.toDouble() / SR
            val f0 = if (u < 0.28) {
                val p = u / 0.28
                startHz + (peakHz - startHz) * sin(p * PI * 0.5)
            } else {
                val p = (u - 0.28) / 0.72
                peakHz + (endHz - peakHz) * p.pow(1.15)
            } * (1.0 + 0.014 * sin(2.0 * PI * 6.0 * t))

            phase1 += 2.0 * PI * f0 / SR
            // Vowel formant shaping ("m-EE-aa-oo-w")
            var sig = if (purr) {
                val r = 0.5 + 0.5 * sin(2.0 * PI * 26.0 * t)
                (0.6 * sin(phase1) + 0.35 * sin(2.0 * phase1)) * (0.45 + 0.55 * r)
            } else if (cyber) {
                // Retro synth square-ish cat meow
                val s = sin(phase1) + 0.45 * sin(3.0 * phase1) + 0.22 * sin(5.0 * phase1)
                s * 0.75
            } else {
                0.55 * sin(phase1) +
                    0.32 * sin(2.0 * phase1) * (0.55 + 0.45 * sin(u * PI)) +
                    0.18 * sin(3.0 * phase1) * (1.0 - 0.45 * u) +
                    0.10 * sin(4.0 * phase1) * sin(u * PI)
            }

            if (choir) {
                // Add a high kitten harmony (major 3rd / octave up) & chonky bass cat!
                phase2 += 2.0 * PI * (f0 * 1.25) / SR
                phase3 += 2.0 * PI * (f0 * 0.5) / SR
                sig = sig * 0.58 + (0.30 * sin(phase2) + 0.14 * sin(2.0 * phase2)) + (0.28 * sin(phase3))
            }

            var env = sin(u * PI).pow(0.55)
            if (u < 0.06) env *= (u / 0.06)
            if (u > 0.92) env *= ((1.0 - u) / 0.08)

            val sample = (sig * env * 0.75).coerceIn(-1.0, 1.0)
            out[i] = (sample * 32767).toInt().toShort()
        }
        return out
    }
}
