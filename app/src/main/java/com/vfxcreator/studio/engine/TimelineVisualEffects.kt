package com.vfxcreator.studio.engine

import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.RgbFilter
import com.vfxcreator.studio.data.ProjectClip
import com.vfxcreator.studio.data.StudioEffect

enum class VideoFilterPreset { NONE, GRAYSCALE, INVERT, CINEMATIC, BRIGHT, DARK }
enum class TimelineTransitionType { CUT, FADE_BLACK, CROSS_DISSOLVE, WIPE_LEFT }

data class TimelineTransition(
    val fromClipId: Long,
    val toClipId: Long,
    val type: TimelineTransitionType,
    val durationMs: Long
)

object TimelineVisualEffects {
    const val GLOBAL_FILTER_KEY = "global_filter"

    fun normalizeStrength(strength: Float): Float = strength.coerceIn(0f, 1f)

    fun parseFilter(parameters: String): Pair<VideoFilterPreset, Float>? {
        val parts = parameters.split("|")
        val preset = runCatching { VideoFilterPreset.valueOf(parts.getOrNull(0) ?: "") }.getOrNull() ?: return null
        val strength = parts.getOrNull(1)?.toFloatOrNull()?.let(::normalizeStrength) ?: 1f
        return preset to strength
    }

    fun encodeFilter(preset: VideoFilterPreset, strength: Float): String =
        "${preset.name}|${normalizeStrength(strength)}"

    fun encodeTransition(transition: TimelineTransition): String =
        "${transition.fromClipId}|${transition.toClipId}|${transition.type.name}|${transition.durationMs.coerceIn(0L, 5000L)}"

    fun parseTransition(effect: StudioEffect): TimelineTransition? {
        if (!effect.type.startsWith("transition_")) return null
        val parts = effect.parametersJson.split("|")
        val from = parts.getOrNull(0)?.toLongOrNull() ?: return null
        val to = parts.getOrNull(1)?.toLongOrNull() ?: return null
        val type = runCatching { TimelineTransitionType.valueOf(parts.getOrNull(2) ?: "") }.getOrNull() ?: return null
        val duration = parts.getOrNull(3)?.toLongOrNull()?.coerceIn(0L, 5000L) ?: 0L
        return TimelineTransition(from, to, type, duration)
    }

    fun transitionKey(fromClipId: Long, toClipId: Long): String =
        "transition_${fromClipId}_${toClipId}"

    fun blackOverlayAlpha(positionMs: Long, boundaryMs: Long, durationMs: Long): Float {
        if (durationMs <= 0L) return 0f
        val start = boundaryMs - durationMs / 2L
        val midpoint = boundaryMs
        val end = boundaryMs + durationMs / 2L
        if (positionMs !in start..end) return 0f
        return if (positionMs <= midpoint) {
            ((positionMs - start).toFloat() / (midpoint - start).coerceAtLeast(1L)).coerceIn(0f, 1f)
        } else {
            ((end - positionMs).toFloat() / (end - midpoint).coerceAtLeast(1L)).coerceIn(0f, 1f)
        }
    }

    fun resolveSeek(clips: List<ProjectClip>, timelinePositionMs: Long): Pair<Int, Long>? {
        if (clips.isEmpty()) return null
        val ordered = clips.sortedBy { it.timelineStartMs }
        var offset = 0L
        ordered.forEachIndexed { index, clip ->
            val sourceLength = (clip.sourceOutMs - clip.sourceInMs).coerceAtLeast(0L)
            val speed = clip.speed.coerceIn(0.25f, 4f)
            val timelineLength = (sourceLength / speed).toLong()
            if (timelinePositionMs < offset + timelineLength || index == ordered.lastIndex) {
                val localTimelineMs = (timelinePositionMs - offset).coerceIn(0L, timelineLength)
                return index to (localTimelineMs * speed).toLong().coerceIn(0L, sourceLength)
            }
            offset += timelineLength
        }
        return null
    }

    @UnstableApi
    fun buildVideoEffects(preset: VideoFilterPreset, strength: Float): List<Effect> {
        val amount = normalizeStrength(strength)
        if (amount <= 0f || preset == VideoFilterPreset.NONE) return emptyList()
        return when (preset) {
            VideoFilterPreset.NONE -> emptyList()
            VideoFilterPreset.GRAYSCALE -> listOf(RgbFilter.createGrayscaleFilter())
            VideoFilterPreset.INVERT -> listOf(RgbFilter.createInvertedFilter())
            VideoFilterPreset.CINEMATIC -> listOf(Contrast(0.45f * amount), Brightness(-0.06f * amount))
            VideoFilterPreset.BRIGHT -> listOf(Brightness(0.22f * amount))
            VideoFilterPreset.DARK -> listOf(Brightness(-0.22f * amount))
        }
    }
}
