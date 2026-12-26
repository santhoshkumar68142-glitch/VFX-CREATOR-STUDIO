package com.vfxcreator.studio.export

import android.graphics.Bitmap
import android.graphics.Color
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.StaticOverlaySettings
import com.vfxcreator.studio.engine.TimelineVisualEffects

/**
 * Full-frame black overlay whose opacity follows a saved fade-to-black transition.
 */
@UnstableApi
class TimelineFadeOverlay(
    private val boundaryMs: Long,
    private val durationMs: Long,
    private val clipTimelineStartMs: Long
) : BitmapOverlay() {
    private var frame: Bitmap? = null

    override fun configure(videoSize: Size) {
        super.configure(videoSize)
        frame?.recycle()
        frame = Bitmap.createBitmap(
            videoSize.width.coerceAtLeast(1),
            videoSize.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        ).apply { eraseColor(Color.BLACK) }
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        return frame ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLACK)
            frame = this
        }
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val timelineMs = clipTimelineStartMs + presentationTimeUs / 1_000L
        val alpha = TimelineVisualEffects.blackOverlayAlpha(timelineMs, boundaryMs, durationMs)
        return StaticOverlaySettings.Builder().setAlphaScale(alpha).build()
    }

    override fun release() {
        frame?.recycle()
        frame = null
        super.release()
    }
}
