package com.vfxcreator.studio.engine

import com.vfxcreator.studio.data.InterpolationType
import com.vfxcreator.studio.data.ProjectClip
import com.vfxcreator.studio.data.StudioKeyframe
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineEngineTest {
    @Test
    fun playbackPlanUsesSpeedForTimelineDuration() {
        val clip = ProjectClip(
            id = 1L, projectId = 1L, mediaUri = "content://video",
            sourceInMs = 1000L, sourceOutMs = 9000L, timelineStartMs = 500L,
            speed = 2f, volume = 0.4f, trackIndex = 0, createdAt = 0L
        )
        val plan = TimelineEngine.buildPlaybackPlan(listOf(clip)).single()
        assertEquals(4000L, plan.timelineDurationMs)
        assertEquals(4500L, plan.timelineEndMs)
        assertEquals(0.4f, plan.volume)
    }

    @Test
    fun keyframesInterpolateLinearly() {
        val frames = listOf(
            StudioKeyframe(1, 1, 1, "opacity", 0, 0f, InterpolationType.LINEAR),
            StudioKeyframe(2, 1, 1, "opacity", 1000, 1f, InterpolationType.LINEAR)
        )
        assertEquals(0.5f, TimelineEngine.evaluateKeyframes(frames, 500, 0.2f), 0.0001f)
    }

    @Test
    fun holdInterpolationKeepsPreviousValueUntilNextFrame() {
        val frames = listOf(
            StudioKeyframe(1, 1, 1, "visible", 0, 0f, InterpolationType.HOLD),
            StudioKeyframe(2, 1, 1, "visible", 1000, 1f, InterpolationType.LINEAR)
        )
        assertEquals(0f, TimelineEngine.evaluateKeyframes(frames, 700, 1f), 0.0001f)
        assertEquals(1f, TimelineEngine.evaluateKeyframes(frames, 1000, 0f), 0.0001f)
    }
}
