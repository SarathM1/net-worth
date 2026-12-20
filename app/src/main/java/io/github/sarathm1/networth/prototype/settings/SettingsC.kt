// PROTOTYPE — throwaway (branch prototype/settings). Variant C: Stamp.
// Status is a ledger "stamp" at the foot of the dashboard. Fixable problems pin an ink
// strip to the bottom of the screen. "Another phone took over" is a full-screen takeover
// (with a read-only escape). Settings is one editorial page with numbered sections.
package io.github.sarathm1.networth.prototype.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.SwitcherReserve
import io.github.sarathm1.networth.prototype.manage.LedgerField
import io.github.sarathm1.networth.prototype.manage.TopBar
import io.github.sarathm1.networth.prototype.update.InkButton
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.Rule
import io.github.sarathm1.networth.prototype.update.Ty

@Composable
fun SettingsC(sync: Sync, setSync: (Sync) -> Unit, prefs: Prefs) {
    val p = LocalLP.current
    var inSettings by remember { mutableStateOf(false) }
    var readOnly by remember(sync) { mutableStateOf(false) }
    BackHandler(inSettings) { inSettings = false }
    Box(Modifier.fillMaxSize().background(p.paper)) {
        when {
            inSettings -> SettingsPageC(sync, prefs) { inSettings = false }
            sync == Sync.Stale && !readOnly -> TakeoverC(setSync) { readOnly = true }
            else -> {
                Column(Modifier.fillMaxSize()) {
                    TopBar("NetWorth", onBack = null, action = "Settings") { inSettings = true }
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        MiniDash(bottom = { Spacer(Modifier.height(28.dp)); StampC(sync, prefs) })
                        Spacer(Modifier.height(SwitcherReserve + 120.dp))
                    }
                }
                val n = notice(sync)
                if (n != null) Row(
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = SwitcherReserve + 8.dp)
                        .fillMaxWidth().background(if (n.severe) p.ink else p.tint).padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val fg = if (n.severe) p.paper else p.ink
                    Text(if (sync == Sync.Stale) "Read-only · another phone took over" else n.title, style = Ty.body().copy(fontSize = 14.sp, color = fg), modifier = Modifier.weight(1f))
                    Text(if (sync == Sync.Stale) "Resolve" else n.primary, style = Ty.body().copy(fontSize = 14.sp, color = fg, fontWeight = FontWeight.Bold),
                        modifier = Modifier.clickable { if (sync == Sync.Stale) readOnly = false else setSync(Sync.Saved) }.padding(8.dp))
                }
            }
        }
    }
}

