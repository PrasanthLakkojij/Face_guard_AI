package com.example.faceguard.face

import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

@Composable
fun FaceCameraView(modifier: Modifier = Modifier, intervalMs: Long = 1000,
                   onEmbedding: (FloatArray?) -> Unit) {
    val owner = LocalLifecycleOwner.current
    val exec = remember { Executors.newSingleThreadExecutor() }
    val cb = rememberUpdatedState(onEmbedding)
    val providerRef = remember { arrayOfNulls<ProcessCameraProvider>(1) }
    DisposableEffect(Unit) { onDispose { providerRef[0]?.unbindAll(); exec.shutdown() } }

    AndroidView(modifier = modifier, factory = { c ->
        val pv = PreviewView(c)
        val fut = ProcessCameraProvider.getInstance(c)
        fut.addListener({
            val p = fut.get(); providerRef[0] = p
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }
            val an = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            var last = 0L
            an.setAnalyzer(exec) { img ->
                val t = SystemClock.elapsedRealtime()
                if (t - last >= intervalMs) {
                    last = t
                    val e = try { FaceEngine.get(c).embedLargestFace(img.toUprightBitmap()) }
                            catch (x: Exception) { android.util.Log.e("FG", "embedLargestFace failed", x); null }
                    pv.post { cb.value(e) }
                }
                img.close()
            }
            p.unbindAll()
            p.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, an)
        }, ContextCompat.getMainExecutor(c))
        pv
    })
}
