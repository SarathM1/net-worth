package io.github.sarathm1.networth.ledger

import java.time.LocalDate
import java.time.YearMonth

/** The recorded values of one calendar month. [values] maps Account IDs to whole rupees, Liabilities included as positive amounts. */
data class Snapshot(
    val month: YearMonth,
    val recordedOn: LocalDate,
    val values: Map<String, Long>,
    /** The Household's: Joint Accounts count once, in full. */
    val netWorth: Long,
    /** Each owning Member's, by Member ID: Joint Accounts count by Ownership Share. */
    val memberNetWorth: Map<String, Long>,
)

/** Assets minus Liabilities over [values]; Accounts without a value don't count. */
internal fun netWorth(accounts: List<Account>, values: Map<String, Long>): Long =
    accounts.sumOf { it.signed(values[it.id] ?: 0) }

/** Net worth of every Member who owns any of [accounts]. */
internal fun memberNetWorth(accounts: List<Account>, values: Map<String, Long>): Map<String, Long> =
    accounts.flatMap { account -> account.split(values[account.id] ?: 0).map { (memberId, part) -> memberId to account.signed(part) } }
        .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }

/** Divides [value] among the owners in whole rupees that add up to it exactly: odd rupees go to the largest remainders. */
internal fun Account.split(value: Long): Map<String, Long> {
    val parts = shares.mapValues { (_, percent) -> value * percent / 100 }
    val left = (value - parts.values.sum()).toInt()
    val rounded = shares.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { value * it.value % 100 }.thenBy { it.key }).take(left).map { it.key }
    return parts.mapValues { (memberId, part) -> if (memberId in rounded) part + 1 else part }
}

internal fun Account.signed(value: Long) = if (type.side == Side.Asset) value else -value
