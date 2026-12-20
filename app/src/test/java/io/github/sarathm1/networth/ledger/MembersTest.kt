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
}
