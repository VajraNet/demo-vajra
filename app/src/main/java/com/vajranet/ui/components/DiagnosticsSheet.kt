package com.vajranet.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vajranet.data.model.ConnectionState
import com.vajranet.data.model.VictimNetworkStatus
import com.vajranet.ui.theme.PrimaryRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsSheet(
    connectionState: ConnectionState,
    discoveredCount: Int = 0,
    sentCount: Int = 0,
    receivedCount: Int = 0,
    totalBytes: Long = 0L,
    isInternetAvailable: Boolean = false,
    victimNetworkStatus: VictimNetworkStatus = VictimNetworkStatus.NO_CELLULAR_NO_INTERNET,
    batteryPercentage: Int = 100,
    isCharging: Boolean = false,
    isOfflineMapDownloaded: Boolean = false,
    onDismiss: () -> Unit,
    onRescanClick: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = "⚡ MESH DIAGNOSTICS & TELEMETRY",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                letterSpacing = 0.5.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DiagRow("Mesh Strategy", "Nearby Connections P2P_CLUSTER")
                DiagRow("Radio State", connectionState.name)
                DiagRow("Discovered Peers", "$discoveredCount Nodes")
                DiagRow("Gateway Status", if (isInternetAvailable) "Online (Active Gateway)" else "Offline (Pure Mesh)")
                DiagRow("Network Mode", victimNetworkStatus.name)
                DiagRow("Hardware Battery", "$batteryPercentage% ${if (isCharging) "(Charging)" else ""}")
                DiagRow("Offline GIS Map", if (isOfflineMapDownloaded) "Cached Locally" else "Not Cached")
                DiagRow("Packets Sent", sentCount.toString())
                DiagRow("Packets Received", receivedCount.toString())
                DiagRow("Total Transferred", formatBytes(totalBytes))
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    onRescanClick()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryRed)
            ) {
                Text("Close Diagnostics", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes >= 1_000_000 -> String.format("%.2f MB", bytes / 1_000_000.0)
        bytes >= 1_000 -> String.format("%.2f KB", bytes / 1_000.0)
        else -> "$bytes B"
    }
}
