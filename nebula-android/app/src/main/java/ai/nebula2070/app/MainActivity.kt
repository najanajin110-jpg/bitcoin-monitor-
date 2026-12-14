package ai.nebula2070.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Telephony
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.json.JSONArray
import java.util.Locale
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

private val bg = Color(0xFF080D22)
private val panel = Color(0xFF151E3E)
private val cyan = Color(0xFF62EFFF)
private val violet = Color(0xFF9B80FF)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var heard by mutableStateOf("")
    private var speechResult by mutableStateOf("")
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingDialName: String? = null
    private var pendingCallNumber: String? = null
    private var pendingCallName: String? = null
    private var wakeEnabled by mutableStateOf(false)
    private val wakeMicPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startWakeService() else heard = "برای حالت آماده‌باش صوتی، مجوز میکروفون لازم است."
    }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        requestWakeMicrophone()
    }
    private val callPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val number = pendingCallNumber
        val name = pendingCallName
        pendingCallNumber = null
        pendingCallName = null
        if (ok && !number.isNullOrBlank()) placeCallNow(number, name.orEmpty())
        else if (!ok) heard = "برای تماس مستقیم باید مجوز تماس را در گوشی تأیید کنی."
    }
    private val smsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) readLatestSms() else heard = "برای خواندن پیامک‌ها باید اجازه دسترسی به پیامک‌ها را بدهی."
    }
    private val contactsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val name = pendingDialName
        pendingDialName = null
        if (ok && !name.isNullOrBlank()) dialContact(name)
        else if (!ok) heard = "برای پیدا کردن شماره مخاطب، اجازه دسترسی به مخاطبین لازم است."
    }
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startListening()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val prefs = getSharedPreferences("nebula_data", MODE_PRIVATE)
        setContent {
            NebulaApp(
                initialNotes = prefs.getString("notes", "") ?: "",
                initialReminders = prefs.getString("reminders", "") ?: "",
                heard = heard,
                speechResult = speechResult,
                onListen = { requestMic() },
                onSpeak = { say(it) },
                onExternal = { action -> openExternal(action) },
                onAiChat = { history, callback -> askAi(history, callback) },
                onSave = { notes, reminders ->
                    prefs.edit().putString("notes", notes).putString("reminders", reminders).apply()
                },
                wakeEnabled = wakeEnabled,
                onWakeToggle = { enabled -> if (enabled) requestWakePermissions() else stopWakeService() }
            )
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            val result = engine.setLanguage(Locale.forLanguageTag("fa-IR"))
            ttsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
            if (ttsReady) {
                engine.setSpeechRate(0.92f)
                engine.setPitch(1.0f)
            } else heard = "صدای فارسی روی گوشی نصب نیست. از تنظیمات تبدیل نوشتار به گفتار، صدای فارسی را نصب کن."
        } else {
            ttsReady = false
            heard = "موتور تبدیل متن به گفتار در دسترس نیست."
        }
    }

    private fun say(text: String) {
        val engine = tts ?: return
        if (!ttsReady) {
            heard = "برای شنیدن پاسخ فارسی، صدای فارسی را در تنظیمات گوشی نصب کن."
            return
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nebula_reply")
    }

    private fun dialContact(name: String) {
        try {
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(name))
            val number = contentResolver.query(uri, arrayOf(ContactsContract.Contacts._ID), null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) null else {
                    val id = cursor.getString(0)
                    contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                        "contact_id = ?", arrayOf(id), null
                    )?.use { phones -> if (phones.moveToFirst()) phones.getString(0) else null }
                }
            }
            if (number.isNullOrBlank()) {
                heard = "مخاطبی با این نام یا شماره ثبت‌شده پیدا نکردم: $name"
                return
            }
            requestDirectCall(number, name)
        } catch (_: Exception) { heard = "نتوانستم شماره مخاطب را باز کنم." }
    }

    private fun requestDirectCall(number: String, name: String) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            placeCallNow(number, name)
        } else {
            pendingCallNumber = number
            pendingCallName = name
            callPermission.launch(Manifest.permission.CALL_PHONE)
        }
    }

    private fun placeCallNow(number: String, name: String) {
        try {
            val intent = Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null))
            startActivity(intent)
            heard = "در حال برقراری تماس با $name هستم."
        } catch (_: SecurityException) {
            heard = "مجوز تماس مستقیم فعال نیست. از تنظیمات برنامه، اجازه تماس را بده."
        } catch (_: Exception) {
            heard = "برقراری تماس با $name ممکن نشد."
        }
    }

    private fun requestSmsRead() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED) readLatestSms()
        else smsPermission.launch(Manifest.permission.READ_SMS)
    }

    private fun readLatestSms() {
        try {
            val rows = mutableListOf<Pair<String, String>>()
            contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI, arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY), null, null, Telephony.Sms.DATE + " DESC")?.use { cursor ->
                val ai = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bi = cursor.getColumnIndex(Telephony.Sms.BODY)
                while (cursor.moveToNext() && rows.size < 3) {
                    val sender = if (ai >= 0) cursor.getString(ai).orEmpty() else ""
                    val body = if (bi >= 0) cursor.getString(bi).orEmpty() else ""
                    if (body.isNotBlank()) rows.add(sender to body)
                }
            }
            if (rows.isEmpty()) { heard = "پیامکی در صندوق ورودی پیدا نکردم."; say(heard) }
            else {
                val spoken = rows.mapIndexed { i, row -> "پیام " + (i + 1) + " از " + row.first.ifBlank { "فرستنده ناشناس" } + ": " + row.second }.joinToString(". ")
                heard = "در حال خواندن " + rows.size + " پیامک آخر صندوق ورودی."
                say(spoken)
            }
        } catch (_: Exception) { heard = "خواندن پیامک‌ها انجام نشد یا مجوز داده نشد."; say(heard) }
    }
    private fun requestContactDial(name: String) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) dialContact(name)
        else {
            pendingDialName = name
            contactsPermission.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    private fun requestWakePermissions() {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else requestWakeMicrophone()
    }

    private fun requestWakeMicrophone() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startWakeService()
        } else wakeMicPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun startWakeService() {
        try {
            val intent = Intent(this, NebulaWakeService::class.java)
            androidx.core.content.ContextCompat.startForegroundService(this, intent)
            wakeEnabled = true
            heard = "حالت آماده‌باش صوتی فعال شد. عبارت سلام نبولا را بگو."
        } catch (_: Exception) {
            wakeEnabled = false
            heard = "فعال‌سازی حالت آماده‌باش ممکن نشد."
        }
    }

    private fun stopWakeService() {
        stopService(Intent(this, NebulaWakeService::class.java))
        wakeEnabled = false
        heard = "حالت آماده‌باش صوتی خاموش شد."
    }

    private fun requestMic() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startListening()
        } else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "با نبولا صحبت کنید")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try { @Suppress("DEPRECATION") startActivityForResult(intent, 2070) }
        catch (_: Exception) { heard = "سرویس تشخیص گفتار در دسترس نیست." }
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 2070 && resultCode == RESULT_OK) {
            speechResult = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        }
    }


    private fun askAi(history: List<Pair<String, String>>, callback: (String) -> Unit) {
        Thread {
            var answer = "ارتباط با دستیار هوشمند برقرار نشد. اینترنت را بررسی کن و دوباره تلاش کن."
            var connection: HttpURLConnection? = null
            try {
                connection = URL("https://nebula-ai-api.shieldguard-app.workers.dev/chat").openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.connectTimeout = 20000
                connection.readTimeout = 45000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                val messages = JSONArray()
                messages.put(JSONObject().put("role", "system").put("content",
                    "تو نبولا، دستیار هوشمند فارسی‌زبان هستی. همیشه فقط به زبان فارسی روان پاسخ بده، مگر کاربر صریحاً زبان دیگری بخواهد. پاسخ‌ها طبیعی، مکالمه‌ای، روشن و کوتاه باشند. اگر درباره اجرای فرمان گوشی پرسیده شد، هرگز ادعا نکن کاری انجام شده مگر برنامه واقعاً آن را اجرا کرده باشد."))
                history.takeLast(12).forEach { (role, content) ->
                    messages.put(JSONObject().put("role", role).put("content", content))
                }
                val payload = JSONObject().put("messages", messages).toString()
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val response = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(response)
                answer = if (code in 200..299) json.optString("reply", answer)
                         else "سرویس هوش مصنوعی خطا داد: " + json.optString("detail", "خطای ارتباط")
            } catch (_: Exception) {
            } finally {
                connection?.disconnect()
            }
            runOnUiThread { callback(answer) }
        }.start()
    }

    private fun openExternal(action: String): String {
        return try {
            if (action.startsWith("dial:")) {
                requestContactDial(action.removePrefix("dial:").trim())
                return "در حال پیدا کردن مخاطب..."
            }
            if (action == "sms_read") {
                requestSmsRead()
                return "برای خواندن پیامک‌ها بررسی دسترسی می‌کنم."
            }
            if (action.startsWith("app:")) {
                val query = action.removePrefix("app:").trim().lowercase(Locale.ROOT)
                val aliases = mapOf(
                    "whatsapp" to listOf("com.whatsapp"),
                    "telegram" to listOf("org.telegram.messenger", "org.thunderdog.challegram"),
                    "chrome" to listOf("com.android.chrome"),
                    "youtube" to listOf("com.google.android.youtube"),
                    "maps" to listOf("com.google.android.apps.maps"),
                    "gmail" to listOf("com.google.android.gm"),
                    "play" to listOf("com.android.vending"),
                    "camera" to listOf("com.sec.android.app.camera", "com.android.camera2"),
                    "gallery" to listOf("com.sec.android.gallery3d", "com.google.android.apps.photos")
                )
                val packages = aliases[query].orEmpty()
                val knownIntent = packages.firstNotNullOfOrNull { packageName ->
                    packageManager.getLaunchIntentForPackage(packageName)
                }
                val labelIntent = if (knownIntent == null) {
                    packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                        .firstOrNull { packageManager.getApplicationLabel(it).toString().lowercase(Locale.ROOT).contains(query) }
                        ?.let { packageManager.getLaunchIntentForPackage(it.packageName) }
                } else null
                val launch = knownIntent ?: labelIntent ?: return "این برنامه نصب نیست یا امکان بازکردنش وجود ندارد."
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
                return "برنامه درخواستی را باز کردم."
            }
            val intent = when (action) {
                "messages" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
                "calendar" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
                "clock" -> Intent("android.intent.action.SHOW_ALARMS")
                "settings" -> Intent(android.provider.Settings.ACTION_SETTINGS)
                "wifi" -> Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)
                "camera" -> Intent("android.media.action.IMAGE_CAPTURE")
                "dial" -> Intent(Intent.ACTION_DIAL)
                "search" -> Intent(Intent.ACTION_WEB_SEARCH)
                else -> return "این فرمان در نسخه فعلی پشتیبانی نمی‌شود."
            }
            startActivity(intent)
            "در حال باز کردن برنامه مربوطه هستم."
        } catch (_: Exception) { "برنامه موردنظر روی دستگاه پیدا نشد." }
    }

    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}

