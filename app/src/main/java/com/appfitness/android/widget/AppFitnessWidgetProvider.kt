package com.appfitness.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.appfitness.android.R
import com.appfitness.android.data.FoodDb
import com.appfitness.android.data.Prefs
import com.appfitness.android.data.WaterLog
import com.appfitness.android.logic.Daily
import com.appfitness.android.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pixel Home Screen widget: displays today's calories and water progress,
 * with a 1-tap +250 ml water button right on the home screen.
 */
class AppFitnessWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgets(context, manager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_ADD_WATER) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val today = LocalDate.now().toEpochDay()
                    FoodDb.get(context).tracker().addWater(WaterLog(ts = System.currentTimeMillis(), day = today, ml = 250))
                    val mgr = AppWidgetManager.getInstance(context)
                    val ids = mgr.getAppWidgetIds(ComponentName(context, AppFitnessWidgetProvider::class.java))
                    updateWidgets(context, mgr, ids)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    companion object {
        private const val ACTION_ADD_WATER = "com.appfitness.android.widget.ADD_WATER_250"

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, AppFitnessWidgetProvider::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { updateWidgets(context, mgr, ids) }
            }
        }

        private suspend fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            if (ids.isEmpty()) return
            val db = FoodDb.get(context)
            val dao = db.dao()
            val tracker = db.tracker()
            val prefs = Prefs(context)
            val today = LocalDate.now().toEpochDay()
            val sv = Locale.getDefault().language == "sv"

            val eatenKcal = dao.entries(today).first().sumOf { it.kcal }.roundToInt()
            val targetKcal = dao.dayTargets().first().firstOrNull { it.day == today }?.kcal
            val weightKg = dao.lastWeight().first()?.kg ?: 70.0
            val waterMl = tracker.waterMl(today)
            val waterGoal = prefs.waterGoalMl.takeIf { it > 0 } ?: Daily.waterGoalMl(weightKg)

            val kcalLine = if (targetKcal != null) {
                val left = targetKcal - eatenKcal
                if (left >= 0) {
                    if (sv) "$left kcal kvar ($eatenKcal / $targetKcal)"
                    else "$left kcal left ($eatenKcal / $targetKcal)"
                } else {
                    if (sv) "+${-left} kcal över ($eatenKcal / $targetKcal)"
                    else "+${-left} kcal over ($eatenKcal / $targetKcal)"
                }
            } else {
                "$eatenKcal kcal"
            }
            val waterLine = "💧 $waterMl / $waterGoal ml"

            val openIntent = Intent(context, MainActivity::class.java)
            val openPi = PendingIntent.getActivity(
                context, 100, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val addWaterIntent = Intent(context, AppFitnessWidgetProvider::class.java).apply { action = ACTION_ADD_WATER }
            val addWaterPi = PendingIntent.getBroadcast(
                context, 101, addWaterIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_today).apply {
                    setTextViewText(R.id.widget_kcal, kcalLine)
                    setTextViewText(R.id.widget_water, waterLine)
                    setOnClickPendingIntent(R.id.widget_root, openPi)
                    setOnClickPendingIntent(R.id.widget_add_water, addWaterPi)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
