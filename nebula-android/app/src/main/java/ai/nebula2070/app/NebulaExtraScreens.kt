package ai.nebula2070.app

import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar

private val extraCyan = Color(0xFF58E9FF)
private val extraWhite = Color(0xFFF4F7FF)
private val extraMuted = Color(0xFFB7C9ED)

@Composable
fun NebulaTranslateScreen() {
    var source by remember { mutableStateOf("fa") }
    var target by remember { mutableStateOf("en") }
    var sourceOpen by remember { mutableStateOf(false) }
    var targetOpen by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var translated by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val languages = listOf("فارسی" to "fa", "English" to "en", "عربی" to "ar", "فرانسوی" to "fr", "آلمانی" to "de", "ترکی" to "tr", "اسپانیایی" to "es", "روسی" to "ru", "ایتالیایی" to "it", "پرتغالی" to "pt")
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF061638), Color(0xFF030817), Color(0xFF10072A)))).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Translate, null, tint = extraCyan, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Column { Text("مترجم نبولا", color = extraWhite, fontSize = 22.sp, fontWeight = FontWeight.Bold); Text("ترجمه آنلاین چندزبانه", color = extraMuted, fontSize = 11.sp) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                OutlinedButton(onClick = { sourceOpen = true }, modifier = Modifier.fillMaxWidth()) { Text(languages.first { it.second == source }.first) }
                DropdownMenu(sourceOpen, { sourceOpen = false }) { languages.forEach { l -> DropdownMenuItem(text = { Text(l.first) }, onClick = { source = l.second; sourceOpen = false }) } }
            }
            Text("→", color = extraCyan)
            Box(Modifier.weight(1f)) {
                OutlinedButton(onClick = { targetOpen = true }, modifier = Modifier.fillMaxWidth()) { Text(languages.first { it.second == target }.first) }
                DropdownMenu(targetOpen, { targetOpen = false }) { languages.forEach { l -> DropdownMenuItem(text = { Text(l.first) }, onClick = { target = l.second; targetOpen = false }) } }
            }
        }
        OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.fillMaxWidth().weight(1f), label = { Text("متن مبدأ") }, placeholder = { Text("متن را وارد کن...") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = extraWhite, unfocusedTextColor = extraWhite, focusedBorderColor = extraCyan, unfocusedBorderColor = extraMuted, focusedLabelColor = extraCyan))
        Button(onClick = {
            loading = true; error = ""; translated = ""
            scope.launch {
                try { translated = withContext(Dispatchers.IO) { translateText(input.trim(), source, target) } }
                catch (e: Exception) { error = e.message ?: "ترجمه انجام نشد." }
                finally { loading = false }
            }
        }, enabled = input.isNotBlank() && !loading && source != target, modifier = Modifier.fillMaxWidth()) { Text(if (loading) "در حال ترجمه..." else "ترجمه کن") }
        if (error.isNotBlank()) Text(error, color = Color(0xFFFFA2B2))
        if (translated.isNotBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xE6102450)), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) { Text("ترجمه", color = extraCyan, fontWeight = FontWeight.Bold); Spacer(Modifier.height(8.dp)); Text(translated, color = extraWhite, fontSize = 17.sp) }
            }
        }
        Text("ترجمه به اینترنت و سرویس MyMemory نیاز دارد؛ متن برای سرویس ترجمه ارسال می‌شود.", color = extraMuted, fontSize = 10.sp)
    }
}

private fun translateText(text: String, from: String, to: String): String {
    require(text.length <= 4500) { "متن باید کمتر از ۴۵۰۰ نویسه باشد." }
    val q = URLEncoder.encode(text, "UTF-8")
    val url = "https://api.mymemory.translated.net/get?q=$q&langpair=$from|$to"
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 12000
    connection.readTimeout = 12000
    return try {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        if (code !in 200..299) throw IllegalStateException("سرویس ترجمه در دسترس نیست ($code)")
        val root = JSONObject(body)
        val status = root.optInt("responseStatus", 200)
        if (status != 200) throw IllegalStateException(root.optString("responseDetails", "سرویس ترجمه درخواست را نپذیرفت."))
        root.getJSONObject("responseData").optString("translatedText").takeIf { it.isNotBlank() } ?: "ترجمه‌ای دریافت نشد."
    } finally { connection.disconnect() }
}

@Composable
fun NebulaCalendarEventScreen() {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF061638), Color(0xFF030817), Color(0xFF10072A)))).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("رویداد جدید", color = extraWhite, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text("اطلاعات را وارد کن؛ ذخیره نهایی در تقویم گوشی انجام می‌شود.", color = extraMuted, fontSize = 12.sp)
        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("عنوان رویداد") }, singleLine = true)
        OutlinedTextField(details, { details = it }, Modifier.fillMaxWidth().weight(1f), label = { Text("توضیحات (اختیاری)") }, minLines = 3)
        Button(onClick = {
            val start = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
            val end = (start.clone() as Calendar).apply { add(Calendar.HOUR_OF_DAY, 1) }
            val intent = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, title.trim())
                .putExtra(CalendarContract.Events.DESCRIPTION, details)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start.timeInMillis)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end.timeInMillis)
            try { context.startActivity(intent); message = "فرم تقویم گوشی باز شد؛ ذخیره را آنجا تأیید کن." }
            catch (_: Exception) { message = "برنامه تقویم در دسترس نیست." }
        }, enabled = title.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("افزودن به تقویم گوشی") }
        if (message.isNotBlank()) Text(message, color = extraCyan, fontSize = 12.sp)
    }
}

@Composable
fun NebulaLockPreview(onUnlock: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) } }
    val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(now))
    val date = java.text.SimpleDateFormat("EEEE، d MMMM", java.util.Locale("fa", "IR")).format(java.util.Date(now))
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF071A40), Color(0xFF09051D), Color(0xFF1B0B3C))).padding(24.dp)) , contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Filled.Lock, null, tint = extraCyan, modifier = Modifier.size(36.dp))
            Text("NEBULA • SECURE VIEW", color = extraCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text(time, color = extraWhite, fontSize = 72.sp, fontWeight = FontWeight.Light)
            Text(date, color = extraMuted, fontSize = 17.sp)
            Spacer(Modifier.height(30.dp))
            Text("نمایشگر قفل نمایشی", color = extraWhite, fontSize = 16.sp)
            Text("این صفحه فقط پیش‌نمایش داخل لانچر است و قفل امنیتی اندروید را جایگزین نمی‌کند.", color = extraMuted, fontSize = 11.sp)
            Spacer(Modifier.height(20.dp))
            Button(onClick = onUnlock) { Text("بازگشت به صفحه اصلی") }
        }
    }
}
