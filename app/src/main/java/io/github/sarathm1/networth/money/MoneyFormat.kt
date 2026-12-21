package io.github.sarathm1.networth.money

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Formats a whole-rupee amount for display in Indian grouping, always in full
 * (₹1,10,23,300): the last three digits, then groups of two.
 *
 * A negative amount (only a negative net worth is ever shown that way) gets a true
 * minus sign before the ₹. Liabilities are stored and shown as positive amounts.
 */
fun formatRupees(rupees: Long): String {
    val sign = if (rupees < 0) "−" else ""
    val digits = rupees.toString().removePrefix("-") // safe for Long.MIN_VALUE, unlike abs()
    if (digits.length <= 3) return "$sign₹$digits"
    val head = digits.dropLast(3)
    val pairs = head.reversed().chunked(2).joinToString(",").reversed()
    return "$sign₹$pairs,${digits.takeLast(3)}"
}

/**
 * [part] as a whole-percent share of [whole], rounded half up. A share that isn't nothing never reads 0%,
 * and one that isn't everything never reads 100%.
 */
fun formatShare(part: Long, whole: Long): String {
    val percent = (part * 200 + whole) / (whole * 2)
    return when {
        percent == 0L && part != 0L -> "<1%"
        percent == 100L && part != whole -> ">99%"
        else -> "$percent%"
    }
}

/** A whole-rupee amount in three figures for a chart scale: ₹1.33 Cr, ₹56.5 L, ₹56.5k, ₹999. */
fun formatRupeesShort(rupees: Long): String {
    val sign = if (rupees < 0) "−" else ""
    val size = BigDecimal(rupees).abs().round(MathContext(3, RoundingMode.HALF_UP))
    val (unit, name) = SHORT_UNITS.firstOrNull { size >= it.first } ?: return "$sign₹${size.toPlainString()}"
    return "$sign₹${size.divide(unit).stripTrailingZeros().toPlainString()}$name"
}

private val SHORT_UNITS = listOf(BigDecimal(1_00_00_000) to " Cr", BigDecimal(1_00_000) to " L", BigDecimal(1_000) to "k")
