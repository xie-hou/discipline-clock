package com.discipline.clock.ui

import android.app.ActivityManager
import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.core.graphics.drawable.toBitmap
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.discipline.clock.data.ActiveSessionState
import com.discipline.clock.data.AppCategory
import com.discipline.clock.data.AppRule
import com.discipline.clock.data.AutoUnlockSchedule
import com.discipline.clock.data.CheatDayConfig
import com.discipline.clock.data.ChineseAppCatalog
import com.discipline.clock.data.DailyStats
import com.discipline.clock.data.InstalledAppInfo
import com.discipline.clock.data.RuleStorage
import com.discipline.clock.data.SessionPhase
import com.discipline.clock.data.UsageStatsHelper
import com.discipline.clock.service.MonitorForegroundService
import com.discipline.clock.ui.PermissionHelper.Permission
import com.discipline.clock.ui.theme.CardOutline
import com.discipline.clock.ui.theme.DisciplineClockTheme
import com.discipline.clock.ui.theme.LocalClockAtmosphere
import com.discipline.clock.ui.theme.ReadyGreen
import com.discipline.clock.ui.theme.ScheduleOrange
import com.discipline.clock.update.AppUpdater
import com.discipline.clock.update.ReleaseInfo
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ClockTab(val title: String, val icon: ImageVector) {
    DIAL("表盘", Icons.Outlined.AccessTime),
    QUICK("速锁", Icons.Outlined.LockClock),
    SETTINGS("设置", Icons.Outlined.Tune)
}

private enum class Ranking(val title: String) { TODAY("今日时长 ↓"), MONTH("本月时长 ↓"), CATEGORY("热门分类") }

private data class UsageSnapshot(val today: Map<String, Long> = emptyMap(), val month: Map<String, Long> = emptyMap())

