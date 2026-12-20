// PROTOTYPE — throwaway (branch prototype/first-run). Variant B: One page.
// A single numbered setup page, like a form in a ledger. Every section is inline and
// everything except naming the phone is optional; Google can be skipped. New households
// can add Members and their first Accounts (with December values) right here.
// One "Open NetWorth" button at the bottom, with a running summary above it.
package io.github.sarathm1.networth.prototype.firstrun

import androidx.compose.foundation.background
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
import io.github.sarathm1.networth.prototype.manage.Chip
import io.github.sarathm1.networth.prototype.manage.LedgerField
import io.github.sarathm1.networth.prototype.manage.TextAction
import io.github.sarathm1.networth.prototype.settings.LedgerSwitch
import io.github.sarathm1.networth.prototype.update.InkButton
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.Rule
import io.github.sarathm1.networth.prototype.update.Ty

private enum class SheetPlan { Restore, Fresh }

@Composable
fun FirstRunB(s: Setup) {
    val p = LocalLP.current
    var ov by remember { mutableStateOf<Ov?>(null) }
    var searching by remember { mutableStateOf(false) }
    var candidate by remember { mutableStateOf<SheetInfo?>(null) }
    var plan by remember { mutableStateOf<SheetPlan?>(null) }
    var autoLock by remember { mutableStateOf("1 min") }
    var adding by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    if (done) { SetupResult(s); return }
    val restoring = plan == SheetPlan.Restore

    Box(Modifier.fillMaxSize().background(p.paper)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(28.dp))
                Text("SET UP · ABOUT A MINUTE", style = Ty.caps())
                Spacer(Modifier.height(6.dp))
                Text("NetWorth", style = Ty.serif(44.sp))
                Text("Fill in what you like now; all of it can be changed later.", style = Ty.body().copy(color = p.muted))

                Section(1, "App lock", if (s.lock) "On · $autoLock" else "Off") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Fingerprint or screen lock", style = Ty.body().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium))
                            Text("Also hides NetWorth in Recents and screenshots", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                        }
                        LedgerSwitch(s.lock) { on -> if (on) ov = Ov.Bio else s.lock = false }
                    }
                    if (s.lock) Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Immediately", "1 min", "5 min").forEach { o -> Chip(o, autoLock == o) { autoLock = o } }
                    }
                }

                Section(2, "Google Sheet", when { s.account == null -> "Optional"; restoring -> "Restore"; plan == SheetPlan.Fresh -> "New Sheet"; else -> "" }) {
                    when {
                        s.account == null -> {
                            Text("Copies every save to a Sheet in your Drive, so a new phone can restore. NetWorth sees only files it creates or you pick.", style = Ty.body())
                            Spacer(Modifier.height(14.dp))
                            InkButton("Connect Google account", Modifier.fillMaxWidth(), outlined = true) { ov = Ov.Google }
                            Text("Skip it and NetWorth works on this phone alone until you connect.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted), modifier = Modifier.padding(top = 10.dp))
                        }
                        searching -> Searching { searching = false; candidate = s.found(); plan = if (candidate != null) SheetPlan.Restore else SheetPlan.Fresh }
                        candidate != null -> {
                            SheetCard(candidate!!)
                            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Chip("Restore it", restoring) { plan = SheetPlan.Restore }
                                Chip("Start fresh", plan == SheetPlan.Fresh) { plan = SheetPlan.Fresh }
                            }
                            Text(
                                if (restoring) "Members, Accounts and every Snapshot come from this Sheet." else "A new, empty Sheet is made. This one stays in your Drive.",
                                style = Ty.body().copy(fontSize = 13.sp, color = p.muted), modifier = Modifier.padding(top = 8.dp),
                            )
                            TextAction("Use a different Sheet…") { ov = Ov.Picker }
                        }
                        else -> {
                            Text("${io.github.sarathm1.networth.prototype.settings.ACCOUNT} · no NetWorth Sheet yet. A new one called “NetWorth” will be made.", style = Ty.body())
                            TextAction("Use an existing Sheet…") { ov = Ov.Picker }
                        }
                    }
                }

                Section(3, "This phone", s.device) {
                    LedgerField("Name", s.device, { s.device = it })
                    Text("Only one phone edits at a time; another phone shows this name.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                }

                if (restoring) {
                    Section(4, "Household and Accounts", "From your Sheet") {
                        Text("${candidate!!.members} Members and ${candidate!!.accounts} Accounts with ${candidate!!.months} months of Snapshots will be restored.", style = Ty.body().copy(color = p.muted))
                    }
                } else {
                    Section(4, "Household", if (s.members.isEmpty()) "Optional" else "${s.members.size}") {
                        LedgerField("Your name", s.members.getOrElse(0) { "" }, { if (s.members.isEmpty()) s.members.add(it) else s.members[0] = it }, hint = "Arun")
                        s.members.drop(1).forEachIndexed { i, m -> LedgerField("Member ${i + 2}", m, { s.members[i + 1] = it }) }
                        TextAction("+ Add someone") { if (s.members.isEmpty()) s.members.add(""); s.members.add("") }
                    }
                    Section(5, "First Accounts", if (s.accounts.isEmpty()) "Optional" else "${s.accounts.size}") {
                        Text("Values go into December 2026. Add the rest in your first update.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                        Spacer(Modifier.height(8.dp))
                        if (s.accounts.isNotEmpty()) Rule()
                        s.accounts.forEach { AccountLine(it) }
                        if (adding) QuickAccount({ s.accounts.add(it) }) { adding = false }
                        else TextAction("+ Add an Account") { adding = true }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
            // Pinned footer
            Column(Modifier.fillMaxWidth().background(p.paper).navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = SwitcherReserve)) {
                Rule(heavy = true)
                Text(summary(s, plan), style = Ty.body().copy(fontSize = 13.sp, color = p.muted), modifier = Modifier.padding(vertical = 10.dp))
                InkButton("Open NetWorth", Modifier.fillMaxWidth()) {
                    if (restoring) s.restored = candidate
                    s.members.removeAll { it.isBlank() }
                    done = true
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        when (ov) {
            Ov.Bio -> BiometricSheet("Confirm it's you to turn on app lock", { ov = null; s.lock = true }) { ov = null }
            Ov.Google -> GoogleConnect({ s.account = it; ov = null; searching = true }) { ov = null }
            Ov.Picker -> PickerSheet({ candidate = it; plan = SheetPlan.Restore; ov = null }) { ov = null }
            null -> {}
        }
    }
}

private fun summary(s: Setup, plan: SheetPlan?): String {
    val lock = if (s.lock) "Lock on" else "Lock off"
    val sheet = when { s.account == null -> "this phone only"; plan == SheetPlan.Restore -> "restore Sheet"; else -> "new Sheet" }
    val rest = if (plan == SheetPlan.Restore) "" else " · ${s.members.count { it.isNotBlank() }} Members · ${s.accounts.size} Accounts"
    return "$lock · $sheet$rest"
}

@Composable
private fun Section(n: Int, title: String, aside: String, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalLP.current
    Column {
        Spacer(Modifier.height(32.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$n", style = Ty.serif(28.sp).copy(color = p.muted), modifier = Modifier.width(30.dp))
            Text(title, style = Ty.serif(24.sp), modifier = Modifier.weight(1f))
            Text(aside, style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
        }
        Spacer(Modifier.height(10.dp)); Rule(heavy = true); Spacer(Modifier.height(14.dp))
        content()
    }
}
