package com.hoeteam.locinfo.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.TimeZone

object GetLocation {

    /**
     * 实时检测位置信息（Flow 模式）
     * 同时获取系统当前的时区偏移量 (x)
     */
    @SuppressLint("MissingPermission")
    fun getLocationFlow(context: Context): Flow<LocationData> = callbackFlow {
        val appContext = context.applicationContext
        val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        // 发送初始缓存位置
        getBestLastKnownLocation(locationManager)?.toLocationData()?.let { trySend(it) }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                trySend(location.toLocationData())
            }
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
            override fun onProviderEnabled(p: String) {}
            override fun onProviderDisabled(p: String) {}
        }

        try {
            val providers = locationManager.getProviders(true)
            for (provider in providers) {
                locationManager.requestLocationUpdates(
                    provider, 
                    1000L, 
                    0f, 
                    listener, 
                    Looper.getMainLooper()
                )
            }
        } catch (e: Exception) {
            close(e)
        }

        awaitClose {
            locationManager.removeUpdates(listener)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): LocationData? {
        val appContext = context.applicationContext
        val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        
        val hasFine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null

        val lastKnown = getBestLastKnownLocation(locationManager)
        return lastKnown?.toLocationData()
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(lm: LocationManager): Location? {
        val providers = lm.getProviders(true)
        var best: Location? = null
        for (provider in providers) {
            val l = lm.getLastKnownLocation(provider) ?: continue
            if (best == null || l.accuracy < best.accuracy) {
                best = l
            }
        }
        return best
    }

    private fun Location.toLocationData(): LocationData {
        // 获取当前系统默认时区的偏移量（单位：小时，例如 UTC+8 返回 8.0）
        val tz = TimeZone.getDefault()
        val offsetHours = tz.rawOffset.toDouble() / 3600000.0
        
        return LocationData(
            latitude = this.latitude,
            longitude = this.longitude,
            latDMS = Calc.toDMS(this.latitude),
            lonDMS = Calc.toDMS(this.longitude),
            altitude = this.altitude,
            accuracy = this.accuracy,
            time = this.time,
            timezoneOffset = offsetHours
        )
    }
}
