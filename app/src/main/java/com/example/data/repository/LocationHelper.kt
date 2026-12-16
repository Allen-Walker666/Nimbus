package com.example.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.model.CityLocation
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

class LocationHelper(
    private val context: Context,
) {
    fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    @SuppressLint("MissingPermission")
    suspend fun detectCurrentCity(): Result<CityLocation> = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) {
            return@withContext Result.failure(IllegalStateException("Нет разрешения на геолокацию"))
        }

        val location = getFusedLocation() ?: getLastKnownSystemLocation()
            ?: return@withContext Result.failure(IllegalStateException("Не удалось получить координаты GPS/сети"))

        val resolvedName = reverseGeocodeCity(location.latitude, location.longitude)
        val city = CityLocation(
            id = "gps_${(location.latitude * 100).roundToInt()}_${(location.longitude * 100).roundToInt()}",
            name = resolvedName.first,
            region = resolvedName.second,
            country = resolvedName.third,
            latitude = location.latitude,
            longitude = location.longitude,
            isCurrentLocation = true,
        )
        Result.success(city)
    }

    @SuppressLint("MissingPermission")
    private suspend fun getFusedLocation(): Location? {
        return withTimeoutOrNull(7_000L) {
            runCatching {
                val client = LocationServices.getFusedLocationProviderClient(context)
                val cts = CancellationTokenSource()
                suspendCancellableCoroutine<Location?> { cont ->
                    cont.invokeOnCancellation { cts.cancel() }
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                        .addOnSuccessListener { loc ->
                            if (loc != null) {
                                cont.resume(loc)
                            } else {
                                client.lastLocation
                                    .addOnSuccessListener { last -> cont.resume(last) }
                                    .addOnFailureListener { cont.resume(null) }
                            }
                        }
                        .addOnFailureListener {
                            client.lastLocation
                                .addOnSuccessListener { last -> cont.resume(last) }
                                .addOnFailureListener { cont.resume(null) }
                        }
                }
            }.getOrNull()
        }
    }

    @SuppressLint("MissingPermission")
    private fun getLastKnownSystemLocation(): Location? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        return providers.mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    private suspend fun reverseGeocodeCity(lat: Double, lon: Double): Triple<String, String, String> {
        val ruLocale = Locale.forLanguageTag("ru-RU")
        val geocoder = Geocoder(context, ruLocale)
        return runCatching {
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1) { list ->
                        cont.resume(list)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1).orEmpty()
            }
            val addr = addresses.firstOrNull()
            val city = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: "Моё местоположение"
            val region = addr?.adminArea.orEmpty()
            val country = addr?.countryName.orEmpty()
            Triple(city, region, country)
        }.getOrDefault(Triple("Моё местоположение", "", ""))
    }
}
