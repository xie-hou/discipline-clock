package com.discipline.clock

import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.service.MonitorForegroundService
import com.discipline.clock.ui.LiquidSkins
import com.discipline.clock.ui.MainScreen
import com.discipline.clock.ui.PermissionHelper
import com.discipline.clock.ui.PermissionHelper.Permission

class MainActivity : ComponentActivity() {
    private val missingPermissions = mutableStateOf(emptyList<Permission>())
    private val pending = mutableStateOf<Permission?>(null)
    private var remaining = emptyList<Permission>()
    private val settings = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        finishPermissionStep()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, 0x66000000)
        )
        RuleStorage.init(this)
        MonitorForegroundService.start(this)
        pending.value = savedInstanceState?.getString("permission_step")?.let(Permission::valueOf)
        remaining = savedInstanceState?.getStringArrayList("permission_remaining").orEmpty().map(Permission::valueOf)
        refreshPermissions()
        val appearancePrefs = getSharedPreferences("clock_ui", MODE_PRIVATE)
        val skin = mutableStateOf(appearancePrefs.getInt("particle_glass_theme", 0).coerceIn(LiquidSkins.indices))
        setContent {
            val dark = LiquidSkins[skin.value].dark
            SideEffect {
                val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
            MainScreen(missingPermissions.value, pending.value, ::startPermissionFlow, skin.value) { index ->
                skin.value = index
                appearancePrefs.edit().putInt("particle_glass_theme", index).apply()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("permission_step", pending.value?.name)
        outState.putStringArrayList("permission_remaining", ArrayList(remaining.map { it.name }))
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PermissionHelper.NOTIFICATION_REQUEST_CODE) finishPermissionStep()
    }

    private fun refreshPermissions() {
        missingPermissions.value = PermissionHelper.missingPermissions(this)
    }

    private fun startPermissionFlow(single: Permission?) {
        if (pending.value != null) return
        refreshPermissions()
        remaining = if (single == null) missingPermissions.value else missingPermissions.value.filter { it == single }
        openNextPermission()
    }

    private fun openNextPermission() {
        while (remaining.isNotEmpty()) {
            val permission = remaining.first()
            remaining = remaining.drop(1)
            if (permission !in missingPermissions.value) continue
            pending.value = permission
            if (PermissionHelper.openPermission(this, permission) { settings.launch(it) }) return
            pending.value = null
            Toast.makeText(this, "无法打开${permission.title}，请在系统设置中开启", Toast.LENGTH_SHORT).show()
        }
    }

    private fun finishPermissionStep() {
        refreshPermissions()
        if (pending.value == null) return
        pending.value = null
        openNextPermission()
    }
}
