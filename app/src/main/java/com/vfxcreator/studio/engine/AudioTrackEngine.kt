package com.vfxcreator.studio.engine

import com.vfxcreator.studio.data.ProjectAudioClip

object AudioTrackEngine {
    fun timelineEndMs(clips: List<ProjectAudioClip>): Long =
        clips.maxOfOrNull { it.timelineEndMs } ?: 0L

    fun activeClipsAt(clips: List<ProjectAudioClip>, playheadMs: Long): List<ProjectAudioClip> =
        clips.filter { clip ->
            !clip.muted &&
                clip.sourceDurationMs > 0L &&
                playheadMs >= clip.timelineStartMs &&
                playheadMs < clip.timelineEndMs
        }.sortedWith(compareBy<ProjectAudioClip> { it.trackId }.thenBy { it.timelineStartMs })

    fun effectiveGain(clipVolume: Float, clipMuted: Boolean, trackMuted: Boolean): Float =
        if (clipMuted || trackMuted) 0f else clipVolume.coerceIn(0f, 1f)

    fun clampTimelinePosition(positionMs: Long, maximumMs: Long = 600_000L): Long =
        positionMs.coerceIn(0L, maximumMs.coerceAtLeast(0L))
}
