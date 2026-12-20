// PROTOTYPE — throwaway (branch prototype/management). Variant A: Hub & pages.
// A Household hub → list pages (Members / Accounts / Account Types) → full-screen editors.
// Reorder is an explicit mode with ↑ ↓; archived Accounts sit in a collapsed section.
// In update: "+ Add an Account" ends the list; tapping a row opens its sheet, which has "Archive from December".
package io.github.sarathm1.networth.prototype.manage

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.SwitcherReserve
import io.github.sarathm1.networth.prototype.Side
import io.github.sarathm1.networth.prototype.update.InkButton
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.MONTHS
import io.github.sarathm1.networth.prototype.update.Rule
import io.github.sarathm1.networth.prototype.update.SerifMoney
import io.github.sarathm1.networth.prototype.update.Ty
import io.github.sarathm1.networth.prototype.update.rs

private sealed interface PageA {
    data object Hub : PageA
    data object Members : PageA
    data object Accounts : PageA
    data object Types : PageA
    data class EditMember(val id: String?) : PageA
    data class EditAccount(val id: String?, val fromUpdate: Boolean = false) : PageA
    data class EditType(val id: String?) : PageA
    data class PickType(val forAccount: String?) : PageA
}

@Composable
fun ManageA(h: Household, inUpdate: Boolean) {
    val stack = remember(inUpdate) { mutableStateListOf<PageA>(if (inUpdate) PageA.Accounts else PageA.Hub) }
    // Draft account shared between the editor and the type picker.
    var draft by remember { mutableStateOf<Acc?>(null) }
    fun push(p: PageA) = stack.add(p)
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    BackHandler(stack.size > 1) { pop() }

    Box(Modifier.fillMaxSize().background(LocalLP.current.paper)) {
        when (val page = stack.last()) {
            PageA.Hub -> HubA(h, ::push)
            PageA.Members -> MembersA(h, ::pop, ::push)
            PageA.Accounts -> if (inUpdate) UpdateA(h, onAdd = { draft = null; push(PageA.EditAccount(null, fromUpdate = true)) })
                else AccountsA(h, ::pop, ::push)
            PageA.Types -> TypesA(h, ::pop, ::push)
            is PageA.EditMember -> EditMemberA(h, page.id, ::pop)
            is PageA.EditAccount -> {
                val start = draft ?: page.id?.let { id -> h.accounts.first { it.id == id } }
                    ?: Acc(newId("a"), "", "", equalShares(h.members.map { it.id }.take(1)), 0, isNew = true)
                EditAccountA(h, start, page.fromUpdate, onDraft = { draft = it }, onPickType = { push(PageA.PickType(it.id)) },
                    onDone = { draft = null; pop() })
            }
            is PageA.EditType -> EditTypeA(h, page.id, ::pop)
            is PageA.PickType -> PickTypeA(h, draft?.typeId, onPick = { t -> draft = draft?.copy(typeId = t); pop() }, onBack = ::pop,
                onNewType = { push(PageA.EditType(null)) })
        }
    }
}

// ── Hub ─────────────────────────────────────────────────────────────────────────

@Composable
private fun HubA(h: Household, push: (PageA) -> Unit) {
    val p = LocalLP.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Household", onBack = null)
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text("Who owns what, and how it is grouped. Values are recorded in the monthly update.", style = Ty.body().copy(color = p.muted, fontSize = 14.sp))
            Spacer(Modifier.height(20.dp))
            Rule(heavy = true)
            HubRow("Members", h.members.joinToString(", ") { it.name }, "${h.members.size}") { push(PageA.Members) }
            HubRow("Accounts", "${h.accounts.count { it.archivedFrom == null }} active · ${h.archived().size} archived", "${h.accounts.size}") { push(PageA.Accounts) }
            HubRow("Account Types", "${h.types.count { it.builtIn }} built-in · ${h.types.count { !it.builtIn }} custom", "${h.types.size}") { push(PageA.Types) }
        }
    }
}

@Composable
private fun HubRow(title: String, sub: String, count: String, onClick: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().height(84.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Ty.serif(26.sp))
                Text(sub, style = Ty.body().copy(fontSize = 14.sp, color = p.muted))
            }
            Text(count, style = Ty.serif(26.sp).copy(color = p.muted))
            Spacer(Modifier.width(12.dp))
            Text("›", style = Ty.body().copy(fontSize = 24.sp, color = p.muted))
        }
        Rule()
    }
}

