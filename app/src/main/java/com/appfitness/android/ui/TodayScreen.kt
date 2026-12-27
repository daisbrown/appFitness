package com.appfitness.android.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import com.appfitness.android.R
import com.appfitness.android.ai.Photo
import com.appfitness.android.data.Entry
import com.appfitness.android.data.FoodDb
import com.appfitness.android.data.MarvinCatQuotes
import com.appfitness.android.data.Meal
import com.appfitness.android.data.Pending
import com.appfitness.android.data.Source
import com.appfitness.android.logic.ActivitySource
import com.appfitness.android.logic.Burn
import com.appfitness.android.logic.Keys
import java.time.Instant
import java.time.ZoneId
import com.appfitness.android.data.WeightMark
import com.appfitness.android.logic.Goals
import com.appfitness.android.logic.Limit
import com.appfitness.android.logic.Nutrients
import com.appfitness.android.logic.Target
import com.appfitness.android.logic.gramsText
import com.appfitness.android.logic.shortText
import com.appfitness.android.logic.kcalText
import com.appfitness.android.logic.sum
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

@Composable
fun TodayScreen(a: MainActivity) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val dao = remember { FoodDb.get(ctx).dao() }
    val tracker = remember { FoodDb.get(ctx).tracker() }
    val sv = java.util.Locale.getDefault().language == "sv"
    val entries by remember(a.day) { dao.entries(a.day) }.collectAsState(emptyList())
    val todayWorkouts by remember(a.day) { tracker.workouts(a.day, a.day) }.collectAsState(emptyList())
    val yesterdayEntries by remember(a.day) { dao.entries(a.day - 1) }.collectAsState(emptyList())
    val dishPhotos by remember { dao.dishPhotos() }.collectAsState(emptyList())
    val photoMap = remember(dishPhotos) { dishPhotos.associate { it.id to it.jpeg } }
    val lastWeight by remember { dao.lastWeight() }.collectAsState(null)
    val streak = remember(a.trendData, entries, a.day) {
        val today = LocalDate.now().toEpochDay()
        val loggedDays = a.trendData.intake.filterValues { it > 0.0 }.keys.toMutableSet()
        if (entries.isNotEmpty() && a.day == today) loggedDays.add(today)
        var d = if (today in loggedDays) today else today - 1
        var count = 0
        while (d in loggedDays) {
            count++
            d--
        }
        count
    }
    val current = remember(lastWeight, a.profileVersion, a.activityData, a.trendData) { a.target(lastWeight?.kg) }
    // A past day keeps the kcal target it had; the rest (protein, limits) is today's.
    val saved by remember { dao.dayTargets() }.collectAsState(emptyList())
    val target = current?.let { t -> t.copy(kcal = Goals.targetOn(a.day, LocalDate.now().toEpochDay(), t.kcal, saved) ?: t.kcal) }
    val eaten = entries.map { it.nutrients }.sum()
    var weightDialog by remember { mutableStateOf(false) }
    var weightAsk by remember { mutableStateOf(false) }
    // Weigh-ins in a row with the same number are easy to skip: "it's already there". So the
    // first food of the day asks for today's weight if it was not recorded.
    fun addFood() {
        val today = LocalDate.now().toEpochDay()
        if (a.day == today && entries.isEmpty() && lastWeight != null && lastWeight?.day != today && a.weightAskedDay != today) {
            a.weightAskedDay = today
            weightAsk = true
        } else {
            a.overlay = Overlay.AddMenu
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DayHeader(a, streak = streak)
        val hour = remember { java.time.LocalTime.now().hour }
        val greeting = when {
            hour < 11 -> if (sv) "God morgon" else "Good morning"
            hour < 17 -> if (sv) "God eftermiddag" else "Good afternoon"
            else -> if (sv) "God kväll" else "Good evening"
        }
        val burnedToday = todayWorkouts.sumOf { it.kcal }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(greeting, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            if (burnedToday > 0) {
                Text(
                    if (sv) "💪 Träning: -$burnedToday kcal" else "💪 Workouts: -$burnedToday kcal",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        if (a.marvinCatQuotes) {
            val quote = remember(a.marvinQuotesVersion, sv) { MarvinCatQuotes.currentQuote(ctx, sv) }
            MarvinCatQuoteCard(quote = quote, onMeow = { a.playMeow() })
        }
        if (!a.prefs.disclaimerAccepted) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.disclaimer_short), style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = {
                        a.prefs.disclaimerAccepted = true
                        a.profileVersion++
                    }) { Text(stringResource(R.string.disclaimer_ok)) }
                }
            }
        }
        if (target == null) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.profile_needed))
                    Button(onClick = { a.openSettings(SettingsPage.PROFILE) }) { Text(stringResource(R.string.profile_fill)) }
                }
            }
        }
        if (target != null && !a.prefs.goalSeen) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.goal_needed, a.prefs.pace.kgPerWeek.shortText()))
                    Button(onClick = { a.openSettings(SettingsPage.GOAL) }) { Text(stringResource(R.string.goal_set)) }
                }
            }
        }
        Summary(eaten, target, sugarMissing = entries.count { it.sugar == null }, sugarGoalG = a.prefs.sugarGoalG)
        WaterCard(a, lastWeight?.kg)
        MoodCard(a)
        FilledTonalButton(onClick = { addFood() }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.add_food))
        }
        val repeatableMeals = remember(entries, yesterdayEntries) {
            Meal.entries.filter { m ->
                entries.none { Meal.byKey(it.meal) == m } && yesterdayEntries.any { Meal.byKey(it.meal) == m }
            }
        }
        if (repeatableMeals.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeatableMeals.take(2).forEach { m ->
                    val mealName = stringResource(m.label)
                    OutlinedButton(
                        onClick = {
                            val toCopy = yesterdayEntries.filter { Meal.byKey(it.meal) == m }
                            scope.launch {
                                val now = System.currentTimeMillis()
                                dao.insert(toCopy.map { old -> old.copy(id = 0, day = a.day, ts = now) })
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            if (sv) "↻ Igår: $mealName" else "↻ Yesterday: $mealName",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        PendingCard(a)
        Meal.entries.forEach { meal ->
            val list = entries.filter { Meal.byKey(it.meal) == meal }
            if (list.isNotEmpty()) MealCard(a, meal, list, photoMap)
        }
        if (entries.isEmpty()) {
            Text(
                stringResource(R.string.day_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ActivityCard(a, lastWeight?.kg)
        WeightCard(lastWeight, a.day) { weightDialog = true }
    }
    if (weightDialog) WeightDialog(a, lastWeight?.kg, onSaved = { if (weightAsk) a.overlay = Overlay.AddMenu }) {
        weightDialog = false
        weightAsk = false
    }
    if (weightAsk && !weightDialog) {
        AlertDialog(
            onDismissRequest = { weightAsk = false },
            title = { Text(stringResource(R.string.weight_ask_title)) },
            text = { Text(stringResource(R.string.weight_ask_text, lastWeight?.kg?.gramsText() ?: "", lastWeight?.let { dayTitle(it.day, inline = true) } ?: "")) },
            confirmButton = { TextButton(onClick = { weightDialog = true }) { Text(stringResource(R.string.weight_ask_record)) } },
            dismissButton = {
                TextButton(onClick = {
                    weightAsk = false
                    a.overlay = Overlay.AddMenu
                }) { Text(stringResource(R.string.weight_ask_later)) }
            },
        )
    }
}

/** Date with arrows: yesterday's dinner can be added later. No going past today. */
@Composable
private fun DayHeader(a: MainActivity, streak: Int = 0) {
    val today = LocalDate.now().toEpochDay()
    val sv = java.util.Locale.getDefault().language == "sv"
    val hasUnreadNews = a.whatsNewSeenVersion != WhatsNewData.CURRENT_VERSION
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(onClick = { a.day-- }, modifier = Modifier.size(36.dp)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.day_prev)) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (a.day == today) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(dayTitle(a.day), style = MaterialTheme.typography.titleMedium)
                    if (streak >= 1) {
                        Text(
                            "🔥$streak",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            } else {
                // Not today: a bright badge, otherwise food quietly lands on the old day.
                // Tapping it goes back to today.
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(CalColors.Warn)
                        .clickable { a.day = today }.padding(start = 12.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(dayTitle(a.day), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.Black)
                    Spacer(Modifier.size(6.dp))
                    Icon(Icons.Filled.Refresh, stringResource(R.string.back_to_today), tint = Color.Black, modifier = Modifier.size(16.dp))
                }
            }
        }
        IconButton(onClick = { a.day++ }, enabled = a.day < today, modifier = Modifier.size(36.dp)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.day_next))
        }
        if (a.catSoundsButton) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { a.showCatChoir = true }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Text("🐱🎵", style = MaterialTheme.typography.labelSmall)
            }
        }
        // What's new button with unread dot (matching WHATS-NEW-CLONE-SPEC.md)
        Box(
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable { a.showWhatsNew = true }
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (sv) "Nytt" else "New", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                if (hasUnreadNews) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(Color(0xFFFF3B6B)))
                }
            }
        }
        val curStyle = LocalAppThemeStyle.current
        val haptic = LocalHapticFeedback.current
        Box(
            Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(50))
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(curStyle.glowSecondary, curStyle.glowPrimary)))
                .glow(curStyle.glowPrimary, radius = 14.dp, secondary = curStyle.glowSecondary)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val next = a.themeStyle.next()
                    a.themeStyle = next
                    a.prefs.themeStyle = next.key
                },
        )
    }
}

