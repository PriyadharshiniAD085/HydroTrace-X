package com.example.hydrotracex

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.unit.sp

// ── Colors ────────────────────────────────────────────────────────────────────
private val WaterDeep  = Color(0xFF0A1628)
private val WaterMid   = Color(0xFF0D2240)
private val WaterCyan  = Color(0xFF00BCD4)
private val WaterBlue  = Color(0xFF0277BD)
private val SafeGreen  = Color(0xFF00E676)
private val MuniGold   = Color(0xFFFFD600)
private val PublicTeal = Color(0xFF00BFA5)
private val TextDim    = Color(0x99FFFFFF)
private val TextFaint  = Color(0x66FFFFFF)

enum class UserRole { MUNICIPAL, PUBLIC }

class RoleSelectionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }

        val serviceIntent = Intent(this, LeakNotificationService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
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
                RoleSelectionScreen(
                    onRoleSelected = { role ->
                        val intent = Intent(this, LoginActivity::class.java)
                        intent.putExtra("role", role.name)
                        startActivity(intent)
                    }
                )
            }
        }
    }
}

@Composable
fun RoleSelectionScreen(
    onRoleSelected: (UserRole) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "bg")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue  = 0.3f,
        targetValue   = 0.7f,
        animationSpec = infiniteRepeatable(
            animation  = tween(2500, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ), label = "glow"
    )
    val dropletY by infiniteTransition.animateFloat(
        initialValue  = -80f,
        targetValue   = 900f,
        animationSpec = infiniteRepeatable(
            animation  = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "drop"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(WaterDeep, Color(0xFF071020), WaterMid))
            )
    ) {
        // Background droplets
        Box(
            modifier = Modifier
                .offset(x = 60.dp, y = dropletY.dp)
                .size(50.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(listOf(WaterCyan.copy(alpha = 0.1f), Color.Transparent))
                )
        )
        Box(
            modifier = Modifier
                .offset(x = 280.dp, y = (dropletY - 200).dp)
                .size(35.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(listOf(PublicTeal.copy(alpha = 0.08f), Color.Transparent))
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.height(40.dp))

            // Animated logo
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(WaterCyan.copy(alpha = glowAlpha * 0.4f), Color.Transparent)
                        )
                    )
                    .border(2.dp, WaterCyan.copy(alpha = glowAlpha * 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "💧", fontSize = 55.sp)
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text       = "HydroTrace-X",
                fontSize   = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                color      = Color.White,
                textAlign  = TextAlign.Center
            )
            Text(
                text          = "WATER LEAKAGE MONITORING",
                fontSize      = 11.sp,
                color         = WaterCyan,
                textAlign     = TextAlign.Center,
                letterSpacing = 2.sp,
                modifier      = Modifier.padding(top = 4.dp)
            )

            Spacer(Modifier.height(16.dp))

            // Live status pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x1A00BCD4))
                    .border(1.dp, WaterCyan.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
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
                    text          = "WATER LEAKAGE MONITORING",
                    fontSize      = 10.sp,
                    color         = TextDim,
                    fontFamily    = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }

            Spacer(Modifier.height(50.dp))

            Text(
                text       = "Select Your Access Type",
                fontSize   = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color      = Color.White,
                textAlign  = TextAlign.Center
            )
            Text(
                text      = "Select Your Access Type" ,
                fontSize  = 13.sp,
                color     = TextDim,
                textAlign = TextAlign.Center,
                modifier  = Modifier.padding(top = 6.dp)
            )

            Spacer(Modifier.height(28.dp))

            // Municipal Card
            RoleCard(
                icon        = "🏛️",
                title       = "Municipal Officer",
                subtitle    = "Full system access",
                accentColor = MuniGold,
                onClick     = { onRoleSelected(UserRole.MUNICIPAL) }
            )

            Spacer(Modifier.height(16.dp))

            // Public Card
            RoleCard(
                icon        = "👤",
                title       = "Public User",
                subtitle    = "Ward-based access",
                accentColor = PublicTeal,
                onClick     = { onRoleSelected(UserRole.PUBLIC) }
            )

            Spacer(Modifier.height(40.dp))

            Text(
                text     = "Powered by Firebase Real-time Database",
                fontSize = 11.sp,
                color    = TextFaint,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun RoleCard(
    icon: String,
    title: String,
    subtitle: String,
    accentColor: Color,
    features: List<String> = emptyList(),
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue   = if (isPressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label         = "cardScale"
    )
    val borderAlpha by animateFloatAsState(
        targetValue   = if (isPressed) 0.9f else 0.35f,
        animationSpec = tween(150),
        label         = "borderAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        accentColor.copy(alpha = 0.08f),
                        WaterMid
                    )
                )
            )
            .border(1.5.dp, accentColor.copy(alpha = borderAlpha), RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication        = LocalIndication.current,
                onClick           = onClick
            )
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Header
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accentColor.copy(alpha = 0.15f))
                        .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = icon, fontSize = 28.sp)
                }
                Column {
                    Text(
                        text       = title,
                        fontSize   = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color      = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(accentColor.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text          = subtitle.uppercase(),
                            fontSize      = 9.sp,
                            color         = accentColor,
                            fontFamily    = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }

            // Feature chips — split into rows of 2
            if (features.isNotEmpty()) {
                val chunked = features.chunked(2)
                chunked.forEach { rowItems ->
                    Row(
                        modifier              = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { feature ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accentColor.copy(alpha = 0.1f))
                                    .border(1.dp, accentColor.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text       = feature,
                                    fontSize   = 10.sp,
                                    color      = accentColor.copy(alpha = 0.9f),
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }

            // Tap to login row
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Text(
                    text       = "Tap to login  →",
                    fontSize   = 12.sp,
                    color      = accentColor,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
