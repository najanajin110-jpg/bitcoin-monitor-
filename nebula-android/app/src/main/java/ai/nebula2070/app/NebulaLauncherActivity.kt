package ai.nebula2070.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Night = Color(0xFF080D18)
private val Panel = Color(0xFF111A2A)
private val Panel2 = Color(0xFF172338)
private val Mint = Color(0xFF55E6B1)
private val Muted = Color(0xFF91A0B8)
private val Red = Color(0xFFFF7185)

data class MarketCoin(
    val id: String, val name: String, val symbol: String,
    val price: Double?, val change24h: Double?,
    val marketCap: Double?, val volume: Double?
)

class NebulaLauncherActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 13, 24)
        window.navigationBarColor = android.graphics.Color.rgb(8, 13, 24)
        setContent { ShkarchiTheme { ShkarchiScreen() } }
    }
}

@Composable
private fun ShkarchiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Night, surface = Panel,
        onBackground = Color.White, onSurface = Color.White), content = content)
}

@Composable
private fun ShkarchiScreen() {
    var coins by remember { mutableStateOf<List<MarketCoin>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var updatedAt by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            try {
                coins = withContext(Dispatchers.IO) { loadMarketData() }
                updatedAt = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            } catch (e: Exception) {
                error = e.message ?: "دریافت اطلاعات بازار ناموفق بود."
            } finally { loading = false }
        }
    }

    LaunchedEffect(Unit) { refresh() }
    val filtered = coins.filter { it.name.contains(query, true) || it.symbol.contains(query, true) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(containerColor = Night) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(Night).padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("شکارچی فرصت", style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black, color = Color.White)
                        Text("پایشگر داده‌های بازار رمزارز", color = Muted)
                    }
                    Surface(color = Color(0xFF15372F), shape = CircleShape) {
                        Text("LIVE", color = Mint, modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryTile("دارایی‌های دریافت‌شده", coins.size.toString(), Modifier.weight(1f))
                    SummaryTile("آخرین دریافت", updatedAt ?: "—", Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true, placeholder = { Text("جست‌وجوی نام یا نماد رمزارز…", color = Muted) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "جست‌وجو", tint = Muted) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Mint,
                        unfocusedBorderColor = Color(0xFF26334A), focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White, cursorColor = Mint)
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("نگاه کلی بازار", color = Color.White, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { refresh() }, enabled = !loading) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = Mint)
                        Spacer(Modifier.width(5.dp)); Text("به‌روزرسانی", color = Mint)
                    }
                }
                if (loading && coins.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = Mint)
                            Spacer(Modifier.height(12.dp))
                            Text("در حال دریافت داده‌های واقعی بازار…", color = Muted)
                        }
                    }
                } else if (error != null && coins.isEmpty()) {
                    Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("اتصال به داده‌های بازار برقرار نشد", color = Red, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp)); Text(error ?: "", color = Muted)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { refresh() }, colors = ButtonDefaults.buttonColors(containerColor = Mint)) {
                            Text("تلاش دوباره", color = Night)
                        }
                    }
                } else {
                    if (error != null) Text("به‌روزرسانی ناموفق بود؛ داده‌های قبلی نمایش داده می‌شوند. $error",
                        color = Red, style = MaterialTheme.typography.bodySmall)
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 20.dp)) {
                        items(filtered, key = { it.id }) { CoinCard(it) }
                        if (filtered.isEmpty() && !loading) item {
                            Text("موردی پیدا نشد.", color = Muted, modifier = Modifier.padding(20.dp))
                        }
                    }
                }
                Text("منبع داده: CoinGecko API • اطلاعات صرفاً آموزشی و نمایشی است، نه توصیه مالی.",
                    color = Muted, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(vertical = 10.dp))
            }
        }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = Panel, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, color = Muted, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(5.dp))
            Text(value, color = Mint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun CoinCard(coin: MarketCoin) {
    Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Panel2, shape = CircleShape, modifier = Modifier.size(42.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(coin.symbol.uppercase(Locale.ROOT).take(3), color = Mint,
                            fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(coin.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(coin.symbol.uppercase(Locale.ROOT), color = Muted, style = MaterialTheme.typography.labelMedium)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(coin.price?.let { "$" + formatNumber(it) } ?: "—", color = Color.White, fontWeight = FontWeight.Bold)
                    val change = coin.change24h
                    Text(change?.let { String.format(Locale.US, "%+.2f%%", it) } ?: "—",
                        color = change?.let { if (it >= 0) Mint else Red } ?: Muted,
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(13.dp)); HorizontalDivider(color = Color(0xFF26334A)); Spacer(Modifier.height(10.dp))
            Row {
                Metric("ارزش بازار", coin.marketCap)
                Spacer(Modifier.width(18.dp))
                Metric("حجم ۲۴ ساعته", coin.volume)
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: Double?) {
    Column(Modifier.fillMaxWidth(0.5f)) {
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall)
        Text(value?.let { "$" + compactNumber(it) } ?: "—", color = Color(0xFFD8E1EF),
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

private fun formatNumber(v: Double) = when {
    v >= 1000 -> String.format(Locale.US, "%,.2f", v)
    v >= 1 -> String.format(Locale.US, "%,.4f", v)
    else -> String.format(Locale.US, "%.7f", v)
}
private fun compactNumber(v: Double) = when {
    v >= 1e12 -> String.format(Locale.US, "%.2fT", v / 1e12)
    v >= 1e9 -> String.format(Locale.US, "%.2fB", v / 1e9)
    v >= 1e6 -> String.format(Locale.US, "%.2fM", v / 1e6)
    v >= 1e3 -> String.format(Locale.US, "%.2fK", v / 1e3)
    else -> String.format(Locale.US, "%.2f", v)
}

private fun loadMarketData(): List<MarketCoin> {
    val endpoint = "https://api.coingecko.com/api/v3/coins/markets" +
        "?vs_currency=usd&order=market_cap_desc&per_page=50&page=1&sparkline=false&price_change_percentage=24h"
    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"; connectTimeout = 12000; readTimeout = 15000
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", "ShkarchiForsat-Android/1.0")
    }
    try {
        val status = connection.responseCode
        if (status !in 200..299) {
            val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            throw IllegalStateException("خطای سرویس داده ($status). " +
                (if (detail.isBlank()) "بعداً دوباره تلاش کنید." else detail.take(160)))
        }
        val array = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        return (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            fun number(key: String): Double? = if (item.isNull(key)) null else item.optDouble(key).takeIf { it.isFinite() }
            MarketCoin(item.optString("id"), item.optString("name", "نامشخص"),
                item.optString("symbol"), number("current_price"),
                number("price_change_percentage_24h"), number("market_cap"), number("total_volume"))
        }
    } finally { connection.disconnect() }
}
