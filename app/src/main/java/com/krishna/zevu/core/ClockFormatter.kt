package com.krishna.zevu.core

import android.content.Context
import android.text.format.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats time & date strictly according to the user's Android device settings
 * (12-hour vs 24-hour clock format).
 */
object ClockFormatter {

    fun is24Hour(context: Context): Boolean = runCatching {
        DateFormat.is24HourFormat(context)
    }.getOrDefault(true)

    fun formatTime(context: Context, date: Date = Date(), includePeriod: Boolean = true): String {
        val pattern = when {
            is24Hour(context) -> "HH:mm"
            includePeriod -> "h:mm a"
            else -> "h:mm"
        }
        return SimpleDateFormat(pattern, Locale.getDefault()).format(date)
    }

    fun formatDate(date: Date = Date()): String =
        SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(date)
}
