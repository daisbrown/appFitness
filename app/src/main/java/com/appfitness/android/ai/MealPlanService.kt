package com.appfitness.android.ai

import android.content.Context
import com.appfitness.android.data.AiKeys
import com.appfitness.android.data.FoodDb
import com.appfitness.android.data.MealPlan
import com.appfitness.android.logic.Provider
import com.appfitness.android.logic.Recognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * On-demand meal plan suggestions cached locally in Room (meal_plan).
 * Uses its own InFlight map so cancelled callers never trigger a second request.
 */
object MealPlanService {
    private const val PROMPT_VERSION = "1"
    private const val MAX_OUTPUT_TOKENS = 4096
    private val JSON_TYPE = "application/json".toMediaType()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = InFlight<String>(scope)

    private val http = OkHttpClient.Builder()
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    fun inputHash(
        language: String,
        diet: String,
        allergies: String,
        kcal: Int,
        proteinG: Int,
        carbsG: Int,
        fatG: Int,
    ): String {
        val rk = (kcal / 100.0).roundToInt() * 100
        val rp = (proteinG / 10.0).roundToInt() * 10
        val rc = (carbsG / 10.0).roundToInt() * 10
        val rf = (fatG / 10.0).roundToInt() * 10
        val raw = listOf(PROMPT_VERSION, language.trim().lowercase(), diet.trim().lowercase(), allergies.trim().lowercase(), rk, rp, rc, rf).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun schema(): JSONObject = JSONObject()
        .put("type", "OBJECT")
        .put(
            "properties",
            JSONObject().put(
                "meals",
                JSONObject().put("type", "ARRAY").put(
                    "items",
                    JSONObject().put("type", "OBJECT").put(
                        "properties",
                        JSONObject()
                            .put("type", JSONObject().put("type", "STRING"))
                            .put("name", JSONObject().put("type", "STRING"))
                            .put(
                                "items",
                                JSONObject().put("type", "ARRAY").put(
                                    "items",
                                    JSONObject().put("type", "OBJECT").put(
                                        "properties",
                                        JSONObject()
                                            .put("name", JSONObject().put("type", "STRING"))
                                            .put("grams", JSONObject().put("type", "NUMBER"))
                                            .put("kcal", JSONObject().put("type", "NUMBER"))
                                            .put("protein_g", JSONObject().put("type", "NUMBER"))
                                            .put("carbs_g", JSONObject().put("type", "NUMBER"))
                                            .put("fat_g", JSONObject().put("type", "NUMBER"))
                                            .put("sugar_g", JSONObject().put("type", "NUMBER")),
                                    ).put("required", JSONArray(listOf("name", "grams", "kcal", "protein_g", "carbs_g", "fat_g"))),
                                ),
                            ),
                    ).put("required", JSONArray(listOf("type", "name", "items"))),
                ),
            ),
        ).put("required", JSONArray(listOf("meals")))

    suspend fun getOrGenerate(
        ctx: Context,
        language: String,
        diet: String,
        allergies: String,
        kcal: Int,
        proteinG: Int,
        carbsG: Int,
        fatG: Int,
        forceNew: Boolean = false,
    ): String {
        val hash = inputHash(language, diet, allergies, kcal, proteinG, carbsG, fatG)
        val tracker = FoodDb.get(ctx).tracker()
        if (!forceNew) {
            tracker.mealPlan(hash)?.let { return it.json }
        }
        val key = AiKeys.load(ctx)[Provider.GEMINI] ?: throw AiException(AiFailure.BAD_KEY)
        return inFlight.run(hash) {
            val prompt = buildString {
                append("Create a 1-day meal plan (breakfast, lunch, dinner) matching roughly ")
                append("$kcal kcal, ${proteinG}g protein, ${carbsG}g carbs, ${fatG}g fat. ")
                if (diet.isNotBlank()) append("Diet: $diet. ")
                if (allergies.isNotBlank()) append("Avoid allergies: $allergies. ")
                append("Write meal and item names in $language.")
            }
            val body = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("response_mime_type", "application/json")
                        .put("response_schema", schema())
                        .put("maxOutputTokens", MAX_OUTPUT_TOKENS),
                )
            val model = Recognizer.DEFAULT.model
            val req = Request.Builder()
                .url("${GeminiFood.BASE_URL}/v1beta/models/$model:generateContent")
                .header("x-goog-api-key", key)
                .post(body.toString().toRequestBody(JSON_TYPE))
                .build()
            val resp = try {
                http.newCall(req).execute()
            } catch (e: IOException) {
                val neverSent = e is UnknownHostException || e is ConnectException
                throw AiException(if (neverSent) AiFailure.NETWORK else AiFailure.NO_ANSWER, e.message, e)
            }
            val text = resp.use { r ->
                val raw = try {
                    r.body?.string().orEmpty()
                } catch (e: IOException) {
                    val neverSent = e is UnknownHostException || e is ConnectException
                    throw AiException(if (neverSent) AiFailure.NETWORK else AiFailure.NO_ANSWER, e.message, e)
                }
                if (!r.isSuccessful) {
                    val fail = when (r.code) {
                        401, 403 -> AiFailure.BAD_KEY
                        404 -> AiFailure.MODEL_GONE
                        429 -> if (raw.contains("PerDay")) AiFailure.QUOTA_DAY else AiFailure.RATE_LIMIT
                        in 500..599 -> AiFailure.OVERLOADED
                        else -> AiFailure.BAD_ANSWER
                    }
                    throw AiException(fail, "HTTP ${r.code}")
                }
                val root = JSONObject(raw)
                val parts = root.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                    ?: throw AiException(AiFailure.BAD_ANSWER, "no content")
                (0 until parts.length()).mapNotNull { parts.optJSONObject(it) }
                    .filter { !it.optBoolean("thought", false) }
                    .joinToString("") { it.optString("text") }
            }
            tracker.addMealPlan(MealPlan(createdAt = System.currentTimeMillis(), inputHash = hash, json = text))
            text
        }.await()
    }
}
