package com.vfxcreator.studio.engine

import com.vfxcreator.studio.data.ProjectClip
import com.vfxcreator.studio.data.StudioEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TimelineVisualEffectsTest {
    @Test fun filterStrengthIsClamped() {
        assertEquals(0f, TimelineVisualEffects.normalizeStrength(-2f), 0.0001f)
        assertEquals(1f, TimelineVisualEffects.normalizeStrength(2f), 0.0001f)
    }

    @Test fun transitionPayloadRoundTrips() {
        val transition = TimelineTransition(11L, 12L, TimelineTransitionType.FADE_BLACK, 800L)
        val effect = StudioEffect(1L, 5L, null, TimelineVisualEffects.transitionKey(11L, 12L), TimelineVisualEffects.encodeTransition(transition))
        assertEquals(transition, TimelineVisualEffects.parseTransition(effect))
    }

    @Test fun fadeBlackReachesFullBlackAtCutAndZeroOutside() {
        assertEquals(0f, TimelineVisualEffects.blackOverlayAlpha(400L, 1000L, 600L), 0.0001f)
        assertEquals(1f, TimelineVisualEffects.blackOverlayAlpha(1000L, 1000L, 600L), 0.0001f)
        assertEquals(0f, TimelineVisualEffects.blackOverlayAlpha(1600L, 1000L, 600L), 0.0001f)
    }

    @Test fun seekMapsGlobalTimeToPlaylistItemAndLocalTime() {
        val clips = listOf(clip(1L, 0L, 1000L), clip(2L, 1000L, 2500L))
        assertEquals(1 to 250L, TimelineVisualEffects.resolveSeek(clips, 1250L))
        assertEquals(1 to 1500L, TimelineVisualEffects.resolveSeek(clips, 2500L))
        assertNull(TimelineVisualEffects.resolveSeek(emptyList(), 0L))
    }

    private fun clip(id: Long, start: Long, end: Long) = ProjectClip(
        id, 1L, "content://test/$id", 0L, end - start, start, 1f, 1f, 0, 0L
    )
}
