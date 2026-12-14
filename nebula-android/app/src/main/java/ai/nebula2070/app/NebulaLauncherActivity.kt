package ai.nebula2070.app

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

private val bg = Color(0xFF030817)
private val panel = Color(0xE6102450)
private val cyan = Color(0xFF58E9FF)
private val purple = Color(0xFF9B69FF)
private val white = Color(0xFFF4F7FF)
private val muted = Color(0xFFB7C9ED)

class NebulaLauncherActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(3, 8, 23)
        window.navigationBarColor = android.graphics.Color.rgb(3, 8, 23)
        setContent { NebulaLauncher() }
    }
}

private data class LauncherApp(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val action: String = "",
    val packageName: String? = null
)

@Composable
private fun NebulaLauncher() {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf("خانه") }
    var searchText by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val installedApps = remember(context) { loadLaunchableApps(context) }
    fun goBack() {
        selectedTab = when (selectedTab) {
            "هواشناسی", "ترجمه", "رویداد جدید", "پیش‌نمایش قفل" -> "ابزارها"
            else -> "خانه"
        }
    }
    BackHandler(enabled = selectedTab != "خانه") { goBack() }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val shortcuts = listOf(
        LauncherApp("تماس", Icons.Filled.Call, "dial"),
        LauncherApp("پیام‌ها", Icons.Filled.Message, "messages"),
        LauncherApp("اینترنت", Icons.Filled.Language, "browser"),
        LauncherApp("نقشه‌ها", Icons.Filled.Map, "maps"),
        LauncherApp("دوربین", Icons.Filled.CameraAlt, "camera"),
        LauncherApp("گالری", Icons.Filled.PhotoLibrary, "gallery"),
        LauncherApp("تقویم", Icons.Filled.CalendarMonth, "calendar"),
        LauncherApp("یادداشت‌ها", Icons.Filled.StickyNote2, "notes")
    )

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF061638), bg, Color(0xFF10072A))))) {
        StarField(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            if (selectedTab != "خانه") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { goBack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "بازگشت", tint = cyan)
                    }
                    Text(selectedTab, color = white, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { selectedTab = "خانه" }) { Text("خانه", color = cyan) }
                }
            }
            when (selectedTab) {
                "برنامه‌ها" -> AppDrawer(installedApps, searchText, { searchText = it }) { openInstalledApp(context, it) }
                "ابزارها" -> ToolsScreen { action ->
                    selectedTab = when (action) {
                        "weather" -> "هواشناسی"
                        "translate-screen" -> "ترجمه"
                        "event-screen" -> "رویداد جدید"
                        "lock-preview" -> "پیش‌نمایش قفل"
                        else -> { launchAction(context, action); "ابزارها" }
                    }
                }
                "هواشناسی" -> NebulaWeatherScreen()
                "ترجمه" -> NebulaTranslateScreen()
                "پیش‌نمایش قفل" -> NebulaLockPreview { selectedTab = "خانه" }
                "رویداد جدید" -> NebulaCalendarEventScreen()
                "تقویم" -> CalendarScreen(now) { selectedTab = "رویداد جدید" }
                "تنظیمات" -> SettingsScreen(
                    onHomeSettings = { openHomeSettings(context) },
                    onSystemSettings = { context.startActivity(Intent(Settings.ACTION_SETTINGS)) },
                    onAppInfo = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))) }
                )
                "دستیار" -> AssistantScreen { context.startActivity(Intent(context, MainActivity::class.java)) }
                else -> HomeScreen(now, shortcuts, onOpenAssistant = { context.startActivity(Intent(context, MainActivity::class.java)) }, onOpenApps = { selectedTab = "برنامه‌ها" }, onOpenTools = { selectedTab = "ابزارها" }, onOpenWeather = { selectedTab = "هواشناسی" }, onOpenTranslate = { selectedTab = "ترجمه" }, onLaunch = { launchAction(context, it) }, onSearch = { query ->
            val url = "https://www.google.com/search?q=" + Uri.encode(query)
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        })
            }
            BottomNavigation(selectedTab) { selectedTab = it }
        }
    }
}