@Composable
private fun NebulaApp(
    initialNotes: String,
    initialReminders: String,
    heard: String,
    speechResult: String,
    onListen: () -> Unit,
    onSpeak: (String) -> Unit,
    onExternal: (String) -> String,
    onAiChat: (List<Pair<String, String>>, (String) -> Unit) -> Unit,
    onSave: (String, String) -> Unit,
    wakeEnabled: Boolean,
    onWakeToggle: (Boolean) -> Unit
) {
    var page by remember { mutableStateOf("خانه") }
    var notes by remember { mutableStateOf(if (initialNotes.isBlank()) emptyList() else initialNotes.split("\n").filter { it.isNotBlank() }) }
    var reminders by remember { mutableStateOf(if (initialReminders.isBlank()) emptyList() else initialReminders.split("\n").filter { it.isNotBlank() }) }
    var noteInput by remember { mutableStateOf("") }
    var reminderInput by remember { mutableStateOf("") }
    var chatInput by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf("نبولا: سلام! می‌توانم فرمان‌های داخل برنامه و چند قابلیت گوشی را اجرا کنم.")) }
    var status by remember { mutableStateOf("آماده‌ام") }
    var showAddReminder by remember { mutableStateOf(false) }
    var showAddNote by remember { mutableStateOf(false) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var notificationsEnabled by remember { mutableStateOf(true) }
    var compactMode by remember { mutableStateOf(false) }
    var calcInput by remember { mutableStateOf("") }
    var calcResult by remember { mutableStateOf("") }

    fun persist() = onSave(notes.joinToString("\n"), reminders.joinToString("\n"))

    fun respond(raw: String) {
        val q = raw.trim()
        if (q.isBlank()) return
        messages = messages + "شما: " + q
        val s = q.lowercase(Locale("fa", "IR"))
        var answer = when {
            s.contains("سلام") || s.contains("درود") -> "سلام! صدایت را می‌شنوم. چه کاری برایت انجام بدهم؟"
            s.contains("ساعت") -> "برای دیدن ساعت دقیق دستگاه، برنامه ساعت را باز می‌کنم."
            s.contains("تقویم") -> { page = "تقویم"; "بخش تقویم را باز کردم." }
            s.contains("یادداشت") -> { page = "یادداشت"; "بخش یادداشت‌ها باز شد. می‌توانی یادداشت تازه ذخیره کنی." }
            s.contains("تنظیمات") -> { page = "تنظیمات"; "تنظیمات نبولا باز شد." }
            s.contains("ابزار") -> { page = "ابزارها"; "ابزارهای هوشمند را باز کردم." }
            s.contains("خانه") -> { page = "خانه"; "به صفحه خانه برگشتی." }
            s.contains("دستیار") -> { page = "دستیار"; "اینجا هستم. بگو چه کاری انجام بدهم." }
            s.contains("یادآور") && (s.contains("جدید") || s.contains("بساز") || s.contains("ثبت")) -> {
                page = "تقویم"; showAddReminder = true; "فرم یادآور جدید را باز کردم. عنوان و زمانش را وارد کن."
            }
            s.contains("ماشین حساب") || s.contains("حساب") -> { page = "ابزارها"; "ماشین‌حساب را باز کردم. عبارت ریاضی را وارد کن." }
            s.contains("واتساپ") -> onExternal("app:whatsapp")
            s.contains("تلگرام") -> onExternal("app:telegram")
            s.contains("کروم") || s.contains("مرورگر") -> onExternal("app:chrome")
            s.contains("یوتیوب") -> onExternal("app:youtube")
            s.contains("نقشه") || s.contains("گوگل مپ") -> onExternal("app:maps")
            s.contains("جیمیل") || s.contains("ایمیل") -> onExternal("app:gmail")
            s.contains("پلی استور") || s.contains("گوگل پلی") -> onExternal("app:play")
            s.contains("گالری") || s.contains("عکس‌ها") -> onExternal("app:gallery")
            s.contains("وای فای") || s.contains("وای‌فای") -> onExternal("wifi")
            s.contains("دوربین") -> onExternal("camera")
            (s.contains("تماس") || s.contains("زنگ")) && (s.contains("با ") || s.contains("به ")) -> {
                val name = q.substringAfter("با ", q.substringAfter("به ", "")).trim()
                    .removePrefix("آقای ").removePrefix("خانم ")
                    .replace(Regex("\\s*(تماس بگیر|تماس بزن|زنگ بزن).*?$"), "")
                    .replace(Regex("[؟?.،!]+$"), "").trim()
                if (name.isBlank()) "نام مخاطب را متوجه نشدم."
                else onExternal("dial:$name")
            }
            (s.contains("پیامک") || s.contains("اس ام اس") || s.contains("sms")) &&
                (s.contains("بخون") || s.contains("بخوان") || s.contains("بلند") || s.contains("آخرین")) -> onExternal("sms_read")
            s.contains("پیامک") || s.contains("اس ام اس") || s.contains("sms") -> onExternal("messages")
            s.contains("تماس") || s.contains("شماره گیری") -> onExternal("dial")
            s.contains("جستجو") || s.contains("گوگل") -> onExternal("search")
            s.contains("تقویم گوشی") -> onExternal("calendar")
            s.contains("تنظیمات گوشی") -> onExternal("settings")
            s.contains("باز کن") && s.contains("ساعت") -> onExternal("clock")
            else -> ""
        }
        if (answer == "برای دیدن ساعت دقیق دستگاه، برنامه ساعت را باز می‌کنم.") answer = onExternal("clock")
        if (answer.isBlank()) {
            val history = messages.takeLast(12).mapNotNull { line ->
                when {
                    line.startsWith("شما: ") -> "user" to line.removePrefix("شما: ")
                    line.startsWith("نبولا: ") -> "assistant" to line.removePrefix("نبولا: ")
                    else -> null
                }
            }
            status = "در حال دریافت پاسخ هوشمند..."
            onAiChat(history) { reply ->
                messages = messages + "نبولا: " + reply
                status = reply
                if (voiceEnabled) onSpeak(reply)
            }
            return
        }
        messages = messages + "نبولا: " + answer
        status = answer
        if (voiceEnabled) onSpeak(answer)
    }

    LaunchedEffect(speechResult) {
        if (speechResult.isNotBlank()) {
            chatInput = speechResult
            respond(speechResult)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = cyan, secondary = violet, background = bg)) {
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF121D40), bg, Color(0xFF1B1037))))) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 15.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("NEBULA", color = cyan, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                    Text("AI SYSTEM • 2070", color = Color.LightGray, fontSize = 10.sp)
                }
                Text("● ONLINE", color = cyan, fontSize = 11.sp)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (page) {
                    "خانه" -> Home { page = it }
                    "دستیار" -> Assistant(messages, chatInput, { chatInput = it }, { respond(chatInput); chatInput = "" }, onListen, status)
                    "ابزارها" -> Tools(
                        calcInput, { calcInput = it }, calcResult,
                        { key -> calcInput = when (key) { "C" -> ""; "⌫" -> calcInput.dropLast(1); "=" -> calcInput; else -> calcInput + key } },
                        { calcResult = try { CalculatorEngine.evaluate(calcInput).toString().removeSuffix(".0") } catch (e: Exception) { e.message ?: "عبارت نامعتبر است" } },
                        { page = "تقویم" }, { page = "یادداشت" }, { onExternal("search") }
                    )
                    "تقویم" -> Reminders(reminders, { showAddReminder = true }, { item -> reminders = reminders - item; persist() })
                    "یادداشت" -> Notes(notes, { showAddNote = true }, { item -> notes = notes - item; persist() })
                    else -> SettingsPage(
                        voiceEnabled, { voiceEnabled = it }, notificationsEnabled, { notificationsEnabled = it },
                        compactMode, { compactMode = it }, { onSpeak("آزمایش صدای نبولا. اگر صدا را می‌شنوی، خروجی صوتی فعال است.") },
                        wakeEnabled, onWakeToggle
                    )
                }
            }
            Row(Modifier.fillMaxWidth().background(Color(0xDD0A1029)).padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("خانه", "دستیار", "ابزارها", "تقویم", "یادداشت", "تنظیمات").forEach { tab ->
                    Column(Modifier.clickable { page = tab }.padding(horizontal = 5.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(when(tab) { "خانه" -> Icons.Default.Home; "دستیار" -> Icons.Default.AutoAwesome; "ابزارها" -> Icons.Default.GridView; "تقویم" -> Icons.Default.CalendarMonth; "یادداشت" -> Icons.Default.Notes; else -> Icons.Default.Settings }, null, tint = if (page == tab) cyan else Color.Gray)
                        Text(tab, color = if (page == tab) cyan else Color.Gray, fontSize = 9.sp)
                    }
                }
            }
        }
    }

    if (showAddNote) AlertDialog(
        onDismissRequest = { showAddNote = false },
        title = { Text("یادداشت جدید") },
        text = { OutlinedTextField(noteInput, { noteInput = it }, label = { Text("متن یادداشت") }) },
        confirmButton = { TextButton(onClick = { if (noteInput.isNotBlank()) { notes = notes + noteInput.trim(); persist(); noteInput = "" }; showAddNote = false }) { Text("ذخیره") } },
        dismissButton = { TextButton(onClick = { showAddNote = false }) { Text("انصراف") } }
    )
    if (showAddReminder) AlertDialog(
        onDismissRequest = { showAddReminder = false },
        title = { Text("یادآور جدید") },
        text = { OutlinedTextField(reminderInput, { reminderInput = it }, label = { Text("عنوان یادآور") }) },
        confirmButton = { TextButton(onClick = { if (reminderInput.isNotBlank()) { reminders = reminders + reminderInput.trim(); persist(); reminderInput = "" }; showAddReminder = false }) { Text("ثبت") } },
        dismissButton = { TextButton(onClick = { showAddReminder = false }) { Text("انصراف") } }
    )
}

