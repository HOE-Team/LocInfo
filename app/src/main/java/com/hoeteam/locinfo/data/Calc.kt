package com.hoeteam.locinfo.data

import com.hoeteam.locinfo.network.UtcTimeData
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.*

object Calc {

    /**
     * 综合天文计算入口
     */
    fun calculateAstronomy(timeData: UtcTimeData, locationData: LocationData): AstronomyResult {
        val jd = getJulianDay(timeData.year, timeData.month, timeData.day, timeData.hour, timeData.minute, timeData.second, timeData.millisecond)
        
        val solar = calculateSolar(timeData, locationData)
        val twilight = calculateTwilight(timeData, locationData)
        val moon = calculateMoon(jd)
        val eclipse = checkEclipse(moon)
        val polaris = if (locationData.latitude >= 0) locationData.latitude else 0.0

        return AstronomyResult(solar, moon, twilight, eclipse, polaris)
    }

    private fun calculateSolar(timeData: UtcTimeData, locationData: LocationData): SolarResult {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        calendar.set(timeData.year, timeData.month - 1, timeData.day)
        val n = calendar.get(Calendar.DAY_OF_YEAR).toDouble()
        val x = locationData.timezoneOffset
        val tLocal = timeData.hour + timeData.minute / 60.0 + (timeData.second + timeData.millisecond / 1000.0) / 3600.0 + x
        
        val phiRad = Math.toRadians(locationData.latitude)
        val delta = 23.45 * sin(Math.toRadians(360.0 / 365.0 * (284.0 + n)))
        val deltaRad = Math.toRadians(delta)
        val b = Math.toRadians(360.0 / 365.0 * (n - 81.0))
        val et = 9.87 * sin(2.0 * b) - 7.53 * cos(b) - 1.5 * sin(b)
        val tst = tLocal + (4.0 * (locationData.longitude - 15.0 * x) + et) / 60.0
        val omega = 15.0 * (tst - 12.0)
        val omegaRad = Math.toRadians(omega)

        val sinAlpha = sin(phiRad) * sin(deltaRad) + cos(phiRad) * cos(deltaRad) * cos(omegaRad)
        val alphaRad = asin(sinAlpha.coerceIn(-1.0, 1.0))
        val alphaDeg = Math.toDegrees(alphaRad)

        val cosAlpha = cos(alphaRad)
        val divisor = cosAlpha * cos(phiRad)
        var gammaDeg = if (abs(divisor) < 1e-7) {
            if (locationData.latitude > 0) 180.0 else 0.0
        } else {
            val cosGamma = (sin(deltaRad) - sin(alphaRad) * sin(phiRad)) / divisor
            val rawGamma = Math.toDegrees(acos(cosGamma.coerceIn(-1.0, 1.0)))
            if (tst > 12.0) 360.0 - rawGamma else rawGamma
        }

        return SolarResult(toDMS(gammaDeg), toDMS(alphaDeg), toDMS(23.45), gammaDeg, alphaDeg)
    }

    private fun calculateTwilight(timeData: UtcTimeData, loc: LocationData): TwilightResult {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        calendar.set(timeData.year, timeData.month - 1, timeData.day)
        val n = calendar.get(Calendar.DAY_OF_YEAR).toDouble()
        val delta = 23.45 * sin(Math.toRadians(360.0 / 365.0 * (284.0 + n)))
        val deltaRad = Math.toRadians(delta)
        val phiRad = Math.toRadians(loc.latitude)
        val b = Math.toRadians(360.0 / 365.0 * (n - 81.0))
        val et = 9.87 * sin(2.0 * b) - 7.53 * cos(b) - 1.5 * sin(b)
        val lonCorr = (4.0 * (loc.longitude - 15.0 * loc.timezoneOffset) + et) / 60.0

        fun getTime(h: Double): Pair<String?, String?> {
            val hRad = Math.toRadians(h)
            val cosH = (sin(hRad) - sin(phiRad) * sin(deltaRad)) / (cos(phiRad) * cos(deltaRad))
            if (cosH > 1) return "极夜" to "极夜"
            if (cosH < -1) return "极昼" to "极昼"
            val hHours = Math.toDegrees(acos(cosH)) / 15.0
            fun format(tst: Double): String {
                val localTime = (tst - lonCorr + 24.0) % 24.0
                val hour = floor(localTime).toInt()
                val min = floor((localTime - hour) * 60.0).toInt()
                return String.format("%02d:%02d", hour, min)
            }
            return format(12.0 - hHours) to format(12.0 + hHours)
        }

        val sun = getTime(-0.8333)
        val civil = getTime(-6.0)
        val nautical = getTime(-12.0)
        val astro = getTime(-18.0)

        return TwilightResult(sun.first, sun.second, civil.first, civil.second, 
                              nautical.first, nautical.second, astro.first, astro.second)
    }

    private fun calculateMoon(jd: Double): MoonResult {
        val cycle = 29.53058867
        var age = (jd - 2451550.1) % cycle
        if (age < 0) age += cycle
        val phaseAngle = (age / cycle) * 360.0
        val name = when (phaseAngle) {
            in 0.0..11.25, in 348.75..360.0 -> "新月 (New Moon)"
            in 11.25..78.75 -> "娥眉月 (Waxing Crescent)"
            in 78.75..101.25 -> "上弦月 (First Quarter)"
            in 101.25..168.75 -> "盈凸月 (Waxing Gibbous)"
            in 168.75..191.25 -> "满月 (Full Moon)"
            in 191.25..258.75 -> "亏凸月 (Waning Gibbous)"
            in 258.75..281.25 -> "下弦月 (Last Quarter)"
            else -> "残月 (Waning Crescent)"
        }
        val illumination = (1 - cos(Math.toRadians(phaseAngle))) / 2.0 * 100.0
        return MoonResult(age, name, phaseAngle, illumination)
    }

    private fun checkEclipse(moon: MoonResult): EclipseResult {
        val f = (moon.phaseAge / 27.21222) * 360.0
        val beta = 5.14 * sin(Math.toRadians(f))
        return when {
            (moon.phaseAngle < 15.0 || moon.phaseAngle > 345.0) && abs(beta) < 1.5 -> 
                EclipseResult(true, "日食预警", "月球接近黄道交点，可能观测到日食现象")
            abs(moon.phaseAngle - 180.0) < 15.0 && abs(beta) < 1.0 -> 
                EclipseResult(true, "月食预警", "地影覆盖月球交点，可能观测到月食现象")
            else -> EclipseResult(false, "无", "当前无食相几何条件")
        }
    }

    fun getJulianDay(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int, ms: Int): Double {
        var y = year
        var m = month
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        val jd12h = floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
        val dayFraction = (hour - 12.0) / 24.0 + minute / 1440.0 + (second + ms / 1000.0) / 86400.0
        return jd12h + dayFraction
    }

    fun toDMS(decimalDegrees: Double): DMS {
        val absDeg = abs(decimalDegrees)
        val d = floor(absDeg).toInt()
        val m = floor((absDeg - d) * 60.0).toInt()
        val s = (absDeg - d - m / 60.0) * 3600.0
        return DMS(if (decimalDegrees < 0) -d else d, m, s)
    }
}
