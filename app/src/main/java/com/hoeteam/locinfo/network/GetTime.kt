package com.hoeteam.locinfo.network

import com.google.gson.annotations.SerializedName
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * WorldTimeAPI 响应数据模型
 */
data class WorldTimeResponse(
    @SerializedName("utc_datetime")
    val utcDateTime: String,
    @SerializedName("unixtime")
    val unixTime: Long
)

/**
 * Retrofit 接口定义
 */
interface WorldTimeService {
    @GET("api/timezone/Etc/UTC")
    suspend fun getUtcTime(): WorldTimeResponse
}

/**
 * 时间获取模块
 */
object GetTime {
    private const val BASE_URL = "https://worldtimeapi.org/"

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private val service = retrofit.create(WorldTimeService::class.java)

    /**
     * 获取当前 UTC 时间的信息
     * 返回一个包含年、月、日、时、分、秒、毫秒的 Map 或 Data Class
     */
    suspend fun fetchCurrentUtcTime(): UtcTimeData? {
        return try {
            val response = service.getUtcTime()
            // ISO_ZONED_DATE_TIME 可以解析 "2023-10-27T10:15:30.005234+00:00"
            val zonedDateTime = ZonedDateTime.parse(response.utcDateTime)
            
            UtcTimeData(
                year = zonedDateTime.year,
                month = zonedDateTime.monthValue,
                day = zonedDateTime.dayOfMonth,
                hour = zonedDateTime.hour,
                minute = zonedDateTime.minute,
                second = zonedDateTime.second,
                millisecond = zonedDateTime.nano / 1_000_000
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}

data class UtcTimeData(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
    val second: Int,
    val millisecond: Int
)
