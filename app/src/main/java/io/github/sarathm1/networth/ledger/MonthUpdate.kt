package io.github.sarathm1.networth.ledger

import java.time.LocalDate
import java.time.YearMonth

/** One month opened for recording or correcting. */
data class MonthUpdate(
    val month: YearMonth,
    /** When this month was last recorded; null if it has no Snapshot yet. */
    val recordedOn: LocalDate?,
    /** The earlier month that [values] were copied from, if this one isn't recorded yet. */
    val prefilledFrom: YearMonth?,
    /** The Accounts this month covers, in the owner's order. */
    val accounts: List<Account>,
    /** Starting values, by Account ID. */
    val values: Map<String, Long>,
    /**
     * Accounts that may be left without a value: when filling in a month from before the first recorded one,
     * those not known to have started by then. Giving one a value makes it start that month.
     */
    val optional: Set<String>,
    /** The recorded month before this one, which the change in net worth is measured against. */
    val previous: Snapshot?,
) {
    /** Household net worth if [values] were recorded. */
    fun netWorth(values: Map<String, Long>) = netWorth(accounts, values)
}

internal fun monthUpdate(month: YearMonth, accounts: List<Account>, snapshots: List<Snapshot>): MonthUpdate {
    val recorded = snapshots.firstOrNull { it.month == month }
    val earlier = snapshots.filter { it.month < month }
    val beforeHistory = snapshots.none { it.month <= month }
    val optional = if (beforeHistory) accounts.filter { it.addedIn > month }.map { it.id }.toSet() else emptySet()
    val present = accounts.filter { it.isIn(month) || it.id in optional }
    // Latest value per Account: a restored one may be missing from the month just before.
    val carried = earlier.fold(emptyMap<String, Long>()) { values, snapshot -> values + snapshot.values }
    return MonthUpdate(
        month = month,
        recordedOn = recorded?.recordedOn,
        prefilledFrom = if (recorded == null) earlier.lastOrNull()?.month else null,
        accounts = present,
        values = recorded?.values ?: carried.filterKeys { id -> present.any { it.id == id } },
        optional = optional,
        previous = earlier.lastOrNull(),
    )
}
