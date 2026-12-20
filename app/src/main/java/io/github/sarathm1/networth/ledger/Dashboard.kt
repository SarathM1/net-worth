package io.github.sarathm1.networth.ledger

import java.time.YearMonth

/** Net worth in one month; null if the month is empty. */
data class MonthNetWorth(val month: YearMonth, val netWorth: Long?)

/** The figures of the latest recorded month, for the whole Household or one Member. */
data class Dashboard(
    val month: YearMonth,
    val netWorth: Long,
    /** Total Assets. */
    val owned: Long,
    /** Total Liabilities, as a positive amount. */
    val owed: Long,
    /** The recorded month before this one, which changes are measured against. */
    val previous: MonthNetWorth?,
)

internal fun dashboard(accounts: List<Account>, snapshots: List<Snapshot>): Dashboard? {
    val latest = snapshots.lastOrNull() ?: return null
    fun total(side: Side) = accounts.filter { it.type.side == side }.sumOf { latest.values[it.id] ?: 0 }
    return Dashboard(
        month = latest.month,
        netWorth = latest.netWorth,
        owned = total(Side.Asset),
        owed = total(Side.Liability),
        previous = snapshots.dropLast(1).lastOrNull()?.let { MonthNetWorth(it.month, it.netWorth) },
    )
}
