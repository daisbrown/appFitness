package com.appfitness.android.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class CustomMachine(
    val id: String,
    val name: String,
    val bodyPart: String,
    val category: String,
    val photoPath: String?,
)

/** Stores user-added gym machines (and their copied photos) in filesDir/custom_machines/. */
object CustomMachines {
    private fun dir(ctx: Context): File = File(ctx.filesDir, "custom_machines").apply { mkdirs() }
    private fun listFile(ctx: Context): File = File(dir(ctx), "list.json")

    suspend fun load(ctx: Context): List<CustomMachine> = withContext(Dispatchers.IO) {
        val f = listFile(ctx)
        if (!f.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                CustomMachine(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    bodyPart = o.optString("bodyPart", "chest"),
                    category = o.optString("category", "strength"),
                    photoPath = o.optString("photoPath").takeIf { it.isNotBlank() && !o.isNull("photoPath") },
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun add(
        ctx: Context,
        name: String,
        bodyPart: String,
        photoUri: Uri?,
    ): CustomMachine = withContext(Dispatchers.IO) {
        val id = "custom-${UUID.randomUUID().toString().take(8)}"
        val savedPhoto = photoUri?.let { uri ->
            runCatching {
                val out = File(dir(ctx), "$id.jpg")
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    out.outputStream().use { output -> input.copyTo(output) }
                }
                if (out.exists() && out.length() > 0) out.absolutePath else null
            }.getOrNull()
        }
        val item = CustomMachine(
            id = id,
            name = name.trim(),
            bodyPart = bodyPart,
            category = if (bodyPart == "cardio") "cardio" else "strength",
            photoPath = savedPhoto,
        )
        val all = load(ctx) + item
        saveAll(ctx, all)
        item
    }

    suspend fun delete(ctx: Context, id: String): List<CustomMachine> = withContext(Dispatchers.IO) {
        val current = load(ctx)
        current.firstOrNull { it.id == id }?.photoPath?.let { runCatching { File(it).delete() } }
        val kept = current.filterNot { it.id == id }
        saveAll(ctx, kept)
        kept
    }

    private fun saveAll(ctx: Context, items: List<CustomMachine>) {
        val arr = JSONArray()
        items.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("name", m.name)
                put("bodyPart", m.bodyPart)
                put("category", m.category)
                if (m.photoPath != null) put("photoPath", m.photoPath)
            })
        }
        listFile(ctx).writeText(arr.toString())
    }
}
