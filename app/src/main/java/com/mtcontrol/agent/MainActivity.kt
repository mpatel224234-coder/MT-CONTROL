package com.mtcontrol.agent

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.provider.AlarmClock
import android.speech.tts.TextToSpeech
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val bg = Color.rgb(7, 12, 24)
    private val panel = Color.rgb(19, 29, 48)
    private val cyan = Color.rgb(92, 220, 255)
    private val muted = Color.rgb(154, 176, 202)
    private lateinit var nameView: TextView
    private lateinit var statusView: TextView
    private lateinit var transcriptView: TextView
    private lateinit var talkButton: TextView
    private lateinit var messageInput: EditText
    private val conversationHistory = mutableListOf<String>()
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 12, 24)
        window.navigationBarColor = Color.rgb(7, 12, 24)
        window.decorView.systemUiVisibility = 0
        tts = TextToSpeech(this, this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 22, 20, 28)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 10, 22), Color.rgb(12, 28, 52), Color.rgb(8, 16, 31))
            )
        }

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brandMark = TextView(this).apply {
            text = "✦"
            textSize = 25f
            setTextColor(bg)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(cyan)
            }
        }
        brandRow.addView(brandMark, LinearLayout.LayoutParams(48, 48))
        val brandText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 0, 0, 0)
            addView(label("MT  /  PERSONAL AI", 11, cyan, true))
            addView(label("CONTROL CENTER", 17, Color.WHITE, true))
        }
        brandRow.addView(brandText)
        root.addView(brandRow)

        root.addView(label("Your voice. Your command.", 26, Color.WHITE, true).apply {
            setPadding(0, 28, 0, 5)
        })
        root.addView(label("Meet Babu — your hands-free phone assistant.", 13, muted, false))

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 24, 18, 22)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(22, 55, 83), Color.rgb(13, 28, 49))
            ).apply {
                cornerRadius = 28f
                setStroke(1, Color.argb(100, 92, 220, 255))
            }
            elevation = 8f
        }
        hero.addView(label("HEY BABU", 12, cyan, true))
        val orb = TextView(this).apply {
            text = "●"
            textSize = 56f
            gravity = Gravity.CENTER
            setTextColor(cyan)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(28, 92, 220, 255))
                setStroke(2, Color.argb(170, 92, 220, 255))
            }
            elevation = 10f
        }
        hero.addView(orb, LinearLayout.LayoutParams(126, 126).apply { topMargin = 14; bottomMargin = 12 })
        hero.addView(label("Say “Hey Babu” to wake me up", 16, Color.WHITE, true))
        hero.addView(label("I’ll listen to your command, pause for 1 second, then act.", 12, muted, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 14)
        })
        talkButton = actionButton("START BACKGROUND LISTENING", cyan) { toggleWakeWordListener() }
        hero.addView(talkButton, LinearLayout.LayoutParams(-1, -2))
        root.addView(hero, marginTop(24))

        statusView = card("SYSTEM HEALTH", "Checking microphone, AI and phone-control access…")
        root.addView(statusView, marginTop(18))

        root.addView(label("LIVE CONVERSATION", 12, cyan, true).apply { setPadding(2, 25, 0, 9) })
        transcriptView = card("BABU CONSOLE", "Your commands and Babu’s replies will appear here.")
        root.addView(transcriptView)

        messageInput = EditText(this).apply {
            hint = "Type a command or ask Babu anything…"
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            textSize = 15f
            setPadding(17, 15, 17, 15)
            background = GradientDrawable().apply {
                setColor(Color.rgb(15, 27, 45))
                cornerRadius = 18f
                setStroke(1, Color.argb(90, 92, 220, 255))
            }
        }
        root.addView(messageInput, marginTop(12))
        root.addView(actionButton("SEND MESSAGE  ↗", cyan) {
            val text = messageInput.text.toString().trim()
            if (text.isNotEmpty()) {
                messageInput.setText("")
                executeCommand(text)
            }
        }, marginTop(8))

        root.addView(label("ASSISTANT SETTINGS", 12, cyan, true).apply { setPadding(2, 26, 0, 8) })
        nameView = card("ASSISTANT NAME", "Hey Babu")
        root.addView(nameView)
        root.addView(actionButton("CHANGE ASSISTANT NAME", Color.rgb(28, 48, 72)) { nameDialog() })
        root.addView(actionButton("CONNECT ONLINE AI  ·  GROQ", Color.rgb(28, 48, 72)) { apiKeyDialog() })
        root.addView(actionButton("VOICE · MALE / FEMALE", Color.rgb(28, 48, 72)) { voiceDialog() })
        root.addView(actionButton("SPEECH LANGUAGE · HINDI / ENGLISH", Color.rgb(28, 48, 72)) { speechLanguageDialog() })
        root.addView(actionButton("INSTALL / MANAGE SPEECH VOICE", Color.rgb(28, 48, 72)) {
            runCatching { startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
                .onFailure { toast("Text-to-speech settings is not available.") }
        })
        root.addView(actionButton("ENABLE PHONE CONTROL ACCESSIBILITY", Color.rgb(28, 48, 72)) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(actionButton("SET BABU AS DEFAULT ANDROID ASSISTANT", Color.rgb(22, 67, 83)) {
            requestDefaultAssistantRole()
        })
        root.addView(actionButton("STOP BACKGROUND LISTENER", Color.rgb(70, 35, 48)) {
            if (WakeWordService.isRunning) {
                stopService(Intent(this, WakeWordService::class.java).setAction(WakeWordService.ACTION_STOP))
                toast("Background listening stopped.")
                updateStatus()
            } else toast("Background listener is already off.")
        })

        root.addView(label("QUICK ACTIONS", 12, cyan, true).apply { setPadding(2, 26, 0, 8) })
        val quickActions = listOf(
            "OPEN YOUTUBE" to "YouTube kholo",
            "BATTERY STATUS" to "battery",
            "CURRENT TIME" to "time kya hai",
            "OPEN CAMERA" to "camera kholo",
            "OPEN MAPS" to "maps kholo",
            "GO BACK" to "back",
            "SCROLL DOWN" to "scroll down"
        )
        quickActions.forEach { item ->
            root.addView(actionButton(item.first, Color.rgb(22, 39, 61)) { executeCommand(item.second) })
        }
        root.addView(label("Background listening needs microphone permission and a persistent Android notification. Android may stop it after Force Stop or under battery restrictions.", 11, muted, false).apply {
            setPadding(2, 22, 2, 0)
        })

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(root)
        }
        setContentView(scroll)
        refreshName()
        updateStatus()
        maybeAskForName()
        handleWakeCommandIntent(intent)
        if (intent?.action == Intent.ACTION_ASSIST) {
            Handler(Looper.getMainLooper()).postDelayed({ startListeningForAssistant() }, 650L)
        }
        Handler(Looper.getMainLooper()).postDelayed({ autoStartBackgroundListener() }, 450L)
    }

    private fun autoStartBackgroundListener() {
        if (WakeWordService.isRunning) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 102)
            return
        }
        launchWakeWordService()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if ((requestCode == 101 || requestCode == 102) &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
            (Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)) {
            launchWakeWordService()
        } else {
            toast("Microphone and notification permissions are needed for background wake listening.")
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) {
            setIntent(intent)
            handleWakeCommandIntent(intent)
            if (intent.action == Intent.ACTION_ASSIST) startListeningForAssistant()
        }
    }

    private fun requestDefaultAssistantRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager == null || !roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                toast("Is Android version par default assistant role available nahi hai.")
                return
            }
            if (roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                toast("BABU is already your default assistant.")
                return
            }
            startActivityForResult(roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT), 204)
        } else {
            runCatching { startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }
                .onFailure { toast("Default assistant setting is not available on this phone.") }
        }
    }

    private fun startListeningForAssistant() {
        if (WakeWordService.isRunning) stopService(Intent(this, WakeWordService::class.java).setAction(WakeWordService.ACTION_STOP))
        Handler(Looper.getMainLooper()).postDelayed({
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                startListening()
            } else {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            }
        }, 700L)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 204) {
            updateStatus()
            toast(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true) "BABU default assistant set ho gaya." else "Default assistant selection complete nahi hui.")
        }
    }

    private fun handleWakeCommandIntent(source: Intent?) {
        val command = source?.getStringExtra(WakeWordService.EXTRA_WAKE_COMMAND)?.trim().orEmpty()
        source?.removeExtra(WakeWordService.EXTRA_WAKE_COMMAND)
        if (WakeWordService.isRunning) stopService(Intent(this, WakeWordService::class.java))
        if (command.isNotBlank()) {
            Handler(Looper.getMainLooper()).postDelayed({ executeCommand(command) }, 300L)
        }
    }

    private fun toggleWakeWordListener() {
        if (WakeWordService.isRunning) {
            stopService(Intent(this, WakeWordService::class.java).setAction(WakeWordService.ACTION_STOP))
            toast("Background wake listener stopped.")
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 102)
            toast("Notification permission allow karke button dobara dabayein.")
            return
        }
        val language = selectedSpeechLanguage()
        if (!OfflineSpeechEngine.isModelInstalled(this, language)) {
            val size = if (language == "hi") "about 42 MB" else "about 36 MB"
            AlertDialog.Builder(this)
                .setTitle("Download offline wake-listener model?")
                .setMessage("The background listener needs the selected speech model ($size). It downloads once and then listens offline. Wi-Fi is recommended.")
                .setNegativeButton("Not now", null)
                .setPositiveButton("Download & start") { _, _ -> launchWakeWordService() }
                .show()
            return
        }
        launchWakeWordService()
    }

    private fun launchWakeWordService() {
        val serviceIntent = Intent(this, WakeWordService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(serviceIntent) else startService(serviceIntent)
        toast("Background voice listener starting. A persistent notification will remain visible.")
    }

    override fun onResume() {
        super.onResume()
        if (::statusView.isInitialized) updateStatus()
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            tts?.setSpeechRate(0.92f)
            applySelectedVoice()
        }
    }

    private fun selectedSpeechLanguage(): String =
        getSharedPreferences("mt_control_settings", MODE_PRIVATE).getString("speech_language", "hi") ?: "hi"

    private fun speechLanguageDialog() {
        val choices = arrayOf("Hindi — offline model (~42 MB)", "English (India) — offline model (~36 MB)")
        val selected = if (selectedSpeechLanguage() == "hi") 0 else 1
        AlertDialog.Builder(this)
            .setTitle("Offline speech language")
            .setMessage("Speech recognition runs on this phone after the selected model downloads once. You can change this later.")
            .setSingleChoiceItems(choices, selected) { dialog, which ->
                val lang = if (which == 0) "hi" else "en"
                getSharedPreferences("mt_control_settings", MODE_PRIVATE).edit().putString("speech_language", lang).apply()
                dialog.dismiss()
                updateSpeechLanguageButton()
                respond(if (lang == "hi") "Hindi offline speech selected." else "Indian English offline speech selected.")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateSpeechLanguageButton() {
        if (::statusView.isInitialized) {
            val lang = if (selectedSpeechLanguage() == "hi") "HINDI" else "ENGLISH INDIA"
            statusView.text = statusView.text.toString() + "\\nOFFLINE SPEECH: $lang"
        }
    }

    private fun startListening() {
        if (WakeWordService.isRunning) {
            stopService(Intent(this, WakeWordService::class.java))
            toast("Background listener stopped. Tap the microphone again to speak.")
            return
        }
        if (OfflineSpeechEngine.isListening) {
            OfflineSpeechEngine.stop()
            talkButton.text = "●  TAP TO SPEAK"
            statusView.text = "OFFLINE SPEECH STOPPED"
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            return
        }
        val language = selectedSpeechLanguage()
        if (OfflineSpeechEngine.isModelInstalled(this, language)) {
            startOfflineRecognition(language)
            return
        }
        val size = if (language == "hi") "about 42 MB" else "about 36 MB"
        AlertDialog.Builder(this)
            .setTitle("Download offline speech model?")
            .setMessage("The first-time $size model download is required. After installation, speech recognition for this language works offline. Wi-Fi is recommended.")
            .setNegativeButton("Not now", null)
            .setPositiveButton("Download") { _, _ -> startOfflineRecognition(language) }
            .show()
    }

    private fun startOfflineRecognition(language: String) {
        talkButton.text = "◉  PREPARING OFFLINE VOICE…"
        statusView.text = "PREPARING OFFLINE SPEECH MODEL"
        OfflineSpeechEngine.listen(
            this,
            language,
            onStatus = { message -> statusView.text = message },
            onReady = { talkButton.text = "◉  LISTENING OFFLINE…" },
            onPartial = { partial -> transcriptView.text = "YOU\\n$partial\\n\\nListening…" },
            onFinal = { spoken ->
                talkButton.text = "●  TAP TO SPEAK"
                if (spoken.isNotBlank()) executeCommand(spoken)
                else respond("Awaaz samajh nahi aayi. Dobara boliye.")
            },
            onError = { error ->
                talkButton.text = "●  TAP TO SPEAK"
                statusView.text = "OFFLINE SPEECH ERROR"
                respond("Offline voice error: $error")
            }
        )
    }

    private fun executeCommand(raw: String) {
        val name = getSharedPreferences("mt_control_settings", MODE_PRIVATE).getString("assistant_name", null)
        if (name.isNullOrBlank()) {
            nameDialog()
            respond("Pehle apne assistant ka naam save kijiye.")
            return
        }
        val wakePrefix = Regex("^" + Regex.escape(name) + "[\\s,.:;!?-]*", RegexOption.IGNORE_CASE)
        val clean = wakePrefix.replaceFirst(raw.trim(), "").trim().ifBlank { raw.trim() }
        if (handleLocalCommand(clean)) return
        val key = getGroqApiKey()
        if (key.isNullOrBlank()) {
            transcriptView.text = "YOU\\n$raw\\n\\n$name\\nFree AI model connect karna baaki hai."
            respond("Free AI chat ke liye Groq key connect karein. Phone ke built-in commands key ke bina bhi chalenge.")
            return
        }
        transcriptView.text = "YOU\\n$raw\\n\\n$name\\nThinking…"
        statusView.text = "FREE AI MODEL\\nThinking…"
        Thread {
            try {
                val history = conversationHistory.takeLast(8).joinToString("\\n")
                val systemPrompt = """
You are MT CONTROL, a practical Android voice assistant.
The selected voice persona is ${getSelectedGender()}.
Understand Hindi, English and Hinglish; reply in the user's language.
Use recent conversation context and return ONLY a valid JSON object with keys:
reply (string), action (one of NONE, GOOGLE_SEARCH, YOUTUBE_SEARCH, OPEN_APP, OPEN_URL, SET_VOLUME, SCROLL_DOWN, SCROLL_UP, SWIPE_DOWN, SWIPE_UP, READ_SCREEN, TAP_TEXT, TYPE_TEXT, BACK, HOME),
query (string), app (string), url (string), percent (integer), steps (array of up to 5 action objects with action/query/app/url/percent).
For ordinary conversation use NONE and an empty steps array. For a request with multiple phone actions, put up to 5 action objects in steps in the exact execution order; each object has action and only the relevant query/app/url/percent fields. For one phone action, use the top-level action fields. For a multi-step app workflow, you may open an app, then search, then tap a visible non-sensitive result. Never include calls, messages, purchases, payments, deletion, or account/security changes in a plan. For Google or YouTube searches use the matching action and concise query.
For app opening use OPEN_APP and app label. For volume use SET_VOLUME and percent 0-100. For reading the current visible screen use READ_SCREEN. For clicking a visible non-sensitive label use TAP_TEXT and query with its exact text. For typing into an already focused text field use TYPE_TEXT and query with the text. For gesture swipes use SWIPE_UP or SWIPE_DOWN.
Never claim an action succeeded before it runs. Never invent search results.
Do not initiate calls, messages, purchases, payments, deletion, or security changes.
""".trimIndent()
                val body = JSONObject()
                    .put("model", "openai/gpt-oss-20b")
                    .put("messages", JSONArray()
                        .put(JSONObject().put("role", "system").put("content", systemPrompt))
                        .put(JSONObject().put("role", "user").put("content", "Recent conversation:\\n$history\\nUser: $clean")))
                    .put("response_format", JSONObject().put("type", "json_object"))
                    .put("temperature", 0.35)
                val connection = (URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 30000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Authorization", "Bearer $key")
                }
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val responseText = stream.bufferedReader().use { it.readText() }
                connection.disconnect()
                if (code !in 200..299) throw IllegalStateException("Groq API error $code: " + responseText.take(300))
                val modelText = JSONObject(responseText).getJSONArray("choices")
                    .getJSONObject(0).getJSONObject("message").getString("content")
                val result = JSONObject(modelText.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim())
                val reply = result.optString("reply", "Main aapki baat samajh raha hoon.")
                val action = result.optString("action", "NONE").uppercase(Locale.ROOT)
                val query = result.optString("query", clean)
                val app = result.optString("app", "")
                val url = result.optString("url", "")
                val percent = result.optInt("percent", -1)
                val stepsJson = result.optJSONArray("steps")
                val steps = mutableListOf<JSONObject>()
                if (stepsJson != null) {
                    for (index in 0 until minOf(stepsJson.length(), 5)) {
                        steps.add(stepsJson.optJSONObject(index) ?: continue)
                    }
                }
                runOnUiThread {
                    conversationHistory.add("User: $clean")
                    conversationHistory.add("Assistant: $reply")
                    if (conversationHistory.size > 20) conversationHistory.subList(0, conversationHistory.size - 20).clear()
                    if (steps.isNotEmpty()) executeActionPlan(steps, 0, reply, true)
                    else performModelAction(action, query, app, url, percent, reply)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    statusView.text = "AI CONNECTION ERROR"
                    respond("Groq AI se connection nahi ho paya. Internet aur Groq API key check kijiye. Details: " + (e.message ?: "unknown error").take(140))
                }
            }
        }.start()
    }

    private fun handleLocalCommand(command: String): Boolean {
        val c = command.lowercase(Locale.ROOT).trim()
        val volumeMatch = Regex(".*(?:volume|आवाज़|आवाज).*?(\\d{1,3})\\s*%?.*").matchEntire(c)
        val timerMatch = Regex(".*?(\\d{1,3})\\s*(?:minutes?|mins?|min|मिनट).*", RegexOption.IGNORE_CASE).matchEntire(c)
        val alarmMatch = Regex(".*?(\\d{1,2})[:.]([0-5]\\d).*").matchEntire(c)
        when {
            c.contains("what time") || c.contains("time kya") || c.contains("समय") || c.contains("कितने बजे") -> {
                respond("Abhi " + java.text.SimpleDateFormat("hh:mm a", Locale.getDefault()).format(java.util.Date()) + " ho rahe hain.")
                return true
            }
            c.contains("today date") || c.contains("aaj ki date") || c.contains("आज की तारीख") || c == "date" -> {
                respond("Aaj " + java.text.SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("hi", "IN")).format(java.util.Date()) + " hai.")
                return true
            }
            c.contains("battery") || c.contains("बैटरी") -> {
                val manager = getSystemService(BATTERY_SERVICE) as BatteryManager
                val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                respond(if (level >= 0) "Battery " + level + " percent hai." else "Battery status abhi read nahi ho pa raha.")
                return true
            }
            c.contains("timer") || c.contains("टाइमर") -> {
                val minutes = timerMatch?.groupValues?.get(1)?.toIntOrNull()
                if (minutes != null && minutes in 1..5999) {
                    val intent = Intent(AlarmClock.ACTION_SET_TIMER)
                        .putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
                        .putExtra(AlarmClock.EXTRA_MESSAGE, "MT CONTROL timer")
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    runCatching { startActivity(intent); respond(minutes.toString() + " minute ka timer Clock mein review karne ke liye khol diya.") }
                        .onFailure { respond("Is phone par Clock timer open nahi ho paya.") }
                } else respond("Kitne minute ka timer chahiye? Jaise: 10 minute timer lagao.")
                return true
            }
            c.contains("alarm") || c.contains("अलार्म") -> {
                val hour = alarmMatch?.groupValues?.get(1)?.toIntOrNull()
                val minute = alarmMatch?.groupValues?.get(2)?.toIntOrNull()
                if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_HOUR, hour)
                        .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                        .putExtra(AlarmClock.EXTRA_MESSAGE, "MT CONTROL alarm")
                        .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    runCatching { startActivity(intent); respond("Clock mein alarm review karne ke liye khol diya.") }
                        .onFailure { respond("Alarm app open nahi ho paya.") }
                } else respond("Alarm ka time batayein, jaise 7:30 alarm lagao.")
                return true
            }
            c.contains("calculator") || c.contains("कैलकुलेटर") -> {
                runCatching { startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)); respond("Calculator khol diya.") }
                    .onFailure { respond("Calculator app nahi mila.") }
                return true
            }
            c.contains("camera") || c.contains("कैमरा") -> {
                runCatching { startActivity(Intent("android.media.action.IMAGE_CAPTURE")); respond("Camera khol raha hoon.") }
                    .onFailure { respond("Camera app open nahi ho paya.") }
                return true
            }
            c.contains("wifi settings") || c.contains("wi-fi settings") || c.contains("वाईफाई सेटिंग") -> {
                runCatching { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)); respond("Wi-Fi settings khol di.") }
                    .onFailure { respond("Wi-Fi settings open nahi ho paayi.") }
                return true
            }
            c.contains("bluetooth settings") || c.contains("ब्लूटूथ सेटिंग") -> {
                runCatching { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); respond("Bluetooth settings khol di.") }
                    .onFailure { respond("Bluetooth settings open nahi ho paayi.") }
                return true
            }
            c.contains("phone settings") || c == "settings" || c.contains("सेटिंग खोलो") -> {
                runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)); respond("Phone settings khol di.") }
                    .onFailure { respond("Settings open nahi ho paayi.") }
                return true
            }
            c.contains("maps") || c.contains("map kholo") || c.contains("नक्शा") -> {
                val query = command.replace(Regex("(?i)(open|kholo|maps|map|नक्शा|दिखाओ)"), "").trim()
                val uri = if (query.isBlank()) Uri.parse("geo:0,0?q=") else Uri.parse("geo:0,0?q=" + Uri.encode(query))
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)); respond(if (query.isBlank()) "Maps khol raha hoon." else "Maps par " + query + " dhoondh raha hoon.") }
                    .onFailure { respond("Maps app available nahi hai.") }
                return true
            }
            c.contains("calendar") || c.contains("कैलेंडर") -> {
                runCatching { startActivity(Intent(Intent.ACTION_VIEW).setData(android.provider.CalendarContract.CONTENT_URI)); respond("Calendar khol diya.") }
                    .onFailure { respond("Calendar app open nahi ho paaya.") }
                return true
            }
        }
        when {
            c.matches(Regex(".*\\b(back|go back|पीछे जाओ|वापस जाओ)\\b.*")) -> {
                respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_BACK)) "Back kar diya." else "Phone Control Accessibility enable kijiye.")
                return true
            }
            c.matches(Regex(".*\\b(home|home screen|होम)\\b.*")) -> {
                respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_HOME)) "Home screen khol di." else "Phone Control Accessibility enable kijiye.")
                return true
            }
            c.contains("scroll down") || c.contains("neeche scroll") || c.contains("नीचे स्क्रॉल") -> {
                respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SCROLL_DOWN)) "Neeche scroll kar diya." else "Phone Control Accessibility enable kijiye.")
                return true
            }
            c.contains("read screen") || c.contains("screen padho") || c.contains("स्क्रीन पढ़ो") -> {
                respond("Screen par: " + PhoneAccessibilityService.readScreen().take(1100))
                return true
            }
            c.contains("swipe up") || c.contains("upar swipe") || c.contains("ऊपर स्वाइप") -> {
                respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SWIPE_UP)) "Swipe up gesture bhej diya." else "Phone Control Accessibility enable kijiye.")
                return true
            }
            c.contains("swipe down") || c.contains("neeche swipe") || c.contains("नीचे स्वाइप") -> {
                respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SWIPE_DOWN)) "Swipe down gesture bhej diya." else "Phone Control Accessibility enable kijiye.")
                return true
            }
            c.startsWith("tap ") || c.startsWith("click ") || c.startsWith("दबाओ ") -> {
                val target = command.substringAfter(' ').trim()
                respond(if (PhoneAccessibilityService.tapVisibleText(target)) "Tap action bhej diya: $target" else "Text nahi mila ya sensitive action block hua.")
                return true
            }
            c.startsWith("type ") || c.startsWith("likho ") || c.startsWith("लिखो ") -> {
                val value = command.substringAfter(' ').trim()
                respond(if (PhoneAccessibilityService.typeText(value)) "Focused text field mein likh diya." else "Typing block hui: focused field sensitive ho sakta hai ya editable text field nahi hai.")
                return true
            }
            c.contains("volume down") || c.contains("आवाज़ कम") || c.contains("आवाज कम") -> {
                val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, (current - 1).coerceAtLeast(0), 0)
                respond("Media volume kam kar diya.")
                return true
            }
            c.contains("volume up") || c.contains("आवाज़ बढ़ाओ") || c.contains("आवाज बढ़ाओ") -> {
                val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, (current + 1).coerceAtMost(max), 0)
                respond("Media volume badha diya.")
                return true
            }
            c.contains("scroll up") || c.contains("upar scroll") || c.contains("ऊपर स्क्रॉल") -> {
                respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SCROLL_UP)) "Upar scroll kar diya." else "Phone Control Accessibility enable kijiye.")
                return true
            }
            volumeMatch != null -> {
                val amount = volumeMatch.groupValues[1].toIntOrNull()
                if (amount != null && amount in 0..100) {
                    val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, (max * amount / 100f).toInt(), 0)
                    respond("Media volume $amount percent set kar diya.")
                } else respond("Volume 0 se 100 percent ke beech batayein.")
                return true
            }
            c.contains("youtube") && (c.contains("play") || c.contains("song") || c.contains("video") || c.contains("gaana") || c.contains("गाना")) -> {
                val query = command.replace(Regex("(?i)(youtube|play|song|video|gaana|गाना|चलाओ|चलाना)"), "").trim()
                val target = if (query.isBlank()) "trending music" else query
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(target))))
                respond("YouTube search khol raha hoon: $target")
                return true
            }
            c.contains("youtube") && (c.contains("open") || c.contains("kholo") || c.contains("खोलो")) -> {
                val intent = packageManager.getLaunchIntentForPackage("com.google.android.youtube")
                if (intent != null) startActivity(intent) else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")))
                respond("YouTube khol raha hoon.")
                return true
            }
            c.startsWith("search ") || c.startsWith("google par ") || c.startsWith("search karo ") || c.startsWith("गूगल पर खोजो ") -> {
                val query = command.replace(Regex("(?i)^(search|google par|search karo|गूगल पर खोजो)\\s*"), "").trim()
                if (query.isNotBlank()) {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
                    respond("Google par search khol raha hoon: $query")
                }
                return true
            }
            c.startsWith("open ") || c.startsWith("kholo ") || c.startsWith("खोलो ") || c.startsWith("open app ") -> {
                val app = command.replace(Regex("(?i)^(open app|open|kholo|खोलो)\\s*"), "").trim()
                if (app.isNotBlank()) launchByLabel(app)
                return true
            }
        }
        return false
    }

    private fun executeActionPlan(steps: List<JSONObject>, index: Int, finalReply: String, allPreviousSucceeded: Boolean) {
        if (index >= steps.size) {
            respond("Plan ke sabhi supported actions bhej diye gaye. $finalReply")
            return
        }
        val step = steps[index]
        val action = step.optString("action", "NONE").uppercase(Locale.ROOT)
        val success = performPlannedAction(step)
        statusView.text = "ACTION PLAN\\nStep ${index + 1}/${steps.size}: $action — ${if (success) "sent" else "failed"}"
        if (!success) {
            respond("Step ${index + 1} ($action) execute nahi hua. Reliability ke liye baaki steps rok diye. $finalReply")
            return
        }
        Handler(Looper.getMainLooper()).postDelayed({
            executeActionPlan(steps, index + 1, finalReply, allPreviousSucceeded)
        }, 900L)
    }

    private fun performPlannedAction(step: JSONObject): Boolean {
        val action = step.optString("action", "NONE").uppercase(Locale.ROOT)
        val query = step.optString("query", "")
        val app = step.optString("app", "")
        val url = step.optString("url", "")
        val percent = step.optInt("percent", -1)
        return runCatching {
            when (action) {
                "GOOGLE_SEARCH" -> {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
                    true
                }
                "YOUTUBE_SEARCH" -> {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query))))
                    true
                }
                "OPEN_APP" -> launchByLabel(app, false)
                "OPEN_URL" -> {
                    val parsed = Uri.parse(url)
                    if (parsed.scheme == "https" || parsed.scheme == "http") {
                        startActivity(Intent(Intent.ACTION_VIEW, parsed)); true
                    } else false
                }
                "SET_VOLUME" -> {
                    if (percent !in 0..100) false else {
                        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (max * percent / 100f).toInt(), 0)
                        true
                    }
                }
                "SCROLL_DOWN" -> PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SCROLL_DOWN)
                "SCROLL_UP" -> PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SCROLL_UP)
                "SWIPE_DOWN" -> PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SWIPE_DOWN)
                "SWIPE_UP" -> PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SWIPE_UP)
                "BACK" -> PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_BACK)
                "HOME" -> PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_HOME)
                "READ_SCREEN" -> {
                    conversationHistory.add("Visible screen: " + PhoneAccessibilityService.readScreen().take(900))
                    true
                }
                "TAP_TEXT" -> PhoneAccessibilityService.tapVisibleText(query)
                "TYPE_TEXT" -> PhoneAccessibilityService.typeText(query)
                else -> false
            }
        }.getOrDefault(false)
    }

    private fun performModelAction(action: String, query: String, app: String, url: String, percent: Int, reply: String) {
        when (action) {
            "GOOGLE_SEARCH" -> {
                val link = "https://www.google.com/search?q=" + Uri.encode(query)
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                respond("Google par search khol raha hoon: $query")
            }
            "YOUTUBE_SEARCH" -> {
                val link = "https://www.youtube.com/results?search_query=" + Uri.encode(query)
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                respond("YouTube par ye search khol raha hoon: $query")
            }
            "OPEN_APP" -> {
                if (!launchByLabel(app)) respond("$app app nahi mila. App ka naam dobara batayein.")
            }
            "OPEN_URL" -> {
                val parsed = runCatching { Uri.parse(url) }.getOrNull()
                if (parsed != null && (parsed.scheme == "https" || parsed.scheme == "http")) {
                    startActivity(Intent(Intent.ACTION_VIEW, parsed))
                    respond("Website khol raha hoon.")
                } else respond("Website address sahi nahi mila.")
            }
            "SET_VOLUME" -> {
                if (percent in 0..100) {
                    val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, (max * percent / 100f).toInt(), 0)
                    respond("Media volume $percent percent set kar diya.")
                } else respond(reply)
            }
            "SCROLL_DOWN" -> respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SCROLL_DOWN)) "Neeche scroll kar diya." else "Phone Control Accessibility setting mein enable kijiye.")
            "SCROLL_UP" -> respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SCROLL_UP)) "Upar scroll kar diya." else "Phone Control Accessibility setting mein enable kijiye.")
            "SWIPE_DOWN" -> respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SWIPE_DOWN)) "Swipe down gesture bhej diya." else "Swipe nahi ho paya. Phone Control Accessibility enable karke dobara koshish karein.")
            "SWIPE_UP" -> respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SWIPE_UP)) "Swipe up gesture bhej diya." else "Swipe nahi ho paya. Phone Control Accessibility enable karke dobara koshish karein.")
            "READ_SCREEN" -> respond("Screen par mujhe ye text dikh raha hai: " + PhoneAccessibilityService.readScreen().take(1100))
            "TAP_TEXT" -> respond(if (PhoneAccessibilityService.tapVisibleText(query)) "Screen par '$query' ko tap karne ka action bhej diya." else "Ye text nahi mila ya action safety ke liye block hua. Agar ye sensitive action hai to ise khud check karke tap karein.")
            "TYPE_TEXT" -> respond(if (PhoneAccessibilityService.typeText(query)) "Focused text field mein text type kar diya." else "Koi editable field focused nahi hai, ya text type nahi ho saka.")
            "BACK" -> respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_BACK)) "Back kar diya." else "Phone Control Accessibility setting mein enable kijiye.")
            "HOME" -> respond(if (PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_HOME)) "Home screen khol di." else "Phone Control Accessibility setting mein enable kijiye.")
            else -> respond(reply)
        }
    }

    private fun getSelectedGender(): String =
        getSharedPreferences("mt_control_settings", MODE_PRIVATE).getString("agent_gender", "female") ?: "female"

    private fun voiceDialog() {
        val choices = arrayOf("Male voice / पुरुष", "Female voice / महिला")
        val current = if (getSelectedGender() == "male") 0 else 1
        AlertDialog.Builder(this)
            .setTitle("Choose your agent voice")
            .setMessage("Voice depends on the speech voices installed on your Android phone. If the selected voice is unavailable, Android default voice will be used.")
            .setSingleChoiceItems(choices, current) { dialog, which ->
                val gender = if (which == 0) "male" else "female"
                getSharedPreferences("mt_control_settings", MODE_PRIVATE).edit().putString("agent_gender", gender).apply()
                applySelectedVoice()
                dialog.dismiss()
                respond(if (gender == "male") "Male agent voice selected." else "Female agent voice selected.")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun applySelectedVoice() {
        val engine = tts ?: return
        val gender = getSelectedGender()
        val voices = engine.voices ?: emptySet()
        val preferred = voices.filter { voice ->
            val voiceName = voice.name.lowercase(Locale.ROOT)
            val genderMatch = if (gender == "female") voiceName.contains("female") else
                (voiceName.contains("male") && !voiceName.contains("female"))
            genderMatch && (voice.locale.language == "hi" || voice.locale.language == "en")
        }.sortedBy { if (it.locale.language == "hi") 0 else 1 }
        val selected = preferred.firstOrNull()
        if (selected != null) {
            engine.voice = selected
            engine.setLanguage(selected.locale)
        } else {
            engine.setLanguage(Locale("hi", "IN"))
            runOnUiThread {
                Toast.makeText(this, "Is phone ke TTS engine mein labelled " + gender + " voice nahi mili. Android Text-to-speech settings se voice install karein.", Toast.LENGTH_LONG).show()
            }
        }
    }
    private fun getGroqApiKey(): String? {
        val prefs = getSharedPreferences("mt_control_settings", MODE_PRIVATE)
        val encrypted = prefs.getString("groq_api_key_enc", null)
        if (!encrypted.isNullOrBlank()) {
            return runCatching {
                val parts = encrypted.split(".")
                require(parts.size == 2)
                val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                val cipherText = Base64.decode(parts[1], Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateApiKeySecret(), GCMParameterSpec(128, iv))
                String(cipher.doFinal(cipherText), Charsets.UTF_8)
            }.getOrNull()
        }
        val legacy = prefs.getString("groq_api_key", null)
        if (!legacy.isNullOrBlank()) { saveGroqApiKey(legacy); return legacy }
        return null
    }

    private fun saveGroqApiKey(value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateApiKeySecret())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val packed = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + "." + Base64.encodeToString(encrypted, Base64.NO_WRAP)
        getSharedPreferences("mt_control_settings", MODE_PRIVATE).edit()
            .putString("groq_api_key_enc", packed).remove("groq_api_key").apply()
    }

    private fun getOrCreateApiKeySecret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "mt_control_groq_api_key"
        val existing = store.getKey(alias, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private fun apiKeyDialog() {
        val input = EditText(this).apply {
            hint = "Groq API key"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            setText(getGroqApiKey().orEmpty())
        }
        AlertDialog.Builder(this)
            .setTitle("Connect free AI brain")
            .setMessage("Groq free-tier API key yahan save hogi. Internet zaroori hai. Key GitHub par upload nahi hoti; ise kisi ke saath share na karein. Free-tier limits lagu ho sakti hain.")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val value = input.text.toString().trim()
                if (value.isNotEmpty()) {
                    saveGroqApiKey(value)
                    respond("Groq AI key save ho gayi. Ab text ya voice se sawal pooch sakte hain.")
                } else respond("API key blank hai.")
            }.show()
    }

    private fun launchPackage(pkg: String, title: String) {
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) { startActivity(launch); respond("$title open kar diya.") }
        else respond("$title app is phone par nahi mila.")
    }

    private fun launchByLabel(query: String, announce: Boolean = true): Boolean {
        val apps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
        val match = apps.firstOrNull {
            val label = packageManager.getApplicationLabel(it).toString()
            label.equals(query, true) || label.contains(query, true)
        } ?: return false
        val launch = packageManager.getLaunchIntentForPackage(match.packageName) ?: return false
        startActivity(launch)
        if (announce) respond(packageManager.getApplicationLabel(match).toString() + " open kar diya.")
        return true
    }

    private fun respond(message: String) {
        val name = getSharedPreferences("mt_control_settings", MODE_PRIVATE).getString("assistant_name", "MT CONTROL") ?: "MT CONTROL"
        transcriptView.text = "$name\n$message"
        statusView.text = "$name READY\n$message"
        if (ttsReady) tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "mt_reply")
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun maybeAskForName() {
        val prefs = getSharedPreferences("mt_control_settings", MODE_PRIVATE)
        if (prefs.getString("assistant_name", null).isNullOrBlank()) nameDialog()
    }

    private fun nameDialog() {
        val input = EditText(this).apply {
            hint = "Your chosen assistant name"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine(true)
            setText(getSharedPreferences("mt_control_settings", MODE_PRIVATE).getString("assistant_name", ""))
        }
        AlertDialog.Builder(this)
            .setTitle("Name your assistant")
            .setMessage("Choose any name. You can change it later in this app.")
            .setView(input)
            .setNegativeButton("Later", null)
            .setPositiveButton("Save") { _, _ ->
                val chosen = input.text.toString().trim()
                if (chosen.isNotEmpty()) {
                    getSharedPreferences("mt_control_settings", MODE_PRIVATE).edit().putString("assistant_name", chosen).apply()
                    refreshName()
                    respond("Assistant name $chosen save ho gaya.")
                }
            }.show()
    }

    private fun refreshName() {
        if (::nameView.isInitialized) {
            val n = getSharedPreferences("mt_control_settings", MODE_PRIVATE).getString("assistant_name", null)
            nameView.text = "ASSISTANT NAME\n" + (n ?: "Not set")
        }
    }

    private fun updateStatus() {
        val mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val accessibility = PhoneAccessibilityService.isEnabled(this)
        val aiReady = !getGroqApiKey().isNullOrBlank()
        val lang = selectedSpeechLanguage()
        val speechReady = OfflineSpeechEngine.isModelInstalled(this, lang)
        statusView.text = "MICROPHONE: ${if (mic) "ALLOWED" else "NOT ALLOWED"}" +
            "\nPHONE CONTROL: ${if (accessibility) "ENABLED" else "NOT ENABLED"}" +
            "\nOFFLINE SPEECH: ${if (speechReady) "READY" else "MODEL DOWNLOAD NEEDED"}" +
            "\nFREE AI CHAT: ${if (aiReady) "CONNECTED" else "NOT CONFIGURED"}" +
            "\nBACKGROUND LISTENER: ${if (WakeWordService.isRunning) "ON" else "OFF"}"
    }

    private fun label(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value; textSize = size.toFloat(); setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun card(title: String, detail: String) = TextView(this).apply {
        text = "$title\n$detail"; textSize = 14f; setTextColor(Color.WHITE)
        setPadding(18, 17, 18, 17)
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.rgb(24, 39, 62), Color.rgb(13, 25, 43))
        ).apply {
            cornerRadius = 22f
            setStroke(1, Color.argb(55, 92, 220, 255))
        }
        elevation = 3f
    }

    private fun actionButton(value: String, color: Int, action: () -> Unit) = TextView(this).apply {
        text = value; textSize = 14f; setTextColor(if (color == cyan) bg else Color.WHITE)
        setTypeface(typeface, Typeface.BOLD); gravity = Gravity.CENTER
        setPadding(15, 17, 15, 17)
        val colors = if (color == cyan) intArrayOf(Color.rgb(117, 231, 255), Color.rgb(52, 177, 224))
            else intArrayOf(Color.rgb(29, 48, 74), Color.rgb(18, 31, 52))
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors).apply {
            cornerRadius = 18f
            setStroke(1, Color.argb(65, 92, 220, 255))
        }
        elevation = 4f
        isClickable = true
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 }
        setOnClickListener { action() }
    }

    private fun marginTop(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = top }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        if (!WakeWordService.isRunning) OfflineSpeechEngine.stop()
        tts?.stop(); tts?.shutdown()
        super.onDestroy()
    }
}
