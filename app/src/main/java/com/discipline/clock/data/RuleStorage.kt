package com.discipline.clock.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 本地持久化与跨模块共享状态仓库（单进程单例）。
 * 服务层（service）、锁屏页（lock）、主界面（ui）统一通过本仓库读写数据。
 */
object RuleStorage {
    private const val PREF_NAME = "discipline_clock_prefs"
    private const val KEY_RULES = "rules_json"
    private const val KEY_COOLDOWNS = "cooldowns_json"
    private const val KEY_BONUS_SECONDS = "bonus_seconds_json"
    private const val KEY_STATS_DATE = "stats_date"
    private const val KEY_STATS_LOCKS = "stats_locks"
    private const val KEY_STATS_BEG_SUCCESS = "stats_beg_success"
    private const val KEY_STATS_BEG_TAPS = "stats_beg_taps"
    private const val KEY_APP_BEG_COUNTS = "app_beg_counts_json"
    private const val KEY_MASTER_ENABLED = "master_enabled"
    private const val KEY_AUTO_UNLOCK_ENABLED = "auto_unlock_enabled"
    private const val KEY_AUTO_UNLOCK_HOUR = "auto_unlock_hour"
    private const val KEY_AUTO_UNLOCK_MINUTE = "auto_unlock_minute"
    private const val KEY_AUTO_UNLOCK_TARGET_MS = "auto_unlock_target_ms"
    private const val KEY_CHEAT_WEEKLY_DAYS = "cheat_weekly_days"
    private const val KEY_CHEAT_ONEOFF_DATE = "cheat_oneoff_date"
    private const val KEY_SKIN_INDEX = "skin_index"
    private const val KEY_CLOCK_FACE_INDEX = "clock_face_index"

    private const val KEY_EXCLUDED_PACKAGES = "excluded_packages"
    private const val KEY_DEFAULT_UNLOCK_MODE = "default_unlock_mode"
    private const val KEY_ENGLISH_QUIZ_TARGET = "english_quiz_target"

    @Volatile
    private var initialized = false
    private lateinit var prefs: SharedPreferences

    private val _rules = MutableStateFlow<List<AppRule>>(emptyList())
    val rules: StateFlow<List<AppRule>> = _rules.asStateFlow()

    private val _excludedPackages = MutableStateFlow<Set<String>>(emptySet())
    val excludedPackages: StateFlow<Set<String>> = _excludedPackages.asStateFlow()

    private val _defaultUnlockMode = MutableStateFlow(UnlockChallengeMode.ENGLISH_QUIZ)
    val defaultUnlockMode: StateFlow<UnlockChallengeMode> = _defaultUnlockMode.asStateFlow()

    private val _englishQuizTarget = MutableStateFlow(DEFAULT_ENGLISH_QUIZ_TARGET)
    val englishQuizTarget: StateFlow<Int> = _englishQuizTarget.asStateFlow()

    private val _activeSession = MutableStateFlow(ActiveSessionState())
    val activeSession: StateFlow<ActiveSessionState> = _activeSession.asStateFlow()

    private val _dailyStats = MutableStateFlow(DailyStats())
    val dailyStats: StateFlow<DailyStats> = _dailyStats.asStateFlow()

    private val _masterEnabled = MutableStateFlow(true)
    val masterEnabled: StateFlow<Boolean> = _masterEnabled.asStateFlow()

    private val _autoUnlockSchedule = MutableStateFlow(AutoUnlockSchedule())
    val autoUnlockSchedule: StateFlow<AutoUnlockSchedule> = _autoUnlockSchedule.asStateFlow()

    private val _cheatDayConfig = MutableStateFlow(CheatDayConfig())
    val cheatDayConfig: StateFlow<CheatDayConfig> = _cheatDayConfig.asStateFlow()

    private val _skinIndex = MutableStateFlow(0)
    val skinIndex: StateFlow<Int> = _skinIndex.asStateFlow()

    private val _clockFaceIndex = MutableStateFlow(0)
    val clockFaceIndex: StateFlow<Int> = _clockFaceIndex.asStateFlow()

