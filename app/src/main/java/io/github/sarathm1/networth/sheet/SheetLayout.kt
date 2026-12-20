package io.github.sarathm1.networth.sheet

import io.github.sarathm1.networth.ledger.HouseholdExport
import io.github.sarathm1.networth.ledger.Side

/** ADR 0002's tabs: people-facing first, then data tabs keyed by stable IDs, then the hidden Meta tab. */
internal fun sheetTabs(household: HouseholdExport, meta: List<Pair<String, String>>): List<Tab> = with(household) {
    val typeOf = types.associateBy { it.id }
    val accountName = accounts.associate { it.id to it.name }
    listOf(
        Tab("Overview", emptyList()),
        Tab("By Account", emptyList()),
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

private fun text(s: String): Cell = if (s.isEmpty()) Cell.Empty else Cell.Text(s)

private fun table(name: String, header: List<String>, rows: List<List<Cell>>) = Tab(name, listOf(header.map(::text)) + rows)

