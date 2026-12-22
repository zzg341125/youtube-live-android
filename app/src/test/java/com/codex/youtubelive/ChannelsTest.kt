package com.codex.youtubelive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelsTest {
    @Test
    fun bundledChannelsHaveBeenRemoved() {
        assertTrue(BUNDLED_CHANNELS.isEmpty())
    }

    @Test
    fun reordersChannelsWithoutChangingOtherItems() {
        val first = LiveChannel("a", "A", "G", "https://www.youtube.com/watch?v=a")
        val second = LiveChannel("b", "B", "G", "https://www.youtube.com/watch?v=b")
        val third = LiveChannel("c", "C", "G", "https://www.youtube.com/watch?v=c")
        val original = listOf(first, second, third)
        assertEquals(
            listOf(second, first, third),
            reorderChannelList(original, "a", "b", afterNeighbor = true)
        )
        assertEquals(
            listOf(first, third, second),
            reorderChannelList(original, "c", "b", afterNeighbor = false)
        )
        assertEquals(original, reorderChannelList(original, "a", "missing", true))
    }

    @Test
    fun acceptsAllOfficialCctvLivePagesAndNormalizesTheirUrls() {
        val cctv1 = CCTV_LIVE_CHANNELS.first { it.id == "cctv-1" }
        assertEquals(20, CCTV_LIVE_CHANNELS.size)
        assertEquals(20, SEEDED_USER_CHANNELS.size)
        assertTrue(CCTV_LIVE_CHANNELS.all { it.groupName == "央视" })
        assertTrue(CCTV_LIVE_CHANNELS.all { isCctvPage(it.url) })
        assertFalse(isCctvPage("https://www.youtube.com/watch?v=vr3XyVCR4T0"))
        assertTrue(isCctvPage(cctv1.url))
        assertEquals(
            cctv1.url,
            normalizeSavedChannelUrl(cctv1.url)
        )
        assertEquals(
            "https://tv.cctv.com/live/cctv1/",
            resolveSavableChannelUrl(
                currentUrl = "https://tv.cctv.com/live/cctv1/",
                canonicalUrl = "https://tv.cctv.com/live/cctv1/",
                pageChannelUrl = null
            )
        )
    }

    @Test
    fun removesDeprecatedYangshipinChannelsWithoutTouchingOtherChannels() {
        val youtube = LiveChannel(
            "yt",
            "YouTube",
            "我的频道",
            "https://www.youtube.com/watch?v=a"
        )
        val yangshipin = LiveChannel(
            "ysp",
            "央视频",
            "卫视",
            "https://www.yangshipin.cn/tv/home?pid=600002309"
        )

        assertTrue(isYangshipinUrl(yangshipin.url))
        assertFalse(isYangshipinUrl(youtube.url))
        assertEquals(
            listOf(CCTV_LIVE_CHANNELS.first(), youtube),
            removeYangshipinChannels(listOf(CCTV_LIVE_CHANNELS.first(), yangshipin, youtube))
        )
    }

    @Test
    fun ordersKnownGroupsWithCctvImmediatelyAfterHongKong() {
        val sample = listOf(
            LiveChannel("my", "Mine", "我的频道", "https://www.youtube.com/watch?v=a"),
            LiveChannel("tw", "台湾台", "台湾", "https://www.youtube.com/watch?v=b"),
            LiveChannel("hk", "香港台", "香港", "https://www.youtube.com/watch?v=c"),
            CCTV_LIVE_CHANNELS.first()
        )
        assertEquals(
            listOf("全部", "我的频道", "台湾", "香港", "央视"),
            orderedChannelGroups(sample)
        )
    }

    @Test
    fun watchUrlAddsAutoplayWithoutChangingLiveChannelUrl() {
        assertEquals(
            "https://www.youtube.com/watch?v=vr3XyVCR4T0&autoplay=1",
            playbackUrl("https://www.youtube.com/watch?v=vr3XyVCR4T0")
        )
        assertEquals(
            "https://www.youtube.com/channel/UCp2f7tGJGN6R9Muxipem8Nw/live",
            playbackUrl("https://www.youtube.com/channel/UCp2f7tGJGN6R9Muxipem8Nw/live")
        )
    }

    @Test
    fun recognisesChannelAndHomePagesAfterInAppNavigation() {
        val sampleChannels = listOf(
            LiveChannel(
                id = "cti-news",
                name = "中天",
                groupName = "台湾",
                url = "https://www.youtube.com/watch?v=vr3XyVCR4T0"
            ),
            LiveChannel(
                id = "global-news",
                name = "寰宇",
                groupName = "台湾",
                url = "https://www.youtube.com/channel/UCp2f7tGJGN6R9Muxipem8Nw/live"
            )
        )
        assertEquals(
            "cti-news",
            findMatchingChannel(
                "https://m.youtube.com/watch?v=vr3XyVCR4T0&t=10",
                sampleChannels
            )?.id
        )
        assertEquals(
            "global-news",
            findMatchingChannel(
                "https://www.youtube.com/channel/UCp2f7tGJGN6R9Muxipem8Nw/live",
                sampleChannels
            )?.id
        )
        assertTrue(isYoutubeHomePage("https://m.youtube.com/"))
        assertFalse(isYoutubeHomePage("https://m.youtube.com/watch?v=vr3XyVCR4T0"))
        assertTrue(isYoutubePlaybackPage("https://m.youtube.com/watch?v=vr3XyVCR4T0"))
        assertTrue(isYoutubePlaybackPage("https://m.youtube.com/@demo/live"))
        assertFalse(isYoutubePlaybackPage("https://m.youtube.com/results?search_query=news"))
    }

    @Test
    fun matchesYangshipinChannelsByPid() {
        val first = LiveChannel(
            "yangshipin-first",
            "央视频",
            "我的频道",
            "https://www.yangshipin.cn/tv/home?pid=600099502"
        )
        val jiangsu = LiveChannel(
            "yangshipin-jiangsu",
            "江苏卫视",
            "我的频道",
            "https://www.yangshipin.cn/tv/home?pid=600002521"
        )
        val channels = listOf(first, jiangsu)

        assertEquals(
            jiangsu.id,
            findMatchingChannel(
                "https://www.yangshipin.cn/tv/home?pid=600002521",
                channels
            )?.id
        )
        assertNull(
            findMatchingChannel(
                "https://www.yangshipin.cn/tv/home?pid=999999999",
                channels
            )
        )
    }

    @Test
    fun everySeededChannelMatchesItsOwnUrl() {
        assertTrue(
            SEEDED_USER_CHANNELS.all { channel ->
                findMatchingChannel(channel.url, SEEDED_USER_CHANNELS)?.id == channel.id
            }
        )
        assertTrue(SEEDED_USER_CHANNELS.none { isYangshipinUrl(it.url) })
        assertTrue(SEEDED_USER_CHANNELS.none { it.groupName == "卫视" })
    }

    @Test
    fun resolvesSavableUrlsForLiveVideosAndChannelPages() {
        assertEquals(
            "https://www.youtube.com/watch?v=abc123",
            resolveSavableChannelUrl(
                currentUrl = "https://m.youtube.com/watch?v=abc123",
                canonicalUrl = "https://www.youtube.com/watch?v=abc123",
                pageChannelUrl = "https://www.youtube.com/channel/UCp2f7tGJGN6R9Muxipem8Nw"
            )
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abc123",
            resolveSavableChannelUrl(
                currentUrl = "https://m.youtube.com/watch?v=abc123&si=tracking",
                canonicalUrl = "https://www.youtube.com/watch?v=abc123",
                pageChannelUrl = null
            )
        )
        assertEquals(
            "https://www.youtube.com/@demo/live",
            resolveSavableChannelUrl(
                currentUrl = "https://m.youtube.com/@demo/streams",
                canonicalUrl = "https://www.youtube.com/@demo",
                pageChannelUrl = null
            )
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abc123",
            resolveSavableChannelUrl(
                currentUrl = "https://m.youtube.com/watch?v=abc123",
                canonicalUrl = "https://www.youtube.com/watch?v=abc123",
                pageChannelUrl = "https://m.youtube.com/@%E4%B8%AD%E5%A4%A9"
            )
        )
        assertNull(
            resolveSavableChannelUrl(
                currentUrl = "https://m.youtube.com/results?search_query=news",
                canonicalUrl = null,
                pageChannelUrl = null
            )
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abc123",
            normalizeSavedChannelUrl("https://youtu.be/abc123?si=tracking")
        )
        assertEquals(
            "https://www.youtube.com/watch?v=abc123",
            normalizeSavedChannelUrl("https://m.youtube.com/watch?v=abc123")
        )
        assertEquals(
            "https://www.youtube.com/@demo/live",
            normalizeSavedChannelUrl("@demo/live")
        )
        assertNull(normalizeSavedChannelUrl("https://example.com/watch?v=abc"))
    }

    @Test
    fun cleansYoutubePageTitle() {
        assertEquals(
            "Demonstration Live",
            cleanYoutubeTitle(" Demonstration Live  - YouTube")
        )
        assertEquals(
            "中天電視CtiTv",
            cleanChannelName("\u202A@中天電視CtiTv\u202C")
        )
    }
}
