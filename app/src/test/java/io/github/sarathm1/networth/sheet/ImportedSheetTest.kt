package io.github.sarathm1.networth.sheet

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import io.github.sarathm1.networth.ledger.HouseholdLedger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/**
 * The BalanceViewer import script's Sheet restores on the phone. The fixture is the script's own output for
 * its synthetic sample: `tools/balanceviewer-import/bv_import.py --backup sample/backup.json
 * --mapping sample/mapping.json --emit-tabs app/src/test/resources/imported-sample-tabs.json`.
 */
@RunWith(RobolectricTestRunner::class)
class ImportedSheetTest {
    @get:Rule val folder = TemporaryFolder()

    private val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2026, 12, 21) }
    private val sheet = FakeSheet()
    private val mirror = SheetMirror(
        ledger, sheet, MirrorStore(PreferenceDataStoreFactory.create { File(folder.root, "m.preferences_pb") }),
        { Device("vivo", "vivo X300 FE") }, "NetWorth", clock = { Instant.parse("2026-12-21T04:00:00Z") },
    )

    private fun imported(): Map<String, List<List<Cell>>> {
        val json = JSONObject(javaClass.getResource("/imported-sample-tabs.json")!!.readText())
        return json.keys().asSequence().associateWith { tab ->
            json.getJSONArray(tab).rows().map { row ->
                (0 until row.length()).map { i -> row.optJSONObject(i)?.cell() ?: Cell.Empty }
            }
        }
    }

    @Test fun `the imported Sheet restores with carried values, archived Accounts and Members with no Accounts`() = runBlocking {
        val id = sheet.add("NetWorth", imported())

        mirror.restore(id, "you@gmail.com")

        assertEquals(listOf("Asha", "Ravi"), ledger.members.first().map { it.name })
        val accounts = ledger.accounts.first()
        assertEquals(listOf("Broker account", "Asha PPF", "Old FD", "Silver bar"), accounts.map { it.name })
        assertEquals(YearMonth.of(2023, 10), accounts.single { it.name == "Old FD" }.archivedFrom)
        assertEquals("Silver", accounts.single { it.name == "Silver bar" }.type.name)
        assertEquals(
            listOf(YearMonth.of(2023, 5) to 6_75_500L, YearMonth.of(2023, 7) to 7_26_250L, YearMonth.of(2023, 9) to 5_35_900L, YearMonth.of(2023, 10) to 5_47_000L),
            ledger.snapshots.first().map { it.month to it.netWorth },
        )
        // The phone's push then makes the Sheet its own, people-facing tabs included.
        assertEquals(Cell.Text("vivo X300 FE"), sheet.tabs(id).getValue("Meta").rows.first { it[0] == Cell.Text("editorName") }[1])
    }
}

private fun JSONArray.rows(): List<JSONArray> = (0 until length()).map(::getJSONArray)

private fun JSONObject.cell(): Cell = if (has("n")) Cell.Raw(getDouble("n")) else Cell.Text(getString("s"))
