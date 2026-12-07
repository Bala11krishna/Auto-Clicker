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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(48, 48, 48, 48)
        }

        val title = TextView(this).apply {
            text = "FAST CLICKER PRO v2"
            textSize = 24f
            setTextColor(Color.parseColor("#00FF88"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 40)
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
            text = "3. START FLOATING WIDGET"
            setBackgroundColor(Color.parseColor("#00FF88"))
            setTextColor(Color.BLACK)
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Please grant Overlay Permission first", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val service = ClickerAccessibilityService.instance
                if (service == null) {
                    Toast.makeText(this@MainActivity, "Please enable Accessibility Service first", Toast.LENGTH_SHORT).show()
                } else {
                    service.showFloatingWidgets()
                    moveTaskToBack(true)
                }
            }
        }

        val space1 = TextView(this).apply { height = 24 }
        val space2 = TextView(this).apply { height = 40 }

        layout.addView(title)
        layout.addView(btnOverlay)
        layout.addView(space1)
        layout.addView(btnAccessibility)
        layout.addView(space2)
        layout.addView(btnLaunch)

        setContentView(layout)
    }
}
