package com.auraring.app.notifications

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
import com.auraring.app.MainActivity
import com.auraring.app.R
import com.auraring.app.model.SleepSession

object SleepNotificationHelper {
    private const val CHANNEL_ID = "morning_sleep_summary"
    private const val BATTERY_CHANNEL_ID = "ring_battery_alerts"
    private const val NOTIF_ID = 1001
    private const val LOW_BAT_NOTIF_ID = 1002
    private const val FULL_BAT_NOTIF_ID = 1003

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Morning Sleep Summary",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Quick morning summary of your sleep score, duration, and overnight recovery."
        }
        val batChannel = NotificationChannel(
            BATTERY_CHANNEL_ID,
            "Ring Battery Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications when your smart ring battery is low or fully charged."
        }
        manager.createNotificationChannel(channel)
        manager.createNotificationChannel(batChannel)
    }

    fun showLowBattery(context: Context, percent: Int) {
        showSimpleBatteryNotification(
            context = context,
            notifId = LOW_BAT_NOTIF_ID,
            title = "Smart Ring Battery Low ($percent%)",
            body = "Your ring is down to $percent%. Place it on the charger soon so you don't miss tonight's sleep tracking."
        )
    }

    fun showFullBattery(context: Context, percent: Int) {
        showSimpleBatteryNotification(
            context = context,
            notifId = FULL_BAT_NOTIF_ID,
            title = "Smart Ring Fully Charged ($percent%)",
            body = "Your ring is charged and ready to wear!"
        )
    }

    private fun showSimpleBatteryNotification(
        context: Context,
        notifId: Int,
        title: String,
        body: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, BATTERY_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    fun showMorningSummary(
        context: Context,
        session: SleepSession,
        overnightHr: Int = 0,
        overnightHrv: Int = 0
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val hrs = session.totalMinutes / 60
        val mins = session.totalMinutes % 60
        val title = "Good Morning • Sleep Score ${session.sleepScore}/100"
        val summary = buildString {
            append("Slept ${hrs}h ${mins}m (${session.efficiencyPercent}% efficiency) • Deep ${session.deepMinutes}m")
            if (overnightHr > 0) append(" • Avg HR $overnightHr bpm")
            if (overnightHrv > 0) append(" • HRV $overnightHrv ms")
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIF_ID, notification)
    }
}
