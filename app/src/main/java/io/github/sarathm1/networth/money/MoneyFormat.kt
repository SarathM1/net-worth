package io.github.sarathm1.networth.money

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
