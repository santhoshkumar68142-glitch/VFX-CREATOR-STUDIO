package com.vfxcreator.studio.engine

import com.vfxcreator.studio.data.ProjectClip
import com.vfxcreator.studio.data.StudioEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimelineVisualEffectsTest {
    @Test fun colorGradePayloadRoundTripsAndClamps() {
        val encoded = TimelineVisualEffects.encodeGrade(9f, -1f, 3f)
        assertEquals(Triple(4f, 0f, 2f), TimelineVisualEffects.parseGradeFull(encoded))
        assertEquals(4f to 0f, TimelineVisualEffects.parseGrade(encoded))
    }

    @Test fun malformedColorGradeIsRejected() {
        assertNull(TimelineVisualEffects.parseGrade("bad|grade"))
    }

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

    @Test fun seekUsesAbsoluteTimelinePositionsAndSourceTime() {
        val clips = listOf(clip(1L, 0L, 1000L), clip(2L, 1000L, 2500L))
        assertEquals(1 to 250L, TimelineVisualEffects.resolveSeek(clips, 1250L))
        assertNull(TimelineVisualEffects.resolveSeek(clips, 2500L))
        assertNull(TimelineVisualEffects.resolveSeek(emptyList(), 0L))
    }

    @Test fun seekConvertsTimelineTimeToSourceTimeForSpeedAdjustedClip() {
        val clips = listOf(
            clip(1L, 0L, 1000L).copy(speed = 2f),
            clip(2L, 500L, 2000L).copy(speed = 0.5f)
        )
        assertEquals(1 to 375L, TimelineVisualEffects.resolveSeek(clips, 1250L))
        assertEquals(1 to 750L, TimelineVisualEffects.resolveSeek(clips, 2000L))
    }

    @Test fun seekPreservesGapsInsteadOfConcatenatingClips() {
        val clips = listOf(clip(1L, 0L, 1000L), clip(2L, 1500L, 2500L))
        assertNull(TimelineVisualEffects.resolveSeek(clips, 1250L))
        assertEquals(1 to 250L, TimelineVisualEffects.resolveSeek(clips, 1750L))
    }

    @Test fun seekAddsSourceInOffset() {
        val clip = clip(7L, 2000L, 3000L).copy(sourceInMs = 300L, sourceOutMs = 1300L, speed = 2f)
        assertEquals(0 to 800L, TimelineVisualEffects.resolveSeek(listOf(clip), 2250L))
    }

    @Test fun upperTrackWinsWhenClipsOverlap() {
        val lower = clip(1L, 0L, 2000L).copy(trackIndex = 0)
        val upper = clip(2L, 500L, 1500L).copy(trackIndex = 1)
        assertEquals(1 to 250L, TimelineVisualEffects.resolveSeek(listOf(lower, upper), 750L))
    }

    private fun clip(id: Long, start: Long, end: Long) = ProjectClip(
        id, 1L, "content://test/$id", 0L, end - start, start, 1f, 1f, 0, 0L
    )
}
