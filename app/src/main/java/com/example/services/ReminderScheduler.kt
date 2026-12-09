package com.example.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.data.local.PreferencesDataStore
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class DailyReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = PreferencesDataStore(applicationContext)
        if (!prefs.getRemindersEnabled()) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val kind = inputData.getString(KEY_KIND) ?: KIND_MORNING
        val title = if (kind == KIND_EVENING) {
            "ক্লোজিং করার সময় হয়েছে"
        } else {
            "দিনের চেকলিস্ট শুরু করুন"
        }
        val message = if (kind == KIND_EVENING) {
            "ফিরোজা এন্টারপ্রাইজ — ক্যাশ গণনা, ক্লোজিং ফরম ও সই সম্পন্ন করুন।"
        } else {
            "ফিরোজা এন্টারপ্রাইজ — আজকের ওপেনিং ও দৈনিক কাজের চেকলিস্ট দেখুন।"
        }

        ReminderScheduler.ensureChannel(applicationContext)
        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            if (kind == KIND_EVENING) 2 else 1,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(
            if (kind == KIND_EVENING) 1002 else 1001,
            notification,
        )
        return Result.success()
    }

    companion object {
        const val KEY_KIND = "reminder_kind"
        const val KIND_MORNING = "morning"
        const val KIND_EVENING = "evening"
    }
}

object ReminderScheduler {
    const val CHANNEL_ID = "firoza_daily_reminders"
    private const val WORK_MORNING = "firoza_morning_reminder"
    private const val WORK_EVENING = "firoza_evening_reminder"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.reminder_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    fun syncReminders(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_MORNING)
            workManager.cancelUniqueWork(WORK_EVENING)
            return
        }
        ensureChannel(context)
        scheduleDaily(workManager, WORK_MORNING, LocalTime.of(9, 0), DailyReminderWorker.KIND_MORNING)
        scheduleDaily(workManager, WORK_EVENING, LocalTime.of(20, 0), DailyReminderWorker.KIND_EVENING)
    }

    private fun scheduleDaily(
        workManager: WorkManager,
        uniqueName: String,
        targetTime: LocalTime,
        kind: String,
    ) {
        val now = LocalDateTime.now()
        var nextRun = now.withHour(targetTime.hour).withMinute(targetTime.minute).withSecond(0).withNano(0)
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1)
        }
        val initialDelayMinutes = Duration.between(now, nextRun).toMinutes().coerceAtLeast(1)

        val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .setInputData(workDataOf(DailyReminderWorker.KEY_KIND to kind))
            .build()

        workManager.enqueueUniquePeriodicWork(
            uniqueName,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }
}
