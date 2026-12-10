package com.example.faceguard.overlay

import android.accessibilityservice.AccessibilityService
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.Log
import android.view.Gravity
import android.view.HapticFeedbackConstants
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
import com.example.faceguard.ui.Floating3DBackgroundView
import com.example.faceguard.ui.PatternLockView

class LockOverlay(private val svc: AccessibilityService) {
    private val wm = svc.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var root: View? = null
    private var msgView: TextView? = null
    private var resumeBtn: Button? = null
    private var pinView: TextView? = null
    private var pinDotsRow: LinearLayout? = null
    private val dotViews = ArrayList<View>()
    private var patternLockView: PatternLockView? = null
    private var keypadLayout: LinearLayout? = null
    private var toggleBtn: Button? = null
    private var isKeypadMode = true
    private var pin = ""
    private var unlockPending = false
    private val unlockRunnable = Runnable {
        unlockPending = false
        Guard.pinUnlock()
    }

    fun show(message: String, showResume: Boolean = false) {
        if (root == null) build()
        msgView?.text = message
        if (message == "ACCESS DENIED" || message.contains("DENIED", ignoreCase = true) ||
            message.contains("PAUSED", ignoreCase = true) || message.contains("EYES CLOSED", ignoreCase = true)
        ) {
            msgView?.setTextColor(Color.parseColor("#FF4D4F"))
        } else {
            msgView?.setTextColor(Color.parseColor("#00E5FF"))
        }
        resumeBtn?.visibility = if (showResume) View.VISIBLE else View.GONE
    }

    fun hide() {
        root?.let {
            it.removeCallbacks(unlockRunnable)
            try {
                wm.removeView(it)
            } catch (e: Exception) {
                Log.e("FG", "removeView failed", e)
            }
        }
        root = null
        pin = ""
        unlockPending = false
        dotViews.clear()
        pinDotsRow = null
        patternLockView = null
        keypadLayout = null
        isKeypadMode = !Prefs.pinIsPattern
    }

    private fun dp(v: Int) = (v * svc.resources.displayMetrics.density).toInt()

    private fun tv(text: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(svc).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun makePillDrawable(
        bgColor: Int,
        strokeColor: Int = Color.TRANSPARENT,
        radiusDp: Int = 20,
        strokeWidthDp: Int = 1
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(bgColor)
            if (strokeColor != Color.TRANSPARENT) {
                setStroke(dp(strokeWidthDp), strokeColor)
            }
        }
    }