@Composable
private fun StampC(sync: Sync, prefs: Prefs) {
    val p = LocalLP.current
    val c = if (sync == Sync.Saved || sync == Sync.Missing) p.gain else if (sync == Sync.Pending) p.muted else p.owe
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.border(1.5.dp, c).padding(horizontal = 18.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(when (sync) { Sync.Saved, Sync.Missing -> "SAVED TO SHEET"; Sync.Pending -> "WAITING TO SAVE"; else -> "NOT SAVING TO SHEET" }, style = Ty.caps().copy(color = c, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.height(2.dp))
            Text(if (sync == Sync.Pending) "will retry when online" else "20 Dec 2026 · 3:41 pm · ${prefs.device}", style = Ty.body().copy(fontSize = 12.sp, color = c), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun TakeoverC(setSync: (Sync) -> Unit, onReadOnly: () -> Unit) {
    val p = LocalLP.current
    val n = notice(Sync.Stale)!!
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = SwitcherReserve + 8.dp)) {
        Text("THIS PHONE HAS STOPPED SAVING", style = Ty.caps().copy(color = p.owe))
        Spacer(Modifier.height(10.dp))
        Text("Another phone took over your Sheet", style = Ty.serif(38.sp))
        Spacer(Modifier.height(16.dp))
        Text("Pixel 9 saved to \"NetWorth\" on 14 Dec. To avoid overwriting its changes, this phone stopped saving.", style = Ty.body().copy(fontSize = 16.sp, lineHeight = 23.sp))
        Spacer(Modifier.height(28.dp)); Rule(heavy = true)
        ChoiceC("Use the Sheet's data", "Replaces this phone's data with the Sheet, and makes this phone the one that saves.", n.primary) { setSync(Sync.Saved) }
        ChoiceC("Keep this phone's data", "Overwrites the Sheet, including whatever Pixel 9 saved. Sheets' version history keeps the old copy.", "Overwrite Sheet", outlined = true) { setSync(Sync.Saved) }
        Spacer(Modifier.weight(1f))
        Text("Just look for now (read-only)", style = Ty.body().copy(fontWeight = FontWeight.SemiBold, color = p.muted), modifier = Modifier.clickable(onClick = onReadOnly).padding(vertical = 14.dp))
    }
}

@Composable
private fun ChoiceC(title: String, body: String, action: String, outlined: Boolean = false, onClick: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.padding(vertical = 18.dp)) {
        Text(title, style = Ty.serif(22.sp))
        Spacer(Modifier.height(4.dp))
        Text(body, style = Ty.body().copy(fontSize = 14.sp, color = p.muted, lineHeight = 20.sp))
        Spacer(Modifier.height(12.dp))
        InkButton(action, Modifier.fillMaxWidth(), outlined = outlined, onClick = onClick)
    }
    Rule()
}

@Composable
private fun SettingsPageC(sync: Sync, prefs: Prefs, back: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Settings", back)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            NumberedC("01", "Keeping it private", "NetWorth locks itself and stays out of screenshots unless you say otherwise.") {
                SettingRow("Lock with fingerprint or screen lock") { LedgerSwitch(prefs.lock) { prefs.lock = it } }
                if (prefs.lock) { Text("AFTER LEAVING THE APP", style = Ty.caps(), modifier = Modifier.padding(top = 14.dp)); AutoLockChips(prefs) }
                SettingRow("Allow screenshots") { LedgerSwitch(prefs.screenshots) { prefs.screenshots = it } }
            }
            NumberedC("02", "Your Google Sheet", "Everything you record is copied to \"NetWorth\" in $ACCOUNT's Drive. ${statusLine(sync)}.") {
                SettingRow("Open Sheet in Drive", "View it, or share it with family", onClick = {}) { Text("↗", style = Ty.body().copy(fontSize = 18.sp, color = p.muted)) }
                Text("Disconnect Google account", style = Ty.body().copy(color = p.owe, fontWeight = FontWeight.SemiBold), modifier = Modifier.clickable { }.padding(vertical = 16.dp))
            }
            NumberedC("03", "This phone", "The name other phones and the Sheet see when this phone saves.") {
                LedgerField("Device name", prefs.device, { prefs.device = it })
            }
            NumberedC("04", "Household", "2 Members, 12 Accounts and 15 Account Types.") {
                SettingRow("Manage the Household", onClick = {}) { Text("›", style = Ty.body().copy(fontSize = 22.sp, color = p.muted)) }
            }
            NumberedC("05", "About", "Version 1.0 · open source.") {
                SettingRow("Privacy policy", onClick = {}) { Text("↗", style = Ty.body().copy(fontSize = 18.sp, color = p.muted)) }
            }
            Spacer(Modifier.height(SwitcherReserve + 40.dp))
        }
    }
}

@Composable
private fun NumberedC(n: String, title: String, body: String, content: @Composable () -> Unit) {
    val p = LocalLP.current
    Spacer(Modifier.height(32.dp))
    Row(verticalAlignment = Alignment.Top) {
        Text(n, style = Ty.serif(28.sp).copy(color = p.muted), modifier = Modifier.width(52.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Ty.serif(26.sp))
            Spacer(Modifier.height(6.dp))
            Text(body, style = Ty.body().copy(fontSize = 14.sp, color = p.muted, lineHeight = 20.sp))
        }
    }
    Spacer(Modifier.height(12.dp)); Rule(heavy = true)
    content()
}
