package io.github.sarathm1.networth.ui.sheet

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sarathm1.networth.networthApp
import io.github.sarathm1.networth.sheet.MirrorState
import io.github.sarathm1.networth.sheet.MirrorStatus
import io.github.sarathm1.networth.sheet.PushResult
import io.github.sarathm1.networth.ui.components.InkButton
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.PageMargin
import io.github.sarathm1.networth.ui.components.Rule
import io.github.sarathm1.networth.ui.components.TextAction
import io.github.sarathm1.networth.ui.dashboard.statusLine
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

/**
 * Replaces the app when another phone has taken over the Sheet (ADR 0001): the owner decides
 * whose data wins, or just looks without saving anything.
 */
@Composable
fun TakeoverScreen(status: MirrorStatus.TakenOver, onRestore: suspend () -> PushResult, onOverwrite: suspend () -> PushResult, onLook: () -> Unit) {
    val p = LocalLedgerColors.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    fun run(label: String, work: suspend () -> PushResult) {
        if (busy != null) return
        busy = label; problem = null
        // NonCancellable: a successful restore or overwrite closes this screen while it finishes.
        scope.launch(NonCancellable) {
            val result = runCatching { work() }.onFailure { Log.w("NetWorth", "Resolving the takeover failed", it) }.getOrNull()
            if (result != PushResult.Done) problem = when (result) {
                PushResult.SignInNeeded -> "Sign in to Google again in Settings, then try again."
                null -> "That Sheet couldn’t be read. Try again, or overwrite it."
                else -> "Couldn’t reach Google. Check the connection and try again."
            }
            busy = null
        }
    }
    val when_ = status.at?.let { " on ${DAY.format(it.atZone(ZoneId.systemDefault()))}" }.orEmpty()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = PageMargin)) {
        Text("THIS PHONE HAS STOPPED SAVING", style = LedgerType.caps().copy(color = p.owe), modifier = Modifier.padding(top = 40.dp))
        Text("Another phone took over your Sheet", style = LedgerType.serif(36f), modifier = Modifier.padding(top = 12.dp).semantics { heading() })
        Text(
            "${status.by} saved to your Sheet$when_. To avoid overwriting its changes, this phone stopped saving.",
            style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 16.dp, bottom = 24.dp),
        )
        Rule(heavy = true)
        Choice("Use the Sheet’s data", "Replaces this phone’s data with the Sheet, and makes this phone the one that saves.") {
            InkButton(if (busy == RESTORING) RESTORING else "Restore from Sheet") { run(RESTORING, onRestore) }
        }
        Choice("Keep this phone’s data", "Overwrites the Sheet, including whatever ${status.by} saved. Sheets’ version history keeps the old copy.") {
            InkButton(if (busy == OVERWRITING) OVERWRITING else "Overwrite Sheet", outlined = true) { if (busy == null) confirm = true }
        }
        problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = p.owe, modifier = Modifier.padding(top = 16.dp)) }
        Spacer(Modifier.height(24.dp))
        TextAction("Just look for now (read-only)", onClick = onLook)
        Spacer(Modifier.height(24.dp))
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Overwrite the Sheet?") },
            text = { Text("What ${status.by} saved is replaced by this phone’s data, and ${status.by} stops saving instead.") },
            confirmButton = { TextButton({ confirm = false; run(OVERWRITING, onOverwrite) }) { Text("Overwrite") } },
            dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } },
        )
    }
}

private const val RESTORING = "Restoring…"
private const val OVERWRITING = "Overwriting…"

@Composable
private fun Choice(title: String, body: String, action: @Composable () -> Unit) {
    Column(Modifier.padding(vertical = 20.dp)) {
        Text(title, style = LedgerType.serif(24f))
        Note(body, Modifier.padding(top = 6.dp, bottom = 16.dp))
        action()
    }
    Rule()
}

/** Pinned in place of the main action while the owner only looks. */
@Composable
fun ReadOnlyStrip(onResolve: () -> Unit) {
    val p = LocalLedgerColors.current
    Row(
        Modifier.padding(horizontal = PageMargin, vertical = 16.dp).fillMaxWidth().heightIn(min = 56.dp).background(p.ink).padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Read-only · another phone took over", style = MaterialTheme.typography.bodyMedium, color = p.paper, modifier = Modifier.weight(1f))
        Box(Modifier.heightIn(min = 48.dp)) {
            TextButton(onResolve) { Text("Resolve", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = p.paper) }
        }
    }
}

/** One muted line about the Sheet, after a small square: filled green when saved, hollow while waiting, red when stopped. */
@Composable
fun StatusLine(status: MirrorStatus, modifier: Modifier = Modifier) {
    val p = LocalLedgerColors.current
    val mark: Modifier = when (status) {
        is MirrorStatus.Saved -> Modifier.background(p.gain)
        MirrorStatus.Behind, MirrorStatus.NotConnected -> Modifier.border(1.dp, p.muted)
        else -> Modifier.background(p.owe)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).then(mark))
        Note(statusLine(status), Modifier.padding(start = 8.dp))
    }
}

/** A problem the owner has to act on, or news they need, right under the status line. */
@Composable
fun SheetNotices(modifier: Modifier = Modifier) {
    val app = LocalContext.current.networthApp
    val context = LocalContext.current
    val status by app.mirror.status.collectAsStateWithLifecycle(MirrorStatus.NotConnected)
    val state by app.mirrorState.collectAsStateWithLifecycle(MirrorState())
    val google = rememberGoogleScreens()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun run(work: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch { runCatching { work() }.onFailure { Log.w("NetWorth", "A Sheet action failed", it) }; busy = false }
    }
    val p = LocalLedgerColors.current
    when (val s = status) {
        MirrorStatus.SignInNeeded -> Notice(
            "Sign in to keep saving to your Sheet", "Google access for NetWorth was removed or expired. Your changes are safe on this phone.", p.owe, modifier,
            "Sign in" to { run { if (app.google.connect(google)) app.mirror.push() } },
        )
        MirrorStatus.Trashed -> Notice(
            "Your Sheet is in Drive’s trash", "NetWorth can’t save to it there. Your changes are safe on this phone.", p.owe, modifier,
            "Restore from trash" to { run { app.mirror.restoreFromTrash() } },
            "Create a new Sheet" to { run { app.mirror.startNewSheet() } },
        )
        is MirrorStatus.Saved -> if (s.newSheet) Notice(
            "Your Sheet was deleted, so NetWorth made a new one", "Anyone you shared the old one with needs this one shared again.", p.gain, modifier,
            "Open Sheet in Drive" to {
                state.sheetId?.let { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://docs.google.com/spreadsheets/d/$it/edit"))) }
                run { app.mirror.noticeSeen() }
            },
        )
        else -> {}
    }
}

@Composable
private fun Notice(title: String, body: String, edge: Color, modifier: Modifier, vararg actions: Pair<String, () -> Unit>) {
    val p = LocalLedgerColors.current
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).background(p.tint)) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(edge))
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Note(body, Modifier.padding(top = 4.dp))
            Row { actions.forEach { (label, onClick) -> TextAction(label, Modifier.padding(end = 20.dp), onClick = onClick) } }
        }
    }
}
