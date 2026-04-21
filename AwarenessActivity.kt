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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val WaterDeep  = Color(0xFF0A1628)
private val WaterMid   = Color(0xFF0D2240)
private val WaterCyan  = Color(0xFF00BCD4)
private val WaterBlue  = Color(0xFF0277BD)
private val SafeGreen  = Color(0xFF00E676)
private val AlertRed   = Color(0xFFFF3D57)
private val WarnAmber  = Color(0xFFFFAB00)
private val TextDim    = Color(0x66FFFFFF)
private val TextFaint  = Color(0x33FFFFFF)
private val CardBorder = Color(0x3300BCD4)

data class LeakCause(val icon: String, val title: String, val description: String, val riskLevel: RiskLevel)

enum class RiskLevel(val label: String, val color: Color) {
    HIGH("HIGH RISK", Color(0xFFFF3D57)),
    MEDIUM("MEDIUM RISK", Color(0xFFFFAB00)),
    LOW("LOW RISK", Color(0xFF00E676))
}

data class PipelineFact(val icon: String, val headline: String, val detail: String)
data class DetectionMethod(val icon: String, val method: String, val description: String, val accuracy: Int)
data class ResponseProtocol(val step: Int, val icon: String, val action: String, val detail: String)

private val leakCauses = listOf(
    LeakCause("⚙️", "Material Corrosion", "Prolonged submersion causes electrochemical corrosion on metal pipelines, thinning pipe walls over time and leading to micro-fractures that grow into full leaks.", RiskLevel.HIGH),
    LeakCause("🌊", "Hydrostatic Pressure Spikes", "Sudden changes in water flow velocity create pressure surges (water hammer effect) that exceed pipeline design limits, causing joint separations or ruptures.", RiskLevel.HIGH),
    LeakCause("🌍", "Seabed Movement & Erosion", "Underwater sediment shifts, seismic activity, or tidal erosion can displace pipeline supports, creating stress points and bending loads on rigid pipe sections.", RiskLevel.MEDIUM),
    LeakCause("🔩", "Joint & Weld Failures", "Poorly sealed pipe joints or fatigued weld points are the most common leak origin. Cyclic pressure over years causes micro-crack propagation at these weak zones.", RiskLevel.HIGH),
    LeakCause("⚓", "External Physical Impact", "Anchors, underwater drilling equipment, or marine vehicle collisions can cause immediate structural damage to exposed pipeline sections.", RiskLevel.MEDIUM),
    LeakCause("🦠", "Microbiologically Induced Corrosion", "Sulphate-reducing bacteria in marine environments produce hydrogen sulphide, which aggressively corrodes pipeline steel from the inside and outside simultaneously.", RiskLevel.LOW)
)

private val pipelineFacts = listOf(
    PipelineFact("🌐", "3.5 Million km of Pipelines", "The global underwater pipeline network spans over 3.5 million kilometres — enough to wrap around Earth more than 87 times."),
    PipelineFact("💧", "Billions Lost to Leaks Annually", "Undetected underwater pipeline leaks cost the global water and oil industry over 50 billion dollars annually in lost resources and environmental penalties."),
    PipelineFact("📡", "Pressure Drop = First Signal", "A drop of just 0.2 bar in pipeline pressure can indicate a significant leak event — making real-time pressure monitoring the most critical early-warning tool."),
    PipelineFact("🐠", "Marine Ecosystem Threat", "Even small fuel or chemical pipeline leaks can devastate marine ecosystems within a 2 km radius, affecting coral reefs, fisheries, and aquatic biodiversity."),
    PipelineFact("🔊", "Sound Travels in Pipes", "Acoustic leak detection uses sound wave sensors that can pinpoint a leak location to within 1 metre accuracy — even at depths of 500m below the surface."),
    PipelineFact("⏱️", "Response Time is Critical", "Every 15-minute delay in leak response can double the volume of loss. Automated detection systems reduce average response time from hours to under 90 seconds.")
)

private val detectionMethods = listOf(
    DetectionMethod("📊", "Pressure Differential Monitoring", "Continuously compares upstream and downstream pressure. A sustained drop beyond threshold triggers an immediate leak alert.", 91),
    DetectionMethod("🔊", "Acoustic Emission Sensing", "Hydrophone sensors detect the unique high-frequency sound signature of water or fluid escaping through a pipe wall.", 96),
    DetectionMethod("🌡️", "Thermal Infrared Imaging", "Leaking fluid creates temperature anomalies in surrounding water. IR cameras mounted on ROVs detect these plumes in shallow pipelines.", 84),
    DetectionMethod("⚡", "Flow Rate Imbalance (SCADA)", "SCADA systems compare inlet vs outlet flow rates in real time. A persistent imbalance beyond 2% signals a probable leak zone.", 88)
)

