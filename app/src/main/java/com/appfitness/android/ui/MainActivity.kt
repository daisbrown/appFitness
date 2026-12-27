package com.appfitness.android.ui

import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.remember
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.appfitness.android.R
import com.appfitness.android.ai.AiException
import com.appfitness.android.ai.AiFailure
import com.appfitness.android.ai.AiQueue
import com.appfitness.android.ai.AiRunner
import com.appfitness.android.ai.AiRequest
import com.appfitness.android.ai.Photo
import com.appfitness.android.data.AiKeys
import com.appfitness.android.data.AppUpdater
import com.appfitness.android.data.DishExtra
import com.appfitness.android.data.UpdateInfo
import com.appfitness.android.data.Entry
import com.appfitness.android.data.WeightMark
import com.appfitness.android.data.DayTarget
import com.appfitness.android.data.FoodDb
import com.appfitness.android.data.MarvinCatQuotes
import com.appfitness.android.data.Meal
import com.appfitness.android.data.OffApi
import com.appfitness.android.data.Pending
import com.appfitness.android.data.ActivityData
import com.appfitness.android.data.HcData
import com.appfitness.android.data.HcStatus
import com.appfitness.android.data.HealthConnectSource
import com.appfitness.android.data.HealthConnectExport
import com.appfitness.android.data.HcExportStatus
import com.appfitness.android.logic.ActivityMerge
import com.appfitness.android.logic.ActivitySource
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import com.appfitness.android.logic.Burn
import com.appfitness.android.logic.CookKind
import com.appfitness.android.logic.CookedGuess
import com.appfitness.android.logic.CookedValue
import com.appfitness.android.logic.Calibration
import com.appfitness.android.data.Prefs
import com.appfitness.android.data.Source
import com.appfitness.android.logic.AiParser
import com.appfitness.android.logic.Body
import com.appfitness.android.logic.Keys
import com.appfitness.android.logic.Fallback
import com.appfitness.android.logic.Recognizer
import com.appfitness.android.logic.Confidence
import com.appfitness.android.logic.FoodDraft
import com.appfitness.android.logic.Cooking
import com.appfitness.android.logic.Nutrients
import com.appfitness.android.logic.Expenditure
import com.appfitness.android.logic.Goals
import com.appfitness.android.logic.TrendStatus
import com.appfitness.android.logic.Target
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalTime
import java.util.Locale

private const val STATE_DAY = "day"
private const val STATE_SETTINGS_PAGE = "settings_page"
/** Background time after which the diary returns to today. */
private const val RETURN_TO_TODAY_MS = 10 * 60_000L
/** Health Connect has read quotas; a resume within this reuses the last read. */
private const val HC_READ_MS = 5 * 60_000L
/** Edits come in bursts (a meal of several items, an import): one pass after them. */
private const val HC_EXPORT_DELAY_MS = 2_000L

/**
 * Draft row on the review screen; confidence is set only for AI results. raw - weighed
 * after cooking: the values as sold, which draft.per100 is recomputed from by the cooked weight
 * (null while it is not typed, then the draft keeps raw and cannot be saved).
 */
/** cookKind - from the Open Food Facts category, for guessing the weight after cooking. */
data class ReviewItem(
    val draft: FoodDraft, val confidence: Confidence? = null, val raw: Nutrients? = null, val cooked: Double? = null,
    val cookKind: CookKind? = null,
) {
    val ready: Boolean get() = raw == null || cooked != null

    fun afterCooking(on: Boolean): ReviewItem = when {
        on -> copy(raw = raw ?: draft.per100)
        raw == null -> this
        else -> copy(draft = draft.copy(per100 = raw), raw = null, cooked = null)
    }

    fun withCooked(c: Double?): ReviewItem {
        val r = raw ?: return this
        val ok = c?.takeIf { Cooking.valid(it) }
        return copy(draft = draft.copy(per100 = if (ok != null) Cooking.per100(r, ok) else r), cooked = ok)
    }
}

/** Screen on top of the tabs: adding food step by step. */
sealed interface Overlay {
    data object AddMenu : Overlay
    data class TextInput(val text: String = "") : Overlay
    data class Manual(val name: String = "") : Overlay
    class PhotoHint(val jpeg: ByteArray, val hint: String = "") : Overlay
    /** back - where Cancel leads: the input screen with what was typed, not an empty menu. */
    data class Busy(val text: Int, val back: Overlay? = null, val arg: String? = null) : Overlay
    class Review(
        val items: List<ReviewItem>,
        val source: Source,
        val note: String? = null,
        val jpeg: ByteArray? = null,
        /** Editing an existing entry: save over it instead of adding. */
        val editing: Entry? = null,
        /** The answer came from the cache; askAgain - ask AI again, bypassing the cache. */
        val fromCache: Boolean = false,
        val askAgain: (() -> Unit)? = null,
        /** Answer from the retry queue: its row goes away once saved; day and meal are the request's. */
        val pendingId: Long? = null,
        val day: Long? = null,
        val meal: Meal? = null,
        /** Scanned barcode of this product: saved with the dish, the next scan finds it in the library. */
        val barcode: String? = null,
        /** Answered by a fallback recognizer: which one and why, in words. */
        val fallbackNote: String? = null,
    ) : Overlay
    data class NotFound(val barcode: String) : Overlay
    /** back - the input screen to return to; retry - send the same request again; by - who failed. */
    class Failed(
        val failure: AiFailure?, val detail: String?, val back: Overlay? = null, val retry: (() -> Unit)? = null, val by: Recognizer? = null,
    ) : Overlay
    /** A request in the retry queue: waiting for AI or failed for good. */
    data class Queued(val id: Long) : Overlay
    /** "My dishes": the whole library, prepared and eaten. */
    data object Library : Overlay
    /** Editing a library dish; form - what was typed before leaving for a photo. */
    data class DishEdit(val id: String, val form: DishForm? = null) : Overlay
}

