package io.nexus.ui.components

import kotlin.math.roundToLong

private const val BYTES_PER_KIB = 1024L
private const val TENTHS_PER_UNIT = 10L
private val BINARY_UNITS = listOf("KB", "MB", "GB", "TB")

/**
 * Formats a byte count with a binary unit and at most one decimal place.
 *
 * The library lists real imported sizes; this formats the verified byte count.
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
private const val DAYS_PER_YEAR = 365L
private const val YEARS_PER_ERA = 400L
private const val DAYS_PER_FOUR_YEARS = 1_460L
private const val DAYS_PER_HUNDRED_YEARS = 36_524L
private const val DAYS_PER_FOUR_HUNDRED_YEARS = 146_096L
private const val YEARS_PER_LEAP_CYCLE = 4L
private const val YEARS_PER_CENTURY = 100L
private const val MONTHS_PER_CYCLE = 5L
private const val DAYS_PER_MONTH_CYCLE = 153L
private const val MONTHS_BEFORE_MARCH = 3L
private const val MONTHS_AFTER_DECEMBER = 9L
private const val JANUARY_MONTH_INDEX = 10L
private const val YEAR_DIGITS = 4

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
    val yearOfEra =
        (
            dayOfEra - dayOfEra / DAYS_PER_FOUR_YEARS + dayOfEra / DAYS_PER_HUNDRED_YEARS -
                dayOfEra / DAYS_PER_FOUR_HUNDRED_YEARS
        ) / DAYS_PER_YEAR
    val year = yearOfEra + era * YEARS_PER_ERA
    val dayOfYear =
        dayOfEra - (DAYS_PER_YEAR * yearOfEra + yearOfEra / YEARS_PER_LEAP_CYCLE - yearOfEra / YEARS_PER_CENTURY)
    val monthPrime = (MONTHS_PER_CYCLE * dayOfYear + 2L) / DAYS_PER_MONTH_CYCLE
    val day = dayOfYear - (DAYS_PER_MONTH_CYCLE * monthPrime + 2L) / MONTHS_PER_CYCLE + 1L
    val month =
        if (monthPrime < JANUARY_MONTH_INDEX) {
            monthPrime + MONTHS_BEFORE_MARCH
        } else {
            monthPrime - MONTHS_AFTER_DECEMBER
        }
    val civilYear = if (month <= 2L) year + 1L else year
    val hours = millisOfDay / MILLIS_PER_HOUR
    val minutes = (millisOfDay % MILLIS_PER_HOUR) / MILLIS_PER_MINUTE
    return "${civilYear.toString().padStart(YEAR_DIGITS, '0')}-${month.pad2()}-${day.pad2()} " +
        "${hours.pad2()}:${minutes.pad2()} UTC"
}

private fun Long.pad2(): String = toString().padStart(2, '0')
