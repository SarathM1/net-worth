package io.github.sarathm1.networth.sheet

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import io.github.sarathm1.networth.ledger.AccountDraft
import io.github.sarathm1.networth.ledger.HouseholdLedger
import io.github.sarathm1.networth.ledger.Side
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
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

@RunWith(RobolectricTestRunner::class)
class SheetMirrorTest {
    @get:Rule val folder = TemporaryFolder()

    private val ledger = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2026, 12, 20) }
    private val sheet = FakeSheet()
    private var now = Instant.parse("2026-12-20T08:00:00Z") // 1:30 pm in India
    private val mirror by lazy {
        val store = MirrorStore(PreferenceDataStoreFactory.create { File(folder.root, "mirror.preferences_pb") })
        SheetMirror(ledger, sheet, store, { Device("dev-1", "Pixel 9") }, title = "NetWorth", clock = { now })
    }
    private val oct = YearMonth.of(2026, 10)
    private val dec = YearMonth.of(2026, 12)

    private fun household() = runBlocking {
        val arun = ledger.addMember("Arun").id
        val meera = ledger.addMember("Meera").id
        val flat = ledger.addAccount(AccountDraft("Flat", "property", mapOf(arun to 50, meera to 50)), oct)
        val loan = ledger.addAccount(AccountDraft("Home loan", "home-loan", mapOf(arun to 100)), oct)
        val gold = ledger.addAccount(AccountDraft("Gold", "gold", mapOf(meera to 100), note = "22 carat"), oct)
        ledger.record(oct, mapOf(flat to 80_00_000, loan to 40_00_000, gold to 5_00_000))
        ledger.record(dec, mapOf(flat to 82_00_000, loan to 39_00_000, gold to 5_10_000))
        Ids(arun, meera, flat, loan, gold)
    }

    private data class Ids(val arun: String, val meera: String, val flat: String, val loan: String, val gold: String)

    private fun tab(name: String) = sheet.tabs(sheet.only).getValue(name)

    @Test fun `connecting creates the Sheet and mirrors the Household into data tabs keyed by ID`() = runTest {
        val ids = household()
        mirror.connect()

        assertEquals("NetWorth", sheet.title(sheet.only))
        assertEquals(listOf("Overview", "By Account", "Members", "Account Types", "Accounts", "Ownership", "Snapshots", "Meta"), sheet.tabs(sheet.only).keys.toList())
        assertEquals(
            listOf(
                listOf(Cell.Text("ID"), Cell.Text("Name"), Cell.Text("Order")),
                listOf(Cell.Text(ids.arun), Cell.Text("Arun"), Cell.Number(1)),
                listOf(Cell.Text(ids.meera), Cell.Text("Meera"), Cell.Number(2)),
            ),
            tab("Members").rows,
        )
        assertEquals(
            listOf(Cell.Text(ids.gold), Cell.Text("Gold"), Cell.Text("gold"), Cell.Text("Gold"), Cell.Month(oct), Cell.Empty, Cell.Number(3), Cell.Text("22 carat")),
            tab("Accounts").rows[3],
        )
        assertEquals(listOf(Cell.Text("home-loan"), Cell.Text("Home Loan"), Cell.Text("Liability"), Cell.Text("Y"), Cell.Number(11)), tab("Account Types").rows[11])
        assertEquals(
            listOf(
                listOf(Cell.Text(ids.flat), Cell.Text("Flat"), Cell.Text(ids.arun), Cell.Text("Arun"), Cell.Percent(50)),
                listOf(Cell.Text(ids.flat), Cell.Text("Flat"), Cell.Text(ids.meera), Cell.Text("Meera"), Cell.Percent(50)),
            ),
            tab("Ownership").rows.drop(1).take(2),
        )
        val snapshots = tab("Snapshots").rows
        assertEquals(listOf(Cell.Text("Month"), Cell.Text("Account ID"), Cell.Text("Account"), Cell.Text("Value"), Cell.Text("Recorded on")), snapshots.first())
        assertEquals(listOf(Cell.Month(oct), Cell.Text(ids.flat), Cell.Text("Flat"), Cell.Rupees(80_00_000), Cell.Date(LocalDate.of(2026, 12, 20))), snapshots[1])
        assertEquals(7, snapshots.size)
    }

    @Test fun `the people-facing tabs read newest first, with each Member's share`() = runTest {
        household()
        mirror.connect()

        val overview = tab("Overview")
        assertEquals(Cell.Text("NetWorth · updated 20 Dec 2026, 1:30 pm from Pixel 9 · written by the app, edits are overwritten"), overview.rows[0].single())
        assertEquals(listOf("Month", "Net worth", "Change", "Assets", "Liabilities", "Arun", "Meera").map(Cell::Text), overview.rows[1])
        assertEquals(
            listOf(
                listOf(Cell.Month(dec), Cell.Rupees(48_10_000), Cell.Rupees(3_10_000), Cell.Rupees(87_10_000), Cell.Rupees(39_00_000), Cell.Rupees(2_00_000), Cell.Rupees(46_10_000)),
                listOf(Cell.Month(oct), Cell.Rupees(45_00_000), Cell.Empty, Cell.Rupees(85_00_000), Cell.Rupees(40_00_000), Cell.Rupees(0), Cell.Rupees(45_00_000)),
            ),
            overview.rows.drop(2),
        )
        assertEquals(2, overview.frozenRows)

        val byAccount = tab("By Account")
        assertEquals(listOf(Cell.Text("Account"), Cell.Text("Type"), Cell.Text("Owners"), Cell.Month(dec), Cell.Month(oct)), byAccount.rows[0])
        assertEquals(
            listOf(
                listOf(Cell.Text("Gold"), Cell.Text("Gold"), Cell.Text("Meera"), Cell.Rupees(5_10_000), Cell.Rupees(5_00_000)),
                listOf(Cell.Text("Flat"), Cell.Text("Property"), Cell.Text("Arun & Meera"), Cell.Rupees(82_00_000), Cell.Rupees(80_00_000)),
                listOf(Cell.Text("Home loan"), Cell.Text("Home Loan"), Cell.Text("Arun"), Cell.Rupees(39_00_000), Cell.Rupees(40_00_000)),
            ),
            byAccount.rows.drop(1),
        )
        assertEquals(1, byAccount.frozenColumns)
    }

    @Test fun `each push signs the hidden Meta tab with this phone and the next revision`() = runTest {
        household()
        mirror.connect()
        now = Instant.parse("2026-12-21T04:00:00Z")
        ledger.addMember("Amma")
        mirror.push()

        val meta = tab("Meta")
        assertEquals(true, meta.hidden)
        assertEquals(
            mapOf("schemaVersion" to "1", "editorDevice" to "dev-1", "editorName" to "Pixel 9", "revision" to "2", "pushedAt" to "2026-12-21T04:00:00Z"),
            meta.rows.drop(1).associate { (it[0] as Cell.Text).text to (it[1] as Cell.Text).text },
        )
    }

    @Test fun `a new Sheet layout rewrites the Sheet once, even with nothing new to save`() = runTest {
        household()
        val store = MirrorStore(PreferenceDataStoreFactory.create { File(folder.root, "layout.preferences_pb") })
        fun mirror(layout: Int) = SheetMirror(ledger, sheet, store, { Device("dev-1", "Pixel 9") }, title = "NetWorth", clock = { now }, layout = layout)
        mirror(layout = 1).connect()
        fun revision() = tab("Meta").rows.drop(1).associate { (it[0] as Cell.Text).text to (it[1] as Cell.Text).text }.getValue("revision")

        mirror(layout = 1).push()
        assertEquals("nothing changed, nothing written", "1", revision())
        mirror(layout = 2).push()
        assertEquals("2", revision())
        mirror(layout = 2).push()
        assertEquals("only once", "2", revision())
    }

    @Test fun `the status follows saves and pushes`() = runTest {
        assertEquals(MirrorStatus.NotConnected, mirror.status.first())
        val ids = household()
        mirror.connect()
        assertEquals(MirrorStatus.Saved(now), mirror.status.first())

        ledger.record(dec, mapOf(ids.flat to 83_00_000, ids.loan to 39_00_000, ids.gold to 5_10_000))
        assertEquals(MirrorStatus.Behind, mirror.status.first())

        sheet.offline = true
        assertEquals(PushResult.TryAgain, mirror.push())
        assertEquals(MirrorStatus.Behind, mirror.status.first())

        sheet.offline = false
        now = Instant.parse("2026-12-20T09:00:00Z")
        assertEquals(PushResult.Done, mirror.push())
        assertEquals(MirrorStatus.Saved(now), mirror.status.first())
        assertEquals(PushResult.Done, mirror.push())
        assertEquals("nothing new to write", 2L, sheet.writes)
    }

    @Test fun `a push that needs a new sign-in says so until one succeeds`() = runTest {
        household()
        mirror.connect()
        ledger.addMember("Amma")
        sheet.signedOut = true
        assertEquals(PushResult.SignInNeeded, mirror.push())
        assertEquals(MirrorStatus.SignInNeeded, mirror.status.first())
        sheet.signedOut = false
        mirror.push()
        assertEquals(MirrorStatus.Saved(now), mirror.status.first())
    }

    @Test fun `an empty phone restores exactly what another phone pushed`() = runTest {
        val ids = household()
        val owing = ledger.addAccountType("Owed to family", Side.Liability)
        val uncle = ledger.addAccount(AccountDraft("Uncle", owing, mapOf(ids.arun to 34, ids.meera to 66), note = "no interest"), dec)
        ledger.record(dec, mapOf(ids.flat to 82_00_000, ids.loan to 39_00_000, ids.gold to 5_10_000, uncle to 1_00_000))
        ledger.archiveAccount(ids.gold, dec)
        mirror.connect()
        val pushed = ledger.export.first()

        val phone = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2027, 1, 3) }
        val other = SheetMirror(phone, sheet, MirrorStore(PreferenceDataStoreFactory.create { File(folder.root, "other.preferences_pb") }), { Device("dev-2", "Vivo X300 FE") }, "NetWorth")
        other.restore(sheet.only)

        assertEquals(pushed, phone.export.first())
    }

    @Test fun `restoring makes this phone the one that edits the Sheet`() = runTest {
        household()
        mirror.connect()
        ledger.addMember("Amma")
        mirror.push()

        val phone = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2027, 1, 3) }
        val other = SheetMirror(phone, sheet, MirrorStore(PreferenceDataStoreFactory.create { File(folder.root, "other.preferences_pb") }), { Device("dev-2", "Vivo X300 FE") }, "NetWorth", clock = { now })
        other.restore(sheet.only)

        val meta = tab("Meta").rows.drop(1).associate { (it[0] as Cell.Text).text to (it[1] as Cell.Text).text }
        assertEquals(listOf("dev-2", "Vivo X300 FE", "3"), listOf(meta["editorDevice"], meta["editorName"], meta["revision"]))
        assertEquals(MirrorStatus.Saved(now), other.status.first())
    }

    @Test fun `a Sheet the app didn't write is turned away and nothing on the phone changes`() = runTest {
        household()
        val before = ledger.export.first()
        val budget = sheet.add("Budget 2026", mapOf("Sheet1" to listOf(listOf(Cell.Text("Rent"), Cell.Rupees(30_000)))))

        val refused = runCatching { mirror.restore(budget) }.exceptionOrNull()

        assertEquals("This isn’t a NetWorth Sheet: it has no Meta tab", refused?.message)
        assertEquals(before, ledger.export.first())
        assertEquals(MirrorStatus.NotConnected, mirror.status.first())
    }

    @Test fun `an empty phone that connects restores the newest Sheet not in the bin`() = runTest {
        household()
        mirror.connect()
        val kept = sheet.only
        sheet.trashed += runBlocking { sheet.create("NetWorth") }
        val pushed = ledger.export.first()

        val phone = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2027, 1, 3) }
        val store = MirrorStore(PreferenceDataStoreFactory.create { File(folder.root, "other.preferences_pb") })
        SheetMirror(phone, sheet, store, { Device("dev-2", "Vivo X300 FE") }, "NetWorth").connect()

        assertEquals(pushed, phone.export.first())
        assertEquals(kept, store.current().sheetId)
        assertEquals("no new Sheet", 2, sheet.count)
    }

    @Test fun `a Sheet the owner picks becomes the one a reinstall finds`() = runTest {
        household()
        mirror.connect()
        val original = sheet.only
        val imported = sheet.add("NetWorth (imported)", sheet.tabs(original).mapValues { it.value.rows })
        sheet.trashed += original

        fun phone(name: String) = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2027, 1, 3) }.let { l ->
            l to SheetMirror(l, sheet, MirrorStore(PreferenceDataStoreFactory.create { File(folder.root, "$name.preferences_pb") }), { Device(name, name) }, "NetWorth")
        }
        phone("picked").second.restore(imported)
        val (reinstalled, mirror) = phone("reinstalled")
        mirror.connect()

        assertEquals(ledger.export.first(), reinstalled.export.first())
    }

    private class Phone(val ledger: HouseholdLedger, val store: MirrorStore, val mirror: SheetMirror)

    /** Another install, sharing the same fake Sheet. */
    private fun phone(name: String) = HouseholdLedger.inMemory(ApplicationProvider.getApplicationContext()) { LocalDate.of(2027, 1, 3) }.let { l ->
        val store = MirrorStore(PreferenceDataStoreFactory.create { File(folder.root, "$name.preferences_pb") })
        Phone(l, store, SheetMirror(l, sheet, store, { Device(name, name) }, "NetWorth", clock = { now }))
    }

    @Test fun `a phone another phone took over stops pushing and says who took over`() = runTest {
        household()
        mirror.connect()
        now = Instant.parse("2027-01-03T05:00:00Z")
        phone("Vivo X300 FE").mirror.restore(sheet.only)
        val writes = sheet.writes

        ledger.addMember("Amma")
        assertEquals(PushResult.Stopped, mirror.push())

        assertEquals(writes, sheet.writes)
        assertEquals(MirrorStatus.TakenOver("Vivo X300 FE", now), mirror.status.first())
    }

    @Test fun `overwriting puts this phone's Household back in the Sheet and stops the other phone`() = runTest {
        household()
        mirror.connect()
        val vivo = phone("Vivo X300 FE")
        vivo.mirror.restore(sheet.only)
        ledger.addMember("Amma")
        mirror.push()

        assertEquals(PushResult.Done, mirror.overwrite())

        assertEquals(listOf("Arun", "Meera", "Amma"), tab("Members").rows.drop(1).map { (it[1] as Cell.Text).text })
        assertEquals(MirrorStatus.Saved(now), mirror.status.first())
        vivo.ledger.addMember("Appa")
        assertEquals(PushResult.Stopped, vivo.mirror.push())
    }

    @Test fun `a Sheet in Drive's trash stops pushes until it's restored from the trash`() = runTest {
        household()
        mirror.connect()
        sheet.trashed += sheet.only
        ledger.addMember("Amma")

        assertEquals(PushResult.Stopped, mirror.push())
        assertEquals(MirrorStatus.Trashed, mirror.status.first())

        assertEquals(PushResult.Done, mirror.restoreFromTrash())
        assertEquals(MirrorStatus.Saved(now), mirror.status.first())
        assertEquals(4, tab("Members").rows.size)
    }

    @Test fun `a trashed Sheet can be left behind for a new one`() = runTest {
        household()
        mirror.connect()
        val old = sheet.only
        sheet.trashed += old

        assertEquals(PushResult.Done, mirror.startNewSheet())

        val new = sheet.find()!!
        assertEquals(listOf("Arun", "Meera"), sheet.tabs(new).getValue("Members").rows.drop(1).map { (it[1] as Cell.Text).text })
        assertEquals(MirrorStatus.Saved(now), mirror.status.first())
    }

    @Test fun `a deleted Sheet is made again, and the owner is told to share the new one`() = runTest {
        household()
        mirror.connect()
        sheet.deleted += sheet.find()!!
        ledger.addMember("Amma")

        assertEquals(PushResult.Done, mirror.push())

        val new = sheet.find()!!
        assertEquals(4, sheet.tabs(new).getValue("Members").rows.size)
        assertEquals(MirrorStatus.Saved(now, newSheet = true), mirror.status.first())
        mirror.noticeSeen()
        assertEquals(MirrorStatus.Saved(now), mirror.status.first())
    }

    @Test fun `a push whose reply got lost isn't mistaken for another phone`() = runTest {
        household()
        mirror.connect()
        ledger.addMember("Amma")
        sheet.loseReply = true
        assertEquals(PushResult.TryAgain, mirror.push())
        sheet.loseReply = false

        ledger.addMember("Appa")
        assertEquals(PushResult.Done, mirror.push())
        assertEquals(MirrorStatus.Saved(now), mirror.status.first())
    }

    @Test fun `a phone stays stopped until its restore reaches the Sheet`() = runTest {
        household()
        mirror.connect()
        phone("Vivo X300 FE").mirror.restore(sheet.only)
        ledger.addMember("Amma")
        mirror.push()

        sheet.offline = true
        assertEquals(PushResult.TryAgain, mirror.restore(sheet.only))
        assertEquals(MirrorStatus.TakenOver("Vivo X300 FE", now), mirror.status.first())
        assertEquals(PushResult.Stopped, mirror.push())
    }

    @Test fun `a found Sheet is summed up before anything is restored`() = runTest {
        val ids = household()
        ledger.archiveAccount(ids.gold, dec)
        mirror.connect()

        val vivo = phone("Vivo X300 FE")
        val found = vivo.mirror.findSheet()!!

        assertEquals(SheetSummary(found, "NetWorth", "Pixel 9", now, members = 2, accounts = 2, months = 2), vivo.mirror.preview(found))
        assertEquals(emptyList<Any>(), vivo.ledger.members.first())
    }

    @Test fun `renaming the phone puts the new name in Meta without waiting for a save`() = runTest {
        household()
        val store = MirrorStore(PreferenceDataStoreFactory.create { File(folder.root, "named.preferences_pb") })
        val named = SheetMirror(ledger, sheet, store, { Device("dev-1", store.deviceName.first() ?: "Pixel 9") }, "NetWorth", clock = { now })
        named.connect()

        named.renameDevice("Arun’s Pixel")
        assertEquals(MirrorStatus.Behind, named.status.first())
        named.push()

        assertEquals(Cell.Text("Arun’s Pixel"), tab("Meta").rows.first { it[0] == Cell.Text("editorName") }[1])
    }
}

