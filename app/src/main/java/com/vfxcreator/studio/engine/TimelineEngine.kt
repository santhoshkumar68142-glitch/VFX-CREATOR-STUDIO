package com.vfxcreator.studio.engine

import com.vfxcreator.studio.data.ProjectClip
import com.vfxcreator.studio.data.StudioKeyframe
import kotlin.math.max

data class ClipPlaybackPlan(
    val clipId: Long,
    val timelineStartMs: Long,
    val sourceStartMs: Long,
    val sourceEndMs: Long,
    val speed: Float,
    val volume: Float,
    val trackIndex: Int
) {
    val timelineDurationMs: Long
        get() = if (speed > 0f) ((sourceEndMs - sourceStartMs).coerceAtLeast(0L) / speed).toLong() else 0L
    val timelineEndMs: Long get() = timelineStartMs + timelineDurationMs
}

object TimelineEngine {
    fun buildPlaybackPlan(clips: List<ProjectClip>): List<ClipPlaybackPlan> =
        clips.sortedWith(compareBy<ProjectClip> { it.trackIndex }.thenBy { it.timelineStartMs }.thenBy { it.id })
            .map { clip ->
                ClipPlaybackPlan(
                    clipId = clip.id,
                    timelineStartMs = clip.timelineStartMs.coerceAtLeast(0L),
                    sourceStartMs = clip.sourceInMs.coerceAtLeast(0L),
                    sourceEndMs = max(clip.sourceOutMs, clip.sourceInMs),
                    speed = clip.speed.coerceIn(0.25f, 4f),
                    volume = clip.volume.coerceIn(0f, 1f),
                    trackIndex = clip.trackIndex.coerceAtLeast(0)
                )
            }

    fun timelineDurationMs(plan: List<ClipPlaybackPlan>): Long =
        plan.maxOfOrNull { it.timelineEndMs } ?: 0L

    fun evaluateKeyframes(keyframes: List<StudioKeyframe>, timeMs: Long, defaultValue: Float): Float {
        if (keyframes.isEmpty()) return defaultValue
        val ordered = keyframes.sortedBy { it.timeMs }
        val before = ordered.lastOrNull { it.timeMs <= timeMs } ?: return ordered.first().value
        val after = ordered.firstOrNull { it.timeMs > timeMs } ?: return before.value
        val span = (after.timeMs - before.timeMs).coerceAtLeast(1L)
        val raw = ((timeMs - before.timeMs).toFloat() / span).coerceIn(0f, 1f)
        val fraction = when (before.interpolation.name) {
            "HOLD" -> 0f
            "EASE_IN" -> raw * raw
            "EASE_OUT" -> 1f - (1f - raw) * (1f - raw)
            "EASE_IN_OUT" -> raw * raw * (3f - 2f * raw)
            else -> raw
        }
        return before.value + (after.value - before.value) * fraction
    }
}
