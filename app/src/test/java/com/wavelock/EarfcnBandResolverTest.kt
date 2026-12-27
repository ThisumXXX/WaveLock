package com.wavelock

import com.wavelock.radio.EarfcnBandResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EarfcnBandResolverTest {

    @Test
    fun decodesAllSriLankanLteAnd5gBandsAccurately() {
        assertEquals("B1", EarfcnBandResolver.resolveLteEarfcn(300)?.code)
        assertEquals(2100, EarfcnBandResolver.resolveLteEarfcn(300)?.frequencyMhz)

        assertEquals("B3", EarfcnBandResolver.resolveLteEarfcn(1650)?.code)
        assertEquals(1800, EarfcnBandResolver.resolveLteEarfcn(1650)?.frequencyMhz)

        assertEquals("B5", EarfcnBandResolver.resolveLteEarfcn(2500)?.code)
        assertEquals("B8", EarfcnBandResolver.resolveLteEarfcn(3600)?.code)
        assertEquals("B38", EarfcnBandResolver.resolveLteEarfcn(38000)?.code)
        assertEquals("B40", EarfcnBandResolver.resolveLteEarfcn(38950)?.code)
        assertEquals(2300, EarfcnBandResolver.resolveLteEarfcn(38950)?.frequencyMhz)
        assertEquals("B41", EarfcnBandResolver.resolveLteEarfcn(40620)?.code)

        // 5G NR n78 (3500 MHz Dialog / Mobitel)
        assertEquals("n78", EarfcnBandResolver.resolveNrArfcn(633332)?.code)
        assertEquals(3500, EarfcnBandResolver.resolveNrArfcn(633332)?.frequencyMhz)

        // Invalid EARFCN rejected cleanly
        assertNull(EarfcnBandResolver.resolveLteEarfcn(Int.MAX_VALUE))
        assertNull(EarfcnBandResolver.resolveLteEarfcn(-1))
    }

    @Test
    fun fallsBackToEarfcnWhenModemReturnsEmptyBandArray() {
        val resolved = EarfcnBandResolver.resolveLte(intArrayOf(), earfcn = 38950)
        assertEquals("B40", resolved?.code)

        val direct = EarfcnBandResolver.resolveLte(intArrayOf(3), earfcn = 3600)
        assertEquals("B3", direct?.code)
    }
}
