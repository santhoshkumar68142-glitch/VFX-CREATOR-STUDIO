package com.vfxcreator.studio.vfx

import com.vfxcreator.studio.data.ChromaKeySettings
import kotlin.math.max
import kotlin.math.sqrt

object ChromaKeyMath {
    /** Returns 0 for fully keyed pixels and 1 for fully retained pixels. */
    fun retainAlpha(red: Float, green: Float, blue: Float, keyRed: Float, keyGreen: Float,
                    keyBlue: Float, settings: ChromaKeySettings): Float {
        val config = settings.normalized()
        if (!config.enabled) return 1f
        val distance = sqrt(
            (red - keyRed) * (red - keyRed) +
                (green - keyGreen) * (green - keyGreen) +
                (blue - keyBlue) * (blue - keyBlue)
        ) / sqrt(3f)
        val low = config.threshold.coerceIn(0f, 1f)
        val high = (low + config.softness.coerceAtLeast(0.001f)).coerceAtMost(1f)
        val linear = ((distance - low) / (high - low).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
        // Smoothstep gives a softer alpha transition and reduces harsh key edges.
        return linear * linear * (3f - 2f * linear)
    }

    /**
     * Reduces color spill from the dominant channel of the selected key color.
     * The returned channels remain normalized to the 0..1 range.
     */
    fun suppressSpill(
        pixel: RgbColor,
        keyRed: Float,
        keyGreen: Float,
        keyBlue: Float,
        amount: Float
    ): RgbColor {
        val strength = amount.coerceIn(0f, 1f)
        if (strength <= 0f) return pixel.copy(
            red = pixel.red.coerceIn(0f, 1f),
            green = pixel.green.coerceIn(0f, 1f),
            blue = pixel.blue.coerceIn(0f, 1f)
        )
        val key = listOf(keyRed, keyGreen, keyBlue)
        val dominant = key.indices.maxByOrNull { key[it] } ?: 1
        val channels = floatArrayOf(pixel.red, pixel.green, pixel.blue)
        val otherMax = max(channels[(dominant + 1) % 3], channels[(dominant + 2) % 3])
        val spill = (channels[dominant] - otherMax).coerceAtLeast(0f)
        channels[dominant] = (channels[dominant] - spill * strength).coerceIn(0f, 1f)
        return RgbColor(channels[0], channels[1], channels[2])
    }
}
