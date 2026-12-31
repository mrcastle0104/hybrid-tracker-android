package com.hybridtracker.app.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseRouteResult
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Mass
import com.hybridtracker.app.domain.VdotEngine
import com.hybridtracker.app.model.GpsPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToInt

data class HealthConnectRunSummary(
    val isoDate: String,
    val title: String,
    val distMi: Double,
    val durationStr: String,
    val avgHr: String,
    val routePoints: List<GpsPoint> = emptyList()
)

data class HealthConnectSyncPayload(
    val weightsByDate: Map<String, String>,
    val runs: List<HealthConnectRunSummary>
)

class HealthConnectManager(private val context: Context) {

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getWritePermission(WeightRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getWritePermission(DistanceRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class)
    )

    fun getAvailabilityStatus(): Int = HealthConnectClient.getSdkStatus(context)

    fun isAvailable(): Boolean = getAvailabilityStatus() == HealthConnectClient.SDK_AVAILABLE

    private fun getClientOrNull(): HealthConnectClient? =
        if (isAvailable()) HealthConnectClient.getOrCreate(context) else null

    suspend fun hasAllPermissions(): Boolean = withContext(Dispatchers.IO) {
        val client = getClientOrNull() ?: return@withContext false
        runCatching {
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(requiredPermissions)
        }.getOrDefault(false)
    }

    suspend fun pullData(startIso: String, endIso: String): Result<HealthConnectSyncPayload> =
        withContext(Dispatchers.IO) {
            val client = getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Health Connect is not installed or unavailable on this device"))

            runCatching {
                val zone = ZoneId.systemDefault()
                val startInstant = LocalDate.parse(startIso).atStartOfDay(zone).toInstant()
                val endInstant = LocalDate.parse(endIso).plusDays(1).atStartOfDay(zone).toInstant()
                val range = TimeRangeFilter.between(startInstant, endInstant)

                // 1. Read weigh-ins
                val weightResp = client.readRecords(
                    ReadRecordsRequest(WeightRecord::class, timeRangeFilter = range)
                )
                val weightsByDate = mutableMapOf<String, String>()
                weightResp.records.sortedBy { it.time }.forEach { rec ->
                    val iso = rec.time.atZone(zone).toLocalDate().toString()
                    weightsByDate[iso] = String.format(Locale.US, "%.1f", rec.weight.inPounds)
                }

                // 2. Read running exercise sessions
                val exResp = client.readRecords(
                    ReadRecordsRequest(ExerciseSessionRecord::class, timeRangeFilter = range)
                )
                val runs = mutableListOf<HealthConnectRunSummary>()
                for (session in exResp.records) {
                    val isRun = session.exerciseType == ExerciseSessionRecord.EXERCISE_TYPE_RUNNING ||
                        session.exerciseType == ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL
                    if (!isRun) continue

                    val subRange = TimeRangeFilter.between(session.startTime, session.endTime)
                    val distRecs = client.readRecords(
                        ReadRecordsRequest(DistanceRecord::class, timeRangeFilter = subRange)
                    ).records
                    val totalMeters = distRecs.sumOf { it.distance.inMeters }
                    val distMi = ((totalMeters / 1609.344) * 100.0).roundToInt() / 100.0

                    val hrRecs = client.readRecords(
                        ReadRecordsRequest(HeartRateRecord::class, timeRangeFilter = subRange)
                    ).records
                    val samples = hrRecs.flatMap { it.samples }.map { it.beatsPerMinute }
                    val avgHr = if (samples.isNotEmpty()) samples.average().roundToInt().toString() else ""

                    val routePts = when (val routeRes = session.exerciseRouteResult) {
                        is ExerciseRouteResult.Data -> IntervalsIcuClient.downsamplePoints(
                            routeRes.exerciseRoute.route.map { loc ->
                                GpsPoint(
                                    lat = loc.latitude,
                                    lon = loc.longitude,
                                    ele = loc.altitude?.inMeters ?: 0.0,
                                    ts = loc.time.toEpochMilli()
                                )
                            },
                            150
                        )
                        else -> emptyList()
                    }

                    val durSec = (session.endTime.epochSecond - session.startTime.epochSecond).toInt()
                    val iso = session.startTime.atZone(zone).toLocalDate().toString()
                    runs.add(
                        HealthConnectRunSummary(
                            isoDate = iso,
                            title = session.title ?: "Health Connect Run",
                            distMi = distMi,
                            durationStr = if (durSec > 0) VdotEngine.fmtHMSSeconds(durSec) else "",
                            avgHr = avgHr,
                            routePoints = routePts
                        )
                    )
                }

                HealthConnectSyncPayload(weightsByDate, runs)
            }
        }

    suspend fun writeWeighIn(isoDate: String, weightLbs: Double): Result<Unit> =
        withContext(Dispatchers.IO) {
            val client = getClientOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Health Connect unavailable"))
            runCatching {
                val zone = ZoneId.systemDefault()
                val time = LocalDate.parse(isoDate).atTime(7, 30).atZone(zone).toInstant()
                val offset = zone.rules.getOffset(time)
                val record = WeightRecord(
                    time = time,
                    zoneOffset = offset,
                    weight = Mass.pounds(weightLbs)
                )
                client.insertRecords(listOf(record))
                Unit
            }
        }

    suspend fun writeRunWorkout(
        isoDate: String,
        title: String,
        distMi: Double,
        durationMin: Double,
        isTreadmill: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val client = getClientOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Health Connect unavailable"))
        runCatching {
            val zone = ZoneId.systemDefault()
            val start = LocalDate.parse(isoDate).atTime(8, 0).atZone(zone).toInstant()
            val durSec = (durationMin * 60.0).roundToInt().coerceAtLeast(60)
            val end = start.plusSeconds(durSec.toLong())
            val offset: ZoneOffset = zone.rules.getOffset(start)

            val session = ExerciseSessionRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                exerciseType = if (isTreadmill) {
                    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL
                } else {
                    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
                },
                title = title
            )
            val records = mutableListOf<androidx.health.connect.client.records.Record>(session)
            if (distMi > 0.0) {
                records.add(
                    DistanceRecord(
                        startTime = start,
                        startZoneOffset = offset,
                        endTime = end,
                        endZoneOffset = offset,
                        distance = Length.miles(distMi)
                    )
                )
            }
            client.insertRecords(records)
            Unit
        }
    }
}
