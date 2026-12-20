package io.github.sarathm1.networth.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sarathm1.networth.networthApp
import io.github.sarathm1.networth.sheet.MirrorStatus
import io.github.sarathm1.networth.ui.sheet.TakeoverScreen
import kotlinx.coroutines.flow.first
import io.github.sarathm1.networth.ui.components.Chevron
import io.github.sarathm1.networth.ui.components.LedgerRow
import io.github.sarathm1.networth.ui.components.LedgerTopBar
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.PageMargin
import io.github.sarathm1.networth.ui.components.PinnedAction
import io.github.sarathm1.networth.ui.components.SectionHeading
import io.github.sarathm1.networth.ui.dashboard.DashboardScreen
import io.github.sarathm1.networth.ui.household.HouseholdScreen
import io.github.sarathm1.networth.ui.theme.LedgerTheme
import io.github.sarathm1.networth.ui.settings.SheetSection
import io.github.sarathm1.networth.ui.update.UpdateScreen
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors

/** Top-level destinations. The Dashboard is home; the rest open on top of it. */
enum class Destination { Dashboard, Update, Household, Settings }

/**
 * The app shell: a small saveable back stack with system back support. Each destination is a
 * placeholder until its ticket builds it.
 */
@Composable
fun AppShell() {
    val stack = rememberSaveable(saver = listSaver({ it.map(Destination::name) }, { mutableStateListOf(*it.map(Destination::valueOf).toTypedArray()) })) {
        mutableStateListOf(Destination.Dashboard)
    }
    val app = LocalContext.current.networthApp
    val status by app.mirror.status.collectAsStateWithLifecycle(MirrorStatus.NotConnected)
    var looking by rememberSaveable { mutableStateOf(false) }
    val takenOver = status as? MirrorStatus.TakenOver
    LaunchedEffect(takenOver == null) { if (takenOver == null) looking = false }
    // While another phone has the Sheet, the owner can only look: nothing here can change data.
    LaunchedEffect(looking) { if (looking) stack.retainAll { it == Destination.Dashboard || it == Destination.Settings } }
    val current = stack.last()
    BackHandler(stack.size > 1) { stack.removeAt(stack.lastIndex) }
    val open: (Destination) -> Unit = { if (it != current) stack.add(it) }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    Column(Modifier.fillMaxSize().background(LocalLedgerColors.current.paper).statusBarsPadding().navigationBarsPadding()) {
        if (takenOver != null && !looking) {
            return@Column TakeoverScreen(takenOver, onRestore = { app.mirror.restore(app.mirrorState.first().sheetId!!) }, onOverwrite = app.mirror::overwrite, onLook = { looking = true })
        }
        when (current) {
            Destination.Dashboard -> DashboardScreen(
                onUpdate = { open(Destination.Update) }, onSettings = { open(Destination.Settings) },
                readOnly = if (looking) ({ looking = false }) else null,
            )
            Destination.Update -> UpdateScreen(onExit = back)
            Destination.Household -> HouseholdScreen(onExit = back)
            Destination.Settings -> {
                LedgerTopBar("Settings", back)
                Column(Modifier.padding(horizontal = PageMargin)) {
                    if (!looking) {
                        SectionHeading("Household")
                        LedgerRow({ open(Destination.Household) }, trailing = { Chevron() }) {
                            Text("Members, Accounts and Account Types", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    SheetSection()
                }
            }
        }
    }
}

@Composable
private fun Placeholder(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = PageMargin), verticalArrangement = Arrangement.Center) {
        Text(title.uppercase(), style = LedgerType.caps())
        Note(body, Modifier.padding(top = 8.dp))
    }
}

@Preview(showBackground = true, widthDp = 405, heightDp = 880)
@Composable
private fun AppShellPreview() = LedgerTheme { AppShell() }
