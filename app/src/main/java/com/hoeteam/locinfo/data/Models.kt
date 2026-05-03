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
    val timezoneOffset: Double = 0.0 // 新增：时区偏移量 x (例如 UTC+8 为 8.0)
)
