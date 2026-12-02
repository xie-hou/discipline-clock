package com.discipline.clock.data

/**
 * 面向中国用户的热门应用分类
 */
enum class AppCategory(val displayName: String, val subtitle: String) {
    VIDEO("视频与短视频", "抖音、B站、快手、小红书、爱奇艺等"),
    GAME("手机游戏", "自动识别本机所有游戏及主流大作"),
    NOVEL("小说与漫画", "番茄、起点、七猫、微信读书、快看等"),
    SOCIAL("社交与社区", "微博、知乎、贴吧、豆瓣、虎扑等"),
    OTHER("其他应用", "手机上已安装的其他应用")
}

/**
 * 定时自动完全解锁配置：到达设定时间后自动关闭全局管控并清除所有锁定
 */
data class AutoUnlockSchedule(
    val enabled: Boolean = false,
    /** 目标解锁小时 (0..23)，例如 22 表示 22:00 */
    val hour: Int = 22,
    /** 目标解锁分钟 (0..59) */
    val minute: Int = 30,
    /** 目标解锁的绝对时间戳（毫秒），用于精准判断跨午夜 */
    val targetEpochMs: Long = 0L
) {
    fun formattedTime(): String = String.format("%02d:%02d", hour, minute)
}

/**
 * 放纵日（自由摸鱼日）配置：
 * 放纵日当天全天完全不管控、不弹悬浮时钟、不锁屏，次日零点自动恢复自律。
 */
data class CheatDayConfig(
    /** 每周循环的放纵日，使用 Calendar.DAY_OF_WEEK 值：1=周日, 2=周一 .. 7=周六 */
    val weeklyDays: Set<Int> = emptySet(),
    /** 临时放纵的日期（yyyy-MM-dd），仅当天生效 */
    val oneOffDateKey: String = ""
)

/**
 * 单个受控应用的自律规则配置
 */
data class AppRule(
    val packageName: String,
    val appName: String,
    /** 单次连续允许使用时长（秒），默认 15 分钟 = 900 秒 */
    val singleSessionLimitSeconds: Int = 900,
    /** 触发锁定后的冷却时长（秒），默认 10 分钟 = 600 秒 */
    val cooldownSeconds: Int = 600,
    /** 「求求你让我继续看」基础需点击次数，默认 50 次 */
    val begTapTarget: Int = 50,
    /** 点满求饶后解放时长（秒），默认 10 分钟 = 600 秒 */
    val begBonusSeconds: Int = 600,
    /** 是否启用当天越求越难（每次求饶后目标次数递增） */
    val escalateBegTaps: Boolean = true,
    /** 规则开关 */
    val enabled: Boolean = true,
    /** 所属分类（便于一键分类开关/管理） */
    val category: AppCategory = AppCategory.OTHER
)

enum class UnlockChallengeMode { TAP_BEG, ENGLISH_QUIZ }

internal const val DEFAULT_ENGLISH_QUIZ_TARGET = 20
internal val ENGLISH_QUIZ_TARGET_RANGE = 5..50

/**
 * 当前前台受控应用的运行阶段
 */
enum class SessionPhase {
    IDLE,
    RUNNING,
    WARNING,
    LOCKED
}

/**
 * 悬浮时钟与主界面共用的实时状态
 */
data class ActiveSessionState(
    val packageName: String? = null,
    val appName: String = "",
    val phase: SessionPhase = SessionPhase.IDLE,
    /** 本次会话已连续运行秒数 */
    val elapsedSeconds: Int = 0,
    /** 本次会话允许上限秒数（可能是基础上限或求饶解放后的 10 分钟） */
    val limitSeconds: Int = 0,
    /** 冷却剩余秒数（仅 LOCKED 状态有效） */
    val cooldownRemainingSeconds: Int = 0,
    /** 是否处于“求饶解放”加时模式 */
    val isBegBonusMode: Boolean = false
) {
    val remainingSeconds: Int
        get() = (limitSeconds - elapsedSeconds).coerceAtLeast(0)
}

/**
 * 今日自律战绩统计
 */
data class DailyStats(
    val dateKey: String = "",
    val totalLocksTriggered: Int = 0,
    val totalBegSuccessCount: Int = 0,
    val totalBegTapsCount: Int = 0
)

/**
 * 启动锁定页时使用的 Intent Extra 常量
 */
object LockIntentExtras {
    const val EXTRA_PACKAGE_NAME = "extra_package_name"
    const val EXTRA_APP_NAME = "extra_app_name"
    const val EXTRA_COOLDOWN_END_MS = "extra_cooldown_end_ms"
    const val EXTRA_BEG_TAP_TARGET = "extra_beg_tap_target"
    const val EXTRA_BEG_BONUS_SECONDS = "extra_beg_bonus_seconds"
    const val EXTRA_TODAY_BEG_COUNT = "extra_today_beg_count"
}
