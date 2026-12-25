package com.vfxcreator.studio.vfx

import com.vfxcreator.studio.data.ColorGradeState
import kotlin.math.pow

data class RgbColor(val red: Float, val green: Float, val blue: Float)

object ColorGradeMath {
    fun apply(input: RgbColor, state: ColorGradeState): RgbColor {
        val grade = state.normalized()
        val exposure = 2.0.pow(grade.exposure.toDouble()).toFloat()
        fun channel(value: Float, temperatureBias: Float): Float {
            val exposed = value.coerceIn(0f, 1f) * exposure
            val contrasted = (exposed - 0.5f) * grade.contrast + 0.5f
            val tinted = contrasted + temperatureBias
            return tinted.coerceIn(0f, 1f)
        }
        val luminance = (input.red * 0.2126f + input.green * 0.7152f + input.blue * 0.0722f).coerceIn(0f, 1f)
        val saturation = grade.saturation
        return RgbColor(
            channel(luminance + (input.red - luminance) * saturation, grade.temperature * 0.08f + grade.tint * 0.02f),
            channel(luminance + (input.green - luminance) * saturation, grade.tint * -0.04f),
            channel(luminance + (input.blue - luminance) * saturation, grade.temperature * -0.08f + grade.tint * 0.02f)
        )
    }
}
