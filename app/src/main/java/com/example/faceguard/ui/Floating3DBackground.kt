package com.example.faceguard.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class OrbSpec(
    val baseX: Float,
    val baseY: Float,
    val baseZ: Float,
    val radius: Float,
    val speed: Float,
    val phase: Float,
    val coreHex: Int,
    val rimHex: Int
)

private data class ParticleSpec(
    val x: Float,
    val baseY: Float,
    val z: Float,
    val speed: Float,
    val size: Float,
    val phase: Float,
    val isEmerald: Boolean
)

private object Scene3DData {
    val orbs = listOf(
        OrbSpec(-1.95f, -1.65f, 4.4f, 0.72f, 0.55f, 0.0f, 0xFF00E5FF.toInt(), 0xFF80F4FF.toInt()),
        OrbSpec(2.05f, 1.45f, 4.1f, 0.62f, 0.70f, 1.4f, 0xFF10B981.toInt(), 0xFF6FFBB8.toInt()),
        OrbSpec(1.65f, -2.10f, 5.8f, 0.48f, 0.48f, 2.9f, 0xFF00E5FF.toInt(), 0xFF9CF0FF.toInt()),
        OrbSpec(-1.85f, 1.75f, 5.4f, 0.54f, 0.62f, 4.1f, 0xFF10B981.toInt(), 0xFF6FFBB8.toInt()),
        OrbSpec(0.35f, -2.75f, 6.4f, 0.36f, 0.85f, 2.1f, 0xFF38BDF8.toInt(), 0xFFBAE6FD.toInt()),
        OrbSpec(-0.30f, 2.55f, 5.2f, 0.42f, 0.58f, 5.0f, 0xFF00E5FF.toInt(), 0xFF9CF0FF.toInt())
    )

    val particles = List(26) { i ->
        val fx = ((i * 73) % 100) / 100f * 5.6f - 2.8f
        val fy = ((i * 41) % 100) / 100f * 6.0f - 3.0f
        val fz = 3.2f + ((i * 29) % 100) / 100f * 5.2f
        ParticleSpec(
            x = fx,
            baseY = fy,
            z = fz,
            speed = 0.22f + (i % 5) * 0.06f,
            size = 2.0f + (i % 3) * 1.1f,
            phase = i * 0.7f,
            isEmerald = i % 3 == 0
        )
    }

    // Unit octahedron vertices + outer floating shield ring vertices
    val crystalVerts = arrayOf(
        floatArrayOf(0f, -1.25f, 0f),
        floatArrayOf(0f, 1.25f, 0f),
        floatArrayOf(-1.05f, 0f, 0f),
        floatArrayOf(1.05f, 0f, 0f),
        floatArrayOf(0f, 0f, -1.05f),
        floatArrayOf(0f, 0f, 1.05f)
    )

    val crystalEdges = arrayOf(
        intArrayOf(0, 2), intArrayOf(0, 3), intArrayOf(0, 4), intArrayOf(0, 5),
        intArrayOf(1, 2), intArrayOf(1, 3), intArrayOf(1, 4), intArrayOf(1, 5),
        intArrayOf(2, 4), intArrayOf(4, 3), intArrayOf(3, 5), intArrayOf(5, 2)
    )
}

/**
 * 3D floating holographic background for Compose screens (AppGateScreen, ChangeLockScreen, Recovery).
 * Renders a drifting 3D perspective floor grid, rotating 3D crystal wireframe, and parallax glass spheres.
 */
