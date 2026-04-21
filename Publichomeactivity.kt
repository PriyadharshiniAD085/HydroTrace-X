package com.example.hydrotracex

import android.content.Intent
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.*

// ── Colors ────────────────────────────────────────────────────────────────────
private val WaterDeep  = Color(0xFF0A1628)
private val WaterMid   = Color(0xFF0D2240)
private val WaterCyan  = Color(0xFF00BCD4)
private val WaterBlue  = Color(0xFF0277BD)
private val SafeGreen  = Color(0xFF00E676)
private val AlertRed   = Color(0xFFFF3D57)
private val WarnAmber  = Color(0xFFFFAB00)
private val PublicTeal = Color(0xFF00BFA5)
private val TextDim    = Color(0x99FFFFFF)
private val TextFaint  = Color(0x66FFFFFF)

class PublicHomeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wardId   = intent.getStringExtra("wardId")   ?: "ward_3"
        val wardName = intent.getStringExtra("wardName") ?: "Ward 3"
        val userName = intent.getStringExtra("userName") ?: "User"
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary    = WaterBlue,
                    secondary  = WaterCyan,
                    background = WaterDeep,
                    surface    = WaterMid
                )
            ) {
                PublicHomeScreen(
                    wardId   = wardId,
                    wardName = wardName,
                    userName = userName,
                    onAwareness = { startActivity(Intent(this, AwarenessActivity::class.java)) },
                    onViewMap   = { lat, lng, area ->
                        startActivity(Intent(this, MapActivity::class.java).apply {
                            putExtra("latitude",  lat)
                            putExtra("longitude", lng)
                            putExtra("area",      area)
                            putExtra("wardName",  wardName)
                        })
                    },
                    onLogout = {
                        startActivity(Intent(this, RoleSelectionActivity::class.java))
                        finishAffinity()
                    }
                )
            }
        }
    }
}

