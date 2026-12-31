package com.krishna.zevu.core

import android.content.Context
import android.text.format.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats live time (with or without seconds) & calendar date strictly according to
 * the device's system 12-hour / 24-hour preference and local timezone.
 */
object ClockFormatter {

    fun is24Hour(context: Context): Boolean = runCatching {
        DateFormat.is24HourFormat(context)
    }.getOrDefault(true)

    fun formatTime(
        context: Context,
        date: Date = Date(),
        includeSeconds: Boolean = true,
        includePeriod: Boolean = false
    ): String {
        val is24 = is24Hour(context)
        val pattern = when {
            is24 && includeSeconds -> "HH:mm:ss"
            is24 -> "HH:mm"
            includeSeconds && includePeriod -> "h:mm:ss a"
            includeSeconds -> "h:mm:ss"
            includePeriod -> "h:mm a"
            else -> "h:mm"
        }
        return SimpleDateFormat(pattern, Locale.getDefault()).format(date)
    }

    /** Example: "Wednesday, 30 December 2026" */
    fun formatFullDate(date: Date = Date()): String =
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(date)

    /** Example: "Wed, 30 Dec" */
    fun formatDate(date: Date = Date()): String =
        SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(date)
}
