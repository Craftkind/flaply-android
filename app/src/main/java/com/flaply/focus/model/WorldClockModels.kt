package com.flaply.focus.model

import androidx.compose.runtime.Immutable
import com.flaply.focus.nativecore.FlaplyNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

@Immutable
data class WorldCity(
    val id: String,
    val code: String,
    val name: String,
    val country: String,
    val zoneId: String,
    val latDeg: Float,
    val lonDeg: Float,
    val isCustom: Boolean = false
)

object WorldCityCatalog {
    val cities: List<WorldCity> = listOf(
        // Saudi Arabia & Gulf / Middle East
        WorldCity("ruh", "RUH", "Riyadh", "Saudi Arabia", "Asia/Riyadh", 24.7136f, 46.6753f),
        WorldCity("jed", "JED", "Jeddah", "Saudi Arabia", "Asia/Riyadh", 21.4858f, 39.1925f),
        WorldCity("mak", "MAK", "Makkah", "Saudi Arabia", "Asia/Riyadh", 21.3891f, 39.8579f),
        WorldCity("med", "MED", "Madinah", "Saudi Arabia", "Asia/Riyadh", 24.5247f, 39.5692f),
        WorldCity("dmm", "DMM", "Dammam", "Saudi Arabia", "Asia/Riyadh", 26.4207f, 50.0888f),
        WorldCity("dxb", "DXB", "Dubai", "UAE", "Asia/Dubai", 25.2048f, 55.2708f),
        WorldCity("auh", "AUH", "Abu Dhabi", "UAE", "Asia/Dubai", 24.4539f, 54.3773f),
        WorldCity("doh", "DOH", "Doha", "Qatar", "Asia/Qatar", 25.2854f, 51.5310f),
        WorldCity("kwi", "KWI", "Kuwait City", "Kuwait", "Asia/Kuwait", 29.3759f, 47.9774f),
        WorldCity("bah", "BAH", "Manama", "Bahrain", "Asia/Bahrain", 26.2285f, 50.5860f),
        WorldCity("mct", "MCT", "Muscat", "Oman", "Asia/Muscat", 23.5880f, 58.3829f),
        WorldCity("amm", "AMM", "Amman", "Jordan", "Asia/Amman", 31.9454f, 35.9284f),
        WorldCity("bey", "BEY", "Beirut", "Lebanon", "Asia/Beirut", 33.8938f, 35.5018f),
        WorldCity("thr", "THR", "Tehran", "Iran", "Asia/Tehran", 35.6892f, 51.3890f),
        WorldCity("ist", "IST", "Istanbul", "Turkey", "Europe/Istanbul", 41.0082f, 28.9784f),

        // South Asia
        WorldCity("bom", "BOM", "Mumbai", "India", "Asia/Kolkata", 19.0760f, 72.8777f),
        WorldCity("del", "DEL", "New Delhi", "India", "Asia/Kolkata", 28.6139f, 77.2090f),
        WorldCity("blr", "BLR", "Bengaluru", "India", "Asia/Kolkata", 12.9716f, 77.5946f),
        WorldCity("ccu", "CCU", "Kolkata", "India", "Asia/Kolkata", 22.5726f, 88.3639f),
        WorldCity("khi", "KHI", "Karachi", "Pakistan", "Asia/Karachi", 24.8607f, 67.0011f),
        WorldCity("lhe", "LHE", "Lahore", "Pakistan", "Asia/Karachi", 31.5204f, 74.3587f),
        WorldCity("dac", "DAC", "Dhaka", "Bangladesh", "Asia/Dhaka", 23.8103f, 90.4125f),
        WorldCity("cmb", "CMB", "Colombo", "Sri Lanka", "Asia/Colombo", 6.9271f, 79.8612f),

        // East & Southeast Asia
        WorldCity("sin", "SIN", "Singapore", "Singapore", "Asia/Singapore", 1.3521f, 103.8198f),
        WorldCity("kul", "KUL", "Kuala Lumpur", "Malaysia", "Asia/Kuala_Lumpur", 3.1390f, 101.6869f),
        WorldCity("bkk", "BKK", "Bangkok", "Thailand", "Asia/Bangkok", 13.7563f, 100.5018f),
        WorldCity("cgk", "JKT", "Jakarta", "Indonesia", "Asia/Jakarta", -6.2088f, 106.8456f),
        WorldCity("mnl", "MNL", "Manila", "Philippines", "Asia/Manila", 14.5995f, 120.9842f),
        WorldCity("hkg", "HKG", "Hong Kong", "China", "Asia/Hong_Kong", 22.3193f, 114.1694f),
        WorldCity("tpe", "TPE", "Taipei", "Taiwan", "Asia/Taipei", 25.0330f, 121.5654f),
        WorldCity("sha", "SHA", "Shanghai", "China", "Asia/Shanghai", 31.2304f, 121.4737f),
        WorldCity("bjs", "PEK", "Beijing", "China", "Asia/Shanghai", 39.9042f, 116.4074f),
        WorldCity("tyo", "TYO", "Tokyo", "Japan", "Asia/Tokyo", 35.6762f, 139.6503f),
        WorldCity("icn", "SEL", "Seoul", "South Korea", "Asia/Seoul", 37.5665f, 126.9780f),

        // Oceania
        WorldCity("per", "PER", "Perth", "Australia", "Australia/Perth", -31.9505f, 115.8605f),
        WorldCity("syd", "SYD", "Sydney", "Australia", "Australia/Sydney", -33.8688f, 151.2093f),
        WorldCity("mel", "MEL", "Melbourne", "Australia", "Australia/Melbourne", -37.8136f, 144.9631f),
        WorldCity("akl", "AKL", "Auckland", "New Zealand", "Pacific/Auckland", -36.8485f, 174.7633f),

        // Europe
        WorldCity("lhr", "LON", "London", "United Kingdom", "Europe/London", 51.5072f, -0.1276f),
        WorldCity("cdg", "PAR", "Paris", "France", "Europe/Paris", 48.8566f, 2.3522f),
        WorldCity("ber", "BER", "Berlin", "Germany", "Europe/Berlin", 52.5200f, 13.4050f),
        WorldCity("zrh", "ZRH", "Zurich", "Switzerland", "Europe/Zurich", 47.3769f, 8.5417f),
        WorldCity("ams", "AMS", "Amsterdam", "Netherlands", "Europe/Amsterdam", 52.3676f, 4.9041f),
        WorldCity("mad", "MAD", "Madrid", "Spain", "Europe/Madrid", 40.4168f, -3.7038f),
        WorldCity("rom", "ROM", "Rome", "Italy", "Europe/Rome", 41.9028f, 12.4964f),
        WorldCity("lis", "LIS", "Lisbon", "Portugal", "Europe/Lisbon", 38.7223f, -9.1393f),
        WorldCity("ath", "ATH", "Athens", "Greece", "Europe/Athens", 37.9838f, 23.7275f),
        WorldCity("sto", "STO", "Stockholm", "Sweden", "Europe/Stockholm", 59.3293f, 18.0686f),
        WorldCity("mow", "MOW", "Moscow", "Russia", "Europe/Moscow", 55.7558f, 37.6173f),

        // Africa
        WorldCity("cai", "CAI", "Cairo", "Egypt", "Africa/Cairo", 30.0444f, 31.2357f),
        WorldCity("cas", "CAS", "Casablanca", "Morocco", "Africa/Casablanca", 33.5731f, -7.5898f),
        WorldCity("los", "LOS", "Lagos", "Nigeria", "Africa/Lagos", 6.5244f, 3.3792f),
        WorldCity("nbo", "NBO", "Nairobi", "Kenya", "Africa/Nairobi", -1.2921f, 36.8219f),
        WorldCity("jnb", "JNB", "Johannesburg", "South Africa", "Africa/Johannesburg", -26.2041f, 28.0473f),

        // Americas
        WorldCity("nyc", "NYC", "New York", "United States", "America/New_York", 40.7128f, -74.0060f),
        WorldCity("yyz", "TOR", "Toronto", "Canada", "America/Toronto", 43.6532f, -79.3832f),
        WorldCity("ord", "CHI", "Chicago", "United States", "America/Chicago", 41.8781f, -87.6298f),
        WorldCity("mex", "MEX", "Mexico City", "Mexico", "America/Mexico_City", 19.4326f, -99.1332f),
        WorldCity("sfo", "SFO", "San Francisco", "United States", "America/Los_Angeles", 37.7749f, -122.4194f),
        WorldCity("lax", "LAX", "Los Angeles", "United States", "America/Los_Angeles", 34.0522f, -118.2437f),
        WorldCity("yvr", "YVR", "Vancouver", "Canada", "America/Vancouver", 49.2827f, -123.1207f),
        WorldCity("hnl", "HNL", "Honolulu", "United States", "Pacific/Honolulu", 21.3069f, -157.8583f),
        WorldCity("gru", "SAO", "São Paulo", "Brazil", "America/Sao_Paulo", -23.5505f, -46.6333f),
        WorldCity("bue", "BUE", "Buenos Aires", "Argentina", "America/Argentina/Buenos_Aires", -34.6037f, -58.3816f)
    )

