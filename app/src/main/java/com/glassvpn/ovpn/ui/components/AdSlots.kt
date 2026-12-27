package com.glassvpn.ovpn.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.glassvpn.ovpn.ads.AdUnitIds
import com.glassvpn.ovpn.ui.theme.LocalGlassPalette
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/**
 * Liquid Glass container wrapping a live Google AdMob Test Banner slot.
 */
@Composable
fun GlassAdMobBannerSlot(
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 20.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "SPONSORED",
                color = palette.textSubtle,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            val currentBannerId = AdUnitIds.BANNER
            androidx.compose.runtime.key(currentBannerId) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    factory = { ctx ->
                        AdView(ctx).apply {
                            setAdSize(AdSize.BANNER)
                            adUnitId = currentBannerId
                            loadAd(AdRequest.Builder().build())
                        }
                    }
                )
            }
        }
    }
}

/**
 * Rewarded Ad Boost card: users watch a test rewarded video to earn
 * +30 min bonus session time and temporarily hide banner ads.
 */
@Composable
fun RewardedBoostCard(
    bonusRemainingFormatted: String,
    isBoostActive: Boolean,
    onWatchRewardAd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onWatchRewardAd),
        cornerRadius = 24.dp,
        strong = isBoostActive,
        withSheen = isBoostActive
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassPill(modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (isBoostActive) palette.statusConnected else Color(0xFFFBBF24),
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.Center)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (isBoostActive) "Ad-Free Boost Active" else "Free +30 Min Boost",
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isBoostActive) {
                            "$bonusRemainingFormatted remaining · Tap to stack +30m"
                        } else {
                            "Watch a short video to hide ads"
                        },
                        color = palette.textMuted,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            GlassPill {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = "Watch Rewarded Ad",
                        tint = palette.statusConnected,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "+30m",
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
