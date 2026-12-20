package com.codex.youtubelive

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

const val GITHUB_OWNER = "zzg341125"
const val GITHUB_REPO = "youtube-live-android"
const val GITHUB_REPO_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
const val LATEST_RELEASE_API =
    "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

data class UpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val apkUrl: String,
    val assetName: String,
    val apkSize: Long,
    val releasePageUrl: String
)

sealed interface UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object NoRelease : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

object UpdateManager {
    suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            try {
                val connection = URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection
                connection.connectTimeout = 10_000
                connection.readTimeout = 15_000
                connection.requestMethod = "GET"
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty(
                    "User-Agent",
                    "YouTubeLive/$currentVersion"
                )
                val code = connection.responseCode
                val stream = if (code in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                connection.disconnect()

                when {
                    code == 404 -> UpdateCheckResult.NoRelease
                    code !in 200..299 -> UpdateCheckResult.Failed("GitHub 返回 HTTP $code")
                    else -> parseRelease(body, currentVersion)
                }
            } catch (error: Exception) {
                UpdateCheckResult.Failed(
                    "无法连接 GitHub：${error.message ?: error.javaClass.simpleName}"
                )
            }
        }

    internal fun parseRelease(jsonText: String, currentVersion: String): UpdateCheckResult {
        return runCatching {
            val json = JSONObject(jsonText)
            val tagName = json.optString("tag_name").trim()
            if (tagName.isBlank()) {
                return UpdateCheckResult.Failed("Release 缺少版本标签")
            }
            val versionName = tagName.removePrefix("v").removePrefix("V")
            if (compareVersions(versionName, currentVersion) <= 0) {
                return UpdateCheckResult.UpToDate
            }

            val assets = json.optJSONArray("assets") ?: JSONArray()
            var apkAsset: JSONObject? = null
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true) &&
                    !name.contains("debug", ignoreCase = true)
                ) {
                    apkAsset = asset
                    break
                }
            }
            if (apkAsset == null) {
                for (index in 0 until assets.length()) {
                    val asset = assets.optJSONObject(index) ?: continue
                    if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                        apkAsset = asset
                        break
                    }
                }
            }
            val asset = apkAsset
                ?: return UpdateCheckResult.Failed("最新 Release 没有 APK 文件")
            val apkUrl = asset.optString("browser_download_url")
            if (!apkUrl.startsWith("https://")) {
                return UpdateCheckResult.Failed("更新包下载地址无效")
            }
            val apkName = File(asset.optString("name")).name
            if (!apkName.endsWith(".apk", ignoreCase = true)) {
                return UpdateCheckResult.Failed("更新包文件名无效")
            }

            UpdateCheckResult.Available(
                UpdateInfo(
                    versionName = versionName,
                    tagName = tagName,
                    releaseNotes = json.optString("body").ifBlank { "暂无更新说明" },
                    apkUrl = apkUrl,
                    assetName = apkName,
                    apkSize = asset.optLong("size", 0L),
                    releasePageUrl = json.optString("html_url", GITHUB_REPO_URL)
                )
            )
        }.getOrElse { error ->
            UpdateCheckResult.Failed("解析更新信息失败：${error.message ?: "未知错误"}")
        }
    }

    fun downloadedFile(context: Context, info: UpdateInfo): File {
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "updates")
        return File(directory, info.assetName)
    }

    fun startDownload(context: Context, info: UpdateInfo): Long? {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: return null
        val file = downloadedFile(context, info)
        if (file.exists()) file.delete()
        val request = DownloadManager.Request(Uri.parse(info.apkUrl))
            .setTitle("正在下载 ${info.tagName}")
            .setDescription("YouTube 直播更新")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )
            .setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                info.assetName
            )
        return runCatching { manager.enqueue(request) }.getOrNull()
    }

    fun queryDownloadStatus(context: Context, downloadId: Long): Int? {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: return null
        return manager.query(DownloadManager.Query().setFilterById(downloadId)).use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            if (statusIndex >= 0) cursor.getInt(statusIndex) else null
        }
    }

    fun canRequestPackageInstall(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun openInstallPermissionSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrDefault(false)
    }

    fun installDownloadedApk(context: Context, info: UpdateInfo): Boolean {
        val file = downloadedFile(context, info)
        if (!file.exists()) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_ACTIVITY_NEW_TASK
                    )
            )
            true
        }.getOrDefault(false)
    }
}

fun compareVersions(left: String, right: String): Int {
    fun parts(version: String): List<Int> {
        val numbers = Regex("""\d+""")
            .findAll(version)
            .mapNotNull { it.value.toIntOrNull() }
            .take(3)
            .toList()
        return numbers + List(3 - numbers.size) { 0 }
    }
    val a = parts(left)
    val b = parts(right)
    for (index in 0..2) {
        val compared = a[index].compareTo(b[index])
        if (compared != 0) return compared
    }
    return 0
}
