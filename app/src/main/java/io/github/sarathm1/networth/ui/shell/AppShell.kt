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
import io.github.sarathm1.networth.ui.setup.FirstRunScreen
import io.github.sarathm1.networth.ui.setup.rememberGoogleSteps
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
import io.github.sarathm1.networth.ui.settings.SettingsScreen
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

    val setupDone by app.setupDone.collectAsStateWithLifecycle()
    val members by app.ledger.members.collectAsStateWithLifecycle(null)
    Column(Modifier.fillMaxSize().background(LocalLedgerColors.current.paper).statusBarsPadding().navigationBarsPadding()) {
        val done = setupDone ?: return@Column
        // First run: until setup finishes, unless this phone already holds a Household (from before setup existed).
        if (!done && members?.isEmpty() != false) {
            if (members == null) return@Column
            val google = rememberGoogleSteps()
            val scope = rememberCoroutineScope()
            return@Column FirstRunScreen(
                app.ledger, app.mirror, google, phoneName = app.deviceName(),
                onDone = { scope.launch { app.finishSetup() } },
                saveLock = { on -> app.security.value?.let { app.securityStore.save(it.copy(appLock = on)) } },
            )
        }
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
            Destination.Settings -> SettingsScreen(onBack = back, onHousehold = { open(Destination.Household) }, readOnly = looking)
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
