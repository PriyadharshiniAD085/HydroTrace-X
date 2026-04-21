package com.example.hydrotracex

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

// ── Colors ────────────────────────────────────────────────────────────────────
private val WaterDeep  = Color(0xFF0A1628)
private val WaterMid   = Color(0xFF0D2240)
private val WaterCyan  = Color(0xFF00BCD4)
private val WaterBlue  = Color(0xFF0277BD)
private val SafeGreen  = Color(0xFF00E676)
private val AlertRed   = Color(0xFFFF3D57)
private val MuniGold   = Color(0xFFFFD600)
private val PublicTeal = Color(0xFF00BFA5)
private val TextDim    = Color(0x99FFFFFF)
private val TextFaint  = Color(0x66FFFFFF)

// Available wards - fetch from Firebase in production
val WARD_LIST = listOf(
    "Ward 1 - Karur Town",
    "Ward 2 - Punnamchatram",
    "Ward 3 - Vengamedu",
    "Ward 4 - Thanthonimalai",
    "Ward 5 - Palakarai"
)

class LoginActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val roleStr = intent.getStringExtra("role") ?: "MUNICIPAL"
        val role = UserRole.valueOf(roleStr)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary   = WaterBlue,
                    secondary = WaterCyan,
                    background = WaterDeep,
                    surface   = WaterMid
                )
            ) {
                LoginScreen(
                    role = role,
                    onBack = { finish() },
                    onMunicipalSuccess = {
                        startActivity(Intent(this, MainActivity::class.java).apply {
                            putExtra("role", "MUNICIPAL")
                        })
                        finish()
                    },
                    onPublicSuccess = { wardId, wardName, userName ->
                        startActivity(Intent(this, PublicHomeActivity::class.java).apply {
                            putExtra("wardId", wardId)
                            putExtra("wardName", wardName)
                            putExtra("userName", userName)
                        })
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun LoginScreen(
    role: UserRole,
    onBack: () -> Unit,
    onMunicipalSuccess: () -> Unit,
    onPublicSuccess: (String, String, String) -> Unit
) {
    val accentColor = if (role == UserRole.MUNICIPAL) MuniGold else PublicTeal
    val roleLabel   = if (role == UserRole.MUNICIPAL) "Municipal Officer" else "Public User"
    val roleIcon    = if (role == UserRole.MUNICIPAL) "🏛️" else "👤"

    // Municipal fields
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    // Public fields
    var phone    by remember { mutableStateOf("") }
    var name     by remember { mutableStateOf("") }
    var selectedWard by remember { mutableStateOf("") }
    var wardDropdownExpanded by remember { mutableStateOf(false) }

    var isLoading    by remember { mutableStateOf(false) }
    var showError    by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val focusManager   = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()

    // Dismiss error after 3s
    LaunchedEffect(showError) {
        if (showError) {
            delay(3000)
            showError = false
        }
    }

    // Animations
    val infiniteTransition = rememberInfiniteTransition(label = "login")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue  = 0.3f,
        targetValue   = 0.7f,
        animationSpec = infiniteRepeatable(
            animation  = tween(2000, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ), label = "glow"
    )

    fun handleMunicipalLogin() {
        isLoading = true
        // 100% local check — no network call
        if (username == "admin" && password == "1234") {
            isLoading = false
            onMunicipalSuccess()
        } else {
            isLoading    = false
            showError    = true
            errorMessage = "Invalid username or password"
        }
    }

    fun handlePublicLogin() {
        if (phone.length < 10) {
            showError    = true
            errorMessage = "Enter a valid 10-digit phone number"
            return
        }
        if (selectedWard.isEmpty()) {
            showError    = true
            errorMessage = "Please select your ward"
            return
        }
        if (name.isEmpty()) {
            showError    = true
            errorMessage = "Please enter your name"
            return
        }

        coroutineScope.launch {
            isLoading = true
            delay(400)
            val wardId = Regex("(?i)^ward (\\d+).*").replace(selectedWard, "ward_$1")

            // ── Try to save to Firebase, but don't block on it ─────────────
            try {
                val db  = FirebaseDatabase.getInstance("https://hydrotrace-x-a69af-default-rtdb.asia-southeast1.firebasedatabase.app")
                val ref = db.getReference("users/public")
                val newUser = hashMapOf(
                    "phone"     to phone,
                    "name"      to name,
                    "wardId"    to wardId,
                    "wardName"  to selectedWard,
                    "role"      to "public",
                    "createdAt" to System.currentTimeMillis()
                )
                ref.push().setValue(newUser)
                    .addOnSuccessListener { android.util.Log.d("HYDRO", "Public user saved OK") }
                    .addOnFailureListener { e -> android.util.Log.e("HYDRO", "Public user save FAILED: ${e.message}") }
            } catch (e: Exception) {
                // Ignore Firebase errors - proceed anyway
            }
            isLoading = false
            onPublicSuccess(wardId, selectedWard, name)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(WaterDeep, Color(0xFF071020), WaterMid))
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))

            // Back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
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
            }

            Spacer(Modifier.height(32.dp))

            // Role icon
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(listOf(accentColor.copy(alpha = glowAlpha * 0.3f), Color.Transparent))
                    )
                    .border(2.dp, accentColor.copy(alpha = glowAlpha * 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = roleIcon, fontSize = 44.sp)
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text       = roleLabel,
                fontSize   = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color      = Color.White
            )
            Text(
                text      = if (role == UserRole.MUNICIPAL) "Secure staff login" else "Register or login with your phone",
                fontSize  = 13.sp,
                color     = accentColor,
                textAlign = TextAlign.Center,
                modifier  = Modifier.padding(top = 4.dp)
            )

            Spacer(Modifier.height(40.dp))

            if (role == UserRole.MUNICIPAL) {
                // ── Municipal Login ──────────────────────────────────────────
                HydroTextField(
                    value         = username,
                    onValueChange = { username = it },
                    label         = "Username",
                    icon          = "👤",
                    accentColor   = accentColor,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction    = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    )
                )
                Spacer(Modifier.height(16.dp))
                HydroTextField(
                    value            = password,
                    onValueChange    = { password = it },
                    label            = "Password",
                    icon             = "🔒",
                    accentColor      = accentColor,
                    isPassword       = true,
                    passwordVisible  = passwordVisible,
                    onPasswordToggle = { passwordVisible = !passwordVisible },
                    keyboardOptions  = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction    = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            if (username.isNotEmpty() && password.isNotEmpty()) handleMunicipalLogin()
                        }
                    )
                )
            } else {
                // ── Public Login ─────────────────────────────────────────────
                HydroTextField(
                    value         = name,
                    onValueChange = { name = it },
                    label         = "Full Name",
                    icon          = "🙍",
                    accentColor   = accentColor,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction    = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    )
                )
                Spacer(Modifier.height(16.dp))
                HydroTextField(
                    value         = phone,
                    onValueChange = { if (it.length <= 10) phone = it },
                    label         = "Phone Number",
                    icon          = "📱",
                    accentColor   = accentColor,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction    = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { focusManager.clearFocus() }
                    )
                )
                Spacer(Modifier.height(16.dp))

                // Ward Dropdown
                WardDropdown(
                    selectedWard    = selectedWard,
                    expanded        = wardDropdownExpanded,
                    onExpandChange  = { wardDropdownExpanded = it },
                    onWardSelected  = {
                        selectedWard        = it
                        wardDropdownExpanded = false
                    },
                    accentColor     = accentColor
                )
            }

            // Error
            AnimatedVisibility(
                visible     = showError,
                enter       = fadeIn() + slideInVertically(),
                exit        = fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AlertRed.copy(alpha = 0.15f))
                        .border(1.dp, AlertRed.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⚠️", fontSize = 18.sp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text       = errorMessage,
                        color      = AlertRed,
                        fontSize   = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(Modifier.height(32.dp))

            // Login / Register button
            val isEnabled = if (role == UserRole.MUNICIPAL)
                username.isNotEmpty() && password.isNotEmpty() && !isLoading
            else
                phone.isNotEmpty() && name.isNotEmpty() && selectedWard.isNotEmpty() && !isLoading

            LoginButton(
                label     = if (role == UserRole.PUBLIC) "LOGIN / REGISTER" else "LOGIN",
                onClick   = {
                    focusManager.clearFocus()
                    if (role == UserRole.MUNICIPAL) handleMunicipalLogin()
                    else handlePublicLogin()
                },
                isLoading   = isLoading,
                enabled     = isEnabled,
                accentColor = accentColor
            )

            if (role == UserRole.PUBLIC) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text      = "New users will be automatically registered.\nReturning users are logged in by phone number.",
                    fontSize  = 12.sp,
                    color     = TextFaint,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
fun WardDropdown(
    selectedWard: String,
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onWardSelected: (String) -> Unit,
    accentColor: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text          = "SELECT YOUR WARD",
            fontSize      = 11.sp,
            color         = if (selectedWard.isNotEmpty()) accentColor else Color(0x66FFFFFF),
            letterSpacing = 1.5.sp,
            fontWeight    = FontWeight.SemiBold,
            modifier      = Modifier.padding(bottom = 8.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(WaterMid.copy(alpha = 0.6f))
                .border(
                    1.5.dp,
                    if (selectedWard.isNotEmpty()) accentColor else Color(0x33FFFFFF),
                    RoundedCornerShape(16.dp)
                )
                .clickable { onExpandChange(!expanded) }
                .padding(horizontal = 16.dp, vertical = 16.dp)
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
                    Text(text = "🗺️", fontSize = 20.sp)
                    Text(
                        text       = selectedWard.ifEmpty { "Choose your ward..." },
                        fontSize   = 15.sp,
                        color      = if (selectedWard.isNotEmpty()) Color.White else Color(0x66FFFFFF),
                        fontWeight = FontWeight.Medium
                    )
                }
                Text(
                    text     = if (expanded) "▲" else "▼",
                    fontSize = 12.sp,
                    color    = accentColor
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0E1E35))
                    .border(1.dp, Color(0x3300BCD4), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    WARD_LIST.forEach { ward ->
                        val isSelected = ward == selectedWard
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSelected) accentColor.copy(alpha = 0.12f)
                                    else Color.Transparent
                                )
                                .clickable { onWardSelected(ward) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            Text(
                                text       = ward,
                                fontSize   = 14.sp,
                                color      = if (isSelected) accentColor else Color.White,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            if (isSelected) Text("✓", fontSize = 14.sp, color = accentColor)
                        }
                        if (ward != WARD_LIST.last()) {
                            Divider(color = Color(0x1AFFFFFF), thickness = 0.5.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HydroTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: String,
    accentColor: Color,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onPasswordToggle: () -> Unit = {},
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue   = if (isFocused) accentColor else Color(0x33FFFFFF),
        animationSpec = tween(300),
        label         = "border"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text          = label.uppercase(),
            fontSize      = 11.sp,
            color         = if (isFocused) accentColor else Color(0x66FFFFFF),
            letterSpacing = 1.5.sp,
            fontWeight    = FontWeight.SemiBold,
            modifier      = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(WaterMid.copy(alpha = 0.6f))
                .border(1.5.dp, borderColor, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = icon, fontSize = 20.sp)
            Spacer(Modifier.width(12.dp))
            TextField(
                value         = value,
                onValueChange = onValueChange,
                modifier      = Modifier.weight(1f),
                textStyle     = LocalTextStyle.current.copy(
                    color      = Color.White,
                    fontSize   = 16.sp,
                    fontWeight = FontWeight.Medium
                ),
                singleLine            = true,
                visualTransformation  = if (isPassword && !passwordVisible)
                    PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions  = keyboardOptions,
                keyboardActions  = keyboardActions,
                interactionSource = interactionSource,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor   = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    cursorColor             = accentColor,
                    focusedIndicatorColor   = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
            if (isPassword) {
                IconButton(onClick = onPasswordToggle, modifier = Modifier.size(40.dp)) {
                    Text(
                        text     = if (passwordVisible) "👁️" else "👁️‍🗨️",
                        fontSize = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
fun LoginButton(
    label: String,
    onClick: () -> Unit,
    isLoading: Boolean,
    enabled: Boolean,
    accentColor: Color
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale by animateFloatAsState(
        targetValue   = if (enabled && !isLoading) 1f else 0.96f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label         = "scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .height(60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (enabled) Brush.horizontalGradient(listOf(accentColor.copy(alpha = 0.8f), accentColor))
                else Brush.horizontalGradient(listOf(Color(0xFF424242), Color(0xFF616161)))
            )
            .border(
                1.dp,
                if (enabled) accentColor.copy(alpha = 0.4f) else Color.Transparent,
                RoundedCornerShape(16.dp)
            )
            .clickable(
                enabled           = enabled && !isLoading,
                interactionSource = interactionSource,
                indication        = LocalIndication.current,
                onClick           = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    modifier    = Modifier.size(24.dp),
                    color       = Color.White,
                    strokeWidth = 3.dp
                )
                Text(
                    text       = "Please wait...",
                    color      = Color.White,
                    fontSize   = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Text(
                text          = label,
                color         = if (enabled) WaterDeep else Color(0xFF9E9E9E),
                fontSize      = 15.sp,
                fontWeight    = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp
            )
        }
    }
}