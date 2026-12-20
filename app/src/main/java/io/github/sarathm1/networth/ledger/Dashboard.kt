package io.github.sarathm1.networth.ledger

import java.time.YearMonth

/** Net worth in one month; null if the month is empty. */
data class MonthNetWorth(val month: YearMonth, val netWorth: Long?)

data class MemberTotal(val member: Member, val netWorth: Long)
data class TypeTotal(val type: AccountType, val total: Long)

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
    /** Every Member who owns an Account, in the owner's order. Empty on a Member's own page. */
    val byMember: List<MemberTotal>,
    /** Largest first. */
    val assets: List<TypeTotal>,
    /** Largest first, as positive amounts. */
    val liabilities: List<TypeTotal>,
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

internal fun dashboard(memberId: String?, members: List<Member>, allAccounts: List<Account>, snapshots: List<Snapshot>): Dashboard? {
    val scope = Scope(memberId)
    val latest = snapshots.lastOrNull() ?: return null
    val accounts = allAccounts.filter(scope::covers)
    fun byType(side: Side) = accounts.filter { it.type.side == side }.groupBy { it.type }
        .map { (type, accounts) -> TypeTotal(type, accounts.sumOf { scope.valueOf(it, latest) }) }
        .filter { it.total != 0L }.sortedByDescending { it.total }
    val assets = byType(Side.Asset)
    val liabilities = byType(Side.Liability)
    return Dashboard(
        month = latest.month,
        netWorth = scope.netWorth(latest),
        owned = assets.sumOf { it.total },
        owed = liabilities.sumOf { it.total },
        previous = snapshots.dropLast(1).lastOrNull()?.let { MonthNetWorth(it.month, scope.netWorth(it)) },
        history = generateSequence(snapshots.first().month) { it.plusMonths(1) }.takeWhile { it <= latest.month }
            .map { month -> MonthNetWorth(month, snapshots.firstOrNull { it.month == month }?.let(scope::netWorth)) }.toList(),
        byMember = if (memberId != null) emptyList() else members.mapNotNull { member -> latest.memberNetWorth[member.id]?.let { MemberTotal(member, it) } },
        assets = assets,
        liabilities = liabilities,
    )
}
