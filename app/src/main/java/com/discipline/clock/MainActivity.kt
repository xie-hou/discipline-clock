package com.discipline.clock

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.service.MonitorForegroundService
import com.discipline.clock.ui.MainScreen
import com.discipline.clock.ui.PermissionHelper
import com.discipline.clock.ui.theme.DisciplineClockTheme

class MainActivity : ComponentActivity() {
    private val requestNotifications = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RuleStorage.init(this)
        MonitorForegroundService.start(this)
        setContent {
            DisciplineClockTheme { MainScreen() }
        }
        if (savedInstanceState == null && !PermissionHelper.hasNotificationPermission(this)) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
