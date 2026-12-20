package io.github.sarathm1.networth

import android.os.Build
import android.os.Bundle
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.sarathm1.networth.security.SecuritySettings
import io.github.sarathm1.networth.ui.lock.LockScreen
import io.github.sarathm1.networth.ui.shell.AppShell
import io.github.sarathm1.networth.ui.theme.LedgerTheme
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

class MainActivity : ComponentActivity() {
    private val lock get() = networthApp.lock

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(FLAG_SECURE)
        hideFromRecentsAndScreenshots()
        enableEdgeToEdge() // mandatory when targeting API 35+; system bars follow the system light/dark setting
        setContent { LedgerTheme { App() } }
    }

    /** Null while [SecuritySettings] load: nothing but paper is shown until the app knows whether to lock. */
    @Composable
    private fun App() {
        val loaded by networthApp.security.collectAsStateWithLifecycle()
        val settings = loaded ?: return Box(Modifier.fillMaxSize().background(LocalLedgerColors.current.paper))
        val locked by lock.locked.collectAsStateWithLifecycle()
        val pages = rememberSaveableStateHolder()
        if (settings.appLock && locked) {
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { lock.offerUnlock(this) }
            LockScreen(onUnlock = { lock.unlock(this) })
        } else {
            // Leaves the screen entirely while locked (open sheets too), then comes back where it was.
            pages.SaveableStateProvider("app") { AppShell() }
        }
    }

    /** Secure from the first frame. Screenshots are possible only if allowed, and only while the app is in front, so Recents stays blank. */
    private fun hideFromRecentsAndScreenshots() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        networthApp.security.onEach { updateSecureFlag() }.launchIn(lifecycleScope)
    }

    private fun updateSecureFlag(inFront: Boolean = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
        val allowed = networthApp.security.value?.allowScreenshots == true
        if (allowed && inFront) window.clearFlags(FLAG_SECURE) else window.addFlags(FLAG_SECURE)
    }

    override fun onResume() { super.onResume(); updateSecureFlag(inFront = true) }
    override fun onPause() { super.onPause(); updateSecureFlag(inFront = false) }

    override fun onStart() { super.onStart(); lock.onReturn(autoLock) }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) lock.onLeave(autoLock)
    }

    private val autoLock get() = (networthApp.security.value ?: SecuritySettings()).autoLock
}