@Composable
fun Floating3DBackground(modifier: Modifier = Modifier) {
    var timeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val startNs = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                timeSec = ((now - startNs) / 1_000_000_000.0).toFloat()
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val t = timeSec
        val cx = w * 0.5f
        val cy = h * 0.46f
        val focal = min(w, h) * 0.95f

        // 1. Deep Obsidian Gradient Canvas
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF04070F),
                    Color(0xFF081020),
                    Color(0xFF050812)
                )
            )
        )

        // Subtle ambient corners
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2800E5FF), Color.Transparent),
                center = Offset(w * 0.15f, h * 0.18f),
                radius = w * 0.65f
            ),
            center = Offset(w * 0.15f, h * 0.18f),
            radius = w * 0.65f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2210B981), Color.Transparent),
                center = Offset(w * 0.88f, h * 0.78f),
                radius = w * 0.65f
            ),
            center = Offset(w * 0.88f, h * 0.78f),
            radius = w * 0.65f
        )

        // 2. 3D Perspective Scrolling Cyber Floor Grid
        val floorY = 2.45f
        val zMin = 1.6f
        val zMax = 11.5f
        val gridHalfW = 7.0f
        val horizonY = h * 0.54f

        for (gx in -6..6) {
            val wx = gx * 0.9f
            val x1 = cx + (wx / zMin) * focal
            val y1 = horizonY + (floorY / zMin) * focal
            val x2 = cx + (wx / zMax) * focal
            val y2 = horizonY + (floorY / zMax) * focal
            val edgeAlpha = (0.18f - kotlin.math.abs(gx) * 0.022f).coerceAtLeast(0.03f)
            drawLine(
                color = Color(0xFF00E5FF).copy(alpha = edgeAlpha),
                start = Offset(x1, y1),
                end = Offset(x2, y2),
                strokeWidth = 1.2f
            )
        }
        val zScroll = (t * 0.45f) % 1.0f
        for (zi in 0..10) {
            val wz = zMax - zi * 0.95f - zScroll * 0.95f
            if (wz < zMin) continue
            val xL = cx + (-gridHalfW / wz) * focal
            val xR = cx + (gridHalfW / wz) * focal
            val py = horizonY + (floorY / wz) * focal
            val depthAlpha = ((1f - (wz - zMin) / (zMax - zMin)) * 0.22f).coerceIn(0.02f, 0.22f)
            drawLine(
                color = Color(0xFF00E5FF).copy(alpha = depthAlpha),
                start = Offset(xL.coerceAtLeast(0f), py),
                end = Offset(xR.coerceAtMost(w), py),
                strokeWidth = 1.2f
            )
        }

        // 3. Slowly Rotating 3D Wireframe Polyhedron behind the card
        val rotY = t * 0.32f
        val rotX = t * 0.19f + 0.35f
        val cosY = cos(rotY); val sinY = sin(rotY)
        val cosX = cos(rotX); val sinX = sin(rotX)
        val projected = Array(Scene3DData.crystalVerts.size) { FloatArray(3) }
        val crystalZCenter = 5.4f
        val crystalYOffset = -0.35f + sin(t * 0.7f) * 0.12f

        for (i in Scene3DData.crystalVerts.indices) {
            val v = Scene3DData.crystalVerts[i]
            val rx = v[0] * cosY + v[2] * sinY
            val rz1 = -v[0] * sinY + v[2] * cosY
            val ry = v[1] * cosX - rz1 * sinX
            val rz = v[1] * sinX + rz1 * cosX + crystalZCenter
            val sx = cx + (rx / rz) * focal
            val sy = cy + ((ry + crystalYOffset) / rz) * focal
            projected[i][0] = sx
            projected[i][1] = sy
            projected[i][2] = rz
        }
        for (edge in Scene3DData.crystalEdges) {
            val a = projected[edge[0]]
            val b = projected[edge[1]]
            val avgZ = (a[2] + b[2]) * 0.5f
            val alpha = ((6.6f - avgZ) / 2.2f).coerceIn(0.06f, 0.24f)
            drawLine(
                color = Color(0xFF00E5FF).copy(alpha = alpha),
                start = Offset(a[0], a[1]),
                end = Offset(b[0], b[1]),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round
            )
        }

        // 4. Floating 3D Luminous Particles
        for (p in Scene3DData.particles) {
            val pyWorld = ((p.baseY - t * p.speed + 3.0f) % 6.0f + 6.0f) % 6.0f - 3.0f
            val pxWorld = p.x + sin(t * 0.6f + p.phase) * 0.18f
            val sx = cx + (pxWorld / p.z) * focal
            val sy = cy + (pyWorld / p.z) * focal
            val pr = (p.size / p.z) * 3.8f
            val pAlpha = ((8.5f - p.z) / 5.5f * 0.45f).coerceIn(0.08f, 0.45f)
            val baseCol = if (p.isEmerald) Color(0xFF10B981) else Color(0xFF00E5FF)
            drawCircle(
                color = baseCol.copy(alpha = pAlpha),
                radius = pr,
                center = Offset(sx, sy)
            )
        }

        // 5. Depth-sorted 3D Translucent Glass Orbs (painter's algorithm: far to near)
        val sortedOrbs = Scene3DData.orbs
            .map { orb ->
                val wx = orb.baseX + cos(t * orb.speed * 0.7f + orb.phase) * 0.20f
                val wy = orb.baseY + sin(t * orb.speed + orb.phase) * 0.24f
                val wz = orb.baseZ + sin(t * orb.speed * 0.5f + orb.phase) * 0.45f
                orb to floatArrayOf(wx, wy, wz)
            }
            .sortedByDescending { it.second[2] }

        for ((orb, pos) in sortedOrbs) {
            val wz = pos[2].coerceAtLeast(2.2f)
            val sx = cx + (pos[0] / wz) * focal
            val sy = cy + (pos[1] / wz) * focal
            val sr = (orb.radius / wz) * focal
            val center = Offset(sx, sy)
            val coreColor = Color(orb.coreHex)
            val rimColor = Color(orb.rimHex)

            // Outer ambient glow halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(coreColor.copy(alpha = 0.24f), Color.Transparent),
                    center = center,
                    radius = sr * 1.9f
                ),
                center = center,
                radius = sr * 1.9f
            )

            // 3D Shaded Glass Sphere Body (off-center light source)
            val lightCenter = Offset(sx - sr * 0.34f, sy - sr * 0.34f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        rimColor.copy(alpha = 0.46f),
                        coreColor.copy(alpha = 0.24f),
                        coreColor.copy(alpha = 0.08f),
                        Color(0xFF040812).copy(alpha = 0.35f)
                    ),
                    center = lightCenter,
                    radius = sr * 1.35f
                ),
                center = center,
                radius = sr
            )

            // Fresnel rim ring + crisp specular glints
            drawCircle(
                color = rimColor.copy(alpha = 0.32f),
                radius = sr,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.38f),
                radius = sr * 0.16f,
                center = Offset(sx - sr * 0.36f, sy - sr * 0.36f)
            )
        }
    }
}

