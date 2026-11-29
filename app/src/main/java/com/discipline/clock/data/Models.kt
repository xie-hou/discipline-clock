package com.discipline.clock.data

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
    val enabled: Boolean = true
)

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
