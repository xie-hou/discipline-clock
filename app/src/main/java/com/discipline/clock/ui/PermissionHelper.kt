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

object PermissionHelper {
    const val NOTIFICATION_REQUEST_CODE = 401

    enum class Permission(val title: String) {
        ACCESSIBILITY("无障碍服务"),
        OVERLAY("悬浮窗"),
        BATTERY("电池优化豁免"),
        NOTIFICATIONS("通知")
    }

    fun missingPermissions(context: Context): List<Permission> = Permission.entries.filterNot { permission ->
        when (permission) {
            Permission.ACCESSIBILITY -> isAccessibilityEnabled(context)
            Permission.OVERLAY -> canDrawOverlays(context)
            Permission.BATTERY -> isIgnoringBatteryOptimizations(context)
            Permission.NOTIFICATIONS -> hasNotificationPermission(context)
        }
    }

    fun findFirstMissingPermission(context: Context): Permission? = missingPermissions(context).firstOrNull()

    fun openNextMissingPermission(activity: Activity): Boolean = when (findFirstMissingPermission(activity)) {
        Permission.ACCESSIBILITY -> openAccessibilitySettings(activity)
        Permission.OVERLAY -> openOverlaySettings(activity)
        Permission.BATTERY -> openBatteryOptimizationSettings(activity)
        Permission.NOTIFICATIONS -> requestNotificationPermission(activity)
        null -> false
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

    fun openAccessibilitySettings(context: Context): Boolean =
        openSettings(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    fun openOverlaySettings(context: Context): Boolean =
        openSettings(context, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri(context))) ||
            openSettings(context, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))

    fun openNotificationSettings(context: Context): Boolean =
        openSettings(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        })

    fun openBatteryOptimizationSettings(context: Context): Boolean =
        openSettings(context, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri(context))) ||
            openSettings(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))

    private fun requestNotificationPermission(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val permission = Manifest.permission.POST_NOTIFICATIONS
        val preferences = activity.getPreferences(Context.MODE_PRIVATE)
        val attempts = preferences.getInt("notification_request_attempts", 0)
        if (attempts >= 2 &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        ) return openNotificationSettings(activity)

        preferences.edit().putInt("notification_request_attempts", attempts + 1).apply()
        ActivityCompat.requestPermissions(activity, arrayOf(permission), NOTIFICATION_REQUEST_CODE)
        return true
    }

    private fun packageUri(context: Context): Uri = Uri.fromParts("package", context.packageName, null)

    private fun openSettings(context: Context, intent: Intent): Boolean = try {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
