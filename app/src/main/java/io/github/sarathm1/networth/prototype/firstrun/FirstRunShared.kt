// ┌──────────────────────────────────────────────────────────────────────────────┐
// │ PROTOTYPE — throwaway. Lives only on branch `prototype/first-run`.          │
// │ Answers the wayfinder ticket "What does first-run setup look like?" (#16).  │
// │ Three structurally different first runs, all in the Ledger style:           │
// │   A  Steps         — paged wizard, one question per screen, sign-in needed  │
// │   B  One page      — a single numbered setup page, everything inline        │
// │   C  Straight in   — two doors; new households land on the dashboard with   │
// │                      a "finish setting up" checklist, sign-in deferred      │
// │ Switcher: variant · what the Drive holds (own Sheet / nothing) · restart ·  │
// │ theme. Google, biometric and Picker dialogs are simulated, in memory.       │
// └──────────────────────────────────────────────────────────────────────────────┘
package io.github.sarathm1.networth.prototype.firstrun

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.SwitcherReserve
import io.github.sarathm1.networth.prototype.manage.Chip
import io.github.sarathm1.networth.prototype.settings.ACCOUNT
import io.github.sarathm1.networth.prototype.settings.MiniDash
import io.github.sarathm1.networth.prototype.update.IndianGrouping
import io.github.sarathm1.networth.prototype.update.LedgerDarkP
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.Rule
import io.github.sarathm1.networth.prototype.update.SerifMoney
import io.github.sarathm1.networth.prototype.update.Ty
import io.github.sarathm1.networth.prototype.update.rs
import kotlinx.coroutines.delay

// ── Model ───────────────────────────────────────────────────────────────────────

/** What the signed-in Google account's Drive holds for this app (switcher-controlled). */
enum class Drive(val label: String) { Own("Sheet found"), None("No Sheet") }

data class SheetInfo(val title: String, val savedBy: String, val savedOn: String, val members: Int, val accounts: Int, val months: Int)

val OWN = SheetInfo("NetWorth", "Pixel 8", "19 Dec 2026", 2, 14, 24)
val IMPORTED = SheetInfo("NetWorth (imported)", "import-script", "21 Dec 2026", 2, 7, 47)

data class NewAcc(val name: String, val type: String, val value: Long) {
    val liability get() = type in LIABILITY_TYPES
}

val QUICK_TYPES = listOf("Savings", "Fixed Deposit", "Mutual Fund", "Stocks", "PPF", "EPF", "NPS", "Gold", "Property", "Home Loan", "Vehicle Loan", "Credit Card")
val LIABILITY_TYPES = setOf("Home Loan", "Vehicle Loan", "Personal Loan", "Credit Card")
const val PHONE = "vivo X300 FE"

class Setup(val drive: Drive) {
    var lock by mutableStateOf(true)
    var account by mutableStateOf<String?>(null)
    var restored by mutableStateOf<SheetInfo?>(null)
    var device by mutableStateOf(PHONE)
    val members = mutableStateListOf<String>()
    val accounts = mutableStateListOf<NewAcc>()
    fun found(): SheetInfo? = if (drive == Drive.Own) OWN else null
}

// ── Ledger pieces ───────────────────────────────────────────────────────────────

@Composable
fun SheetCard(info: SheetInfo, modifier: Modifier = Modifier) {
    val p = LocalLP.current
    Column(modifier.fillMaxWidth()) {
        Text("GOOGLE SHEET · ${ACCOUNT.uppercase()}", style = Ty.caps())
        Spacer(Modifier.height(6.dp))
        Text("“${info.title}”", style = Ty.serif(26.sp))
        Spacer(Modifier.height(10.dp)); Rule(heavy = true)
        listOf(
            "Last saved by" to "${info.savedBy} · ${info.savedOn}",
            "Members" to "${info.members}",
            "Accounts" to "${info.accounts}",
            "Months recorded" to "${info.months}",
        ).forEach { (k, v) ->
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(k, style = Ty.body().copy(color = p.muted), modifier = Modifier.weight(1f))
                Text(v, style = Ty.body().copy(fontWeight = FontWeight.Medium))
            }
            Rule()
        }
    }
}

