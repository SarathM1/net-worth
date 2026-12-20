package io.github.sarathm1.networth.ui.sheet

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import io.github.sarathm1.networth.ledger.AccountDraft
import io.github.sarathm1.networth.ledger.HouseholdLedger
import io.github.sarathm1.networth.sheet.Device
import io.github.sarathm1.networth.sheet.FakeSheet
import io.github.sarathm1.networth.sheet.MirrorStatus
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

/** The full-screen choice on a phone another phone has taken over. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w405dp-h880dp-480dpi")
class TakeoverFlowTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val folder = TemporaryFolder()

    private val sheet = FakeSheet()
    private val at = Instant.parse("2026-12-14T06:00:00Z")

    private inner class Phone(name: String) {
        val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2026, 12, 20) }
        val mirror = SheetMirror(ledger, sheet, MirrorStore(PreferenceDataStoreFactory.create { File(folder.root, "$name.preferences_pb") }), { Device(name, name) }, "NetWorth", clock = { at })
    }

    private val pixel = Phone("Pixel 9")
    private val vivo = Phone("Vivo X300 FE")

    /** The Pixel set up the Household; the Vivo took it over, then the Pixel tried to push. */
    private fun takenOver(): MirrorStatus.TakenOver = runBlocking {
        val arun = pixel.ledger.addMember("Arun").id
        val flat = pixel.ledger.addAccount(AccountDraft("Flat", "property", mapOf(arun to 100)), YearMonth.of(2026, 12))
        pixel.ledger.record(YearMonth.of(2026, 12), mapOf(flat to 85_00_000))
        pixel.mirror.connect()
        vivo.mirror.restore(sheet.only)
        pixel.ledger.addMember("Meera")
        pixel.mirror.push()
        pixel.mirror.status.first() as MirrorStatus.TakenOver
    }

    private var looking = false

    private fun open(status: MirrorStatus.TakenOver) = compose.setContent {
        LedgerTheme { TakeoverScreen(status, onRestore = { pixel.mirror.restore(sheet.only) }, onOverwrite = { pixel.mirror.overwrite() }, onLook = { looking = true }) }
    }

    private fun tap(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text), 5_000)
        compose.onNodeWithText(text).performClick()
    }

    private fun editor() = sheet.tabs(sheet.only).getValue("Meta").rows.first { it[0].toString().contains("editorName") }[1].toString()

    @Test fun `it names the phone that took over, and overwriting asks first`() {
        open(takenOver())
        compose.onNodeWithText("Vivo X300 FE saved to your Sheet on 14 Dec. To avoid overwriting its changes, this phone stopped saving.").assertExists()

        tap("Overwrite Sheet")
        compose.onNodeWithText("Overwrite the Sheet?").assertExists()
        assertEquals("nothing written before the owner confirms", true, editor().contains("Vivo"))
        tap("Overwrite")

        compose.waitUntil(5_000) { runBlocking { pixel.mirror.status.first() } == MirrorStatus.Saved(at) }
        assertEquals(true, editor().contains("Pixel"))
    }

    @Test fun `restoring takes the Sheet's data, and just looking changes nothing`() {
        open(takenOver())
        tap("Just look for now (read-only)")
        assertEquals(true, looking)

        tap("Restore from Sheet")
        compose.waitUntil(5_000) { runBlocking { pixel.mirror.status.first() } == MirrorStatus.Saved(at) }
        assertEquals(listOf("Arun"), runBlocking { pixel.ledger.members.first().map { it.name } })
        assertEquals(true, editor().contains("Pixel"))
    }
}
