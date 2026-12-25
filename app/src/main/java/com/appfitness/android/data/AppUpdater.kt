package com.appfitness.android.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.appfitness.android.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val downloadUrl: String,
) {
    val isNewer: Boolean get() = versionCode > BuildConfig.VERSION_CODE
}

/**
 * Checks a tiny public JSON manifest (no private assets or tokens) for newer appFitness builds.
 * Download opens the private Google Drive APK link shared with the user's Google account.
 */
object AppUpdater {
    const val MANIFEST_URL =
        "https://gist.githubusercontent.com/daisbrown/4d42d337591aece9a388c75bfe729359/raw/appfitness-version.json"
    const val DEFAULT_DOWNLOAD_URL =
        "https://drive.google.com/file/d/1JOZDUiuTF7i686iIrKRYmylgEoFHbJoj/view?usp=drivesdk"
    const val FEEDBACK_EMAIL = "daisbrown2@gmail.com"
    private const val CHECK_INTERVAL_MS = 12 * 60 * 60 * 1000L

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkIfDue(prefs: Prefs): UpdateInfo? {
        val now = System.currentTimeMillis()
        if (now - prefs.lastUpdateCheckMs < CHECK_INTERVAL_MS) return null
        return runCatching { checkNow(prefs) }.getOrNull()
    }

    suspend fun checkNow(prefs: Prefs): UpdateInfo = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(MANIFEST_URL)
            .header("Cache-Control", "no-cache")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body?.string() ?: error("Empty response")
            val json = JSONObject(body)
            prefs.lastUpdateCheckMs = System.currentTimeMillis()
            UpdateInfo(
                versionCode = json.optInt("versionCode", BuildConfig.VERSION_CODE),
                versionName = json.optString("versionName", BuildConfig.VERSION_NAME),
                notes = json.optString("notes", ""),
                downloadUrl = json.optString("downloadUrl", DEFAULT_DOWNLOAD_URL).ifBlank { DEFAULT_DOWNLOAD_URL },
            )
        }
    }

    fun openDownload(context: Context, url: String = DEFAULT_DOWNLOAD_URL) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