/**
 * Hardware-accelerated Android View version of Floating3DBackground for LockOverlay (WindowManager).
 * Preallocates Paints & unit shaders so per-frame animation produces zero heap churn.
 */
class Floating3DBackgroundView @JvmOverloads constructor(
    ctx: Context,
    attrs: AttributeSet? = null
) : View(ctx, attrs) {

    private var animator: ValueAnimator? = null
    private var startMs = SystemClock.uptimeMillis()
    private var timeSec = 0f

    private val bgPaint = Paint()
    private val auraLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val auraRightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF00E5FF.toInt()
        strokeWidth = 1.3f
    }
    private val crystalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF00E5FF.toInt()
        strokeWidth = 2.0f
        strokeCap = Paint.Cap.ROUND
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spherePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
    }
    private val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x61FFFFFF
    }

    private val projVerts = Array(Scene3DData.crystalVerts.size) { FloatArray(3) }
    private val orbPositions = Array(Scene3DData.orbs.size) { FloatArray(4) } // wx, wy, wz, idx
    private val shaderMatrix = Matrix()

    // Unit-radius gradients transformed per orb with zero allocation
    private val haloShaders = Scene3DData.orbs.map { orb ->
        RadialGradient(
            0f, 0f, 1.9f,
            intArrayOf(applyAlpha(orb.coreHex, 0.24f), AndroidColor.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
    }
    private val sphereShaders = Scene3DData.orbs.map { orb ->
        RadialGradient(
            -0.34f, -0.34f, 1.35f,
            intArrayOf(
                applyAlpha(orb.rimHex, 0.45f),
                applyAlpha(orb.coreHex, 0.24f),
                applyAlpha(orb.coreHex, 0.08f),
                0x59040812
            ),
            floatArrayOf(0f, 0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        bgPaint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0xFF04070F.toInt(), 0xFF081020.toInt(), 0xFF050812.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        val r = w * 0.65f
        auraLeftPaint.shader = RadialGradient(
            w * 0.15f, h * 0.18f, r,
            intArrayOf(0x2800E5FF, AndroidColor.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
        auraRightPaint.shader = RadialGradient(
            w * 0.88f, h * 0.78f, r,
            intArrayOf(0x2210B981, AndroidColor.TRANSPARENT),
            null,
            Shader.TileMode.CLAMP
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startMs = SystemClock.uptimeMillis()
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 10_000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                timeSec = (SystemClock.uptimeMillis() - startMs) / 1000f
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: AndroidCanvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = timeSec
        val cx = w * 0.5f
        val cy = h * 0.46f
        val focal = min(w, h) * 0.95f

        // 1. Background & Ambient Glows
        c.drawRect(0f, 0f, w, h, bgPaint)
        c.drawCircle(w * 0.15f, h * 0.18f, w * 0.65f, auraLeftPaint)
        c.drawCircle(w * 0.88f, h * 0.78f, w * 0.65f, auraRightPaint)

        // 2. 3D Perspective Scrolling Cyber Floor Grid
        val floorY = 2.45f
        val zMin = 1.6f
        val zMax = 11.5f
        val gridHalfW = 7.0f
        val horizonY = h * 0.54f

        for (gx in -6..6) {
            val wx = gx * 0.9f
            val x1 = cx + (wx / zMin) * focal
            val y1 = horizonY + (floorY / zMin) * focal
            val x2 = cx + (wx / zMax) * focal
            val y2 = horizonY + (floorY / zMax) * focal
            val edgeAlpha = (0.18f - kotlin.math.abs(gx) * 0.022f).coerceAtLeast(0.03f)
            gridPaint.alpha = (edgeAlpha * 255).toInt()
            c.drawLine(x1, y1, x2, y2, gridPaint)
        }
        val zScroll = (t * 0.45f) % 1.0f
        for (zi in 0..10) {
            val wz = zMax - zi * 0.95f - zScroll * 0.95f
            if (wz < zMin) continue
            val xL = (cx + (-gridHalfW / wz) * focal).coerceAtLeast(0f)
            val xR = (cx + (gridHalfW / wz) * focal).coerceAtMost(w)
            val py = horizonY + (floorY / wz) * focal
            val depthAlpha = ((1f - (wz - zMin) / (zMax - zMin)) * 0.22f).coerceIn(0.02f, 0.22f)
            gridPaint.alpha = (depthAlpha * 255).toInt()
            c.drawLine(xL, py, xR, py, gridPaint)
        }

        // 3. Rotating 3D Crystal Wireframe
        val rotY = t * 0.32f
        val rotX = t * 0.19f + 0.35f
        val cosY = cos(rotY); val sinY = sin(rotY)
        val cosX = cos(rotX); val sinX = sin(rotX)
        val crystalZCenter = 5.4f
        val crystalYOffset = -0.35f + sin(t * 0.7f) * 0.12f

        for (i in Scene3DData.crystalVerts.indices) {
            val v = Scene3DData.crystalVerts[i]
            val rx = v[0] * cosY + v[2] * sinY
            val rz1 = -v[0] * sinY + v[2] * cosY
            val ry = v[1] * cosX - rz1 * sinX
            val rz = v[1] * sinX + rz1 * cosX + crystalZCenter
            projVerts[i][0] = cx + (rx / rz) * focal
            projVerts[i][1] = cy + ((ry + crystalYOffset) / rz) * focal
            projVerts[i][2] = rz
        }
        for (edge in Scene3DData.crystalEdges) {
            val a = projVerts[edge[0]]
            val b = projVerts[edge[1]]
            val avgZ = (a[2] + b[2]) * 0.5f
            val alpha = ((6.6f - avgZ) / 2.2f).coerceIn(0.06f, 0.24f)
            crystalPaint.alpha = (alpha * 255).toInt()
            c.drawLine(a[0], a[1], b[0], b[1], crystalPaint)
        }

        // 4. Floating 3D Dust Particles
        for (p in Scene3DData.particles) {
            val pyWorld = ((p.baseY - t * p.speed + 3.0f) % 6.0f + 6.0f) % 6.0f - 3.0f
            val pxWorld = p.x + sin(t * 0.6f + p.phase) * 0.18f
            val sx = cx + (pxWorld / p.z) * focal
            val sy = cy + (pyWorld / p.z) * focal
            val pr = (p.size / p.z) * 3.8f
            val pAlpha = ((8.5f - p.z) / 5.5f * 0.45f).coerceIn(0.08f, 0.45f)
            particlePaint.color = if (p.isEmerald) 0xFF10B981.toInt() else 0xFF00E5FF.toInt()
            particlePaint.alpha = (pAlpha * 255).toInt()
            c.drawCircle(sx, sy, pr, particlePaint)
        }

        // 5. Depth-sorted 3D Orbs
        for (i in Scene3DData.orbs.indices) {
            val orb = Scene3DData.orbs[i]
            orbPositions[i][0] = orb.baseX + cos(t * orb.speed * 0.7f + orb.phase) * 0.20f
            orbPositions[i][1] = orb.baseY + sin(t * orb.speed + orb.phase) * 0.24f
            orbPositions[i][2] = (orb.baseZ + sin(t * orb.speed * 0.5f + orb.phase) * 0.45f).coerceAtLeast(2.2f)
            orbPositions[i][3] = i.toFloat()
        }
        // Simple insertion sort of 6 elements descending by z
        for (i in 1 until orbPositions.size) {
            var j = i
            while (j > 0 && orbPositions[j - 1][2] < orbPositions[j][2]) {
                val tmp = orbPositions[j - 1]
                orbPositions[j - 1] = orbPositions[j]
                orbPositions[j] = tmp
                j--
            }
        }

        for (pos in orbPositions) {
            val idx = pos[3].toInt()
            val orb = Scene3DData.orbs[idx]
            val wz = pos[2]
            val sx = cx + (pos[0] / wz) * focal
            val sy = cy + (pos[1] / wz) * focal
            val sr = (orb.radius / wz) * focal

            shaderMatrix.reset()
            shaderMatrix.setScale(sr, sr)
            shaderMatrix.postTranslate(sx, sy)

            val haloShader = haloShaders[idx]
            haloShader.setLocalMatrix(shaderMatrix)
            haloPaint.shader = haloShader
            c.drawCircle(sx, sy, sr * 1.9f, haloPaint)

            val spShader = sphereShaders[idx]
            spShader.setLocalMatrix(shaderMatrix)
            spherePaint.shader = spShader
            c.drawCircle(sx, sy, sr, spherePaint)

            rimPaint.color = applyAlpha(orb.rimHex, 0.32f)
            c.drawCircle(sx, sy, sr, rimPaint)
            c.drawCircle(sx - sr * 0.36f, sy - sr * 0.36f, sr * 0.16f, glintPaint)
        }
    }

    private fun applyAlpha(argb: Int, alpha: Float): Int {
        val a = (alpha * 255).toInt().coerceIn(0, 255)
        return (a shl 24) or (argb and 0x00FFFFFF)
    }
}
