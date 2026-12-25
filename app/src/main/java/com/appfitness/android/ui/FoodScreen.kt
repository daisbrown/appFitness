package com.appfitness.android.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.appfitness.android.R
import com.appfitness.android.ai.MealPlanService
import com.appfitness.android.data.Dish
import com.appfitness.android.data.FoodDb
import com.appfitness.android.data.Meal
import com.appfitness.android.data.Source
import com.appfitness.android.logic.Daily
import com.appfitness.android.logic.DishSearch
import com.appfitness.android.logic.FoodDraft
import com.appfitness.android.logic.Nutrients
import com.appfitness.android.logic.gramsText
import com.appfitness.android.logic.kcalText
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

/**
 * Dedicated Food tab: search My Dishes (favorites first, thumbnails, zero API calls to re-log),
 * quick capture buttons (Photo, Text, Barcode, Meal Suggestions), and today's meal log.
 */
@Composable
fun FoodScreen(a: MainActivity) {
    val ctx = LocalContext.current
    val dao = remember { FoodDb.get(ctx).dao() }
    val dishes by remember { dao.dishes() }.collectAsState(emptyList())
    val photos by remember { dao.dishPhotos() }.collectAsState(emptyList())
    val photoMap = remember(photos) { photos.associate { it.id to it.jpeg } }
    val entries by remember(a.day) { dao.entries(a.day) }.collectAsState(emptyList())
    val lastWeight by remember { dao.lastWeight() }.collectAsState(null)
    val sv = Locale.getDefault().language == "sv"

    var query by remember { mutableStateOf("") }
    var showMealPlan by remember { mutableStateOf(false) }

    val filtered = remember(dishes, query) {
        if (query.isBlank()) dishes.take(20) else DishSearch.filter(dishes, query) { it.name }.take(30)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.tab_food), style = MaterialTheme.typography.titleLarge)

        // Quick-add actions
        val appStyle = LocalAppThemeStyle.current
        Card(Modifier.fillMaxWidth().glow(appStyle.glowPrimary, secondary = appStyle.glowSecondary)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FitRow { style ->
                    OutlinedButton(onClick = { a.takePhoto() }) { Text(stringResource(R.string.way_photo), maxLines = 1, style = style) }
                    OutlinedButton(onClick = { a.overlay = Overlay.TextInput() }) { Text(stringResource(R.string.way_text), maxLines = 1, style = style) }
                    OutlinedButton(onClick = { a.scanBarcode() }) { Text(stringResource(R.string.way_barcode), maxLines = 1, style = style) }
                }
                FitRow { style ->
                    OutlinedButton(onClick = { a.overlay = Overlay.Manual() }) { Text(stringResource(R.string.way_manual), maxLines = 1, style = style) }
                    Button(onClick = { showMealPlan = true }) {
                        Text(if (sv) "Måltidsförslag (AI)" else "Meal plan (AI)", maxLines = 1, style = style)
                    }
                }
            }
        }

        // My Dishes (zero API cost reuse)
        Card(Modifier.fillMaxWidth().glow(appStyle.glowSecondary, secondary = appStyle.glowPrimary)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.my_dishes), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    FoodSniffingCat(enabled = a.catEasterEgg, searching = query.isNotBlank())
                    TextButton(onClick = { a.openLibrary() }) { Text(stringResource(R.string.dishes_all)) }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.dishes_search)) },
                )
                if (filtered.isEmpty()) {
                    Text(
                        stringResource(if (query.isBlank()) R.string.library_empty else R.string.dishes_not_found),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    filtered.forEachIndexed { i, d ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DishQuickRow(d, photoMap[d.id]) {
                            a.overlay = Overlay.Review(listOf(ReviewItem(d.toDraft())), Source.MANUAL)
                        }
                    }
                }
            }
        }

        // Today's meals
        Meal.entries.forEach { meal ->
            val list = entries.filter { Meal.byKey(it.meal) == meal }
            if (list.isNotEmpty()) MealCard(a, meal, list)
        }
    }

    if (showMealPlan) {
        MealPlanDialog(a = a, weightKg = lastWeight?.kg, onDismiss = { showMealPlan = false })
    }
}

