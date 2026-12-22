package com.codex.youtubelive

import java.net.URI
import java.net.URLDecoder

const val YOUTUBE_HOME_URL = "https://www.youtube.com/"

data class LiveChannel(
    val id: String,
    val name: String,
    val groupName: String,
    val url: String
)

// 不再内置频道；用户通过顶部“YouTube 首页”搜索后自行添加。
val BUNDLED_CHANNELS: List<LiveChannel> = emptyList()

private fun cctvChannel(id: String, name: String, slug: String) = LiveChannel(
    id = "cctv-$id",
    name = "央视频·$name",
    groupName = "央视",
    url = "https://tv.cctv.com/live/$slug/"
)

val CCTV_LIVE_CHANNELS: List<LiveChannel> = listOf(
    cctvChannel("1", "CCTV-1 综合", "cctv1"),
    cctvChannel("2", "CCTV-2 财经", "cctv2"),
    cctvChannel("3", "CCTV-3 综艺", "cctv3"),
    cctvChannel("4", "CCTV-4 中文国际（亚）", "cctv4"),
    cctvChannel("5", "CCTV-5 体育", "cctv5"),
    cctvChannel("5plus", "CCTV-5+ 体育赛事", "cctv5plus"),
    cctvChannel("6", "CCTV-6 电影", "cctv6"),
    cctvChannel("7", "CCTV-7 国防军事", "cctv7"),
    cctvChannel("8", "CCTV-8 电视剧", "cctv8"),
    cctvChannel("9", "CCTV-9 纪录", "cctvjilu"),
    cctvChannel("10", "CCTV-10 科教", "cctv10"),
    cctvChannel("11", "CCTV-11 戏曲", "cctv11"),
    cctvChannel("12", "CCTV-12 社会与法", "cctv12"),
    cctvChannel("13", "CCTV-13 新闻", "cctv13"),
    cctvChannel("14", "CCTV-14 少儿", "cctvchild"),
    cctvChannel("15", "CCTV-15 音乐", "cctv15"),
    cctvChannel("16", "CCTV-16 奥林匹克", "cctv16"),
    cctvChannel("17", "CCTV-17 农业农村", "cctv17"),
    LiveChannel(
        id = "cctv-europe",
        name = "央视频·CCTV-4 中文国际（欧）",
        groupName = "央视",
        url = "https://tv.cctv.com/live/cctveurope/index.shtml"
    ),
    cctvChannel("america", "CCTV-4 中文国际（美）", "cctvamerica")
)

private fun yangshipinChannel(
    id: String,
    name: String,
    pid: String,
    groupName: String
) = LiveChannel(
    id = "yangshipin-$id",
    name = name,
    groupName = groupName,
    url = "https://www.yangshipin.cn/tv/home?pid=$pid"
)

