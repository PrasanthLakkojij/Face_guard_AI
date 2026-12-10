package com.example.faceguard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.faceguard.R
import com.example.faceguard.core.Prefs
import kotlin.math.hypot

/**
 * Interactive Cyber Master App Gate Screen:
 * Protects FaceGuard from unauthorized access with glowing neon aesthetics,
 * interactive 3x3 pattern tracking, and user-configured credentials (no hardcoded bypass).
 */
@Composable
fun AppGateScreen(onUnlocked: () -> Unit) {
    // 0 = Normal Gate (both configured), 1 = Setup Step 1 (App Lock), 2 = Setup Step 2 (Protected Apps Lock)
    var setupPhase by remember {
        mutableIntStateOf(
            if (!Prefs.hasAppLock()) 1
            else if (!Prefs.hasPin()) 2
            else 0
        )
    }

    var setupStep by remember { mutableIntStateOf(0) } // 0 = initial, 1 = confirm
    var firstAttempt by remember { mutableStateOf("") }

    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successMsg by remember { mutableStateOf<String?>(null) }
    var isPinMode by remember { mutableStateOf(setupPhase == 2) }
    var pinText by remember { mutableStateOf("") }
    var isErrorActive by remember { mutableStateOf(false) }

    fun handleInput(code: String) {
        when (setupPhase) {
            1 -> {
                // Step 1: Set App Lock (opens FaceGuard)
                if (setupStep == 0) {
                    if (code.length >= 4) {
                        firstAttempt = code
                        pinText = ""
                        setupStep = 1
                        errorMsg = null
                        successMsg = null
                        isErrorActive = false
                    } else {
                        errorMsg = if (isPinMode) "PIN must be at least 4 digits" else "Connect at least 4 dots"
                        isErrorActive = true
                    }
                } else {
                    if (code == firstAttempt) {
                        Prefs.setAppLock(code)
                        successMsg = "App Lock set successfully! Proceeding to Step 2..."
                        errorMsg = null
                        isErrorActive = false
                        firstAttempt = ""
                        pinText = ""
                        setupStep = 0
                        setupPhase = 2
                        isPinMode = true
                    } else {
                        errorMsg = if (isPinMode) "PINs did not match. Please restart Step 1." else "Patterns did not match. Please redraw."
                        firstAttempt = ""
                        pinText = ""
                        setupStep = 0
                        isErrorActive = true
                        successMsg = null
                    }
                }
            }
            2 -> {
                // Step 2: Set Protected Apps Lock (PIN)
                if (setupStep == 0) {
                    if (code.length >= 4) {
                        firstAttempt = code
                        pinText = ""
                        setupStep = 1
                        errorMsg = null
                        successMsg = null
                        isErrorActive = false
                    } else {
                        errorMsg = if (isPinMode) "PIN must be at least 4 digits" else "Connect at least 4 dots"
                        isErrorActive = true
                    }
                } else {
                    if (code == firstAttempt) {
                        Prefs.setPin(code)
                        successMsg = "Protected Apps Lock set successfully! ✓"
                        errorMsg = null
                        isErrorActive = false
                        firstAttempt = ""
                        pinText = ""
                        setupStep = 0
                        setupPhase = 0
                        onUnlocked()
                    } else {
                        errorMsg = if (isPinMode) "PINs did not match. Please restart Step 2." else "Patterns did not match. Please redraw."
                        firstAttempt = ""
                        pinText = ""
                        setupStep = 0
                        isErrorActive = true
                        successMsg = null
                    }
                }
            }
            else -> {
                // FaceGuard entrance accepts ONLY the app lock
                if (Prefs.checkAppLock(code)) {
                    isErrorActive = false
                    errorMsg = null
                    onUnlocked()
                } else {
                    errorMsg = if (isPinMode) "Master PIN Incorrect!" else "Master Pattern Incorrect!"
                    isErrorActive = true
                    pinText = ""
                }
            }
        }
    }

    // Pulsing neon glow animation
    val infiniteTransition = rememberInfiniteTransition(label = "cyberGlow")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF06090F), Color(0xFF0A0F1A), Color(0xFF05080E))
                )
            )
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Logo Banner with Cyber Border
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .scale(pulseScale),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1422)),
            border = BorderStroke(1.5.dp, Color(0x5500E5FF))
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "FaceGuard Logo",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(125.dp)
                    .clip(RoundedCornerShape(22.dp)),
                contentScale = ContentScale.Crop
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        val titleText = when (setupPhase) {
            1 -> "STEP 1: SET APP LOCK"
            2 -> "STEP 2: SET PROTECTED APPS LOCK"
            else -> "PB SECURITY GATE"
        }

        Text(
            text = titleText,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            letterSpacing = 2.5.sp
        )

        val promptSubtitle = when (setupPhase) {
            1 -> if (setupStep == 0) {
                if (isPinMode) "Create App Lock PIN (4-6 digits)" else "Draw App Lock Pattern (connect 4+ dots)"
            } else {
                if (isPinMode) "Confirm App Lock PIN" else "Confirm App Lock Pattern"
            }
            2 -> if (setupStep == 0) {
                if (isPinMode) "Create Protected Apps PIN (4-6 digits)" else "Draw Protected Apps Pattern"
            } else {
                if (isPinMode) "Confirm Protected Apps PIN" else "Confirm Protected Apps Pattern"
            }
            else -> if (isPinMode) "Enter Master PIN" else "Draw Master Pattern"
        }

        Text(
            text = promptSubtitle,
            fontSize = 12.sp,
            color = Color(0xFF00E5FF),
            modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
        )

        if (isPinMode) {
            OutlinedTextField(
                value = pinText,
                onValueChange = { pinText = it.filter(Char::isDigit).take(6) },
                label = {
                    Text(
                        if (setupPhase != 0) {
                            if (setupStep == 0) "Create PIN" else "Confirm PIN"
                        } else "Master PIN"
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(0.85f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF00E5FF),
                    unfocusedBorderColor = Color(0xFF222E40),
                    focusedLabelColor = Color(0xFF00E5FF),
                    unfocusedLabelColor = Color(0xFF7A889B)
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { handleInput(pinText) },
                modifier = Modifier.fillMaxWidth(0.85f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF00E5FF),
                    contentColor = Color.Black
                )
            ) {
                Text(
                    when (setupPhase) {
                        1 -> if (setupStep == 0) "Next (Confirm App Lock)" else "Confirm & Next"
                        2 -> if (setupStep == 0) "Next (Confirm PIN)" else "Confirm & Finish"
                        else -> "Unlock FaceGuard"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            // Interactive 3x3 Canvas Pattern Pad with cyber neon styling
            Box(
                modifier = Modifier
                    .size(270.dp)
                    .background(Color(0xFF090E17), RoundedCornerShape(22.dp))
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                GatePatternPad(isError = isErrorActive) { patternCode ->
                    handleInput(patternCode)
                }
            }
        }

        AnimatedVisibility(visible = errorMsg != null, enter = fadeIn(), exit = fadeOut()) {
            errorMsg?.let {
                Text(
                    text = it,
                    color = Color(0xFFFF3B30),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }

        AnimatedVisibility(visible = successMsg != null, enter = fadeIn(), exit = fadeOut()) {
            successMsg?.let {
                Text(
                    text = it,
                    color = Color(0xFF34C759),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = {
                isPinMode = !isPinMode
                errorMsg = null
                successMsg = null
                isErrorActive = false
                setupStep = 0
                firstAttempt = ""
                pinText = ""
            },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0xFF1B2436)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF00E5FF))
        ) {
            Text(if (isPinMode) "⚡ Switch to Pattern" else "🔢 Switch to PIN")
        }
    }
}

/**
 * High performance Interactive 3x3 Pattern View with cyber cyan line and touch drag detection.
 */
@Composable
fun GatePatternPad(
    isError: Boolean,
    onPatternComplete: (String) -> Unit
) {
    val nodePoints = remember { mutableStateOf<List<Offset>>(emptyList()) }
    var currentDragPos by remember { mutableStateOf<Offset?>(null) }
    val selectedNodes = remember { mutableStateOf<List<Int>>(emptyList()) }

    val activeColor = if (isError) Color(0xFFFF3B30) else Color(0xFF00E5FF)
    val inactiveColor = Color(0xFF1B2636)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(isError) {
                detectDragGestures(
                    onDragStart = { offset ->
                        selectedNodes.value = emptyList()
                        currentDragPos = offset
                        nodePoints.value.forEachIndexed { index, center ->
                            if (hypot(offset.x - center.x, offset.y - center.y) < 55f) {
                                selectedNodes.value = listOf(index)
                            }
                        }
                    },
                    onDrag = { change, _ ->
                        currentDragPos = change.position
                        nodePoints.value.forEachIndexed { index, center ->
                            if (hypot(change.position.x - center.x, change.position.y - center.y) < 55f) {
                                if (!selectedNodes.value.contains(index)) {
                                    selectedNodes.value = selectedNodes.value + index
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        currentDragPos = null
                        if (selectedNodes.value.isNotEmpty()) {
                            val patternString = selectedNodes.value.joinToString("") { (it + 1).toString() }
                            onPatternComplete(patternString)
                        }
                    },
                    onDragCancel = {
                        currentDragPos = null
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cellW = w / 3f
            val cellH = h / 3f

            val points = mutableListOf<Offset>()
            for (row in 0..2) {
                for (col in 0..2) {
                    points.add(Offset(col * cellW + cellW / 2f, row * cellH + cellH / 2f))
                }
            }
            nodePoints.value = points

            // Draw connecting lines between selected nodes
            if (selectedNodes.value.size > 1) {
                for (i in 0 until selectedNodes.value.size - 1) {
                    val p1 = points[selectedNodes.value[i]]
                    val p2 = points[selectedNodes.value[i + 1]]
                    drawLine(
                        color = activeColor,
                        start = p1,
                        end = p2,
                        strokeWidth = 9f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Draw line to current finger drag position
            currentDragPos?.let { finger ->
                if (selectedNodes.value.isNotEmpty()) {
                    val lastP = points[selectedNodes.value.last()]
                    drawLine(
                        color = activeColor.copy(alpha = 0.6f),
                        start = lastP,
                        end = finger,
                        strokeWidth = 7f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Draw circular nodes
            points.forEachIndexed { index, center ->
                val isSelected = selectedNodes.value.contains(index)
                drawCircle(
                    color = if (isSelected) activeColor else inactiveColor,
                    radius = if (isSelected) 24f else 14f,
                    center = center
                )
                if (isSelected) {
                    drawCircle(
                        color = Color.White,
                        radius = 8f,
                        center = center
                    )
                    drawCircle(
                        color = activeColor.copy(alpha = 0.35f),
                        radius = 42f,
                        center = center,
                        style = Stroke(width = 3f)
                    )
                }
            }
        }
    }
}
