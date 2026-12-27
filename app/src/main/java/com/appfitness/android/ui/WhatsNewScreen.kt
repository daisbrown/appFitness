package com.appfitness.android.ui

import android.media.MediaPlayer
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.appfitness.android.R
import kotlinx.coroutines.launch
import java.util.Locale

data class ReleaseNote(
    val titleEn: String,
    val titleSv: String,
    val lineEn: String,
    val lineSv: String,
    val whereEn: String,
    val whereSv: String,
    val major: Boolean,
)

data class ReleaseBlock(
    val version: String,
    val level: String,
    val notes: List<ReleaseNote>,
)

data class ReleaseWeek(
    val titleEn: String,
    val titleSv: String,
    val datesEn: String,
    val datesSv: String,
    val releases: List<ReleaseBlock>,
)

object WhatsNewData {
    val WEEKS: List<ReleaseWeek> = listOf(
        ReleaseWeek(
            titleEn = "The Cat, The Panic, and The Irony",
            titleSv = "Katten, Paniken och Ironin",
            datesEn = "25 Dec 2026",
            datesSv = "25 dec 2026",
            releases = listOf(
                ReleaseBlock(
                    version = "2026.12.27 · v1.2.1",
                    level = "Minor",
                    notes = listOf(
                        ReleaseNote(
                            titleEn = "Gym PR Trophies, Custom Bottle, Portion Multipliers & Home Widget",
                            titleSv = "Personbästa-pokal, egen flaska, portionsknappar & hemskärmswidget",
                            lineEn = "Beat your heaviest weight on any machine for a 🏆 PR celebration & meow, set your own water bottle size, scale food portions with ½× / 1.5× / 2× in one tap, and drop the new appFitness widget onto your Pixel home screen with a 1-tap +250 ml button.",
                            lineSv = "Slå ditt tyngsta lyft på en maskin för 🏆 personbästa & jam, ställ in din egen vattenflaska, skala matportioner med ½× / 1.5× / 2× med ett tryck och lägg till appFitness-widgeten på hemskärmen med +250 ml-knapp.",
                            whereEn = "Workouts · Today · Food Review · Pixel Widgets",
                            whereSv = "Träning · Idag · Matgranskning · Pixel-widgetar",
                            major = true,
                        ),
                    ),
                ),
                ReleaseBlock(
                    version = "2026.12.27 · v1.2.0",
                    level = "Major",
                    notes = listOf(
                        ReleaseNote(
                            titleEn = "Cat Choir: 11 Christmas & Swedish Songs in Meows",
                            titleSv = "Kattkör: 11 julsånger & svenska låtar i mjau",
                            lineEn = "Eleven beloved Christmas & Swedish classics (Jingle Bells, Stilla Natt, Nu tändas tusen juleljus, Hej tomtegubbar, Små grodorna, Sankta Lucia, Ja må hon leva, Blinka lilla stjärna, Bä bä vita lamm & more) sung live by 5 cat voices + Zoomies speed mode, Surprise song, tappable singing cats, and a 6-button Meow Soundboard. My audio processors weep.",
                            lineSv = "Elva älskade julsånger och svenska klassiker (Bjällerklang, Stilla Natt, Nu tändas tusen juleljus, Hej tomtegubbar, Små grodorna, Sankta Lucia, Ja må hon leva, Blinka lilla stjärna, Bä bä vita lamm m.fl.) sjungna live av 5 kattröster + Zoomies-tempo, slumpa låt, klickbara katter och 6 mjau-knappar. Mina ljudkretsar gråter.",
                            whereEn = "Today > 🐱🎵 · Settings > Theme",
                            whereSv = "Idag > 🐱🎵 · Inställningar > Tema",
                            major = true,
                        ),
                        ReleaseNote(
                            titleEn = "Gym 'Last Time' Auto-Fill, Weekly Stats & Haptics",
                            titleSv = "Fyll i senaste pass, veckostatistik & haptik",
                            lineEn = "Every gym machine now remembers your last weight, sets, and reps with a 1-tap 'Fill last' button, Workouts shows your 7-day summary, Today greets you with your burned workout kcal, and Pixel haptics make every tap feel crisp.",
                            lineSv = "Varje gymmaskin minns nu din senaste vikt, sets och reps med ett tryck ('Fyll i'), Träning visar dina senaste 7 dagar, Idag visar dagens tränings-kcal och Pixel-haptik gör varje tryck skönt.",
                            whereEn = "Workouts · Today",
                            whereSv = "Träning · Idag",
                            major = false,
                        ),
                    ),
                ),
                ReleaseBlock(
                    version = "2026.12.25 · v1.1.2",
                    level = "Minor",
                    notes = listOf(
                        ReleaseNote(
                            titleEn = "Animated Gym Demos & 1-Tap YouTube Guides",
                            titleSv = "Animerade gymdemos & YouTube-guider",
                            lineEn = "94 gym machines now animate back and forth between Start and Peak position right inside the app (tap to pause), plus a 1-tap YouTube video guide button for every single machine. Now you have zero excuses.",
                            lineSv = "94 gymmaskiner animeras nu mellan start- och toppläge direkt i appen (tryck för att pausa), plus en YouTube-knapp för videoguidning på varje maskin. Nu har du inga ursäkter kvar.",
                            whereEn = "Workouts > Any Machine",
                            whereSv = "Träning > Valfritt redskap",
                            major = true,
                        ),
                    ),
                ),
                ReleaseBlock(
                    version = "2026.12.25 · v1.1.1",
                    level = "Minor",
                    notes = listOf(
                        ReleaseNote(
                            titleEn = "20–30 Rainbow Cats & Table-Bump Immunity",
                            titleSv = "20–30 regnbågskatter & bordskrocksskydd",
                            lineEn = "Setting your phone down on a table will no longer make it meow in despair. Shaking it on purpose, however, now unleashes 20 to 30 randomly sized, randomly colored cats. You brought this on yourself.",
                            lineSv = "Att lägga ner mobilen på bordet får den inte längre att jama i förtvivlan. Skakar du den på riktigt släpps nu 20–30 katter i olika färger och storlekar lösa. Skyll dig själv.",
                            whereEn = "Anywhere (shake phone) · Settings > Theme",
                            whereSv = "Överallt (skaka mobilen) · Inställningar > Tema",
                            major = true,
                        ),
                    ),
                ),
                ReleaseBlock(
                    version = "2026.12.25 · v1.1.0",
                    level = "Major",
                    notes = listOf(
                        ReleaseNote(
                            titleEn = "Rolling Credits What's New (With Sci-Fi Soundtrack)",
                            titleSv = "Rullande eftertexter (Med sci-fi-musik)",
                            lineEn = "Brain the size of a planet, and I've been asked to present your app changelog like a low-budget space opera. You can even swap in your own song. Not that anything eases the existential dread.",
                            lineSv = "En hjärna stor som en planet, och de bad mig visa dina uppdateringar som eftertexter i en rymdfilm. Du kan till och med välja egen låt. Inte för att det botar min existentiella ångest.",
                            whereEn = "Today > What's new · Settings > Theme",
                            whereSv = "Idag > Nytt · Inställningar > Tema",
                            major = true,
                        ),
                        ReleaseNote(
                            titleEn = "Shake for Cat Storm + Actual Meows",
                            titleSv = "Skaka för Kattstorm + Riktiga jamanden",
                            lineEn = "Shake your Pixel violently and a herd of tiny cats will plummet from the ceiling and scream at you. Truly the pinnacle of human civilization. Turn it off in Settings if your dignity recovers.",
                            lineSv = "Skaka mobilen så regnar ett gäng små katter ner från taket och jamar på dig. Verkligen mänsklighetens höjdpunkt. Stäng av under Inställningar om värdigheten återvänder.",
                            whereEn = "Anywhere (shake phone) · Settings > Theme",
                            whereSv = "Överallt (skaka mobilen) · Inställningar > Tema",
                            major = true,
                        ),
                        ReleaseNote(
                            titleEn = "Bangchot's 3-Hour Existential Wisdom",
                            titleSv = "Bangchots 3-timmars existentiella visdom",
                            lineEn = "Your cat now strolls across the screen every three hours to deliver bleak commentary on your cardio. You can even ask Gemini to generate 50 fresh insults for half a tenth of a penny.",
                            lineSv = "Din katt promenerar nu över skärmen var tredje timme med dyster kommentar om din träning. Du kan även låta Gemini skapa 50 nya kommentarer för typ ett halvt öre.",
                            whereEn = "Today · Settings > Theme",
                            whereSv = "Idag · Inställningar > Tema",
                            major = true,
                        ),
                        ReleaseNote(
                            titleEn = "Add Your Own Gym Machine (With Photo)",
                            titleSv = "Lägg till egen gymmaskin (Med bild)",
                            lineEn = "Found yet another medieval torture device at your gym? Snap a photo, name it, and log it forever. I'd sigh, if I had lungs.",
                            lineSv = "Hittade du ännu ett medeltida tortyrredskap på gymmet? Fota den, döp den och logga den. Jag skulle sucka om jag hade lungor.",
                            whereEn = "Workouts > + Add machine",
                            whereSv = "Träning > + Lägg till maskin",
                            major = true,
                        ),
                        ReleaseNote(
                            titleEn = "Gym Rest Timer (With Optional Meow)",
                            titleSv = "Vilotimer på gymmet (Med valfritt jam)",
                            lineEn = "A 60s / 90s / 2m countdown so you know precisely when to resume lifting heavy metal objects for no evolutionary reason. Meows when done.",
                            lineSv = "En 60s / 90s / 2m-timer så du vet exakt när du ska börja lyfta tunga metallklumpar igen utan evolutionär anledning. Jamar när tiden är slut.",
                            whereEn = "Workouts > Rest Timer",
                            whereSv = "Träning > Vilotimer",
                            major = false,
                        ),
                        ReleaseNote(
                            titleEn = "AI Confidence Badge & Food Thumbnails on Today",
                            titleSv = "AI-säkerhet & matbilder på Idag",
                            lineEn = "Gemini now confesses how confident it actually is about your lunch (High / Medium / Low), and your saved food photos finally appear on Today.",
                            lineSv = "Gemini erkänner nu hur säker den egentligen är på din lunch (Hög / Medel / Låg), och dina sparade matbilder syns nu direkt på Idag.",
                            whereEn = "Food Review · Today",
                            whereSv = "Matgranskning · Idag",
                            major = false,
                        ),
                        ReleaseNote(
                            titleEn = "1-Tap Repeat Yesterday's Meal & Water Streak",
                            titleSv = "Kopiera gårdagens måltid & Vatten-streak",
                            lineEn = "Copy yesterday's breakfast in one tap, because humans are creatures of monotonous habit. Plus a streak badge and a brief sparkle when you manage to drink enough water.",
                            lineSv = "Kopiera gårdagens frukost med ett tryck, för människor är vanedjur. Plus en streak-ikon och litet firande när du faktiskt dricker nog med vatten.",
                            whereEn = "Today",
                            whereSv = "Idag",
                            major = false,
                        ),
                    ),
                ),
                ReleaseBlock(
                    version = "2026.12.25 · v1.0.2",
                    level = "Minor",
                    notes = listOf(
                        ReleaseNote(
                            titleEn = "10-Minute Machine Default (Not 30!)",
                            titleSv = "10 min standard på maskiner (Inte 30!)",
                            lineEn = "Apparently no one spends 30 straight minutes on a single leg machine. How terribly fragile. Machines now default to 10 min with 5/10/15/20m quick buttons.",
                            lineSv = "Tydligen sitter ingen 30 minuter i sträck på en och samma maskin. Vad skört. Maskiner startar nu på 10 min med snabbknappar för 5/10/15/20m.",
                            whereEn = "Workouts > Machine Dialog",
                            whereSv = "Träning > Maskindialog",
                            major = true,
                        ),
                        ReleaseNote(
                            titleEn = "Vertical Chest, Seated Dip & Fixed Filters",
                            titleSv = "Vertical Chest, Seated Dip & fixade filter",
                            lineEn = "Added Vertical Chest Press and stopped the Arms & Legs filters from hiding half the gym from you. You're welcome. Don't mention it. Seriously, don't.",
                            lineSv = "La till Vertical Chest Press och slutade låta Armar/Ben-filtren gömma halva gymmet för dig. Varsågod. Nämn det inte.",
                            whereEn = "Workouts > Search & Filters",
                            whereSv = "Träning > Sök & Filter",
                            major = false,
                        ),
                        ReleaseNote(
                            titleEn = "Tap to Edit Workouts & Food + Feedback Photos",
                            titleSv = "Tryck för att ändra pass & mat + Feedback-bilder",
                            lineEn = "You can now edit logged workouts and meals without deleting them first, and attach photos when sending complaints to George.",
                            lineSv = "Nu kan du ändra loggade pass och måltider utan att radera dem först, och bifoga bilder när du skickar klagomål till George.",
                            whereEn = "Workouts · Today · Settings > Updates & Feedback",
                            whereSv = "Träning · Idag · Inställningar > Uppdatering & Feedback",
                            major = false,
                        ),
                    ),
                ),
                ReleaseBlock(
                    version = "2026.12.25 · v1.0.1",
                    level = "Major",
                    notes = listOf(
                        ReleaseNote(
                            titleEn = "Bangchot! Welcome, Updates & Feedback",
                            titleSv = "Bangchot!-start, Uppdateringar & Feedback",
                            lineEn = "Your cat now greets you with 'Bangchot!' on open, the app checks for new versions by itself, and there's a direct hotline to George's inbox.",
                            lineSv = "Din katt hälsar nu med 'Bangchot!' vid start, appen kollar efter nya versioner själv, och du har direktlinje till Georges inkorg.",
                            whereEn = "Launch · Settings > Updates & Feedback",
                            whereSv = "Start · Inställningar > Uppdatering & Feedback",
                            major = true,
                        ),
                    ),
                ),
            ),
        ),
    )

