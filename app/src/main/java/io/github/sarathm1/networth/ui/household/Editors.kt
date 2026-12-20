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
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.unit.dp
import io.github.sarathm1.networth.ledger.AccountDraft
import io.github.sarathm1.networth.ledger.Side
import io.github.sarathm1.networth.ui.components.Chevron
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

@Composable
internal fun AccountEditor(
    state: HouseholdState, id: String?, onBack: () -> Unit, onSave: (AccountDraft) -> Unit, onAddMember: () -> Unit, addLabel: String = "Add Account",
) {
    val account = state.accounts.firstOrNull { it.id == id }
    var name by rememberSaveable { mutableStateOf(account?.name.orEmpty()) }
    var typeId by rememberSaveable { mutableStateOf(account?.type?.id) }
    var ownerId by rememberSaveable { mutableStateOf(account?.shares?.keys?.first()) }
    var note by rememberSaveable { mutableStateOf(account?.note.orEmpty()) }
    var pickingType by rememberSaveable { mutableStateOf(false) }
    val owner = ownerId ?: state.members.firstOrNull()?.id

    if (pickingType) {
        BackHandler { pickingType = false }
        TypePicker(state, typeId, onBack = { pickingType = false }) { typeId = it; pickingType = false }
        return
    }
    EditorPage(
        if (id == null) "New Account" else "Edit Account", onBack, if (id == null) addLabel else "Save",
        canSave = name.isNotBlank() && typeId != null && owner != null,
        onSave = { onSave(AccountDraft(name, typeId!!, mapOf(owner!! to 100), note.trim())) },
    ) {
        LedgerField("Name", name, { name = it }, hint = "e.g. ICICI savings")
        TypeRow(state, typeId) { pickingType = true }
        Text("OWNED BY", style = LedgerType.caps(), modifier = Modifier.padding(top = 24.dp, bottom = 4.dp))
        Rule()
        if (state.members.isEmpty()) {
            Note("Add a Member first, so this Account has an owner.", Modifier.padding(top = 12.dp))
            TextAction("Add a Member", onClick = onAddMember)
        }
        state.members.forEach { member ->
            OwnerOption(member.name, selected = member.id == owner) { ownerId = member.id }
        }
        LedgerField("Note (optional)", note, { note = it }, hint = "e.g. ending 4521")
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

@Composable
private fun OwnerOption(name: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(22.dp).then(if (selected) Modifier.background(p.ink) else Modifier.border(1.5.dp, p.muted)), contentAlignment = Alignment.Center) {
            if (selected) Text("✓", style = MaterialTheme.typography.labelMedium, color = p.paper)
        }
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 14.dp))
    }
    Rule()
}

@Composable
private fun TypePicker(state: HouseholdState, current: String?, onBack: () -> Unit, onPick: (String) -> Unit) = Column(Modifier.fillMaxSize()) {
    LedgerTopBar("Choose a type", onBack)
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