    private val byId: Map<String, WorldCity> = cities.associateBy { it.id }

    fun allCities(customCities: List<WorldCity> = emptyList()): List<WorldCity> =
        if (customCities.isEmpty()) cities else customCities + cities

    fun findById(id: String, customCities: List<WorldCity> = emptyList()): WorldCity? =
        customCities.firstOrNull { it.id == id } ?: byId[id]

    fun resolveLocalCity(
        savedLocalCityId: String,
        deviceZoneId: String = TimeZone.getDefault().id,
        nowEpochMs: Long = System.currentTimeMillis(),
        customCities: List<WorldCity> = emptyList()
    ): WorldCity {
        if (savedLocalCityId.isNotEmpty()) {
            findById(savedLocalCityId, customCities)?.let { return it }
        }
        cities.firstOrNull { it.zoneId.equals(deviceZoneId, ignoreCase = true) }?.let { return it }
        val deviceOffset = TimeZone.getTimeZone(deviceZoneId).getOffset(nowEpochMs)
        cities.firstOrNull {
            TimeZone.getTimeZone(it.zoneId).getOffset(nowEpochMs) == deviceOffset
        }?.let { matching ->
            val shortName = deviceZoneId.substringAfterLast('/').replace('_', ' ')
            val code = shortName.filter { it.isLetter() }.take(3).uppercase(Locale.US).ifEmpty { matching.code }
            return WorldCity(
                id = "local_auto",
                code = code,
                name = shortName.ifEmpty { "Local" },
                country = "Local Time",
                zoneId = deviceZoneId,
                latDeg = matching.latDeg,
                lonDeg = matching.lonDeg
            )
        }
        return byId["bom"] ?: cities.first()
    }

