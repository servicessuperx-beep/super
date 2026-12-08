package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class GpsSnapshot(
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val accuracyMeters: Float? = null,
    val capturedAtMs: Long = System.currentTimeMillis()
)

object LocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocation(context: Context): Result<GpsSnapshot> = runCatching {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cancellation = CancellationTokenSource()
        val location: Location? = try {
            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellation.token).await()
                ?: client.lastLocation.await()
        } catch (_: Exception) {
            client.lastLocation.await()
        }

        val resolved = location
            ?: throw IllegalStateException("Unable to acquire GPS coordinates. Please ensure device Location Services are enabled.")

        val capturedAtMs = System.currentTimeMillis()
        val accuracy = if (resolved.hasAccuracy()) resolved.accuracy else null
        val address = reverseGeocode(context, resolved.latitude, resolved.longitude)
        GpsSnapshot(
            latitude = resolved.latitude,
            longitude = resolved.longitude,
            address = address,
            accuracyMeters = accuracy,
            capturedAtMs = capturedAtMs
        )
    }

    @Suppress("DEPRECATION")
    private suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): String =
        withContext(Dispatchers.IO) {
            val fallback = String.format(Locale.US, "GPS %.5f, %.5f", lat, lng)
            if (!Geocoder.isPresent()) return@withContext fallback
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val resolvedLine = withTimeoutOrNull(2500L) {
                        suspendCancellableCoroutine<String?> { cont ->
                            geocoder.getFromLocation(lat, lng, 1) { addresses ->
                                if (cont.isActive) {
                                    cont.resume(addresses.firstOrNull()?.getAddressLine(0))
                                }
                            }
                        }
                    }
                    resolvedLine?.take(240) ?: fallback
                } else {
                    val list = geocoder.getFromLocation(lat, lng, 1)
                    list?.firstOrNull()?.getAddressLine(0)?.take(240) ?: fallback
                }
            } catch (_: Exception) {
                fallback
            }
        }
}
