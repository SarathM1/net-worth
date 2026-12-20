package io.github.sarathm1.networth.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.sarathm1.networth.ui.theme.LedgerTheme
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors

/** Top-level destinations. The Dashboard is home; the rest open on top of it. */
enum class Destination(val title: String) { Dashboard("NetWorth"), Update("Update"), Household("Household"), Settings("Settings") }

/**
 * The app shell: a small saveable back stack with system back support. Each destination is a
 * placeholder until its ticket builds it.
 */
@Composable
fun AppShell() {
    val stack = rememberSaveable(saver = listSaver({ it.map(Destination::name) }, { mutableStateListOf(*it.map(Destination::valueOf).toTypedArray()) })) {
        mutableStateListOf(Destination.Dashboard)
    }
    val current = stack.last()
    BackHandler(stack.size > 1) { stack.removeAt(stack.lastIndex) }
    val open: (Destination) -> Unit = { if (it != current) stack.add(it) }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    Column(Modifier.fillMaxSize().background(LocalLedgerColors.current.paper).statusBarsPadding().navigationBarsPadding()) {
        TopBar(current, onBack = if (stack.size > 1) back else null, onSettings = { open(Destination.Settings) })
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp)) {
            when (current) {
                Destination.Dashboard -> Placeholder("Household net worth", "The front page arrives with “Dashboard front page”.")
                Destination.Update -> Placeholder("Monthly update", "Arrives with “Record a monthly Snapshot”.")
                Destination.Household -> Placeholder("Household", "Arrives with “Members and Accounts”.")
                Destination.Settings -> Placeholder("Settings", "Arrives with “Settings page”.") {
                    TextAction("Household") { open(Destination.Household) }
                }
            }
        }
        if (current == Destination.Dashboard) {
            InkButton("Update this month →", Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) { open(Destination.Update) }
        }
    }
}

@Composable
private fun TopBar(current: Destination, onBack: (() -> Unit)?, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Box(Modifier.size(48.dp).clickable(onClickLabel = "Back", onClick = onBack), contentAlignment = Alignment.Center) {
                Text("←", style = MaterialTheme.typography.titleLarge)
            }
        } else Spacer(Modifier.width(16.dp))
        Text(current.title, style = LedgerType.serif(24f), modifier = Modifier.weight(1f).semantics { heading() })
        if (current == Destination.Dashboard) TextAction("Settings", Modifier.padding(horizontal = 16.dp), onSettings)
    }
}

@Composable
private fun Placeholder(title: String, body: String, extra: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text(title.uppercase(), style = LedgerType.caps())
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = LocalLedgerColors.current.muted)
        Spacer(Modifier.height(16.dp))
        extra()
    }
}

@Composable
private fun TextAction(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.height(48.dp).clickable(onClick = onClick), contentAlignment = Alignment.CenterStart) {
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
    }
}

/** Square-cornered solid ink primary button (Ledger style). */
@Composable
private fun InkButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    Box(modifier.fillMaxWidth().height(56.dp).background(p.ink).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = p.paper)
    }
}

@Preview(showBackground = true, widthDp = 405, heightDp = 880)
@Composable
private fun AppShellPreview() = LedgerTheme { AppShell() }
