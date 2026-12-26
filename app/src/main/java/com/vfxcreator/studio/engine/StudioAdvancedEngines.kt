package com.vfxcreator.studio.engine

import kotlin.math.abs
import kotlin.math.pow

data class Rgba(val r: Float, val g: Float, val b: Float, val a: Float = 1f) {
    fun normalized() = copy(r = r.coerceIn(0f, 1f), g = g.coerceIn(0f, 1f), b = b.coerceIn(0f, 1f), a = a.coerceIn(0f, 1f))
}

enum class StudioBlendMode { NORMAL, MULTIPLY, SCREEN, ADD, LIGHTEN, DARKEN }

object StudioCompositorMath {
    fun blend(base: Rgba, layer: Rgba, mode: StudioBlendMode, opacity: Float = 1f): Rgba {
        val amount = (layer.a * opacity).coerceIn(0f, 1f)
        fun channel(b: Float, l: Float): Float {
            val mixed = when (mode) {
                StudioBlendMode.NORMAL -> l
                StudioBlendMode.MULTIPLY -> b * l
                StudioBlendMode.SCREEN -> 1f - (1f - b) * (1f - l)
                StudioBlendMode.ADD -> (b + l).coerceAtMost(1f)
                StudioBlendMode.LIGHTEN -> maxOf(b, l)
                StudioBlendMode.DARKEN -> minOf(b, l)
            }
            return (b * (1f - amount) + mixed * amount).coerceIn(0f, 1f)
        }
        return Rgba(channel(base.r, layer.r), channel(base.g, layer.g), channel(base.b, layer.b),
            (base.a + amount * (1f - base.a)).coerceIn(0f, 1f))
    }
}

data class GradeParameters(
    val exposure: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val temperature: Float = 0f,
    val tint: Float = 0f
) {
    fun normalized() = copy(
        exposure = exposure.coerceIn(-4f, 4f),
        contrast = contrast.coerceIn(0f, 3f),
        saturation = saturation.coerceIn(0f, 3f),
        temperature = temperature.coerceIn(-1f, 1f),
        tint = tint.coerceIn(-1f, 1f)
    )
}

object StudioColorGradeMath {
    fun apply(input: Rgba, parameters: GradeParameters): Rgba {
        val p = parameters.normalized()
        val exposure = 2f.pow(p.exposure)
        var r = ((input.r - 0.5f) * p.contrast + 0.5f) * exposure + p.temperature * 0.08f
        var g = ((input.g - 0.5f) * p.contrast + 0.5f) * exposure + p.tint * 0.06f
        var b = ((input.b - 0.5f) * p.contrast + 0.5f) * exposure - p.temperature * 0.08f
        val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b)
        r = luma + (r - luma) * p.saturation
        g = luma + (g - luma) * p.saturation
        b = luma + (b - luma) * p.saturation
        return Rgba(r, g, b, input.a).normalized()
    }
}

object StudioTransitionMath {
    fun progress(elapsedMs: Long, durationMs: Long, ease: Boolean = true): Float {
        if (durationMs <= 0L) return 1f
        val t = (elapsedMs.toFloat() / durationMs).coerceIn(0f, 1f)
        return if (ease) t * t * (3f - 2f * t) else t
    }
}

data class TrackingPoint(val timeMs: Long, val x: Float, val y: Float, val confidence: Float = 1f)

object StudioTrackingMath {
    fun interpolate(points: List<TrackingPoint>, timeMs: Long): TrackingPoint? {
        if (points.isEmpty()) return null
        val ordered = points.sortedBy { it.timeMs }
        if (timeMs <= ordered.first().timeMs) return ordered.first()
        if (timeMs >= ordered.last().timeMs) return ordered.last()
        val rightIndex = ordered.indexOfFirst { it.timeMs >= timeMs }
        val left = ordered[rightIndex - 1]
        val right = ordered[rightIndex]
        val span = (right.timeMs - left.timeMs).coerceAtLeast(1L)
        val t = ((timeMs - left.timeMs).toFloat() / span).coerceIn(0f, 1f)
        return TrackingPoint(timeMs, left.x + (right.x - left.x) * t,
            left.y + (right.y - left.y) * t,
            left.confidence + (right.confidence - left.confidence) * t)
    }
}

data class RenderProfile(
    val width: Int = 1920,
    val height: Int = 1080,
    val framesPerSecond: Int = 30,
    val videoBitrate: Int = 12_000_000,
    val audioBitrate: Int = 192_000
) {
    fun validated(maxDimension: Int = 3840) = copy(
        width = width.coerceIn(320, maxDimension),
        height = height.coerceIn(320, maxDimension),
        framesPerSecond = framesPerSecond.coerceIn(24, 120),
        videoBitrate = videoBitrate.coerceIn(500_000, 80_000_000),
        audioBitrate = audioBitrate.coerceIn(64_000, 512_000)
    )
    companion object {
        val HD = RenderProfile()
        val FULL_HD = RenderProfile(1920, 1080, 30, 12_000_000, 192_000)
        val UHD_4K = RenderProfile(3840, 2160, 30, 35_000_000, 320_000)
    }
}

data class ParticleState(val x: Float, val y: Float, val velocityX: Float, val velocityY: Float, val ageSeconds: Float)

object StudioParticleMath {
    fun step(particle: ParticleState, deltaSeconds: Float, gravityY: Float, lifetimeSeconds: Float): ParticleState? {
        val dt = deltaSeconds.coerceIn(0f, 0.1f)
        val age = particle.ageSeconds + dt
        if (age >= lifetimeSeconds.coerceAtLeast(0.05f)) return null
        val vy = particle.velocityY + gravityY * dt
        return ParticleState(particle.x + particle.velocityX * dt, particle.y + vy * dt,
            particle.velocityX, vy, age)
    }
}
