package com.bala.fastclicker

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(48, 48, 48, 48)
        }

        val title = TextView(this).apply {
            text = "FAST CLICKER PRO v3"
            textSize = 24f
            setTextColor(Color.parseColor("#00FF88"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 20)
        }

        tvStatus = TextView(this).apply {
            text = "Checking status..."
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        }

        val btnOverlay = Button(this).apply {
            text = "1. Grant Overlay Permission"
            setBackgroundColor(Color.parseColor("#222222"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    Toast.makeText(this@MainActivity, "Overlay Permission Already Granted!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val btnAccessibility = Button(this).apply {
            text = "2. Enable Accessibility Service"
            setBackgroundColor(Color.parseColor("#222222"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnLaunch = Button(this).apply {
            text = "3. START FLOATING WIDGET (5s BURST)"
            setBackgroundColor(Color.parseColor("#00FF88"))
            setTextColor(Color.BLACK)
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Please grant Overlay Permission first", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val service = ClickerAccessibilityService.instance
                if (service == null) {
                    Toast.makeText(
                        this@MainActivity,
                        "Enable Accessibility (Allow restricted settings if blocked)",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    service.showFloatingWidgets()
                    moveTaskToBack(true)
                }
            }
        }

        layout.addView(title)
        layout.addView(tvStatus)
        layout.addView(btnOverlay)
        layout.addView(TextView(this).apply { height = 24 })
        layout.addView(btnAccessibility)
        layout.addView(TextView(this).apply { height = 40 })
        layout.addView(btnLaunch)

        setContentView(layout)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val overlayOk = Settings.canDrawOverlays(this)
        val serviceOk = ClickerAccessibilityService.instance != null
        tvStatus.text = "Overlay: ${if (overlayOk) "ON" else "OFF"}  |  Accessibility: ${if (serviceOk) "CONNECTED" else "OFF"}"
        tvStatus.setTextColor(
            if (overlayOk && serviceOk) Color.parseColor("#00FF88") else Color.parseColor("#FFCC00")
        )
    }
}
