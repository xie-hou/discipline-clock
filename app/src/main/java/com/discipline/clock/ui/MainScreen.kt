package com.discipline.clock.ui

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.core.graphics.drawable.toBitmap
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.discipline.clock.data.ActiveSessionState
import com.discipline.clock.data.AppCategory
import com.discipline.clock.data.AppRule
import com.discipline.clock.data.AutoUnlockSchedule
import com.discipline.clock.data.CheatDayConfig
import com.discipline.clock.data.ChineseAppCatalog
import com.discipline.clock.data.InstalledAppInfo
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.lock.LockActivity
import com.discipline.clock.data.SessionPhase
import com.discipline.clock.data.UsageStatsHelper
import com.discipline.clock.service.MonitorForegroundService
import com.discipline.clock.ui.PermissionHelper.Permission
import com.discipline.clock.ui.theme.CardOutline
import com.discipline.clock.ui.theme.DisciplineClockTheme
import com.discipline.clock.ui.theme.LocalClockAtmosphere
import com.discipline.clock.ui.theme.LocalClockFacePalette
import com.discipline.clock.ui.theme.ReadyGreen
import com.discipline.clock.ui.theme.ScheduleOrange
import com.discipline.clock.update.AppUpdater
import com.discipline.clock.update.ReleaseInfo
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ClockTab(val title: String, val icon: ImageVector) {
    DIAL("表盘", Icons.Outlined.AccessTime),
    QUICK("速锁", Icons.Outlined.Bolt),
    SETTINGS("设置", Icons.Outlined.Tune)
}

private enum class Ranking(val title: String) { TODAY("今日时长 ↓"), MONTH("本月时长 ↓"), CATEGORY("热门分类") }

private data class UsageSnapshot(val today: Map<String, Long> = emptyMap(), val month: Map<String, Long> = emptyMap())