val YANGSHIPIN_EXTRA_CHANNELS: List<LiveChannel> = listOf(
    yangshipinChannel("cctv16-4k", "央视频·CCTV-16 奥林匹克 4K", "600099502", "央视"),
    yangshipinChannel("cctv4k", "央视频·CCTV-4K 超高清", "600002264", "央视"),
    yangshipinChannel("cctv8k", "央视频·CCTV-8K 超高清", "600156816", "央视"),
    yangshipinChannel("cgtn", "央视频·CGTN", "600014550", "央视"),
    yangshipinChannel("cgtn-fr", "央视频·CGTN 法语频道", "600084704", "央视"),
    yangshipinChannel("cgtn-ru", "央视频·CGTN 俄语频道", "600084758", "央视"),
    yangshipinChannel("cgtn-ar", "央视频·CGTN 阿拉伯语频道", "600084782", "央视"),
    yangshipinChannel("cgtn-es", "央视频·CGTN 西班牙语频道", "600084744", "央视"),
    yangshipinChannel("cgtn-doc", "央视频·CGTN 外语纪录频道", "600084781", "央视"),
    yangshipinChannel("fengyun-theatre", "央视频·CCTV 风云剧场频道（限免）", "600099658", "央视"),
    yangshipinChannel("first-theatre", "央视频·CCTV 第一剧场频道（限免）", "600099655", "央视"),
    yangshipinChannel("classic-theatre", "央视频·CCTV 怀旧剧场频道（限免）", "600099620", "央视"),
    yangshipinChannel("world-geography", "央视频·CCTV 世界地理频道（VIP）", "600099637", "央视"),
    yangshipinChannel("fengyun-music", "央视频·CCTV 风云音乐频道（VIP）", "600099660", "央视"),
    yangshipinChannel("weapons", "央视频·CCTV 兵器科技频道（VIP）", "600099649", "央视"),
    yangshipinChannel("fengyun-football", "央视频·CCTV 风云足球频道（VIP）", "600099636", "央视"),
    yangshipinChannel("golf-tennis", "央视频·CCTV 高尔夫·网球频道（VIP）", "600099659", "央视"),
    yangshipinChannel("women-fashion", "央视频·CCTV 女性时尚频道（VIP）", "600099650", "央视"),
    yangshipinChannel("culture", "央视频·CCTV 央视文化精品频道（VIP）", "600099653", "央视"),
    yangshipinChannel("billiards", "央视频·CCTV 央视台球频道（VIP）", "600099652", "央视"),
    yangshipinChannel("tv-guide", "央视频·CCTV 电视指南频道（VIP）", "600099656", "央视"),
    yangshipinChannel("health", "央视频·CCTV 卫生健康频道（VIP）", "600099651", "央视"),
    yangshipinChannel("bj-satellite", "央视频·北京卫视", "600002309", "卫视"),
    yangshipinChannel("js-satellite", "央视频·江苏卫视", "600002521", "卫视"),
    yangshipinChannel("df-satellite", "央视频·东方卫视", "600002483", "卫视"),
    yangshipinChannel("zj-satellite", "央视频·浙江卫视", "600002520", "卫视"),
    yangshipinChannel("hn-satellite", "央视频·湖南卫视", "600002475", "卫视"),
    yangshipinChannel("hb-satellite", "央视频·湖北卫视", "600002508", "卫视"),
    yangshipinChannel("gd-satellite", "央视频·广东卫视", "600002485", "卫视"),
    yangshipinChannel("gx-satellite", "央视频·广西卫视", "600002509", "卫视"),
    yangshipinChannel("jl-satellite", "央视频·吉林卫视", "610007058", "卫视"),
    yangshipinChannel("hlj-satellite", "央视频·黑龙江卫视", "600002498", "卫视"),
    yangshipinChannel("hainan-satellite", "央视频·海南卫视", "600002506", "卫视"),
    yangshipinChannel("cq-satellite", "央视频·重庆卫视", "600002531", "卫视"),
    yangshipinChannel("sz-satellite", "央视频·深圳卫视", "600002481", "卫视"),
    yangshipinChannel("sc-satellite", "央视频·四川卫视", "600002516", "卫视"),
    yangshipinChannel("ha-satellite", "央视频·河南卫视", "600002525", "卫视"),
    yangshipinChannel("fj-satellite", "央视频·福建东南卫视", "600002484", "卫视"),
    yangshipinChannel("yn-satellite", "央视频·云南卫视", "600190402", "卫视"),
    yangshipinChannel("gz-satellite", "央视频·贵州卫视", "600002490", "卫视"),
    yangshipinChannel("jx-satellite", "央视频·江西卫视", "600002503", "卫视"),
    yangshipinChannel("ln-satellite", "央视频·辽宁卫视", "600002505", "卫视"),
    yangshipinChannel("ah-satellite", "央视频·安徽卫视", "600002532", "卫视"),
    yangshipinChannel("heb-satellite", "央视频·河北卫视", "600002493", "卫视"),
    yangshipinChannel("sd-satellite", "央视频·山东卫视", "600002513", "卫视"),
    yangshipinChannel("tj-satellite", "央视频·天津卫视", "600152137", "卫视"),
    yangshipinChannel("cetv1", "央视频·中国教育电视台1频道", "600171827", "卫视"),
    yangshipinChannel("xj-satellite", "央视频·新疆卫视", "600152138", "卫视")
)

val SEEDED_USER_CHANNELS: List<LiveChannel> = CCTV_LIVE_CHANNELS + YANGSHIPIN_EXTRA_CHANNELS

fun orderedChannelGroups(channels: List<LiveChannel>): List<String> {
    val preferredOrder = listOf("全部", "我的频道", "台湾", "香港", "央视", "卫视")
    val groups = listOf("全部") + channels
        .map { it.groupName.trim().ifBlank { "未分组" } }
        .distinct()
    return groups.sortedWith(
        compareBy { group ->
            preferredOrder.indexOf(group).let { index ->
                if (index >= 0) index else Int.MAX_VALUE
            }
        }
    )
}

