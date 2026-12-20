package io.github.sarathm1.networth.ledger

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccountTypesTest {
    private val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext())

    @Test fun `a new Household already has the built-in Indian types`() = runTest {
        val types = ledger.accountTypes.first()
        assertEquals(
            listOf("Savings", "Fixed Deposit", "Recurring Deposit", "Mutual Fund", "Stocks", "PPF", "EPF", "NPS", "Gold", "Property"),
            types.filter { it.side == Side.Asset }.map { it.name },
        )
        assertEquals(
            listOf("Home Loan", "Vehicle Loan", "Personal Loan", "Credit Card"),
            types.filter { it.side == Side.Liability }.map { it.name },
        )
        assertTrue(types.all { it.builtIn })
    }

    @Test fun `a custom type is listed after the built-in ones and can be used`() = runTest {
        val crypto = ledger.addAccountType("Crypto", Side.Asset)
        val owner = mapOf(ledger.addMember("Arun").id to 100)
        ledger.addAccount(AccountDraft("Bitcoin", crypto, owner))

        assertEquals(AccountType(crypto, "Crypto", Side.Asset, builtIn = false), ledger.accountTypes.first().last())
        assertEquals("Crypto", ledger.accounts.first().single().type.name)
    }

    @Test fun `a custom type in use can be renamed but not switch sides or be deleted`() = runTest {
        val type = ledger.addAccountType("Crypto", Side.Asset)
        val owner = mapOf(ledger.addMember("Arun").id to 100)
        ledger.addAccount(AccountDraft("Bitcoin", type, owner))

        ledger.editAccountType(type, "Digital coins", Side.Asset)
        assertEquals("Digital coins", ledger.accounts.first().single().type.name)

        val inUse = "Digital coins is used by 1 Account"
        assertEquals(inUse, runCatching { ledger.editAccountType(type, "Digital coins", Side.Liability) }.exceptionOrNull()?.message)
        assertEquals(inUse, runCatching { ledger.deleteAccountType(type) }.exceptionOrNull()?.message)
        assertEquals(Side.Asset, ledger.accountTypes.first().last().side)
    }

    @Test fun `an unused custom type can switch sides and be deleted`() = runTest {
        val type = ledger.addAccountType("Family loan", Side.Asset)
        ledger.editAccountType(type, "Family loan", Side.Liability)
        assertEquals(Side.Liability, ledger.accountTypes.first().last().side)
        ledger.deleteAccountType(type)
        assertTrue(ledger.accountTypes.first().all { it.builtIn })
    }
}
