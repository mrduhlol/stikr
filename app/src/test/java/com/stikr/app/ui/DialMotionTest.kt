package com.stikr.app.ui

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class DialMotionTest {
    @Test fun rotationTracksAroundItsPivot() {
        val pivot = Offset(100f, 100f)
        assertEquals(0f, dialAngle(Offset(100f, 10f), pivot), .01f)
        assertEquals(45f, dialAngle(Offset(150f, 50f), pivot), .01f)
        assertEquals(-45f, dialAngle(Offset(50f, 50f), pivot), .01f)
        assertEquals(2f, dialDelta(179f, -179f), .01f)
    }

    @Test fun inertiaIsBoundedAndSnapsToRealPacks() {
        assertEquals(1, dialLanding(1.2f, 0f, 5))
        assertEquals(2, dialLanding(1.2f, .008f, 5))
        assertEquals(2, dialLanding(1f, 999f, 5))
        assertEquals(0, dialLanding(.15f, -.01f, 5))
        assertEquals(4, dialLanding(3.8f, .2f, 5))
    }
}
