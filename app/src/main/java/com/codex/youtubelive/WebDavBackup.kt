package com.codex.youtubelive

import android.content.Context
import android.net.Uri
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class DavConfig(
    val baseUrl: String = "",
    val username: String = "",
    val password: String = "",
    val autoBackup: Boolean = true
)

data class DavBackupFile(
    val name: String,
    val size: Long?,
    val lastModified: String?
)

data class PlaylistSnapshot(
    val channels: List<LiveChannel>,
    val hiddenBundledIds: Set<String>,
    val authoritative: Boolean,
    val exportedAt: Long,
    val exportedAtText: String,
    val appVersion: String
)

sealed interface DavResult<out T> {
    data class Success<T>(val value: T) : DavResult<T>
    data class Error(val message: String) : DavResult<Nothing>
}

class DavConfigStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "webdav_config",
        Context.MODE_PRIVATE
    )

    fun load(): DavConfig {
        return DavConfig(
            baseUrl = prefs.getString(KEY_URL, "").orEmpty(),
            username = prefs.getString(KEY_USERNAME, "").orEmpty(),
            password = prefs.getString(KEY_PASSWORD, "").orEmpty(),
            autoBackup = prefs.getBoolean(KEY_AUTO_BACKUP, true)
        )
    }

    fun save(config: DavConfig) {
        // 按用户要求明文保存 WebDAV 凭据，不做加密或隐藏。
        prefs.edit()
            .putString(KEY_URL, config.baseUrl)
            .putString(KEY_USERNAME, config.username)
            .putString(KEY_PASSWORD, config.password)
            .putBoolean(KEY_AUTO_BACKUP, config.autoBackup)
            .apply()
    }

    private companion object {
        const val KEY_URL = "url"
        const val KEY_USERNAME = "username"
        const val KEY_PASSWORD = "password"
        const val KEY_AUTO_BACKUP = "auto_backup"
    }
}