@Composable
private fun HomeScreen(
    now: Long,
    shortcuts: List<LauncherApp>,
    onOpenAssistant: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenTranslate: () -> Unit,
    onLaunch: (String) -> Unit,
    onSearch: (String) -> Unit
) {
    val context = LocalContext.current
    var homeSearch by remember { mutableStateOf("") }
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
    val date = SimpleDateFormat("EEEE، d MMMM", Locale("fa", "IR")).format(Date(now))
    val prefs = remember(context) { context.getSharedPreferences("nebula_home", android.content.Context.MODE_PRIVATE) }
    var quickNote by remember { mutableStateOf(prefs.getString("quick_note", "") ?: "") }
    val battery = remember(context, now / 30_000L) {
        val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = status?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = status?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (level >= 0 && scale > 0) (level * 100 / scale) else -1
    }
    val tasks = remember {
        mutableStateListOf<String>().apply {
            val saved = prefs.getStringSet("home_tasks", null)
            if (saved == null) { add("بررسی برنامه روزانه"); add("مرور یادداشت‌ها") } else addAll(saved)
        }
    }
    val completed = remember {
        mutableStateListOf<String>().apply { addAll(prefs.getStringSet("completed_home_tasks", emptySet()) ?: emptySet()) }
    }
    var newTask by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Futuristic command header
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(time, color = white, fontSize = 32.sp, fontWeight = FontWeight.Light, letterSpacing = 1.sp)
                Text(date, color = muted, fontSize = 10.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("NEBULA", color = cyan, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                Text("PERSONAL INTERFACE • 2070", color = muted, fontSize = 8.sp, letterSpacing = 1.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = homeSearch, onValueChange = { homeSearch = it },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                singleLine = true,
                placeholder = { Text("جستجو یا فرمان...", color = muted, fontSize = 11.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = cyan) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = white, unfocusedTextColor = white,
                    focusedBorderColor = cyan, unfocusedBorderColor = Color(0xFF405B91), cursorColor = cyan
                )
            )
            IconButton(onClick = { if (homeSearch.isNotBlank()) onSearch(homeSearch.trim()) }) {
                Icon(Icons.Filled.ArrowForward, "جستجو", tint = cyan)
            }
        }

        // Three-part hero: left status rail, central hologram, right live controls.
        Row(Modifier.fillMaxWidth().height(190.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(0.27f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                MiniStatusPanel("باتری", if (battery >= 0) "$battery٪" else "--", Icons.Filled.BatteryChargingFull, cyan)
                MiniStatusPanel("هواشناسی", "زنده", Icons.Filled.WbSunny, Color(0xFFFFC95C), onOpenWeather)
                MiniStatusPanel("شبکه", "متصل", Icons.Filled.Wifi, Color(0xFF55F2B2))
            }
            Box(Modifier.weight(0.46f).fillMaxHeight().clip(RoundedCornerShape(28.dp)).background(
                Brush.radialGradient(listOf(Color(0x663B9EFF), Color(0x331D2D78), Color(0x22100635), Color.Transparent))
            ), contentAlignment = Alignment.Center) {
                AssistantCore(onOpenAssistant)
            }
            Column(Modifier.weight(0.27f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                MiniStatusPanel("ترجمه", "AI", Icons.Filled.Translate, cyan, onOpenTranslate)
                MiniStatusPanel("ابزارها", "۱۲ ابزار", Icons.Filled.AutoAwesome, purple, onOpenTools)
                MiniStatusPanel("برنامه‌ها", "بازکردن", Icons.Filled.Apps, cyan, onOpenApps)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("داشبورد روزانه", color = cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text("SYSTEM ONLINE  •  2070", color = Color(0xFF55F2B2), fontSize = 8.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPanel(Modifier.weight(1f)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.TaskAlt, null, tint = cyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("کارهای امروز", color = white, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("${completed.size.coerceAtMost(tasks.size)} / ${tasks.size} انجام‌شده", color = muted, fontSize = 9.sp)
                    tasks.take(3).forEach { task ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = completed.contains(task),
                                onCheckedChange = { checked ->
                                    if (checked && !completed.contains(task)) completed.add(task)
                                    if (!checked) completed.remove(task)
                                    prefs.edit().putStringSet("completed_home_tasks", completed.toSet()).apply()
                                },
                                modifier = Modifier.size(28.dp),
                                colors = CheckboxDefaults.colors(checkedColor = cyan, uncheckedColor = muted)
                            )
                            Text(task, color = if (completed.contains(task)) muted else white, fontSize = 9.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newTask, onValueChange = { newTask = it },
                            modifier = Modifier.weight(1f).heightIn(min = 42.dp), singleLine = true,
                            placeholder = { Text("کار تازه", fontSize = 9.sp, color = muted) },
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = white, unfocusedTextColor = white, focusedBorderColor = cyan, unfocusedBorderColor = Color(0xFF405B91))
                        )
                        IconButton(onClick = {
                            val item = newTask.trim()
                            if (item.isNotEmpty() && !tasks.contains(item)) {
                                tasks.add(item); prefs.edit().putStringSet("home_tasks", tasks.toSet()).apply(); newTask = ""
                            }
                        }) { Icon(Icons.Filled.AddCircle, "افزودن", tint = cyan) }
                    }
                }
            }
            GlassPanel(Modifier.weight(1f)) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EditNote, null, tint = purple, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("یادداشت سریع", color = white, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = quickNote,
                        onValueChange = { quickNote = it; prefs.edit().putString("quick_note", it).apply() },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("یادداشتت را اینجا بنویس...", color = muted, fontSize = 10.sp) },
                        minLines = 3, maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = white, unfocusedTextColor = white, focusedBorderColor = cyan, unfocusedBorderColor = Color(0xFF405B91), cursorColor = cyan)
                    )
                    Text("ذخیره خودکار", color = muted, fontSize = 8.sp)
                }
            }
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("لانچر و دسترسی سریع", color = white, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("ALL APPS  →", color = cyan, fontSize = 9.sp, modifier = Modifier.clickable { onOpenApps() })
                }
                Spacer(Modifier.height(7.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    shortcuts.take(4).forEach { app -> ShortcutIcon(app) { onLaunch(app.action) } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    shortcuts.drop(4).take(4).forEach { app -> ShortcutIcon(app) { onLaunch(app.action) } }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DashboardAction("مترجم هوشمند", Icons.Filled.Translate, cyan, Modifier.weight(1f), onOpenTranslate)
            DashboardAction("مرکز ابزارها", Icons.Filled.Tune, purple, Modifier.weight(1f), onOpenTools)
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun MiniStatusPanel(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().height(53.dp).clip(RoundedCornerShape(15.dp))
            .background(Brush.linearGradient(listOf(Color(0xCC17366B), Color(0xCC101A3E))))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
        Text(value, color = white, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = muted, fontSize = 8.sp, maxLines = 1)
    }
}

@Composable
private fun AssistantCore(onClick: () -> Unit) {
    Column(Modifier.fillMaxSize().clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2, size.height / 2)
                drawCircle(Brush.radialGradient(listOf(Color(0xCC23A9FF), Color(0x667C42FF), Color.Transparent)), size.minDimension * .49f, c)
                drawCircle(cyan.copy(alpha = .9f), size.minDimension * .34f, c, style = Stroke(3f))
                drawCircle(purple.copy(alpha = .85f), size.minDimension * .44f, c, style = Stroke(2f))
                drawCircle(Color.White.copy(alpha = .7f), size.minDimension * .25f, c, style = Stroke(1.5f))
                val w = size.minDimension * .34f
                val h = size.minDimension * .40f
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFE1FAFF), Color(0xFF477DCE))), Offset(c.x-w/2,c.y-h/2), androidx.compose.ui.geometry.Size(w,h), androidx.compose.ui.geometry.CornerRadius(w*.34f,w*.34f))
                drawCircle(Color(0xFF09244E), w*.055f, Offset(c.x-w*.19f,c.y-h*.05f))
                drawCircle(Color(0xFF09244E), w*.055f, Offset(c.x+w*.19f,c.y-h*.05f))
                drawLine(Color(0xFF09244E), Offset(c.x-w*.12f,c.y+h*.18f), Offset(c.x+w*.12f,c.y+h*.18f), 2.5f)
                repeat(32) { i ->
                    val a = i * (Math.PI * 2 / 32)
                    drawCircle(cyan.copy(alpha=.75f), 1.8f, Offset(c.x+kotlin.math.cos(a).toFloat()*size.minDimension*.39f,c.y+kotlin.math.sin(a).toFloat()*size.minDimension*.39f))
                }
            }
        }
        Text("NEBULA CORE", color = cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text("لمس برای گفتگو", color = white, fontSize = 9.sp)
    }
}

