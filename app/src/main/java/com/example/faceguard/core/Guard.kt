package com.example.faceguard.core

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.example.faceguard.overlay.LockOverlay
import com.example.faceguard.service.GuardService

enum class Verdict { USER, STRANGER, NO_FACE, EYES_CLOSED }

object Guard {
    private const val VERIFY_MS = 10_000L
    private const val POST_KEY_GRACE_MS = 0L
    private val main = Handler(Looper.getMainLooper())
    @Volatile var overlay: LockOverlay? = null
    @Volatile var currentPkg: String? = null
    private var verifiedUntil = 0L
    private var keyUnlocked = false
    private var keyUnlockedAt = 0L
    private var eyesClosed = 0
    private fun now() = SystemClock.elapsedRealtime()

    /** Main thread. AppWatcher calls this for a protected app only. */
    fun onForeground(ctx: Context, pkg: String) {
        val prot = Prefs.securityOn && pkg in Prefs.protectedPkgs
        Log.d("FG", "decision pkg=$pkg protected=$prot on=${Prefs.securityOn} cur=$currentPkg svc=${GuardService.instance != null}")
        if (!prot) { leave(); return }
        if (pkg != currentPkg) { currentPkg = pkg; verifiedUntil = 0; keyUnlocked = false; keyUnlockedAt = 0L; eyesClosed = 0 }
        if (GuardService.instance == null) {
            // FAIL CLOSED. Android 15 will not let us start the camera service from here.
            Log.e("FG", "service_not_running -> showing PAUSED lock")
            overlay?.show("PROTECTION PAUSED. Open FaceGuard to resume.", showResume = true)
            return
        }
        if (!keyUnlocked && now() >= verifiedUntil) show("Verifying...")
        CameraGate.request(true)
    }

    /** Compatibility adapter for legacy callers */
    fun onForegroundApp(ctx: Context, pkg: String) = onForeground(ctx, pkg)

    /** GuardService calls this when it is (re)started so a waiting protected app gets checked. */
    fun onServiceReady() {
        main.post {
            Log.d("FG", "service_ready cur=$currentPkg")
            if (currentPkg != null) { show("Verifying..."); CameraGate.request(true) }
        }
    }

    fun leave() {
        if (currentPkg != null) Log.d("FG", "left $currentPkg")
        currentPkg = null; verifiedUntil = 0; keyUnlocked = false; keyUnlockedAt = 0L; eyesClosed = 0
        hide("left"); CameraGate.request(false)
    }

    fun onVerdict(v: Verdict, score: Float = 0f) {
        main.post {
            if (currentPkg == null || !Prefs.securityOn) return@post
            Log.d("FG", "verdict $v score=$score keyUnlocked=$keyUnlocked")
            if (keyUnlocked) {
                if (POST_KEY_GRACE_MS > 0L && now() - keyUnlockedAt < POST_KEY_GRACE_MS) {
                    return@post
                }
                when (v) {
                    Verdict.USER -> {
                        eyesClosed = 0
                    }
                    Verdict.STRANGER -> {
                        keyUnlocked = false
                        eyesClosed = 0
                        verifiedUntil = 0
                        show("ACCESS DENIED")
                    }
                    Verdict.EYES_CLOSED -> {
                        if (++eyesClosed >= 2) {
                            keyUnlocked = false
                            verifiedUntil = 0
                            show("EYES CLOSED")
                        }
                    }
                    Verdict.NO_FACE -> {
                        eyesClosed = 0
                    }
                }
                return@post
            }

            when (v) {
                Verdict.USER -> { eyesClosed = 0; verifiedUntil = now() + VERIFY_MS; hide("user") }
                Verdict.STRANGER -> { eyesClosed = 0; verifiedUntil = 0; show("ACCESS DENIED") }
                Verdict.NO_FACE -> if (now() >= verifiedUntil) show("No face found. Look at the camera.")
                Verdict.EYES_CLOSED -> if (++eyesClosed >= 2) { verifiedUntil = 0; show("EYES CLOSED") }
            }
        }
    }

    /** Compatibility adapter for GuardService legacy caller */
    fun onFaceResult(v: Verdict) = onVerdict(v, 0f)

    fun keyUnlock() {
        keyUnlocked = true
        keyUnlockedAt = now()
        Log.d("FG", "key_unlock pkg=$currentPkg")
        hide("key")
        CameraGate.request(true)
    }
    fun pinUnlock() = keyUnlock()

    fun show(msg: String) { Log.d("FG", "lock_show $msg"); overlay?.show(msg) }
    fun hide(why: String = "") { Log.d("FG", "lock_hide $why"); overlay?.hide() }

    fun onScreenOff() {
        main.post {
            leave()
        }
    }

    fun onServiceFailed() {
        main.post {
            if (currentPkg != null) {
                overlay?.show("PROTECTION PAUSED. Open FaceGuard to resume.", showResume = true)
            }
        }
    }
}

object CameraGate {
    private val h = Handler(Looper.getMainLooper())
    private val stop = Runnable { GuardService.instance?.applyChecking(false) }
    fun request(on: Boolean) {
        h.removeCallbacks(stop)
        if (on) GuardService.instance?.applyChecking(true)
        else h.postDelayed(stop, 3000)          // a brief leave does not churn the camera
    }
}
