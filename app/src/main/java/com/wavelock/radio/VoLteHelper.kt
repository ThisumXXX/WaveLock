package com.wavelock.radio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

data class CarrierVoLteGuide(
    val carrierName: String,
    val stepsSummary: String,
    val actionLabel: String? = null,
    val smsNumber: String? = null,
    val smsBody: String? = null,
    val dialCode: String? = null
)

/**
 * Sri Lanka 4-carrier VoLTE call-safety guide (Dialog, SLT-Mobitel, Hutch, Airtel).
 * Helps users verify or activate VoLTE before using strict "4G Only" mode so
 * standard voice calls never get missed.
 */
object VoLteHelper {

    fun guideFor(carrierId: SriLankaCarrierId): CarrierVoLteGuide = when (carrierId) {
        SriLankaCarrierId.DIALOG -> CarrierVoLteGuide(
            carrierName = "Dialog",
            stepsSummary = "Turn ON 'VoLTE calls' in SIM Settings. If VoLTE is not yet active on your Dialog SIM, send SMS 'ACT VOLTE' to 678 (free) or enable via MyDialog.",
            actionLabel = "SMS 'ACT VOLTE' to 678",
            smsNumber = "678",
            smsBody = "ACT VOLTE"
        )

        SriLankaCarrierId.MOBITEL -> CarrierVoLteGuide(
            carrierName = "SLT-Mobitel",
            stepsSummary = "Turn ON 'VoLTE calls' in SIM Settings. If needed, activate free VoLTE on your Mobitel SIM via #444# or the SelfCare / MyMobitel app.",
            actionLabel = "Open Dialer (#444#)",
            dialCode = "#444#"
        )

        SriLankaCarrierId.HUTCH -> CarrierVoLteGuide(
            carrierName = "Hutch",
            stepsSummary = "Turn ON 'VoLTE calls' in SIM Settings. If not active yet, send SMS 'VOLTE' to 5555 or activate free in the Hutch App.",
            actionLabel = "SMS 'VOLTE' to 5555",
            smsNumber = "5555",
            smsBody = "VOLTE"
        )

        SriLankaCarrierId.AIRTEL -> CarrierVoLteGuide(
            carrierName = "Airtel",
            stepsSummary = "Turn ON 'VoLTE calls' in SIM Settings. For activation help, use MyAirtel or call 121.",
            actionLabel = "Open Dialer (121)",
            dialCode = "121"
        )

        SriLankaCarrierId.GENERIC -> CarrierVoLteGuide(
            carrierName = "Mobile SIM",
            stepsSummary = "Open Mobile Network Settings and turn ON 'VoLTE calls' or '4G Calling' so normal voice calls ring while locked to 4G Only."
        )
    }

    fun openSimSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun launchCarrierAction(context: Context, guide: CarrierVoLteGuide) {
        if (!guide.smsNumber.isNullOrBlank()) {
            runCatching {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${guide.smsNumber}")).apply {
                    if (!guide.smsBody.isNullOrBlank()) putExtra("sms_body", guide.smsBody)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
            return
        }
        if (!guide.dialCode.isNullOrBlank()) {
            runCatching {
                val encoded = Uri.encode(guide.dialCode)
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$encoded")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }
}
