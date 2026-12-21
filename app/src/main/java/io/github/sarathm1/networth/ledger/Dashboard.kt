package io.github.sarathm1.networth.ledger

import java.time.YearMonth
import kotlin.math.abs

/** How far back the trend looks, in calendar months; All has no limit. */
enum class TrendRange(val label: String, val months: Int?) {
    M3("3M", 3), M6("6M", 6), Y1("1Y", 12), Y3("3Y", 36), Y5("5Y", 60), Y10("10Y", 120), All("All", null),
}

/** Net worth in one month; null if the month is empty. */
data class MonthNetWorth(val month: YearMonth, val netWorth: Long?)

data class MemberTotal(val member: Member, val netWorth: Long)
data class TypeTotal(val type: AccountType, val total: Long)

/**
 * An Account whose value changed since the previous recorded month. [effect] is what that did to net worth, so a
 * Liability going down is positive. On a Member's page it's their [percent] of the Account's [fullEffect].
 */
data class Move(val account: Account, val effect: Long, val fullEffect: Long, val percent: Int)

/** The figures of the latest recorded month, for the whole Household or one Member who owns an Account. */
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
    /** Biggest first. Includes Accounts that started or were archived since the previous recorded month. */
    val moved: List<Move>,
    /** How many of this month's Accounts kept their value. */
    val unchanged: Int,
) {
    /**
     * The months [range] covers: back that many calendar months from this one, starting at the first recorded
     * month inside it.
     */
    fun window(range: TrendRange): List<MonthNetWorth> {
        val from = range.months?.let { month.minusMonths(it.toLong()) } ?: return history
        return history.filter { it.month >= from }.dropWhile { it.netWorth == null }
    }

    /** The ranges worth offering: those the history reaches further back than, and All. */
    val ranges: List<TrendRange> = TrendRange.entries.filter { range ->
        range.months?.let { history.first().month < month.minusMonths(it.toLong()) } ?: true
    }
}

/**
 * The recorded month a change across [months] is measured from: the first one after the last gap of a year or more,
 * so a long-forgotten start doesn't swamp the change. Without such a gap, the first recorded month.
 */
fun trendStart(months: List<MonthNetWorth>): MonthNetWorth {
    var start = months.first { it.netWorth != null }
    var empty = 0
    for (month in months) {
        if (month.netWorth == null) empty++
        else {
            if (empty >= LONG_GAP_MONTHS) start = month
            empty = 0
        }
    }
    return start
}

private const val LONG_GAP_MONTHS = 12

/** What one page of the dashboard counts: whole Accounts for the Household, or one Member's share of each. */
private class Scope(val memberId: String?) {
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
    val accounts = allAccounts.filter(scope::covers).ifEmpty { return null }
    fun byType(side: Side) = accounts.filter { it.type.side == side }.groupBy { it.type }
        .map { (type, accounts) -> TypeTotal(type, accounts.sumOf { scope.valueOf(it, latest) }) }
        .filter { it.total != 0L }.sortedByDescending { it.total }
    val assets = byType(Side.Asset)
    val liabilities = byType(Side.Liability)
    val before = snapshots.dropLast(1).lastOrNull()
    val household = Scope(memberId = null)
    val moved = if (before == null) emptyList() else accounts.map { account ->
        fun effect(scope: Scope) = account.signed(scope.valueOf(account, latest) - scope.valueOf(account, before))
        Move(account, effect(scope), effect(household), account.shares[memberId] ?: 100)
    }.filter { it.effect != 0L }.sortedByDescending { abs(it.effect) }
    return Dashboard(
        month = latest.month,
        netWorth = scope.netWorth(latest),
        owned = assets.sumOf { it.total },
        owed = liabilities.sumOf { it.total },
        previous = before?.let { MonthNetWorth(it.month, scope.netWorth(it)) },
        history = generateSequence(snapshots.first().month) { it.plusMonths(1) }.takeWhile { it <= latest.month }
            .map { month -> MonthNetWorth(month, snapshots.firstOrNull { it.month == month }?.let(scope::netWorth)) }.toList(),
        byMember = if (memberId != null) emptyList() else members.mapNotNull { member -> latest.memberNetWorth[member.id]?.let { MemberTotal(member, it) } },
        assets = assets,
        liabilities = liabilities,
        moved = moved,
        unchanged = accounts.count { account -> account.id in latest.values && moved.none { it.account.id == account.id } },
    )
}
