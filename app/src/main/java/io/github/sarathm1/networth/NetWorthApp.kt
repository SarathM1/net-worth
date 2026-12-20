package io.github.sarathm1.networth

import android.app.Application
import android.content.Context
import io.github.sarathm1.networth.ledger.HouseholdLedger

/** Holds the app's single [HouseholdLedger]. */
class NetWorthApp : Application() {
    val ledger: HouseholdLedger by lazy { HouseholdLedger.open(this) }
}

val Context.networthApp get() = applicationContext as NetWorthApp
