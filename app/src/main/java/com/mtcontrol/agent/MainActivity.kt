package com.mtcontrol.agent

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val bg = Color.rgb(8, 13, 24)
    private val panel = Color.rgb(19, 29, 46)
    private val cyan = Color.rgb(99, 215, 255)
    private val muted = Color.rgb(159, 177, 199)
    private lateinit var assistantNameView: TextView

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

        root.addView(label("PERSONALIZE YOUR ASSISTANT", 12, cyan, true).apply {
            setPadding(0, 28, 0, 10)
        })
        assistantNameView = infoCard("YOUR ASSISTANT", "Name not set yet")
        root.addView(assistantNameView)
        root.addView(actionButton("Set / change assistant name", Color.rgb(42, 63, 88)) {
            showAssistantNameDialog()
        })

        root.addView(label("CORE SYSTEM", 12, cyan, true).apply { setPadding(0, 28, 0, 12) })
        root.addView(infoCard("01  NLP ENGINE", "Hindi + English intent and context understanding"))
        root.addView(infoCard("02  PHONE CONTROL", "Accessibility-based screen navigation"))
        root.addView(infoCard("03  BACKGROUND AGENT", "Foreground-service foundation; Android may restrict always-on microphone use"))
        root.addView(label("Build 0.1.1  •  Early development", 11, muted, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        })
        setContentView(root)
        refreshAssistantName()
    }

    override fun onResume() {
        super.onResume()
        if (::assistantNameView.isInitialized) {
            refreshAssistantName()
            maybeStartNameSetup()
        }
    }

    private fun microphoneGranted(): Boolean =
        checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun accessibilityEnabled(): Boolean {
        val expected = ComponentName(this, PhoneAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    private fun maybeStartNameSetup() {
        val prefs = getSharedPreferences("mt_control_settings", MODE_PRIVATE)
        if (microphoneGranted() && accessibilityEnabled() &&
            prefs.getString("assistant_name", null).isNullOrBlank() &&
            !prefs.getBoolean("name_dialog_seen", false)
        ) {
            prefs.edit().putBoolean("name_dialog_seen", true).apply()
            assistantNameView.post { showAssistantNameDialog() }
        }
    }

    private fun showAssistantNameDialog() {
        val input = EditText(this).apply {
            hint = "Enter the name you want to call your assistant"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine(true)
            setText(getSharedPreferences("mt_control_settings", MODE_PRIVATE)
                .getString("assistant_name", ""))
        }
        val container = LinearLayout(this).apply {
            setPadding(24, 8, 24, 0)
            addView(input, LinearLayout.LayoutParams(-1, -2))
        }
        AlertDialog.Builder(this)
            .setTitle("Choose your assistant's name")
            .setMessage("You decide the name. The app will use the name you save.")
            .setView(container)
            .setNegativeButton("Later", null)
            .setPositiveButton("Save") { _, _ ->
                val chosenName = input.text.toString().trim()
                if (chosenName.isNotEmpty()) {
                    getSharedPreferences("mt_control_settings", MODE_PRIVATE)
                        .edit().putString("assistant_name", chosenName).apply()
                    refreshAssistantName()
                    Toast.makeText(this, "Assistant name saved: $chosenName", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Please enter a name.", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun refreshAssistantName() {
        val name = getSharedPreferences("mt_control_settings", MODE_PRIVATE)
            .getString("assistant_name", null)
        assistantNameView.text = if (name.isNullOrBlank()) {
            "YOUR ASSISTANT\nName not set yet"
        } else {
            "YOUR ASSISTANT\n$name"
        }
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
