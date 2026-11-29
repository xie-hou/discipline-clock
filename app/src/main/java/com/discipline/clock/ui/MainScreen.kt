package com.discipline.clock.ui

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.discipline.clock.data.ActiveSessionState
import com.discipline.clock.data.AppCategory
import com.discipline.clock.data.AppRule
import com.discipline.clock.data.AutoUnlockSchedule
import com.discipline.clock.data.ChineseAppCatalog
import com.discipline.clock.data.DailyStats
import com.discipline.clock.data.InstalledAppInfo
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.data.SessionPhase
import com.discipline.clock.ui.theme.CanvasGray
import com.discipline.clock.ui.theme.CardOutline
import com.discipline.clock.ui.theme.ReadyGreen
import com.discipline.clock.ui.theme.ScheduleOrange
import com.discipline.clock.update.AppUpdater
import com.discipline.clock.update.ReleaseInfo
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MainScreen(
    missingPermissions: List<PermissionHelper.Permission>,
    onOpenPermission: () -> Boolean
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val masterEnabled by RuleStorage.masterEnabled.collectAsState()
    val activeSession by RuleStorage.activeSession.collectAsState()
    val dailyStats by RuleStorage.dailyStats.collectAsState()
    val rules by RuleStorage.rules.collectAsState()
    val schedule by RuleStorage.autoUnlockSchedule.collectAsState()
    var scanRevision by remember { mutableStateOf(0) }
    val today by produceState(LocalDate.now(), scanRevision) {
        while (true) {
            value = LocalDate.now()
            delay(30_000L)
        }
    }
    val scan by produceState<Result<List<InstalledAppInfo>>?>(null, scanRevision) {
        value = withContext(Dispatchers.IO) { runCatching { ChineseAppCatalog.scanInstalledApps(context) } }
    }
    val appsByCategory = remember(scan) { scan?.getOrNull()?.groupBy { it.category }.orEmpty() }
    val enabledPackages = remember(rules) { rules.filter { it.enabled }.mapTo(mutableSetOf()) { it.packageName } }
    var activeCategory by rememberSaveable { mutableStateOf<AppCategory?>(null) }
    var previewingLock by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    var addingRule by rememberSaveable { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<AppRule?>(null) }
    var deletingRule by remember { mutableStateOf<AppRule?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notify: (String) -> Unit = { message -> scope.launch { snackbar.showSnackbar(message) } }
    val updater = rememberUpdateAction(notify)

    DisposableEffect(lifecycle) {
        var paused = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> paused = true
                Lifecycle.Event.ON_RESUME -> if (paused) { paused = false; scanRevision++ }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            Surface(color = CanvasGray) {
                DashboardHeader(masterEnabled, {
                    RuleStorage.setMasterEnabled(context, it)
                }, { previewingLock = true })
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item("permissions") {
                PermissionsCard(missingPermissions) {
                    if (!onOpenPermission()) notify("无法打开权限设置，请在系统设置中手动开启")
                }
            }
            item("schedule") {
                StaggeredEntry(45) {
                    ScheduleCard(schedule, today, { pickingTime = true }) { enabled ->
                        RuleStorage.setAutoUnlockSchedule(context, enabled, schedule.hour, schedule.minute)
                    }
                }
            }
            if (activeSession.phase != SessionPhase.IDLE) item("session") { SessionCard(activeSession) }
            item("categories") {
                StaggeredEntry(100) {
                    SectionHeading("一键分类速锁", "选一类快速添加规则，或点开卡片逐个调整。")
                }
            }
            if (scan == null) item("scanning") { SecondaryText("正在识别本机应用…") }
            if (scan?.isFailure == true) item("scan-failed") {
                TextButton(onClick = { scanRevision++ }) { Text("应用扫描失败，点击重试") }
            }
            items(QuickCategories, key = { it.name }) { category ->
                val apps = appsByCategory[category].orEmpty()
                val enabledCount = apps.count { it.packageName in enabledPackages }
                CategoryCard(category, apps.size, enabledCount, scan?.isSuccess == true,
                    onOpen = { activeCategory = category },
                    onLockAll = {
                        syncCategory(context, category, apps, apps, null)
                        notify("已启用 ${apps.size} 个应用的规则" + if (masterEnabled) "" else "；请打开总开关生效")
                    }
                )
            }
            item("stats") { StatsCard(dailyStats, today) }
            item("rules") { SectionHeading("已管控应用", "${rules.count { it.enabled }} 条规则已启用") }
            if (rules.isEmpty()) {
                item("no-rules") { DashboardCard { SecondaryText("还没有规则。用分类速锁或添加其他应用开始。") } }
            }
            items(rules, key = { "rule:${it.packageName}" }) { rule ->
                RuleCard(
                    rule = rule,
                    onToggle = { RuleStorage.upsertRule(context, rule.copy(enabled = it)) },
                    onEdit = { editingRule = rule },
                    onDelete = { deletingRule = rule }
                )
            }
            item("add-rule") {
                TextButton(onClick = { addingRule = true }, modifier = Modifier.fillMaxWidth()) { Text("＋ 添加其他应用") }
            }
            item("update") {
                TextButton(onClick = updater.check, enabled = updater.enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(updater.label)
                }
            }
        }
    }

    if (previewingLock) LockPreview { previewingLock = false }
    if (pickingTime) {
        ScheduleDialog(schedule, onDismiss = { pickingTime = false }) { hour, minute ->
            RuleStorage.setAutoUnlockSchedule(context, true, hour, minute)
            pickingTime = false
        }
    }
    activeCategory?.let { category ->
        if (scan?.isSuccess == true) {
            val apps = appsByCategory[category].orEmpty()
            CategorySheet(category, apps, enabledPackages, onDismiss = { activeCategory = null }) { selected, duration ->
                syncCategory(context, category, apps, selected, duration)
                activeCategory = null
                notify(if (selected.isEmpty()) "已取消该分类的应用规则" else
                    "已同步 ${selected.size} 个应用" + if (masterEnabled) "" else "；请打开总开关生效")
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
private fun DashboardHeader(masterEnabled: Boolean, onToggle: (Boolean) -> Unit, onPreview: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("自律时钟", style = MaterialTheme.typography.headlineLarge)
            SecondaryText(if (masterEnabled) "全局管控已开启" else "全局管控已暂停")
        }
        DashboardSwitch(masterEnabled, onToggle, "全局总开关")
        IconButton(onClick = onPreview) {
            Icon(Icons.Outlined.LockClock, contentDescription = "预览锁屏")
        }
    }
}

@Composable
private fun DashboardCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, CardOutline)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
private fun SectionHeading(title: String, detail: String) {
    Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        SecondaryText(detail)
    }
}

@Composable
private fun SecondaryText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun DashboardSwitch(checked: Boolean, onToggle: (Boolean) -> Unit, label: String, color: Color = ReadyGreen) {
    Switch(
        checked, onToggle,
        modifier = Modifier.semantics { contentDescription = label },
        colors = SwitchDefaults.colors(checkedTrackColor = color, uncheckedTrackColor = CanvasGray)
    )
}

@Composable
private fun StaggeredEntry(delayMillis: Long, content: @Composable () -> Unit) {
    var entered by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!entered) { delay(delayMillis); entered = true } }
    val fraction by animateFloatAsState(if (entered) 1f else 0f, tween(260, easing = FastOutSlowInEasing), label = "entry")
    Column(Modifier.graphicsLayer { alpha = fraction; translationY = (1f - fraction) * 8.dp.toPx() }) { content() }
}

