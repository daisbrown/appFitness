package com.appfitness.android.logic

import com.appfitness.android.data.DayTarget
import com.appfitness.android.data.Dish
import com.appfitness.android.data.Entry
import com.appfitness.android.data.MealPlan
import com.appfitness.android.data.MoodLog
import com.appfitness.android.data.UserMachine
import com.appfitness.android.data.WaterLog
import com.appfitness.android.data.WeightMark
import com.appfitness.android.data.WorkoutLog
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Base64
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Profile and goal settings as stored in Prefs (keys of Sex, Activity, Pace). Only what the
 * user entered: the API key, the AI spending counter and the app language stay out.
 */
data class ProfileData(
    val sex: String?,
    val birthDay: Long?,
    val heightCm: Int,
    val activity: String,
    val pace: String,
    val useHealthConnect: Boolean,
    val activityFromWeight: Boolean,
    val goalKg: Double,
    val customKcal: Int,
    val goalSeen: Boolean,
    val disclaimerAccepted: Boolean,
    val theme: String,
) {
    /** Nothing entered yet: a fresh install, so an import may fill it in even when adding. */
    val isEmpty: Boolean get() = sex == null && birthDay == null && heightCm == 0
}

data class BackupData(
    val exported: Long,
    val profile: ProfileData?,
    val entries: List<Entry>,
    val weights: List<WeightMark>,
    val dishes: List<Dish>,
    /** Target of each past day (format 2); without it old days are measured against today's. */
    val targets: List<DayTarget> = emptyList(),
    /** Dish thumbnails by dish id (format 3). */
    val photos: Map<String, ByteArray> = emptyMap(),
    /** Tracker tables (format 4). */
    val waterLogs: List<WaterLog> = emptyList(),
    val workoutLogs: List<WorkoutLog> = emptyList(),
    val userMachines: List<UserMachine> = emptyList(),
    val moodLogs: List<MoodLog> = emptyList(),
    val mealPlans: List<MealPlan> = emptyList(),
)

enum class BackupError {
    /** Not JSON or not our file. */
    NOT_BACKUP,
    /** Written by a newer app version with a format this one does not know. */
    TOO_NEW,
}

class BackupException(val error: BackupError, message: String? = null, cause: Throwable? = null) : Exception(message, cause)

/** What adding a backup to the existing data changes: only the new records. */
data class BackupMerge(
    val entries: List<Entry>,
    val weights: List<WeightMark>,
    /** New dishes and existing ones that gain the favorite mark or a barcode. */
    val dishes: List<Dish>,
    val targets: List<DayTarget>,
    val skippedEntries: Int,
    /** Thumbnails of new dishes and of existing ones that have none. */
    val photos: Map<String, ByteArray> = emptyMap(),
    val waterLogs: List<WaterLog> = emptyList(),
    val workoutLogs: List<WorkoutLog> = emptyList(),
    val userMachines: List<UserMachine> = emptyList(),
    val moodLogs: List<MoodLog> = emptyList(),
    val mealPlans: List<MealPlan> = emptyList(),
)

/**
 * Backup file of the diary: JSON with dates as ISO strings, so it stays readable and does not
 * depend on the database layout. Values of an entry are for the whole portion, of a dish per
 * 100 g, as in the database. Parsing is strict about the file kind and tolerant about details:
 * a broken record is skipped, not the whole file.
 */
object Backup {
    const val APP = "calorie"
    const val FORMAT = 4
    /** Byte order mark: Excel needs it to read UTF-8, and a file edited on Windows may start with it. */
    private const val BOM = 0xFEFF.toChar()

