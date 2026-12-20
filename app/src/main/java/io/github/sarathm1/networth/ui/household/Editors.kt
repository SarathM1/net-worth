package io.github.sarathm1.networth.ui.household

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import io.github.sarathm1.networth.ledger.AccountDraft
import io.github.sarathm1.networth.ledger.Direction
import io.github.sarathm1.networth.ledger.Side
import io.github.sarathm1.networth.ledger.splitEqually
import io.github.sarathm1.networth.ledger.stepShare
import io.github.sarathm1.networth.ui.components.Chevron
import io.github.sarathm1.networth.ui.components.GlyphButton
import io.github.sarathm1.networth.ui.components.fullMonthName
import io.github.sarathm1.networth.ui.components.LedgerField
import io.github.sarathm1.networth.ui.components.LedgerRow
import io.github.sarathm1.networth.ui.components.LedgerTopBar
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.PageMargin
import io.github.sarathm1.networth.ui.components.PinnedAction
import io.github.sarathm1.networth.ui.components.Rule
import io.github.sarathm1.networth.ui.components.SectionHeading
import io.github.sarathm1.networth.ui.components.TextAction
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors

/** Full-screen form: top bar, scrolling fields that stay clear of the keyboard, pinned action. */
@Composable
private fun EditorPage(title: String, onBack: () -> Unit, action: String, canSave: Boolean, onSave: () -> Unit, fields: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().imePadding()) {
        LedgerTopBar(title, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = PageMargin), content = fields)
        PinnedAction(action, enabled = canSave, onClick = onSave)
    }

@Composable
internal fun MemberEditor(state: HouseholdState, id: String?, onBack: () -> Unit, onSave: (String) -> Unit, onRemove: () -> Unit) {
    val member = state.members.firstOrNull { it.id == id }
    var name by rememberSaveable { mutableStateOf(member?.name.orEmpty()) }
    EditorPage(if (id == null) "New Member" else "Edit Member", onBack, if (id == null) "Add Member" else "Save", name.isNotBlank(), { onSave(name) }) {
        LedgerField("Name", name, { name = it }, hint = "e.g. Amma")
        if (member != null) {
            Spacer(Modifier.height(16.dp))
            val owned = state.ownedBy(member)
            if (owned == 0) TextAction("Remove Member", owe = true, onClick = onRemove)
            else Note("Owns ${countOf(owned, "Account")}. Give ${if (owned == 1) "it" else "them"} another owner before removing ${member.name}.")
        }
    }
}

/** Archiving and restoring an existing Account; [from] is the first month it would be left out of. */
internal class Archiving(val from: YearMonth, val onArchive: () -> Unit, val onRestore: () -> Unit)

private enum class Picking { Type, NewType }

