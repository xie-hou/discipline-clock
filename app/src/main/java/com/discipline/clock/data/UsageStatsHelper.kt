package com.discipline.clock.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.util.Calendar

enum class UsageSortPeriod(val label: String) {
    DAILY("今日时长"),
    MONTHLY("本月时长"),
    CATEGORY("热门分类")
}

/**
 * 通过安卓原生 UsageStatsManager 读取各应用「今日」与「本月」真实前台使用时长（毫秒）。
 */
object UsageStatsHelper {

    fun hasUsageAccessPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * 查询今日 00:00 至今各应用前台运行时长（毫秒）
     */
    fun queryTodayUsageMillis(context: Context, excludedPackages: Set<String>): Map<String, Long> {
        if (!hasUsageAccessPermission(context)) return emptyMap()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return queryUsageMap(context, UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, System.currentTimeMillis(), excludedPackages)
    }

    /**
     * 查询本月 1 日 00:00 至今各应用前台运行时长（毫秒）
     */
    fun queryMonthlyUsageMillis(context: Context, excludedPackages: Set<String>): Map<String, Long> {
        if (!hasUsageAccessPermission(context)) return emptyMap()
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return queryUsageMap(context, UsageStatsManager.INTERVAL_BEST, cal.timeInMillis, System.currentTimeMillis(), excludedPackages)
    }

    private fun queryUsageMap(
        context: Context,
        intervalType: Int,
        startMs: Long,
        endMs: Long,
        excludedPackages: Set<String>
    ): Map<String, Long> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyMap()
        val list = try {
            usm.queryUsageStats(intervalType, startMs, endMs).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        val map = HashMap<String, Long>()
        for (stat in list) {
            val pkg = stat.packageName ?: continue
            if (pkg in excludedPackages) continue
            val ms = stat.totalTimeInForeground
            if (ms > 0L) {
                map[pkg] = (map[pkg] ?: 0L) + ms
            }
        }
        return map
    }

    fun formatDurationShort(millis: Long): String {
        val totalMinutes = (millis / 60_000L).toInt()
        if (millis <= 0L) return "未使用"
        if (totalMinutes < 1) return "<1 分钟"
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours} 小时"
            else -> "${mins} 分钟"
        }
    }
}