@Composable
private fun DashboardAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    GlassPanel(modifier.clickable { onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(7.dp))
            Text(label, color = white, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AssistantOrb(onClick: () -> Unit) {
    GlassPanel(Modifier.fillMaxWidth().clickable { onClick() }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(148.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2, size.height / 2)
                    drawCircle(Brush.radialGradient(listOf(Color(0xCC1B8BFF), Color(0x667C42FF), Color.Transparent)), size.minDimension * .48f, c)
                    drawCircle(cyan.copy(alpha = .85f), size.minDimension * .34f, c, style = Stroke(3f))
                    drawCircle(purple.copy(alpha = .9f), size.minDimension * .43f, c, style = Stroke(2f))
                    drawCircle(Color.White.copy(alpha = .8f), size.minDimension * .25f, c, style = Stroke(1.5f))
                    // Original holographic assistant face, rendered natively for crisp scaling.
                    val headW = size.minDimension * .34f
                    val headH = size.minDimension * .40f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFFBCEFFF), Color(0xFF477DCE))),
                        topLeft = Offset(c.x - headW / 2, c.y - headH / 2),
                        size = androidx.compose.ui.geometry.Size(headW, headH),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(headW * .34f, headW * .34f)
                    )
                    drawCircle(Color(0xFF09244E), headW * .055f, Offset(c.x - headW * .19f, c.y - headH * .05f))
                    drawCircle(Color(0xFF09244E), headW * .055f, Offset(c.x + headW * .19f, c.y - headH * .05f))
                    drawLine(Color(0xFF09244E), Offset(c.x - headW * .12f, c.y + headH * .18f), Offset(c.x + headW * .12f, c.y + headH * .18f), strokeWidth = 2.5f)
                    repeat(28) { i ->
                        val angle = i * (Math.PI * 2 / 28)
                        val x = c.x + kotlin.math.cos(angle).toFloat() * size.minDimension * .38f
                        val y = c.y + kotlin.math.sin(angle).toFloat() * size.minDimension * .38f
                        drawCircle(cyan.copy(alpha = .65f), 2.2f, Offset(x, y))
                    }
                }
                // The holographic face is the focal point; keep it unobstructed.
            }
            Text("NEBULA • CORE 2070", color = cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("سلام! من نبولا هستم", color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("برای صحبت و اجرای فرمان‌ها لمس کن", color = muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.GraphicEq, null, tint = cyan, modifier = Modifier.size(28.dp))
                Text("  شروع مکالمه صوتی  ", color = cyan, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Filled.Mic, null, tint = purple, modifier = Modifier.size(25.dp))
            }
        }
    }
}

