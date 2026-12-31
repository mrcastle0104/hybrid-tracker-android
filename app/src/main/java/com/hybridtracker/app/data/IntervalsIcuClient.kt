package com.hybridtracker.app.data

import com.hybridtracker.app.domain.VdotEngine
import com.hybridtracker.app.model.GpsPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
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
    val surface: String,
    val routePoints: List<GpsPoint> = emptyList()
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

                    val actId = o["id"]?.jsonPrimitive?.contentOrNull ?: "icu_${isoDate}_${distMi}"
                    val streamTypes = o["stream_types"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
                    val mightHaveRoute = streamTypes.isEmpty() || streamTypes.contains("latlng")
                    val routePts = if (mightHaveRoute && !actId.startsWith("icu_")) {
                        fetchActivityRoute(actId, authHeader)
                    } else {
                        emptyList()
                    }

                    IntervalsRunActivity(
                        id = actId,
                        isoDate = isoDate,
                        name = name,
                        distanceMi = distMi,
                        durationStr = durStr,
                        avgHr = hr,
                        elevGainFt = elevFt,
                        surface = surface,
                        routePoints = routePts
                    )
                }
                IntervalsSyncResult.Success(runs)
            }
        } catch (e: Exception) {
            IntervalsSyncResult.Error("Sync error: ${e.message ?: "Network failure"}")
        }
    }

    /**
     * Fetches GPS lat/lon coordinates for an Intervals.icu activity via `/map`
     * (with `/streams.json?types=latlng` fallback) and downsamples to ~150 points.
     */
    private fun fetchActivityRoute(activityId: String, authHeader: String): List<GpsPoint> {
        val fromMap = runCatching {
            val req = Request.Builder()
                .url("https://intervals.icu/api/v1/activity/$activityId/map")
                .header("Authorization", authHeader)
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@runCatching emptyList()
                val root = JsonStateCodec.json.parseToJsonElement(body).jsonObject
                val latlngs = root["latlngs"]?.jsonArray ?: return@runCatching emptyList()
                parseLatLngArray(latlngs)
            }
        }.getOrDefault(emptyList())

        if (fromMap.size >= 2) return downsamplePoints(fromMap, 150)

        val fromStreams = runCatching {
            val req = Request.Builder()
                .url("https://intervals.icu/api/v1/activity/$activityId/streams.json?types=latlng")
                .header("Authorization", authHeader)
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@runCatching emptyList()
                val el = JsonStateCodec.json.parseToJsonElement(body)
                val dataArr = when (el) {
                    is JsonArray -> el.firstOrNull {
                        it is JsonObject && it["type"]?.jsonPrimitive?.contentOrNull == "latlng"
                    }?.jsonObject?.get("data")?.jsonArray
                    is JsonObject -> el["latlng"]?.jsonObject?.get("data")?.jsonArray
                        ?: el["latlng"]?.jsonArray
                    else -> null
                } ?: return@runCatching emptyList()
                parseLatLngArray(dataArr)
            }
        }.getOrDefault(emptyList())

        return downsamplePoints(fromStreams, 150)
    }

    companion object {
        fun parseLatLngArray(arr: JsonArray): List<GpsPoint> {
            return arr.mapNotNull { entry ->
                val pair = entry as? JsonArray ?: return@mapNotNull null
                if (pair.size < 2) return@mapNotNull null
                val lat = pair[0].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
                val lon = pair[1].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
                if (lat == 0.0 && lon == 0.0) return@mapNotNull null
                GpsPoint(lat = lat, lon = lon)
            }
        }

        fun downsamplePoints(points: List<GpsPoint>, maxPoints: Int = 150): List<GpsPoint> {
            if (points.size <= maxPoints) return points
            val result = ArrayList<GpsPoint>(maxPoints)
            val step = (points.size - 1).toDouble() / (maxPoints - 1).toDouble()
            for (i in 0 until maxPoints) {
                val idx = (i * step).roundToInt().coerceIn(0, points.lastIndex)
                result.add(points[idx])
            }
            return result
        }
    }
}
