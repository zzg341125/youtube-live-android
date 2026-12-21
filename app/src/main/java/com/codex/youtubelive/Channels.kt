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

val BUNDLED_CHANNELS = listOf(
    LiveChannel(
        id = "cti-news",
        name = "台湾·中天新聞 24H直播",
        groupName = "台湾",
        url = "https://www.youtube.com/watch?v=vr3XyVCR4T0"
    ),
    LiveChannel(
        id = "pts-news",
        name = "台湾·公視新聞 24小時",
        groupName = "台湾",
        url = "https://www.youtube.com/watch?v=hg4nYb3jE9A"
    ),
    LiveChannel(
        id = "global-news",
        name = "寰宇新聞24小時線上直播",
        groupName = "台湾",
        url = "https://www.youtube.com/channel/UCp2f7tGJGN6R9Muxipem8Nw/live"
    ),
    LiveChannel(
        id = "ettoday-news",
        name = "台湾·東森新聞 24小時",
        groupName = "台湾",
        url = "https://www.youtube.com/watch?v=V1p33hqPrUk"
    ),
    LiveChannel(
        id = "tvbs-news",
        name = "台湾·TVBS新聞",
        groupName = "台湾",
        url = "https://www.youtube.com/watch?v=m_dhMSvUCIc"
    ),
    LiveChannel(
        id = "cts-news",
        name = "台湾·華視新聞 CH52",
        groupName = "台湾",
        url = "https://www.youtube.com/watch?v=wM0g8EoUZ_E"
    ),
    LiveChannel(
        id = "tvb-news",
        name = "香港·無綫新聞 TVB News",
        groupName = "香港",
        url = "https://www.youtube.com/channel/UCD2SNRlEjxJODlwaKx-BoRw/live"
    ),
    LiveChannel(
        id = "rthk",
        name = "香港·香港電台 RTHK",
        groupName = "香港",
        url = "https://www.youtube.com/channel/UC6of7UYhctnYmqABjUqzuxw/live"
    )
)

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
            target.host == page.host && target.path == page.path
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
    val lower = value.lowercase()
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
