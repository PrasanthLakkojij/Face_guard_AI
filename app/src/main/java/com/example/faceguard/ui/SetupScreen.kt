package com.example.faceguard.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.faceguard.Perms

/**
 * Permission checklist screen with Cyber Dark styling.
 * Each row opens the correct settings page and turns cyan (✓) on return.
 */
@Composable
fun SetupScreen() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    OnResume { tick++ }

    val camL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val notL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    val cam = remember(tick) { Perms.camera(ctx) }
    val notif = remember(tick) { Perms.notifications(ctx) }
    val acc = remember(tick) { Perms.accessibility(ctx) }
    val bat = remember(tick) { Perms.battery(ctx) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Permissions", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)

        PermRow(
            title = "Camera",
            why = "Verifies your face.",
            ok = cam
        ) { camL.launch(Manifest.permission.CAMERA) }

        if (Build.VERSION.SDK_INT >= 33)
            PermRow(
                title = "Notifications",
                why = "Shows the 'protection active' notice.",
                ok = notif
            ) { notL.launch(Manifest.permission.POST_NOTIFICATIONS) }

        PermRow(
            title = "Accessibility service",
            why = "Detects which app is open and draws the lock screen. " +
                    "Turn on 'FaceGuard'. If it is greyed out: App info > ⋮ > Allow restricted settings.",
            ok = acc
        ) { Perms.openAccessibility(ctx) }

        PermRow(
            title = "Battery: unrestricted",
            why = "Stops the system from killing protection.",
            ok = bat
        ) { Perms.openBattery(ctx) }

        PermRow(
            title = "Autostart (Xiaomi / Oppo / Vivo)",
            why = "Enable manually if your phone has this setting.",
            ok = null
        ) { Perms.openAutostart(ctx) }
    }
}

@Composable
fun PermRow(title: String, why: String, ok: Boolean?, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF101624)),
        border = BorderStroke(1.dp, if (ok == true) Color(0x6600E5FF) else Color(0xFF1B2434))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                Text(why, fontSize = 12.sp, color = Color(0xFF8A99AC))
            }
            if (ok == true)
                Text("✓", fontSize = 22.sp, color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
            else
                Button(
                    onClick = onClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF00E5FF),
                        contentColor = Color.Black
                    )
                ) {
                    Text("Open", fontWeight = FontWeight.Bold)
                }
        }
    }
}
