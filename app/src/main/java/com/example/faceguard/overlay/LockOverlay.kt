package com.example.faceguard.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.faceguard.MainActivity
import com.example.faceguard.R
import com.example.faceguard.core.Guard
import com.example.faceguard.core.Prefs

class LockOverlay(private val svc: AccessibilityService) {
    private val wm = svc.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var root: View? = null
    private var msgView: TextView? = null
    private var resumeBtn: Button? = null
    private var pinView: TextView? = null
    private var patternLockView: PatternView? = null
    private var keypadLayout: LinearLayout? = null
    private var toggleBtn: Button? = null
    private var isKeypadMode = true
    private var pin = ""

    fun show(message: String, showResume: Boolean = false) {
        if (root == null) build()
        msgView?.text = message
        if (message == "ACCESS DENIED" || message.contains("DENIED", ignoreCase = true) || message.contains("PAUSED", ignoreCase = true)) {
            msgView?.setTextColor(Color.parseColor("#FF3B30"))
        } else {
            msgView?.setTextColor(Color.parseColor("#00E5FF"))
        }
        resumeBtn?.visibility = if (showResume) View.VISIBLE else View.GONE
    }

    fun hide() {
        root?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
                Log.e("FG", "removeView failed", e)
            }
        }
        root = null
        pin = ""
        isKeypadMode = true
    }

    private fun dp(v: Int) = (v * svc.resources.displayMetrics.density).toInt()

    private fun tv(text: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(svc).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun makePillDrawable(bgColor: Int, strokeColor: Int = Color.TRANSPARENT, radiusDp: Int = 20): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(bgColor)
            if (strokeColor != Color.TRANSPARENT) {
                setStroke(dp(1), strokeColor)
            }
        }
    }

    private fun makeKeyDrawable(): StateListDrawable {
        val normal = makePillDrawable(Color.parseColor("#141923"), Color.parseColor("#00E5FF33"), 24)
        val pressed = makePillDrawable(Color.parseColor("#00E5FF44"), Color.parseColor("#00E5FF"), 24)
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun build() {
        // High-tech Cyber "ACCESS DENIED" graphic image header
        val bannerImg = ImageView(svc).apply {
            setImageResource(R.drawable.access_denied)
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
        }

        val msg = tv("ACCESS DENIED · FACE UNVERIFIED", 15f, Color.parseColor("#FF3B30"), bold = true).also {
            msgView = it
            it.setPadding(0, dp(10), 0, dp(6))
            it.letterSpacing = 0.05f
        }

        val resume = Button(svc).apply {
            text = "> OPEN FACEGUARD"
            textSize = 14f
            setTextColor(Color.BLACK)
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            background = makePillDrawable(Color.parseColor("#00E5FF"), Color.parseColor("#00E5FF"), 18)
            setPadding(dp(20), dp(10), dp(20), dp(10))
            setOnClickListener {
                try {
                    svc.startActivity(
                        Intent(svc, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            .putExtra("resume", true)
                    )
                } catch (e: Exception) {
                    Log.e("FG", "failed to launch MainActivity from overlay", e)
                }
            }
        }.also {
            resumeBtn = it
            it.visibility = View.GONE
        }

        val pinText = tv("Enter PIN", 14f, Color.parseColor("#AAAAAA")).also {
            pinView = it
            it.setPadding(0, dp(2), 0, dp(6))
        }

        // Custom 3x3 Cyber Pattern View
        val pView = PatternView(svc) { enteredPattern ->
            if (Prefs.checkPin(enteredPattern) || Prefs.checkAppLock(enteredPattern)) {
                Guard.pinUnlock()
            } else {
                pinView?.setTextColor(Color.parseColor("#FF3B30"))
                pinView?.text = "Pattern Incorrect"
                patternLockView?.setError()
            }
        }.also {
            patternLockView = it
            it.visibility = View.GONE
        }

        // Numeric Keypad Layout (Visible by default matching PIN 1930)
        val keys = keypad().also {
            keypadLayout = it
            it.visibility = View.VISIBLE
        }

        // Toggle between Pattern and Keypad
        val toggle = Button(svc).apply {
            text = "Switch to Pattern Lock"
            textSize = 13f
            setTextColor(Color.parseColor("#00E5FF"))
            isAllCaps = false
            background = makePillDrawable(Color.parseColor("#0F1420"), Color.parseColor("#00E5FF55"), 18)
            setPadding(dp(20), dp(6), dp(20), dp(6))
            setOnClickListener {
                isKeypadMode = !isKeypadMode
                if (isKeypadMode) {
                    pView.visibility = View.GONE
                    keys.visibility = View.VISIBLE
                    text = "Switch to Pattern Lock"
                    pinText.text = if (pin.isEmpty()) "Enter PIN" else "• ".repeat(pin.length).trim()
                } else {
                    keys.visibility = View.GONE
                    pView.visibility = View.VISIBLE
                    text = "Switch to Number PIN"
                    pinText.text = "Draw Pattern to Unlock"
                }
            }
        }.also { toggleBtn = it }

        val contentLayout = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(20), dp(20), dp(20))

            val bannerLp = LinearLayout.LayoutParams(dp(230), dp(160)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
            addView(bannerImg, bannerLp)
            addView(msg)

            val resumeLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
                bottomMargin = dp(10)
                gravity = Gravity.CENTER_HORIZONTAL
            }
            addView(resume, resumeLp)

            addView(pinText)
            addView(pView, LinearLayout.LayoutParams(dp(250), dp(250)))
            addView(keys)

            val toggleLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                gravity = Gravity.CENTER_HORIZONTAL
            }
            addView(toggle, toggleLp)
        }

        val scroll = ScrollView(svc).apply {
            isFillViewport = true
            addView(contentLayout, FrameLayout.LayoutParams(-1, -1))
        }

        val v = FrameLayout(svc).apply {
            setBackgroundColor(Color.parseColor("#FA06090F")) // Deep dark cyber glass background
            isClickable = true
            isFocusable = true
            addView(scroll, FrameLayout.LayoutParams(-1, -1))
        }

        val lp = WindowManager.LayoutParams(
            -1, -1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(v, lp)
        root = v
    }

    private fun keypad(): LinearLayout {
        val box = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("⌫", "0", "OK")
        )
        for (r in rows) {
            val row = LinearLayout(svc).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(0, dp(3), 0, dp(3))
            }
            for (k in r) {
                val btn = Button(svc).apply {
                    text = k
                    textSize = 19f
                    setTextColor(Color.WHITE)
                    typeface = Typeface.DEFAULT_BOLD
                    background = makeKeyDrawable()
                    setOnClickListener { onKey(k) }
                }
                val lp = LinearLayout.LayoutParams(dp(72), dp(48)).apply {
                    setMargins(dp(6), 0, dp(6), 0)
                }
                row.addView(btn, lp)
            }
            box.addView(row)
        }
        return box
    }

    private fun onKey(k: String) {
        when (k) {
            "⌫" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
            "OK" -> {
                if (Prefs.checkPin(pin) || Prefs.checkAppLock(pin)) {
                    Guard.pinUnlock()
                } else {
                    pin = ""
                    pinView?.setTextColor(Color.parseColor("#FF3B30"))
                    pinView?.text = "Wrong PIN"
                    return
                }
            }
            else -> if (pin.length < 6) pin += k
        }
        pinView?.setTextColor(Color.WHITE)
        pinView?.text = if (pin.isEmpty()) "Enter PIN" else "• ".repeat(pin.length).trim()
    }

    // ── Interactive 3x3 Cyber Neon Pattern Canvas ────────────────────────────
    class PatternView(context: Context, private val onPattern: (String) -> Unit) : View(context) {
        private val selected = mutableListOf<Int>()
        private var currX = 0f
        private var currY = 0f
        private var isDrawing = false
        private var isError = false

        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            strokeWidth = 14f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334455")
            style = Paint.Style.FILL
        }
        private val activeDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            style = Paint.Style.FILL
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            strokeWidth = 4f
            style = Paint.Style.STROKE
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val x = event.x
            val y = event.y
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    selected.clear()
                    isError = false
                    isDrawing = true
                    checkHit(x, y)
                    currX = x
                    currY = y
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isDrawing) {
                        checkHit(x, y)
                        currX = x
                        currY = y
                        invalidate()
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (isDrawing) {
                        isDrawing = false
                        if (selected.isNotEmpty()) {
                            val pattern = selected.joinToString("") { (it + 1).toString() }
                            onPattern(pattern)
                        }
                        invalidate()
                    }
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        private fun getDotCenter(index: Int): PointF {
            val row = index / 3
            val col = index % 3
            val stepX = width.toFloat() / 4f
            val stepY = height.toFloat() / 4f
            return PointF((col + 1) * stepX, (row + 1) * stepY)
        }

        private fun checkHit(x: Float, y: Float) {
            val radius = width / 7.5f
            for (i in 0 until 9) {
                if (i !in selected) {
                    val center = getDotCenter(i)
                    val dist = Math.hypot((x - center.x).toDouble(), (y - center.y).toDouble())
                    if (dist < radius) {
                        selected.add(i)
                        break
                    }
                }
            }
        }

        fun setError() {
            isError = true
            linePaint.color = Color.parseColor("#FF3B30")
            activeDotPaint.color = Color.parseColor("#FF3B30")
            ringPaint.color = Color.parseColor("#FF3B30")
            invalidate()
            postDelayed({ reset() }, 900)
        }

        private fun reset() {
            selected.clear()
            isError = false
            linePaint.color = Color.parseColor("#00E5FF")
            activeDotPaint.color = Color.parseColor("#00E5FF")
            ringPaint.color = Color.parseColor("#00E5FF")
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            // Draw connecting lines
            if (selected.size > 1) {
                val path = Path()
                val first = getDotCenter(selected[0])
                path.moveTo(first.x, first.y)
                for (i in 1 until selected.size) {
                    val pt = getDotCenter(selected[i])
                    path.lineTo(pt.x, pt.y)
                }
                canvas.drawPath(path, linePaint)
            }
            if (isDrawing && selected.isNotEmpty()) {
                val last = getDotCenter(selected.last())
                canvas.drawLine(last.x, last.y, currX, currY, linePaint)
            }

            // Draw 9 dots with neon glowing rings
            val dotRadius = width / 26f
            val ringRadius = width / 12f
            for (i in 0 until 9) {
                val center = getDotCenter(i)
                if (i in selected) {
                    canvas.drawCircle(center.x, center.y, ringRadius, ringPaint)
                    canvas.drawCircle(center.x, center.y, dotRadius, activeDotPaint)
                } else {
                    canvas.drawCircle(center.x, center.y, dotRadius, dotPaint)
                }
            }
        }
    }
}