object DavBackupManager {
    const val BACKUP_PREFIX = "youtube-live-backup-"
    const val BACKUP_SUFFIX = ".json"
    private const val BACKUP_FORMAT = "youtube-live-playlist-backup"
    private val TIMESTAMP_FORMAT = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US)
    private val EXPORT_TIME_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun normalizeBaseUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null
        if (scheme == "http" && !isLocalOrPrivateHost(host)) return null
        return trimmed.trimEnd('/') + "/"
    }

    fun isConfigured(config: DavConfig): Boolean {
        return normalizeBaseUrl(config.baseUrl) != null
    }

    fun buildBackupFileName(
        timestampMillis: Long = System.currentTimeMillis(),
        randomSuffix: String = UUID.randomUUID().toString().replace("-", "").take(6)
    ): String {
        return "$BACKUP_PREFIX${TIMESTAMP_FORMAT.format(Date(timestampMillis))}-$randomSuffix$BACKUP_SUFFIX"
    }

    suspend fun uploadBackup(
        config: DavConfig,
        channels: List<LiveChannel>,
        appVersion: String
    ): DavResult<String> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = normalizeBaseUrl(config.baseUrl)
                ?: return@withContext DavResult.Error(
                    "WebDAV 地址无效：公网地址必须使用 HTTPS，HTTP 仅允许本机或局域网地址。"
                )
            ensureDirectory(config, baseUrl)?.let { return@withContext it }
            val now = System.currentTimeMillis()
            val fileName = buildBackupFileName(now)
            val json = serializeSnapshot(channels, now, appVersion)
            val response = request(
                config = config,
                method = "PUT",
                url = baseUrl + Uri.encode(fileName),
                body = json
            )
            if (response.code in 200..299) {
                DavResult.Success(fileName)
            } else {
                DavResult.Error(httpError("上传备份", response.code))
            }
        } catch (error: Exception) {
            DavResult.Error("WebDAV 连接失败：${error.message ?: error.javaClass.simpleName}")
        }
    }

    suspend fun listBackups(config: DavConfig): DavResult<List<DavBackupFile>> =
        withContext(Dispatchers.IO) {
            try {
                val baseUrl = normalizeBaseUrl(config.baseUrl)
                    ?: return@withContext DavResult.Error("WebDAV 地址无效")
                val response = request(
                    config = config,
                    method = "PROPFIND",
                    url = baseUrl,
                    headers = mapOf("Depth" to "1")
                )
                when {
                    response.code == 404 -> DavResult.Success(emptyList())
                    response.code in 200..299 -> DavResult.Success(parseBackupFiles(response.body))
                    else -> DavResult.Error(httpError("读取备份列表", response.code))
                }
            } catch (error: Exception) {
                DavResult.Error("WebDAV 连接失败：${error.message ?: error.javaClass.simpleName}")
            }
        }

    suspend fun downloadBackup(
        config: DavConfig,
        fileName: String
    ): DavResult<PlaylistSnapshot> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = normalizeBaseUrl(config.baseUrl)
                ?: return@withContext DavResult.Error("WebDAV 地址无效")
            if (!isValidBackupName(fileName)) {
                return@withContext DavResult.Error("备份文件名无效")
            }
            val response = request(
                config = config,
                method = "GET",
                url = baseUrl + Uri.encode(fileName)
            )
            if (response.code !in 200..299) {
                return@withContext DavResult.Error(httpError("下载备份", response.code))
            }
            parseSnapshot(response.body)
        } catch (error: Exception) {
            DavResult.Error("WebDAV 连接失败：${error.message ?: error.javaClass.simpleName}")
        }
    }

    private fun ensureDirectory(
        config: DavConfig,
        baseUrl: String
    ): DavResult.Error? {
        val propfind = request(
            config = config,
            method = "PROPFIND",
            url = baseUrl,
            headers = mapOf("Depth" to "0")
        )
        if (propfind.code in 200..299) return null
        if (propfind.code != 404) {
            return DavResult.Error(httpError("检查 WebDAV 目录", propfind.code))
        }
        val mkcol = request(config = config, method = "MKCOL", url = baseUrl)
        if (mkcol.code in 200..299 || mkcol.code == 405) return null
        return DavResult.Error(
            if (mkcol.code == 409) {
                "WebDAV 上级目录不存在，请先创建完整目录。"
            } else {
                httpError("创建 WebDAV 目录", mkcol.code)
            }
        )
    }

    private fun serializeSnapshot(
        channels: List<LiveChannel>,
        exportedAt: Long,
        appVersion: String
    ): String {
        fun channelArray(): JSONArray {
            val array = JSONArray()
            channels.forEach { channel ->
                array.put(
                    JSONObject()
                        .put("id", channel.id)
                        .put("name", channel.name)
                        .put("groupName", channel.groupName)
                        .put("url", channel.url)
                )
            }
            return array
        }
        val bundledIds = JSONArray()
        BUNDLED_CHANNELS.forEach { bundledIds.put(it.id) }
        return JSONObject()
            .put("format", BACKUP_FORMAT)
            .put("version", 2)
            .put("authoritative", true)
            .put("channels", channelArray())
            // 兼容 1.6.0：旧版把 savedChannels 全部视作用户频道并隐藏内置频道。
            .put("savedChannels", channelArray())
            .put("hiddenBundledIds", bundledIds)
            .put("exportedAt", exportedAt)
            .put("exportedAtText", EXPORT_TIME_FORMAT.format(Date(exportedAt)))
            .put("appVersion", appVersion)
            .toString(2)
    }

    private fun parseSnapshot(jsonText: String): DavResult<PlaylistSnapshot> {
        return runCatching {
            val root = JSONObject(jsonText)
            if (root.optString("format") != BACKUP_FORMAT) {
                return DavResult.Error("不是有效的 YouTube 直播播放列表备份文件")
            }
            val authoritative = root.optBoolean("authoritative", false)
            val channelsArray = if (authoritative) {
                root.optJSONArray("channels") ?: JSONArray()
            } else {
                root.optJSONArray("savedChannels") ?: JSONArray()
            }
            val channels = buildList {
                val array = channelsArray
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    val name = item.optString("name")
                    val url = item.optString("url")
                    if (id.isNotBlank() && name.isNotBlank() && url.startsWith("https://")) {
                        add(
                            LiveChannel(
                                id = id,
                                name = name.take(100),
                                groupName = item.optString("groupName", "我的频道")
                                    .ifBlank { "我的频道" }
                                    .take(40),
                                url = url
                            )
                        )
                    }
                }
            }
            val knownBundledIds = BUNDLED_CHANNELS.map { it.id }.toSet()
            val hidden = buildSet {
                if (authoritative) {
                    addAll(knownBundledIds)
                } else {
                    val array = root.optJSONArray("hiddenBundledIds") ?: JSONArray()
                    for (index in 0 until array.length()) {
                        val id = array.optString(index)
                        if (id in knownBundledIds) add(id)
                    }
                }
            }
            DavResult.Success(
                PlaylistSnapshot(
                    channels = channels,
                    hiddenBundledIds = hidden,
                    authoritative = authoritative,
                    exportedAt = root.optLong("exportedAt", 0L),
                    exportedAtText = root.optString("exportedAtText", "未知时间"),
                    appVersion = root.optString("appVersion", "未知版本")
                )
            )
        }.getOrElse { error ->
            DavResult.Error("解析备份文件失败：${error.message ?: "未知错误"}")
        }
    }

    private fun parseBackupFiles(xml: String): List<DavBackupFile> {
        val responseRegex = Regex(
            """<(?:[A-Za-z0-9]+:)?response\b[^>]*>([\s\S]*?)</(?:[A-Za-z0-9]+:)?response>""",
            RegexOption.IGNORE_CASE
        )
        val hrefRegex = Regex(
            """<(?:[A-Za-z0-9]+:)?href[^>]*>(.*?)</(?:[A-Za-z0-9]+:)?href>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val sizeRegex = Regex(
            """<(?:[A-Za-z0-9]+:)?getcontentlength[^>]*>(\d+)<""",
            RegexOption.IGNORE_CASE
        )
        val modifiedRegex = Regex(
            """<(?:[A-Za-z0-9]+:)?getlastmodified[^>]*>(.*?)<""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        return responseRegex.findAll(xml).mapNotNull { response ->
            val block = response.groupValues[1]
            val href = hrefRegex.find(block)?.groupValues?.get(1)?.trim() ?: return@mapNotNull null
            val fileName = Uri.decode(href.substringAfterLast('/'))
            if (!isValidBackupName(fileName)) return@mapNotNull null
            DavBackupFile(
                name = fileName,
                size = sizeRegex.find(block)?.groupValues?.get(1)?.toLongOrNull(),
                lastModified = modifiedRegex.find(block)?.groupValues?.get(1)?.trim()
            )
        }.sortedByDescending { it.name }.toList()
    }

    private fun isValidBackupName(fileName: String): Boolean {
        return fileName.startsWith(BACKUP_PREFIX) &&
            fileName.endsWith(BACKUP_SUFFIX) &&
            !fileName.contains('/') &&
            !fileName.contains('\\')
    }

    private fun request(
        config: DavConfig,
        method: String,
        url: String,
        body: String? = null,
        headers: Map<String, String> = emptyMap()
    ): DavHttpResponse {
        val requestBody: RequestBody? = when {
            body != null -> body.toRequestBody(JSON_MEDIA_TYPE)
            method == "PROPFIND" || method == "MKCOL" -> ByteArray(0).toRequestBody(null)
            else -> null
        }
        val builder = Request.Builder()
            .url(url)
            .method(method, requestBody)
            .header("User-Agent", "YouTubeLive/${BuildConfig.VERSION_NAME}")
            .header(
                "Authorization",
                Credentials.basic(config.username, config.password, Charsets.UTF_8)
            )
        headers.forEach { (key, value) ->
            builder.header(key, value)
        }
        client.newCall(builder.build()).execute().use { response ->
            return DavHttpResponse(
                code = response.code,
                body = response.body?.string().orEmpty()
            )
        }
    }

    private fun httpError(action: String, code: Int): String {
        return when (code) {
            401, 403 -> "$action 失败：WebDAV 用户名或密码错误，或当前账号无权限（HTTP $code）。"
            404 -> "$action 失败：WebDAV 目录不存在（HTTP 404）。"
            409 -> "$action 失败：WebDAV 上级目录不存在（HTTP 409）。"
            507 -> "$action 失败：WebDAV 服务器空间不足（HTTP 507）。"
            else -> "$action 失败：服务器返回 HTTP $code。"
        }
    }

    private fun isLocalOrPrivateHost(host: String): Boolean {
        val normalized = host.lowercase().trim('[', ']')
        if (normalized == "localhost" || normalized == "::1") return true
        if (normalized.startsWith("fe80:") ||
            normalized.startsWith("fc") ||
            normalized.startsWith("fd")
        ) {
            return true
        }
        val parts = normalized.split('.').mapNotNull { it.toIntOrNull() }
        if (parts.size != 4 || parts.any { it !in 0..255 }) return false
        return parts[0] == 10 ||
            parts[0] == 127 ||
            (parts[0] == 192 && parts[1] == 168) ||
            (parts[0] == 172 && parts[1] in 16..31) ||
            (parts[0] == 169 && parts[1] == 254)
    }
}

fun playlistSignature(
    savedChannels: List<LiveChannel>,
    hiddenBundledIds: Set<String>
): String {
    val channelsPart = savedChannels.joinToString("|") { channel ->
        "${channel.id}\u0001${channel.name}\u0001${channel.groupName}\u0001${channel.url}"
    }
    return channelsPart + "\u0002" + hiddenBundledIds.sorted().joinToString(",")
}

private data class DavHttpResponse(
    val code: Int,
    val body: String
)