private val responseProtocols = listOf(
    ResponseProtocol(1, "🚨", "Immediate Alert Dispatch", "System triggers automated alerts to control room, field engineers, and emergency response teams within seconds of detection."),
    ResponseProtocol(2, "🔒", "Isolate Affected Segment", "Remote-actuated isolation valves on both sides of the leak zone are closed to contain the spill and stop further loss."),
    ResponseProtocol(3, "🤿", "ROV / Diver Deployment", "Remotely Operated Vehicles or trained dive teams are dispatched to visually confirm the leak location and assess structural damage."),
    ResponseProtocol(4, "🛠️", "Emergency Pipe Repair", "Clamp seals, epoxy wraps, or full pipe section replacement is performed based on severity. Structural integrity testing follows repair."),
    ResponseProtocol(5, "✅", "System Recommission", "Pressure test and flow verification confirm successful repair. Isolation valves reopen and the segment is returned to normal operation.")
)

class AwarenessActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = WaterBlue, secondary = WaterCyan, background = WaterDeep, surface = WaterMid)) {
                AwarenessScreen(onBack = { finish() })
            }
        }
    }
}

@Composable
fun AwarenessScreen(onBack: () -> Unit) {
    var currentFactIndex by remember { mutableIntStateOf(0) }
    var expandedCause    by remember { mutableStateOf<Int?>(null) }
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Causes", "Detection", "Response")

    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            currentFactIndex = (currentFactIndex + 1) % pipelineFacts.size
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(WaterDeep)) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            AwarenessHeader(onBack = onBack)
            RotatingFactCard(fact = pipelineFacts[currentFactIndex], index = currentFactIndex)
            PipelineStatsRow()
            SectionLabel(text = "KNOWLEDGE BASE")
            TabSelector(tabs = tabs, selectedIndex = selectedTabIndex, onSelect = { selectedTabIndex = it })
            when (selectedTabIndex) {
                0 -> leakCauses.forEachIndexed { index, cause ->
                    LeakCauseCard(cause = cause, isExpanded = expandedCause == index, onToggle = { expandedCause = if (expandedCause == index) null else index })
                }
                1 -> { SectionLabel(text = "SENSOR TECHNOLOGIES"); detectionMethods.forEach { DetectionMethodCard(method = it) } }
                2 -> { SectionLabel(text = "EMERGENCY RESPONSE PROTOCOL"); responseProtocols.forEach { ResponseProtocolCard(protocol = it) } }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun AwarenessHeader(onBack: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "awarenessHeader")
    val dotAlpha by infiniteTransition.animateFloat(initialValue = 1f, targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse), label = "dotAlpha")

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x1A00BCD4)).border(1.dp, Color(0x4000BCD4), RoundedCornerShape(12.dp)).clickable { onBack() }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(text = "← Back", fontSize = 12.sp, color = WaterCyan, fontFamily = FontFamily.Monospace)
            }
            Row(modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Color(0x1A00BCD4)).border(1.dp, Color(0x4000BCD4), RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(WarnAmber.copy(alpha = dotAlpha)))
                Text(text = "PIPELINE INTEL", fontSize = 10.sp, color = WaterCyan, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
            }
        }
        Text(text = "Pipeline Leak", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center)
        Text(text = "Awareness", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = WaterCyan, textAlign = TextAlign.Center, modifier = Modifier.offset(y = (-8).dp))
        Text(text = "Understand causes, detection methods & emergency protocols for underwater pipeline leaks", fontSize = 12.sp, color = TextDim, textAlign = TextAlign.Center, lineHeight = 18.sp)
    }
}

@Composable
fun RotatingFactCard(fact: PipelineFact, index: Int) {
    AnimatedContent(
        targetState = index,
        transitionSpec = {
            (fadeIn(tween(500)) + slideInVertically { it / 4 }) togetherWith
                    (fadeOut(tween(300)) + slideOutVertically { -it / 4 })
        },
        label = "factCard"
    ) { currentIndex ->
        val currentFact = pipelineFacts[currentIndex]
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF0A2A40), Color(0xFF062030))))
                .border(1.dp, Color(0x5500BCD4), RoundedCornerShape(20.dp)).padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "📡", fontSize = 13.sp)
                    Text(text = "DID YOU KNOW?", fontSize = 10.sp, color = WaterCyan, fontFamily = FontFamily.Monospace, letterSpacing = 1.5.sp)
                }
                Text(text = currentFact.headline, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Text(text = currentFact.icon, fontSize = 22.sp)
                    Text(text = currentFact.detail, fontSize = 13.sp, color = TextDim, lineHeight = 20.sp)
                }
            }
        }
    }
}

@Composable
fun PipelineStatsRow() {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PipelineStatCard(Modifier.weight(1f), "🌊", "500m", unitLabel = "max depth", "MONITORING RANGE", WaterCyan)
        PipelineStatCard(Modifier.weight(1f), "⚡", "90s", unitLabel = "response", "DETECTION TO ALERT", SafeGreen)
    }
}

