package com.example.hydrotracex

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import kotlin.math.abs
import kotlin.math.roundToInt

// ── Colors ────────────────────────────────────────────────────────────────────
private val WaterDeep    = Color(0xFF0A1628)
private val WaterMid     = Color(0xFF0D2240)
private val WaterCyan    = Color(0xFF00BCD4)
private val WaterBlue    = Color(0xFF0277BD)
private val AlertRed     = Color(0xFFFF3D57)
private val SafeGreen    = Color(0xFF00E676)
private val WarnYellow   = Color(0xFFFFD600)
private val PurpleAccent = Color(0xFF7C4DFF)
private val TextDim      = Color(0x99FFFFFF)
private val CardBg       = Color(0xFF0D2240)

// ── Data model ────────────────────────────────────────────────────────────────
data class WardAnalytics(
    val wardId:        String,
    val wardName:      String,
    val flowValue:     Double,
    val moistureValue: Double,
    val pressureDrop:  Double,
    val pipelineLength:Double = 8.0
)

private val FALLBACK_DATA = listOf(
    WardAnalytics("ward_1", "Karur Town",     1.2, 38.0,  8.5),
    WardAnalytics("ward_2", "Punnamchatram",  1.5, 45.0, 11.0),
    WardAnalytics("ward_3", "Vengamedu",      4.7, 91.0, 38.5),
    WardAnalytics("ward_4", "Thanthonimalai", 1.1, 35.0,  7.2),
    WardAnalytics("ward_5", "Palakarai",      1.8, 52.0, 13.5)
)

private const val FIREBASE_URL =
    "https://hydrotrace-x-a69af-default-rtdb.asia-southeast1.firebasedatabase.app"

// ── Activity ──────────────────────────────────────────────────────────────────
class AnalyticsActivity : ComponentActivity() {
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
                AnalyticsScreen(onBack = { finish() })
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// ROOT SCREEN
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun AnalyticsScreen(onBack: () -> Unit) {

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var isLoading   by rememberSaveable { mutableStateOf(true) }
    val wards       = remember { mutableStateListOf<WardAnalytics>() }
    val scope       = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        scope.launch {
            val data = fetchAnalyticsData()
            wards.clear()
            wards.addAll(data)
            isLoading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WaterDeep)
    ) {
        // ── Header ───────────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(WaterDeep, WaterMid)))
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
                            .clickable { onBack() }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text("← Back", fontSize = 12.sp, color = WaterCyan,
                            fontFamily = FontFamily.Monospace)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(PurpleAccent.copy(alpha = 0.12f))
                            .border(1.dp, PurpleAccent.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text("🤖  AI ANALYTICS", fontSize = 10.sp, color = PurpleAccent,
                            fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                    }
                }
                Text("Analytics", fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold, color = Color.White)
                Text("📍 Localize · ⚡ Leak Score · 🤖 Prediction",
                    fontSize = 13.sp, color = WaterCyan)
            }
        }

        // ── Tab buttons ───────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("📍 Localize", "⚡ Leak Score", "🤖 Prediction")
                .forEachIndexed { index, label ->
                    val active = selectedTab == index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (active) WaterCyan.copy(alpha = 0.18f) else WaterMid
                            )
                            .border(
                                1.dp,
                                if (active) WaterCyan else WaterCyan.copy(alpha = 0.15f),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedTab = index }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text       = label,
                            fontSize   = 10.sp,
                            color      = if (active) WaterCyan else TextDim,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            textAlign  = TextAlign.Center
                        )
                    }
                }
        }

        // ── Tab content ───────────────────────────────────────────────────────
        Box(modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
        ) {
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = WaterCyan, strokeWidth = 2.dp)
                        Text("Loading sensor data…", fontSize = 12.sp,
                            color = TextDim, fontFamily = FontFamily.Monospace)
                    }
                }
            } else {
                when (selectedTab) {
                    0 -> LocalizationTab(wards)
                    1 -> LeakScoreTab(wards)
                    2 -> PredictionTab(wards)
                }
            }
        }
    }
}

