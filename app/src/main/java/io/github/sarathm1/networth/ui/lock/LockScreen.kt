package io.github.sarathm1.networth.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.PageMargin
import io.github.sarathm1.networth.ui.components.PinnedAction
import io.github.sarathm1.networth.ui.theme.LedgerTheme
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors

/** Stands in for the whole app while it's locked; the system's own prompt appears over it. */
@Composable
fun LockScreen(onUnlock: () -> Unit) =
    Column(Modifier.fillMaxSize().background(LocalLedgerColors.current.paper).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).padding(horizontal = PageMargin), verticalArrangement = Arrangement.Center) {
            Text("LOCKED", style = LedgerType.caps())
            Text("NetWorth", style = LedgerType.serif(48f), modifier = Modifier.padding(top = 6.dp))
            Note("Use your fingerprint or the phone’s screen lock.", Modifier.padding(top = 10.dp))
        }
        PinnedAction("Unlock", onClick = onUnlock)
    }

@Preview(showBackground = true, widthDp = 405, heightDp = 880)
@Composable
private fun LockScreenPreview() = LedgerTheme { LockScreen {} }
