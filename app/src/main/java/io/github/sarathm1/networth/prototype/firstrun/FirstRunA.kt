// PROTOTYPE — throwaway (branch prototype/first-run). Variant A: Steps.
// A paged wizard: one question per screen with a step count. Lock → Google (required) →
// your Sheet (restore / start fresh / pick) → name this phone → household (new only).
// Accounts are not part of setup: the empty dashboard sends you to the first update.
package io.github.sarathm1.networth.prototype.firstrun

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.SwitcherReserve
import io.github.sarathm1.networth.prototype.manage.LedgerField
import io.github.sarathm1.networth.prototype.manage.TextAction
import io.github.sarathm1.networth.prototype.update.InkButton
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.Rule
import io.github.sarathm1.networth.prototype.update.Ty

private enum class StepA { Welcome, Lock, Google, Search, Sheet, Phone, Household, Done }

@Composable
fun FirstRunA(s: Setup) {
    val p = LocalLP.current
    var step by rememberSaveable { mutableStateOf(StepA.Welcome) }
    var ov by remember { mutableStateOf<Ov?>(null) }
    var candidate by remember { mutableStateOf<SheetInfo?>(null) }
    var fresh by remember { mutableStateOf(false) }

    if (step == StepA.Done) { SetupResult(s); return }
    BackHandler(step != StepA.Welcome) {
        step = when (step) {
            StepA.Lock -> StepA.Welcome; StepA.Google, StepA.Search -> StepA.Lock; StepA.Sheet -> StepA.Google
            StepA.Phone -> StepA.Sheet; else -> StepA.Phone
        }
    }
    val total = if (fresh) 5 else 4
    val n = when (step) { StepA.Lock -> 1; StepA.Google, StepA.Search -> 2; StepA.Sheet -> 3; StepA.Phone -> 4; StepA.Household -> 5; else -> 0 }

    Box(Modifier.fillMaxSize().background(p.paper)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = SwitcherReserve)) {
            if (n > 0) {
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(total) { i -> Box(Modifier.weight(1f).height(3.dp).background(if (i < n) p.ink else p.rule)) }
                }
                Spacer(Modifier.height(10.dp))
                Text("STEP $n OF $total", style = Ty.caps())
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(if (n > 0) 36.dp else 120.dp))
                when (step) {
                    StepA.Welcome -> {
                        Text("NetWorth", style = Ty.serif(56.sp))
                        Spacer(Modifier.height(12.dp))
                        Text("Your household's net worth,\none month at a time.", style = Ty.body().copy(fontSize = 19.sp, lineHeight = 27.sp))
                        Spacer(Modifier.height(32.dp)); Rule(heavy = true); Spacer(Modifier.height(14.dp))
                        Text("Kept on this phone, with a copy in a Google Sheet you own. Setup takes four steps.", style = Ty.body().copy(color = p.muted))
                    }
                    StepA.Lock -> Head("Lock the app", "Your fingerprint or screen lock opens NetWorth. It locks again after a minute away, and is hidden in Recents and screenshots.") {
                        Notes("Change the delay or turn it off any time in Settings → Security.")
                    }
                    StepA.Google -> Head("Keep a copy in Google Drive", "Every save is copied to a Google Sheet in your Drive, so a new phone can pick up where this one left off.") {
                        Notes("NetWorth only sees files it creates or that you pick. Nothing else in your Drive.")
                    }
                    StepA.Search -> Head("Connected", ACCOUNT_LINE) { Searching { candidate = s.found(); step = StepA.Sheet } }
                    StepA.Sheet -> if (candidate != null) Head("Found your NetWorth Sheet", "Restore it to carry on with your history on this phone.") {
                        SheetCard(candidate!!)
                        Spacer(Modifier.height(14.dp))
                        Notes("Start fresh makes a new, empty Sheet. The old one stays in your Drive.")
                    } else Head("No NetWorth Sheet yet", "We'll create one called “NetWorth” in your Drive.") {
                        Notes("Moving from another app, or have a NetWorth Sheet that isn't showing? Pick it instead.")
                    }
                    StepA.Phone -> Head("Name this phone", "Only one phone edits NetWorth at a time. If you switch phones, the other one shows this name.") {
                        LedgerField("This phone", s.device, { s.device = it })
                    }
                    StepA.Household -> Head("Who's in the household?", "Add each person whose money you track. Accounts come next, in your first update.") {
                        LedgerField("Your name", s.members.getOrElse(0) { "" }, { if (s.members.isEmpty()) s.members.add(it) else s.members[0] = it }, hint = "Arun")
                        s.members.drop(1).forEachIndexed { i, m -> LedgerField("Member ${i + 2}", m, { s.members[i + 1] = it }) }
                        TextAction("+ Add someone") { if (s.members.isEmpty()) s.members.add(""); s.members.add("") }
                    }
                    StepA.Done -> {}
                }
            }
            // Bottom actions
            when (step) {
                StepA.Welcome -> InkButton("Get started", Modifier.fillMaxWidth()) { step = StepA.Lock }
                StepA.Lock -> Actions("Turn on lock", "Not now", { ov = Ov.Bio }) { s.lock = false; step = StepA.Google }
                StepA.Google -> InkButton("Connect Google account", Modifier.fillMaxWidth()) { ov = Ov.Google }
                StepA.Search -> {}
                StepA.Sheet -> if (candidate != null) {
                    Actions("Restore from this Sheet", "Start fresh", { s.restored = candidate; fresh = false; step = StepA.Phone }) { fresh = true; step = StepA.Phone }
                    Center("Use a different Sheet…") { ov = Ov.Picker }
                } else {
                    InkButton("Create a new Sheet", Modifier.fillMaxWidth()) { fresh = true; step = StepA.Phone }
                    Center("Use an existing Sheet…") { ov = Ov.Picker }
                }
                StepA.Phone -> InkButton(if (fresh) "Continue" else "Finish", Modifier.fillMaxWidth()) { step = if (fresh) StepA.Household else StepA.Done }
                StepA.Household -> InkButton("Finish", Modifier.fillMaxWidth()) {
                    s.members.removeAll { it.isBlank() }; step = StepA.Done
                }
                StepA.Done -> {}
            }
            Spacer(Modifier.height(16.dp))
        }
        when (ov) {
            Ov.Bio -> BiometricSheet("Confirm it's you to turn on app lock", { ov = null; s.lock = true; step = StepA.Google }) { ov = null }
            Ov.Google -> GoogleConnect({ s.account = it; ov = null; step = StepA.Search }) { ov = null }
            Ov.Picker -> PickerSheet({ candidate = it; ov = null }) { ov = null }
            null -> {}
        }
    }
}

private val ACCOUNT_LINE = io.github.sarathm1.networth.prototype.settings.ACCOUNT

@Composable
private fun Head(title: String, body: String, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalLP.current
    Column {
        Text(title, style = Ty.serif(32.sp))
        Spacer(Modifier.height(14.dp))
        Text(body, style = Ty.body().copy(fontSize = 17.sp, lineHeight = 25.sp))
        Spacer(Modifier.height(28.dp))
        content()
    }
}

@Composable
private fun Notes(text: String) {
    val p = LocalLP.current
    Rule(); Text(text, style = Ty.body().copy(fontSize = 14.sp, color = p.muted), modifier = Modifier.padding(vertical = 12.dp))
}

@Composable
private fun Actions(primary: String, secondary: String, onPrimary: () -> Unit, onSecondary: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        InkButton(primary, Modifier.fillMaxWidth(), onClick = onPrimary)
        InkButton(secondary, Modifier.fillMaxWidth(), outlined = true, onClick = onSecondary)
    }
}

@Composable
private fun Center(text: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, style = Ty.body().copy(fontWeight = FontWeight.SemiBold))
    }
}
