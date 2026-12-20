package io.github.sarathm1.networth.sheet

import io.github.sarathm1.networth.ledger.HouseholdExport
import io.github.sarathm1.networth.ledger.Side

/** ADR 0002's tabs: people-facing first, then data tabs keyed by stable IDs, then the hidden Meta tab. */
internal fun sheetTabs(household: HouseholdExport, meta: List<Pair<String, String>>, headline: String): List<Tab> = with(household) {
    val typeOf = types.associateBy { it.id }
    val accountName = accounts.associate { it.id to it.name }
    listOf(
        overview(household, headline),
        byAccount(household),
        table("Members", listOf("ID", "Name", "Order"), members.mapIndexed { i, m -> listOf(text(m.id), text(m.name), Cell.Number(i + 1L)) }),
        table(
            "Account Types", listOf("ID", "Name", "Kind", "Built-in", "Order"),
            types.mapIndexed { i, t -> listOf(text(t.id), text(t.name), text(t.side.name), text(if (t.builtIn) "Y" else "N"), Cell.Number(i + 1L)) },
        ),
        table(
            "Accounts", listOf("ID", "Name", "Type ID", "Type", "Added in", "Archived on", "Order", "Note"),
            accounts.mapIndexed { i, a ->
                listOf(
                    text(a.id), text(a.name), text(a.type.id), text(typeOf[a.type.id]?.name ?: a.type.name), Cell.Month(a.addedIn),
                    a.archivedFrom?.let(Cell::Month) ?: Cell.Empty, Cell.Number(i + 1L), text(a.note),
                )
            },
        ),
        table(
            "Ownership", listOf("Account ID", "Account", "Member ID", "Member", "Share %"),
            accounts.flatMap { a ->
                members.filter { it.id in a.shares }.map { m -> listOf(text(a.id), text(a.name), text(m.id), text(m.name), Cell.Percent(a.shares.getValue(m.id))) }
            },
        ),
        table(
            "Snapshots", listOf("Month", "Account ID", "Account", "Value", "Recorded on"),
            stored.flatMap { month ->
                accounts.filter { it.id in month.values }.map { a ->
                    listOf(Cell.Month(month.month), text(a.id), text(accountName.getValue(a.id)), Cell.Rupees(month.values.getValue(a.id)), Cell.Date(month.recordedOn))
                }
            },
        ),
        Tab("Meta", listOf(listOf(text("key"), text("value"))) + meta.map { (k, v) -> listOf(text(k), text(v)) }, hidden = true),
    )
}

/** A hundred years of months: the chart's fixed range, which a full rewrite never moves. */
internal const val OVERVIEW_ROWS = 1_200

/** One row per recorded month, newest first; a change is measured across any empty months. */
private fun overview(household: HouseholdExport, headline: String): Tab = with(household) {
    val months = snapshots.reversed()
    fun total(side: Side, values: Map<String, Long>) = accounts.filter { it.type.side == side }.sumOf { values[it.id] ?: 0 }
    val rows = months.mapIndexed { i, s ->
        listOf(
            Cell.Month(s.month), Cell.Rupees(s.netWorth), months.getOrNull(i + 1)?.let { Cell.Rupees(s.netWorth - it.netWorth) } ?: Cell.Empty,
            Cell.Rupees(total(Side.Asset, s.values)), Cell.Rupees(total(Side.Liability, s.values)),
        ) + members.map { Cell.Rupees(s.memberNetWorth[it.id] ?: 0) }
    }
    Tab("Overview", listOf(listOf(text(headline)), (listOf("Month", "Net worth", "Change", "Assets", "Liabilities") + members.map { it.name }).map(::text)) + rows, frozenRows = 2, minRows = OVERVIEW_ROWS, netWorthChart = true)
}

/** One row per Account (Assets, then Liabilities, each by type), one column per recorded month, newest on the left. */
private fun byAccount(household: HouseholdExport): Tab = with(household) {
    val months = snapshots.reversed()
    val typeOrder = types.map { it.id }
    val ordered = accounts.sortedWith(compareBy({ it.type.side }, { typeOrder.indexOf(it.type.id) }))
    val rows = ordered.map { a ->
        listOf(text(a.name), text(a.type.name), text(members.filter { it.id in a.shares }.joinToString(" & ") { it.name })) +
            months.map { s -> s.values[a.id]?.let(Cell::Rupees) ?: Cell.Empty }
    }
    Tab("By Account", listOf(listOf(text("Account"), text("Type"), text("Owners")) + months.map { Cell.Month(it.month) }) + rows, frozenColumns = 1)
}

private fun text(s: String): Cell = if (s.isEmpty()) Cell.Empty else Cell.Text(s)

private fun table(name: String, header: List<String>, rows: List<List<Cell>>) = Tab(name, listOf(header.map(::text)) + rows)

