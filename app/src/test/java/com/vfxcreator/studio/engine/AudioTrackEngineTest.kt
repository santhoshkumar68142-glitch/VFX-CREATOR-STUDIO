package com.vfxcreator.studio.engine

import com.vfxcreator.studio.data.ProjectAudioClip
import com.vfxcreator.studio.data.StudioTrack
import com.vfxcreator.studio.data.TrackType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioTrackEngineTest {
    private fun clip(
        id: Long,
        trackId: Long,
        start: Long,
        duration: Long,
        muted: Boolean = false,
        volume: Float = 1f
    ) = ProjectAudioClip(
        id = id,
        projectId = 1L,
        trackId = trackId,
        mediaUri = "content://audio/$id",
        displayName = "Audio $id",
        sourceInMs = 0L,
        sourceOutMs = duration,
        timelineStartMs = start,
        volume = volume,
        muted = muted,
        createdAt = 1L
    )

    @Test fun timelineEndUsesLatestOverlappingClipEnd() {
        val clips = listOf(clip(1, 1, 0, 5000), clip(2, 2, 2000, 8000))
        assertEquals(10_000L, AudioTrackEngine.timelineEndMs(clips))
    }

    @Test fun activeClipsIncludesSimultaneousUnmutedTracksOnly() {
        val clips = listOf(
            clip(1, 1, 0, 5000),
            clip(2, 2, 1000, 4000),
            clip(3, 3, 0, 5000, muted = true)
        )
        val active = AudioTrackEngine.activeClipsAt(clips, 2000L)
        assertEquals(listOf(1L, 2L), active.map { it.id })
    }

    @Test fun gainRespectsMuteAndBounds() {
        assertEquals(0f, AudioTrackEngine.effectiveGain(0.7f, true, false))
        assertEquals(0f, AudioTrackEngine.effectiveGain(0.7f, false, true))
        assertEquals(1f, AudioTrackEngine.effectiveGain(2f, false, false))
    }

    @Test fun timelinePositionIsClamped() {
        assertEquals(0L, AudioTrackEngine.clampTimelinePosition(-20L))
        assertEquals(600_000L, AudioTrackEngine.clampTimelinePosition(900_000L))
    }

    @Test fun exportableClipsExcludeMutedClipsAndMutedTracks() {
        val tracks = listOf(
            StudioTrack(1L, 1L, "Audio 1", TrackType.AUDIO, 0, muted = false),
            StudioTrack(2L, 1L, "Audio 2", TrackType.AUDIO, 1, muted = true),
            StudioTrack(3L, 1L, "Video 1", TrackType.VIDEO, 2, muted = false)
        )
        val clips = listOf(
            clip(1, 1, 2000, 3000),
            clip(2, 2, 0, 3000),
            clip(3, 1, 1000, 3000, muted = true),
            clip(4, 3, 0, 3000),
            clip(5, 1, 500, 0)
        )

        val exportable = AudioTrackEngine.exportableClips(clips, tracks)
        assertEquals(listOf(1L), exportable.map { it.id })
    }
}
