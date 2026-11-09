package com.example.faceguard.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/**
 * Cyber Dark Material3 color scheme — dark cyber navy with cyan highlights.
 */
val Mono = darkColorScheme(
    primary          = Color(0xFF00E5FF),
    onPrimary        = Color.Black,
    background       = Color(0xFF070A0F),
    onBackground     = Color.White,
    surface          = Color(0xFF101624),
    onSurface        = Color.White,
    surfaceVariant   = Color(0xFF1A2234),
    onSurfaceVariant = Color(0xFF90A0B8)
)

/**
 * Runs [block] every time the nearest lifecycle owner resumes.
 * Used to refresh permission / enrolment status after returning from Settings.
 */
@Composable
fun OnResume(block: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val cb    = rememberUpdatedState(block)
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) cb.value()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}
