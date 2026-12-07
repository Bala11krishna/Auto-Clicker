package com.bala.fastclicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.random.Random

class ClickerAccessibilityService : AccessibilityService() {

    companion object {
        var instance: ClickerAccessibilityService? = null
    }

    private lateinit var windowManager: WindowManager
    private var targetView: View? = null
    private var controlBarView: View? = null
    private lateinit var targetParams: WindowManager.LayoutParams
    private lateinit var controlParams: WindowManager.LayoutParams

    private val handler = Handler(Looper.getMainLooper())
    private var isClicking = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    fun showFloatingWidgets() {
        if (targetView != null) return

        // 1. Target Pointer Circle (80x80 px)
        val targetSize = 90
        targetView = TextView(this).apply {
            text = "+"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#FF2A55"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#44000000"))
                setStroke(5, Color.parseColor("#00FF88"))
            }
        }

        targetParams = WindowManager.LayoutParams(
            targetSize, targetSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 400
            y = 800
        }

        // Make Target Draggable
        targetView?.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = targetParams.x
                        initialY = targetParams.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        targetParams.x = initialX + (event.rawX - initialTouchX).toInt()
                        targetParams.y = initialY + (event.rawY - initialTouchY).toInt()
                        windowManager.updateViewLayout(targetView, targetParams)
                        return true
                    }
                }
                return false
            }
        })

        // 2. Floating Control Bar (Play/Stop + Close)
        val barLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 12, 16, 12)
            background = GradientDrawable().apply {
                cornerRadius = 40f
                setColor(Color.parseColor("#DD181818"))
                setStroke(3, Color.parseColor("#444444"))
            }
        }

        val btnToggle = TextView(this).apply {
            text = "▶ START"
            textSize = 14f
            setTextColor(Color.parseColor("#00FF88"))
            setPadding(24, 12, 24, 12)
        }

        val btnClose = TextView(this).apply {
            text = "✕"
            textSize = 16f
            setTextColor(Color.parseColor("#FF2A55"))
            setPadding(24, 12, 20, 12)
        }

        btnToggle.setOnClickListener {
            if (!isClicking) {
                isClicking = true
                btnToggle.text = "⏸ STOP"
                btnToggle.setTextColor(Color.parseColor("#FFCC00"))
                // Make target untouchable so clicks pass straight through to the game
                targetParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                windowManager.updateViewLayout(targetView, targetParams)
                startClickingLoop()
            } else {
                stopClickingLoop(btnToggle)
            }
        }

        btnClose.setOnClickListener {
            stopClickingLoop(btnToggle)
            removeFloatingWidgets()
        }

        barLayout.addView(btnToggle)
        barLayout.addView(btnClose)
        controlBarView = barLayout

        controlParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 300
        }

        // Make Control Bar Draggable
        controlBarView?.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = controlParams.x
                        initialY = controlParams.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        controlParams.x = initialX + (event.rawX - initialTouchX).toInt()
                        controlParams.y = initialY + (event.rawY - initialTouchY).toInt()
                        windowManager.updateViewLayout(controlBarView, controlParams)
                        return true
                    }
                }
                return false
            }
        })

        windowManager.addView(targetView, targetParams)
        windowManager.addView(controlBarView, controlParams)
    }

    private fun startClickingLoop() {
        val runnable = object : Runnable {
            override fun run() {
                if (!isClicking) return

                // Calculate center of the target circle + tiny random jitter (±3px)
                val centerX = targetParams.x + 45f + Random.nextInt(-3, 4)
                val centerY = targetParams.y + 45f + Random.nextInt(-3, 4)

                dispatchFastTap(centerX, centerY)

                // Ultra-fast interval with slight randomization (14ms - 21ms)
                val nextDelay = Random.nextLong(14L, 22L)
                handler.postDelayed(this, nextDelay)
            }
        }
        handler.post(runnable)
    }

    private fun dispatchFastTap(x: Float, y: Float) {
        val path = Path().apply {
            moveTo(x, y)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 1L)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()
        dispatchGesture(gesture, null, null)
    }

    private fun stopClickingLoop(btnToggle: TextView) {
        isClicking = false
        handler.removeCallbacksAndMessages(null)
        btnToggle.text = "▶ START"
        btnToggle.setTextColor(Color.parseColor("#00FF88"))
        targetParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        if (targetView != null) {
            windowManager.updateViewLayout(targetView, targetParams)
        }
    }

    private fun removeFloatingWidgets() {
        targetView?.let { windowManager.removeView(it) }
        controlBarView?.let { windowManager.removeView(it) }
        targetView = null
        controlBarView = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        isClicking = false
        handler.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
        super.onDestroy()
        removeFloatingWidgets()
        instance = null
    }
}

