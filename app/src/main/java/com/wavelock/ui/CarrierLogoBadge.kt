package com.wavelock.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wavelock.R
import com.wavelock.radio.SriLankaCarrierId
import com.wavelock.ui.theme.WaveColors

/**
 * Displays the real official Sri Lankan operator logo (Dialog, SLT-Mobitel, Hutch, Airtel)
 * inside a crisp pure-white rounded pill so every brand logo stands out sharply against
 * WaveLock's dark neutral carbon UI.
 */
@Composable
fun CarrierLogoPill(
    carrierId: SriLankaCarrierId,
    fallbackName: String,
    modifier: Modifier = Modifier,
    height: Dp = 26.dp,
    maxWidth: Dp = 88.dp
) {
    val drawableRes = when (carrierId) {
        SriLankaCarrierId.DIALOG -> R.drawable.carrier_logo_dialog
        SriLankaCarrierId.MOBITEL -> R.drawable.carrier_logo_mobitel
        SriLankaCarrierId.HUTCH -> R.drawable.carrier_logo_hutch
        SriLankaCarrierId.AIRTEL -> R.drawable.carrier_logo_airtel
        SriLankaCarrierId.GENERIC -> null
    }

    if (drawableRes != null) {
        val horizontalPad = when (carrierId) {
            SriLankaCarrierId.HUTCH -> 9.dp
            SriLankaCarrierId.AIRTEL -> 8.dp
            else -> 7.dp
        }
        val verticalPad = when (carrierId) {
            SriLankaCarrierId.HUTCH -> 6.dp
            SriLankaCarrierId.MOBITEL -> 4.dp
            else -> 3.dp
        }
        Box(
            modifier = modifier
                .height(height)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .border(0.75.dp, Color(0xFFE4E4E7), RoundedCornerShape(8.dp))
                .padding(horizontal = horizontalPad, vertical = verticalPad),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = fallbackName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(height - verticalPad * 2)
                    .widthIn(max = maxWidth)
            )
        }
    } else {
        Row(
            modifier = modifier
                .height(height)
                .clip(RoundedCornerShape(8.dp))
                .background(WaveColors.CardSurfaceElevated)
                .border(1.dp, WaveColors.CardBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.SimCard,
                contentDescription = null,
                tint = WaveColors.TextSecondary,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = fallbackName,
                color = WaveColors.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
