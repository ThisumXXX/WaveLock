package com.wavelock

import com.wavelock.radio.SriLankaCarrierDb
import com.wavelock.radio.SriLankaCarrierId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SriLankaCarrierDbTest {

    @Test
    fun detectsAllFourSriLankanOperatorsByMccMncAndName() {
        assertEquals(SriLankaCarrierId.DIALOG, SriLankaCarrierDb.detect("41302", null).id)
        assertEquals(SriLankaCarrierId.DIALOG, SriLankaCarrierDb.detect("413-02", "DIALOG").id)
        assertEquals(SriLankaCarrierId.MOBITEL, SriLankaCarrierDb.detect("41301", null).id)
        assertEquals(SriLankaCarrierId.MOBITEL, SriLankaCarrierDb.detect("", "SLT-Mobitel 4G").id)
        assertEquals(SriLankaCarrierId.HUTCH, SriLankaCarrierDb.detect("41308", null).id)
        assertEquals(SriLankaCarrierId.HUTCH, SriLankaCarrierDb.detect("41303", "Hutch").id)
        assertEquals(SriLankaCarrierId.AIRTEL, SriLankaCarrierDb.detect("41305", null).id)
        assertEquals(SriLankaCarrierId.GENERIC, SriLankaCarrierDb.detect("310260", "T-Mobile").id)
    }

    @Test
    fun carrierBandPalettesIncludeExpectedSriLankaBands() {
        val dialogLte = SriLankaCarrierDb.DIALOG.lteBands.map { it.band }
        assertTrue(dialogLte.containsAll(listOf(1, 3, 8, 40, 41)))
        assertTrue(SriLankaCarrierDb.DIALOG.nrBands.any { it.band == 78 })

        val mobitelLte = SriLankaCarrierDb.MOBITEL.lteBands.map { it.band }
        assertTrue(mobitelLte.containsAll(listOf(1, 3, 8, 38, 40, 41)))

        val hutchLte = SriLankaCarrierDb.HUTCH.lteBands.map { it.band }
        assertTrue(hutchLte.containsAll(listOf(1, 3, 8, 40)))
    }
}
