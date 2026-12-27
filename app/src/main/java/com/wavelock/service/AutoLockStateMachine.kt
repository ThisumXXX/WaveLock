package com.wavelock.service

import com.wavelock.radio.BandInfo
import com.wavelock.radio.RankedBandCandidate

/**
 * Deterministic finite-state machine driving WaveLock's Smart Auto-Lock &
 * Travel Watchdog:
 *
 *  - **Stationary Anti-Ping-Pong Hysteresis:** Once locked onto a strong band,
 *    refuses to bounce on noisy 1-tick fluctuations; only switches when a rival
 *    band beats the locked band by `>= 12` WaveScore points for `2` consecutive
 *    checks (`>= 10 s` apart), or when the locked band degrades below usable
 *    thresholds (`RSRP <= -114 dBm` or `WaveScore < 30`) for `2` consecutive
 *    checks (`>= 8 s`).
 *  - **4-Second Emergency No-Service Recovery:** While travelling into an area
 *    where the locked band does not exist (`inService == false` for `>= 4 s`),
 *    immediately emits [Action.EmergencyUnlockAndRescan], holds all bands
 *    unlocked for a `5 s` full carrier sweep, and automatically locks onto the
 *    new location's winning band!
 */
class AutoLockStateMachine(
    private val minInitialScore: Int = 38,
    private val minUsableRsrpDbm: Int = -114,
    private val rivalAdvantagePoints: Int = 12,
    private val rivalConfirmTicks: Int = 2,
    private val rivalMinIntervalMs: Long = 10_000L,
    private val degradedScoreThreshold: Int = 30,
    private val degradedConfirmMs: Long = 8_000L,
    private val noServiceEmergencyMs: Long = 4_000L,
    private val recoverySweepHoldMs: Long = 5_000L
) {

    enum class State {
        UNLOCKED,
        SCANNING,
        LOCKED,
        RECOVERING_NO_SERVICE
    }

    sealed class Action {
        data object None : Action()
        data class LockBand(val band: BandInfo, val reason: String) : Action()
        data class EmergencyUnlockAndRescan(val reason: String) : Action()
    }

    data class Decision(
        val state: State,
        val lockedBand: BandInfo?,
        val action: Action
    )

    private var state: State = State.UNLOCKED
    private var lockedBand: BandInfo? = null
    private var outOfServiceSinceMs: Long = 0L
    private var recoveryStartedAtMs: Long = 0L
    private var degradedSinceMs: Long = 0L
    private var degradedTicks: Int = 0
    private var rivalBandCode: String? = null
    private var rivalFirstSeenAtMs: Long = 0L
    private var rivalTicks: Int = 0

    @Synchronized
    fun currentState(): State = state

    @Synchronized
    fun currentLockedBand(): BandInfo? = lockedBand

    @Synchronized
    fun startAutoPilot() {
        state = State.SCANNING
        lockedBand = null
        clearTimers()
    }

    @Synchronized
    fun stopAndUnlock(): Decision {
        state = State.UNLOCKED
        lockedBand = null
        clearTimers()
        return Decision(State.UNLOCKED, null, Action.None)
    }

    @Synchronized
    fun triggerManualRescan(nowMs: Long): Decision {
        state = State.RECOVERING_NO_SERVICE
        lockedBand = null
        clearTimers()
        recoveryStartedAtMs = nowMs
        return Decision(
            state = State.RECOVERING_NO_SERVICE,
            lockedBand = null,
            action = Action.EmergencyUnlockAndRescan("Manual full-band sweep triggered")
        )
    }

    @Synchronized
    fun onTick(
        nowMs: Long,
        inService: Boolean,
        currentBand: BandInfo?,
        currentRsrpDbm: Int?,
        currentScore: Int?,
        rankedCandidates: List<RankedBandCandidate>
    ): Decision {
        if (state == State.UNLOCKED) {
            return Decision(State.UNLOCKED, null, Action.None)
        }

        // 1. Recovery sweep phase: hold unlocked for recoverySweepHoldMs so the
        //    modem registers all nearby bands at the new tower before re-locking.
        if (state == State.RECOVERING_NO_SERVICE) {
            if (nowMs - recoveryStartedAtMs < recoverySweepHoldMs) {
                return Decision(State.RECOVERING_NO_SERVICE, null, Action.None)
            }
            state = State.SCANNING
        }

        // 2. Initial / post-recovery scanning: pick the best usable band.
        if (state == State.SCANNING) {
            if (!inService || rankedCandidates.isEmpty()) {
                return Decision(State.SCANNING, null, Action.None)
            }
            val winner = rankedCandidates.firstOrNull {
                it.waveScore >= minInitialScore && it.cell.rsrpDbm >= minUsableRsrpDbm
            } ?: rankedCandidates.firstOrNull { it.cell.rsrpDbm >= minUsableRsrpDbm }

            if (winner != null) {
                lockedBand = winner.cell.bandInfo
                state = State.LOCKED
                clearTimers()
                return Decision(
                    state = State.LOCKED,
                    lockedBand = lockedBand,
                    action = Action.LockBand(
                        band = winner.cell.bandInfo,
                        reason = "Auto-locked best band ${winner.cell.bandInfo.code} (WaveScore ${winner.waveScore})"
                    )
                )
            }
            return Decision(State.SCANNING, null, Action.None)
        }

        // 3. LOCKED state: enforce 4-second No-Service travel watchdog first!
        val activeLocked = lockedBand
        if (!inService) {
            if (outOfServiceSinceMs == 0L) {
                outOfServiceSinceMs = nowMs
            } else if (nowMs - outOfServiceSinceMs >= noServiceEmergencyMs) {
                state = State.RECOVERING_NO_SERVICE
                lockedBand = null
                clearTimers()
                recoveryStartedAtMs = nowMs
                return Decision(
                    state = State.RECOVERING_NO_SERVICE,
                    lockedBand = null,
                    action = Action.EmergencyUnlockAndRescan(
                        "No service for ${(noServiceEmergencyMs / 1000L)}s — auto-unlocking all bands to find new tower"
                    )
                )
            }
            return Decision(State.LOCKED, activeLocked, Action.None)
        }
        outOfServiceSinceMs = 0L

        // 4. Degraded locked-band handover (weak signal while moving indoors or travelling)
        val isDegraded = (currentRsrpDbm != null && currentRsrpDbm <= minUsableRsrpDbm) ||
            (currentScore != null && currentScore < degradedScoreThreshold)
        if (isDegraded) {
            if (degradedSinceMs == 0L) {
                degradedSinceMs = nowMs
                degradedTicks = 1
            } else {
                degradedTicks++
                if (degradedTicks >= 2 && nowMs - degradedSinceMs >= degradedConfirmMs) {
                    val better = rankedCandidates.firstOrNull {
                        it.cell.bandInfo.code != activeLocked?.code &&
                            it.cell.rsrpDbm > minUsableRsrpDbm &&
                            it.waveScore >= (currentScore ?: 0) + 6
                    }
                    if (better != null) {
                        lockedBand = better.cell.bandInfo
                        clearTimers()
                        return Decision(
                            state = State.LOCKED,
                            lockedBand = lockedBand,
                            action = Action.LockBand(
                                band = better.cell.bandInfo,
                                reason = "Signal weakened on ${activeLocked?.code ?: "current"} — switched to ${better.cell.bandInfo.code}"
                            )
                        )
                    } else {
                        // No visible neighbor yet because modem is restricted to the locked band -> unlock & sweep!
                        state = State.RECOVERING_NO_SERVICE
                        lockedBand = null
                        clearTimers()
                        recoveryStartedAtMs = nowMs
                        return Decision(
                            state = State.RECOVERING_NO_SERVICE,
                            lockedBand = null,
                            action = Action.EmergencyUnlockAndRescan(
                                "Weak signal (${currentRsrpDbm ?: -120} dBm) — sweeping all bands for stronger tower"
                            )
                        )
                    }
                }
            }
        } else {
            degradedSinceMs = 0L
            degradedTicks = 0
        }

        // 5. Rival band hysteresis (switch only if another band is decisively stronger)
        val top = rankedCandidates.firstOrNull()
        val lockedCode = activeLocked?.code ?: currentBand?.code
        val baseScore = currentScore
            ?: rankedCandidates.firstOrNull { it.cell.bandInfo.code == lockedCode }?.waveScore
            ?: 50

        if (top != null &&
            lockedCode != null &&
            top.cell.bandInfo.code != lockedCode &&
            top.cell.rsrpDbm > minUsableRsrpDbm &&
            top.waveScore >= baseScore + rivalAdvantagePoints
        ) {
            if (rivalBandCode != top.cell.bandInfo.code) {
                rivalBandCode = top.cell.bandInfo.code
                rivalFirstSeenAtMs = nowMs
                rivalTicks = 1
            } else {
                rivalTicks++
                if (rivalTicks >= rivalConfirmTicks && nowMs - rivalFirstSeenAtMs >= rivalMinIntervalMs) {
                    lockedBand = top.cell.bandInfo
                    clearTimers()
                    return Decision(
                        state = State.LOCKED,
                        lockedBand = lockedBand,
                        action = Action.LockBand(
                            band = top.cell.bandInfo,
                            reason = "Faster band detected: ${top.cell.bandInfo.code} (Score ${top.waveScore} vs $baseScore)"
                        )
                    )
                }
            }
        } else {
            rivalBandCode = null
            rivalFirstSeenAtMs = 0L
            rivalTicks = 0
        }

        return Decision(State.LOCKED, activeLocked, Action.None)
    }

    private fun clearTimers() {
        outOfServiceSinceMs = 0L
        degradedSinceMs = 0L
        degradedTicks = 0
        rivalBandCode = null
        rivalFirstSeenAtMs = 0L
        rivalTicks = 0
    }
}
