// PROTOTYPE — throwaway (branch prototype/management). Variant C: People-first.
// Underline tabs: Accounts · Members · Types. Accounts are grouped by who owns them
// (each Member, then Joint). Adding is a guided 3-step sheet: what is it → whose is it
// (Joint presets: equal, 60/40, 70/30, custom) → name. Editing and archiving happen in
// one sheet. In update: "+ New" in the header runs the same guided sheet; each row has a
// "⋯" menu with "Archive from December".
package io.github.sarathm1.networth.prototype.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import io.github.sarathm1.networth.prototype.update.Ty

private sealed interface SheetC {
    data class Add(val fromUpdate: Boolean) : SheetC
    data class Edit(val id: String) : SheetC
    data class Member(val id: String?) : SheetC
    data class Type(val id: String?) : SheetC
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageC(h: Household, inUpdate: Boolean) {
    val p = LocalLP.current
    var tab by remember { mutableIntStateOf(0) }
    var sheet by remember { mutableStateOf<SheetC?>(null) }
    Box(Modifier.fillMaxSize().background(p.paper)) {
        if (inUpdate) UpdateC(h, onAdd = { sheet = SheetC.Add(true) }, onEdit = { sheet = SheetC.Edit(it.id) })
        else Column(Modifier.fillMaxSize()) {
            TopBar("Household", onBack = null, action = when (tab) { 0 -> "+ Account"; 1 -> "+ Member"; else -> "+ Type" }) {
                sheet = when (tab) { 0 -> SheetC.Add(false); 1 -> SheetC.Member(null); else -> SheetC.Type(null) }
            }
            Tabs(listOf("Accounts", "Members", "Types"), tab) { tab = it }
            when (tab) {
                0 -> AccountsByOwnerC(h) { sheet = SheetC.Edit(it.id) }
                1 -> MembersC(h) { sheet = SheetC.Member(it.id) }
                else -> TypesC(h) { sheet = SheetC.Type(it.id) }
            }
        }
        sheet?.let { s ->
            ModalBottomSheet(
                onDismissRequest = { sheet = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp), containerColor = p.paper,
                dragHandle = { Box(Modifier.padding(top = 10.dp).width(36.dp).height(3.dp).background(p.rule)) },
            ) {
                Column(Modifier.navigationBarsPadding().imePadding()) {
                    when (s) {
                        is SheetC.Add -> GuidedAddC(h, s.fromUpdate) { sheet = null }
                        is SheetC.Edit -> EditSheetC(h, h.accounts.first { it.id == s.id }) { sheet = null }
                        is SheetC.Member -> MemberSheetC(h, s.id) { sheet = null }
                        is SheetC.Type -> TypeSheetC(h, s.id) { sheet = null }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tabs(labels: List<String>, sel: Int, onSel: (Int) -> Unit) {
    val p = LocalLP.current
    Column {
        Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            labels.forEachIndexed { i, l ->
                Column(Modifier.clickable { onSel(i) }.padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(l, style = Ty.body().copy(fontSize = 16.sp, fontWeight = if (i == sel) FontWeight.SemiBold else FontWeight.Normal, color = if (i == sel) p.ink else p.muted))
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.width(if (i == sel) 28.dp else 0.dp).height(2.dp).background(p.ink))
                }
            }
        }
        Rule()
    }
}

// ── Accounts grouped by owner ───────────────────────────────────────────────────

@Composable
private fun AccountsByOwnerC(h: Household, onEdit: (Acc) -> Unit) {
    val p = LocalLP.current
    var showArchived by remember { mutableStateOf(false) }
    val active = h.accounts.filter { it.archivedFrom == null }
    LazyColumn {
        h.members.forEach { m ->
            val own = active.filter { it.owners.keys == setOf(m.id) }
            item { SectionTitle(m.name, "${own.size} on their own") }
            own.forEach { a -> item(key = a.id) { OwnerRowC(h, a, showSplit = false) { onEdit(a) } } }
        }
        val joint = active.filter { it.owners.size > 1 }
        item { SectionTitle("Joint", "${joint.size}") }
        joint.forEach { a -> item(key = a.id) { OwnerRowC(h, a, showSplit = true) { onEdit(a) } } }
        item {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth().height(48.dp).clickable { showArchived = !showArchived }, verticalAlignment = Alignment.CenterVertically) {
                    Text("Archived · ${h.archived().size}", style = Ty.body().copy(color = p.muted, fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                    Text(if (showArchived) "Hide" else "Show", style = Ty.body().copy(color = p.muted))
                }
                Rule()
            }
        }
        if (showArchived) h.archived().forEach { a -> item(key = "ar" + a.id) { OwnerRowC(h, a, showSplit = false) { onEdit(a) } } }
        item { Spacer(Modifier.height(SwitcherReserve + 40.dp)) }
    }
}

@Composable
private fun OwnerRowC(h: Household, a: Acc, showSplit: Boolean, onClick: () -> Unit) {
    val p = LocalLP.current
    val t = h.type(a.typeId); val archived = a.archivedFrom != null
    Column(Modifier.clickable(onClick = onClick).padding(horizontal = 24.dp)) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(if (archived) p.rule else if (t.side == Side.Asset) p.gain else p.owe))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(a.name, style = Ty.body().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = if (archived) p.muted else p.ink))
                Text(
                    if (archived) "${t.name} · archived from ${monthShort(a.archivedFrom!!)}" else t.name,
                    style = Ty.body().copy(fontSize = 13.sp, color = p.muted),
                )
            }
            if (showSplit) Text(a.owners.entries.joinToString(" / ") { "${h.member(it.key).name.take(1)} ${it.value}" }, style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
        }
        Rule()
    }
}

@Composable
private fun MembersC(h: Household, onEdit: (Mem) -> Unit) {
    val p = LocalLP.current
    Column(Modifier.padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(16.dp))
        h.members.forEachIndexed { i, m ->
            Column(Modifier.clickable { onEdit(m) }) {
                Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).border(1.dp, p.rule), contentAlignment = Alignment.Center) { Text(m.name.take(1), style = Ty.serif(22.sp)) }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.name, style = Ty.body().copy(fontSize = 17.sp, fontWeight = FontWeight.Medium))
                        Text("${h.accounts.count { it.archivedFrom == null && it.owners.keys == setOf(m.id) }} own · ${h.accounts.count { it.archivedFrom == null && it.owners.size > 1 && m.id in it.owners }} joint", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                    }
                    if (i > 0) Box(Modifier.size(44.dp).clickable { h.moveMember(m, -1) }, contentAlignment = Alignment.Center) { Text("↑", style = Ty.body().copy(fontSize = 18.sp, color = p.muted)) }
                }
                Rule()
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Order here is the order everywhere (tabs, Sheet columns).", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
    }
}

