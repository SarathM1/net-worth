package io.github.sarathm1.networth

import android.app.Application
import android.content.Context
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

/** Holds what the whole app shares: one ledger, one lock, one set of security settings. */
class NetWorthApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val ledger: HouseholdLedger by lazy { HouseholdLedger.open(this) }
    val lock = AppLock()
    val securityStore by lazy { SecurityStore(this) }

    /** Null until read from disk. */
    val security: StateFlow<SecuritySettings?> by lazy { securityStore.settings.stateIn(scope, SharingStarted.Eagerly, null) }
}

val Context.networthApp get() = applicationContext as NetWorthApp