// ── Lists ───────────────────────────────────────────────────────────────────────

@Composable
private fun AccountsA(h: Household, back: () -> Unit, push: (PageA) -> Unit) {
    val p = LocalLP.current
    var reorder by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar("Accounts", back, if (reorder) "Done" else "Reorder") { reorder = !reorder }
            LazyColumn(Modifier.weight(1f)) {
                listOf(Side.Asset to "Assets", Side.Liability to "Liabilities").forEach { (side, title) ->
                    val list = h.active(side)
                    item { SectionTitle(title, "${list.size}") }
                    list.forEach { a ->
                        item(key = a.id) {
                            AccountRowA(h, a, reorder, onMove = { h.move(a, it) }) { push(PageA.EditAccount(a.id)) }
                        }
                    }
                }
                item {
                    Column(Modifier.padding(horizontal = 24.dp)) {
                        Spacer(Modifier.height(28.dp))
                        Row(Modifier.fillMaxWidth().clickable { showArchived = !showArchived }.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Archived · ${h.archived().size}", style = Ty.body().copy(color = p.muted, fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                            Text(if (showArchived) "Hide" else "Show", style = Ty.body().copy(color = p.muted))
                        }
                        Rule()
                    }
                }
                if (showArchived) h.archived().forEach { a ->
                    item(key = "ar-" + a.id) { AccountRowA(h, a, false, {}) { push(PageA.EditAccount(a.id)) } }
                }
                item { Spacer(Modifier.height(160.dp)) }
            }
        }
        if (!reorder) BottomAction("Add an Account", Modifier.align(Alignment.BottomCenter)) { push(PageA.EditAccount(null)) }
    }
}

@Composable
private fun AccountRowA(h: Household, a: Acc, reorder: Boolean, onMove: (Int) -> Unit, onClick: () -> Unit) {
    val p = LocalLP.current
    val archived = a.archivedFrom != null
    Column(Modifier.clickable(enabled = !reorder, onClick = onClick).padding(horizontal = 24.dp)) {
        Row(Modifier.fillMaxWidth().height(68.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(a.name, style = Ty.body().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = if (archived) p.muted else p.ink))
                Spacer(Modifier.height(3.dp))
                Text(
                    (if (archived) "${h.type(a.typeId).name} · archived from ${monthShort(a.archivedFrom!!)}" else "${h.type(a.typeId).name} · ${h.ownersLabel(a)}").uppercase(),
                    style = Ty.caps().copy(fontSize = 10.sp),
                )
            }
            if (reorder) {
                Box(Modifier.size(44.dp).clickable { onMove(-1) }, contentAlignment = Alignment.Center) { Text("↑", style = Ty.body().copy(fontSize = 20.sp)) }
                Box(Modifier.size(44.dp).clickable { onMove(1) }, contentAlignment = Alignment.Center) { Text("↓", style = Ty.body().copy(fontSize = 20.sp)) }
            } else Text("›", style = Ty.body().copy(fontSize = 22.sp, color = p.muted))
        }
        Rule()
    }
}

@Composable
private fun MembersA(h: Household, back: () -> Unit, push: (PageA) -> Unit) {
    val p = LocalLP.current
    var reorder by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Column {
            TopBar("Members", back, if (reorder) "Done" else "Reorder") { reorder = !reorder }
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text("People in the Household who own Accounts.", style = Ty.body().copy(color = p.muted, fontSize = 14.sp))
                Spacer(Modifier.height(16.dp)); Rule(heavy = true)
                h.members.forEach { m ->
                    Column(Modifier.clickable(enabled = !reorder) { push(PageA.EditMember(m.id)) }) {
                        Row(Modifier.fillMaxWidth().height(68.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.name, style = Ty.body().copy(fontSize = 17.sp, fontWeight = FontWeight.Medium))
                                Text("${h.accountsOf(m)} Accounts", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                            }
                            if (reorder) {
                                Box(Modifier.size(44.dp).clickable { h.moveMember(m, -1) }, contentAlignment = Alignment.Center) { Text("↑", style = Ty.body().copy(fontSize = 20.sp)) }
                                Box(Modifier.size(44.dp).clickable { h.moveMember(m, 1) }, contentAlignment = Alignment.Center) { Text("↓", style = Ty.body().copy(fontSize = 20.sp)) }
                            } else Text("›", style = Ty.body().copy(fontSize = 22.sp, color = p.muted))
                        }
                        Rule()
                    }
                }
            }
        }
        if (!reorder) BottomAction("Add a Member", Modifier.align(Alignment.BottomCenter)) { push(PageA.EditMember(null)) }
    }
}