@Composable
private fun AppDrawer(apps: List<LauncherApp>, query: String, onQuery: (String) -> Unit, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text("برنامه‌های گوشی", color = cyan, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text("برنامه‌ای را برای بازکردن انتخاب کن", color = muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(),
            singleLine = true, placeholder = { Text("جستجوی برنامه...", color = muted) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = cyan) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = white, unfocusedTextColor = white, focusedBorderColor = cyan, unfocusedBorderColor = Color(0xFF405B91))
        )
        Spacer(Modifier.height(12.dp))
        val filtered = apps.filter { query.isBlank() || it.title.contains(query, true) }
        LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered) { app -> ShortcutIcon(app) { app.packageName?.let(onOpen) } }
        }
    }
}

@Composable
private fun ToolsScreen(onLaunch: (String) -> Unit) {
    val tools = listOf(
        LauncherApp("آب‌وهوای زنده", Icons.Filled.WbSunny, "weather"),
        LauncherApp("ترجمه زنده", Icons.Filled.Translate, "translate-screen"),
        LauncherApp("رویداد جدید", Icons.Filled.Event, "event-screen"),
        LauncherApp("پیش‌نمایش قفل", Icons.Filled.Lock, "lock-preview"),
        LauncherApp("جستجوی وب", Icons.Filled.Search, "search"),
        LauncherApp("ماشین‌حساب", Icons.Filled.Calculate, "calculator"),
        LauncherApp("تقویم", Icons.Filled.CalendarMonth, "calendar"),
        LauncherApp("یادداشت‌ها", Icons.Filled.StickyNote2, "notes"),
        LauncherApp("تنظیمات", Icons.Filled.Settings, "settings"),
        LauncherApp("نقشه‌ها", Icons.Filled.Map, "maps"),
        LauncherApp("دوربین", Icons.Filled.CameraAlt, "camera"),
        LauncherApp("فروشگاه", Icons.Filled.Shop, "store")
    )
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("ابزارهای هوشمند", color = cyan, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text("میان‌برهای کاربردی دستگاه", color = muted, fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(columns = GridCells.Fixed(3), modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(tools) { ShortcutIcon(it) { onLaunch(it.action) } }
        }
    }
}

@Composable
private fun CalendarScreen(now: Long, onAddEvent: () -> Unit) {
    val month = SimpleDateFormat("MMMM yyyy", Locale("fa", "IR")).format(Date(now))
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Text("تقویم", color = cyan, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) {
                Text(month, color = white, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Text(SimpleDateFormat("EEEE، d MMMM yyyy", Locale("fa", "IR")).format(Date(now)), color = cyan, fontSize = 16.sp)
                Spacer(Modifier.height(14.dp))
                Text("رویدادها در تقویم گوشی ذخیره می‌شوند.", color = muted, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onAddEvent, modifier = Modifier.fillMaxWidth()) { Text("افزودن رویداد جدید") }
            }
        }
    }
}

