package io.github.sarathm1.networth.ui.household

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.sarathm1.networth.ledger.Direction
import io.github.sarathm1.networth.ledger.Side
import io.github.sarathm1.networth.ui.components.Chevron
import io.github.sarathm1.networth.ui.components.LedgerRow
import io.github.sarathm1.networth.ui.components.LedgerTopBar
import io.github.sarathm1.networth.ui.components.MoveButtons
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.PageMargin
import io.github.sarathm1.networth.ui.components.PinnedAction
import io.github.sarathm1.networth.ui.components.Rule
import io.github.sarathm1.networth.ui.components.SectionHeading
import io.github.sarathm1.networth.ui.components.TextAction
import io.github.sarathm1.networth.ui.components.fullMonthName
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors

private enum class Page { Hub, Members, Accounts, Types, EditMember, EditAccount, EditType }

/** One entry of the Household's own back stack; [id] is what's being edited, null when adding. */
private data class Entry(val page: Page, val id: String? = null)

/** "Hub & pages": a hub, three lists, and full-screen editors. */
@Composable
fun HouseholdScreen(onExit: () -> Unit, viewModel: HouseholdViewModel = viewModel()) {
    val stack = rememberSaveable(saver = listSaver(
        save = { entries -> entries.map { "${it.page}/${it.id.orEmpty()}" } },
        restore = { saved -> mutableStateListOf(*saved.map { Entry(Page.valueOf(it.substringBefore('/')), it.substringAfter('/').ifEmpty { null }) }.toTypedArray()) },
    )) { mutableStateListOf(Entry(Page.Hub)) }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) else onExit() }
    BackHandler(onBack = back)

    val loaded by viewModel.state.collectAsStateWithLifecycle()
    val state = loaded ?: return
    val open = { page: Page, id: String? -> stack.add(Entry(page, id)); Unit }
    val entry = stack.last()
    key(entry) {
        when (entry.page) {
            Page.Hub -> Hub(state, back, open)
            Page.Members -> MembersPage(state, back, viewModel::moveMember, onOpen = { open(Page.EditMember, it) })
            Page.Accounts -> AccountsPage(state, back, viewModel::moveAccount, viewModel::restoreAccount, onOpen = { open(Page.EditAccount, it) })
            Page.Types -> TypesPage(state, back, onOpen = { open(Page.EditType, it) })
            Page.EditMember -> MemberEditor(
                state, entry.id, back,
                onSave = { viewModel.saveMember(entry.id, it); back() },
                onRemove = { viewModel.removeMember(entry.id!!); back() },
            )
            Page.EditAccount -> AccountEditor(
                state, entry.id, back,
                onSave = { viewModel.saveAccount(entry.id, it); back() },
                onAddMember = { open(Page.EditMember, null) },
                onAddType = viewModel::addType,
                archiving = entry.id?.let { id ->
                    Archiving(viewModel.thisMonth, onArchive = { viewModel.archiveAccount(id); back() }, onRestore = { viewModel.restoreAccount(id); back() })
                },
            )
            Page.EditType -> TypeEditor(
                state, entry.id, back,
                onSave = { name, side -> entry.id?.let { viewModel.editType(it, name, side) } ?: viewModel.addType(name, side) {}; back() },
                onDelete = { viewModel.deleteType(entry.id!!); back() },
            )
        }
    }
}

@Composable
private fun Hub(state: HouseholdState, onBack: () -> Unit, open: (Page, String?) -> Unit) = Column(Modifier.fillMaxSize()) {
    LedgerTopBar("Household", onBack)
    Column(Modifier.padding(horizontal = PageMargin)) {
        Note("Who owns what, and how it is grouped. Values are recorded in the monthly update.")
        Spacer(Modifier.height(20.dp))
        Rule(heavy = true)
        HubRow("Members", state.members.joinToString(", ") { it.name }.ifEmpty { "Nobody yet" }, state.members.size) { open(Page.Members, null) }
        HubRow("Accounts", "${countOf(state.accounts(Side.Asset).size, "Asset")} · ${countOf(state.accounts(Side.Liability).size, "Liability", "Liabilities")}" + if (state.archived.isEmpty()) "" else " · ${state.archived.size} archived", state.accounts.size) { open(Page.Accounts, null) }
        HubRow("Account Types", "${state.types.count { it.builtIn }} built-in · ${state.types.count { !it.builtIn }} custom", state.types.size) { open(Page.Types, null) }
    }
}

@Composable
private fun HubRow(title: String, summary: String, count: Int, onClick: () -> Unit) =
    LedgerRow(onClick, trailing = {
        Text("$count", style = LedgerType.serif(26f).copy(color = LocalLedgerColors.current.muted))
        Chevron()
    }) {
        Text(title, style = LedgerType.serif(26f))
        Note(summary)
    }

