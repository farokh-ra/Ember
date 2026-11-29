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
