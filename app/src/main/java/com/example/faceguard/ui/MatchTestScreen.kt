package com.example.faceguard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.faceguard.core.Prefs
import com.example.faceguard.face.FaceCameraView
import com.example.faceguard.face.FaceEngine

@Composable
fun MatchTestScreen() {
    val owners = remember { Prefs.owners }
    var th by remember { mutableFloatStateOf(Prefs.threshold) }
    var text by remember { mutableStateOf(if (owners.isEmpty()) "Enroll faces first" else "Looking for face...") }
    var isUser by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF070A0F))
    ) {
        FaceCameraView(Modifier.fillMaxWidth().weight(1f), 1000) { e ->
            when {
                owners.isEmpty() -> {
                    text = "Enroll faces first"
                    isUser = false
                }
                e == null -> {
                    text = "NO FACE IN VIEW"
                    isUser = false
                }
                else -> {
                    val s = FaceEngine.best(e, owners)
                    isUser = s > th
                    text = (if (isUser) "USER MATCH ✓ " else "STRANGER ✗ ") + "%.2f".format(s)
                }
            }
        }
        Column(Modifier.padding(18.dp)) {
            Text(
                text = text,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = if (isUser) Color(0xFF00E5FF) else if (text.contains("STRANGER")) Color(0xFFFF3B30) else Color(0xFFAAAAAA)
            )
            Text(
                "Threshold: %.2f (higher = stricter)".format(th),
                fontSize = 13.sp,
                color = Color(0xFF888888),
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
            )
            Slider(
                value = th,
                onValueChange = { th = it },
                valueRange = 0.2f..0.8f,
                onValueChangeFinished = { Prefs.threshold = th },
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFF00E5FF),
                    activeTrackColor = Color(0xFF00E5FF),
                    inactiveTrackColor = Color(0xFF1B2434)
                )
            )
        }
    }
}
