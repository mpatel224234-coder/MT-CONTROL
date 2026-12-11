package com.mtcontrol.agent

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val bg = Color.rgb(7, 12, 24)
    private val panel = Color.rgb(19, 29, 48)
    private val cyan = Color.rgb(92, 220, 255)
    private val muted = Color.rgb(154, 176, 202)
    private lateinit var nameView: TextView
    private lateinit var statusView: TextView
    private lateinit var transcriptView: TextView
    private lateinit var talkButton: TextView
    private var speech: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        tts = TextToSpeech(this, this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 22, 22, 20)
            setBackgroundColor(bg)
        }
        root.addView(label("MT CONTROL  /  PERSONAL PHONE AGENT", 12, cyan, true))
        root.addView(label("Your phone. Your command.", 27, Color.WHITE, true).apply {
            setPadding(0, 10, 0, 4)
        })
        root.addView(label("HINDI  •  ENGLISH  •  VOICE + TOUCH", 11, muted, true))
        statusView = card("SYSTEM STATUS", "Ready for setup")
        root.addView(statusView, marginTop(22))
        root.addView(actionButton("ENABLE PHONE CONTROL  ↗", cyan) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(actionButton("ALLOW MICROPHONE", Color.rgb(35, 57, 83)) {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                toast("Microphone permission already allowed")
            } else requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
        })

        root.addView(label("YOUR ASSISTANT", 11, cyan, true).apply { setPadding(0, 24, 0, 8) })
        nameView = card("ASSISTANT IDENTITY", "Choose a name to get started")
        root.addView(nameView)
        root.addView(actionButton("SET / CHANGE ASSISTANT NAME", Color.rgb(35, 57, 83)) { nameDialog() })

        root.addView(label("VOICE CONSOLE", 11, cyan, true).apply { setPadding(0, 24, 0, 8) })
        talkButton = actionButton("●  TAP TO SPEAK", cyan) { startListening() }
        root.addView(talkButton, marginTop(4))
        transcriptView = card("CONVERSATION", "Your voice command and the agent response will appear here.")
        root.addView(transcriptView, marginTop(12))
        root.addView(label("QUICK COMMANDS", 11, cyan, true).apply { setPadding(0, 22, 0, 8) })
        root.addView(actionButton("OPEN YOUTUBE", Color.rgb(35, 57, 83)) { executeCommand("YouTube kholo") })
        root.addView(actionButton("SCROLL DOWN", Color.rgb(35, 57, 83)) { executeCommand("scroll down") })
        root.addView(actionButton("GO BACK", Color.rgb(35, 57, 83)) { executeCommand("back") })
        root.addView(label("Initial voice-control build • Internet may be required by Android speech recognition.", 10, muted, false).apply {
            setPadding(0, 18, 0, 0)
        })

        val scroll = ScrollView(this).apply { isFillViewport = true; addView(root) }
        setContentView(scroll)
        refreshName()
        updateStatus()
        maybeAskForName()
    }

    override fun onResume() {
        super.onResume()
        if (::statusView.isInitialized) updateStatus()
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            tts?.language = Locale("hi", "IN")
            tts?.setSpeechRate(0.92f)
        }
    }

    private fun startListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            respond("Is device par speech recognition service available nahi hai.")
            return
        }
        speech?.destroy()
        speech = SpeechRecognizer.createSpeechRecognizer(this)
        speech?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { statusView.text = "LISTENING\nSpeak now…"; talkButton.text = "◉  LISTENING…" }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { talkButton.text = "●  TAP TO SPEAK" }
            override fun onError(error: Int) {
                talkButton.text = "●  TAP TO SPEAK"
                statusView.text = "VOICE INPUT READY\nTry again or use a quick command."
            }
            override fun onResults(results: Bundle?) {
                talkButton.text = "●  TAP TO SPEAK"
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) executeCommand(spoken) else respond("Command samajh nahi aaya. Dobara boliye.")
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Hindi or English command")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        speech?.startListening(intent)
    }

    private fun executeCommand(raw: String) {
        val originalCommand = raw.trim()
        val name = getSharedPreferences("mt_control_settings", MODE_PRIVATE).getString("assistant_name", null)
        if (name.isNullOrBlank()) {
            nameDialog()
            respond("Pehle apne assistant ka naam save kar dijiye.")
            return
        }
        val wakePrefix = Regex("^" + Regex.escape(name) + "[\\s,.:;!?-]*", RegexOption.IGNORE_CASE)
        val command = wakePrefix.replaceFirst(originalCommand, "").trim().ifBlank { originalCommand }
        transcriptView.text = "YOU\\n$originalCommand\\n\\n$name\\nWorking…"
        val c = command.lowercase(Locale.ROOT)

        when {
            c.contains("volume") || c.contains("आवाज़") || c.contains("आवाज") -> {
                val percent = Regex("(\\d{1,3})").find(c)?.value?.toIntOrNull()
                if (percent != null) {
                    val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    val target = (max * percent.coerceIn(0, 100) / 100f).toInt()
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                    respond("Media volume $percent percent kar diya.")
                } else respond("Volume kitna percent karna hai?")
            }
            c.contains("scroll down") || c.contains("नीचे") || c.contains("niche") -> {
                val ok = PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SCROLL_DOWN)
                respond(if (ok) "Neeche scroll kar diya." else "Phone Control enable kijiye, phir dobara try karein.")
            }
            c.contains("scroll up") || c.contains("ऊपर") || c.contains("upar") -> {
                val ok = PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SCROLL_UP)
                respond(if (ok) "Upar scroll kar diya." else "Phone Control enable kijiye, phir dobara try karein.")
            }
            c == "back" || c.contains("go back") || c.contains("वापस") || c.contains("पीछे") -> {
                val ok = PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_BACK)
                respond(if (ok) "Back action complete." else "Phone Control enable kijiye.")
            }
            c == "home" || c.contains("home screen") || c.contains("होम") -> {
                val ok = PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_HOME)
                respond(if (ok) "Home screen open kar di." else "Phone Control enable kijiye.")
            }
            c.contains("youtube") && (c.contains("search") || c.contains("play") || c.contains("song") || c.contains("गाना")) -> {
                val query = command.replace(Regex("(?i)youtube| kholo| open| play| search| song| gaana| गाना| चलाओ| चलाना"), "").trim()
                val url = "https://www.youtube.com/results?search_query=" + Uri.encode(query.ifBlank { "music" })
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                respond("YouTube search khol diya. Video aap select kar sakte hain.")
            }
            c.contains("youtube") -> launchPackage("com.google.android.youtube", "YouTube")
            c.contains("chrome") -> launchPackage("com.android.chrome", "Chrome")
            c.contains("camera") || c.contains("कैमरा") -> {
                val i = Intent("android.media.action.IMAGE_CAPTURE")
                runCatching { startActivity(i); respond("Camera open kar diya.") }
                    .onFailure { respond("Camera open nahi ho paya.") }
            }
            else -> {
                val opened = launchByLabel(command)
                if (!opened) respond("Abhi is command ka action available nahi hai. App open, volume, back aur scroll commands try karein.")
            }
        }
    }

    private fun launchPackage(pkg: String, title: String) {
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) { startActivity(launch); respond("$title open kar diya.") }
        else respond("$title app is phone par nahi mila.")
    }

    private fun launchByLabel(query: String): Boolean {
        val apps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
        val match = apps.firstOrNull {
            val label = packageManager.getApplicationLabel(it).toString()
            label.equals(query, true) || label.contains(query, true)
        } ?: return false
        val launch = packageManager.getLaunchIntentForPackage(match.packageName) ?: return false
        startActivity(launch)
        respond(packageManager.getApplicationLabel(match).toString() + " open kar diya.")
        return true
    }

    private fun respond(message: String) {
        val name = getSharedPreferences("mt_control_settings", MODE_PRIVATE).getString("assistant_name", "MT CONTROL") ?: "MT CONTROL"
        transcriptView.text = "$name\\n$message"
        statusView.text = "$name READY\\n$message"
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
        val service = PhoneAccessibilityService.isEnabled(this)
        statusView.text = "MICROPHONE: ${if (mic) "ALLOWED" else "NOT ALLOWED"}" +
            "\nPHONE CONTROL: ${if (service) "ENABLED" else "NOT ENABLED"}"
    }

    private fun label(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value; textSize = size.toFloat(); setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun card(title: String, detail: String) = TextView(this).apply {
        text = "$title\n$detail"; textSize = 14f; setTextColor(Color.WHITE)
        setPadding(18, 17, 18, 17); setBackgroundColor(panel)
    }

    private fun actionButton(value: String, color: Int, action: () -> Unit) = TextView(this).apply {
        text = value; textSize = 14f; setTextColor(if (color == cyan) bg else Color.WHITE)
        setTypeface(typeface, Typeface.BOLD); gravity = Gravity.CENTER
        setPadding(15, 17, 15, 17); setBackgroundColor(color); isClickable = true
        setOnClickListener { action() }
    }

    private fun marginTop(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = top }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        speech?.destroy()
        tts?.stop(); tts?.shutdown()
        super.onDestroy()
    }
}