@Composable
private fun DishQuickRow(d: Dish, thumb: ByteArray?, onClick: () -> Unit) {
    val bmp = remember(thumb) { thumb?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() } }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = d.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
            )
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (d.favorite) Icon(Icons.Filled.Star, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                stringResource(R.string.recent_line, d.lastGrams.gramsText(), (d.kcal * d.lastGrams / 100.0).kcalText()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MealPlanDialog(a: MainActivity, weightKg: Double?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sv = Locale.getDefault().language == "sv"
    val langName = if (sv) "Swedish" else "English"
    var diet by remember { mutableStateOf(a.prefs.diet) }
    var allergies by remember { mutableStateOf(a.prefs.allergies) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var planJson by remember { mutableStateOf<String?>(null) }
    var savedMsg by remember { mutableStateOf<String?>(null) }

    val target = remember(weightKg, a.profileVersion) { a.target(weightKg) }
    val kcal = target?.kcal ?: 1800
    val macros = Daily.macros(kcal, target?.proteinG ?: 110)

    fun load(forceNew: Boolean) {
        a.prefs.diet = diet.trim()
        a.prefs.allergies = allergies.trim()
        loading = true
        error = null
        savedMsg = null
        scope.launch {
            try {
                planJson = MealPlanService.getOrGenerate(
                    ctx, langName, diet, allergies,
                    kcal, macros.proteinG, macros.carbsG, macros.fatG, forceNew = forceNew,
                )
            } catch (e: Exception) {
                error = e.message ?: e.javaClass.simpleName
            } finally {
                loading = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (sv) "Måltidsförslag" else "Meal Suggestions") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (sv) "Kontrollera ingredienser. AI kan ha fel." else "Check ingredients. AI can be wrong.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CalColors.Warn,
                )
                OutlinedTextField(
                    value = diet,
                    onValueChange = { diet = it },
                    label = { Text(if (sv) "Kost (t.ex. vegetarisk, hög protein)" else "Diet (e.g. high protein)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = allergies,
                    onValueChange = { allergies = it },
                    label = { Text(if (sv) "Allergier (t.ex. nötter, laktos)" else "Allergies (e.g. nuts, dairy)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FitRow { style ->
                    Button(enabled = !loading, onClick = { load(forceNew = false) }) {
                        Text(if (sv) "Visa / Hämta plan" else "Show / Get plan", maxLines = 1, style = style)
                    }
                    if (planJson != null) {
                        OutlinedButton(enabled = !loading, onClick = { load(forceNew = true) }) {
                            Text(if (sv) "Ny plan" else "New plan", maxLines = 1, style = style)
                        }
                    }
                }
                if (loading) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CalColors.Over) }
                savedMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }

                planJson?.let { raw ->
                    val meals = remember(raw) {
                        runCatching { JSONObject(raw).optJSONArray("meals") }.getOrNull()
                    }
                    if (meals != null) {
                        for (i in 0 until meals.length()) {
                            val m = meals.optJSONObject(i) ?: continue
                            val type = m.optString("type")
                            val name = m.optString("name")
                            val items = m.optJSONArray("items")
                            Card(Modifier.fillMaxWidth().glow(Cyan, radius = 12.dp)) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("$type: $name", style = MaterialTheme.typography.titleSmall)
                                    val drafts = mutableListOf<FoodDraft>()
                                    if (items != null) {
                                        for (j in 0 until items.length()) {
                                            val itObj = items.optJSONObject(j) ?: continue
                                            val iName = itObj.optString("name")
                                            val g = itObj.optDouble("grams", 100.0)
                                            val k = itObj.optDouble("kcal", 0.0)
                                            val p = itObj.optDouble("protein_g", 0.0)
                                            val f = itObj.optDouble("fat_g", 0.0)
                                            val c = itObj.optDouble("carbs_g", 0.0)
                                            val s = if (itObj.has("sugar_g") && !itObj.isNull("sugar_g")) itObj.optDouble("sugar_g") else null
                                            drafts += FoodDraft.fromPortion(iName, g, Nutrients(k, p, f, c, s))
                                            Text("• $iName (${g.gramsText()} g · ${k.kcalText()} kcal)", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    if (drafts.isNotEmpty()) {
                                        TextButton(onClick = {
                                            scope.launch {
                                                FoodDb.get(ctx).dao().prepareDishes(drafts, System.currentTimeMillis())
                                                savedMsg = if (sv) "Sparat i Mina rätter!" else "Saved to My dishes!"
                                            }
                                        }) {
                                            Text(if (sv) "Spara i Mina rätter" else "Save to My dishes")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (sv) "Stäng" else "Close") }
        },
    )
}
