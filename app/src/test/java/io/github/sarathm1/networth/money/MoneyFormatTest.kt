package io.github.sarathm1.networth.money

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormatTest {
    @Test fun `small amounts have no separators`() = assertEquals("₹999", formatRupees(999))

    @Test fun `thousands get one comma`() = assertEquals("₹1,000", formatRupees(1_000))

    @Test fun `lakhs group in twos above the thousands`() = assertEquals("₹1,10,23,300", formatRupees(1_10_23_300))

    @Test fun `a negative net worth gets a minus sign before the rupee sign`() = assertEquals("−₹2,33,300", formatRupees(-2_33_300))
}