    private fun makeCircleKeyDrawable(isPrimary: Boolean = false): StateListDrawable {
        val normalBg = if (isPrimary) Color.parseColor("#3300E5FF") else Color.parseColor("#99121C30")
        val normalStroke = if (isPrimary) Color.parseColor("#CC00E5FF") else Color.parseColor("#4400E5FF")
        val pressedBg = Color.parseColor("#5500E5FF")
        val pressedStroke = Color.parseColor("#FF00E5FF")

        val normal = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(normalBg)
            setStroke(dp(1), normalStroke)
        }
        val pressed = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(pressedBg)
            setStroke(dp(2), pressedStroke)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun build() {
        isKeypadMode = !Prefs.pinIsPattern
        unlockPending = false

        val bannerImg = ImageView(svc).apply {
            setImageResource(R.drawable.access_denied)
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
        }

        val msg = tv("ACCESS DENIED · FACE UNVERIFIED", 14f, Color.parseColor("#FF4D4F"), bold = true).also {
            msgView = it
            it.setPadding(0, dp(8), 0, dp(4))
            it.letterSpacing = 0.04f
        }

        val resume = Button(svc).apply {
            text = "> OPEN FACEGUARD"
            textSize = 13f
            setTextColor(Color.BLACK)
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            background = makePillDrawable(Color.parseColor("#00E5FF"), Color.parseColor("#00E5FF"), 16)
            setPadding(dp(18), dp(8), dp(18), dp(8))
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

        val pinText = tv(
            if (isKeypadMode) "Enter your Backup PIN" else "Draw your Pattern",
            13f,
            Color.parseColor("#A5C4D4")
        ).also {
            pinView = it
            it.setPadding(0, dp(4), 0, dp(6))
        }

        val dots = buildPinDotsRow().also {
            pinDotsRow = it
            it.visibility = if (isKeypadMode) View.VISIBLE else View.GONE
        }

        val pView = PatternLockView(svc).apply {
            minDots = 4
            onShort = {
                pinView?.setTextColor(Color.parseColor("#FF4D4F"))
                pinView?.text = "Connect at least 4 dots!"
            }
            onPattern = { enteredPattern ->
                if (unlockPending) {
                    false
                } else if (Prefs.checkPin(enteredPattern)) {
                    unlockPending = true
                    pinView?.setTextColor(Color.parseColor("#34D399"))
                    pinView?.text = "Unlocked ✓"
                    root?.postDelayed(unlockRunnable, 200L)
                    true
                } else {
                    pinView?.setTextColor(Color.parseColor("#FF4D4F"))
                    pinView?.text = "Wrong pattern. Try again."
                    false
                }
            }
        }.also {
            patternLockView = it
            it.visibility = if (isKeypadMode) View.GONE else View.VISIBLE
        }

        val keys = keypad().also {
            keypadLayout = it
            it.visibility = if (isKeypadMode) View.VISIBLE else View.GONE
        }

        val toggle = Button(svc).apply {
            text = if (isKeypadMode) "Switch to Pattern Lock" else "Switch to Number PIN"
            textSize = 12f
            setTextColor(Color.parseColor("#00E5FF"))
            isAllCaps = false
            background = makePillDrawable(Color.parseColor("#AA0D1628"), Color.parseColor("#5500E5FF"), 18)
            setPadding(dp(18), dp(6), dp(18), dp(6))
            setOnClickListener {
                isKeypadMode = !isKeypadMode
                pin = ""
                updatePinDots(0, isError = false)
                if (isKeypadMode) {
                    pView.clearNow()
                    pView.visibility = View.GONE
                    dots.visibility = View.VISIBLE
                    keys.visibility = View.VISIBLE
                    text = "Switch to Pattern Lock"
                    pinView?.setTextColor(Color.parseColor("#A5C4D4"))
                    pinText.text = "Enter your Backup PIN"
                } else {
                    keys.visibility = View.GONE
                    dots.visibility = View.GONE
                    pView.clearNow()
                    pView.visibility = View.VISIBLE
                    text = "Switch to Number PIN"
                    pinView?.setTextColor(Color.parseColor("#A5C4D4"))
                    pinText.text = "Draw your Pattern"
                }
            }
        }.also { toggleBtn = it }

        val forgotBtn = TextView(svc).apply {
            text = "Forgot lock? Answer secret question"
            textSize = 12f
            setTextColor(Color.parseColor("#00E5FF"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(4))
            visibility = if (Prefs.hasSecurityQuestion()) View.VISIBLE else View.GONE
            setOnClickListener {
                try {
                    Guard.leave()
                    svc.startActivity(
                        Intent(svc, MainActivity::class.java)
                            .addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                            )
                            .putExtra("forgot_pin", true)
                    )
                } catch (e: Exception) {
                    Log.e("FG", "failed to open forgot_pin recovery", e)
                }
            }
        }

        // Frosted Glass Container Card
        val glassCard = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = makePillDrawable(
                bgColor = Color.parseColor("#BF0B1222"),
                strokeColor = Color.parseColor("#5500E5FF"),
                radiusDp = 24,
                strokeWidthDp = 1
            )
            setPadding(dp(18), dp(16), dp(18), dp(16))

            val bannerLp = LinearLayout.LayoutParams(dp(145), dp(96)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
            addView(bannerImg, bannerLp)
            addView(msg)

            val resumeLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
                bottomMargin = dp(6)
                gravity = Gravity.CENTER_HORIZONTAL
            }
            addView(resume, resumeLp)

            addView(pinText)
            addView(dots, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
                gravity = Gravity.CENTER_HORIZONTAL
            })
            addView(pView, LinearLayout.LayoutParams(dp(230), dp(230)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            })
            addView(keys)

            val toggleLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(38)
            ).apply {
                topMargin = dp(10)
                gravity = Gravity.CENTER_HORIZONTAL
            }
            addView(toggle, toggleLp)

