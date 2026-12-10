package com.example.faceguard.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.faceguard.R
import com.example.faceguard.core.Prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 3D Floating Glassmorphic App Gate, First-Run Setup Wizard (App Lock -> Apps Lock -> Secret Question),
 * and Forgot App Lock recovery screen.
 */
@Composable
fun AppGateScreen(
    initialForcePhase: Int = 0,
    onUnlocked: () -> Unit
) {
    // 0 = Normal Gate, 1 = Setup Step 1 (App Lock), 2 = Setup Step 2 (Protected Apps Lock), 3 = Setup Step 3 (Secret Question)
    var setupPhase by remember(initialForcePhase) {
        mutableIntStateOf(
            when {
                initialForcePhase != 0 -> initialForcePhase
                !Prefs.hasAppLock() -> 1
                !Prefs.hasPin() -> 2
                else -> 0
            }
        )
    }

    var setupStep by remember { mutableIntStateOf(0) } // 0 = initial enter, 1 = repeat confirm
    var firstAttempt by remember { mutableStateOf("") }
    var isPatternMode by remember(setupPhase) {
        mutableStateOf(
            when (setupPhase) {
                0 -> Prefs.appLockIsPattern
                1 -> true
                2 -> false
                else -> false
            }
        )
    }
    var pinText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successMsg by remember { mutableStateOf<String?>(null) }
    var pinErrorShake by remember { mutableIntStateOf(0) }
    var isTransitioning by remember { mutableStateOf(false) }

    // Secret Question setup state (Step 3)
    var questionText by remember { mutableStateOf(Prefs.PRESET_SECURITY_QUESTIONS.first()) }
    var customQuestionMode by remember { mutableStateOf(false) }
    var answerInput by remember { mutableStateOf("") }

    // Forgot App Lock flow inside Normal Gate (setupPhase == 0)
    var isForgotMode by remember { mutableStateOf(false) }
    var forgotStage by remember { mutableIntStateOf(0) } // 0 = answer Q, 1 = pick new lock, 2 = repeat new lock
    var forgotAnswerInput by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()
    val view = LocalView.current

    fun resetEntryBuffers() {
        pinText = ""
        firstAttempt = ""
        setupStep = 0
    }

    /**
     * Handles PIN or Pattern submission for both Setup and Unlock/Recovery.
     * Returns true for PatternLockView so it plays its jelly-wave accept animation, false for red shake.
     */
    fun handleCode(code: String, fromPattern: Boolean): Boolean {
        if (isTransitioning) return false

        // Forgot App Lock reset stages
        if (setupPhase == 0 && isForgotMode) {
            if (forgotStage == 1) {
                if (code.length < 4) {
                    errorMsg = if (fromPattern) "Connect at least 4 dots" else "PIN must be at least 4 digits"
                    return false
                }
                firstAttempt = code
                pinText = ""
                errorMsg = null
                successMsg = "Nice! Enter it one more time to confirm."
                if (fromPattern) {
                    isTransitioning = true
                    scope.launch {
                        delay(300)
                        forgotStage = 2
                        isTransitioning = false
                    }
                } else {
                    forgotStage = 2
                }
                return true
            } else if (forgotStage == 2) {
                if (code == firstAttempt) {
                    Prefs.setAppLock(code)
                    Prefs.appLockIsPattern = fromPattern
                    errorMsg = null
                    successMsg = "New FaceGuard lock saved! Opening..."
                    isTransitioning = true
                    scope.launch {
                        delay(if (fromPattern) 380L else 220L)
                        isTransitioning = false
                        onUnlocked()
                    }
                    return true
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    pinErrorShake++
                    pinText = ""
                    firstAttempt = ""
                    forgotStage = 1
                    successMsg = null
                    errorMsg = "Those didn't match! Let's enter your new lock again."
                    return false
                }
            }
            return false
        }

        // First-Run Setup Wizard
        when (setupPhase) {
            1 -> {
                if (setupStep == 0) {
                    if (code.length < 4) {
                        errorMsg = if (fromPattern) "Connect at least 4 dots" else "PIN must be 4 to 6 digits"
                        return false
                    }
                    firstAttempt = code
                    pinText = ""
                    errorMsg = null
                    successMsg = "Got it! Now enter the exact same lock again."
                    if (fromPattern) {
                        isTransitioning = true
                        scope.launch {
                            delay(320)
                            setupStep = 1
                            isTransitioning = false
                        }
                    } else {
                        setupStep = 1
                    }
                    return true
                } else {
                    if (code == firstAttempt) {
                        Prefs.setAppLock(code)
                        Prefs.appLockIsPattern = fromPattern
                        errorMsg = null
                        successMsg = "Step 1 complete! Next: set your backup lock for apps."
                        isTransitioning = true
                        scope.launch {
                            delay(if (fromPattern) 420L else 260L)
                            resetEntryBuffers()
                            setupPhase = 2
                            isPatternMode = false
                            isTransitioning = false
                        }
                        return true
                    } else {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        pinErrorShake++
                        resetEntryBuffers()
                        successMsg = null
                        errorMsg = "They didn't match! Please enter your FaceGuard lock again."
                        return false
                    }
                }
            }

            2 -> {
                if (setupStep == 0) {
                    if (code.length < 4) {
                        errorMsg = if (fromPattern) "Connect at least 4 dots" else "PIN must be 4 to 6 digits"
                        return false
                    }
                    firstAttempt = code
                    pinText = ""
                    errorMsg = null
                    successMsg = "Great! Now enter that same backup lock one more time."
                    if (fromPattern) {
                        isTransitioning = true
                        scope.launch {
                            delay(320)
                            setupStep = 1
                            isTransitioning = false
                        }
                    } else {
                        setupStep = 1
                    }
                    return true
                } else {
                    if (code == firstAttempt) {
                        Prefs.setPin(code)
                        Prefs.pinIsPattern = fromPattern
                        errorMsg = null
                        isTransitioning = true
                        scope.launch {
                            delay(if (fromPattern) 420L else 260L)
                            resetEntryBuffers()
                            if (!Prefs.hasSecurityQuestion()) {
                                successMsg = "Backup lock saved! One last step: set a secret question."
                                setupPhase = 3
                                isTransitioning = false
                            } else {
                                isTransitioning = false
                                onUnlocked()
                            }
                        }
                        return true
                    } else {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        pinErrorShake++
                        resetEntryBuffers()
                        successMsg = null
                        errorMsg = "They didn't match! Let's enter your backup lock again."
                        return false
                    }
                }
            }

            else -> {
                // Normal FaceGuard entrance: checks ONLY App Lock
                return if (Prefs.checkAppLock(code)) {
                    errorMsg = null
                    successMsg = null
                    isTransitioning = true
                    scope.launch {
                        delay(if (fromPattern) 300L else 120L)
                        isTransitioning = false
                        onUnlocked()
                    }
                    true
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    pinErrorShake++
                    pinText = ""
                    successMsg = null
                    errorMsg = if (fromPattern) "Wrong pattern. Please try again." else "Wrong PIN. Please try again."
                    false
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Real-time 3D Floating Background
        Floating3DBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Setup progress bar when doing initial onboarding
            if (setupPhase in 1..3) {
                SetupProgressRow(currentStep = setupPhase)
                Spacer(modifier = Modifier.height(14.dp))
            }

            FrostedGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
            ) {
                // Top Shield / Logo Header
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0x4400E5FF), Color(0x1810B981))
                            )
                        )
                        .border(1.4.dp, Color(0x7700E5FF), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo),
                        contentDescription = "FaceGuard",
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Title & Friendly Explanation
                val titleText = when {
                    setupPhase == 1 -> "Step 1 of 3: Set FaceGuard Lock"
                    setupPhase == 2 -> "Step 2 of 3: Set Protected Apps Lock"
                    setupPhase == 3 -> "Step 3 of 3: Pick a Secret Question"
                    isForgotMode -> when (forgotStage) {
                        0 -> "Forgot Your Lock?"
                        1 -> "Pick a New Lock"
                        else -> "Repeat Your New Lock"
                    }
                    else -> "Unlock FaceGuard"
                }

                val subtitleText = when {
                    setupPhase == 1 -> if (setupStep == 0) {
                        "This lock opens FaceGuard itself. Pick a PIN or draw a Pattern."
                    } else {
                        "Enter the exact same FaceGuard lock one more time to confirm."
                    }
                    setupPhase == 2 -> if (setupStep == 0) {
                        "This backup lock unlocks your apps if the camera cannot see your face."
                    } else {
                        "Enter the exact same backup lock one more time to confirm."
                    }
                    setupPhase == 3 -> "If you ever forget your PIN or pattern, answering this lets you reset it."
                    isForgotMode -> when (forgotStage) {
                        0 -> "Answer the secret question you picked when setting up FaceGuard."
                        1 -> "Great! Choose a new PIN (4–6 digits) or draw a new Pattern."
                        else -> "Enter your new lock one more time to save it."
                    }
                    else -> if (isPatternMode) "Draw your pattern to open FaceGuard" else "Enter your 4–6 digit PIN to open FaceGuard"
                }

                Text(
                    text = titleText,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = subtitleText,
                    fontSize = 12.sp,
                    color = Color(0xFFA5C4D4),
                    textAlign = TextAlign.Center,
                    lineHeight = 17.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                // ── CONTENT AREA ─────────────────────────────────────────────
                if (setupPhase == 3) {
                    SecurityQuestionForm(
                        selectedQuestion = questionText,
                        onQuestionChange = { questionText = it; errorMsg = null },
                        answer = answerInput,
                        onAnswerChange = { answerInput = it; errorMsg = null },
                        isCustomMode = customQuestionMode,
                        onCustomModeChange = { customQuestionMode = it; errorMsg = null }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            val cleanQ = questionText.trim()
                            val cleanA = answerInput.trim()
                            when {
                                cleanQ.isEmpty() -> errorMsg = "Please choose or type a question first."
                                cleanA.isEmpty() -> errorMsg = "Please type your secret answer."
                                else -> {
                                    Prefs.setSecurityQuestion(cleanQ, cleanA)
                                    errorMsg = null
                                    onUnlocked()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF00E5FF),
                            contentColor = Color(0xFF050811)
                        )
                    ) {
                        Text("Save & Start FaceGuard ✓", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                } else if (setupPhase == 0 && isForgotMode && forgotStage == 0) {
                    val savedQuestion = Prefs.getSecurityQuestion() ?: "Secret Question"
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x99111B2E))
                            .border(1.dp, Color(0x4400E5FF), RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Column {
                            Text(
                                text = "YOUR SECRET QUESTION",
                                color = Color(0xFF00E5FF),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = savedQuestion,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = forgotAnswerInput,
                        onValueChange = { forgotAnswerInput = it; errorMsg = null },
                        label = { Text("Type your answer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = glassTextFieldColors()
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            if (Prefs.checkSecurityAnswer(forgotAnswerInput)) {
                                errorMsg = null
                                successMsg = "Correct answer! Now create your new lock."
                                forgotStage = 1
                                forgotAnswerInput = ""
                                resetEntryBuffers()
                            } else {
                                errorMsg = "That answer doesn't match. Please try again!"
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF00E5FF),
                            contentColor = Color(0xFF050811)
                        )
                    ) {
                        Text("Check Answer →", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            isForgotMode = false
                            forgotStage = 0
                            forgotAnswerInput = ""
                            errorMsg = null
                            successMsg = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0x44334155))
                    ) {
                        Text("← Back to Unlock", color = Color(0xFF94A3B8))
                    }
                } else {
                    // Lock Mode Pill Switcher during Setup or Step 1 of Forgot Reset (not during repeat step)
                    val canSwitchMode = (setupPhase in 1..2 && setupStep == 0) ||
                        (setupPhase == 0 && !isForgotMode) ||
                        (setupPhase == 0 && isForgotMode && forgotStage == 1)

                    if (canSwitchMode) {
                        LockModePillSwitcher(
                            isPatternMode = isPatternMode,
                            onSelectPattern = { toPattern ->
                                isPatternMode = toPattern
                                pinText = ""
                                errorMsg = null
                            }
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    if (isPatternMode) {
                        Box(
                            modifier = Modifier
                                .size(255.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0x88070D1B))
                                .border(1.dp, Color(0x3300E5FF), RoundedCornerShape(22.dp))
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            PatternPad(
                                modifier = Modifier.fillMaxSize(),
                                minDots = 4,
                                onShort = {
                                    errorMsg = "Connect at least 4 dots!"
                                },
                                onPattern = { code ->
                                    handleCode(code, fromPattern = true)
                                }
                            )
                        }
                    } else {
                        PinDotsIndicator(
                            length = pinText.length,
                            maxLength = 6,
                            isError = errorMsg != null,
                            shakeTrigger = pinErrorShake
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        GlassPinKeypad(
                            onDigit = { d ->
                                if (pinText.length < 6 && !isTransitioning) {
                                    pinText += d
                                    errorMsg = null
                                }
                            },
                            onBackspace = {
                                if (pinText.isNotEmpty() && !isTransitioning) {
                                    pinText = pinText.dropLast(1)
                                    errorMsg = null
                                }
                            },
                            onOk = { handleCode(pinText, fromPattern = false) },
                            okEnabled = pinText.length >= 4 && !isTransitioning,
                            okLabel = if (setupPhase in 1..2 || (isForgotMode && forgotStage >= 1)) "Next" else "OK",
                            buttonSize = 64.dp
                        )
                    }

                    // Show Forgot Lock button when unlocking, Back when inside Forgot Reset, or Start Over when confirming setup
                    if (setupPhase in 1..2 && setupStep == 1) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "← Pick a different lock",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    resetEntryBuffers()
                                    errorMsg = null
                                    successMsg = null
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    } else if (setupPhase == 0 && !isForgotMode && Prefs.hasSecurityQuestion()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Forgot your lock? Answer secret question",
                            color = Color(0xFF00E5FF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    isForgotMode = true
                                    forgotStage = 0
                                    forgotAnswerInput = ""
                                    errorMsg = null
                                    successMsg = null
                                    resetEntryBuffers()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    } else if (setupPhase == 0 && isForgotMode && forgotStage > 0) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "← Cancel and go back",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    isForgotMode = false
                                    forgotStage = 0
                                    errorMsg = null
                                    successMsg = null
                                    resetEntryBuffers()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // Error & Success Feedback Messages
                AnimatedVisibility(visible = errorMsg != null, enter = fadeIn(), exit = fadeOut()) {
                    errorMsg?.let {
                        Text(
                            text = it,
                            color = Color(0xFFFF4D4F),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = successMsg != null && errorMsg == null, enter = fadeIn(), exit = fadeOut()) {
                    successMsg?.let {
                        Text(
                            text = it,
                            color = Color(0xFF34D399),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupProgressRow(currentStep: Int) {
    val steps = listOf(
        1 to "App Lock",
        2 to "Apps Lock",
        3 to "Question"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        steps.forEach { (num, label) ->
            val done = currentStep > num
            val active = currentStep == num
            val barColor = when {
                done -> Color(0xFF10B981)
                active -> Color(0xFF00E5FF)
                else -> Color(0xFF1E293B)
            }
            val textColor = when {
                done -> Color(0xFF4EDEA3)
                active -> Color.White
                else -> Color(0xFF64748B)
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(barColor)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (done) "✓ $label" else "$num. $label",
                    color = textColor,
                    fontSize = 11.sp,
                    fontWeight = if (active || done) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
