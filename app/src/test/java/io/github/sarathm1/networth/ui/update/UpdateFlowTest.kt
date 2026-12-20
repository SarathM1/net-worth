package io.github.sarathm1.networth.ui.update

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.sarathm1.networth.ledger.AccountDraft
import io.github.sarathm1.networth.ledger.HouseholdLedger
import io.github.sarathm1.networth.ui.theme.LedgerTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/** Reviewing and saving a month, from the owner's side of the screen. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w405dp-h880dp-480dpi")
class UpdateFlowTest {
    @get:Rule val compose = createComposeRule()

    private val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2026, 12, 20) }
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)

    private fun household(vararg months: YearMonth): Pair<String, String> = runBlocking {
        val owner = mapOf(ledger.addMember("Arun").id to 100)
        val flat = ledger.addAccount(AccountDraft("Flat", "property", owner), nov)
        val gold = ledger.addAccount(AccountDraft("Gold", "gold", owner), nov)
        months.forEach { ledger.record(it, mapOf(flat to 85_00_000, gold to 6_00_000)) }
        flat to gold
    }

    private fun open() = compose.setContent {
        LedgerTheme { UpdateScreen(onExit = {}, viewModel = UpdateViewModel(ledger, SavedStateHandle())) }
    }

    private fun tap(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text), 5_000)
        compose.onNodeWithText(text).performClick()
    }

    private fun recorded() = runBlocking { ledger.snapshots.first() }

    @Test fun `changing one Account, reviewing it and saving records the month`() {
        val (flat, gold) = household(nov)
        open()
        tap("Gold")
        listOf("6", "1", "2", "00", "0").forEach(::tap)
        tap("Done")
        tap("Save December · 1 change")

        // Only the change is listed, old value and new.
        compose.onNodeWithText("₹6,00,000").assertIsDisplayed()
        compose.onNodeWithText("₹6,12,000").assertIsDisplayed()
        compose.onNodeWithText("Flat").assertDoesNotExist()
        assertEquals("nothing is saved before the review", listOf(nov), recorded().map { it.month })

        tap("Save December")
        compose.waitUntil(5_000) { recorded().size == 2 }
        assertEquals(dec, recorded().last().month)
        assertEquals(mapOf(flat to 85_00_000L, gold to 6_12_000L), recorded().last().values)
    }

    @Test fun `an unrecorded month can be saved as it is`() {
        household(nov)
        open()
        tap("Save December")
        compose.waitUntilAtLeastOneExists(hasText("Nothing changed", substring = true), 5_000)
        tap("Save December")
        compose.waitUntil(5_000) { recorded().size == 2 }
        assertEquals(91_00_000L, recorded().last().netWorth)
    }

    @Test fun `a recorded month with no edits has nothing to save`() {
        household(nov, dec)
        open()
        compose.waitUntilAtLeastOneExists(hasText("No changes"), 5_000)
        compose.onNodeWithText("No changes").assertIsNotEnabled()
    }
}
