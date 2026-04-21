package com.example.hydrotracex

import android.content.Intent
import android.os.Bundle
import android.util.Log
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
import com.google.firebase.database.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

// ── Colors ────────────────────────────────────────────────────────────────────
private val WaterDeep   = Color(0xFF0A1628)
private val WaterMid    = Color(0xFF0D2240)
private val WaterCyan   = Color(0xFF00BCD4)
private val WaterBlue   = Color(0xFF0277BD)
private val SafeGreen   = Color(0xFF00E676)
private val AlertRed    = Color(0xFFFF3D57)
private val AlertOrange = Color(0xFFFF8A00)
private val WarnAmber   = Color(0xFFFFAB00)
private val MuniGold    = Color(0xFFFFD600)
private val TextDim     = Color(0x99FFFFFF)
private val TextFaint   = Color(0x66FFFFFF)
private val CardBorder  = Color(0x3300BCD4)

// ── Extended Data Model with ward + sensor fields ─────────────────────────────
@com.google.firebase.database.IgnoreExtraProperties
data class LeakRecord(
    val status:        String = "",
    val area:          String = "",
    val wardId:        String = "",
    val wardName:      String = "",
    val latitude:      Double = 0.0,
    val longitude:     Double = 0.0,
    val time:          String = "",
    val timestamp:     Long   = 0L,
    val flowValue:     Double = 0.0,
    val flowUnit:      String = "L/s",
    val moistureValue: Double = 0.0,
    val moistureUnit:  String = "%",
    val severity:      String = ""
)

@com.google.firebase.database.IgnoreExtraProperties
data class SensorRecord(
    val wardId:      String = "",
    val type:        String = "",
    val location:    String = "",
    val latitude:    Double = 0.0,
    val longitude:   Double = 0.0,
    val lastValue:   Double = 0.0,
    val unit:        String = "",
    val status:      String = "",
    val lastUpdated: Long   = 0L
)

class DashboardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary    = WaterBlue,
                    secondary  = WaterCyan,
                    background = WaterDeep,
                    surface    = WaterMid
                )
            ) {
                DashboardScreen(
                    onViewMap = { lat, lng, area, wardName ->
                        startActivity(Intent(this, MapActivity::class.java).apply {
                            putExtra("latitude",  lat)
                            putExtra("longitude", lng)
                            putExtra("area",      area)
                            putExtra("wardName",  wardName)
                        })
                    },
                    onAnalytics = {
                        startActivity(Intent(this, AnalyticsActivity::class.java))
                    },
                    onBack = { finish() }
                )
            }
        }
    }
}