/** An in-memory stand-in for the Google Sheet, for the Sheet mirror's tests. */
class FakeSheet : SheetGateway {
    private val files = linkedMapOf<String, Pair<String, Map<String, Tab>>>()
    val only get() = files.keys.single()
    fun title(id: String) = files.getValue(id).first
    fun tabs(id: String) = files.getValue(id).second

    private val ours = mutableListOf<String>()
    val trashed = mutableSetOf<String>()
    val count get() = files.size

    override suspend fun create(title: String): String = "sheet-${files.size + 1}".also { files[it] = title to emptyMap(); ours += it }

    override suspend fun find(): String? = ours.lastOrNull { it !in trashed && it !in deleted }

    val deleted = mutableSetOf<String>()

    override suspend fun check(sheetId: String): SheetCheck {
        if (signedOut) throw SignInNeeded()
        if (offline) throw java.io.IOException("offline")
        return when (sheetId) {
            in deleted -> SheetCheck.Missing
            in trashed -> SheetCheck.Trashed
            else -> SheetCheck.Found(tabs(sheetId)["Meta"]?.rows.orEmpty().drop(1).associate { (it[0] as Cell.Text).text to (it[1] as Cell.Text).text })
        }
    }

    override suspend fun name(sheetId: String): String = title(sheetId)