@Composable
private fun Modifier.springPress(interaction: MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val fraction by animateFloatAsState(
        if (pressed) 1f else 0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "press"
    )
    return graphicsLayer { scaleX = 1f + 0.04f * fraction; scaleY = 1f - 0.07f * fraction }
}

@Composable
private fun PrimaryCapsule(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Button(onClick = onClick, modifier = modifier.springPress(interaction), shape = CircleShape,
        interactionSource = interaction) { Text(label) }
}

@Composable
private fun PermissionsCard(missing: List<PermissionHelper.Permission>, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = Spring.DampingRatioMediumBouncy))) {
        if (missing.isEmpty()) {
            Surface(shape = CircleShape, color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CheckCircleOutline, null, Modifier.size(16.dp))
                    Text("已全面就绪", style = MaterialTheme.typography.labelMedium)
                }
            }
        } else {
            DashboardCard {
                Text("权限向导", style = MaterialTheme.typography.titleMedium)
                SecondaryText("下一项：${missing.first().title}。开启后返回这里继续。")
                PrimaryCapsule("一键前往开启（还差 ${missing.size} 项）", onOpen, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ScheduleCard(schedule: AutoUnlockSchedule, today: LocalDate, onPick: () -> Unit, onToggle: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    DashboardCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentIcon(Icons.Outlined.AccessTime, colors.tertiaryContainer, colors.onTertiaryContainer)
            Text("定时自动完全解锁", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            DashboardSwitch(schedule.enabled, onToggle, "定时自动完全解锁", ScheduleOrange)
        }
        Surface(shape = RoundedCornerShape(16.dp), color = CanvasGray, onClick = onPick) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(targetState = schedule.formattedTime(), label = "scheduled time") { time ->
                    Text(time, style = MaterialTheme.typography.headlineLarge, fontFamily = FontFamily.Monospace)
                }
                Column(Modifier.weight(1f)) {
                    val day = if (schedule.enabled) scheduleDayLabel(schedule.targetEpochMs, today) else "未开启"
                    Text(if (schedule.enabled) "${day}自动完全解锁" else day, style = MaterialTheme.typography.labelLarge)
                    SecondaryText("点此设置时间")
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = colors.onSurfaceVariant)
            }
        }
        SecondaryText("到点关闭全局管控，解除现有锁定；应用规则会保留。")
    }
}

