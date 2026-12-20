package io.github.sarathm1.networth.ui.setup

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.sarathm1.networth.networthApp
import io.github.sarathm1.networth.ui.sheet.rememberGoogleScreens

/** Google's real account chooser, consent and picker, and the phone's own lock prompt. */
@Composable
fun rememberGoogleSteps(): GoogleSteps {
    val activity = LocalContext.current as Activity
    val app = activity.networthApp
    val show = rememberGoogleScreens()
    return remember(show) {
        object : GoogleSteps {
            override suspend fun signIn(): String? = if (app.google.connect(show)) app.google.email() else null
            override suspend fun pick(): String? = app.google.pick(show)
            override suspend fun turnOnLock(): Boolean = app.lock.confirm(activity)
        }
    }
}
