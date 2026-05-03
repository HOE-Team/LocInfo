package com.hoeteam.locinfo.data

import com.hoeteam.locinfo.network.UtcTimeData
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.*

object Calc {

    /**
     * 核心计算逻辑：采用您提供的基于真太阳时 (TST) 和时区修正 (x) 的算法方案。
     */
    fun calculate(timeData: UtcTimeData, locationData: LocationData): SolarResult {
        // N: 该日期在一年中的序数 (1月1日为1)
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        calendar.set(timeData.year, timeData.month - 1, timeData.day)
        val n = calendar.get(Calendar.DAY_OF_YEAR).toDouble()

        // T: 当地时区 x 的标准时间 (十进制小时)
        // timeData 是 UTC 时间，T = UTC_hour + timezoneOffset
        val x = locationData.timezoneOffset
        val tUtc = timeData.hour + timeData.minute / 60.0 + (timeData.second + timeData.millisecond / 1000.0) / 3600.0
        val tLocal = tUtc + x

        // 获取高精度的黄赤交角 (Obliquity) 供结果展示
        val jd = getJulianDay(timeData.year, timeData.month, timeData.day, timeData.hour, timeData.minute, timeData.second, timeData.millisecond)
        val tCentury = (jd - 2451545.0) / 36525.0
        val epsDeg = (84381.448 - 46.8150 * tCentury) / 3600.0

        // 执行核心物理计算
        return calculateByPlan(
            phi = locationData.latitude,
            l = locationData.longitude,
            x = x,
            n = n,
            t = tLocal,
            eps = epsDeg
        )
    }

    /**
     * 按照用户提供的物理方案推导高度角和方位角
     */
    private fun calculateByPlan(phi: Double, l: Double, x: Double, n: Double, t: Double, eps: Double): SolarResult {
        val phiRad = Math.toRadians(phi)

        // 第一步：计算太阳赤纬 delta
        val delta = 23.45 * sin(Math.toRadians(360.0 / 365.0 * (284.0 + n)))
        val deltaRad = Math.toRadians(delta)

        // 第二步：计算真太阳时 TST
        val b = 360.0 / 365.0 * (n - 81.0)
        val bRad = Math.toRadians(b)
        // 时差修正 Et
        val et = 9.87 * sin(2.0 * bRad) - 7.53 * cos(bRad) - 1.5 * sin(bRad)
        // TST = T + (4 * (L - 15 * x) + Et) / 60
        val tst = t + (4.0 * (l - 15.0 * x) + et) / 60.0

        // 第三步：计算时角 omega = 15 * (TST - 12)
        val omega = 15.0 * (tst - 12.0)
        val omegaRad = Math.toRadians(omega)

        // 第四步：计算高度角 alpha
        // sin alpha = sin phi * sin delta + cos phi * cos delta * cos omega
        val sinAlpha = sin(phiRad) * sin(deltaRad) + cos(phiRad) * cos(deltaRad) * cos(omegaRad)
        val alphaRad = asin(sinAlpha.coerceIn(-1.0, 1.0))
        val alphaDeg = Math.toDegrees(alphaRad)

        // 第五步：计算方位角 gamma
        // cos gamma = (sin delta - sin alpha * sin phi) / (cos alpha * cos phi)
        val cosAlpha = cos(alphaRad)
        val cosPhi = cos(phiRad)
        val divisor = cosAlpha * cosPhi
        
        var gammaDeg = if (abs(divisor) < 1e-7) {
            if (phi > 0) 180.0 else 0.0
        } else {
            val cosGamma = (sin(deltaRad) - sin(alphaRad) * sin(phiRad)) / divisor
            val rawGamma = Math.toDegrees(acos(cosGamma.coerceIn(-1.0, 1.0)))
            // 镜像判定：TST > 12点为下午，太阳在西
            if (tst > 12.0) 360.0 - rawGamma else rawGamma
        }

        return SolarResult(
            azimuth = toDMS(gammaDeg),
            altitude = toDMS(alphaDeg),
            obliquity = toDMS(eps),
            rawAzimuth = gammaDeg,
            rawAltitude = alphaDeg
        )
    }

    /**
     * 计算儒略日用于基础参数推导
     */
    private fun getJulianDay(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int, ms: Int): Double {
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