@Composable
fun DashboardScreen(
    onViewMap:   (Double, Double, String, String) -> Unit,
    onAnalytics: () -> Unit = {},
    onBack:      () -> Unit
) {
    val leakList   = remember { mutableStateListOf<Pair<String, LeakRecord>>() }
    val sensorList = remember { mutableStateListOf<SensorRecord>() }
    var isLoading    by remember { mutableStateOf(true) }
    var filterRange  by remember { mutableStateOf(10) }
    var showFilter   by remember { mutableStateOf(false) }
    var selectedWard by remember { mutableStateOf("All Wards") }
    var selectedTab  by remember { mutableStateOf(0) } // 0=Leaks, 1=Sensors
    var showOnlyLatest by remember { mutableStateOf(false) }

    // ── Real-world feature: Resolve Leak ─────────────────────────────────────
    fun resolveLeak(leak: LeakRecord) {
        val db = FirebaseDatabase.getInstance("https://hydrotrace-x-a69af-default-rtdb.asia-southeast1.firebasedatabase.app").reference
        val ref = db.child("leak_history")

        ref.orderByChild("timestamp")
            .equalTo(leak.timestamp.toDouble())
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    for (child in snapshot.children) {
                        child.ref.child("status").setValue("Resolved")
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    // ── Timeout fallback — stop loading after 8 seconds no matter what ──────
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(8000)
        if (isLoading) {
            android.util.Log.e("DASH", "Firebase timeout — no response after 8s")
            isLoading = false
        }
    }

    // Firebase listeners
    DisposableEffect(Unit) {
        val db = FirebaseDatabase.getInstance("https://hydrotrace-x-a69af-default-rtdb.asia-southeast1.firebasedatabase.app")

        // Leaks
        val leakRef = db.getReference("leak_history")
        android.util.Log.d("DASH", "Fetching via REST HTTP")
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val url = java.net.URL("https://hydrotrace-x-a69af-default-rtdb.asia-southeast1.firebasedatabase.app/leak_history.json")
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                val code = conn.responseCode
                android.util.Log.d("DASH", "REST response code: $code")
                if (code == 200) {
                    val response = conn.inputStream.bufferedReader().readText()
                    if (response != "null") {
                        val parsed = org.json.JSONObject(response)
                        val newList = mutableListOf<Pair<String, LeakRecord>>()
                        parsed.keys().forEach { key ->
                            val obj = parsed.getJSONObject(key)
                            val leak = LeakRecord(
                                status        = obj.optString("status"),
                                area          = obj.optString("area"),
                                wardId        = obj.optString("wardId"),
                                wardName      = obj.optString("wardName"),
                                latitude      = obj.optDouble("latitude", 0.0),
                                longitude     = obj.optDouble("longitude", 0.0),
                                time          = obj.optString("time"),
                                timestamp     = if (obj.has("timestamp")) obj.optLong("timestamp", 0L) else 0L,
                                flowValue     = obj.optDouble("flowValue", 0.0),
                                flowUnit      = obj.optString("flowUnit", "L/s"),
                                moistureValue = obj.optDouble("moistureValue", 0.0),
                                moistureUnit  = obj.optString("moistureUnit", "%"),
                                severity      = obj.optString("severity")
                            )
                            newList.add(key to leak)
                        }
                        withContext(Dispatchers.Main) {
                            leakList.clear()
                            leakList.addAll(newList)
                            isLoading = false
                        }
                    } else {
                        withContext(Dispatchers.Main) { isLoading = false }
                    }
                } else {
                    android.util.Log.e("DASH", "REST failed: $code")
                    withContext(Dispatchers.Main) { isLoading = false }
                }
            } catch (e: Exception) {
                android.util.Log.e("DASH", "REST exception: ${e.message}")
                withContext(Dispatchers.Main) { isLoading = false }
            }
        }
        val leakListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val newList = mutableListOf<Pair<String, LeakRecord>>()
                for (child in snapshot.children) {
                    val leak = child.getValue(LeakRecord::class.java)
                    if (leak != null) newList.add(child.key!! to leak)
                }
                leakList.clear()
                leakList.addAll(newList)
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        leakRef.addValueEventListener(leakListener)

        // Sensors
        val sensorRef = db.getReference("sensors")
        val sensorListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                sensorList.clear()
                for (child in snapshot.children) {
                    val s = child.getValue(SensorRecord::class.java)
                    if (s != null) sensorList.add(s)
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        }
        sensorRef.addValueEventListener(sensorListener)

        onDispose {
            leakRef.removeEventListener(leakListener)
            sensorRef.removeEventListener(sensorListener)
        }
    }

    // Derived filtered list
    val filteredLeaks = if (showOnlyLatest) {
        leakList.sortedByDescending { it.second.timestamp }.take(1)
    } else {
        leakList
            .filter { (_, leak) -> selectedWard == "All Wards" || leak.wardName == selectedWard }
            .sortedByDescending { it.second.timestamp }
            .take(filterRange)
    }

    val wardOptions = listOf("All Wards") + WARD_LIST

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WaterDeep)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            MunicipalDashboardHeader(
                totalLeaks    = leakList.size,
                onBack        = onBack,
                onAnalytics   = onAnalytics,
                onNewLeakClick = { showOnlyLatest = !showOnlyLatest },
                isShowingLatest = showOnlyLatest
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Stats
                DashboardStatsRow(leakList = leakList.map { it.second })

                // Ward filter chips
                WardFilterRow(
                    wards        = wardOptions,
                    selectedWard = selectedWard,
                    onSelect     = {
                        selectedWard = it
                        showOnlyLatest = false
                    }
                )

                // Tab
                DashboardTabSelector(
                    selectedIndex = selectedTab,
                    onSelect      = { selectedTab = it }
                )

                // Content
                if (selectedTab == 0) {
                    // Leaks tab
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        Text(
                            text       = if (showOnlyLatest) "Latest Leak" else "Leak Records",
                            fontSize   = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color      = Color.White
                        )
                        if (!showOnlyLatest) {
                            TextButton(onClick = { showFilter = true }) {
                                Text(
                                    text     = "Show: Last $filterRange",
                                    color    = WaterCyan,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            TextButton(onClick = { showOnlyLatest = false }) {
                                Text(
                                    text     = "Show All",
                                    color    = WaterCyan,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    if (isLoading) {
                        Box(
                            modifier         = Modifier.fillMaxWidth().height(150.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = WaterCyan, strokeWidth = 3.dp)
                        }
                    } else if (filteredLeaks.isEmpty()) {
                        EmptyState()
                    } else {
                        filteredLeaks.forEach { (_, leak) ->
                            MunicipalLeakCard(
                                leak = leak,
                                onViewMap = onViewMap,
                                onResolve = { resolveLeak(it) }
                            )
                        }
                    }
                } else {
                    // Sensors tab
                    SensorsSection(sensorList = sensorList, selectedWard = selectedWard)
                }

                Spacer(Modifier.height(12.dp))
            }
        }

        // Filter sheet
        if (showFilter) {
            FilterBottomSheet(
                currentFilter = filterRange,
                onFilterChange = { filterRange = it },
                onDismiss      = { showFilter = false }
            )
        }
    }
}

@Composable
fun MunicipalDashboardHeader(
    totalLeaks: Int,
    onBack: () -> Unit,
    onAnalytics: () -> Unit = {},
    onNewLeakClick: () -> Unit,
    isShowingLatest: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "dashHeader")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue  = 0.3f,
        targetValue   = 0.7f,
        animationSpec = infiniteRepeatable(
            animation  = tween(2000, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ), label = "glow"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(WaterDeep, WaterMid))
            )
            .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    Text(text = "← Back", fontSize = 12.sp, color = WaterCyan, fontFamily = FontFamily.Monospace)
                }

                // 🆕 New Leak Button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isShowingLatest) SafeGreen.copy(alpha = 0.2f) else Color(0x1A00E676))
                        .border(1.dp, if (isShowingLatest) SafeGreen else SafeGreen.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onNewLeakClick)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (isShowingLatest) "Showing Latest" else "🆕 New Leak",
                        fontSize = 12.sp,
                        color = SafeGreen
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x1A7C4DFF))
                        .border(1.dp, Color(0xFF7C4DFF).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onAnalytics)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(text = "🤖 Analytics", fontSize = 12.sp, color = Color(0xFF7C4DFF), fontFamily = FontFamily.Monospace)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text       = "Dashboard",
                    fontSize   = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color      = Color.White
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(MuniGold.copy(alpha = 0.12f))
                        .border(1.dp, MuniGold.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(SafeGreen.copy(alpha = glowAlpha))
                    )
                    Text(
                        text          = "MUNICIPAL",
                        fontSize      = 10.sp,
                        color         = MuniGold,
                        fontFamily    = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                }
            }
            Text(
                text     = "$totalLeaks total records across all wards",
                fontSize = 13.sp,
                color    = WaterCyan
            )
        }
    }
}

