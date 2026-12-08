package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class VerifiedInternetTime(
    val internetTimeMs: Long,
    val elapsedRealtimeAtSyncMs: Long,
    val sourceEndpoint: String
) {
    fun currentVerifiedMs(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        val delta = (nowElapsedMs - elapsedRealtimeAtSyncMs).coerceAtLeast(0L)
        return internetTimeMs + delta
    }
}

object InternetTimeHelper {

    private val ENDPOINTS = listOf(
        "https://clients3.google.com/generate_204" to false,
        "https://www.google.com/generate_204" to false,
        "https://1.1.1.1/cdn-cgi/trace" to true,
        "https://www.cloudflare.com/cdn-cgi/trace" to true
    )

    private val RFC_DATE_PATTERNS = listOf(
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEEE, dd-MMM-yy HH:mm:ss zzz",
        "EEE MMM d HH:mm:ss yyyy"
    )

    fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val validated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            } else {
                true
            }
            hasInternet && (validated || caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        } else {
            @Suppress("DEPRECATION")
            cm.activeNetworkInfo?.isConnected == true
        }
    }

    /**
     * Fetches verified real-time UTC epoch millis directly from trusted internet HTTPS servers
     * so attendance Check-In / Check-Out cannot rely on offline or tampered device clocks.
     */
    suspend fun fetchVerifiedInternetTime(context: Context): Result<VerifiedInternetTime> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!isNetworkConnected(context)) {
                    throw IllegalStateException(
                        "Internet connection is required to verify real-time IST for attendance check-in/check-out."
                    )
                }

                var lastError: Throwable? = null
                for ((urlString, isTraceBody) in ENDPOINTS) {
                    val result = runCatching {
                        queryServerTime(urlString, isTraceBody)
                    }
                    val snapshot = result.getOrNull()
                    if (snapshot != null && snapshot.internetTimeMs > 1_577_836_800_000L) {
                        return@runCatching snapshot
                    }
                    lastError = result.exceptionOrNull()
                }

                throw IllegalStateException(
                    "Unable to verify real-time IST from internet servers. Check mobile data or Wi-Fi and try again.",
                    lastError
                )
            }
        }

    private fun queryServerTime(urlString: String, isTraceBody: Boolean): VerifiedInternetTime {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4500
            readTimeout = 4500
            useCaches = false
            instanceFollowRedirects = false
            requestMethod = if (isTraceBody) "GET" else "HEAD"
            setRequestProperty("Cache-Control", "no-cache")
        }
        return try {
            val startElapsed = SystemClock.elapsedRealtime()
            conn.connect()
            val responseCode = conn.responseCode
            val endElapsed = SystemClock.elapsedRealtime()
            if (responseCode !in 200..399) {
                throw IllegalStateException("HTTP $responseCode from $urlString")
            }

            val halfRttMs = ((endElapsed - startElapsed).coerceAtLeast(0L)) / 2L
            val parsedMs = if (isTraceBody) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                parseCloudflareTraceMillis(body) ?: parseConnectionDate(conn)
            } else {
                parseConnectionDate(conn)
            } ?: throw IllegalStateException("Missing time header from $urlString")

            val label = runCatching { URL(urlString).host }.getOrDefault("internet")
            VerifiedInternetTime(
                internetTimeMs = parsedMs + halfRttMs,
                elapsedRealtimeAtSyncMs = endElapsed,
                sourceEndpoint = label
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun parseConnectionDate(conn: HttpURLConnection): Long? {
        val rawDate = conn.date
        if (rawDate > 0L) return rawDate
        return parseHttpDateMillis(conn.getHeaderField("Date"))
    }

    fun parseHttpDateMillis(headerValue: String?): Long? {
        val raw = headerValue?.trim()?.takeIf { it.isNotBlank() } ?: return null
        for (pattern in RFC_DATE_PATTERNS) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("GMT")
                    isLenient = true
                }.parse(raw)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return null
    }

    fun parseCloudflareTraceMillis(traceBody: String?): Long? {
        val body = traceBody ?: return null
        val tsLine = body.lineSequence().firstOrNull { it.startsWith("ts=") } ?: return null
        val rawValue = tsLine.removePrefix("ts=").trim()
        val seconds = rawValue.toDoubleOrNull() ?: return null
        return if (seconds > 1_000_000_000.0) (seconds * 1000.0).toLong() else null
    }
}
