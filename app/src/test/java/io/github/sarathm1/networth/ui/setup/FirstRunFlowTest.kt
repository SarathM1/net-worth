package io.github.sarathm1.networth.ui.setup

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import io.github.sarathm1.networth.ledger.AccountDraft
import io.github.sarathm1.networth.ledger.HouseholdLedger
import io.github.sarathm1.networth.sheet.Cell
import io.github.sarathm1.networth.sheet.Device
import io.github.sarathm1.networth.sheet.FakeSheet
import io.github.sarathm1.networth.sheet.MirrorStore
import io.github.sarathm1.networth.sheet.SheetMirror
import io.github.sarathm1.networth.ui.theme.LedgerTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** From first launch to the dashboard, on both doors. Google's own screens are stood in for by [Google]. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w405dp-h880dp-480dpi")
class FirstRunFlowTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val folder = TemporaryFolder()

    private val sheet = FakeSheet()
    private val at = Instant.parse("2026-12-14T06:00:00Z")

    private inner class Phone(name: String) {
        val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2026, 12, 20) }
        val store = MirrorStore(PreferenceDataStoreFactory.create { File(folder.root, "$name.preferences_pb") })
        val mirror = SheetMirror(ledger, sheet, store, { Device(name, runBlocking { store.deviceName.first() } ?: name) }, "NetWorth", clock = { at })
    }

    /** What Google's screens and the lock prompt answer in these tests. */
    private inner class Google : GoogleSteps {
        var picked: String? = null
        var lockedOn = false
        override suspend fun signIn() = "you@gmail.com"
        override suspend fun pick() = picked
        override suspend fun turnOnLock() = true.also { lockedOn = true }
    }

    private val google = Google()
    private val vivo = Phone("vivo X300 FE")
    private var done = false

    /** Another phone already keeps a Household in the Sheet. */
    private fun sheetElsewhere() = runBlocking {
        val pixel = Phone("Pixel 8")
        val arun = pixel.ledger.addMember("Arun").id
        val meera = pixel.ledger.addMember("Meera").id
        val flat = pixel.ledger.addAccount(AccountDraft("Flat", "property", mapOf(arun to 50, meera to 50)), YearMonth.of(2026, 11))
        pixel.ledger.record(YearMonth.of(2026, 11), mapOf(flat to 85_00_000))
        pixel.ledger.record(YearMonth.of(2026, 12), mapOf(flat to 86_00_000))
        pixel.mirror.connect()
    }

    private fun open() = compose.setContent {
        LedgerTheme { FirstRunScreen(vivo.ledger, vivo.mirror, google, phoneName = "vivo X300 FE", onDone = { done = true }) }
    }

    private fun tap(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text), 5_000)
        compose.onNodeWithText(text).performClick()
    }

    private fun see(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 5_000)

    private fun type(field: String, text: String) {
        val node = hasSetTextAction() and (hasText(field) or hasContentDescription(field))
        compose.waitUntilAtLeastOneExists(node, 5_000)
        compose.onNode(node).performTextReplacement(text)
    }

    private fun editor() = sheet.tabs(runBlocking { sheet.find()!! }).getValue("Meta").rows.first { it[0] == Cell.Text("editorName") }[1]

    @Test fun `a returning owner signs in, sees the Sheet found, names the phone and restores`() {
        sheetElsewhere()
        open()
        tap("I’ve used NetWorth before")

        see("Welcome back")
        see("Pixel 8")
        see("14 Dec 2026")
        compose.onNodeWithText("Months recorded").assertExists()
        type("vivo X300 FE", "Meera’s vivo")
        tap("Restore")

        compose.waitUntil(5_000) { done }
        assertEquals(listOf("Arun", "Meera"), runBlocking { vivo.ledger.members.first().map { it.name } })
        assertEquals(Cell.Text("Meera’s vivo"), editor())
    }

    @Test fun `a returning owner with no Sheet can start a new household instead`() {
        open()
        tap("I’ve used NetWorth before")

        see("No NetWorth Sheet in this Drive")
        compose.onNodeWithText("Use an existing Sheet…").assertExists()
        tap("Start a new household instead")
        see("STEP 1 OF 5")
    }

    @Test fun `a new household goes through five steps and lands on the dashboard`() {
        open()
        tap("Start a new household")
        see("STEP 1 OF 5")
        tap("Turn on lock")
        see("STEP 2 OF 5")
        tap("Connect Google account")
        see("STEP 3 OF 5")
        tap("Create a new Sheet")
        see("STEP 4 OF 5")
        tap("Next")
        see("STEP 5 OF 5")
        type("Your name", "Arun")
        tap("+ Add someone")
        type("Their name", "Meera")
        tap("Finish")

        compose.waitUntil(5_000) { done }
        assertEquals(true, google.lockedOn)
        assertEquals(listOf("Arun", "Meera"), runBlocking { vivo.ledger.members.first().map { it.name } })
        assertEquals(1, sheet.count)
    }

    @Test fun `a new household that finds a Sheet can start fresh and leave it be`() {
        sheetElsewhere()
        open()
        tap("Start a new household")
        tap("Not now")
        tap("Connect Google account")
        see("Found your NetWorth Sheet")
        tap("Start fresh")
        see("STEP 4 OF 5")

        assertEquals(2, sheet.count)
        assertEquals(emptyList<Any>(), runBlocking { vivo.ledger.members.first() })
    }

    @Test fun `restoring a Sheet left empty by an unfinished setup still asks who is in the household`() {
        runBlocking { Phone("Pixel 8").mirror.connect() }
        open()
        tap("I’ve used NetWorth before")
        see("Welcome back")
        tap("Restore")

        see("STEP 5 OF 5")
        assertEquals(false, done)
    }
}
