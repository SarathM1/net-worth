package io.github.sarathm1.networth.ledger

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccountsTest {
    private val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext())

    private suspend fun accounts() = ledger.accounts.first()
    private fun ownedBy(m: Member) = mapOf(m.id to 100)

    @Test fun `an added Account keeps its name, type, owner and note`() = runTest {
        val arun = ledger.addMember("Arun")
        ledger.addAccount(AccountDraft("SBI savings", typeId = "savings", shares = ownedBy(arun), note = "ending 4521"))

        val account = accounts().single()
        assertEquals("SBI savings", account.name)
        assertEquals("Savings", account.type.name)
        assertEquals(Side.Asset, account.type.side)
        assertEquals(mapOf(arun.id to 100), account.shares)
        assertEquals("ending 4521", account.note)
    }

    @Test fun `editing an Account changes its details, including who owns it`() = runTest {
        val arun = ledger.addMember("Arun")
        val meera = ledger.addMember("Meera")
        val id = ledger.addAccount(AccountDraft("Deposit", "savings", ownedBy(arun)))

        ledger.editAccount(id, AccountDraft("HDFC deposit", "fd", ownedBy(meera), note = "matures 2028"))

        val account = accounts().single()
        assertEquals(id, account.id)
        assertEquals("HDFC deposit", account.name)
        assertEquals("Fixed Deposit", account.type.name)
        assertEquals(mapOf(meera.id to 100), account.shares)
        assertEquals("matures 2028", account.note)
    }

    @Test fun `moving an Account skips over Accounts on the other side`() = runTest {
        val owner = ownedBy(ledger.addMember("Arun"))
        ledger.addAccount(AccountDraft("Savings", "savings", owner))
        ledger.addAccount(AccountDraft("Home loan", "home-loan", owner))
        val gold = ledger.addAccount(AccountDraft("Gold", "gold", owner))

        ledger.moveAccount(gold, Direction.Up)
        assertEquals(listOf("Gold", "Savings"), accounts().filter { it.type.side == Side.Asset }.map { it.name })

        ledger.moveAccount(gold, Direction.Up)
        assertEquals(listOf("Gold", "Savings"), accounts().filter { it.type.side == Side.Asset }.map { it.name })
    }

    @Test fun `moving an Account skips over archived ones`() = runTest {
        val owner = ownedBy(ledger.addMember("Arun"))
        ledger.addAccount(AccountDraft("Savings", "savings", owner))
        val rd = ledger.addAccount(AccountDraft("Old RD", "rd", owner))
        val gold = ledger.addAccount(AccountDraft("Gold", "gold", owner))
        ledger.archiveAccount(rd, from = ledger.thisMonth)

        ledger.moveAccount(gold, Direction.Up)
        assertEquals(listOf("Gold", "Savings"), accounts().filter { it.archivedFrom == null }.map { it.name })
    }
}
