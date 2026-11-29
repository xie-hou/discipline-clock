# 强制自律时钟 v0.2 — 苹果极简风设计规范与分工

## 一、整体设计语言（Apple Minimalism + 动画十二原则）

1. **视觉体系（对标 iOS 屏幕使用时间 / Apple Health）**
   - **背景画布**：纯净柔和浅灰 `#F5F5F7`（暗黑锁屏页使用深邃曜石黑 `#0B0C10` + 磨砂卡片 `#16181F`）
   - **卡片容器**：纯白 `#FFFFFF`，大圆角 `24.dp`，极细分割描边 `1.dp #E8E8ED`，大留白内边距 `20.dp`，去除一切廉价渐变与花哨阴影。
   - **排版层级**：大标题 28sp Bold（字距紧凑），核心数字时钟使用等宽字体（`FontFamily.Monospace`）+ 大字号，辅助说明使用中性灰 `#86868B`。
   - **语义色板**：
     - 苹果蓝 `#007AFF`（主操作/选中）
     - 自律绿 `#34C759`（已就绪/已解锁）
     - 戒律橙 `#FF9500`（预警/加时/定时解锁）
     - 警示红 `#FF3B30`（锁定/危险）
2. **动画十二原则落地（Compose Spring + Canvas）**
   - **Squash & Stretch（挤压与拉伸）**：主按钮、分类速锁卡片、求饶按钮按下时横向微拉伸/纵向微压缩（`scaleX=1.04f, scaleY=0.93f`），松手带物理弹簧回弹。
   - **Anticipation（预备动作）**：求饶按钮每 20 下躲避移动前或解锁前有短暂蓄力微缩，再迅速弹移。
   - **Slow In & Slow Out（缓入缓出）**：所有进度环、数字切换、面板展开均使用弹簧物理（`Spring.DampingRatioMediumBouncy` / `FastOutSlowInEasing`），拒绝生硬线性跳变。
   - **Follow-Through & Overlapping Action（跟随与重叠）**：首页卡片与锁屏元素错峰入场，圆形表盘进度与文字分层过渡。
   - **Secondary Action（次要动作）**：每次点击求饶触发扩散水波纹 + 进度环呼吸脉冲 + 短促清脆震动。

---

## 二、4 位 Codex 工人职责分工（严禁修改 `data/`、`AndroidManifest.xml`、图标与 Gradle 文件）

### 工人 1：电脑端高保真可交互设计预览图（仅操作 `design-preview/` 目录）
- 创建单文件零依赖 HTML：`design-preview/index.html`。
- 在电脑浏览器中呈现一台逼真的 **iPhone/安卓极简无边框手机样机**，左侧/顶部提供页面切换器与参数控制器，让用户在电脑上直接体验并调整所有核心画面：
  1. **首页仪表盘**：极简白灰卡片、总开关、定时自动全解锁卡片（如「22:30 自动全部解锁」）、一键权限向导条、今日自律战绩、已管控应用列表。
  2. **一键分类速锁页**：面向中国用户的 4 大热门分类卡片（视频与短视频 / 手机游戏 / 小说与漫画 / 社交与社区），点击「一键全锁」立刻全选，点开分类抽屉可单独勾选/取消抖音、B站、小红书、王者荣耀、番茄小说等。
  3. **悬浮自律时钟（灵动岛胶囊）**：可拖拽预览正常状态、预警橙红脉冲状态与「求饶加时」状态。
  4. **强制锁屏 + 动画十二原则求饶页**：可直接狂点「求求你让我继续看」体验挤压拉伸、水波纹次要动作、每 20 次蓄力预备躲避、五段魔性文案与满格解锁庆祝动效。
- 代码美观、零外部 CDN 依赖（断网也能瞬间打开）。

### 工人 2：监控引擎升级 + 定时自动完全解锁 + 灵动岛风悬浮时钟（仅操作 `service/` 目录）
- 更新 `FocusTimerEngine.kt`：
  - 每次前台切换和每秒 tick 都调用 `RuleStorage.checkAndApplyAutoUnlock(context)`：一旦到达用户设定的「自动完全解锁时间」，立刻停止计时、隐藏悬浮窗、不再触发锁屏。
- 更新 `FloatingClockOverlay.kt`：
  - 升级为**苹果灵动岛风格黑色磨砂胶囊**（圆润药丸造型、精致环形/胶囊进度条、清晰等宽倒计时、预警时呼吸脉冲发光、拖拽松手时自动贴边吸附动画 `ValueAnimator` + `OvershootInterpolator`）。
- 保持 `FocusAccessibilityService.kt` 和 `MonitorForegroundService.kt` 稳定兼容，通知栏文案同步显示当前是否开启「XX:XX 自动全解锁」。

