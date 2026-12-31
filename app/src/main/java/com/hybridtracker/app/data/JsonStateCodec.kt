package com.hybridtracker.app.data

import com.hybridtracker.app.domain.DefaultPlanBuilder
import com.hybridtracker.app.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

/**
 * Handles serialization and cross-compatibility with the web app's
 * `hybrid_tracker_v14_state` JSON backup format (including tuple-style splits `["main","sub","tag"]`
 * and web override objects).
 */
object JsonStateCodec {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        isLenient = true
    }

    fun encodeState(state: UserAppState): String = json.encodeToString(state)

    fun decodeState(raw: String): UserAppState {
        // First try direct native decode
        runCatching {
            val native = json.decodeFromString<UserAppState>(raw)
            return ensureDefaults(native)
        }
        // Fallback: parse web app hybrid_tracker_v14_state JSON cleanly
        val root = json.parseToJsonElement(raw).jsonObject
        val base = UserAppState(regimens = listOf(DefaultPlanBuilder.getDefaultRegimen()))

        val theme = root["theme"]?.jsonPrimitive?.contentOrNull ?: base.theme
        val tab = root["tab"]?.jsonPrimitive?.contentOrNull ?: base.tab
        val wk = root["wk"]?.jsonPrimitive?.intOrNull ?: base.wk
        val di = root["di"]?.jsonPrimitive?.intOrNull ?: base.di
        val seg = root["seg"]?.jsonPrimitive?.contentOrNull ?: base.seg
        val mode = root["mode"]?.jsonPrimitive?.contentOrNull ?: base.mode
        val rpe = root["rpe"]?.jsonPrimitive?.booleanOrNull ?: base.rpe
        val qeMode = root["qeMode"]?.jsonPrimitive?.booleanOrNull ?: base.qeMode
        val audWk = root["audWk"]?.jsonPrimitive?.intOrNull ?: wk

        val titlesObj = root["titles"]?.jsonObject
        val titles = if (titlesObj != null) {
            TitleConfig(
                appTitle = titlesObj["appTitle"]?.jsonPrimitive?.contentOrNull ?: base.titles.appTitle,
                countdownLbl = titlesObj["countdownLbl"]?.jsonPrimitive?.contentOrNull ?: base.titles.countdownLbl,
                weighInLbl = titlesObj["weighInLbl"]?.jsonPrimitive?.contentOrNull ?: base.titles.weighInLbl,
                navToday = titlesObj["navToday"]?.jsonPrimitive?.contentOrNull ?: base.titles.navToday,
                navPlan = titlesObj["navPlan"]?.jsonPrimitive?.contentOrNull ?: base.titles.navPlan,
                navCoach = titlesObj["navCoach"]?.jsonPrimitive?.contentOrNull ?: base.titles.navCoach,
                navSettings = titlesObj["navSettings"]?.jsonPrimitive?.contentOrNull ?: base.titles.navSettings,
                planTitle = titlesObj["planTitle"]?.jsonPrimitive?.contentOrNull ?: base.titles.planTitle,
                coachTitle = titlesObj["coachTitle"]?.jsonPrimitive?.contentOrNull ?: base.titles.coachTitle,
                settingsTitle = titlesObj["settingsTitle"]?.jsonPrimitive?.contentOrNull ?: base.titles.settingsTitle
            )
        } else base.titles

        val wkTitles = root["wkTitles"]?.jsonObject?.mapValues {
            it.value.jsonPrimitive.contentOrNull.orEmpty()
        } ?: emptyMap()

        val transObj = root["trans"]?.jsonObject
        val trans = if (transObj != null) {
            TransitionConfig(
                nav = transObj["nav"]?.jsonPrimitive?.intOrNull ?: 280,
                seg = transObj["seg"]?.jsonPrimitive?.intOrNull ?: 260,
                acc = transObj["acc"]?.jsonPrimitive?.intOrNull ?: 280,
                menu = transObj["menu"]?.jsonPrimitive?.intOrNull ?: 210,
                modal = transObj["modal"]?.jsonPrimitive?.intOrNull ?: 260,
                mult = transObj["mult"]?.jsonPrimitive?.floatOrNull ?: 1.0f
            )
        } else base.trans

        val ttObj = root["tt"]?.jsonObject
        val tt = if (ttObj != null) {
            TimeTrialState(
                on = ttObj["on"]?.jsonPrimitive?.booleanOrNull ?: false,
                time = ttObj["time"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                vdot = ttObj["vdot"]?.jsonPrimitive?.doubleOrNull ?: 32.5,
                cap = ttObj["cap"]?.jsonPrimitive?.booleanOrNull ?: true
            )
        } else base.tt

        val weights = root["weights"]?.jsonObject?.mapValues {
            it.value.jsonPrimitive.contentOrNull.orEmpty()
        } ?: emptyMap()

        val aud = root["aud"]?.jsonObject?.mapValues { (_, v) ->
            val o = v.jsonObject
            ReadinessAudit(
                s = o["s"]?.jsonPrimitive?.intOrNull ?: 4,
                j = o["j"]?.jsonPrimitive?.intOrNull ?: 4
            )
        } ?: emptyMap()

        val shoes = root["shoes"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            Shoe(
                id = id,
                name = o["name"]?.jsonPrimitive?.contentOrNull ?: "Daily Trainer",
                baseMi = o["baseMi"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                mi = o["mi"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                max = o["max"]?.jsonPrimitive?.doubleOrNull ?: 350.0
            )
        }?.takeIf { it.isNotEmpty() } ?: base.shoes

        val logs = root["logs"]?.jsonObject?.mapValues { (_, v) ->
            val o = v.jsonObject
            val setsMap = o["sets"]?.jsonObject?.mapValues { (_, sv) ->
                val so = sv.jsonObject
                SetLog(
                    lbs = so["lbs"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    reps = so["reps"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    done = so["done"]?.jsonPrimitive?.booleanOrNull ?: false
                )
            } ?: emptyMap()
            val swapsMap = o["swaps"]?.jsonObject?.mapValues { (_, swv) ->
                val swo = swv.jsonObject
                SwapState(
                    isCustom = swo["isCustom"]?.jsonPrimitive?.booleanOrNull ?: false,
                    name = swo["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    custom = swo["custom"]?.jsonPrimitive?.contentOrNull.orEmpty()
                )
            } ?: emptyMap()
            val mobMap = o["mob"]?.jsonObject?.mapNotNull { (k, mv) ->
                val idx = k.toIntOrNull() ?: return@mapNotNull null
                idx to (mv.jsonPrimitive.booleanOrNull ?: false)
            }?.toMap() ?: emptyMap()
            val feelList = o["actFeel"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
            val routePts = parseRouteFromWebLog(o)

            DayLog(
                runDone = o["runDone"]?.jsonPrimitive?.booleanOrNull ?: false,
                shoeId = o["shoeId"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                runNote = o["runNote"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                actDist = o["actDist"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                actTime = o["actTime"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                actHr = o["actHr"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                actElev = o["actElev"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                actRpe = o["actRpe"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                actSurf = o["actSurf"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                actFeel = feelList,
                sets = setsMap,
                swaps = swapsMap,
                mob = mobMap,
                routePoints = routePts
            )
        } ?: emptyMap()

        val ovr = root["ovr"]?.jsonObject?.mapValues { (_, v) ->
            val o = v.jsonObject
            val hasRun = o.containsKey("run")
            val run = if (hasRun && o["run"] !is JsonNull) parseWebRun(o["run"]!!.jsonObject) else null
            val hasLift = o.containsKey("lift")
            val lift = if (hasLift && o["lift"] !is JsonNull) parseWebLift(o["lift"]!!.jsonObject) else null
            DayOverride(
                hasRunOverride = hasRun,
                run = run,
                hasLiftOverride = hasLift,
                lift = lift
            )
        } ?: emptyMap()

        return ensureDefaults(
            base.copy(
                theme = theme,
                tab = tab,
                wk = wk,
                di = di,
                seg = seg,
                mode = mode,
                rpe = rpe,
                qeMode = qeMode,
                titles = titles,
                wkTitles = wkTitles,
                trans = trans,
                tt = tt,
                weights = weights,
                audWk = audWk,
                aud = aud,
                shoes = shoes,
                ovr = ovr,
                logs = logs,
                lastModified = System.currentTimeMillis()
            )
        )
    }

    private fun parseWebRun(o: JsonObject): RunSession {
        val splits = o["splits"]?.jsonArray?.mapNotNull { el ->
            when (el) {
                is JsonArray -> RunSplit(
                    main = el.getOrNull(0)?.jsonPrimitive?.contentOrNull.orEmpty(),
                    sub = el.getOrNull(1)?.jsonPrimitive?.contentOrNull.orEmpty(),
                    tag = el.getOrNull(2)?.jsonPrimitive?.contentOrNull ?: "RUN"
                )
                is JsonObject -> RunSplit(
                    main = el["main"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    sub = el["sub"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    tag = el["tag"]?.jsonPrimitive?.contentOrNull ?: "RUN"
                )
                else -> null
            }
        } ?: emptyList()
        val bars = o["bars"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull } ?: listOf(40, 60, 80, 40)
        return RunSession(
            type = o["type"]?.jsonPrimitive?.contentOrNull ?: "RUN",
            col = o["col"]?.jsonPrimitive?.contentOrNull ?: "#22c55e",
            title = o["title"]?.jsonPrimitive?.contentOrNull ?: "Custom Run",
            mi = o["mi"]?.jsonPrimitive?.doubleOrNull ?: 3.0,
            dur = o["dur"]?.jsonPrimitive?.contentOrNull ?: "35m",
            ceil = o["ceil"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            brief = o["brief"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            splits = splits,
            bars = bars,
            hasTT = o["hasTT"]?.jsonPrimitive?.booleanOrNull ?: false,
            vdotWeek = o["vdotWeek"]?.jsonPrimitive?.booleanOrNull ?: false,
            defRpe = o["defRpe"]?.jsonPrimitive?.booleanOrNull ?: false
        )
    }

    private fun parseWebLift(o: JsonObject): LiftSession {
        val items = o["items"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
        val exList = o["ex"]?.jsonArray?.mapNotNull { el ->
            val eo = el.jsonObject
            ExerciseSpec(
                id = eo["id"]?.jsonPrimitive?.contentOrNull ?: "ex_${System.currentTimeMillis()}",
                name = eo["name"]?.jsonPrimitive?.contentOrNull ?: "Exercise",
                role = eo["role"]?.jsonPrimitive?.contentOrNull ?: "Hypertrophy",
                sets = eo["sets"]?.jsonPrimitive?.intOrNull ?: 3,
                reps = eo["reps"]?.jsonPrimitive?.contentOrNull ?: "10-12",
                rpe = eo["rpe"]?.jsonPrimitive?.contentOrNull ?: "8",
                rest = eo["rest"]?.jsonPrimitive?.intOrNull ?: 90,
                bo = eo["bo"]?.jsonPrimitive?.booleanOrNull ?: false,
                grp = eo["grp"]?.jsonPrimitive?.contentOrNull ?: "hPush"
            )
        } ?: emptyList()
        return LiftSession(
            title = o["title"]?.jsonPrimitive?.contentOrNull ?: "Strength Session",
            ban = o["ban"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            mob = o["mob"]?.jsonPrimitive?.booleanOrNull ?: false,
            optFlush = o["optFlush"]?.jsonPrimitive?.booleanOrNull ?: false,
            items = items,
            ex = exList
        )
    }

    private fun parseRouteFromWebLog(o: JsonObject): List<GpsPoint> {
        val arrayKeys = listOf("routePoints", "routePts", "latlngs", "route", "icuRoute")
        for (k in arrayKeys) {
            val el = o[k] ?: continue
            if (el is JsonArray) {
                val parsed = el.mapNotNull { item ->
                    when (item) {
                        is JsonArray -> {
                            if (item.size >= 2) {
                                val lat = item[0].jsonPrimitive.doubleOrNull
                                val lon = item[1].jsonPrimitive.doubleOrNull
                                if (lat != null && lon != null) GpsPoint(lat = lat, lon = lon) else null
                            } else null
                        }
                        is JsonObject -> {
                            val lat = item["lat"]?.jsonPrimitive?.doubleOrNull
                            val lon = item["lon"]?.jsonPrimitive?.doubleOrNull
                                ?: item["lng"]?.jsonPrimitive?.doubleOrNull
                            if (lat != null && lon != null) {
                                GpsPoint(
                                    lat = lat,
                                    lon = lon,
                                    ele = item["ele"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                                    ts = item["ts"]?.jsonPrimitive?.longOrNull ?: 0L
                                )
                            } else null
                        }
                        else -> null
                    }
                }
                if (parsed.size >= 2) return IntervalsIcuClient.downsamplePoints(parsed, 150)
            } else if (el is JsonPrimitive && el.isString) {
                val svgPts = parseSvgPathPoints(el.content)
                if (svgPts.size >= 2) return IntervalsIcuClient.downsamplePoints(svgPts, 150)
            }
        }
        val svgKeys = listOf("routeSvg", "actRoute", "routePath")
        for (k in svgKeys) {
            val raw = o[k]?.jsonPrimitive?.contentOrNull ?: continue
            val svgPts = parseSvgPathPoints(raw)
            if (svgPts.size >= 2) return IntervalsIcuClient.downsamplePoints(svgPts, 150)
        }
        return emptyList()
    }

    private fun parseSvgPathPoints(raw: String): List<GpsPoint> {
        val pairRegex = Regex("""(-?\d+(?:\.\d+)?)\s*[, ]\s*(-?\d+(?:\.\d+)?)""")
        return pairRegex.findAll(raw).mapNotNull { m ->
            val x = m.groupValues[1].toDoubleOrNull() ?: return@mapNotNull null
            val y = m.groupValues[2].toDoubleOrNull() ?: return@mapNotNull null
            // SVG Y grows downward; invert so north/up is preserved in GpsRouteWatermark
            GpsPoint(lat = -y, lon = x)
        }.toList()
    }

    fun ensureDefaults(state: UserAppState): UserAppState {
        val regs = if (state.regimens.isEmpty()) {
            listOf(DefaultPlanBuilder.getDefaultRegimen())
        } else {
            state.regimens
        }
        val activeId = if (regs.any { it.id == state.activeRegimenId }) {
            state.activeRegimenId
        } else {
            regs.first().id
        }
        val shoes = state.shoes.ifEmpty {
            listOf(Shoe("sh_1", "Daily Trainer", 0.0, 0.0, 350.0))
        }
        return state.copy(regimens = regs, activeRegimenId = activeId, shoes = shoes)
    }

    fun hasUserData(state: UserAppState): Boolean =
        state.logs.isNotEmpty() || state.weights.isNotEmpty() || state.ovr.isNotEmpty() || state.tt.on
}
