package com.discipline.clock

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.service.MonitorForegroundService
import com.discipline.clock.ui.MainScreen
import com.discipline.clock.ui.PermissionHelper
import com.discipline.clock.ui.theme.DisciplineClockTheme

class MainActivity : ComponentActivity() {
    private val missingPermissions = mutableStateOf(emptyList<PermissionHelper.Permission>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, 0x66000000)
        )
        RuleStorage.init(this)
        MonitorForegroundService.start(this)
        refreshPermissions()
        setContent {
            DisciplineClockTheme {
                MainScreen(missingPermissions.value) {
                    val opened = PermissionHelper.openNextMissingPermission(this)
                    refreshPermissions()
                    opened || missingPermissions.value.isEmpty()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PermissionHelper.NOTIFICATION_REQUEST_CODE) refreshPermissions()
    }

    private fun refreshPermissions() {
        missingPermissions.value = PermissionHelper.missingPermissions(this)
    }
}