@Composable
fun MainScreen(
    missingPermissions: List<PermissionHelper.Permission>,
    pendingPermission: Permission?,
    onOpenPermission: (PermissionHelper.Permission?) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val masterEnabled by RuleStorage.masterEnabled.collectAsState()
    val activeSession by RuleStorage.activeSession.collectAsState()
    val dailyStats by RuleStorage.dailyStats.collectAsState()
    val rules by RuleStorage.rules.collectAsState()
    val schedule by RuleStorage.autoUnlockSchedule.collectAsState()
    val cheat by RuleStorage.cheatDayConfig.collectAsState()
    var resumed by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var revision by remember { mutableStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { resumed = true; revision++ }
                Lifecycle.Event.ON_PAUSE -> resumed = false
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
    var ranking by rememberSaveable { mutableStateOf(Ranking.TODAY) }
    var search by rememberSaveable { mutableStateOf("") }
    var categorySheet by rememberSaveable { mutableStateOf<AppCategory?>(null) }
    var preview by rememberSaveable { mutableStateOf(false) }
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
    val toggleApp: (InstalledAppInfo) -> Unit = { app ->
        val current = RuleStorage.rules.value.firstOrNull { it.packageName == app.packageName }
        val enabling = current?.enabled != true
        RuleStorage.upsertRule(context, (current ?: app.defaultRule()).copy(enabled = enabling))
        if (enabling && (cheatDay || !masterEnabled)) notify(inactiveRuleNotice(cheatDay))
    }
    val usagePermission = { onOpenPermission(PermissionHelper.Permission.USAGE) }

    DisciplineClockTheme(cheatDay) {
        val atmosphere = LocalClockAtmosphere.current
        val updater = rememberUpdateAction(notify)
        val glass = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) GlassBackdrop() else null }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(atmosphere.top, atmosphere.bottom)))) {
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.fillMaxSize().recordGlassSource(glass),
                transitionSpec = {
                    val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    val enter = fadeIn(tween(200, delayMillis = 45)) + slideInHorizontally(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) { it / 9 * direction }
                    val exit = fadeOut(tween(125)) + slideOutHorizontally(tween(160)) { -it / 16 * direction }
                    enter togetherWith exit
                },
                label = "tab"
            ) { page ->
                LazyColumn(
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
                    state = when (page) { ClockTab.DIAL -> dialScroll; ClockTab.QUICK -> quickScroll; ClockTab.SETTINGS -> settingsScroll },
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 108.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (page) {
                        ClockTab.DIAL -> {
                            item("hero") {
                                DialHero(now, resumed && tab == ClockTab.DIAL, masterEnabled, serviceRunning, cheatDay,
                                    missingPermissions, activeSession, dailyStats, apps.sumOf { todayUsage[it.packageName] ?: 0L },
                                    usageAuthorized && usage != null, { tab = ClockTab.SETTINGS })
                            }
                            item("shortcuts") {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ActionCapsule(if (cheatDay) "放纵日 · 生效中" else "放纵日", { tab = ClockTab.SETTINGS }, Modifier.weight(1f), selected = cheatDay)
                                    ActionCapsule(if (schedule.enabled) "${schedule.formattedTime()} 全解锁" else "定时全解锁", { pickingTime = true }, Modifier.weight(1f))
                                }
                            }
                            item("top") {
                                DashboardCard {
                                    SectionHeading("今日时间刺客 Top 3", "看看今天的时间去了哪里")
                                    when {
                                        !usageAuthorized -> UsagePermissionPrompt(pendingPermission == null, usagePermission)
                                        usage == null || scan == null -> SecondaryText("正在读取今日使用时长…")
                                        scan?.isFailure == true -> ScanError { revision++ }
                                        topApps.isEmpty() -> SecondaryText("今天还没有可显示的使用记录。")
                                        else -> topApps.forEachIndexed { index, app ->
                                            UsageRow(app, rulesByPackage[app.packageName]?.enabled == true, todayUsage[app.packageName],
                                                todayUsage[topApps.first().packageName] ?: 0L, "今日", index + 1,
                                                { editingPackage = app.packageName }, { toggleApp(app) })
                                        }
                                    }
                                }
                            }
                        }
                        ClockTab.QUICK -> {
                            item("quick header") { PageHeading("速锁", "给最容易刷过头的应用设个上限。") }
                            if (!masterEnabled || cheatDay) item("inactive notice") { SecondaryText(inactiveRuleNotice(cheatDay)) }
                            item("categories") {
                                QuickCategoryStrip(byCategory, enabledPackages, scan?.isSuccess == true, { categorySheet = it }) { category ->
                                    val installed = byCategory[category].orEmpty()
                                    val allEnabled = installed.all { it.packageName in enabledPackages }
                                    syncCategory(context, category, installed, if (allEnabled) emptyList() else installed, null)
                                    notify(if (allEnabled) "已取消该分类管控" else "已开启 ${installed.size} 个应用的管控规则" +
                                        if (!masterEnabled || cheatDay) "；${inactiveRuleNotice(cheatDay)}" else "")
                                }
                            }
                            item("filters") {
                                SectionHeading("应用时长排行榜", "点应用编辑规则，点锁定开启单次时长限制")
                                RankingSelector(ranking) { ranking = it }
                                OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true,
                                    shape = RoundedCornerShape(20.dp), label = { Text("搜索应用或包名") })
                            }
                            if (!usageAuthorized) item("usage permission") { DashboardCard { UsagePermissionPrompt(pendingPermission == null, usagePermission) } }
                            if (usageAuthorized && usage == null) item("loading usage") { SecondaryText("正在读取系统使用时长…") }
                            when {
                                scan == null -> item("scanning") { SecondaryText("正在扫描本机应用…") }
                                scan?.isFailure == true -> item("scan error") { DashboardCard { ScanError { revision++ } } }
                                rankedApps.isEmpty() -> item("no apps") { SecondaryText(if (search.isBlank()) "未发现可管控的应用。" else "没有匹配的应用。") }
                                else -> itemsIndexed(rankedApps, key = { _, app -> app.packageName }) { index, app ->
                                    if (ranking == Ranking.CATEGORY && (index == 0 || rankedApps[index - 1].category != app.category)) {
                                        SectionHeading(app.category.displayName, app.category.subtitle)
                                    }
                                    DashboardCard {
                                        UsageRow(app, rulesByPackage[app.packageName]?.enabled == true,
                                            if (usageAuthorized && usage != null) periodUsage[app.packageName] ?: 0L else null,
                                            maxUsage, if (ranking == Ranking.MONTH) "本月" else "今日",
                                            if (ranking == Ranking.CATEGORY) null else index + 1,
                                            { editingPackage = app.packageName }, { toggleApp(app) })
                                    }
                                }
                            }
                        }
                        ClockTab.SETTINGS -> {
                            item("settings header") { PageHeading("设置", "按自己的节奏，安排守护与休息。") }
                            item("master") {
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
                            item("cheat") { CheatDayCard(cheat, today, cheatDay,
                                { RuleStorage.toggleWeeklyCheatDay(context, it) }, { RuleStorage.setTodayOneOffCheatDay(context, it) }) }
                            item("schedule") { ScheduleCard(schedule, today, { pickingTime = true }) { enabled ->
                                RuleStorage.setAutoUnlockSchedule(context, enabled, schedule.hour, schedule.minute)
                                if (enabled) MonitorForegroundService.start(context)
                            } }
                            item("permissions") { PermissionsCard(missingPermissions, pendingPermission, onOpenPermission) }
                            item("preview") { DashboardCard {
                                SectionHeading("灵动岛与锁屏", "预览悬浮倒计时和求饶互动，不影响真实规则。")
                                ActionCapsule("一键试玩", { preview = true })
                            } }
                            item("updates") { DashboardCard {
                                SectionHeading("在线更新", "检查 GitHub Releases 上可安装的新版本。")
                                ActionCapsule(updater.label, updater.check, enabled = updater.enabled)
                            } }
                        }
                    }
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
                SnackbarHost(snackbar)
                FloatingTabs(tab, glass) { tab = it }
            }
        }
        if (preview) LockPreview { preview = false }
        if (pickingTime) ScheduleDialog(schedule, { pickingTime = false }) { hour, minute ->
            RuleStorage.setAutoUnlockSchedule(context, true, hour, minute)
            MonitorForegroundService.start(context)
            pickingTime = false
        }
        categorySheet?.let { category ->
            CategorySheet(category, byCategory[category].orEmpty(), enabledPackages, { categorySheet = null }) { selected, duration ->
                syncCategory(context, category, byCategory[category].orEmpty(), selected, duration)
                categorySheet = null
                notify(if (selected.isEmpty()) "已取消该分类管控" else "已同步 ${selected.size} 个应用" +
                    if (!masterEnabled || cheatDay) "；${inactiveRuleNotice(cheatDay)}" else "")
            }
        }
        editingPackage?.let { packageName ->
            val initialRule = rulesByPackage[packageName] ?: apps.firstOrNull { it.packageName == packageName }?.defaultRule()
            if (initialRule != null) RuleEditorDialog(initialRule, { editingPackage = null }, { rule ->
                RuleStorage.upsertRule(context, rule)
                editingPackage = null
            }, onDelete = if (packageName in rulesByPackage) ({
                RuleStorage.removeRule(context, packageName)
                editingPackage = null
            }) else null)
        }
    }
}