    fun toJson(d: BackupData): String {
        val root = JSONObject()
            .put("app", APP)
            .put("format", FORMAT)
            .put("exported", d.exported)
        d.profile?.let { p ->
            root.put(
                "profile",
                JSONObject()
                    .put("sex", p.sex ?: JSONObject.NULL)
                    .put("birthDate", p.birthDay?.let { LocalDate.ofEpochDay(it).toString() } ?: JSONObject.NULL)
                    .put("heightCm", p.heightCm)
                    .put("activity", p.activity)
                    .put("pace", p.pace)
                    .put("useHealthConnect", p.useHealthConnect)
                    .put("activityFromWeight", p.activityFromWeight)
                    .put("goalKg", p.goalKg)
                    .put("customKcal", p.customKcal)
                    .put("goalSeen", p.goalSeen)
                    .put("disclaimerAccepted", p.disclaimerAccepted)
                    .put("theme", p.theme)
            )
        }
        root.put("entries", JSONArray(d.entries.map { e ->
            JSONObject()
                .put("date", LocalDate.ofEpochDay(e.day).toString())
                .put("ts", e.ts)
                .put("meal", e.meal)
                .put("name", e.name)
                .put("grams", e.grams)
                .put("kcal", e.kcal)
                .put("protein", e.protein)
                .put("fat", e.fat)
                .put("carbs", e.carbs)
                .put("source", e.source)
                .apply { e.sugar?.let { put("sugar", it) } }
        }))
        root.put("weights", JSONArray(d.weights.map { w ->
            JSONObject().put("date", LocalDate.ofEpochDay(w.day).toString()).put("kg", w.kg)
        }))
        root.put("dishes", JSONArray(d.dishes.map { x ->
            JSONObject()
                .put("name", x.name)
                .put("kcal100", x.kcal)
                .put("protein100", x.protein)
                .put("fat100", x.fat)
                .put("carbs100", x.carbs)
                .put("lastGrams", x.lastGrams)
                .put("uses", x.uses)
                .put("lastUsed", x.lastUsed)
                .put("favorite", x.favorite)
                .apply {
                    x.sugar?.let { put("sugar100", it) }
                    x.barcode?.let { put("barcode", it) }
                    d.photos[x.id]?.let { put("photo", Base64.getEncoder().encodeToString(it)) }
                }
        }))
        root.put("targets", JSONArray(d.targets.map { t ->
            JSONObject()
                .put("date", LocalDate.ofEpochDay(t.day).toString())
                .put("kcal", t.kcal)
                .put("proteinG", t.proteinG)
                .put("fatG", t.fatG)
                .put("carbsG", t.carbsG)
                .put("waterMl", t.waterMl)
        }))
        root.put("waterLogs", JSONArray(d.waterLogs.map { w ->
            JSONObject().put("date", LocalDate.ofEpochDay(w.day).toString()).put("ts", w.ts).put("ml", w.ml)
        }))
        root.put("workoutLogs", JSONArray(d.workoutLogs.map { w ->
            JSONObject()
                .put("date", LocalDate.ofEpochDay(w.day).toString())
                .put("ts", w.ts)
                .put("exerciseId", w.exerciseId)
                .put("name", w.name)
                .put("category", w.category)
                .put("durationMin", w.durationMin)
                .put("intensity", w.intensity)
                .put("bodyKg", w.bodyKg)
                .put("kcal", w.kcal)
                .put("kcalEdited", w.kcalEdited)
                .apply {
                    w.mode?.let { put("mode", it) }
                    w.speedKmh?.let { put("speedKmh", it) }
                    w.inclinePct?.let { put("inclinePct", it) }
                    w.sets?.let { put("sets", it) }
                    w.reps?.let { put("reps", it) }
                    w.loadKg?.let { put("loadKg", it) }
                }
        }))
        root.put("userMachines", JSONArray(d.userMachines.map { m ->
            JSONObject()
                .put("exerciseId", m.exerciseId)
                .put("bookmarked", m.bookmarked)
                .apply {
                    m.note?.let { put("note", it) }
                    m.lastUsed?.let { put("lastUsed", it) }
                }
        }))
        root.put("moodLogs", JSONArray(d.moodLogs.map { m ->
            JSONObject()
                .put("date", LocalDate.ofEpochDay(m.day).toString())
                .put("ts", m.ts)
                .put("mood", m.mood)
                .put("stress", m.stress)
                .apply { m.note?.let { put("note", it) } }
        }))
        root.put("mealPlans", JSONArray(d.mealPlans.map { p ->
            JSONObject()
                .put("createdAt", p.createdAt)
                .put("inputHash", p.inputHash)
                .put("json", p.json)
        }))
        return root.toString(1)
    }

