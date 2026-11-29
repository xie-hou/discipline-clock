package com.discipline.clock.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.discipline.clock.data.ActiveSessionState
import com.discipline.clock.data.AppRule
import com.discipline.clock.data.DailyStats
import com.discipline.clock.data.LockIntentExtras
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.data.SessionPhase
import com.discipline.clock.lock.LockActivity
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val masterEnabled by RuleStorage.masterEnabled.collectAsState()
    val activeSession by RuleStorage.activeSession.collectAsState()
    val dailyStats by RuleStorage.dailyStats.collectAsState()
    val rules by RuleStorage.rules.collectAsState()
    var permissions by remember(context) { mutableStateOf(readPermissions(context)) }
    var addingRule by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AppRule?>(null) }
    var deletingRule by remember { mutableStateOf<AppRule?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    DisposableEffect(context, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissions = readPermissions(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("强制自律时钟") },
                actions = {
                    Switch(
                        checked = masterEnabled,
                        onCheckedChange = { RuleStorage.setMasterEnabled(context, it) },
                        modifier = Modifier.padding(end = 12.dp)
                            .semantics { contentDescription = "全局总开关" }
                    )
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeSession.phase != SessionPhase.IDLE) {
                item { SessionCard(activeSession) }
            }
            item { StatsCard(dailyStats) }
            item {
                PermissionsCard(permissions) { permission ->
                    if (!permission.openSettings(context)) {
                        scope.launch { snackbar.showSnackbar("无法打开${permission.title}设置") }
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        if (!launchLockDemo(context)) {
                            scope.launch { snackbar.showSnackbar("暂时无法打开锁定演示") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("一键体验锁定效果") }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("受控应用规则", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { addingRule = true }) { Text("添加规则") }
                }
            }
            if (rules.isEmpty()) {
                item { Text("还没有规则。添加应用后，即可为它设置使用时限。") }
            }
            items(rules, key = { it.packageName }) { rule ->
                RuleCard(
                    rule = rule,
                    onToggle = { RuleStorage.upsertRule(context, rule.copy(enabled = it)) },
                    onEdit = { editingRule = rule },
                    onDelete = { deletingRule = rule }
                )
            }
        }
    }

    if (addingRule || editingRule != null) {
        val closeEditor = { addingRule = false; editingRule = null }
        RuleEditorDialog(
            initialRule = editingRule,
            configuredPackages = rules.map { it.packageName }.toSet(),
            onDismiss = closeEditor,
            onSave = { rule ->
                RuleStorage.upsertRule(context, rule)
                closeEditor()
            }
        )
    }
    deletingRule?.let { rule ->
        AlertDialog(
            onDismissRequest = { deletingRule = null },
            title = { Text("删除规则？") },
            text = { Text("将移除「${rule.appName}」的自律规则。") },
            confirmButton = {
                TextButton(onClick = {
                    RuleStorage.removeRule(context, rule.packageName)
                    deletingRule = null
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { deletingRule = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun SessionCard(session: ActiveSessionState) {
    val colors = MaterialTheme.colorScheme
    val locked = session.phase == SessionPhase.LOCKED
    val warning = session.phase == SessionPhase.WARNING || locked
    val seconds = if (locked) session.cooldownRemainingSeconds else session.remainingSeconds
    val phaseLabel = when (session.phase) {
        SessionPhase.LOCKED -> "锁定冷却"
        SessionPhase.WARNING -> "即将锁定"
        else -> "计时中"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (warning) colors.tertiaryContainer else colors.primaryContainer,
            contentColor = if (warning) colors.onTertiaryContainer else colors.onPrimaryContainer
        )
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (session.isBegBonusMode) "$phaseLabel · 加时" else phaseLabel)
            Text(session.appName, style = MaterialTheme.typography.titleLarge)
            Text(
                String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60),
                style = MaterialTheme.typography.displaySmall,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun StatsCard(stats: DailyStats) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("今日自律战绩", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("锁定次数", stats.totalLocksTriggered, Modifier.weight(1f))
                Stat("求饶成功次数", stats.totalBegSuccessCount, Modifier.weight(1f))
                Stat("累计求饶点击数", stats.totalBegTapsCount, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: Int, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$value", style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace)
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

private data class PermissionStatus(
    val title: String,
    val granted: Boolean,
    val openSettings: (Context) -> Boolean,
    val required: Boolean = true
)

private fun readPermissions(context: Context): List<PermissionStatus> = listOf(
    PermissionStatus("无障碍服务", PermissionHelper.isAccessibilityEnabled(context), PermissionHelper::openAccessibilitySettings),
    PermissionStatus("悬浮窗权限", PermissionHelper.canDrawOverlays(context), PermissionHelper::openOverlaySettings),
    PermissionStatus("通知权限", PermissionHelper.hasNotificationPermission(context), PermissionHelper::openNotificationSettings,
        required = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU),
    PermissionStatus("忽略电池优化", PermissionHelper.isIgnoringBatteryOptimizations(context), PermissionHelper::openBatteryOptimizationSettings)
)

@Composable
private fun PermissionsCard(permissions: List<PermissionStatus>, onOpen: (PermissionStatus) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("权限状态自检", style = MaterialTheme.typography.titleMedium)
            permissions.forEach { permission ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(permission.title, Modifier.weight(1f))
                    when {
                        !permission.required -> Text("无需授权")
                        permission.granted -> Text("已开启", color = MaterialTheme.colorScheme.primary)
                        else -> {
                            Text("未开启", color = MaterialTheme.colorScheme.tertiary)
                            TextButton(onClick = { onOpen(permission) }) { Text("去开启") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleCard(rule: AppRule, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(rule.appName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Switch(rule.enabled, onToggle, Modifier.semantics { contentDescription = "${rule.appName}规则开关" })
            }
            Text("单次上限 ${durationLabel(rule.singleSessionLimitSeconds)} · 冷却 ${durationLabel(rule.cooldownSeconds)}")
            Text("求饶 ${rule.begTapTarget} 次 → 解放 ${durationLabel(rule.begBonusSeconds)}")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEdit) { Text("编辑") }
                TextButton(onClick = onDelete) { Text("删除") }
            }
        }
    }
}

@Composable
private fun RuleEditorDialog(
    initialRule: AppRule?,
    configuredPackages: Set<String>,
    onDismiss: () -> Unit,
    onSave: (AppRule) -> Unit
) {
    var draft by remember(initialRule) { mutableStateOf(initialRule) }
    var pickingApp by remember(initialRule) { mutableStateOf(initialRule == null) }
    val rule = draft

    if (pickingApp || rule == null) {
        AppPickerDialog(
            configuredPackages = configuredPackages,
            onDismiss = { if (rule == null) onDismiss() else pickingApp = false },
            onSelect = { app ->
                draft = rule?.copy(packageName = app.packageName, appName = app.appName) ?: app
                pickingApp = false
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialRule == null) "添加规则" else "编辑规则") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(rule.appName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (initialRule == null) {
                        TextButton(onClick = { pickingApp = true }) { Text("更换应用") }
                    }
                }
                RuleStepper("单次允许时长", rule.singleSessionLimitSeconds, 15, 3_600, 15,
                    listOf(15, 60, 300, 900, 1_800, 2_700), ::durationLabel, testPreset = 15
                ) { draft = rule.copy(singleSessionLimitSeconds = it) }
                RuleStepper("锁定冷却时长", rule.cooldownSeconds, 30, 3_600, 30,
                    listOf(30, 300, 600, 900), ::durationLabel, testPreset = 30
                ) { draft = rule.copy(cooldownSeconds = it) }
                RuleStepper("求饶点击次数", rule.begTapTarget, 1, 500, 1,
                    listOf(15, 50, 100, 200), { "${it}次" }, testPreset = 15
                ) { draft = rule.copy(begTapTarget = it) }
                RuleStepper("点满解放时长", rule.begBonusSeconds, 60, 3_600, 60,
                    listOf(600), ::durationLabel
                ) { draft = rule.copy(begBonusSeconds = it) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("当天越求越难", Modifier.weight(1f))
                    Switch(rule.escalateBegTaps, { draft = rule.copy(escalateBegTaps = it) },
                        Modifier.semantics { contentDescription = "当天越求越难" })
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(rule) }) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    presets: List<Int>,
    format: (Int) -> String,
    testPreset: Int? = null,
    onChange: (Int) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            presets.forEach { preset ->
                FilterChip(
                    selected = value == preset,
                    onClick = { onChange(preset) },
                    label = { Text(format(preset) + if (preset == testPreset) "(测试)" else "") }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { onChange((value - step).coerceAtLeast(min)) },
                enabled = value > min,
                modifier = Modifier.semantics { contentDescription = "减少$label" }
            ) { Text("−") }
            Text(format(value), Modifier.weight(1f), textAlign = TextAlign.Center)
            TextButton(
                onClick = { onChange((value + step).coerceAtMost(max)) },
                enabled = value < max,
                modifier = Modifier.semantics { contentDescription = "增加$label" }
            ) { Text("+") }
        }
    }
}

@Composable
private fun AppPickerDialog(
    configuredPackages: Set<String>,
    onDismiss: () -> Unit,
    onSelect: (AppRule) -> Unit
) {
    val context = LocalContext.current.applicationContext
    var query by rememberSaveable { mutableStateOf("") }
    val apps by produceState<List<AppRule>?>(null, context) {
        value = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
    }
    val filteredApps = remember(apps, configuredPackages, query) {
        apps?.filter { it.packageName !in configuredPackages && it.appName.contains(query.trim(), ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择已安装应用") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("搜索应用名称") },
                    singleLine = true
                )
                when {
                    filteredApps == null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                    filteredApps.isEmpty() -> Text("没有找到可添加的应用。")
                    else -> LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            Column(Modifier.fillMaxWidth().clickable { onSelect(app) }.padding(vertical = 10.dp)) {
                                Text(app.appName, style = MaterialTheme.typography.bodyLarge)
                                Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private fun loadLaunchableApps(context: Context): List<AppRule> {
    val manager = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val collator = Collator.getInstance()
    @Suppress("DEPRECATION")
    return manager.queryIntentActivities(launcher, 0)
        .asSequence()
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
        .map { AppRule(it.activityInfo.packageName, it.loadLabel(manager).toString()) }
        .sortedWith { first, second -> collator.compare(first.appName, second.appName) }
        .toList()
}

private fun durationLabel(seconds: Int): String = when {
    seconds < 60 -> "${seconds}秒"
    seconds % 60 == 0 -> "${seconds / 60}分钟"
    else -> "${seconds / 60}分${seconds % 60}秒"
}

private fun launchLockDemo(context: Context): Boolean {
    val intent = Intent(context, LockActivity::class.java).apply {
        putExtra(LockIntentExtras.EXTRA_PACKAGE_NAME, "")
        putExtra(LockIntentExtras.EXTRA_APP_NAME, "抖音（演示）")
        putExtra(LockIntentExtras.EXTRA_COOLDOWN_END_MS, System.currentTimeMillis() + 120_000L)
        putExtra(LockIntentExtras.EXTRA_BEG_TAP_TARGET, 15)
        putExtra(LockIntentExtras.EXTRA_BEG_BONUS_SECONDS, 600)
        putExtra(LockIntentExtras.EXTRA_TODAY_BEG_COUNT, 0)
    }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
