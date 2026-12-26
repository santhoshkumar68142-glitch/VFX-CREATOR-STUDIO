package com.vfxcreator.studio.export

import android.graphics.Color
import android.text.Spannable
import android.text.SpannableString
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import com.vfxcreator.studio.data.StudioKeyframe
import com.vfxcreator.studio.data.StudioLayer
import com.vfxcreator.studio.engine.TimelineEngine
import kotlin.math.roundToInt

/**
 * Renders a saved project text/sticker layer into each exported video frame.
 * Keyframe timestamps are evaluated on the global project timeline.
 */
@UnstableApi
class TimelineTextOverlay(
    private val layer: StudioLayer,
    private val keyframes: List<StudioKeyframe>,
    private val clipTimelineStartMs: Long
) : TextOverlay() {
    private val style = layer.payloadJson.split("|")
    private val textColor = runCatching {
        Color.parseColor(style.getOrNull(0) ?: "#FFFFFFFF")
    }.getOrDefault(Color.WHITE)
    private val textSizePx = ((style.getOrNull(1)?.toFloatOrNull() ?: 32f) * 2f)
        .coerceIn(12f, 160f).roundToInt()

    override fun getText(presentationTimeUs: Long): SpannableString {
        val projectTimeMs = clipTimelineStartMs + presentationTimeUs / 1_000L
        val isVisible = projectTimeMs >= layer.startMs &&
            (layer.durationMs == 0L || projectTimeMs < layer.startMs + layer.durationMs)
        val value = SpannableString(if (isVisible) layer.name else "")
        if (value.isNotEmpty()) {
            value.setSpan(
                ForegroundColorSpan(textColor),
                0,
                value.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            value.setSpan(
                AbsoluteSizeSpan(textSizePx),
                0,
                value.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            value.setSpan(
                BackgroundColorSpan(Color.argb(153, 0, 0, 0)),
                0,
                value.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        return value
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val projectTimeMs = clipTimelineStartMs + presentationTimeUs / 1_000L
        val opacity = evaluate("OPACITY", projectTimeMs, 1f).coerceIn(0f, 1f)
        val scale = evaluate("SCALE", projectTimeMs, 1f).coerceIn(0.1f, 4f)
        val rotation = evaluate("ROTATION", projectTimeMs, 0f).coerceIn(-360f, 360f)
        val x = (evaluate("POSITION_X", projectTimeMs, 0f) / 1000f).coerceIn(-1f, 1f)
        val y = (-0.72f + evaluate("POSITION_Y", projectTimeMs, 0f) / 1000f).coerceIn(-1f, 1f)
        return StaticOverlaySettings.Builder()
            .setAlphaScale(opacity)
            .setScale(scale, scale)
            .setRotationDegrees(rotation)
            .setBackgroundFrameAnchor(x, y)
            .build()
    }

    private fun evaluate(property: String, timeMs: Long, defaultValue: Float): Float =
        TimelineEngine.evaluateKeyframes(
            keyframes.filter { it.property == property },
            timeMs,
            defaultValue
        )
}
