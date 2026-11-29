# 强制自律时钟 (DisciplineClock) — 模块开发规范

项目路径：`d:\vibe coding project\强制自律时钟`
包名：`com.discipline.clock`
技术栈：Android 原生 Kotlin 2.0 + Jetpack Compose (Material 3), minSdk 26, compileSdk 34

**已有共享代码（所有工人先阅读，严禁修改 `data/`、`AndroidManifest.xml` 和 Gradle 文件）：**
- `app/src/main/java/com/discipline/clock/data/Models.kt`
- `app/src/main/java/com/discipline/clock/data/RuleStorage.kt`
- `app/src/main/AndroidManifest.xml`

---

## 工人 1 任务：前台监控引擎与悬浮自律时钟（仅操作 `service/` 目录）

创建以下 4 个文件在 `app/src/main/java/com/discipline/clock/service/`：

1. **`FloatingClockOverlay.kt`**
   - 使用 `WindowManager` (`TYPE_APPLICATION_OVERLAY`, `FLAG_NOT_FOCUSABLE`) 在屏幕上显示一个高颜值、可拖拽移动的胶囊形悬浮自律时钟（深色半透明圆角背景 + 白色等宽倒计时数字 `MM:SS` + 应用名小字 + 底部细进度条）。
   - 正常状态（`SessionPhase.RUNNING`）为深蓝/青色点缀；预警状态（`SessionPhase.WARNING`）变为橙红警示色；求饶加时模式（`isBegBonusMode == true`）显示「加时」小标签。
   - 提供 `showOrUpdate(context: Context, state: ActiveSessionState)` 和 `hide()` 方法，均保证在主线程安全执行，且如果没有悬浮窗权限（`!Settings.canDrawOverlays(context)`）时静默跳过不崩溃。

2. **`FocusTimerEngine.kt`**
   - 单例对象，管理当前前台包名、连续计时协程（每秒 tick 一次）、预警判断与锁屏触发。
   - 提供 `onForegroundPackageChanged(context: Context, packageName: String)`：
     - 先 `RuleStorage.init(context)`。
     - 忽略本应用 `com.discipline.clock`、`com.android.systemui` 以及输入法包名（避免切出键盘或弹窗时误重置）。
     - 若 `!RuleStorage.masterEnabled.value`：停止计时、隐藏悬浮窗、`RuleStorage.updateActiveSession(ActiveSessionState())`。
     - 查询 `RuleStorage.getRule(packageName)`：
       - 若为 null（非受控应用）：停止计时、隐藏悬浮窗、更新 `IDLE`。
       - 若受控：
         - 先查 `val cdEnd = RuleStorage.getCooldownEndMs(packageName)`，若 `cdEnd > System.currentTimeMillis()`：立刻隐藏悬浮窗、更新 `LOCKED` 状态并启动 `com.discipline.clock.lock.LockActivity`（传入全部 `LockIntentExtras.*`）。
         - 若无冷却且切入新会话：调用 `RuleStorage.consumePendingBonusSeconds(context, packageName)`，如果有加时秒数则以此作为本次 `limitSeconds` 且 `isBegBonusMode = true`，否则使用 `rule.singleSessionLimitSeconds` 且 `isBegBonusMode = false`。
         - 每秒递增 `elapsedSeconds`，当剩余时间 `<= minOf(60, maxOf(5, limitSeconds / 5))` 时进入 `SessionPhase.WARNING`，实时更新 `RuleStorage.updateActiveSession(...)` 和 `FloatingClockOverlay.showOrUpdate(...)`。
         - 当 `elapsedSeconds >= limitSeconds`：调用 `RuleStorage.startCooldown(context, packageName, rule.cooldownSeconds)`，隐藏悬浮窗，更新 `LOCKED`，并启动 `LockActivity`（flags: `FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TOP or FLAG_ACTIVITY_SINGLE_TOP`）。
   - 提供 `stopAll()` 方法供服务停止时清理资源。

3. **`FocusAccessibilityService.kt`**
   - 继承 `AccessibilityService`，监听 `AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED`。
   - 过滤掉空包名、系统 UI 和非全屏浮层干扰后，调用 `FocusTimerEngine.onForegroundPackageChanged(applicationContext, pkg)`。
   - 在 `onServiceConnected()` 初始化 `RuleStorage.init(applicationContext)` 并启动 `MonitorForegroundService.start(applicationContext)`。
   - 在 `onDestroy()` 调用 `FocusTimerEngine.stopAll()`。

4. **`MonitorForegroundService.kt`**
   - 继承 `Service`，创建通知渠道并启动常驻前台通知（`startForeground`，兼容 Android 14 `FOREGROUND_SERVICE_TYPE_SPECIAL_USE`），点击通知可回到 `MainActivity`。
   - 提供伴生对象方法 `start(context: Context)` 和 `stop(context: Context)`，供 `MainActivity` 和 `FocusAccessibilityService` 调用。

---

## 工人 2 任务：强制锁屏页与「求求你让我继续看」功能（仅操作 `lock/` 目录）

创建以下文件在 `app/src/main/java/com/discipline/clock/lock/`：

