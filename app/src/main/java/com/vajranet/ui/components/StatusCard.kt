package com.vajranet.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SignalCellularConnectedNoInternet0Bar
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vajranet.data.model.ConnectionState
import com.vajranet.data.model.NearbyDevice
import com.vajranet.data.model.VictimNetworkStatus
import com.vajranet.ui.theme.PrimaryRed
import com.vajranet.ui.theme.StatusAmber
import com.vajranet.ui.theme.StatusGreen

@Composable
fun StatusCard(
    connectionState: ConnectionState,
    connectedDevice: NearbyDevice?,
    userId: String,
    victimNetworkStatus: VictimNetworkStatus,
    batteryPercentage: Int,
    isCharging: Boolean = false,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    val (statusColor, statusText, statusSubtext) = when (connectionState) {
        ConnectionState.IDLE -> Triple(
            MaterialTheme.colorScheme.onSurfaceVariant,
            "MESH ENGINE STANDBY",
            "Initializing radio mesh channels..."
        )
        ConnectionState.SEARCHING -> Triple(
            StatusAmber,
            "SEARCHING FOR MESH NODES",
            "Broadcasting ID: $userId over radio mesh"
        )
        ConnectionState.DEVICE_FOUND -> Triple(
            StatusAmber,
            "PEERS DETECTED NEARBY",
            "Ready to establish direct peer connection"
        )
        ConnectionState.CONNECTING -> Triple(
            StatusAmber,
            "CONNECTING TO PEER...",
            "Negotiating secure P2P encryption keys"
        )
        ConnectionState.CONNECTED -> Triple(
            StatusGreen,
            "MESH LINK ESTABLISHED",
            "Connected to ${connectedDevice?.name ?: "Remote Peer"}"
        )
        ConnectionState.DISCONNECTED -> Triple(
            MaterialTheme.colorScheme.onSurfaceVariant,
            "DISCONNECTED",
            "Attempting automatic reconnect..."
        )
        ConnectionState.ERROR -> Triple(
            PrimaryRed,
            "RADIO ERROR",
            "Tap to restart Nearby radio engine"
        )
    }

    val (netColor, netLabel, netSubtext, netIcon) = when (victimNetworkStatus) {
        VictimNetworkStatus.INTERNET_CONNECTED -> Quadruple(
            StatusGreen,
            "INTERNET CONNECTED (GATEWAY)",
            "Device has active internet & can sync SOS to cloud",
            Icons.Default.Language
        )
        VictimNetworkStatus.CELLULAR_NO_INTERNET -> Quadruple(
            StatusAmber,
            "CELLULAR (NO INTERNET)",
            "Cellular carrier connected, but data packets cannot reach internet",
            Icons.Default.SignalCellularConnectedNoInternet0Bar
        )
        VictimNetworkStatus.NO_CELLULAR_NO_INTERNET -> Quadruple(
            PrimaryRed,
            "NO CELLULAR & NO INTERNET",
            "Zero cellular reception. Operating purely on offline radio mesh",
            Icons.Default.WifiOff
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            // Header: Radio status + Network pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                            .alpha(if (connectionState == ConnectionState.SEARCHING || connectionState == ConnectionState.CONNECTING) pulseAlpha else 1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = statusText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        letterSpacing = 0.5.sp
                    )
                }

                // Battery Badge
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryFull,
                        contentDescription = null,
                        tint = if (batteryPercentage > 20) StatusGreen else PrimaryRed,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$batteryPercentage%",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Connectivity Status Box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(netColor.copy(alpha = 0.12f))
                    .border(1.dp, netColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = netIcon,
                    contentDescription = null,
                    tint = netColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = netLabel,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = netColor
                    )
                    Text(
                        text = netSubtext,
                        fontSize = 9.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 13.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "User ID: $userId",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
