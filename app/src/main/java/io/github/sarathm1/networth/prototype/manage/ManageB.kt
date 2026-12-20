// PROTOTYPE — throwaway (branch prototype/management). Variant B: Inline ledger.
// One long "Household" page: Members, Assets, Liabilities, Account Types, Archived.
// Tapping a row expands it in place into its editor (one at a time); "+ Add" rows insert
// a fresh expanded row. Two-owner split is a slider. In update: swipe a row left to
// archive it (with Undo), and "+ Add an Account" expands an inline mini-form.
package io.github.sarathm1.networth.prototype.manage

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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

@Composable
fun ManageB(h: Household, inUpdate: Boolean) {
    if (inUpdate) { UpdateB(h); return }
    val p = LocalLP.current
    var open by remember { mutableStateOf<String?>(null) }      // id of the expanded row
    var showArchived by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(p.paper)) {
        TopBar("Household", onBack = null)
        LazyColumn(Modifier.weight(1f).imePadding()) {
            item { Text("Tap anything to edit it here.", style = Ty.body().copy(fontSize = 14.sp, color = p.muted), modifier = Modifier.padding(horizontal = 24.dp)) }

            item { SectionTitle("Members", "${h.members.size}") }
            h.members.forEach { m ->
                item(key = m.id) {
                    MemberRowB(h, m, open == m.id, onToggle = { open = if (open == m.id) null else m.id }, onClose = { open = null })
                }
            }
            item { AddRowB("Add a Member") { val m = Mem(newId("m"), ""); h.members.add(m); open = m.id } }

            listOf(Side.Asset to "Assets", Side.Liability to "Liabilities").forEach { (side, title) ->
                item { SectionTitle(title, "${h.active(side).size}") }
                h.active(side).forEach { a ->
                    item(key = a.id) { AccountRowB(h, a, open == a.id, onToggle = { open = if (open == a.id) null else a.id }, onClose = { open = null }) }
                }
                item {
                    AddRowB(if (side == Side.Asset) "Add an Asset" else "Add a Liability") {
                        val t = h.types.first { it.side == side }
                        val a = Acc(newId("a"), "", t.id, mapOf(h.members.first().id to 100), 0); h.accounts.add(a); open = a.id
                    }
                }
            }

            item { SectionTitle("Account Types", "${h.types.count { !it.builtIn }} custom") }
            item { TypesBlockB(h) }

            item {
                Column(Modifier.padding(horizontal = 24.dp)) {
                    Spacer(Modifier.height(28.dp))
                    Row(Modifier.fillMaxWidth().height(48.dp).clickable { showArchived = !showArchived }, verticalAlignment = Alignment.CenterVertically) {
                        Text("Archived Accounts · ${h.archived().size}", style = Ty.body().copy(color = p.muted, fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                        Text(if (showArchived) "Hide" else "Show", style = Ty.body().copy(color = p.muted))
                    }
                    Rule()
                }
            }
            if (showArchived) h.archived().forEach { a ->
                item(key = "ar" + a.id) { AccountRowB(h, a, open == a.id, onToggle = { open = if (open == a.id) null else a.id }, onClose = { open = null }) }
            }
            item { Spacer(Modifier.height(SwitcherReserve + 80.dp)) }
        }
    }
}

@Composable
private fun AddRowB(text: String, onClick: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.padding(horizontal = 24.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
            Text("+", style = Ty.serif(24.sp).copy(color = p.muted)); Spacer(Modifier.width(12.dp))
            Text(text, style = Ty.body().copy(color = p.muted, fontWeight = FontWeight.Medium))
        }
    }
}

