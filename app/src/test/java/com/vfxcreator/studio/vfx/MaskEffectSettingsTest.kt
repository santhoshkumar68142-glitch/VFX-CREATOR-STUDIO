package com.vfxcreator.studio.vfx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MaskEffectSettingsTest {
    @Test fun settingsRoundTripAndClamp() {
        val encoded = MaskEffectSettings(
            shape = MaskShape.ELLIPSE,
            feather = 2f,
            inverted = true,
            centerX = -1f,
            centerY = 2f,
            width = 0f,
            height = 2f
        ).encode()
        val parsed = MaskEffectSettings.parse(encoded)
        assertNotNull(parsed)
        assertEquals(MaskShape.ELLIPSE, parsed!!.shape)
        assertEquals(0.5f, parsed.feather, 0.0001f)
        assertEquals(true, parsed.inverted)
        assertEquals(0f, parsed.centerX, 0.0001f)
        assertEquals(1f, parsed.centerY, 0.0001f)
        assertEquals(0.05f, parsed.width, 0.0001f)
        assertEquals(1f, parsed.height, 0.0001f)
    }

    @Test fun malformedMaskSettingsAreRejected() {
        assertNull(MaskEffectSettings.parse("not|a|mask"))
    }
}
