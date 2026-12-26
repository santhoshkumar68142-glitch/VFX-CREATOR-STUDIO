package com.vfxcreator.studio.engine

import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.HslAdjustment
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
    const val GLOBAL_GRADE_KEY = "global_grade"

    fun normalizeStrength(strength: Float): Float = strength.coerceIn(0f, 1f)

    fun parseFilter(parameters: String): Pair<VideoFilterPreset, Float>? {
        val parts = parameters.split("|")
        val preset = runCatching { VideoFilterPreset.valueOf(parts.getOrNull(0) ?: "") }.getOrNull() ?: return null
        val strength = parts.getOrNull(1)?.toFloatOrNull()?.let(::normalizeStrength) ?: 1f
        return preset to strength
    }

    fun encodeFilter(preset: VideoFilterPreset, strength: Float): String =
        "${preset.name}|${normalizeStrength(strength)}"

    fun encodeGrade(exposure: Float, contrast: Float, saturation: Float = 1f): String =
        "${exposure.coerceIn(-4f, 4f)}|${contrast.coerceIn(0f, 3f)}|${saturation.coerceIn(0f, 2f)}"

    fun parseGradeFull(parameters: String): Triple<Float, Float, Float>? {
        val parts = parameters.split("|")
        val exposure = parts.getOrNull(0)?.toFloatOrNull() ?: return null
        val contrast = parts.getOrNull(1)?.toFloatOrNull() ?: return null
        val saturation = parts.getOrNull(2)?.toFloatOrNull() ?: 1f
        return Triple(
            exposure.coerceIn(-4f, 4f),
            contrast.coerceIn(0f, 3f),
            saturation.coerceIn(0f, 2f)
        )
    }

    fun parseGrade(parameters: String): Pair<Float, Float>? =
        parseGradeFull(parameters)?.let { it.first to it.second }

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

    /**
     * Resolves an absolute timeline position to the active clip and its source timestamp.
     * Clips are placed at timelineStartMs (not concatenated), so gaps remain gaps and
     * overlapping tracks resolve to the visually uppermost track.
     */
    fun resolveSeek(clips: List<ProjectClip>, timelinePositionMs: Long): Pair<Int, Long>? {
        if (clips.isEmpty() || timelinePositionMs < 0L) return null
        val ordered = clips.sortedWith(
            compareBy<ProjectClip> { it.trackIndex }
                .thenBy { it.timelineStartMs }
                .thenBy { it.id }
        )
        val active = ordered.mapIndexedNotNull { index, clip ->
            val sourceLength = (clip.sourceOutMs - clip.sourceInMs).coerceAtLeast(0L)
            val speed = clip.speed.coerceIn(0.25f, 4f)
            val timelineLength = (sourceLength / speed).toLong()
            val start = clip.timelineStartMs.coerceAtLeast(0L)
            val end = start + timelineLength
            if (timelineLength > 0L && timelinePositionMs >= start && timelinePositionMs < end) {
                Triple(index, clip, speed)
            } else {
                null
            }
        }.maxWithOrNull(
            compareBy<Triple<Int, ProjectClip, Float>> { it.second.trackIndex }
                .thenBy { it.second.timelineStartMs }
                .thenBy { it.second.id }
        ) ?: return null

        val localTimelineMs = timelinePositionMs - active.second.timelineStartMs.coerceAtLeast(0L)
        val sourceOffsetMs = (localTimelineMs * active.third).toLong()
            .coerceIn(0L, active.second.sourceDurationMs)
        return active.first to (active.second.sourceInMs + sourceOffsetMs)
    }

    @UnstableApi
    fun buildGradeVideoEffects(exposure: Float, contrast: Float, saturation: Float = 1f): List<Effect> {
        val safeExposure = exposure.coerceIn(-4f, 4f)
        val safeContrast = contrast.coerceIn(0f, 3f)
        val safeSaturation = saturation.coerceIn(0f, 2f)
        val effects = mutableListOf<Effect>()
        if (kotlin.math.abs(safeExposure) > 0.001f) effects += Brightness((safeExposure / 4f).coerceIn(-1f, 1f))
        if (kotlin.math.abs(safeContrast - 1f) > 0.001f) effects += Contrast((safeContrast - 1f).coerceIn(-1f, 1f))
        val saturationAdjustment = (safeSaturation - 1f) * 100f
        if (kotlin.math.abs(saturationAdjustment) > 0.001f) {
            effects += HslAdjustment.Builder().adjustSaturation(saturationAdjustment).build()
        }
        return effects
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