@Composable
private fun TypesC(h: Household, onEdit: (AType) -> Unit) {
    val p = LocalLP.current
    LazyColumn {
        listOf(Side.Asset to "Assets", Side.Liability to "Liabilities").forEach { (side, title) ->
            item { SectionTitle(title) }
            h.types.filter { it.side == side }.forEach { t ->
                item(key = t.id) {
                    Column(Modifier.clickable(enabled = !t.builtIn) { onEdit(t) }.padding(horizontal = 24.dp)) {
                        Row(Modifier.fillMaxWidth().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(t.name, style = Ty.body().copy(fontSize = 16.sp), modifier = Modifier.weight(1f))
                            Text("${h.accountsOfType(t)}", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                            if (!t.builtIn) Text("   custom", style = Ty.body().copy(fontSize = 13.sp, color = p.gain))
                        }
                        Rule()
                    }
                }
            }
        }
        item { Spacer(Modifier.height(SwitcherReserve + 40.dp)) }
    }
}

// ── Guided add (3 steps) ────────────────────────────────────────────────────────

private val PRESETS = listOf(50, 60, 70)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuidedAddC(h: Household, fromUpdate: Boolean, onDone: () -> Unit) {
    val p = LocalLP.current
    var step by remember { mutableIntStateOf(0) }
    var type by remember { mutableStateOf<AType?>(null) }
    var owners by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var custom by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    Column(Modifier.padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("STEP ${step + 1} OF 3", style = Ty.caps(), modifier = Modifier.weight(1f))
            if (step > 0) Text("Back", style = Ty.body().copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.clickable { step-- }.padding(8.dp))
        }
        Text(listOf("What is it?", "Whose is it?", "What's it called?")[step], style = Ty.serif(30.sp))
        Spacer(Modifier.height(16.dp))
        when (step) {
            0 -> Column(Modifier.height(420.dp).verticalScroll(rememberScrollState())) {
                listOf(Side.Asset to "SOMETHING YOU OWN", Side.Liability to "SOMETHING YOU OWE").forEach { (side, label) ->
                    Text(label, style = Ty.caps().copy(color = if (side == Side.Asset) p.gain else p.owe)); Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        h.types.filter { it.side == side }.forEach { t -> Chip(t.name, t == type) { type = t; step = 1 } }
                    }
                    Spacer(Modifier.height(20.dp))
                }
                Text("Not listed? Add a custom type from the Types tab.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
            }
            1 -> Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    h.members.forEach { m -> Chip(m.name, owners.keys == setOf(m.id)) { owners = mapOf(m.id to 100); custom = false; step = 2 } }
                    if (h.members.size >= 2) Chip("Joint", owners.size > 1) { owners = equalShares(h.members.map { it.id }) }
                }
                if (owners.size > 1) {
                    Spacer(Modifier.height(20.dp))
                    Text("HOW IS IT SPLIT?", style = Ty.caps()); Spacer(Modifier.height(8.dp))
                    val ids = owners.keys.toList()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ids.size == 2) PRESETS.forEach { pr ->
                            val label = if (pr == 50) "Equal" else "${h.member(ids[0]).name.take(1)} $pr / ${h.member(ids[1]).name.take(1)} ${100 - pr}"
                            Chip(label, !custom && owners[ids[0]] == pr) { owners = splitTwo(ids, pr); custom = false }
                        }
                        Chip("Custom", custom) { custom = true }
                    }
                    if (custom) { Spacer(Modifier.height(8.dp)); OwnerShares(h, owners) { owners = it } }
                    Spacer(Modifier.height(20.dp))
                    InkButton("Next", Modifier.fillMaxWidth()) { step = 2 }
                }
            }
            else -> Column {
                LedgerField("Name", name, { name = it }, hint = "e.g. ${type?.name ?: ""} — ICICI")
                Spacer(Modifier.height(8.dp))
                Text(
                    "${type?.name} · ${if (owners.size == 1) h.member(owners.keys.first()).name else "Joint " + owners.values.joinToString("/")}" +
                        if (fromUpdate) "\nAdded from ${MONTHS[THIS_MONTH]}; you'll enter its value in the list." else "",
                    style = Ty.body().copy(fontSize = 14.sp, color = p.muted),
                )
                Spacer(Modifier.height(20.dp))
                InkButton(if (fromUpdate) "Add to ${MONTHS[THIS_MONTH]}" else "Add Account", Modifier.fillMaxWidth()) {
                    if (name.isNotBlank() && type != null) h.accounts.add(Acc(newId("a"), name.trim(), type!!.id, owners, 0, isNew = fromUpdate))
                    onDone()
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ── Edit sheet ──────────────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditSheetC(h: Household, a: Acc, onDone: () -> Unit) {
    val p = LocalLP.current
    val archived = a.archivedFrom != null
    Column(Modifier.padding(horizontal = 24.dp).verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(12.dp))
        Text(h.type(a.typeId).name.uppercase(), style = Ty.caps())
        LedgerField("Name", a.name, { h.upsert(a.copy(name = it)) })
        Spacer(Modifier.height(12.dp))
        Text("TYPE", style = Ty.caps()); Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            h.types.filter { it.side == h.side(a) }.forEach { t -> Chip(t.name, t.id == a.typeId) { h.upsert(a.copy(typeId = t.id)) } }
        }
        Spacer(Modifier.height(16.dp))
        Text("OWNED BY", style = Ty.caps())
        OwnerShares(h, a.owners) { h.upsert(a.copy(owners = it)) }
        Spacer(Modifier.height(16.dp)); Rule(); Spacer(Modifier.height(8.dp))
        if (archived) {
            Text("Archived from ${MONTHS[a.archivedFrom!!]}; kept in earlier Snapshots.", style = Ty.body().copy(fontSize = 14.sp, color = p.muted))
            TextAction("Restore") { h.restore(a); onDone() }
        } else {
            Text("Sold, closed or paid off?", style = Ty.body().copy(fontSize = 14.sp, color = p.muted))
            TextAction("Archive from ${MONTHS[THIS_MONTH]}", owe = true) { h.archive(a); onDone() }
        }
        Spacer(Modifier.height(12.dp))
        InkButton("Done", Modifier.fillMaxWidth(), onClick = onDone)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun MemberSheetC(h: Household, id: String?, onDone: () -> Unit) {
    val p = LocalLP.current
    val start = id?.let { h.members.first { m -> m.id == it } }
    var name by remember { mutableStateOf(start?.name ?: "") }
    Column(Modifier.padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(12.dp))
        Text(if (start == null) "New Member" else "Edit Member", style = Ty.serif(28.sp))
        LedgerField("Name", name, { name = it }, hint = "e.g. Amma")
        if (start != null && h.accountsOf(start) > 0) Text("Owns ${h.accountsOf(start)} Accounts, so can't be removed.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
        else if (start != null) TextAction("Remove", owe = true) { h.members.remove(start); onDone() }
        Spacer(Modifier.height(16.dp))
        InkButton("Save", Modifier.fillMaxWidth()) { if (name.isNotBlank()) h.upsertMember(Mem(start?.id ?: newId("m"), name.trim())); onDone() }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TypeSheetC(h: Household, id: String?, onDone: () -> Unit) {
    val start = id?.let { h.types.first { t -> t.id == it } }
    var name by remember { mutableStateOf(start?.name ?: "") }
    var side by remember { mutableStateOf(start?.side ?: Side.Asset) }
    val used = start?.let { h.accountsOfType(it) } ?: 0
    Column(Modifier.padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(12.dp))
        Text(if (start == null) "New type" else "Edit type", style = Ty.serif(28.sp))
        LedgerField("Name", name, { name = it }, hint = "e.g. Chit fund")
        Spacer(Modifier.height(8.dp))
        if (used == 0) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Asset", side == Side.Asset) { side = Side.Asset }
            Chip("Liability", side == Side.Liability) { side = Side.Liability }
        } else Text("Used by $used Account(s) · ${if (side == Side.Asset) "Asset" else "Liability"}", style = Ty.body().copy(fontSize = 13.sp, color = LocalLP.current.muted))
        Spacer(Modifier.height(16.dp))
        InkButton("Save", Modifier.fillMaxWidth()) { if (name.isNotBlank()) h.upsertType(AType(start?.id ?: newId("t"), name.trim(), side, false)); onDone() }
        Spacer(Modifier.height(24.dp))
    }
}

// ── In update ───────────────────────────────────────────────────────────────────

@Composable
private fun UpdateC(h: Household, onAdd: () -> Unit, onEdit: (Acc) -> Unit) {
    val p = LocalLP.current
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar("Update ${MONTHS[THIS_MONTH]}", onBack = null, action = "+ New", onAction = onAdd)
            LazyColumn(Modifier.weight(1f)) {
                listOf(Side.Asset to "Assets", Side.Liability to "Liabilities").forEach { (side, title) ->
                    item { SectionTitle(title) }
                    h.active(side).forEach { a ->
                        item(key = a.id) {
                            var menu by remember { mutableStateOf(false) }
                            UpdateRow(h, a, trailing = {
                                Text(io.github.sarathm1.networth.prototype.update.rs(a.value), style = Ty.body().copy(fontSize = 16.sp, color = if (side == Side.Liability) p.owe else p.ink))
                                Box {
                                    Box(Modifier.size(44.dp).clickable { menu = true }, contentAlignment = Alignment.Center) { Text("⋯", style = Ty.body().copy(fontSize = 20.sp, color = p.muted)) }
                                    DropdownMenu(menu, { menu = false }, containerColor = p.paper) {
                                        DropdownMenuItem({ Text("Edit details", style = Ty.body()) }, { menu = false; onEdit(a) })
                                        DropdownMenuItem({ Text("Archive from ${MONTHS[THIS_MONTH]}", style = Ty.body().copy(color = p.owe)) }, { menu = false; h.archive(a) })
                                    }
                                }
                            }) {}
                        }
                    }
                }
                item { Spacer(Modifier.height(160.dp)) }
            }
        }
        BottomAction("Save ${MONTHS[THIS_MONTH]}", Modifier.align(Alignment.BottomCenter)) {}
    }
}
