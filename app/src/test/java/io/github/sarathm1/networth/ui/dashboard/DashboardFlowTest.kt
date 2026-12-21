package io.github.sarathm1.networth.ui.dashboard

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import io.github.sarathm1.networth.ledger.AccountDraft
import io.github.sarathm1.networth.ledger.HouseholdLedger
import io.github.sarathm1.networth.sheet.MirrorStatus
import io.github.sarathm1.networth.ui.theme.LedgerTheme
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/** The front page, read as the owner sees it. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w405dp-h880dp-480dpi")
class DashboardFlowTest {
    @get:Rule val compose = createComposeRule()

    private val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2026, 12, 20) }

    private fun open() = compose.setContent {
        LedgerTheme { DashboardScreen(onUpdate = {}, onSettings = {}, viewModel = DashboardViewModel(ledger, flowOf(MirrorStatus.NotConnected), SavedStateHandle())) }
    }

    private fun tap(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text), 5_000)
        compose.onNodeWithText(text).performClick()
    }

    @Test fun `a Member who owns nothing is told so, not shown a page of zeros`() {
        runBlocking {
            val arun = ledger.addMember("Arun").id
            ledger.addMember("Meera")
            val gold = ledger.addAccount(AccountDraft("Gold", "gold", mapOf(arun to 100)), YearMonth.of(2026, 12))
            ledger.record(YearMonth.of(2026, 12), mapOf(gold to 6_00_000))
        }
        open()
        tap("Meera")

        compose.waitUntilAtLeastOneExists(hasText("Meera doesn’t own any Accounts yet"), 5_000)
        compose.onNodeWithText("Give Meera a share of an Account in the update to see a net worth here.").assertExists()
    }

    @Test fun `a range under the chart changes how far back the dashboard looks`() {
        runBlocking {
            val arun = ledger.addMember("Arun").id
            val gold = ledger.addAccount(AccountDraft("Gold", "gold", mapOf(arun to 100)), YearMonth.of(2023, 1))
            generateSequence(YearMonth.of(2023, 1)) { it.plusMonths(1) }.takeWhile { it <= YearMonth.of(2026, 12) }
                .forEachIndexed { i, month -> ledger.record(month, mapOf(gold to 1_00_000L + i * 1_000L)) }
        }
        open()

        compose.waitUntilAtLeastOneExists(hasText("over 12 months", substring = true), 5_000)
        listOf("3M", "6M", "1Y", "3Y", "All").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("5Y").assertDoesNotExist()

        tap("3M")
        compose.waitUntilAtLeastOneExists(hasText("over 3 months", substring = true), 5_000)
        tap("All")
        compose.waitUntilAtLeastOneExists(hasText("over 47 months", substring = true), 5_000)
    }
}