private fun InstalledAppInfo.defaultRule() = AppRule(packageName, appName, category = category)

private fun inactiveRuleNotice(cheatDay: Boolean) = if (cheatDay) "放纵日生效中，规则已保存" else "规则已保存，打开「设置」中的全局管控后生效"

@Suppress("DEPRECATION")
private fun isMonitorRunning(context: Context): Boolean =
    context.getSystemService(ActivityManager::class.java)?.getRunningServices(Int.MAX_VALUE)
        ?.any { it.service.className == MonitorForegroundService::class.java.name && it.foreground } == true

private val DialTime = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)
private val DialDate = DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)

@Composable
private fun DialHero(
    now: LocalDateTime, animate: Boolean, masterEnabled: Boolean, serviceRunning: Boolean, cheatDay: Boolean,
    missing: List<Permission>, session: ActiveSessionState, stats: DailyStats, usageMillis: Long,
    usageAvailable: Boolean, onSettings: () -> Unit
) {
    val accent = LocalClockAtmosphere.current.accent
    val running = masterEnabled && !cheatDay && serviceRunning && Permission.ACCESSIBILITY !in missing
    val status = when {
        cheatDay -> "今日放纵日 · 午夜恢复日常模式"
        !masterEnabled -> "全局管控已关闭"
        Permission.ACCESSIBILITY in missing -> "开启无障碍，启动后台守护"
        !serviceRunning -> "后台守护未运行"
        else -> "后台守护运行中 · 可切后台"
    }
    val phase = if (running) session.phase else SessionPhase.IDLE
    val consumption = if (phase != SessionPhase.IDLE && session.limitSeconds > 0) {
        session.elapsedSeconds.toFloat() / session.limitSeconds
    } else if (usageAvailable) usageMillis / (4 * 60 * 60 * 1000f) else 0f
    val message = when {
        cheatDay -> "合法摸鱼日 🌴 今天归你自由支配。"
        !masterEnabled -> "守护暂停了。想收收心，再把我叫醒。"
        stats.dateKey == now.toLocalDate().toString() && stats.totalBegSuccessCount > 0 ->
            "今天已经求饶 ${stats.totalBegSuccessCount} 次了，手指还好吗？"
        now.hour < 6 -> "夜深了，手机也该下班了。"
        now.hour < 12 -> "理智在线，先锁两个视频 App？"
        now.hour < 18 -> "再刷五分钟？这句话我记着呢。"
        else -> "今天剩下的时间，留一点给自己。"
    }
    val interaction = remember { MutableInteractionSource() }
    var showDetail by rememberSaveable { mutableStateOf(false) }
    DashboardCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SecondaryText(now.format(DialDate))
                Text("自律表盘", style = MaterialTheme.typography.headlineLarge)
            }
            GuardDot(running && animate, if (running) ReadyGreen else accent)
        }
        Text(status, Modifier.clip(CircleShape).clickable(onClick = onSettings).padding(vertical = 4.dp),
            color = accent, style = MaterialTheme.typography.labelLarge)
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.widthIn(max = 312.dp).fillMaxWidth().aspectRatio(1f)
                .springPress(interaction).clip(CircleShape)
                .clickable(interaction, LocalIndication.current, onClickLabel = "切换表盘详情") { showDetail = !showDetail },
                contentAlignment = Alignment.Center) {
                PrecisionDial(animate, now, consumption.coerceIn(0f, 1f))
                Column(Modifier.fillMaxWidth(0.60f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(when {
                        cheatDay -> "自由模式"
                        phase == SessionPhase.LOCKED -> "冷却中"
                        phase != SessionPhase.IDLE -> "本次剩余"
                        else -> "本地时间"
                    }, color = accent, style = MaterialTheme.typography.labelMedium)
                    val seconds = if (phase == SessionPhase.LOCKED) session.cooldownRemainingSeconds else session.remainingSeconds
                    Text(if (phase == SessionPhase.IDLE) now.format(DialTime) else "${twoDigits(seconds / 60)}:${twoDigits(seconds % 60)}",
                        fontSize = 34.sp, fontFamily = FontFamily.Monospace, lineHeight = 40.sp, maxLines = 1)
                    Text(if (showDetail && usageAvailable) "今日 ${UsageStatsHelper.formatDurationShort(usageMillis)}"
                        else if (phase != SessionPhase.IDLE) session.appName else if (showDetail) "尚无时长数据" else "轻触查看详情",
                        maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(message, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        Text(when {
            phase != SessionPhase.IDLE -> "外圈显示本次使用进度"
            usageAvailable -> "外圈显示今日应用用量，以 4 小时为满圈"
            else -> "开启使用时长权限后，外圈显示今日用量"
        }, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GuardDot(breathing: Boolean, color: Color) {
    val radius = if (breathing) {
        rememberInfiniteTransition(label = "guard breathing").animateFloat(
            0.52f, 1f, infiniteRepeatable(tween(1_250), RepeatMode.Reverse), label = "guard halo"
        )
    } else null
    Canvas(Modifier.size(26.dp)) {
        drawCircle(color.copy(alpha = 0.17f), size.minDimension / 2 * (radius?.value ?: 0.65f))
        drawCircle(color, 4.dp.toPx())
    }
}

@Composable
private fun PrecisionDial(animate: Boolean, now: LocalDateTime, consumption: Float) {
    val atmosphere = LocalClockAtmosphere.current
    val progress = animateFloatAsState(consumption, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "dial progress")
    val wallTime = remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(animate) {
        if (animate) while (true) withFrameNanos { wallTime.value = System.currentTimeMillis() }
    }
    Canvas(Modifier.fillMaxSize()) {
        val radius = size.minDimension / 2
        drawCircle(Brush.radialGradient(listOf(Color.White, atmosphere.dial), center, radius))
        val arcRadius = radius * 0.92f
        val arcBounds = Size(arcRadius * 2, arcRadius * 2)
        val arcStart = center - Offset(arcRadius, arcRadius)
        val arcStroke = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
        drawArc(atmosphere.accent.copy(alpha = 0.13f), -90f, 360f, false, arcStart, arcBounds, style = arcStroke)
        if (progress.value > 0f) drawArc(atmosphere.accent, -90f, 360f * progress.value.coerceIn(0f, 1f),
            false, arcStart, arcBounds, style = arcStroke)
        repeat(60) { tick ->
            val major = tick % 5 == 0
            val direction = dialDirection(tick / 60.0)
            drawLine(atmosphere.accent.copy(alpha = if (major) 0.86f else 0.33f),
                center + direction * radius * (if (major) 0.73f else 0.79f), center + direction * radius * 0.84f,
                strokeWidth = if (major) 1.8.dp.toPx() else 0.8.dp.toPx(), cap = StrokeCap.Round)
        }
    }
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val radius = size.minDimension / 2
        val minute = (now.minute + now.second / 60.0) / 60
        val hour = (now.hour % 12 + now.minute / 60.0) / 12
        val second = if (animate) (wallTime.value % 60_000) / 60_000.0 else now.second / 60.0
        drawLine(atmosphere.accent.copy(alpha = 0.45f), center + dialDirection(hour) * radius * 0.51f,
            center + dialDirection(hour) * radius * 0.67f, 3.dp.toPx(), StrokeCap.Round)
        drawLine(atmosphere.accent.copy(alpha = 0.72f), center + dialDirection(minute) * radius * 0.61f,
            center + dialDirection(minute) * radius * 0.77f, 2.dp.toPx(), StrokeCap.Round)
        val sweep = dialDirection(second)
        val sweepColor = Color(0xFFB54D33)
        drawLine(sweepColor, center + sweep * radius * 0.71f, center + sweep * radius * 0.88f, 1.35.dp.toPx(), StrokeCap.Round)
        drawCircle(sweepColor, 2.dp.toPx(), center + sweep * radius * 0.88f)
    }
}

private fun dialDirection(turns: Double): Offset {
    val angle = 2 * PI * turns - PI / 2
    return Offset(cos(angle).toFloat(), sin(angle).toFloat())
}

@Composable
private fun FloatingTabs(active: ClockTab, glass: GlassBackdrop?, onSelect: (ClockTab) -> Unit) {
    val atmosphere = LocalClockAtmosphere.current
    val shape = RoundedCornerShape(32.dp)
    Surface(Modifier.fillMaxWidth(), shape = shape, color = Color.Transparent,
        shadowElevation = 10.dp, border = BorderStroke(1.dp, Color.White.copy(alpha = 0.88f))) {
        Row(Modifier.paintGlass(glass).background(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (glass == null) 0.94f else 0.84f),
            atmosphere.top.copy(alpha = if (glass == null) 0.82f else 0.72f)))).padding(5.dp).selectableGroup()) {
            ClockTab.entries.forEach { tab ->
                val selected = tab == active
                val interaction = remember { MutableInteractionSource() }
                val tint by animateColorAsState(if (selected) atmosphere.accent else MaterialTheme.colorScheme.onSurfaceVariant, label = "tab tint")
                val fill by animateColorAsState(if (selected) atmosphere.dial else Color.Transparent,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "tab selection")
                Column(Modifier.weight(1f).springPress(interaction).clip(CircleShape).background(fill)
                    .selectable(selected, interaction, LocalIndication.current, role = Role.Tab) { onSelect(tab) }
                    .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(tab.icon, null, Modifier.size(21.dp), tint = tint)
                    Text(tab.title, style = MaterialTheme.typography.labelMedium, color = tint)
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private class GlassBackdrop {
    val source = RenderNode("Clock tab content")
    val blur = RenderNode("Clock tabs backdrop")
    var sourceOrigin by mutableStateOf(Offset.Zero)
    var barOrigin by mutableStateOf(Offset.Zero)
    var blurRadius = 0f
}

private fun Modifier.recordGlassSource(glass: GlassBackdrop?): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || glass == null) return this
    return onGloballyPositioned { glass.sourceOrigin = it.positionInRoot() }.drawWithContent {
        val original = drawContext.canvas
        val width = size.width.roundToInt()
        val height = size.height.roundToInt()
        if (!original.nativeCanvas.isHardwareAccelerated || width <= 0 || height <= 0) {
            drawContent()
        } else {
            glass.source.setPosition(0, 0, width, height)
            val recording = glass.source.beginRecording()
            try {
                drawContext.canvas = androidx.compose.ui.graphics.Canvas(recording)
                drawContent()
            } finally {
                drawContext.canvas = original
                glass.source.endRecording()
            }
            original.nativeCanvas.drawRenderNode(glass.source)
        }
    }
}

private fun Modifier.paintGlass(glass: GlassBackdrop?): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || glass == null) return this
    return onGloballyPositioned { glass.barOrigin = it.positionInRoot() }.drawWithContent {
        val canvas = drawContext.canvas.nativeCanvas
        val width = size.width.roundToInt()
        val height = size.height.roundToInt()
        val offset = glass.sourceOrigin - glass.barOrigin
        if (canvas.isHardwareAccelerated && glass.source.hasDisplayList() && width > 0 && height > 0) {
            val radius = 13.dp.toPx()
            if (radius != glass.blurRadius) {
                glass.blur.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
                glass.blurRadius = radius
            }
            glass.blur.setPosition(0, 0, width, height)
            val recording = glass.blur.beginRecording()
            try {
                recording.translate(offset.x, offset.y)
                recording.drawRenderNode(glass.source)
            } finally {
                glass.blur.endRecording()
            }
            canvas.drawRenderNode(glass.blur)
        }
        drawContent()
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
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false, enabled: Boolean = true
) {
    val atmosphere = LocalClockAtmosphere.current
    val interaction = remember { MutableInteractionSource() }
    val fill by animateColorAsState(if (selected) atmosphere.accent else atmosphere.dial,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "capsule fill")
    Box(modifier.springPress(interaction).clip(CircleShape).background(fill)
        .clickable(interaction, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 7.dp), contentAlignment = Alignment.Center) {
        Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
            color = when { !enabled -> MaterialTheme.colorScheme.onSurfaceVariant; selected -> Color.White; else -> atmosphere.accent })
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
    app: InstalledAppInfo, enabled: Boolean, duration: Long?, maxUsage: Long, period: String, rank: Int?,
    onEdit: () -> Unit, onToggle: () -> Unit
) {
    val atmosphere = LocalClockAtmosphere.current
    val progress by animateFloatAsState(if (duration != null && maxUsage > 0) (duration.toFloat() / maxUsage).coerceIn(0f, 1f) else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "usage duration")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (rank != null) Text(rank.toString().padStart(2, '0'), color = atmosphere.accent,
            fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelMedium)
        InstalledAppIcon(app.packageName, app.appName, size = 40.dp)
        Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "编辑${app.appName}规则", onClick = onEdit)
            .heightIn(min = 48.dp).padding(vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(app.appName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            SecondaryText(if (duration == null) "时长不可用" else "$period ${UsageStatsHelper.formatDurationShort(duration)}")
            if (duration != null) Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(atmosphere.dial)) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(3.dp).clip(CircleShape).background(atmosphere.accent))
            }
        }
        ActionCapsule(if (enabled) "解锁" else "锁定", onToggle, selected = enabled)
    }
}

