package io.github.sarathm1.networth.sheet

import android.util.Log
import io.github.sarathm1.networth.ledger.HouseholdExport
import io.github.sarathm1.networth.ledger.HouseholdLedger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val INDIA = ZoneId.of("Asia/Kolkata")
private val PUSHED = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH)

/** "20 Dec 2026, 1:30 pm" in India. */
internal fun indianTime(at: Instant): String = PUSHED.format(at.atZone(INDIA)).replace("AM", "am").replace("PM", "pm")

/** What the dashboard's status line says about the Sheet. */
sealed interface MirrorStatus {
    data object NotConnected : MirrorStatus
    /** [newSheet]: the old Sheet was deleted and this is a new one, which needs sharing again. */
    data class Saved(val at: Instant, val newSheet: Boolean = false) : MirrorStatus
    /** Changes are waiting to be pushed; the push retries by itself. */
    data object Behind : MirrorStatus
    data object SignInNeeded : MirrorStatus
    /** Another phone pushed since this one did, so this one has stopped (ADR 0001). */
    data class TakenOver(val by: String, val at: Instant?) : MirrorStatus
    /** The Sheet is in Drive's trash: restore it from there, or start a new one. */
    data object Trashed : MirrorStatus
}

/** [Stopped]: the owner has to choose before anything more is pushed. */
enum class PushResult { Done, TryAgain, SignInNeeded, Stopped }

/**
 * Whether the Sheet's Meta shows another phone pushed last. The device ID is per install, so a Meta
 * naming this phone at a later revision is this phone's own push whose reply got lost. A Sheet
 * without Meta yet is anyone's.
 */
private fun takenOver(meta: Map<String, String>, me: Device): Boolean = meta["editorDevice"].let { it != null && it != me.id }

/**
 * Identifies the Household as pushed, the same from one run of the app to the next. hashCode()
 * won't do: an enum's hash (such as an Account Type's side) is different in every process.
 */
private fun HouseholdExport.fingerprint(layout: Int): Int = "$layout|$this".hashCode()

/**
 * The shape of what a push writes: its tabs, formats and the Overview chart. Bump it with any change to that
 * shape, so each phone rewrites its Sheet once even when the Household hasn't changed.
 * 2: the Overview chart's time axis no longer runs backwards.
 */
const val SHEET_LAYOUT = 2

private val SheetCheck.Found.revision get() = meta["revision"]?.toLongOrNull() ?: 0

/** What a found Sheet holds, shown before the owner restores it. [accounts] counts active ones. */
data class SheetSummary(val sheetId: String, val name: String, val lastSavedBy: String?, val lastSavedAt: Instant?, val members: Int, val accounts: Int, val months: Int)

/** This install's identity in the Sheet's Meta tab. */
data class Device(val id: String, val name: String)