1. **`LockActivity.kt`**
   - 继承 `ComponentActivity`，全屏 Compose 暗色高质感界面。
   - 从 `intent` 读取 `LockIntentExtras.EXTRA_PACKAGE_NAME`、`EXTRA_APP_NAME`、`EXTRA_COOLDOWN_END_MS`、`EXTRA_BEG_TAP_TARGET`（默认 50）、`EXTRA_BEG_BONUS_SECONDS`（默认 600）、`EXTRA_TODAY_BEG_COUNT`（默认 0），并重写 `onNewIntent` 同步更新状态。
   - 使用 `BackHandler(enabled = true) {}` 禁用返回键，防止随手返回绕过锁定。
   - 界面内容：
     - 顶部锁头图标 + 标题「已强制锁定」+ 被锁定应用名 + 若今日已求饶 > 0 显示「今日已求饶 N 次」。
     - 大号等宽数字展示**冷却倒计时 `MM:SS`**（每秒刷新），倒计时归零后自动解除锁定并 `finish()`。
     - 核心互动区：**「求求你让我继续看」**按钮：
       - 显示进度条与计数 `已求饶 X / Y 次 · 点满解放 ${bonusMinutes} 分钟`。
       - 动态魔性文案（按进度 0% / 25% / 50% / 75% / 92% 切换，例如：“求求你让我继续看 🥺” → “真的就再看最后一条！” → “手指酸了也要刷吗？” → “快醒醒，放下手机吧！” → “服了你了，马上放行…”）。
       - 每次点击触发短震动反馈（兼容 Android 8+ `Vibrator` / `VibrationEffect`）。
       - 每点满 20 下，按钮在安全容器范围内轻微随机偏移位置（防止闭眼无脑连点）。
       - 当点击次数达到 `begTapTarget`：调用 `RuleStorage.grantBegBonus(this, packageName, taps, begBonusSeconds)`，弹出 Toast「好吧，放你多看 ${begBonusSeconds / 60} 分钟！」，尝试通过 `packageManager.getLaunchIntentForPackage(packageName)` 跳回目标应用（如果存在）并 `finish()`。
     - 底部次要按钮：「算了，回去自律（返回桌面）」，点击后跳转到系统桌面（`Intent.ACTION_MAIN` + `CATEGORY_HOME`）并 `finish()`。

---

## 工人 3 任务：主界面、权限引导与应用规则配置（仅操作 `ui/` 目录与 `MainActivity.kt`）

创建以下文件：

1. **`app/src/main/java/com/discipline/clock/ui/theme/Theme.kt`**
   - 提供 `DisciplineClockTheme`（现代清爽 Material 3 配色，深靛蓝/琥珀警示色系）。

2. **`app/src/main/java/com/discipline/clock/ui/PermissionHelper.kt`**
   - 检查和跳转 4 项权限：
     - 无障碍服务是否开启（检查 `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES` 是否包含 `com.discipline.clock/.service.FocusAccessibilityService`）+ 跳转无障碍设置页。
     - 悬浮窗权限（`Settings.canDrawOverlays(context)`）+ 跳转 `ACTION_MANAGE_OVERLAY_PERMISSION`。
     - 通知权限（Android 13+ `POST_NOTIFICATIONS`）。
     - 忽略电池优化（`PowerManager.isIgnoringBatteryOptimizations`）+ 跳转设置。

3. **`app/src/main/java/com/discipline/clock/ui/MainScreen.kt`**
   - 顶部栏：「强制自律时钟」+ 全局总开关（`RuleStorage.masterEnabled`）。
   - 实时会话状态条：当 `activeSession.phase != SessionPhase.IDLE` 时，展示当前正在计时的应用与剩余时间。
   - **今日自律战绩卡片**：展示 `dailyStats`（今日锁定次数、求饶成功次数、累计求饶点击数）。
   - **权限状态自检卡片**：列出无障碍、悬浮窗、通知、电池优化 4 项状态，未开启的提供一键「去开启」按钮，且在界面 `ON_RESUME` 时自动刷新权限状态。
   - **一键体验锁定效果按钮**：点击直接启动 `com.discipline.clock.lock.LockActivity`（传入测试参数：应用名「抖音（演示）」、冷却 120 秒、求饶目标 15 次、解放 10 分钟），方便用户装好就能立刻体验「求求你让我继续看」功能！
   - **受控应用规则列表**：展示 `RuleStorage.rules`，每张卡片显示应用名、单次上限、冷却时长、求饶次数→解放时长、开关、编辑与删除按钮。
   - **添加/编辑规则弹窗（含已安装应用选择器）**：
     - 异步加载手机上可启动的应用列表（支持按名称搜索过滤，排除自身包名）。
     - 可视化快捷选项 + 滑块/步进器配置：
       - 单次允许时长（快捷预设：`15秒(测试)`、`1分钟`、`5分钟`、`15分钟`、`30分钟`、`45分钟`）
       - 锁定冷却时长（快捷预设：`30秒(测试)`、`5分钟`、`10分钟`、`15分钟`）
       - 求饶点击次数（快捷预设：`15次(测试)`、`50次`、`100次`、`200次`）
       - 点满解放时长（默认 `10分钟`）
       - 「当天越求越难」开关（`escalateBegTaps`）

4. **`app/src/main/java/com/discipline/clock/MainActivity.kt`**
   - `onCreate` 中调用 `RuleStorage.init(this)`，调用 `MonitorForegroundService.start(this)`，并在 Android 13+ 按需请求 `POST_NOTIFICATIONS` 权限。
   - 加载 `DisciplineClockTheme { MainScreen() }`。
