package com.example.astralite.background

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
import androidx.work.*
import com.example.astralite.MainActivity
import com.google.firebase.auth.FirebaseAuth
import java.time.LocalDate
import java.util.concurrent.TimeUnit

object ForecastNotifications {
    const val CHANNEL = "daily_forecast"
    const val UID = "owner_uid"
    private const val NOTICE = 810
    private fun prefs(context: Context) = context.getSharedPreferences("forecast_notifications", Context.MODE_PRIVATE)
    private fun daily(uid: String) = "forecast-daily-$uid"
    private fun now(uid: String) = "forecast-now-$uid"

    fun enabled(context: Context, uid: String): Boolean = prefs(context).getBoolean("enabled_$uid", false)

    fun allowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val channel = context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Daily forecast", NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = "Alerts when your daily horoscope is available."
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun setEnabled(context: Context, uid: String, value: Boolean) {
        if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
        prefs(context).edit().putBoolean("enabled_$uid", value).apply()
        if (value) {
            ensureScheduled(context, uid)
            refreshNow(context, uid)
        } else stop(context, uid)
    }

    private fun constraints() = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build()

    fun ensureScheduled(context: Context, uid: String) {
        if (!enabled(context, uid) || !allowed(context) || FirebaseAuth.getInstance().currentUser?.uid != uid) return
        val request = PeriodicWorkRequestBuilder<DailyForecastWorker>(24, TimeUnit.HOURS)
            .setInputData(workDataOf(UID to uid))
            .setConstraints(constraints())
            .setInitialDelay(24, TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(daily(uid), ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun refreshNow(context: Context, uid: String) {
        if (!enabled(context, uid) || !allowed(context) || FirebaseAuth.getInstance().currentUser?.uid != uid) return
        val request = OneTimeWorkRequestBuilder<DailyForecastWorker>()
            .setInputData(workDataOf(UID to uid))
            .setConstraints(constraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(now(uid), ExistingWorkPolicy.KEEP, request)
    }

    fun observeNow(context: Context, uid: String) = WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(now(uid))

    fun stop(context: Context, uid: String) {
        WorkManager.getInstance(context).cancelUniqueWork(daily(uid))
        WorkManager.getInstance(context).cancelUniqueWork(now(uid))
        NotificationManagerCompat.from(context).cancel(NOTICE)
    }

    @Synchronized
    fun notifyReady(context: Context, uid: String, date: LocalDate, theme: String): Boolean {
        if (FirebaseAuth.getInstance().currentUser?.uid != uid || !enabled(context, uid) || !allowed(context)) return false
        if (prefs(context).getString("last_notice_$uid", null) == date.toString()) return true
        createChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Your daily forecast is ready")
            .setContentText(theme.ifBlank { "Open AstraLite to read your forecast." })
            .setStyle(NotificationCompat.BigTextStyle().bigText(theme.ifBlank { "Open AstraLite to read your forecast." }))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(NOTICE, notification)
            prefs(context).edit().putString("last_notice_$uid", date.toString()).apply()
            true
        } catch (_: SecurityException) { false }
    }
}