@Composable
fun LocalizationTab(wards: List<WardAnalytics>) {
    LazyColumn(
        modifier            = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding      = PaddingValues(vertical = 16.dp)
    ) {
        //item {
            //AnalyticsInfoCard(title = "LEAK LOCALIZATION ALGORITHM", body = "Flow difference between Sensor A and B estimates the leak position.\n\nFormula:  LeakPos = (FlowA / (FlowA + FlowB)) × PipelineLength")
        //}
        items(wards) { ward ->
            LocalizationCard(ward)
        }
    }
}

@Composable
fun LocalizationCard(ward: WardAnalytics) {
    val flowA       = ward.flowValue
    val flowB       = maxOf(0.1, flowA - (ward.flowValue * 0.35 + ward.pressureDrop * 0.1))
    val flowDiff    = abs(flowA - flowB)
    val hasLeak     = flowDiff > 0.5
    val leakRatio   = if (hasLeak) (flowA / (flowA + flowB)).toFloat().coerceIn(0.1f, 0.9f) else 0f
    val leakKm      = leakRatio * ward.pipelineLength
    val borderColor = if (hasLeak) AlertRed.copy(alpha = 0.5f) else WaterCyan.copy(alpha = 0.2f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardBg)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("🗺️ ${ward.wardName}", fontSize = 13.sp,
                fontWeight = FontWeight.Bold, color = Color.White)
            AChip(if (hasLeak) "LEAK LOCATED" else "NORMAL",
                if (hasLeak) AlertRed else SafeGreen)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AMini("Sensor A", "%.2f L/s".format(flowA),    WaterCyan,  Modifier.weight(1f))
            AMini("Sensor B", "%.2f L/s".format(flowB),    WaterCyan,  Modifier.weight(1f))
            AMini("Δ Flow",   "%.2f L/s".format(flowDiff), if (hasLeak) AlertRed else SafeGreen, Modifier.weight(1f))
        }
        PipelineBar(leakRatio = if (hasLeak) leakRatio else null)
        if (hasLeak) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(AlertRed.copy(alpha = 0.1f))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Text("📍", fontSize = 16.sp)
                Column {
                    Text("Estimated Leak Position", fontSize = 11.sp,
                        color = AlertRed, fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold)
                    Text("%.2f km from Sensor A  (%.0f%% along pipeline)".format(leakKm, (leakRatio * 100).toDouble()),
                        fontSize = 11.sp, color = Color.White, fontFamily = FontFamily.Monospace)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment     = Alignment.CenterVertically) {
            Text("Pressure Drop:", fontSize = 10.sp, color = TextDim,
                fontFamily = FontFamily.Monospace)
            Text("%.1f kPa".format(ward.pressureDrop), fontSize = 10.sp,
                color = if (ward.pressureDrop > 15) WarnYellow else SafeGreen,
                fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun PipelineBar(leakRatio: Float?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF061020))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val pipeY = size.height / 2f
            val pipeH = 10.dp.toPx()
            drawRoundRect(
                color        = WaterBlue.copy(alpha = 0.4f),
                topLeft      = androidx.compose.ui.geometry.Offset(0f, pipeY - pipeH / 2),
                size         = androidx.compose.ui.geometry.Size(size.width, pipeH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f)
            )
            drawLine(WaterCyan.copy(alpha = 0.5f),
                androidx.compose.ui.geometry.Offset(0f, pipeY),
                androidx.compose.ui.geometry.Offset(size.width, pipeY), 2f, StrokeCap.Round)
            drawCircle(SafeGreen, 7f, androidx.compose.ui.geometry.Offset(16f, pipeY))
            drawCircle(SafeGreen, 7f, androidx.compose.ui.geometry.Offset(size.width - 16f, pipeY))
            if (leakRatio != null) {
                val lx = 16f + (size.width - 32f) * leakRatio
                drawCircle(AlertRed, 9f, androidx.compose.ui.geometry.Offset(lx, pipeY))
                drawCircle(AlertRed.copy(alpha = 0.3f), 18f,
                    androidx.compose.ui.geometry.Offset(lx, pipeY), style = Stroke(1.5f))
                drawLine(AlertRed.copy(alpha = 0.7f),
                    androidx.compose.ui.geometry.Offset(lx, pipeY + 9f),
                    androidx.compose.ui.geometry.Offset(lx, pipeY + 20f), 2f, StrokeCap.Round)
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("A", fontSize = 8.sp, color = SafeGreen,
                fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            if (leakRatio != null)
                Text("⚠ LEAK", fontSize = 8.sp, color = AlertRed,
                    fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            Text("B", fontSize = 8.sp, color = SafeGreen,
                fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// TAB 2 — LEAK SCORE
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun LeakScoreTab(wards: List<WardAnalytics>) {
    LazyColumn(
        modifier            = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding      = PaddingValues(vertical = 16.dp)
    ) {
        //item {
            //AnalyticsInfoCard(title = "MULTI-SENSOR FUSION MODEL", body = "LeakScore = 0.4×Flow + 0.3×Moisture + 0.3×Pressure\n\n< 0.3 Normal  |  0.3–0.6 Medium  |  > 0.6 High Leak")
        //}
        items(wards) { ward ->
            LeakScoreCard(ward)
        }
    }
}

@Composable
fun LeakScoreCard(ward: WardAnalytics) {
    val flowDev     = ((ward.flowValue - 2.0) / 4.0).coerceIn(0.0, 1.0)
    val moistureChg = ((ward.moistureValue - 60.0) / 40.0).coerceIn(0.0, 1.0)
    val pressureDev = (ward.pressureDrop / 50.0).coerceIn(0.0, 1.0)
    val score       = (0.4 * flowDev + 0.3 * moistureChg + 0.3 * pressureDev).coerceIn(0.0, 1.0)

    val (label, color) = when {
        score > 0.6 -> "HIGH LEAK DETECTED" to AlertRed
        score > 0.3 -> "MEDIUM LEAK DETECTED" to WarnYellow
        else        -> "NORMAL" to SafeGreen
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardBg)
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("⚡ ${ward.wardName}", fontSize = 13.sp,
                fontWeight = FontWeight.Bold, color = Color.White)
            AChip(label, color)
        }
        Box(Modifier.fillMaxWidth().height(8.dp)
            .clip(RoundedCornerShape(4.dp)).background(Color(0xFF061020))) {
            Box(Modifier.fillMaxWidth(score.toFloat()).fillMaxHeight()
                .clip(RoundedCornerShape(4.dp))
                .background(Brush.horizontalGradient(listOf(SafeGreen, WarnYellow, AlertRed))))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("0.0","0.3","0.6","1.0").forEach {
                Text(it, fontSize = 8.sp, color = TextDim, fontFamily = FontFamily.Monospace)
            }
        }
        AWeightBar("Flow Deviation",  flowDev.toFloat(),     0.4f, WaterCyan)
        AWeightBar("Moisture Change", moistureChg.toFloat(), 0.3f, PurpleAccent)
        AWeightBar("Pressure Drop",   pressureDev.toFloat(), 0.3f, WarnYellow)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("⚡ Leak Score", fontSize = 10.sp, color = TextDim,
                fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
            Text("%.3f".format(score), fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold, color = color,
                fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
fun AWeightBar(label: String, value: Float, weight: Float, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 9.sp, color = TextDim,
            fontFamily = FontFamily.Monospace, modifier = Modifier.width(110.dp))
        Box(Modifier.weight(1f).height(6.dp)
            .clip(RoundedCornerShape(3.dp)).background(Color(0xFF061020))) {
            Box(Modifier.fillMaxWidth(value.coerceIn(0f, 1f)).fillMaxHeight()
                .clip(RoundedCornerShape(3.dp)).background(color.copy(alpha = 0.7f)))
        }
        Text("x%.1f=%.2f".format(weight.toDouble(), (value * weight).toDouble()),
            fontSize = 9.sp, color = color, fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(72.dp), textAlign = TextAlign.End)
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// TAB 3 — PREDICTION
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun PredictionTab(wards: List<WardAnalytics>) {
    LazyColumn(
        modifier            = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding      = PaddingValues(vertical = 16.dp)
    ) {
        //item {
            //AnalyticsInfoCard(title = "AI LEAK PREDICTION ENGINE", body = "Rule-based risk engine using flow, moisture and pressure trends.\nForecasts pipeline failure risk for next 6h / 12h / 24h per ward.")
        //}
        items(wards) { ward ->
            PredictionCard(ward)
        }
    }
}

@Composable
fun PredictionCard(ward: WardAnalytics) {
    val flowDev     = ((ward.flowValue - 2.0) / 4.0).coerceIn(0.0, 1.0)
    val moistureDev = ((ward.moistureValue - 60.0) / 40.0).coerceIn(0.0, 1.0)
    val pressureDev = (ward.pressureDrop / 50.0).coerceIn(0.0, 1.0)
    val base        = 0.4 * flowDev + 0.3 * moistureDev + 0.3 * pressureDev

    val risk6h  = (base * 100).roundToInt().coerceIn(5, 95)
    val risk12h = (base * 115).roundToInt().coerceIn(5, 98)
    val risk24h = (base * 135).roundToInt().coerceIn(5, 99)

    val (riskLabel, riskColor) = when {
        risk24h >= 70 -> "HIGH RISK" to AlertRed
        risk24h >= 40 -> "MODERATE RISK" to WarnYellow
        else          -> "LOW RISK" to SafeGreen
    }

    val recommendation = when {
        risk24h >= 70 -> "⚠ Immediate inspection required.\nDeploy field crew within 2 hours."
        risk24h >= 40 -> "🔧 Schedule preventive maintenance\nwithin next 24 hours."
        else          -> "✅ Pipeline healthy.\nContinue standard monitoring."
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardBg)
            .border(1.dp, riskColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("🤖 ${ward.wardName}", fontSize = 13.sp,
                fontWeight = FontWeight.Bold, color = Color.White)
            AChip(riskLabel, riskColor)
        }
        Text("PIPELINE RISK FORECAST", fontSize = 9.sp, color = TextDim,
            fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
        ARiskBar("Next  6h", risk6h,  riskColor)
        ARiskBar("Next 12h", risk12h, riskColor)
        ARiskBar("Next 24h", risk24h, riskColor)
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$risk24h", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold,
                    color = riskColor, fontFamily = FontFamily.Monospace)
                Text("%", fontSize = 20.sp, color = riskColor,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(start = 2.dp))
                Text("  24h risk", fontSize = 12.sp, color = TextDim,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(start = 4.dp))
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(riskColor.copy(alpha = 0.08f))
                .border(1.dp, riskColor.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                .padding(12.dp)
        ) {
            Text(recommendation, fontSize = 11.sp, color = Color.White,
                fontFamily = FontFamily.Monospace, lineHeight = 18.sp)
        }
        Text("MODEL INPUTS", fontSize = 9.sp, color = TextDim,
            fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
        AFeatureRow("Flow Rate",     ward.flowValue,     "L/s", 2.0,  WaterCyan)
        AFeatureRow("Moisture",      ward.moistureValue, "%",   60.0, PurpleAccent)
        AFeatureRow("Pressure Drop", ward.pressureDrop,  "kPa", 15.0, WarnYellow)
    }
}

@Composable
fun ARiskBar(label: String, percent: Int, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 9.sp, color = TextDim,
            fontFamily = FontFamily.Monospace, modifier = Modifier.width(56.dp))
        Box(Modifier.weight(1f).height(8.dp)
            .clip(RoundedCornerShape(4.dp)).background(Color(0xFF061020))) {
            Box(Modifier.fillMaxWidth(percent / 100f).fillMaxHeight()
                .clip(RoundedCornerShape(4.dp)).background(color.copy(alpha = 0.8f)))
        }
        Text("$percent%", fontSize = 9.sp, color = color,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
    }
}

@Composable
fun AFeatureRow(name: String, value: Double, unit: String, threshold: Double, color: Color) {
    val above = value > threshold
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("• $name", fontSize = 10.sp, color = TextDim, fontFamily = FontFamily.Monospace)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("%.1f".format(value) + " $unit", fontSize = 10.sp,
                color = if (above) color else SafeGreen,
                fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            Text(if (above) "▲" else "▼", fontSize = 9.sp,
                color = if (above) AlertRed else SafeGreen)
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// SHARED COMPOSABLES
// ═════════════════════════════════════════════════════════════════════════════
@Composable
fun AnalyticsInfoCard(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0A1E38))
            .border(1.dp, WaterCyan.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, fontSize = 10.sp, color = WaterCyan, fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(body, fontSize = 11.sp, color = TextDim,
            fontFamily = FontFamily.Monospace, lineHeight = 17.sp)
    }
}

@Composable
fun AChip(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.15f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, fontSize = 9.sp, color = color,
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AMini(label: String, value: String, color: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF061020))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(label, fontSize = 8.sp, color = TextDim, fontFamily = FontFamily.Monospace)
        Text(value, fontSize = 12.sp, color = color,
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// DATA FETCH
// ═════════════════════════════════════════════════════════════════════════════
private val wardNames = mapOf(
    "ward_1" to "Karur Town",
    "ward_2" to "Punnamchatram",
    "ward_3" to "Vengamedu",
    "ward_4" to "Thanthonimalai",
    "ward_5" to "Palakarai"
)

private suspend fun fetchAnalyticsData(): List<WardAnalytics> =
    withContext(Dispatchers.IO) {
        try {
            val wardFlow     = mutableMapOf<String, Double>()
            val wardMoisture = mutableMapOf<String, Double>()

            val sensorsJson = URL("$FIREBASE_URL/sensors.json").readText()
            if (sensorsJson != "null") {
                val obj = JSONObject(sensorsJson)
                obj.keys().forEach { k ->
                    val s    = obj.getJSONObject(k)
                    val wid  = s.optString("wardId", "")
                    val type = s.optString("type", "")
                    val v    = s.optDouble("value", 0.0)
                    if (type == "flow")     wardFlow[wid]     = maxOf(wardFlow.getOrDefault(wid, 0.0), v)
                    if (type == "moisture") wardMoisture[wid] = maxOf(wardMoisture.getOrDefault(wid, 0.0), v)
                }
            }

            val leaksJson = URL("$FIREBASE_URL/leak_history.json").readText()
            if (leaksJson != "null") {
                val obj = JSONObject(leaksJson)
                obj.keys().forEach { k ->
                    val l   = obj.getJSONObject(k)
                    val wid = l.optString("wardId", "")
                    val f   = l.optDouble("flowValue", 0.0)
                    val m   = l.optDouble("moistureValue", 0.0)
                    if (f > 0) wardFlow[wid]     = maxOf(wardFlow.getOrDefault(wid, 0.0), f)
                    if (m > 0) wardMoisture[wid] = maxOf(wardMoisture.getOrDefault(wid, 0.0), m)
                }
            }

            wardNames.map { (wid, wname) ->
                val f = wardFlow.getOrDefault(wid, 0.8 + wid.last().digitToInt() * 0.3)
                val m = wardMoisture.getOrDefault(wid, 30.0 + wid.last().digitToInt() * 5.0)
                val p = ((f - 0.5) * 8.0 + (m - 30) * 0.2).coerceIn(2.0, 55.0)
                WardAnalytics(wid, wname, f, m, p)
            }
        } catch (_: Exception) {
            FALLBACK_DATA
        }
    }