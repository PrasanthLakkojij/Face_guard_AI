package com.example.faceguard.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * 3x3 pattern pad, FaceGuard cyber neon theme.
 *
 * - onPattern(code): code is the dots as digits 1..9, e.g. "41235". Return true if accepted, false if wrong.
 *     accepted -> jelly wave along the pattern, then fade
 *     wrong    -> red line + side-to-side shake + haptic buzz, then fade
 * - onShort(): fewer than minDots dots were drawn (also shakes).
 * - Never sticky: lifting the finger or a cancel always finishes the gesture, and touching again
 *   instantly interrupts any result animation.
 * - Skipped dots are included automatically (1 -> 3 passes through 2), like the system pattern lock.
 *
 * Plain View, so it works inside the accessibility lock overlay AND in Compose (see PatternPad below).
 */
class PatternLockView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {

    var onPattern: ((String) -> Boolean)? = null
    var onShort: (() -> Unit)? = null
    var minDots = 4

    // ---- look (tune these) ----
    var green: Int = 0xFF00FF66.toInt()
    var red: Int = 0xFFFF3B3B.toInt()
    var idle: Int = 0xFF3E687A.toInt()
    private val dotRadiusF = 0.068f      // dot size relative to one cell
    private val hitRadiusF = 0.32f       // forgiving grab radius per cell
    private val shakeStrength = 0.16f    // side-to-side swing fraction of cell
    private val shakeCycles = 7.0        // number of side-to-side swings
    private val resultMs = 520L

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val idleRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val cx = FloatArray(9)
    private val cy = FloatArray(9)
    private val scale = FloatArray(9) { 1f }
    private val path = ArrayList<Int>()          // dot indexes 0..8
    private val popAnims = ArrayList<ValueAnimator>()
    private var fx = 0f
    private var fy = 0f
    private var dragging = false
    private var resultPlaying = false
    private var tint = green
    private var shakeX = 0f
    private var fade = 1f
    private var cell = 0f
    private var anim: ValueAnimator? = null

