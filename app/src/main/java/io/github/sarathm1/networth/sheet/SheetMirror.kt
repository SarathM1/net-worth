package io.github.sarathm1.networth.sheet

import io.github.sarathm1.networth.ledger.HouseholdLedger
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val INDIA = ZoneId.of("Asia/Kolkata")
private val PUSHED = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH)

/** "20 Dec 2026, 1:30 pm" in India. */
internal fun indianTime(at: Instant): String = PUSHED.format(at.atZone(INDIA)).replace("AM", "am").replace("PM", "pm")

/** This install's identity in the Sheet's Meta tab. */
data class Device(val id: String, val name: String)

/** Keeps the Google Sheet a full copy of the Household (ADR 0001): every push rewrites all of it. */
class SheetMirror(
    private val ledger: HouseholdLedger,
    private val sheet: SheetGateway,
    private val store: MirrorStore,
    private val device: Device,
    private val title: String,
    private val clock: () -> Instant = Instant::now,
) {
    /** Creates the Household's Sheet and fills it. */
    suspend fun connect() {
        val id = sheet.create(title)
        store.update { it.copy(sheetId = id, revision = 0, pushedAt = null, pushedHash = null) }
        push()
    }

    suspend fun push() {
        val state = store.current()
        val id = state.sheetId ?: return
        val household = ledger.export.first()
        val revision = state.revision + 1
        val at = clock()
        val meta = listOf("schemaVersion" to "1", "editorDevice" to device.id, "editorName" to device.name, "revision" to "$revision", "pushedAt" to at.toString())
        sheet.write(id, sheetTabs(household, meta, headline = "NetWorth · updated ${indianTime(at)} from ${device.name} · written by the app, edits are overwritten"))
        store.update { it.copy(revision = revision, pushedAt = at, pushedHash = household.hashCode(), signInNeeded = false) }
    }
}