            val forgotLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
                gravity = Gravity.CENTER_HORIZONTAL
            }
            addView(forgotBtn, forgotLp)
        }

        val outerHolder = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(24), dp(20), dp(24))
            addView(glassCard, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }

        val scroll = ScrollView(svc).apply {
            isFillViewport = true
            addView(outerHolder, FrameLayout.LayoutParams(-1, -1))
        }

        val bg3d = Floating3DBackgroundView(svc)

        val v = FrameLayout(svc).apply {
            isClickable = true
            isFocusable = true
            addView(bg3d, FrameLayout.LayoutParams(-1, -1))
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

    private fun buildPinDotsRow(): LinearLayout {
        dotViews.clear()
        val row = LinearLayout(svc).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val sizePx = dp(13)
        val marginPx = dp(5)
        repeat(6) {
            val dot = View(svc).apply {
                background = makeDotDrawable(filled = false, error = false)
            }
            val lp = LinearLayout.LayoutParams(sizePx, sizePx).apply {
                setMargins(marginPx, dp(2), marginPx, dp(2))
            }
            row.addView(dot, lp)
            dotViews.add(dot)
        }
        return row
    }

    private fun makeDotDrawable(filled: Boolean, error: Boolean): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            when {
                error -> {
                    setColor(Color.parseColor("#FF4D4F"))
                    setStroke(dp(1), Color.parseColor("#FF8080"))
                }
                filled -> {
                    setColor(Color.parseColor("#00E5FF"))
                    setStroke(dp(1), Color.parseColor("#80F4FF"))
                }
                else -> {
                    setColor(Color.parseColor("#55121B2D"))
                    setStroke(dp(1), Color.parseColor("#3A4E68"))
                }
            }
        }
    }

    private fun updatePinDots(count: Int, isError: Boolean) {
        for (i in dotViews.indices) {
            dotViews[i].background = makeDotDrawable(filled = i < count, error = isError)
        }
    }

    private fun shakeDots() {
        pinDotsRow?.let { row ->
            ObjectAnimator.ofFloat(row, "translationX", 0f, 18f, -18f, 14f, -14f, 6f, -6f, 0f).apply {
                duration = 360L
                start()
            }
        }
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
        val btnSize = dp(58)
        for (r in rows) {
            val row = LinearLayout(svc).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, dp(4))
            }
            for (k in r) {
                val isPrimary = (k == "OK")
                val btn = Button(svc).apply {
                    text = k
                    textSize = if (k == "OK") 14f else 19f
                    setTextColor(if (isPrimary) Color.parseColor("#00E5FF") else Color.WHITE)
                    typeface = Typeface.DEFAULT_BOLD
                    background = makeCircleKeyDrawable(isPrimary)
                    setPadding(0, 0, 0, 0)
                    setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onKey(k)
                    }
                }
                val lp = LinearLayout.LayoutParams(btnSize, btnSize).apply {
                    setMargins(dp(8), 0, dp(8), 0)
                }
                row.addView(btn, lp)
            }
            box.addView(row)
        }
        return box
    }

    private fun onKey(k: String) {
        if (unlockPending) return
        when (k) {
            "⌫" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
            "OK" -> {
                if (Prefs.checkPin(pin)) {
                    Guard.pinUnlock()
                    return
                } else {
                    root?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    pin = ""
                    updatePinDots(0, isError = true)
                    shakeDots()
                    pinView?.setTextColor(Color.parseColor("#FF4D4F"))
                    pinView?.text = "Wrong PIN. Try again."
                    return
                }
            }
            else -> if (pin.length < 6) pin += k
        }
        updatePinDots(pin.length, isError = false)
        pinView?.setTextColor(Color.parseColor("#A5C4D4"))
        pinView?.text = if (pin.isEmpty()) "Enter your Backup PIN" else "${pin.length} digits entered"
    }
}
