package com.vfxcreator.studio.engine

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaItem.ClippingConfiguration
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.vfxcreator.studio.data.AudioMixSettings
import com.vfxcreator.studio.data.ProjectAudioClip
import com.vfxcreator.studio.data.StudioTrack
import kotlin.math.abs

/**
 * Plays timeline audio independently from the video player.
 *
 * Each audio clip owns a lightweight ExoPlayer instance so overlapping clips
 * can play together. The editor's video playhead remains the timing master.
 */
@UnstableApi
class LiveAudioPreviewMixer(context: Context) {
    private data class AudioEntry(
        var clip: ProjectAudioClip,
        val player: ExoPlayer,
        var prepared: Boolean = false
    )

    private val appContext = context.applicationContext
    private val entries = linkedMapOf<Long, AudioEntry>()
    private var tracksById: Map<Long, StudioTrack> = emptyMap()

    fun updateTimeline(
        clips: List<ProjectAudioClip>,
        tracks: List<StudioTrack>
    ) {
        tracksById = tracks.associateBy { it.id }
        val incomingIds = clips.map { it.id }.toSet()

        entries.keys.filter { it !in incomingIds }.toList().forEach { id ->
            entries.remove(id)?.player?.release()
        }

        clips.forEach { clip ->
            val existing = entries[clip.id]
            if (existing == null) {
                entries[clip.id] = createEntry(clip)
            } else if (existing.clip != clip) {
                existing.player.pause()
                existing.player.clearMediaItems()
                existing.player.setMediaItem(buildMediaItem(clip))
                existing.player.prepare()
                existing.prepared = true
                existing.clip = clip
            }
        }
    }

    private fun createEntry(clip: ProjectAudioClip): AudioEntry {
        val player = ExoPlayer.Builder(appContext).build().apply {
            playWhenReady = false
            volume = 0f
        }
        return AudioEntry(clip, player)
    }

    private fun buildMediaItem(clip: ProjectAudioClip): MediaItem {
        val builder = MediaItem.Builder().setUri(Uri.parse(clip.mediaUri))
        if (clip.sourceOutMs > clip.sourceInMs) {
            builder.setClippingConfiguration(
                ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.sourceInMs.coerceAtLeast(0L))
                    .setEndPositionMs(clip.sourceOutMs)
                    .build()
            )
        }
        return builder.build()
    }

    /**
     * Synchronizes every overlapping audio clip to the current video timeline
     * position. timelineSpeed maps timeline milliseconds to source milliseconds.
     */
    fun syncTo(
        playheadMs: Long,
        videoIsPlaying: Boolean,
        timelineSpeed: Float = 1f
    ) {
        val safeSpeed = timelineSpeed.coerceIn(0.25f, 4f)
        entries.values.forEach { entry ->
            val clip = entry.clip
            val track = tracksById[clip.trackId]
            val clipTimelineDuration = (clip.sourceDurationMs / safeSpeed).toLong()
            val clipTimelineEnd = clip.timelineStartMs + clipTimelineDuration
            val active = clip.sourceDurationMs > 0L &&
                playheadMs >= clip.timelineStartMs &&
                playheadMs < clipTimelineEnd &&
                AudioTrackEngine.isAudible(clip, track)

            if (!active) {
                if (entry.player.isPlaying) entry.player.pause()
                entry.player.volume = 0f
                return@forEach
            }

            if (!entry.prepared) {
                try {
                    entry.player.setMediaItem(buildMediaItem(clip))
                    entry.player.prepare()
                    entry.prepared = true
                } catch (_: Exception) {
                    entry.player.pause()
                    return@forEach
                }
            }

            val relativeTimelineMs = (playheadMs - clip.timelineStartMs).coerceAtLeast(0L)
            val expectedSourceMs = (relativeTimelineMs * safeSpeed).toLong()
                .coerceIn(0L, clip.sourceDurationMs)
            if (abs(entry.player.currentPosition - expectedSourceMs) > SYNC_TOLERANCE_MS) {
                entry.player.seekTo(expectedSourceMs)
            }

            entry.player.setPlaybackSpeed(safeSpeed)
            val trackMuted = track?.muted ?: false
            val envelopeGain = AudioEnvelope.gainAt(
                expectedSourceMs,
                clip.sourceDurationMs,
                AudioMixSettings(gain = clip.volume, fadeInMs = clip.fadeInMs,
                    fadeOutMs = clip.fadeOutMs, muted = clip.muted || trackMuted)
            )
            entry.player.volume = envelopeGain.coerceIn(0f, 1f)

            if (videoIsPlaying) {
                if (!entry.player.isPlaying) entry.player.play()
            } else if (entry.player.isPlaying) {
                entry.player.pause()
            }
        }
    }

    fun pauseAll() {
        entries.values.forEach { it.player.pause() }
    }

    fun release() {
        entries.values.forEach { it.player.release() }
        entries.clear()
        tracksById = emptyMap()
    }

    private companion object {
        const val SYNC_TOLERANCE_MS = 120L
    }
}
