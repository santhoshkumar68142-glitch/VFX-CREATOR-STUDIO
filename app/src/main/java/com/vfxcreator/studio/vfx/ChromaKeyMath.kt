package com.vfxcreator.studio.vfx

import com.vfxcreator.studio.data.ChromaKeySettings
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
        val low = config.threshold
        val high = (low + config.softness.coerceAtLeast(0.001f)).coerceAtMost(1f)
        return ((distance - low) / (high - low)).coerceIn(0f, 1f)
    }
}
