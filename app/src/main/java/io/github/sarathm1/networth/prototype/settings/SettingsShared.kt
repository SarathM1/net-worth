// ┌──────────────────────────────────────────────────────────────────────────────┐
// │ PROTOTYPE — throwaway. Lives only on branch `prototype/settings`.           │
// │ Answers the wayfinder ticket "What do Settings, sync status and             │
// │ Sheet-problem banners look like?" (#15). Behaviour is fixed by ADR 0001;    │
// │ this is only about where things live and how they look:                     │
// │   A  Quiet line  — status line under net worth, inline notices, one page   │
// │   B  Sheet mark  — status mark in the top bar → Sheet sheet; Settings hub   │
// │   C  Stamp       — footer stamp, pinned strip, full-screen takeover when   │
// │                    another phone took over; editorial Settings page        │
// │ The switcher's "State" button cycles the six push states.                   │
// └──────────────────────────────────────────────────────────────────────────────┘
package io.github.sarathm1.networth.prototype.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.Sample
import io.github.sarathm1.networth.prototype.Side
import io.github.sarathm1.networth.prototype.manage.Chip
import io.github.sarathm1.networth.prototype.update.DeltaLine
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.Rule
import io.github.sarathm1.networth.prototype.update.SerifMoney
import io.github.sarathm1.networth.prototype.update.Ty
import io.github.sarathm1.networth.prototype.update.rs

// ── Push state (ADR 0001) ───────────────────────────────────────────────────────

enum class Sync(val label: String) {
    Saved("Saved"), Pending("Waiting"), SignIn("Sign-in"), Trashed("Trashed"), Missing("Recreated"), Stale("Taken over");
    val problem get() = this in setOf(SignIn, Trashed, Missing, Stale)
}

data class Notice(val title: String, val body: String, val primary: String, val secondary: String? = null, val severe: Boolean = true)

/** What each state says. Same words in every variant; only the placement differs. */
fun notice(s: Sync): Notice? = when (s) {
    Sync.Saved, Sync.Pending -> null
    Sync.SignIn -> Notice("Sign in to keep saving to your Sheet", "Google access for NetWorth was removed or expired. Your changes are safe on this phone.", "Sign in")
    Sync.Trashed -> Notice("Your Sheet is in Drive's trash", "NetWorth can't save to it there. Restore it, or start a new Sheet from this phone's data.", "Restore from trash", "Create a new Sheet")
    Sync.Missing -> Notice("Your Sheet was deleted, so NetWorth made a new one", "\"NetWorth\" was rebuilt from this phone's data. Share it again with anyone who viewed the old one.", "Open Sheet in Drive", severe = false)
    Sync.Stale -> Notice("Updated from Pixel 9 on 14 Dec", "Another phone took over this Sheet. This phone has stopped saving to it so nothing gets overwritten.", "Restore from Sheet", "Overwrite Sheet…")
}

/** One-line status ("Saved to Sheet · 2 min ago"). */
fun statusLine(s: Sync) = when (s) {
    Sync.Saved -> "Saved to Sheet · 2 min ago"
    Sync.Pending -> "Not in Sheet yet · will retry when online"
    Sync.SignIn -> "Not saving to Sheet · sign in needed"
    Sync.Trashed -> "Not saving to Sheet · it's in the trash"
    Sync.Missing -> "Saved to a new Sheet · just now"
    Sync.Stale -> "Not saving to Sheet · another phone took over"
}

// ── Settings state (in memory) ──────────────────────────────────────────────────

class Prefs {
    var lock by mutableStateOf(true)
    var autoLock by mutableStateOf("1 min")
    var screenshots by mutableStateOf(false)
    var device by mutableStateOf("vivo X300 FE")
}

const val ACCOUNT = "you@gmail.com"

// ── Pieces ──────────────────────────────────────────────────────────────────────

/** A small stand-in for the chosen dashboard ("Front page"), so status has a real home. */
@Composable
fun MiniDash(top: @Composable () -> Unit = {}, underNet: @Composable () -> Unit = {}, bottom: @Composable () -> Unit = {}) {
    val p = LocalLP.current
    Column(Modifier.padding(horizontal = 24.dp)) {
        top()
        Spacer(Modifier.height(20.dp))
        Text("HOUSEHOLD NET WORTH · DECEMBER 2026", style = Ty.caps())
        Spacer(Modifier.height(6.dp))
        SerifMoney(Sample.net, 46.sp)
        DeltaLine(Sample.net, Sample.history[10], "November")
        underNet()
        Spacer(Modifier.height(28.dp))
        Row(verticalAlignment = Alignment.Bottom) { Text("What you own", style = Ty.serif(22.sp), modifier = Modifier.weight(1f)); Text(rs(Sample.totalAssets), style = Ty.body().copy(color = p.ink)) }
        Spacer(Modifier.height(8.dp)); Rule(heavy = true)
        Sample.accounts.filter { it.side == Side.Asset }.take(4).forEach { a ->
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(a.name, style = Ty.body(), modifier = Modifier.weight(1f)); Text(rs(a.value), style = Ty.body())
            }
            Rule()
        }
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.Bottom) { Text("What you owe", style = Ty.serif(22.sp), modifier = Modifier.weight(1f)); Text(rs(Sample.totalLiabilities), style = Ty.body().copy(color = p.owe)) }
        Spacer(Modifier.height(8.dp)); Rule(heavy = true)
        Sample.liabilities.forEach { a ->
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(a.name, style = Ty.body(), modifier = Modifier.weight(1f)); Text(rs(a.value), style = Ty.body().copy(color = p.owe))
            }
            Rule()
        }
        bottom()
    }
}

@Composable
fun LedgerSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalLP.current
    Switch(
        checked, onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = p.paper, checkedTrackColor = p.ink, checkedBorderColor = p.ink,
            uncheckedThumbColor = p.muted, uncheckedTrackColor = p.paper, uncheckedBorderColor = p.muted,
        ),
    )
}

/** Title + subtitle + trailing control row. */
@Composable
fun SettingRow(title: String, sub: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    val p = LocalLP.current
    Column(Modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Ty.body().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium))
                if (sub != null) { Spacer(Modifier.height(2.dp)); Text(sub, style = Ty.body().copy(fontSize = 13.sp, color = p.muted)) }
            }
            Spacer(Modifier.width(12.dp))
            trailing()
        }
        Rule()
    }
}

@Composable
fun AutoLockChips(prefs: Prefs) {
    Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Immediately", "1 min", "5 min").forEach { o -> Chip(o, prefs.autoLock == o) { prefs.autoLock = o } }
    }
}

/** Ink/owe square mark used for status. */
@Composable
fun StatusMark(s: Sync, size: Int = 10) {
    val p = LocalLP.current
    val m = Modifier.size(size.dp)
    when {
        s == Sync.Saved || s == Sync.Missing -> Box(m.background(p.gain))
        s == Sync.Pending -> Box(m.border(1.5.dp, p.muted))
        else -> Box(m.background(p.owe))
    }
}

/** Notice actions as two text buttons. */
@Composable
fun NoticeActions(n: Notice, onAction: (String) -> Unit) {
    val p = LocalLP.current
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Text(n.primary, style = Ty.body().copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.clickable { onAction(n.primary) }.padding(vertical = 10.dp))
        n.secondary?.let { Text(it, style = Ty.body().copy(fontWeight = FontWeight.SemiBold, color = p.muted), modifier = Modifier.clickable { onAction(it) }.padding(vertical = 10.dp)) }
    }
}
