package com.mtcontrol.agent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.media.AudioManager
import android.os.BatteryManager
import android.net.Uri
import android.provider.Settings
import android.provider.AlarmClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.text.SimpleDateFormat
import java.util.Date
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.util.concurrent.Executors

class WakeWordService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val networkExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var active = false
    private var listening = false
    private var awaitingCommand = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    @Volatile private var speaking = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.language = Locale("hi", "IN")
                tts?.setSpeechRate(0.94f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        speaking = true
                    }
                    override fun onDone(utteranceId: String?) {
                        speaking = false
                        handler.postDelayed({
                            if (active && !listening) listenAgain()
                        }, 350L)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        speaking = false
                        handler.postDelayed({
                            if (active && !listening) listenAgain()
                        }, 900L)
                    }
                })
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notification = buildNotification("Listening for " + assistantName())
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        active = true
        isRunning = true
        listenAgain()
        return START_STICKY
    }

    private fun listenAgain() {
        if (!active || listening || speaking) return
        val language = getSharedPreferences("mt_control_settings", MODE_PRIVATE)
            .getString("speech_language", "hi") ?: "hi"
        listening = true
        OfflineSpeechEngine.listen(
            this,
            language,
            onStatus = { updateNotification(it) },
            onReady = { updateNotification("Listening for " + assistantName()) },
            onPartial = {},
            onFinal = { phrase ->
                listening = false
                if (active) {
                    val lower = phrase.lowercase(Locale.ROOT)
                    val wakeWords = listOf(
                        "hey babu", "hey baboo", "हे बाबू", "हे बाबु",
                        assistantName().lowercase(Locale.ROOT)
                    )
                    val matchedWakeWord = wakeWords.firstOrNull { it.isNotBlank() && lower.contains(it) }
                    var commandQueued = false
                    if (matchedWakeWord != null) {
                        val position = lower.indexOf(matchedWakeWord)
                        val command = phrase.substring((position + matchedWakeWord.length).coerceAtMost(phrase.length))
                            .trim().trimStart(',', '.', ':', ';', '!', '?', '-')
                        if (command.isBlank()) {
                            awaitingCommand = true
                            updateNotification("Hey Babu active — listening for your command")
                            speak("Haan, boliye. Main sun raha hoon.")
                        } else {
                            awaitingCommand = false
                            commandQueued = true
                            updateNotification("Command received — processing in 1 second")
                            handler.postDelayed({
                                if (active) runCommand(command)
                            }, 1000L)
                        }
                    } else if (awaitingCommand) {
                        awaitingCommand = false
                        commandQueued = true
                        updateNotification("Command received — processing in 1 second")
                        handler.postDelayed({
                            if (active) runCommand(phrase)
                        }, 1000L)
                    }
                    if (!commandQueued && !awaitingCommand) {
                        handler.postDelayed({ listenAgain() }, 650L)
                    }
                }
            },
            onError = { _ ->
                listening = false
                if (active) {
                    updateNotification("Voice listener restarting")
                    handler.postDelayed({ listenAgain() }, 1400L)
                }
            }
        )
    }

    private fun assistantName(): String =
        getSharedPreferences("mt_control_settings", MODE_PRIVATE)
            .getString("assistant_name", "Hey Babu") ?: "Hey Babu"

    private fun speak(message: String) {
        if (ttsReady) {
            speaking = true
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "mt_background_reply")
        } else {
            handler.postDelayed({
                if (active && !listening) listenAgain()
            }, 1400L)
        }
    }

    private fun runCommand(raw: String) {
        val c = raw.lowercase(Locale.ROOT).trim()
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val battery = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        try {
            when {
                c.contains("time") || c.contains("समय") || c.contains("बजे") -> {
                    val value = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                    speak("Abhi $value baje hain.")
                    updateNotification("Command: current time")
                }
                c.contains("date") || c.contains("तारीख") || c.contains("आज") -> {
                    val value = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("hi", "IN")).format(Date())
                    speak("Aaj $value hai.")
                    updateNotification("Command: today's date")
                }
                c.contains("battery") || c.contains("बैटरी") -> {
                    val level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    speak("Battery $level percent hai.")
                    updateNotification("Battery: $level%")
                }
                c.contains("volume up") || c.contains("आवाज बढ़ा") || c.contains("वॉल्यूम बढ़ा") -> {
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    speak("Volume badha diya.")
                }
                c.contains("volume down") || c.contains("आवाज कम") || c.contains("वॉल्यूम कम") -> {
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    speak("Volume kam kar diya.")
                }
                c == "back" || c.contains("go back") || c.contains("पीछे जाओ") -> {
                    val ok = PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_BACK)
                    speak(if (ok) "Back." else "Back ke liye MT CONTROL phone control permission on honi chahiye.")
                }
                c.contains("home") || c.contains("होम") -> {
                    val ok = PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_HOME)
                    speak(if (ok) "Home screen." else "Home control ke liye phone control permission on honi chahiye.")
                }
                c.contains("scroll down") || c.contains("नीचे स्क्रॉल") -> {
                    val ok = PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SCROLL_DOWN)
                    speak(if (ok) "Neeche scroll kar diya." else "Is screen par scroll nahi ho paya.")
                }
                c.contains("scroll up") || c.contains("ऊपर स्क्रॉल") -> {
                    val ok = PhoneAccessibilityService.perform(PhoneAccessibilityService.ACTION_SCROLL_UP)
                    speak(if (ok) "Upar scroll kar diya." else "Is screen par scroll nahi ho paya.")
                }
                c.contains("wifi") || c.contains("wi-fi") || c.contains("वाईफाई") -> openSystemPage(Intent(Settings.ACTION_WIFI_SETTINGS), "Wi-Fi settings")
                c.contains("bluetooth") || c.contains("ब्लूटूथ") -> openSystemPage(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Bluetooth settings")
                c.contains("camera") || c.contains("कैमरा") -> openSystemPage(Intent("android.media.action.IMAGE_CAPTURE"), "Camera")
                c.contains("calculator") || c.contains("कैलकुलेटर") -> openSystemPage(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR), "Calculator")
                c.contains("timer") || c.contains("टाइमर") -> {
                    val minutes = Regex("(\\d{1,3})").find(c)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                    openSystemPage(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60).putExtra(AlarmClock.EXTRA_SKIP_UI, false), "Timer")
                }
                c.contains("map") || c.contains("maps") || c.contains("रास्ता") || c.contains("लोकेशन") -> {
                    val q = raw.replace(Regex("(?i)open|kholo|maps|map|मुझे|रास्ता|दिखाओ"), "").trim()
                    openSystemPage(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(q.ifBlank { "nearby places" }))), "Maps")
                }
                c.startsWith("open ") || c.startsWith("खोलो ") || c.startsWith("खोल ") -> {
                    val query = raw.replace(Regex("(?i)^open\\s+|^kholo\\s+|^खोलो?\\s*"), "").trim()
                    val apps = packageManager.getInstalledApplications(0)
                    val match = apps.firstOrNull { packageManager.getApplicationLabel(it).toString().contains(query, true) }
                    val launch = match?.let { packageManager.getLaunchIntentForPackage(it.packageName) }
                    if (launch != null) openSystemPage(launch, query) else {
                        speak("$query app nahi mili.")
                        updateNotification("App not found: $query")
                    }
                }
                c.contains("youtube") || c.contains("यूट्यूब") -> openSystemPage(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")), "YouTube")
                c.contains("search") || c.contains("google") || c.contains("सर्च") || c.contains("खोजो") -> {
                    val q = raw.replace(Regex("(?i)search|google|please|सर्च|खोजो"), "").trim()
                    openSystemPage(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))), "Google search")
                }
                else -> askOnlineAssistant(raw)
            }
        } catch (e: Exception) {
            speak("Ye command abhi background se complete nahi ho paayi.")
            updateNotification("Could not run command: " + raw.take(60))
        }
    }

    private fun askOnlineAssistant(userText: String) {
        val key = getGroqApiKey()
        if (key.isNullOrBlank()) {
            speak("Online AI ke liye MT CONTROL app mein apni Groq API key add kijiye.")
            updateNotification("AI key missing — open MT CONTROL settings")
            return
        }
        updateNotification("Thinking online…")
        networkExecutor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12000
                    readTimeout = 20000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $key")
                    setRequestProperty("Content-Type", "application/json")
                }
                val payload = JSONObject()
                    .put("model", "openai/gpt-oss-20b")
                    .put("temperature", 0.5)
                    .put("max_tokens", 350)
                    .put("messages", JSONArray()
                        .put(JSONObject().put("role", "system").put("content",
                            "You are Hey Babu, a concise helpful Hindi-English Hinglish Android voice assistant. Reply naturally in the user's language, in 1-3 short spoken sentences. Do not claim you performed phone actions unless the app confirms it."))
                        .put(JSONObject().put("role", "user").put("content", userText)))
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) throw IllegalStateException("AI request failed ($code)")
                val reply = JSONObject(body).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content").trim()
                handler.post {
                    if (active && reply.isNotBlank()) {
                        speak(reply)
                        updateNotification("Hey Babu: " + reply.take(90))
                    }
                }
            } catch (_: Exception) {
                handler.post {
                    if (active) {
                        speak("Internet ya AI server se connection nahi ho paaya. Dobara boliye.")
                        updateNotification("Online AI connection failed")
                    }
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun getGroqApiKey(): String? {
        val prefs = getSharedPreferences("mt_control_settings", MODE_PRIVATE)
        val encrypted = prefs.getString("groq_api_key_enc", null) ?: return null
        return runCatching {
            val parts = encrypted.split(".")
            require(parts.size == 2)
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val cipherText = Base64.decode(parts[1], Base64.NO_WRAP)
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val secret = store.getKey("mt_control_groq_api_key", null) as SecretKey
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secret, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun openSystemPage(intent: Intent, label: String) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
            speak("$label khol raha hoon.")
            updateNotification("Opening $label")
        } catch (_: Exception) {
            speak("$label kholne ke liye notification se app kholna padega.")
            updateNotification("$label requested — tap to open MT CONTROL")
        }
    }

    private fun updateNotification(text: String) {
        val notification = buildNotification(text)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(text: String): Notification {
        val stopIntent = Intent(this, WakeWordService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this, 503, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("MT CONTROL background listener")
            .setContentText(text)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Stop", stopPending).build())
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "MT CONTROL background voice", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onDestroy() {
        active = false
        listening = false
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        OfflineSpeechEngine.stop()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.mtcontrol.agent.STOP_WAKE_LISTENER"
        const val EXTRA_WAKE_COMMAND = "com.mtcontrol.agent.WAKE_COMMAND"
        private const val CHANNEL_ID = "mt_control_voice_listener"
        private const val NOTIFICATION_ID = 5101
        private const val WAKE_NOTIFICATION_ID = 5102
        @Volatile var isRunning = false
            private set
    }
}
