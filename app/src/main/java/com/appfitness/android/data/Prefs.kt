package com.appfitness.android.data

import android.content.Context
import com.appfitness.android.logic.Activity
import com.appfitness.android.logic.ActivitySource
import com.appfitness.android.logic.CookedGuess
import com.appfitness.android.logic.Pace
import com.appfitness.android.logic.Pricing
import com.appfitness.android.logic.Provider
import com.appfitness.android.logic.Recognizer
import com.appfitness.android.logic.ProfileData
import com.appfitness.android.logic.Sex
import java.time.LocalDate
import java.time.ZoneId

class Prefs(context: Context) {
    companion object {
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        /** Scheme built by the app from the system color (logic/Palette). */
        const val COLORS_APP = "app"
        /** The system Material You scheme as is. */
        const val COLORS_SYSTEM = "system"

        const val KEY_UNKNOWN = "unknown"
        const val KEY_OK = "ok"
        const val KEY_BAD = "bad"
    }

    private val sp = context.getSharedPreferences("appfitness", Context.MODE_PRIVATE)

    var sex: Sex?
        get() = Sex.byKey(sp.getString("sex", null))
        set(v) = sp.edit().putString("sex", v?.key).apply()

    /**
     * Birth date; null - not set. Profiles saved before the full date keep only the year:
     * then July 1 of that year, which is what the age was computed from before.
     */
    var birthDate: LocalDate?
        get() = when {
            sp.contains("birth_date") -> LocalDate.ofEpochDay(sp.getLong("birth_date", 0))
            sp.getInt("birth_year", 0) > 0 -> LocalDate.of(sp.getInt("birth_year", 0), 7, 1)
            else -> null
        }
        set(v) {
            val e = sp.edit().remove("birth_year")
            if (v == null) e.remove("birth_date") else e.putLong("birth_date", v.toEpochDay())
            e.apply()
        }

    /** Only the birth year is known (old profile): show the year, not a made-up date. */
    val birthYearOnly: Boolean get() = !sp.contains("birth_date") && sp.getInt("birth_year", 0) > 0

    /** Height, cm; 0 - not set. */
    var heightCm: Int
        get() = sp.getInt("height_cm", 0)
        set(v) = sp.edit().putInt("height_cm", v).apply()

    var activity: Activity
        get() = Activity.byKey(sp.getString("activity", null)) ?: Activity.LIGHT
        set(v) = sp.edit().putString("activity", v.key).apply()

    var pace: Pace
        get() = Pace.byKey(sp.getString("pace", null)) ?: Pace.NORMAL
        set(v) = sp.edit().putString("pace", v.key).apply()

    /** Activity level measured from walks and workouts (Health Connect) instead of the manual one, when there is enough data. */
    var useHealthConnect: Boolean
        get() = sp.getBoolean("use_health_connect", false)
        set(v) = sp.edit().putBoolean("use_health_connect", v).apply()

    /**
     * Where walks and workouts come from. Not in the backup: Health Connect access belongs to
     * the phone, like the language.
     */
    var activitySource: ActivitySource
        get() = ActivitySource.byKey(sp.getString("activity_source", null)) ?: ActivitySource.HEALTH_CONNECT
        set(v) = sp.edit().putString("activity_source", v.key).apply()

    /**
     * Diary and weight log mirrored to Health Connect (HealthConnectExport). Off by default: it
     * writes the user's data into a store other apps read. Not in the backup, like the source.
     */
    var hcExport: Boolean
        get() = sp.getBoolean("hc_export", false)
        set(v) = sp.edit().putBoolean("hc_export", v).apply()

    /** Expenditure from the weight trend ahead of Health Connect and the manual level, when there is enough data. */
    var activityFromWeight: Boolean
        get() = sp.getBoolean("activity_from_weight", true)
        set(v) = sp.edit().putBoolean("activity_from_weight", v).apply()

