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
    @Test
    fun easeInOutHasMidpointAndStableEndpoints() {
        val frames = listOf(
            StudioKeyframe(1, 1, 1, "scale", 0, 1f, InterpolationType.EASE_IN_OUT),
            StudioKeyframe(2, 1, 1, "scale", 1000, 3f, InterpolationType.LINEAR)
        )
        assertEquals(1f, TimelineEngine.evaluateKeyframes(frames, 0, 0f), 0.0001f)
        assertEquals(2f, TimelineEngine.evaluateKeyframes(frames, 500, 0f), 0.0001f)
        assertEquals(3f, TimelineEngine.evaluateKeyframes(frames, 1000, 0f), 0.0001f)
    }

    @Test
    fun bezierInterpolationUsesEaseCurveAndStableEndpoints() {
        val frames = listOf(
            StudioKeyframe(1, 1, 1, "opacity", 0, 0f, InterpolationType.BEZIER),
            StudioKeyframe(2, 1, 1, "opacity", 1000, 1f, InterpolationType.LINEAR)
        )
        assertEquals(0f, TimelineEngine.evaluateKeyframes(frames, 0, 0.5f), 0.0001f)
        val midpoint = TimelineEngine.evaluateKeyframes(frames, 500, 0f)
        assertEquals(0.802f, midpoint, 0.01f)
        assertEquals(1f, TimelineEngine.evaluateKeyframes(frames, 1000, 0f), 0.0001f)
    }

    @Test
    fun keyframesAreEvaluatedInTimeOrderRegardlessOfInputOrder() {
        val frames = listOf(
            StudioKeyframe(2, 1, 1, "rotation", 1000, 10f, InterpolationType.LINEAR),
            StudioKeyframe(1, 1, 1, "rotation", 0, 0f, InterpolationType.LINEAR)
        )
        assertEquals(5f, TimelineEngine.evaluateKeyframes(frames, 500, -1f), 0.0001f)
    }

}
