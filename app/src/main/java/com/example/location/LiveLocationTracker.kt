package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.os.Looper
import android.util.Log
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

data class DetectedGpsLocation(
    val country: String,
    val city: String,
    val locality: String,
    val pinCode: String,
    val formattedAddress: String,
    val latitude: Double,
    val longitude: Double
)

object LiveLocationTracker {
    private const val TAG = "LiveLocationTracker"

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocationOnce(context: Context): Result<DetectedGpsLocation> {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val fresh: Location? = try {
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
            } catch (e: Exception) {
                Log.w(TAG, "High accuracy GPS lookup failed, checking lastLocation", e)
                null
            }
            val location = fresh ?: client.lastLocation.await()
                ?: return Result.failure(
                    IllegalStateException("GPS signal not acquired yet. Please turn on device Location and try again.")
                )
            val resolved = reverseGeocode(context, location.latitude, location.longitude)
            Result.success(resolved)
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("Location permission is required for live GPS detection."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @SuppressLint("MissingPermission")
    fun observeLocationUpdates(context: Context, intervalMs: Long = 25_000L): Flow<Location> = callbackFlow {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, intervalMs)
            .setMinUpdateDistanceMeters(250f)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }
        try {
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            close(e)
            return@callbackFlow
        }
        awaitClose {
            client.removeLocationUpdates(callback)
        }
    }

    suspend fun reverseGeocode(context: Context, latitude: Double, longitude: Double): DetectedGpsLocation {
        val address: Address? = withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) return@withContext null
                val geocoder = Geocoder(context, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        })
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Reverse geocoding failed for $latitude,$longitude", e)
                null
            }
        }

        val country = address?.countryName?.trim().orEmpty().ifBlank { "Detected Region" }
        val city = address?.locality?.trim()
            ?: address?.subAdminArea?.trim()
            ?: address?.adminArea?.trim()
            ?: ""
        val locality = address?.subLocality?.trim()
            ?: address?.thoroughfare?.trim()
            ?: address?.featureName?.trim()
            ?: city
        val pinCode = address?.postalCode?.trim().orEmpty()
        val formatted = address?.getAddressLine(0)?.trim()
            ?: listOf(locality, city, pinCode, country).filter { it.isNotBlank() }.joinToString(", ")

        return DetectedGpsLocation(
            country = country.take(60),
            city = city.take(60),
            locality = locality.take(80),
            pinCode = pinCode.take(12),
            formattedAddress = formatted.take(250),
            latitude = latitude,
            longitude = longitude
        )
    }
}
