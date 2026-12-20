package io.github.sarathm1.networth.ledger

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToLong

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

/** Net worth of every Member who owns any of [accounts], to the nearest rupee. */
internal fun memberNetWorth(accounts: List<Account>, values: Map<String, Long>): Map<String, Long> =
    accounts.flatMap { account -> account.shares.map { (memberId, percent) -> memberId to account.signed(values[account.id] ?: 0) * percent } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, hundredths) -> (hundredths.sum() / 100.0).roundToLong() }

private fun Account.signed(value: Long) = if (type.side == Side.Asset) value else -value
