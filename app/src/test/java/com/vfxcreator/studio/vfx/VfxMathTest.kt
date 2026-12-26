package com.vfxcreator.studio.vfx

import com.vfxcreator.studio.data.ChromaKeySettings
import com.vfxcreator.studio.data.ColorGradeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VfxMathTest {
    @Test
    fun disabledChromaKeyRetainsEveryPixel() {
        assertEquals(1f, ChromaKeyMath.retainAlpha(0f, 1f, 0f, 0f, 1f, 0f, ChromaKeySettings()), 0f)
    }

    @Test
    fun chromaKeyRemovesExactKeyColor() {
        val settings = ChromaKeySettings(enabled = true, threshold = 0.1f, softness = 0.2f)
        assertEquals(0f, ChromaKeyMath.retainAlpha(0f, 1f, 0f, 0f, 1f, 0f, settings), 0.0001f)
    }

    @Test
    fun chromaKeySoftnessHasSmoothMidpoint() {
        val settings = ChromaKeySettings(enabled = true, threshold = 0f, softness = 0.5f)
        val alpha = ChromaKeyMath.retainAlpha(0.25f, 0.25f, 0.25f, 0f, 0f, 0f, settings)
        assertEquals(0.5f, alpha, 0.01f)
    }

    @Test
    fun greenSpillIsReducedNearTheKeyColor() {
        val input = RgbColor(0.2f, 0.8f, 0.3f)
        val output = ChromaKeyMath.suppressSpill(input, 0f, 1f, 0f, 1f, keyInfluence = 1f)
        assertEquals(0.3f, output.green, 0.0001f)
        assertEquals(input.red, output.red, 0.0001f)
        assertEquals(input.blue, output.blue, 0.0001f)
    }

    @Test
    fun foregroundGreenIsPreservedWhenItIsNotNearTheKeyColor() {
        val input = RgbColor(0.2f, 0.8f, 0.3f)
        val output = ChromaKeyMath.suppressSpill(input, 0f, 1f, 0f, 1f, keyInfluence = 0f)
        assertEquals(input, output)
    }

    @Test
    fun zeroSpillStrengthPreservesPixel() {
        val input = RgbColor(0.2f, 0.8f, 0.3f)
        assertEquals(input, ChromaKeyMath.suppressSpill(input, 0f, 1f, 0f, 0f))
    }

    @Test
    fun maskContainsItsCenter() {
        assertTrue(MaskMath.contains(0.5f, 0.5f, MaskSettings()))
    }

    @Test
    fun featheredMaskHasSoftBoundary() {
        val mask = MaskSettings(width = 0.6f, height = 0.6f, feather = 0.1f)
        assertEquals(1f, MaskMath.coverage(0.5f, 0.5f, mask), 0.0001f)
        assertEquals(0.5f, MaskMath.coverage(0.8f, 0.5f, mask), 0.0001f)
        assertEquals(0f, MaskMath.coverage(0.9f, 0.5f, mask), 0.0001f)
    }

    @Test
    fun invertedMaskReversesCoverage() {
        val mask = MaskSettings(width = 0.6f, height = 0.6f, feather = 0f, invert = true)
        assertEquals(0f, MaskMath.coverage(0.5f, 0.5f, mask), 0.0001f)
        assertEquals(1f, MaskMath.coverage(0.9f, 0.5f, mask), 0.0001f)
    }

    @Test
    fun ellipseMaskRejectsCornerOutsideEllipse() {
        val mask = MaskSettings(shape = MaskSettings.Shape.ELLIPSE, width = 0.6f, height = 0.4f)
        assertTrue(MaskMath.contains(0.5f, 0.5f, mask))
        assertTrue(!MaskMath.contains(0.78f, 0.68f, mask))
    }

    @Test
    fun neutralColorGradePreservesInputWithinTolerance() {
        val input = RgbColor(0.2f, 0.5f, 0.8f)
        val output = ColorGradeMath.apply(input, ColorGradeState())
        assertEquals(input.red, output.red, 0.0001f)
        assertEquals(input.green, output.green, 0.0001f)
        assertEquals(input.blue, output.blue, 0.0001f)
    }

    @Test
    fun trackingSamplesInterpolateBetweenPoints() {
        val data = TrackingData(listOf(
            TrackingSample(0, 0f, 0f, 1f),
            TrackingSample(100, 1f, 0.5f, 0.5f)
        ))
        val sample = TrackingInterpolator.sample(data, 50)!!
        assertEquals(0.5f, sample.centerX, 0.0001f)
        assertEquals(0.25f, sample.centerY, 0.0001f)
    }

    @Test
    fun maskSettingsRoundTripPreservesRotation() {
        val original = MaskEffectSettings(
            shape = MaskShape.ELLIPSE,
            feather = 0.12f,
            inverted = true,
            centerX = 0.4f,
            centerY = 0.6f,
            width = 0.7f,
            height = 0.3f,
            rotationDegrees = 37f
        )
        val restored = MaskEffectSettings.parse(original.encode())!!
        assertEquals(original.normalized(), restored)
    }

    @Test
    fun legacyMaskSettingsDefaultToZeroRotation() {
        val restored = MaskEffectSettings.parse("RECTANGLE|0.08|0|0.5|0.5|0.42|0.42")!!
        assertEquals(0f, restored.rotationDegrees, 0f)
    }

    @Test
    fun maskRotationIsNormalizedIntoOneTurn() {
        val normalized = MaskEffectSettings(rotationDegrees = -30f).normalized()
        assertEquals(330f, normalized.rotationDegrees, 0f)
    }

}
