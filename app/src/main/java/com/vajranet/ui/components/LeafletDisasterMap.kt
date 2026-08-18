package com.vajranet.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NightShelter
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.vajranet.data.model.Hospital
import com.vajranet.data.model.ReliefCenter
import com.vajranet.data.model.Shelter
import com.vajranet.ui.theme.BackgroundDark
import com.vajranet.ui.theme.BorderDark
import com.vajranet.ui.theme.PrimaryRed
import com.vajranet.ui.theme.StatusAmber
import com.vajranet.ui.theme.StatusGreen
import com.vajranet.ui.theme.SurfaceDark
import com.vajranet.ui.theme.SurfaceVariantDark
import com.vajranet.ui.theme.TextMuted
import com.vajranet.ui.theme.TextPrimary
import com.vajranet.ui.theme.TextSecondary

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LeafletDisasterMap(
    userLat: Double,
    userLon: Double,
    shelters: List<Shelter>,
    hospitals: List<Hospital>,
    reliefCenters: List<ReliefCenter>,
    isOfflineMapDownloaded: Boolean,
    isDownloading: Boolean,
    downloadProgress: Float,
    onDownloadMapClick: () -> Unit,
    onDialPhone: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var selectedItemName by remember { mutableStateOf<String?>(null) }
    var selectedItemType by remember { mutableStateOf<String?>(null) }
    var selectedItemDetails by remember { mutableStateOf<String?>(null) }
    var selectedItemPhone by remember { mutableStateOf<String?>(null) }
    var selectedItemLat by remember { mutableStateOf(userLat) }
    var selectedItemLon by remember { mutableStateOf(userLon) }

    val jsInterface = remember {
        object {
            @JavascriptInterface
            fun onMarkerSelected(title: String, type: String, details: String, phone: String, lat: Double, lon: Double) {
                selectedItemName = title
                selectedItemType = type
                selectedItemDetails = details
                selectedItemPhone = phone
                selectedItemLat = lat
                selectedItemLon = lon
            }
        }
    }

    // Generate HTML with Carto Voyager Street Grid Tiles
    val htmlContent = remember(userLat, userLon, shelters.size, hospitals.size, reliefCenters.size) {
        generateLeafletHtml(userLat, userLon, shelters, hospitals, reliefCenters)
    }

    LaunchedEffect(htmlContent) {
        webViewRef?.loadDataWithBaseURL("https://cartocdn.com", htmlContent, "text/html", "UTF-8", null)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        allowFileAccess = true
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        setSupportZoom(true)
                        builtInZoomControls = false
                        userAgentString = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36 VajraNet/2.0"
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {}
                    addJavascriptInterface(jsInterface, "AndroidBridge")
                    loadDataWithBaseURL("https://cartocdn.com", htmlContent, "text/html", "UTF-8", null)
                    webViewRef = this
                }
            },
            update = { wv ->
                webViewRef = wv
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top Control Bar: Offline Map Status & Download
        Card(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark.copy(alpha = 0.94f))
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isOfflineMapDownloaded) StatusGreen else StatusAmber)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isOfflineMapDownloaded) "OFFLINE STREET MAP READY" else "LIVE STREET MAP",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.SansSerif,
                                color = if (isOfflineMapDownloaded) StatusGreen else StatusAmber
                            )
                        }
                        Text(
                            text = "GPS: ${String.format("%.4f", userLat)}, ${String.format("%.4f", userLon)}",
                            fontSize = 10.sp,
                            fontFamily = FontFamily.SansSerif,
                            color = TextSecondary
                        )
                    }

                    if (!isOfflineMapDownloaded && !isDownloading) {
                        Button(
                            onClick = onDownloadMapClick,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(30.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryRed)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Download Area", fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif)
                        }
                    } else if (isDownloading) {
                        Text(
                            text = "Downloading ${(downloadProgress * 100).toInt()}%...",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.SansSerif,
                            color = PrimaryRed
                        )
                    }
                }

                if (isDownloading) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = PrimaryRed,
                        trackColor = BorderDark
                    )
                }
            }
        }

        // Floating Recenter to User Location GPS Button
        FloatingActionButton(
            onClick = {
                webViewRef?.evaluateJavascript("recenterMap($userLat, $userLon);", null)
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = if (selectedItemName != null) 140.dp else 16.dp)
                .size(42.dp),
            containerColor = SurfaceDark,
            contentColor = TextPrimary,
            shape = CircleShape
        ) {
            Icon(Icons.Default.MyLocation, contentDescription = "Recenter", tint = PrimaryRed, modifier = Modifier.size(20.dp))
        }

        // Selected Pin Details Bottom Card
        if (selectedItemName != null) {
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(10.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val icon = when (selectedItemType) {
                                "HOSPITAL" -> Icons.Default.LocalHospital
                                "RELIEF" -> Icons.Default.Widgets
                                else -> Icons.Default.NightShelter
                            }
                            val tint = when (selectedItemType) {
                                "HOSPITAL" -> Color(0xFF06B6D4)
                                "RELIEF" -> StatusAmber
                                else -> StatusGreen
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(tint.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column {
                                Text(text = selectedItemName!!, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif, color = TextPrimary)
                                Text(text = selectedItemDetails ?: "", fontSize = 10.5.sp, fontFamily = FontFamily.SansSerif, color = TextSecondary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                val uri = Uri.parse("google.navigation:q=$selectedItemLat,$selectedItemLon")
                                val mapIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                                    setPackage("com.google.android.apps.maps")
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                try {
                                    context.startActivity(mapIntent)
                                } catch (e: Exception) {
                                    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=$selectedItemLat,$selectedItemLon"))
                                    context.startActivity(webIntent)
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Navigate", fontSize = 10.5.sp, fontFamily = FontFamily.SansSerif)
                        }

                        if (!selectedItemPhone.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onDialPhone(selectedItemPhone!!) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(32.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusGreen)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Call", fontWeight = FontWeight.Bold, fontSize = 10.5.sp, fontFamily = FontFamily.SansSerif)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun generateLeafletHtml(
    userLat: Double,
    userLon: Double,
    shelters: List<Shelter>,
    hospitals: List<Hospital>,
    reliefCenters: List<ReliefCenter>
): String {
    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="utf-8" />
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
            <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
            <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
            <style>
                html, body, #map { height: 100%; width: 100%; margin: 0; padding: 0; background: #E2E8F0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
                .leaflet-container { background: #E2E8F0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
                .user-marker {
                    width: 18px; height: 18px; background: #0284C7; border: 3px solid #FFFFFF;
                    border-radius: 50%; box-shadow: 0 0 12px #38BDF8;
                }
                .pulse-ring {
                    width: 38px; height: 38px; border-radius: 50%; border: 2px solid #38BDF8;
                    position: absolute; top: -10px; left: -10px; animation: pulse 2s infinite;
                }
                @keyframes pulse {
                    0% { transform: scale(0.5); opacity: 1; }
                    100% { transform: scale(1.6); opacity: 0; }
                }
                .shelter-icon { background: #10B981; border: 2px solid #FFFFFF; border-radius: 50%; width: 16px; height: 16px; box-shadow: 0 2px 6px rgba(0,0,0,0.3); }
                .hospital-icon { background: #06B6D4; border: 2px solid #FFFFFF; border-radius: 50%; width: 16px; height: 16px; box-shadow: 0 2px 6px rgba(0,0,0,0.3); }
                .relief-icon { background: #F59E0B; border: 2px solid #FFFFFF; border-radius: 50%; width: 16px; height: 16px; box-shadow: 0 2px 6px rgba(0,0,0,0.3); }
            </style>
        </head>
        <body>
            <div id="map"></div>
            <script>
                var map = L.map('map', { zoomControl: false }).setView([$userLat, $userLon], 14);

                // Carto Voyager High-Resolution Street Grid Tiles (Clean Daytime Street Cartography, No 418 Block)
                L.tileLayer('https://{s}.basemaps.cartocdn.com/rastertiles/voyager/{z}/{x}/{y}{r}.png', {
                    maxZoom: 19,
                    subdomains: 'abcd',
                    attribution: '&copy; OpenStreetMap &copy; CARTO'
                }).addTo(map);

                // User Location Exact GPS Pulse Marker
                var userIcon = L.divIcon({
                    className: 'user-marker-container',
                    html: '<div class="pulse-ring"></div><div class="user-marker"></div>',
                    iconSize: [18, 18],
                    iconAnchor: [9, 9]
                });
                var userMarker = L.marker([$userLat, $userLon], { icon: userIcon }).addTo(map);
                userMarker.bindPopup("<b>📍 Exact GPS Location</b><br>Lat: $userLat, Lon: $userLon");

                function recenterMap(lat, lon) {
                    map.flyTo([lat, lon], 15, { animate: true, duration: 1.2 });
                }

                // Shelters from database
                ${shelters.joinToString("\n") { s ->
                    """
                    (function() {
                        var icon = L.divIcon({ className: 'shelter-icon', iconSize: [16, 16] });
                        var m = L.marker([${s.latitude}, ${s.longitude}], { icon: icon }).addTo(map);
                        m.on('click', function() {
                            if (window.AndroidBridge) {
                                window.AndroidBridge.onMarkerSelected("${s.name}", "SHELTER", "Capacity: ${s.availableCapacity} spots free • ${s.distanceKm} km", "${s.contactPhone}", ${s.latitude}, ${s.longitude});
                            }
                        });
                    })();
                    """.trimIndent()
                }}

                // Hospitals from database
                ${hospitals.joinToString("\n") { h ->
                    """
                    (function() {
                        var icon = L.divIcon({ className: 'hospital-icon', iconSize: [16, 16] });
                        var m = L.marker([${h.latitude}, ${h.longitude}], { icon: icon }).addTo(map);
                        m.on('click', function() {
                            if (window.AndroidBridge) {
                                window.AndroidBridge.onMarkerSelected("${h.name}", "HOSPITAL", "ICU Beds: ${h.availableIcu} free • ${h.distanceKm} km", "${h.phone ?: "+91 80 2670 1150"}", ${h.latitude}, ${h.longitude});
                            }
                        });
                    })();
                    """.trimIndent()
                }}

                // Relief Centers from database
                ${reliefCenters.joinToString("\n") { r ->
                    """
                    (function() {
                        var icon = L.divIcon({ className: 'relief-icon', iconSize: [16, 16] });
                        var m = L.marker([${r.latitude}, ${r.longitude}], { icon: icon }).addTo(map);
                        m.on('click', function() {
                            if (window.AndroidBridge) {
                                window.AndroidBridge.onMarkerSelected("${r.name}", "RELIEF", "${r.suppliesSummary ?: "Food & Water"} • ${r.distanceKm} km", "${r.contactPhone ?: "+91 94444 11223"}", ${r.latitude}, ${r.longitude});
                            }
                        });
                    })();
                    """.trimIndent()
                }}
            </script>
        </body>
        </html>
    """.trimIndent()
}
