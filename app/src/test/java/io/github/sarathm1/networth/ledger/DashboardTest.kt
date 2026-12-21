package io.github.sarathm1.networth.ledger

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
class DashboardTest {
    private val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2026, 12, 20) }
    private val sep = YearMonth.of(2026, 9)
    private val oct = YearMonth.of(2026, 10)
    private val dec = YearMonth.of(2026, 12)

    private val arun = runBlocking { ledger.addMember("Arun").id }
    private val meera = runBlocking { ledger.addMember("Meera").id }

    private suspend fun account(name: String, type: String, shares: Map<String, Int> = mapOf(arun to 100), from: YearMonth = YearMonth.of(2025, 1)) =
        ledger.addAccount(AccountDraft(name, type, shares), from)

    private suspend fun dashboard(memberId: String? = null) = ledger.dashboard(memberId).first()

    @Test fun `there is nothing to show before the first Snapshot`() = runTest {
        account("Gold", "gold")
        assertEquals(null, dashboard())
    }

    @Test fun `it shows the latest recorded month against the one recorded before it`() = runTest {
        val flat = account("Flat", "property")
        val loan = account("Home loan", "home-loan")
        ledger.record(oct, mapOf(flat to 85_00_000, loan to 42_50_000))
        ledger.record(dec, mapOf(flat to 85_00_000, loan to 42_10_000))

        val page = dashboard()!!
        assertEquals(dec, page.month)
        assertEquals(42_90_000L, page.netWorth)
        assertEquals(85_00_000L, page.owned)
        assertEquals(42_10_000L, page.owed)
        assertEquals(MonthNetWorth(oct, 42_50_000), page.previous)
    }

    @Test fun `Members' shares of a Joint Account add up to it to the rupee`() = runTest {
        val flat = account("Flat", "property", mapOf(arun to 50, meera to 50))
        ledger.record(dec, mapOf(flat to 10_00_001))

        val shares = ledger.snapshots.first().single().memberNetWorth
        assertEquals(setOf(5_00_000L, 5_00_001L), shares.values.toSet())
        assertEquals(dashboard()!!.netWorth, shares.values.sum())
    }

    @Test fun `a Member's page counts Joint Accounts at their share`() = runTest {
        val flat = account("Flat", "property", mapOf(arun to 60, meera to 40))
        val loan = account("Home loan", "home-loan", mapOf(arun to 50, meera to 50))
        val gold = account("Gold", "gold", mapOf(meera to 100))
        ledger.record(oct, mapOf(flat to 1_00_00_000, loan to 42_00_000, gold to 5_00_000))
        ledger.record(dec, mapOf(flat to 1_00_00_000, loan to 40_00_000, gold to 5_00_000))

        val page = dashboard(meera)!!
        assertEquals(25_00_000L, page.netWorth)
        assertEquals(45_00_000L, page.owned)
        assertEquals(20_00_000L, page.owed)
        assertEquals(MonthNetWorth(oct, 24_00_000), page.previous)
    }

    @Test fun `the trend keeps empty months as gaps`() = runTest {
        val gold = account("Gold", "gold")
        ledger.record(sep, mapOf(gold to 5_80_000))
        ledger.record(oct, mapOf(gold to 5_90_000))
        ledger.record(dec, mapOf(gold to 6_12_000))

        val nov = YearMonth.of(2026, 11)
        val expected = listOf(MonthNetWorth(sep, 5_80_000), MonthNetWorth(oct, 5_90_000), MonthNetWorth(nov, null), MonthNetWorth(dec, 6_12_000))
        assertEquals(expected, dashboard()!!.history)
    }

    @Test fun `a range runs back in calendar months and starts at its first recorded month`() = runTest {
        val gold = account("Gold", "gold")
        // January 2025 to December 2026, with December 2025 and July 2026 empty.
        val empty = setOf(YearMonth.of(2025, 12), YearMonth.of(2026, 7))
        val months = generateSequence(YearMonth.of(2025, 1)) { it.plusMonths(1) }.takeWhile { it <= dec } - empty
        months.forEachIndexed { i, month -> ledger.record(month, mapOf(gold to 1_000L * (i + 1))) }

        val page = dashboard()!!
        assertEquals("a year back is an empty month, so it starts at the next", YearMonth.of(2026, 1), page.window(TrendRange.Y1).first().month)
        assertEquals((9..12).map { YearMonth.of(2026, it) }, page.window(TrendRange.M3).map { it.month })
        assertEquals(page.history, page.window(TrendRange.All))
        assertEquals(dec, page.window(TrendRange.Y1).last().month)
    }

    @Test fun `only ranges the history reaches beyond are offered`() = runTest {
        val gold = account("Gold", "gold")
        ledger.record(YearMonth.of(2025, 1), mapOf(gold to 1_000))
        ledger.record(dec, mapOf(gold to 2_000))

        assertEquals(listOf(TrendRange.M3, TrendRange.M6, TrendRange.Y1, TrendRange.All), dashboard()!!.ranges)
    }

    @Test fun `the breakdowns go by Member and by type, largest type first`() = runTest {
        val savings = account("SBI", "savings")
        val salary = account("HDFC", "savings", mapOf(meera to 100))
        val flat = account("Flat", "property", mapOf(arun to 50, meera to 50))
        val loan = account("Home loan", "home-loan")
        ledger.record(dec, mapOf(savings to 1_00_000, salary to 2_00_000, flat to 80_00_000, loan to 30_00_000))

        val page = dashboard()!!
        assertEquals(listOf("Arun" to 11_00_000L, "Meera" to 42_00_000L), page.byMember.map { it.member.name to it.netWorth })
        assertEquals(listOf("Property" to 80_00_000L, "Savings" to 3_00_000L), page.assets.map { it.type.name to it.total })
        assertEquals(listOf("Home Loan" to 30_00_000L), page.liabilities.map { it.type.name to it.total })

        val hers = dashboard(meera)!!
        assertEquals(listOf("Property" to 40_00_000L, "Savings" to 2_00_000L), hers.assets.map { it.type.name to it.total })
        assertEquals(emptyList<TypeTotal>(), hers.liabilities)
        assertEquals("only on the Household's page", emptyList<MemberTotal>(), hers.byMember)
    }

    @Test fun `what moved is ordered by size and signed by its effect on net worth`() = runTest {
        val gold = account("Gold", "gold")
        val loan = account("Home loan", "home-loan", mapOf(arun to 50, meera to 50))
        val rd = account("Old RD", "rd")
        val ppf = account("PPF", "ppf")
        ledger.record(oct, mapOf(gold to 6_00_000, loan to 42_50_000, rd to 1_00_000, ppf to 5_00_000))
        ledger.archiveAccount(rd, from = dec)
        val deposit = account("New FD", "fd", from = dec)
        ledger.record(dec, mapOf(gold to 5_95_000, loan to 42_10_000, ppf to 5_00_000, deposit to 90_000))

        val page = dashboard()!!
        assertEquals(
            listOf("Old RD" to -1_00_000L, "New FD" to 90_000L, "Home loan" to 40_000L, "Gold" to -5_000L),
            page.moved.map { it.account.name to it.effect },
        )
        assertEquals(1, page.unchanged)

        val hers = dashboard(meera)!!.moved.single()
        assertEquals(20_000L, hers.effect)
        assertEquals(40_000L, hers.fullEffect)
        assertEquals(50, hers.percent)
    }

    @Test fun `a Member who owns no Account has no page to show`() = runTest {
        val gold = account("Gold", "gold")
        ledger.record(dec, mapOf(gold to 6_00_000))

        assertEquals(null, dashboard(meera))
    }

    @Test fun `a change over many months is measured from after the last gap of a year or more`() {
        fun months(from: YearMonth, to: YearMonth, empty: Set<YearMonth>) =
            generateSequence(from) { it.plusMonths(1) }.takeWhile { it <= to }.map { MonthNetWorth(it, if (it in empty) null else 1_000L) }.toList()
        val start = YearMonth.of(2020, 12)
        val restart = YearMonth.of(2022, 10)
        val longGap = generateSequence(start.plusMonths(1)) { it.plusMonths(1) }.takeWhile { it < restart }.toSet()

        assertEquals(restart, trendStart(months(start, dec, longGap + YearMonth.of(2026, 11))).month)
        assertEquals("a short gap doesn't move it", start, trendStart(months(start, dec, setOf(YearMonth.of(2021, 3)))).month)
    }
}
