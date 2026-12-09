package com.discipline.clock.ui

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.discipline.clock.data.ActiveSessionState
import com.discipline.clock.data.AppCategory
import com.discipline.clock.data.AppRule
import com.discipline.clock.data.CheatDayConfig
import com.discipline.clock.data.ChineseAppCatalog
import com.discipline.clock.data.InstalledAppInfo
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.data.SessionPhase
import com.discipline.clock.data.UnlockChallengeMode
import com.discipline.clock.data.UsageStatsHelper
import com.discipline.clock.lock.LockActivity
import com.discipline.clock.service.MonitorForegroundService
import com.discipline.clock.ui.PermissionHelper.Permission
import com.discipline.clock.ui.theme.DisciplineClockTheme
import com.discipline.clock.ui.theme.LocalClockAtmosphere
import com.discipline.clock.ui.theme.LocalClockFacePalette
import com.discipline.clock.ui.theme.ReadyGreen
import com.discipline.clock.update.AppUpdater
import com.discipline.clock.update.ReleaseInfo
import dev.chrisbanes.haze.HazeState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class ClockTab(val title: String, val icon: ImageVector) {
    DIAL("表盘", Icons.Outlined.AccessTime),
    QUICK("速锁", Icons.Outlined.Bolt),
    SETTINGS("设置", Icons.Outlined.Tune)
}

private enum class Ranking(val title: String) {
    TODAY("今日时长 ↓"), MONTH("本月时长 ↓"), CATEGORY("热门分类"), LOCKED("已锁定")
}

