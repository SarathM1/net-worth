package io.github.sarathm1.networth.ui.sheet

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.sarathm1.networth.networthApp
import kotlinx.coroutines.CompletableDeferred

/**
 * Shows one of Google's screens (account choice, consent, the file picker) and waits for its
 * answer: the result's data, or null if the owner backed out. The app lock stands aside meanwhile.
 */
@Composable
fun rememberGoogleScreens(): suspend (IntentSender) -> Intent? {
    val app = LocalContext.current.networthApp
    val pending = remember { arrayOfNulls<CompletableDeferred<Intent?>>(1) }
    val launcher = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        pending[0]?.complete(result.data.takeIf { result.resultCode == Activity.RESULT_OK })
    }
    return remember(launcher) {
        { sender ->
            app.lock.leavingForGoogle()
            CompletableDeferred<Intent?>().also { pending[0] = it; launcher.launch(IntentSenderRequest.Builder(sender).build()) }.await()
        }
    }
}