@Composable
fun PublicHomeScreen(
    wardId:      String,
    wardName:    String,
    userName:    String,
    onAwareness: () -> Unit,
    onViewMap:   (Double, Double, String) -> Unit,
    onLogout:    () -> Unit
) {
    val leakList = remember { mutableStateListOf<LeakRecord>() }
    var isLoading by remember { mutableStateOf(true) }
    var hasActiveLeaks by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }

    // Firebase: fetch via REST, filter by wardId client-side
    LaunchedEffect(wardId, refreshKey) {
        isLoading = true
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val url = java.net.URL("https://hydrotrace-x-a69af-default-rtdb.asia-southeast1.firebasedatabase.app/leak_history.json")
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                if (conn.responseCode == 200) {
                    val response = conn.inputStream.bufferedReader().readText()
                    val parsed = org.json.JSONObject(response)
                    val newList = mutableListOf<LeakRecord>()
                    parsed.keys().forEach { key ->
                        val obj = parsed.getJSONObject(key)
                        val recWardId = obj.optString("wardId")
                        if (recWardId == wardId) {
                            newList.add(LeakRecord(
                                status        = obj.optString("status"),
                                area          = obj.optString("area"),
                                wardId        = recWardId,
                                wardName      = obj.optString("wardName"),
                                latitude      = obj.optDouble("latitude", 0.0),
                                longitude     = obj.optDouble("longitude", 0.0),
                                time          = obj.optString("time"),
                                timestamp     = obj.optLong("timestamp", 0L),
                                flowValue     = obj.optDouble("flowValue", 0.0),
                                flowUnit      = obj.optString("flowUnit", "L/s"),
                                moistureValue = obj.optDouble("moistureValue", 0.0),
                                moistureUnit  = obj.optString("moistureUnit", "%"),
                                severity      = obj.optString("severity")
                            ))
                        }
                    }
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        leakList.clear()
                        leakList.addAll(newList)
                        hasActiveLeaks = newList.any { it.status.contains("Leak", ignoreCase = true) }
                        isLoading = false
                    }
                } else {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { isLoading = false }
                }
            } catch (e: Exception) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { isLoading = false }
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "public")
    val alertPulse by infiniteTransition.animateFloat(
        initialValue  = 0.4f,
        targetValue   = 1f,
        animationSpec = infiniteRepeatable(
            animation  = tween(800, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ), label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WaterDeep)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // ── Header ──────────────────────────────────────────────────────
            PublicHeader(
                userName  = userName,
                wardName  = wardName,
                onLogout  = onLogout,
                alertPulse = alertPulse,
                hasAlerts = hasActiveLeaks
            )

            // ── Active Alert Banner ──────────────────────────────────────────
            AnimatedVisibility(
                visible = hasActiveLeaks,
                enter   = fadeIn() + expandVertically(),
                exit    = fadeOut() + shrinkVertically()
            ) {
                ActiveAlertBanner(
                    leakList   = leakList,
                    alertPulse = alertPulse,
                    onViewMap  = onViewMap
                )
            }

            AnimatedVisibility(
                visible = !hasActiveLeaks && !isLoading,
                enter   = fadeIn() + expandVertically(),
                exit    = fadeOut() + shrinkVertically()
            ) {
                SafeStatusBanner()
            }

            // ── Ward Stats ───────────────────────────────────────────────────
            WardStatsRow(leakList = leakList)

            // ── Recent Events ────────────────────────────────────────────────
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text       = "Recent Events in Your Ward",
                        fontSize   = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color      = Color.White
                    )
                    Text(
                        text     = "${leakList.size} records",
                        fontSize = 12.sp,
                        color    = TextDim
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(WaterCyan.copy(alpha = 0.15f))
                        .border(1.dp, WaterCyan.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .clickable { refreshKey++ }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(text = "↻ Refresh", fontSize = 11.sp, color = WaterCyan, fontFamily = FontFamily.Monospace)
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PublicTeal, strokeWidth = 3.dp)
                }
            } else if (leakList.isEmpty()) {
                PublicEmptyState()
            } else {
                val sorted = leakList.sortedByDescending { it.timestamp }
                sorted.forEach { leak ->
                    PublicLeakCard(leak = leak, onViewMap = onViewMap)
                }
            }

            // ── Awareness Button ─────────────────────────────────────────────
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PublicTeal.copy(alpha = 0.12f))
                    .border(1.dp, PublicTeal.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onAwareness)
                    .padding(18.dp)
            ) {
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        Text(text = "💡", fontSize = 26.sp)
                        Column {
                            Text(
                                text       = "Water Awareness",
                                fontSize   = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color      = Color.White
                            )
                            Text(
                                text     = "Learn about pipeline leaks & safety",
                                fontSize = 12.sp,
                                color    = TextDim
                            )
                        }
                    }
                    Text(text = "→", fontSize = 18.sp, color = PublicTeal)
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun PublicHeader(
    userName: String,
    wardName: String,
    onLogout: () -> Unit,
    alertPulse: Float,
    hasAlerts: Boolean
) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment     = Alignment.Top
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text          = "WARD MONITOR",
                fontSize      = 10.sp,
                color         = PublicTeal,
                fontFamily    = FontFamily.Monospace,
                letterSpacing = 1.5.sp
            )
            Text(
                text       = "Hello, $userName 👋",
                fontSize   = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color      = Color.White
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (hasAlerts) AlertRed.copy(alpha = alertPulse)
                            else SafeGreen.copy(alpha = 0.8f)
                        )
                )
                Text(
                    text     = wardName,
                    fontSize = 13.sp,
                    color    = TextDim
                )
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x1AFF3D57))
                .border(1.dp, AlertRed.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                .clickable(onClick = onLogout)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text       = "Logout",
                fontSize   = 12.sp,
                color      = AlertRed,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun ActiveAlertBanner(
    leakList: List<LeakRecord>,
    alertPulse: Float,
    onViewMap: (Double, Double, String) -> Unit
) {
    val activeLeaks = leakList.filter { it.status.contains("Leak", ignoreCase = true) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.horizontalGradient(listOf(Color(0xFF2A0810), Color(0xFF1A0508)))
            )
            .border(1.5.dp, AlertRed.copy(alpha = alertPulse), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Text(text = "🚨", fontSize = 22.sp)
                Column {
                    Text(
                        text       = "ACTIVE LEAK ALERT",
                        fontSize   = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color      = AlertRed
                    )
                    Text(
                        text     = "${activeLeaks.size} leak(s) detected in your ward",
                        fontSize = 12.sp,
                        color    = TextDim
                    )
                }
            }

            activeLeaks.take(3).forEach { leak ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AlertRed.copy(alpha = 0.08f))
                        .border(1.dp, AlertRed.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text       = "📍 ${leak.area}",
                            fontSize   = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color      = Color.White
                        )
                        Text(
                            text     = "🕐 ${leak.time}",
                            fontSize = 11.sp,
                            color    = TextDim
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(AlertRed.copy(alpha = 0.2f))
                            .border(1.dp, AlertRed.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .clickable { onViewMap(leak.latitude, leak.longitude, leak.area) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text     = "🗺 Map",
                            fontSize = 12.sp,
                            color    = AlertRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text     = "⚠️ Avoid the affected area. Contact your local water authority.",
                fontSize = 12.sp,
                color    = WarnAmber,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
fun SafeStatusBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.horizontalGradient(listOf(Color(0xFF062010), Color(0xFF031808)))
            )
            .border(1.dp, SafeGreen.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment     = Alignment.CenterVertically
        ) {
            Text(text = "✅", fontSize = 28.sp)
            Column {
                Text(
                    text       = "Your Ward is Safe",
                    fontSize   = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color      = SafeGreen
                )
                Text(
                    text       = "No active leaks detected in your area. Water supply is normal.",
                    fontSize   = 12.sp,
                    color      = TextDim,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
fun WardStatsRow(leakList: List<LeakRecord>) {
    val active   = leakList.count { it.status.contains("Leak", ignoreCase = true) }
    val resolved = leakList.count { it.status.contains("Resolved", ignoreCase = true) }
    val total    = leakList.size

    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        WardStatBox(modifier = Modifier.weight(1f), icon = "🚨", value = "$active",  label = "Active",   color = AlertRed)
        WardStatBox(modifier = Modifier.weight(1f), icon = "✅", value = "$resolved", label = "Resolved", color = SafeGreen)
        WardStatBox(modifier = Modifier.weight(1f), icon = "📋", value = "$total",    label = "Total",    color = WaterCyan)
    }
}

@Composable
fun WardStatBox(modifier: Modifier, icon: String, value: String, label: String, color: Color) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(WaterMid)
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = icon, fontSize = 20.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                text       = value,
                fontSize   = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color      = color,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text          = label.uppercase(),
                fontSize      = 9.sp,
                color         = TextFaint,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
fun PublicLeakCard(leak: LeakRecord, onViewMap: (Double, Double, String) -> Unit) {
    val isActive = leak.status.contains("Leak", ignoreCase = true)
    val statusColor = if (isActive) AlertRed else SafeGreen
    var expanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WaterMid)
            .border(1.dp, statusColor.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .clickable { expanded = !expanded }
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusColor.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = if (isActive) "🚨" else "✅", fontSize = 11.sp)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text       = leak.status.uppercase(),
                            fontSize   = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color      = statusColor,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Text(
                        text       = "📍 ${leak.area}",
                        fontSize   = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color      = Color.White
                    )
                    Text(
                        text     = "🕐 ${leak.time}",
                        fontSize = 12.sp,
                        color    = TextDim
                    )
                }
                Text(text = if (expanded) "▲" else "▼", fontSize = 12.sp, color = TextDim)
            }

            AnimatedVisibility(visible = expanded, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = Color(0x1AFFFFFF))
                    // Both sensor readings
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SensorInfoRow(
                            modifier      = Modifier.weight(1f),
                            icon          = "🌊",
                            label         = "FLOW SENSOR",
                            value         = "${String.format("%.2f", leak.flowValue)} ${leak.flowUnit}",
                            isAlert       = leak.flowValue > 2.0,
                            alertText     = "▲ Above 2.0 L/s"
                        )
                        SensorInfoRow(
                            modifier      = Modifier.weight(1f),
                            icon          = "💧",
                            label         = "MOISTURE",
                            value         = "${String.format("%.1f", leak.moistureValue)} ${leak.moistureUnit}",
                            isAlert       = leak.moistureValue > 60.0,
                            alertText     = "▲ Above 60%"
                        )
                    }
                    if (leak.severity.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            Text(text = "Severity:", fontSize = 12.sp, color = TextDim)
                            val sevColor = when (leak.severity.uppercase()) {
                                "HIGH"   -> AlertRed
                                "MEDIUM" -> WarnAmber
                                else     -> SafeGreen
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(sevColor.copy(alpha = 0.15f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(text = leak.severity, fontSize = 11.sp, color = sevColor, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    // Map button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(WaterCyan.copy(alpha = 0.12f))
                            .border(1.dp, WaterCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .clickable { onViewMap(leak.latitude, leak.longitude, leak.area) }
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            Text(text = "🗺️", fontSize = 16.sp)
                            Text(
                                text       = "View on Map",
                                fontSize   = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color      = WaterCyan
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SensorInfoRow(
    modifier: Modifier = Modifier,
    icon: String,
    label: String,
    value: String,
    isAlert: Boolean,
    alertText: String
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x1A00BCD4))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment     = Alignment.CenterVertically
    ) {
        Text(text = icon, fontSize = 16.sp)
        Column {
            Text(
                text          = label,
                fontSize      = 8.sp,
                color         = TextFaint,
                letterSpacing = 1.sp,
                fontFamily    = FontFamily.Monospace
            )
            Text(
                text       = value,
                fontSize   = 13.sp,
                fontWeight = FontWeight.Bold,
                color      = if (isAlert) Color(0xFFFF5252) else WaterCyan,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text     = if (isAlert) alertText else "Normal",
                fontSize = 8.sp,
                color    = if (isAlert) Color(0xFFFF5252) else Color(0xFF4CAF50)
            )
        }
    }
}

@Composable
fun PublicEmptyState() {
    Box(
        modifier         = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = "🏘️", fontSize = 52.sp)
            Text(
                text       = "No Events in Your Ward",
                fontSize   = 18.sp,
                fontWeight = FontWeight.Bold,
                color      = Color.White,
                textAlign  = TextAlign.Center
            )
            Text(
                text      = "Your area has no recorded leak events.\nWater supply is operating normally.",
                fontSize  = 13.sp,
                color     = TextDim,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )
        }
    }
}