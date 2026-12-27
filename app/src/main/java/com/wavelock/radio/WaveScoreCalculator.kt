package com.wavelock.radio

import kotlin.math.roundToInt

data class ObservedBandCell(
    val bandInfo: BandInfo,
    val earfcn: Int,
    val pci: Int,
    val cellId: Long,
    val tac: Int,
    val rsrpDbm: Int,
    val rsrqDb: Int?,
    val sinrDb: Int?,
    val isRegistered: Boolean,
    val bandwidthKhz: Int? = null
) {
    /** LTE eNodeB ID (`ci >> 8`) for identifying physical cell towers. */
    val eNodeBId: Long
        get() = if (!bandInfo.is5gNr && cellId > 0L) cellId shr 8 else cellId
}

data class RankedBandCandidate(
    val cell: ObservedBandCell,
    val waveScore: Int,
    val qualityLabel: String,
    val pingMs: Int? = null,
    val note: String
)

/**
 * Pure WaveScore™ engine (0–100) that ranks cellular bands by REAL usable
 * throughput & stability — NOT raw signal bars alone!
 *
 * Raw RSRP favors congested low-frequency bands (Band 8 900 MHz), which is the
 * exact reason phones drop from fast B3/B40 onto slow B8 indoors. WaveScore™
 * weights signal cleanliness (SINR 38%) and cell load (RSRQ 27%) highest, plus
 * reach (RSRP 20%) and spectrum capacity (15%), while protecting against deep-
 * indoor dead zones (heavy drop penalty below -113 dBm).
 */
object WaveScoreCalculator {

    private fun normalize(value: Double, min: Double, max: Double): Double {
        if (max <= min) return 0.0
        return (((value - min) / (max - min)).coerceIn(0.0, 1.0)) * 100.0
    }

    fun scoreCell(cell: ObservedBandCell, pingMs: Int? = null): RankedBandCandidate {
        val rsrp = cell.rsrpDbm.coerceIn(-140, -44)
        val rsrpNorm = normalize(rsrp.toDouble(), -122.0, -72.0)

        val validRsrq = cell.rsrqDb?.takeIf { it in -34..-1 }
        val rsrqNorm = if (validRsrq != null) {
            normalize(validRsrq.toDouble(), -20.0, -3.0)
        } else {
            (rsrpNorm * 0.85).coerceIn(15.0, 85.0)
        }

        val validSinr = cell.sinrDb?.takeIf { it in -20..40 }
        val sinrNorm = if (validSinr != null) {
            normalize(validSinr.toDouble(), -5.0, 25.0)
        } else {
            // Estimate SINR cleanly from RSRQ + RSRP when a neighbor cell omits RSSNR
            (rsrqNorm * 0.65 + rsrpNorm * 0.35).coerceIn(10.0, 88.0)
        }

        val capacityNorm = cell.bandInfo.capacityScore.toDouble().coerceIn(30.0, 100.0)

        var score = (0.38 * sinrNorm) +
            (0.27 * rsrqNorm) +
            (0.20 * rsrpNorm) +
            (0.15 * capacityNorm)

        var note = when (cell.bandInfo.tier) {
            BandTier.ULTRA_5G -> "Ultra-fast 5G capacity"
            BandTier.HIGH_CAPACITY -> "High-speed TDD spectrum"
            BandTier.BALANCED_CORE -> "Balanced core 4G layer"
            BandTier.INDOOR_COVERAGE -> "Long-range indoor layer"
        }

        // Penalize heavily congested low-frequency coverage bands (classic B8 bottleneck)
        if (cell.bandInfo.tier == BandTier.INDOOR_COVERAGE && validRsrq != null && validRsrq <= -14) {
            score -= 16.0
            note = "Low-band congestion detected"
        }

        // Protect against locking a high-frequency band at the edge of dropping out
        if (rsrp <= -114) {
            val dropPenalty = when {
                rsrp <= -120 -> 36.0
                rsrp <= -117 -> 26.0
                else -> 18.0
            }
            score -= dropPenalty
            note = "Borderline weak signal"
        } else if (rsrp <= -110 && (cell.bandInfo.tier == BandTier.HIGH_CAPACITY || cell.bandInfo.tier == BandTier.ULTRA_5G)) {
            score -= 8.0
        }

        // Optional live latency adjustment (penalizes congested towers with >180ms ping)
        if (pingMs != null && pingMs > 0) {
            when {
                pingMs <= 45 -> score += 5.0
                pingMs >= 220 -> {
                    score -= 14.0
                    note = "High tower latency (${pingMs} ms)"
                }
                pingMs >= 130 -> score -= 6.0
            }
        }

        val minScore = if (cell.isRegistered && rsrp in -130..-44) 8 else 0
        val finalScore = score.roundToInt().coerceIn(minScore, 100)
        val quality = when {
            finalScore >= 80 -> "Excellent"
            finalScore >= 62 -> "Good"
            finalScore >= 42 -> "Fair"
            finalScore >= 25 -> "Slow"
            else -> "Weak"
        }

        return RankedBandCandidate(
            cell = cell,
            waveScore = finalScore,
            qualityLabel = quality,
            pingMs = pingMs,
            note = note
        )
    }

    /**
     * Deduplicates cells per band (keeping the strongest tower/sector on each band)
     * and returns bands ranked highest WaveScore first.
     */
    fun rankBands(
        cells: List<ObservedBandCell>,
        pingByBandCode: Map<String, Int> = emptyMap()
    ): List<RankedBandCandidate> {
        if (cells.isEmpty()) return emptyList()
        val scored = cells.map { c -> scoreCell(c, pingByBandCode[c.bandInfo.code]) }
        val bestPerBand = LinkedHashMap<String, RankedBandCandidate>()
        for (cand in scored) {
            val key = cand.cell.bandInfo.code
            val existing = bestPerBand[key]
            if (existing == null ||
                cand.waveScore > existing.waveScore ||
                (cand.waveScore == existing.waveScore && cand.cell.isRegistered && !existing.cell.isRegistered)
            ) {
                bestPerBand[key] = cand
            }
        }
        return bestPerBand.values.sortedWith(
            compareByDescending<RankedBandCandidate> { it.waveScore }
                .thenByDescending { it.cell.isRegistered }
                .thenByDescending { it.cell.rsrpDbm }
        )
    }
}
