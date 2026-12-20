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
    /** Every month from the first recorded one to this, oldest first, empty ones included. */
    val history: List<MonthNetWorth>,
) {
    /** The last 12 recorded months, with any empty months between them. */
    val recent: List<MonthNetWorth> = history.filter { it.netWorth != null }.takeLast(12).first().let { first -> history.dropWhile { it !== first } }
}

/** What one page of the dashboard counts: whole Accounts for the Household, or one Member's share of each. */
private class Scope(private val memberId: String?) {
    fun covers(account: Account) = memberId == null || memberId in account.shares
    fun valueOf(account: Account, snapshot: Snapshot): Long {
        val value = snapshot.values[account.id] ?: 0
        return if (memberId == null) value else account.split(value)[memberId] ?: 0
    }
    fun netWorth(snapshot: Snapshot) = if (memberId == null) snapshot.netWorth else snapshot.memberNetWorth[memberId] ?: 0
}

internal fun dashboard(memberId: String?, allAccounts: List<Account>, snapshots: List<Snapshot>): Dashboard? {
    val scope = Scope(memberId)
    val latest = snapshots.lastOrNull() ?: return null
    val accounts = allAccounts.filter(scope::covers)
    fun total(side: Side) = accounts.filter { it.type.side == side }.sumOf { scope.valueOf(it, latest) }
    return Dashboard(
        month = latest.month,
        netWorth = scope.netWorth(latest),
        owned = total(Side.Asset),
        owed = total(Side.Liability),
        previous = snapshots.dropLast(1).lastOrNull()?.let { MonthNetWorth(it.month, scope.netWorth(it)) },
        history = generateSequence(snapshots.first().month) { it.plusMonths(1) }.takeWhile { it <= latest.month }
            .map { month -> MonthNetWorth(month, snapshots.firstOrNull { it.month == month }?.let(scope::netWorth)) }.toList(),
    )
}