/** "Today", "Yesterday" or a date. inline - inside a phrase, so the word goes lowercase. */
@Composable
fun dayTitle(day: Long, inline: Boolean = false): String {
    val today = LocalDate.now().toEpochDay()
    val date = LocalDate.ofEpochDay(day)
    val word = when (day) {
        today -> stringResource(R.string.today)
        today - 1 -> stringResource(R.string.yesterday)
        else -> return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }
    return if (inline) word.replaceFirstChar { it.lowercase() } else word
}

/** Animated calorie ring with 4 macro bars (Protein, Carbs, Fat, Sugar). */
@Composable
private fun Summary(eaten: Nutrients, target: Target?, sugarMissing: Int = 0, sugarGoalG: Int = 90) {
    val colors = MaterialTheme.colorScheme
    val appStyle = LocalAppThemeStyle.current
    val over = target != null && eaten.kcal > target.kcal
    val ring = if (over) CalColors.Over else appStyle.glowPrimary
    val rawShare = if (target == null || target.kcal <= 0) 0f else (eaten.kcal / target.kcal).toFloat().coerceIn(0f, 1f)
    val share by androidx.compose.animation.core.animateFloatAsState(
        targetValue = rawShare,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f),
        label = "kcalRing",
    )
    val macros = remember(target) { target?.let { com.appfitness.android.logic.Daily.macros(it.kcal, it.proteinG) } }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
            val track = colors.surfaceVariant
            Canvas(Modifier.size(180.dp)) {
                val w = 16.dp.toPx()
                val tl = Offset(w / 2, w / 2)
                val sz = Size(size.width - w, size.height - w)
                drawArc(track, 0f, 360f, false, tl, sz, style = Stroke(w))
                if (share > 0f) {
                    drawArc(ring.copy(alpha = 0.18f), -90f, 360f * share, false, tl, sz, style = Stroke(w + 8.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(ring, -90f, 360f * share, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (target != null) {
                    val left = target.kcal - eaten.kcal
                    Text(
                        kotlin.math.abs(left).kcalText(),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (over) CalColors.Over else colors.onSurface,
                    )
                    Text(
                        stringResource(if (over) R.string.kcal_over else R.string.kcal_left),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                } else {
                    Text(eaten.kcal.kcalText(), fontSize = 44.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.kcal_unit), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
        }
        if (target != null) {
            Text(
                stringResource(R.string.eaten_of, eaten.kcal.kcalText(), target.kcal),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MacroBar(stringResource(R.string.protein), eaten.protein, macros?.proteinG ?: target?.proteinG, CalColors.Protein, Modifier.weight(1f))
            MacroBar(stringResource(R.string.carbs), eaten.carbs, macros?.carbsG, CalColors.Carbs, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MacroBar(stringResource(R.string.fat), eaten.fat, macros?.fatG, CalColors.Fat, Modifier.weight(1f))
            val sugarVal = eaten.sugar ?: 0.0
            val sugarPrefix = if (sugarMissing > 0) "≥ " else ""
            MacroBar(
                label = stringResource(R.string.sugar),
                grams = sugarVal,
                goal = sugarGoalG,
                color = Pink,
                modifier = Modifier.weight(1f),
                prefix = sugarPrefix,
            )
        }
    }
}

@Composable
private fun MacroBar(
    label: String,
    grams: Double,
    goal: Int?,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
    prefix: String = "",
) {
    val rawProg = if (goal != null && goal > 0) (grams / goal).toFloat().coerceIn(0f, 1f) else if (grams > 0) 1f else 0f
    val prog by androidx.compose.animation.core.animateFloatAsState(
        targetValue = rawProg,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f),
        label = label,
    )
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            prefix + if (goal != null) stringResource(R.string.grams_of, grams.roundToInt(), goal) else stringResource(R.string.grams_n, grams.roundToInt()),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        LinearProgressIndicator(
            progress = { prog },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            drawStopIndicator = {},
        )
    }
}

@Composable
internal fun MealCard(a: MainActivity, meal: Meal, list: List<Entry>, photoMap: Map<String, ByteArray> = emptyMap()) {
    val sum = list.map { it.nutrients }.sum()
    val hue = CalColors.meal(meal)
    // A light tint of the meal hue: the cards stop merging into one block.
    val tint = hue.copy(alpha = 0.12f).compositeOver(MaterialTheme.colorScheme.surfaceContainerHighest)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = tint)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(hue))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(meal.label), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.kcal_n, sum.kcal.kcalText()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { a.overlay = Overlay.AddMenu }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_food), modifier = Modifier.size(18.dp))
                }
            }
            list.forEachIndexed { i, e ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val thumbBytes = photoMap[Keys.dish(e.name)]
                val thumbBmp = remember(thumbBytes) { thumbBytes?.let { Photo.thumbnail(it) } }
                Row(
                    Modifier.fillMaxWidth().clickable {
                        a.overlay = Overlay.Review(listOf(ReviewItem(e.toDraft())), Source.byKey(e.source), editing = e)
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (thumbBmp != null) {
                        Image(
                            bitmap = thumbBmp.asImageBitmap(),
                            contentDescription = e.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(e.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            stringResource(R.string.entry_line, e.grams.gramsText(), e.protein.roundToInt(), e.fat.roundToInt(), e.carbs.roundToInt()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(e.kcal.kcalText(), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * AI requests from the retry queue, for any day: waiting ones with the next try time,
 * answered ones to check and add, failed ones to retry or delete.
 */
@Composable
private fun PendingCard(a: MainActivity) {
    val ctx = LocalContext.current
    val list by remember { FoodDb.get(ctx).dao().pendingAll() }.collectAsState(emptyList())
    if (list.isEmpty()) return
    val fmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val zone = remember { ZoneId.systemDefault() }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(stringResource(R.string.pending_title), style = MaterialTheme.typography.titleSmall)
            list.forEachIndexed { i, p ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val title = p.text.ifBlank { stringResource(R.string.way_photo) }
                val (status, color) = when (p.state) {
                    Pending.READY -> stringResource(R.string.pending_ready) to MaterialTheme.colorScheme.primary
                    Pending.SENDING -> stringResource(R.string.pending_sending) to MaterialTheme.colorScheme.primary
                    Pending.FAILED -> stringResource(R.string.failed_title) to CalColors.Warn
                    // A past time means the try is held back (Doze, no network), not that it is late.
                    else -> (if (p.nextTry <= System.currentTimeMillis()) stringResource(R.string.pending_soon)
                        else stringResource(R.string.pending_at, Instant.ofEpochMilli(p.nextTry).atZone(zone).format(fmt))) to
                        MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column(
                    Modifier.fillMaxWidth().clickable(enabled = p.state != Pending.SENDING) {
                        if (p.state == Pending.READY) a.openPendingReview(p) else a.overlay = Overlay.Queued(p.id)
                    }.padding(vertical = 8.dp)
                ) {
                    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(status, style = MaterialTheme.typography.bodySmall, color = color)
                }
            }
        }
    }
}

/** Glowing water card with quick +250/+500 ml and Undo. */
@Composable
private fun WaterCard(a: MainActivity, weightKg: Double?) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val tracker = remember { FoodDb.get(ctx).tracker() }
    val logs by remember(a.day) { tracker.water(a.day) }.collectAsState(emptyList())
    val totalMl = logs.sumOf { it.ml }
    val goalMl = a.prefs.waterGoalMl.takeIf { it > 0 } ?: com.appfitness.android.logic.Daily.waterGoalMl(weightKg ?: 70.0)
    val frac = (totalMl.toFloat() / goalMl.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animFrac by androidx.compose.animation.core.animateFloatAsState(
        targetValue = frac,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f),
        label = "water",
    )
    val sv = java.util.Locale.getDefault().language == "sv"
    val appStyle = LocalAppThemeStyle.current
    val goalReached = totalMl >= goalMl && goalMl > 0
    val haptic = LocalHapticFeedback.current
    var customMl by remember { mutableStateOf(a.prefs.customWaterMl) }
    var bottleDialog by remember { mutableStateOf(false) }

    fun addDrink(ml: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val crossing = totalMl < goalMl && totalMl + ml >= goalMl
        scope.launch {
            tracker.addWater(com.appfitness.android.data.WaterLog(ts = System.currentTimeMillis(), day = a.day, ml = ml))
            com.appfitness.android.widget.AppFitnessWidgetProvider.refreshAll(ctx)
        }
        if (crossing) {
            a.playMeow()
            android.widget.Toast.makeText(ctx, if (sv) "🎉 Vattenmålet nått!" else "🎉 Daily water goal reached!", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    Card(Modifier.fillMaxWidth().glow(appStyle.glowSecondary, secondary = appStyle.glowPrimary)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.water), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (goalReached) {
                    Text(
                        if (sv) "✨ Mål nått!" else "✨ Goal!",
                        style = MaterialTheme.typography.labelSmall,
                        color = CalColors.Carbs,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
                Text("$totalMl / $goalMl ml", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
            LinearProgressIndicator(
                progress = { animFrac },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = if (goalReached) CalColors.Carbs else appStyle.glowSecondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(onClick = { addDrink(250) }) { Text("+250", maxLines = 1) }
                OutlinedButton(onClick = { addDrink(500) }) { Text("+500", maxLines = 1) }
                if (customMl > 0) {
                    OutlinedButton(onClick = { addDrink(customMl) }) { Text("+$customMl", maxLines = 1) }
                }
                TextButton(onClick = { bottleDialog = true }) {
                    Text(if (customMl > 0) "🍼" else (if (sv) "+ Flaska" else "+ Bottle"), maxLines = 1)
                }
                if (logs.isNotEmpty()) {
                    TextButton(onClick = {
                        scope.launch {
                            tracker.deleteWater(logs.last())
                            com.appfitness.android.widget.AppFitnessWidgetProvider.refreshAll(ctx)
                        }
                    }) { Text(if (sv) "Ångra" else "Undo", maxLines = 1) }
                }
            }
        }
    }

    if (bottleDialog) {
        var input by remember { mutableStateOf(if (customMl > 0) customMl.toString() else "750") }
        AlertDialog(
            onDismissRequest = { bottleDialog = false },
            title = { Text(if (sv) "Din vattenflaska (ml)" else "Your water bottle (ml)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(330, 600, 750, 1000).forEach { sz ->
                            FilterChip(
                                selected = input == sz.toString(),
                                onClick = { input = sz.toString() },
                                label = { Text("$sz", maxLines = 1) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("ml") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = input.toIntOrNull()?.coerceIn(50, 3000) ?: 0
                    customMl = v
                    a.prefs.customWaterMl = v
                    bottleDialog = false
                }) { Text(if (sv) "Spara" else "Save") }
            },
            dismissButton = {
                Row {
                    if (customMl > 0) {
                        TextButton(onClick = {
                            customMl = 0
                            a.prefs.customWaterMl = 0
                            bottleDialog = false
                        }) { Text(if (sv) "Ta bort" else "Remove") }
                    }
                    TextButton(onClick = { bottleDialog = false }) { Text(if (sv) "Avbryt" else "Cancel") }
                }
            },
        )
    }
}

/** Daily mood & stress check-in card (1-5). */
@Composable
private fun MoodCard(a: MainActivity) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val tracker = remember { FoodDb.get(ctx).tracker() }
    val list by remember(a.day) { tracker.moods(a.day, a.day) }.collectAsState(emptyList())
    val cur = list.firstOrNull()
    val sv = java.util.Locale.getDefault().language == "sv"
    var mood by remember(a.day, cur) { mutableStateOf(cur?.mood ?: 3) }
    var stress by remember(a.day, cur) { mutableStateOf(cur?.stress ?: 2) }
    val appStyle = LocalAppThemeStyle.current
    Card(Modifier.fillMaxWidth().glow(appStyle.glowPrimary, secondary = appStyle.glowSecondary)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (sv) "Humör & Stress" else "Mood & Stress", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (cur != null) Text("${cur.mood}/5 · ${cur.stress}/5", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(if (sv) "Humör" else "Mood", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                (1..5).forEach { n ->
                    FilterChip(selected = mood == n, onClick = { mood = n }, label = { Text("$n") })
                }
            }
            Text(if (sv) "Stress" else "Stress", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                (1..5).forEach { n ->
                    FilterChip(selected = stress == n, onClick = { stress = n }, label = { Text("$n") })
                }
            }
            OutlinedButton(onClick = {
                scope.launch { tracker.putMood(com.appfitness.android.data.MoodLog(a.day, System.currentTimeMillis(), mood, stress, cur?.note)) }
            }) { Text(if (sv) "Spara" else "Save") }
        }
    }
}

/** Mode name for a walk or workout. */
@Composable
fun modeLabel(mode: String) = stringResource(if (mode == Burn.TRAINING) R.string.mode_training else R.string.mode_walk)

/**
 * Walks and workouts of the selected day from Health Connect. Shown for information: the burned
 * kcal reach the target through the two-week average, not by adding to today.
 */
@Composable
private fun ActivityCard(a: MainActivity, weightKg: Double?) {
    if (!a.activityData.usable) return
    val body = remember(weightKg, a.profileVersion) { a.body(weightKg) } ?: return
    val zone = remember { ZoneId.systemDefault() }
    val sessions = remember(a.activityData, a.day, body) {
        Burn.sessions(a.activityData.minutes.filter { Burn.day(it.minute, zone) == a.day }, body)
    }
    if (sessions.isEmpty()) return
    val fmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
    fun hm(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).format(fmt)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.activity), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.kcal_n, sessions.sumOf { it.kcal }.kcalText()), style = MaterialTheme.typography.titleSmall)
            }
            sessions.forEachIndexed { i, s ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        // In the automatic mode a day may come from either source: say which.
                        Text(
                            if (s.origin == ActivitySource.HEALTH_CONNECT) stringResource(R.string.session_from_hc, modeLabel(s.mode))
                            else modeLabel(s.mode),
                        )
                        Text(
                            if (s.avgBpm > 0) stringResource(R.string.session_line, hm(s.start), hm(s.end), s.minutes, s.avgBpm)
                            else stringResource(R.string.session_line_no_hr, hm(s.start), hm(s.end), s.minutes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(s.kcal.kcalText(), style = MaterialTheme.typography.bodyLarge)
                }
            }
            Text(
                stringResource(R.string.activity_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WeightCard(last: WeightMark?, day: Long, onRecord: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.weight_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    if (last == null) stringResource(R.string.weight_none)
                    else stringResource(R.string.weight_last, last.kg.gramsText(), dayTitle(last.day, inline = true)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Weight goes to the selected day, so a missed morning can be filled in.
            OutlinedButton(onClick = onRecord) {
                Text(stringResource(if (last?.day == day) R.string.weight_fix else R.string.weight_record))
            }
        }
    }
}

@Composable
private fun WeightDialog(a: MainActivity, last: Double?, onSaved: () -> Unit = {}, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(last?.gramsText() ?: "") }
    val kg = parseNumber(text)?.takeIf { it in 30.0..300.0 }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.weight_on, dayTitle(a.day))) },
        text = {
            OutlinedTextField(
                text, { text = it },
                label = { Text(stringResource(R.string.weight_kg)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = {
            TextButton(enabled = kg != null, onClick = {
                val day = a.day
                scope.launch {
                    FoodDb.get(ctx).dao().putWeight(WeightMark(day, kg!!))
                    // The target depends on weight.
                    a.profileVersion++
                }
                onSaved()
                onClose()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Number from a text field: comma and dot both work. */
fun parseNumber(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

/** Caption under the target: what limits it. */
@Composable
fun limitText(t: Target): String? = when (t.limit) {
    Limit.NONE -> null
    Limit.FLOOR -> stringResource(R.string.limit_floor)
    Limit.RATE -> stringResource(R.string.limit_rate)
    Limit.UNDERWEIGHT -> stringResource(R.string.limit_underweight)
    Limit.GOAL_REACHED -> stringResource(R.string.limit_goal)
}