    fun resolveRemoteCity(
        savedCityId: String,
        localCity: WorldCity,
        customCities: List<WorldCity> = emptyList()
    ): WorldCity {
        findById(savedCityId, customCities)?.let { return it }
        return if (localCity.zoneId != "Asia/Riyadh") {
            byId.getValue("ruh")
        } else {
            byId.getValue("lhr")
        }
    }

    fun filterCities(query: String, customCities: List<WorldCity> = emptyList()): List<WorldCity> {
        val pool = allCities(customCities)
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return pool
        val aliases = when (q) {
            "ksa", "saudi" -> listOf("saudi arabia")
            "uae", "emirates" -> listOf("uae", "dubai", "abu dhabi")
            "uk", "britain", "england" -> listOf("united kingdom", "london")
            "usa", "us", "america" -> listOf("united states")
            else -> listOf(q)
        }
        return pool.filter { city ->
            val n = city.name.lowercase(Locale.US)
            val c = city.country.lowercase(Locale.US)
            val code = city.code.lowercase(Locale.US)
            aliases.any { a -> n.contains(a) || c.contains(a) || code.contains(a) }
        }
    }

    fun makeCityCode(name: String): String {
        val letters = name.filter { it.isLetter() }.uppercase(Locale.US)
        return letters.take(3).padEnd(3, 'X')
    }
}

