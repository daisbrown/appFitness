package com.appfitness.android.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.appfitness.android.R
import com.appfitness.android.logic.Daily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import java.util.concurrent.TimeUnit

object WaterReminder {
    private const val WORK_NAME = "water_reminder"
    const val CHANNEL_ID = "water_reminders"
    private const val NOTIF_ID = 4001
    const val ACTION_ADD_250 = "com.appfitness.android.ADD_WATER_250"

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val sv = Locale.getDefault().language == "sv"
        val ch = NotificationChannel(
            CHANNEL_ID,
            if (sv) "Vattenpåminnelser" else "Water reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        nm.createNotificationChannel(ch)
    }

    fun hasPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun schedule(ctx: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
        val prefs = Prefs(ctx)
        if (!prefs.waterRemindOn) {
            WorkManager.getInstance(ctx).cancelUniqueWork(WORK_NAME)
            return
        }
        val now = LocalDateTime.now()
        val start = LocalTime.of(prefs.waterRemindStartMin / 60, prefs.waterRemindStartMin % 60)
        val end = LocalTime.of(prefs.waterRemindEndMin / 60, prefs.waterRemindEndMin % 60)
        val next = Daily.nextReminder(now, start, end, prefs.waterRemindEveryMin.coerceAtLeast(30).toLong())
        val delayMs = Duration.between(now, next).toMillis().coerceAtLeast(60_000L)
        val req = OneTimeWorkRequestBuilder<WaterReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(WORK_NAME, policy, req)
    }

    fun cancel(ctx: Context) {
        WorkManager.getInstance(ctx).cancelUniqueWork(WORK_NAME)
    }

    fun showNotification(ctx: Context, currentMl: Int, goalMl: Int) {
        if (!hasPermission(ctx)) return
        ensureChannel(ctx)
        val sv = Locale.getDefault().language == "sv"
        val addIntent = Intent(ctx, WaterAddReceiver::class.java).setAction(ACTION_ADD_250)
        val addPi = PendingIntent.getBroadcast(
            ctx, 0, addIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setContentTitle(if (sv) "Dags att dricka vatten" else "Time to drink water")
            .setContentText(
                if (sv) "$currentMl / $goalMl ml idag" else "$currentMl / $goalMl ml today",
            )
            .addAction(0, "+250 ml", addPi)
            .setAutoCancel(true)
            .build()
        ctx.getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, notif)
    }
}

class WaterReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefs = Prefs(ctx)
        if (!prefs.waterRemindOn) return Result.success()
        val db = FoodDb.get(ctx)
        val today = LocalDate.now().toEpochDay()
        val current = db.tracker().waterMl(today)
        val goal = prefs.waterGoalMl.takeIf { it > 0 } ?: 2250
        if (current < goal) {
            WaterReminder.showNotification(ctx, current, goal)
        }
        WaterReminder.schedule(ctx, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}

class WaterAddReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WaterReminder.ACTION_ADD_250) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                FoodDb.get(context).tracker().addWater(
                    WaterLog(ts = System.currentTimeMillis(), day = LocalDate.now().toEpochDay(), ml = 250)
                )
            } finally {
                pending.finish()
            }
        }
    }
}