/** Keeps the Google Sheet a full copy of the Household (ADR 0001): every push rewrites all of it. */
class SheetMirror(
    private val ledger: HouseholdLedger,
    private val sheet: SheetGateway,
    private val store: MirrorStore,
    private val device: suspend () -> Device,
    private val title: String,
    private val clock: () -> Instant = Instant::now,
    private val layout: Int = SHEET_LAYOUT,
) {
    /**
     * Links [email]'s Drive. An empty phone restores the newest Sheet the app made there, if any;
     * otherwise the app creates the Household's Sheet and fills it.
     */
    suspend fun connect(email: String? = null) {
        val household = ledger.export.first()
        if (household.members.isEmpty() && household.accounts.isEmpty() && household.stored.isEmpty()) {
            sheet.find()?.let { restore(it, email); return }
        }
        store.update { it.copy(email = email) }
        startNewSheet()
    }

    /** Makes a fresh Sheet for the Household and fills it, leaving any old one where it is. */
    suspend fun startNewSheet(): PushResult {
        val id = sheet.create(title)
        store.update { it.copy(sheetId = id, revision = 0, pushedAt = null, pushedHash = null, trashed = false, takenOverBy = null, takenOverAt = null) }
        return push()
    }

    /** Takes the Sheet out of Drive's trash and catches it up. */
    suspend fun restoreFromTrash(): PushResult {
        val id = store.current().sheetId ?: return PushResult.Done
        return reaching {
            sheet.untrash(id)
            store.update { it.copy(trashed = false) }
            push()
        }
    }

    /**
     * Replaces everything on this phone with the Household in Sheet [sheetId], which becomes this
     * phone's Sheet. The phone then signs the Sheet as its editing device, carrying on its revisions.
     */
    suspend fun restore(sheetId: String, email: String? = null): PushResult {
        val tabs = sheet.read(sheetId)
        ledger.replaceAll(readHousehold(tabs))
        sheet.claim(sheetId)
        val revision = readMeta(tabs)["revision"]?.toLongOrNull() ?: 0
        store.update { it.copy(sheetId = sheetId, email = email ?: it.email, revision = revision, pushedAt = null, pushedHash = null, signInNeeded = false) }
        // A takeover is only over once this phone's push lands; until then it stays stopped.
        return push(takeOver = true)
    }

    /** Writes this phone's Household over whatever another phone saved; Sheets' version history keeps the old copy. */
    suspend fun overwrite(): PushResult = push(takeOver = true)

    /** Names this phone; the Sheet falls behind until Meta shows the new name. Blank goes back to the phone's own name. */
    suspend fun renameDevice(name: String) {
        store.nameDevice(name)
        store.update { it.copy(pushedHash = null) }
    }

    /** Remembers which Google account this phone uses, before any Sheet is chosen. */
    suspend fun signedIn(email: String) = store.update { it.copy(email = email) }

    /** The newest Sheet the app made in the signed-in Drive, if any. */
    suspend fun findSheet(): String? = sheet.find()

    /** Reads Sheet [sheetId] without changing anything; throws [NotNetWorthSheet] if it isn't one. */
    suspend fun preview(sheetId: String): SheetSummary {
        val tabs = sheet.read(sheetId)
        val household = readHousehold(tabs)
        val meta = readMeta(tabs)
        return SheetSummary(
            sheetId, sheet.name(sheetId), meta["editorName"], meta["pushedAt"]?.let(Instant::parse),
            household.members.size, household.accounts.count { it.archivedFrom == null }, household.stored.size,
        )
    }

    /** The Sheet's current name in Drive, or null if Google can't be reached. */
    suspend fun sheetName(): String? = store.current().sheetId?.let { runCatching { sheet.name(it) }.getOrNull() }

    /** Forgets the Sheet on this phone. The Sheet stays in Drive, and this phone's data stays here. */
    suspend fun disconnect() = store.update { MirrorState() }

    /** The owner has seen that the Sheet was made again. */
    suspend fun noticeSeen() = store.update { it.copy(newSheet = false) }

    val status: Flow<MirrorStatus> = combine(store.state, ledger.export) { state, household ->
        when {
            state.sheetId == null -> MirrorStatus.NotConnected
            state.takenOverBy != null -> MirrorStatus.TakenOver(state.takenOverBy, state.takenOverAt)
            state.trashed -> MirrorStatus.Trashed
            state.signInNeeded -> MirrorStatus.SignInNeeded
            state.pushedHash == household.fingerprint(layout) && state.pushedAt != null -> MirrorStatus.Saved(state.pushedAt, state.newSheet)
            else -> MirrorStatus.Behind
        }
    }

    /**
     * Writes the whole Household unless the Sheet already has it. Failures leave the Sheet as it was.
     * A phone another phone took over stops, unless [takeOver] says to overwrite on purpose.
     */
    suspend fun push(takeOver: Boolean = false): PushResult {
        val state = store.current()
        val id = state.sheetId ?: return PushResult.Done
        if (state.takenOverBy != null && !takeOver) return PushResult.Stopped
        val me = device()
        val household = ledger.export.first()
        return reaching {
            when (val check = sheet.check(id)) {
                SheetCheck.Trashed -> {
                    store.update { it.copy(trashed = true) }
                    PushResult.Stopped
                }
                // Deleted for good: make it again, and tell the owner, who has to share it again.
                SheetCheck.Missing -> sheet.create(title).let { new ->
                    store.update { it.copy(sheetId = new, newSheet = true) }
                    write(new, household, revision = 1, me)
                }
                is SheetCheck.Found -> when {
                    takeOver -> write(id, household, maxOf(check.revision, state.revision) + 1, me)
                    takenOver(check.meta, me) -> {
                        store.update { it.copy(takenOverBy = check.meta["editorName"] ?: "Another phone", takenOverAt = check.meta["pushedAt"]?.let(Instant::parse)) }
                        PushResult.Stopped
                    }
                    state.pushedHash == household.fingerprint(layout) && !state.signInNeeded && !state.trashed -> PushResult.Done
                    else -> write(id, household, maxOf(check.revision, state.revision) + 1, me)
                }
            }
        }
    }

    private suspend fun write(id: String, household: HouseholdExport, revision: Long, me: Device): PushResult {
        val at = clock()
        val meta = listOf("schemaVersion" to "1", "editorDevice" to me.id, "editorName" to me.name, "revision" to "$revision", "pushedAt" to at.toString())
        sheet.write(id, sheetTabs(household, meta, headline = "NetWorth · updated ${indianTime(at)} from ${me.name} · written by the app, edits are overwritten"))
        store.update { it.copy(revision = revision, pushedAt = at, pushedHash = household.fingerprint(layout), signInNeeded = false, takenOverBy = null, takenOverAt = null, trashed = false) }
        return PushResult.Done
    }

    /** Runs [call] against Google; a lost sign-in or a network failure becomes the result, and the Sheet stays as it was. */
    private suspend fun reaching(call: suspend () -> PushResult): PushResult = try {
        call()
    } catch (e: SignInNeeded) {
        store.update { it.copy(signInNeeded = true) }
        PushResult.SignInNeeded
    } catch (e: IOException) {
        if (e is GoogleRefused) Log.w("NetWorth", "Google refused the push", e)
        PushResult.TryAgain
    }
}