@Composable
private fun AssistantScreen(onOpen: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        AssistantOrb(onOpen)
        Spacer(Modifier.height(12.dp))
        Text("دستیار نبولا", color = white, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("مکالمه و امکانات دستیار در برنامه اصلی", color = muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onOpen, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF174C9B))) { Text("بازکردن دستیار") }
    }
}

@Composable
private fun SettingsScreen(onHomeSettings: () -> Unit, onSystemSettings: () -> Unit, onAppInfo: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("تنظیمات پیشرفته", color = cyan, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        SettingRow("انتخاب لانچر پیش‌فرض", "تغییر برنامه صفحه اصلی اندروید", Icons.Filled.Home, onHomeSettings)
        SettingRow("تنظیمات سیستم", "تنظیمات گوشی سامسونگ", Icons.Filled.Settings, onSystemSettings)
        SettingRow("اطلاعات NEBULA", "مجوزها و جزئیات برنامه", Icons.Filled.Info, onAppInfo)
        GlassPanel(Modifier.fillMaxWidth()) {
            Text("صفحه قفل و نوار وضعیت اصلی اندروید تحت کنترل سیستم باقی می‌مانند.", color = muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    GlassPanel(Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = cyan, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = white, fontWeight = FontWeight.Bold)
                Text(subtitle, color = muted, fontSize = 11.sp)
            }
            Icon(Icons.Filled.ChevronRight, null, tint = purple)
        }
    }
}

@Composable
private fun ShortcutIcon(app: LauncherApp, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onClick() }.padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(17.dp)).background(Brush.linearGradient(listOf(Color(0xFF087FC5), Color(0xFF283B9B), Color(0xFF7C3DC3)))), contentAlignment = Alignment.Center) {
            Icon(app.icon, app.title, tint = Color.White, modifier = Modifier.size(27.dp))
        }
        Text(app.title, color = white, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun GlassPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(Color(0xE51B3B79), Color(0xE5101A42), Color(0xE52A145A)))).padding(14.dp), content = content)
}

