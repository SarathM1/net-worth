package io.github.sarathm1.networth.sheet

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
    data class Saved(val at: Instant) : MirrorStatus
    /** Changes are waiting to be pushed; the push retries by itself. */
    data object Behind : MirrorStatus
    data object SignInNeeded : MirrorStatus
}

enum class PushResult { Done, TryAgain, SignInNeeded }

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
        val id = sheet.create(title)
        store.update { it.copy(sheetId = id, email = email, revision = 0, pushedAt = null, pushedHash = null) }
        push()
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
        return push()
    }

    val status: Flow<MirrorStatus> = combine(store.state, ledger.export) { state, household ->
        when {
            state.sheetId == null -> MirrorStatus.NotConnected
            state.signInNeeded -> MirrorStatus.SignInNeeded
            state.pushedHash == household.hashCode() && state.pushedAt != null -> MirrorStatus.Saved(state.pushedAt)
            else -> MirrorStatus.Behind
        }
    }

    /** Writes the whole Household unless the Sheet already has it. Failures leave the Sheet as it was. */
    suspend fun push(): PushResult {
        val state = store.current()
        val id = state.sheetId ?: return PushResult.Done
        val household = ledger.export.first()
        if (state.pushedHash == household.hashCode() && !state.signInNeeded) return PushResult.Done
        val revision = state.revision + 1
        val me = device()
        val at = clock()
        val meta = listOf("schemaVersion" to "1", "editorDevice" to me.id, "editorName" to me.name, "revision" to "$revision", "pushedAt" to at.toString())
        try {
            sheet.write(id, sheetTabs(household, meta, headline = "NetWorth · updated ${indianTime(at)} from ${me.name} · written by the app, edits are overwritten"))
        } catch (e: SignInNeeded) {
            store.update { it.copy(signInNeeded = true) }
            return PushResult.SignInNeeded
        } catch (e: IOException) {
            return PushResult.TryAgain
        }
        store.update { it.copy(revision = revision, pushedAt = at, pushedHash = household.hashCode(), signInNeeded = false) }
        return PushResult.Done
    }
}
