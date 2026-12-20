// PROTOTYPE — throwaway (branch prototype/settings). Variant B: Sheet mark.
// The top bar carries a small status mark + "Sheet"; tapping it opens a Sheet bottom
// sheet with the full status, details and any fix. Problems also show a thin ink strip
// under the top bar. Settings is a hub (like the management hub) with sub-pages.
package io.github.sarathm1.networth.prototype.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import io.github.sarathm1.networth.prototype.manage.TopBar
import io.github.sarathm1.networth.prototype.update.InkButton
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.Rule
import io.github.sarathm1.networth.prototype.update.Ty

private enum class PageB { Dash, Hub, Security, Sheet, Phone, About }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsB(sync: Sync, setSync: (Sync) -> Unit, prefs: Prefs) {
    val p = LocalLP.current
    var page by remember { mutableStateOf(PageB.Dash) }
    var sheet by remember { mutableStateOf(false) }
    BackHandler(page != PageB.Dash) { page = if (page == PageB.Hub) PageB.Dash else PageB.Hub }
    Box(Modifier.fillMaxSize().background(p.paper)) {
        when (page) {
            PageB.Dash -> Column(Modifier.fillMaxSize()) {
                Column(Modifier.statusBarsPadding()) {
                    Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 24.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("NetWorth", style = Ty.serif(24.sp), modifier = Modifier.weight(1f))
                        Row(Modifier.clickable { sheet = true }.height(48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusMark(sync); Spacer(Modifier.width(8.dp))
                            Text("Sheet", style = Ty.body().copy(fontSize = 14.sp, fontWeight = FontWeight.Medium))
                        }
                        Text("Settings", style = Ty.body().copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.clickable { page = PageB.Hub }.padding(horizontal = 12.dp, vertical = 14.dp))
                    }
                }
                notice(sync)?.let { n ->
                    Row(Modifier.fillMaxWidth().background(if (n.severe) p.ink else p.tint).clickable { sheet = true }.padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(n.title, style = Ty.body().copy(fontSize = 14.sp, color = if (n.severe) p.paper else p.ink, fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                        Text("Fix  ›", style = Ty.body().copy(fontSize = 14.sp, color = if (n.severe) p.paper else p.ink, fontWeight = FontWeight.Bold))
                    }
                }
                Column(Modifier.verticalScroll(rememberScrollState())) { MiniDash(); Spacer(Modifier.height(SwitcherReserve + 40.dp)) }
            }
            PageB.Hub -> Column(Modifier.fillMaxSize()) {
                TopBar("Settings", { page = PageB.Dash })
                Column(Modifier.padding(horizontal = 24.dp)) {
                    Rule(heavy = true)
                    HubRowB("Security", if (prefs.lock) "App lock on · ${prefs.autoLock} · screenshots ${if (prefs.screenshots) "allowed" else "blocked"}" else "App lock off") { page = PageB.Security }
                    HubRowB("Google Sheet", statusLine(sync)) { page = PageB.Sheet }
                    HubRowB("This phone", prefs.device) { page = PageB.Phone }
                    HubRowB("Household", "2 Members · 12 Accounts · 15 Account Types") {}
                    HubRowB("About", "Version 1.0 · privacy policy") { page = PageB.About }
                }
            }
            PageB.Security -> Column(Modifier.fillMaxSize()) {
                TopBar("Security", { page = PageB.Hub })
                Column(Modifier.padding(horizontal = 24.dp)) {
                    SettingRow("App lock", "Fingerprint or screen lock to open NetWorth") { LedgerSwitch(prefs.lock) { prefs.lock = it } }
                    if (prefs.lock) { Text("LOCK AFTER LEAVING THE APP", style = Ty.caps(), modifier = Modifier.padding(top = 14.dp)); AutoLockChips(prefs) }
                    SettingRow("Allow screenshots", "Off hides NetWorth from screenshots and screen sharing") { LedgerSwitch(prefs.screenshots) { prefs.screenshots = it } }
                }
            }
            PageB.Sheet -> Column(Modifier.fillMaxSize()) {
                TopBar("Google Sheet", { page = PageB.Hub })
                Column(Modifier.padding(horizontal = 24.dp)) { SheetDetails(sync, setSync) }
            }
            PageB.Phone -> Column(Modifier.fillMaxSize()) {
                TopBar("This phone", { page = PageB.Hub })
                Column(Modifier.padding(horizontal = 24.dp)) {
                    LedgerField("Device name", prefs.device, { prefs.device = it })
                    Text("Shown in the Sheet as the phone that last saved, and to any other phone that takes over.", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                }
            }
            PageB.About -> Column(Modifier.fillMaxSize()) {
                TopBar("About", { page = PageB.Hub })
                Column(Modifier.padding(horizontal = 24.dp)) { SettingRow("Version", "1.0 (1)"); SettingRow("Privacy policy", onClick = {}) { Text("↗", style = Ty.body()) } }
            }
        }
        if (sheet) ModalBottomSheet(
            onDismissRequest = { sheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp), containerColor = p.paper,
            dragHandle = { Box(Modifier.padding(top = 10.dp).width(36.dp).height(3.dp).background(p.rule)) },
        ) { Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding()) { SheetDetails(sync) { setSync(it); sheet = false }; Spacer(Modifier.height(16.dp)) } }
    }
}

@Composable
private fun SheetDetails(sync: Sync, setSync: (Sync) -> Unit) {
    val p = LocalLP.current
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusMark(sync, 12); Spacer(Modifier.width(12.dp))
        Text(when (sync) { Sync.Saved, Sync.Missing -> "Saved to Sheet"; Sync.Pending -> "Waiting to save"; else -> "Not saving" }, style = Ty.serif(30.sp))
    }
    Spacer(Modifier.height(6.dp))
    Text(statusLine(sync), style = Ty.body().copy(color = p.muted))
    notice(sync)?.let { n ->
        Spacer(Modifier.height(16.dp))
        Text(n.title, style = Ty.body().copy(fontWeight = FontWeight.SemiBold))
        Text(n.body, style = Ty.body().copy(fontSize = 14.sp, color = p.muted, lineHeight = 20.sp))
        Spacer(Modifier.height(12.dp))
        InkButton(n.primary, Modifier.fillMaxWidth()) { setSync(Sync.Saved) }
        n.secondary?.let { Spacer(Modifier.height(10.dp)); InkButton(it, Modifier.fillMaxWidth(), outlined = true) { setSync(Sync.Saved) } }
    }
    Spacer(Modifier.height(16.dp)); Rule(heavy = true)
    SettingRow("Sheet", "NetWorth · in your Drive")
    SettingRow("Last saved", "Today 3:41 pm from vivo X300 FE")
    SettingRow("Google account", ACCOUNT)
    SettingRow("Open Sheet in Drive", "View it, or share it with family", onClick = {}) { Text("↗", style = Ty.body().copy(fontSize = 18.sp, color = p.muted)) }
    Text("Disconnect Google account", style = Ty.body().copy(color = p.owe, fontWeight = FontWeight.SemiBold), modifier = Modifier.clickable { }.padding(vertical = 16.dp))
}

@Composable
private fun HubRowB(title: String, sub: String, onClick: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Ty.serif(24.sp))
                Text(sub, style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
            }
            Text("›", style = Ty.body().copy(fontSize = 24.sp, color = p.muted))
        }
        Rule()
    }
}
