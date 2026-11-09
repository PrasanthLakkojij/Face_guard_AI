package com.example.faceguard.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.faceguard.Perms
import com.example.faceguard.R
import com.example.faceguard.core.Guard
import com.example.faceguard.core.Prefs
import com.example.faceguard.service.GuardService
import kotlin.math.hypot

/**
 * Home screen — shows security toggle, summary row, and navigation buttons.
 *
 * FROZEN CONTRACT: fun HomeScreen(go: (String) -> Unit)
 */
@Composable
fun HomeScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    OnResume { tick++ }

    var on by remember(tick) { mutableStateOf(Prefs.securityOn) }
    var running by remember { mutableStateOf(GuardService.instance != null) }
    LaunchedEffect(Unit) {
        while (true) {
            running = GuardService.instance != null
            delay(1000)
        }
    }

    // ── MASTER APP LOCK STATE ────────────────────────────────────────────────
    var isChangingMasterPattern by remember { mutableStateOf(false) }
    var masterVerifyStep by remember { mutableIntStateOf(0) } // 0 = verify current, 1 = draw new
    var newMasterPattern by remember { mutableStateOf("") }
    var masterMsg by remember { mutableStateOf<String?>(null) }
    var masterMsgIsError by remember { mutableStateOf(false) }

    // ── PROTECTED APPS FALLBACK LOCK STATE ───────────────────────────────────
    var isChangingFallback by remember { mutableStateOf(false) }
    var fallbackMode by remember { mutableIntStateOf(0) } // 0 = PIN, 1 = Pattern
    var currentPinInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }
    var fallbackPatternInput by remember { mutableStateOf("") }
    var fallbackMsg by remember { mutableStateOf<String?>(null) }
    var fallbackMsgIsError by remember { mutableStateOf(false) }

    val owners = remember(tick) { Prefs.owners.size }
    val apps = remember(tick) { Prefs.protectedPkgs.size }
    val hasPin = remember(tick) { Prefs.hasPin() }
    val hasAppLock = remember(tick) { Prefs.hasAppLock() }
    val cam = remember(tick) { Perms.camera(ctx) }
    val acc = remember(tick) { Perms.accessibility(ctx) }
    val ready = remember(tick) {
        cam && acc && apps > 0
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070A0F)) // Dark cyber navy background
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Logo Banner Header
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1420)),
            border = BorderStroke(1.dp, Color(0x3300E5FF))
        ) {
            Box {
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = "FaceGuard AI Logo",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(20.dp)),
                    contentScale = ContentScale.Crop
                )
                // Active status badge
                Box(
                    modifier = Modifier
                        .padding(12.dp)
                        .align(Alignment.TopEnd)
                        .background(
                            color = if (running) Color(0xEE00E5FF) else Color(0xCC1A2230),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (running) "PROTECTION RUNNING" else "STANDBY",
                        color = if (running) Color.Black else Color(0xFFAAAAAA),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // Security Toggle Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF101624)),
            border = BorderStroke(1.dp, if (on) Color(0x8800E5FF) else Color(0xFF1B2434))
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Face AI Protection",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = if (running) "Continuous 3s scan active" else if (on) "Service stopped (re-activate below)" else "Turn ON to guard apps",
                        fontSize = 12.sp,
                        color = if (running) Color(0xFF00E5FF) else if (on) Color(0xFFFF3B30) else Color(0xFF888888)
                    )
                }
                Switch(
                    checked = on,
                    onCheckedChange = { v ->
                        if (v) {
                            val missing = mutableListOf<String>()
                            if (!Perms.camera(ctx)) missing.add("Camera permission")
                            if (!Perms.accessibility(ctx)) missing.add("Accessibility service")
                            if (apps == 0) missing.add("Select at least 1 protected app")

                            if (missing.isNotEmpty()) {
                                Toast.makeText(
                                    ctx,
                                    "Cannot activate: Please complete " + missing.joinToString(", "),
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                on = true
                                Prefs.securityOn = true
                                GuardService.start(ctx)
                                val msg = if (owners < 3) "Face AI Protection ON (fallback PIN/Pattern active)" else "Face AI Protection Activated ✓"
                                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            on = false
                            Prefs.securityOn = false
                            GuardService.stop(ctx)
                            Guard.hide()
                            Toast.makeText(ctx, "Face AI Protection Deactivated", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = Color(0xFF00E5FF),
                        uncheckedThumbColor = Color(0xFF888888),
                        uncheckedTrackColor = Color(0xFF192230)
                    )
                )
            }
        }

        // Honest status card: If user enabled security but Android killed/refused the background service
        if (Prefs.securityOn && !running) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF261014)),
                border = BorderStroke(1.dp, Color(0xFFFF3B30))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "> PROTECTION IS NOT RUNNING",
                        color = Color(0xFFFF3B30),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Android stopped the face-check service (reinstall, reboot or force-stop).",
                        color = Color(0xFFAAAAAA),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )
                    Button(
                        onClick = { GuardService.start(ctx) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF3B30),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("START NOW", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Requirements Checklist Card if not ready
        if (!ready && !on) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF121A28)),
                border = BorderStroke(1.dp, Color(0x3300E5FF))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "To activate Face AI Protection, complete:",
                        fontSize = 12.sp,
                        color = Color(0xFF00E5FF),
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (cam) "✓ " else "• ", color = if (cam) Color(0xFF00E5FF) else Color(0xFFFF3B30), fontWeight = FontWeight.Bold)
                        Text("Camera Permission", color = if (cam) Color.White else Color(0xFFAAAAAA), fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (acc) "✓ " else "• ", color = if (acc) Color(0xFF00E5FF) else Color(0xFFFF3B30), fontWeight = FontWeight.Bold)
                        Text("Accessibility Service (FaceGuard)", color = if (acc) Color.White else Color(0xFFAAAAAA), fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (owners >= 3) "✓ " else "• ", color = if (owners >= 3) Color(0xFF00E5FF) else Color(0xFFFF3B30), fontWeight = FontWeight.Bold)
                        Text("Enrolled Face Data (at least 3 photos, currently $owners/5)", color = if (owners >= 3) Color.White else Color(0xFFAAAAAA), fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (apps > 0) "✓ " else "• ", color = if (apps > 0) Color(0xFF00E5FF) else Color(0xFFFF3B30), fontWeight = FontWeight.Bold)
                        Text("Choose Protected Apps (currently $apps selected)", color = if (apps > 0) Color.White else Color(0xFFAAAAAA), fontSize = 12.sp)
                    }
                }
            }
        }

        // Metrics Overview Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCard(
                modifier = Modifier.weight(1f),
                label = "ENROLLED",
                value = "$owners/5",
                isOk = owners >= 3
            )
            MetricCard(
                modifier = Modifier.weight(1f),
                label = "APPS LOCKED",
                value = "$apps",
                isOk = apps > 0
            )
            MetricCard(
                modifier = Modifier.weight(1f),
                label = "APP GATE",
                value = if (hasAppLock) "Active ✓" else "Not Set",
                isOk = hasAppLock
            )
        }

        // ══════════════════════════════════════════════════════════════════════
        // 1. MASTER APP ENTRY LOCK CARD (Protects FaceGuard itself)
        // ══════════════════════════════════════════════════════════════════════
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF101624)),
            border = BorderStroke(1.dp, Color(0x6600E5FF))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "🔐 Master App Entry Lock",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (hasAppLock) "CONFIGURED ✓" else "NOT SET ⚠️",
                        fontSize = 11.sp,
                        color = if (hasAppLock) Color(0xFF00E5FF) else Color(0xFFFF9500),
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Prevents strangers from opening FaceGuard to turn off security or re-enroll faces.",
                    fontSize = 12.sp,
                    color = Color(0xFFAAAAAA)
                )

                if (!isChangingMasterPattern) {
                    Button(
                        onClick = {
                            isChangingMasterPattern = true
                            masterVerifyStep = 0
                            newMasterPattern = ""
                            masterMsg = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF151F30),
                            contentColor = Color(0xFF00E5FF)
                        ),
                        border = BorderStroke(1.dp, Color(0x4400E5FF))
                    ) {
                        Text("Change Master Pattern")
                    }
                } else {
                    AnimatedVisibility(
                        visible = isChangingMasterPattern,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (masterVerifyStep == 0)
                                    "Step 1: Draw Current Master Pattern on grid "
                                else
                                    "Step 2: Draw New Master Pattern to Save",
                                fontSize = 12.sp,
                                color = Color(0xFF00E5FF),
                                fontWeight = FontWeight.SemiBold
                            )

                            // 100% Visual 3x3 Pattern Pad for Master Pattern
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .background(Color(0xFF090E17), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                ComposePatternPad { drawnCode ->
                                    if (masterVerifyStep == 0) {
                                        if (Prefs.checkAppLock(drawnCode) || Prefs.checkPin(drawnCode)) {
                                            masterVerifyStep = 1
                                            masterMsg = "Verified! Now draw your new pattern below:"
                                            masterMsgIsError = false
                                        } else {
                                            masterMsg = "Pattern incorrect! Please redraw."
                                            masterMsgIsError = true
                                        }
                                    } else {
                                        newMasterPattern = drawnCode
                                        masterMsg = "New pattern recorded (${drawnCode.length} dots connected) ✓"
                                        masterMsgIsError = false
                                    }
                                }
                            }

                            masterMsg?.let {
                                Text(
                                    text = it,
                                    fontSize = 12.sp,
                                    color = if (masterMsgIsError) Color(0xFFFF3B30) else Color(0xFF00E5FF)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        isChangingMasterPattern = false
                                        masterVerifyStep = 0
                                        newMasterPattern = ""
                                        masterMsg = null
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFAAAAAA)),
                                    border = BorderStroke(1.dp, Color(0xFF333333))
                                ) {
                                    Text("Cancel")
                                }

                                Button(
                                    onClick = {
                                        if (newMasterPattern.length >= 4) {
                                            Prefs.setAppLock(newMasterPattern)
                                            isChangingMasterPattern = false
                                            newMasterPattern = ""
                                            masterVerifyStep = 0
                                            masterMsg = null
                                            tick++
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = masterVerifyStep == 1 && newMasterPattern.length >= 4,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF00E5FF),
                                        contentColor = Color.Black
                                    )
                                ) {
                                    Text("Save New Pattern", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Step 1: Permissions
        StepCard(
            number = "1",
            title = "Permissions",
            subtitle = if (Perms.camera(ctx) && Perms.accessibility(ctx)) "Camera & Accessibility enabled ✓" else "Grant Camera, Overlay, and Accessibility",
            onClick = { go("setup") }
        )

        // Step 2: Enroll Face
        StepCard(
            number = "2",
            title = "Enroll Face (5 Photos)",
            subtitle = if (owners >= 5) "5/5 Embeddings saved ✓" else "Capture photos for face recognition",
            onClick = { go("enroll") }
        )

        // Step 3: Choose Apps
        StepCard(
            number = "3",
            title = "Choose Protected Apps",
            subtitle = if (apps > 0) "$apps apps selected ✓" else "Pick WhatsApp, Instagram, etc.",
            onClick = { go("apps") }
        )

        // ══════════════════════════════════════════════════════════════════════
        // 4. PROTECTED APPS FALLBACK LOCK CARD (for WhatsApp / Instagram)
        // ══════════════════════════════════════════════════════════════════════
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF101624)),
            border = BorderStroke(1.dp, Color(0xFF1B2434))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "4. Protected Apps Fallback Lock",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (hasPin) "CONFIGURED ✓" else "NOT SET",
                        fontSize = 11.sp,
                        color = Color(0xFF00E5FF),
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Used to unlock WhatsApp, Instagram, etc. if the camera cannot see your face or in total darkness.",
                    fontSize = 12.sp,
                    color = Color(0xFFAAAAAA)
                )

                if (!isChangingFallback) {
                    Button(
                        onClick = {
                            isChangingFallback = true
                            currentPinInput = ""
                            newPinInput = ""
                            fallbackPatternInput = ""
                            fallbackMsg = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF151F30),
                            contentColor = Color(0xFF00E5FF)
                        ),
                        border = BorderStroke(1.dp, Color(0x4400E5FF))
                    ) {
                        Text("Change Protected Apps Lock (PIN / Pattern)")
                    }
                } else {
                    AnimatedVisibility(
                        visible = isChangingFallback,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Clear Tabs for PIN vs Pattern
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { fallbackMode = 0 },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (fallbackMode == 0) Color(0xFF00E5FF) else Color(0xFF283446)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (fallbackMode == 0) Color(0x2200E5FF) else Color.Transparent,
                                        contentColor = if (fallbackMode == 0) Color(0xFF00E5FF) else Color(0xFF888888)
                                    )
                                ) {
                                    Text("🔢 Number PIN")
                                }
                                OutlinedButton(
                                    onClick = { fallbackMode = 1 },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (fallbackMode == 1) Color(0xFF00E5FF) else Color(0xFF283446)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (fallbackMode == 1) Color(0x2200E5FF) else Color.Transparent,
                                        contentColor = if (fallbackMode == 1) Color(0xFF00E5FF) else Color(0xFF888888)
                                    )
                                ) {
                                    Text("⚡ Draw Pattern")
                                }
                            }

                            if (fallbackMode == 0) {
                                // Numeric PIN Mode: Clean text fields
                                OutlinedTextField(
                                    value = currentPinInput,
                                    onValueChange = { currentPinInput = it.filter(Char::isDigit).take(6) },
                                    label = { Text("Current PIN ") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = cyberTextFieldColors()
                                )
                                OutlinedTextField(
                                    value = newPinInput,
                                    onValueChange = { newPinInput = it.filter(Char::isDigit).take(6) },
                                    label = { Text("Enter New 4-6 Digit PIN") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = cyberTextFieldColors()
                                )
                            } else {
                                // Pattern Mode: Clean 3x3 Canvas Pad
                                Text(
                                    text = if (fallbackPatternInput.isEmpty()) "Draw fallback pattern on 3x3 grid below:" else "Fallback pattern recorded (${fallbackPatternInput.length} dots) ✓",
                                    fontSize = 12.sp,
                                    color = if (fallbackPatternInput.isEmpty()) Color(0xFFAAAAAA) else Color(0xFF00E5FF)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .background(Color(0xFF090E17), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ComposePatternPad { patternCode ->
                                        fallbackPatternInput = patternCode
                                    }
                                }
                            }

                            fallbackMsg?.let {
                                Text(
                                    text = it,
                                    fontSize = 12.sp,
                                    color = if (fallbackMsgIsError) Color(0xFFFF3B30) else Color(0xFF00E5FF)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        isChangingFallback = false
                                        currentPinInput = ""
                                        newPinInput = ""
                                        fallbackPatternInput = ""
                                        fallbackMsg = null
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFAAAAAA)),
                                    border = BorderStroke(1.dp, Color(0xFF333333))
                                ) {
                                    Text("Cancel")
                                }

                                Button(
                                    onClick = {
                                        if (fallbackMode == 0) {
                                            if (hasPin && !Prefs.checkPin(currentPinInput) && !Prefs.checkAppLock(currentPinInput)) {
                                                fallbackMsg = "Current PIN incorrect! "
                                                fallbackMsgIsError = true
                                                return@Button
                                            }
                                            Prefs.setPin(newPinInput)
                                        } else {
                                            Prefs.setPin(fallbackPatternInput)
                                        }
                                        isChangingFallback = false
                                        currentPinInput = ""
                                        newPinInput = ""
                                        fallbackPatternInput = ""
                                        fallbackMsg = null
                                        tick++
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = (fallbackMode == 0 && newPinInput.length >= 4 && (!hasPin || currentPinInput.isNotEmpty())) ||
                                            (fallbackMode == 1 && fallbackPatternInput.length >= 4),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF00E5FF),
                                        contentColor = Color.Black
                                    )
                                ) {
                                    Text("Save Lock", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Test Match Screen Button
        OutlinedButton(
            onClick = { go("test") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, Color(0x4400E5FF)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF00E5FF))
        ) {
            Text("🔍 Live Camera Match Test")
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

// ── Interactive 3x3 Compose Pattern Pad ──────────────────────────────────────
@Composable
private fun ComposePatternPad(onPatternComplete: (String) -> Unit) {
    var selectedDots by remember { mutableStateOf(listOf<Int>()) }
    var currentTouch by remember { mutableStateOf<Offset?>(null) }

    Canvas(
        modifier = Modifier
            .size(190.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        selectedDots = emptyList()
                        currentTouch = offset
                        val hit = findHitDot(offset, size.width.toFloat(), size.height.toFloat())
                        if (hit != null) selectedDots = listOf(hit)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        currentTouch = change.position
                        val hit = findHitDot(change.position, size.width.toFloat(), size.height.toFloat())
                        if (hit != null && hit !in selectedDots) {
                            selectedDots = selectedDots + hit
                        }
                    },
                    onDragEnd = {
                        currentTouch = null
                        if (selectedDots.isNotEmpty()) {
                            onPatternComplete(selectedDots.joinToString("") { (it + 1).toString() })
                        }
                    },
                    onDragCancel = {
                        currentTouch = null
                    }
                )
            }
    ) {
        val w = size.width
        val h = size.height

        fun dotCenter(i: Int): Offset {
            val row = i / 3
            val col = i % 3
            return Offset((col + 1) * (w / 4f), (row + 1) * (h / 4f))
        }

        // Draw connecting lines between selected dots
        if (selectedDots.size > 1) {
            for (i in 0 until selectedDots.size - 1) {
                drawLine(
                    color = Color(0xFF00E5FF),
                    start = dotCenter(selectedDots[i]),
                    end = dotCenter(selectedDots[i + 1]),
                    strokeWidth = 10f,
                    cap = StrokeCap.Round
                )
            }
        }
        // Draw trailing line to finger
        currentTouch?.let { touchPos ->
            if (selectedDots.isNotEmpty()) {
                drawLine(
                    color = Color(0xFF00E5FF),
                    start = dotCenter(selectedDots.last()),
                    end = touchPos,
                    strokeWidth = 10f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Draw 9 dots
        val dotRadius = w / 26f
        val ringRadius = w / 12f
        for (i in 0 until 9) {
            val center = dotCenter(i)
            val isSelected = i in selectedDots
            if (isSelected) {
                drawCircle(Color(0xFF00E5FF).copy(alpha = 0.35f), radius = ringRadius + 3f)
                drawCircle(Color(0xFF00E5FF), radius = ringRadius, center = center, style = Stroke(width = 3f))
                drawCircle(Color(0xFF00E5FF), radius = dotRadius, center = center)
            } else {
                drawCircle(Color(0xFF283648), radius = dotRadius, center = center)
            }
        }
    }
}

private fun findHitDot(pos: Offset, width: Float, height: Float): Int? {
    val radius = width / 7.5f
    for (i in 0 until 9) {
        val row = i / 3
        val col = i % 3
        val center = Offset((col + 1) * (width / 4f), (row + 1) * (height / 4f))
        val dist = hypot((pos.x - center.x).toDouble(), (pos.y - center.y).toDouble())
        if (dist < radius) return i
    }
    return null
}

@Composable
private fun MetricCard(modifier: Modifier = Modifier, label: String, value: String, isOk: Boolean) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF101624)),
        border = BorderStroke(1.dp, if (isOk) Color(0x4400E5FF) else Color(0xFF1B2434))
    ) {
        Column(
            modifier = Modifier
                .padding(vertical = 12.dp, horizontal = 8.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontSize = 10.sp, color = Color(0xFF7A889B), fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                value,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isOk) Color(0xFF00E5FF) else Color.White
            )
        }
    }
}

@Composable
private fun StepCard(number: String, title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF101624)),
        border = BorderStroke(1.dp, Color(0xFF1B2434)),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(Color(0xFF172030), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(number, color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(subtitle, fontSize = 12.sp, color = Color(0xFF7A889B))
            }
            Text("›", fontSize = 20.sp, color = Color(0xFF4A5A70))
        }
    }
}

@Composable
private fun cyberTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Color(0xFF00E5FF),
    unfocusedBorderColor = Color(0xFF222E40),
    focusedLabelColor = Color(0xFF00E5FF),
    unfocusedLabelColor = Color(0xFF7A889B)
)
