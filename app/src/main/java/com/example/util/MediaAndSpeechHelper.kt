package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.R
import com.example.data.FlashcardItem
import com.example.data.StudyLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

object BitmapUtils {
    fun decodeAndScaleFromUri(context: Context, uri: Uri, maxDimension: Int = 1440): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            var sampleSize = 1
            val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            while (maxSide / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            scaleBitmap(decoded, maxDimension)
        } catch (e: Exception) {
            Log.e("BitmapUtils", "Failed to decode URI bitmap", e)
            null
        }
    }

    fun scaleBitmap(bitmap: Bitmap, maxDimension: Int = 1440): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = width.toFloat() / height.toFloat()
        val targetW: Int
        val targetH: Int
        if (width > height) {
            targetW = maxDimension
            targetH = (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            targetH = maxDimension
            targetW = (maxDimension * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    fun toThumbnailBase64(bitmap: Bitmap): String? {
        return try {
            val thumb = scaleBitmap(bitmap, 480)
            val out = ByteArrayOutputStream()
            thumb.compress(Bitmap.CompressFormat.JPEG, 70, out)
            val bytes = out.toByteArray()
            if (bytes.size > 220_000) return null
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun fromBase64(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun createTempCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera_images").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }
}

object FlashcardJsonCodec {
    fun encode(cards: List<FlashcardItem>): String {
        val arr = JSONArray()
        cards.forEach { card ->
            arr.put(
                JSONObject().apply {
                    put("front", card.front)
                    put("back", card.back)
                    put("hint", card.hint)
                }
            )
        }
        return arr.toString()
    }

    fun decode(json: String?): List<FlashcardItem> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val front = obj.optString("front", "")
                val back = obj.optString("back", "")
                if (front.isBlank() || back.isBlank()) null
                else FlashcardItem(front, back, obj.optString("hint", ""))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

class StudyTtsController(context: Context) {
    private var tts: TextToSpeech? = null
    private var isReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            isReady = (status == TextToSpeech.SUCCESS)
        }
    }

    fun speak(text: String, language: StudyLanguage) {
        if (!isReady || text.isBlank()) return
        val locale = when (language) {
            StudyLanguage.Hindi -> Locale.forLanguageTag("hi-IN")
            StudyLanguage.Urdu -> Locale.forLanguageTag("ur-PK")
            StudyLanguage.Hinglish -> Locale.forLanguageTag("en-IN")
            StudyLanguage.English -> Locale.US
        }
        tts?.language = locale
        tts?.speak(text.take(3800), TextToSpeech.QUEUE_FLUSH, null, "studyguru_tts")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}

class VoiceDoubtListener(
    private val context: Context,
    private val onResult: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null

    fun startListening(language: StudyLanguage) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Voice recognition is unavailable on this device. Please type your doubt.")
            return
        }
        stop()
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onListeningChanged(true)
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                onListeningChanged(false)
            }
            override fun onError(error: Int) {
                onListeningChanged(false)
                onError("Could not hear clearly (code $error). Try again or type your question.")
            }
            override fun onResults(results: Bundle?) {
                onListeningChanged(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) onResult(spoken)
                else onError("No speech detected.")
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask your StudyGuru teacher...")
        }
        sr.startListening(intent)
    }

    fun stop() {
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
        onListeningChanged(false)
    }
}

object StudyReminderNotifier {
    private const val CHANNEL_ID = "studyguru_reminders"

    fun showReminderConfirmation(context: Context, title: String, subject: String, scheduleText: String) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Study Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Timetable and exam revision reminders"
                }
                nm.createNotificationChannel(channel)
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Study Reminder Set: $subject")
                .setContentText("$title ($scheduleText)")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            nm.notify(title.hashCode(), notification)
        } catch (e: Exception) {
            Log.w("StudyReminder", "Notification skipped: ${e.message}")
        }
    }
}

data class InstalledApkInfo(
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val isDebugBuild: Boolean,
    val sizeBytes: Long,
    val sizeMbText: String,
    val defaultFileName: String
)

object ApkExportHelper {
    fun getInstalledApkInfo(context: Context): InstalledApkInfo {
        val sourcePath = context.applicationInfo?.sourceDir
        val sizeBytes = sourcePath?.let { File(it).takeIf(File::exists)?.length() } ?: 0L
        val sizeMb = sizeBytes / (1024.0 * 1024.0)
        val sizeMbText = if (sizeBytes > 0L) String.format(Locale.US, "%.1f MB", sizeMb) else "Unknown size"
        val buildVariant = if (BuildConfig.DEBUG) "debug" else "release"
        val fileName = "StudyGuru-v${BuildConfig.VERSION_NAME}-$buildVariant.apk"
        return InstalledApkInfo(
            packageName = BuildConfig.APPLICATION_ID,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            isDebugBuild = BuildConfig.DEBUG,
            sizeBytes = sizeBytes,
            sizeMbText = sizeMbText,
            defaultFileName = fileName
        )
    }

    suspend fun exportInstalledApkToUri(context: Context, destinationUri: Uri): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sourcePath = context.applicationInfo?.sourceDir
                    ?: error("Installed APK path is unavailable.")
                val sourceFile = File(sourcePath)
                if (!sourceFile.exists() || !sourceFile.canRead()) {
                    error("Cannot read installed APK package on this device.")
                }
                val bytesCopied = context.contentResolver.openOutputStream(destinationUri)?.use { output ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                } ?: error("Could not open destination file for writing.")
                bytesCopied
            }
        }

    suspend fun prepareApkShareUri(context: Context): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sourcePath = context.applicationInfo?.sourceDir
                    ?: error("Installed APK path is unavailable.")
                val sourceFile = File(sourcePath)
                if (!sourceFile.exists() || !sourceFile.canRead()) {
                    error("Cannot read installed APK package on this device.")
                }
                val info = getInstalledApkInfo(context)
                val exportDir = File(context.cacheDir, "apk_exports").apply { mkdirs() }
                exportDir.listFiles()?.forEach { old ->
                    if (old.isFile && old.name != info.defaultFileName) {
                        old.delete()
                    }
                }
                val outFile = File(exportDir, info.defaultFileName)
                sourceFile.inputStream().use { input ->
                    outFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                }
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
            }
        }
}