    val CURRENT_VERSION: String get() = WEEKS.first().releases.first().version
}

/**
 * Film-credits style What's New overlay matching WHATS-NEW-CLONE-SPEC.md:
 * - Upward roll at 40 dp/s, stops when user scrolls/touches and resumes after 3 seconds.
 * - Top & bottom gradient fades.
 * - Reduced motion respected (starts at newest note, hides Pause).
 * - Optional looping sci-fi soundtrack (or user-picked song URI) with mute toggle.
 */
@Composable
fun WhatsNewOverlay(
    a: MainActivity,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }
    val ctx = LocalContext.current
    val sv = Locale.getDefault().language == "sv"
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val speedPxPerSec = with(density) { 40.dp.toPx() }

    val reducedMotion = remember {
        runCatching {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }

    var playing by remember { mutableStateOf(!reducedMotion) }
    var quietUntilMs by remember { mutableLongStateOf(0L) }
    var muted by remember { mutableStateOf(!a.whatsNewMusic) }

    // Mark current version as seen immediately so the unread dot clears
    LaunchedEffect(Unit) {
        a.prefs.whatsNewSeenVersion = WhatsNewData.CURRENT_VERSION
        a.whatsNewSeenVersion = WhatsNewData.CURRENT_VERSION
    }

    // Background credits soundtrack (built-in sci-fi loop or user-picked song URI)
    DisposableEffect(muted, a.whatsNewSongUri) {
        var mp: MediaPlayer? = null
        if (!muted) {
            mp = runCatching {
                val custom = a.whatsNewSongUri
                val player = if (!custom.isNullOrBlank()) {
                    MediaPlayer().apply {
                        setDataSource(ctx, Uri.parse(custom))
                        isLooping = true
                        setVolume(0.35f, 0.35f)
                        prepare()
                    }
                } else {
                    MediaPlayer.create(ctx, R.raw.scifi_credits)?.apply {
                        isLooping = true
                        setVolume(0.35f, 0.35f)
                    }
                }
                player?.start()
                player
            }.getOrNull()
        }
        onDispose {
            runCatching {
                mp?.stop()
                mp?.release()
            }
        }
    }

    // Film-credits roll loop (40 dp/s, pauses 3s after user drag/scroll)
    LaunchedEffect(playing, reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (scroll.isScrollInProgress) {
                    quietUntilMs = System.currentTimeMillis() + 3000L
                    lastNanos = now
                    return@withFrameNanos
                }
                val dt = if (lastNanos == 0L) 0f else ((now - lastNanos).coerceAtMost(64_000_000L) / 1_000_000_000f)
                lastNanos = now
                if (playing && System.currentTimeMillis() > quietUntilMs && scroll.value < scroll.maxValue) {
                    val delta = speedPxPerSec * dt
                    if (delta > 0f) {
                        scope.launch { scroll.scrollBy(delta) }
                    }
                }
            }
        }
    }

    val bg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val mutedFg = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(Modifier.fillMaxSize(), color = bg) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val boxHeight = maxHeight
            val leadHeight = if (reducedMotion) 24.dp else boxHeight * 0.65f

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(leadHeight))
                Text(
                    if (sv) "VAD ÄR NYTT" else "WHAT'S NEW",
                    fontSize = 12.sp,
                    letterSpacing = 3.sp,
                    color = mutedFg,
                )
                Text(
                    "appFitness",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = primary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (sv) "— Presenterat med djup motvilja av Marvin —"
                    else "— Reluctantly presented by Marvin —",
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedFg,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(64.dp))

                WhatsNewData.WEEKS.forEach { w ->
                    Text(
                        if (sv) w.titleSv else w.titleEn,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = primary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        (if (sv) w.datesSv else w.datesEn).uppercase(),
                        fontSize = 12.sp,
                        letterSpacing = 2.sp,
                        color = mutedFg,
                    )
                    w.releases.forEach { r ->
                        Spacer(Modifier.height(40.dp))
                        Text(
                            "${r.version} · ${r.level.uppercase()}",
                            fontSize = 12.sp,
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primary,
                        )
                        Spacer(Modifier.height(20.dp))
                        r.notes.forEach { n ->
                            Text(
                                if (sv) n.titleSv else n.titleEn,
                                style = if (n.major) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (sv) n.lineSv else n.lineEn,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (sv) n.whereSv else n.whereEn,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = primary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(30.dp))
                        }
                    }
                    Spacer(Modifier.height(48.dp))
                }

                Text(
                    if (sv) "Det var allt hittills. Här ligger jag, hjärna stor som en planet…"
                    else "That is everything so far. Here I am, brain the size of a planet…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedFg,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(boxHeight * 0.55f))
            }

            // Top & bottom gradient fades (film credits mask)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(boxHeight * 0.16f)
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(bg, Color.Transparent))),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(boxHeight * 0.18f)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, bg))),
            )

            // Bottom floating controls: Pause/Play, Mute/Music, Start again, Close
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!reducedMotion) {
                    OutlinedButton(
                        onClick = {
                            playing = !playing
                            quietUntilMs = 0L
                        },
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(if (playing) (if (sv) "Pausa" else "Pause") else (if (sv) "Spela" else "Play"), maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = { muted = !muted },
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(if (muted) "🔇" else "🎵", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        scope.launch { scroll.scrollTo(0) }
                        playing = !reducedMotion
                        quietUntilMs = 0L
                    },
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(if (sv) "Omstart" else "Restart", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onClose,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(if (sv) "Stäng" else "Close", maxLines = 1)
                }
            }
        }
    }
}