    /** Target weight, kg; 0 - not set (then just lose weight at the chosen pace). */
    var goalKg: Float
        get() = sp.getFloat("goal_kg", 0f)
        set(v) = sp.edit().putFloat("goal_kg", v).apply()

    /** Optional target date to reach goal weight. */
    var goalDate: LocalDate?
        get() = if (sp.contains("goal_date")) LocalDate.ofEpochDay(sp.getLong("goal_date", 0)) else null
        set(v) = sp.edit().apply { if (v == null) remove("goal_date") else putLong("goal_date", v.toEpochDay()) }.apply()

    /** Display units: "us" (mph, lb, ft/in) or "metric" (km/h, kg, cm). Stored internally as metric. */
    var units: String
        get() = sp.getString("units", "us") ?: "us"
        set(v) = sp.edit().putString("units", v).apply()

    /** Daily water goal in ml; 0 = automatic (Daily.waterGoalMl). */
    var waterGoalMl: Int
        get() = sp.getInt("water_goal_ml", 0)
        set(v) = sp.edit().putInt("water_goal_ml", v).apply()

    /** Optional user custom water bottle/cup size in ml; 0 = none. */
    var customWaterMl: Int
        get() = sp.getInt("custom_water_ml", 0)
        set(v) = sp.edit().putInt("custom_water_ml", v).apply()

    /** Daily total sugar soft target in g (EU reference intake 90 g). */
    var sugarGoalG: Int
        get() = sp.getInt("sugar_goal_g", 90)
        set(v) = sp.edit().putInt("sugar_goal_g", v).apply()

    /** Whether the first-run language chooser has been shown. */
    var languageChosen: Boolean
        get() = sp.getBoolean("language_chosen", false)
        set(v) = sp.edit().putBoolean("language_chosen", v).apply()

    /** Water reminder settings. */
    var waterRemindOn: Boolean
        get() = sp.getBoolean("water_remind_on", false)
        set(v) = sp.edit().putBoolean("water_remind_on", v).apply()

    var waterRemindEveryMin: Int
        get() = sp.getInt("water_remind_every_min", 120)
        set(v) = sp.edit().putInt("water_remind_every_min", v).apply()

    var waterRemindStartMin: Int
        get() = sp.getInt("water_remind_start_min", 8 * 60)
        set(v) = sp.edit().putInt("water_remind_start_min", v).apply()

    var waterRemindEndMin: Int
        get() = sp.getInt("water_remind_end_min", 22 * 60)
        set(v) = sp.edit().putInt("water_remind_end_min", v).apply()

    /** Meal suggestion preferences. */
    var diet: String
        get() = sp.getString("diet", "") ?: ""
        set(v) = sp.edit().putString("diet", v).apply()

    var allergies: String
        get() = sp.getString("allergies", "") ?: ""
        set(v) = sp.edit().putString("allergies", v).apply()

    /** User-defined kcal target instead of the calculated one; 0 - calculate from the profile. */
    var customKcal: Int
        get() = sp.getInt("custom_kcal", 0)
        set(v) = sp.edit().putInt("custom_kcal", v).apply()

    /** The user has read and accepted the disclaimer about the calculated target. */
    /**
     * The goal page has been opened at least once. Until then the target silently uses the
     * default pace, and Today asks to set the goal.
     */
    var goalSeen: Boolean
        get() = sp.getBoolean("goal_seen", false)
        set(v) = sp.edit().putBoolean("goal_seen", v).apply()

    var disclaimerAccepted: Boolean
        get() = sp.getBoolean("disclaimer_accepted", false)
        set(v) = sp.edit().putBoolean("disclaimer_accepted", v).apply()

    var theme: String
        get() = sp.getString("theme", THEME_DARK) ?: THEME_DARK
        set(v) = sp.edit().putString("theme", v).apply()

    /** Color style key from AppThemeStyle (pastel_glow, cyber_neon, cotton_candy, pink_crystal). */
    var themeStyle: String
        get() = sp.getString("theme_style", "pastel_glow") ?: "pastel_glow"
        set(v) = sp.edit().putString("theme_style", v).apply()

