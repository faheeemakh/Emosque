package com.example.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class Coordinates(val latitude: Double, val longitude: Double)

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    suspend fun fetchCurrentLocation(context: Context): Coordinates? {
        if (!hasLocationPermission(context)) return null
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val location = try {
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
            } catch (e: CancellationException) {
                cts.cancel()
                throw e
            } catch (_: SecurityException) {
                null
            }
            if (location != null) {
                Coordinates(location.latitude, location.longitude)
            } else {
                val last = try {
                    client.lastLocation.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: SecurityException) {
                    null
                }
                last?.let { Coordinates(it.latitude, it.longitude) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    fun distanceKm(from: Coordinates, toLat: Double, toLng: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(toLat - from.latitude)
        val dLon = Math.toRadians(toLng - from.longitude)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(from.latitude)) * cos(Math.toRadians(toLat)) *
            sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun formatDistance(distanceKm: Double): String =
        if (distanceKm < 1.0) {
            val meters = (distanceKm * 1000).toInt().coerceAtLeast(10)
            "$meters m"
        } else {
            String.format(Locale.US, "%.1f km", distanceKm)
        }
}