@Composable
fun InkProgress(text: String) {
    val p = LocalLP.current
    Column(Modifier.fillMaxWidth()) {
        Text(text, style = Ty.body().copy(color = p.muted))
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = p.ink, trackColor = p.rule)
    }
}

/** Runs [then] after a short fake Drive search. */
@Composable
fun Searching(then: () -> Unit) {
    LaunchedEffect(Unit) { delay(1100); then() }
    InkProgress("Looking in your Drive for a NetWorth Sheet…")
}

/** Underlined numeric ₹ field with Indian grouping. */
@Composable
fun MoneyField(label: String, digits: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalLP.current
    Column(modifier.padding(vertical = 8.dp)) {
        Text(label.uppercase(), style = Ty.caps())
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("₹ ", style = Ty.body().copy(fontSize = 18.sp, color = p.muted))
            BasicTextField(
                digits, { onChange(it.filter(Char::isDigit).take(13)) }, singleLine = true,
                textStyle = Ty.body().copy(fontSize = 18.sp), cursorBrush = SolidColor(p.ink),
                visualTransformation = IndianGrouping,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(8.dp)); Rule()
    }
}

@Composable
fun TypeChips(selected: String, onPick: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf(selected) + QUICK_TYPES.filter { it != selected }).forEach { t -> Chip(t, t == selected) { onPick(t) } }
    }
}

/** Inline "add one Account" form; values become the current month's Snapshot. */
@Composable
fun QuickAccount(onAdd: (NewAcc) -> Unit, onCancel: (() -> Unit)? = null) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("Savings") }
    var digits by remember { mutableStateOf("") }
    Column {
        io.github.sarathm1.networth.prototype.manage.LedgerField("Account name", name, { name = it }, hint = "SBI savings")
        Text("TYPE", style = Ty.caps(), modifier = Modifier.padding(top = 8.dp))
        TypeChips(type) { type = it }
        MoneyField(if (type in LIABILITY_TYPES) "Owed in December" else "Value in December", digits, { digits = it })
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            io.github.sarathm1.networth.prototype.manage.TextAction("Add Account") {
                if (name.isNotBlank()) { onAdd(NewAcc(name.trim(), type, digits.toLongOrNull() ?: 0)); name = ""; digits = "" }
            }
            if (onCancel != null) io.github.sarathm1.networth.prototype.manage.TextAction("Cancel", onClick = onCancel)
        }
    }
}

@Composable
fun AccountLine(a: NewAcc) {
    val p = LocalLP.current
    Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(a.name, style = Ty.body())
            Text(a.type, style = Ty.body().copy(fontSize = 12.sp, color = p.muted))
        }
        Text(rs(a.value), style = Ty.body().copy(color = if (a.liability) p.owe else p.ink))
    }
    Rule()
}

// ── Where setup ends: the dashboard ─────────────────────────────────────────────

