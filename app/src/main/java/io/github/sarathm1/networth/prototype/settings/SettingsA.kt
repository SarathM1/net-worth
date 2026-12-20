// PROTOTYPE — throwaway (branch prototype/settings). Variant A: Quiet line.
// Status is one muted line under net worth; problems add an inline notice block right
// below it (ruled, owe-coloured edge). Settings is a single grouped page.
package io.github.sarathm1.networth.prototype.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.SwitcherReserve
import io.github.sarathm1.networth.prototype.manage.LedgerField
import io.github.sarathm1.networth.prototype.manage.SectionTitle
import io.github.sarathm1.networth.prototype.manage.TopBar
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.Ty

@Composable
fun SettingsA(sync: Sync, setSync: (Sync) -> Unit, prefs: Prefs) {
    var inSettings by remember { mutableStateOf(false) }
    BackHandler(inSettings) { inSettings = false }
    Box(Modifier.fillMaxSize().background(LocalLP.current.paper)) {
        if (inSettings) SettingsPageA(sync, prefs) { inSettings = false }
        else Column(Modifier.fillMaxSize()) {
            TopBar("NetWorth", onBack = null, action = "Settings") { inSettings = true }
            Column(Modifier.verticalScroll(rememberScrollState())) {
                MiniDash(underNet = {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusMark(sync, 8); Spacer(Modifier.width(10.dp))
                        Text(statusLine(sync), style = Ty.body().copy(fontSize = 13.sp, color = LocalLP.current.muted))
                    }
                    notice(sync)?.let { n -> Spacer(Modifier.height(14.dp)); InlineNotice(n) { setSync(Sync.Saved) } }
                })
                Spacer(Modifier.height(SwitcherReserve + 40.dp))
            }
        }
    }
}

@Composable
fun InlineNotice(n: Notice, onAction: (String) -> Unit) {
    val p = LocalLP.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(p.tint)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(if (n.severe) p.owe else p.gain))
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)) {
            Text(n.title, style = Ty.body().copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp))
            Spacer(Modifier.height(4.dp))
            Text(n.body, style = Ty.body().copy(fontSize = 13.sp, color = p.muted, lineHeight = 18.sp))
            NoticeActions(n, onAction)
        }
    }
}

@Composable
private fun SettingsPageA(sync: Sync, prefs: Prefs, back: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.fillMaxSize()) {
        TopBar("Settings", back)
        Column(Modifier.verticalScroll(rememberScrollState())) {
            SectionTitle("Security")
            Column(Modifier.padding(horizontal = 24.dp)) {
                SettingRow("App lock", "Fingerprint or screen lock to open NetWorth") { LedgerSwitch(prefs.lock) { prefs.lock = it } }
                if (prefs.lock) {
                    Text("LOCK AFTER LEAVING THE APP", style = Ty.caps(), modifier = Modifier.padding(top = 14.dp))
                    AutoLockChips(prefs)
                }
                SettingRow("Allow screenshots", "Off hides NetWorth from screenshots and screen sharing") { LedgerSwitch(prefs.screenshots) { prefs.screenshots = it } }
            }
            SectionTitle("Google Sheet")
            Column(Modifier.padding(horizontal = 24.dp)) {
                SettingRow("NetWorth", statusLine(sync)) { StatusMark(sync) }
                SettingRow("Open Sheet in Drive", "View it, or share it with family", onClick = {}) { Text("↗", style = Ty.body().copy(fontSize = 18.sp, color = p.muted)) }
                SettingRow("Google account", ACCOUNT)
                Text("Disconnect Google account", style = Ty.body().copy(color = p.owe, fontWeight = FontWeight.SemiBold), modifier = Modifier.clickable { }.padding(vertical = 16.dp))
            }
            SectionTitle("This phone")
            Column(Modifier.padding(horizontal = 24.dp)) {
                LedgerField("Device name", prefs.device, { prefs.device = it })
                Text("Shown in the Sheet as the phone that last saved.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
            }
            SectionTitle("Household")
            Column(Modifier.padding(horizontal = 24.dp)) {
                SettingRow("Members, Accounts, Account Types", "2 Members · 12 Accounts", onClick = {}) { Text("›", style = Ty.body().copy(fontSize = 22.sp, color = p.muted)) }
            }
            SectionTitle("About")
            Column(Modifier.padding(horizontal = 24.dp)) {
                SettingRow("Version", "1.0 (1)")
                SettingRow("Privacy policy", onClick = {}) { Text("↗", style = Ty.body().copy(fontSize = 18.sp, color = p.muted)) }
            }
            Spacer(Modifier.height(SwitcherReserve + 40.dp))
        }
    }
}
