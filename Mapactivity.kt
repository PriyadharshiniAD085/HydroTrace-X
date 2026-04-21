package com.example.hydrotracex

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.*

// ── Colors ────────────────────────────────────────────────────────────────────
private val WaterDeep  = Color(0xFF0A1628)
private val WaterMid   = Color(0xFF0D2240)
private val WaterCyan  = Color(0xFF00BCD4)
private val WaterBlue  = Color(0xFF0277BD)
private val AlertRed   = Color(0xFFFF3D57)
private val SafeGreen  = Color(0xFF00E676)
private val TextDim    = Color(0x99FFFFFF)
private val CardBorder = Color(0x3300BCD4)

class MapActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val latitude  = intent.getDoubleExtra("latitude",  10.9601)
        val longitude = intent.getDoubleExtra("longitude", 78.0766)
        val area      = intent.getStringExtra("area")      ?: "Leak Location"
        val wardName  = intent.getStringExtra("wardName")  ?: "Ward"

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary    = WaterBlue,
                    secondary  = WaterCyan,
                    background = WaterDeep,
                    surface    = WaterMid
                )
            ) {
                LeakMapScreen(
                    latitude  = latitude,
                    longitude = longitude,
                    area      = area,
                    wardName  = wardName,
                    onBack    = { finish() }
                )
            }
        }
    }
}

@Composable
fun LeakMapScreen(
    latitude: Double,
    longitude: Double,
    area: String,
    wardName: String,
    onBack: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "map")
    val pulse by infiniteTransition.animateFloat(
        initialValue  = 0.4f,
        targetValue   = 1f,
        animationSpec = infiniteRepeatable(
            animation  = tween(900, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ), label = "mapPulse"
    )

    Box(modifier = Modifier.fillMaxSize().background(WaterDeep)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Header ───────────────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(WaterDeep, WaterMid))
                    )
                    .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x1A00BCD4))
                                .border(1.dp, WaterCyan.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                .clickable(onClick = onBack)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text       = "← Back",
                                fontSize   = 12.sp,
                                color      = WaterCyan,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(AlertRed.copy(alpha = 0.15f))
                                .border(1.dp, AlertRed.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment     = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(AlertRed.copy(alpha = pulse))
                            )
                            Text(
                                text          = "LIVE LOCATION",
                                fontSize      = 10.sp,
                                color         = AlertRed,
                                fontFamily    = FontFamily.Monospace,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                    Text(
                        text       = "Leak Location",
                        fontSize   = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color      = Color.White
                    )
                    Text(
                        text     = "$wardName  •  $area",
                        fontSize = 13.sp,
                        color    = TextDim
                    )
                }
            }

            // ── Map ──────────────────────────────────────────────────────────
            Box(modifier = Modifier.weight(1f)) {
                LeakGoogleMap(latitude = latitude, longitude = longitude, area = area)
            }

            // ── Coordinates Panel ────────────────────────────────────────────
            CoordinatesPanel(latitude = latitude, longitude = longitude, area = area)
        }
    }
}

@Composable
fun LeakGoogleMap(latitude: Double, longitude: Double, area: String) {
    var mapView by remember { mutableStateOf<MapView?>(null) }
    val latLng = LatLng(latitude, longitude)

    AndroidView(
        factory = { context ->
            MapView(context).also { mv ->
                mapView = mv
                mv.onCreate(Bundle())
                mv.getMapAsync { googleMap ->
                    configureMap(googleMap, latLng, area)
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
        update = { mv ->
            mv.getMapAsync { googleMap ->
                configureMap(googleMap, latLng, area)
            }
        }
    )

    DisposableEffect(Unit) {
        mapView?.onStart()
        mapView?.onResume()
        onDispose {
            mapView?.onPause()
            mapView?.onStop()
            mapView?.onDestroy()
        }
    }
}

private fun configureMap(googleMap: GoogleMap, latLng: LatLng, area: String) {
    googleMap.mapType = GoogleMap.MAP_TYPE_NORMAL
    googleMap.uiSettings.apply {
        isZoomControlsEnabled    = true
        isMyLocationButtonEnabled = false
        isCompassEnabled         = true
    }

    // Leak marker
    googleMap.addMarker(
        MarkerOptions()
            .position(latLng)
            .title("🚨 Leak Detected")
            .snippet(area)
            .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
    )

    // Radius circle showing affected area
    googleMap.addCircle(
        CircleOptions()
            .center(latLng)
            .radius(200.0)  // 200 metres
            .strokeColor(0xAAFF3D57.toInt())
            .fillColor(0x22FF3D57.toInt())
            .strokeWidth(3f)
    )

    // Zoom to leak
    googleMap.moveCamera(
        CameraUpdateFactory.newLatLngZoom(latLng, 16f)
    )
}

@Composable
fun CoordinatesPanel(latitude: Double, longitude: Double, area: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(WaterMid, WaterDeep))
            )
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CoordItem(label = "LATITUDE",  value = String.format("%.6f°", latitude))
                CoordItem(label = "LONGITUDE", value = String.format("%.6f°", longitude))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AlertRed.copy(alpha = 0.1f))
                    .border(1.dp, AlertRed.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    Text(text = "⚠️", fontSize = 16.sp)
                    Text(
                        text       = "Red circle indicates the estimated affected zone (200m radius).",
                        fontSize   = 12.sp,
                        color      = TextDim,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
fun CoordItem(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text          = label,
            fontSize      = 9.sp,
            color         = TextDim,
            fontFamily    = FontFamily.Monospace,
            letterSpacing = 1.2.sp
        )
        Text(
            text       = value,
            fontSize   = 16.sp,
            fontWeight = FontWeight.Bold,
            color      = WaterCyan,
            fontFamily = FontFamily.Monospace
        )
    }
}