### 工人 3：苹果极简暗黑锁屏页 + 动画十二原则求饶动效（仅操作 `lock/` 目录）
- 重构 `LockActivity.kt`：
  - 采用苹果极简暗黑视觉（`#0B0C10` 纯净背景 + 极细圆环倒计时表盘 + 大号等宽数字 `MM:SS`）。
  - 实时监听 `RuleStorage.autoUnlockSchedule` 和每秒检查 `RuleStorage.checkAndApplyAutoUnlock(this)`：
    - 若设置了自动全解锁时间，页面优雅展示「将于 HH:mm 自动完全解锁」胶囊标签；
    - 一旦到达设定时间，自动弹出提示并退出锁屏！
  - **「求求你让我继续看」按钮落地动画十二原则**：
    - 按压挤压拉伸（`scaleX`/`scaleY` 弹簧回弹）；
    - 点击触发向外扩散的环形波纹次要动作；
    - 环形进度条平滑弹性增长；
    - 每 20 下先蓄力微缩（预备动作）再平滑弹簧位移到新位置；
    - 保留禁用返回键、震动反馈、五段魔性文案、点满解放 10 分钟和底部「算了，回去自律」按钮。

### 工人 4：苹果极简主界面 + 一键分类速锁 + 定时自动解锁 + 一键权限向导（仅操作 `ui/` 与 `MainActivity.kt`）
- 重构 `ui/theme/Theme.kt`：苹果极简白灰浅色主题（`#F5F5F7` 背景、`#FFFFFF` 卡片、`#007AFF` 苹果蓝、`#FF9500` 戒律橙、`#34C759` 自律绿、`#FF3B30` 警示红）。
- 升级 `ui/PermissionHelper.kt`：
  - 增加 `findFirstMissingPermission(context)` 与 `openNextMissingPermission(activity)`，实现**一键直达下一个缺失权限的精准设置页**（悬浮窗直接定位本 App `package:$packageName`，电池优化直接请求 `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`，通知直接弹系统授权框，无障碍直达无障碍设置页）。
- 重构 `ui/MainScreen.kt`：
  - **顶部极简标题栏**：大标题「自律时钟」+ 精致全局总开关 + 右上角「预览锁屏」快捷图标按钮。
  - **一键权限向导卡片**（仅在存在未开启权限时置顶显示）：清晰展示剩余几项未开启，一个主按钮 **「一键前往开启（还差 N 项）」**，点一下直接跳对应设置页，返回 App 自动刷新并指向下一项，全部开启后卡片优雅折叠成绿色「已全面就绪」小徽章！
  - **定时自动完全解锁卡片**：开关 + 时间展示（如 `22:30 自动完全解锁`），点击可弹出简洁时间选择弹窗（支持快捷预设如 `22:00`、`23:00`、`次日 08:00` 以及自由调整时/分），调用 `RuleStorage.setAutoUnlockSchedule(...)`。
  - **中国热门应用「一键分类速锁」区**（核心亮点）：
    - 使用 `ChineseAppCatalog.scanInstalledApps(context)` 异步扫描本机应用，展示 4 张苹果风大圆角分类卡片：**视频与短视频、手机游戏、小说与漫画、社交与社区**（显示本机已安装数量 & 已锁定数量）。
    - 每张分类卡片右侧直接提供 **「一键全锁 / 已全锁」** 快捷胶囊按钮（带按压挤压弹性动效！）；
    - 点击卡片本体打开该分类的 **BottomSheet / 弹窗**，展示按国内热度排序的该分类已安装应用列表，支持**「全选」「全部取消」**和**逐个勾选/取消**，并在底部统一设定单次时长（含 15秒测试 / 15分钟 / 30分钟）与确认同步（调用 `RuleStorage.syncCategoryApps(...)`）。
  - **今日自律战绩 + 已管控应用列表**：极简白卡片展示，支持单条编辑、开关与删除，底部提供「添加其他应用」入口。
  - **一键检查更新入口**：顶部右上角或页脚提供一个极简「检查更新 (v0.2.0)」按钮，调用 `com.discipline.clock.update.AppUpdater.checkLatestRelease(context)` 检查 GitHub Releases 新版本；发现新版本时弹窗展示更新日志并支持调用 `AppUpdater.downloadAndInstallApk(...)` 带进度条一键下载并唤起覆盖安装。
- 更新 `MainActivity.kt`：适配状态栏浅色极简沉浸体验（`enableEdgeToEdge` 或浅色状态栏文字），保持 `RuleStorage.init` 与 `MonitorForegroundService.start`。
