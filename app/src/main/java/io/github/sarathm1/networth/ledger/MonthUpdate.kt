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
)

internal fun monthUpdate(month: YearMonth, accounts: List<Account>, snapshots: List<Snapshot>): MonthUpdate {
    val recorded = snapshots.firstOrNull { it.month == month }
    val earlier = snapshots.lastOrNull { it.month < month }
    return MonthUpdate(
        month = month,
        recordedOn = recorded?.recordedOn,
        prefilledFrom = if (recorded == null) earlier?.month else null,
        accounts = accounts.filter { it.isIn(month) },
        values = (recorded ?: earlier)?.values.orEmpty(),
    )
}
