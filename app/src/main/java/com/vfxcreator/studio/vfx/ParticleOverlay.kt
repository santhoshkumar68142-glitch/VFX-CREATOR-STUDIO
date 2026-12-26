package com.vfxcreator.studio.vfx

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.StaticOverlaySettings
import kotlin.math.max
import kotlin.math.min

enum class ParticleStyle { SPARKS, SNOW, BUBBLES, CONFETTI }

data class ParticleOverlaySettings(
    val emissionRate: Int = 35,
    val particleSize: Float = 5f,
    val lifetimeMs: Long = 1600L,
    val gravity: Float = 0.18f,
    val style: ParticleStyle = ParticleStyle.SPARKS
) {
    fun normalized() = copy(
        emissionRate = emissionRate.coerceIn(1, 180),
        particleSize = particleSize.coerceIn(1f, 24f),
        lifetimeMs = lifetimeMs.coerceIn(300L, 5000L),
        gravity = gravity.coerceIn(-0.5f, 1f)
    )

    fun encode(): String {
        val safe = normalized()
        return "${safe.emissionRate}|${safe.particleSize}|${safe.lifetimeMs}|${safe.gravity}|${safe.style.name}"
    }

    companion object {
        fun parse(value: String): ParticleOverlaySettings? {
            val parts = value.split("|")
            val rate = parts.getOrNull(0)?.toIntOrNull() ?: return null
            val size = parts.getOrNull(1)?.toFloatOrNull() ?: return null
            val lifetime = parts.getOrNull(2)?.toLongOrNull() ?: return null
            val gravity = parts.getOrNull(3)?.toFloatOrNull() ?: return null
            val style = runCatching { ParticleStyle.valueOf(parts.getOrNull(4) ?: "") }.getOrNull()
                ?: return null
            return ParticleOverlaySettings(rate, size, lifetime, gravity, style).normalized()
        }
    }
}

/** Draws a deterministic, time-based particle layer into the exported video frames. */
@UnstableApi
class ParticleOverlay(
    settings: ParticleOverlaySettings,
    private val timelineOffsetMs: Long
) : BitmapOverlay() {
    private val config = settings.normalized()
    private var bitmap: Bitmap? = null
    private var canvas: Canvas? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun configure(videoSize: Size) {
        super.configure(videoSize)
        bitmap?.recycle()
        bitmap = Bitmap.createBitmap(
            videoSize.width.coerceAtLeast(1),
            videoSize.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        canvas = Canvas(bitmap!!)
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val target = bitmap ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).also {
            bitmap = it
            canvas = Canvas(it)
        }
        val draw = canvas ?: Canvas(target).also { canvas = it }
        draw.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        val timeMs = timelineOffsetMs + presentationTimeUs / 1_000L
        val width = target.width.toFloat()
        val height = target.height.toFloat()
        val count = min(220, max(1, config.emissionRate * config.lifetimeMs.toInt() / 1000))
        val lifetime = config.lifetimeMs.toFloat()
        for (index in 0 until count) {
            val phase = index.toFloat() / count * lifetime
            val age = ((timeMs % config.lifetimeMs + config.lifetimeMs - phase.toLong()) % config.lifetimeMs).toFloat()
            val progress = age / lifetime
            val seed = index * 73.17f + 19.31f
            val startX = fract(kotlin.math.sin(seed) * 43758.5453f)
            val startY = fract(kotlin.math.cos(seed * 1.37f) * 24634.6345f)
            val drift = (fract(kotlin.math.sin(seed * 2.1f) * 12515.873f) - 0.5f) * 0.35f
            val x = ((startX + drift * progress) % 1f) * width
            val travel = progress * progress * config.gravity * height * 1.8f
            val y = ((startY * 0.45f + progress * 0.75f + travel / height) % 1f) * height
            val alpha = (1f - progress).coerceIn(0f, 1f)
            val radius = config.particleSize * (1f - progress * 0.35f)
            paint.alpha = (alpha * 255f).toInt()
            paint.color = when (config.style) {
                ParticleStyle.SPARKS -> if (index % 3 == 0) Color.YELLOW else 0xFFFF7A18.toInt()
                ParticleStyle.SNOW -> Color.WHITE
                ParticleStyle.BUBBLES -> 0xFF78DCE8.toInt()
                ParticleStyle.CONFETTI -> CONFETTI_COLORS[index % CONFETTI_COLORS.size]
            }
            draw.drawCircle(x, y, radius, paint)
        }
        return target
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings =
        StaticOverlaySettings.Builder().setAlphaScale(1f).build()

    override fun release() {
        bitmap?.recycle()
        bitmap = null
        canvas = null
        super.release()
    }

    private fun fract(value: Float): Float = value - kotlin.math.floor(value)

    companion object {
        private val CONFETTI_COLORS = intArrayOf(
            0xFFFF5A5F.toInt(), 0xFFFFD166.toInt(), 0xFF06D6A0.toInt(),
            0xFF4D96FF.toInt(), 0xFFC77DFF.toInt()
        )
    }
}
