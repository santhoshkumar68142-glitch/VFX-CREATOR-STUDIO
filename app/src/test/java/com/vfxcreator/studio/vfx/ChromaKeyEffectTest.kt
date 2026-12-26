package com.vfxcreator.studio.vfx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ChromaKeyEffectTest {
    @Test fun settingsRoundTripAndClamp() {
        val encoded = ChromaKeyEffect(threshold = 1.5f, softness = -1f, spillSuppression = 2f).encodeSettings()
        val parsed = ChromaKeyEffect.parseSettings(encoded)
        assertNotNull(parsed)
        assertEquals(0.999f, parsed!!.threshold, 0.0001f)
        assertEquals(0f, parsed.softness, 0.0001f)
        assertEquals(1f, parsed.spillSuppression, 0.0001f)
    }

    @Test fun invalidSettingsAreRejected() {
        assertNull(ChromaKeyEffect.parseSettings("green|soft|spill"))
    }
}