@Composable
private fun TypesA(h: Household, back: () -> Unit, push: (PageA) -> Unit) {
    val p = LocalLP.current
    Box(Modifier.fillMaxSize()) {
        Column {
            TopBar("Account Types", back)
            LazyColumn {
                listOf(Side.Asset to "Asset types", Side.Liability to "Liability types").forEach { (side, title) ->
                    item { SectionTitle(title) }
                    h.types.filter { it.side == side }.forEach { t ->
                        item(key = t.id) {
                            Column(Modifier.clickable(enabled = !t.builtIn) { push(PageA.EditType(t.id)) }.padding(horizontal = 24.dp)) {
                                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(t.name, style = Ty.body().copy(fontSize = 16.sp), modifier = Modifier.weight(1f))
                                    Text(if (t.builtIn) "Built-in" else "Custom ›", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                                }
                                Rule()
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(160.dp)) }
            }
        }
        BottomAction("Add a custom type", Modifier.align(Alignment.BottomCenter)) { push(PageA.EditType(null)) }
    }
}

// ── Editors ─────────────────────────────────────────────────────────────────────

@Composable
private fun EditAccountA(h: Household, a: Acc, fromUpdate: Boolean, onDraft: (Acc) -> Unit, onPickType: (Acc) -> Unit, onDone: () -> Unit) {
    val p = LocalLP.current
    val existing = h.accounts.any { it.id == a.id }
    val archived = a.archivedFrom != null
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(if (existing) "Edit Account" else "New Account", onDone)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).imePadding()) {
                LedgerField("Name", a.name, { onDraft(a.copy(name = it)) }, hint = "e.g. ICICI savings")
                Column(Modifier.fillMaxWidth().clickable { onPickType(a) }.padding(vertical = 8.dp)) {
                    Text("TYPE", style = Ty.caps())
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val t = h.types.firstOrNull { it.id == a.typeId }
                        Text(t?.name ?: "Choose a type", style = Ty.body().copy(fontSize = 18.sp, color = if (t == null) p.rule else p.ink), modifier = Modifier.weight(1f))
                        t?.let { Text(if (it.side == Side.Asset) "Asset" else "Liability", style = Ty.body().copy(fontSize = 13.sp, color = if (it.side == Side.Asset) p.gain else p.owe)) }
                        Spacer(Modifier.width(8.dp)); Text("›", style = Ty.body().copy(fontSize = 22.sp, color = p.muted))
                    }
                    Spacer(Modifier.height(8.dp)); Rule()
                }
                Spacer(Modifier.height(20.dp))
                Text("OWNED BY", style = Ty.caps())
                Spacer(Modifier.height(4.dp))
                OwnerShares(h, a.owners) { onDraft(a.copy(owners = it)) }
                LedgerField("Note (optional)", a.note, { onDraft(a.copy(note = it)) }, hint = "Account no. ending 4521")
                if (existing) {
                    Spacer(Modifier.height(24.dp))
                    if (archived) {
                        Text("Archived from ${MONTHS[a.archivedFrom!!]}. It stays in every earlier Snapshot.", style = Ty.body().copy(fontSize = 14.sp, color = p.muted))
                        TextAction("Restore to new Snapshots") { h.restore(a); onDone() }
                    } else {
                        Text("Sold, closed or paid off? Archiving leaves it out from ${MONTHS[THIS_MONTH]} onward and keeps it in every earlier Snapshot.", style = Ty.body().copy(fontSize = 14.sp, color = p.muted))
                        TextAction("Archive this Account", owe = true) { h.archive(a); onDone() }
                    }
                }
                if (!existing && fromUpdate) {
                    Spacer(Modifier.height(16.dp))
                    Text("You'll enter its ${MONTHS[THIS_MONTH]} value next. Earlier months stay without it.", style = Ty.body().copy(fontSize = 14.sp, color = p.muted))
                }
                Spacer(Modifier.height(170.dp))
            }
        }
        val ok = a.name.isNotBlank() && a.typeId.isNotEmpty()
        BottomAction(if (existing) "Save" else if (fromUpdate) "Add to ${MONTHS[THIS_MONTH]}" else "Add Account", Modifier.align(Alignment.BottomCenter), enabled = ok) {
            h.upsert(a.copy(isNew = !existing && fromUpdate)); onDone()
        }
    }
}

