package io.github.sarathm1.networth.ledger

import java.time.LocalDate
import java.time.YearMonth

/** The recorded values of one calendar month. [values] maps Account IDs to whole rupees, Liabilities included as positive amounts. */
data class Snapshot(val month: YearMonth, val recordedOn: LocalDate, val values: Map<String, Long>, val netWorth: Long)

/** Assets minus Liabilities over [values]; Accounts without a value don't count. */
internal fun netWorth(accounts: List<Account>, values: Map<String, Long>): Long =
    accounts.sumOf { account ->
        val value = values[account.id] ?: 0
        if (account.type.side == Side.Asset) value else -value
    }
