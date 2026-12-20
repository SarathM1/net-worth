// PROTOTYPE — throwaway (branch prototype/first-run). Variant C: Straight in.
// Two doors and nothing else. "Start a new household" asks only your name and lands on the
// dashboard (lock already on, data on this phone only) with a "Finish setting up"
// checklist: connect Google, add Accounts, add people, name the phone. "I've used NetWorth
// before" goes straight to Google → your Sheet → restore, naming the phone inline.
package io.github.sarathm1.networth.prototype.firstrun

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.SwitcherReserve
import io.github.sarathm1.networth.prototype.manage.LedgerField
import io.github.sarathm1.networth.prototype.manage.TextAction
import io.github.sarathm1.networth.prototype.settings.ACCOUNT
import io.github.sarathm1.networth.prototype.update.InkButton
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.Rule
import io.github.sarathm1.networth.prototype.update.Ty

private enum class ScreenC { Doors, Name, RestoreSearch, RestoreFound, Dash }
private enum class Task { Google, Accounts, People, Phone }

@Composable
fun FirstRunC(s: Setup) {
    val p = LocalLP.current
    var screen by remember { mutableStateOf(ScreenC.Doors) }
    var ov by remember { mutableStateOf<Ov?>(null) }
    var candidate by remember { mutableStateOf<SheetInfo?>(null) }
    var fromDash by remember { mutableStateOf(false) }
    BackHandler(screen == ScreenC.Name || screen == ScreenC.RestoreFound) { screen = ScreenC.Doors }

    Box(Modifier.fillMaxSize().background(p.paper)) {
        when (screen) {
            ScreenC.Doors -> Doors(
                onNew = { screen = ScreenC.Name },
                onRestore = { fromDash = false; ov = Ov.Google },
            )
            ScreenC.Name -> Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = SwitcherReserve)) {
                Spacer(Modifier.height(120.dp))
                Text("What should we\ncall you?", style = Ty.serif(36.sp))
                Spacer(Modifier.height(20.dp))
                LedgerField("Your name", s.members.getOrElse(0) { "" }, { if (s.members.isEmpty()) s.members.add(it) else s.members[0] = it }, hint = "Arun")
                Text("You're the first Member of the household. Add others later.", style = Ty.body().copy(fontSize = 14.sp, color = p.muted))
                Spacer(Modifier.weight(1f))
                InkButton("Continue", Modifier.fillMaxWidth()) { s.members.removeAll { it.isBlank() }; screen = ScreenC.Dash }
                Spacer(Modifier.height(16.dp))
            }
            ScreenC.RestoreSearch, ScreenC.RestoreFound -> RestorePage(
                s, searching = screen == ScreenC.RestoreSearch, candidate = candidate,
                onSearched = { candidate = s.found(); screen = ScreenC.RestoreFound },
                onRestore = { s.restored = candidate; screen = ScreenC.Dash },
                onPick = { ov = Ov.Picker },
                onNew = { screen = ScreenC.Name },
            )
            ScreenC.Dash -> SetupResult(s) { if (s.restored == null) Checklist(s, onConnect = { fromDash = true; ov = Ov.Google }, candidate = if (fromDash) candidate else null, onCandidate = { candidate = it }) }
        }
        when (ov) {
            Ov.Google -> GoogleConnect({
                s.account = it; ov = null
                if (fromDash) candidate = s.found() else screen = ScreenC.RestoreSearch
            }) { ov = null }
            Ov.Picker -> PickerSheet({ candidate = it; ov = null }) { ov = null }
            Ov.Bio, null -> {}
        }
    }
}

@Composable
private fun Doors(onNew: () -> Unit, onRestore: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = SwitcherReserve)) {
        Spacer(Modifier.height(96.dp))
        Text("NetWorth", style = Ty.serif(60.sp))
        Spacer(Modifier.height(10.dp))
        Text("Your household's net worth, one month at a time.", style = Ty.body().copy(fontSize = 18.sp, lineHeight = 26.sp))
        Spacer(Modifier.weight(1f))
        Rule(heavy = true)
        Door("Start a new household", "Begin on this phone. Connect Google Sheets whenever you like.", onNew)
        Door("I've used NetWorth before", "Restore your history from your Google Sheet.", onRestore)
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(p.gain))
            Spacer(Modifier.width(10.dp))
            Text("App lock is on · fingerprint or screen lock. Change it in Settings.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun Door(title: String, sub: String, onClick: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Ty.serif(26.sp))
                Spacer(Modifier.height(4.dp))
                Text(sub, style = Ty.body().copy(fontSize = 14.sp, color = p.muted))
            }
            Text("→", style = Ty.body().copy(fontSize = 24.sp))
        }
        Rule()
    }
}

