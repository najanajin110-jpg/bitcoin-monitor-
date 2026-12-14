package ai.nebula2070.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import java.util.Locale
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

class NebulaWakeService : Service(), TextToSpeech.OnInitListener {
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var waitingForCommand = false
    @Volatile private var aiRequestInProgress = false
    private var restarting = false
    private var pendingSpeech: String? = null
    private val conversationHistory = mutableListOf<Pair<String, String>>()

    override fun onCreate() {
        super.onCreate()
        createChannel()
        tts = TextToSpeech(this, this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val openApp = packageManager.getLaunchIntentForPackage(packageName)
        val pending = openApp?.let {
            PendingIntent.getActivity(this, 2070, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val installVoicePending = PendingIntent.getActivity(
            this, 2072, Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("NEBULA در حالت آماده‌باش")
            .setContentText("شنود صوتی فعال است؛ برای توقف از دکمه توقف اعلان استفاده کن.")
            .addAction(
                android.R.drawable.ic_media_pause,
                "توقف شنود",
                PendingIntent.getService(
                    this,
                    2071,
                    Intent(this, NebulaWakeService::class.java).setAction(ACTION_STOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .addAction(android.R.drawable.ic_menu_manage, "نصب/تنظیم صدای فارسی", installVoicePending)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pending)
            .build()
        startForeground(NOTIFICATION_ID, notification)
        startRecognition()
        return START_STICKY
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.forLanguageTag("fa-IR"))
            ttsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
            tts?.setSpeechRate(0.92f)
            if (!ttsReady) {
                pendingSpeech = "برای پاسخ صوتی فارسی، باید صدای فارسی را در تنظیمات تبدیل نوشتار به گفتار گوشی نصب یا فعال کنی."
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    restarting = false
                    restartSoon()
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    restarting = false
                    restartSoon()
                }
            })
            pendingSpeech?.let { val message = it; pendingSpeech = null; speak(message) }
        }
    }

    private fun startRecognition() {
        if (restarting || !SpeechRecognizer.isRecognitionAvailable(this)) return
        restarting = true
        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { restarting = false }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onError(error: Int) { restarting = false; restartSoon() }
                    override fun onResults(results: Bundle?) {
                        restarting = false
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        handleSpeech(text)
                        restartSoon()
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                }
                startListening(speechIntent)
            }
        } catch (_: Exception) {
            restarting = false
            restartSoon()
        }
    }

    private fun handleSpeech(raw: String) {
        val phrase = raw.trim().lowercase(Locale("fa", "IR"))
        if (phrase.isBlank()) return

        // If the wake phrase and the command arrive in one recognition result,
        // do not discard the command after the wake phrase.
        val wakePhrases = listOf("سلام نبولا", "سلام نِبولا", "سلام نِبولا")
        val wake = wakePhrases.firstOrNull { phrase.contains(it) }
        if (wake != null) {
            val command = phrase.substringAfter(wake).trim().trim(',', '،', '.', '!', '؟', ' ')
            if (command.isBlank()) {
                waitingForCommand = true
                speak("بله، گوش می‌دهم. فرمانت را بگو.")
            } else {
                waitingForCommand = false
                if (!executeLocalCommand(command)) {
                    askAiInBackground(command)
                }
            }
            return
        }

        if (waitingForCommand) {
            waitingForCommand = false
            if (!executeLocalCommand(phrase)) {
                askAiInBackground(raw)
            }
        }
    }