fun reorderChannelList(
    channels: List<LiveChannel>,
    channelId: String,
    neighborId: String,
    afterNeighbor: Boolean
): List<LiveChannel> {
    if (channelId == neighborId) return channels
    if (channels.none { it.id == channelId } || channels.none { it.id == neighborId }) {
        return channels
    }
    val updated = channels.toMutableList()
    val moving = updated.removeAt(updated.indexOfFirst { it.id == channelId })
    val neighborIndex = updated.indexOfFirst { it.id == neighborId }
    val insertIndex = (if (afterNeighbor) neighborIndex + 1 else neighborIndex)
        .coerceIn(0, updated.size)
    updated.add(insertIndex, moving)
    return updated
}

fun playbackUrl(rawUrl: String): String {
    val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return rawUrl
    val host = uri.host?.lowercase().orEmpty()
    val isYoutubeHost = host == "youtube.com" || host.endsWith(".youtube.com")
    if (!isYoutubeHost || uri.path != "/watch" || uri.rawQuery?.contains("v=") != true) {
        return rawUrl
    }
    if (uri.rawQuery.contains("autoplay=")) return rawUrl
    return "$rawUrl&autoplay=1"
}

fun findMatchingChannel(
    pageUrl: String,
    channels: List<LiveChannel> = BUNDLED_CHANNELS
): LiveChannel? {
    val page = runCatching { URI(pageUrl) }.getOrNull() ?: return null
    return channels.firstOrNull { channel ->
        val target = runCatching { URI(channel.url) }.getOrNull() ?: return@firstOrNull false
        if (target.path == "/watch") {
            val targetVideoId = queryParam(target, "v")
            val pageVideoId = queryParam(page, "v")
            targetVideoId != null && targetVideoId == pageVideoId
        } else {
            val targetPid = queryParam(target, "pid")
            val pagePid = queryParam(page, "pid")
            target.host == page.host &&
                target.path == page.path &&
                (targetPid == null || targetPid == pagePid)
        }
    }
}

fun isYoutubeHomePage(pageUrl: String): Boolean {
    val uri = runCatching { URI(pageUrl) }.getOrNull() ?: return false
    val host = uri.host?.lowercase().orEmpty()
    val isYoutubeHost = host == "youtube.com" || host.endsWith(".youtube.com")
    val path = uri.path.orEmpty()
    return isYoutubeHost && (path.isEmpty() || path == "/") && uri.rawQuery.isNullOrEmpty()
}

fun isYoutubePlaybackPage(pageUrl: String): Boolean {
    val uri = runCatching { URI(pageUrl) }.getOrNull() ?: return false
    if (!isYoutubeHttpUri(uri)) return false
    val path = uri.path.orEmpty().trimEnd('/')
    return path == "/watch" ||
        path.startsWith("/live/") ||
        path.startsWith("/shorts/") ||
        ((path.startsWith("/@") || path.startsWith("/channel/")) && path.endsWith("/live"))
}

fun resolveSavableChannelUrl(
    currentUrl: String,
    canonicalUrl: String?,
    pageChannelUrl: String?
): String? {
    val current = runCatching { URI(currentUrl) }.getOrNull() ?: return null
    if (isCctvHost(current.host)) {
        val chosen = canonicalUrl
            ?.let { runCatching { URI(it) }.getOrNull() }
            ?.takeIf { isCctvHost(it.host) && it.scheme.equals("https", ignoreCase = true) }
            ?: current
        return chosen.toString().replaceFirst(Regex("^http://"), "https://")
    }
    if (!isYoutubeHttpUri(current)) return null
    val path = current.path.orEmpty().trimEnd('/')

    if (path == "/watch") {
        val videoId = queryParam(current, "v")
            ?: canonicalUrl?.let { runCatching { URI(it) }.getOrNull() }
                ?.let { queryParam(it, "v") }
        return videoId?.takeIf { it.isNotBlank() }
            ?.let { "https://www.youtube.com/watch?v=$it" }
    }

    normalizeChannelLiveUrl(canonicalUrl)?.let { return it }
    if (path.startsWith("/channel/") || path.startsWith("/@")) {
        val base = canonicalUrl
            ?.takeIf { url -> url.startsWith("https://", ignoreCase = true) }
            ?: currentUrl
        return normalizeChannelLiveUrl(base)
    }
    if (path.startsWith("/live/")) {
        val liveId = path.removePrefix("/live/").substringBefore('/')
        return liveId.takeIf { it.isNotBlank() }
            ?.let { "https://www.youtube.com/live/$it" }
    }
    return null
}

