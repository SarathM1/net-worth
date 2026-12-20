package io.github.sarathm1.networth.ledger

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
class SnapshotsTest {
    private var today = LocalDate.of(2026, 12, 20)
    private val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { today }

    private val sep = YearMonth.of(2026, 9)
    private val oct = YearMonth.of(2026, 10)
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)

    private suspend fun account(name: String, typeId: String, from: YearMonth = sep): String {
        val owner = ledger.members.first().firstOrNull() ?: ledger.addMember("Arun")
        return ledger.addAccount(AccountDraft(name, typeId, mapOf(owner.id to 100)), from)
    }

    @Test fun `net worth is Assets minus Liabilities`() = runTest {
        val flat = account("Flat", "property")
        val loan = account("Home loan", "home-loan")
        ledger.record(dec, mapOf(flat to 85_00_000, loan to 42_10_000))

        val snapshot = ledger.snapshots.first().single()
        assertEquals(dec, snapshot.month)
        assertEquals(42_90_000L, snapshot.netWorth)
    }

    @Test fun `recording a month again replaces its Snapshot`() = runTest {
        val gold = account("Gold", "gold")
        ledger.record(dec, mapOf(gold to 6_00_000))
        today = LocalDate.of(2026, 12, 28)
        ledger.record(dec, mapOf(gold to 6_12_000))

        val snapshot = ledger.snapshots.first().single()
        assertEquals(6_12_000L, snapshot.netWorth)
        assertEquals(LocalDate.of(2026, 12, 28), snapshot.recordedOn)
    }
}