@Composable
private fun RestorePage(
    s: Setup, searching: Boolean, candidate: SheetInfo?,
    onSearched: () -> Unit, onRestore: () -> Unit, onPick: () -> Unit, onNew: () -> Unit,
) {
    val p = LocalLP.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = SwitcherReserve)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(72.dp))
            when {
                searching -> { Text("Welcome back", style = Ty.serif(40.sp)); Spacer(Modifier.height(28.dp)); Searching(onSearched) }
                candidate != null -> {
                    Text("Welcome back", style = Ty.serif(40.sp))
                    Spacer(Modifier.height(24.dp))
                    SheetCard(candidate)
                    Spacer(Modifier.height(24.dp))
                    Text("THIS PHONE WILL BE CALLED", style = Ty.caps())
                    LedgerField("", s.device, { s.device = it })
                    Text("It becomes the phone that edits. ${candidate.savedBy} will see it took over.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                    TextAction("Use a different Sheet…", onClick = onPick)
                }
                else -> {
                    Text("No NetWorth Sheet\nin this account", style = Ty.serif(36.sp))
                    Spacer(Modifier.height(14.dp))
                    Text("$ACCOUNT has no Sheet made by NetWorth. If you moved from another app or made it elsewhere, pick it.", style = Ty.body().copy(fontSize = 16.sp, lineHeight = 24.sp))
                    Spacer(Modifier.height(20.dp)); Rule()
                    TextAction("Use an existing Sheet…", onClick = onPick); Rule()
                    TextAction("Start a new household instead", onClick = onNew); Rule()
                }
            }
        }
        if (!searching && candidate != null) InkButton("Restore", Modifier.fillMaxWidth(), onClick = onRestore)
        Spacer(Modifier.height(16.dp))
    }
}

/** The dashboard's "Finish setting up" block for a new household. */
@Composable
private fun Checklist(s: Setup, onConnect: () -> Unit, candidate: SheetInfo?, onCandidate: (SheetInfo?) -> Unit) {
    val p = LocalLP.current
    var hidden by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<Task?>(null) }
    var sheetDecided by remember { mutableStateOf(false) }
    var phoneDone by remember { mutableStateOf(true) }
    if (hidden) return
    val doneG = s.account != null && (candidate == null || sheetDecided)
    val done = mapOf(Task.Google to doneG, Task.Accounts to s.accounts.isNotEmpty(), Task.People to (s.members.size > 1), Task.Phone to phoneDone).filterKeys { it != Task.Phone }
    Spacer(Modifier.height(20.dp))
    Column(Modifier.fillMaxWidth().border(1.dp, p.rule).padding(16.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Finish setting up", style = Ty.serif(22.sp), modifier = Modifier.weight(1f))
            Text("${done.values.count { it }} of 3", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
        }
        Spacer(Modifier.height(8.dp)); Rule(heavy = true)
        Item(done.getValue(Task.Google), "Connect a Google Sheet", if (doneG) "Saved to “NetWorth” in $ACCOUNT" else "Until then, everything stays on this phone only", open == Task.Google) { if (s.account == null) onConnect() else open = Task.Google }
        if (s.account != null && candidate != null && !sheetDecided) {
            Text("Your Drive already has a NetWorth Sheet (last saved by ${candidate.savedBy}, ${candidate.savedOn}).", style = Ty.body().copy(fontSize = 14.sp), modifier = Modifier.padding(top = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                TextAction("Restore it") { s.restored = candidate; sheetDecided = true }
                TextAction("Keep this phone's") { onCandidate(null); sheetDecided = true }
            }
            Text("Restore replaces what's on this phone. Keep makes a new Sheet; the old one stays in Drive.", style = Ty.body().copy(fontSize = 12.sp, color = p.muted))
            Rule()
        }
        Item(done.getValue(Task.Accounts), "Add your Accounts", if (s.accounts.isEmpty()) "With their December 2026 values" else "${s.accounts.size} added", open == Task.Accounts) { open = if (open == Task.Accounts) null else Task.Accounts }
        if (open == Task.Accounts) { QuickAccount({ s.accounts.add(it) }) { open = null }; Rule() }
        Item(done.getValue(Task.People), "Add someone to the household", if (s.members.size > 1) s.members.drop(1).joinToString() else "Optional", open == Task.People) { open = if (open == Task.People) null else Task.People }
        if (open == Task.People) {
            var name by remember { mutableStateOf("") }
            LedgerField("Name", name, { name = it }, hint = "Meera")
            TextAction("Add") { if (name.isNotBlank()) { s.members.add(name.trim()); name = ""; open = null } }
            Rule()
        }
        Item(true, "This phone is called", "${s.device} · tap to rename", open == Task.Phone) { open = if (open == Task.Phone) null else Task.Phone }
        if (open == Task.Phone) { LedgerField("This phone", s.device, { s.device = it }); TextAction("Done") { phoneDone = true; open = null }; Rule() }
        TextAction("Hide this") { hidden = true }
    }
}

@Composable
private fun Item(done: Boolean, title: String, sub: String, open: Boolean, onClick: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).then(if (done) Modifier.background(p.ink) else Modifier.border(1.5.dp, p.muted)), contentAlignment = Alignment.Center) {
                if (done) Text("✓", style = Ty.body().copy(fontSize = 13.sp, color = p.paper))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = Ty.body().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = if (done) p.muted else p.ink))
                Text(sub, style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
            }
            if (!done) Text(if (open) "−" else "›", style = Ty.body().copy(fontSize = 20.sp, color = p.muted))
        }
        Rule()
    }
}