@Composable
private fun Home(open: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        item {
            Text("خوش آمدید", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("سیستم هوشمند شما آماده است", color = Color.LightGray)
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth().height(180.dp).background(Brush.linearGradient(listOf(Color(0xFF16416F), Color(0xFF4A2879), Color(0xFF101A3B))), RoundedCornerShape(28.dp)), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(108.dp).background(Brush.radialGradient(listOf(cyan, violet, panel)), CircleShape), Alignment.Center) { Text("✦", color = Color.White, fontSize = 56.sp) }
                    Text("NEBULA CORE", color = cyan, letterSpacing = 3.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Tile("وضعیت", "آماده", Modifier.weight(1f)); Tile("دستیار", "فعال", Modifier.weight(1f)) }
            Text("دسترسی سریع", color = Color.White, fontSize = 19.sp, modifier = Modifier.padding(vertical = 16.dp))
        }
        item {
            listOf("دستیار", "ابزارها", "تقویم", "یادداشت", "تنظیمات").chunked(2).forEach { group ->
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(bottom = 9.dp)) {
                    group.forEach { label -> Box(Modifier.weight(1f).height(72.dp).background(panel, RoundedCornerShape(17.dp)).clickable { open(label) }, Alignment.Center) { Text(label, color = cyan) } }
                    if (group.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Tile(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(panel, RoundedCornerShape(17.dp)).padding(14.dp)) { Text(title, color = Color.LightGray, fontSize = 12.sp); Text(value, color = cyan, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Assistant(messages: List<String>, input: String, onInput: (String) -> Unit, send: () -> Unit, listen: () -> Unit, status: String) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("گفت‌وگو با NEBULA", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(status, color = cyan, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = true) {
            items(messages.reversed()) { line ->
                Text(line, color = if (line.startsWith("نبولا:")) cyan else Color.White,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).background(panel, RoundedCornerShape(14.dp)).padding(13.dp))
            }
        }
        OutlinedTextField(input, onInput, Modifier.fillMaxWidth(), label = { Text("پیام یا فرمانت را بنویس") }, maxLines = 3)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = listen, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Mic, null); Text(" صحبت") }
            Button(onClick = send, modifier = Modifier.weight(1f), enabled = input.isNotBlank()) { Icon(Icons.Default.Send, null); Text(" ارسال") }
        }
    }
}

@Composable
private fun Tools(calc: String, onCalc: (String) -> Unit, result: String, onKey: (String) -> Unit, calculate: () -> Unit, reminders: () -> Unit, notes: () -> Unit, search: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(20.dp)) {
        item {
            Text("ابزارهای هوشمند", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Text("ماشین حساب", color = cyan, fontSize = 18.sp)
            OutlinedTextField(calc, onCalc, Modifier.fillMaxWidth(), label = { Text("عبارت ریاضی؛ مانند (125+35)×2") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            val keys = listOf("7","8","9","÷","4","5","6","×","1","2","3","−","0",".","(",")","+","⌫","C","=")
            Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                keys.chunked(4).forEach { rowKeys ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        rowKeys.forEach { key ->
                            Button(onClick = { if (key == "=") calculate() else onKey(when(key) { "×" -> "*"; "÷" -> "/"; "−" -> "-"; else -> key }) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if (key in listOf("=","C")) cyan else panel, contentColor = if (key in listOf("=","C")) bg else Color.White)) { Text(key, fontSize = 18.sp) }
                        }
                        repeat(4-rowKeys.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            if (result.isNotBlank()) Text("نتیجه: " + result, color = cyan, fontSize = 20.sp, modifier = Modifier.padding(8.dp))
            Spacer(Modifier.height(14.dp))
        }
        items(listOf("یادآورها", "یادداشت‌ها", "جست‌وجوی وب")) { label ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).background(panel, RoundedCornerShape(14.dp)).clickable {
                when (label) { "یادآورها" -> reminders(); "یادداشت‌ها" -> notes(); else -> search() }
            }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Color.White, modifier = Modifier.weight(1f))
                Icon(Icons.Default.ArrowForward, null, tint = cyan)
            }
        }
    }
}

@Composable
private fun Reminders(items: List<String>, add: () -> Unit, remove: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("تقویم و یادآورها", color = Color.White, fontSize = 22.sp, modifier = Modifier.weight(1f))
            Button(onClick = add) { Icon(Icons.Default.Add, null); Text("جدید") }
        }
        Spacer(Modifier.height(12.dp))
        if (items.isEmpty()) Text("هنوز یادآوری ثبت نشده است.", color = Color.LightGray)
        LazyColumn { items(items) { item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).background(panel, RoundedCornerShape(14.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(item, color = Color.White, modifier = Modifier.weight(1f))
                IconButton(onClick = { remove(item) }) { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF8298)) }
            }
        } }
    }
}

