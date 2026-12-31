package com.hybridtracker.app.data

import com.hybridtracker.app.domain.VdotEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class IntervalsRunActivity(
    val id: String,
    val isoDate: String,
    val name: String,
    val distanceMi: Double,
    val durationStr: String,
    val avgHr: String,
    val elevGainFt: String,
    val surface: String
)

sealed class IntervalsSyncResult {
    data class Success(val activities: List<IntervalsRunActivity>) : IntervalsSyncResult()
    data class Error(val message: String) : IntervalsSyncResult()
}

class IntervalsIcuClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun fetchRunActivities(
        apiKey: String,
        oldestIso: String,
        newestIso: String
    ): IntervalsSyncResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext IntervalsSyncResult.Error("Enter your Intervals.icu Personal API Key first")
        }

        val url = "https://intervals.icu/api/v1/athlete/0/activities?oldest=$oldestIso&newest=$newestIso"
        val authHeader = Credentials.basic("API_KEY", cleanKey)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", authHeader)
            .header("Accept", "application/json")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val hint = if (response.code == 401) " — check API key" else ""
                    return@withContext IntervalsSyncResult.Error("Sync failed: HTTP ${response.code}$hint")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext IntervalsSyncResult.Success(emptyList())
                }
                val arr = JsonStateCodec.json.parseToJsonElement(body).jsonArray
                val runs = arr.mapNotNull { el ->
                    val o = el.jsonObject
                    val type = o["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (!type.contains("Run", ignoreCase = true)) return@mapNotNull null

                    val startLocal = o["start_date_local"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val isoDate = if (startLocal.length >= 10) startLocal.substring(0, 10) else return@mapNotNull null
                    val distMeters = o["distance"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                    if (distMeters <= 0.0) return@mapNotNull null

                    val distMi = ((distMeters / 1609.344) * 100.0).roundToInt() / 100.0
                    val movingSec = o["moving_time"]?.jsonPrimitive?.intOrNull
                        ?: o["elapsed_time"]?.jsonPrimitive?.intOrNull ?: 0
                    val durStr = if (movingSec > 0) VdotEngine.fmtHMSSeconds(movingSec) else ""

                    val hr = o["average_heartrate"]?.jsonPrimitive?.doubleOrNull?.roundToInt()?.toString().orEmpty()
                    val elevM = o["total_elevation_gain"]?.jsonPrimitive?.doubleOrNull
                    val elevFt = elevM?.let { (it * 3.28084).roundToInt().toString() }.orEmpty()

                    val name = o["name"]?.jsonPrimitive?.contentOrNull ?: "Intervals.icu Run"
                    val trainer = o["trainer"]?.jsonPrimitive?.booleanOrNull ?: false
                    val surface = when {
                        trainer || type.equals("VirtualRun", true) || name.contains("treadmill", true) -> "Treadmill"
                        type.equals("TrailRun", true) || name.contains("trail", true) -> "Trail"
                        name.contains("track", true) -> "Track"
                        else -> "Road"
                    }

                    IntervalsRunActivity(
                        id = o["id"]?.jsonPrimitive?.contentOrNull ?: "icu_${isoDate}_${distMi}",
                        isoDate = isoDate,
                        name = name,
                        distanceMi = distMi,
                        durationStr = durStr,
                        avgHr = hr,
                        elevGainFt = elevFt,
                        surface = surface
                    )
                }
                IntervalsSyncResult.Success(runs)
            }
        } catch (e: Exception) {
            IntervalsSyncResult.Error("Sync error: ${e.message ?: "Network failure"}")
        }
    }
}
