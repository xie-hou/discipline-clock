package com.discipline.clock.service

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.os.*
import android.util.Log
import com.discipline.clock.R

/** Notification host only. Accessibility owns monitoring; no polling or wake locks. */
class MonitorForegroundService : Service() {
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) stop(applicationContext)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(screenReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "自律计时", NotificationManager.IMPORTANCE_LOW))
        val open = Intent().setClassName(this, "com.discipline.clock.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(if (explicitKeepAlive) "已主动开启后台保活" else "受控应用正在计时")
            .setContentIntent(PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).build()
        // Always satisfy startForegroundService's contract, even if demand ended in transit.
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, notification)
        foregroundStarted = true
        if (stopAfterStart || !wanted(this)) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        unregisterReceiver(screenReceiver)
        requested = false
        foregroundStarted = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        // Stopping a notification must never stop the independent accessibility engine.
        super.onDestroy()
        if (!stopAfterStart && wanted(this)) sync(this)
    }

    companion object {
        private const val CHANNEL_ID = "discipline_monitor"
        private var timing = false
        private var explicitKeepAlive = false
        private var requested = false
        private var foregroundStarted = false
        private var stopAfterStart = false

        /** Existing UI calls only synchronize demand; opening the UI is not keep-alive consent. */
        fun start(context: Context) = sync(context)
        fun setKeepAlive(context: Context, enabled: Boolean) {
            explicitKeepAlive = enabled
            sync(context)
        }
        internal fun setTiming(context: Context, active: Boolean) {
            timing = active
            sync(context)
        }
        private fun wanted(context: Context) = (timing || explicitKeepAlive) &&
            context.getSystemService(PowerManager::class.java)?.isInteractive == true
        internal fun sync(context: Context) {
            if (!wanted(context)) {
                requestStop(context)
                return
            }
            stopAfterStart = false
            if (requested) return
            try {
                context.startForegroundService(Intent(context, MonitorForegroundService::class.java))
                requested = true
            } catch (error: IllegalStateException) {
                Log.w("MonitorForegroundService", "Foreground start denied; accessibility remains active", error)
            } catch (error: SecurityException) {
                Log.w("MonitorForegroundService", "Foreground permission denied", error)
            }
        }
        fun stop(context: Context) {
            timing = false
            requestStop(context)
        }

        private fun requestStop(context: Context) {
            stopAfterStart = true
            if (foregroundStarted) context.stopService(Intent(context, MonitorForegroundService::class.java))
        }
    }
}
