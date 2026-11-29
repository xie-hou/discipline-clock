package com.discipline.clock.update

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipFile

data class ReleaseInfo(
    val tagName: String,
    val title: String,
    val notes: String,
    val apkDownloadUrl: String,
    val hasUpdate: Boolean
)

/**
 * 基于 GitHub Releases 的应用内一键更新器（内测/个人自用阶段免传包；
 * 后续上架应用商店时可通过关闭入口或编译开关移除自更新以符合商店合规要求）。
 */
object AppUpdater {
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/xie-hou/discipline-clock/releases/latest"

    private const val MIN_APK_BYTES = 1024L * 1024
    private val releaseSources = listOf(
        "https://cdn.jsdelivr.net/gh/xie-hou/discipline-clock@main/latest.json",
        "https://fastly.jsdelivr.net/gh/xie-hou/discipline-clock@main/latest.json",
        "https://ghfast.top/https://raw.githubusercontent.com/xie-hou/discipline-clock/main/latest.json",
        LATEST_RELEASE_API
    )

    fun getCurrentVersionName(context: Context): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "0.2.0"
        } catch (_: Exception) {
            "0.2.0"
        }
    }

    suspend fun checkLatestRelease(context: Context): Result<ReleaseInfo> = withContext(Dispatchers.IO) {
        val current = getCurrentVersionName(context)
        trySources(releaseSources) { source ->
            val isGitHubApi = source == LATEST_RELEASE_API
            val conn = openConnection(source).apply {
                setRequestProperty("Accept", if (isGitHubApi) "application/vnd.github+json" else "application/json")
            }
            try {
                val code = conn.responseCode
                if (isGitHubApi && code == HttpURLConnection.HTTP_NOT_FOUND) {
                    ReleaseInfo(current, "当前已是最新版本", "尚未发布线上更新包。", "", false)
                } else {
                    check(code == HttpURLConnection.HTTP_OK) { "检查更新失败 (HTTP $code)" }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val tag = json.getString(if (isGitHubApi) "tag_name" else "tagName").trim()
                    check(tag.matches(Regex("[vV]?\\d+(\\.\\d+)*(?:[-+][0-9A-Za-z.+-]+)?"))) { "无效的版本号" }
                    val title = json.optString(if (isGitHubApi) "name" else "title", tag).ifBlank { tag }
                    val notes = json.optString(if (isGitHubApi) "body" else "notes", "优化界面与体验")
                    val apkUrl = if (isGitHubApi) {
                        val assets = json.optJSONArray("assets")
                        (0 until (assets?.length() ?: 0)).firstNotNullOfOrNull { index ->
                            val asset = assets?.optJSONObject(index)
                            asset?.optString("browser_download_url")?.takeIf {
                                asset.optString("name").endsWith(".apk", ignoreCase = true) &&
                                    it.startsWith("https://")
                            }
                        }.orEmpty()
                    } else {
                        json.getString("apkDownloadUrl").also {
                            check(it.startsWith("https://") && !URL(it).host.isNullOrBlank()) { "无效的 APK 地址" }
                        }
                    }
                    ReleaseInfo(tag, title, notes, apkUrl, apkUrl.isNotBlank() && isNewerVersion(tag, current))
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun downloadAndInstallApk(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                withContext(Dispatchers.Main) {
                    val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = android.net.Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                return@withContext Result.failure(IllegalStateException("请先允许「安装未知应用」权限，再点击更新"))
            }

            val sources = if (apkUrl.startsWith("https://github.com/")) {
                listOf("https://ghfast.top/$apkUrl", "https://gh-proxy.com/$apkUrl", "https://mirror.ghproxy.com/$apkUrl", apkUrl)
            } else {
                listOf(apkUrl)
            }
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = trySources(sources) { source ->
                onProgress(0f)
                val candidate = File.createTempFile("discipline-clock-", ".apk", updatesDir)
                var valid = false
                try {
                    downloadApk(source, candidate, onProgress)
                    valid = true
                    candidate
                } finally {
                    if (!valid) candidate.delete()
                }
            }.getOrThrow()
            onProgress(1f)

            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun openConnection(source: String): HttpURLConnection =
        (URL(source).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 6_000
            readTimeout = 6_000
            setRequestProperty("User-Agent", "DisciplineClock-Android")
        }

    private suspend fun <T> trySources(sources: List<String>, attempt: suspend (String) -> T): Result<T> {
        var lastError: Exception? = null
        for (source in sources) {
            currentCoroutineContext().ensureActive()
            try {
                return Result.success(attempt(source))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        return Result.failure(checkNotNull(lastError))
    }

    private suspend fun downloadApk(source: String, outFile: File, onProgress: (Float) -> Unit) {
        val conn = openConnection(source)
        try {
            val code = conn.responseCode
            check(code == HttpURLConnection.HTTP_OK) { "下载更新失败 (HTTP $code)" }
            val total = conn.contentLengthLong
            check(total < 0 || total > MIN_APK_BYTES) { "APK 文件过小" }
            conn.inputStream.use { input ->
                outFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var downloaded = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) onProgress((downloaded.toFloat() / total).coerceIn(0f, 0.99f))
                    }
                }
            }
            val size = outFile.length()
            check(size > MIN_APK_BYTES && (total < 0 || size == total)) { "APK 文件大小无效" }
            ZipFile(outFile).use { apk ->
                check(apk.getEntry("AndroidManifest.xml") != null) { "下载内容不是 APK" }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun isNewerVersion(remoteTag: String, localVersion: String): Boolean {
        val remoteParts = remoteTag.removePrefix("v").removePrefix("V").split(".")
            .mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val localParts = localVersion.removePrefix("v").removePrefix("V").split(".")
            .mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }
}
