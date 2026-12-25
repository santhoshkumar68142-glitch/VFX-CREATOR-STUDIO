package com.vfxcreator.studio.vfx

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object MaskMath {
    fun contains(x: Float, y: Float, mask: MaskSettings): Boolean {
        val dx = x - mask.centerX
        val dy = y - mask.centerY
        val angle = Math.toRadians(mask.rotationDegrees.toDouble())
        val localX = (dx * cos(angle) + dy * sin(angle)).toFloat()
        val localY = (-dx * sin(angle) + dy * cos(angle)).toFloat()
        val halfWidth = (mask.width.coerceAtLeast(0f) / 2f)
        val halfHeight = (mask.height.coerceAtLeast(0f) / 2f)
        val inside = when (mask.shape) {
            MaskSettings.Shape.RECTANGLE, MaskSettings.Shape.CUSTOM_PATH ->
                abs(localX) <= halfWidth && abs(localY) <= halfHeight
            MaskSettings.Shape.ELLIPSE -> {
                if (halfWidth <= 0f || halfHeight <= 0f) false
                else (localX * localX) / (halfWidth * halfWidth) +
                    (localY * localY) / (halfHeight * halfHeight) <= 1f
            }
            MaskSettings.Shape.LINEAR -> abs(localX) <= halfWidth
        }
        return if (mask.invert) !inside else inside
    }
}