@Composable
fun PipelineStatCard(modifier: Modifier, icon: String, value: String, unitLabel: String, label: String, color: Color) {
    Box(modifier = modifier.clip(RoundedCornerShape(16.dp)).background(WaterMid).border(1.dp, CardBorder, RoundedCornerShape(16.dp))) {
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(Brush.horizontalGradient(listOf(color, Color.Transparent))))
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = icon, fontSize = 20.sp)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(text = value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White, fontFamily = FontFamily.Monospace)
                Text(text = " ${"$"}unitLabel", fontSize = 11.sp, color = color, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 3.dp))
            }
            Text(text = label, fontSize = 9.sp, color = TextFaint, letterSpacing = 1.5.sp)
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.width(3.dp).height(14.dp).clip(RoundedCornerShape(2.dp)).background(WaterCyan))
        Text(text = text, fontSize = 10.sp, color = WaterCyan, fontFamily = FontFamily.Monospace, letterSpacing = 1.5.sp)
    }
}

@Composable
fun TabSelector(tabs: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(WaterMid).border(1.dp, CardBorder, RoundedCornerShape(14.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        tabs.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            val bgColor by animateColorAsState(if (isSelected) WaterBlue else Color.Transparent, tween(250), label = "tabBg$index")
            val textColor by animateColorAsState(if (isSelected) Color.White else TextDim, tween(250), label = "tabText$index")
            Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(bgColor).clickable { onSelect(index) }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(text = label, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal, color = textColor, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
fun LeakCauseCard(cause: LeakCause, isExpanded: Boolean, onToggle: () -> Unit) {
    val borderColor by animateColorAsState(if (isExpanded) cause.riskLevel.color.copy(alpha = 0.6f) else CardBorder, tween(300), label = "causeBorder")
    val cardBg by animateColorAsState(if (isExpanded) cause.riskLevel.color.copy(alpha = 0.07f) else WaterMid, tween(300), label = "causeBg")

    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(cardBg).border(1.dp, borderColor, RoundedCornerShape(16.dp)).clickable { onToggle() }.padding(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text(text = cause.icon, fontSize = 24.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = cause.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(cause.riskLevel.color.copy(alpha = 0.15f)).border(1.dp, cause.riskLevel.color.copy(alpha = 0.4f), RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp)) {
                            Text(text = cause.riskLevel.label, fontSize = 9.sp, color = cause.riskLevel.color, fontFamily = FontFamily.Monospace, letterSpacing = 1.sp)
                        }
                    }
                }
                Text(text = if (isExpanded) "▲" else "▼", fontSize = 11.sp, color = TextDim)
            }
            AnimatedVisibility(visible = isExpanded, enter = fadeIn(tween(200)) + expandVertically(tween(250)), exit = fadeOut(tween(150)) + shrinkVertically(tween(200))) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = Color(0x1AFFFFFF), thickness = 1.dp)
                    Text(text = cause.description, fontSize = 13.sp, color = TextDim, lineHeight = 20.sp)
                }
            }
        }
    }
}

@Composable
fun DetectionMethodCard(method: DetectionMethod) {
    val animatedAccuracy by animateFloatAsState(method.accuracy / 100f, tween(900, easing = FastOutSlowInEasing), label = "accuracy")
    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(WaterMid).border(1.dp, CardBorder, RoundedCornerShape(16.dp)).padding(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text = method.icon, fontSize = 24.sp)
                Text(text = method.method, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
            }
            Text(text = method.description, fontSize = 12.sp, color = TextDim, lineHeight = 18.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "ACCURACY", fontSize = 9.sp, color = TextFaint, fontFamily = FontFamily.Monospace, letterSpacing = 1.2.sp)
                Box(modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x1AFFFFFF))) {
                    Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(animatedAccuracy).clip(RoundedCornerShape(8.dp)).background(Brush.horizontalGradient(listOf(WaterBlue, WaterCyan))))
                }
                Text(text = "${method.accuracy}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WaterCyan, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
fun ResponseProtocolCard(protocol: ResponseProtocol) {
    val stepColor = when (protocol.step) { 1 -> AlertRed; 2 -> WarnAmber; 3, 4 -> WaterCyan; else -> SafeGreen }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(stepColor.copy(alpha = 0.15f)).border(1.5.dp, stepColor.copy(alpha = 0.6f), CircleShape), contentAlignment = Alignment.Center) {
                Text(text = "${protocol.step}", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = stepColor, fontFamily = FontFamily.Monospace)
            }
            if (protocol.step < responseProtocols.size) {
                Box(modifier = Modifier.width(1.dp).height(20.dp).background(Color(0x2200BCD4)))
            }
        }
        Box(modifier = Modifier.weight(1f).padding(bottom = if (protocol.step < responseProtocols.size) 8.dp else 0.dp).clip(RoundedCornerShape(14.dp)).background(WaterMid).border(1.dp, stepColor.copy(alpha = 0.25f), RoundedCornerShape(14.dp)).padding(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text = protocol.icon, fontSize = 18.sp)
                    Text(text = protocol.action, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Text(text = protocol.detail, fontSize = 12.sp, color = TextDim, lineHeight = 18.sp)
            }
        }
    }
}