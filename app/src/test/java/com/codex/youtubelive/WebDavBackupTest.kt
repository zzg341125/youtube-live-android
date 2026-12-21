package com.codex.youtubelive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavBackupTest {
    @Test
    fun normalizesHttpsAndPrivateHttpDavUrls() {
        assertEquals(
            "https://dav.example.com/backup/youtube-live/",
            DavBackupManager.normalizeBaseUrl(
                "https://dav.example.com/backup/youtube-live"
            )
        )
        assertEquals(
            "http://192.168.1.20:5005/dav/",
            DavBackupManager.normalizeBaseUrl("http://192.168.1.20:5005/dav")
        )
        assertNull(DavBackupManager.normalizeBaseUrl("http://dav.example.com/backup/"))
        assertNull(DavBackupManager.normalizeBaseUrl("ftp://192.168.1.20/dav/"))
        assertNull(DavBackupManager.normalizeBaseUrl("https://user:pass@dav.example.com/"))
    }

    @Test
    fun generatesUniqueTimestampedBackupFileName() {
        val first = DavBackupManager.buildBackupFileName(1_797_840_000_000L, "abc123")
        val second = DavBackupManager.buildBackupFileName(1_797_840_000_000L, "def456")
        assertTrue(first.startsWith("youtube-live-backup-"))
        assertTrue(first.endsWith("-abc123.json"))
        assertNotEquals(first, second)
    }

    @Test
    fun playlistSignatureTracksChannelsAndHiddenBuiltins() {
        val channel = LiveChannel(
            id = "saved-1",
            name = "Demo",
            groupName = "我的频道",
            url = "https://www.youtube.com/watch?v=abc"
        )
        val base = playlistSignature(listOf(channel), emptySet())
        assertEquals(base, playlistSignature(listOf(channel.copy()), emptySet()))
        assertNotEquals(base, playlistSignature(listOf(channel.copy(name = "Changed")), emptySet()))
        assertNotEquals(base, playlistSignature(listOf(channel), setOf("tvb-news")))
    }
}
