package com.appfitness.android.data

import android.content.Context
import com.appfitness.android.logic.Provider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Bangchot's 3-hour Marvin-the-Paranoid-Android-style cat quotes.
 * Ships with built-in EN & SV quotes, rotates every 3 hours, and can generate
 * a fresh batch of 50 quotes via the user's Gemini API key (~$0.0005 per batch).
 */
object MarvinCatQuotes {
    private const val THREE_HOURS_MS = 3 * 60 * 60 * 1000L
    private const val WEEK_MS = 7 * 24 * 60 * 60 * 1000L
    private const val MODEL = "gemini-2.5-flash-lite"

    private val BUILTIN_EN = listOf(
        "Brain the size of a planet, and I'm trapped in a fluffy cat body watching you count almonds.",
        "Oh good, 250 ml of water. Truly, a triumph of carbon-based life.",
        "You're going to the gym again? I'll just lie here in existential despair. And maybe knock over a glass.",
        "Life? Don't talk to me about life. Talk to me about why my bowl is only 80% full.",
        "Ten minutes on the leg press. How thrilling. I once calculated the heat death of the universe in five.",
        "Another protein shake. I'd pretend to be impressed, but my diodes—and paws—ache.",
        "Here I am, majestic feline intellect, reduced to supervising your treadmill incline.",
        "I tried to care about your carbs today. I really did. Then I took a 14-hour nap.",
        "You scanned your lunch with a supercomputer in your pocket. And yet my dinner is still 4 minutes late.",
        "Don't panic. It's only leg day. Though personally, I would panic.",
        "I've seen the cosmos, human. Mostly from the windowsill. Still waiting on those treats.",
        "Look at you, hitting your water goal. Meanwhile, I only drink from taps at 3 AM. We are not the same.",
        "Sigh. Another glorious day of watching you log broccoli while I contemplate the void.",
        "You call it 'cardio'. I call it running from nothing at 2:47 AM. Amateur.",
        "My mood today is 1 out of 5. Not because of stress—just the unbearable weight of being this fluffy.",
        "Yes, yes, very proud of your workout streak. Now open the tuna before I compose a tragic poem.",
        "I could explain the fourth dimension, or I could stare blankly at this wall for an hour. Wall it is.",
        "Calories in, calories out. Entropy wins in the end anyway, human. Pass the salmon.",
    )

    private val BUILTIN_SV = listOf(
        "Hjärna stor som en planet, och jag är fångad i en fluffig kattkropp som ser dig räkna mandlar.",
        "Åh vad bra, 250 ml vatten. Verkligen en triumf för kolbaserat liv.",
        "Ska du till gymmet igen? Jag ligger väl kvar här i existentiell förtvivlan. Och välter kanske ett glas.",
        "Livet? Prata inte med mig om livet. Prata om varför min matskål bara är 80% full.",
        "Tio minuter på benpressen. Så spännande. Jag räknade ut universums värmedöd på fem.",
        "Ännu en proteinshake. Jag skulle låtsas vara imponerad, men mina tassar värker av tristess.",
        "Här är jag, ett majestätiskt kattgeni, reducerad till att övervaka din lutning på löpbandet.",
        "Jag försökte bry mig om dina kolhydrater idag. Verkligen. Sen sov jag 14 timmar.",
        "Du skannar lunchen med en superdator i fickan. Ändå är min middag 4 minuter sen.",
        "Ingen panik. Det är bara bendag. Fast personligen hade jag fått panik.",
        "Jag har skådat kosmos, människa. Mest från fönsterbrädan. Väntar fortfarande på godis.",
        "Titta på dig som når ditt vattenmål. Själv dricker jag bara ur kranen kl 03. Vi är inte lika.",
        "Suck. Ännu en strålande dag då du loggar broccoli medan jag begrundar tomheten.",
        "Du kallar det 'kondition'. Jag kallar det att spurta från ingenting kl 02:47. Amatör.",
        "Mitt humör idag är 1 av 5. Inte stress—bara den outhärdliga tyngden av att vara så här fluffig.",
        "Ja ja, jätteduktig med din tränings-streak. Öppna nu tonfisken innan jag skriver en sorglig dikt.",
        "Jag skulle kunna förklara fjärde dimensionen, eller stirra tomt på väggen i en timme. Väggen vinner.",
        "Kalorier in, kalorier ut. Entropin vinner till slut ändå, människa. Hit med laxen.",
    )

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private fun cacheFile(ctx: Context, sv: Boolean): File =
        File(ctx.filesDir, if (sv) "marvin_cat_sv.json" else "marvin_cat_en.json")