@Composable
private fun RankingSelector(active: Ranking, onSelect: (Ranking) -> Unit) {
    val atmosphere = LocalClockAtmosphere.current
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(CircleShape).background(atmosphere.dial).padding(4.dp).selectableGroup()) {
        Ranking.entries.forEach { option ->
            val interaction = remember { MutableInteractionSource() }
            val selected = active == option
            Box(Modifier.weight(1f).springPress(interaction).clip(CircleShape)
                .background(if (selected) Color.White else Color.Transparent)
                .selectable(selected, interaction, LocalIndication.current, role = Role.Tab) { onSelect(option) }
                .heightIn(min = 48.dp).padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
                Text(option.title, textAlign = TextAlign.Center, color = atmosphere.accent, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun QuickCategoryStrip(
    apps: Map<AppCategory, List<InstalledAppInfo>>, enabled: Set<String>, ready: Boolean,
    onOpen: (AppCategory) -> Unit, onToggle: (AppCategory) -> Unit
) {
    val categories = listOf(AppCategory.VIDEO, AppCategory.GAME, AppCategory.NOVEL, AppCategory.SOCIAL)
    val titles = listOf("视频", "游戏", "小说", "社交")
    val icons = listOf(Icons.Outlined.VideoLibrary, Icons.Outlined.SportsEsports, Icons.AutoMirrored.Outlined.MenuBook, Icons.Outlined.Groups)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardWidth = ((maxWidth - 24.dp) / 4).coerceAtLeast(74.dp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(categories, key = { _, category -> category.name }) { index, category ->
                val installed = apps[category].orEmpty()
                val count = installed.count { it.packageName in enabled }
                val allEnabled = installed.isNotEmpty() && installed.size == count
                DashboardCard(Modifier.width(cardWidth), inset = 6.dp) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(
                        enabled = ready, onClickLabel = "管理${titles[index]}分类") { onOpen(category) }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icons[index], null, Modifier.size(21.dp), tint = LocalClockAtmosphere.current.accent)
                        Text(titles[index], style = MaterialTheme.typography.titleMedium)
                        SecondaryText(if (ready) "$count/${installed.size} 已锁" else "待扫描")
                    }
                    ActionCapsule(if (allEnabled) "全解锁" else "全锁", { onToggle(category) }, Modifier.fillMaxWidth(),
                        selected = allEnabled, enabled = ready && installed.isNotEmpty())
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
private fun DashboardCard(modifier: Modifier = Modifier, inset: Dp = 18.dp, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp
    ) {
        Column(Modifier.padding(inset), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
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
                            InstalledAppIcon(app.packageName, app.appName, size = 34.dp)
                            Box(Modifier.width(10.dp))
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

private fun durationLabel(seconds: Int): String = when {
    seconds < 60 -> "${seconds}秒"
    seconds % 60 == 0 -> "${seconds / 60}分钟"
    else -> "${seconds / 60}分${seconds % 60}秒"
}

@Composable
private fun LockPreview(onDismiss: () -> Unit) {
    val target = 15
    var taps by rememberSaveable { mutableStateOf(0) }
    var seconds by rememberSaveable { mutableStateOf(5) }
    LaunchedEffect(seconds) {
        if (seconds > 0) {
            delay(1_000L)
            seconds--
        }
    }
    val progress by animateFloatAsState(taps / target.toFloat(), spring(), label = "preview progress")
    val released = taps >= target
    val accent = if (released) ReadyGreen else ScheduleOrange
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Color(0xFF0B0C10), contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text(if (seconds > 0) "灵动岛预览" else "锁屏预览", style = MaterialTheme.typography.headlineLarge)
                    Text("仅供体验，不影响规则与战绩", color = Color(0xFFA4A5AE))
                    if (seconds > 0) {
                        Surface(shape = CircleShape, color = Color(0xFF252731), contentColor = Color.White) {
                            Text("◉  单次剩余  00:${twoDigits(seconds)}", Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                fontFamily = FontFamily.Monospace)
                        }
                        TextButton(onClick = { seconds = 0 }) { Text("直接体验锁屏", color = Color.White) }
                    } else {
                        Box(Modifier.size(166.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxSize(),
                                strokeWidth = 4.dp, color = accent, trackColor = Color(0xFF242731))
                            Text(if (released) "10:00" else "02:00", fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.headlineLarge)
                        }
                        Text(if (released) "预览已解锁" else "抖音 · 锁定冷却", color = accent)
                        if (!released) PrimaryCapsule("求求你让我继续看（$taps/$target）", { taps++ })
                    }
                    TextButton(onClick = onDismiss) { Text("退出预览", color = Color.White) }
                }
            }
        }
    }
}
