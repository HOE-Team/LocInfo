package com.hoeteam.locinfo.data

import kotlin.math.abs
import java.util.Locale

/**
 * 度分秒结构体
 */
data class DMS(
    val degrees: Int,
    val minutes: Int,
    val seconds: Double
) {
    override fun toString(): String {
        val sign = if (degrees < 0) "-" else ""
        return String.format(Locale.getDefault(), "%s%d°%d'%.2f\"", sign, abs(degrees), abs(minutes), abs(seconds))
    }
}

/**
 * 太阳坐标计算结果
 */
data class SolarResult(
    val azimuth: DMS,        // 方位角 (度分秒)
    val altitude: DMS,       // 高度角 (度分秒)
    val obliquity: DMS,      // 黄赤交角 (度分秒)
    val rawAzimuth: Double,  // 原始方位角 (度)
    val rawAltitude: Double  // 原始高度角 (度)
)

/**
 * 月球计算结果
 */
data class MoonResult(
    val phaseAge: Double,    // 月龄 (天)
    val phaseName: String,   // 月相名称
    val phaseAngle: Double,  // 相位角 (度)
    val illumination: Double // 照明比例 (%)
)

/**
 * 昼夜及蒙影计算结果
 */
data class TwilightResult(
    val sunrise: String?,
    val sunset: String?,
    val civilStart: String?,
    val civilEnd: String?,
    val nauticalStart: String?,
    val nauticalEnd: String?,
    val astronomicalStart: String?,
    val astronomicalEnd: String?
)

/**
 * 天文事件预警
 */
data class EclipseResult(
    val hasEclipse: Boolean,
    val type: String,
    val description: String
)

/**
 * 综合天文计算结果包
 */
data class AstronomyResult(
    val solar: SolarResult,
    val moon: MoonResult,
    val twilight: TwilightResult,
    val eclipse: EclipseResult,
    val polarisAltitude: Double
)

/**
 * 位置数据模型
 */
data class LocationData(
    val latitude: Double,
    val longitude: Double,
    val latDMS: DMS,
    val lonDMS: DMS,
    val altitude: Double,
    val accuracy: Float,
    val time: Long = System.currentTimeMillis(),
    val timezoneOffset: Double = 0.0
)
