package com.hoeteam.locinfo.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hoeteam.locinfo.data.*
import com.hoeteam.locinfo.network.UtcTimeData
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.*

sealed class AppState {
    object RequestingPermission : AppState()
    object PermissionDenied : AppState()
    object LoadingLocation : AppState()
    object LocationError : AppState()
    object Running : AppState()
}

class MainViewModel : ViewModel() {

    var appState by mutableStateOf<AppState>(AppState.RequestingPermission)
        private set

    var locationData by mutableStateOf<LocationData?>(null)
        private set

    private var locationJob: Job? = null
    
    private val _currentAstronomyResult = MutableStateFlow<AstronomyResult?>(null)
    val currentAstronomyResult = _currentAstronomyResult.asStateFlow()

    private val _currentTimeStrings = MutableStateFlow<Pair<String, String>>(Pair("", ""))
    val currentTimeStrings = _currentTimeStrings.asStateFlow()

    init {
        startRealtimeUpdate()
    }

    /**
     * 只有在真正确定没有权限且不在进行中时，才切换到拒绝状态
     */
    fun onPermissionDenied() {
        if (appState is AppState.Running || 
            appState is AppState.LoadingLocation || 
            appState is AppState.LocationError) return
        
        appState = AppState.PermissionDenied
    }

    /**
     * 权限已确认，立即开始定位
     */
    fun onPermissionGranted(context: Context) {
        if (appState is AppState.Running && locationJob?.isActive == true) return
        loadLocation(context)
    }

    /**
     * 开启实时位置检测
     */
    fun loadLocation(context: Context) {
        val appContext = context.applicationContext
        appState = AppState.LoadingLocation
        
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            try {
                delay(300) 
                GetLocation.getLocationFlow(appContext).collect { loc ->
                    locationData = loc
                    if (appState != AppState.Running) {
                        appState = AppState.Running
                    }
                }
            } catch (e: Exception) {
                if (locationData == null) {
                    appState = AppState.LocationError
                }
            }
        }
    }

    /**
     * 手动设置位置
     */
    fun setManualLocation(lat: Double, lon: Double) {
        locationJob?.cancel() 
        
        val tz = TimeZone.getDefault()
        val offsetHours = tz.rawOffset.toDouble() / 3600000.0

        locationData = LocationData(
            latitude = lat,
            longitude = lon,
            latDMS = Calc.toDMS(lat),
            lonDMS = Calc.toDMS(lon),
            altitude = 0.0,
            accuracy = -1f,
            timezoneOffset = offsetHours
        )
        appState = AppState.Running
    }

    private fun startRealtimeUpdate() {
        viewModelScope.launch {
            while (isActive) {
                val currentUtcMillis = System.currentTimeMillis()
                val loc = locationData
                if (loc != null) {
                    val instant = Instant.ofEpochMilli(currentUtcMillis)
                    val utcZdt = instant.atZone(ZoneId.of("UTC"))
                    val localZdt = instant.atZone(ZoneId.systemDefault())

                    val timeData = UtcTimeData(
                        utcZdt.year, utcZdt.monthValue, utcZdt.dayOfMonth,
                        utcZdt.hour, utcZdt.minute, utcZdt.second, utcZdt.nano / 1_000_000
                    )

                    // 调用综合天文计算
                    _currentAstronomyResult.value = Calc.calculateAstronomy(timeData, loc)
                    
                    _currentTimeStrings.value = Pair(
                        formatDateTime(utcZdt.toLocalDateTime(), utcZdt.nano / 1_000_000),
                        formatDateTime(localZdt.toLocalDateTime(), localZdt.nano / 1_000_000)
                    )
                }
                delay(100) // 降低频率以减少复杂计算的负担
            }
        }
    }

    private fun formatDateTime(dt: LocalDateTime, ms: Int): String {
        return String.format(Locale.getDefault(), "%04d-%02d-%02d\n%02d:%02d:%02d.%03d",
            dt.year, dt.monthValue, dt.dayOfMonth,
            dt.hour, dt.minute, dt.second, ms)
    }
}
