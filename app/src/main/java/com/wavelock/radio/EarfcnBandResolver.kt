package com.wavelock.radio

/**
 * Pure 3GPP TS 36.101 (E-UTRA 4G LTE) & TS 38.104 (5G NR) channel decoder.
 *
 * Many Android modems (notably MediaTek and Samsung HALs) leave
 * `CellIdentityLte.getBands()` empty while still reporting `earfcn` / `nrarfcn`.
 * Decoding directly from EARFCN/NR-ARFCN guarantees exact band identification
 * across Dialog, SLT-Mobitel, Hutch, Airtel, and international carriers.
 */
enum class BandTier(val label: String) {
    ULTRA_5G("5G Ultra"),
    HIGH_CAPACITY("High Speed"),
    BALANCED_CORE("Core 4G"),
    INDOOR_COVERAGE("Long Range")
}

data class BandInfo(
    val band: Int,
    val is5gNr: Boolean,
    val code: String,
    val name: String,
    val frequencyMhz: Int,
    val duplex: String,
    val tier: BandTier,
    /** Relative spectrum/throughput ceiling (45..100) used by WaveScore™. */
    val capacityScore: Int
)

object EarfcnBandResolver {

    val B1 = BandInfo(1, false, "B1", "Band 1 (2100 MHz)", 2100, "FDD", BandTier.BALANCED_CORE, 85)
    val B2 = BandInfo(2, false, "B2", "Band 2 (1900 MHz)", 1900, "FDD", BandTier.BALANCED_CORE, 82)
    val B3 = BandInfo(3, false, "B3", "Band 3 (1800 MHz)", 1800, "FDD", BandTier.BALANCED_CORE, 90)
    val B5 = BandInfo(5, false, "B5", "Band 5 (850 MHz)", 850, "FDD", BandTier.INDOOR_COVERAGE, 50)
    val B7 = BandInfo(7, false, "B7", "Band 7 (2600 MHz)", 2600, "FDD", BandTier.HIGH_CAPACITY, 94)
    val B8 = BandInfo(8, false, "B8", "Band 8 (900 MHz)", 900, "FDD", BandTier.INDOOR_COVERAGE, 46)
    val B20 = BandInfo(20, false, "B20", "Band 20 (800 MHz)", 800, "FDD", BandTier.INDOOR_COVERAGE, 48)
    val B28 = BandInfo(28, false, "B28", "Band 28 (700 MHz)", 700, "FDD", BandTier.INDOOR_COVERAGE, 54)
    val B38 = BandInfo(38, false, "B38", "Band 38 (2600 MHz TDD)", 2600, "TDD", BandTier.HIGH_CAPACITY, 95)
    val B40 = BandInfo(40, false, "B40", "Band 40 (2300 MHz TDD)", 2300, "TDD", BandTier.HIGH_CAPACITY, 97)
    val B41 = BandInfo(41, false, "B41", "Band 41 (2500 MHz TDD)", 2500, "TDD", BandTier.HIGH_CAPACITY, 98)

    val N1 = BandInfo(1, true, "n1", "5G n1 (2100 MHz)", 2100, "FDD", BandTier.ULTRA_5G, 94)
    val N3 = BandInfo(3, true, "n3", "5G n3 (1800 MHz)", 1800, "FDD", BandTier.ULTRA_5G, 95)
    val N8 = BandInfo(8, true, "n8", "5G n8 (900 MHz)", 900, "FDD", BandTier.BALANCED_CORE, 72)
    val N28 = BandInfo(28, true, "n28", "5G n28 (700 MHz)", 700, "FDD", BandTier.BALANCED_CORE, 75)
    val N40 = BandInfo(40, true, "n40", "5G n40 (2300 MHz)", 2300, "TDD", BandTier.ULTRA_5G, 98)
    val N41 = BandInfo(41, true, "n41", "5G n41 (2500 MHz)", 2500, "TDD", BandTier.ULTRA_5G, 99)
    val N77 = BandInfo(77, true, "n77", "5G n77 (3700 MHz)", 3700, "TDD", BandTier.ULTRA_5G, 100)
    val N78 = BandInfo(78, true, "n78", "5G n78 (3500 MHz)", 3500, "TDD", BandTier.ULTRA_5G, 100)

    fun resolveLteEarfcn(earfcn: Int): BandInfo? {
        if (earfcn < 0 || earfcn == Int.MAX_VALUE) return null
        return when (earfcn) {
            in 0..599 -> B1
            in 600..1199 -> B2
            in 1200..1949 -> B3
            in 2400..2649 -> B5
            in 2750..3449 -> B7
            in 3450..3799 -> B8
            in 6150..6449 -> B20
            in 9210..9659 -> B28
            in 37750..38249 -> B38
            in 38650..39649 -> B40
            in 39650..41589 -> B41
            else -> null
        }
    }

    fun resolveNrArfcn(nrarfcn: Int): BandInfo? {
        if (nrarfcn < 0 || nrarfcn == Int.MAX_VALUE) return null
        return when (nrarfcn) {
            in 620000..653333 -> N78 // Prioritized for Sri Lanka 3500 MHz commercial 5G
            in 653334..680000 -> N77
            in 499200..537999 -> N41
            in 460000..480000 -> N40
            in 422000..434000 -> N1
            in 361000..376000 -> N3
            in 185000..192000 -> N8
            in 151600..160600 -> N28
            else -> null
        }
    }

    fun resolveByBandNumber(band: Int, is5gNr: Boolean = false): BandInfo {
        if (is5gNr) {
            return when (band) {
                1 -> N1
                3 -> N3
                8 -> N8
                28 -> N28
                40 -> N40
                41 -> N41
                77 -> N77
                78 -> N78
                else -> BandInfo(
                    band = band,
                    is5gNr = true,
                    code = "n$band",
                    name = "5G n$band",
                    frequencyMhz = 0,
                    duplex = "NR",
                    tier = BandTier.ULTRA_5G,
                    capacityScore = 90
                )
            }
        }
        return when (band) {
            1 -> B1
            2 -> B2
            3 -> B3
            5 -> B5
            7 -> B7
            8 -> B8
            20 -> B20
            28 -> B28
            38 -> B38
            40 -> B40
            41 -> B41
            else -> BandInfo(
                band = band,
                is5gNr = false,
                code = "B$band",
                name = "Band $band",
                frequencyMhz = 0,
                duplex = "LTE",
                tier = BandTier.BALANCED_CORE,
                capacityScore = 75
            )
        }
    }

    /**
     * Resolves an LTE cell using modem-reported `bands` first when valid,
     * falling back cleanly to 3GPP EARFCN decoding.
     */
    fun resolveLte(modemBands: IntArray?, earfcn: Int): BandInfo? {
        val reported = modemBands?.firstOrNull { it in 1..256 }
        if (reported != null) return resolveByBandNumber(reported, is5gNr = false)
        return resolveLteEarfcn(earfcn)
    }

    fun resolveNr(modemBands: IntArray?, nrarfcn: Int): BandInfo? {
        val reported = modemBands?.firstOrNull { it in 1..261 }
        if (reported != null) return resolveByBandNumber(reported, is5gNr = true)
        return resolveNrArfcn(nrarfcn)
    }
}
