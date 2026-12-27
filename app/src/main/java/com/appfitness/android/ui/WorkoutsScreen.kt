package com.appfitness.android.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.appfitness.android.data.CustomMachine
import com.appfitness.android.data.CustomMachines
import com.appfitness.android.data.FoodDb
import com.appfitness.android.data.UserMachine
import com.appfitness.android.data.WorkoutLog
import com.appfitness.android.logic.Gait
import com.appfitness.android.logic.Intensity
import com.appfitness.android.logic.Workout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.util.Locale

data class MachineItem(
    val id: String,
    val nameEn: String,
    val nameSv: String?,
    val category: String,
    val bodyPart: String,
    val equipment: String?,
    val met: Double,
    val images: List<String>,
    val instructionsEn: List<String>,
    val tipsEn: List<String>,
    val isCustom: Boolean = false,
) {
    val isTreadmill: Boolean get() = id in setOf("walking", "incline-treadmill-walk", "treadmill-running") || equipment == "treadmill"

    fun displayName(sv: Boolean): String = if (sv && !nameSv.isNullOrBlank()) nameSv else nameEn

    fun imageModel(img: String): Any = if (img.startsWith("/")) File(img) else "file:///android_asset/exercises/img/$img"
}

@Volatile private var cachedCatalog: List<MachineItem>? = null

private suspend fun loadCatalog(ctx: Context): List<MachineItem> = cachedCatalog ?: withContext(Dispatchers.IO) {
    val text = ctx.assets.open("exercises/catalog.json").bufferedReader().use { it.readText() }
    val arr = JSONArray(text)
    buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val imgs = o.optJSONArray("images")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
            val inst = o.optJSONArray("instructionsEn")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
            val tips = o.optJSONArray("tipsEn")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
            add(
                MachineItem(
                    id = o.getString("id"),
                    nameEn = o.getString("nameEn"),
                    nameSv = o.optString("nameSv").takeIf { it.isNotEmpty() && !o.isNull("nameSv") },
                    category = o.optString("category"),
                    bodyPart = o.optString("bodyPart"),
                    equipment = o.optString("equipment").takeIf { it.isNotEmpty() && !o.isNull("equipment") },
                    met = o.optDouble("met", 4.0),
                    images = imgs,
                    instructionsEn = inst,
                    tipsEn = tips,
                )
            )
        }
    }.also { cachedCatalog = it }
}

private val BODY_FILTERS = listOf(
    "all" to ("All" to "Alla"),
    "cardio" to ("Cardio" to "Kondition"),
    "legs" to ("Legs" to "Ben"),
    "back" to ("Back" to "Rygg"),
    "chest" to ("Chest" to "Bröst"),
    "shoulders" to ("Shoulders" to "Axlar"),
    "arms" to ("Arms" to "Armar"),
    "core" to ("Core" to "Mage"),
)

private fun MachineItem.matchesFilter(filter: String): Boolean = when (filter) {
    "all" -> true
    "cardio" -> category == "cardio"
    "legs" -> bodyPart in setOf("upper_legs", "lower_legs", "legs", "glutes", "calves", "quads", "hamstrings")
    "back" -> bodyPart == "back"
    "chest" -> bodyPart == "chest"
    "shoulders" -> bodyPart == "shoulders"
    "arms" -> bodyPart in setOf("upper_arms", "lower_arms", "arms", "biceps", "triceps", "forearms")
    "core" -> bodyPart in setOf("core", "abs")
    else -> true
}

