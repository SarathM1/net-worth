package io.github.sarathm1.networth.money

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormatTest {
    @Test fun `small amounts have no separators`() = assertEquals("₹999", formatRupees(999))

    @Test fun `thousands get one comma`() = assertEquals("₹1,000", formatRupees(1_000))

    @Test fun `lakhs group in twos above the thousands`() = assertEquals("₹1,10,23,300", formatRupees(1_10_23_300))

    @Test fun `a negative net worth gets a minus sign before the rupee sign`() = assertEquals("−₹2,33,300", formatRupees(-2_33_300))

    @Test fun `grouping boundaries`() {
        val cases = mapOf(
            0L to "₹0", 99_999L to "₹99,999", 1_00_000L to "₹1,00,000",
            99_99_999L to "₹99,99,999", 1_00_00_000L to "₹1,00,00,000",
            12_34_56_78_90_123L to "₹12,34,56,78,90,123", -999L to "−₹999",
        )
        cases.forEach { (amount, shown) -> assertEquals("amount $amount", shown, formatRupees(amount)) }
    }
}