enum class MainTab { TODAY, FOOD, WORKOUTS, PROGRESS, SETTINGS }

/** Google AI Studio pages, opened in an in-app browser tab. */
object Console {
    const val KEYS = "https://aistudio.google.com/apikey"
}

class MainActivity : ComponentActivity() {
    lateinit var prefs: Prefs
        private set

    /** Selected diary day (LocalDate.toEpochDay). */
    var day by mutableLongStateOf(LocalDate.now().toEpochDay())
    private var shownOverlay by mutableStateOf<Overlay?>(null)
    /** Leaving the add screens by any path also leaves "My dishes": the next add is for the diary. */
    var overlay: Overlay?
        get() = shownOverlay
        set(v) {
            if (v == null) libraryMode = false
            shownOverlay = v
        }
    var settingsPage by mutableStateOf<SettingsPage?>(null)
    var themeMode by mutableStateOf(Prefs.THEME_DARK)
    var themeStyle by mutableStateOf(AppThemeStyle.PASTEL_GLOW)
    var catEasterEgg by mutableStateOf(true)
    var bangchotSplash by mutableStateOf(true)
    var shakeCats by mutableStateOf(true)
    var whatsNewMusic by mutableStateOf(true)
    var whatsNewSongUri by mutableStateOf<String?>(null)
    var whatsNewSeenVersion by mutableStateOf("")
    var marvinCatQuotes by mutableStateOf(true)
    var marvinQuotesVersion by mutableIntStateOf(0)
    var restTimerMeow by mutableStateOf(true)
    var catSoundsButton by mutableStateOf(true)
    var showWhatsNew by mutableStateOf(false)
    var showCatChoir by mutableStateOf(false)
    var catStormBurst by mutableIntStateOf(0)
    var languageChosen by mutableStateOf(false)
    var showSplash by mutableStateOf(true)
    var updateInfo by mutableStateOf<UpdateInfo?>(null)
    private var meowPlayer: MeowPlayer? = null

    fun playMeow() {
        runCatching { meowPlayer?.play() }
    }
    /** Some recognizer has an API key: photo and text recognition can be offered. */
    var hasKey by mutableStateOf(false)
    /** Bumped on any profile or goal change so screens recalculate the target. */
    var profileVersion by mutableIntStateOf(0)
    /** Walks and workouts from Health Connect (HISTORY_DAYS); refreshed on resume. */
    var activityData by mutableStateOf(ActivityData.NONE)
    /** Last full Health Connect read: it costs a read per workout, so not on every resume. */
    private var hcReadAt = 0L
    private var activityJob: Job? = null
    /**
     * A full Health Connect read is owed (source switched, access granted). Kept until a read
     * succeeds: the access dialog returns right before onResume, whose reload cancels the forced
     * one, and a plain force flag would die with it.
     */
    private var hcStale = false

    /** Diary and weight log mirrored to Health Connect (Prefs.hcExport) and how the last pass went. */
    var hcExportOn by mutableStateOf(false)
    var hcExportStatus by mutableStateOf(HcExportStatus())

    /** Diary and weight log for the weight trend; refreshed when the day changes. */
    var trendData by mutableStateOf(TrendData(LocalDate.now().toEpochDay(), emptyMap(), emptyList()))
    private var trendDay by mutableLongStateOf(LocalDate.now().toEpochDay())

    /** Requested tab (from the diary - "go to day"); -1 - no request. */
    var tabRequest by mutableIntStateOf(-1)

