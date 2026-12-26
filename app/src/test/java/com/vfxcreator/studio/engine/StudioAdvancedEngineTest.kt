package com.vfxcreator.studio.engine

import org.junit.Assert.*
import org.junit.Test

class StudioAdvancedEngineTest {
    @Test fun blendModesRespectOpacityAndBounds() {
        val base = Rgba(0.5f, 0.5f, 0.5f)
        val layer = Rgba(1f, 0f, 0f)
        val result = StudioCompositorMath.blend(base, layer, StudioBlendMode.NORMAL, 0.5f)
        assertEquals(0.75f, result.r, 0.0001f)
        assertEquals(0.25f, result.g, 0.0001f)
    }

    @Test fun colorGradeNeutralIsIdentity() {
        val color = Rgba(0.2f, 0.4f, 0.8f, 0.7f)
        val result = StudioColorGradeMath.apply(color, GradeParameters())
        assertEquals(color.r, result.r, 0.0001f)
        assertEquals(color.g, result.g, 0.0001f)
        assertEquals(color.b, result.b, 0.0001f)
        assertEquals(color.a, result.a, 0.0001f)
    }

    @Test fun transitionProgressHasStableEndpoints() {
        assertEquals(0f, StudioTransitionMath.progress(0, 1000), 0.0001f)
        assertEquals(1f, StudioTransitionMath.progress(1000, 1000), 0.0001f)
    }

    @Test fun trackingInterpolatesBetweenSamples() {
        val result = StudioTrackingMath.interpolate(listOf(
            TrackingPoint(0, 0f, 0f), TrackingPoint(1000, 1f, 0.5f)
        ), 500)!!
        assertEquals(0.5f, result.x, 0.0001f)
        assertEquals(0.25f, result.y, 0.0001f)
    }

    @Test fun renderProfileClampsUnsupportedValues() {
        val result = RenderProfile(width = 9000, height = 200, framesPerSecond = 200).validated()
        assertEquals(3840, result.width)
        assertEquals(320, result.height)
        assertEquals(120, result.framesPerSecond)
    }

    @Test fun particleStepAdvancesAndExpires() {
        val particle = ParticleState(0f, 0f, 1f, 0f, 0f)
        val moved = StudioParticleMath.step(particle, 0.1f, 1f, 2f)!!
        assertTrue(moved.x > 0f)
        assertNull(StudioParticleMath.step(particle.copy(ageSeconds = 1.99f), 0.1f, 0f, 2f))
    }
}
