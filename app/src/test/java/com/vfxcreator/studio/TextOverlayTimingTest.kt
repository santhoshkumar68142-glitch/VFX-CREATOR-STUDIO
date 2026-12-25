package com.vfxcreator.studio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextOverlayTimingTest {
    @Test fun overlayIsVisibleOnlyInsideItsTimeRange() {
        assertTrue(TextOverlayTiming.isVisible(1000L, 2000L, 1000L))
        assertTrue(TextOverlayTiming.isVisible(1000L, 2000L, 2500L))
        assertFalse(TextOverlayTiming.isVisible(1000L, 2000L, 3000L))
        assertFalse(TextOverlayTiming.isVisible(1000L, 2000L, 999L))
    }

    @Test fun zeroDurationMeansUntilProjectEnd() {
        assertTrue(TextOverlayTiming.isVisible(500L, 0L, 9000L))
        assertFalse(TextOverlayTiming.isVisible(500L, 0L, 499L))
    }
}
