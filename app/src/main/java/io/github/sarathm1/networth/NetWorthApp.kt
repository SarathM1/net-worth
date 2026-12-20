package io.github.sarathm1.networth

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.provider.Settings
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.sarathm1.networth.sheet.Device
import io.github.sarathm1.networth.sheet.GoogleAccess
import io.github.sarathm1.networth.sheet.GoogleSheet
import io.github.sarathm1.networth.sheet.MirrorStatus
import io.github.sarathm1.networth.sheet.MirrorStore
import io.github.sarathm1.networth.sheet.PushWorker
import io.github.sarathm1.networth.sheet.SheetMirror
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import io.github.sarathm1.networth.ledger.HouseholdLedger
import io.github.sarathm1.networth.security.AppLock
import io.github.sarathm1.networth.security.SecuritySettings
import io.github.sarathm1.networth.security.SecurityStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first

/** Holds what the whole app shares: one ledger, one lock, the security settings and the Sheet mirror. */
class NetWorthApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val ledger: HouseholdLedger by lazy { HouseholdLedger.open(this) }
    val lock = AppLock()
    val securityStore by lazy { SecurityStore(this) }

    /** Null until read from disk. */
    val security: StateFlow<SecuritySettings?> by lazy { securityStore.settings.stateIn(scope, SharingStarted.Eagerly, null) }

    private val debug get() = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    val google by lazy { GoogleAccess(this) }
    val mirrorStore by lazy { MirrorStore(PreferenceDataStoreFactory.create { preferencesDataStoreFile("mirror") }) }
    val mirror by lazy {
        SheetMirror(
            ledger, GoogleSheet(google, tag = if (debug) "household-debug" else "household"), mirrorStore,
            device = { Device(mirrorStore.deviceId(), mirrorStore.deviceName.first() ?: deviceName()) }, title = if (debug) "NetWorth (debug)" else "NetWorth",
        )
    }
    val mirrorState get() = mirrorStore.state

    private val setupStore by lazy { PreferenceDataStoreFactory.create { preferencesDataStoreFile("setup") } }

    /** Whether first-run setup has finished on this phone; null until read. */
    val setupDone: StateFlow<Boolean?> by lazy {
        setupStore.data.map { it[SETUP_DONE] == true }.catch { emit(false) }.stateIn(scope, SharingStarted.Eagerly, null)
    }

    suspend fun finishSetup() { setupStore.edit { it[SETUP_DONE] = true } }

    override fun onCreate() {
        super.onCreate()
        // Whenever the Sheet falls behind, queue a push; WorkManager waits for a network and retries.
        mirror.status.onEach { if (it == MirrorStatus.Behind) PushWorker.schedule(this) }.launchIn(scope)
        // And check once per launch, so a phone another phone took over finds out without saving first.
        scope.launch { if (mirrorStore.current().sheetId != null) PushWorker.schedule(this@NetWorthApp) }
    }

    /** The phone's own name if set in Android, else maker and model. */
    fun deviceName(): String =
        Settings.Global.getString(contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() }
            ?: "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
}

private val SETUP_DONE = booleanPreferencesKey("done")

val Context.networthApp get() = applicationContext as NetWorthApp
