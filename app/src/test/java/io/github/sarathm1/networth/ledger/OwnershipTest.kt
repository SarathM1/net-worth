package io.github.sarathm1.networth.ledger

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OwnershipTest {
    private val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext())

    @Test fun `Ownership Shares must add up to 100`() = runTest {
        val arun = ledger.addMember("Arun").id
        val meera = ledger.addMember("Meera").id
        listOf(mapOf(arun to 60, meera to 30), mapOf(arun to 100, meera to 0), emptyMap()).forEach { shares ->
            val refusal = runCatching { ledger.addAccount(AccountDraft("Flat", "property", shares)) }.exceptionOrNull()
            assertEquals("Ownership Shares must add up to 100%", (refusal as? RuleBroken)?.message)
        }
        assertEquals(emptyList<Account>(), ledger.accounts.first())
    }

    @Test fun `splitting equally always adds up to 100`() {
        assertEquals(mapOf("a" to 100), splitEqually(listOf("a")))
        assertEquals(mapOf("a" to 50, "b" to 50), splitEqually(listOf("a", "b")))
        assertEquals(mapOf("a" to 34, "b" to 33, "c" to 33), splitEqually(listOf("a", "b", "c")))
    }
}
