package ai.nebula2070.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private val wc = Color(0xFF58E9FF)
private val ww = Color(0xFFF4F7FF)
private val wm = Color(0xFFB7C9ED)

@Composable
fun NebulaWeatherScreen() {
    var city by remember { mutableStateOf("Secaucus") }
    var result by remember { mutableStateOf<WeatherData?>(null) }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF061638), Color(0xFF030817), Color(0xFF10072A)))).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Cloud, null, tint = wc, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Column { Text("آب‌وهوای زنده", color = ww, fontSize = 22.sp, fontWeight = FontWeight.Bold); Text("داده زنده از Open-Meteo", color = wm, fontSize = 11.sp) }
        }
        OutlinedTextField(city, { city = it }, Modifier.fillMaxWidth(), label = { Text("نام شهر (انگلیسی)") }, singleLine = true)
        Button(onClick = {
            loading = true; error = ""
            scope.launch {
                try { result = withContext(Dispatchers.IO) { getWeather(city.trim()) } }
                catch (e: Exception) { error = e.message ?: "خطا در دریافت هواشناسی" }
                finally { loading = false }
            }
        }, enabled = city.isNotBlank() && !loading, modifier = Modifier.fillMaxWidth()) { Text(if (loading) "در حال دریافت..." else "به‌روزرسانی وضعیت هوا") }
        if (error.isNotBlank()) Text(error, color = Color(0xFFFFA2B2))
        result?.let { w ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xE6102450)), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(w.city, color = wc, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(w.description, color = ww, fontSize = 17.sp)
                    Text("${w.temp}°C", color = ww, fontSize = 48.sp, fontWeight = FontWeight.Light)
                    HorizontalDivider(color = wm.copy(alpha = .4f))
                    Text("رطوبت: ${w.humidity}٪     باد: ${w.wind} km/h", color = wm)
                    Text("زمان داده: ${w.time}", color = wm, fontSize = 10.sp)
                }
            }
        }
        Text("شهر را خودت وارد می‌کنی؛ برنامه به موقعیت مکانی گوشی دسترسی نمی‌گیرد.", color = wm, fontSize = 11.sp)
    }
}

private data class WeatherData(val city: String, val temp: Double, val humidity: Int, val wind: Double, val description: String, val time: String)

private fun getWeather(city: String): WeatherData {
    require(city.isNotBlank()) { "نام شهر را وارد کن." }
    val q = URLEncoder.encode(city, "UTF-8")
    val geo = JSONObject(request("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=en&format=json"))
    val places = geo.optJSONArray("results") ?: throw IllegalStateException("شهر پیدا نشد؛ نام انگلیسی شهر را وارد کن.")
    if (places.length() == 0) throw IllegalStateException("شهر پیدا نشد؛ نام انگلیسی شهر را وارد کن.")
    val p = places.getJSONObject(0)
    val lat = p.getDouble("latitude"); val lon = p.getDouble("longitude")
    val name = listOf(p.optString("name"), p.optString("admin1"), p.optString("country")).filter { it.isNotBlank() }.distinct().joinToString(", ")
    val root = JSONObject(request("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code&timezone=auto"))
    val c = root.getJSONObject("current")
    val desc = when (c.optInt("weather_code", -1)) {
        0 -> "آسمان صاف"; 1,2 -> "کمی ابری"; 3 -> "ابری"; 45,48 -> "مه‌آلود"
        51,53,55,56,57 -> "نم‌نم باران"; 61,63,65,66,67,80,81,82 -> "بارانی"
        71,73,75,77,85,86 -> "برفی"; 95,96,99 -> "رعدوبرق"; else -> "وضعیت متغیر"
    }
    return WeatherData(name, c.getDouble("temperature_2m"), c.getInt("relative_humidity_2m"), c.getDouble("wind_speed_10m"), desc, c.optString("time"))
}

private fun request(address: String): String {
    val conn = URL(address).openConnection() as HttpURLConnection
    conn.connectTimeout = 10000; conn.readTimeout = 10000
    return try {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        if (code !in 200..299) throw IllegalStateException("خطای سرویس هواشناسی: $code")
        body
    } finally { conn.disconnect() }
}
