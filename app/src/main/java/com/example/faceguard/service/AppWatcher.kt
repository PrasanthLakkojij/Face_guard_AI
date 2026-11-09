package com.example.faceguard.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.example.faceguard.core.Guard
import com.example.faceguard.core.Prefs
import com.example.faceguard.overlay.LockOverlay

class AppWatcher : AccessibilityService() {

    private val homePkgs by lazy {
        try {
            packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
            ).map { it.activityInfo.packageName }.toSet()
        } catch (e: Exception) {
            Log.e("FG", "queryIntentActivities HOME failed", e)
            emptySet()
        }
    }

    private fun imePkgs(): Set<String> = try {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
            .enabledInputMethodList.map { it.packageName }.toSet()
    } catch (e: Exception) {
        Log.e("FG", "imePkgs failed", e)
        emptySet()
    }

    private fun isLaunchableApp(pkg: String): Boolean = try {
        packageManager.getLaunchIntentForPackage(pkg) != null
    } catch (e: Exception) {
        Log.e("FG", "isLaunchableApp failed", e)
        false
    }

    override fun onServiceConnected() {
        Log.d("FG", "svc_connected")
        Guard.overlay = LockOverlay(this)
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        val cls = e.className?.toString().orEmpty()
        Log.d("FG", "event pkg=$pkg cls=$cls")
        when {
            pkg == packageName -> return                                   // our own app and overlay
            pkg in imePkgs() -> return                                     // keyboard
            pkg == "com.motorola.gamemode" || pkg.startsWith("com.motorola.gamemode") -> return // Moto game-mode panel
            pkg in homePkgs -> Guard.leave()                               // Home or Recents (launcher)
            pkg == "com.android.systemui" -> {                             // shade/volume ignored, Recents re-arms
                if (cls.contains("recent", true) || cls.contains("overview", true)) Guard.leave()
            }
            pkg in Prefs.protectedPkgs -> Guard.onForeground(this, pkg)    // challenge
            cls == "android.view.ViewGroup" || cls == "android.widget.FrameLayout" -> return // floating view/overlay
            isLaunchableApp(pkg) -> Guard.leave()                          // another normal app
            else -> return                                                 // dialogs, overlays
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        Log.d("FG", "svc_unbound")
        Guard.leave()
        Guard.overlay = null
        return super.onUnbind(intent)
    }
}
