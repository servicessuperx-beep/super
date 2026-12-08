package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Centralized Indian Standard Time (IST / Asia/Kolkata, UTC+05:30) formatter & helper
 * for all attendance check-in/out timestamps, live clocks, date/month keys, and exports.
 */
object IstTimeHelper {
    const val IST_TIMEZONE_ID = "Asia/Kolkata"
    val IST_TIMEZONE: TimeZone = TimeZone.getTimeZone(IST_TIMEZONE_ID)

    private fun istFormat(pattern: String): SimpleDateFormat =
        SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = IST_TIMEZONE
        }

    fun formatDateKeyIst(timeMs: Long = System.currentTimeMillis()): String =
        istFormat("yyyy-MM-dd").format(Date(timeMs))

    fun formatMonthKeyIst(timeMs: Long = System.currentTimeMillis()): String =
        istFormat("yyyy-MM").format(Date(timeMs))

    fun formatTimeSecondsIst(timeMs: Long): String =
        istFormat("hh:mm:ss a 'IST'").format(Date(timeMs))

    fun formatTimeShortIst(timeMs: Long): String =
        istFormat("hh:mm a 'IST'").format(Date(timeMs))

    fun formatTime24Ist(timeMs: Long): String =
        istFormat("HH:mm").format(Date(timeMs))

    fun formatDateTimeIst(timeMs: Long): String =
        istFormat("dd MMM yyyy, hh:mm:ss a 'IST'").format(Date(timeMs))

    fun formatFileStampIst(timeMs: Long = System.currentTimeMillis()): String =
        istFormat("yyyyMMdd_HHmmss").format(Date(timeMs))

    fun formatElapsedDuration(startMs: Long, endMs: Long): String {
        val totalSeconds = ((endMs - startMs).coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return "%02dh %02dm %02ds".format(Locale.US, hours, minutes, seconds)
    }

    /**
     * Constructs a timestamp on the same IST calendar date as [baseTimeMs] with [hour24] and [minute].
     */
    fun buildTimestampOnSameIstDate(baseTimeMs: Long, hour24: Int, minute: Int): Long {
        val cal = Calendar.getInstance(IST_TIMEZONE, Locale.US).apply {
            timeInMillis = baseTimeMs
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun formatLatLng(lat: Double, lng: Double): String =
        "Lat: %.5f, Lng: %.5f".format(Locale.US, lat, lng)

    fun formatCoordinatesPair(lat: Double, lng: Double): String =
        "%.5f, %.5f".format(Locale.US, lat, lng)
}
