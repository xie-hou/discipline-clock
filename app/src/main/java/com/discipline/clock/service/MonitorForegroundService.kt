package com.discipline.clock.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.PowerManager
import kotlinx.coroutines.Job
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

    private var monitoringJob: Job? = null
    private var screenOff = false
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOff = true
                    monitoringJob?.cancel()
                    monitoringJob = null
                    FocusTimerEngine.onScreenOff()
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenOff = false
                    FocusTimerEngine.onScreenOn(applicationContext)
                    observeMonitoringState()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(screenReceiver, filter)
        screenOff = getSystemService(PowerManager::class.java)?.isInteractive == false
        if (screenOff) FocusTimerEngine.onScreenOff()
    }

    private var notificationState: NotificationState? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL_ID, "自律监控", NotificationManager.IMPORTANCE_LOW
        ))
        val state = refreshMonitoringState()
        val notification = buildNotification(state)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        val shouldObserve = notificationState == null
        notificationState = state
        if (shouldObserve) observeMonitoringState()
        return START_STICKY
    }

    private fun observeMonitoringState() {
        if (screenOff) return
        monitoringJob?.cancel()
        monitoringJob = scope.launch {
            combine(
                RuleStorage.masterEnabled, RuleStorage.autoUnlockSchedule, RuleStorage.cheatDayConfig
            ) { _, _, _ -> Unit }.collectLatest {
                while (true) {
                    val state = refreshMonitoringState()
                    if (state != notificationState) {
                        manager.notify(NOTIFICATION_ID, buildNotification(state))
                        notificationState = state
                    }
                    val schedule = state.schedule
                    val nextCheck = if (schedule.enabled && schedule.targetEpochMs > 0L) {
                        (schedule.targetEpochMs - System.currentTimeMillis()).coerceIn(1L, 1_000L)
                    } else {
                        1_000L
                    }
                    delay(nextCheck)
                }
            }
        }
    }

    private fun refreshMonitoringState(): NotificationState {
        val cheatDayActive = FocusTimerEngine.refreshMonitoring(applicationContext)
        return NotificationState(RuleStorage.masterEnabled.value, RuleStorage.autoUnlockSchedule.value, cheatDayActive)
    }

    private fun buildNotification(state: NotificationState): Notification {
        val monitoring = if (state.enabled) "管控中" else "管控已关闭"
        val schedule = state.schedule
        val autoUnlock = if (schedule.enabled && schedule.targetEpochMs > 0L) {
            "${schedule.formattedTime()} 自动全解锁"
        } else {
            "未开启自动全解锁"
        }
        val content = if (state.cheatDayActive) {
            "今日放纵日 · 自由摸鱼中（次日零点自动恢复自律）"
        } else {
            "$monitoring · $autoUnlock"
        }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(content)
            .setStyle(Notification.BigTextStyle().bigText(content))
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterReceiver(screenReceiver)
        scope.cancel()
        FocusTimerEngine.stopAll()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private data class NotificationState(
        val enabled: Boolean,
        val schedule: AutoUnlockSchedule,
        val cheatDayActive: Boolean
    )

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
