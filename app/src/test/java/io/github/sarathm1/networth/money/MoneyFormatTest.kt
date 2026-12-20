package io.github.sarathm1.networth.money

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormatTest {
    @Test fun `small amounts have no separators`() = assertEquals("₹999", formatRupees(999))
}