@Composable
fun DashboardStatsRow(leakList: List<LeakRecord>) {
    val critical = leakList.count { it.status.contains("Leak", ignoreCase = true) }
    val last24h  = leakList.count { System.currentTimeMillis() - it.timestamp < 86400000L }
    val wards    = leakList.map { it.wardId }.filter { it.isNotEmpty() }.distinct().size

    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatCard(modifier = Modifier.weight(1f), icon = "⚠️", value = "$critical", label = "Active",   color = AlertRed)
        StatCard(modifier = Modifier.weight(1f), icon = "🕐", value = "$last24h",  label = "Last 24h", color = AlertOrange)
        StatCard(modifier = Modifier.weight(1f), icon = "🗺️", value = "$wards",    label = "Wards",    color = WaterCyan)
    }
}

@Composable
fun WardFilterRow(wards: List<String>, selectedWard: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text          = "FILTER BY WARD",
            fontSize      = 9.sp,
            color         = TextFaint,
            letterSpacing = 1.5.sp,
            fontFamily    = FontFamily.Monospace
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            wards.forEach { ward ->
                val isSelected = ward == selectedWard
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (isSelected) WaterCyan.copy(alpha = 0.2f)
                            else Color(0x0FFFFFFF)
                        )
                        .border(
                            1.dp,
                            if (isSelected) WaterCyan else Color(0x33FFFFFF),
                            RoundedCornerShape(20.dp)
                        )
                        .clickable { onSelect(ward) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text       = ward,
                        fontSize   = 12.sp,
                        color      = if (isSelected) WaterCyan else TextDim,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardTabSelector(selectedIndex: Int, onSelect: (Int) -> Unit) {
    val tabs = listOf("Leaks", "Sensors")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WaterMid)
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            val bgColor by animateColorAsState(
                targetValue   = if (isSelected) WaterBlue else Color.Transparent,
                animationSpec = tween(250), label = "tab$index"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor)
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text       = label,
                    fontSize   = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color      = if (isSelected) Color.White else TextDim,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
fun MunicipalLeakCard(
    leak: LeakRecord,
    onViewMap: (Double, Double, String, String) -> Unit,
    onResolve: (LeakRecord) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val isResolved = leak.status.equals("Resolved", ignoreCase = true)
    val isActive   = leak.status.contains("Leak", ignoreCase = true) && !isResolved
    val statusColor = if (isActive) AlertRed else if (isResolved) SafeGreen else WaterCyan

    val bgColor by animateColorAsState(
        targetValue   = if (expanded) Color(0xFF152035) else WaterMid,
        animationSpec = tween(300), label = "cardBg"
    )

    // ── FIX: Always show real date/time from timestamp ────────────────────────
    // Previously the else branch showed leak.time which contained uptime strings
    // like "00:06:16 uptime". Now it always falls back to the current real time.
    val formattedTime = remember(leak.timestamp, leak.time) {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        when {
            leak.timestamp > 1_000_000_000_000L -> {
                // Valid milliseconds timestamp (any date after ~2001)
                sdf.format(Date(leak.timestamp))
            }
            leak.timestamp > 1_000_000_000L -> {
                // Valid seconds timestamp — convert to milliseconds
                sdf.format(Date(leak.timestamp * 1000L))
            }
            else -> {
                // No valid timestamp stored in Firebase — show current real date/time
                // This replaces the old behaviour that showed raw leak.time (uptime string)
                sdf.format(Date(System.currentTimeMillis()))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
                1.dp,
                if (isActive) AlertRed.copy(alpha = 0.35f) else CardBorder,
                RoundedCornerShape(16.dp)
            )
            .clickable { expanded = !expanded }
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Status + severity
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(statusColor.copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text          = "${if (isActive) "🚨" else if (isResolved) "✅" else "ℹ️"} ${leak.status.uppercase()}",
                                fontSize      = 10.sp,
                                fontWeight    = FontWeight.Bold,
                                color         = statusColor,
                                letterSpacing = 0.8.sp
                            )
                        }
                        if (isActive && leak.severity.isNotEmpty()) {
                            val sevColor = when (leak.severity) {
                                "HIGH"   -> AlertRed
                                "MEDIUM" -> WarnAmber
                                else     -> SafeGreen
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(sevColor.copy(alpha = 0.12f))
                                    .border(1.dp, sevColor.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text       = leak.severity,
                                    fontSize   = 10.sp,
                                    color      = sevColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(text = "📍 ${leak.area}",     fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text(text = "🗺️ ${leak.wardName}", fontSize = 12.sp, color = WaterCyan)
                    Text(
                        text       = "🕐 $formattedTime",
                        fontSize   = 12.sp,
                        color      = TextDim,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Text(text = if (expanded) "▲" else "▼", fontSize = 12.sp, color = TextDim)
            }

            AnimatedVisibility(visible = expanded, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = Color(0x1AFFFFFF))

                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Flow sensor
                        SensorReadingMiniCard(
                            modifier   = Modifier.weight(1f),
                            icon       = "🌊",
                            label      = "FLOW SENSOR",
                            value      = "${String.format("%.2f", leak.flowValue)} ${leak.flowUnit}",
                            isCritical = leak.flowValue > 2.0
                        )
                        // Moisture sensor
                        SensorReadingMiniCard(
                            modifier   = Modifier.weight(1f),
                            icon       = "💧",
                            label      = "MOISTURE",
                            value      = "${String.format("%.1f", leak.moistureValue)} ${leak.moistureUnit}",
                            isCritical = leak.moistureValue > 60.0
                        )
                    }

                    DetailRow(label = "Latitude",  value = String.format("%.6f°", leak.latitude))
                    DetailRow(label = "Longitude", value = String.format("%.6f°", leak.longitude))

                    // Buttons
                    Row(
                        modifier              = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Map button
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(WaterCyan.copy(alpha = 0.12f))
                                .border(1.dp, WaterCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .clickable {
                                    onViewMap(leak.latitude, leak.longitude, leak.area, leak.wardName)
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "🗺️ View Map", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WaterCyan)
                        }

                        // ✅ Mark as Resolved Button
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SafeGreen.copy(alpha = 0.15f))
                                    .border(1.dp, SafeGreen, RoundedCornerShape(12.dp))
                                    .clickable { onResolve(leak) }
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = "✅ Resolve", color = SafeGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SensorReadingMiniCard(modifier: Modifier = Modifier, icon: String, label: String, value: String, isCritical: Boolean) {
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
            Text(text = label, fontSize = 8.sp, color = TextFaint, letterSpacing = 1.sp)
            Text(
                text       = value,
                fontSize   = 14.sp,
                fontWeight = FontWeight.Bold,
                color      = if (isCritical) Color(0xFFFF5252) else WaterCyan,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun SensorsSection(sensorList: List<SensorRecord>, selectedWard: String) {
    // "Ward 1 - Karur Town" -> "ward_1"
    val wardIdFilter = selectedWard.lowercase().replace(Regex("^ward (\\d+).*"), "ward_$1")
    val filtered = sensorList.filter { selectedWard == "All Wards" || it.wardId == wardIdFilter }

    if (filtered.isEmpty()) {
        Box(
            modifier         = Modifier.fillMaxWidth().padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "No sensors registered yet", color = TextDim, fontSize = 14.sp)
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        filtered.forEach { sensor -> SensorCard(sensor = sensor) }
    }
}

@Composable
fun SensorCard(sensor: SensorRecord) {
    val statusColor = when (sensor.status) {
        "active" -> SafeGreen
        "fault"  -> AlertRed
        else     -> WarnAmber
    }
    val typeIcon = when (sensor.type) {
        "flow"     -> "🌊"
        "moisture" -> "💧"
        "pressure" -> "📊"
        "acoustic" -> "🔊"
        else       -> "📡"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WaterMid)
            .border(1.dp, statusColor.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(14.dp)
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
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusColor.copy(alpha = 0.12f))
                        .border(1.dp, statusColor.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = typeIcon, fontSize = 22.sp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text       = sensor.type.uppercase(),
                        fontSize   = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color      = Color.White
                    )
                    Text(text = "📍 ${sensor.location}", fontSize = 11.sp, color = TextDim)
                    Text(
                        text       = "${String.format("%.2f", sensor.lastValue)} ${sensor.unit}",
                        fontSize   = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color      = WaterCyan,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusColor.copy(alpha = 0.15f))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text          = sensor.status.uppercase(),
                    fontSize      = 10.sp,
                    fontWeight    = FontWeight.Bold,
                    color         = statusColor,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

// ── Stat Card ─────────────────────────────────────────────────────────────────
@Composable
fun StatCard(modifier: Modifier, icon: String, value: String, label: String, color: Color) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(WaterMid)
            .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Column {
            Text(text = icon, fontSize = 24.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                text       = value,
                fontSize   = 28.sp,
                fontWeight = FontWeight.Bold,
                color      = color,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text          = label.uppercase(),
                fontSize      = 9.sp,
                color         = TextFaint,
                letterSpacing = 1.sp,
                modifier      = Modifier.padding(top = 2.dp)
            )
        }
    }
}

// ── Empty State ───────────────────────────────────────────────────────────────
@Composable
fun EmptyState() {
    Box(
        modifier         = Modifier.fillMaxWidth().padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = "💧", fontSize = 52.sp)
            Text(
                text       = "No Leaks Detected",
                fontSize   = 18.sp,
                fontWeight = FontWeight.Bold,
                color      = Color.White
            )
            Text(
                text     = "All systems running normally",
                fontSize = 13.sp,
                color    = TextDim
            )
        }
    }
}

// ── Detail Row ────────────────────────────────────────────────────────────────
@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier              = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 12.sp, color = TextFaint)
        Text(text = value,  fontSize = 12.sp, color = TextDim, fontFamily = FontFamily.Monospace)
    }
}

// ── Filter Bottom Sheet ───────────────────────────────────────────────────────
@Composable
fun FilterBottomSheet(currentFilter: Int, onFilterChange: (Int) -> Unit, onDismiss: () -> Unit) {
    val options = listOf(5, 10, 20, 50, 100)
    Box(
        modifier         = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(WaterMid)
                .clickable(enabled = false) {}
                .padding(24.dp)
        ) {
            Column {
                Text(text = "Show Records", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(16.dp))
                options.forEach { count ->
                    val isSelected = count == currentFilter
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) WaterCyan.copy(alpha = 0.2f) else Color.Transparent)
                            .border(1.dp, if (isSelected) WaterCyan else CardBorder, RoundedCornerShape(12.dp))
                            .clickable { onFilterChange(count); onDismiss() }
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier              = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            Text(
                                text       = "Last $count leaks",
                                fontSize   = 16.sp,
                                color      = if (isSelected) WaterCyan else Color.White,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            if (isSelected) Text(text = "✓", fontSize = 18.sp, color = WaterCyan)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}