fun normalizeSavedChannelUrl(rawUrl: String): String? {
    var value = rawUrl.trim()
    if (value.isEmpty()) return null
    if (value.startsWith("@")) {
        value = "https://www.youtube.com/$value"
    } else if (value.startsWith("/")) {
        value = "https://www.youtube.com$value"
    }
    var lower = value.lowercase()
    if (lower.startsWith("tv.cctv.com/") ||
        lower.startsWith("www.yangshipin.cn/") ||
        lower.startsWith("yangshipin.cn/")
    ) {
        value = "https://$value"
        lower = value.lowercase()
    }
    if (lower.startsWith("https://") || lower.startsWith("http://")) {
        val uri = runCatching { URI(value) }.getOrNull()
        if (uri != null && isCctvHost(uri.host)) {
            return value.replaceFirst(Regex("^http://"), "https://")
        }
    }
    val youtubePrefixes = listOf(
        "https://www.youtube.com/",
        "http://www.youtube.com/",
        "https://youtube.com/",
        "http://youtube.com/",
        "https://m.youtube.com/",
        "http://m.youtube.com/"
    )
    val youtubePrefix = youtubePrefixes.firstOrNull { lower.startsWith(it) }
    if (youtubePrefix != null) {
        val rest = value.substring(youtubePrefix.length)
        if (rest.isBlank() || rest.any { it.isWhitespace() }) return null
        return "https://www.youtube.com/$rest"
    }
    val shortPrefix = listOf(
        "https://youtu.be/",
        "http://youtu.be/"
    ).firstOrNull { lower.startsWith(it) } ?: return null
    val videoId = value.substring(shortPrefix.length)
        .substringBefore('?')
        .substringBefore('/')
        .trim()
    if (videoId.isEmpty() || videoId.any { it.isWhitespace() }) return null
    return "https://www.youtube.com/watch?v=$videoId"
}

fun isCctvHost(host: String?): Boolean {
    val normalized = host?.lowercase().orEmpty()
    return normalized == "cctv.com" ||
        normalized.endsWith(".cctv.com") ||
        normalized == "cctv.cn" ||
        normalized.endsWith(".cctv.cn") ||
        normalized == "cntv.cn" ||
        normalized.endsWith(".cntv.cn") ||
        normalized == "yangshipin.cn" ||
        normalized.endsWith(".yangshipin.cn")
}

fun isCctvPage(pageUrl: String): Boolean {
    val uri = runCatching { URI(pageUrl) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase()
    return (scheme == "http" || scheme == "https") && isCctvHost(uri.host)
}

fun cleanYoutubeTitle(rawTitle: String): String {
    return rawTitle
        .replace(Regex("""\s+-\s+YouTube${'$'}"""), "")
        .trim()
        .take(100)
        .ifBlank { "我的 YouTube 频道" }
}

fun cleanChannelName(rawName: String): String {
    return rawName
        .filterNot { character ->
            character in '\u202A'..'\u202E' || character in '\u2066'..'\u2069'
        }
        .trim()
        .removePrefix("@")
        .trim()
        .take(100)
}

private fun normalizeChannelLiveUrl(rawUrl: String?): String? {
    if (rawUrl.isNullOrBlank()) return null
    val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
    if (!isYoutubeHttpUri(uri)) return null
    val rawPath = uri.rawPath.orEmpty()
    val match = Regex("""^/(channel/UC[A-Za-z0-9_-]+|@[^/]+)""")
        .find(rawPath)
        ?: return null
    val base = "https://www.youtube.com/${match.groupValues[1]}"
    return "$base/live"
}

private fun isYoutubeHttpUri(uri: URI): Boolean {
    val host = uri.host?.lowercase().orEmpty()
    return uri.scheme.equals("https", ignoreCase = true) &&
        (host == "youtube.com" || host.endsWith(".youtube.com"))
}

private fun queryParam(uri: URI, name: String): String? {
    return uri.rawQuery
        ?.split('&')
        ?.asSequence()
        ?.mapNotNull { pair ->
            val separator = pair.indexOf('=')
            if (separator <= 0) return@mapNotNull null
            val key = URLDecoder.decode(pair.substring(0, separator), Charsets.UTF_8.name())
            val value = URLDecoder.decode(pair.substring(separator + 1), Charsets.UTF_8.name())
            if (key == name) value else null
        }
        ?.firstOrNull()
}
