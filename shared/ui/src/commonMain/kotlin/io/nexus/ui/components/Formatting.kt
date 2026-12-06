package io.nexus.ui.components

import kotlin.math.roundToLong

private const val BYTES_PER_KIB = 1024L
private const val TENTHS_PER_UNIT = 10L
private val BINARY_UNITS = listOf("KB", "MB", "GB", "TB")

/**
 * Formats a byte count with a binary unit and at most one decimal place.
 *
 * The library lists real imported sizes, so this never shows a demo label.
 */
public fun formatByteSize(bytes: Long): String {
    if (bytes < BYTES_PER_KIB) {
        return if (bytes < 0L) "—" else "$bytes B"
    }
    var value = bytes.toDouble()
    var unit = -1
    while (value >= BYTES_PER_KIB && unit < BINARY_UNITS.lastIndex) {
        value /= BYTES_PER_KIB
        unit++
    }
    val tenths = (value * TENTHS_PER_UNIT).roundToLong()
    val text =
        if (tenths % TENTHS_PER_UNIT == 0L) {
            "${tenths / TENTHS_PER_UNIT}"
        } else {
            "${tenths / TENTHS_PER_UNIT}.${tenths % TENTHS_PER_UNIT}"
        }
    return "$text ${BINARY_UNITS[unit]}"
}

private const val MILLIS_PER_DAY = 86_400_000L
private const val MILLIS_PER_HOUR = 3_600_000L
private const val MILLIS_PER_MINUTE = 60_000L
private const val DAYS_PER_ERA = 146_097L
private const val ERA_OFFSET_DAYS = 719_468L

/**
 * Formats an epoch timestamp as a short UTC date, or a dash when absent.
 *
 * The shared module has no platform date library, so this uses the civil-from-
 * days algorithm. UTC keeps the value stable across shells and tests.
 */
public fun formatEpochDate(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) {
        return "—"
    }
    val days = epochMillis / MILLIS_PER_DAY
    val millisOfDay = epochMillis % MILLIS_PER_DAY
    val shifted = days + ERA_OFFSET_DAYS
    val era = (if (shifted >= 0L) shifted else shifted - DAYS_PER_ERA + 1L) / DAYS_PER_ERA
    val dayOfEra = shifted - era * DAYS_PER_ERA
    val yearOfEra = (dayOfEra - dayOfEra / 1_460L + dayOfEra / 36_524L - dayOfEra / 146_096L) / 365L
    val year = yearOfEra + era * 400L
    val dayOfYear = dayOfEra - (365L * yearOfEra + yearOfEra / 4L - yearOfEra / 100L)
    val monthPrime = (5L * dayOfYear + 2L) / 153L
    val day = dayOfYear - (153L * monthPrime + 2L) / 5L + 1L
    val month = if (monthPrime < 10L) monthPrime + 3L else monthPrime - 9L
    val civilYear = if (month <= 2L) year + 1L else year
    val hours = millisOfDay / MILLIS_PER_HOUR
    val minutes = (millisOfDay % MILLIS_PER_HOUR) / MILLIS_PER_MINUTE
    return "${civilYear.toString().padStart(4, '0')}-${month.pad2()}-${day.pad2()} " +
        "${hours.pad2()}:${minutes.pad2()} UTC"
}

private fun Long.pad2(): String = toString().padStart(2, '0')
