package ai.nebula2070.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale

private val bg = Color(0xFF080D22)
private val panel = Color(0xFF151E3E)
private val cyan = Color(0xFF62EFFF)
private val violet = Color(0xFF9B80FF)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var spoken by mutableStateOf("")
    private var tts: TextToSpeech? = null
    private val mic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) listen() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent { NebulaApp(spoken, { requestMic() }, { say(it) }) }
    }
    override fun onInit(status: Int) { if (status == TextToSpeech.SUCCESS) tts?.language = Locale("fa", "IR") }
    private fun say(text: String) { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nebula") }
    private fun requestMic() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listen()
        else mic.launch(Manifest.permission.RECORD_AUDIO)
    }
    private fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "با نبولا صحبت کنید")
        }
        try { @Suppress("DEPRECATION") startActivityForResult(intent, 2070) }
        catch (_: Exception) { spoken = "سرویس تشخیص گفتار در دسترس نیست." }
    }
    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 2070 && resultCode == RESULT_OK)
            spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: "متنی تشخیص داده نشد."
    }
    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}

@Composable
private fun NebulaApp(spoken: String, onListen: () -> Unit, onSpeak: (String) -> Unit) {
    var page by remember { mutableStateOf("خانه") }
    var note by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf("") }
    val tabs = listOf("خانه", "دستیار", "ابزارها", "تقویم", "یادداشت", "تنظیمات")
    MaterialTheme(colorScheme = darkColorScheme(primary = cyan, secondary = violet, background = bg)) {
        Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF121D40), bg, Color(0xFF1B1037))))) {
            Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("NEBULA", color = cyan, fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp); Text("AI SYSTEM • 2070", color = Color.LightGray, fontSize = 10.sp) }
                Text("● ONLINE", color = cyan, fontSize = 11.sp)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (page) {
                    "خانه" -> Home { page = it }
                    "دستیار" -> Assistant(spoken, onListen, onSpeak)
                    "ابزارها" -> SimplePage("ابزارهای هوشمند", listOf("ترجمه هوشمند", "ماشین حساب", "یادآورها", "یادداشت صوتی", "جست‌وجو", "مدیریت زمان"))
                    "تقویم" -> SimplePage("تقویم و یادآورها", listOf("امروز", "رویدادها", "یادآور جدید"))
                    "یادداشت" -> Column(Modifier.fillMaxSize().padding(20.dp)) {
                        Text("یادداشت‌های من", color = Color.White, fontSize = 23.sp)
                        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth().padding(top = 16.dp), label = { Text("یادداشت جدید") })
                        Button(onClick = { saved = note }, Modifier.padding(top = 12.dp)) { Text("ذخیره") }
                        if (saved.isNotBlank()) Text(saved, color = cyan, modifier = Modifier.padding(top = 18.dp))
                    }
                    else -> SimplePage("تنظیمات سیستم", listOf("صدا و دستیار صوتی", "مجوز میکروفون", "اعلان‌ها", "امنیت و حریم خصوصی", "نمایش و جلوه‌ها", "درباره NEBULA"))
                }
            }
            Row(Modifier.fillMaxWidth().background(Color(0xDD0A1029)).padding(vertical = 9.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                tabs.forEach { tab ->
                    Column(Modifier.clickable { page = tab }.padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(when(tab) { "خانه" -> Icons.Default.Home; "دستیار" -> Icons.Default.AutoAwesome; "ابزارها" -> Icons.Default.GridView; "تقویم" -> Icons.Default.CalendarMonth; "یادداشت" -> Icons.Default.Notes; else -> Icons.Default.Settings }, null, tint = if (page == tab) cyan else Color.Gray)
                        Text(tab, color = if (page == tab) cyan else Color.Gray, fontSize = 9.sp)
                    }
                }
            }
        }
    }
}
@Composable
private fun Home(open: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        item {
            Text("خوش آمدید", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("سیستم هوشمند شما آماده است", color = Color.LightGray)
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth().height(190.dp).background(Brush.linearGradient(listOf(Color(0xFF16416F), Color(0xFF4A2879), Color(0xFF101A3B))), RoundedCornerShape(28.dp)), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(112.dp).background(Brush.radialGradient(listOf(cyan, violet, panel)), CircleShape), Alignment.Center) { Text("✦", color = Color.White, fontSize = 56.sp) }
                    Text("NEBULA CORE", color = cyan, letterSpacing = 3.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Tile("آب‌وهوا", "۲۲° • صاف", Modifier.weight(1f)); Tile("وضعیت سیستم", "آماده", Modifier.weight(1f)) }
            Text("دسترسی سریع", color = Color.White, fontSize = 19.sp, modifier = Modifier.padding(vertical = 16.dp))
        }
        item {
            listOf("دستیار", "ابزارها", "تقویم", "یادداشت", "تنظیمات").chunked(3).forEach { group ->
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(bottom = 9.dp)) {
                    group.forEach { label -> Box(Modifier.weight(1f).height(78.dp).background(panel, RoundedCornerShape(17.dp)).clickable { open(label) }, Alignment.Center) { Text(label, color = cyan) } }
                    repeat(3 - group.size) { Spacer(Modifier.weight(1f)) }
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
private fun Assistant(spoken: String, listen: () -> Unit, speak: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("NEBULA AI", color = cyan, fontSize = 25.sp, letterSpacing = 3.sp)
        Spacer(Modifier.height(22.dp))
        Box(Modifier.size(170.dp).background(Brush.radialGradient(listOf(violet, Color(0xFF254B82), panel)), CircleShape), Alignment.Center) { Text("✧", color = Color.White, fontSize = 90.sp) }
        Text("در خدمتم. چه کاری انجام دهم؟", color = Color.White, modifier = Modifier.padding(top = 22.dp))
        if (spoken.isNotBlank()) Text(spoken, color = cyan, modifier = Modifier.padding(14.dp))
        Button(onClick = listen, Modifier.padding(top = 14.dp)) { Icon(Icons.Default.Mic, null); Text("  شروع صحبت") }
        OutlinedButton(onClick = { speak(spoken.ifBlank { "سلام، من نبولا هستم." }) }) { Icon(Icons.Default.VolumeUp, null); Text("  پخش پاسخ صوتی") }
        Text("برای گفتار، مجوز میکروفون لازم است.", color = Color.Gray, fontSize = 10.sp, modifier = Modifier.padding(top = 14.dp))
    }
}
@Composable
private fun SimplePage(title: String, rows: List<String>) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        rows.forEach { Text(it, color = Color.White, modifier = Modifier.fillMaxWidth().background(panel, RoundedCornerShape(14.dp)).padding(16.dp)); Spacer(Modifier.height(9.dp)) }
    }
}
