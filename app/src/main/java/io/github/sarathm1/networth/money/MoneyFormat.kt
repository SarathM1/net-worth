package io.github.sarathm1.networth.money

/**
 * Formats a whole-rupee amount for display in Indian grouping, always in full
 * (₹1,10,23,300): the last three digits, then groups of two.
 */
fun formatRupees(rupees: Long): String {
    val digits = rupees.toString()
    if (digits.length <= 3) return "₹$digits"
    val head = digits.dropLast(3)
    val pairs = head.reversed().chunked(2).joinToString(",").reversed()
    return "₹$pairs,${digits.takeLast(3)}"
}
