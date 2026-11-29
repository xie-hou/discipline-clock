package com.discipline.clock.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.discipline.clock.data.UsageStatsHelper

object PermissionHelper {
    const val NOTIFICATION_REQUEST_CODE = 401

    enum class Permission(val title: String, val purpose: String) {
        ACCESSIBILITY("无障碍服务", "识别当前打开的应用"),
        OVERLAY("悬浮窗", "显示灵动岛倒计时"),
        USAGE("使用情况访问权限", "读取今日与本月前台使用时长"),
        NOTIFICATIONS("通知", "显示后台守护状态"),
        BATTERY("忽略电池优化", "减少系统在后台中断守护")
    }

    fun missingPermissions(context: Context): List<Permission> = Permission.entries.filterNot { permission ->
        when (permission) {
            Permission.ACCESSIBILITY -> isAccessibilityEnabled(context)
            Permission.OVERLAY -> canDrawOverlays(context)
            Permission.USAGE -> UsageStatsHelper.hasUsageAccessPermission(context)
            Permission.BATTERY -> isIgnoringBatteryOptimizations(context)
            Permission.NOTIFICATIONS -> hasNotificationPermission(context)
        }
    }

    fun openPermission(activity: Activity, permission: Permission, launch: (Intent) -> Unit): Boolean {
        val appUri = Uri.fromParts("package", activity.packageName, null)
        val intents = when (permission) {
            Permission.ACCESSIBILITY -> listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            Permission.OVERLAY -> listOf(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, appUri),
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            )
            Permission.USAGE -> listOf(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            Permission.BATTERY -> listOf(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, appUri),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            )
            Permission.NOTIFICATIONS -> {
                if (requestNotificationPermission(activity)) return true
                listOf(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
                })
            }
        }
        return intents.any { intent ->
            try {
                launch(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        val service = ComponentName(context, "com.discipline.clock.service.FocusAccessibilityService")
        return Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty().split(':').any { ComponentName.unflattenFromString(it) == service }
    }

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun isIgnoringBatteryOptimizations(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true

    private fun requestNotificationPermission(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val permission = Manifest.permission.POST_NOTIFICATIONS
        val preferences = activity.getPreferences(Context.MODE_PRIVATE)
        val attempts = preferences.getInt("notification_request_attempts", 0)
        if (attempts >= 2 &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        ) return false

        preferences.edit().putInt("notification_request_attempts", attempts + 1).apply()
        ActivityCompat.requestPermissions(activity, arrayOf(permission), NOTIFICATION_REQUEST_CODE)
        return true
    }

}
