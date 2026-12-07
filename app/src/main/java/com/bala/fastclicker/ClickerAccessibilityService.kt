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
import android.view.KeyEvent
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
    private var btnToggleRef: TextView? = null
    private lateinit var targetParams: WindowManager.LayoutParams
    private lateinit var controlParams: WindowManager.LayoutParams

    private val handler = Handler(Looper.getMainLooper())
    @Volatile
    private var isClicking = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    // Volume Down button acts as an instant hardware STOP switch
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && event.action == KeyEvent.ACTION_DOWN) {
            if (isClicking) {
                stopClickingLoop()
                return true
            }
        }
        return super.onKeyEvent(event)
    }

    fun showFloatingWidgets() {
        if (targetView != null) return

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

        targetView?.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                if (isClicking) return false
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

        val barLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(20, 14, 20, 14)
            background = GradientDrawable().apply {
                cornerRadius = 45f
                setColor(Color.parseColor("#EE181818"))
                setStroke(4, Color.parseColor("#00FF88"))
            }
        }

        val btnDrag = TextView(this).apply {
            text = "⠿"
            textSize = 18f
            setTextColor(Color.LTGRAY)
            setPadding(16, 12, 20, 12)
        }

        val btnToggle = TextView(this).apply {
            text = "▶ START"
            textSize = 16f
            setTextColor(Color.parseColor("#00FF88"))
            setPadding(28, 14, 28, 14)
        }
        btnToggleRef = btnToggle

        val btnClose = TextView(this).apply {
            text = "✕"
            textSize = 18f
            setTextColor(Color.parseColor("#FF2A55"))
            setPadding(24, 14, 20, 14)
        }

        btnToggle.setOnClickListener {
            if (!isClicking) {
                startClickingLoop()
            } else {
                stopClickingLoop()
            }
        }

        btnClose.setOnClickListener {
            stopClickingLoop()
            removeFloatingWidgets()
        }

        btnDrag.setOnTouchListener(object : View.OnTouchListener {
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
                        return true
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

        barLayout.addView(btnDrag)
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
            y = 250
        }

        windowManager.addView(targetView, targetParams)
        windowManager.addView(controlBarView, controlParams)
    }

    private fun startClickingLoop() {
        isClicking = true
        btnToggleRef?.text = "⏸ STOP"
        btnToggleRef?.setTextColor(Color.parseColor("#FFCC00"))

        targetParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        targetView?.let { windowManager.updateViewLayout(it, targetParams) }

        scheduleNextTap()
    }

    private fun scheduleNextTap() {
        if (!isClicking) return

        val centerX = targetParams.x + 45f + Random.nextInt(-3, 4)
        val centerY = targetParams.y + 45f + Random.nextInt(-3, 4)

        val path = Path().apply { moveTo(centerX, centerY) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 2L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (isClicking) {
                    val delay = Random.nextLong(18L, 26L)
                    handler.postDelayed({ scheduleNextTap() }, delay)
                }
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (isClicking) {
                    handler.postDelayed({ scheduleNextTap() }, 30L)
                }
            }
        }, null)

        if (!dispatched && isClicking) {
            handler.postDelayed({ scheduleNextTap() }, 30L)
        }
    }

    private fun stopClickingLoop() {
        isClicking = false
        handler.removeCallbacksAndMessages(null)
        btnToggleRef?.text = "▶ START"
        btnToggleRef?.setTextColor(Color.parseColor("#00FF88"))
        targetParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        targetView?.let { windowManager.updateViewLayout(it, targetParams) }
    }

    private fun removeFloatingWidgets() {
        targetView?.let { windowManager.removeView(it) }
        controlBarView?.let { windowManager.removeView(it) }
        targetView = null
        controlBarView = null
        btnToggleRef = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        stopClickingLoop()
    }

    override fun onDestroy() {
        super.onDestroy()
        removeFloatingWidgets()
        instance = null
    }
}
