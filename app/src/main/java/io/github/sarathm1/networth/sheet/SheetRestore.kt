package io.github.sarathm1.networth.sheet

import io.github.sarathm1.networth.ledger.Account
import io.github.sarathm1.networth.ledger.AccountType
import io.github.sarathm1.networth.ledger.HouseholdBackup
import io.github.sarathm1.networth.ledger.Member
import io.github.sarathm1.networth.ledger.Side
import io.github.sarathm1.networth.ledger.StoredMonth
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** The Sheet isn't one this app wrote, or it's been damaged past restoring. */
class NotNetWorthSheet(message: String) : Exception(message)

/**
 * Rebuilds the Household from the data tabs (ADR 0002). Only IDs and values count: name columns
 * beside IDs are for people and are ignored, and rows are read by their header, not position.
 */
internal fun readHousehold(tabs: Map<String, List<List<Cell>>>): HouseholdBackup {
    val meta = readMeta(tabs)
    if (meta["schemaVersion"] == null) throw NotNetWorthSheet("This isn’t a NetWorth Sheet")
    if (meta["schemaVersion"] != "1") throw NotNetWorthSheet("This Sheet was written by a newer version of NetWorth")

    val members = table(tabs, "Members").sortedBy { it.long("Order") }.map { Member(it.text("ID"), it.text("Name")) }
    val types = table(tabs, "Account Types").sortedBy { it.long("Order") }.map {
        AccountType(it.text("ID"), it.text("Name"), Side.valueOf(it.text("Kind")), builtIn = it.text("Built-in") == "Y")
    }
    val typeById = types.associateBy { it.id }
    val shares = table(tabs, "Ownership").groupBy({ it.text("Account ID") }, { it.text("Member ID") to it.percent("Share %") })
    val accounts = table(tabs, "Accounts").sortedBy { it.long("Order") }.map {
        val id = it.text("ID")
        Account(
            id, it.text("Name"), typeById[it.text("Type ID")] ?: throw NotNetWorthSheet("An Account has a type the Sheet doesn’t list"),
            shares[id].orEmpty().toMap(), it.text("Note"), it.month("Added in")!!, it.month("Archived on"),
        )
    }
    val stored = table(tabs, "Snapshots").groupBy { it.month("Month")!! }.toSortedMap().map { (month, rows) ->
        StoredMonth(month, rows.first().date("Recorded on"), rows.associate { it.text("Account ID") to it.long("Value") })
    }
    return HouseholdBackup(members, types, accounts, stored)
}

/** The hidden Meta tab's keys and values. */
internal fun readMeta(tabs: Map<String, List<List<Cell>>>): Map<String, String> = table(tabs, "Meta").associate { it.text("key") to it.text("value") }

/** A data row, read by column name. */
private class Row(private val header: Map<String, Int>, private val cells: List<Cell>, private val tab: String) {
    private fun cell(column: String): Cell = cells.getOrNull(header[column] ?: throw NotNetWorthSheet("$tab has no “$column” column")) ?: Cell.Empty

    fun text(column: String): String = when (val c = cell(column)) {
        is Cell.Text -> c.text
        is Cell.Raw -> if (c.number % 1.0 == 0.0) c.number.toLong().toString() else c.number.toString()
        else -> ""
    }

    private fun number(column: String): Double? = when (val c = cell(column)) {
        is Cell.Raw -> c.number
        is Cell.Text -> c.text.trim().toDoubleOrNull()
        else -> null
    }

    fun long(column: String): Long = number(column)?.roundToLong() ?: throw NotNetWorthSheet("$tab has a blank “$column”")
    fun percent(column: String): Int = number(column)?.let { (it * 100).roundToInt() } ?: throw NotNetWorthSheet("$tab has a blank “$column”")
    fun month(column: String): YearMonth? = number(column)?.let { YearMonth.from(fromSerial(it)) }
    fun date(column: String): LocalDate = number(column)?.let(::fromSerial) ?: throw NotNetWorthSheet("$tab has a blank “$column”")
}

/** A data tab's rows below its header, skipping blank ones. */
private fun table(tabs: Map<String, List<List<Cell>>>, name: String): List<Row> {
    val rows = tabs[name] ?: throw NotNetWorthSheet("This isn’t a NetWorth Sheet: it has no $name tab")
    val header = rows.firstOrNull().orEmpty().mapIndexedNotNull { i, c -> (c as? Cell.Text)?.text?.let { it to i } }.toMap()
    return rows.drop(1).filter { row -> row.any { it != Cell.Empty } }.map { Row(header, it, name) }
}