    /** Which day was today when last shown: if it was being viewed, move to the new today. */
    private var shownToday = LocalDate.now().toEpochDay()
    /** When the app went to the background; 0 - it is in the foreground. */
    private var stoppedAt = 0L
    private var work: Job? = null
    private var shotUri: Uri? = null
    /** Hint for the next photo (prefilled for a nutrition label). */
    private var pendingHint = ""
    /**
     * Adding to "My dishes" rather than to the diary: the add screens lead back to the library
     * and the review saves there.
     */
    var libraryMode by mutableStateOf(false)
    /** Barcode that was scanned and not found: a label photo or manual entry then gets it. */
    var scanCode: String? = null
    /** Day the "no weigh-in yet" reminder was shown: once is enough, even if dismissed. */
    var weightAskedDay = -1L
    /** The next photo is the thumbnail of this library dish, not food to recognize. */
    private var photoFor: Overlay.DishEdit? = null

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = shotUri
        if (ok && uri != null) loadPhoto(uri) else photoCancelled()
    }

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) loadPhoto(uri) else photoCancelled()
    }

    private val hcPermission = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        reloadActivity(force = true)
    }

    /** Health Connect access is missing or incomplete while enabled. */
    val activityNeedsAccess: Boolean
        get() {
            val d = activityData
            if (!prefs.useHealthConnect) return false
            return when (d.hc.status) {
                HcStatus.NO_ACCESS, HcStatus.NEEDS_INSTALL -> true
                HcStatus.OK -> !d.hc.calories
                HcStatus.UNAVAILABLE -> false
            }
        }

    private val hcExportPermission = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        // Owed in the file, not in a flag here: the pass is not tied to this activity.
        HealthConnectExport.owe(this)
        HealthConnectExport.request(this)
    }

    /** Export needs a tap: it is on, but write access is missing. */
    val exportNeedsAccess: Boolean
        get() = hcExportOn && hcExportStatus.access == false

    /** Switching on asks for write access; what is already in Health Connect stays when switched off. */
    fun setHcExport(on: Boolean) {
        prefs.hcExport = on
        hcExportOn = on
        if (on) {
            HealthConnectExport.owe(this)
            // The answer (also an immediate one, when access is already there) starts the pass.
            requestHcExport()
        } else {
            HealthConnectExport.forget(this)
        }
    }

    fun requestHcExport() {
        runCatching { hcExportPermission.launch(HealthConnectExport.PERMISSIONS) }
            .onFailure { Toast.makeText(this, R.string.hc_open_failed, Toast.LENGTH_SHORT).show() }
    }

    fun requestHealthConnect() {
        runCatching { hcPermission.launch(HealthConnectSource.permissions(this)) }
            .onFailure { Toast.makeText(this, R.string.hc_open_failed, Toast.LENGTH_SHORT).show() }
    }

    /** Health Connect's page for this app: there access is given again after the dialog was refused twice. */
    fun openHealthConnect() {
        runCatching { startActivity(HealthConnectClient.getHealthConnectManageDataIntent(this)) }
            .onFailure { Toast.makeText(this, R.string.hc_open_failed, Toast.LENGTH_SHORT).show() }
    }

    /** Android 12-13: Health Connect is an app from Google Play. */
    fun installHealthConnect() {
        val uri = Uri.parse("market://details?id=${HealthConnectSource.PROVIDER}&url=healthconnect%3A%2F%2Fonboarding")
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.android.vending")) }
            .recoverCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            .onFailure { Toast.makeText(this, R.string.hc_open_failed, Toast.LENGTH_SHORT).show() }
    }

    /**
     * Reads Health Connect at most every HC_READ_MS unless forced (switch toggled, access granted).
     */
    fun reloadActivity(force: Boolean = false) {
        if (force) hcStale = true
        activityJob?.cancel()
        activityJob = lifecycleScope.launch {
            val source = ActivitySource.HEALTH_CONNECT
            val old = activityData
            val now = System.currentTimeMillis()
            val fresh = !hcStale && old.hc.status == HcStatus.OK && now - hcReadAt < HC_READ_MS
            val hc = when {
                !prefs.useHealthConnect -> HcData(HcStatus.UNAVAILABLE)
                fresh -> old.hc
                else -> withContext(Dispatchers.IO) { HealthConnectSource.load(this@MainActivity) }
                    ?.also {
                        if (it.status == HcStatus.OK) hcReadAt = now
                        hcStale = false
                    } ?: old.hc
            }
            val minutes = ActivityMerge.merge(
                source,
                if (hc.status == HcStatus.OK) hc.minutes else emptyList(),
            )
            activityData = ActivityData(source, hc, minutes)
        }
    }

    /** Overlay to restore if the camera/gallery is cancelled. */
    private var photoReturnOverlay: Overlay? = null

    private fun photoCancelled() {
        overlay = photoFor ?: photoReturnOverlay
        photoFor = null
        photoReturnOverlay = null
    }

    /** Jump straight to Today from anywhere in the app. */
    fun goHome() {
        work?.cancel()
        overlay = null
        settingsPage = null
        tabRequest = MainTab.TODAY.ordinal
    }

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        themeMode = prefs.theme
        themeStyle = AppThemeStyle.byKey(prefs.themeStyle)
        catEasterEgg = prefs.catEasterEgg
        bangchotSplash = prefs.bangchotSplash
        shakeCats = prefs.shakeCats
        whatsNewMusic = prefs.whatsNewMusic
        whatsNewSongUri = prefs.whatsNewSongUri
        whatsNewSeenVersion = prefs.whatsNewSeenVersion
        marvinCatQuotes = prefs.marvinCatQuotes
        restTimerMeow = prefs.restTimerMeow
        catSoundsButton = prefs.catSoundsButton
        meowPlayer = MeowPlayer(this)
        languageChosen = prefs.languageChosen
        showSplash = bangchotSplash && savedInstanceState == null
        // A language change recreates the activity: keep the same day and settings page.
        if (savedInstanceState != null) {
            day = savedInstanceState.getLong(STATE_DAY, day)
            settingsPage = savedInstanceState.getString(STATE_SETTINGS_PAGE)?.let { n -> SettingsPage.entries.firstOrNull { it.name == n } }
        }
        // Silently check for app updates at most once every 12 hours & refresh weekly Marvin cat quotes if key exists.
        lifecycleScope.launch {
            AppUpdater.checkIfDue(prefs)?.takeIf { it.isNewer }?.let { updateInfo = it }
            if (prefs.marvinCatQuotes) {
                MarvinCatQuotes.refreshWeeklyIfDue(this@MainActivity, Locale.getDefault().language == "sv")
                marvinQuotesVersion++
            }
        }
        // Proactively ask Google Play Services to download the Barcode UI module on sideloaded APKs.
        runCatching {
            val req = ModuleInstallRequest.newBuilder().addApi(scanner()).build()
            ModuleInstall.getClient(this).installModules(req)
        }
        hasKey = AiKeys.load(this).any
        hcExportOn = prefs.hcExport
        val dao = FoodDb.get(this).dao()
        lifecycleScope.launch {
            snapshotFlow { trendDay }.flatMapLatest { today ->
                combine(dao.totals(today - Expenditure.WINDOW_DAYS, today - 1), dao.weights()) { totals, weights ->
                    TrendData(today, totals.associate { it.day to it.kcal }, weights)
                }
            }.collect { trendData = it }
        }
        // Keep today's target saved: once the day is over it stays the one the day is measured against.
        lifecycleScope.launch {
            combine(dao.lastWeight(), snapshotFlow { Triple(profileVersion, activityData, trendData) }) { w, _ -> w }.collectLatest { w ->
                target(w?.kg)?.let { dao.putDayTargets(listOf(DayTarget(LocalDate.now().toEpochDay(), it.kcal))) }
            }
        }
        lifecycleScope.launch { HealthConnectExport.status.collect { hcExportStatus = it } }
        // Any change of the diary or the weight log (save, edit, delete, import) makes a pass:
        // Room re-emits on every write to the table, the count is only the cheapest query.
        lifecycleScope.launch {
            combine(dao.entryCount(), dao.weights()) { _, _ -> }.debounce(HC_EXPORT_DELAY_MS).collect {
                com.appfitness.android.widget.AppFitnessWidgetProvider.refreshAll(this@MainActivity)
                if (prefs.hcExport) HealthConnectExport.request(this@MainActivity)
            }
        }
        setContent {
            val dark = when (themeMode) {
                Prefs.THEME_LIGHT -> false
                Prefs.THEME_DARK -> true
                else -> isSystemInDarkTheme()
            }
            // Status bar icons follow the app theme, not the system one.
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            AppTheme(dark, style = themeStyle) { Surface(Modifier.fillMaxSize()) { Root() } }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        meowPlayer?.release()
        meowPlayer = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(STATE_DAY, day)
        settingsPage?.let { outState.putString(STATE_SETTINGS_PAGE, it.name) }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        // Back after a while with no food being added: show today, not the day looked at
        // earlier - otherwise the next meal quietly lands on that old day. The camera and
        // the photo picker also stop the activity, but then an overlay is open.
        val away = System.currentTimeMillis() - stoppedAt
        if (stoppedAt > 0 && away > RETURN_TO_TODAY_MS && overlay == null) day = LocalDate.now().toEpochDay()
        stoppedAt = 0
    }

    override fun onResume() {
        super.onResume()
        // Opened on the next day: if "today" was shown, show the new today.
        val today = LocalDate.now().toEpochDay()
        if (today != shownToday) {
            if (day == shownToday) day = today
            shownToday = today
        }
        trendDay = today
        reloadActivity()
        // Access may have been given or taken in the Health Connect app meanwhile.
        if (prefs.hcExport) HealthConnectExport.request(this)
        // A delayed retry may be held back by Doze: the app is open, so try now if due.
        lifecycleScope.launch { AiQueue.schedule(this@MainActivity) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun Root() {
        if (!languageChosen && android.os.Build.VERSION.SDK_INT >= 33) {
            LanguagePickerScreen(
                onPick = { tag ->
                    prefs.languageChosen = true
                    languageChosen = true
                    showSplash = false
                    getSystemService(android.app.LocaleManager::class.java).applicationLocales =
                        android.os.LocaleList.forLanguageTags(tag)
                }
            )
            return
        }
        if (showSplash) {
            LaunchedEffect(Unit) {
                delay(1500)
                showSplash = false
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .clickable { showSplash = false }
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CatWelcomeHeader()
                Text("appFitness", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return
        }
        if (showWhatsNew) {
            WhatsNewOverlay(a = this@MainActivity, onClose = { showWhatsNew = false })
            return
        }
        if (showCatChoir) {
            CatChoirOverlay(onClose = { showCatChoir = false })
            return
        }
        ShakeDetectorEffect(enabled = shakeCats) {
            catStormBurst++
        }
        val pager = rememberPagerState { MainTab.entries.size }
        val scope = rememberCoroutineScope()
        LaunchedEffect(tabRequest) {
            if (tabRequest >= 0) {
                pager.animateScrollToPage(tabRequest)
                tabRequest = -1
            }
        }
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val o = overlay
                    if (o != null) {
                        BackHandler { closeOverlay() }
                        Column(Modifier.fillMaxSize().padding(16.dp)) { OverlayScreen(this@MainActivity, o) }
                    } else {
                        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                            Column(Modifier.fillMaxSize().padding(16.dp)) {
                                when (MainTab.entries[page]) {
                                    MainTab.TODAY -> TodayScreen(this@MainActivity)
                                    MainTab.FOOD -> FoodScreen(this@MainActivity)
                                    MainTab.WORKOUTS -> WorkoutsScreen(this@MainActivity)
                                    MainTab.PROGRESS -> DiaryScreen(this@MainActivity)
                                    MainTab.SETTINGS -> SettingsScreen(this@MainActivity)
                                }
                            }
                        }
                    }
                    BottomCatEasterEgg(
                        triggerKey = pager.currentPage,
                        enabled = catEasterEgg && overlay == null,
                        modifier = Modifier.align(Alignment.BottomStart),
                    )
                }
                val tabs = listOf(
                    Triple(MainTab.TODAY, R.string.tab_today, Icons.Filled.Home),
                    Triple(MainTab.FOOD, R.string.tab_food, Icons.Filled.Star),
                    Triple(MainTab.WORKOUTS, R.string.tab_workouts, Icons.Filled.PlayArrow),
                    Triple(MainTab.PROGRESS, R.string.tab_progress, Icons.Filled.DateRange),
                    Triple(MainTab.SETTINGS, R.string.tab_settings, Icons.Filled.Settings),
                )
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { (tab, title, icon) ->
                        val selected = overlay == null && pager.currentPage == tab.ordinal
                        val showDot = tab == MainTab.SETTINGS && (activityNeedsAccess || exportNeedsAccess || updateInfo != null)
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (overlay != null) {
                                    work?.cancel()
                                    overlay = null
                                }
                                if (tab == MainTab.SETTINGS) settingsPage = null
                                scope.launch { pager.animateScrollToPage(tab.ordinal) }
                            },
                            icon = {
                                if (showDot) BadgedBox(badge = { Badge() }) { Icon(icon, stringResource(title)) }
                                else Icon(icon, stringResource(title))
                            },
                            label = { OneLineText(stringResource(title)) },
                        )
                    }
                }
            }
            CatStormOverlay(
                burstId = catStormBurst,
                onMeow = { playMeow() },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    @Composable
    private fun CatWelcomeHeader() {
        Image(
            painter = painterResource(R.drawable.ic_cat_launcher),
            contentDescription = "Bangchot",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(144.dp)
                .glow(Pink, 72.dp)
                .clip(CircleShape),
        )
        Text(
            "Bangchot!",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
    }

    @Composable
    private fun LanguagePickerScreen(onPick: (String) -> Unit) {
        var chosen by remember { mutableStateOf("sv") }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (bangchotSplash) CatWelcomeHeader()
            Text("appFitness", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Välj språk / Choose language", style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilterChip(selected = chosen == "sv", onClick = { chosen = "sv" }, label = { Text("Svenska") })
                FilterChip(selected = chosen == "en", onClick = { chosen = "en" }, label = { Text("English") })
            }
            Button(onClick = { onPick(chosen) }, modifier = Modifier.glow(Pink)) {
                Text(if (chosen == "sv") "Fortsätt" else "Continue")
            }
        }
    }

    @Composable
    private fun WorkoutsPlaceholderScreen(a: MainActivity) {
        Box(Modifier.fillMaxSize().glow(Cyan), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.tab_workouts), style = MaterialTheme.typography.titleLarge)
        }
    }

    /** Profile as a Body for the formulas; null - the profile is incomplete. */
    fun body(lastWeightKg: Double?): Body? {
        val sex = prefs.sex ?: return null
        val w = lastWeightKg ?: return null
        val birth = prefs.birthDate ?: return null
        if (prefs.heightCm == 0) return null
        return Body(sex, Goals.age(birth), prefs.heightCm, w)
    }

    /** Activity level measured from walks and workouts, if it is switched on and there are enough days. */
    fun calibration(lastWeightKg: Double?): Calibration? {
        if (!prefs.useHealthConnect || !activityData.usable) return null
        val b = body(lastWeightKg) ?: return null
        return Burn.calibrate(activityData.minutes, b, LocalDate.now())
    }

    /** Expenditure from the weight trend or why there is none yet; null - the profile is incomplete. */
    fun weightTrend(lastWeightKg: Double?): TrendStatus? {
        val b = body(lastWeightKg) ?: return null
        return Expenditure.estimate(trendData.intake, trendData.weights, Goals.bmr(b), trendData.today)
    }

    /** Activity multiplier from the weight trend, if it is on, has enough data and is lower (Expenditure.factor). */
    fun trendFactor(lastWeightKg: Double?): Double? {
        if (!prefs.activityFromWeight) return null
        val b = body(lastWeightKg) ?: return null
        val t = weightTrend(lastWeightKg)?.trend ?: return null
        return Expenditure.factor(t, Goals.bmr(b), formulaFactor(lastWeightKg))
    }

    /** The trend is there but would raise the target, so it is not used. */
    fun trendHeld(lastWeightKg: Double?): Boolean =
        prefs.activityFromWeight && weightTrend(lastWeightKg)?.trend != null && trendFactor(lastWeightKg) == null

    /**
     * Health Connect multiplier when it is below the manual level. Above it it is not trusted: heart
     * rate formulas tend to overstate walking, and a higher target eats the deficit. Walks above
     * the manual level then add to the deficit.
     */
    fun hcFactor(lastWeightKg: Double?): Double? = calibration(lastWeightKg)?.factor?.takeIf { it < prefs.activity.factor }

    /** Multiplier without the weight trend: Health Connect (only to lower it) or the manual level. */
    fun formulaFactor(lastWeightKg: Double?): Double = hcFactor(lastWeightKg) ?: prefs.activity.factor

    /** Target from the profile and the latest weight; null - the profile is incomplete. */
    fun target(lastWeightKg: Double?): Target? {
        val body = body(lastWeightKg) ?: return null
        val factor = trendFactor(lastWeightKg) ?: formulaFactor(lastWeightKg)
        val goal = prefs.goalKg.takeIf { it > 0 }?.toDouble()
        val gd = prefs.goalDate
        val rate = if (goal != null && gd != null) {
            com.appfitness.android.logic.Daily.rateFor(body.weightKg, goal, LocalDate.now(), gd) ?: com.appfitness.android.logic.Pace.NORMAL.kgPerWeek
        } else {
            prefs.pace.kgPerWeek
        }
        val t = Goals.targetForRate(body, factor, rate, goal)
        return if (prefs.customKcal > 0) t.copy(kcal = prefs.customKcal) else t
    }

    fun openSettings(page: SettingsPage) {
        overlay = null
        settingsPage = page
        tabRequest = MainTab.SETTINGS.ordinal
    }

    fun openConsole(url: String) {
        runCatching { CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(this, Uri.parse(url)) }
    }

    fun closeOverlay() {
        work?.cancel()
        overlay = when (val o = overlay) {
            null, is Overlay.Queued -> null
            Overlay.AddMenu -> if (libraryMode) Overlay.Library else null
            Overlay.Library -> null
            is Overlay.DishEdit -> Overlay.Library
            // A queued answer stays on Today until it is saved or deleted.
            is Overlay.Review -> if (o.editing != null || o.pendingId != null) null else Overlay.AddMenu
            is Overlay.Busy -> o.back ?: Overlay.AddMenu
            is Overlay.Failed -> o.back ?: Overlay.AddMenu
            else -> Overlay.AddMenu
        }
    }

    /** "My dishes" from the add menu or the settings tile. */
    fun openLibrary() {
        libraryMode = true
        overlay = Overlay.Library
    }

    /** New thumbnail of a library dish: from the camera or the gallery, the typed form is kept. */
    fun takeDishPhoto(edit: Overlay.DishEdit, camera: Boolean) {
        photoFor = edit
        if (camera) takePhoto() else pickFromGallery()
    }

    fun takePhoto(hint: String = "") {
        photoReturnOverlay = overlay
        pendingHint = hint
        val dir = File(cacheDir, "photos").apply { mkdirs() }
        val uri = FileProvider.getUriForFile(this, "$packageName.files", File(dir, "shot.jpg"))
        shotUri = uri
        takePicture.launch(uri)
    }

    fun pickFromGallery() {
        photoReturnOverlay = overlay
        pendingHint = ""
        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    private fun loadPhoto(uri: Uri) {
        val dishEdit = photoFor
        photoFor = null
        overlay = Overlay.Busy(R.string.busy_photo, dishEdit)
        work = lifecycleScope.launch {
            val jpeg = runCatching { withContext(Dispatchers.IO) { Photo.prepare(this@MainActivity, uri) } }.getOrNull()
            // The camera shot is no longer needed: only what went into the diary stays on the phone.
            withContext(Dispatchers.IO) { File(cacheDir, "photos/shot.jpg").delete() }
            if (dishEdit != null) {
                val thumb = jpeg?.let { withContext(Dispatchers.Default) { Photo.thumb(it) } }
                if (thumb != null) FoodDb.get(this@MainActivity).dao().putDishPhoto(com.appfitness.android.data.DishPhoto(dishEdit.id, thumb))
                overlay = dishEdit
                return@launch
            }
            overlay = if (jpeg != null) Overlay.PhotoHint(jpeg, pendingHint) else Overlay.Failed(null, getString(R.string.photo_unreadable))
        }
    }

    /** The model answers in the app language, named in English (unambiguous for the model). */
    private fun aiLanguage(): String = Locale.getDefault().getDisplayLanguage(Locale.ENGLISH).ifEmpty { "English" }

    fun recognizePhoto(jpeg: ByteArray, hint: String, useCache: Boolean = true) {
        val h = hint.trim()
        val lang = aiLanguage()
        val req = AiRequest(Source.PHOTO, h, lang, jpeg, Keys.photo(jpeg, h.ifEmpty { null }, lang), useCache)
        runAi(req, Overlay.PhotoHint(jpeg, hint)) { recognizePhoto(jpeg, hint, useCache = false) }
    }

    fun recognizeText(text: String, useCache: Boolean = true) {
        val lang = aiLanguage()
        val req = AiRequest(Source.TEXT, text.trim(), lang, null, Keys.description(text, lang), useCache)
        runAi(req, Overlay.TextInput(text)) { recognizeText(text, useCache = false) }
    }

    /**
     * Recognition request with a cache: the same photo or the same description with the same hint
     * is answered from the database for free. A temporary failure puts the request into the
     * retry queue instead of an error screen. back - the input screen with what was entered;
     * askAgain - the same request bypassing the cache.
     */
    private fun runAi(req: AiRequest, back: Overlay, askAgain: () -> Unit) {
        val keys = AiKeys.load(this)
        // Named by the chosen recognizer: a fallback, if one is needed, is shown on the review.
        overlay = Overlay.Busy(R.string.busy_ai, back, prefs.recognizer.label)
        work = lifecycleScope.launch {
            try {
                if (!keys.any && (!req.useCache || FoodDb.get(this@MainActivity).dao().aiCached(req.cacheKey) == null)) {
                    overlay = Overlay.Failed(AiFailure.BAD_KEY, null, back, by = prefs.recognizer)
                    return@launch
                }
                // Run in app scope so Back/recreate never cancels a paid request.
                val t = AiRunner.askTracked(applicationContext, keys, req, day, defaultMeal().key).await()
                val a = t.answer
                if (a != null) {
                    val fallbackNote = a.by?.let { by ->
                        a.skipped.firstOrNull()?.let { s -> fallbackNote(by, s.by, (s.error as? AiException)?.failure) }
                    }
                    overlay = if (a.result.items.isEmpty()) {
                        Overlay.Failed(null, a.result.note ?: getString(R.string.ai_nothing), back)
                    } else {
                        Overlay.Review(
                            a.result.items.map { ReviewItem(it.draft, it.confidence) }, req.source, a.result.note, req.jpeg,
                            fromCache = a.fromCache, askAgain = askAgain,
                            // A label of a product scanned and not found: one item is that product.
                            barcode = scanCode?.takeIf { a.result.items.size == 1 },
                            pendingId = t.rowId,
                            fallbackNote = fallbackNote,
                        )
                    }
                } else {
                    val e = t.error ?: AiException(AiFailure.BAD_ANSWER)
                    if (e.failure == AiFailure.BAD_KEY) e.by?.let { prefs.setKeyStatus(it.provider, Prefs.KEY_BAD) }
                    overlay = when {
                        e.failure.retryable && t.rowId != null -> Overlay.Queued(t.rowId)
                        e.failure == AiFailure.NO_ANSWER -> {
                            val retry: () -> Unit = {
                                lifecycleScope.launch {
                                    t.rowId?.let { AiQueue.delete(applicationContext, it) }
                                    runAi(req, back, askAgain)
                                }
                            }
                            Overlay.Failed(e.failure, e.message, back, retry, e.by ?: prefs.recognizer)
                        }
                        else -> {
                            val retry = if (e.failure == AiFailure.BAD_ANSWER) ({ runAi(req, back, askAgain) }) else null
                            Overlay.Failed(e.failure, e.message, back, retry, e.by ?: prefs.recognizer)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                overlay = Overlay.Failed(null, e.message ?: e.javaClass.simpleName, back)
            }
        }
    }

    /** Opens the answer of a queued request on the review screen. */
    /** Why another recognizer answered, in words for the review. */
    private fun fallbackNote(by: Recognizer, from: Recognizer, why: AiFailure?): String = getString(
        when (why) {
            AiFailure.QUOTA_DAY -> R.string.answered_by_quota
            AiFailure.OVERLOADED -> R.string.answered_by_busy
            else -> R.string.answered_by_fallback
        },
        by.label, from.label,
    )

    fun openPendingReview(p: Pending) {
        val json = p.json ?: return
        work = lifecycleScope.launch {
            val result = runCatching { AiParser.parse(json) }.getOrNull()
            if (result == null || result.items.isEmpty()) {
                FoodDb.get(this@MainActivity).dao().pendingFailed(p.id, AiFailure.BAD_ANSWER.name, null)
                overlay = Overlay.Queued(p.id)
                return@launch
            }
            overlay = Overlay.Review(
                result.items.map { ReviewItem(it.draft, it.confidence) }, Source.byKey(p.source), result.note,
                AiQueue.jpeg(this@MainActivity, p), pendingId = p.id, day = p.day, meal = Meal.byKey(p.meal),
                fallbackNote = Fallback.decode(p.detail)?.let { fallbackNote(it.by, it.from, AiFailure.byName(it.why)) },
            )
        }
    }

    private fun scanner() = GmsBarcodeScanning.getClient(
        this,
        GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
            .enableAutoZoom()
            .build(),
    )

    fun scanBarcode() {
        val sc = scanner()
        sc.startScan()
            .addOnSuccessListener { b -> b.rawValue?.let(::lookupBarcode) }
            .addOnFailureListener { e ->
                val msg = e.message ?: ""
                if (msg.contains("module", ignoreCase = true) || msg.contains("downloaded", ignoreCase = true)) {
                    downloadBarcodeModuleAndRetry(sc)
                } else {
                    overlay = Overlay.Failed(null, getString(R.string.scan_failed, msg))
                }
            }
    }

    private fun downloadBarcodeModuleAndRetry(sc: com.google.mlkit.vision.codescanner.GmsBarcodeScanner) {
        overlay = Overlay.Busy(R.string.busy_barcode_module)
        val client = ModuleInstall.getClient(this)
        val listener = object : InstallStatusListener {
            override fun onInstallStatusUpdated(update: ModuleInstallStatusUpdate) {
                when (update.installState) {
                    ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED -> {
                        client.unregisterListener(this)
                        overlay = null
                        sc.startScan()
                            .addOnSuccessListener { b -> b.rawValue?.let(::lookupBarcode) }
                            .addOnFailureListener { err -> overlay = Overlay.Failed(null, getString(R.string.scan_failed, err.message ?: "")) }
                    }
                    ModuleInstallStatusUpdate.InstallState.STATE_FAILED,
                    ModuleInstallStatusUpdate.InstallState.STATE_CANCELED -> {
                        client.unregisterListener(this)
                        overlay = Overlay.Failed(null, getString(R.string.scan_failed, "Barcode module download failed. Check internet & Google Play Services."))
                    }
                }
            }
        }
        val request = ModuleInstallRequest.newBuilder().addApi(sc).setListener(listener).build()
        client.installModules(request)
            .addOnSuccessListener { res ->
                if (res.areModulesAlreadyInstalled()) {
                    client.unregisterListener(listener)
                    overlay = null
                    sc.startScan()
                        .addOnSuccessListener { b -> b.rawValue?.let(::lookupBarcode) }
                        .addOnFailureListener { err -> overlay = Overlay.Failed(null, getString(R.string.scan_failed, err.message ?: "")) }
                }
            }
            .addOnFailureListener { err ->
                client.unregisterListener(listener)
                overlay = Overlay.Failed(null, getString(R.string.scan_failed, err.message ?: ""))
            }
    }

    /** Scan only to fill a field: a failure is a toast, so the form being edited stays. */
    fun scanInto(onCode: (String) -> Unit) {
        scanner().startScan()
            .addOnSuccessListener { b -> b.rawValue?.let(onCode) }
            .addOnFailureListener { e -> Toast.makeText(this, getString(R.string.scan_failed, e.message ?: ""), Toast.LENGTH_LONG).show() }
    }

    private fun lookupBarcode(code: String) {
        scanCode = code
        overlay = Overlay.Busy(R.string.busy_barcode)
        work = lifecycleScope.launch {
            try {
                // Own library first: products missing from Open Food Facts are prepared there from a label.
                FoodDb.get(this@MainActivity).dao().dishByBarcode(code)?.let { d ->
                    overlay = Overlay.Review(listOf(ReviewItem(d.toDraft())), Source.BARCODE, barcode = code)
                    return@launch
                }
                val p = OffApi.find(this@MainActivity, code)
                overlay = if (p == null) {
                    Overlay.NotFound(code)
                } else {
                    val name = listOfNotNull(p.name, p.brand?.takeIf { !p.name.contains(it, ignoreCase = true) }).joinToString(", ")
                    Overlay.Review(listOf(ReviewItem(FoodDraft(name, p.servingG ?: 100.0, p.per100), cookKind = p.cookKind)), Source.BARCODE, barcode = code)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                overlay = Overlay.Failed(AiFailure.NETWORK, e.message)
            }
        }
    }

    fun defaultMeal(): Meal = Meal.byHour(LocalTime.now().hour)

    /** What 100 g as sold of [name] probably weigh cooked; kcalAsSold - per 100 g before cooking. */
    fun guessCooked(name: String, kcalAsSold: Double, kind: CookKind? = null): CookedValue? =
        CookedGuess.guess(name, kcalAsSold, kind, prefs.cookedMine)

    /** A saved number becomes the next guess for this dish and, if not the table one, for its kind. */
    fun rememberCooked(name: String, kcalAsSold: Double, kind: CookKind?, cooked: Double) {
        prefs.cookedMine = CookedGuess.remember(prefs.cookedMine, name, kcalAsSold, kind, cooked)
    }

    fun rememberCooked(items: List<ReviewItem>) = items.forEach { i ->
        if (i.raw != null && i.cooked != null) rememberCooked(i.draft.name, i.raw.kcal, i.cookKind, i.cooked)
    }

    /** Thumbnail and barcode a review gives its dishes; the barcode only to a single product. */
    private suspend fun extra(items: List<FoodDraft>, jpeg: ByteArray?, barcode: String?): DishExtra =
        DishExtra(jpeg?.let { withContext(Dispatchers.Default) { Photo.thumb(it) } }, barcode?.takeIf { items.size == 1 })

    fun save(
        items: List<FoodDraft>, meal: Meal, source: Source, editing: Entry?, day: Long = this.day, pendingId: Long? = null,
        jpeg: ByteArray? = null, barcode: String? = null,
    ) {
        val dao = FoodDb.get(this).dao()
        val now = System.currentTimeMillis()
        lifecycleScope.launch {
            dao.rememberDishes(items, now, extra(items, jpeg, barcode))
            if (editing != null) {
                val d = items.first()
                val t = d.total
                dao.update(editing.copy(meal = meal.key, name = d.name, grams = d.grams, kcal = t.kcal, protein = t.protein, fat = t.fat, carbs = t.carbs))
            } else {
                dao.insert(
                    items.mapIndexed { i, d ->
                        val t = d.total
                        Entry(0, now + i, day, meal.key, d.name, d.grams, t.kcal, t.protein, t.fat, t.carbs, source.key, t.sugar)
                    }
                )
            }
            // After the insert: if the app dies in between, a duplicate is better than a lost meal.
            if (pendingId != null) AiQueue.delete(this@MainActivity, pendingId)
        }
        overlay = null
    }

    /** Save to "My dishes" without eating: a label prepared in advance. */
    fun saveToLibrary(items: List<FoodDraft>, jpeg: ByteArray?, barcode: String?, pendingId: Long?) {
        val dao = FoodDb.get(this).dao()
        val now = System.currentTimeMillis()
        lifecycleScope.launch {
            dao.prepareDishes(items, now, extra(items, jpeg, barcode))
            if (pendingId != null) AiQueue.delete(this@MainActivity, pendingId)
        }
        openLibrary()
    }

    fun delete(e: Entry) {
        lifecycleScope.launch { FoodDb.get(this@MainActivity).dao().delete(e) }
        overlay = null
    }
}

/** Input of the weight trend: kcal per full day of the window and the weight log. */
data class TrendData(val today: Long, val intake: Map<Long, Double>, val weights: List<WeightMark>)
