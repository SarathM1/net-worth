package io.github.sarathm1.networth.ledger

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MembersTest {
    private val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext())

    private suspend fun names() = ledger.members.first().map { it.name }

    @Test fun `Members are listed in the order they were added`() = runTest {
        ledger.addMember("Arun")
        ledger.addMember("Meera")
        assertEquals(listOf("Arun", "Meera"), names())
    }

    @Test fun `renaming a Member keeps their place`() = runTest {
        val arun = ledger.addMember("Arun")
        ledger.addMember("Meera")
        ledger.renameMember(arun.id, "Arun K")
        assertEquals(listOf("Arun K", "Meera"), names())
    }

    @Test fun `moving a Member up or down swaps with the neighbour and stops at the ends`() = runTest {
        val arun = ledger.addMember("Arun")
        ledger.addMember("Meera")
        val amma = ledger.addMember("Amma")

        ledger.moveMember(amma.id, Direction.Up)
        assertEquals(listOf("Arun", "Amma", "Meera"), names())

        ledger.moveMember(arun.id, Direction.Up)
        assertEquals(listOf("Arun", "Amma", "Meera"), names())

        ledger.moveMember(arun.id, Direction.Down)
        assertEquals(listOf("Amma", "Arun", "Meera"), names())
    }

    @Test fun `a Member who owns nothing can be removed`() = runTest {
        val arun = ledger.addMember("Arun")
        ledger.addMember("Meera")
        ledger.removeMember(arun.id)
        assertEquals(listOf("Meera"), names())
    }

    @Test fun `a Member who owns an Account can't be removed`() = runTest {
        val arun = ledger.addMember("Arun")
        ledger.addAccount(AccountDraft("Gold", "gold", mapOf(arun.id to 100)))

        val refusal = runCatching { ledger.removeMember(arun.id) }.exceptionOrNull()

        assertEquals("Arun owns 1 Account", (refusal as? RuleBroken)?.message)
        assertEquals(listOf("Arun"), names())
    }

    @Test fun `names are trimmed and can't be blank`() = runTest {
        val arun = ledger.addMember("  Arun ")
        assertEquals(listOf("Arun"), names())

        val refusals = listOf(
            runCatching { ledger.addMember("  ") },
            runCatching { ledger.renameMember(arun.id, "") },
            runCatching { ledger.addAccount(AccountDraft(" ", "gold", mapOf(arun.id to 100))) },
        ).map { it.exceptionOrNull()?.message }

        assertEquals(List(3) { "A name is needed" }, refusals)
        assertEquals(listOf("Arun"), names())
    }
}
