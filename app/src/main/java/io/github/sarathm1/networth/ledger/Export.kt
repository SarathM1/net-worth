package io.github.sarathm1.networth.ledger

import java.time.LocalDate
import java.time.YearMonth

/** A recorded month as stored, including values an archived Account still keeps for its later months. */
data class StoredMonth(val month: YearMonth, val recordedOn: LocalDate, val values: Map<String, Long>)

/** Everything needed to rebuild the Household, in the owner's order: what a restore reads from the Sheet. */
data class HouseholdBackup(val members: List<Member>, val types: List<AccountType>, val accounts: List<Account>, val stored: List<StoredMonth>)

/** The whole Household in the owner's order: what the Sheet mirrors. */
data class HouseholdExport(
    val members: List<Member>,
    val types: List<AccountType>,
    val accounts: List<Account>,
    /** As the dashboard counts them. */
    val snapshots: List<Snapshot>,
    /** As stored, oldest first. */
    val stored: List<StoredMonth>,
)
