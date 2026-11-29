package com.discipline.clock.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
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

    @Volatile
    private var initialized = false
    private lateinit var prefs: SharedPreferences

    private val _rules = MutableStateFlow<List<AppRule>>(emptyList())
    val rules: StateFlow<List<AppRule>> = _rules.asStateFlow()

    private val _activeSession = MutableStateFlow(ActiveSessionState())
    val activeSession: StateFlow<ActiveSessionState> = _activeSession.asStateFlow()

    private val _dailyStats = MutableStateFlow(DailyStats())
    val dailyStats: StateFlow<DailyStats> = _dailyStats.asStateFlow()

    private val _masterEnabled = MutableStateFlow(true)
    val masterEnabled: StateFlow<Boolean> = _masterEnabled.asStateFlow()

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

        // Load rules
        val rulesJson = prefs.getString(KEY_RULES, null)
        val loadedRules = mutableListOf<AppRule>()
        if (!rulesJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(rulesJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    loadedRules.add(
                        AppRule(
                            packageName = obj.getString("packageName"),
                            appName = obj.getString("appName"),
                            singleSessionLimitSeconds = obj.optInt("singleSessionLimitSeconds", 900),
                            cooldownSeconds = obj.optInt("cooldownSeconds", 600),
                            begTapTarget = obj.optInt("begTapTarget", 50),
                            begBonusSeconds = obj.optInt("begBonusSeconds", 600),
                            escalateBegTaps = obj.optBoolean("escalateBegTaps", true),
                            enabled = obj.optBoolean("enabled", true)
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
                    if (endMs > now) cooldownEndMap[pkg] = endMs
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
                    if (sec > 0) pendingBonusMap[pkg] = sec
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

    @Synchronized
    fun upsertRule(context: Context, rule: AppRule) {
        ensureInit(context)
        val list = _rules.value.toMutableList()
        val idx = list.indexOfFirst { it.packageName == rule.packageName }
        if (idx >= 0) list[idx] = rule else list.add(rule)
        _rules.value = list
        saveRulesLocked(list)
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
        _rules.value.firstOrNull { it.packageName == packageName && it.enabled }

    fun updateActiveSession(state: ActiveSessionState) {
        _activeSession.value = state
    }

    @Synchronized
    fun startCooldown(context: Context, packageName: String, cooldownSeconds: Int): Long {
        ensureInit(context)
        ensureDateCurrentLocked()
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
        val endMs = cooldownEndMap[packageName] ?: return 0L
        if (endMs <= System.currentTimeMillis()) {
            cooldownEndMap.remove(packageName)
            saveCooldownsLocked()
            return 0L
        }
        return endMs
    }

    /**
     * 计算某应用当前这一次求饶需要点击的次数（支持越求越难递增）
     */
    @Synchronized
    fun getRequiredBegTaps(rule: AppRule): Int {
        ensureDateCurrentLocked()
        val count = todayAppBegCounts[rule.packageName] ?: 0
        if (!rule.escalateBegTaps) return rule.begTapTarget.coerceAtLeast(1)
        // 第1次: 1x, 第2次: 1.5x, 第3次: 2x ... 上限 4x
        val multiplier = (1.0 + count * 0.5).coerceAtMost(4.0)
        return (rule.begTapTarget * multiplier).toInt().coerceAtLeast(1)
    }

    @Synchronized
    fun getTodayBegCount(packageName: String): Int {
        ensureDateCurrentLocked()
        return todayAppBegCounts[packageName] ?: 0
    }

    /**
     * 「求求你让我继续看」点满后调用：
     * 1. 立即解除该应用当前冷却锁；
     * 2. 写入一次性的解放加时时长（默认 10 分钟），供监控引擎接管倒计时；
     * 3. 更新今日求饶战绩。
     */
    @Synchronized
    fun grantBegBonus(context: Context, packageName: String, tapsDone: Int, bonusSeconds: Int = 600) {
        ensureInit(context)
        ensureDateCurrentLocked()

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

    /**
     * 监控引擎在重新进入目标应用时消耗一次“求饶解放加时”，返回加时秒数（无则返回 null）
     */
    @Synchronized
    fun consumePendingBonusSeconds(context: Context, packageName: String): Int? {
        ensureInit(context)
        val bonus = pendingBonusMap.remove(packageName) ?: return null
        saveBonusesLocked()
        return bonus
    }

    private fun saveRulesLocked(list: List<AppRule>) {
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
                }
            )
        }
        prefs.edit().putString(KEY_RULES, arr.toString()).apply()
    }

    private fun saveCooldownsLocked() {
        val obj = JSONObject()
        cooldownEndMap.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_COOLDOWNS, obj.toString()).apply()
    }

    private fun saveBonusesLocked() {
        val obj = JSONObject()
        pendingBonusMap.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_BONUS_SECONDS, obj.toString()).apply()
    }

    private fun saveAppBegCountsLocked() {
        val obj = JSONObject()
        todayAppBegCounts.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_APP_BEG_COUNTS, obj.toString()).apply()
    }
}
