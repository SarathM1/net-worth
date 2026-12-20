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

    @Test fun `an empty month is pre-filled from the nearest earlier recorded month`() = runTest {
        val gold = account("Gold", "gold")
        ledger.record(sep, mapOf(gold to 5_90_000))
        ledger.record(dec, mapOf(gold to 6_12_000))

        val update = ledger.monthUpdate(nov).first()
        assertEquals(sep, update.prefilledFrom)
        assertEquals(null, update.recordedOn)
        assertEquals(mapOf(gold to 5_90_000L), update.values)
        assertEquals("looking at a month doesn't record it", listOf(sep, dec), ledger.snapshots.first().map { it.month })
    }

    @Test fun `a recorded month opens with its own values`() = runTest {
        val gold = account("Gold", "gold")
        ledger.record(nov, mapOf(gold to 6_00_000))
        ledger.record(dec, mapOf(gold to 6_12_000))

        val update = ledger.monthUpdate(nov).first()
        assertEquals(LocalDate.of(2026, 12, 20), update.recordedOn)
        assertEquals(null, update.prefilledFrom)
        assertEquals(mapOf(gold to 6_00_000L), update.values)
    }

    @Test fun `the very first month opens with every Account still to be filled in`() = runTest {
        account("Gold", "gold")
        val update = ledger.monthUpdate(dec).first()
        assertEquals(emptyMap<String, Long>(), update.values)
        assertEquals(listOf("Gold"), update.accounts.map { it.name })
    }

    @Test fun `an Account added this month isn't part of earlier months`() = runTest {
        val gold = account("Gold", "gold")
        ledger.record(nov, mapOf(gold to 6_00_000))
        val deposit = account("New FD", "fd", from = dec)

        assertEquals(listOf("Gold"), ledger.monthUpdate(nov).first().accounts.map { it.name })
        val december = ledger.monthUpdate(dec).first()
        assertEquals(listOf("Gold", "New FD"), december.accounts.map { it.name })
        assertEquals("no value yet", null, december.values[deposit])
    }

    @Test fun `a month can't be recorded while one of its Accounts has no value`() = runTest {
        val gold = account("Gold", "gold")
        account("New FD", "fd", from = dec)

        val refusal = runCatching { ledger.record(dec, mapOf(gold to 6_12_000)) }.exceptionOrNull()
        assertEquals("New FD needs a value", (refusal as? RuleBroken)?.message)
        assertEquals(emptyList<Snapshot>(), ledger.snapshots.first())

        ledger.record(nov, mapOf(gold to 6_00_000)) // New FD isn't in November
        assertEquals(listOf(nov), ledger.snapshots.first().map { it.month })
    }

    @Test fun `an archived Account leaves from that month on and stays in earlier ones`() = runTest {
        val gold = account("Gold", "gold")
        val rd = account("Old RD", "rd")
        ledger.record(nov, mapOf(gold to 6_00_000, rd to 1_00_000))
        ledger.record(dec, mapOf(gold to 6_12_000, rd to 1_00_000))
        ledger.archiveAccount(rd, from = dec)

        assertEquals(listOf("Gold"), ledger.monthUpdate(dec).first().accounts.map { it.name })
        assertEquals(listOf("Gold", "Old RD"), ledger.monthUpdate(nov).first().accounts.map { it.name })
        assertEquals(listOf(7_00_000L, 6_12_000L), ledger.snapshots.first().map { it.netWorth })
    }

    @Test fun `a restored Account comes back with its last known value`() = runTest {
        val gold = account("Gold", "gold")
        val rd = account("Old RD", "rd")
        ledger.record(oct, mapOf(gold to 5_90_000, rd to 1_00_000))
        ledger.archiveAccount(rd, from = nov)
        ledger.record(nov, mapOf(gold to 6_00_000))
        ledger.restoreAccount(rd)

        val update = ledger.monthUpdate(dec).first()
        assertEquals(nov, update.prefilledFrom)
        assertEquals(mapOf(gold to 6_00_000L, rd to 1_00_000L), update.values)
    }

    @Test fun `net worth and its change follow the values being entered`() = runTest {
        val flat = account("Flat", "property")
        val loan = account("Home loan", "home-loan")
        ledger.record(oct, mapOf(flat to 85_00_000, loan to 42_50_000))

        val update = ledger.monthUpdate(dec).first()
        val edited = update.values + (loan to 42_10_000)
        assertEquals(42_90_000L, update.netWorth(edited))
        assertEquals(oct, update.previous?.month)
        assertEquals(42_50_000L, update.previous?.netWorth)
        assertEquals("nothing before the first month", null, ledger.monthUpdate(oct).first().previous)
    }

    @Test fun `a month before the first recorded one can be filled in with Accounts added since`() = runTest {
        val gold = account("Gold", "gold", from = dec)
        val deposit = account("New FD", "fd", from = dec)
        ledger.record(dec, mapOf(gold to 6_12_000, deposit to 50_000))

        val october = ledger.monthUpdate(oct).first()
        assertEquals(listOf("Gold", "New FD"), october.accounts.map { it.name })
        assertEquals("either may be left out", setOf(gold, deposit), october.optional)

        ledger.record(oct, mapOf(gold to 5_90_000))
        assertEquals(listOf(5_90_000L, 6_62_000L), ledger.snapshots.first().map { it.netWorth })
        assertEquals("Gold has belonged since October", listOf("Gold"), ledger.monthUpdate(nov).first().accounts.map { it.name })
    }

    @Test fun `a month with no values at all isn't recorded`() = runTest {
        account("Gold", "gold", from = dec)
        val refusal = runCatching { ledger.record(oct, emptyMap()) }.exceptionOrNull()
        assertEquals("Enter at least one value", (refusal as? RuleBroken)?.message)
    }

    @Test fun `a Joint Account counts in full for the Household and by Ownership Share for each Member`() = runTest {
        val arun = ledger.addMember("Arun").id
        val meera = ledger.addMember("Meera").id
        val flat = ledger.addAccount(AccountDraft("Flat", "property", mapOf(arun to 60, meera to 40)), sep)
        val loan = ledger.addAccount(AccountDraft("Home loan", "home-loan", mapOf(arun to 50, meera to 50)), sep)
        val gold = ledger.addAccount(AccountDraft("Gold", "gold", mapOf(meera to 100)), sep)
        ledger.record(dec, mapOf(flat to 1_00_00_000, loan to 40_00_000, gold to 5_00_000))

        val snapshot = ledger.snapshots.first().single()
        assertEquals(65_00_000L, snapshot.netWorth)
        assertEquals(mapOf(arun to 40_00_000L, meera to 25_00_000L), snapshot.memberNetWorth)
    }
}
