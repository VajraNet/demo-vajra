package com.vajranet.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NightShelter
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vajranet.data.model.Hospital
import com.vajranet.data.model.ReliefCenter
import com.vajranet.data.model.Shelter
import com.vajranet.ui.theme.BackgroundDark
import com.vajranet.ui.theme.BorderDark
import com.vajranet.ui.theme.PrimaryRed
import com.vajranet.ui.theme.StatusAmber
import com.vajranet.ui.theme.StatusGreen
import com.vajranet.ui.theme.SurfaceDark
import com.vajranet.ui.theme.TextMuted
import com.vajranet.ui.theme.TextPrimary
import com.vajranet.ui.theme.TextSecondary

@Composable
fun InteractiveDisasterMap(
    shelters: List<Shelter>,
    hospitals: List<Hospital>,
    reliefCenters: List<ReliefCenter>,
    isOfflineMapDownloaded: Boolean,
    isDownloading: Boolean,
    downloadProgress: Float,
    onDownloadMapClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMarkerName by remember { mutableStateOf<String?>("Central Municipal Shelter") }
    var selectedMarkerType by remember { mutableStateOf<String?>("SHELTER") }
    var selectedMarkerDetail by remember { mutableStateOf<String?>("Capacity: 190 spots free • Distance: 1.1 km") }

    val infiniteTransition = rememberInfiniteTransition(label = "radar")
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 20f,
        targetValue = 90f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarRadius"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(BackgroundDark)
            .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
    ) {
        // Map Grid Canvas & Pins
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        // Simple hit testing for demo interactive pins
                        val w = size.width
                        val h = size.height
                        when {
                            offset.y < h * 0.4f -> {
                                selectedMarkerName = "Bowring Trauma Centre"
                                selectedMarkerType = "HOSPITAL"
                                selectedMarkerDetail = "ICU Beds: 6 available • Oxygen: Yes • 2.7 km"
                            }
                            offset.x < w * 0.4f -> {
                                selectedMarkerName = "Kanteerava Supply Depot"
                                selectedMarkerType = "RELIEF"
                                selectedMarkerDetail = "Water, Food Rations, Tarpaulins • 0.9 km"
                            }
                            else -> {
                                selectedMarkerName = "Central Municipal High School"
                                selectedMarkerType = "SHELTER"
                                selectedMarkerDetail = "Available Capacity: 190 • Power: Yes • 1.1 km"
                            }
                        }
                    }
                }
        ) {
            val canvasW = size.width
            val canvasH = size.height

            // Grid lines (Tactical Disaster Grid)
            val step = 60f
            var x = 0f
            while (x < canvasW) {
                drawLine(
                    color = Color(0xFF1E2838),
                    start = Offset(x, 0f),
                    end = Offset(x, canvasH),
                    strokeWidth = 1f
                )
                x += step
            }
            var y = 0f
            while (y < canvasH) {
                drawLine(
                    color = Color(0xFF1E2838),
                    start = Offset(0f, y),
                    end = Offset(canvasW, y),
                    strokeWidth = 1f
                )
                y += step
            }

            // Road Vectors
            drawLine(Color(0xFF2B3A4F), Offset(0f, canvasH * 0.35f), Offset(canvasW, canvasH * 0.38f), strokeWidth = 4f)
            drawLine(Color(0xFF2B3A4F), Offset(canvasW * 0.45f, 0f), Offset(canvasW * 0.52f, canvasH), strokeWidth = 4f)
            drawLine(Color(0xFF243346), Offset(0f, canvasH * 0.7f), Offset(canvasW, canvasH * 0.65f), strokeWidth = 3f)

            // User Location Radar Pulse (Center)
            val userPos = Offset(canvasW * 0.5f, canvasH * 0.5f)
            drawCircle(
                color = Color(0xFF38BDF8).copy(alpha = pulseAlpha),
                radius = pulseRadius,
                center = userPos,
                style = Stroke(width = 2f)
            )
            drawCircle(color = Color(0xFF0284C7), radius = 10f, center = userPos)
            drawCircle(color = Color.White, radius = 4f, center = userPos)

            // Shelter Pins (Green)
            drawCircle(Color(0xFF10B981), radius = 9f, center = Offset(canvasW * 0.72f, canvasH * 0.42f))
            drawCircle(Color(0xFF10B981), radius = 9f, center = Offset(canvasW * 0.30f, canvasH * 0.65f))

            // Hospital Pins (Cyan)
            drawCircle(Color(0xFF06B6D4), radius = 9f, center = Offset(canvasW * 0.65f, canvasH * 0.22f))
            drawCircle(Color(0xFF06B6D4), radius = 9f, center = Offset(canvasW * 0.25f, canvasH * 0.38f))

            // Relief Depots (Amber)
            drawCircle(Color(0xFFF59E0B), radius = 9f, center = Offset(canvasW * 0.40f, canvasH * 0.78f))

            // Active SOS Distress Pin (Flashing Red)
            drawCircle(Color(0xFFEF4444).copy(alpha = pulseAlpha), radius = pulseRadius * 0.6f, center = Offset(canvasW * 0.82f, canvasH * 0.30f), style = Stroke(width = 2f))
            drawCircle(Color(0xFFEF4444), radius = 9f, center = Offset(canvasW * 0.82f, canvasH * 0.30f))
        }

        // Top Control Overlay: Offline Download / Status
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceDark.copy(alpha = 0.92f))
                    .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isOfflineMapDownloaded) StatusGreen else StatusAmber)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isOfflineMapDownloaded) "OFFLINE MAP CACHED (28 MB)" else "MAP CACHE PENDING",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (isOfflineMapDownloaded) StatusGreen else StatusAmber
                    )
                }

                if (!isOfflineMapDownloaded && !isDownloading) {
                    Button(
                        onClick = onDownloadMapClick,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryRed),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Download", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (isDownloading) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = PrimaryRed,
                    trackColor = BorderDark
                )
            }
        }

        // Legend Overlay (Top Left)
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceDark.copy(alpha = 0.85f))
                .border(1.dp, BorderDark, RoundedCornerShape(10.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapLegendItem(Color(0xFF38BDF8), "You (GPS)")
            MapLegendItem(Color(0xFF10B981), "Shelters (${shelters.size})")
            MapLegendItem(Color(0xFF06B6D4), "Hospitals (${hospitals.size})")
            MapLegendItem(Color(0xFFF59E0B), "Relief (${reliefCenters.size})")
            MapLegendItem(Color(0xFFEF4444), "Active SOS")
        }

        // Selected Pin Card Overlay (Bottom)
        if (selectedMarkerName != null) {
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val icon = when (selectedMarkerType) {
                            "HOSPITAL" -> Icons.Default.LocalHospital
                            "RELIEF" -> Icons.Default.Widgets
                            else -> Icons.Default.NightShelter
                        }
                        val tint = when (selectedMarkerType) {
                            "HOSPITAL" -> Color(0xFF06B6D4)
                            "RELIEF" -> StatusAmber
                            else -> StatusGreen
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(tint.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column {
                            Text(text = selectedMarkerName!!, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text(text = selectedMarkerDetail ?: "", fontSize = 11.sp, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, fontSize = 10.sp, color = TextPrimary, fontFamily = FontFamily.Monospace)
    }
}
