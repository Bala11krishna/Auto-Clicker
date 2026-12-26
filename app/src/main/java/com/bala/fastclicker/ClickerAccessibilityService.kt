package com.bala.fastclicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import kotlin.random.Random

class ClickerAccessibilityService : AccessibilityService() {

    companion object {
        var instance: ClickerAccessibilityService? = null
        private const val BURST_DURATION_MS = 5000L
    }

    private lateinit var windowManager: WindowManager
    private var targetView: View? = null
    private var controlBarView: View? = null
    private var btnToggleRef: TextView? = null
    private var txtPingRef: TextView? = null
    private lateinit var targetParams: WindowManager.LayoutParams
    private lateinit var controlParams: WindowManager.LayoutParams

    private val clickHandler = Handler(Looper.getMainLooper())
    private val uiHandler = Handler(Looper.getMainLooper())
    private val pingExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var isClicking = false
    @Volatile
    private var isWidgetVisible = false
    private var burstEndTimeMs = 0L

    private val autoStopRunnable = Runnable {
        stopClickingLoop()
    }

    private val clickRunnable = object : Runnable {
        override fun run() {
            if (!isClicking) return
            if (SystemClock.elapsedRealtime() >= burstEndTimeMs) {
                stopClickingLoop()
                return
            }
            dispatchSingleTap()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && event.action == KeyEvent.ACTION_DOWN) {
            if (isClicking) {
                stopClickingLoop()
                return true
            }
        }
        return super.onKeyEvent(event)
    }

    @SuppressLint("ClickableViewAccessibility")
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
            gravity = Gravity.CENTER_VERTICAL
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
            setPadding(14, 12, 18, 12)
        }

        val btnToggle = TextView(this).apply {
            text = "▶ 5S"
            textSize = 16f
            setTextColor(Color.parseColor("#00FF88"))
            setPadding(24, 16, 24, 16)
        }
        btnToggleRef = btnToggle

        val txtPing = TextView(this).apply {
            text = "--ms"
            textSize = 13f
            setTextColor(Color.parseColor("#FFCC00"))
            setPadding(14, 12, 14, 12)
        }
        txtPingRef = txtPing

        val btnClose = TextView(this).apply {
            text = "✕"
            textSize = 18f
            setTextColor(Color.parseColor("#FF2A55"))
            setPadding(22, 16, 16, 16)
        }

        btnToggle.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                if (!isClicking) {
                    startBurstClicking()
                } else {
                    stopClickingLoop()
                }
                true
            } else {
                false
            }
        }

        btnClose.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                stopClickingLoop()
                removeFloatingWidgets()
                true
            } else {
                false
            }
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
        barLayout.addView(txtPing)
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
            x = 80
            y = 250
        }

        windowManager.addView(targetView, targetParams)
        windowManager.addView(controlBarView, controlParams)
        isWidgetVisible = true
        startRealPingMonitor()
    }

    private fun startRealPingMonitor() {
        pingExecutor.execute {
            while (isWidgetVisible) {
                val rtt = measureTcpLatency("dynamodb.us-east-1.amazonaws.com", 443)
                uiHandler.post {
                    if (!isWidgetVisible) return@post
                    if (rtt >= 0) {
                        txtPingRef?.text = "${rtt}ms"
                        val color = when {
                            rtt < 180 -> "#00FF88"
                            rtt < 260 -> "#FFCC00"
                            else -> "#FF2A55"
                        }
                        txtPingRef?.setTextColor(Color.parseColor(color))
                    } else {
                        txtPingRef?.text = "ERR"
                        txtPingRef?.setTextColor(Color.parseColor("#FF2A55"))
                    }
                }
                try {
                    Thread.sleep(2000L)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
    }

    private fun measureTcpLatency(host: String, port: Int): Long {
        return try {
            val socket = Socket()
            val address = InetSocketAddress(host, port)
            val start = SystemClock.elapsedRealtime()
            socket.connect(address, 2500)
            val end = SystemClock.elapsedRealtime()
            socket.close()
            end - start
        } catch (_: Exception) {
            -1L
        }
    }

    private fun startBurstClicking() {
        stopClickingLoop()
        isClicking = true
        burstEndTimeMs = SystemClock.elapsedRealtime() + BURST_DURATION_MS

        btnToggleRef?.text = "⏸ STOP"
        btnToggleRef?.setTextColor(Color.parseColor("#FFCC00"))

        targetParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        targetView?.let { windowManager.updateViewLayout(it, targetParams) }

        clickHandler.postDelayed(autoStopRunnable, BURST_DURATION_MS)
        clickHandler.post(clickRunnable)
    }

    private fun dispatchSingleTap() {
        if (!isClicking) return

        val centerX = targetParams.x + 45f + Random.nextInt(-3, 4)
        val centerY = targetParams.y + 45f + Random.nextInt(-3, 4)

        val path = Path().apply { moveTo(centerX, centerY) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 12L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val dispatched = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (!isClicking || SystemClock.elapsedRealtime() >= burstEndTimeMs) {
                    stopClickingLoop()
                    return
                }
                val delay = Random.nextLong(38L, 50L)
                clickHandler.postDelayed(clickRunnable, delay)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (!isClicking || SystemClock.elapsedRealtime() >= burstEndTimeMs) {
                    stopClickingLoop()
                    return
                }
                clickHandler.postDelayed(clickRunnable, 80L)
            }
        }, clickHandler)

        if (!dispatched) {
            clickHandler.postDelayed(clickRunnable, 60L)
        }
    }

    private fun stopClickingLoop() {
        isClicking = false
        clickHandler.removeCallbacksAndMessages(null)
        if (::targetParams.isInitialized && targetView != null) {
            targetParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            try {
                windowManager.updateViewLayout(targetView, targetParams)
            } catch (_: Exception) {
            }
        }
        uiHandler.post {
            btnToggleRef?.text = "▶ 5S"
            btnToggleRef?.setTextColor(Color.parseColor("#00FF88"))
        }
    }

    private fun removeFloatingWidgets() {
        isWidgetVisible = false
        uiHandler.removeCallbacksAndMessages(null)
        try {
            targetView?.let { windowManager.removeView(it) }
        } catch (_: Exception) {
        }
        try {
            controlBarView?.let { windowManager.removeView(it) }
        } catch (_: Exception) {
        }
        targetView = null
        controlBarView = null
        btnToggleRef = null
        txtPingRef = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        stopClickingLoop()
    }

    override fun onDestroy() {
        stopClickingLoop()
        removeFloatingWidgets()
        pingExecutor.shutdownNow()
        instance = null
        super.onDestroy()
    }
}