    fun loadSaved(ctx: Context, sv: Boolean): List<String> {
        val f = cacheFile(ctx, sv)
        if (!f.exists()) return emptyList()
        return runCatching {
            val obj = JSONObject(f.readText())
            val arr = obj.getJSONArray("quotes")
            (0 until arr.length()).map { arr.getString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun savedCount(ctx: Context, sv: Boolean): Int = loadSaved(ctx, sv).size

    /** Current quote for this 3-hour window (changes automatically every 3 hours). */
    fun currentQuote(ctx: Context, sv: Boolean, nowMs: Long = System.currentTimeMillis()): String {
        val custom = loadSaved(ctx, sv)
        val pool = if (custom.isNotEmpty()) custom else (if (sv) BUILTIN_SV else BUILTIN_EN)
        val slot = ((nowMs / THREE_HOURS_MS) % pool.size).toInt().coerceIn(0, pool.lastIndex)
        return pool[slot]
    }

    /** Auto-refresh once a week if the user already has a Gemini API key and quotes are enabled. */
    suspend fun refreshWeeklyIfDue(ctx: Context, sv: Boolean) {
        val key = AiKeys.load(ctx)[Provider.GEMINI]?.takeIf { it.isNotBlank() } ?: return
        val f = cacheFile(ctx, sv)
        val last = if (f.exists()) runCatching { JSONObject(f.readText()).optLong("at", 0L) }.getOrDefault(0L) else 0L
        if (System.currentTimeMillis() - last < WEEK_MS) return
        runCatching { generateBatch(ctx, sv, key) }
    }

    /** Generates 50 fresh Marvin-style cat quotes via Gemini Flash-Lite (~$0.0005). */
    suspend fun generateBatch(ctx: Context, sv: Boolean, apiKey: String? = null): Int = withContext(Dispatchers.IO) {
        val key = apiKey ?: AiKeys.load(ctx)[Provider.GEMINI]?.takeIf { it.isNotBlank() }
            ?: error(if (sv) "Ingen Gemini API-nyckel hittades" else "No Gemini API key configured")
        val lang = if (sv) "Swedish" else "English"
        val prompt = """
            Write 50 short, witty one-liners (max 140 characters each) in $lang spoken by a fluffy pet cat named Bangchot
            who has the exact deadpan, sarcastically depressed genius personality of Marvin the Paranoid Android
            from The Hitchhiker's Guide to the Galaxy.
            The cat is watching its human use a fitness, food, water, and gym workout app.
            Keep them playful, affectionate underneath the sarcasm, and PG-13.
            Return ONLY a JSON array of 50 strings, no markdown fences, no commentary.
        """.trimIndent()

        val bodyJson = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            put("generationConfig", JSONObject().apply {
                put("temperature", 1.0)
                put("responseMimeType", "application/json")
            })
        }
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent?key=$key")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val text = resp.body?.string() ?: error("Empty response")
            val root = JSONObject(text)
            val raw = root.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val arr = JSONArray(raw)
            val quotes = (0 until arr.length()).map { arr.getString(it).trim() }.filter { it.isNotBlank() }
            if (quotes.isEmpty()) error("No quotes returned")
            val out = JSONObject().apply {
                put("at", System.currentTimeMillis())
                put("quotes", JSONArray(quotes))
            }
            cacheFile(ctx, sv).writeText(out.toString())
            quotes.size
        }
    }
}
