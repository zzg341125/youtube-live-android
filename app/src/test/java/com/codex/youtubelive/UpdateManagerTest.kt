package com.codex.youtubelive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManagerTest {
    @Test
    fun comparesSemanticVersionsNumerically() {
        assertTrue(compareVersions("1.10.0", "1.9.9") > 0)
        assertTrue(compareVersions("v1.5.0", "1.4.9") > 0)
        assertEquals(0, compareVersions("1.4", "1.4.0"))
        assertTrue(compareVersions("1.4.0", "1.4.1") < 0)
    }

    @Test
    fun comparesPreReleaseByNumericCoreVersion() {
        assertTrue(compareVersions("1.5.0-beta.1", "1.4.0") > 0)
    }
}
