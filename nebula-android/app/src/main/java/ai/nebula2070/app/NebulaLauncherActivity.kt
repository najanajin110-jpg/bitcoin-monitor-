package ai.nebula2070.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

private val nebulaBg = Color(0xFF05091D)
private val nebulaPanel = Color(0xD9162450)
private val nebulaCyan = Color(0xFF62EFFF)
private val nebulaPurple = Color(0xFF9B72FF)
private val nebulaWhite = Color(0xFFF3F6FF)

class NebulaLauncherActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(5, 9, 29)
        window.navigationBarColor = android.graphics.Color.rgb(5, 9, 29)
        setContent { NebulaLauncher() }
    }
}

private data class LauncherApp(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val action: String = "", val packageName: String? = null)

@Composable
private fun NebulaLauncher() {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf("خانه") }
    var searchText by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val installedApps = remember(context) { loadLaunchableApps(context) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val apps = listOf(
        LauncherApp("تماس", Icons.Filled.Call, "dial"),
        LauncherApp("پیام‌ها", Icons.Filled.Message, "messages"),
        LauncherApp("دوربین", Icons.Filled.CameraAlt, "camera"),
        LauncherApp("گالری", Icons.Filled.PhotoLibrary, "gallery"),
        LauncherApp("مرورگر", Icons.Filled.Language, "browser"),
        LauncherApp("تقویم", Icons.Filled.CalendarMonth, "calendar"),
        LauncherApp("یادداشت", Icons.Filled.StickyNote2, "notes"),
        LauncherApp("تنظیمات", Icons.Filled.Settings, "settings"),
        LauncherApp("فروشگاه", Icons.Filled.Shop, "store")
    )

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF07112E), nebulaBg, Color(0xFF100B2B))))) {
        StarField(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("NEBULA", color = nebulaCyan, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                    Text("OS 2070  •  دستیار هوشمند", color = Color(0xFFB8C7E8), fontSize = 12.sp)
                }
                Surface(shape = CircleShape, color = nebulaPanel, onClick = {
                    try { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } catch (_: Exception) {}
                }) {
                    Icon(Icons.Filled.Settings, contentDescription = "تنظیمات لانچر", tint = nebulaCyan, modifier = Modifier.padding(12.dp))
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)), color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Light)
                    Text(DateFormat.getDateInstance(DateFormat.FULL, Locale("fa", "IR")).format(Date(now)), color = Color(0xFFC5D2F0), fontSize = 13.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Icon(Icons.Filled.Public, contentDescription = null, tint = nebulaCyan, modifier = Modifier.size(42.dp))
                    Text("NEBULA", color = nebulaCyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("آینده در دستان توست", color = Color(0xFFB8C7E8), fontSize = 10.sp)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.WbSunny, contentDescription = null, tint = Color(0xFFFFD36A), modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("آب‌وهوا", color = nebulaWhite, fontWeight = FontWeight.SemiBold)
                            Text("برای مشاهده آنلاین", color = Color(0xFFB8C7E8), fontSize = 10.sp)
                        }
                    }
                }
                GlassCard(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = nebulaCyan, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("وضعیت دستگاه", color = nebulaWhite, fontWeight = FontWeight.SemiBold)
                            Text("Galaxy A22 5G", color = Color(0xFFB8C7E8), fontSize = 10.sp)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("جستجو در گوشی یا وب...", color = Color(0xFFB8C7E8)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "جستجو", tint = nebulaCyan) },
                trailingIcon = {
                    IconButton(onClick = { launchAction(context, "search", searchText) }) {
                        Icon(Icons.Filled.ArrowForward, contentDescription = "شروع جستجو", tint = nebulaCyan)
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = nebulaCyan, unfocusedBorderColor = Color(0xFF3E5A9C),
                    cursorColor = nebulaCyan
                ),
                shape = RoundedCornerShape(22.dp)
            )

            GlassCard(Modifier.fillMaxWidth().clickable {
                context.startActivity(Intent(context, MainActivity::class.java))
            }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(54.dp).clip(CircleShape).background(Brush.radialGradient(listOf(nebulaCyan, nebulaPurple, Color(0xFF1B1D64)))), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("دستیار هوشمند نبولا", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("برای مکالمه فارسی و فرمان صوتی لمس کن", color = Color(0xFFBDCAEA), fontSize = 11.sp)
                    }
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = nebulaCyan, modifier = Modifier.size(28.dp))
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (selectedTab == "برنامه‌ها") "برنامه‌های سریع" else "دسترسی سریع", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("همه", color = nebulaCyan, modifier = Modifier.clickable { selectedTab = "برنامه‌ها" })
            }

            val visibleApps = if (selectedTab == "برنامه‌ها") {
                installedApps.filter { searchText.isBlank() || it.title.contains(searchText, ignoreCase = true) }
            } else apps

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visibleApps) { app ->
                    AppTile(app) {
                        if (app.packageName != null) openInstalledApp(context, app.packageName)
                        else launchAction(context, app.action)
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xDD122653), Color(0xDD22154D), Color(0xDD122653))))
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockItem("خانه", Icons.Filled.Home, selectedTab == "خانه") { selectedTab = "خانه" }
                DockItem("برنامه‌ها", Icons.Filled.Apps, selectedTab == "برنامه‌ها") { selectedTab = "برنامه‌ها" }
                DockItem("دستیار", Icons.Filled.AutoAwesome, false) { context.startActivity(Intent(context, MainActivity::class.java)) }
                DockItem("تنظیمات", Icons.Filled.Settings, false) {
                    try { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } catch (_: Exception) {}
                }
            }
        }
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xDD172D5E), Color(0xC8141B42), Color(0xDD1D174A))))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
private fun AppTile(app: LauncherApp, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(Color(0xDD193D77), Color(0xDD171A49))))
            .clickable(onClick = onClick).padding(vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(nebulaCyan, Color(0xFF2454A8), nebulaPurple))), contentAlignment = Alignment.Center) {
            Icon(app.icon, contentDescription = app.title, tint = Color.White, modifier = Modifier.size(27.dp))
        }
        Text(app.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DockItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(horizontal = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = label, tint = if (selected) nebulaCyan else Color(0xFFB6C5EA), modifier = Modifier.size(24.dp))
        Text(label, color = if (selected) nebulaCyan else Color(0xFFB6C5EA), fontSize = 10.sp)
    }
}

