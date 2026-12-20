package io.github.sarathm1.networth.ui.settings

import android.app.Activity
import android.content.Intent
import android.util.Log
import io.github.sarathm1.networth.sheet.GoogleRefused
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import io.github.sarathm1.networth.networthApp
import io.github.sarathm1.networth.sheet.MirrorState
import io.github.sarathm1.networth.sheet.MirrorStatus
import io.github.sarathm1.networth.ui.components.LedgerRow
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.SectionHeading
import io.github.sarathm1.networth.ui.components.TextAction
import io.github.sarathm1.networth.ui.dashboard.statusLine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import java.io.IOException
import androidx.compose.foundation.layout.padding

/** Connect a Google account, which creates the Household's Sheet and fills it. */
@Composable
fun SheetSection() {
    val app = LocalContext.current.networthApp
    val activity = LocalContext.current as Activity
    val state by app.mirrorState.collectAsStateWithLifecycle(MirrorState())
    val status by app.mirror.status.collectAsStateWithLifecycle(MirrorStatus.NotConnected)
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<CompletableDeferred<Intent?>?>(null) }
    val google = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        pending?.complete(result.data.takeIf { result.resultCode == Activity.RESULT_OK })
    }
    val scope = rememberCoroutineScope()

    SectionHeading("Google Sheet")
    if (state.sheetId == null) {
        Note("Connect a Google account to keep a copy of everything in a Sheet in its Drive. The app can only see files it creates.", Modifier.padding(top = 12.dp))
        TextAction(if (busy) "Connecting…" else "Connect Google account") {
            if (busy) return@TextAction
            busy = true; problem = null
            scope.launch {
                try {
                    val granted = app.google.connect { sender ->
                        app.lock.leavingForGoogle()
                        CompletableDeferred<Intent?>().also { pending = it; google.launch(IntentSenderRequest.Builder(sender).build()) }.await()
                    }
                    if (granted) app.mirror.connect(app.google.email())
                } catch (e: GoogleRefused) {
                    Log.w("NetWorth", "Connecting to Google failed", e)
                    problem = "Google refused (${e.code}). Try again later."
                } catch (e: IOException) {
                    Log.w("NetWorth", "Connecting to Google failed", e)
                    problem = "Couldn’t reach Google. Check the connection and try again."
                } catch (e: Exception) {
                    Log.w("NetWorth", "Connecting to Google failed", e)
                    problem = "Google didn’t allow it: ${e.message}"
                } finally { busy = false }
            }
        }
        problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
    } else {
        LedgerRow {
            Text(state.email ?: "Connected", style = MaterialTheme.typography.bodyLarge)
            Note(statusLine(status))
        }
    }
}