@Composable
fun WorkoutsScreen(a: MainActivity) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { FoodDb.get(ctx) }
    val tracker = remember { db.tracker() }
    val sv = Locale.getDefault().language == "sv"
    val useUs = a.prefs.units == "us"

    var catalog by remember { mutableStateOf<List<MachineItem>>(cachedCatalog.orEmpty()) }
    var customList by remember { mutableStateOf<List<CustomMachine>>(emptyList()) }
    LaunchedEffect(Unit) {
        if (catalog.isEmpty()) catalog = loadCatalog(ctx)
        customList = CustomMachines.load(ctx)
    }

    val allMachines = remember(catalog, customList) {
        val customItems = customList.map { c ->
            MachineItem(
                id = c.id,
                nameEn = c.name,
                nameSv = c.name,
                category = c.category,
                bodyPart = c.bodyPart,
                equipment = null,
                met = if (c.category == "cardio") 6.0 else 5.5,
                images = listOfNotNull(c.photoPath),
                instructionsEn = emptyList(),
                tipsEn = emptyList(),
                isCustom = true,
            )
        }
        customItems + catalog
    }

    val userMachines by tracker.machines().collectAsState(emptyList())
    val machineMap = remember(userMachines) { userMachines.associateBy { it.exerciseId } }
    val todayLogs by remember(a.day) { tracker.workouts(a.day, a.day) }.collectAsState(emptyList())
    val weekLogs by remember(a.day) { tracker.workouts(a.day - 6, a.day) }.collectAsState(emptyList())
    val allLogs by remember { tracker.workouts(0L, Long.MAX_VALUE) }.collectAsState(emptyList())
    val lastByExercise = remember(allLogs) { allLogs.groupBy { it.exerciseId }.mapValues { (_, v) -> v.maxByOrNull { it.ts } } }
    val prByExercise = remember(allLogs) {
        allLogs.groupBy { it.exerciseId }.mapValues { (_, v) -> v.mapNotNull { it.loadKg }.maxOrNull() }
    }
    val lastWeight by remember { db.dao().lastWeight() }.collectAsState(null)

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var selected by remember { mutableStateOf<MachineItem?>(null) }
    var editingLog by remember { mutableStateOf<WorkoutLog?>(null) }
    var showAddMachine by remember { mutableStateOf(false) }

    val filtered = remember(allMachines, query, filter, machineMap, sv) {
        val q = query.trim().lowercase()
        allMachines.filter { m ->
            m.matchesFilter(filter) && (q.isEmpty() || m.nameEn.lowercase().contains(q) || (m.nameSv?.lowercase()?.contains(q) == true))
        }.sortedWith(
            compareByDescending<MachineItem> { it.isCustom || machineMap[it.id]?.bookmarked == true }
                .thenBy { it.displayName(sv) }
        )
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (sv) "Träning & Maskiner" else "Workouts & Machines", style = MaterialTheme.typography.titleLarge)
                        if (weekLogs.isNotEmpty()) {
                            Text(
                                if (sv) "Senaste 7 d: ${weekLogs.size} pass · ${weekLogs.sumOf { it.kcal }} kcal"
                                else "Last 7 days: ${weekLogs.size} logs · ${weekLogs.sumOf { it.kcal }} kcal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    OutlinedButton(onClick = { showAddMachine = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (sv) "Lägg till" else "Add", maxLines = 1)
                    }
                }
                RestTimerCard(sv = sv, meowOn = a.restTimerMeow, onMeow = { a.playMeow() })
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(if (sv) "Sök maskin…" else "Search machine…") },
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BODY_FILTERS.forEach { (key, labels) ->
                        FilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = { Text(if (sv) labels.second else labels.first) },
                        )
                    }
                }
            }
        }

        if (todayLogs.isNotEmpty()) {
            item(span = { GridItemSpan(2) }) {
                Card(Modifier.fillMaxWidth().glow(Cyan)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (sv) "Loggat idag (${todayLogs.sumOf { it.kcal }} kcal)" else "Logged today (${todayLogs.sumOf { it.kcal }} kcal)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        todayLogs.forEach { w ->
                            val openEdit = {
                                val matched = allMachines.firstOrNull { it.id == w.exerciseId } ?: MachineItem(
                                    id = w.exerciseId,
                                    nameEn = w.name,
                                    nameSv = w.name,
                                    category = w.category,
                                    bodyPart = "",
                                    equipment = null,
                                    met = 5.0,
                                    images = emptyList(),
                                    instructionsEn = emptyList(),
                                    tipsEn = emptyList(),
                                )
                                editingLog = w
                                selected = matched
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { openEdit() }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(w.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val detail = buildList {
                                        add("${w.durationMin} min")
                                        if (w.sets != null && w.reps != null) add("${w.sets}×${w.reps}")
                                        add("${w.kcal} kcal")
                                    }.joinToString(" · ")
                                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = openEdit) {
                                    Icon(Icons.Filled.Edit, contentDescription = if (sv) "Ändra" else "Edit", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { scope.launch { tracker.deleteWorkout(w) } }) {
                                    Icon(Icons.Filled.Delete, contentDescription = if (sv) "Ta bort" else "Delete", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        items(filtered, key = { it.id }, contentType = { "machine" }) { m ->
            val pinned = machineMap[m.id]?.bookmarked == true
            val prKg = prByExercise[m.id]
            val appStyle = LocalAppThemeStyle.current
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .glow(if (pinned) appStyle.glowPrimary else appStyle.glowSecondary, radius = 16.dp)
                    .clickable { selected = m },
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    m.images.firstOrNull()?.let { img ->
                        AsyncImage(
                            model = m.imageModel(img),
                            contentDescription = m.displayName(sv),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp)),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            m.displayName(sv),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (pinned) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (prKg != null && prKg > 0.0) {
                        val disp = if (useUs) prKg * 2.20462 else prKg
                        Text(
                            String.format(Locale.US, "🏆 PR %.0f %s", disp, if (useUs) "lb" else "kg"),
                            style = MaterialTheme.typography.labelSmall,
                            color = CalColors.Star,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    selected?.let { m ->
        val um = machineMap[m.id]
        val existing = editingLog
        val prevPrKg = prByExercise[m.id]
        MachineDetailDialog(
            machine = m,
            existing = existing,
            lastLog = if (existing == null) lastByExercise[m.id] else null,
            prKg = prevPrKg,
            sv = sv,
            useUs = useUs,
            bookmarked = um?.bookmarked == true,
            note = um?.note.orEmpty(),
            bodyKg = lastWeight?.kg ?: 70.0,
            onToggleBookmark = { newVal, newNote ->
                scope.launch {
                    tracker.putMachine(UserMachine(m.id, newVal, newNote.ifBlank { null }, um?.lastUsed))
                }
            },
            onLog = { log ->
                val newLoad = log.loadKg
                val beatPr = newLoad != null && newLoad > 0.0 && prevPrKg != null && newLoad > prevPrKg + 0.01
                scope.launch {
                    if (existing != null) {
                        tracker.updateWorkout(log.copy(id = existing.id, day = existing.day, ts = existing.ts))
                    } else {
                        tracker.addWorkout(log.copy(day = a.day, ts = System.currentTimeMillis()))
                    }
                    tracker.putMachine(UserMachine(m.id, um?.bookmarked == true, um?.note, System.currentTimeMillis()))
                    editingLog = null
                    selected = null
                }
                if (beatPr) {
                    a.playMeow()
                    val disp = if (useUs) newLoad!! * 2.20462 else newLoad!!
                    val unit = if (useUs) "lb" else "kg"
                    val msg = if (sv) String.format(Locale.US, "🏆 Nytt personbästa: %.1f %s!", disp, unit)
                    else String.format(Locale.US, "🏆 New Personal Record: %.1f %s!", disp, unit)
                    android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
                }
            },
            onDismiss = {
                editingLog = null
                selected = null
            },
            onDeleteCustom = if (m.isCustom) {
                {
                    scope.launch {
                        customList = CustomMachines.delete(ctx, m.id)
                        editingLog = null
                        selected = null
                    }
                }
            } else null,
        )
    }

    if (showAddMachine) {
        AddCustomMachineDialog(
            sv = sv,
            onSave = { name, bodyPart, note, photoUri ->
                scope.launch {
                    val created = CustomMachines.add(ctx, name, bodyPart, photoUri)
                    tracker.putMachine(UserMachine(created.id, true, note.ifBlank { null }, System.currentTimeMillis()))
                    customList = CustomMachines.load(ctx)
                    showAddMachine = false
                }
            },
            onDismiss = { showAddMachine = false },
        )
    }
}

@Composable
private fun RestTimerCard(sv: Boolean, meowOn: Boolean, onMeow: () -> Unit) {
    val ctx = LocalContext.current
    var remainingSec by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (running && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
        }
        if (running && remainingSec == 0) {
            running = false
            if (meowOn) onMeow()
            runCatching {
                val vib = if (Build.VERSION.SDK_INT >= 31) {
                    ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                vib?.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                if (remainingSec > 0) {
                    val m = remainingSec / 60
                    val s = remainingSec % 60
                    String.format(Locale.US, "⏱ %d:%02d", m, s)
                } else {
                    if (sv) "⏱ Vila:" else "⏱ Rest:"
                },
                style = MaterialTheme.typography.titleSmall,
                color = if (remainingSec > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf(60 to "60s", 90 to "90s", 120 to "2m").forEach { (sec, label) ->
                FilterChip(
                    selected = running && remainingSec in (sec - 5)..sec,
                    onClick = {
                        remainingSec = sec
                        running = true
                    },
                    label = { Text(label, maxLines = 1) },
                )
            }
            if (remainingSec > 0) {
                TextButton(onClick = { running = false; remainingSec = 0 }) {
                    Text(if (sv) "Stopp" else "Stop", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun AddCustomMachineDialog(
    sv: Boolean,
    onSave: (name: String, bodyPart: String, note: String, photoUri: Uri?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var bodyPart by remember { mutableStateOf("chest") }
    var note by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (sv) "Lägg till egen maskin" else "Add custom machine") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (sv) "Maskinens namn" else "Machine name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BODY_FILTERS.drop(1).forEach { (key, labels) ->
                        FilterChip(
                            selected = bodyPart == key,
                            onClick = { bodyPart = key },
                            label = { Text(if (sv) labels.second else labels.first, maxLines = 1) },
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (sv) "Anteckning (säte/vikt)" else "Note (seat/pin)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (photoUri == null) (if (sv) "Välj bild från mobilen" else "Pick photo from phone")
                        else (if (sv) "Bild vald ✓ (byt)" else "Photo picked ✓ (change)"),
                    )
                }
                photoUri?.let { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)),
                    )
                }
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = { onSave(name, bodyPart, note, photoUri) }) {
                Text(if (sv) "Spara" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (sv) "Avbryt" else "Cancel") }
        },
    )
}

@Composable
private fun MachineDetailDialog(
    machine: MachineItem,
    existing: WorkoutLog? = null,
    lastLog: WorkoutLog? = null,
    prKg: Double? = null,
    sv: Boolean,
    useUs: Boolean,
    bookmarked: Boolean,
    note: String,
    bodyKg: Double,
    onToggleBookmark: (Boolean, String) -> Unit,
    onLog: (WorkoutLog) -> Unit,
    onDismiss: () -> Unit,
    onDeleteCustom: (() -> Unit)? = null,
) {
    val isCardio = machine.category == "cardio" || machine.isTreadmill
    val defaultMin = if (isCardio) 30 else 10
    var minutesStr by remember(existing?.id, machine.id) { mutableStateOf((existing?.durationMin ?: defaultMin).toString()) }
    var intensity by remember(existing?.id, machine.id) {
        mutableStateOf(
            existing?.intensity?.let { raw -> Intensity.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } }
                ?: if (isCardio) Intensity.MODERATE else Intensity.LOW
        )
    }
    var gait by remember(existing?.id, machine.id) {
        mutableStateOf(
            existing?.mode?.let { raw -> Gait.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } }
                ?: if (machine.id == "treadmill-running") Gait.RUN else Gait.WALK
        )
    }
    var speedStr by remember(existing?.id, machine.id) {
        mutableStateOf(existing?.speedKmh?.let { kmh ->
            val v = if (useUs) kmh / 1.60934 else kmh
            String.format(Locale.US, "%.1f", v)
        }.orEmpty())
    }
    var inclineStr by remember(existing?.id, machine.id) {
        mutableStateOf(existing?.inclinePct?.let { String.format(Locale.US, "%.1f", it) }.orEmpty())
    }
    var setsStr by remember(existing?.id, machine.id) { mutableStateOf(existing?.sets?.toString().orEmpty()) }
    var repsStr by remember(existing?.id, machine.id) { mutableStateOf(existing?.reps?.toString().orEmpty()) }
    var loadStr by remember(existing?.id, machine.id) {
        mutableStateOf(existing?.loadKg?.let { kg ->
            val v = if (useUs) kg * 2.20462 else kg
            String.format(Locale.US, "%.1f", v)
        }.orEmpty())
    }
    var noteStr by remember(machine.id) { mutableStateOf(note) }
    var customKcalStr by remember(existing?.id, machine.id) {
        mutableStateOf(if (existing?.kcalEdited == true) existing.kcal.toString() else "")
    }

    val minutes = minutesStr.toIntOrNull()?.coerceIn(1, 600) ?: defaultMin
    val speedKmh = speedStr.replace(',', '.').toDoubleOrNull()?.let { if (useUs) Workout.mphToKmh(it) else it }
    val inclinePct = inclineStr.replace(',', '.').toDoubleOrNull()
    val estKcal = if (machine.isTreadmill) {
        Workout.treadmillKcal(gait, speedKmh, inclinePct, bodyKg, minutes)
    } else {
        Workout.machineKcal(machine.met, intensity, bodyKg, minutes)
    }
    val finalKcal = customKcalStr.toIntOrNull() ?: estKcal

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(machine.displayName(sv), modifier = Modifier.weight(1f))
                IconButton(onClick = { onToggleBookmark(!bookmarked, noteStr) }) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = null,
                        tint = if (bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val dialogCtx = LocalContext.current
                if (machine.images.size >= 2) {
                    var frameIdx by remember(machine.id) { mutableIntStateOf(0) }
                    var animPlaying by remember(machine.id) { mutableStateOf(true) }
                    LaunchedEffect(machine.id, animPlaying) {
                        while (animPlaying) {
                            delay(1100L)
                            frameIdx = (frameIdx + 1) % machine.images.size
                        }
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { animPlaying = !animPlaying },
                    ) {
                        Crossfade(targetState = frameIdx, label = "exerciseDemo") { idx ->
                            AsyncImage(
                                model = machine.imageModel(machine.images[idx]),
                                contentDescription = machine.nameEn,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Text(
                            text = (if (frameIdx == 0) (if (sv) "Start" else "Start") else (if (sv) "Toppläge" else "Peak")) +
                                if (animPlaying) " · ⏸" else " · ▶",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                } else if (machine.images.size == 1) {
                    AsyncImage(
                        model = machine.imageModel(machine.images.first()),
                        contentDescription = machine.nameEn,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)),
                    )
                }
                OutlinedButton(
                    onClick = {
                        val q = Uri.encode("${machine.nameEn} gym machine form tutorial")
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$q"))
                        runCatching { dialogCtx.startActivity(intent) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (sv) "▶ Se video på YouTube" else "▶ Watch video guide on YouTube", maxLines = 1)
                }
                if (prKg != null && prKg > 0.0) {
                    val disp = if (useUs) prKg * 2.20462 else prKg
                    Text(
                        String.format(Locale.US, if (sv) "🏆 Personbästa: %.1f %s" else "🏆 Personal Record: %.1f %s", disp, if (useUs) "lb" else "kg"),
                        style = MaterialTheme.typography.labelLarge,
                        color = CalColors.Star,
                    )
                }
                if (lastLog != null) {
                    val lastSummary = buildList {
                        add("${lastLog.durationMin}m")
                        if (lastLog.sets != null && lastLog.reps != null) add("${lastLog.sets}×${lastLog.reps}")
                        lastLog.loadKg?.let { kg ->
                            val v = if (useUs) kg * 2.20462 else kg
                            add(String.format(Locale.US, "%.0f %s", v, if (useUs) "lb" else "kg"))
                        }
                    }.joinToString(" · ")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (sv) "Senast: $lastSummary" else "Last time: $lastSummary",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            minutesStr = lastLog.durationMin.toString()
                            lastLog.sets?.let { setsStr = it.toString() }
                            lastLog.reps?.let { repsStr = it.toString() }
                            lastLog.loadKg?.let { kg ->
                                val v = if (useUs) kg * 2.20462 else kg
                                loadStr = String.format(Locale.US, "%.1f", v)
                            }
                            lastLog.speedKmh?.let { kmh ->
                                val v = if (useUs) kmh / 1.60934 else kmh
                                speedStr = String.format(Locale.US, "%.1f", v)
                            }
                            lastLog.inclinePct?.let { inclineStr = String.format(Locale.US, "%.1f", it) }
                        }) {
                            Text(if (sv) "Fyll i" else "Fill last", maxLines = 1)
                        }
                    }
                }
                OutlinedTextField(
                    value = minutesStr,
                    onValueChange = { minutesStr = it },
                    label = { Text(if (sv) "Minuter" else "Minutes") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val presets = if (isCardio) listOf(15, 20, 30, 45, 60) else listOf(5, 10, 15, 20)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { m ->
                        FilterChip(
                            selected = minutesStr == m.toString(),
                            onClick = { minutesStr = m.toString() },
                            label = { Text("${m}m", maxLines = 1) },
                        )
                    }
                }
                if (machine.isTreadmill) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = gait == Gait.WALK, onClick = { gait = Gait.WALK }, label = { Text(if (sv) "Gång" else "Walk") })
                        FilterChip(selected = gait == Gait.RUN, onClick = { gait = Gait.RUN }, label = { Text(if (sv) "Löpning" else "Run") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = speedStr,
                            onValueChange = { speedStr = it },
                            label = { Text(if (useUs) "mph" else "km/h") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = inclineStr,
                            onValueChange = { inclineStr = it },
                            label = { Text(if (sv) "Lutning %" else "Incline %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Intensity.entries.forEach { level ->
                            FilterChip(
                                selected = intensity == level,
                                onClick = { intensity = level },
                                label = { Text(level.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(setsStr, { setsStr = it }, label = { Text("Sets") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(repsStr, { repsStr = it }, label = { Text("Reps") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(loadStr, { loadStr = it }, label = { Text(if (useUs) "lb" else "kg") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = customKcalStr,
                    onValueChange = { customKcalStr = it },
                    label = { Text(if (sv) "Brända kcal (uppsk. $estKcal)" else "Burned kcal (est. $estKcal)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = noteStr,
                    onValueChange = { noteStr = it },
                    label = { Text(if (sv) "Anteckning (säte/vikt)" else "Note (seat/pin)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (machine.instructionsEn.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (sv) "Instruktioner på engelska:" else "Instructions:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    machine.instructionsEn.take(4).forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val loadKg = loadStr.replace(',', '.').toDoubleOrNull()?.let { if (useUs) Workout.lbToKg(it) else it }
                onLog(
                    WorkoutLog(
                        ts = System.currentTimeMillis(),
                        day = 0L,
                        exerciseId = machine.id,
                        name = machine.displayName(sv),
                        category = machine.category,
                        durationMin = minutes,
                        intensity = intensity.name.lowercase(),
                        mode = if (machine.isTreadmill) gait.name.lowercase() else null,
                        speedKmh = speedKmh,
                        inclinePct = inclinePct,
                        sets = setsStr.toIntOrNull(),
                        reps = repsStr.toIntOrNull(),
                        loadKg = loadKg,
                        bodyKg = bodyKg,
                        kcal = finalKcal,
                        kcalEdited = customKcalStr.isNotBlank(),
                    )
                )
            }) {
                Text(if (existing != null) (if (sv) "Spara" else "Save") else (if (sv) "Logga" else "Log"))
            }
        },
        dismissButton = {
            Row {
                if (onDeleteCustom != null) {
                    TextButton(onClick = onDeleteCustom) {
                        Text(if (sv) "Ta bort" else "Delete", color = CalColors.Over)
                    }
                }
                TextButton(onClick = onDismiss) { Text(if (sv) "Stäng" else "Close") }
            }
        },
    )
}
