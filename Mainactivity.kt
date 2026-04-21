package com.example.hydrotracex

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import com.google.firebase.database.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// ── Colors ────────────────────────────────────────────────────────────────────
private val WaterDeep  = Color(0xFF0A1628)
private val WaterMid   = Color(0xFF0D2240)
private val WaterCyan  = Color(0xFF00BCD4)
private val WaterBlue  = Color(0xFF0277BD)
private val SafeGreen  = Color(0xFF00E676)
private val AlertRed   = Color(0xFFFF3D57)
private val MuniGold   = Color(0xFFFFD600)
private val TextDim    = Color(0x66FFFFFF)
private val TextFaint  = Color(0x33FFFFFF)
private val CardBorder = Color(0x3300BCD4)

class MainActivity : ComponentActivity() {

    private lateinit var prefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("LeakData", MODE_PRIVATE)

        // Request POST_NOTIFICATIONS permission on Android 13+
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary    = WaterBlue,
                    secondary  = WaterCyan,
                    background = WaterDeep,
                    surface    = WaterMid
                )
            ) {
                HydroTraceXScreen(
                    prefs       = prefs,
                    onDashboard = { startActivity(Intent(this, DashboardActivity::class.java)) },
                    onAwareness = { startActivity(Intent(this, AwarenessActivity::class.java)) },
                    onViewMap   = { lat, lng, area ->
                        startActivity(Intent(this, MapActivity::class.java).apply {
                            putExtra("latitude",  lat)
                            putExtra("longitude", lng)
                            putExtra("area",      area)
                            putExtra("wardName",  "All Wards")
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
fun HydroTraceXScreen(
    prefs: SharedPreferences,
    onDashboard: () -> Unit,
    onAwareness: () -> Unit,
    onViewMap: (Double, Double, String) -> Unit,
    onLogout: () -> Unit
) {
    var isLeak         by remember { mutableStateOf(false) }
    var showLeakDialog by remember { mutableStateOf(false) }
    var leakArea       by remember { mutableStateOf("") }
    var leakWard       by remember { mutableStateOf("") }   // ← ward name for popup
    var leakTime       by remember { mutableStateOf("") }
    var leakLat        by remember { mutableStateOf(0.0) }
    var leakLng        by remember { mutableStateOf(0.0) }
    var selectedSimWard by remember { mutableStateOf("Ward 3 - Vengamedu") }

    var flowVal     by remember { mutableFloatStateOf(1.2f) }
    var flowPct     by remember { mutableFloatStateOf(0.6f) }
    var moistureVal by remember { mutableFloatStateOf(42f) }
    var moisturePct by remember { mutableFloatStateOf(0.42f) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val scope   = rememberCoroutineScope()

    // ── Real-time Firebase Leak Listener ─────────────────────────────────────
    DisposableEffect(Unit) {
        val db = FirebaseDatabase.getInstance(
            "https://hydrotrace-x-a69af-default-rtdb.asia-southeast1.firebasedatabase.app"
        )
        val leakRef   = db.getReference("leak_history")
        val seenKeys  = mutableSetOf<String>()
        var isFirstLoad = true

        Log.d("HYDRO", "Starting Firebase Leak Listener...")

        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val key = snapshot.key ?: return

                if (isFirstLoad) { seenKeys.add(key); return }
                if (key in seenKeys) return
                seenKeys.add(key)

                Log.d("HYDRO", "NEW LEAK DETECTED: $key")

                val wardName  = snapshot.child("wardName").value?.toString()                       ?: "Unknown Ward"
                val area      = snapshot.child("area").value?.toString()                           ?: "Unknown Area"
                val severity  = snapshot.child("severity").value?.toString()                       ?: "MEDIUM"
                val flowValue = snapshot.child("flowValue").value?.toString()?.toDoubleOrNull()     ?: 0.0
                val moistVal  = snapshot.child("moistureValue").value?.toString()?.toDoubleOrNull() ?: 0.0
                val time      = snapshot.child("time").value?.toString()                           ?: ""
                val lat       = snapshot.child("latitude").value?.toString()?.toDoubleOrNull()      ?: 10.9601
                val lng       = snapshot.child("longitude").value?.toString()?.toDoubleOrNull()     ?: 78.0766

                scope.launch(Dispatchers.Main) {
                    isLeak         = true
                    showLeakDialog = true
                    leakArea       = area
                    leakWard       = wardName          // ← set ward for popup
                    leakTime       = time
                    leakLat        = lat
                    leakLng        = lng
                    flowVal        = flowValue.toFloat()
                    flowPct        = (flowValue / 5.0).coerceIn(0.0, 1.0).toFloat()
                    moistureVal    = moistVal.toFloat()
                    moisturePct    = (moistVal / 100.0).coerceIn(0.0, 1.0).toFloat()

                    sendHardwareLeakNotification(context, wardName, area, severity, flowValue, time)
                }
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onChildRemoved(snapshot: DataSnapshot) {}
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onCancelled(error: DatabaseError) {
                Log.e("HYDRO", "Firebase listener error: ${error.message}")
            }
        }

        leakRef.addChildEventListener(listener)
        leakRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                Log.d("HYDRO", "Initial load done. Listening for new leaks...")
                isFirstLoad = false
            }
            override fun onCancelled(error: DatabaseError) { isFirstLoad = false }
        })

        onDispose {
            Log.d("HYDRO", "Disposing Firebase Leak Listener")
            leakRef.removeEventListener(listener)
        }
    }

    fun simulateLeak() {
        val time      = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.getDefault()).format(Date())
        val latitude  = 10.9601 + (Math.random() * 0.01)
        val longitude = 78.0766 + (Math.random() * 0.01)
        val area      = "Zone A – Main Pipeline"
        val wardId    = selectedSimWard.lowercase().let { Regex("^ward (\\d+).*").replace(it, "ward_$1") }

        val leakFlowVal     = (2.5f + (Math.random() * 2.5).toFloat())
        val leakMoistureVal = (65f  + (Math.random() * 30).toFloat())
        val severity = when {
            leakFlowVal > 4.0f || leakMoistureVal > 85f -> "HIGH"
            leakFlowVal > 2.5f || leakMoistureVal > 70f -> "MEDIUM"
            else -> "LOW"
        }

        val dbRef = FirebaseDatabase.getInstance(
            "https://hydrotrace-x-a69af-default-rtdb.asia-southeast1.firebasedatabase.app"
        ).getReference("leak_history")

        val leakData = hashMapOf(
            "status"        to "Leak Detected",
            "area"          to area,
            "wardId"        to wardId,
            "wardName"      to selectedSimWard,
            "latitude"      to latitude,
            "longitude"     to longitude,
            "time"          to time,
            "timestamp"     to System.currentTimeMillis(),
            "flowValue"     to leakFlowVal.toDouble(),
            "flowUnit"      to "L/s",
            "moistureValue" to leakMoistureVal.toDouble(),
            "moistureUnit"  to "%",
            "severity"      to severity
        )
        dbRef.push().setValue(leakData)
    }

    fun resetLeak() {
        prefs.edit().putBoolean("leak", false).apply()
        isLeak      = false
        leakWard    = ""
        flowVal     = 1.2f
        flowPct     = flowVal / 5f
        moistureVal = 42f
        moisturePct = 0.42f
    }

    // ── Leak Alert Popup ─────────────────────────────────────────────────────
    if (showLeakDialog) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.75f))
                .zIndex(10f),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .padding(24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF1A0000))
                    .border(2.dp, Color(0xFFFF3333), RoundedCornerShape(24.dp))
                    .padding(28.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = "🚨", fontSize = 56.sp)
                    Text(
                        text          = "LEAK DETECTED!",
                        fontSize      = 26.sp,
                        fontWeight    = FontWeight.ExtraBold,
                        color         = Color(0xFFFF3333),
                        letterSpacing = 1.sp
                    )
                    Text(
                        text      = "⚠️ Municipal Alert: Immediate action required.\nFlow and moisture sensors exceeded thresholds.",
                        fontSize  = 13.sp,
                        color     = Color(0xFFFFCC00),
                        textAlign = TextAlign.Center
                    )
                    HorizontalDivider(color = Color(0x33FF3333))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x22FF3333))
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // ── Ward row ──────────────────────────────────────
                            Text(
                                text       = "🏘️ Ward: $leakWard",
                                fontSize   = 13.sp,
                                color      = Color(0xFFFFD600),
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = "📍 Location: $leakArea", fontSize = 13.sp, color = Color.White)
                            Text(text = "🕐 Time: $leakTime",      fontSize = 13.sp, color = Color.White)
                            Text(
                                text     = "🌊 Flow: ${String.format(Locale.US, "%.1f", flowVal)} L/s  |  💧 Moist: ${String.format(Locale.US, "%.0f", moistureVal)}%",
                                fontSize = 13.sp,
                                color    = Color(0xFFFF8A65)
                            )
                        }
                    }
                    Text(
                        text     = "Dispatch repair team immediately.",
                        fontSize = 12.sp,
                        color    = Color(0xFF888888)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50.dp))
                            .background(Color(0xFFFF3366))
                            .clickable { showLeakDialog = false }
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text          = "ACKNOWLEDGE",
                            fontSize      = 16.sp,
                            fontWeight    = FontWeight.ExtraBold,
                            color         = Color.White,
                            letterSpacing = 2.sp
                        )
                    }
                }
            }
        }
    }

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
            MunicipalHeader(onLogout = onLogout)
            StatusCard(isLeak = isLeak, leakArea = leakArea, leakTime = leakTime)
            FlowCard(flowVal = flowVal, flowPct = flowPct, isLeak = isLeak)
            MoistureCard(moistureVal = moistureVal, moisturePct = moisturePct, isLeak = isLeak)

            WardSimSelector(selectedWard = selectedSimWard, onSelect = { selectedSimWard = it })

            HydroButton(
                label     = if (isLeak) "🔄  Reset / Re-Scan" else "🔍  Simulate Leak in $selectedSimWard",
                isPrimary = true,
                onClick   = { if (isLeak) resetLeak() else simulateLeak() }
            )
            if (isLeak) {
                HydroButton(
                    label    = "🗺️  View Leak on Map",
                    isAccent = true,
                    onClick  = { onViewMap(leakLat, leakLng, leakArea) }
                )
            }
            HydroButton(label = "📊  View Dashboard", isAccent = true, onClick = onDashboard)
            HydroButton(label = "💡  Water Awareness", isAccent = true, onClick = onAwareness)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun MunicipalHeader(onLogout: () -> Unit) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment     = Alignment.CenterVertically
    ) {
        Text(text = "🏛️ MUNICIPAL OFFICER", fontSize = 10.sp, color = MuniGold, fontFamily = FontFamily.Monospace)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x1AFF3D57))
                .clickable(onClick = onLogout)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(text = "Logout", fontSize = 11.sp, color = AlertRed)
        }
    }
}

