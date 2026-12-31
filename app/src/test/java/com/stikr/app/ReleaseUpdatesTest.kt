package com.stikr.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReleaseUpdatesTest {
    private val tag = "v1.2"
    private fun metadata(code: Int = 12) = JSONObject()
        .put("packageName", "com.stikr.app")
        .put("versionCode", code)
        .put("minSdk", 26)
        .put("tag", tag)

    @Test fun onlyNewerCompatibleUndismissedStableBuildsQualify() {
        assertEquals(StikrUpdate(12, tag), compatibleUpdate(tag, metadata(), 10, 0, 34))
        assertNull(compatibleUpdate(tag, metadata(), 12, 0, 34))
        assertNull(compatibleUpdate(tag, metadata(), 10, 12, 34))
        assertNull(compatibleUpdate(tag, metadata(), 10, 0, 25))
        assertNull(compatibleUpdate("v1.2-beta", metadata(), 10, 0, 34))
        assertNull(compatibleUpdate("v1.3", metadata(), 10, 0, 34))
        assertNull(compatibleUpdate(tag, metadata().put("packageName", "other"), 10, 0, 34))
    }

    @Test fun checksWaitOneDayAndRecoverFromClockRollback() {
        val start = 1000L
        val day = 86_400_000L
        assertTrue(shouldCheckUpdates(start, 0L))
        assertFalse(shouldCheckUpdates(start + day - 1, start))
        assertTrue(shouldCheckUpdates(start + day, start))
        assertTrue(shouldCheckUpdates(start - 1, start))
    }
}