object OnlineCitySearchService {
    /**
     * Searches cities worldwide using Open-Meteo's free, keyless HTTPS Geocoding API.
     * Returns real IANA timezone IDs and lat/lon coordinates ready for offline solar calculations.
     */
    suspend fun search(query: String): Result<List<WorldCity>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext Result.success(emptyList())
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=15&language=en&format=json")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7_000
                readTimeout = 7_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("HTTP $code")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                val results = root.optJSONArray("results") ?: return@runCatching emptyList()
                val out = mutableListOf<WorldCity>()
                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    val tz = obj.optString("timezone", "")
                    val name = obj.optString("name", "").trim()
                    if (tz.isEmpty() || name.isEmpty()) continue
                    val geoId = obj.optLong("id", i.toLong())
                    val country = obj.optString("country", "").trim()
                    val admin1 = obj.optString("admin1", "").trim()
                    val displayCountry = when {
                        admin1.isNotEmpty() && country.isNotEmpty() && !admin1.equals(name, ignoreCase = true) ->
                            "$admin1, $country"
                        country.isNotEmpty() -> country
                        else -> tz.substringBefore('/')
                    }
                    out.add(
                        WorldCity(
                            id = "custom_$geoId",
                            code = WorldCityCatalog.makeCityCode(name),
                            name = name,
                            country = displayCountry,
                            zoneId = tz,
                            latDeg = obj.optDouble("latitude", 0.0).toFloat(),
                            lonDeg = obj.optDouble("longitude", 0.0).toFloat(),
                            isCustom = true
                        )
                    )
                }
                out
            } finally {
                conn.disconnect()
            }
        }
    }
}

