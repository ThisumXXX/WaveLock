package com.wavelock

import com.wavelock.radio.EarfcnBandResolver
import com.wavelock.radio.ObservedBandCell
import com.wavelock.radio.RankedBandCandidate
import com.wavelock.service.AutoLockStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoLockStateMachineTest {

    private fun cand(bandCode: String, rsrp: Int, score: Int, registered: Boolean = false): RankedBandCandidate {
        val info = when (bandCode) {
            "B1" -> EarfcnBandResolver.B1
            "B3" -> EarfcnBandResolver.B3
            "B8" -> EarfcnBandResolver.B8
            "B40" -> EarfcnBandResolver.B40
            else -> EarfcnBandResolver.B3
        }
        return RankedBandCandidate(
            cell = ObservedBandCell(
                bandInfo = info, earfcn = 1650, pci = 10, cellId = 100L, tac = 1,
                rsrpDbm = rsrp, rsrqDb = -8, sinrDb = 12, isRegistered = registered
            ),
            waveScore = score,
            qualityLabel = "Fast & Clean",
            note = "Test"
        )
    }

    @Test
    fun locksBestBandHoldsSteadyAgainstMinorNoiseAndSwitchesOnDecisiveUpgrade() {
        val sm = AutoLockStateMachine()
        sm.startAutoPilot()

        val b3 = cand("B3", rsrp = -90, score = 74, registered = true)
        val b8 = cand("B8", rsrp = -85, score = 48)
        val d0 = sm.onTick(0L, true, b3.cell.bandInfo, -90, 74, listOf(b3, b8))
        assertEquals(AutoLockStateMachine.State.LOCKED, d0.state)
        assertTrue(d0.action is AutoLockStateMachine.Action.LockBand)
        assertEquals("B3", (d0.action as AutoLockStateMachine.Action.LockBand).band.code)

        // Small +6 point advantage on B40 must NOT cause ping-pong switching
        val b40Small = cand("B40", rsrp = -92, score = 80)
        val d1 = sm.onTick(12_000L, true, b3.cell.bandInfo, -90, 74, listOf(b40Small, b3))
        assertEquals(AutoLockStateMachine.Action.None, d1.action)

        // Decisive +18 advantage on B40 requires 2 ticks >= 10s apart -> switches cleanly
        val b40Big = cand("B40", rsrp = -84, score = 92)
        val d2 = sm.onTick(20_000L, true, b3.cell.bandInfo, -90, 74, listOf(b40Big, b3))
        assertEquals(AutoLockStateMachine.Action.None, d2.action)
        val d3 = sm.onTick(31_000L, true, b3.cell.bandInfo, -90, 74, listOf(b40Big, b3))
        assertTrue(d3.action is AutoLockStateMachine.Action.LockBand)
        assertEquals("B40", (d3.action as AutoLockStateMachine.Action.LockBand).band.code)
    }

    @Test
    fun travelNoServiceEmergencyUnlocksAfter4sSweeps5sAndRelocksNewTowerBestBand() {
        val sm = AutoLockStateMachine()
        sm.startAutoPilot()

        // Lock Band 40 at home
        val homeB40 = cand("B40", rsrp = -88, score = 86, registered = true)
        sm.onTick(0L, true, homeB40.cell.bandInfo, -88, 86, listOf(homeB40))
        assertEquals("B40", sm.currentLockedBand()?.code)

        // User drives into rural area with no B40 -> Out of Service at t=10s
        val oos1 = sm.onTick(10_000L, false, null, null, null, emptyList())
        assertEquals(AutoLockStateMachine.Action.None, oos1.action) // brief 0s glitch ignored

        // Still Out of Service at t=14.2s (>= 4s!) -> EMERGENCY UNLOCK ALL BANDS!
        val oos2 = sm.onTick(14_200L, false, null, null, null, emptyList())
        assertEquals(AutoLockStateMachine.State.RECOVERING_NO_SERVICE, oos2.state)
        assertTrue(oos2.action is AutoLockStateMachine.Action.EmergencyUnlockAndRescan)

        // Holds unlocked during 5s sweep window (t=17s)
        val ruralB3 = cand("B3", rsrp = -95, score = 72, registered = true)
        val duringSweep = sm.onTick(17_000L, true, ruralB3.cell.bandInfo, -95, 72, listOf(ruralB3))
        assertEquals(AutoLockStateMachine.State.RECOVERING_NO_SERVICE, duringSweep.state)

        // After 5s sweep completes (t=19.5s) -> auto-locks new area's best Band 3!
        val relocked = sm.onTick(19_500L, true, ruralB3.cell.bandInfo, -95, 72, listOf(ruralB3))
        assertEquals(AutoLockStateMachine.State.LOCKED, relocked.state)
        assertTrue(relocked.action is AutoLockStateMachine.Action.LockBand)
        assertEquals("B3", (relocked.action as AutoLockStateMachine.Action.LockBand).band.code)
    }
}