    // ---------- layout ----------
    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        val h = MeasureSpec.getSize(hSpec)
        val s = when {
            MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED -> (280 * resources.displayMetrics.density).toInt()
            MeasureSpec.getMode(hSpec) != MeasureSpec.UNSPECIFIED && h > 0 -> min(w, h)
            else -> w
        }
        setMeasuredDimension(s, s)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val size = min(w, h).toFloat()
        cell = size / 3f
        val ox = (w - size) / 2f
        val oy = (h - size) / 2f
        for (i in 0..8) {
            cx[i] = ox + cell * (i % 3 + 0.5f)
            cy[i] = oy + cell * (i / 3 + 0.5f)
        }
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        popAnims.forEach { it.cancel() }
        popAnims.clear()
        super.onDetachedFromWindow()
    }

    // ---------- drawing ----------
    override fun onDraw(c: Canvas) {
        if (cell <= 0f) return
        c.save()
        c.translate(shakeX, 0f)
        val a = (255 * fade).toInt().coerceIn(0, 255)

        linePaint.color = tint
        linePaint.alpha = a
        linePaint.strokeWidth = cell * 0.06f
        linePaint.setShadowLayer(cell * 0.10f, 0f, 0f, tint)
        for (i in 1 until path.size) {
            c.drawLine(cx[path[i - 1]], cy[path[i - 1]], cx[path[i]], cy[path[i]], linePaint)
        }
        if (dragging && path.isNotEmpty()) {
            c.drawLine(cx[path.last()], cy[path.last()], fx, fy, linePaint)
        }

        for (i in 0..8) {
            val on = i in path
            val s = scale[i]
            dotPaint.color = if (on) tint else idle
            dotPaint.alpha = if (on) a else 255
            if (on) {
                dotPaint.setShadowLayer(cell * 0.08f, 0f, 0f, tint)
            } else {
                dotPaint.clearShadowLayer()
                idleRingPaint.color = idle
                idleRingPaint.alpha = 85
                idleRingPaint.strokeWidth = cell * 0.012f
                c.drawCircle(cx[i], cy[i], cell * 0.15f, idleRingPaint)
            }
            c.drawCircle(cx[i], cy[i], cell * dotRadiusF * s * (if (on) 1.3f else 1f), dotPaint)
            if (on) {
                ringPaint.color = tint
                ringPaint.alpha = (a * 0.6f).toInt()
                ringPaint.strokeWidth = cell * 0.018f
                c.drawCircle(cx[i], cy[i], cell * 0.18f * s, ringPaint)
            }
        }
        c.restore()
    }

    // ---------- touch ----------
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                clearNow()                       // interrupts any running result animation
                dragging = true
                fx = e.x
                fy = e.y
                track(e.x, e.y)
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragging) {
                    fx = e.x
                    fy = e.y
                    track(e.x, e.y)
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    dragging = false
                    finish()
                }
            }
            MotionEvent.ACTION_CANCEL -> clearNow()
        }
        return true
    }

    private fun track(x: Float, y: Float) {
        if (cell <= 0f) return
        for (i in 0..8) {
            if (i in path) continue
            if (hypot(x - cx[i], y - cy[i]) > cell * hitRadiusF) continue
            if (path.isNotEmpty()) {
                for (m in between(path.last(), i)) {
                    if (m !in path) add(m)
                }
            }
            add(i)
            break
        }
    }

    /** Dots lying exactly on the straight line between a and b (e.g. 0 -> 2 includes 1). */
    private fun between(a: Int, b: Int): List<Int> {
        val r1 = a / 3
        val c1 = a % 3
        val dr = b / 3 - r1
        val dc = b % 3 - c1
        val g = gcd(abs(dr), abs(dc))
        if (g <= 1) return emptyList()
        return (1 until g).map { k -> (r1 + dr / g * k) * 3 + (c1 + dc / g * k) }
    }

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    private fun add(i: Int) {
        path.add(i)
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        val pAnim = ValueAnimator.ofFloat(1f, 1.5f, 1f).apply {
            duration = 200
            interpolator = OvershootInterpolator()
            addUpdateListener {
                if (!resultPlaying) scale[i] = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    popAnims.remove(this@apply)
                }
            })
        }
        popAnims.add(pAnim)
        pAnim.start()
    }

    // ---------- release ----------
    private fun finish() {
        if (path.isEmpty()) {
            clearNow()
            return
        }
        if (path.size < minDots) {
            onShort?.invoke()
            reject()
            return
        }
        val code = path.joinToString("") { (it + 1).toString() }
        val ok = onPattern?.invoke(code) ?: true
        if (ok) accept() else reject()
    }

    /** Jelly wave along the pattern, then fade. */
    private fun accept() {
        resultPlaying = true
        tint = green
        play(resultMs, { t ->
            for (k in path.indices) {
                val local = (t * 1.6f - k * 0.12f).coerceIn(0f, 1f)
                scale[path[k]] = 1f + 0.55f * sin(local * PI).toFloat()
            }
            fade = if (t > 0.6f) 1f - (t - 0.6f) / 0.4f else 1f
        }) { clearNow() }
    }

    /** Red line, side-to-side shake with decay, buzz, then fade. */
    private fun reject() {
        resultPlaying = true
        tint = red
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        play(resultMs, { t ->
            shakeX = (sin(t * shakeCycles * PI) * (1f - t) * cell * shakeStrength).toFloat()
            fade = if (t > 0.7f) 1f - (t - 0.7f) / 0.3f else 1f
        }) { clearNow() }
    }

    private fun play(ms: Long, onFrame: (Float) -> Unit, onDone: () -> Unit) {
        anim?.cancel()
        var cancelled = false
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ms
            addUpdateListener { onFrame(it.animatedValue as Float); invalidate() }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationCancel(a: Animator) { cancelled = true }
                override fun onAnimationEnd(a: Animator) { if (!cancelled) onDone() }
            })
            start()
        }
    }

    /** Back to a clean idle state. Safe to call any time. */
    fun clearNow() {
        anim?.cancel()
        popAnims.forEach { it.cancel() }
        popAnims.clear()
        path.clear()
        scale.fill(1f)
        shakeX = 0f
        fade = 1f
        tint = green
        dragging = false
        resultPlaying = false
        invalidate()
    }
}

/** Compose wrapper. Square, fills the available width or constrained box. */
@Composable
fun PatternPad(
    modifier: Modifier = Modifier,
    minDots: Int = 4,
    accentColor: Int = 0xFF00FF66.toInt(),
    onShort: () -> Unit = {},
    onPattern: (String) -> Boolean
) {
    val cb = rememberUpdatedState(onPattern)
    val short = rememberUpdatedState(onShort)
    AndroidView(
        modifier = modifier.aspectRatio(1f),
        factory = { c ->
            PatternLockView(c).apply {
                this.minDots = minDots
                this.green = accentColor
                this.onPattern = { code -> cb.value(code) }
                this.onShort = { short.value() }
            }
        }
    )
}
