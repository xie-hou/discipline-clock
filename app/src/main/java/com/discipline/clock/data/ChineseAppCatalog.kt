package com.discipline.clock.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build

/**
 * 已安装应用信息（带中国区热门分类与热度排序权重）
 */
data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    /** 越小越靠前，用于按国内使用热度优先排序 */
    val popularityRank: Int = 9999
)

/**
 * 面向中国用户的热门软件分类库：
 * 支持一键打包锁定「视频」「游戏」「小说」「社交」，
 * 并通过系统 CATEGORY_GAME 自动发现手机上所有游戏。
 */
object ChineseAppCatalog {

    // 按中国用户高频沉迷程度排序（rank 越小越靠前）
    private val videoPackages = listOf(
        "com.ss.android.ugc.aweme",          // 抖音
        "com.ss.android.ugc.aweme.lite",     // 抖音极速版
        "tv.danmaku.bili",                   // 哔哩哔哩
        "com.smile.gifmaker",                // 快手
        "com.kuaishou.nebula",               // 快手极速版
        "com.xingin.xhs",                    // 小红书
        "com.tencent.qqlive",                // 腾讯视频
        "com.qiyi.video",                    // 爱奇艺
        "com.youku.phone",                   // 优酷
        "com.hunantv.imgo.activity",         // 芒果TV
        "com.ss.android.article.video",      // 西瓜视频
        "com.tencent.weishi",                // 微视
        "com.phoenix.read",                  // 红果免费短剧
        "com.dragon.read.oversea",           // 短剧
        "com.google.android.youtube"         // YouTube
    )

    private val gamePackages = listOf(
        "com.tencent.tmgp.sgame",            // 王者荣耀
        "com.tencent.tmgp.pubgmhd",          // 和平精英
        "com.miHoYo.Yuanshen",               // 原神
        "com.miHoYo.hkrpg",                  // 崩坏：星穹铁道
        "com.miHoYo.Nap",                    // 绝区零
        "com.tencent.jkchess",               // 金铲铲之战
        "com.tencent.lolm",                  // 英雄联盟手游
        "com.netease.party",                 // 蛋仔派对
        "com.netease.dwrg",                  // 第五人格
        "com.kurogame.mingchao",             // 鸣潮
        "com.tencent.tmgp.cf",               // 穿越火线手游
        "com.tencent.tmgp.speedmobile",      // QQ飞车
        "com.tencent.tmgp.dnf",              // DNF手游
        "com.hypergryph.arknights",          // 明日方舟
        "com.netease.yys",                   // 阴阳师
        "com.happyelements.AndroidAnimal",   // 开心消消乐
        "com.qqgame.hlddz",                  // 欢乐斗地主
        "com.bf.sgs.hdexp"                   // 三国杀
    )

    private val novelPackages = listOf(
        "com.dragon.read",                   // 番茄免费小说
        "com.qidian.QDReader",               // 起点读书
        "com.kmxs.reader",                   // 七猫免费小说
        "com.tencent.weread",                // 微信读书
        "com.chaozh.iReaderFree",            // 掌阅
        "com.shuqi.controller",              // 书旗小说
        "com.jjwxc.reader",                  // 晋江小说阅读
        "com.kuaikan.comic",                 // 快看漫画
        "com.bilibili.comic",                // 哔哩哔哩漫画
        "com.qq.reader",                     // QQ阅读
        "com.martian.ttbookhd"               // 淘小说
    )

    private val socialPackages = listOf(
        "com.sina.weibo",                    // 微博
        "com.zhihu.android",                 // 知乎
        "com.baidu.tieba",                   // 百度贴吧
        "com.douban.frodo",                  // 豆瓣
        "com.ss.android.article.news",       // 今日头条
        "com.hupu.games",                    // 虎扑
        "gov.pianzong.androidnga",           // NGA玩家社区
        "com.tencent.mobileqq",              // QQ
        "com.tencent.mm"                     // 微信
    )

    private val packageCategoryMap: Map<String, Pair<AppCategory, Int>> = buildMap {
        videoPackages.forEachIndexed { idx, pkg -> put(pkg, AppCategory.VIDEO to idx) }
        gamePackages.forEachIndexed { idx, pkg -> put(pkg, AppCategory.GAME to idx) }
        novelPackages.forEachIndexed { idx, pkg -> put(pkg, AppCategory.NOVEL to idx) }
        socialPackages.forEachIndexed { idx, pkg -> put(pkg, AppCategory.SOCIAL to idx) }
    }

    private val gameKeywords = listOf(
        "game", "tmgp", "mihoyo", "netease", "supercell", "kurogame", "hypergryph", "lilith"
    )

    fun classifyApp(packageName: String, appInfo: ApplicationInfo?): Pair<AppCategory, Int> {
        packageCategoryMap[packageName]?.let { return it }

        if (appInfo != null) {
            val isSystemGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.category == ApplicationInfo.CATEGORY_GAME
            } else {
                @Suppress("DEPRECATION")
                (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            }
            if (isSystemGame) return AppCategory.GAME to 500

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                when (appInfo.category) {
                    ApplicationInfo.CATEGORY_VIDEO -> return AppCategory.VIDEO to 500
                    ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL to 500
                }
            }
        }

        val lower = packageName.lowercase()
        if (gameKeywords.any { lower.contains(it) }) {
            return AppCategory.GAME to 600
        }
        return AppCategory.OTHER to 9999
    }

    /**
     * 扫描手机上所有可启动应用，按中国热门分类与热度排序返回
     */
    fun scanInstalledApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = pm.queryIntentActivities(launcherIntent, 0)
        val seen = HashSet<String>()
        val result = mutableListOf<InstalledAppInfo>()

        for (ri in resolveList) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == selfPkg || !seen.add(pkg)) continue
            val label = try {
                ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            } catch (_: Exception) {
                pkg
            }
            val appInfo = try {
                pm.getApplicationInfo(pkg, 0)
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
            val (category, rank) = classifyApp(pkg, appInfo)
            result.add(
                InstalledAppInfo(
                    packageName = pkg,
                    appName = label,
                    category = category,
                    popularityRank = rank
                )
            )
        }

        return result.sortedWith(
            compareBy<InstalledAppInfo> { it.category.ordinal }
                .thenBy { it.popularityRank }
                .thenBy { it.appName.lowercase() }
        )
    }
}