@Composable
fun WardSimSelector(selectedWard: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = "SIMULATE LEAK IN WARD", fontSize = 9.sp, color = TextFaint, fontFamily = FontFamily.Monospace)
        Row(
            modifier              = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WARD_LIST.forEach { ward ->
                val isSelected = ward == selectedWard
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) WaterCyan.copy(alpha = 0.2f) else Color(0x0FFFFFFF))
                        .border(1.dp, if (isSelected) WaterCyan else Color(0x22FFFFFF), RoundedCornerShape(16.dp))
                        .clickable { onSelect(ward) }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text  = ward.split("–").first(),
                        fontSize = 11.sp,
                        color = if (isSelected) WaterCyan else TextDim
                    )
                }
            }
        }
    }
}

@Composable
fun StatusCard(isLeak: Boolean, leakArea: String, leakTime: String) {
    val statusColor by animateColorAsState(targetValue = if (isLeak) AlertRed else SafeGreen, label = "sc")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(WaterMid)
            .border(1.dp, if (isLeak) AlertRed else CardBorder, RoundedCornerShape(20.dp))
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "SYSTEM STATUS", fontSize = 10.sp, color = TextDim, letterSpacing = 1.5.sp)
            Text(
                text       = if (isLeak) "LEAK DETECTED 🚨" else "NORMAL",
                fontSize   = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                color      = statusColor
            )
            Text(
                text     = if (isLeak) "Leak at: $leakArea\n$leakTime" else "No leakage detected",
                fontSize = 13.sp,
                color    = TextDim
            )
        }
    }
}