private fun scheduleDayLabel(epochMs: Long, today: LocalDate): String {
    val target = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
    return when (target) {
        today -> "今天"
        today.plusDays(1) -> "次日"
        else -> "${target.monthValue}月${target.dayOfMonth}日"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleDialog(schedule: AutoUnlockSchedule, onDismiss: () -> Unit, onSave: (Int, Int) -> Unit) {
    var hourInput by rememberSaveable { mutableStateOf(twoDigits(schedule.hour)) }
    var minuteInput by rememberSaveable { mutableStateOf(twoDigits(schedule.minute)) }
    val hour = hourInput.toIntOrNull()?.takeIf { it in 0..23 }
    val minute = minuteInput.toIntOrNull()?.takeIf { it in 0..59 }
    val now = LocalTime.now()
    val morningPreset = if (now < LocalTime.of(8, 0)) "今天 08:00" else "次日 08:00"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择解锁时间") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(22 to "22:00", 23 to "23:00", 8 to morningPreset).forEach { (preset, label) ->
                        FilterChip(selected = hour == preset && minute == 0,
                            onClick = { hourInput = twoDigits(preset); minuteInput = "00" }, label = { Text(label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeField("小时", hourInput, hour == null, Modifier.weight(1f)) { hourInput = it }
                    Text(":", style = MaterialTheme.typography.titleLarge)
                    TimeField("分钟", minuteInput, minute == null, Modifier.weight(1f)) { minuteInput = it }
                }
                if (hour != null && minute != null) {
                    val day = if (LocalTime.of(hour, minute) > now) "今天" else "次日"
                    SecondaryText("将在 $day ${twoDigits(hour)}:${twoDigits(minute)} 自动完全解锁。")
                } else {
                    SecondaryText("请输入有效时间：小时 00–23，分钟 00–59。")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = hour != null && minute != null, onClick = {
                if (hour != null && minute != null) onSave(hour, minute)
            }) { Text("保存并开启") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')

@Composable
private fun TimeField(label: String, value: String, invalid: Boolean, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) onChange(it) },
        modifier = modifier, label = { Text(label) }, isError = invalid && value.isNotEmpty(), singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = RoundedCornerShape(14.dp)
    )
}

@Composable
private fun SessionCard(session: ActiveSessionState) {
    val colors = MaterialTheme.colorScheme
    val locked = session.phase == SessionPhase.LOCKED
    val phaseColor = when (session.phase) {
        SessionPhase.LOCKED -> colors.onErrorContainer
        SessionPhase.WARNING -> colors.onTertiaryContainer
        else -> colors.onPrimaryContainer
    }
    val seconds = if (locked) session.cooldownRemainingSeconds else session.remainingSeconds
    val remainingFraction by animateFloatAsState(
        (session.remainingSeconds.toFloat() / session.limitSeconds.coerceAtLeast(1)).coerceIn(0f, 1f),
        tween(400, easing = FastOutSlowInEasing), label = "session progress"
    )
    val phaseLabel = when (session.phase) {
        SessionPhase.LOCKED -> "锁定冷却"
        SessionPhase.WARNING -> "即将锁定"
        else -> "计时中"
    }
    DashboardCard {
        Text(if (session.isBegBonusMode) "$phaseLabel · 加时" else phaseLabel, color = phaseColor)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(session.appName, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            AnimatedContent(targetState = seconds, label = "countdown") { remaining ->
                Text(String.format(Locale.ROOT, "%02d:%02d", remaining / 60, remaining % 60),
                    style = MaterialTheme.typography.headlineLarge, fontFamily = FontFamily.Monospace)
            }
        }
        if (!locked && session.limitSeconds > 0) {
            LinearProgressIndicator(progress = { remainingFraction }, modifier = Modifier.fillMaxWidth(),
                color = if (session.phase == SessionPhase.WARNING) ScheduleOrange else colors.primary,
                trackColor = CanvasGray)
        }
    }
}

@Composable
private fun StatsCard(stats: DailyStats, today: LocalDate) {
    DashboardCard {
        Text("今日自律战绩", style = MaterialTheme.typography.titleMedium)
        HorizontalDivider(color = CardOutline)
        val hasTodayStats = stats.dateKey == today.toString()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("触发锁定", if (hasTodayStats) stats.totalLocksTriggered else 0, Modifier.weight(1f))
            Stat("求饶成功", if (hasTodayStats) stats.totalBegSuccessCount else 0, Modifier.weight(1f))
            Stat("求饶点击", if (hasTodayStats) stats.totalBegTapsCount else 0, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(label: String, value: Int, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$value", style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace)
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val QuickCategories = listOf(AppCategory.VIDEO, AppCategory.GAME, AppCategory.NOVEL, AppCategory.SOCIAL)

@Composable
private fun AccentIcon(icon: ImageVector, container: Color, tint: Color) {
    Icon(icon, null, Modifier.size(38.dp).background(container, RoundedCornerShape(12.dp)).padding(8.dp), tint = tint)
}

@Composable
private fun CategoryCard(
    category: AppCategory,
    installed: Int,
    enabledCount: Int,
    scanned: Boolean,
    onOpen: () -> Unit,
    onLockAll: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val (icon, container, tint) = when (category) {
        AppCategory.VIDEO -> Triple(Icons.Outlined.VideoLibrary, colors.primaryContainer, colors.onPrimaryContainer)
        AppCategory.GAME -> Triple(Icons.Outlined.SportsEsports, Color(0xFFF2EEFF), Color(0xFF594296))
        AppCategory.NOVEL -> Triple(Icons.AutoMirrored.Outlined.MenuBook, colors.tertiaryContainer, colors.onTertiaryContainer)
        else -> Triple(Icons.Outlined.Groups, colors.secondaryContainer, colors.onSecondaryContainer)
    }
    val cardInteraction = remember { MutableInteractionSource() }
    val actionInteraction = remember { MutableInteractionSource() }
    val allEnabled = installed > 0 && installed == enabledCount
    val actionColor by animateColorAsState(
        if (allEnabled) colors.secondaryContainer else colors.primaryContainer, label = "category status"
    )
    DashboardCard(
        Modifier.springPress(cardInteraction).clip(RoundedCornerShape(24.dp)).clickable(
            enabled = scanned, role = Role.Button, onClickLabel = "管理${category.displayName}",
            interactionSource = cardInteraction, indication = LocalIndication.current, onClick = onOpen
        )
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentIcon(icon, container, tint)
            Column(Modifier.weight(1f)) {
                Text(category.displayName, style = MaterialTheme.typography.titleMedium)
                SecondaryText(if (scanned) "已安装 $installed · 已锁定 $enabledCount" else "等待扫描")
            }
            Button(
                onClick = onLockAll, enabled = scanned && installed > 0 && !allEnabled,
                modifier = Modifier.springPress(actionInteraction), shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = actionColor, contentColor = colors.onPrimaryContainer,
                    disabledContainerColor = if (allEnabled) actionColor else CanvasGray,
                    disabledContentColor = if (allEnabled) colors.onSecondaryContainer else colors.onSurfaceVariant
                ),
                interactionSource = actionInteraction
            ) {
                Text(when { allEnabled -> "已全锁"; scanned && installed == 0 -> "未安装"; else -> "一键全锁" })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CategorySheet(
    category: AppCategory,
    apps: List<InstalledAppInfo>,
    enabledPackages: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<InstalledAppInfo>, Int?) -> Unit
) {
    var selected by rememberSaveable(category) {
        mutableStateOf(ArrayList(apps.map { it.packageName }.filter { it in enabledPackages }))
    }
    var duration by rememberSaveable(category) { mutableStateOf<Int?>(null) }
    val visibleSelection = apps.count { it.packageName in selected }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(category.displayName, style = MaterialTheme.typography.titleLarge)
            SecondaryText(category.subtitle)
            if (apps.isEmpty()) {
                SecondaryText("本机没有安装这一分类的应用。")
                TextButton(onClick = onDismiss) { Text("关闭") }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(enabled = visibleSelection < apps.size,
                        onClick = { selected = ArrayList(apps.map { it.packageName }) }) { Text("全选") }
                    TextButton(enabled = visibleSelection > 0,
                        onClick = { selected = arrayListOf() }) { Text("全部取消") }
                    Text("已选 $visibleSelection/${apps.size}", Modifier.padding(12.dp),
                        style = MaterialTheme.typography.labelLarge)
                }
                LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 320.dp)) {
                    items(apps, key = { it.packageName }) { app ->
                        val checked = app.packageName in selected
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                            value = checked, role = Role.Checkbox,
                            onValueChange = { select ->
                                selected = ArrayList(if (select) selected + app.packageName else selected - app.packageName)
                            }
                        ), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(end = 10.dp))
                            Text(app.appName, style = MaterialTheme.typography.bodyLarge)
                        }
                        HorizontalDivider(color = CardOutline)
                    }
                }
                Text("单次允许时长", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15 to "15秒测试", 900 to "15分钟", 1800 to "30分钟").forEach { (seconds, label) ->
                        FilterChip(selected = duration == seconds, enabled = visibleSelection > 0,
                            onClick = { duration = if (duration == seconds) null else seconds }, label = { Text(label) })
                    }
                }
                SecondaryText(when {
                    visibleSelection == 0 -> "确认后移除此分类中已安装应用的规则。"
                    duration == null -> "新规则默认 15 分钟；已有规则保留原时长。"
                    else -> "所选时长会应用到所有已勾选的应用。"
                })
                PrimaryCapsule("确认同步", { onConfirm(apps.filter { it.packageName in selected }, duration) },
                    Modifier.fillMaxWidth())
            }
        }
    }
}

