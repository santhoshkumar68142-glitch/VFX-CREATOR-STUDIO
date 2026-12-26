package com.vfxcreator.studio.engine

import com.vfxcreator.studio.data.ProjectAudioClip
import com.vfxcreator.studio.data.StudioTrack
import com.vfxcreator.studio.data.TrackType

object AudioTrackEngine {
    fun isAudible(clip: ProjectAudioClip, track: StudioTrack?): Boolean =
        !clip.muted && clip.volume > 0f &&
            track?.type == TrackType.AUDIO && !track.muted && !track.hidden

    fun timelineEndMs(clips: List<ProjectAudioClip>): Long =
        clips.maxOfOrNull { it.timelineEndMs } ?: 0L

    fun activeClipsAt(clips: List<ProjectAudioClip>, playheadMs: Long): List<ProjectAudioClip> =
        clips.filter { clip ->
            !clip.muted &&
                clip.sourceDurationMs > 0L &&
                playheadMs >= clip.timelineStartMs &&
                playheadMs < clip.timelineEndMs
        }.sortedWith(compareBy<ProjectAudioClip> { it.trackId }.thenBy { it.timelineStartMs })

    fun exportableClips(
        clips: List<ProjectAudioClip>,
        tracks: List<StudioTrack>
    ): List<ProjectAudioClip> {
        val enabledAudioTrackIds = tracks
            .filter { it.type == TrackType.AUDIO && !it.muted && !it.hidden }
            .map { it.id }
            .toSet()
        return clips
            .filter {
                !it.muted && it.volume > 0f &&
                    it.trackId in enabledAudioTrackIds &&
                    it.sourceDurationMs > 0L &&
                    it.timelineStartMs >= 0L
            }
            .sortedBy { it.timelineStartMs }
    }

    fun effectiveGain(clipVolume: Float, clipMuted: Boolean, trackMuted: Boolean): Float =
        if (clipMuted || trackMuted) 0f else clipVolume.coerceIn(0f, 1f)

    fun clampTimelinePosition(positionMs: Long, maximumMs: Long = 600_000L): Long =
        positionMs.coerceIn(0L, maximumMs.coerceAtLeast(0L))
}