    fun parse(json: String): BackupData {
        val root = try {
            JSONObject(json.trimStart(BOM))
        } catch (e: JSONException) {
            throw BackupException(BackupError.NOT_BACKUP, e.message, e)
        }
        if (root.optString("app") != APP) throw BackupException(BackupError.NOT_BACKUP, "app")
        val format = root.optInt("format", 0)
        if (format < 1) throw BackupException(BackupError.NOT_BACKUP, "format")
        if (format > FORMAT) throw BackupException(BackupError.TOO_NEW, "format $format")

        val entries = objects(root, "entries").mapNotNull { o ->
            val day = date(o, "date") ?: return@mapNotNull null
            val name = o.optString("name").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val grams = num(o, "grams")?.takeIf { it > 0 } ?: return@mapNotNull null
            val kcal = num(o, "kcal") ?: return@mapNotNull null
            Entry(
                id = 0,
                ts = o.optLong("ts", 0),
                day = day,
                meal = o.optString("meal"),
                name = name,
                grams = grams,
                kcal = kcal,
                protein = num(o, "protein") ?: 0.0,
                fat = num(o, "fat") ?: 0.0,
                carbs = num(o, "carbs") ?: 0.0,
                source = o.optString("source"),
                sugar = if (o.has("sugar") && !o.isNull("sugar")) num(o, "sugar") else null,
            )
        }
        val weights = objects(root, "weights").mapNotNull { o ->
            val day = date(o, "date") ?: return@mapNotNull null
            val kg = num(o, "kg")?.takeIf { it > 0 } ?: return@mapNotNull null
            WeightMark(day, kg)
        }.distinctBy { it.day }
        val photos = HashMap<String, ByteArray>()
        val dishes = objects(root, "dishes").mapNotNull { o ->
            val name = o.optString("name").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val kcal = num(o, "kcal100") ?: return@mapNotNull null
            val id = Keys.dish(name)
            // A broken picture costs only the picture.
            o.optString("photo").takeIf { it.isNotEmpty() && id !in photos }?.let { b64 ->
                runCatching { Base64.getDecoder().decode(b64) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { photos[id] = it }
            }
            Dish(
                id = id,
                name = name,
                kcal = kcal,
                protein = num(o, "protein100") ?: 0.0,
                fat = num(o, "fat100") ?: 0.0,
                carbs = num(o, "carbs100") ?: 0.0,
                lastGrams = num(o, "lastGrams")?.takeIf { it > 0 } ?: 100.0,
                // Format 3 has prepared dishes that were never eaten; before it every dish was eaten.
                uses = o.optInt("uses", 1).coerceAtLeast(if (format >= 3) 0 else 1),
                lastUsed = o.optLong("lastUsed", 0),
                favorite = o.optBoolean("favorite", false),
                barcode = o.optString("barcode").trim().takeIf { it.isNotEmpty() && !o.isNull("barcode") },
                sugar = if (o.has("sugar100") && !o.isNull("sugar100")) num(o, "sugar100") else null,
            )
        }.distinctBy { it.id }
        val targets = objects(root, "targets").mapNotNull { o ->
            val day = date(o, "date") ?: return@mapNotNull null
            val kcal = o.optInt("kcal", 0).takeIf { it > 0 } ?: return@mapNotNull null
            DayTarget(
                day = day,
                kcal = kcal,
                proteinG = o.optInt("proteinG", 0).coerceAtLeast(0),
                fatG = o.optInt("fatG", 0).coerceAtLeast(0),
                carbsG = o.optInt("carbsG", 0).coerceAtLeast(0),
                waterMl = o.optInt("waterMl", 0).coerceAtLeast(0),
            )
        }.distinctBy { it.day }
        val waterLogs = objects(root, "waterLogs").mapNotNull { o ->
            val day = date(o, "date") ?: return@mapNotNull null
            val ml = o.optInt("ml", 0).takeIf { it > 0 } ?: return@mapNotNull null
            WaterLog(id = 0, ts = o.optLong("ts", 0), day = day, ml = ml)
        }
        val workoutLogs = objects(root, "workoutLogs").mapNotNull { o ->
            val day = date(o, "date") ?: return@mapNotNull null
            val exerciseId = o.optString("exerciseId").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val durationMin = o.optInt("durationMin", 0).takeIf { it > 0 } ?: return@mapNotNull null
            WorkoutLog(
                id = 0,
                ts = o.optLong("ts", 0),
                day = day,
                exerciseId = exerciseId,
                name = o.optString("name"),
                category = o.optString("category"),
                durationMin = durationMin,
                intensity = o.optString("intensity"),
                mode = o.optString("mode").takeIf { it.isNotEmpty() && !o.isNull("mode") },
                speedKmh = if (o.has("speedKmh") && !o.isNull("speedKmh")) num(o, "speedKmh") else null,
                inclinePct = if (o.has("inclinePct") && !o.isNull("inclinePct")) num(o, "inclinePct") else null,
                sets = if (o.has("sets") && !o.isNull("sets")) o.optInt("sets") else null,
                reps = if (o.has("reps") && !o.isNull("reps")) o.optInt("reps") else null,
                loadKg = if (o.has("loadKg") && !o.isNull("loadKg")) num(o, "loadKg") else null,
                bodyKg = num(o, "bodyKg") ?: 0.0,
                kcal = o.optInt("kcal", 0).coerceAtLeast(0),
                kcalEdited = o.optBoolean("kcalEdited", false),
            )
        }
        val userMachines = objects(root, "userMachines").mapNotNull { o ->
            val id = o.optString("exerciseId").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            UserMachine(
                exerciseId = id,
                bookmarked = o.optBoolean("bookmarked", false),
                note = o.optString("note").takeIf { it.isNotEmpty() && !o.isNull("note") },
                lastUsed = if (o.has("lastUsed") && !o.isNull("lastUsed")) o.optLong("lastUsed") else null,
            )
        }.distinctBy { it.exerciseId }
        val moodLogs = objects(root, "moodLogs").mapNotNull { o ->
            val day = date(o, "date") ?: return@mapNotNull null
            val mood = o.optInt("mood", 0).takeIf { it in 1..5 } ?: return@mapNotNull null
            val stress = o.optInt("stress", 0).takeIf { it in 1..5 } ?: return@mapNotNull null
            MoodLog(
                day = day,
                ts = o.optLong("ts", 0),
                mood = mood,
                stress = stress,
                note = o.optString("note").takeIf { it.isNotEmpty() && !o.isNull("note") },
            )
        }.distinctBy { it.day }
        val mealPlans = objects(root, "mealPlans").mapNotNull { o ->
            val hash = o.optString("inputHash").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val json = o.optString("json").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            MealPlan(id = 0, createdAt = o.optLong("createdAt", 0), inputHash = hash, json = json)
        }
        val profile = root.optJSONObject("profile")?.let { p ->
            ProfileData(
                sex = p.optString("sex").takeIf { it.isNotEmpty() && !p.isNull("sex") },
                birthDay = date(p, "birthDate"),
                heightCm = p.optInt("heightCm", 0).coerceAtLeast(0),
                activity = p.optString("activity"),
                pace = p.optString("pace"),
                useHealthConnect = p.optBoolean("useHealthConnect", false),
                activityFromWeight = p.optBoolean("activityFromWeight", true),
                goalKg = p.optDouble("goalKg", 0.0).takeIf { !it.isNaN() && it > 0 } ?: 0.0,
                customKcal = p.optInt("customKcal", 0).coerceAtLeast(0),
                goalSeen = p.optBoolean("goalSeen", false),
                disclaimerAccepted = p.optBoolean("disclaimerAccepted", false),
                theme = p.optString("theme"),
            )
        }
        return BackupData(root.optLong("exported", 0), profile, entries, weights, dishes, targets, photos, waterLogs, workoutLogs, userMachines, moodLogs, mealPlans)
    }

    /**
     * Records of the backup that are not there yet. An entry is the same when day, meal, name
     * and grams match; counted, so two identical yogurts in one meal both survive a merge.
     * Weight and target of an existing day and an existing dish are kept as they are (a dish
     * only gains the favorite mark, a barcode and a thumbnail it does not have).
     */
    fun merge(have: BackupData, add: BackupData): BackupMerge {
        val left = have.entries.groupingBy(::entryKey).eachCount().toMutableMap()
        val entries = add.entries.filter { e ->
            val k = entryKey(e)
            val n = left[k] ?: 0
            if (n > 0) left[k] = n - 1
            n == 0
        }
        val days = have.weights.map { it.day }.toSet()
        val targetDays = have.targets.map { it.day }.toSet()
        val dishes = have.dishes.associateBy { it.id }
        // A barcode already on one of our dishes stays there: adding must not change what is here.
        val ownBarcodes = have.dishes.mapNotNull { d -> d.barcode?.let { it to d.id } }.toMap()
        fun free(d: Dish): Dish = if (d.barcode != null && ownBarcodes[d.barcode].let { it != null && it != d.id }) d.copy(barcode = null) else d
        val waterKeys = have.waterLogs.map { it.ts to it.ml }.toSet()
        val workoutKeys = have.workoutLogs.map { it.ts to it.exerciseId }.toSet()
        val machineIds = have.userMachines.map { it.exerciseId }.toSet()
        val moodDays = have.moodLogs.map { it.day }.toSet()
        val planKeys = have.mealPlans.map { it.createdAt to it.inputHash }.toSet()
        return BackupMerge(
            entries = entries,
            weights = add.weights.filter { it.day !in days },
            dishes = add.dishes.map(::free).mapNotNull { d ->
                val old = dishes[d.id] ?: return@mapNotNull d
                old.copy(favorite = old.favorite || d.favorite, barcode = old.barcode ?: d.barcode).takeIf { it != old }
            },
            targets = add.targets.filter { it.day !in targetDays },
            skippedEntries = add.entries.size - entries.size,
            photos = add.photos.filterKeys { it !in have.photos && add.dishes.any { d -> d.id == it } },
            waterLogs = add.waterLogs.filter { (it.ts to it.ml) !in waterKeys },
            workoutLogs = add.workoutLogs.filter { (it.ts to it.exerciseId) !in workoutKeys },
            userMachines = add.userMachines.filter { it.exerciseId !in machineIds },
            moodLogs = add.moodLogs.filter { it.day !in moodDays },
            mealPlans = add.mealPlans.filter { (it.createdAt to it.inputHash) !in planKeys },
        )
    }

    private fun entryKey(e: Entry) = "${e.day}|${e.meal}|${Keys.dish(e.name)}|${(e.grams * 10).roundToLong()}"

    /**
     * Diary as CSV for spreadsheets: comma separated, dot decimals, UTF-8 with a BOM (without it
     * Excel reads Cyrillic as garbage). mealName - the meal key in the app language.
     */
    fun csv(entries: List<Entry>, mealName: (String) -> String): String {
        val sb = StringBuilder().append(BOM)
        sb.append("date,meal,name,grams,kcal,protein,fat,carbs,source\r\n")
        entries.sortedWith(compareBy({ it.day }, { it.ts })).forEach { e ->
            listOf(
                LocalDate.ofEpochDay(e.day).toString(), csvField(mealName(e.meal)), csvField(e.name),
                dec(e.grams), dec(e.kcal), dec(e.protein), dec(e.fat), dec(e.carbs), e.source,
            ).joinTo(sb, ",")
            sb.append("\r\n")
        }
        return sb.toString()
    }

    /** RFC 4180: a field with a comma, quote or line break goes in quotes, quotes doubled. */
    fun csvField(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    private fun dec(v: Double): String = String.format(Locale.US, "%.1f", v).removeSuffix(".0")

    private fun objects(root: JSONObject, key: String): List<JSONObject> {
        val arr = root.optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    private fun date(o: JSONObject, key: String): Long? = try {
        if (o.isNull(key)) null else LocalDate.parse(o.optString(key)).toEpochDay()
    } catch (e: DateTimeParseException) {
        null
    }

    private fun num(o: JSONObject, key: String): Double? = o.optDouble(key, Double.NaN).takeIf { !it.isNaN() && it >= 0 }
}
