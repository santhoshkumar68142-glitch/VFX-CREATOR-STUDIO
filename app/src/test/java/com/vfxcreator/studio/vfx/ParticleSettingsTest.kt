package com.vfxcreator.studio.vfx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ParticleSettingsTest {
    @Test fun settingsRoundTripAndClamp() {
        val encoded = ParticleSettings(500, 40f, 9000L, 2f, ParticleStyle.SNOW).encode()
        val parsed = ParticleSettings.parse(encoded)
        assertNotNull(parsed)
        assertEquals(180, parsed!!.emissionRate)
        assertEquals(24f, parsed.particleSize, 0.0001f)
        assertEquals(5000L, parsed.lifetimeMs)
        assertEquals(1f, parsed.gravity, 0.0001f)
        assertEquals(ParticleStyle.SNOW, parsed.style)
    }

    @Test fun malformedParticleSettingsAreRejected() {
        assertNull(ParticleSettings.parse("bad|settings"))
    }
}
