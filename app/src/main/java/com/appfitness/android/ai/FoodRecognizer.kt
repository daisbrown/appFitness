package com.appfitness.android.ai

import com.appfitness.android.logic.AiResult
import com.appfitness.android.logic.Provider
import com.appfitness.android.logic.Recognizer

/**
 * Why recognition failed; the UI shows its own text for each reason.
 * retryable - the same request is likely to succeed later, so it goes to the retry queue.
 */
enum class AiFailure(val retryable: Boolean) {
    /** The key was rejected (401) or has no access to the model (403). */
    BAD_KEY(false),
    /** The account balance is empty. */
    NO_CREDIT(false),
    /** Too many requests (429). */
    RATE_LIMIT(true),
    /** The service is overloaded or failed on its side (5xx, 529). */
    OVERLOADED(true),
    /** No network before the request was sent. */
    NETWORK(true),
    /** Request may have been sent, but no answer arrived. User decides whether to resend. */
    NO_ANSWER(false),
    /** The model refused or the answer does not match the schema. */
    BAD_ANSWER(false),
    /**
     * The model is not served (404): retired or never existed. Not retried.
     */
    MODEL_GONE(false),
    /**
     * The free daily quota is used up (Gemini). The request waits in the queue for the quota to come back.
     */
    QUOTA_DAY(true);

    /**
     * The next recognizer may answer instead: this one cannot for now, whatever is sent.
     * An overload also skips, but only after Retry.BUSY_TRIES tries (AiQueue.ask).
     */
    val skipsToNext: Boolean get() = this == MODEL_GONE || this == QUOTA_DAY

    companion object {
        fun byName(n: String?) = entries.firstOrNull { it.name == n }
    }
}

class AiException(val failure: AiFailure, message: String? = null, cause: Throwable? = null) : Exception(message, cause) {
    /** Which recognizer failed, when known: a rejected key or a gone model is shown with its name. */
    var by: Recognizer? = null
}

/** Tokens spent on a request: for the spending counter in settings. */
data class AiUsage(val inputTokens: Long, val outputTokens: Long)

/** json - the raw structured answer: this is what goes into the answer cache. */
data class AiResponse(val result: AiResult, val usage: AiUsage, val json: String)

/** A food recognizer behind one API: blocking calls, background threads only. */
interface FoodRecognizer : AutoCloseable {
    /** Food photo (JPEG, already downscaled) with an optional user hint. */
    fun recognizePhoto(jpeg: ByteArray, hint: String?, language: String): AiResponse

    /** Food described in words ("a bowl of borscht and two slices of bread"). */
    fun recognizeText(description: String, language: String): AiResponse

    /** Key check without spending tokens: fetches the model description. */
    fun checkKey()

    companion object {
        fun create(r: Recognizer, apiKey: String): FoodRecognizer = when (r.provider) {
            Provider.GEMINI -> GeminiFood(apiKey, model = r.model)
        }
    }
}

/** Instructions shared by recognizers, so they estimate the same way. */
object FoodPrompt {
    /** answer - how to deliver the result; the last line sets the answer language. */
    fun system(answer: String, language: String): String = """
        You are a nutrition assistant in a calorie counting app for weight loss.
        Identify every distinct food and drink the user shows or describes and estimate each portion.
        - Estimate the portion weight in grams from visual cues: plate and cutlery size, packaging, typical servings. For drinks, 1 ml counts as 1 g.
        - Give kcal, protein, fat and carbohydrates for that whole portion, not per 100 g.
        - Assume a typical home or restaurant recipe, including visible oil, sauces and dressings.
        - If a nutrition label is visible, use its values and scale them to the portion.
        - Use the user's hint (portion size, cooking method) when given; it overrides your visual estimate.
        - Split a meal into separate items when their calories differ a lot (for example steak, fries, salad), but keep a dish that is eaten as one thing as one item (for example borscht with sour cream).
        - Name each item the way a person writes it in a food diary: 1-3 words, at most 25 characters (12 for Chinese, Japanese and Korean). Leave brand, cooking method, ingredients and portion size out of the name unless they change what the dish is; put anything important into note.
        - confidence: high when the food and portion are clear, low when you are guessing.
        - If there is no food, return an empty items list and explain briefly in note.
        $answer Write item names and the note in $language.
    """.trimIndent()

    /** Schema description of an item name. The name has to fit the one-line field on the confirm screen. */
    const val NAME = "Short dish name, 1-3 words, at most 25 characters"

    fun photoText(hint: String?) = if (hint.isNullOrBlank()) "What food is on this photo?" else "What food is on this photo? My hint: $hint"

    fun descriptionText(description: String) = "I ate: $description"
}
