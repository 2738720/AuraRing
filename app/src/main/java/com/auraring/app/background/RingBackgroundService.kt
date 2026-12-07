package com.auraring.app.background

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.auraring.app.AuraRingApplication
import com.auraring.app.MainActivity
import com.auraring.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class RingBackgroundService : Service() {

    companion object {
        const val ACTION_RESCHEDULE = "com.auraring.app.ACTION_RESCHEDULE"
        private const val CHANNEL_ID = "ring_background_monitor"
        private const val NOTIF_ID = 1004
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var timerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as AuraRingApplication
        if (!app.store.isBackgroundAutoMeasureEnabled() || !app.ble.hasConnectPermission()) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        restartLoop(app)
        return START_STICKY
    }

    private fun restartLoop(app: AuraRingApplication) {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (true) {
                val intervalMin = app.store.loadSettings().autoMonitorIntervalMin.coerceIn(10, 60)
                updateNotification(intervalMin)
                delay(intervalMin * 60_000L)
                if (!app.store.isBackgroundAutoMeasureEnabled()) {
                    stopSelf()
                    break
                }
                app.performBackgroundCycle(triggerOpticalSensors = true)
            }
        }
    }

    private fun ensureChannel() {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Ring Background Sync",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps AuraRing connected to auto-measure vitals and sync to Health Connect."
            setShowBadge(false)
        }
        mgr.createNotificationChannel(ch)
    }

    private fun updateNotification(intervalMin: Int) {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.notify(NOTIF_ID, buildNotification(intervalMin))
    }

    private fun buildNotification(intervalMin: Int = (application as AuraRingApplication).store.loadSettings().autoMonitorIntervalMin): Notification {
        val app = application as AuraRingApplication
        val ringName = app.ble.connectedName.value ?: app.store.getLastRing()?.second ?: "Smart Ring"
        val launchIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("AuraRing · $ringName")
            .setContentText("Auto-measuring & Health Connect sync every ${intervalMin}m")
            .setContentIntent(launchIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    override fun onDestroy() {
        timerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
