package com.wavelock

import com.wavelock.radio.EarfcnBandResolver
import com.wavelock.radio.ObservedBandCell
import com.wavelock.radio.WaveScoreCalculator
import com.wavelock.ui.theme.computeNormalizedDensity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveScoreCalculatorTest {

    @Test
    fun cleanBand3AndBand40BeatCongestedBand8DespiteStrongerBand8Rsrp() {
        // Classic Sri Lankan indoor problem: Band 8 has stronger RSRP (-84 dBm)
        // but heavy congestion (RSRQ -16, SINR 1), while Band 3 & Band 40 are
        // slightly lower RSRP (-94..-96 dBm) yet super clean (SINR 16..18, RSRQ -7).
        val congestedB8 = ObservedBandCell(
            bandInfo = EarfcnBandResolver.B8,
            earfcn = 3600, pci = 11, cellId = 1001L, tac = 10,
            rsrpDbm = -84, rsrqDb = -16, sinrDb = 1, isRegistered = true
        )
        val cleanB3 = ObservedBandCell(
            bandInfo = EarfcnBandResolver.B3,
            earfcn = 1650, pci = 22, cellId = 1002L, tac = 10,
            rsrpDbm = -94, rsrqDb = -7, sinrDb = 16, isRegistered = false
        )
        val cleanB40 = ObservedBandCell(
            bandInfo = EarfcnBandResolver.B40,
            earfcn = 38950, pci = 33, cellId = 1003L, tac = 10,
            rsrpDbm = -96, rsrqDb = -6, sinrDb = 18, isRegistered = false
        )

        val ranked = WaveScoreCalculator.rankBands(listOf(congestedB8, cleanB3, cleanB40))
        assertEquals(3, ranked.size)
        assertTrue(ranked[0].cell.bandInfo.code in setOf("B40", "B3"))
        assertEquals("B8", ranked.last().cell.bandInfo.code)
        assertTrue(ranked[0].waveScore > ranked.last().waveScore + 20)
    }

    @Test
    fun usableBand8BeatsBorderlineDeadBand40Indoors() {
        val deadB40 = ObservedBandCell(
            bandInfo = EarfcnBandResolver.B40,
            earfcn = 38950, pci = 33, cellId = 1003L, tac = 10,
            rsrpDbm = -119, rsrqDb = -17, sinrDb = -2, isRegistered = false
        )
        val solidB8 = ObservedBandCell(
            bandInfo = EarfcnBandResolver.B8,
            earfcn = 3600, pci = 11, cellId = 1001L, tac = 10,
            rsrpDbm = -92, rsrqDb = -8, sinrDb = 12, isRegistered = true
        )

        val ranked = WaveScoreCalculator.rankBands(listOf(deadB40, solidB8))
        assertEquals("B8", ranked.first().cell.bandInfo.code)
        assertTrue(ranked.first().waveScore > ranked.last().waveScore + 30)
    }

    @Test
    fun normalizesPhoneDensityAndLocksFontScaleToOne() {
        val zoomed = computeNormalizedDensity(1080, 2340, 3.4f)
        assertEquals(1.0f, zoomed.fontScale, 0.0001f)
        assertTrue(zoomed.density < 3.0f)

        val tablet = computeNormalizedDensity(1600, 2560, 2.0f)
        assertEquals(2.0f, tablet.density, 0.0001f)
        assertEquals(1.0f, tablet.fontScale, 0.0001f)
    }
}