@Composable
private fun PickTypeA(h: Household, current: String?, onPick: (String) -> Unit, onBack: () -> Unit, onNewType: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Choose a type", onBack, "+ Custom", onNewType)
        LazyColumn {
            listOf(Side.Asset to "Assets — add to net worth", Side.Liability to "Liabilities — subtract from it").forEach { (side, title) ->
                item { SectionTitle(title) }
                h.types.filter { it.side == side }.forEach { t ->
                    item(key = t.id) {
                        Column(Modifier.clickable { onPick(t.id) }.padding(horizontal = 24.dp)) {
                            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(t.name, style = Ty.body().copy(fontSize = 16.sp, fontWeight = if (t.id == current) FontWeight.SemiBold else FontWeight.Normal), modifier = Modifier.weight(1f))
                                if (!t.builtIn) Text("Custom", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                                if (t.id == current) Text("  ✓", style = Ty.body().copy(fontSize = 16.sp))
                            }
                            Rule()
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(100.dp)) }
        }
    }
}

@Composable
private fun EditTypeA(h: Household, id: String?, onDone: () -> Unit) {
    val p = LocalLP.current
    val start = id?.let { h.types.first { t -> t.id == it } }
    var name by remember { mutableStateOf(start?.name ?: "") }
    var side by remember { mutableStateOf(start?.side ?: Side.Asset) }
    val used = start?.let { h.accountsOfType(it) } ?: 0
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 0.dp)) {
            TopBar(if (start == null) "New type" else "Edit type", onDone)
            Column(Modifier.padding(horizontal = 24.dp)) {
                LedgerField("Name", name, { name = it }, hint = "e.g. Chit fund")
                Spacer(Modifier.height(16.dp))
                Text("COUNTS AS", style = Ty.caps()); Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Asset", side == Side.Asset, enabled = used == 0) { side = Side.Asset }
                    Chip("Liability", side == Side.Liability, enabled = used == 0) { side = Side.Liability }
                }
                if (used > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text("Used by $used Account${if (used == 1) "" else "s"}, so it can't switch between Asset and Liability.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                }
                if (start != null && used == 0) { Spacer(Modifier.height(16.dp)); TextAction("Delete type", owe = true) { h.types.remove(start); onDone() } }
            }
        }
        BottomAction("Save", Modifier.align(Alignment.BottomCenter), enabled = name.isNotBlank()) {
            h.upsertType(AType(start?.id ?: newId("t"), name.trim(), side, false)); onDone()
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) =
    Chip(text, selected, Modifier.then(if (enabled) Modifier else Modifier.background(LocalLP.current.tint)), onClick = { if (enabled) onClick() })

@Composable
private fun EditMemberA(h: Household, id: String?, onDone: () -> Unit) {
    val p = LocalLP.current
    val start = id?.let { h.members.first { m -> m.id == it } }
    var name by remember { mutableStateOf(start?.name ?: "") }
    val count = start?.let { h.accountsOf(it) } ?: 0
    Box(Modifier.fillMaxSize()) {
        Column {
            TopBar(if (start == null) "New Member" else "Edit Member", onDone)
            Column(Modifier.padding(horizontal = 24.dp)) {
                LedgerField("Name", name, { name = it }, hint = "e.g. Amma")
                if (start != null) {
                    Spacer(Modifier.height(16.dp))
                    if (count == 0 && h.members.size > 1) TextAction("Remove Member", owe = true) { h.members.remove(start); onDone() }
                    else Text("Owns $count Accounts. Move or archive them before removing ${start.name}.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                }
            }
        }
        BottomAction("Save", Modifier.align(Alignment.BottomCenter), enabled = name.isNotBlank()) {
            h.upsertMember(Mem(start?.id ?: newId("m"), name.trim())); onDone()
        }
    }
}

// ── In update ───────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdateA(h: Household, onAdd: () -> Unit) {
    val p = LocalLP.current
    var open by remember { mutableStateOf<Acc?>(null) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar("Update ${MONTHS[THIS_MONTH]}", onBack = null)
            LazyColumn(Modifier.weight(1f)) {
                listOf(Side.Asset to "Assets", Side.Liability to "Liabilities").forEach { (side, title) ->
                    item { SectionTitle(title) }
                    h.active(side).forEach { a -> item(key = a.id) { UpdateRow(h, a) { open = a } } }
                }
                item {
                    Column(Modifier.padding(horizontal = 24.dp)) {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth().height(60.dp).clickable(onClick = onAdd), verticalAlignment = Alignment.CenterVertically) {
                            Text("+", style = Ty.serif(26.sp)); Spacer(Modifier.width(12.dp))
                            Text("Add an Account", style = Ty.body().copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold))
                        }
                        Rule()
                    }
                }
                item { Spacer(Modifier.height(160.dp)) }
            }
        }
        BottomAction("Save ${MONTHS[THIS_MONTH]}", Modifier.align(Alignment.BottomCenter)) {}
        open?.let { a ->
            ModalBottomSheet(
                onDismissRequest = { open = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp), containerColor = p.paper,
                dragHandle = { Box(Modifier.padding(top = 10.dp).width(36.dp).height(3.dp).background(p.rule)) },
            ) {
                Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding()) {
                    Spacer(Modifier.height(16.dp))
                    Text("${h.type(a.typeId).name} · ${h.ownersLabel(a)}".uppercase(), style = Ty.caps())
                    Text(a.name, style = Ty.serif(30.sp))
                    Spacer(Modifier.height(16.dp))
                    SerifMoney(a.value, 40.sp, if (h.side(a) == Side.Liability) p.owe else p.ink)
                    Spacer(Modifier.height(6.dp))
                    Text("(keypad from the monthly update goes here)", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                    Spacer(Modifier.height(20.dp)); Rule()
                    Spacer(Modifier.height(8.dp))
                    Text("Sold, closed or paid off?", style = Ty.body().copy(fontSize = 14.sp, color = p.muted))
                    TextAction("Archive from ${MONTHS[THIS_MONTH]}", owe = true) { h.archive(a); open = null }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

/** A month-update row: name, type · owners, value; "NEW" tag for Accounts added this month. */
@Composable
fun UpdateRow(h: Household, a: Acc, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.background(p.paper).clickable(onClick = onClick).padding(horizontal = 24.dp)) {
        Row(Modifier.fillMaxWidth().height(68.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(a.name, style = Ty.body().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium))
                    if (a.isNew) {
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.border(1.dp, p.gain).padding(horizontal = 5.dp, vertical = 1.dp)) { Text("NEW", style = Ty.caps().copy(fontSize = 9.sp, color = p.gain)) }
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text("${h.type(a.typeId).name} · ${h.ownersLabel(a)}".uppercase(), style = Ty.caps().copy(fontSize = 10.sp))
            }
            if (trailing != null) trailing() else
                Text(if (a.isNew && a.value == 0L) "Enter value" else rs(a.value), style = Ty.body().copy(fontSize = 16.sp, color = if (a.isNew && a.value == 0L) p.muted else if (h.side(a) == Side.Liability) p.owe else p.ink))
        }
        Rule()
    }
}

/** Pinned primary action above the prototype switcher. */
@Composable
fun BottomAction(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalLP.current
    Column(modifier.fillMaxWidth().background(p.paper).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = SwitcherReserve + 4.dp)) {
        Rule()
        Spacer(Modifier.height(12.dp))
        if (enabled) InkButton(text, Modifier.fillMaxWidth(), onClick = onClick)
        else Box(Modifier.fillMaxWidth().height(56.dp).background(p.rule), contentAlignment = Alignment.Center) {
            Text(text, style = Ty.body().copy(color = p.muted, fontWeight = FontWeight.SemiBold))
        }
    }
}