    /** Tiny interactive pixel cat easter egg (on by default). */
    var catEasterEgg: Boolean
        get() = sp.getBoolean("cat_easter_egg", true)
        set(v) = sp.edit().putBoolean("cat_easter_egg", v).apply()

    /** Cat photo + "Bangchot!" welcome screen on app launch (on by default). */
    var bangchotSplash: Boolean
        get() = sp.getBoolean("bangchot_splash", true)
        set(v) = sp.edit().putBoolean("bangchot_splash", v).apply()

    /** Shake phone to rain pixel cats & play meows (on by default). */
    var shakeCats: Boolean
        get() = sp.getBoolean("shake_cats", true)
        set(v) = sp.edit().putBoolean("shake_cats", v).apply()

    /** Play background credits music on the What's New screen (on by default). */
    var whatsNewMusic: Boolean
        get() = sp.getBoolean("whats_new_music", true)
        set(v) = sp.edit().putBoolean("whats_new_music", v).apply()

    /** Optional user-picked audio content URI for What's New credits music; null = built-in sci-fi track. */
    var whatsNewSongUri: String?
        get() = sp.getString("whats_new_song_uri", null)
        set(v) = sp.edit().apply { if (v == null) remove("whats_new_song_uri") else putString("whats_new_song_uri", v) }.apply()

    /** Last What's New release version opened by the user (controls the unread dot). */
    var whatsNewSeenVersion: String
        get() = sp.getString("whats_new_seen_version", "") ?: ""
        set(v) = sp.edit().putString("whats_new_seen_version", v).apply()

    /** Bangchot's 3-hour Marvin-style walking cat quote (on by default). */
    var marvinCatQuotes: Boolean
        get() = sp.getBoolean("marvin_cat_quotes", true)
        set(v) = sp.edit().putBoolean("marvin_cat_quotes", v).apply()

    /** Play a meow when the gym rest timer finishes (on by default). */
    var restTimerMeow: Boolean
        get() = sp.getBoolean("rest_timer_meow", true)
        set(v) = sp.edit().putBoolean("rest_timer_meow", v).apply()

    /** Show the Cat Choir & Meow Sounds button on Today (on by default). */
    var catSoundsButton: Boolean
        get() = sp.getBoolean("cat_sounds_button", true)
        set(v) = sp.edit().putBoolean("cat_sounds_button", v).apply()

    /** Epoch millis of the last automatic app update check. */
    var lastUpdateCheckMs: Long
        get() = sp.getLong("last_update_check_ms", 0L)
        set(v) = sp.edit().putLong("last_update_check_ms", v).apply()

    /** Result of the last Gemini key check: KEY_OK / KEY_BAD / KEY_UNKNOWN. */
    var geminiKeyStatus: String
        get() = sp.getString("gemini_key_status", KEY_UNKNOWN) ?: KEY_UNKNOWN
        set(v) = sp.edit().putString("gemini_key_status", v).apply()

    fun keyStatus(p: Provider) = geminiKeyStatus

    fun setKeyStatus(p: Provider, v: String) {
        geminiKeyStatus = v
    }

    /**
     * Whether the Gemini key is on the paid tier (billing linked to its project). Google does not
     * tell the tier to the key, so the user sets it; it changes only how the cost is shown and
     * whether the privacy note warns about the free tier.
     */
    var geminiPaid: Boolean
        get() = sp.getBoolean("gemini_paid", false)
        set(v) = sp.edit().putBoolean("gemini_paid", v).apply()

    /** Recognizer asked first; the others are asked only when it is gone. */
    var recognizer: Recognizer
        get() = Recognizer.byKey(sp.getString("recognizer", null))
        set(v) = sp.edit().putString("recognizer", v.key).apply()

    /** The user's own "100 g weigh cooked" numbers, see [CookedGuess]. */
    var cookedMine: Map<String, Double>
        get() = CookedGuess.decode(sp.getString("cooked_mine", null))
        set(v) = sp.edit().putString("cooked_mine", CookedGuess.encode(v)).apply()

