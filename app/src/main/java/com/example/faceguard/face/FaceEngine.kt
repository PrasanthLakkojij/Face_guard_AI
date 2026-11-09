package com.example.faceguard.face

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.os.SystemClock
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import java.nio.FloatBuffer
import kotlin.math.sqrt

/**
 * FROZEN CONTRACT — never rename or change signatures.
 *
 * Singleton face-recognition engine.
 * Pipeline: Bitmap → ML Kit face detection (eye landmarks) → 112×112 aligned crop →
 *           ONNX Runtime w600k_mbf.onnx → 512-d L2-normalised embedding.
 *
 * Matches your Python prototype: InsightFace buffalo_s, cosine similarity, threshold 0.5.
 */
class FaceEngine private constructor(ctx: Context) {

    private val env       = OrtEnvironment.getEnvironment()
    private val session: OrtSession =
        env.createSession(ctx.assets.open("w600k_mbf.onnx").readBytes())
    private val inputName = session.inputNames.first()

    private val detector  = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.15f)
            .build()
    )

    data class FaceAnalysis(
        val embedding: FloatArray?,
        val eyesClosed: Boolean,
        val detectMs: Long = 0L,
        val embedMs: Long = 0L
    )

    /**
     * Blocking — call ONLY from a background thread.
     * Evaluates face landmarks, eyes-open classification, and 512-d ArcFace embedding.
     */
    fun analyzeLargestFace(bitmap: Bitmap): FaceAnalysis? {
        val t0 = SystemClock.elapsedRealtime()
        val faces = Tasks.await(detector.process(InputImage.fromBitmap(bitmap, 0)))
        val detectMs = SystemClock.elapsedRealtime() - t0

        val f = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
            ?: return FaceAnalysis(embedding = null, eyesClosed = false, detectMs = detectMs, embedMs = 0L)

        val leftOpen = f.leftEyeOpenProbability
        val rightOpen = f.rightEyeOpenProbability
        // Detect closed eyes to protect against sleeping owner vulnerability
        val eyesClosed = when {
            leftOpen != null && rightOpen != null -> leftOpen < 0.35f && rightOpen < 0.35f
            leftOpen != null -> leftOpen < 0.20f
            rightOpen != null -> rightOpen < 0.20f
            else -> false
        }

        val a = f.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val b = f.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        val t1 = SystemClock.elapsedRealtime()
        val emb = if (a != null && b != null) {
            embed(align(bitmap, a, b))
        } else {
            null
        }
        val embedMs = SystemClock.elapsedRealtime() - t1

        return FaceAnalysis(embedding = emb, eyesClosed = eyesClosed, detectMs = detectMs, embedMs = embedMs)
    }

    /**
     * Backward-compatible convenience method.
     */
    fun embedLargestFace(bitmap: Bitmap): FloatArray? =
        analyzeLargestFace(bitmap)?.embedding

    /**
     * Eyes sorted by x so left/right naming never matters.
     * ArcFace standard 112×112 eye template coordinates.
     */
    private fun align(src: Bitmap, p1: PointF, p2: PointF): Bitmap {
        val (l, r) = if (p1.x <= p2.x) p1 to p2 else p2 to p1
        val m = Matrix()
        m.setPolyToPoly(
            floatArrayOf(l.x, l.y, r.x, r.y), 0,
            floatArrayOf(38.29f, 51.70f, 73.53f, 51.50f), 0, 2
        )
        val out = Bitmap.createBitmap(112, 112, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /**
     * Planar RGB, (v - 127.5) / 127.5 normalisation — same as InsightFace ArcFaceONNX.
     * Returns an L2-normalised 512-d embedding.
     */
    private fun embed(face: Bitmap): FloatArray {
        val px = IntArray(112 * 112)
        face.getPixels(px, 0, 112, 0, 0, 112, 112)
        val buf = FloatBuffer.allocate(3 * 112 * 112)
        // Planar order: R plane, G plane, B plane
        for (shift in intArrayOf(16, 8, 0))
            for (p in px) buf.put((((p shr shift) and 255) - 127.5f) / 127.5f)
        buf.rewind()
        OnnxTensor.createTensor(env, buf, longArrayOf(1, 3, 112, 112)).use { t ->
            session.run(mapOf(inputName to t)).use { res ->
                @Suppress("UNCHECKED_CAST")
                val v = (res[0].value as Array<FloatArray>)[0]
                val n = sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
                return FloatArray(v.size) { v[it] / n }   // L2-normalise
            }
        }
    }

    companion object {
        @Volatile private var inst: FaceEngine? = null

        /** Thread-safe singleton accessor. */
        fun get(ctx: Context): FaceEngine =
            inst ?: synchronized(this) {
                inst ?: FaceEngine(ctx.applicationContext).also { inst = it }
            }

        /** Dot product of two L2-normalised embeddings = cosine similarity. */
        fun score(a: FloatArray, b: FloatArray): Float {
            var s = 0f
            for (i in a.indices) s += a[i] * b[i]
            return s
        }

        /** Best cosine similarity between [x] and any owner embedding. -1 if no owners. */
        fun best(x: FloatArray, owners: List<FloatArray>): Float =
            owners.maxOfOrNull { score(it, x) } ?: -1f
    }
}
