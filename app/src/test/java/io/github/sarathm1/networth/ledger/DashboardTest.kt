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
}
