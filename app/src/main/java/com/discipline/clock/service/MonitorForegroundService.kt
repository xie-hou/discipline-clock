package com.discipline.clock.service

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
import android.util.Log
import com.discipline.clock.R
import com.discipline.clock.data.AutoUnlockSchedule
import com.discipline.clock.data.RuleStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MonitorForegroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val manager by lazy { getSystemService(NotificationManager::class.java) }
    private val openAppIntent by lazy {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(this, "com.discipline.clock.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private var observing = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        FocusTimerEngine.checkAutoUnlock(applicationContext)
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL_ID, "自律监控", NotificationManager.IMPORTANCE_LOW
        ))
        val notification = buildNotification(
            RuleStorage.masterEnabled.value, RuleStorage.autoUnlockSchedule.value
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        if (!observing) {
            observing = true
            observeMonitoringState()
        }
        return START_STICKY
    }

    private fun observeMonitoringState() {
        scope.launch {
            combine(RuleStorage.masterEnabled, RuleStorage.autoUnlockSchedule, ::buildNotification)
                .collect { manager.notify(NOTIFICATION_ID, it) }
        }
        scope.launch {
            RuleStorage.autoUnlockSchedule.collectLatest { schedule ->
                if (!schedule.enabled || schedule.targetEpochMs <= 0L) return@collectLatest
                while (RuleStorage.autoUnlockSchedule.value == schedule) {
                    if (FocusTimerEngine.checkAutoUnlock(applicationContext)) break
                    delay((schedule.targetEpochMs - System.currentTimeMillis()).coerceIn(1L, 1_000L))
                }
            }
        }
    }

    private fun buildNotification(enabled: Boolean, schedule: AutoUnlockSchedule): Notification {
        val monitoring = if (enabled) "管控中" else "管控已关闭"
        val autoUnlock = if (schedule.enabled && schedule.targetEpochMs > 0L) {
            "${schedule.formattedTime()} 自动全解锁"
        } else {
            "未开启自动全解锁"
        }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("$monitoring · $autoUnlock")
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        FocusTimerEngine.stopAll()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "discipline_monitor"
        private const val NOTIFICATION_ID = 1
        private const val TAG = "MonitorForegroundService"

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, MonitorForegroundService::class.java))
            } catch (error: IllegalStateException) {
                Log.w(TAG, "Foreground service start was not allowed", error)
            } catch (error: SecurityException) {
                Log.w(TAG, "Missing permission to start foreground service", error)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MonitorForegroundService::class.java))
        }
    }
}