@Composable
private fun Notes(items: List<String>, add: () -> Unit, remove: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("یادداشت‌های من", color = Color.White, fontSize = 22.sp, modifier = Modifier.weight(1f))
            Button(onClick = add) { Icon(Icons.Default.Add, null); Text("جدید") }
        }
        Spacer(Modifier.height(12.dp))
        if (items.isEmpty()) Text("هنوز یادداشتی ذخیره نشده است.", color = Color.LightGray)
        LazyColumn { items(items) { item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).background(panel, RoundedCornerShape(14.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(item, color = Color.White, modifier = Modifier.weight(1f))
                IconButton(onClick = { remove(item) }) { Icon(Icons.Default.Delete, null, tint = Color(0xFFFF8298)) }
            }
        } }
    }
}

@Composable
private fun SettingsPage(voice: Boolean, onVoice: (Boolean) -> Unit, notifications: Boolean, onNotifications: (Boolean) -> Unit, compact: Boolean, onCompact: (Boolean) -> Unit, testVoice: () -> Unit, wakeEnabled: Boolean, onWakeToggle: (Boolean) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(20.dp)) {
        item {
            Text("تنظیمات سیستم", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            SettingSwitch("پاسخ صوتی دستیار", voice, onVoice)
            SettingSwitch("اعلان‌ها", notifications, onNotifications)
            SettingSwitch("نمایش فشرده", compact, onCompact)
            Spacer(Modifier.height(10.dp))
            Button(onClick = testVoice, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.VolumeUp, null); Text("آزمایش صدای فارسی") }
            Spacer(Modifier.height(10.dp))
            Button(onClick = { onWakeToggle(!wakeEnabled) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Mic, null)
                Text(if (wakeEnabled) "خاموش کردن شنود «سلام نبولا»" else "فعال‌سازی شنود «سلام نبولا»")
            }
            Text("در حالت آماده‌باش، میکروفون با اعلان دائمی فعال می‌ماند. تشخیص گفتار از سرویس گفتار اندروید استفاده می‌کند و ممکن است پردازش صدا به سرویس تشخیص دستگاه ارسال شود. برای توقف، همین دکمه را خاموش کن.", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp))
            Text("درباره NEBULA", color = cyan, fontSize = 18.sp, modifier = Modifier.padding(top = 22.dp))
            Text("NEBULA AI SYSTEM • 2070 • نسخه آزمایشی", color = Color.LightGray)
        }
    }
}

@Composable
private fun SettingSwitch(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).background(panel, RoundedCornerShape(14.dp)).padding(horizontal = 15.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, modifier = Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = onChange)
    }
}