    private val cooldownEndMap = mutableMapOf<String, Long>()
    private val pendingBonusMap = mutableMapOf<String, Int>()
    private val todayAppBegCounts = mutableMapOf<String, Int>()

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        loadFromPrefs()
        initialized = true
    }

    private fun ensureInit(context: Context) {
        if (!initialized) init(context)
    }

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    @Synchronized
    private fun loadFromPrefs() {
        _masterEnabled.value = prefs.getBoolean(KEY_MASTER_ENABLED, true)

        _autoUnlockSchedule.value = AutoUnlockSchedule(
            enabled = prefs.getBoolean(KEY_AUTO_UNLOCK_ENABLED, false),
            hour = prefs.getInt(KEY_AUTO_UNLOCK_HOUR, 22),
            minute = prefs.getInt(KEY_AUTO_UNLOCK_MINUTE, 30),
            targetEpochMs = prefs.getLong(KEY_AUTO_UNLOCK_TARGET_MS, 0L)
        )

        val savedWeekly = prefs.getString(KEY_CHEAT_WEEKLY_DAYS, "").orEmpty()
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
        val savedOneOff = prefs.getString(KEY_CHEAT_ONEOFF_DATE, "").orEmpty()
        _cheatDayConfig.value = CheatDayConfig(
            weeklyDays = savedWeekly,
            oneOffDateKey = savedOneOff
        )
        _skinIndex.value = prefs.getInt(KEY_SKIN_INDEX, 0).coerceIn(0, 3)
        _clockFaceIndex.value = prefs.getInt(KEY_CLOCK_FACE_INDEX, 0).coerceIn(0, 3)

        _excludedPackages.value = prefs.getStringSet(KEY_EXCLUDED_PACKAGES, emptySet()).orEmpty().toSet()
        val savedMode = prefs.getString(KEY_DEFAULT_UNLOCK_MODE, null)
        _defaultUnlockMode.value = UnlockChallengeMode.entries.firstOrNull { it.name == savedMode }
            ?: UnlockChallengeMode.ENGLISH_QUIZ
        _englishQuizTarget.value = prefs.getInt(KEY_ENGLISH_QUIZ_TARGET, DEFAULT_ENGLISH_QUIZ_TARGET)
            .coerceIn(ENGLISH_QUIZ_TARGET_RANGE)

        // Load rules
        val rulesJson = prefs.getString(KEY_RULES, null)
        val loadedRules = mutableListOf<AppRule>()
        if (!rulesJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(rulesJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val packageName = obj.optString("packageName")
                    if (packageName.isBlank()) continue
                    val catName = obj.optString("category", AppCategory.OTHER.name)
                    val category = try {
                        AppCategory.valueOf(catName)
                    } catch (_: Exception) {
                        AppCategory.OTHER
                    }
                    loadedRules.add(
                        AppRule(
                            packageName = packageName,
                            appName = obj.optString("appName", packageName),
                            singleSessionLimitSeconds = obj.optInt("singleSessionLimitSeconds", 900),
                            cooldownSeconds = obj.optInt("cooldownSeconds", 600),
                            begTapTarget = obj.optInt("begTapTarget", 50),
                            begBonusSeconds = obj.optInt("begBonusSeconds", 600),
                            escalateBegTaps = obj.optBoolean("escalateBegTaps", true),
                            enabled = obj.optBoolean("enabled", true),
                            category = category
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }
        _rules.value = loadedRules

        // Load cooldowns
        cooldownEndMap.clear()
        val cdJson = prefs.getString(KEY_COOLDOWNS, null)
        if (!cdJson.isNullOrBlank()) {
            try {
                val obj = JSONObject(cdJson)
                val now = System.currentTimeMillis()
                obj.keys().forEach { pkg ->
                    val endMs = obj.optLong(pkg, 0L)
                    if (endMs > now && !isPackageExcluded(pkg)) cooldownEndMap[pkg] = endMs
                }
            } catch (_: Exception) {
            }
        }

        // Load pending bonuses
        pendingBonusMap.clear()
        val bonusJson = prefs.getString(KEY_BONUS_SECONDS, null)
        if (!bonusJson.isNullOrBlank()) {
            try {
                val obj = JSONObject(bonusJson)
                obj.keys().forEach { pkg ->
                    val sec = obj.optInt(pkg, 0)
                    if (sec > 0 && !isPackageExcluded(pkg)) pendingBonusMap[pkg] = sec
                }
            } catch (_: Exception) {
            }
        }

        // Load daily stats (reset if new day)
        val today = todayKey()
        val savedDate = prefs.getString(KEY_STATS_DATE, "")
        if (savedDate == today) {
            _dailyStats.value = DailyStats(
                dateKey = today,
                totalLocksTriggered = prefs.getInt(KEY_STATS_LOCKS, 0),
                totalBegSuccessCount = prefs.getInt(KEY_STATS_BEG_SUCCESS, 0),
                totalBegTapsCount = prefs.getInt(KEY_STATS_BEG_TAPS, 0)
            )
            todayAppBegCounts.clear()
            val begJson = prefs.getString(KEY_APP_BEG_COUNTS, null)
            if (!begJson.isNullOrBlank()) {
                try {
                    val obj = JSONObject(begJson)
                    obj.keys().forEach { pkg ->
                        todayAppBegCounts[pkg] = obj.optInt(pkg, 0)
                    }
                } catch (_: Exception) {
                }
            }
        } else {
            resetDailyStatsLocked(today)
        }
    }

    private fun resetDailyStatsLocked(today: String) {
        todayAppBegCounts.clear()
        _dailyStats.value = DailyStats(dateKey = today)
        prefs.edit()
            .putString(KEY_STATS_DATE, today)
            .putInt(KEY_STATS_LOCKS, 0)
            .putInt(KEY_STATS_BEG_SUCCESS, 0)
            .putInt(KEY_STATS_BEG_TAPS, 0)
            .putString(KEY_APP_BEG_COUNTS, "{}")
            .apply()
    }

    private fun ensureDateCurrentLocked() {
        val today = todayKey()
        if (_dailyStats.value.dateKey != today) {
            resetDailyStatsLocked(today)
        }
    }

    @Synchronized
    fun setMasterEnabled(context: Context, enabled: Boolean) {
        ensureInit(context)
        _masterEnabled.value = enabled
        prefs.edit().putBoolean(KEY_MASTER_ENABLED, enabled).apply()
    }

    /**
     * 设置「到几点钟自动完全解锁」：
     * 如果设定的时分在当前时间之前，则自动顺延至明天该时间点。
     */
    @Synchronized
    fun setAutoUnlockSchedule(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        ensureInit(context)
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val targetMs = if (enabled) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, h)
                set(Calendar.MINUTE, m)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis <= System.currentTimeMillis()) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            cal.timeInMillis
        } else {
            0L
        }
        val schedule = AutoUnlockSchedule(
            enabled = enabled,
            hour = h,
            minute = m,
            targetEpochMs = targetMs
        )
        _autoUnlockSchedule.value = schedule
        prefs.edit()
            .putBoolean(KEY_AUTO_UNLOCK_ENABLED, enabled)
            .putInt(KEY_AUTO_UNLOCK_HOUR, h)
            .putInt(KEY_AUTO_UNLOCK_MINUTE, m)
            .putLong(KEY_AUTO_UNLOCK_TARGET_MS, targetMs)
            .apply()
    }

    /**
     * 检查是否已经到达「自动完全解锁时间」。
     * 如果到达：自动关闭全局管控、清空所有冷却锁、关闭本次定时解锁计划，并返回 true。
     */
    @Synchronized
    fun checkAndApplyAutoUnlock(context: Context): Boolean {
        ensureInit(context)
        val schedule = _autoUnlockSchedule.value
        if (!schedule.enabled || schedule.targetEpochMs <= 0L) return false
        if (System.currentTimeMillis() < schedule.targetEpochMs) return false

        // Trigger full auto-unlock!
        _masterEnabled.value = false
        cooldownEndMap.clear()
        pendingBonusMap.clear()
        val cleared = schedule.copy(enabled = false, targetEpochMs = 0L)
        _autoUnlockSchedule.value = cleared
        _activeSession.value = ActiveSessionState()

        prefs.edit()
            .putBoolean(KEY_MASTER_ENABLED, false)
            .putBoolean(KEY_AUTO_UNLOCK_ENABLED, false)
            .putLong(KEY_AUTO_UNLOCK_TARGET_MS, 0L)
            .apply()
        saveCooldownsLocked()
        saveBonusesLocked()
        return true
    }

    /** Skins: optical liquid glass, black gold, porcelain jade, warm champagne. */
    @Synchronized
    fun setSkinIndex(context: Context, index: Int) {
        ensureInit(context)
        val safe = index.coerceIn(0, 3)
        _skinIndex.value = safe
        prefs.edit().putInt(KEY_SKIN_INDEX, safe).apply()
    }

    fun setClockFaceIndex(context: Context, index: Int) {
        ensureInit(context)
        val safe = index.coerceIn(0, 3)
        _clockFaceIndex.value = safe
        prefs.edit().putInt(KEY_CLOCK_FACE_INDEX, safe).apply()
    }

    /**
     * 判断今天是否为「放纵日」（每周循环命中 OR 今日临时放纵命中）
     */
    fun isCheatDayActiveToday(): Boolean {
        val cfg = _cheatDayConfig.value
        val today = todayKey()
        if (cfg.oneOffDateKey == today) return true
        val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        return dow in cfg.weeklyDays
    }

    /**
     * 切换某一天（Calendar.DAY_OF_WEEK: 1=周日..7=周六）是否为每周循环放纵日
     */
    @Synchronized
    fun toggleWeeklyCheatDay(context: Context, dayOfWeek: Int) {
        ensureInit(context)
        if (dayOfWeek !in 1..7) return
        val current = _cheatDayConfig.value
        val updatedDays = if (dayOfWeek in current.weeklyDays) {
            current.weeklyDays - dayOfWeek
        } else {
            current.weeklyDays + dayOfWeek
        }
        val next = current.copy(weeklyDays = updatedDays)
        _cheatDayConfig.value = next
        prefs.edit().putString(KEY_CHEAT_WEEKLY_DAYS, updatedDays.sorted().joinToString(",")).apply()
        if (isCheatDayActiveToday()) {
            cooldownEndMap.clear()
            saveCooldownsLocked()
            _activeSession.value = ActiveSessionState()
        }
    }

    /**
     * 开启/关闭「今天临时放纵一天」
     */
    @Synchronized
    fun setTodayOneOffCheatDay(context: Context, enabled: Boolean) {
        ensureInit(context)
        val today = todayKey()
        val next = _cheatDayConfig.value.copy(oneOffDateKey = if (enabled) today else "")
        _cheatDayConfig.value = next
        prefs.edit().putString(KEY_CHEAT_ONEOFF_DATE, next.oneOffDateKey).apply()
        if (enabled) {
            cooldownEndMap.clear()
            saveCooldownsLocked()
            _activeSession.value = ActiveSessionState()
        }
    }

    fun isPackageExcluded(packageName: String): Boolean = packageName in _excludedPackages.value

    @Synchronized
    fun setPackageExcluded(context: Context, packageName: String, excluded: Boolean) {
        ensureInit(context)
        if (packageName.isBlank() || packageName == context.packageName || isPackageExcluded(packageName) == excluded) return

        val packages = if (excluded) _excludedPackages.value + packageName else _excludedPackages.value - packageName
        val edit = prefs.edit().putStringSet(KEY_EXCLUDED_PACKAGES, packages)
        if (excluded) {
            cooldownEndMap.remove(packageName)
            pendingBonusMap.remove(packageName)
            edit.putString(KEY_COOLDOWNS, encodeCooldowns())
                .putString(KEY_BONUS_SECONDS, encodeBonuses())
            if (_activeSession.value.packageName == packageName) _activeSession.value = ActiveSessionState()
        }
        edit.apply()
        _excludedPackages.value = packages
    }

    @Synchronized
    fun setDefaultUnlockMode(context: Context, mode: UnlockChallengeMode) {
        ensureInit(context)
        prefs.edit().putString(KEY_DEFAULT_UNLOCK_MODE, mode.name).apply()
        _defaultUnlockMode.value = mode
    }

    @Synchronized
    fun setEnglishQuizTarget(context: Context, target: Int) {
        ensureInit(context)
        val boundedTarget = target.coerceIn(ENGLISH_QUIZ_TARGET_RANGE)
        prefs.edit().putInt(KEY_ENGLISH_QUIZ_TARGET, boundedTarget).apply()
        _englishQuizTarget.value = boundedTarget
    }

    @Synchronized
    fun upsertRule(context: Context, rule: AppRule, activateGuard: Boolean = false) {
        ensureInit(context)
        if (isPackageExcluded(rule.packageName)) return
        val list = _rules.value.toMutableList()
        val idx = list.indexOfFirst { it.packageName == rule.packageName }
        if (idx >= 0) list[idx] = rule else list.add(rule)
        val activate = activateGuard && rule.enabled
        val immediate = if (activate && rule.singleSessionLimitSeconds == 0) setOf(rule.packageName) else emptySet()
        saveRuleChangeLocked(context, list, activate, immediate)
    }

    /**
     * 批量同步某个分类下的受控应用（用于「一键锁视频 / 一键锁游戏 / 分类内自由勾选取消」）
     */
    @Synchronized
    fun syncCategoryApps(
        context: Context,
        category: AppCategory,
        selectedApps: List<InstalledAppInfo>,
        allCategoryPackageNames: Set<String>,
        singleSessionLimitSeconds: Int? = null,
        cooldownSeconds: Int = 600,
        begTapTarget: Int = 50,
        begBonusSeconds: Int = 600,
        escalateBegTaps: Boolean = true
    ) {
        ensureInit(context)
        val allowedApps = selectedApps.filterNot { isPackageExcluded(it.packageName) }
        val selectedPkgs = allowedApps.map { it.packageName }.toSet()
        val existingByPkg = _rules.value.associateBy { it.packageName }
        val result = _rules.value.filterNot { it.packageName in allCategoryPackageNames && !isPackageExcluded(it.packageName) }.toMutableList()

        // Remove cooldowns for deselected apps in this category
        (allCategoryPackageNames - selectedPkgs).forEach { removedPkg ->
            cooldownEndMap.remove(removedPkg)
            pendingBonusMap.remove(removedPkg)
        }

        val immediate = mutableSetOf<String>()
        allowedApps.forEach { app ->
            val old = existingByPkg[app.packageName]
            val limit = singleSessionLimitSeconds ?: old?.singleSessionLimitSeconds ?: 0
            if (limit == 0 && (singleSessionLimitSeconds != null || old?.enabled != true)) {
                immediate.add(app.packageName)
            }
            if (old != null) {
                result.add(old.copy(enabled = true, category = category, singleSessionLimitSeconds = limit))
            } else {
                result.add(
                    AppRule(
                        packageName = app.packageName,
                        appName = app.appName,
                        singleSessionLimitSeconds = limit,
                        cooldownSeconds = cooldownSeconds,
                        begTapTarget = begTapTarget,
                        begBonusSeconds = begBonusSeconds,
                        escalateBegTaps = escalateBegTaps,
                        enabled = true,
                        category = category
                    )
                )
            }
        }

        saveCooldownsLocked()
        saveRuleChangeLocked(context, result, allowedApps.isNotEmpty(), immediate)
    }

    @Synchronized
    fun removeRule(context: Context, packageName: String) {
        ensureInit(context)
        val list = _rules.value.filterNot { it.packageName == packageName }
        _rules.value = list
        cooldownEndMap.remove(packageName)
        pendingBonusMap.remove(packageName)
        saveRulesLocked(list)
        saveCooldownsLocked()
        saveBonusesLocked()
    }

    fun getRule(packageName: String): AppRule? =
        _rules.value.firstOrNull { it.packageName == packageName && it.enabled && !isPackageExcluded(packageName) }

    @Synchronized
    fun updateActiveSession(state: ActiveSessionState) {
        if (state.packageName?.let(::isPackageExcluded) == true) return
        _activeSession.value = state
    }

    @Synchronized
    fun startCooldown(context: Context, packageName: String, cooldownSeconds: Int): Long {
        ensureInit(context)
        ensureDateCurrentLocked()
        if (isPackageExcluded(packageName)) return 0L
        val endMs = System.currentTimeMillis() + cooldownSeconds * 1000L
        cooldownEndMap[packageName] = endMs
        saveCooldownsLocked()

        val updated = _dailyStats.value.copy(
            totalLocksTriggered = _dailyStats.value.totalLocksTriggered + 1
        )
        _dailyStats.value = updated
        prefs.edit().putInt(KEY_STATS_LOCKS, updated.totalLocksTriggered).apply()
        return endMs
    }

    @Synchronized
    fun getCooldownEndMs(packageName: String): Long {
        if (isPackageExcluded(packageName)) return 0L
        val endMs = cooldownEndMap[packageName] ?: return 0L
        if (endMs <= System.currentTimeMillis()) {
            cooldownEndMap.remove(packageName)
            saveCooldownsLocked()
            return 0L
        }
        return endMs
    }

    @Synchronized
    fun getRequiredBegTaps(rule: AppRule): Int {
        ensureDateCurrentLocked()
        val count = todayAppBegCounts[rule.packageName] ?: 0
        if (!rule.escalateBegTaps) return rule.begTapTarget.coerceAtLeast(1)
        val multiplier = (1.0 + count * 0.5).coerceAtMost(4.0)
        return (rule.begTapTarget * multiplier).toInt().coerceAtLeast(1)
    }

    @Synchronized
    fun getTodayBegCount(packageName: String): Int {
        ensureDateCurrentLocked()
        return todayAppBegCounts[packageName] ?: 0
    }

    @Synchronized
    internal fun completeUnlockChallenge(
        context: Context, packageName: String, cooldownEndMs: Long, tapsDone: Int, bonusSeconds: Int
    ): Boolean {
        ensureInit(context)
        if (checkAndApplyAutoUnlock(context) || !masterEnabled.value || isCheatDayActiveToday() ||
            getRule(packageName) == null || cooldownEndMs <= 0L || getCooldownEndMs(packageName) != cooldownEndMs
        ) return false
        grantBegBonus(context, packageName, tapsDone, bonusSeconds)
        return true
    }

    @Synchronized
    fun grantBegBonus(context: Context, packageName: String, tapsDone: Int, bonusSeconds: Int = 600) {
        ensureInit(context)
        ensureDateCurrentLocked()

        if (isPackageExcluded(packageName)) return
        cooldownEndMap.remove(packageName)
        pendingBonusMap[packageName] = bonusSeconds
        todayAppBegCounts[packageName] = (todayAppBegCounts[packageName] ?: 0) + 1

        val updated = _dailyStats.value.copy(
            totalBegSuccessCount = _dailyStats.value.totalBegSuccessCount + 1,
            totalBegTapsCount = _dailyStats.value.totalBegTapsCount + tapsDone
        )
        _dailyStats.value = updated

        saveCooldownsLocked()
        saveBonusesLocked()
        saveAppBegCountsLocked()
        prefs.edit()
            .putInt(KEY_STATS_BEG_SUCCESS, updated.totalBegSuccessCount)
            .putInt(KEY_STATS_BEG_TAPS, updated.totalBegTapsCount)
            .apply()
    }

    @Synchronized
    fun consumePendingBonusSeconds(context: Context, packageName: String): Int? {
        ensureInit(context)
        if (isPackageExcluded(packageName)) return null
        val bonus = pendingBonusMap.remove(packageName) ?: return null
        saveBonusesLocked()
        return bonus
    }

    private fun saveRuleChangeLocked(
        context: Context, list: List<AppRule>, activate: Boolean, immediatePackages: Set<String>
    ) {
        // Consume any elapsed schedule before explicitly re-arming the guard.
        if (activate) checkAndApplyAutoUnlock(context)
        immediatePackages.forEach { pendingBonusMap.remove(it) }
        val active = _activeSession.value
        if (active.isBegBonusMode && active.packageName in immediatePackages) {
            _activeSession.value = ActiveSessionState()
        }
        val edit = prefs.edit().putString(KEY_RULES, encodeRules(list))
            .putString(KEY_BONUS_SECONDS, encodeBonuses())
        if (activate) edit.putBoolean(KEY_MASTER_ENABLED, true)
        edit.apply()
        _rules.value = list
        if (activate) _masterEnabled.value = true
    }

    private fun saveRulesLocked(list: List<AppRule>) {
        prefs.edit().putString(KEY_RULES, encodeRules(list)).apply()
    }

    private fun encodeRules(list: List<AppRule>): String {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("packageName", r.packageName)
                    put("appName", r.appName)
                    put("singleSessionLimitSeconds", r.singleSessionLimitSeconds)
                    put("cooldownSeconds", r.cooldownSeconds)
                    put("begTapTarget", r.begTapTarget)
                    put("begBonusSeconds", r.begBonusSeconds)
                    put("escalateBegTaps", r.escalateBegTaps)
                    put("enabled", r.enabled)
                    put("category", r.category.name)
                }
            )
        }
        return arr.toString()
    }

    private fun saveCooldownsLocked() {
        prefs.edit().putString(KEY_COOLDOWNS, encodeCooldowns()).apply()
    }

    private fun encodeCooldowns(): String {
        val obj = JSONObject()
        cooldownEndMap.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun saveBonusesLocked() {
        prefs.edit().putString(KEY_BONUS_SECONDS, encodeBonuses()).apply()
    }

    private fun encodeBonuses(): String {
        val obj = JSONObject()
        pendingBonusMap.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun saveAppBegCountsLocked() {
        val obj = JSONObject()
        todayAppBegCounts.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_APP_BEG_COUNTS, obj.toString()).apply()
    }
}