/** Restored households get the (sample) full dashboard; new ones get what they entered. */
@Composable
fun SetupResult(s: Setup, top: @Composable () -> Unit = {}) {
    val p = LocalLP.current
    Column(Modifier.fillMaxSize().background(p.paper).statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = SwitcherReserve + 24.dp)) {
        if (s.restored != null) {
            MiniDash(
                top = {
                    Spacer(Modifier.height(16.dp))
                    Text("NetWorth", style = Ty.serif(22.sp))
                    top()
                },
                underNet = {
                    Spacer(Modifier.height(10.dp))
                    Text("Restored from “${s.restored!!.title}” · Saved to Sheet · just now", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                    Text("${s.device} is now the editing device", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                },
            )
        } else FreshDash(s, top)
    }
}

@Composable
private fun FreshDash(s: Setup, top: @Composable () -> Unit) {
    val p = LocalLP.current
    val owned = s.accounts.filter { !it.liability }
    val owed = s.accounts.filter { it.liability }
    val net = owned.sumOf { it.value } - owed.sumOf { it.value }
    Column(Modifier.padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(16.dp))
        Text("NetWorth", style = Ty.serif(22.sp))
        top()
        Spacer(Modifier.height(20.dp))
        Text("HOUSEHOLD NET WORTH · DECEMBER 2026", style = Ty.caps())
        Spacer(Modifier.height(6.dp))
        if (s.accounts.isEmpty()) Text("Not yet", style = Ty.serif(46.sp).copy(color = p.rule)) else SerifMoney(net, 46.sp)
        Text(
            if (s.accounts.isEmpty()) "Nothing recorded yet" else "First Snapshot",
            style = Ty.body().copy(color = p.muted),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (s.account == null) "On this phone only · not in a Sheet yet" else "Saved to Sheet · just now",
            style = Ty.body().copy(fontSize = 13.sp, color = if (s.account == null) p.owe else p.muted),
        )
        if (s.members.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            Text("Household", style = Ty.serif(22.sp)); Spacer(Modifier.height(8.dp)); Rule(heavy = true)
            Text(s.members.joinToString("  ·  "), style = Ty.body(), modifier = Modifier.padding(vertical = 14.dp)); Rule()
        }
        if (owned.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.Bottom) { Text("What you own", style = Ty.serif(22.sp), modifier = Modifier.weight(1f)); Text(rs(owned.sumOf { it.value }), style = Ty.body()) }
            Spacer(Modifier.height(8.dp)); Rule(heavy = true)
            owned.forEach { AccountLine(it) }
        }
        if (owed.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.Bottom) { Text("What you owe", style = Ty.serif(22.sp), modifier = Modifier.weight(1f)); Text(rs(owed.sumOf { it.value }), style = Ty.body().copy(color = p.owe)) }
            Spacer(Modifier.height(8.dp)); Rule(heavy = true)
            owed.forEach { AccountLine(it) }
        }
        if (s.accounts.isEmpty()) {
            Spacer(Modifier.height(36.dp))
            Rule(heavy = true)
            Text("No Accounts yet", style = Ty.serif(24.sp), modifier = Modifier.padding(top = 16.dp))
            Text("Add them in your first update. Each one gets a value for December 2026.", style = Ty.body().copy(color = p.muted), modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
            io.github.sarathm1.networth.prototype.update.InkButton("Update December", Modifier.fillMaxWidth()) {}
        }
    }
}

// ── Simulated system / Google UI (deliberately NOT Ledger-styled) ───────────────

private val GBlue = Color(0xFF0B57D0)

@Composable
private fun sysColors(): Pair<Color, Color> =
    if (LocalLP.current == LedgerDarkP) Color(0xFF2A2A2D) to Color(0xFFE6E1E5) else Color.White to Color(0xFF1F1F1F)

private val Roboto = TextStyle(fontFamily = FontFamily.Default)

@Composable
private fun Scrim(onDismiss: () -> Unit, align: Alignment, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss),
        contentAlignment = align,
    ) {
        Box(Modifier.clickable(remember { MutableInteractionSource() }, null) {}) { content() }
    }
}

/** BiometricPrompt stand-in: tap the fingerprint to succeed. */
@Composable
fun BiometricSheet(reason: String, onDone: () -> Unit, onCancel: () -> Unit) {
    val (bg, fg) = sysColors()
    Scrim(onCancel, Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(bg)
                .navigationBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("NetWorth", style = Roboto.copy(fontSize = 22.sp, color = fg))
            Spacer(Modifier.height(6.dp))
            Text(reason, style = Roboto.copy(fontSize = 14.sp, color = fg.copy(alpha = 0.7f)))
            Spacer(Modifier.height(28.dp))
            Box(Modifier.size(72.dp).clip(CircleShape).border(2.dp, GBlue, CircleShape).clickable(onClick = onDone), contentAlignment = Alignment.Center) {
                Text("☝", style = Roboto.copy(fontSize = 30.sp, color = GBlue))
            }
            Spacer(Modifier.height(12.dp))
            Text("Touch the fingerprint sensor", style = Roboto.copy(fontSize = 13.sp, color = fg.copy(alpha = 0.7f)))
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth()) {
                Text("Use PIN", style = Roboto.copy(fontSize = 14.sp, color = GBlue, fontWeight = FontWeight.Medium), modifier = Modifier.clickable(onClick = onDone).padding(12.dp))
                Spacer(Modifier.weight(1f))
                Text("Cancel", style = Roboto.copy(fontSize = 14.sp, color = GBlue, fontWeight = FontWeight.Medium), modifier = Modifier.clickable(onClick = onCancel).padding(12.dp))
            }
        }
    }
}

