package io.github.sarathm1.networth.sheet

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.Instant

/** What this phone knows about its Sheet. */
data class MirrorState(
    val sheetId: String? = null,
    val email: String? = null,
    /** The Meta revision this phone last wrote. */
    val revision: Long = 0,
    val pushedAt: Instant? = null,
    /** Fingerprint of the Household as last pushed; a different one means the Sheet is behind. */
    val pushedHash: Int? = null,
    val signInNeeded: Boolean = false,
    /** Set when another phone has pushed since this one did: its name and when it pushed. */
    val takenOverBy: String? = null,
    val takenOverAt: Instant? = null,
    /** The Sheet was found in Drive's trash. */
    val trashed: Boolean = false,
    /** The Sheet had been deleted, so the app made a new one; the owner hasn't seen the notice yet. */
    val newSheet: Boolean = false,
)

/** Kept on this phone only, in DataStore (ADR 0001). */
class MirrorStore(private val store: DataStore<Preferences>) {
    val state: Flow<MirrorState> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map {
            read(it)
        }

    private fun read(it: Preferences) = MirrorState(
        it[SHEET], it[EMAIL], it[REVISION] ?: 0, it[PUSHED_AT]?.let(Instant::ofEpochMilli), it[HASH], it[SIGN_IN] == 1,
        it[TAKEN_BY], it[TAKEN_AT]?.let(Instant::ofEpochMilli), it[TRASHED] == 1, it[NEW_SHEET] == 1,
    )

    suspend fun current() = state.first()

    /** What the owner named this phone, shown in Meta as the editor; null until they change it. */
    val deviceName: Flow<String?> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map { it[DEVICE_NAME] }

    suspend fun nameDevice(name: String) {
        store.edit { if (name.isBlank()) it.remove(DEVICE_NAME) else it[DEVICE_NAME] = name.trim() }
    }

    /** This install's random ID, made on first use. */
    suspend fun deviceId(): String {
        var id: String? = null
        store.edit { prefs -> id = prefs[DEVICE] ?: java.util.UUID.randomUUID().toString().take(8).also { prefs[DEVICE] = it } }
        return id!!
    }

    suspend fun update(change: (MirrorState) -> MirrorState) {
        store.edit { prefs ->
            val new = change(read(prefs))
            prefs.set(SHEET, new.sheetId); prefs.set(EMAIL, new.email); prefs[REVISION] = new.revision
            prefs.set(PUSHED_AT, new.pushedAt?.toEpochMilli()); prefs.set(HASH, new.pushedHash); prefs[SIGN_IN] = if (new.signInNeeded) 1 else 0
            prefs.set(TAKEN_BY, new.takenOverBy); prefs.set(TAKEN_AT, new.takenOverAt?.toEpochMilli())
            prefs[TRASHED] = if (new.trashed) 1 else 0
            prefs[NEW_SHEET] = if (new.newSheet) 1 else 0
        }
    }

    private fun <T> androidx.datastore.preferences.core.MutablePreferences.set(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else this[key] = value
    }

    private companion object {
        val SHEET = stringPreferencesKey("sheet_id")
        val EMAIL = stringPreferencesKey("email")
        val REVISION = longPreferencesKey("revision")
        val PUSHED_AT = longPreferencesKey("pushed_at")
        val HASH = intPreferencesKey("pushed_hash")
        val SIGN_IN = intPreferencesKey("sign_in_needed")
        val DEVICE = stringPreferencesKey("device_id")
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val TAKEN_BY = stringPreferencesKey("taken_over_by")
        val TAKEN_AT = longPreferencesKey("taken_over_at")
        val TRASHED = intPreferencesKey("trashed")
        val NEW_SHEET = intPreferencesKey("new_sheet")
    }
}
