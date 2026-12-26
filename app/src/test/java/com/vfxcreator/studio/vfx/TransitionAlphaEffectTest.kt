package com.vfxcreator.studio.vfx

import org.junit.Assert.assertEquals
import org.junit.Test

class TransitionAlphaEffectTest {
    @Test
    fun incomingTransitionProgressIsClampedAcrossItsTimelineWindow() {
        val effect = TransitionAlphaEffect(
            clipTimelineStartMs = 1_000L,
            transitionStartMs = 1_500L,
            durationMs = 1_000L,
            mode = TransitionAlphaEffect.Mode.CROSS_DISSOLVE,
            incoming = true
        )

        assertEquals(0f, effect.progressAt(0L), 0.0001f)
        assertEquals(0.5f, effect.progressAt(1_000_000L), 0.0001f)
        assertEquals(1f, effect.progressAt(2_000_000L), 0.0001f)
        assertEquals(1f, effect.progressAt(3_000_000L), 0.0001f)
    }

    @Test
    fun outgoingTransitionUsesSameTimelineProgressButOppositeDirectionFlag() {
        val effect = TransitionAlphaEffect(
            clipTimelineStartMs = 0L,
            transitionStartMs = 2_000L,
            durationMs = 1_000L,
            mode = TransitionAlphaEffect.Mode.WIPE_LEFT,
            incoming = false
        )

        assertEquals(0.5f, effect.progressAt(2_500_000L), 0.0001f)
        assertEquals(1f, effect.modeValue(), 0.0001f)
        assertEquals(0f, effect.directionValue(), 0.0001f)
    }

    @Test
    fun zeroDurationTransitionResolvesToItsFinalDirectionState() {
        val incoming = TransitionAlphaEffect(
            clipTimelineStartMs = 0L,
            transitionStartMs = 0L,
            durationMs = 0L,
            mode = TransitionAlphaEffect.Mode.CROSS_DISSOLVE,
            incoming = true
        )
        val outgoing = TransitionAlphaEffect(
            clipTimelineStartMs = 0L,
            transitionStartMs = 0L,
            durationMs = 0L,
            mode = TransitionAlphaEffect.Mode.CROSS_DISSOLVE,
            incoming = false
        )

        assertEquals(1f, incoming.progressAt(0L), 0.0001f)
        assertEquals(0f, outgoing.progressAt(0L), 0.0001f)
    }
}
