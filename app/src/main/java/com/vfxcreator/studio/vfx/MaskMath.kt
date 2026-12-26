package com.vfxcreator.studio.vfx

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object MaskMath {
    fun contains(x: Float, y: Float, mask: MaskSettings): Boolean {
        val dx = x - mask.centerX
        val dy = y - mask.centerY
        val angle = Math.toRadians(mask.rotationDegrees.toDouble())
        val localX = (dx * cos(angle) + dy * sin(angle)).toFloat()
        val localY = (-dx * sin(angle) + dy * cos(angle)).toFloat()
        val halfWidth = mask.width.coerceAtLeast(0f) / 2f
        val halfHeight = mask.height.coerceAtLeast(0f) / 2f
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

    /**
     * Returns mask coverage from 0 (transparent) to 1 (fully retained).
     * Feather is measured in normalized preview coordinates.
     */
    fun coverage(x: Float, y: Float, mask: MaskSettings): Float {
        val dx = x - mask.centerX
        val dy = y - mask.centerY
        val angle = Math.toRadians(mask.rotationDegrees.toDouble())
        val localX = (dx * cos(angle) + dy * sin(angle)).toFloat()
        val localY = (-dx * sin(angle) + dy * cos(angle)).toFloat()
        val halfWidth = mask.width.coerceAtLeast(0f) / 2f
        val halfHeight = mask.height.coerceAtLeast(0f) / 2f

        val signedDistance = when (mask.shape) {
            MaskSettings.Shape.RECTANGLE, MaskSettings.Shape.CUSTOM_PATH ->
                min(halfWidth - abs(localX), halfHeight - abs(localY))
            MaskSettings.Shape.ELLIPSE -> {
                if (halfWidth <= 0f || halfHeight <= 0f) -Float.MAX_VALUE
                else {
                    val radial = sqrt(
                        (localX * localX) / (halfWidth * halfWidth) +
                            (localY * localY) / (halfHeight * halfHeight)
                    )
                    (1f - radial) * min(halfWidth, halfHeight)
                }
            }
            MaskSettings.Shape.LINEAR -> halfWidth - abs(localX)
        }

        val feather = mask.feather.coerceIn(0f, 0.5f)
        val normalCoverage = if (feather <= 0.0001f) {
            if (signedDistance >= 0f) 1f else 0f
        } else {
            val t = ((signedDistance + feather) / (2f * feather)).coerceIn(0f, 1f)
            t * t * (3f - 2f * t)
        }
        return if (mask.invert) 1f - normalCoverage else normalCoverage
    }
}