@Composable
private fun StarField(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val random = Random(2070)
        repeat(90) {
            val x = random.nextFloat() * size.width
            val y = random.nextFloat() * size.height
            val radius = random.nextFloat() * 1.7f + 0.3f
            drawCircle(Color(0xFF9ACBFF).copy(alpha = random.nextFloat() * 0.45f + 0.15f), radius, Offset(x, y))
        }
        drawCircle(Brush.radialGradient(listOf(Color(0x554C72FF), Color.Transparent), center = Offset(size.width * 0.82f, size.height * 0.27f), radius = size.width * 0.28f), size.width * 0.28f, Offset(size.width * 0.82f, size.height * 0.27f))
        drawCircle(Color(0x886B8DFF), size.width * 0.16f, Offset(size.width * 0.82f, size.height * 0.27f), style = Stroke(width = 1.5f))
        drawCircle(Color(0x557F5DFF), size.width * 0.19f, Offset(size.width * 0.82f, size.height * 0.27f), style = Stroke(width = 2f))
    }
}

@Suppress("DEPRECATION")
private fun loadLaunchableApps(context: android.content.Context): List<LauncherApp> {
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager.queryIntentActivities(launcherIntent, 0)
        .mapNotNull { info ->
            val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(context.packageManager)?.toString()?.takeIf { it.isNotBlank() } ?: packageName
            LauncherApp(label, Icons.Filled.Apps, packageName = packageName)
        }
        .distinctBy { it.packageName }
        .sortedBy { it.title.lowercase(Locale.getDefault()) }
}

private fun openInstalledApp(context: android.content.Context, packageName: String) {
    try {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        } else {
            android.widget.Toast.makeText(context, "برای این برنامه صفحهٔ اجرا پیدا نشد.", android.widget.Toast.LENGTH_SHORT).show()
        }
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, "بازکردن برنامه ممکن نشد.", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun launchAction(context: android.content.Context, action: String, query: String = "") {
    try {
        val intent = when (action) {
            "dial" -> Intent(Intent.ACTION_DIAL)
            "messages" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
            "camera" -> Intent("android.media.action.IMAGE_CAPTURE")
            "gallery" -> Intent(Intent.ACTION_GET_CONTENT).setType("image/*")
            "calendar" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
            "settings" -> Intent(Settings.ACTION_SETTINGS)
            "browser" -> Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
            "search" -> Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", query.ifBlank { " " })
            "notes" -> Intent(context, MainActivity::class.java)
            "store" -> Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=ai.nebula2070.app"))
            else -> return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
        try { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }
}