private fun syncCategory(
    context: Context,
    category: AppCategory,
    apps: List<InstalledAppInfo>,
    selected: List<InstalledAppInfo>,
    duration: Int?
) {
    RuleStorage.syncCategoryApps(context, category, selected, apps.map { it.packageName }.toSet(), duration ?: 900)
    if (duration != null) {
        selected.forEach { app ->
            RuleStorage.getRule(app.packageName)?.takeIf { it.singleSessionLimitSeconds != duration }?.let { rule ->
                RuleStorage.upsertRule(context, rule.copy(singleSessionLimitSeconds = duration))
            }
        }
    }
}

@Composable
private fun RuleCard(rule: AppRule, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    DashboardCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(rule.appName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            DashboardSwitch(rule.enabled, onToggle, "${rule.appName}规则开关")
        }
        SecondaryText("单次上限 ${durationLabel(rule.singleSessionLimitSeconds)} · 冷却 ${durationLabel(rule.cooldownSeconds)}")
        SecondaryText("求饶 ${rule.begTapTarget} 次，点满加时 ${durationLabel(rule.begBonusSeconds)}")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onEdit) { Text("编辑") }
            TextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.onErrorContainer) }
        }
    }
}

private data class UpdateAction(val label: String, val enabled: Boolean, val check: () -> Unit)

