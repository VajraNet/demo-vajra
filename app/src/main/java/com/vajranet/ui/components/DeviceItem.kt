package com.vajranet.ui.components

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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PermDeviceInformation
import androidx.compose.material.icons.filled.SignalCellularConnectedNoInternet0Bar
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vajranet.data.model.NearbyDevice
import com.vajranet.data.model.VictimNetworkStatus
import com.vajranet.ui.theme.PrimaryRed
import com.vajranet.ui.theme.StatusAmber
import com.vajranet.ui.theme.StatusGreen

@Composable
fun DeviceItem(
    device: NearbyDevice,
    onConnectClick: (NearbyDevice) -> Unit,
    onOpenChatClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val (netColor, netLabel, netIcon) = when (device.networkStatus) {
        VictimNetworkStatus.INTERNET_CONNECTED -> Triple(StatusGreen, "Internet Gateway", Icons.Default.Language)
        VictimNetworkStatus.CELLULAR_NO_INTERNET -> Triple(StatusAmber, "Cellular (No Internet)", Icons.Default.SignalCellularConnectedNoInternet0Bar)
        VictimNetworkStatus.NO_CELLULAR_NO_INTERNET -> Triple(PrimaryRed, "Offline Mesh", Icons.Default.WifiOff)
    }

    val batColor = when {
        device.batteryPercentage <= 20 -> PrimaryRed
        device.batteryPercentage <= 50 -> StatusAmber
        else -> StatusGreen
    }

    CardContainer(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PermDeviceInformation,
                            contentDescription = null,
                            tint = if (device.isConnected) StatusGreen else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Text(
                            text = device.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (device.isConnected) "Linked Peer • Ready to Chat" else if (device.isConnecting) "Handshaking..." else "Discovered Mesh Peer",
                            fontSize = 12.sp,
                            fontWeight = if (device.isConnected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (device.isConnected) StatusGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                when {
                    device.isConnected -> {
                        Button(
                            onClick = onOpenChatClick,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = StatusGreen),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Chat Now", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                    device.isConnecting -> {
                        Button(
                            onClick = { },
                            enabled = false,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.height(36.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = MaterialTheme.colorScheme.onSurface,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Pairing...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    else -> {
                        Button(
                            onClick = { onConnectClick(device) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryRed),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Connect", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Peer Device Triage Info (Battery + Network state)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(netIcon, contentDescription = null, tint = netColor, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(netLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = netColor)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.BatteryFull, contentDescription = null, tint = batColor, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("${device.batteryPercentage}%", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun CardContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
    ) {
        content()
    }
}
