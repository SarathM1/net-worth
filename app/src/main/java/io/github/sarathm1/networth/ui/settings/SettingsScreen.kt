package io.github.sarathm1.networth.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sarathm1.networth.networthApp
import io.github.sarathm1.networth.security.AutoLock
import io.github.sarathm1.networth.security.SecuritySettings
import io.github.sarathm1.networth.ui.components.Chevron
import io.github.sarathm1.networth.ui.components.LedgerField
import io.github.sarathm1.networth.ui.components.LedgerRow
import io.github.sarathm1.networth.ui.components.LedgerTopBar
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.PageMargin
import io.github.sarathm1.networth.ui.components.Rule
import io.github.sarathm1.networth.ui.components.SectionHeading
import io.github.sarathm1.networth.ui.household.countOf
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val PRIVACY = "https://sarathm1.github.io/net-worth/privacy.html"

/** One grouped page: security, the Sheet, this phone, the Household, and about. [readOnly] hides what changes data. */
@Composable
fun SettingsScreen(onBack: () -> Unit, onHousehold: () -> Unit, readOnly: Boolean) {
    val app = LocalContext.current.networthApp
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val security by app.security.collectAsStateWithLifecycle()
    val household by app.ledger.export.collectAsStateWithLifecycle(null)

    Column(Modifier.fillMaxSize()) {
        LedgerTopBar("Settings", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = PageMargin)) {
            security?.let { s ->
                fun save(change: SecuritySettings) = scope.launch { app.securityStore.save(change) }
                SectionHeading("Security")
                SwitchRow("App lock", "Fingerprint or screen lock to open NetWorth", s.appLock) { save(s.copy(appLock = it)) }
                if (s.appLock) {
                    Text("LOCK AFTER LEAVING THE APP", style = LedgerType.caps(), modifier = Modifier.padding(top = 14.dp))
                    Row(Modifier.padding(top = 10.dp, bottom = 16.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AutoLock.entries.forEach { choice -> Chip(choice.label, s.autoLock == choice) { save(s.copy(autoLock = choice)) } }
                    }
                    Rule()
                }
                SwitchRow("Allow screenshots", "Off hides NetWorth from screenshots and screen sharing", s.allowScreenshots) { save(s.copy(allowScreenshots = it)) }
            }

            SheetSection()

            SectionHeading("This phone")
            DeviceName()

            if (!readOnly) {
                SectionHeading("Household")
                LedgerRow(onHousehold, trailing = { Chevron() }) {
                    Text("Members, Accounts and Account Types", style = MaterialTheme.typography.bodyLarge)
                    household?.let { h -> Note("${countOf(h.members.size, "Member")} · ${countOf(h.accounts.count { it.archivedFrom == null }, "Account")}") }
                }
            }

            SectionHeading("About")
            LedgerRow { Text("Version", style = MaterialTheme.typography.bodyLarge); Note(context.version()) }
            LedgerRow({ context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY))) }, trailing = { Arrow() }) {
                Text("Privacy policy", style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

private val AutoLock.label get() = when (this) {
    AutoLock.Immediately -> "Immediately"
    AutoLock.OneMinute -> "1 min"
    AutoLock.FiveMinutes -> "5 min"
}

private fun Context.version(): String {
    val info = packageManager.getPackageInfo(packageName, 0)
    return "${info.versionName} (${info.longVersionCode})"
}

/** The name the Sheet shows for this phone; blank goes back to Android's own name. */
@Composable
private fun DeviceName() {
    val app = LocalContext.current.networthApp
    val saved by app.mirrorStore.deviceName.collectAsStateWithLifecycle(null)
    var typed by remember { mutableStateOf<String?>(null) }
    // Saved once typing pauses, so the Sheet isn't rewritten for every letter.
    LaunchedEffect(typed) { typed?.let { delay(1_500); app.mirror.renameDevice(it) } }
    LedgerField("Device name", typed ?: saved ?: app.deviceName(), { typed = it })
    Note("Shown in the Sheet as the phone that last saved.", Modifier.padding(top = 6.dp))
}

@Composable
private fun SwitchRow(title: String, body: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalLedgerColors.current
    Column(Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange)) {
        Row(Modifier.heightIn(min = 64.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 16.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Note(body)
            }
            Switch(
                on, onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = p.ink, checkedThumbColor = p.paper, uncheckedTrackColor = p.paper,
                    uncheckedThumbColor = p.muted, uncheckedBorderColor = p.ink,
                ),
            )
        }
        Rule()
    }
}

@Composable
private fun Chip(label: String, chosen: Boolean, onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    Box(
        Modifier.heightIn(min = 48.dp).then(if (chosen) Modifier.background(p.ink) else Modifier.border(1.dp, p.rule))
            .selectable(chosen, role = Role.RadioButton, onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = MaterialTheme.typography.labelLarge, color = if (chosen) p.paper else p.ink) }
}

@Composable
fun Arrow() = Text("↗", style = MaterialTheme.typography.titleMedium, color = LocalLedgerColors.current.muted, modifier = Modifier.padding(start = 12.dp))