@Composable
fun FlowCard(flowVal: Float, flowPct: Float, isLeak: Boolean) {
    SensorBar(
        label    = "FLOW",
        value    = "${String.format(Locale.US, "%.1f", flowVal)} L/s",
        progress = flowPct,
        color    = if (isLeak) AlertRed else WaterCyan
    )
}

@Composable
fun MoistureCard(moistureVal: Float, moisturePct: Float, isLeak: Boolean) {
    SensorBar(
        label    = "MOIST",
        value    = "${String.format(Locale.US, "%.0f", moistureVal)}%",
        progress = moisturePct,
        color    = if (isLeak) AlertRed else Color(0xFF7C4DFF)
    )
}

@Composable
fun SensorBar(label: String, value: String, progress: Float, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WaterMid)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, modifier = Modifier.width(50.dp), fontSize = 10.sp, color = TextDim)
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(CircleShape)
                .background(Color(0x1AFFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .background(color)
            )
        }
        Text(
            text       = value,
            modifier   = Modifier.padding(start = 12.dp),
            fontSize   = 11.sp,
            color      = color,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun HydroButton(
    label: String,
    onClick: () -> Unit,
    isPrimary: Boolean = false,
    isAccent: Boolean  = false
) {
    Button(
        onClick  = onClick,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape    = RoundedCornerShape(16.dp),
        colors   = ButtonDefaults.buttonColors(
            containerColor = if (isPrimary) WaterBlue else if (isAccent) WaterCyan.copy(alpha = 0.1f) else WaterMid
        )
    ) {
        Text(text = label, color = if (isPrimary) Color.White else WaterCyan)
    }
}

// ── Push Notification Helper ──────────────────────────────────────────────────
fun sendHardwareLeakNotification(
    context: android.content.Context,
    wardName: String,
    area: String,
    severity: String,
    flow: Double,
    time: String
) {
    val channelId = "leak_alerts"
    val manager   = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE)
            as android.app.NotificationManager

    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        val channel = android.app.NotificationChannel(
            channelId, "Leak Alerts", android.app.NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Water leak alerts"
            enableLights(true)
            lightColor = android.graphics.Color.RED
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    val icon = when (severity) { "HIGH" -> "🔴"; "MEDIUM" -> "🟡"; else -> "🟢" }
    val msg  = "$wardName — $area\n🕐 $time\n🌊 Flow: ${String.format(Locale.US, "%.2f", flow)} L/s\n⚠️ Severity: $severity"

    val notification = androidx.core.app.NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_alert)
        .setContentTitle("$icon Leak Detected — $wardName")
        .setContentText("$area | $wardName")
        .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(msg))
        .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setVibrate(longArrayOf(0, 500, 200, 500))
        .build()

    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
        androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.POST_NOTIFICATIONS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    ) {
        manager.notify(System.currentTimeMillis().toInt(), notification)
        Log.d("HYDRO", "Notification sent: $wardName / $area")
    } else {
        Log.w("HYDRO", "Notification permission not granted")
    }
}