@Immutable
data class SolarTimes(
    val sunriseMin: Int,
    val sunsetMin: Int,
    val status: Int
) {
    val isPolarDay: Boolean get() = status == STATUS_POLAR_DAY
    val isPolarNight: Boolean get() = status == STATUS_POLAR_NIGHT

    fun isDaylightAt(localMinuteOfDay: Int): Boolean = when (status) {
        STATUS_POLAR_DAY -> true
        STATUS_POLAR_NIGHT -> false
        else -> {
            val m = Math.floorMod(localMinuteOfDay, 1440)
            if (sunriseMin <= sunsetMin) {
                m in sunriseMin until sunsetMin
            } else {
                m >= sunriseMin || m < sunsetMin
            }
        }
    }

    fun daylightDurationMinutes(): Int = when (status) {
        STATUS_POLAR_DAY -> 1440
        STATUS_POLAR_NIGHT -> 0
        else -> if (sunsetMin >= sunriseMin) sunsetMin - sunriseMin else (1440 - sunriseMin) + sunsetMin
    }

    fun sunFractionAt(localMinuteOfDay: Int): Float? {
        if (!isDaylightAt(localMinuteOfDay)) return null
        if (status == STATUS_POLAR_DAY) return (Math.floorMod(localMinuteOfDay, 1440) / 1440f).coerceIn(0f, 1f)
        val dur = daylightDurationMinutes().coerceAtLeast(1)
        val m = Math.floorMod(localMinuteOfDay, 1440)
        val elapsed = if (m >= sunriseMin) m - sunriseMin else (1440 - sunriseMin) + m
        return (elapsed.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    }

    companion object {
        const val STATUS_NORMAL = 0
        const val STATUS_POLAR_DAY = 1
        const val STATUS_POLAR_NIGHT = 2
    }
}

object WorldClockSolarHelper {

    fun compute(
        city: WorldCity,
        epochMillis: Long,
        zone: TimeZone = TimeZone.getTimeZone(city.zoneId)
    ): SolarTimes {
        val cal = Calendar.getInstance(zone).apply { timeInMillis = epochMillis }
        val year = cal.get(Calendar.YEAR)
        val monthOneBased = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val tzOffsetMinutes = zone.getOffset(epochMillis) / 60_000

        FlaplyNative.computeSolarTimes(
            year = year,
            month = monthOneBased,
            day = day,
            latDeg = city.latDeg,
            lonDeg = city.lonDeg,
            tzOffsetMinutes = tzOffsetMinutes
        )?.let { (sunrise, sunset, status) ->
            return SolarTimes(sunrise, sunset, status)
        }
        return computeJvmFallback(year, monthOneBased, day, city.latDeg, city.lonDeg, tzOffsetMinutes)
    }

    internal fun computeJvmFallback(
        year: Int,
        monthOneBased: Int,
        day: Int,
        latDeg: Float,
        lonDeg: Float,
        tzOffsetMinutes: Int
    ): SolarTimes {
        val isLeap = (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
        val daysInMonth = intArrayOf(31, if (isLeap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        val m = monthOneBased.coerceIn(1, 12)
        var doy = day.coerceIn(1, daysInMonth[m - 1])
        for (i in 0 until m - 1) doy += daysInMonth[i]
        val totalDays = if (isLeap) 366.0 else 365.0
        val gamma = (2.0 * PI / totalDays) * (doy - 1.0)

        val eqTime = 229.18 * (
            0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
                0.014615 * cos(2.0 * gamma) - 0.040849 * sin(2.0 * gamma)
            )
        val decl = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) + 0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) + 0.00148 * sin(3.0 * gamma)

        val latRad = Math.toRadians(latDeg.toDouble().coerceIn(-89.0, 89.0))
        val zenithRad = Math.toRadians(90.833)
        val cosHa = (cos(zenithRad) / (cos(latRad) * cos(decl))) - tan(latRad) * tan(decl)

        if (cosHa < -1.0) return SolarTimes(0, 1440, SolarTimes.STATUS_POLAR_DAY)
        if (cosHa > 1.0) return SolarTimes(720, 720, SolarTimes.STATUS_POLAR_NIGHT)

        val haDeg = Math.toDegrees(acos(cosHa))
        val tz = tzOffsetMinutes.toDouble()
        val sunriseUtc = 720.0 - 4.0 * (lonDeg + haDeg) - eqTime
        val sunsetUtc = 720.0 - 4.0 * (lonDeg - haDeg) - eqTime
        val sunriseLocal = Math.floorMod((sunriseUtc + tz).roundToInt(), 1440)
        val sunsetLocal = Math.floorMod((sunsetUtc + tz).roundToInt(), 1440)
        return SolarTimes(sunriseLocal, sunsetLocal, SolarTimes.STATUS_NORMAL)
    }

    fun formatMinutesOfDay(minuteOfDay: Int, use24Hour: Boolean): String {
        val m = Math.floorMod(minuteOfDay, 1440)
        val hh = m / 60
        val mm = m % 60
        return if (use24Hour) {
            String.format(Locale.US, "%02d:%02d", hh, mm)
        } else {
            val h12 = when {
                hh == 0 -> 12
                hh > 12 -> hh - 12
                else -> hh
            }
            val suf = if (hh < 12) "a" else "p"
            String.format(Locale.US, "%d:%02d%s", h12, mm, suf)
        }
    }

    fun formatOffsetDiff(diffMinutes: Int): String {
        if (diffMinutes == 0) return "SAME TIME"
        val sign = if (diffMinutes > 0) "+" else "−"
        val abs = kotlin.math.abs(diffMinutes)
        val h = abs / 60
        val m = abs % 60
        return if (m == 0) "${sign}${h}H" else "${sign}${h}H ${m}M"
    }

    fun formatDayShift(localCal: Calendar, remoteCal: Calendar): String {
        val localKey = localCal.get(Calendar.YEAR) * 1000 + localCal.get(Calendar.DAY_OF_YEAR)
        val remoteKey = remoteCal.get(Calendar.YEAR) * 1000 + remoteCal.get(Calendar.DAY_OF_YEAR)
        return when {
            remoteKey > localKey -> "TOMORROW"
            remoteKey < localKey -> "YESTERDAY"
            else -> "TODAY"
        }
    }
}