/** Account chooser → drive.file consent (as seen in the spike: no unverified warning). */
@Composable
fun GoogleConnect(onDone: (String) -> Unit, onCancel: () -> Unit) {
    val (bg, fg) = sysColors()
    var consent by remember { mutableStateOf(false) }
    Scrim(onCancel, Alignment.Center) {
        Column(Modifier.padding(horizontal = 24.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(bg).padding(24.dp)) {
            Text("G", style = Roboto.copy(fontSize = 22.sp, color = GBlue, fontWeight = FontWeight.Bold), modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(12.dp))
            if (!consent) {
                Text("Choose an account", style = Roboto.copy(fontSize = 22.sp, color = fg), modifier = Modifier.align(Alignment.CenterHorizontally))
                Text("to continue to NetWorth", style = Roboto.copy(fontSize = 14.sp, color = fg.copy(alpha = 0.7f)), modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth().clickable { consent = true }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF7B5EA7)), contentAlignment = Alignment.Center) {
                        Text("Y", style = Roboto.copy(color = Color.White, fontSize = 16.sp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column { Text("You", style = Roboto.copy(fontSize = 15.sp, color = fg)); Text(ACCOUNT, style = Roboto.copy(fontSize = 13.sp, color = fg.copy(alpha = 0.7f))) }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(fg.copy(alpha = 0.12f)))
                Text("Add another account", style = Roboto.copy(fontSize = 15.sp, color = fg), modifier = Modifier.padding(vertical = 16.dp))
            } else {
                Text("NetWorth wants access to your Google Account", style = Roboto.copy(fontSize = 20.sp, color = fg))
                Spacer(Modifier.height(6.dp))
                Text(ACCOUNT, style = Roboto.copy(fontSize = 13.sp, color = fg.copy(alpha = 0.7f)))
                Spacer(Modifier.height(18.dp))
                Text("This will allow NetWorth to:", style = Roboto.copy(fontSize = 14.sp, color = fg))
                Spacer(Modifier.height(10.dp))
                Text("See, edit, create and delete only the specific Google Drive files you use with this app", style = Roboto.copy(fontSize = 14.sp, color = fg))
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    Text("Cancel", style = Roboto.copy(fontSize = 14.sp, color = GBlue, fontWeight = FontWeight.Medium), modifier = Modifier.clickable(onClick = onCancel).padding(12.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.clip(RoundedCornerShape(50)).background(GBlue).clickable { onDone(ACCOUNT) }.padding(horizontal = 22.dp, vertical = 10.dp)) {
                        Text("Continue", style = Roboto.copy(fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.Medium))
                    }
                }
            }
        }
    }
}

/** Google Picker stand-in. Only a NetWorth-shaped Sheet is accepted. */
@Composable
fun PickerSheet(onPick: (SheetInfo) -> Unit, onCancel: () -> Unit) {
    val (bg, fg) = sysColors()
    var error by remember { mutableStateOf<String?>(null) }
    Scrim(onCancel, Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(bg).navigationBarsPadding().padding(vertical = 20.dp)) {
            Text("Select a file", style = Roboto.copy(fontSize = 20.sp, color = fg), modifier = Modifier.padding(horizontal = 24.dp))
            Text("Google Drive · Spreadsheets", style = Roboto.copy(fontSize = 13.sp, color = fg.copy(alpha = 0.7f)), modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
            Spacer(Modifier.height(8.dp))
            listOf("NetWorth (imported)" to "Modified 21 Dec 2026", "Budget 2025" to "Modified 3 Mar 2025", "Trip expenses" to "Modified 14 Aug 2024").forEach { (t, m) ->
                Row(
                    Modifier.fillMaxWidth().clickable { if (t.startsWith("NetWorth")) onPick(IMPORTED) else error = "“$t” isn't a NetWorth Sheet. Pick a different one." }
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF188038)), contentAlignment = Alignment.Center) {
                        Text("▦", style = Roboto.copy(color = Color.White, fontSize = 16.sp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column { Text(t, style = Roboto.copy(fontSize = 15.sp, color = fg)); Text(m, style = Roboto.copy(fontSize = 12.sp, color = fg.copy(alpha = 0.6f))) }
                }
            }
            error?.let { Text(it, style = Roboto.copy(fontSize = 13.sp, color = Color(0xFFB3261E)), modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) }
        }
    }
}

/** Which simulated dialog is open. */
enum class Ov { Bio, Google, Picker }
