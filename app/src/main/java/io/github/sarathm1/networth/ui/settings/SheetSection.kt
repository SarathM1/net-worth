package io.github.sarathm1.networth.ui.settings

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sarathm1.networth.ledger.RuleBroken
import io.github.sarathm1.networth.networthApp
import io.github.sarathm1.networth.sheet.GoogleRefused
import io.github.sarathm1.networth.sheet.MirrorState
import io.github.sarathm1.networth.sheet.MirrorStatus
import io.github.sarathm1.networth.sheet.NotNetWorthSheet
import io.github.sarathm1.networth.ui.components.LedgerRow
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.SectionHeading
import io.github.sarathm1.networth.ui.components.TextAction
import io.github.sarathm1.networth.ui.sheet.StatusLine
import io.github.sarathm1.networth.ui.sheet.rememberGoogleScreens
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

private const val CONNECTING = "Connecting…"
private const val OPENING = "Opening your Drive…"
private const val DISCONNECTING = "Disconnecting…"

/**
 * Connect a Google account, which restores the newest Sheet onto an empty phone or else creates
 * one; or adopt a Sheet the owner picks, such as the imported one.
 */
@Composable
fun SheetSection() {
    val app = LocalContext.current.networthApp
    val state by app.mirrorState.collectAsStateWithLifecycle(MirrorState())
    val status by app.mirror.status.collectAsStateWithLifecycle(MirrorStatus.NotConnected)
    var busy by remember { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var confirmReplace by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val show = rememberGoogleScreens()
    val scope = rememberCoroutineScope()

    fun run(label: String, work: suspend () -> Unit) {
        if (busy != null) return
        busy = label; problem = null
        scope.launch {
            try {
                work()
            } catch (e: NotNetWorthSheet) {
                problem = e.message
            } catch (e: RuleBroken) {
                Log.w("NetWorth", "The Sheet couldn't be restored", e)
                problem = "That Sheet can’t be restored: ${e.message}"
            } catch (e: GoogleRefused) {
                Log.w("NetWorth", "Google refused", e)
                problem = "Google refused (${e.code}). Try again later."
            } catch (e: IOException) {
                Log.w("NetWorth", "Couldn't reach Google", e)
                problem = "Couldn’t reach Google. Check the connection and try again."
            } catch (e: Exception) {
                Log.w("NetWorth", "Google sign-in failed", e)
                problem = "Google didn’t allow it: ${e.message}"
            } finally { busy = null }
        }
    }

    fun useExisting() = run(OPENING) {
        val picked = app.google.pick(show) ?: return@run
        app.mirror.restore(picked, app.google.email())
    }

    SectionHeading("Google Sheet")
    if (state.sheetId == null) {
        Note("Connect a Google account to keep a copy of everything in a Sheet in its Drive. The app can only see files it creates or you pick.", Modifier.padding(top = 12.dp))
        TextAction(if (busy == CONNECTING) CONNECTING else "Connect Google account") {
            run(CONNECTING) { if (app.google.connect(show)) app.mirror.connect(app.google.email()) }
        }
    } else {
        var name by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(state.sheetId) { name = app.mirror.sheetName() }
        LedgerRow {
            Text(name ?: "Your Sheet", style = MaterialTheme.typography.bodyLarge)
            StatusLine(status, Modifier.padding(top = 2.dp))
        }
        LedgerRow({ context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://docs.google.com/spreadsheets/d/${state.sheetId}/edit"))) }, trailing = { Arrow() }) {
            Text("Open Sheet in Drive", style = MaterialTheme.typography.bodyLarge)
            Note("View it, or share it with family")
        }
        LedgerRow {
            Text("Google account", style = MaterialTheme.typography.bodyLarge)
            Note(state.email ?: "Connected")
        }
    }
    TextAction(if (busy == OPENING) OPENING else "Use an existing Sheet…") {
        if (busy != null) return@TextAction
        scope.launch {
            val household = app.ledger.export.first()
            if (household.members.isEmpty() && household.accounts.isEmpty() && household.stored.isEmpty()) useExisting() else confirmReplace = true
        }
    }
    if (state.sheetId != null) TextAction("Disconnect Google account", owe = true) { confirmDisconnect = true }
    problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("Disconnect Google account?") },
            text = { Text("This phone stops saving to the Sheet and gives up its access to Drive. The Sheet stays in Drive, and everything stays on this phone.") },
            confirmButton = {
                TextButton({
                    confirmDisconnect = false
                    run(DISCONNECTING) {
                        runCatching { app.google.revoke(state.email) }.onFailure { Log.w("NetWorth", "Revoking Google access failed", it) }
                        app.mirror.disconnect()
                    }
                }) { Text("Disconnect") }
            },
            dismissButton = { TextButton({ confirmDisconnect = false }) { Text("Cancel") } },
        )
    }

    if (confirmReplace) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("Replace this phone’s Household?") },
            text = { Text("Everything on this phone is replaced by what’s in the Sheet you pick. Your current Sheet stays in Drive.") },
            confirmButton = { TextButton({ confirmReplace = false; useExisting() }) { Text("Pick a Sheet") } },
            dismissButton = { TextButton({ confirmReplace = false }) { Text("Cancel") } },
        )
    }
}
