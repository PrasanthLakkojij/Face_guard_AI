package com.example.faceguard

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.faceguard.core.Prefs
import com.example.faceguard.service.GuardService
import com.example.faceguard.ui.AppGateScreen
import com.example.faceguard.ui.AppsScreen
import com.example.faceguard.ui.ChangeLockScreen
import com.example.faceguard.ui.ChangeLockTarget
import com.example.faceguard.ui.EnrollScreen
import com.example.faceguard.ui.HomeScreen
import com.example.faceguard.ui.MatchTestScreen
import com.example.faceguard.ui.Mono
import com.example.faceguard.ui.SetupScreen

/**
 * Single Activity. Hosts the entire Compose UI.
 * Navigation is a plain String state variable — no nav library needed.
 */
class MainActivity : ComponentActivity() {
    private val isUnlockedState = mutableStateOf(false)
    private val forgotPinModeState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ensure status bar and navigation bar match the dark cyber navy background
        window.statusBarColor = android.graphics.Color.parseColor("#070A0F")
        window.navigationBarColor = android.graphics.Color.parseColor("#070A0F")
        consumeRecoveryExtra(intent)

        setContent {
            MaterialTheme(colorScheme = Mono) {
                Surface(
                    modifier = Modifier.fillMaxSize().systemBarsPadding(),
                    color = Color(0xFF070A0F)
                ) {
                    App(
                        isUnlockedState = isUnlockedState,
                        forgotPinModeState = forgotPinModeState,
                        onExitForgotPin = {
                            forgotPinModeState.value = false
                            moveTaskToBack(true)
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeRecoveryExtra(intent)
    }

    private fun consumeRecoveryExtra(i: Intent?) {
        if (i?.getBooleanExtra("forgot_pin", false) == true) {
            i.removeExtra("forgot_pin")
            forgotPinModeState.value = true
        }
    }

    override fun onStart() {
        super.onStart()
        consumeRecoveryExtra(intent)
        if (Prefs.securityOn && GuardService.instance == null) {
            val ok = GuardService.start(this)
            Log.d("FG", "ensure_running started=$ok")
        }
        if (intent?.getBooleanExtra("resume", false) == true) {
            intent.removeExtra("resume")
            Handler(Looper.getMainLooper()).postDelayed({ moveTaskToBack(true) }, 700)
        }
    }

    override fun onStop() {
        super.onStop()
        // Lock FaceGuard immediately whenever it is sent to background, recent tabs, or home
        isUnlockedState.value = false
        forgotPinModeState.value = false
    }
}

@Composable
fun App(
    isUnlockedState: MutableState<Boolean>,
    forgotPinModeState: MutableState<Boolean>,
    onExitForgotPin: () -> Unit
) {
    val isUnlocked by isUnlockedState
    val forgotPinMode by forgotPinModeState
    var screen by remember { mutableStateOf("home") }
    var hasQuestion by remember { mutableStateOf(Prefs.hasSecurityQuestion()) }

    if (forgotPinMode) {
        BackHandler(enabled = true) { onExitForgotPin() }
        ChangeLockScreen(
            target = ChangeLockTarget.FORGOT_PIN_OVERLAY,
            onDone = onExitForgotPin,
            onCancel = onExitForgotPin
        )
        return
    }

    // Hardware back button returns to home from any sub-screen (once unlocked).
    BackHandler(enabled = isUnlocked && screen != "home") { screen = "home" }

    val needsSetup = !Prefs.hasAppLock() || !Prefs.hasPin()
    if (needsSetup || (!isUnlocked && Prefs.entranceLock)) {
        AppGateScreen(initialForcePhase = 0) {
            hasQuestion = Prefs.hasSecurityQuestion()
            isUnlockedState.value = true
            screen = "home"
        }
        return
    }

    if (!hasQuestion && !Prefs.hasSecurityQuestion()) {
        AppGateScreen(initialForcePhase = 3) {
            hasQuestion = Prefs.hasSecurityQuestion()
            screen = "home"
        }
        return
    }

    when (screen) {
        "home"            -> HomeScreen { screen = it }
        "setup"           -> SetupScreen()
        "enroll"          -> EnrollScreen { screen = "home" }
        "apps"            -> AppsScreen()
        "test"            -> MatchTestScreen()
        "change_app_lock" -> ChangeLockScreen(ChangeLockTarget.APP_LOCK, onDone = { screen = "home" })
        "change_pin_lock" -> ChangeLockScreen(ChangeLockTarget.APPS_PIN, onDone = { screen = "home" })
        "change_question" -> ChangeLockScreen(ChangeLockTarget.SECURITY_QUESTION, onDone = { hasQuestion = Prefs.hasSecurityQuestion(); screen = "home" })
    }
}
