package com.example.faceguard.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import com.example.faceguard.core.Guard
import com.example.faceguard.core.Prefs
import com.example.faceguard.core.Verdict
import com.example.faceguard.face.FaceEngine
import com.example.faceguard.face.toUprightBitmap
import java.util.concurrent.Executors

class GuardService : LifecycleService() {
    private val exec = Executors.newSingleThreadExecutor()
    private var desired = false
    private var bound = false
    private var binding = false
    @Volatile private var checkSeq = 0
    @Volatile private var lastCheckStartMs = 0L
    @Volatile private var isChecking = false
    private val checkIntervalMs = 3000L
    private var owners: List<FloatArray> = emptyList()

    private val screenOffReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                Guard.onScreenOff()
            }
        }
    }

    private val testStopReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "com.example.faceguard.STOP_GUARD") {
                Log.d("FG", "received broadcast STOP_GUARD")
                stopSelf()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        try {
            registerReceiver(screenOffReceiver, android.content.IntentFilter(Intent.ACTION_SCREEN_OFF))
            ContextCompat.registerReceiver(
                this,
                testStopReceiver,
                android.content.IntentFilter("com.example.faceguard.STOP_GUARD"),
                ContextCompat.RECEIVER_EXPORTED
            )
        } catch (e: Exception) {
            Log.e("FG", "registerReceiver failed", e)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        Log.d("FG", "service_start")
        try {
            goForeground()
            Log.d("FG", "service_foreground_ok")
        } catch (e: Exception) {
            Log.e("FG", "service_fail", e)
            stopSelf()
            return START_NOT_STICKY
        }
        Guard.onServiceReady()
        return START_STICKY
    }

    private fun goForeground() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("guard", "FaceGuard", NotificationManager.IMPORTANCE_LOW)
        )
        val n = NotificationCompat.Builder(this, "guard")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("FaceGuard is active")
            .setOngoing(true).build()
        startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
    }

    /** on=true binds the front camera and starts checking; on=false releases it. */
    fun applyChecking(on: Boolean) {
        if (desired != on) {
            desired = on
            if (on) {
                lastCheckStartMs = 0L // immediate check on new session
            }
            reconcile()
        }
    }

    private fun reconcile() {
        if (binding) return
        if (desired == bound) return
        binding = true
        val fut = ProcessCameraProvider.getInstance(this)
        fut.addListener({
            try {
                val p = fut.get()
                if (desired) {
                    bindAnalysis(p)
                    bound = true
                    Log.d("FG", "camera bind")
                } else {
                    p.unbindAll()
                    bound = false
                    Log.d("FG", "camera unbind")
                }
            } catch (e: Exception) {
                Log.e("FG", "camera reconcile failed", e)
                bound = false
            }
            binding = false
            if (desired != bound) reconcile()
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindAnalysis(p: ProcessCameraProvider) {
        p.unbindAll()
        owners = Prefs.owners
        lastCheckStartMs = 0L
        isChecking = false
        val an = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        an.setAnalyzer(exec) { img ->
            val now = SystemClock.elapsedRealtime()
            if (!desired || isChecking || (now - lastCheckStartMs < checkIntervalMs && lastCheckStartMs != 0L)) {
                img.close()
                return@setAnalyzer
            }

            isChecking = true
            val seq = ++checkSeq
            val startMs = SystemClock.elapsedRealtime()
            lastCheckStartMs = startMs

            try {
                val bmp = img.toUprightBitmap()
                val analysis = FaceEngine.get(this).analyzeLargestFace(bmp)
                val detectMs = analysis?.detectMs ?: 0L
                val embedMs = analysis?.embedMs ?: 0L
                val totalMs = SystemClock.elapsedRealtime() - startMs

                Log.d("FG", "check seq=$seq startMs=$startMs detectMs=$detectMs embedMs=$embedMs totalMs=$totalMs")

                val (v, score) = when {
                    analysis == null || analysis.embedding == null -> Pair(Verdict.NO_FACE, 0f)
                    analysis.eyesClosed -> Pair(Verdict.EYES_CLOSED, 0f)
                    else -> {
                        val bestScore = FaceEngine.best(analysis.embedding, owners)
                        if (bestScore > Prefs.threshold) Pair(Verdict.USER, bestScore)
                        else Pair(Verdict.STRANGER, bestScore)
                    }
                }
                Guard.onVerdict(v, score)
            } catch (x: Exception) {
                Log.e("FG", "check seq=$seq failed", x)
            } finally {
                isChecking = false
                img.close()
            }
        }
        try {
            p.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, an)
        } catch (x: Exception) {
            Log.e("FG", "bindToLifecycle failed", x)
            bound = false
            Guard.onServiceFailed()
        }
    }

    override fun onDestroy() {
        try { unregisterReceiver(screenOffReceiver) } catch (e: Exception) { Log.e("FG", "unregisterReceiver failed", e) }
        try { unregisterReceiver(testStopReceiver) } catch (e: Exception) { Log.e("FG", "unregister testStopReceiver failed", e) }
        instance = null
        exec.shutdown()
        try { ProcessCameraProvider.getInstance(this).get().unbindAll() } catch (e: Exception) { Log.e("FG", "unbindAll failed", e) }
        super.onDestroy()
    }

    companion object {
        @Volatile var instance: GuardService? = null

        fun start(ctx: Context): Boolean = try {
            ContextCompat.startForegroundService(ctx, Intent(ctx, GuardService::class.java))
            true
        } catch (e: Exception) {
            Log.e("FG", "start refused", e)
            false
        }

        fun stop(ctx: Context) {
            try {
                ctx.stopService(Intent(ctx, GuardService::class.java))
            } catch (e: Exception) {
                Log.e("FG", "stopService failed", e)
            }
        }
    }
}
