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

    @Test fun `a share rounds to the nearest percent`() {
        assertEquals("5%", formatShare(48_000, 10_00_000))
        assertEquals("4%", formatShare(38_400, 10_00_000))
        assertEquals("91%", formatShare(9_11_100, 10_00_000))
    }

    @Test fun `a share that rounds to nothing, or to everything, says it is less`() {
        assertEquals("<1%", formatShare(2_400, 10_00_000))
        assertEquals(">99%", formatShare(9_97_600, 10_00_000))
        assertEquals("0%", formatShare(0, 10_00_000))
        assertEquals("100%", formatShare(10_00_000, 10_00_000))
    }

    @Test fun `a short amount keeps three figures in crore, lakh or thousand`() {
        val cases = mapOf(
            1_33_22_400L to "₹1.33 Cr", 12_34_56_789L to "₹12.3 Cr", 1_00_00_000L to "₹1 Cr",
            56_50_000L to "₹56.5 L", 5_00_000L to "₹5 L", 99_95_000L to "₹1 Cr",
            56_490L to "₹56.5k", 999L to "₹999", 0L to "₹0", -2_33_300L to "−₹2.33 L",
        )
        cases.forEach { (amount, shown) -> assertEquals("amount $amount", shown, formatRupeesShort(amount)) }
    }
}
