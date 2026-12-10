package com.example.faceguard.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.faceguard.core.Prefs
import kotlin.math.roundToInt

/**
 * Translucent obsidian frosted-glass card with subtle cyan-to-emerald rim glow.
 */
@Composable
fun FrostedGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier
            .shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = Color(0x4400E5FF),
                spotColor = Color(0x3310B981)
            ),
        shape = RoundedCornerShape(cornerRadius),
        color = Color(0xB80B1222),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0x5500E5FF),
                    Color(0x3310B981),
                    Color(0x4400E5FF)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

/**
 * Animated glowing circular PIN dots indicator (up to 6 digits) with shake on error.
 */
@Composable
fun PinDotsIndicator(
    length: Int,
    maxLength: Int = 6,
    isError: Boolean = false,
    shakeTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            for (i in 0 until 6) {
                shakeOffset.animateTo(
                    targetValue = if (i % 2 == 0) 16f else -16f,
                    animationSpec = spring(stiffness = 2200f, dampingRatio = 0.35f)
                )
            }
            shakeOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
        }
    }

    Row(
        modifier = modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until maxLength) {
            val filled = i < length
            val dotScale by animateFloatAsState(
                targetValue = if (filled) 1.25f else 1f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
                label = "pinDotScale"
            )
            val dotColor by animateColorAsState(
                targetValue = when {
                    isError -> Color(0xFFFF3B30)
                    filled -> Color(0xFF00E5FF)
                    else -> Color(0xFF233247)
                },
                label = "pinDotColor"
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    isError -> Color(0xFFFF3B30)
                    filled -> Color(0xFF80F4FF)
                    else -> Color(0xFF3A4E68)
                },
                label = "pinDotBorder"
            )

            Box(
                modifier = Modifier
                    .size(15.dp)
                    .scale(dotScale)
                    .clip(CircleShape)
                    .background(if (filled || isError) dotColor else Color(0x55121B2D))
                    .border(1.4.dp, borderColor, CircleShape)
            )
        }
    }
}

/**
 * Clean 3x4 glassmorphic circular PIN keypad (inspired by pin-lock-compose + Stitch design).
 */
@Composable
fun GlassPinKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onOk: () -> Unit,
    okEnabled: Boolean,
    okLabel: String = "OK",
    buttonSize: Dp = 66.dp,
    modifier: Modifier = Modifier
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("⌫", "0", okLabel)
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { key ->
                    when (key) {
                        "⌫" -> CircleKeypadButton(
                            label = "⌫",
                            size = buttonSize,
                            isPrimary = false,
                            enabled = true,
                            onClick = onBackspace
                        )
                        okLabel -> CircleKeypadButton(
                            label = okLabel,
                            size = buttonSize,
                            isPrimary = true,
                            enabled = okEnabled,
                            onClick = onOk
                        )
                        else -> CircleKeypadButton(
                            label = key,
                            size = buttonSize,
                            isPrimary = false,
                            enabled = true,
                            onClick = { onDigit(key) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CircleKeypadButton(
    label: String,
    size: Dp,
    isPrimary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
        label = "keyScale"
    )

    val bg = when {
        isPrimary && enabled -> Brush.radialGradient(
            colors = listOf(Color(0x5500E5FF), Color(0x2810B981))
        )
        pressed && enabled -> Brush.radialGradient(
            colors = listOf(Color(0x4400E5FF), Color(0x2200E5FF))
        )
        else -> Brush.radialGradient(
            colors = listOf(Color(0xAA162238), Color(0x880E1626))
        )
    }

    val borderCol = when {
        isPrimary && enabled -> Color(0xCC00E5FF)
        isPrimary && !enabled -> Color(0x33334155)
        pressed -> Color(0xFF00E5FF)
        else -> Color(0x4400E5FF)
    }

    val textCol = when {
        isPrimary && !enabled -> Color(0xFF4B5A70)
        isPrimary -> Color(0xFF00E5FF)
        else -> Color(0xFFF1F5F9)
    }

    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(bg)
            .border(1.2.dp, borderCol, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textCol,
            fontSize = if (label.length > 1) 15.sp else 23.sp,
            fontWeight = if (isPrimary) FontWeight.ExtraBold else FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Simple two-option pill switcher ("Number PIN" vs "Draw Pattern").
 */
@Composable
fun LockModePillSwitcher(
    isPatternMode: Boolean,
    onSelectPattern: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xAA080E1A))
            .border(1.dp, Color(0x3300E5FF), RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ModePillOption(
            title = "🔢 Number PIN",
            selected = !isPatternMode,
            onClick = { onSelectPattern(false) },
            modifier = Modifier.weight(1f)
        )
        ModePillOption(
            title = "⚡ Draw Pattern",
            selected = isPatternMode,
            onClick = { onSelectPattern(true) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ModePillOption(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) Color(0xFF00E5FF) else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = if (selected) Color(0xFF050811) else Color(0xFF94A3B8),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
        )
    }
}

/**
 * Kid-friendly Security Question chooser + secret answer form.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecurityQuestionForm(
    selectedQuestion: String,
    onQuestionChange: (String) -> Unit,
    answer: String,
    onAnswerChange: (String) -> Unit,
    isCustomMode: Boolean,
    onCustomModeChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "1. Tap a question you will always remember:",
            color = Color(0xFFBAC9CC),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Prefs.PRESET_SECURITY_QUESTIONS.forEach { q ->
                val isSelected = !isCustomMode && selectedQuestion == q
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) Color(0x3300E5FF) else Color(0x88111A2E))
                        .border(
                            1.dp,
                            if (isSelected) Color(0xFF00E5FF) else Color(0x33475569),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            onCustomModeChange(false)
                            onQuestionChange(q)
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = q,
                        color = if (isSelected) Color(0xFF00E5FF) else Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isCustomMode) Color(0x3310B981) else Color(0x88111A2E))
                    .border(
                        1.dp,
                        if (isCustomMode) Color(0xFF10B981) else Color(0x33475569),
                        RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        onCustomModeChange(true)
                        onQuestionChange("")
                    }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "✏️ Write my own question",
                    color = if (isCustomMode) Color(0xFF4EDEA3) else Color(0xFFE2E8F0),
                    fontSize = 11.sp,
                    fontWeight = if (isCustomMode) FontWeight.Bold else FontWeight.Normal
                )
            }
        }

        if (isCustomMode) {
            OutlinedTextField(
                value = selectedQuestion,
                onValueChange = onQuestionChange,
                label = { Text("Your question") },
                placeholder = { Text("e.g. What is my lucky number?") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = glassTextFieldColors()
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = "2. Type your secret answer:",
            color = Color(0xFFBAC9CC),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )

        OutlinedTextField(
            value = answer,
            onValueChange = onAnswerChange,
            label = { Text("Your secret answer") },
            placeholder = { Text("Type a word or name only you know") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = glassTextFieldColors()
        )
    }
}

@Composable
fun glassTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedContainerColor = Color(0x6609101E),
    unfocusedContainerColor = Color(0x5509101E),
    focusedBorderColor = Color(0xFF00E5FF),
    unfocusedBorderColor = Color(0xFF2B3A52),
    focusedLabelColor = Color(0xFF00E5FF),
    unfocusedLabelColor = Color(0xFF94A3B8),
    focusedPlaceholderColor = Color(0xFF64748B),
    unfocusedPlaceholderColor = Color(0xFF64748B)
)
