package com.vfxcreator.studio.engine

import com.vfxcreator.studio.data.AudioMixSettings

object AudioEnvelope {
    fun gainAt(timeMs: Long, durationMs: Long, settings: AudioMixSettings): Float {
        val config = settings.normalized()
        if (config.muted || durationMs <= 0L || timeMs !in 0..durationMs) return 0f
        var gain = config.gain
        if (config.fadeInMs > 0L && timeMs < config.fadeInMs) {
            gain *= (timeMs.toFloat() / config.fadeInMs).coerceIn(0f, 1f)
        }
        if (config.fadeOutMs > 0L && timeMs > durationMs - config.fadeOutMs) {
            gain *= ((durationMs - timeMs).toFloat() / config.fadeOutMs).coerceIn(0f, 1f)
        }
        return gain.coerceIn(0f, 4f)
    }
}
