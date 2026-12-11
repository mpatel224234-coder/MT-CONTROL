package com.mtcontrol.agent

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val bg = Color.rgb(8, 13, 24)
    private val panel = Color.rgb(19, 29, 46)
    private val cyan = Color.rgb(99, 215, 255)
    private val muted = Color.rgb(159, 177, 199)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(bg)
        }
        root.addView(label("MT CONTROL", 13, cyan, true))
        root.addView(label("Your voice. Your phone. Your control.", 25, Color.WHITE, true).apply {
            setPadding(0, 10, 0, 8)
        })
        root.addView(label("PERSONAL AI VOICE AGENT  •  HINDI + ENGLISH", 11, muted, true))
        val status = TextView(this).apply {
            text = "●  SETUP REQUIRED\n\nMicrophone and Accessibility access are not enabled yet."
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(20, 22, 20, 22)
            setBackgroundColor(panel)
        }
        val statusParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 28 }
        root.addView(status, statusParams)
        root.addView(actionButton("Enable Accessibility", cyan) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(actionButton("Microphone permission", Color.rgb(42, 63, 88)) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 100)
        })
        root.addView(label("CORE SYSTEM", 12, cyan, true).apply { setPadding(0, 28, 0, 12) })
        root.addView(infoCard("01  NLP ENGINE", "Hindi + English intent and context understanding"))
        root.addView(infoCard("02  PHONE CONTROL", "Accessibility-based screen navigation"))
        root.addView(infoCard("03  BACKGROUND AGENT", "Foreground-service foundation; Android may restrict always-on microphone use"))
        root.addView(label("Build 0.1.0  •  Early development", 11, muted, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        })
        setContentView(root)
    }

    private fun label(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun actionButton(value: String, color: Int, action: () -> Unit) = TextView(this).apply {
        text = value
        textSize = 15f
        setTextColor(if (color == cyan) bg else Color.WHITE)
        setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        setPadding(16, 17, 16, 17)
        setBackgroundColor(color)
        val params = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14 }
        layoutParams = params
        setOnClickListener { action() }
    }

    private fun infoCard(title: String, detail: String) = TextView(this).apply {
        text = "$title\n$detail"
        textSize = 13f
        setTextColor(Color.WHITE)
        setPadding(16, 15, 16, 15)
        setBackgroundColor(panel)
        val params = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 }
        layoutParams = params
    }
}
