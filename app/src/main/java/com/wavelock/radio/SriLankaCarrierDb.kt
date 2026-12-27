package com.wavelock.radio

/**
 * Sri Lanka Telecom Operator & Spectrum Database (Dialog, SLT-Mobitel, Hutch, Airtel)
 * with clean international fallback.
 */
enum class SriLankaCarrierId {
    DIALOG,
    MOBITEL,
    HUTCH,
    AIRTEL,
    GENERIC
}

data class CarrierComboPreset(
    val label: String,
    val lteBands: List<Int>,
    val nrBands: List<Int> = emptyList(),
    val description: String
)

data class CarrierProfile(
    val id: SriLankaCarrierId,
    val displayName: String,
    val mccMncCodes: Set<String>,
    val accentHex: Long,
    val lteBands: List<BandInfo>,
    val nrBands: List<BandInfo>,
    val recommendedCombos: List<CarrierComboPreset>
)

object SriLankaCarrierDb {

    val DIALOG = CarrierProfile(
        id = SriLankaCarrierId.DIALOG,
        displayName = "Dialog",
        mccMncCodes = setOf("41302", "413-02"),
        accentHex = 0xFFE91E63,
        lteBands = listOf(
            EarfcnBandResolver.B3,
            EarfcnBandResolver.B1,
            EarfcnBandResolver.B40,
            EarfcnBandResolver.B41,
            EarfcnBandResolver.B8,
            EarfcnBandResolver.B5
        ),
        nrBands = listOf(EarfcnBandResolver.N78, EarfcnBandResolver.N77),
        recommendedCombos = listOf(
            CarrierComboPreset("B3 + B40", listOf(3, 40), description = "Fast 4G+"),
            CarrierComboPreset("B1 + B3", listOf(1, 3), description = "Balanced 4G+"),
            CarrierComboPreset("B3 + B41", listOf(3, 41), description = "High speed")
        )
    )

    val MOBITEL = CarrierProfile(
        id = SriLankaCarrierId.MOBITEL,
        displayName = "SLT-Mobitel",
        mccMncCodes = setOf("41301", "413-01"),
        accentHex = 0xFF00BFA5,
        lteBands = listOf(
            EarfcnBandResolver.B3,
            EarfcnBandResolver.B1,
            EarfcnBandResolver.B40,
            EarfcnBandResolver.B41,
            EarfcnBandResolver.B38,
            EarfcnBandResolver.B8,
            EarfcnBandResolver.B5
        ),
        nrBands = listOf(EarfcnBandResolver.N78),
        recommendedCombos = listOf(
            CarrierComboPreset("B3 + B40", listOf(3, 40), description = "Fast 4G+"),
            CarrierComboPreset("B1 + B3", listOf(1, 3), description = "Balanced 4G+"),
            CarrierComboPreset("B3 + B38", listOf(3, 38), description = "Boost 4G+")
        )
    )

    val HUTCH = CarrierProfile(
        id = SriLankaCarrierId.HUTCH,
        displayName = "Hutch",
        mccMncCodes = setOf("41308", "413-08", "41303", "413-03"),
        accentHex = 0xFFFF6D00,
        lteBands = listOf(
            EarfcnBandResolver.B3,
            EarfcnBandResolver.B1,
            EarfcnBandResolver.B8,
            EarfcnBandResolver.B40
        ),
        nrBands = emptyList(),
        recommendedCombos = listOf(
            CarrierComboPreset("B1 + B3", listOf(1, 3), description = "Fast 4G+"),
            CarrierComboPreset("B3 + B40", listOf(3, 40), description = "Boost 4G+"),
            CarrierComboPreset("B3 + B8", listOf(3, 8), description = "Indoor stable")
        )
    )

    val AIRTEL = CarrierProfile(
        id = SriLankaCarrierId.AIRTEL,
        displayName = "Airtel",
        mccMncCodes = setOf("41305", "413-05"),
        accentHex = 0xFFFF1744,
        lteBands = listOf(
            EarfcnBandResolver.B3,
            EarfcnBandResolver.B1,
            EarfcnBandResolver.B40,
            EarfcnBandResolver.B41,
            EarfcnBandResolver.B8
        ),
        nrBands = emptyList(),
        recommendedCombos = listOf(
            CarrierComboPreset("B1 + B3", listOf(1, 3), description = "Balanced 4G+"),
            CarrierComboPreset("B3 + B40", listOf(3, 40), description = "Fast 4G+")
        )
    )

    val GENERIC = CarrierProfile(
        id = SriLankaCarrierId.GENERIC,
        displayName = "Mobile Carrier",
        mccMncCodes = emptySet(),
        accentHex = 0xFF00D2FF,
        lteBands = listOf(
            EarfcnBandResolver.B3,
            EarfcnBandResolver.B1,
            EarfcnBandResolver.B40,
            EarfcnBandResolver.B41,
            EarfcnBandResolver.B7,
            EarfcnBandResolver.B38,
            EarfcnBandResolver.B8,
            EarfcnBandResolver.B5,
            EarfcnBandResolver.B20,
            EarfcnBandResolver.B28
        ),
        nrBands = listOf(EarfcnBandResolver.N78, EarfcnBandResolver.N41),
        recommendedCombos = listOf(
            CarrierComboPreset("B1 + B3", listOf(1, 3), description = "Balanced 4G+"),
            CarrierComboPreset("B3 + B40", listOf(3, 40), description = "Fast 4G+")
        )
    )

    val sriLankaCarriers = listOf(DIALOG, MOBITEL, HUTCH, AIRTEL)

    fun detect(mccMnc: String?, operatorName: String?): CarrierProfile {
        val normCode = mccMnc?.replace("-", "")?.trim().orEmpty()
        if (normCode.isNotEmpty()) {
            when (normCode) {
                "41302" -> return DIALOG
                "41301" -> return MOBITEL
                "41308", "41303" -> return HUTCH
                "41305" -> return AIRTEL
            }
        }
        val lower = operatorName?.trim()?.lowercase().orEmpty()
        return when {
            lower.contains("dialog") -> DIALOG
            lower.contains("mobitel") || lower.contains("slt") -> MOBITEL
            lower.contains("hutch") || lower.contains("etisalat") -> HUTCH
            lower.contains("airtel") -> AIRTEL
            else -> GENERIC
        }
    }
}
