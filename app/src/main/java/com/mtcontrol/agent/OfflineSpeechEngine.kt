package com.mtcontrol.agent

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipInputStream

/**
 * On-device Vosk speech recognition.
 * Model files are downloaded once with the user's consent, then used offline.
 */
object OfflineSpeechEngine {
    private data class ModelSpec(val archive: String, val folder: String, val url: String)
    private val specs = mapOf(
        "hi" to ModelSpec(
            "vosk-model-small-hi-0.22.zip",
            "vosk-model-small-hi-0.22",
            "https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip"
        ),
        "en" to ModelSpec(
            "vosk-model-small-en-in-0.4.zip",
            "vosk-model-small-en-in-0.4",
            "https://alphacephei.com/vosk/models/vosk-model-small-en-in-0.4.zip"
        )
    )
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var model: Model? = null
    @Volatile private var loadedLanguage: String? = null
    @Volatile private var speechService: SpeechService? = null
    @Volatile var isListening: Boolean = false
        private set

    fun isModelInstalled(context: Context, language: String): Boolean {
        val spec = specs[language] ?: return false
        return File(context.filesDir, "vosk-models/${spec.folder}/am/final.mdl").isFile
    }

    fun stop() {
        isListening = false
        runCatching { speechService?.stop() }
        runCatching { speechService?.shutdown() }
        speechService = null
    }

    fun listen(
        context: Context,
        language: String,
        onStatus: (String) -> Unit,
        onReady: () -> Unit,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val appContext = context.applicationContext
        val spec = specs[language] ?: run {
            main.post { onError("Selected offline speech language is not supported.") }
            return
        }
        stop()
        executor.execute {
            try {
                val modelsRoot = File(appContext.filesDir, "vosk-models").apply { mkdirs() }
                val modelDir = File(modelsRoot, spec.folder)
                if (!File(modelDir, "am/final.mdl").isFile) {
                    main.post { onStatus("Downloading offline ${if (language == "hi") "Hindi" else "English"} speech model…") }
                    val archive = File(modelsRoot, spec.archive)
                    download(spec.url, archive) { percent ->
                        main.post { onStatus("Downloading offline speech model: $percent%") }
                    }
                    val staging = File(modelsRoot, spec.folder + ".extracting")
                    if (staging.exists()) staging.deleteRecursively()
                    staging.mkdirs()
                    unzipSafely(archive, staging)
                    val extracted = File(staging, spec.folder)
                    if (!File(extracted, "am/final.mdl").isFile) {
                        val nested = staging.walkTopDown().firstOrNull { it.isDirectory && File(it, "am/final.mdl").isFile }
                            ?: throw IllegalStateException("Downloaded speech model is incomplete.")
                        if (modelDir.exists()) modelDir.deleteRecursively()
                        if (!nested.renameTo(modelDir)) throw IllegalStateException("Could not install offline speech model.")
                    } else {
                        if (modelDir.exists()) modelDir.deleteRecursively()
                        if (!extracted.renameTo(modelDir)) throw IllegalStateException("Could not install offline speech model.")
                    }
                    staging.deleteRecursively()
                    archive.delete()
                }
                val activeModel = if (loadedLanguage == language && model != null) {
                    model!!
                } else {
                    model?.close()
                    Model(modelDir.absolutePath).also {
                        model = it
                        loadedLanguage = language
                    }
                }
                val recognizer = Recognizer(activeModel, 16000.0f)
                val service = SpeechService(recognizer, 16000.0f)
                speechService = service
                val finished = AtomicBoolean(false)
                fun finishUtterance(text: String) {
                    if (!finished.compareAndSet(false, true)) return
                    isListening = false
                    if (speechService === service) speechService = null
                    runCatching { service.stop() }
                    runCatching { service.shutdown() }
                    if (text.isNotBlank()) main.post { onFinal(text) }
                    else main.post { onError("Awaaz samajh nahi aayi. Dobara boliye.") }
                }
                main.post {
                    onStatus("OFFLINE ${if (language == "hi") "HINDI" else "ENGLISH"} LISTENING")
                    onReady()
                }
                isListening = true
                service.startListening(object : RecognitionListener {
                    override fun onPartialResult(hypothesis: String?) {
                        val text = parseText(hypothesis)
                        if (text.isNotBlank()) main.post { onPartial(text) }
                    }

                    override fun onResult(hypothesis: String?) {
                        val text = parseText(hypothesis)
                        if (text.isNotBlank()) finishUtterance(text)
                    }

                    override fun onFinalResult(hypothesis: String?) {
                        finishUtterance(parseText(hypothesis))
                    }

                    override fun onError(exception: Exception?) {
                        if (finished.compareAndSet(false, true)) {
                            isListening = false
                            if (speechService === service) speechService = null
                            runCatching { service.shutdown() }
                            main.post { onError(exception?.message ?: "Offline speech recognition error.") }
                        }
                    }

                    override fun onTimeout() {
                        if (finished.compareAndSet(false, true)) {
                            isListening = false
                            if (speechService === service) speechService = null
                            runCatching { service.shutdown() }
                            main.post { onError("Listening timed out. Tap the microphone and try again.") }
                        }
                    }
                })
            } catch (e: Exception) {
                isListening = false
                main.post { onError(e.message ?: "Could not start offline speech recognition.") }
            }
        }
    }

    private fun parseText(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return runCatching { JSONObject(raw).optString("text", "") }.getOrDefault(raw).trim()
    }

    private fun download(url: String, destination: File, progress: (Int) -> Unit) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 60000
            instanceFollowRedirects = true
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("Speech model download failed: HTTP $code")
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var count: Long = 0
                    var lastPercent = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        count += read
                        if (total > 0) {
                            val percent = ((count * 100) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                progress(percent)
                            }
                        }
                    }
                    output.fd.sync()
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun unzipSafely(zipFile: File, destination: File) {
        val root = destination.canonicalPath + File.separator
        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val output = File(destination, entry.name)
                val canonical = output.canonicalPath
                if (!canonical.startsWith(root)) throw SecurityException("Invalid model archive path.")
                if (entry.isDirectory) {
                    output.mkdirs()
                } else {
                    output.parentFile?.mkdirs()
                    FileOutputStream(output).use { stream -> zip.copyTo(stream) }
                }
                zip.closeEntry()
            }
        }
    }
}
