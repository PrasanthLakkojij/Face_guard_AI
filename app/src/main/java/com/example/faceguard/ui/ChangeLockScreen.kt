package com.example.faceguard.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.faceguard.core.Prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ChangeLockTarget {
    APP_LOCK,
    APPS_PIN,
    FORGOT_PIN_OVERLAY,
    SECURITY_QUESTION
}

/**
 * Child-friendly, step-by-step Change Lock / Password Recovery screen
 * with 3D floating background and frosted glass panels.
 */
@Composable
fun ChangeLockScreen(
    target: ChangeLockTarget,
    onDone: () -> Unit,
    onCancel: () -> Unit = onDone
) {
    val hasExisting = when (target) {
        ChangeLockTarget.APP_LOCK, ChangeLockTarget.SECURITY_QUESTION -> Prefs.hasAppLock()
        ChangeLockTarget.APPS_PIN -> Prefs.hasPin()
        ChangeLockTarget.FORGOT_PIN_OVERLAY -> true
    }

    // step: 1 = verify old / question, 2 = pick new, 3 = repeat new, 4 = done!
    var step by remember(target) {
        mutableIntStateOf(if (hasExisting) 1 else 2)
    }
    var forgotOldMode by remember(target) {
        mutableStateOf(target == ChangeLockTarget.FORGOT_PIN_OVERLAY)
    }

    var isPatternMode by remember(target) {
        mutableStateOf(
            when (target) {
                ChangeLockTarget.APP_LOCK, ChangeLockTarget.SECURITY_QUESTION -> Prefs.appLockIsPattern
                ChangeLockTarget.APPS_PIN, ChangeLockTarget.FORGOT_PIN_OVERLAY -> Prefs.pinIsPattern
            }
        )
    }

    var pinText by remember { mutableStateOf("") }
    var newLockDraft by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successHint by remember { mutableStateOf<String?>(null) }
    var pinShake by remember { mutableIntStateOf(0) }
    var isTransitioning by remember { mutableStateOf(false) }

    // Answer box for secret question check in Step 1 / Forgot
    var secAnswerInput by remember { mutableStateOf("") }

    // Question editor state for SECURITY_QUESTION Step 2
    var qText by remember {
        mutableStateOf(Prefs.getSecurityQuestion() ?: Prefs.PRESET_SECURITY_QUESTIONS.first())
    }
    var qCustom by remember {
        mutableStateOf(
            Prefs.getSecurityQuestion()?.let { it !in Prefs.PRESET_SECURITY_QUESTIONS } ?: false
        )
    }
    var newQAnswer by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()
    val view = LocalView.current

    fun handleLockInput(code: String, fromPattern: Boolean): Boolean {
        if (isTransitioning) return false

        return when (step) {
            1 -> {
                val ok = when (target) {
                    ChangeLockTarget.APP_LOCK, ChangeLockTarget.SECURITY_QUESTION -> Prefs.checkAppLock(code)
                    ChangeLockTarget.APPS_PIN -> Prefs.checkPin(code)
                    ChangeLockTarget.FORGOT_PIN_OVERLAY -> false
                }
                if (ok) {
                    errorMsg = null
                    successHint = "Verified! Now make your new one."
                    isTransitioning = true
                    scope.launch {
                        delay(if (fromPattern) 320L else 140L)
                        pinText = ""
                        if (target == ChangeLockTarget.APPS_PIN) {
                            isPatternMode = Prefs.pinIsPattern
                        } else if (target == ChangeLockTarget.APP_LOCK) {
                            isPatternMode = Prefs.appLockIsPattern
                        }
                        step = 2
                        isTransitioning = false
                    }
                    true
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    pinShake++
                    pinText = ""
                    successHint = null
                    errorMsg = if (fromPattern) {
                        "That pattern doesn't match your old lock. Try again!"
                    } else {
                        "That PIN doesn't match your old lock. Try again!"
                    }
                    false
                }
            }

            2 -> {
                if (code.length < 4) {
                    errorMsg = if (fromPattern) "Connect at least 4 dots!" else "PIN must be 4 to 6 digits."
                    return false
                }
                newLockDraft = code
                pinText = ""
                errorMsg = null
                successHint = "Great! Now repeat it one more time."
                if (fromPattern) {
                    isTransitioning = true
                    scope.launch {
                        delay(320L)
                        step = 3
                        isTransitioning = false
                    }
                } else {
                    step = 3
                }
                true
            }

            3 -> {
                if (code == newLockDraft) {
                    when (target) {
                        ChangeLockTarget.APP_LOCK -> {
                            Prefs.setAppLock(code)
                            Prefs.appLockIsPattern = fromPattern
                        }
                        ChangeLockTarget.APPS_PIN, ChangeLockTarget.FORGOT_PIN_OVERLAY -> {
                            Prefs.setPin(code)
                            Prefs.pinIsPattern = fromPattern
                        }
                        ChangeLockTarget.SECURITY_QUESTION -> Unit
                    }
                    errorMsg = null
                    successHint = null
                    isTransitioning = true
                    scope.launch {
                        delay(if (fromPattern) 380L else 180L)
                        pinText = ""
                        step = 4
                        isTransitioning = false
                    }
                    true
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    pinShake++
                    pinText = ""
                    successHint = null
                    errorMsg = "They didn't match! Enter the exact same lock you just picked."
                    false
                }
            }

            else -> false
        }
    }

    val screenTitle = when (target) {
        ChangeLockTarget.APP_LOCK -> "Change FaceGuard Lock"
        ChangeLockTarget.APPS_PIN -> "Change Protected Apps Lock"
        ChangeLockTarget.FORGOT_PIN_OVERLAY -> "Reset Protected Apps Lock"
        ChangeLockTarget.SECURITY_QUESTION -> "Secret Question"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Floating3DBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header with Back Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0x99121B2E))
                        .border(1.dp, Color(0x4400E5FF), CircleShape)
                        .clickable(onClick = onCancel),
                    contentAlignment = Alignment.Center
                ) {
                    Text("←", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = screenTitle,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Visual Horizontal Progress Bar (simple 2 or 3 steps)
            if (step < 4) {
                val labels = when (target) {
                    ChangeLockTarget.SECURITY_QUESTION -> listOf("Check Lock", "Pick Question")
                    ChangeLockTarget.FORGOT_PIN_OVERLAY -> listOf("Question", "New Lock", "Repeat Lock")
                    else -> listOf("Old Lock", "New Lock", "Repeat Lock")
                }
                ChangeProgressBar(step = step, labels = labels)
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Frosted Glass Main Card
            FrostedGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
            ) {
                if (step == 4) {
                    // Completion card
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0x5510B981), Color(0x1810B981))
                                )
                            )
                            .border(2.dp, Color(0xFF10B981), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✓", color = Color(0xFF4EDEA3), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "All Done!",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when (target) {
                            ChangeLockTarget.APP_LOCK -> "Your new FaceGuard Lock is saved. Only your new lock works now."
                            ChangeLockTarget.APPS_PIN -> "Your new Protected Apps Lock is saved. Old PIN or Pattern won't work anymore."
                            ChangeLockTarget.FORGOT_PIN_OVERLAY -> "Your Protected Apps Lock has been reset! Use your new lock now."
                            ChangeLockTarget.SECURITY_QUESTION -> "Your Secret Question and Answer have been saved safely."
                        },
                        color = Color(0xFFBAC9CC),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    Button(
                        onClick = onDone,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF00E5FF),
                            contentColor = Color(0xFF050811)
                        )
                    ) {
                        Text(
                            text = if (target == ChangeLockTarget.FORGOT_PIN_OVERLAY) "Back to App ✓" else "Back to Home ✓",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                    }
                } else if (step == 1 && forgotOldMode) {
                    // Forgot Current Lock -> Secret Question check
                    Text(
                        text = "Answer Your Secret Question",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Answer the question below to pick a brand new lock.",
                        color = Color(0xFFA5C4D4),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    val q = Prefs.getSecurityQuestion()
                    if (q.isNullOrBlank()) {
                        Text(
                            text = "No secret question is set yet. Please use your current lock.",
                            color = Color(0xFFFFB74D),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    } else {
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
                                    text = "SECRET QUESTION",
                                    color = Color(0xFF00E5FF),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(text = q, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = secAnswerInput,
                            onValueChange = { secAnswerInput = it; errorMsg = null },
                            label = { Text("Type your answer") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = glassTextFieldColors()
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                if (Prefs.checkSecurityAnswer(secAnswerInput)) {
                                    errorMsg = null
                                    successHint = "Correct! Now pick a new lock."
                                    secAnswerInput = ""
                                    forgotOldMode = false
                                    step = 2
                                } else {
                                    errorMsg = "Oops, that answer doesn't match. Try again!"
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
                            Text("Check Answer →", fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    if (target != ChangeLockTarget.FORGOT_PIN_OVERLAY) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "← I remember my old lock",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    forgotOldMode = false
                                    errorMsg = null
                                }
                                .padding(8.dp)
                        )
                    }
                } else if (step == 2 && target == ChangeLockTarget.SECURITY_QUESTION) {
                    Text(
                        text = "Step 2 of 2: Update Secret Question",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Choose a question and write an answer you won't forget.",
                        color = Color(0xFFA5C4D4),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    SecurityQuestionForm(
                        selectedQuestion = qText,
                        onQuestionChange = { qText = it; errorMsg = null },
                        answer = newQAnswer,
                        onAnswerChange = { newQAnswer = it; errorMsg = null },
                        isCustomMode = qCustom,
                        onCustomModeChange = { qCustom = it; errorMsg = null }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            val cq = qText.trim()
                            val ca = newQAnswer.trim()
                            when {
                                cq.isEmpty() -> errorMsg = "Please choose or type a question."
                                ca.isEmpty() -> errorMsg = "Please type your secret answer."
                                else -> {
                                    Prefs.setSecurityQuestion(cq, ca)
                                    errorMsg = null
                                    step = 4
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
                        Text("Save Secret Question ✓", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                } else {
                    // PIN / Pattern Entry Card (Steps 1, 2, or 3)
                    val totalSteps = if (target == ChangeLockTarget.SECURITY_QUESTION) 2 else 3
                    val stepTitle = when (step) {
                        1 -> "Step 1 of $totalSteps: Enter Your OLD Lock"
                        2 -> "Step 2 of 3: Pick a NEW Lock"
                        else -> "Step 3 of 3: Repeat Your NEW Lock"
                    }
                    val stepSubtitle = when (step) {
                        1 -> if (target == ChangeLockTarget.APPS_PIN) {
                            "First, enter your current backup lock for protected apps."
                        } else {
                            "First, enter your current FaceGuard lock so we know it's you."
                        }
                        2 -> "Pick a Number PIN (4–6 digits) or draw a Pattern (4+ dots)."
                        else -> "Enter the exact same lock one more time so we know you remember it."
                    }

                    Text(
                        text = stepTitle,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stepSubtitle,
                        color = Color(0xFFA5C4D4),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Let user switch between PIN & Pattern on Step 1 and Step 2 (locked to choice on Step 3)
                    if (step == 1 || step == 2) {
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
                                onShort = { errorMsg = "Connect at least 4 dots!" },
                                onPattern = { code -> handleLockInput(code, fromPattern = true) }
                            )
                        }
                    } else {
                        PinDotsIndicator(
                            length = pinText.length,
                            maxLength = 6,
                            isError = errorMsg != null,
                            shakeTrigger = pinShake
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
                            onOk = { handleLockInput(pinText, fromPattern = false) },
                            okEnabled = pinText.length >= 4 && !isTransitioning,
                            okLabel = if (step == 3) "Save" else "Next",
                            buttonSize = 64.dp
                        )
                    }

                    if (step == 1 && Prefs.hasSecurityQuestion() && target != ChangeLockTarget.FORGOT_PIN_OVERLAY) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Forgot your old lock? Answer secret question",
                            color = Color(0xFF00E5FF),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    forgotOldMode = true
                                    errorMsg = null
                                    successHint = null
                                    pinText = ""
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    } else if (step == 3) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "← Pick a different new lock",
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    step = 2
                                    pinText = ""
                                    newLockDraft = ""
                                    errorMsg = null
                                    successHint = null
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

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

                AnimatedVisibility(visible = successHint != null && errorMsg == null && step < 4, enter = fadeIn(), exit = fadeOut()) {
                    successHint?.let {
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
private fun ChangeProgressBar(step: Int, labels: List<String>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEachIndexed { idx, label ->
            val stepNum = idx + 1
            val done = step > stepNum
            val active = step == stepNum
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
                    text = if (done) "✓ $label" else "$stepNum. $label",
                    color = textColor,
                    fontSize = 11.sp,
                    fontWeight = if (active || done) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