    private fun executeLocalCommand(phrase: String): Boolean {
        val target = when {
            phrase.contains("ساعت رو باز کن") || phrase.contains("ساعت را باز کن") || phrase.contains("آلارم") -> "clock"
            phrase.contains("صدای فارسی") || phrase.contains("تنظیم صدای") || phrase.contains("گفتار فارسی") -> "tts_settings"
            phrase.contains("تنظیمات") -> "settings"
            phrase.contains("وای فای") || phrase.contains("وای‌فای") -> "wifi"
            phrase.contains("دوربین") -> "camera"
            phrase.contains("واتساپ") -> "com.whatsapp"
            phrase.contains("تلگرام") -> "org.telegram.messenger"
            phrase.contains("کروم") || phrase.contains("مرورگر") -> "com.android.chrome"
            phrase.contains("یوتیوب") -> "com.google.android.youtube"
            phrase.contains("گالری") || phrase.contains("عکس‌ها") -> "com.sec.android.gallery3d"
            phrase.contains("پیام") -> "messages"
            phrase.contains("تقویم") -> "calendar"
            phrase.contains("نقشه") || phrase.contains("مپ") -> "maps"
            phrase.contains("جیمیل") || phrase.contains("ایمیل") -> "gmail"
            phrase.contains("پلی استور") || phrase.contains("گوگل پلی") -> "play"
            phrase.contains("خانه") || phrase.contains("صفحه اصلی") -> "home"
            phrase.contains("توقف شنود") || phrase.contains("خاموش شو") -> "stop"
            phrase.contains("باز کن") || phrase.contains("اجرا کن") -> {
                val appName = phrase.replace("لطفا", "").replace("رو باز کن", "")
                    .replace("را باز کن", "").replace("باز کن", "")
                    .replace("اجرا کن", "").replace("برنامه", "").trim()
                findInstalledApp(appName) ?: return false
            }
            else -> return false
        }
        if (target == "stop") {
            speak("برای توقف کامل شنود، دکمه توقف را در اعلان نبولا بزن.")
            return true
        }
        try {
            val intent = when (target) {
                "clock" -> Intent("android.intent.action.SHOW_ALARMS")
                "settings" -> Intent(android.provider.Settings.ACTION_SETTINGS)
                "tts_settings" -> Intent(TextToSpeech.Engine.ACTION_TTS_SETTINGS)
                "wifi" -> Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)
                "camera" -> Intent("android.media.action.IMAGE_CAPTURE")
                "messages" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
                "calendar" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
                "maps" -> packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")
                "gmail" -> packageManager.getLaunchIntentForPackage("com.google.android.gm")
                "play" -> packageManager.getLaunchIntentForPackage("com.android.vending")
                "home" -> {
                    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(home)
                    speak("به صفحه اصلی برگشتی.")
                    return true
                }
                else -> packageManager.getLaunchIntentForPackage(target)
                    ?: run {
                        speak("این برنامه روی گوشی نصب نیست.")
                        return true
                    }
            }
            if (intent == null) {
                speak("برنامهٔ موردنظر روی گوشی پیدا نشد.")
                return true
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            speak("برنامه درخواستی را باز کردم.")
        } catch (_: Exception) {
            speak("نتوانستم برنامه درخواستی را باز کنم.")
        }
        return true
    }

    private fun findInstalledApp(spokenName: String): String? {
        if (spokenName.isBlank()) return null
        val normalized = spokenName.replace("ی", "ي").replace("ک", "ك").trim()
        return try {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
            ).firstOrNull { info ->
                val label = info.loadLabel(packageManager).toString()
                    .replace("ی", "ي").replace("ک", "ك")
                label.contains(normalized, ignoreCase = true) ||
                    normalized.contains(label, ignoreCase = true)
            }?.activityInfo?.packageName
        } catch (_: Exception) { null }
    }

    private fun askAiInBackground(userText: String) {
        Thread {
            aiRequestInProgress = true
            restarting = true
            try { recognizer?.cancel() } catch (_: Exception) {}
            var reply = "فرمانت را شنیدم، اما در حال حاضر نتوانستم پاسخ هوشمند دریافت کنم."
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("https://nebula-ai-api.shieldguard-app.workers.dev/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 30000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                val messages = JSONArray()
                    .put(JSONObject().put("role", "system").put("content", "تو نبولا، دستیار فارسی‌زبان هستی. همیشه فارسی روان و طبیعی پاسخ بده، مگر کاربر صریحاً زبان دیگری بخواهد. مثل یک دستیار مکالمه‌ای به پرسش‌ها پاسخ بده، سؤال روشن‌کننده بپرس و زمینه گفت‌وگو را حفظ کن. پاسخ‌ها کوتاه و مفید باشند. اگر فرمانی نیازمند دسترسی یا تأیید گوشی است، صادقانه توضیح بده و ادعا نکن انجام شده است."))
                synchronized(conversationHistory) {
                    conversationHistory.add("user" to userText)
                    conversationHistory.takeLast(12).forEach { (role, content) ->
                        messages.put(JSONObject().put("role", role).put("content", content))
                    }
                }
                connection.outputStream.use {
                    it.write(JSONObject().put("messages", messages).toString().toByteArray(Charsets.UTF_8))
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (code in 200..299) {
                    reply = JSONObject(body).optString("reply", reply)
                    synchronized(conversationHistory) { conversationHistory.add("assistant" to reply) }
                } else {
                    reply = "ارتباط با هوش مصنوعی برقرار نشد. اتصال اینترنت را بررسی کن."
                }
            } catch (_: Exception) {
            } finally {
                connection?.disconnect()
            }
            android.os.Handler(mainLooper).post { aiRequestInProgress = false; speak(reply) }
        }.start()
    }

    private fun speak(message: String) {
        if (!ttsReady) {
            pendingSpeech = message
            return
        }
        // Prevent the microphone recognizer from hearing Nebula's own spoken reply.
        restarting = true
        try { recognizer?.cancel() } catch (_: Exception) {}
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "nebula_wake_reply")
    }

    private fun restartSoon() {
        android.os.Handler(mainLooper).postDelayed({ if (!restarting && !aiRequestInProgress) startRecognition() }, 900)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "NEBULA آماده‌باش صوتی", NotificationManager.IMPORTANCE_LOW))
        }
    }

    override fun onDestroy() {
        recognizer?.destroy()
        recognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "ai.nebula2070.app.STOP_WAKE"
        private const val CHANNEL_ID = "nebula_wake_service"
        private const val NOTIFICATION_ID = 2070
    }
}
