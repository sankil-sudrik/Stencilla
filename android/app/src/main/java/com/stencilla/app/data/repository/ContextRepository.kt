package com.stencilla.app.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.stencilla.app.data.remote.dto.WeatherResponse
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.util.Locale
import javax.inject.Inject

data class DeviceContext(val weather: WeatherResponse?, val calendarEvent: String?)

class ContextRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun load(): DeviceContext {
        val location = location()
        val weather = location?.let { runCatching { currentWeather(it) }.getOrNull() }
        return DeviceContext(weather, nextCalendarEvent())
    }

    private suspend fun currentWeather(location: Location): WeatherResponse {
        val current = openMeteo(location, "current=temperature_2m,weather_code").getJSONObject("current")
        return WeatherResponse(current.getDouble("temperature_2m"), condition(current.optInt("weather_code", -1)))
    }

    // Called from the phone because Open-Meteo limits requests per address and Render's servers share theirs.
    // Two decimals (about 1 km) is enough for weather and keeps the exact position private.
    private suspend fun openMeteo(location: Location, fields: String): JSONObject = withContext(Dispatchers.IO) {
        val place = "latitude=%.2f&longitude=%.2f".format(Locale.US, location.latitude, location.longitude)
        val connection = URL("https://api.open-meteo.com/v1/forecast?$place&$fields").openConnection()
        connection.connectTimeout = 5_000
        connection.readTimeout = 5_000
        JSONObject(connection.getInputStream().bufferedReader().use { it.readText() })
    }

    private fun condition(code: Int) = when (code) {
        0, 1 -> "Sunny"
        2, 3 -> "Cloudy"
        45, 48 -> "Foggy"
        in 51..67, in 80..82 -> "Rainy"
        in 71..77, 85, 86 -> "Snowy"
        in 95..99 -> "Stormy"
        else -> "Unknown"
    }

    private fun location() = if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        manager.getProviders(true).asSequence().mapNotNull { manager.getLastKnownLocation(it) }
            .maxByOrNull { it.time }
    } else null

    private fun nextCalendarEvent(): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return null
        val now = System.currentTimeMillis()
        val cursor = context.contentResolver.query(
            CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
                appendPath(now.toString()); appendPath((now + 24 * 60 * 60 * 1000).toString())
            }.build(), arrayOf(CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE),
            null, null, "${CalendarContract.Instances.BEGIN} ASC",
        )
        cursor?.use { if (it.moveToFirst()) return it.getString(1)?.takeIf(String::isNotBlank) }
        return null
    }
}