@Composable
private fun BottomNavigation(selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(25.dp)).background(Color(0xE8101C43)).padding(vertical = 9.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
        NavItem("خانه", Icons.Filled.Home, selected == "خانه") { onSelect("خانه") }
        NavItem("برنامه‌ها", Icons.Filled.Apps, selected == "برنامه‌ها") { onSelect("برنامه‌ها") }
        NavItem("ابزارها", Icons.Filled.Tune, selected == "ابزارها") { onSelect("ابزارها") }
        NavItem("دستیار", Icons.Filled.AutoAwesome, selected == "دستیار") { onSelect("دستیار") }
        NavItem("تقویم", Icons.Filled.CalendarMonth, selected == "تقویم") { onSelect("تقویم") }
        NavItem("تنظیمات", Icons.Filled.Settings, selected == "تنظیمات") { onSelect("تنظیمات") }
    }
}

@Composable
private fun NavItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable { onClick() }.padding(horizontal = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = if (selected) cyan else muted, modifier = Modifier.size(23.dp))
        Text(label, color = if (selected) cyan else muted, fontSize = 9.sp)
    }
}

@Composable
private fun StarField(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val random = Random(2070)
        repeat(105) {
            val x = random.nextFloat() * size.width
            val y = random.nextFloat() * size.height
            drawCircle(Color(0xFF9ACBFF).copy(alpha = random.nextFloat() * .5f + .1f), random.nextFloat() * 1.8f + .3f, Offset(x, y))
        }
        drawCircle(Brush.radialGradient(listOf(Color(0x664C72FF), Color.Transparent), center = Offset(size.width * .82f, size.height * .25f), radius = size.width * .34f), size.width * .34f, Offset(size.width * .82f, size.height * .25f))
        drawCircle(purple.copy(alpha = .35f), size.width * .18f, Offset(size.width * .15f, size.height * .72f), style = Stroke(2f))
    }
}

@Suppress("DEPRECATION")
private fun loadLaunchableApps(context: android.content.Context): List<LauncherApp> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager.queryIntentActivities(intent, 0).mapNotNull { info ->
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        val label = info.loadLabel(context.packageManager)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
        LauncherApp(label, Icons.Filled.Apps, packageName = pkg)
    }.distinctBy { it.packageName }.sortedBy { it.title.lowercase(Locale.getDefault()) }
}

private fun openInstalledApp(context: android.content.Context, packageName: String) {
    try {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, "بازکردن برنامه ممکن نشد.", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun openHomeSettings(context: android.content.Context) {
    try { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
    catch (_: Exception) { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
}

private fun launchAction(context: android.content.Context, action: String) {
    try {
        val intent = when (action) {
            "dial" -> Intent(Intent.ACTION_DIAL)
            "messages" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
            "camera" -> Intent("android.media.action.IMAGE_CAPTURE")
            "gallery" -> Intent(Intent.ACTION_GET_CONTENT).setType("image/*")
            "calendar" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
            "settings" -> Intent(Settings.ACTION_SETTINGS)
            "browser", "search" -> Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
            "maps" -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
            "translate" -> Intent(Intent.ACTION_VIEW, Uri.parse("https://translate.google.com"))
            "calculator" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
            "notes" -> Intent(context, MainActivity::class.java)
            "translate-screen" -> Intent(context, NebulaLauncherActivity::class.java).putExtra("nebula_tab", "ترجمه")
            "event-screen" -> Intent(context, NebulaLauncherActivity::class.java).putExtra("nebula_tab", "رویداد جدید")
            "lock-preview" -> Intent(context, NebulaLauncherActivity::class.java).putExtra("nebula_tab", "پیش‌نمایش قفل")
            "store" -> Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=ai.nebula2070.app"))
            else -> return
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, "برنامهٔ مرتبط در دسترس نیست.", android.widget.Toast.LENGTH_SHORT).show()
    }
}