private val ReleaseSaver = listSaver<ReleaseInfo?, Any>(
    save = { release -> release?.let { listOf(it.tagName, it.title, it.notes, it.apkDownloadUrl) }.orEmpty() },
    restore = { ReleaseInfo(it[0] as String, it[1] as String, it[2] as String, it[3] as String, true) }
)

@Composable
private fun rememberUpdateAction(notify: (String) -> Unit): UpdateAction {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val version = remember(context) { AppUpdater.getCurrentVersionName(context).removePrefix("v") }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var release by rememberSaveable(stateSaver = ReleaseSaver) { mutableStateOf<ReleaseInfo?>(null) }
    var downloadError by rememberSaveable { mutableStateOf<String?>(null) }
    val progress = remember { MutableStateFlow(0f) }
    val downloaded by progress.collectAsState()
    val fraction by animateFloatAsState(downloaded, tween(220, easing = FastOutSlowInEasing), label = "download progress")

    release?.let { update ->
        AlertDialog(
            onDismissRequest = { if (!downloading) release = null },
            title = { Text("发现新版本 ${update.tagName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (update.title != update.tagName) Text(update.title, style = MaterialTheme.typography.titleMedium)
                    Text(update.notes.ifBlank { "此版本未提供更新日志。" },
                        Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()))
                    if (downloading) {
                        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                        SecondaryText(if (downloaded >= 1f) "正在打开系统安装界面…" else "正在下载 ${(downloaded * 100).toInt()}%")
                    }
                    downloadError?.let { Text(it, color = MaterialTheme.colorScheme.onErrorContainer) }
                }
            },
            confirmButton = {
                TextButton(enabled = !downloading, onClick = {
                    downloading = true
                    downloadError = null
                    progress.value = 0f
                    scope.launch {
                        try {
                            AppUpdater.downloadAndInstallApk(context, update.apkDownloadUrl) { progress.value = it }
                                .onSuccess {
                                    release = null
                                    notify("已打开系统安装界面，请确认安装")
                                }
                                .onFailure { downloadError = it.localizedMessage ?: "下载失败，请重试。" }
                        } finally {
                            downloading = false
                        }
                    }
                }) { Text(if (downloading) "下载中…" else if (downloadError != null) "重试下载并安装" else "下载并安装") }
            },
            dismissButton = { TextButton(enabled = !downloading, onClick = { release = null }) { Text("稍后") } }
        )
    }

    return UpdateAction(if (checking) "正在检查更新…" else "检查更新 (v$version)", !checking && release == null) {
        if (!checking) {
            checking = true
            downloadError = null
            scope.launch {
                try {
                    AppUpdater.checkLatestRelease(context)
                        .onSuccess {
                            if (it.hasUpdate) release = it else notify("未发现可安装的更新，当前版本 v$version")
                        }
                        .onFailure { notify(it.localizedMessage ?: "无法检查更新，请稍后重试。") }
                } finally {
                    checking = false
                }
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
    var scanRevision by remember { mutableStateOf(0) }
    val scan by produceState<Result<List<InstalledAppInfo>>?>(null, context, scanRevision) {
        value = withContext(Dispatchers.IO) { runCatching { ChineseAppCatalog.scanInstalledApps(context) } }
    }
    val filteredApps = remember(scan, configuredPackages, query) {
        val search = query.trim()
        scan?.getOrNull().orEmpty().filter { app ->
            app.packageName !in configuredPackages &&
                (app.appName.contains(search, ignoreCase = true) || app.packageName.contains(search, ignoreCase = true))
        }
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
                    scan == null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                    scan?.isFailure == true -> TextButton(onClick = { scanRevision++ }) { Text("应用扫描失败，点击重试") }
                    filteredApps.isEmpty() -> Text("没有找到可添加的应用。")
                    else -> LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            Column(Modifier.fillMaxWidth().clickable {
                                onSelect(AppRule(app.packageName, app.appName, category = app.category))
                            }.padding(vertical = 10.dp)) {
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

private fun durationLabel(seconds: Int): String = when {
    seconds < 60 -> "${seconds}秒"
    seconds % 60 == 0 -> "${seconds / 60}分钟"
    else -> "${seconds / 60}分${seconds % 60}秒"
}

@Composable
private fun LockPreview(onDismiss: () -> Unit) {
    val target = 15
    var taps by rememberSaveable { mutableStateOf(0) }
    val progress by animateFloatAsState(taps / target.toFloat(), spring(), label = "preview progress")
    val released = taps >= target
    val accent = if (released) ReadyGreen else ScheduleOrange
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Color(0xFF0B0C10), contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text("锁屏预览", style = MaterialTheme.typography.headlineLarge)
                    Text("仅供体验，不影响规则与战绩", color = Color(0xFFA4A5AE))
                    Box(Modifier.size(166.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxSize(),
                            strokeWidth = 4.dp, color = accent, trackColor = Color(0xFF242731))
                        Text(if (released) "10:00" else "02:00", fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.headlineLarge)
                    }
                    Text(if (released) "预览已解锁" else "抖音 · 锁定冷却", color = accent)
                    if (!released) PrimaryCapsule("求求你让我继续看（$taps/$target）", { taps++ })
                    TextButton(onClick = onDismiss) { Text("退出预览", color = Color.White) }
                }
            }
        }
    }
}
