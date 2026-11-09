package com.example.faceguard.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.faceguard.Perms
import com.example.faceguard.core.Prefs
import com.example.faceguard.face.FaceCameraView

@Composable
fun EnrollScreen(done: () -> Unit) {
    val ctx = LocalContext.current
    val list = remember { mutableStateListOf<FloatArray>() }
    var latest by remember { mutableStateOf<FloatArray?>(null) }
    val camL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    if (!Perms.camera(ctx)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF070A0F))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Camera permission needed.", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Button(
                onClick = { camL.launch(Manifest.permission.CAMERA) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black)
            ) { Text("Allow camera", fontWeight = FontWeight.Bold) }
        }
        return
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF070A0F))
    ) {
        FaceCameraView(Modifier.fillMaxWidth().weight(1f), 700) { latest = it }
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Captured ${list.size}/5   ${if (latest == null) "(no face)" else "(face ok ✓)"}",
                color = if (latest != null) Color(0xFF00E5FF) else Color(0xFFFF9500),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Text("Vary angle and light slightly between photos.", fontSize = 12.sp, color = Color(0xFFAAAAAA))
            Button(
                onClick = { list.add(latest!!); latest = null },
                modifier = Modifier.fillMaxWidth(),
                enabled = latest != null && list.size < 5,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black)
            ) { Text("Capture Photo", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { Prefs.owners = list.toList(); done() },
                modifier = Modifier.fillMaxWidth(),
                enabled = list.size >= 3,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34C759), contentColor = Color.Black)
            ) { Text("Save Face Data (${list.size} photos)", fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { list.clear() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF283446)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFAAAAAA))
            ) { Text("Reset") }
        }
    }
}