    /**
     * When a recognizer last answered "model not found", 0 - never. Only shown in settings:
     * every request still tries the chosen one first, so a stray 404 does not lock it out.
     */
    fun goneAt(r: Recognizer): Long = sp.getLong("gone_" + r.key, 0)

    fun setGone(r: Recognizer, at: Long) = sp.edit().putLong("gone_" + r.key, at).apply()

    /**
     * Spending counter of one provider since `since`. nanoUsd is added at the price of the
     * model that answered (prices change with the model, so tokens alone would reprice the
     * past); for Gemini it is what the requests would cost on the paid tier. today - requests
     * since Google's midnight (Pacific time): its free daily limit counts by that day.
     */
    class Usage(val requests: Int, val input: Long, val output: Long, val nanoUsd: Long, val since: Long, val today: Int)

    private fun usageKey(p: Provider, name: String) = when (p) {
        Provider.GEMINI -> "gem_$name"
    }

    private fun googleDay(): Long = LocalDate.now(ZoneId.of("America/Los_Angeles")).toEpochDay()

    fun usage(p: Provider): Usage {
        val input = sp.getLong(usageKey(p, "in"), 0)
        val output = sp.getLong(usageKey(p, "out"), 0)
        val nanoKey = usageKey(p, "nano_usd")
        val nano = sp.getLong(nanoKey, 0)
        val today = if (sp.getLong(usageKey(p, "day"), -1) == googleDay()) sp.getInt(usageKey(p, "today"), 0) else 0
        return Usage(sp.getInt(usageKey(p, "requests"), 0), input, output, nano, sp.getLong(usageKey(p, "since"), 0), today)
    }

    fun addUsage(input: Long, output: Long, r: Recognizer = Recognizer.DEFAULT) {
        val p = r.provider
        val u = usage(p)
        val e = sp.edit()
        if (u.since == 0L) e.putLong(usageKey(p, "since"), System.currentTimeMillis())
        e.putInt(usageKey(p, "requests"), u.requests + 1)
            .putLong(usageKey(p, "nano_usd"), u.nanoUsd + Pricing.nanoUsd(input, output, r))
            .putLong(usageKey(p, "in"), u.input + input)
            .putLong(usageKey(p, "out"), u.output + output)
            .putLong(usageKey(p, "day"), googleDay())
            .putInt(usageKey(p, "today"), u.today + 1)
            .apply()
    }

    /** Profile and goal for a backup file. */
    var profile: ProfileData
        get() = ProfileData(
            sex?.key, birthDate?.toEpochDay(), heightCm, activity.key, pace.key, useHealthConnect, activityFromWeight,
            goalKg.toDouble(), customKcal, goalSeen, disclaimerAccepted, theme,
        )
        set(p) {
            sex = Sex.byKey(p.sex)
            birthDate = p.birthDay?.let { LocalDate.ofEpochDay(it) }
            heightCm = p.heightCm
            // Unknown keys (a newer app) keep the current value.
            Activity.byKey(p.activity)?.let { activity = it }
            Pace.byKey(p.pace)?.let { pace = it }
            useHealthConnect = p.useHealthConnect
            activityFromWeight = p.activityFromWeight
            goalKg = p.goalKg.toFloat()
            customKcal = p.customKcal
            goalSeen = p.goalSeen
            disclaimerAccepted = p.disclaimerAccepted
            if (p.theme in listOf(THEME_SYSTEM, THEME_LIGHT, THEME_DARK)) theme = p.theme
        }

    /** The daily count stays: it is what Google's limit sees, not the user's tally. */
    fun resetUsage(p: Provider) {
        sp.edit().remove(usageKey(p, "requests")).remove(usageKey(p, "in")).remove(usageKey(p, "out"))
            .putLong(usageKey(p, "nano_usd"), 0).putLong(usageKey(p, "since"), System.currentTimeMillis()).apply()
    }
}