private fun UnlockChallengeMode.displayName(): String = when (this) {
    UnlockChallengeMode.TAP_BEG -> "连点求饶"
    UnlockChallengeMode.ENGLISH_QUIZ -> "英语答题"
}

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
    val excludedPackages by RuleStorage.excludedPackages.collectAsState()
    val defaultUnlockMode by RuleStorage.defaultUnlockMode.collectAsState()
    val englishQuizTarget by RuleStorage.englishQuizTarget.collectAsState()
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
    val monitoredApps = remember(apps, excludedPackages) { apps.filterNot { it.packageName in excludedPackages } }
    val byCategory = remember(monitoredApps) { monitoredApps.groupBy { it.category } }
    val rulesByPackage = remember(rules) { rules.associateBy { it.packageName } }
    val enabledPackages = remember(rules, excludedPackages) {
        rules.filter { it.enabled && it.packageName !in excludedPackages }.map { it.packageName }.toSet()
    }
    val lockedCount = remember(monitoredApps, enabledPackages) { monitoredApps.count { it.packageName in enabledPackages } }
    val immediatePackages = remember(rules, masterEnabled, enabledPackages) {
        rules.filter { masterEnabled && it.packageName in enabledPackages && it.singleSessionLimitSeconds == 0 }
            .map { it.packageName }.toSet()
    }
    val toggleWeeklyCheatDay: (Int) -> Unit = { RuleStorage.toggleWeeklyCheatDay(context, it) }
    val toggleOneOffCheatDay: (Boolean) -> Unit = { RuleStorage.setTodayOneOffCheatDay(context, it) }
    val usageAuthorized = PermissionHelper.Permission.USAGE !in missingPermissions
    val usage by produceState<UsageSnapshot?>(null, resumed, revision, usageAuthorized, today, excludedPackages) {
        if (!usageAuthorized) value = null
        while (resumed && usageAuthorized) {
            value = withContext(Dispatchers.IO) {
                UsageSnapshot(UsageStatsHelper.queryTodayUsageMillis(context, excludedPackages),
                    UsageStatsHelper.queryMonthlyUsageMillis(context, excludedPackages))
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
    var pickingCheatDays by rememberSaveable { mutableStateOf(false) }
    var managingExcluded by rememberSaveable { mutableStateOf(false) }
    val exclusionApps by produceState<Map<String, String>?>(null, managingExcluded, revision) {
        if (managingExcluded) value = withContext(Dispatchers.IO) {
            runCatching { context.packageManager.getInstalledApplications(0) }.getOrDefault(emptyList()).asSequence()
                .filter { it.packageName != context.packageName }
                .associate { info -> info.packageName to runCatching {
                    info.loadLabel(context.packageManager).toString().trim().ifEmpty { info.packageName }
                }.getOrDefault(info.packageName) }
        }
    }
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
    val topApps = remember(monitoredApps, todayUsage) {
        monitoredApps.filter { (todayUsage[it.packageName] ?: 0L) > 0L }
            .sortedByDescending { todayUsage[it.packageName] }.take(3)
    }
    val query = search.trim()
    val rankedApps = remember(monitoredApps, enabledPackages, ranking, periodUsage, query) {
        val matching = monitoredApps.filter {
            (ranking != Ranking.LOCKED || it.packageName in enabledPackages) &&
                (it.appName.contains(query, true) || it.packageName.contains(query, true))
        }
        when (ranking) {
            Ranking.CATEGORY -> matching.sortedWith(compareBy<InstalledAppInfo> { it.category.ordinal }
                .thenBy { it.popularityRank }.thenBy { it.appName })
            else -> matching.sortedWith(compareByDescending<InstalledAppInfo> { periodUsage[it.packageName] ?: 0L }
                .thenBy { it.appName })
        }
    }
    val maxUsage = remember(periodUsage, rankedApps) { rankedApps.maxOfOrNull { periodUsage[it.packageName] ?: 0L } ?: 0L }
    var showGuardPrompt by rememberSaveable { mutableStateOf(false) }
    val warnIfAccessibilityMissing = {
        if (!PermissionHelper.isAccessibilityEnabled(context)) showGuardPrompt = true
    }
    val toggleApp: (InstalledAppInfo) -> Unit = toggle@{ app ->
        if (RuleStorage.isPackageExcluded(app.packageName)) return@toggle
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
    val usagePermission = { onOpenPermission(Permission.USAGE) }
    val toggleCategory: (AppCategory) -> Unit = toggle@{ category ->
        val installed = byCategory[category].orEmpty().filterNot { RuleStorage.isPackageExcluded(it.packageName) }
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
        val viewportHeight = configuration.screenHeightDp.toFloat()
        val faceHeight = minOf(viewportHeight * .29f, viewportHeight - 500f).coerceIn(112f, 226f).dp
        val sceneHaze = remember { HazeState() }
        val dockHaze = remember { HazeState() }
        val wallpaperHaze = remember { HazeState() }
        val wallpaperBackdrop = rememberLiquidBackdrop()
        val dockBackdrop = rememberLiquidBackdrop()
        val sceneBackdrop = rememberLiquidBackdrop()
        val dockClearance = 78.dp
        val sceneOverlayOpen = showGuardPrompt || pickingCheatDays || managingExcluded ||
            categorySheet != null || editingPackage != null || updater.hasOverlay
        Box(Modifier.fillMaxSize().background(atmosphere.top)) {
        Box(Modifier.fillMaxSize().legacyGlassSource(sceneHaze).liquidBackdrop(if (sceneOverlayOpen) sceneBackdrop else null)
            .then(if (sceneOverlayOpen || pickingTime) Modifier.clearAndSetSemantics {} else Modifier)) {
            Box(Modifier.fillMaxSize().legacyGlassSource(dockHaze).liquidBackdrop(dockBackdrop),
                contentAlignment = Alignment.TopCenter) {
            LiquidField(resumed, Modifier.legacyGlassSource(wallpaperHaze).liquidBackdrop(wallpaperBackdrop))
            CompositionLocalProvider(LocalCardHaze provides wallpaperHaze, LocalGlassBackdrop provides wallpaperBackdrop) {
            val page = tab
            key(page) {
                LazyColumn(
                    Modifier.widthIn(max = 465.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding(),
                    state = when (page) { ClockTab.DIAL -> dialScroll; ClockTab.QUICK -> quickScroll; ClockTab.SETTINGS -> settingsScroll },
                    contentPadding = PaddingValues(start = pageInset, end = pageInset, top = 8.dp, bottom = dockClearance),
                    verticalArrangement = Arrangement.spacedBy(if (page == ClockTab.QUICK) 10.dp else 6.dp)
                ) {
                    when (page) {
                        ClockTab.DIAL -> {
                            layerItem("brand", arrival, 0) {
                                BrandHeader(now, missingPermissions, masterEnabled, serviceRunning, cheatDay,
                                    pendingPermission, onOpenPermission)
                            }
                            layerItem("hero", arrival, 1) {
                                val dialVisible by remember(dialScroll) {
                                    derivedStateOf { dialScroll.layoutInfo.visibleItemsInfo.any { it.key == "hero" } }
                                }
                                DialHero(now, resumed && dialVisible, masterEnabled, cheatDay, activeSession,
                                    monitoredApps.sumOf { todayUsage[it.packageName] ?: 0L }, usageAuthorized, usage != null,
                                    pendingPermission == null, usagePermission, faceHeight, quoteIndex) { quoteIndex = it }
                            }
                            layerItem("home quick lock", arrival, 2) {
                                HomeQuickLocks(byCategory, immediatePackages, scan?.isSuccess == true, toggleCategory)
                            }
                            layerItem("shortcuts", arrival, 3) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ActionCapsule(if (cheatDay) "放纵日 · 生效中" else "放纵日", { pickingCheatDays = true }, Modifier.weight(1f), selected = cheatDay, icon = Icons.Outlined.WbSunny)
                                    ActionCapsule(if (schedule.enabled) "${schedule.formattedTime()} 全解锁" else "定时全解锁", { pickingTime = true }, Modifier.weight(1f), icon = Icons.Outlined.AccessTime)
                                }
                            }
                            layerItem("top", arrival, 4) {
                                DashboardCard(inset = 9.dp) {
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
                                        else -> Column {
                                            topApps.forEachIndexed { index, app ->
                                                if (index > 0) GlassDivider()
                                                UsageRow(app, rulesByPackage[app.packageName]?.enabled == true, todayUsage[app.packageName],
                                                    todayUsage[topApps.first().packageName] ?: 0L, index + 1,
                                                    { editingPackage = app.packageName }, { toggleApp(app) }, compact = true)
                                            }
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
                                    RankingSelector(ranking, lockedCount) { ranking = it }
                                    GlassAppSearch(search) { search = it.replace("\n", "") }
                                    SecondaryText("点锁定立即阻断；点应用可改为单次限时")
                                }
                            }
                            if (!usageAuthorized) layerItem("usage permission", arrival, 3) { DashboardCard { UsagePermissionPrompt(pendingPermission == null, usagePermission) } }
                            if (usageAuthorized && usage == null) layerItem("loading usage", arrival, 3) { SecondaryText("正在读取系统使用时长…") }
                            when {
                                scan == null -> layerItem("scanning", arrival, 3) { SecondaryText("正在扫描本机应用…") }
                                scan?.isFailure == true -> layerItem("scan error", arrival, 3) { DashboardCard { ScanError { revision++ } } }
                                rankedApps.isEmpty() -> layerItem("no apps", arrival, 3) { SecondaryText(when {
                                    query.isNotEmpty() -> "没有匹配的应用。"
                                    ranking == Ranking.LOCKED -> "还没有已锁定的应用。"
                                    else -> "未发现可管控的应用。"
                                }) }
                                else -> itemsIndexed(rankedApps, key = { _, app -> app.packageName }) { index, app ->
                                    PageLayer(arrival, 3) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            if (ranking == Ranking.CATEGORY &&
                                                (index == 0 || rankedApps[index - 1].category != app.category)) {
                                                SectionHeading(app.category.displayName, app.category.subtitle)
                                            }
                                            DashboardCard {
                                                Box(Modifier.fillMaxWidth().padding(horizontal = 7.dp)) {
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
                        }
                        ClockTab.SETTINGS -> {
                            if (missingPermissions.isNotEmpty()) {
                                layerItem("permissions", arrival, 0) { PermissionsCard(missingPermissions, pendingPermission, onOpenPermission) }
                            }
                            layerItem("master", arrival, 1) {
                                DashboardCard {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                        SectionLabel("全局管控", "关闭后保留应用规则。", Modifier.weight(1f))
                                        DashboardSwitch(masterEnabled, {
                                            RuleStorage.setMasterEnabled(context, it)
                                            if (it) MonitorForegroundService.start(context)
                                        }, "全局管控")
                                    }
                                    GlassDivider()
                                    Column(Modifier.fillMaxWidth().padding(9.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("锁屏默认挑战", style = MaterialTheme.typography.titleMedium)
                                        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            UnlockChallengeMode.entries.forEach { mode ->
                                                GlassChoice(mode.displayName(), mode == defaultUnlockMode, Modifier.weight(1f)) {
                                                    RuleStorage.setDefaultUnlockMode(context, mode)
                                                }
                                            }
                                        }
                                        if (defaultUnlockMode == UnlockChallengeMode.ENGLISH_QUIZ) {
                                            GlassDivider()
                                            RuleStepper("答对解锁题数", englishQuizTarget, 5, 50, 1,
                                                listOf(10, 15, 20, 30), { "${it}题" }) {
                                                RuleStorage.setEnglishQuizTarget(context, it)
                                            }
                                        }
                                    }
                                }
                            }
                            layerItem("cheat", arrival, 2) {
                                CompactSetting("放纵日", { pickingCheatDays = true },
                                    cheat.oneOffDateKey == today.toString(), toggleOneOffCheatDay)
                            }
                            layerItem("schedule", arrival, 3) { CompactSetting("定时全解锁 · ${schedule.formattedTime()}",
                                { pickingTime = true }, schedule.enabled) { enabled ->
                                RuleStorage.setAutoUnlockSchedule(context, enabled, schedule.hour, schedule.minute)
                                if (enabled) MonitorForegroundService.start(context)
                            } }
                            layerItem("excluded", arrival, 4) {
                                DashboardCard {
                                    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { managingExcluded = true }
                                        .padding(horizontal = 9.dp)
                                        .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                        SectionLabel("应用排除名单", "已排除 ${excludedPackages.size} 个应用", Modifier.weight(1f))
                                        Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            layerItem("appearance", arrival, 6) { SkinSelector(skinIndex, onSelectSkin) }
                            layerItem("sound", arrival, 7) {
                                DashboardCard {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("滚轮机械音", Modifier.weight(1f))
                                        DashboardSwitch(sound, { toggleSound() }, "滚轮机械音")
                                    }
                                }
                            }
                            layerItem("preview", arrival, 8) {
                                CompactAction("锁屏体验", "预览${defaultUnlockMode.displayName()}", previewLock)
                            }
                            layerItem("updates", arrival, 9) {
                                CompactAction("在线更新", updater.label, updater.check, updater.enabled)
                            }
                        }
                    }
                }
            }
            }
            }
            Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 19.dp, end = 19.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                CompositionLocalProvider(LocalGlassBackdrop provides dockBackdrop) {
                    SnackbarHost(hostState = snackbar) { data ->
                        val skin = LocalLiquidSkin.current
                        Row(
                            Modifier.padding(bottom = 10.dp).liquidGlassPill(dockHaze)
                                .heightIn(min = 40.dp).padding(horizontal = 15.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusDot(skin.accent)
                            Text(data.visuals.message, color = skin.ink, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    FloatingTabs(tab, dockHaze, selectTab)
                }
            }
        }
        CompositionLocalProvider(LocalOverlayHaze provides sceneHaze, LocalCardHaze provides null,
            LocalGlassBackdrop provides sceneBackdrop) {
        updater.overlay()
        if (showGuardPrompt) {
            LiquidGlassCenterDialog({ showGuardPrompt = false }, "无障碍守护尚未开启") {
                Text("锁定规则已保存。开启「分寸」的无障碍服务后，时钟才能识别打开的应用并执行锁定。")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showGuardPrompt = false }) { Text("稍后") }
                    TextButton(onClick = {
                        showGuardPrompt = false
                        onOpenPermission(Permission.ACCESSIBILITY)
                    }) { Text("立即去开启无障碍") }
                }
            }
        }
        if (pickingCheatDays) {
            LiquidGlassCenterDialog({ pickingCheatDays = false }, "放纵日") {
                CheatDayControls(cheat, today, cheatDay, toggleWeeklyCheatDay, toggleOneOffCheatDay)
            }
        }
        if (managingExcluded) {
            ExcludedAppsSheet(exclusionApps, apps, excludedPackages, { managingExcluded = false }) { packageName, excluded ->
                RuleStorage.setPackageExcluded(context, packageName, excluded)
            }
        }
        if (pickingTime) {
            // Keep the dial digits over the wallpaper, clear of the settings text.
            CompositionLocalProvider(LocalOverlayHaze provides wallpaperHaze, LocalGlassBackdrop provides wallpaperBackdrop) {
                ScheduleTimeSheet(schedule, now.toLocalTime(), sound, { pickingTime = false }) { hour, minute ->
                    RuleStorage.setAutoUnlockSchedule(context, true, hour, minute)
                    MonitorForegroundService.start(context)
                    pickingTime = false
                }
            }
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
            if (initialRule != null && packageName !in excludedPackages) RuleEditorDialog(initialRule, { editingPackage = null }, { rule ->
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
    cheatDay: Boolean, pending: Permission?, onPermission: (Permission) -> Unit
) {
    val permission = missing.firstOrNull()
    val active = permission == null && masterEnabled && serviceRunning && !cheatDay
    val label = when {
        permission == Permission.ACCESSIBILITY -> "开启守护"
        permission == Permission.OVERLAY -> "开启悬浮窗"
        permission == Permission.USAGE -> "开启使用时长"
        permission == Permission.BATTERY -> "允许后台运行"
        permission == Permission.NOTIFICATIONS -> "开启通知"
        cheatDay -> "放纵日免打扰"
        !masterEnabled -> "守护已暂停"
        active -> "守护运行中"
        else -> "守护待启动"
    }
    val tint = LocalClockAtmosphere.current.accent
    val dot = when {
        permission != null || cheatDay -> Color(0xFFB77B35)
        active -> Color(0xFF4DA65D)
        else -> Color(0xFF959990)
    }
    val dotAlpha by rememberInfiniteTransition(label = "guard status").animateFloat(
        .48f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "guard status dot"
    )
    val interaction = remember { MutableInteractionSource() }
    Row(Modifier.fillMaxWidth().liquidGlass(24.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(1f)) {
            Text("分寸 · 专注时钟", fontSize = 18.sp, lineHeight = 21.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
            Text(now.format(HeaderDate), fontSize = 10.sp, lineHeight = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.liquidGlass(20.dp)
            .then(if (permission != null) Modifier.clickable(interaction, indication = null,
                enabled = pending == null, role = Role.Button) { onPermission(permission) } else Modifier)
            .heightIn(min = 32.dp).padding(horizontal = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).graphicsLayer { alpha = dotAlpha }.background(dot, CircleShape))
            Text(label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun DialHero(
    now: LocalDateTime, animate: Boolean, masterEnabled: Boolean, cheatDay: Boolean,
    session: ActiveSessionState, usageMillis: Long, usageAuthorized: Boolean, usageLoaded: Boolean,
    canRequestUsage: Boolean, onRequestUsage: () -> Unit, faceHeight: Dp, quoteIndex: Int, onQuote: (Int) -> Unit
) {
    val palette = LocalClockFacePalette.current
    val interaction = remember { MutableInteractionSource() }
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
        ParticleClock(now, animate, faceHeight, quoteIndex, onQuote)
        HorizontalDivider(color = palette.track)
        Row(Modifier.fillMaxWidth()
            .then(if (!usageAuthorized) Modifier.clickable(interaction, indication = null,
                enabled = canRequestUsage, role = Role.Button, onClick = onRequestUsage) else Modifier)
            .heightIn(min = 23.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(palette.accent, CircleShape))
                Text("今日屏幕消耗", fontSize = 10.sp, color = palette.muted)
            }
            Text(when {
                !usageAuthorized -> "待授权 ›"
                !usageLoaded -> "读取中"
                else -> "${UsageStatsHelper.formatDurationShort(usageMillis)} / 8h 参考线"
            },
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
private fun QuickCategory.adaptiveInk(): Color = if (LocalLiquidSkin.current.dark) lerp(ink, fill, .67f) else ink

@Composable
private fun HomeQuickLocks(apps: Map<AppCategory, List<InstalledAppInfo>>, enabled: Set<String>, ready: Boolean, onToggle: (AppCategory) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            QuickCategory.entries.forEach { style ->
                val installed = apps[style.category].orEmpty()
                val locked = installed.isNotEmpty() && installed.all { it.packageName in enabled }
                val available = ready && installed.isNotEmpty()
                val categoryInk = style.adaptiveInk()
                val tint = categoryInk.copy(alpha = if (available) 1f else .7f)
                Column(Modifier.weight(1f).liquidGlass(19.dp)
                    .clickable(enabled = available, role = Role.Button) { onToggle(style.category) }
                    .heightIn(min = 60.dp).padding(vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    CategoryGlyph(style, tint, Modifier.size(19.dp))
                    Text(style.title, color = if (locked) categoryInk else MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    CategoryStatus(if (locked) "已锁" else if (available) "未锁" else "暂无", locked, categoryInk)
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
private fun CategoryStatus(label: String, active: Boolean, accent: Color) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.background(if (active) accent.copy(alpha = .11f) else Color.Transparent, CircleShape)
        .padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        StatusDot(if (active) accent else muted.copy(alpha = .55f))
        Text(label, fontSize = 10.sp, color = if (active) accent else muted, maxLines = 1)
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
    onEdit: () -> Unit, onToggle: () -> Unit, compact: Boolean = false
) {
    val atmosphere = LocalClockAtmosphere.current
    val progress by animateFloatAsState(if (duration != null && maxUsage > 0) (duration.toFloat() / maxUsage).coerceIn(0f, 1f) else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "usage duration")
    val interaction = remember { MutableInteractionSource() }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
        .clickable(interaction, indication = null, onClickLabel = "编辑${app.appName}规则", onClick = onEdit)
        .padding(vertical = if (compact) 0.dp else 5.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (rank != null) Text(rank.toString().padStart(2, '0'), Modifier.widthIn(min = 15.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        InstalledAppIcon(app.packageName, app.appName, size = if (compact) 24.dp else 28.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
            modifier = Modifier.size(if (compact) 40.dp else 48.dp).semantics { contentDescription = "锁定${app.appName}，取消即单独解锁" })
    }
}

@Composable
private fun RankingSelector(active: Ranking, lockedCount: Int, onSelect: (Ranking) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Ranking.entries.forEach { option ->
            val selected = active == option
            val label = when (option) {
                Ranking.LOCKED -> "${option.title} ($lockedCount)"
                else -> option.title
            }
            GlassChoice(label, selected, Modifier.heightIn(min = 44.dp), role = Role.Tab) { onSelect(option) }
        }
    }
}

@Composable
private fun GlassAppSearch(value: String, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.bodyMedium
    BasicTextField(value = value, onValueChange = onChange, singleLine = true,
        modifier = Modifier.fillMaxWidth().liquidGlass(25.dp).semantics { contentDescription = "搜索应用或包名" },
        textStyle = textStyle.copy(color = colors.onSurface), cursorBrush = SolidColor(colors.primary),
        decorationBox = { field ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).padding(end = 12.dp)) {
                    if (value.isEmpty()) Text("搜索应用或包名", style = textStyle, color = colors.onSurfaceVariant)
                    field()
                }
                if (value.isNotEmpty()) IconButton(onClick = { onChange("") },
                    modifier = Modifier.semantics { contentDescription = "清空搜索" }) {
                    Text("×", color = colors.onSurface, fontSize = 23.sp)
                }
            }
        })
}

@Composable
private fun ExcludedAppsSheet(
    installed: Map<String, String>?, launchableApps: List<InstalledAppInfo>, excluded: Set<String>, onDismiss: () -> Unit,
    onToggle: (String, Boolean) -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    val query = search.trim()
    val listState = rememberLazyListState()
    val apps = remember(installed, launchableApps, excluded, query) {
        val labels = installed.orEmpty()
        val launchable = launchableApps.associate { it.packageName to it.appName }
        (labels.keys + launchable.keys + excluded).asSequence().map { it to (labels[it] ?: launchable[it] ?: it) }
            .filter { (name, label) -> name.contains(query, true) || label.contains(query, true) }
            .sortedWith(compareBy<Pair<String, String>> { it.first !in excluded }
                .thenBy { it.first !in launchable }
                .thenBy { it.second.lowercase(Locale.ROOT) }.thenBy { it.first }).toList()
    }
    LaunchedEffect(excluded, query) {
        listState.scrollToItem(0)
    }
    LiquidGlassBottomSheet(onDismiss, "应用排除名单", header = { dismiss ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 19.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("应用排除名单", "已排除 ${excluded.size} 个应用 · 不计时、不锁定", Modifier.weight(1f))
            TextButton(onClick = dismiss) { Text("完成") }
        }
    }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 19.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassAppSearch(search) { search = it.replace("\n", "") }
            LazyColumn(Modifier.fillMaxWidth().weight(1f),
                state = listState, contentPadding = PaddingValues(bottom = 12.dp)) {
                if (apps.isEmpty()) item {
                    SecondaryText(if (installed == null) "正在读取本机应用…" else "没有匹配的应用。")
                }
                itemsIndexed(apps, key = { _, app -> app.first }) { index, (packageName, label) ->
                    val checked = packageName in excluded
                    if (index > 0) GlassDivider(Modifier.padding(horizontal = 10.dp))
                    Row(Modifier.fillMaxWidth()
                        .toggleable(checked, role = Role.Checkbox) { onToggle(packageName, it) }
                        .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                        InstalledAppIcon(packageName, label, size = 28.dp)
                        SectionLabel(label, packageName, Modifier.weight(1f))
                        Checkbox(checked, onCheckedChange = null)
                    }
                }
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
            val categoryInk = style.adaptiveInk()
            Column(Modifier.weight(1f).liquidGlass(22.dp).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    CategoryGlyph(style, categoryInk, Modifier.size(25.dp))
                    Column {
                        Text(style.title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        CategoryStatus(if (ready) "已锁 $count/${installed.size}" else "待扫描", count > 0, categoryInk)
                    }
                }
                GlassDivider()
                Row(Modifier.fillMaxWidth().padding(horizontal = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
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
private fun CheatDayControls(config: CheatDayConfig, today: LocalDate, active: Boolean, onDay: (Int) -> Unit, onOneOff: (Boolean) -> Unit) {
    val days = listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
        Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY)
    val names = listOf("一", "二", "三", "四", "五", "六", "日")
    val atmosphere = LocalClockAtmosphere.current
    SecondaryText(if (active) "今天暂停管控，次日零点重新判断。" else "放纵日内暂停应用管控，规则仍保留。")
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        SectionLabel("今天临时放纵一天", "仅当天有效，不改变每周设置。", Modifier.weight(1f))
        DashboardSwitch(config.oneOffDateKey == today.toString(), onOneOff, "今天临时放纵一天", atmosphere.accent)
    }
    GlassDivider(Modifier.padding(vertical = 3.dp))
    Text("每周固定放纵日", style = MaterialTheme.typography.labelLarge)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val dotSize = minOf(40.dp, (maxWidth - 24.dp) / days.size)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEachIndexed { index, day ->
                val checked = day in config.weeklyDays
                val interaction = remember { MutableInteractionSource() }
                val tint by animateColorAsState(if (checked) themeChoiceFill() else Color.Transparent,
                    tween(160, easing = FastOutSlowInEasing), label = "weekday fill")
                Box(
                    Modifier.size(dotSize).liquidGlass(100.dp).clip(CircleShape).background(tint, CircleShape)
                        .semantics { contentDescription = "星期${names[index]}" }
                        .toggleable(checked, interaction, indication = null, role = Role.Checkbox) { onDay(day) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(names[index], color = if (checked) Color.White else atmosphere.accent,
                        style = MaterialTheme.typography.labelLarge)
                }
            }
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
private fun GlassDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, thickness = .6.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .13f))
}

@Composable
private fun themeChoiceFill(): Color {
    val primary = MaterialTheme.colorScheme.primary
    return if (primary.luminance() <= .18f) primary else lerp(primary, Color.Black, .56f)
}

@Composable
private fun GlassChoice(
    label: String, selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true,
    role: Role = Role.RadioButton, onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.clip(CircleShape)
        .background(if (selected) themeChoiceFill().copy(alpha = if (enabled) 1f else .38f)
            else colors.onSurface.copy(alpha = .07f), CircleShape)
        .selectable(selected, enabled = enabled, role = role, onClick = onClick)
        .heightIn(min = 36.dp).padding(horizontal = 5.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) Color.White else colors.onSurface.copy(alpha = if (enabled) .9f else .38f),
            style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        SectionHeading("一键权限向导", "已就绪 ${Permission.entries.size - missing.size}/${Permission.entries.size} 项")
        if (missing.isNotEmpty()) {
            ActionCapsule(if (pending == null) "一键连续授权" else "正在设置：${pending.title}",
                { onOpen(null) }, enabled = pending == null)
            SecondaryText("在系统页开启权限后返回，会自动进入下一项；跳过的权限可以稍后补开。")
        }
        Column(Modifier.fillMaxWidth()) {
            Permission.entries.forEachIndexed { index, permission ->
                if (index > 0) GlassDivider(Modifier.padding(horizontal = 9.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel(permission.title, permission.purpose, Modifier.weight(1f))
                    if (permission in missing) TextButton(enabled = pending == null, onClick = { onOpen(permission) }) { Text("开启") }
                    else Icon(Icons.Outlined.CheckCircleOutline, "已开启", Modifier.size(22.dp), tint = Color(0xFF176731))
                }
            }
        }
        SecondaryText("开启无障碍后，可以划掉主界面卡片，守护仍在纯后台省电运行。请同时允许后台运行与自启动。")
        SecondaryText("如果切到后台后守护停止，请在系统电池设置中允许后台运行；部分手机还需要允许自启动。")
    }
}

@Composable
private fun CompactSetting(title: String, onOpen: () -> Unit, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().liquidGlass(21.dp).padding(5.dp).heightIn(min = 44.dp).padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 13.dp, vertical = 15.dp), style = MaterialTheme.typography.titleMedium)
        DashboardSwitch(checked, onToggle, title)
    }
}

@Composable
private fun CompactAction(title: String, detail: String, onClick: () -> Unit, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().liquidGlass(21.dp).padding(5.dp)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .heightIn(min = 44.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        SecondaryText(detail)
        Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')

@OptIn(ExperimentalLayoutApi::class)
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
    LiquidGlassBottomSheet(onDismiss, category.displayName, header = { dismiss ->
        Column(Modifier.fillMaxWidth().padding(start = 19.dp, end = 19.dp, bottom = 8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                QuickCategory.entries.firstOrNull { it.category == category }?.let { style ->
                    CategoryGlyph(style, style.adaptiveInk(), Modifier.size(23.dp))
                }
                    Text(category.displayName, Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = dismiss) { Text("关闭") }
            }
            SecondaryText(if (apps.isEmpty()) "本机没有安装这一分类的应用。" else "勾选要锁定的应用，取消勾选即可解锁。")
        }
    }) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(start = 19.dp, end = 19.dp, bottom = 16.dp)) {
            if (apps.isNotEmpty()) {
                item("selection") {
                    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(enabled = visibleSelection < apps.size,
                            onClick = { selected = ArrayList(apps.map { it.packageName }) }) { Text("全选") }
                        TextButton(enabled = visibleSelection > 0,
                            onClick = { selected = arrayListOf() }) { Text("全部取消") }
                        Text("已选 $visibleSelection/${apps.size}", Modifier.padding(12.dp),
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
                itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
                    val checked = app.packageName in selected
                    val rowShape = RoundedCornerShape(
                        topStart = if (index == 0) 14.dp else 0.dp, topEnd = if (index == 0) 14.dp else 0.dp,
                        bottomStart = if (index == apps.lastIndex) 14.dp else 0.dp,
                        bottomEnd = if (index == apps.lastIndex) 14.dp else 0.dp
                    )
                    Column(Modifier.fillMaxWidth().then(if (index == 0) Modifier.padding(top = 6.dp) else Modifier)
                        .clip(rowShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .04f))) {
                    if (index > 0) GlassDivider(Modifier.padding(horizontal = 9.dp))
                    Row(Modifier.fillMaxWidth().heightIn(min = 42.dp).toggleable(
                        value = checked, role = Role.Checkbox,
                        onValueChange = { select ->
                            selected = ArrayList(if (select) selected + app.packageName else selected - app.packageName)
                        }
                    ).padding(horizontal = 9.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                        InstalledAppIcon(app.packageName, app.appName, size = 28.dp)
                        Text(app.appName, Modifier.weight(1f), fontSize = 12.sp)
                        Checkbox(checked = checked, onCheckedChange = null)
                    }
                    }
                }
                item("duration") {
                    Column(Modifier.padding(top = 8.dp).fillMaxWidth().padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("单次允许时长", style = MaterialTheme.typography.titleMedium)
                        GlassDivider()
                        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            SessionPresets.forEach { (seconds, label) ->
                                GlassChoice(label, duration == seconds, Modifier.weight(1f), enabled = visibleSelection > 0) {
                                    duration = if (duration == seconds) null else seconds
                                }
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

private data class UpdateAction(
    val label: String, val enabled: Boolean, val hasOverlay: Boolean,
    val overlay: @Composable () -> Unit, val check: () -> Unit
)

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

    val overlay: @Composable () -> Unit = { release?.let { update ->
        LiquidGlassCenterDialog({ if (!downloading) release = null }, "发现新版本 ${update.tagName}") {
            if (update.title != update.tagName) Text(update.title, style = MaterialTheme.typography.titleMedium)
            Text(update.notes.ifBlank { "此版本未提供更新日志。" },
                Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()))
            if (downloading) {
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                SecondaryText(if (downloaded >= 1f) "正在打开系统安装界面…" else "正在下载 ${(downloaded * 100).toInt()}%")
            }
            downloadError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(enabled = !downloading, onClick = { release = null }) { Text("稍后") }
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
            }
        }
    } }

    return UpdateAction(if (checking) "正在检查更新…" else "检查更新 (v$version)", !checking && release == null,
        release != null, overlay) {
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
    var draft by remember(initialRule.packageName) {
        mutableStateOf(initialRule.copy(begTapTarget = initialRule.begTapTarget.coerceIn(50, 200)))
    }
    var confirmDelete by remember(initialRule.packageName) { mutableStateOf(false) }
    val rule = draft

    if (confirmDelete && onDelete != null) {
        LiquidGlassCenterDialog({ confirmDelete = false }, "删除自律规则？") {
            Text("将移除「${rule.appName}」的自律规则。")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
                TextButton(onClick = onDelete) { Text("删除") }
            }
        }
        return
    }

    LiquidGlassCenterDialog(onDismiss, "编辑规则") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            InstalledAppIcon(rule.packageName, rule.appName, size = 34.dp)
            Text(rule.appName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (onDelete != null) TextButton(onClick = { confirmDelete = true },
                modifier = Modifier.height(34.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("删除规则", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(Modifier.fillMaxWidth().height(38.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("启用管控", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    DashboardSwitch(rule.enabled, { draft = rule.copy(enabled = it) }, "启用管控")
                }
                GlassDivider()
                RuleStepper("单次时长", rule.singleSessionLimitSeconds, 0, 3_600, 15,
                    SessionPresets.map { it.first }, { if (it == 0) "点开即锁" else shortDurationLabel(it) }
                ) { draft = rule.copy(singleSessionLimitSeconds = it, enabled = rule.enabled || it == 0) }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                RuleStepper("冷却时长", rule.cooldownSeconds, 30, 3_600, 30,
                    listOf(30, 300, 600, 900), ::shortDurationLabel) { draft = rule.copy(cooldownSeconds = it) }
                GlassDivider()
                RuleStepper("求饶点击数", rule.begTapTarget, 50, 200, 1,
                    listOf(50, 75, 100), { "${it}次" }) { draft = rule.copy(begTapTarget = it) }
                GlassDivider()
                RuleStepper("点满加时", rule.begBonusSeconds, 60, 3_600, 60,
                    emptyList(), ::shortDurationLabel) { draft = rule.copy(begBonusSeconds = it) }
                GlassDivider()
                Row(Modifier.fillMaxWidth().height(38.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("越求越难", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    DashboardSwitch(rule.escalateBegTaps, { draft = rule.copy(escalateBegTaps = it) }, "越求越难")
                }
            }
        }
        GlassDivider()
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            PrimaryCapsule("保存规则", { onSave(rule) }, Modifier.fillMaxWidth())
            TextButton(onClick = onDismiss, modifier = Modifier.height(34.dp), contentPadding = PaddingValues(0.dp)) { Text("取消") }
        }
    }
}

@Composable
private fun RuleStepper(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    presets: List<Int>,
    format: (Int) -> String,
    onChange: (Int) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            IconButton(
                onClick = { onChange((value - step).coerceAtLeast(min)) },
                enabled = value > min,
                modifier = Modifier.size(33.dp).semantics { contentDescription = "减少$label" }
            ) { Text("−", style = MaterialTheme.typography.titleMedium) }
            Text(format(value), Modifier.background(MaterialTheme.colorScheme.onSurface.copy(alpha = .08f), CircleShape)
                .padding(horizontal = 7.dp, vertical = 3.dp), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium)
            IconButton(
                onClick = { onChange((value + step).coerceAtMost(max)) },
                enabled = value < max,
                modifier = Modifier.size(33.dp).semantics { contentDescription = "增加$label" }
            ) { Text("+", style = MaterialTheme.typography.titleMedium) }
        }
        if (presets.isNotEmpty()) Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            presets.forEach { preset ->
                GlassChoice(format(preset), value == preset, Modifier.weight(1f)) { onChange(preset) }
            }
        }
    }
}

private val SessionPresets = listOf(0 to "点开即锁", 15 to "15秒", 900 to "15分", 1800 to "30分")

private fun shortDurationLabel(seconds: Int): String = if (seconds >= 60 && seconds % 60 == 0) "${seconds / 60}分" else durationLabel(seconds)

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
            listOf(LiquidSkins.indices.toList()).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEach { index ->
                        val skin = LiquidSkins[index]
                        val shape = RoundedCornerShape(16.dp)
                        val accent = LocalLiquidSkin.current.accent
                        Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(shape)
                            .background(Brush.linearGradient(listOf(skin.lights[0], skin.lights[1], skin.base)))
                            .border(1.dp, if (selected == index) accent else Color.White.copy(alpha = .4f), shape)
                            .selectable(selected == index, role = Role.RadioButton) { onSelect(index) }
                            .padding(horizontal = 3.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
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
