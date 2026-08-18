package com.vajranet.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.NightShelter
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vajranet.R
import com.vajranet.data.model.ConnectionState
import com.vajranet.data.model.NearbyDevice
import com.vajranet.data.model.VictimNetworkStatus
import com.vajranet.ui.components.StatusCard
import com.vajranet.ui.theme.MessageSosBg
import com.vajranet.ui.theme.PrimaryRed
import com.vajranet.ui.theme.PrimaryRedDark
import com.vajranet.ui.theme.StatusAmber
import com.vajranet.ui.theme.StatusGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    connectionState: ConnectionState,
    connectedDevice: NearbyDevice?,
    userId: String,
    victimNetworkStatus: VictimNetworkStatus,
    batteryPercentage: Int,
    isCharging: Boolean,
    isInternetAvailable: Boolean,
    onDirectSosClick: () -> Unit,
    onDirectSmsClick: () -> Unit,
    onFindSheltersClick: () -> Unit,
    onHospitalsClick: () -> Unit,
    onReliefDepotsClick: () -> Unit,
    onReportHazardClick: () -> Unit,
    onDialEmergencyNumber: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sosGlow")
    val glowScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                windowInsets = TopAppBarDefaults.windowInsets,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.vajranet_logo),
                            contentDescription = "VajraNet Logo",
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                "VAJRANET",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "DISASTER RESPONSE NETWORK",
                                fontSize = 8.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    // Direct SMS Button (Top Right)
                    IconButton(
                        onClick = onDirectSmsClick,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(StatusAmber.copy(alpha = 0.2f))
                            .border(1.dp, StatusAmber.copy(alpha = 0.6f), CircleShape)
                    ) {
                        Icon(
                            painterResource(id = android.R.drawable.stat_notify_chat),
                            contentDescription = "Send Direct SMS",
                            tint = StatusAmber,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Direct SOS Button (Top Right)
                    IconButton(
                        onClick = onDirectSosClick,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(PrimaryRed)
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = "Emergency SOS",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                StatusCard(
                    connectionState = connectionState,
                    connectedDevice = connectedDevice,
                    userId = userId,
                    victimNetworkStatus = victimNetworkStatus,
                    batteryPercentage = batteryPercentage,
                    isCharging = isCharging
                )
            }

            // Center SOS Button
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size((144 * glowScale).dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(PrimaryRed, PrimaryRedDark, MessageSosBg)
                                )
                            )
                            .border(3.dp, PrimaryRed, CircleShape)
                            .clickable { onDirectSosClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "SOS",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "EMERGENCY SOS",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = if (isInternetAvailable) "CLOUD + MESH" else "OFFLINE MESH",
                                fontSize = 9.5.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap to broadcast distress signal across offline mesh & cloud gateway",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }

            // 4 Feature Options Section
            item {
                Text(
                    text = "EMERGENCY SERVICES",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.5.sp
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ServiceActionCard(
                            title = "1. Find Shelters",
                            subtitle = "Verified evacuation points",
                            icon = Icons.Default.NightShelter,
                            color = StatusGreen,
                            modifier = Modifier.weight(1f),
                            onClick = onFindSheltersClick
                        )
                        ServiceActionCard(
                            title = "2. Hospitals & ICU",
                            subtitle = "Bed availability & oxygen",
                            icon = Icons.Default.LocalHospital,
                            color = Color(0xFF06B6D4),
                            modifier = Modifier.weight(1f),
                            onClick = onHospitalsClick
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ServiceActionCard(
                            title = "3. Relief Depots",
                            subtitle = "Drinking water, food, kits",
                            icon = Icons.Default.Widgets,
                            color = StatusAmber,
                            modifier = Modifier.weight(1f),
                            onClick = onReliefDepotsClick
                        )
                        ServiceActionCard(
                            title = "4. Report Hazards",
                            subtitle = "Photo: Floods, fires, roads",
                            icon = Icons.Default.ReportProblem,
                            color = PrimaryRed,
                            modifier = Modifier.weight(1f),
                            onClick = onReportHazardClick
                        )
                    }
                }
            }

            // Emergency Speed Dial
            item {
                Text(
                    text = "ONE-TAP EMERGENCY DIALERS",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.5.sp
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DialButton("112", "National Emergency", Modifier.weight(1f)) { onDialEmergencyNumber("112") }
                        DialButton("1078", "NDRF Rescue Ops", Modifier.weight(1f)) { onDialEmergencyNumber("1078") }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DialButton("1070", "Disaster Control", Modifier.weight(1f)) { onDialEmergencyNumber("1070") }
                        DialButton("102", "Ambulance Wing", Modifier.weight(1f)) { onDialEmergencyNumber("102") }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ServiceActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = color, modifier = Modifier.size(17.dp))
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 13.sp
            )
        }
    }
}

@Composable
private fun DialButton(
    number: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = number,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = StatusGreen
            )
            Text(
                text = label,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.Default.Phone, contentDescription = "Dial", tint = StatusGreen, modifier = Modifier.size(14.dp))
    }
}
