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
    /** Starting values, by Account ID. */
    val values: Map<String, Long>,
)

internal fun monthUpdate(month: YearMonth, snapshots: List<Snapshot>): MonthUpdate {
    val earlier = snapshots.last { it.month < month }
    return MonthUpdate(month, recordedOn = null, prefilledFrom = earlier.month, values = earlier.values)
}