@Composable
fun MainScreen(
    missingPermissions: List<PermissionHelper.Permission>,
    pendingPermission: Permission?,
    onOpenPermission: (PermissionHelper.Permission?) -> Unit,
    skinIndex: Int,
    onSelectSkin: (Int) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val soundPreferences = remember(context) { context.getSharedPreferences("clock_ui", Context.MODE_PRIVATE) }
    var sound by remember { mutableStateOf(soundPreferences.getBoolean("mechanical_sound", true)) }
    val toggleSound = {
        sound = !sound
        soundPreferences.edit().putBoolean("mechanical_sound", sound).apply()
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val masterEnabled by RuleStorage.masterEnabled.collectAsState()
    val activeSession by RuleStorage.activeSession.collectAsState()
    val rules by RuleStorage.rules.collectAsState()
    val schedule by RuleStorage.autoUnlockSchedule.collectAsState()
    val cheat by RuleStorage.cheatDayConfig.collectAsState()
    var resumed by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var revision by remember { mutableStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { resumed = true; revision++ }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> resumed = false
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val now by produceState(LocalDateTime.now(), resumed, revision) {
        while (resumed) {
            value = LocalDateTime.now()
            delay(1_000L)
        }
    }
    val today = now.toLocalDate()
    val cheatDay = remember(today, cheat) { RuleStorage.isCheatDayActiveToday() }
    val scan by produceState<Result<List<InstalledAppInfo>>?>(null, context, revision) {
        value = withContext(Dispatchers.IO) { runCatching { ChineseAppCatalog.scanInstalledApps(context) } }
    }
    val apps = scan?.getOrNull().orEmpty()
    val byCategory = remember(apps) { apps.groupBy { it.category } }
    val rulesByPackage = remember(rules) { rules.associateBy { it.packageName } }
    val enabledPackages = remember(rules) { rules.filter { it.enabled }.map { it.packageName }.toSet() }
    val immediatePackages = remember(rules, masterEnabled) {
        rules.filter { masterEnabled && it.enabled && it.singleSessionLimitSeconds == 0 }
            .map { it.packageName }.toSet()
    }
    val usageAuthorized = PermissionHelper.Permission.USAGE !in missingPermissions
    val usage by produceState<UsageSnapshot?>(null, resumed, revision, usageAuthorized, today) {
        if (!usageAuthorized) value = null
        while (resumed && usageAuthorized) {
            value = withContext(Dispatchers.IO) {
                UsageSnapshot(UsageStatsHelper.queryTodayUsageMillis(context), UsageStatsHelper.queryMonthlyUsageMillis(context))
            }
            delay(15_000L)
        }
    }
    val serviceRunning by produceState(false, resumed, revision) {
        while (resumed) {
            value = withContext(Dispatchers.IO) { isMonitorRunning(context) }
            delay(3_000L)
        }
    }
    var tab by rememberSaveable { mutableStateOf(ClockTab.DIAL) }
    var arrival by remember { mutableStateOf<PageArrival?>(null) }
    val selectTab: (ClockTab) -> Unit = { next ->
        if (next != tab) {
            arrival = PageArrival(if (next.ordinal > tab.ordinal) 1 else -1, SystemClock.uptimeMillis())
            tab = next
        }
    }
    var quoteIndex by rememberSaveable { mutableStateOf(0) }
    var ranking by rememberSaveable { mutableStateOf(Ranking.TODAY) }
    var search by rememberSaveable { mutableStateOf("") }
    var categorySheet by rememberSaveable { mutableStateOf<AppCategory?>(null) }
    val activityContext = LocalContext.current
    val previewLock = {
        activityContext.startActivity(Intent(activityContext, LockActivity::class.java)
            .putExtra(LockActivity.EXTRA_IS_PREVIEW, true))
    }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    var editingPackage by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notify: (String) -> Unit = { message -> scope.launch { snackbar.showSnackbar(message) } }
    val dialScroll = rememberLazyListState()
    val quickScroll = rememberLazyListState()
    val settingsScroll = rememberLazyListState()
    val todayUsage = if (usageAuthorized) usage?.today.orEmpty() else emptyMap()
    val periodUsage = if (!usageAuthorized) emptyMap() else when (ranking) {
        Ranking.MONTH -> usage?.month.orEmpty()
        else -> todayUsage
    }
    val topApps = remember(apps, todayUsage) {
        apps.filter { (todayUsage[it.packageName] ?: 0L) > 0L }
            .sortedByDescending { todayUsage[it.packageName] }.take(3)
    }
    val rankedApps = remember(apps, ranking, periodUsage, search) {
        val matching = apps.filter { it.appName.contains(search.trim(), true) || it.packageName.contains(search.trim(), true) }
        if (ranking == Ranking.CATEGORY) {
            matching.sortedWith(compareBy<InstalledAppInfo> { it.category.ordinal }.thenBy { it.popularityRank }.thenBy { it.appName })
        } else {
            matching.sortedWith(compareByDescending<InstalledAppInfo> { periodUsage[it.packageName] ?: 0L }.thenBy { it.appName })
        }
    }
    val maxUsage = remember(periodUsage, apps) { apps.maxOfOrNull { periodUsage[it.packageName] ?: 0L } ?: 0L }
    var showGuardPrompt by rememberSaveable { mutableStateOf(false) }
    val warnIfAccessibilityMissing = {
        if (!PermissionHelper.isAccessibilityEnabled(context)) showGuardPrompt = true
    }
    val toggleApp: (InstalledAppInfo) -> Unit = { app ->
        val current = RuleStorage.rules.value.firstOrNull { it.packageName == app.packageName }
        val enabling = current?.enabled != true
        val rule = current ?: app.defaultRule()
        RuleStorage.upsertRule(context, rule.copy(
            enabled = enabling, singleSessionLimitSeconds = if (enabling) 0 else rule.singleSessionLimitSeconds
        ), activateGuard = enabling)
        if (enabling) {
            warnIfAccessibilityMissing()
            if (RuleStorage.isCheatDayActiveToday()) notify(inactiveRuleNotice(true))
        }
    }
    val usagePermission = { onOpenPermission(PermissionHelper.Permission.USAGE) }
    val toggleCategory: (AppCategory) -> Unit = toggle@{ category ->
        val installed = byCategory[category].orEmpty()
        if (installed.isEmpty()) return@toggle
        val current = RuleStorage.rules.value.associateBy { it.packageName }
        val allEnabled = RuleStorage.masterEnabled.value && installed.all {
            current[it.packageName]?.let { rule -> rule.enabled && rule.singleSessionLimitSeconds == 0 } == true
        }
        syncCategory(context, category, installed, if (allEnabled) emptyList() else installed, if (allEnabled) null else 0)
        if (!allEnabled) warnIfAccessibilityMissing()
        val notice = if (allEnabled) "已取消该分类管控" else "已开启 ${installed.size} 个应用的管控规则"
        notify(if (!allEnabled && RuleStorage.isCheatDayActiveToday()) "$notice；${inactiveRuleNotice(true)}" else notice)
    }

    DisciplineClockTheme(cheatDay, skinIndex) {
        val atmosphere = LocalClockAtmosphere.current
        val updater = rememberUpdateAction(notify)
        val configuration = LocalConfiguration.current
        val pageInset = if (configuration.screenWidthDp <= 465) 14.dp else 20.dp
        val faceHeight = (configuration.screenHeightDp * .34f).coerceIn(178f, 252f).dp
        val dockHaze = remember { HazeState() }
        Box(Modifier.fillMaxSize().background(atmosphere.top)) {
            LiquidGlassScene(dockHaze, resumed) {
            val page = tab
            key(page) {
                LazyColumn(
                    Modifier.widthIn(max = 465.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding(),
                    state = when (page) { ClockTab.DIAL -> dialScroll; ClockTab.QUICK -> quickScroll; ClockTab.SETTINGS -> settingsScroll },
                    contentPadding = PaddingValues(start = pageInset, end = pageInset, top = 8.dp, bottom = 124.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (page) {
                        ClockTab.DIAL -> {
                            layerItem("brand", arrival, 0) {
                                BrandHeader(now, missingPermissions, masterEnabled, serviceRunning, cheatDay,
                                    onOpenPermission, previewLock)
                            }
                            layerItem("hero", arrival, 1) {
                                val dialVisible by remember(dialScroll) {
                                    derivedStateOf { dialScroll.layoutInfo.visibleItemsInfo.any { it.key == "hero" } }
                                }
                                DialHero(now, resumed && dialVisible, masterEnabled, cheatDay, activeSession,
                                    apps.sumOf { todayUsage[it.packageName] ?: 0L }, usageAuthorized && usage != null,
                                    faceHeight, quoteIndex) { quoteIndex = it }
                            }
                            layerItem("home quick lock", arrival, 2) {
                                HomeQuickLocks(byCategory, immediatePackages, scan?.isSuccess == true, toggleCategory)
                            }
                            layerItem("shortcuts", arrival, 3) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ActionCapsule(if (cheatDay) "放纵日 · 生效中" else "放纵日", { selectTab(ClockTab.SETTINGS) }, Modifier.weight(1f), selected = cheatDay, icon = Icons.Outlined.WbSunny)
                                    ActionCapsule(if (schedule.enabled) "${schedule.formattedTime()} 全解锁" else "定时全解锁", { pickingTime = true }, Modifier.weight(1f), icon = Icons.Outlined.AccessTime)
                                }
                            }
                            layerItem("top", arrival, 4) {
                                DashboardCard {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Text("今日时间刺客", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                        Text("Top 3", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    when {
                                        !usageAuthorized -> UsagePermissionPrompt(pendingPermission == null, usagePermission)
                                        usage == null || scan == null -> SecondaryText("正在读取今日使用时长…")
                                        scan?.isFailure == true -> ScanError { revision++ }
                                        topApps.isEmpty() -> SecondaryText("今天还没有可显示的使用记录。")
                                        else -> topApps.forEachIndexed { index, app ->
                                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            UsageRow(app, rulesByPackage[app.packageName]?.enabled == true, todayUsage[app.packageName],
                                                todayUsage[topApps.first().packageName] ?: 0L, index + 1,
                                                { editingPackage = app.packageName }, { toggleApp(app) })
                                        }
                                    }
                                }
                            }
                        }
                        ClockTab.QUICK -> {
                            layerItem("quick header", arrival, 0) { PageHeading("一键速锁", "哪里最容易刷过头，就先给哪里设道界线。") }
                            if (!masterEnabled || cheatDay) layerItem("inactive notice", arrival, 1) { SecondaryText(inactiveRuleNotice(cheatDay)) }
                            QuickCategory.entries.chunked(2).forEachIndexed { row, pair ->
                                layerItem("categories $row", arrival, row + 1) {
                                    QuickCategoryRow(pair, byCategory, enabledPackages, immediatePackages,
                                        scan?.isSuccess == true, { categorySheet = it }, toggleCategory)
                                }
                            }
                            layerItem("filters", arrival, 3) {
                                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("应用时长排行榜", Modifier.padding(horizontal = 4.dp),
                                        style = MaterialTheme.typography.titleLarge)
                                    RankingSelector(ranking) { ranking = it }
                                    OutlinedTextField(search, { search = it.replace("\n", "") }, Modifier.fillMaxWidth(),
                                        maxLines = 3, shape = RoundedCornerShape(20.dp), label = { Text("搜索应用或包名") })
                                    SecondaryText("点锁定立即阻断；点应用可改为单次限时")
                                }
                            }
                            if (!usageAuthorized) layerItem("usage permission", arrival, 3) { DashboardCard { UsagePermissionPrompt(pendingPermission == null, usagePermission) } }
                            if (usageAuthorized && usage == null) layerItem("loading usage", arrival, 3) { SecondaryText("正在读取系统使用时长…") }
                            when {
                                scan == null -> layerItem("scanning", arrival, 3) { SecondaryText("正在扫描本机应用…") }
                                scan?.isFailure == true -> layerItem("scan error", arrival, 3) { DashboardCard { ScanError { revision++ } } }
                                rankedApps.isEmpty() -> layerItem("no apps", arrival, 3) { SecondaryText(if (search.isBlank()) "未发现可管控的应用。" else "没有匹配的应用。") }
                                else -> itemsIndexed(rankedApps, key = { _, app -> app.packageName }) { index, app ->
                                    PageLayer(arrival, 3) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            if (ranking == Ranking.CATEGORY &&
                                                (index == 0 || rankedApps[index - 1].category != app.category)) {
                                                SectionHeading(app.category.displayName, app.category.subtitle)
                                            }
                                            DashboardCard {
                                                UsageRow(app, rulesByPackage[app.packageName]?.enabled == true,
                                                    if (usageAuthorized && usage != null) periodUsage[app.packageName] ?: 0L else null,
                                                    maxUsage,
                                                    if (ranking == Ranking.CATEGORY) null else index + 1,
                                                    { editingPackage = app.packageName }, { toggleApp(app) })
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        ClockTab.SETTINGS -> {
                            layerItem("settings header", arrival, 0) { PageHeading("设置分寸", "自律可以认真，休息也可以。") }
                            layerItem("appearance", arrival, 1) {
                                SkinSelector(skinIndex, onSelectSkin)
                            }
                            layerItem("cheat", arrival, 2) { CheatDayCard(cheat, today, cheatDay,
                                { RuleStorage.toggleWeeklyCheatDay(context, it) }, { RuleStorage.setTodayOneOffCheatDay(context, it) }) }
                            layerItem("sound", arrival, 3) {
                                DashboardCard {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("滚轮机械音", Modifier.weight(1f))
                                        DashboardSwitch(sound, { toggleSound() }, "滚轮机械音")
                                    }
                                }
                            }
                            layerItem("master", arrival, 4) {
                                DashboardCard {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        SectionLabel("全局管控", "关闭后保留应用规则。", Modifier.weight(1f))
                                        DashboardSwitch(masterEnabled, {
                                            RuleStorage.setMasterEnabled(context, it)
                                            if (it) MonitorForegroundService.start(context)
                                        }, "全局管控")
                                    }
                                }
                            }
                            layerItem("inline unlock wheel", arrival, 5) { InlineUnlockWheel(schedule, sound) { hour, minute ->
                                RuleStorage.setAutoUnlockSchedule(context, true, hour, minute)
                                MonitorForegroundService.start(context)
                                notify("已设定自动完全解锁时间")
                            } }
                            layerItem("schedule", arrival, 6) { ScheduleCard(schedule, today, { pickingTime = true }) { enabled ->
                                RuleStorage.setAutoUnlockSchedule(context, enabled, schedule.hour, schedule.minute)
                                if (enabled) MonitorForegroundService.start(context)
                            } }
                            layerItem("permissions", arrival, 7) { PermissionsCard(missingPermissions, pendingPermission, onOpenPermission) }
                            layerItem("preview", arrival, 8) { DashboardCard {
                                SectionHeading("锁屏体验", "体验全屏锁定与求饶互动，规则和战绩保持原样。")
                                ActionCapsule("预览锁屏", previewLock)
                            } }
                            layerItem("updates", arrival, 9) { DashboardCard {
                                SectionHeading("在线更新", "检查 GitHub Releases 上可安装的新版本。")
                                ActionCapsule(updater.label, updater.check, enabled = updater.enabled)
                            } }
                        }
                    }
                }
            }
            }
            Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 19.dp, end = 19.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                SnackbarHost(snackbar)
                FloatingTabs(tab, dockHaze, selectTab)
            }
        }
        if (showGuardPrompt) {
            AlertDialog(
                onDismissRequest = { showGuardPrompt = false },
                title = { Text("无障碍守护尚未开启") },
                text = { Text("锁定规则已保存。开启「分寸」的无障碍服务后，时钟才能识别打开的应用并执行锁定。") },
                confirmButton = {
                    TextButton(onClick = {
                        showGuardPrompt = false
                        onOpenPermission(Permission.ACCESSIBILITY)
                    }) { Text("立即去开启无障碍") }
                },
                dismissButton = { TextButton(onClick = { showGuardPrompt = false }) { Text("稍后") } }
            )
        }
        if (pickingTime) ScheduleTimeSheet(schedule, now.toLocalTime(), sound, { pickingTime = false }) { hour, minute ->
            RuleStorage.setAutoUnlockSchedule(context, true, hour, minute)
            MonitorForegroundService.start(context)
            pickingTime = false
        }
        categorySheet?.let { category ->
            CategorySheet(category, byCategory[category].orEmpty(), enabledPackages, { categorySheet = null }) { selected, duration ->
                syncCategory(context, category, byCategory[category].orEmpty(), selected, duration)
                categorySheet = null
                if (selected.isNotEmpty()) warnIfAccessibilityMissing()
                notify(if (selected.isEmpty()) "已取消该分类管控" else "已同步 ${selected.size} 个应用" +
                    if (RuleStorage.isCheatDayActiveToday()) "；${inactiveRuleNotice(true)}" else "")
            }
        }
        editingPackage?.let { packageName ->
            val initialRule = rulesByPackage[packageName] ?: apps.firstOrNull { it.packageName == packageName }?.defaultRule()
            if (initialRule != null) RuleEditorDialog(initialRule, { editingPackage = null }, { rule ->
                RuleStorage.upsertRule(context, rule, activateGuard = rule.enabled)
                editingPackage = null
                if (rule.enabled) {
                    warnIfAccessibilityMissing()
                    if (RuleStorage.isCheatDayActiveToday()) notify(inactiveRuleNotice(true))
                }
            }, onDelete = if (packageName in rulesByPackage) ({
                RuleStorage.removeRule(context, packageName)
                editingPackage = null
            }) else null)
        }
    }
}

private fun InstalledAppInfo.defaultRule() = AppRule(packageName, appName, singleSessionLimitSeconds = 0, category = category)

private fun inactiveRuleNotice(cheatDay: Boolean) = if (cheatDay) "放纵日生效中，规则已保存" else "规则已保存，打开「设置」中的全局管控后生效"

@Suppress("DEPRECATION")
private fun isMonitorRunning(context: Context): Boolean =
    context.getSystemService(ActivityManager::class.java)?.getRunningServices(Int.MAX_VALUE)
        ?.any { it.service.className == MonitorForegroundService::class.java.name && it.foreground } == true

private val HeaderDate = DateTimeFormatter.ofPattern("M 月 d 日 · EEEE", Locale.CHINA)

@Composable
private fun BrandHeader(
    now: LocalDateTime, missing: List<Permission>, masterEnabled: Boolean, serviceRunning: Boolean,
    cheatDay: Boolean, onPermission: (Permission) -> Unit, onSettings: () -> Unit
) {
    val permission = when {
        Permission.ACCESSIBILITY in missing -> Permission.ACCESSIBILITY
        Permission.OVERLAY in missing -> Permission.OVERLAY
        else -> null
    }
    val active = permission == null && masterEnabled && serviceRunning && !cheatDay
    val label = when {
        permission == Permission.ACCESSIBILITY -> "未开启守护 · 点此开启"
        permission == Permission.OVERLAY -> "未开启悬浮窗 · 点此开启"
        cheatDay -> "放纵日免打扰"
        !masterEnabled -> "后台守护已暂停"
        active -> "后台守护运行中"
        else -> "守护待启动"
    }
    val tint = LocalClockAtmosphere.current.accent
    Column(Modifier.fillMaxWidth().liquidGlass(24.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("分寸 · 专注时钟", fontSize = 22.sp, lineHeight = 26.sp,
                letterSpacing = (-1.1).sp, fontWeight = FontWeight.Bold)
            Text(now.format(HeaderDate), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onSettings) { Text("体验锁屏 ↗", fontSize = 11.sp) }
        }
        Row(Modifier.fillMaxWidth()
            .then(if (permission != null) Modifier.clickable(role = Role.Button) { onPermission(permission) } else Modifier)
            .padding(horizontal = 2.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusDot(when {
                permission != null || cheatDay -> Color(0xFFB77B35)
                active -> Color(0xFF4DA65D)
                else -> Color(0xFF959990)
            })
            Text(label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun DialHero(
    now: LocalDateTime, animate: Boolean, masterEnabled: Boolean, cheatDay: Boolean,
    session: ActiveSessionState, usageMillis: Long, usageAvailable: Boolean, faceHeight: Dp,
    quoteIndex: Int, onQuote: (Int) -> Unit
) {
    val palette = LocalClockFacePalette.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            ParticleClock(now, animate, faceHeight, quoteIndex, onQuote)
            HorizontalDivider(color = palette.track)
            Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(palette.accent, CircleShape))
                    Text("今日屏幕消耗", fontSize = 10.sp, color = palette.muted)
                }
                Text(if (usageAvailable) "${UsageStatsHelper.formatDurationShort(usageMillis)} / 8h 参考线" else "待授权",
                    fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = palette.muted)
            }
            if (masterEnabled && !cheatDay && session.phase != SessionPhase.IDLE) {
                val seconds = if (session.phase == SessionPhase.LOCKED) session.cooldownRemainingSeconds else session.remainingSeconds
                Text("${session.appName} · ${if (session.phase == SessionPhase.LOCKED) "冷却" else "本次剩余"} ${twoDigits(seconds / 60)}:${twoDigits(seconds % 60)}",
                    Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
            }
    }
}

private enum class QuickCategory(val category: AppCategory, val title: String, val fill: Color, val ink: Color, svg: String) {
    VIDEO(AppCategory.VIDEO, "视频", Color(0xFFF9E6DE), Color(0xFFA3422B),
        "M3 9a4 4 0 0 1 4-4h10a4 4 0 0 1 4 4v6a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4z M10 9l5 3-5 3z"),
    GAME(AppCategory.GAME, "游戏", Color(0xFFECE8F4), Color(0xFF55458B),
        "M8 8h8c2 0 3 1 4 4l1 4c.6 2-1 3-2 2l-4-3H9l-4 3c-1 1-2.6 0-2-2l1-4c1-3 2-4 4-4z M7 12h4 M9 10v4 M16 12h1"),
    NOVEL(AppCategory.NOVEL, "小说", Color(0xFFE2F0E8), Color(0xFF286B50),
        "M12 6v14 M3 5c4-1 7 0 9 2 2-2 5-3 9-2v13c-4-1-7 0-9 2-2-2-5-3-9-2z"),
    SOCIAL(AppCategory.SOCIAL, "社交", Color(0xFFE2EFF7), Color(0xFF326384),
        "M20 11a8 8 0 0 1-8 8H5l2-4a8 8 0 1 1 13-4z M9 11h.1 M12 11h.1 M15 11h.1");

    val path = PathParser().parsePathString(svg).toPath()
}

@Composable
private fun CategoryGlyph(style: QuickCategory, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            drawPath(style.path, color, style = Stroke(1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun HomeQuickLocks(apps: Map<AppCategory, List<InstalledAppInfo>>, enabled: Set<String>, ready: Boolean, onToggle: (AppCategory) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("首页一键速锁", Modifier.padding(start = 2.dp), fontSize = 11.sp,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            QuickCategory.entries.forEach { style ->
                val installed = apps[style.category].orEmpty()
                val locked = installed.isNotEmpty() && installed.all { it.packageName in enabled }
                val available = ready && installed.isNotEmpty()
                val tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (available) 1f else .7f)
                Column(Modifier.weight(1f).liquidGlass(19.dp, style.fill, locked)
                    .clickable(enabled = available, role = Role.Button) { onToggle(style.category) }
                    .heightIn(min = 80.dp).padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    CategoryGlyph(style, tint, Modifier.size(23.dp))
                    Text(style.title, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    CategoryStatus(if (locked) "已锁" else if (available) "未锁" else "暂无", locked)
                }
            }
        }
    }
}

@Composable
private fun StatusDot(color: Color) {
    Box(Modifier.size(5.dp).background(color, CircleShape))
}

@Composable
private fun CategoryStatus(label: String, active: Boolean) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        StatusDot(if (active) LocalClockAtmosphere.current.accent else muted.copy(alpha = .55f))
        Text(label, fontSize = 10.sp, color = muted, maxLines = 1)
    }
}

@Composable
private fun FloatingTabs(active: ClockTab, hazeState: HazeState, onSelect: (ClockTab) -> Unit) {
    val atmosphere = LocalClockAtmosphere.current
    val position by animateFloatAsState(active.ordinal.toFloat(), tween(220), label = "glass pill position")
    val shape = RoundedCornerShape(28.dp)
    Surface(Modifier.widthIn(max = 332.dp).fillMaxWidth().liquidGlass(28.dp, dockHaze = hazeState), shape = shape, color = Color.Transparent,
        shadowElevation = 0.dp) {
        Box(Modifier.padding(5.dp)) {
            BoxWithConstraints(Modifier.matchParentSize()) {
                val pillWidth = maxWidth / ClockTab.entries.size
                Box(Modifier.offset(x = pillWidth * position).width(pillWidth).height(maxHeight).liquidGlassPill())
            }
            Row(Modifier.selectableGroup()) {
                ClockTab.entries.forEach { tab ->
                    val selected = tab == active
                    val interaction = remember { MutableInteractionSource() }
                    val tint by animateColorAsState(if (selected) atmosphere.accent else MaterialTheme.colorScheme.onSurfaceVariant, label = "tab tint")
                    Column(Modifier.weight(1f).clip(CircleShape)
                        .selectable(selected, interaction, LocalIndication.current, role = Role.Tab) { onSelect(tab) }
                        .heightIn(min = 48.dp).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(tab.icon, null, Modifier.size(17.dp), tint = tint)
                        Text(tab.title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = tint)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassScene(dockHaze: HazeState, animateWallpaper: Boolean, content: @Composable () -> Unit) {
    val cardHaze = remember { HazeState() }
    Box(Modifier.fillMaxSize().haze(state = dockHaze)) {
        LiquidField(animateWallpaper, Modifier.haze(state = cardHaze))
        CompositionLocalProvider(LocalCardHaze provides cardHaze, content = content)
    }
}

@Composable
private fun PageHeading(title: String, subtitle: String) {
    Column(Modifier.padding(start = 4.dp, top = 8.dp, bottom = 6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        SecondaryText(subtitle)
    }
}

@Composable
private fun SectionLabel(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        SecondaryText(subtitle)
    }
}

@Composable
private fun ActionCapsule(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false, enabled: Boolean = true,
    icon: ImageVector? = null, minHeight: Dp = 35.dp
) {
    val atmosphere = LocalClockAtmosphere.current
    val interaction = remember { MutableInteractionSource() }
    Box(modifier.springPress(interaction).liquidGlass(28.dp).background(if (selected) atmosphere.accent.copy(alpha = .16f) else Color.Transparent)
        .clickable(interaction, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
        .heightIn(min = minHeight).padding(horizontal = 4.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
        val tint = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
            selected -> MaterialTheme.colorScheme.onSurface
            else -> atmosphere.accent
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, Modifier.size(15.dp), tint = tint)
            Text(label, textAlign = TextAlign.Center, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tint)
        }
    }
}

private val appIconCache = ConcurrentHashMap<String, ImageBitmap>()

@Composable
private fun InstalledAppIcon(
    packageName: String,
    appName: String,
    size: Dp = 40.dp
) {
    val context = LocalContext.current
    val atmosphere = LocalClockAtmosphere.current
    val iconBitmap by produceState<ImageBitmap?>(initialValue = appIconCache[packageName], key1 = packageName) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                try {
                    val drawable = context.packageManager.getApplicationIcon(packageName)
                    val px = 128
                    drawable.toBitmap(px, px).asImageBitmap().also {
                        appIconCache[packageName] = it
                    }
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
    val shape = RoundedCornerShape(10.dp)
    val bmp = iconBitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = appName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(shape)
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(atmosphere.dial),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = appName.take(1).ifEmpty { "?" },
                color = atmosphere.accent,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun UsageRow(
    app: InstalledAppInfo, enabled: Boolean, duration: Long?, maxUsage: Long, rank: Int?,
    onEdit: () -> Unit, onToggle: () -> Unit
) {
    val atmosphere = LocalClockAtmosphere.current
    val progress by animateFloatAsState(if (duration != null && maxUsage > 0) (duration.toFloat() / maxUsage).coerceIn(0f, 1f) else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "usage duration")
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (rank != null) Text(rank.toString().padStart(2, '0'), Modifier.widthIn(min = 15.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        InstalledAppIcon(app.packageName, app.appName, size = 28.dp)
        Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = "编辑${app.appName}规则", onClick = onEdit),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (enabled) {
                val rule = RuleStorage.getRule(app.packageName)
                Text(if (rule?.singleSessionLimitSeconds == 0) "立即阻断（点开即锁）"
                    else "单次限时 ${durationLabel(rule?.singleSessionLimitSeconds ?: 0)}",
                    fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(app.appName, Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (duration == null) "时长不可用" else UsageStatsHelper.formatDurationShort(duration),
                    fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (duration != null) Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Color(0xFFEDF0EB))) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(3.dp)
                    .clip(CircleShape).background(atmosphere.accent.copy(alpha = .7f)))
            }
        }
        Checkbox(checked = enabled, onCheckedChange = { onToggle() },
            modifier = Modifier.size(48.dp).semantics { contentDescription = "锁定${app.appName}，取消即单独解锁" })
    }
}

@Composable
private fun RankingSelector(active: Ranking, onSelect: (Ranking) -> Unit) {
    val atmosphere = LocalClockAtmosphere.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(atmosphere.dial).padding(4.dp).selectableGroup()) {
        Ranking.entries.forEach { option ->
            val interaction = remember { MutableInteractionSource() }
            val selected = active == option
            Box(Modifier.weight(1f).springPress(interaction).clip(CircleShape)
                .background(if (selected) atmosphere.accent.copy(alpha = .16f) else Color.Transparent)
                .selectable(selected, interaction, LocalIndication.current, role = Role.Tab) { onSelect(option) }
                .heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                Text(option.title, textAlign = TextAlign.Center, color = atmosphere.accent, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun QuickCategoryRow(
    pair: List<QuickCategory>, apps: Map<AppCategory, List<InstalledAppInfo>>, enabled: Set<String>,
    immediate: Set<String>, ready: Boolean, onOpen: (AppCategory) -> Unit, onToggle: (AppCategory) -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        pair.forEach { style ->
            val installed = apps[style.category].orEmpty()
            val count = installed.count { it.packageName in enabled }
            val allEnabled = installed.isNotEmpty() && installed.all { it.packageName in immediate }
            Column(Modifier.weight(1f).liquidGlass(22.dp, style.fill, allEnabled).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    CategoryGlyph(style, if (LocalLiquidSkin.current.dark) MaterialTheme.colorScheme.onSurface else style.ink,
                        Modifier.size(25.dp))
                    Column {
                        Text(style.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        CategoryStatus(if (ready) "已锁 $count/${installed.size}" else "待扫描", count > 0)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onOpen(style.category) }, enabled = ready, contentPadding = PaddingValues(0.dp)) {
                        Text("管理 ›", fontSize = 12.sp)
                    }
                    TextButton(onClick = { onToggle(style.category) }, enabled = ready && installed.isNotEmpty(),
                        contentPadding = PaddingValues(0.dp)) {
                        Text(if (allEnabled) "全解锁" else "全锁", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CheatDayCard(config: CheatDayConfig, today: LocalDate, active: Boolean, onDay: (Int) -> Unit, onOneOff: (Boolean) -> Unit) {
    val days = listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
        Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY)
    val names = listOf("一", "二", "三", "四", "五", "六", "日")
    val atmosphere = LocalClockAtmosphere.current
    DashboardCard {
        SectionHeading("放纵日", if (active) "今日放纵日生效中，次日零点重新判断。" else "选出每周不受管控的日子。")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            days.forEachIndexed { index, day ->
                val checked = day in config.weeklyDays
                val interaction = remember { MutableInteractionSource() }
                val tint by animateColorAsState(if (checked) atmosphere.accent else atmosphere.dial,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "weekday fill")
                Box(Modifier.weight(1f).springPress(interaction).clip(CircleShape).background(tint)
                    .semantics { contentDescription = "星期${names[index]}" }
                    .toggleable(checked, interaction, LocalIndication.current, role = Role.Checkbox) { onDay(day) }
                    .heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                    Text(names[index], color = if (checked) Color.White else atmosphere.accent, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("今天临时放纵一天", "仅当天有效，不改变每周设置。", Modifier.weight(1f))
            DashboardSwitch(config.oneOffDateKey == today.toString(), onOneOff, "今天临时放纵一天", atmosphere.accent)
        }
    }
}

@Composable
private fun UsagePermissionPrompt(enabled: Boolean, onOpen: () -> Unit) {
    SecondaryText("开启使用情况访问权限，才能查看系统记录的真实使用时长。")
    ActionCapsule("开启使用时长权限", onOpen, enabled = enabled)
}

@Composable
private fun ScanError(onRetry: () -> Unit) {
    SecondaryText("没能读取本机应用列表。")
    TextButton(onClick = onRetry) { Text("重新扫描") }
}

@Composable
private fun DashboardCard(modifier: Modifier = Modifier, inset: Dp = 13.dp, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth().liquidGlass(), shape = RoundedCornerShape(25.dp),
        color = Color.Transparent
    ) {
        Column(Modifier.padding(inset), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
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
    val interaction = remember { MutableInteractionSource() }
    Switch(
        checked, onToggle,
        modifier = Modifier.springPress(interaction).semantics { contentDescription = label },
        interactionSource = interaction,
        colors = SwitchDefaults.colors(checkedTrackColor = color, uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant)
    )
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
private fun PermissionsCard(missing: List<Permission>, pending: Permission?, onOpen: (Permission?) -> Unit) {
    DashboardCard {
        SectionHeading("权限向导", "已就绪 ${Permission.entries.size - missing.size}/${Permission.entries.size} 项")
        if (missing.isNotEmpty()) {
            ActionCapsule(if (pending == null) "一键连续授权" else "正在设置：${pending.title}",
                { onOpen(null) }, enabled = pending == null)
            SecondaryText("在系统页开启权限后返回，会自动进入下一项；跳过的权限可以稍后补开。")
        }
        Permission.entries.forEach { permission ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(permission.title, permission.purpose, Modifier.weight(1f))
                if (permission in missing) TextButton(enabled = pending == null, onClick = { onOpen(permission) }) { Text("开启") }
                else Icon(Icons.Outlined.CheckCircleOutline, "已开启", Modifier.size(22.dp), tint = Color(0xFF176731))
            }
        }
        SecondaryText("开启无障碍后，可以划掉主界面卡片，守护仍在纯后台省电运行。请同时允许后台运行与自启动。")
        SecondaryText("如果切到后台后守护停止，请在系统电池设置中允许后台运行；部分手机还需要允许自启动。")
    }
}

@Composable
private fun ScheduleCard(schedule: AutoUnlockSchedule, today: LocalDate, onPick: () -> Unit, onToggle: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    DashboardCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.AccessTime, null, tint = colors.primary)
            Text("定时自动完全解锁", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            DashboardSwitch(schedule.enabled, onToggle, "定时自动完全解锁", ScheduleOrange)
        }
        Surface(shape = RoundedCornerShape(16.dp), color = colors.surfaceVariant, onClick = onPick) {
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

private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')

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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFFF9FAF7),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 19.dp, end = 19.dp, bottom = 22.dp)) {
            item("header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(category.displayName, Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
                SecondaryText(if (apps.isEmpty()) "本机没有安装这一分类的应用。" else "勾选要锁定的应用，取消勾选即可解锁。")
            }
            if (apps.isNotEmpty()) {
                item("selection") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(enabled = visibleSelection < apps.size,
                            onClick = { selected = ArrayList(apps.map { it.packageName }) }) { Text("全选") }
                        TextButton(enabled = visibleSelection > 0,
                            onClick = { selected = arrayListOf() }) { Text("全部取消") }
                        Text("已选 $visibleSelection/${apps.size}", Modifier.padding(12.dp),
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
                items(apps, key = { it.packageName }) { app ->
                    val checked = app.packageName in selected
                    Row(Modifier.fillMaxWidth().heightIn(min = 38.dp).toggleable(
                        value = checked, role = Role.Checkbox,
                        onValueChange = { select ->
                            selected = ArrayList(if (select) selected + app.packageName else selected - app.packageName)
                        }
                    ), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                        InstalledAppIcon(app.packageName, app.appName, size = 28.dp)
                        Text(app.appName, Modifier.weight(1f), fontSize = 12.sp)
                        Checkbox(checked = checked, onCheckedChange = null)
                    }
                    HorizontalDivider(color = CardOutline)
                }
                item("duration") {
                    Column(Modifier.padding(top = 11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("单次允许时长", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SessionPresets.forEach { (seconds, label) ->
                                FilterChip(selected = duration == seconds, enabled = visibleSelection > 0,
                                    onClick = { duration = if (duration == seconds) null else seconds }, label = { Text(label) })
                            }
                        }
                        SecondaryText(when {
                            visibleSelection == 0 -> "确认后移除此分类中已安装应用的规则。"
                            duration == null -> "新规则立即阻断（点开即锁），已有规则保留原时长。"
                            else -> "所选时长会应用到所有已勾选的应用。"
                        })
                        PrimaryCapsule("应用勾选", { onConfirm(apps.filter { it.packageName in selected }, duration) },
                            Modifier.fillMaxWidth())
                    }
                }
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
    RuleStorage.syncCategoryApps(context, category, selected, apps.map { it.packageName }.toSet(), duration)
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
    initialRule: AppRule,
    onDismiss: () -> Unit,
    onSave: (AppRule) -> Unit,
    onDelete: (() -> Unit)?
) {
    var draft by remember(initialRule.packageName) { mutableStateOf(initialRule) }
    var confirmDelete by remember(initialRule.packageName) { mutableStateOf(false) }
    val rule = draft

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除自律规则？") },
            text = { Text("将移除「${rule.appName}」的自律规则。") },
            confirmButton = { TextButton(onClick = onDelete) { Text("删除") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑规则") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(rule.appName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (onDelete != null) TextButton(onClick = { confirmDelete = true }) { Text("删除规则") }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("启用管控规则", Modifier.weight(1f))
                    DashboardSwitch(rule.enabled, { draft = rule.copy(enabled = it) }, "启用管控规则")
                }
                SecondaryText(if (rule.singleSessionLimitSeconds == 0) "立即阻断（点开即锁）" else "单次限时 ${durationLabel(rule.singleSessionLimitSeconds)}")
                RuleStepper("单次允许时长", rule.singleSessionLimitSeconds, 0, 3_600, 15,
                    SessionPresets.map { it.first }, ::durationLabel, presetLabels = SessionPresets.toMap()
                ) { draft = rule.copy(singleSessionLimitSeconds = it, enabled = rule.enabled || it == 0) }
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
    presetLabels: Map<Int, String> = emptyMap(),
    onChange: (Int) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            presets.forEach { preset ->
                FilterChip(
                    selected = value == preset,
                    onClick = { onChange(preset) },
                    label = { Text(presetLabels[preset] ?: (format(preset) + if (preset == testPreset) "(测试)" else "")) }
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

private val SessionPresets = listOf(0 to "立即阻断（点开即锁）", 15 to "15秒测试", 900 to "15分钟", 1800 to "30分钟")

private fun durationLabel(seconds: Int): String = when {
    seconds < 60 -> "${seconds}秒"
    seconds % 60 == 0 -> "${seconds / 60}分钟"
    else -> "${seconds / 60}分${seconds % 60}秒"
}

@Composable
private fun SkinSelector(selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("外观主题", LiquidSkins[selected].name)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(listOf(0, 2), listOf(1, 3)).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEach { index ->
                        val skin = LiquidSkins[index]
                        val shape = RoundedCornerShape(16.dp)
                        val accent = LocalLiquidSkin.current.accent
                        Box(Modifier.weight(1f).heightIn(min = 60.dp).clip(shape)
                            .background(Brush.linearGradient(listOf(skin.lights[0], skin.lights[1], skin.base)))
                            .border(1.dp, if (selected == index) accent else Color.White.copy(alpha = .4f), shape)
                            .selectable(selected == index, role = Role.RadioButton) { onSelect(index) }
                            .padding(10.dp), contentAlignment = Alignment.Center) {
                            Text(skin.name, color = if (skin.dark) Color.White else skin.ink,
                                fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

private data class PageArrival(val direction: Int, val startedAt: Long)

private fun LazyListScope.layerItem(
    name: String, arrival: PageArrival?, layer: Int, content: @Composable LazyItemScope.() -> Unit
) {
    item(name) {
        PageLayer(arrival, layer) { content() }
    }
}

@Composable
private fun PageLayer(arrival: PageArrival?, layer: Int, content: @Composable () -> Unit) {
    val offset = with(LocalDensity.current) { 36.dp.toPx() }
    val start = arrival?.startedAt?.plus(layer * 38L) ?: 0L
    val initial = ((SystemClock.uptimeMillis() - start) / 250f).coerceIn(0f, 1f)
    val progress = remember(arrival, layer) { androidx.compose.animation.core.Animatable(initial) }
    LaunchedEffect(progress) {
        if (progress.value < 1f) {
            delay((start - SystemClock.uptimeMillis()).coerceAtLeast(0))
            progress.animateTo(1f, tween(((1f - progress.value) * 250).toInt(), easing = FastOutSlowInEasing))
        }
    }
    Box(Modifier.fillMaxWidth().graphicsLayer {
        alpha = progress.value
        translationX = (1f - progress.value) * offset * (arrival?.direction ?: 0)
    }) { content() }
}