    override suspend fun untrash(sheetId: String) { trashed -= sheetId }

    override suspend fun claim(sheetId: String) { if (sheetId !in ours) ours += sheetId }

    /** A Sheet someone else made, which the owner could pick. */
    fun add(title: String, rows: Map<String, List<List<Cell>>>): String =
        "sheet-${files.size + 1}".also { files[it] = title to rows.mapValues { (name, r) -> Tab(name, r) } }
    var offline = false
    var signedOut = false
    var writes = 0L
    /** The write lands, but the phone never hears back. */
    var loseReply = false

    override suspend fun write(sheetId: String, tabs: List<Tab>) {
        if (signedOut) throw SignInNeeded()
        if (offline) throw java.io.IOException("offline")
        files[sheetId] = title(sheetId) to tabs.associateBy { it.name }
        writes++
        if (loseReply) throw java.io.IOException("connection dropped after the write")
    }

    /** Hands cells back the way Google stores them: plain numbers, dates as serial days, percentages as fractions. */
    override suspend fun read(sheetId: String): Map<String, List<List<Cell>>> =
        tabs(sheetId).mapValues { (_, tab) -> tab.rows.map { row -> row.map(::stored) } }

    private fun stored(cell: Cell): Cell = when (cell) {
        is Cell.Number -> Cell.Raw(cell.number.toDouble())
        is Cell.Rupees -> Cell.Raw(cell.rupees.toDouble())
        is Cell.Month -> Cell.Raw(serial(cell.month.atDay(1)).toDouble())
        is Cell.Date -> Cell.Raw(serial(cell.date).toDouble())
        is Cell.Percent -> Cell.Raw(cell.percent / 100.0)
        else -> cell
    }
}
