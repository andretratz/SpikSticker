package com.spiksticker.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    private fun sound(source: String, license: String = "unknown") =
        Sound("1", "t", source, "https://x/p", "https://x/a.mp3", license = license)

    @Test fun semAnunciosLiberaTudo() {
        val p = SourcePolicy(commercialUse = false)
        assertTrue(p.allows(sound(SourcePolicy.FREESOUND)))
        assertTrue(p.allows(sound(SourcePolicy.OPENVERSE, "by-nc")))
        assertEquals("all", p.queryFlag)
    }

    @Test fun comAnunciosTiraFreesoundENaoComercial() {
        val p = SourcePolicy(commercialUse = true)
        assertFalse(p.allows(sound(SourcePolicy.FREESOUND, "cc0")))
        assertFalse(p.allows(sound(SourcePolicy.OPENVERSE, "by-nc")))
        assertTrue(p.allows(sound(SourcePolicy.OPENVERSE, "cc0")))
        assertTrue(p.allows(sound(SourcePolicy.MYINSTANTS)))
        assertEquals("commercial", p.queryFlag)
    }

    @Test fun clampInverteEGaranteMinimo() {
        assertEquals(Trim.Range(1000, 3000), Trim.clamp(3000, 1000, 10_000))
        assertEquals(Trim.Range(9700, 10_000), Trim.clamp(9900, 9950, 10_000))
        assertEquals(Trim.Range(0, 300), Trim.clamp(-50, 100, 10_000))
    }

    @Test fun inicialAte5s() {
        assertEquals(Trim.Range(0, 5000), Trim.initial(12_000))
        assertEquals(Trim.Range(0, 2000), Trim.initial(2000))
        assertTrue(Trim.Range(0, 6000).overRecommended)
    }

    @Test fun fitMantemProporcao() {
        assertEquals(512 to 256, StickerSpec.fit(1000, 500))
        assertEquals(256 to 512, StickerSpec.fit(500, 1000))
        assertEquals(512 to 512, StickerSpec.fit(10, 10))
    }
}
