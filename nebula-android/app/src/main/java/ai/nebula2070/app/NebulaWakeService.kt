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
import androidx.core.app.NotificationCompat
import java.util.Locale

class NebulaWakeService : Service(), TextToSpeech.OnInitListener {
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var waitingForCommand = false
    private var restarting = false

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
        if (phrase.contains("سلام نبولا") || phrase.contains("سلام نِبولا")) {
            waitingForCommand = true
            speak("بله، گوش می‌دهم. فرمانت را بگو.")
            return
        }
        if (waitingForCommand) {
            waitingForCommand = false
            val answer = when {
                phrase.contains("ساعت") -> "برای دیدن ساعت، برنامه ساعت گوشی را باز کن."
                phrase.contains("توقف") || phrase.contains("خاموش") -> "برای خاموش کردن حالت آماده‌باش، اعلان نبولا را متوقف کن."
                phrase.contains("سلام") -> "سلام. من آماده‌ام."
                else -> "فرمانت را شنیدم: $raw. برای اجرای این فرمان، برنامه نبولا را باز کن."
            }
            speak(answer)
        }
    }

    private fun speak(message: String) {
        if (ttsReady) tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "nebula_wake_reply")
    }

    private fun restartSoon() {
        android.os.Handler(mainLooper).postDelayed({ if (!restarting) startRecognition() }, 900)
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
