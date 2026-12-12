package com.stikr.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeLibraryPrefsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun pinAndRecentPackPersistIndependently() {
        HomeLibraryPrefs(context).apply {
            pinnedPackId = "pinned"
            lastOpenedPackId = "recent"
        }

        HomeLibraryPrefs(context).apply {
            assertEquals("pinned", pinnedPackId)
            assertEquals("recent", lastOpenedPackId)
            pinnedPackId = null
        }

        HomeLibraryPrefs(context).apply {
            assertNull(pinnedPackId)
            assertEquals("recent", lastOpenedPackId)
            lastOpenedPackId = null
        }

        assertNull(HomeLibraryPrefs(context).lastOpenedPackId)
    }
}