@Composable
private fun MemberRowB(h: Household, m: Mem, expanded: Boolean, onToggle: () -> Unit, onClose: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.padding(horizontal = 24.dp).animateContentSize()) {
        if (!expanded) {
            Row(Modifier.fillMaxWidth().height(60.dp).clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
                Text(m.name, style = Ty.body().copy(fontSize = 17.sp, fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                Text("${h.accountsOf(m)} Accounts", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
            }
        } else {
            Column(Modifier.fillMaxWidth().background(p.tint).padding(horizontal = 16.dp, vertical = 8.dp)) {
                LedgerField("Name", m.name, { h.upsertMember(m.copy(name = it)) }, hint = "e.g. Amma")
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextAction("Move up") { h.moveMember(m, -1) }
                    TextAction("Move down") { h.moveMember(m, 1) }
                    Spacer(Modifier.weight(1f))
                    if (h.accountsOf(m) == 0 && h.members.size > 1) TextAction("Remove", owe = true) { h.members.remove(m); onClose() }
                    TextAction("Done", modifier = Modifier) { if (m.name.isBlank()) h.members.remove(m); onClose() }
                }
            }
        }
        Rule()
    }
}

@Composable
private fun AccountRowB(h: Household, a: Acc, expanded: Boolean, onToggle: () -> Unit, onClose: () -> Unit) {
    val p = LocalLP.current
    val archived = a.archivedFrom != null
    Column(Modifier.padding(horizontal = 24.dp).animateContentSize()) {
        if (!expanded) {
            Row(Modifier.fillMaxWidth().height(64.dp).clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.name.ifBlank { "Untitled" }, style = Ty.body().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = if (archived) p.muted else p.ink))
                    Spacer(Modifier.height(3.dp))
                    Text(h.type(a.typeId).name.uppercase(), style = Ty.caps().copy(fontSize = 10.sp))
                }
                Text(if (archived) "from ${monthShort(a.archivedFrom!!)}" else h.ownersLabel(a), style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
            }
        } else {
            Column(Modifier.fillMaxWidth().background(p.tint).padding(horizontal = 16.dp, vertical = 8.dp)) {
                LedgerField("Name", a.name, { h.upsert(a.copy(name = it)) }, hint = "e.g. ICICI savings")
                Spacer(Modifier.height(8.dp))
                Text("TYPE", style = Ty.caps()); Spacer(Modifier.height(8.dp))
                TypeChipsB(h, h.side(a), a.typeId) { h.upsert(a.copy(typeId = it)) }
                Spacer(Modifier.height(18.dp))
                Text("OWNED BY", style = Ty.caps()); Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    h.members.forEach { m ->
                        val on = m.id in a.owners
                        Chip(m.name, on) {
                            val ids = h.members.map { it.id }.filter { if (it == m.id) !on else it in a.owners }
                            if (ids.isNotEmpty()) h.upsert(a.copy(owners = equalShares(ids)))
                        }
                    }
                }
                if (a.owners.size == 2) SplitSliderB(h, a.owners) { h.upsert(a.copy(owners = it)) }
                else if (a.owners.size > 2) { Spacer(Modifier.height(8.dp)); OwnerShares(h, a.owners) { h.upsert(a.copy(owners = it)) } }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!archived) { TextAction("↑") { h.move(a, -1) }; TextAction("↓") { h.move(a, 1) } }
                    Spacer(Modifier.weight(1f))
                    if (archived) TextAction("Restore") { h.restore(a); onClose() }
                    else TextAction("Archive", owe = true) { h.archive(a); onClose() }
                    TextAction("Done") { if (a.name.isBlank()) h.accounts.remove(a); onClose() }
                }
                if (!archived) Text("Archive leaves it out from ${MONTHS[THIS_MONTH]} on; past Snapshots keep it.", style = Ty.body().copy(fontSize = 12.sp, color = p.muted))
                Spacer(Modifier.height(6.dp))
            }
        }
        Rule()
    }
}

/** Horizontally scrolling type chips for one side, plus "+ New type". */
@Composable
private fun TypeChipsB(h: Household, side: Side, selected: String, onPick: (String) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        h.types.filter { it.side == side }.sortedBy { it.id != selected }.forEach { t -> Chip(t.name, t.id == selected) { onPick(t.id) } }
        Chip("+ New type", false) { adding = true }
    }
    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val other = if (side == Side.Asset) Side.Liability else Side.Asset
        TextAction(if (side == Side.Asset) "Switch to Liability types" else "Switch to Asset types") { onPick(h.types.first { it.side == other }.id) }
    }
    if (adding) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LedgerField("New ${if (side == Side.Asset) "Asset" else "Liability"} type", name, { name = it }, Modifier.weight(1f), hint = "e.g. Chit fund")
            Spacer(Modifier.width(12.dp))
            TextAction("Add") { if (name.isNotBlank()) { val t = AType(newId("t"), name.trim(), side, false); h.types.add(t); onPick(t.id) }; adding = false; name = "" }
        }
    }
}

@Composable
private fun SplitSliderB(h: Household, owners: Map<String, Int>, onChange: (Map<String, Int>) -> Unit) {
    val p = LocalLP.current
    val ids = owners.keys.toList()
    val first = owners.getValue(ids[0])
    Column(Modifier.padding(top = 14.dp)) {
        Row {
            Text("${h.member(ids[0]).name} $first%", style = Ty.body().copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
            Text("${h.member(ids[1]).name} ${100 - first}%", style = Ty.body().copy(fontWeight = FontWeight.SemiBold))
        }
        Slider(
            value = first.toFloat(), onValueChange = { onChange(splitTwo(ids, snap5(it))) }, valueRange = 5f..95f, steps = 17,
            colors = SliderDefaults.colors(thumbColor = p.ink, activeTrackColor = p.ink, inactiveTrackColor = p.rule,
                activeTickColor = p.paper.copy(alpha = 0f), inactiveTickColor = p.paper.copy(alpha = 0f)),
        )
        Row {
            Text("Joint · counts in full for the Household", style = Ty.body().copy(fontSize = 12.sp, color = p.muted), modifier = Modifier.weight(1f))
            if (first != 50) Text("Equal", style = Ty.body().copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.clickable { onChange(splitTwo(ids, 50)) })
        }
    }
}

@Composable
private fun TypesBlockB(h: Household) {
    val p = LocalLP.current
    Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
        listOf(Side.Asset to "Assets", Side.Liability to "Liabilities").forEach { (side, label) ->
            Text(label.uppercase(), style = Ty.caps()); Spacer(Modifier.height(6.dp))
            Text(
                h.types.filter { it.side == side }.joinToString("  ·  ") { if (it.builtIn) it.name else "${it.name}*" },
                style = Ty.body().copy(fontSize = 14.sp, lineHeight = 22.sp),
            )
            Spacer(Modifier.height(14.dp))
        }
        Text("* custom — add new types while editing an Account.", style = Ty.body().copy(fontSize = 12.sp, color = p.muted))
    }
}

