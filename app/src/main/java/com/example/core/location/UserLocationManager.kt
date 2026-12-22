package com.example.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class CapturedUserLocation(
    val latitude: Double,
    val longitude: Double,
    val address: String
)

object UserLocationManager {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isDeviceLocationEnabled(context: Context): Boolean {
        val lm = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return runCatching { LocationManagerCompat.isLocationEnabled(lm) }.getOrDefault(false)
    }

    fun isLocationReady(context: Context): Boolean =
        hasLocationPermission(context) && isDeviceLocationEnabled(context)

    fun openLocationSettings(context: Context) {
        val opened = runCatching {
            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.isSuccess
        if (!opened) {
            openAppSettings(context)
        }
    }

    fun openAppSettings(context: Context) {
        runCatching {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun isUsableLocation(location: Location?): Boolean {
        if (location == null) return false
        return !(location.latitude == 0.0 && location.longitude == 0.0) &&
            location.latitude in -90.0..90.0 &&
            location.longitude in -180.0..180.0
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(
        context: Context,
        forceFresh: Boolean = false
    ): CapturedUserLocation? {
        if (!isLocationReady(context)) return null
        val appCtx = context.applicationContext
        val lm = appCtx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        val bestLastKnown = withContext(Dispatchers.IO) {
            runCatching {
                val providers = buildList {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        add(LocationManager.FUSED_PROVIDER)
                    }
                    add(LocationManager.GPS_PROVIDER)
                    add(LocationManager.NETWORK_PROVIDER)
                    add(LocationManager.PASSIVE_PROVIDER)
                }
                providers.mapNotNull { provider ->
                    runCatching {
                        if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
                    }.getOrNull()
                }
                    .filter(::isUsableLocation)
                    .maxByOrNull { it.time }
            }.getOrNull()
        }

        val maxAgeMs = if (forceFresh) 30_000L else 3 * 60_000L
        val freshEnough = bestLastKnown != null &&
            (System.currentTimeMillis() - bestLastKnown.time) <= maxAgeMs

        val location = if (freshEnough) {
            bestLastKnown
        } else {
            requestFreshSingleLocation(lm)?.takeIf(::isUsableLocation) ?: bestLastKnown
        } ?: return null

        if (!isUsableLocation(location)) return null

        val resolvedAddress = reverseGeocodeAddress(appCtx, location.latitude, location.longitude)
        return CapturedUserLocation(
            latitude = location.latitude,
            longitude = location.longitude,
            address = resolvedAddress
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshSingleLocation(lm: LocationManager): Location? {
        val candidateProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }.filter { p -> runCatching { lm.isProviderEnabled(p) }.getOrDefault(false) }

        if (candidateProviders.isEmpty()) return null

        return withTimeoutOrNull(7500L) {
            suspendCancellableCoroutine { cont ->
                var settled = false
                lateinit var listener: LocationListener
                listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (!settled && isUsableLocation(location)) {
                            settled = true
                            runCatching { lm.removeUpdates(this) }
                            if (cont.isActive) cont.resume(location)
                        }
                    }

                    @Deprecated("Deprecated in API 29")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }

                var anyRegistered = false
                for (provider in candidateProviders) {
                    val requested = runCatching {
                        lm.requestLocationUpdates(
                            provider,
                            0L,
                            0f,
                            listener,
                            Looper.getMainLooper()
                        )
                    }.isSuccess
                    if (requested) anyRegistered = true
                }

                if (!anyRegistered && cont.isActive) {
                    cont.resume(null)
                    return@suspendCancellableCoroutine
                }

                cont.invokeOnCancellation {
                    runCatching { lm.removeUpdates(listener) }
                }
            }
        }
    }

    private suspend fun reverseGeocodeAddress(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String {
        if (!Geocoder.isPresent()) {
            return formatCoordinatesFallback(latitude, longitude)
        }
        val geocoder = Geocoder(context, Locale.getDefault())
        val firstAddress: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(3500L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(latitude, longitude, 1) { list ->
                            if (cont.isActive) cont.resume(list.firstOrNull())
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }.getOrNull()
            }
        }

        if (firstAddress == null) return formatCoordinatesFallback(latitude, longitude)
        val parts = listOfNotNull(
            firstAddress.subLocality?.takeIf { it.isNotBlank() },
            firstAddress.locality?.takeIf { it.isNotBlank() },
            firstAddress.subAdminArea?.takeIf { it.isNotBlank() },
            firstAddress.adminArea?.takeIf { it.isNotBlank() },
            firstAddress.countryName?.takeIf { it.isNotBlank() }
        ).distinct()
        return if (parts.isNotEmpty()) {
            parts.joinToString(", ")
        } else {
            firstAddress.getAddressLine(0)?.takeIf { it.isNotBlank() }
                ?: formatCoordinatesFallback(latitude, longitude)
        }
    }

    private fun formatCoordinatesFallback(lat: Double, lng: Double): String =
        String.format(Locale.US, "%.5f, %.5f", lat, lng)
}