@Composable
private fun MembersPage(state: HouseholdState, onBack: () -> Unit, onMove: (String, Direction) -> Unit, onOpen: (String?) -> Unit) = Column(Modifier.fillMaxSize()) {
    var reorder by rememberSaveable { mutableStateOf(false) }
    val canReorder = state.members.size > 1
    LedgerTopBar("Members", onBack, action = if (reorder) "Done" else "Reorder".takeIf { canReorder }) { reorder = !reorder }
    LazyColumn(Modifier.weight(1f).padding(horizontal = PageMargin)) {
        item { Note("People in the Household who own Accounts.", Modifier.padding(bottom = 16.dp)); Rule(heavy = true) }
        itemsIndexed(state.members, key = { _, m -> m.id }) { i, member ->
            LedgerRow(
                onClick = if (reorder) null else ({ onOpen(member.id) }),
                trailing = {
                    if (reorder) MoveButtons(member.name, i == 0, i == state.members.lastIndex, { onMove(member.id, Direction.Up) }, { onMove(member.id, Direction.Down) })
                    else Chevron()
                },
            ) {
                RowTitle(member.name)
                Note(countOf(state.ownedBy(member), "Account"))
            }
        }
    }
    if (!reorder) PinnedAction("Add a Member") { onOpen(null) }
}

@Composable
private fun AccountsPage(
    state: HouseholdState, onBack: () -> Unit, onMove: (String, Direction) -> Unit, onRestore: (String) -> Unit, onOpen: (String?) -> Unit,
) = Column(Modifier.fillMaxSize()) {
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var reorder by rememberSaveable { mutableStateOf(false) }
    val canReorder = Side.entries.any { state.accounts(it).size > 1 }
    LedgerTopBar("Accounts", onBack, action = if (reorder) "Done" else "Reorder".takeIf { canReorder }) { reorder = !reorder }
    LazyColumn(Modifier.weight(1f).padding(horizontal = PageMargin)) {
        Side.entries.forEach { side ->
            val accounts = state.accounts(side)
            item(key = side) { SectionHeading(if (side == Side.Asset) "Assets" else "Liabilities", "${accounts.size}") }
            if (accounts.isEmpty()) item(key = "none-$side") {
                Note(if (side == Side.Asset) "Savings, deposits, funds, gold, property…" else "Loans and credit cards.", Modifier.padding(vertical = 14.dp))
            }
            itemsIndexed(accounts, key = { _, a -> a.id }) { i, account ->
                LedgerRow(
                    onClick = if (reorder) null else ({ onOpen(account.id) }),
                    trailing = {
                        if (reorder) MoveButtons(account.name, i == 0, i == accounts.lastIndex, { onMove(account.id, Direction.Up) }, { onMove(account.id, Direction.Down) })
                        else Chevron()
                    },
                ) {
                    RowTitle(account.name)
                    Text("${account.type.name} · ${state.ownerNames(account)}".uppercase(), style = LedgerType.caps())
                }
            }
        }
        if (state.archived.isNotEmpty() && !reorder) {
            item(key = "archived") {
                Spacer(Modifier.height(20.dp))
                LedgerRow({ showArchived = !showArchived }, trailing = { Note(if (showArchived) "Hide" else "Show") }) { Note("Archived · ${state.archived.size}") }
            }
            if (showArchived) items(state.archived, key = { it.id }) { account ->
                LedgerRow({ onOpen(account.id) }, trailing = { TextAction("Restore", Modifier.padding(start = 12.dp)) { onRestore(account.id) } }) {
                    Text(account.name, style = MaterialTheme.typography.bodyLarge, color = LocalLedgerColors.current.muted)
                    Text("${account.type.name} · from ${fullMonthName(account.archivedFrom!!)}".uppercase(), style = LedgerType.caps())
                }
            }
        }
    }
    if (!reorder) PinnedAction("Add an Account") { onOpen(null) }
}

@Composable
private fun TypesPage(state: HouseholdState, onBack: () -> Unit, onOpen: (String?) -> Unit) = Column(Modifier.fillMaxSize()) {
    LedgerTopBar("Account Types", onBack)
    LazyColumn(Modifier.weight(1f).padding(horizontal = PageMargin)) {
        Side.entries.forEach { side ->
            item(key = side) { SectionHeading(if (side == Side.Asset) "Asset types" else "Liability types") }
            itemsIndexed(state.types.filter { it.side == side }, key = { _, t -> t.id }) { _, type ->
                LedgerRow(
                    onClick = if (type.builtIn) null else ({ onOpen(type.id) }),
                    trailing = { if (type.builtIn) Note("Built-in") else { Note("Custom"); Chevron() } },
                ) { Text(type.name, style = MaterialTheme.typography.bodyLarge) }
            }
        }
    }
    PinnedAction("Add a custom type") { onOpen(null) }
}

@Composable
internal fun RowTitle(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))

internal fun countOf(n: Int, noun: String, plural: String = noun + "s") = "$n ${if (n == 1) noun else plural}"