// ── In update ───────────────────────────────────────────────────────────────────

@Composable
private fun UpdateB(h: Household) {
    val p = LocalLP.current
    var undo by remember { mutableStateOf<Acc?>(null) }
    var adding by remember { mutableStateOf<Side?>(null) }
    Box(Modifier.fillMaxSize().background(p.paper)) {
        Column(Modifier.fillMaxSize()) {
            TopBar("Update ${MONTHS[THIS_MONTH]}", onBack = null)
            Text("Swipe an Account left to archive it.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted), modifier = Modifier.padding(horizontal = 24.dp))
            LazyColumn(Modifier.weight(1f).imePadding()) {
                listOf(Side.Asset to "Assets", Side.Liability to "Liabilities").forEach { (side, title) ->
                    item { SectionTitle(title) }
                    h.active(side).forEach { a -> item(key = a.id) { SwipeArchiveB(h, a) { undo = a; h.archive(a) } } }
                    item {
                        if (adding == side) InlineAddB(h, side) { adding = null }
                        else AddRowB(if (side == Side.Asset) "Add an Asset" else "Add a Liability") { adding = side }
                    }
                }
                item { Spacer(Modifier.height(SwitcherReserve + 150.dp)) }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            undo?.let { a ->
                LaunchedEffect(a) { kotlinx.coroutines.delay(5000); undo = null }
                Row(Modifier.padding(horizontal = 24.dp).fillMaxWidth().background(p.ink).padding(horizontal = 16.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${a.name} archived from ${monthShort(THIS_MONTH)}", style = Ty.body().copy(color = p.paper, fontSize = 14.sp), modifier = Modifier.weight(1f))
                    Text("Undo", style = Ty.body().copy(color = p.paper, fontWeight = FontWeight.Bold), modifier = Modifier.clickable { h.restore(a); undo = null })
                }
            }
            BottomAction("Save ${MONTHS[THIS_MONTH]}") {}
        }
    }
}

@Composable
private fun SwipeArchiveB(h: Household, a: Acc, onArchive: () -> Unit) {
    val p = LocalLP.current
    val state = rememberSwipeToDismissBoxState()
    LaunchedEffect(state.currentValue) { if (state.currentValue == SwipeToDismissBoxValue.EndToStart) onArchive() }
    SwipeToDismissBox(
        state = state, enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(Modifier.fillMaxSize().background(p.owe).padding(horizontal = 24.dp), contentAlignment = Alignment.CenterEnd) {
                Text("Archive from ${monthShort(THIS_MONTH)}", style = Ty.body().copy(color = p.paper, fontWeight = FontWeight.SemiBold))
            }
        },
    ) { UpdateRow(h, a) {} }
}

@Composable
private fun InlineAddB(h: Household, side: Side, onDone: () -> Unit) {
    val p = LocalLP.current
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(h.types.first { it.side == side }.id) }
    var owners by remember { mutableStateOf(mapOf(h.members.first().id to 100)) }
    Column(Modifier.padding(horizontal = 24.dp).fillMaxWidth().background(p.tint).padding(16.dp)) {
        Text("NEW ${if (side == Side.Asset) "ASSET" else "LIABILITY"} FROM ${MONTHS[THIS_MONTH].uppercase()}", style = Ty.caps())
        LedgerField("Name", name, { name = it }, hint = "e.g. Sukanya Samriddhi")
        TypeChipsB(h, side, type) { type = it }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            h.members.forEach { m ->
                val on = m.id in owners
                Chip(m.name, on) {
                    val ids = h.members.map { it.id }.filter { if (it == m.id) !on else it in owners }
                    if (ids.isNotEmpty()) owners = equalShares(ids)
                }
            }
        }
        if (owners.size == 2) SplitSliderB(h, owners) { owners = it }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InkButton("Cancel", Modifier.weight(1f), outlined = true, onClick = onDone)
            InkButton("Add", Modifier.weight(1f)) {
                if (name.isNotBlank()) h.accounts.add(Acc(newId("a"), name.trim(), type, owners, 0, isNew = true))
                onDone()
            }
        }
    }
}
