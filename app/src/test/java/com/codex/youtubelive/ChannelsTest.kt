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