@Composable
internal fun AccountEditor(
    state: HouseholdState, id: String?, onBack: () -> Unit, onSave: (AccountDraft) -> Unit, onAddMember: () -> Unit,
    onAddType: (String, Side, onAdded: (String) -> Unit) -> Unit, addLabel: String = "Add Account", archiving: Archiving? = null,
) {
    val account = state.accounts.firstOrNull { it.id == id }
    var name by rememberSaveable { mutableStateOf(account?.name.orEmpty()) }
    var typeId by rememberSaveable { mutableStateOf(account?.type?.id) }
    var chosenShares by rememberSaveable { mutableStateOf(account?.let { HashMap(it.shares) }) }
    var note by rememberSaveable { mutableStateOf(account?.note.orEmpty()) }
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }
    val shares = chosenShares ?: splitEqually(state.members.take(1).map { it.id })

    when (picking) {
        Picking.Type -> {
            BackHandler { picking = null }
            return TypePicker(state, typeId, onBack = { picking = null }, onCustom = { picking = Picking.NewType }) { typeId = it; picking = null }
        }
        Picking.NewType -> {
            BackHandler { picking = Picking.Type }
            return TypeEditor(state, id = null, { picking = Picking.Type }, onSave = { name, side -> onAddType(name, side) { typeId = it }; picking = null }, onDelete = {})
        }
        null -> Unit
    }
    EditorPage(
        if (id == null) "New Account" else "Edit Account", onBack, if (id == null) addLabel else "Save",
        canSave = name.isNotBlank() && typeId != null && shares.isNotEmpty(),
        onSave = { onSave(AccountDraft(name, typeId!!, shares, note.trim())) },
    ) {
        LedgerField("Name", name, { name = it }, hint = "e.g. ICICI savings")
        TypeRow(state, typeId) { picking = Picking.Type }
        Text("OWNED BY", style = LedgerType.caps(), modifier = Modifier.padding(top = 24.dp, bottom = 4.dp))
        Rule()
        if (state.members.isEmpty()) {
            Note("Add a Member first, so this Account has an owner.", Modifier.padding(top = 12.dp))
            TextAction("Add a Member", onClick = onAddMember)
        }
        OwnerShares(state, shares) { chosenShares = HashMap(it) }
        LedgerField("Note (optional)", note, { note = it }, hint = "e.g. ending 4521")
        if (account != null && archiving != null) {
            Spacer(Modifier.height(24.dp))
            if (account.archivedFrom == null) {
                Note("Sold, closed or paid off? Archiving leaves it out from ${fullMonthName(archiving.from)} onward and keeps it in every earlier Snapshot.")
                TextAction("Archive this Account", owe = true, onClick = archiving.onArchive)
            } else {
                Note("Archived from ${fullMonthName(account.archivedFrom)}. It stays in every earlier Snapshot.")
                TextAction("Restore", onClick = archiving.onRestore)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TypeRow(state: HouseholdState, typeId: String?, onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    val type = state.types.firstOrNull { it.id == typeId }
    LedgerRow(onClick, trailing = {
        if (type != null) Text(type.side.name, style = MaterialTheme.typography.bodyMedium, color = if (type.side == Side.Asset) p.gain else p.owe)
        Chevron()
    }) {
        Text("TYPE", style = LedgerType.caps())
        Text(type?.name ?: "Choose a type", style = MaterialTheme.typography.bodyLarge, color = if (type == null) p.muted else p.ink)
    }
}

/** One checkbox per Member. With two or more ticked, each gets a stepper for their Ownership Share. */
@Composable
private fun OwnerShares(state: HouseholdState, shares: Map<String, Int>, onChange: (Map<String, Int>) -> Unit) {
    val joint = shares.size > 1
    state.members.forEach { member ->
        val owns = member.id in shares
        Row(verticalAlignment = Alignment.CenterVertically) {
            OwnerOption(member.name, owns, Modifier.weight(1f)) {
                onChange(splitEqually(state.members.map { it.id }.filter { (it in shares) != (it == member.id) }))
            }
            if (joint && owns) {
                val step = { direction: Direction -> stepShare(shares, member.id, direction) }
                GlyphButton("−", "Lower ${member.name}'s share", enabled = step(Direction.Down) != shares) { onChange(step(Direction.Down)) }
                Text("${shares[member.id]}%", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.width(48.dp))
                GlyphButton("+", "Raise ${member.name}'s share", enabled = step(Direction.Up) != shares) { onChange(step(Direction.Up)) }
            }
        }
        Rule()
    }
    val equal = splitEqually(state.members.map { it.id }.filter { it in shares })
    when {
        joint && shares != equal -> TextAction("Split equally") { onChange(equal) }
        joint -> Note("A Joint Account, split equally.", Modifier.padding(vertical = 14.dp))
        shares.isEmpty() && state.members.isNotEmpty() -> Note("Tick at least one owner.", Modifier.padding(vertical = 14.dp))
        state.members.size > 1 -> Note("Tick more than one owner for a Joint Account.", Modifier.padding(vertical = 14.dp))
    }
}

@Composable
private fun OwnerOption(name: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    Row(
        modifier.heightIn(min = 56.dp).toggleable(selected, role = Role.Checkbox) { onClick() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(22.dp).then(if (selected) Modifier.background(p.ink) else Modifier.border(1.5.dp, p.muted)), contentAlignment = Alignment.Center) {
            if (selected) Text("✓", style = MaterialTheme.typography.labelMedium, color = p.paper)
        }
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 14.dp))
    }
}

@Composable
private fun TypePicker(state: HouseholdState, current: String?, onBack: () -> Unit, onCustom: () -> Unit, onPick: (String) -> Unit) = Column(Modifier.fillMaxSize()) {
    LedgerTopBar("Choose a type", onBack, action = "+ Custom", onAction = onCustom)
    LazyColumn(Modifier.weight(1f).padding(horizontal = PageMargin)) {
        Side.entries.forEach { side ->
            item(key = side) { SectionHeading(if (side == Side.Asset) "Assets" else "Liabilities", if (side == Side.Asset) "add to net worth" else "subtract from it") }
            items(state.types.filter { it.side == side }, key = { it.id }) { type ->
                LedgerRow({ onPick(type.id) }, trailing = { if (type.id == current) Text("✓", style = MaterialTheme.typography.bodyLarge) }) {
                    Text(type.name, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
internal fun TypeEditor(state: HouseholdState, id: String?, onBack: () -> Unit, onSave: (String, Side) -> Unit, onDelete: () -> Unit) {
    val type = state.types.firstOrNull { it.id == id }
    var name by rememberSaveable { mutableStateOf(type?.name.orEmpty()) }
    var side by rememberSaveable { mutableStateOf(type?.side ?: Side.Asset) }
    val users = type?.let(state::usersOf) ?: 0
    EditorPage(if (id == null) "New type" else "Edit type", onBack, if (id == null) "Add type" else "Save", name.isNotBlank(), { onSave(name, side) }) {
        LedgerField("Name", name, { name = it }, hint = "e.g. Chit fund")
        Text("COUNTS AS", style = LedgerType.caps(), modifier = Modifier.padding(top = 24.dp, bottom = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Side.entries.forEach { SideChoice(it, selected = it == side, enabled = users == 0, Modifier.weight(1f)) { side = it } }
        }
        Note(
            when {
                users > 0 -> "Used by ${countOf(users, "Account")}, so it can't switch between Asset and Liability or be deleted."
                side == Side.Asset -> "Adds to net worth."
                else -> "Subtracts from net worth."
            },
            Modifier.padding(top = 12.dp),
        )
        if (type != null && users == 0) TextAction("Delete type", Modifier.padding(top = 12.dp), owe = true, onClick = onDelete)
    }
}

@Composable
private fun SideChoice(side: Side, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    Box(
        modifier.heightIn(min = 48.dp).then(if (selected) Modifier.background(if (enabled) p.ink else p.muted) else Modifier.border(1.dp, p.rule))
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(side.name, style = MaterialTheme.typography.labelLarge, color = if (selected) p.paper else if (enabled) p.ink else p.muted) }
}
