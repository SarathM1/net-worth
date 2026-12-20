package io.github.sarathm1.networth.ledger

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PersistenceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun `the Household is still there after the app restarts`() = runTest {
        val before = HouseholdLedger.open(context)
        val arun = before.addMember("Arun")
        before.addAccount(AccountDraft("Gold", "gold", mapOf(arun.id to 100)))
        before.close()

        val after = HouseholdLedger.open(context)
        assertEquals(listOf(arun), after.members.first())
        assertEquals(listOf("Gold"), after.accounts.first().map { it.name })
        after.close()
    }
}
