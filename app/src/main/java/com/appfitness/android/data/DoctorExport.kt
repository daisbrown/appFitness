package com.appfitness.android.data

import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.appfitness.android.logic.Backup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.Locale

/**
 * Generates printer-friendly PDF (A4 or US Letter) and CSV summaries for doctor visits.
 * Output is written to cacheDir/exports/ and shared via FileProvider.
 */
object DoctorExport {
    suspend fun exportPdf(
        ctx: Context,
        days: Int,
        includeMoodNotes: Boolean = false,
    ): android.net.Uri = withContext(Dispatchers.IO) {
        val db = FoodDb.get(ctx)
        val dao = db.dao()
        val tracker = db.tracker()
        val prefs = Prefs(ctx)
        val sv = Locale.getDefault().language == "sv"
        val us = prefs.units == "us"

        val today = LocalDate.now()
        val fromDay = today.minusDays((days - 1).toLong()).toEpochDay()
        val toDay = today.toEpochDay()

        val entries = dao.allEntries().filter { it.day in fromDay..toDay }
        val weights = dao.allWeights().filter { it.day in fromDay..toDay }
        val water = tracker.allWater().filter { it.day in fromDay..toDay }
        val workouts = tracker.allWorkouts().filter { it.day in fromDay..toDay }
        val moods = tracker.allMoods().filter { it.day in fromDay..toDay }

        val byDayFood = entries.groupBy { it.day }
        val byDayWater = water.groupBy { it.day }
        val foodDays = byDayFood.size
        val avgKcal = if (foodDays > 0) byDayFood.values.map { d -> d.sumOf { it.kcal } }.average() else 0.0
        val avgProt = if (foodDays > 0) byDayFood.values.map { d -> d.sumOf { it.protein } }.average() else 0.0
        val avgCarb = if (foodDays > 0) byDayFood.values.map { d -> d.sumOf { it.carbs } }.average() else 0.0
        val avgFat = if (foodDays > 0) byDayFood.values.map { d -> d.sumOf { it.fat } }.average() else 0.0
        val avgSugar = if (foodDays > 0) byDayFood.values.map { d -> d.sumOf { it.sugar ?: 0.0 } }.average() else 0.0
        val avgWater = if (byDayWater.isNotEmpty()) byDayWater.values.map { d -> d.sumOf { it.ml } }.average() else 0.0
        val avgMood = if (moods.isNotEmpty()) moods.map { it.mood }.average() else 0.0
        val avgStress = if (moods.isNotEmpty()) moods.map { it.stress }.average() else 0.0

        val sb = StringBuilder()
        sb.appendLine(if (sv) "appFitness — Hälsorapport ($days dagar)" else "appFitness — Health Summary ($days days)")
        sb.appendLine("${LocalDate.ofEpochDay(fromDay)} – $today")
        sb.appendLine()
        sb.appendLine(if (sv) "Självrapporterad data. Näringsvärden är uppskattningar." else "Self-reported data. Nutrition values are estimates.")
        sb.appendLine()
        sb.appendLine(if (sv) "Vikt" else "Weight")
        if (weights.isNotEmpty()) {
            sb.appendLine(
                if (sv) "  Loggade dagar: ${weights.size} av $days | Senaste: %.1f kg | Mål: %.1f kg".format(weights.last().kg, prefs.goalKg)
                else "  Days logged: ${weights.size} of $days | Latest: %.1f kg | Goal: %.1f kg".format(weights.last().kg, prefs.goalKg),
            )
        } else {
            sb.appendLine(if (sv) "  Ingen vikt loggad." else "  No weight logged.")
        }
        sb.appendLine()
        sb.appendLine(if (sv) "Näring (medel per loggad dag, $foodDays av $days)" else "Nutrition (avg per logged day, $foodDays of $days)")
        sb.appendLine("  kcal: %.0f | P: %.1f g | C: %.1f g | F: %.1f g | Sugar: %.1f g".format(avgKcal, avgProt, avgCarb, avgFat, avgSugar))
        sb.appendLine()
        sb.appendLine(if (sv) "Vatten ($days dagar)" else "Hydration ($days days)")
        sb.appendLine(
            if (sv) "  Loggade dagar: ${byDayWater.size} av $days | Medel: %.0f ml/dag".format(avgWater)
            else "  Days logged: ${byDayWater.size} of $days | Avg: %.0f ml/day".format(avgWater),
        )
        sb.appendLine()
        sb.appendLine(if (sv) "Träning" else "Workouts")
        sb.appendLine(
            if (sv) "  Pass: ${workouts.size} | Total tid: ${workouts.sumOf { it.durationMin }} min | Uppsk. kcal: ${workouts.sumOf { it.kcal }}"
            else "  Sessions: ${workouts.size} | Total time: ${workouts.sumOf { it.durationMin }} min | Est. kcal: ${workouts.sumOf { it.kcal }}",
        )
        sb.appendLine()
        sb.appendLine(if (sv) "Humör & Stress" else "Mood & Stress")
        if (moods.isNotEmpty()) {
            sb.appendLine(
                if (sv) "  Loggade dagar: ${moods.size} av $days | Humör: %.1f/5 | Stress: %.1f/5".format(avgMood, avgStress)
                else "  Days logged: ${moods.size} of $days | Mood: %.1f/5 | Stress: %.1f/5".format(avgMood, avgStress),
            )
            if (includeMoodNotes) {
                moods.filter { !it.note.isNullOrBlank() }.forEach { m ->
                    sb.appendLine("  ${LocalDate.ofEpochDay(m.day)}: ${m.note}")
                }
            }
        } else {
            sb.appendLine(if (sv) "  Inga noteringar." else "  No entries.")
        }

        val pageW = if (us) 612 else 595
        val pageH = if (us) 792 else 842
        val margin = 40
        val textPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 11f
            isAntiAlias = true
        }
        val layout = StaticLayout.Builder.obtain(sb.toString(), 0, sb.length, textPaint, pageW - margin * 2)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .build()

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
        val page = doc.startPage(pageInfo)
        page.canvas.save()
        page.canvas.translate(margin.toFloat(), margin.toFloat())
        layout.draw(page.canvas)
        page.canvas.restore()
        doc.finishPage(page)

        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "appfitness-summary-${today}.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
    }

    suspend fun exportCsv(ctx: Context, mealName: (String) -> String): android.net.Uri = withContext(Dispatchers.IO) {
        val entries = FoodDb.get(ctx).dao().allEntries()
        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "appfitness-diary-${LocalDate.now()}.csv")
        file.writeText(Backup.csv(entries, mealName), Charsets.UTF_8)
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
    }
}
