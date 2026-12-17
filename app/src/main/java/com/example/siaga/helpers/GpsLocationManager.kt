package com.example.siaga.helpers

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.siaga.models.GpsSnapshot
import com.example.siaga.models.ReverseAddressHints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

class GpsLocationManager(context: Context) {

    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private var activeListener: LocationListener? = null
    private var activeCancellation: CancellationSignal? = null

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationEnabled(): Boolean = LocationManagerCompat.isLocationEnabled(locationManager)

    @SuppressLint("MissingPermission")
    fun readBestLastKnown(): GpsSnapshot? {
        if (!hasLocationPermission()) return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }.filter { locationManager.allProviders.contains(it) }

        var best: Location? = null
        for (provider in providers) {
            val candidate = try {
                locationManager.getLastKnownLocation(provider)
            } catch (_: Exception) {
                null
            } ?: continue
            if (best == null || isBetterLocation(candidate, best)) {
                best = candidate
            }
        }
        return best?.toSnapshot()
    }

    @SuppressLint("MissingPermission")
    fun startRealtimeUpdates(onLocation: (GpsSnapshot) -> Unit) {
        if (!hasLocationPermission() || !isLocationEnabled()) return
        stopRealtimeUpdates()

        readBestLastKnown()?.let(onLocation)

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                onLocation(location.toSnapshot())
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        activeListener = listener

        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }
        for (provider in candidates) {
            if (!locationManager.allProviders.contains(provider)) continue
            val enabled = try {
                locationManager.isProviderEnabled(provider)
            } catch (_: Exception) {
                false
            }
            if (!enabled) continue
            try {
                locationManager.requestLocationUpdates(
                    provider,
                    UPDATE_MIN_TIME_MS,
                    UPDATE_MIN_DISTANCE_M,
                    listener,
                    Looper.getMainLooper(),
                )
            } catch (_: Exception) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun requestSingleFix(
        onLocation: (GpsSnapshot) -> Unit,
        onUnavailable: () -> Unit,
    ) {
        if (!hasLocationPermission() || !isLocationEnabled()) {
            onUnavailable()
            return
        }
        activeCancellation?.cancel()
        val signal = CancellationSignal()
        activeCancellation = signal

        val provider = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                locationManager.allProviders.contains(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (provider == null) {
            readBestLastKnown()?.let(onLocation) ?: onUnavailable()
            return
        }

        try {
            LocationManagerCompat.getCurrentLocation(
                locationManager,
                provider,
                signal,
                ContextCompat.getMainExecutor(appContext),
            ) { location ->
                val snapshot = location?.toSnapshot() ?: readBestLastKnown()
                if (snapshot != null) {
                    onLocation(snapshot)
                } else {
                    onUnavailable()
                }
            }
        } catch (_: Exception) {
            readBestLastKnown()?.let(onLocation) ?: onUnavailable()
        }
    }

    fun stopRealtimeUpdates() {
        activeCancellation?.cancel()
        activeCancellation = null
        activeListener?.let { listener ->
            try {
                locationManager.removeUpdates(listener)
            } catch (_: Exception) {
            }
        }
        activeListener = null
    }

    suspend fun reverseGeocodeAndroid(latitude: Double, longitude: Double): ReverseAddressHints? {
        if (!Geocoder.isPresent()) return null
        return withTimeoutOrNull(GEOCODER_TIMEOUT_MS) {
            val geocoder = Geocoder(appContext, Locale.forLanguageTag("id-ID"))
            val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine<Address?> { cont ->
                    try {
                        geocoder.getFromLocation(
                            latitude,
                            longitude,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (cont.isActive) cont.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    if (cont.isActive) cont.resume(null)
                                }
                            },
                        )
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } else {
                withContext(Dispatchers.IO) {
                    try {
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                    } catch (_: Exception) {
                        null
                    }
                }
            } ?: return@withTimeoutOrNull null

            val provinces = listOfNotNull(address.adminArea).filter { it.isNotBlank() }
            val regencies = listOfNotNull(address.subAdminArea, address.locality).filter { it.isNotBlank() }
            val districts = listOfNotNull(address.locality, address.subLocality).filter { it.isNotBlank() }
            val villages = listOfNotNull(address.subLocality, address.thoroughfare).filter { it.isNotBlank() }
            val readable = (0..address.maxAddressLineIndex)
                .mapNotNull { address.getAddressLine(it) }
                .firstOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: listOfNotNull(address.thoroughfare, address.subLocality, address.locality, address.subAdminArea)
                    .distinct()
                    .joinToString(", ")

            if (provinces.isEmpty() && regencies.isEmpty()) return@withTimeoutOrNull null
            ReverseAddressHints(
                provinceCandidates = provinces,
                regencyCandidates = regencies,
                districtCandidates = districts,
                villageCandidates = villages,
                readableAddress = readable,
            )
        }
    }

    private fun isBetterLocation(candidate: Location, currentBest: Location): Boolean {
        val timeDelta = candidate.time - currentBest.time
        if (timeDelta > TWO_MINUTES_MS) return true
        if (timeDelta < -TWO_MINUTES_MS) return false
        val accuracyDelta = (candidate.accuracy - currentBest.accuracy).toInt()
        return accuracyDelta < 0 || (timeDelta > 0 && accuracyDelta <= 200)
    }

    private fun Location.toSnapshot(): GpsSnapshot = GpsSnapshot(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = if (hasAccuracy()) accuracy else null,
        provider = provider.orEmpty(),
        updatedAtMillis = if (time > 0) time else System.currentTimeMillis(),
    )

    companion object {
        private const val UPDATE_MIN_TIME_MS = 15_000L
        private const val UPDATE_MIN_DISTANCE_M = 25f
        private const val TWO_MINUTES_MS = 120_000L
        private const val GEOCODER_TIMEOUT_MS = 4_000L
    }
}
