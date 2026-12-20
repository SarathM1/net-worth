// ┌──────────────────────────────────────────────────────────────────────────────┐
// │ PROTOTYPE — throwaway. Lives only on branch `prototype/management`.         │
// │ Answers the wayfinder ticket "How are Members, Accounts, Account Types and  │
// │ Ownership Shares managed?" (#14). Three structurally different approaches,  │
// │ all in the Ledger style, each also shown "In update" (add / archive an      │
// │ Account from inside the monthly update):                                    │
// │   A  Hub & pages   — a Household hub, list pages, full-screen editors       │
// │   B  Inline ledger — one long page, rows expand in place to edit           │
// │   C  People-first  — tabs; Accounts grouped by owner; guided add sheet     │
// │ In-memory only. Launch: adb shell am start -n                               │
// │   io.github.sarathm1.networth/.MainActivity --es variant B                  │
// └──────────────────────────────────────────────────────────────────────────────┘
package io.github.sarathm1.networth.prototype.manage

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.Sample
import io.github.sarathm1.networth.prototype.Side
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.MONTHS
import io.github.sarathm1.networth.prototype.update.Rule
import io.github.sarathm1.networth.prototype.update.Ty
import kotlin.math.roundToInt

// ── Model ───────────────────────────────────────────────────────────────────────

data class Mem(val id: String, val name: String)
data class AType(val id: String, val name: String, val side: Side, val builtIn: Boolean)

/** owners: Member id → Ownership Share in percent (sums to 100). archivedFrom: first month left out. */
data class Acc(
    val id: String, val name: String, val typeId: String, val owners: Map<String, Int>,
    val value: Long, val note: String = "", val archivedFrom: Int? = null, val isNew: Boolean = false,
)

const val THIS_MONTH = 11 // December 2026
fun monthShort(m: Int) = MONTHS[m].take(3)

private var seq = 100
fun newId(prefix: String) = "$prefix${seq++}"

class Household {
    val members = mutableStateListOf(Mem("m1", "Arun"), Mem("m2", "Meera"))
    val types = mutableStateListOf(
        AType("t-sav", "Savings", Side.Asset, true), AType("t-fd", "Fixed Deposit", Side.Asset, true),
        AType("t-rd", "Recurring Deposit", Side.Asset, true), AType("t-mf", "Mutual Fund", Side.Asset, true),
        AType("t-stk", "Stocks", Side.Asset, true), AType("t-ppf", "PPF", Side.Asset, true),
        AType("t-epf", "EPF", Side.Asset, true), AType("t-nps", "NPS", Side.Asset, true),
        AType("t-gold", "Gold", Side.Asset, true), AType("t-prop", "Property", Side.Asset, true),
        AType("t-home", "Home Loan", Side.Liability, true), AType("t-veh", "Vehicle Loan", Side.Liability, true),
        AType("t-pl", "Personal Loan", Side.Liability, true), AType("t-cc", "Credit Card", Side.Liability, true),
        AType("t-chit", "Chit fund", Side.Asset, false),
    )
    val accounts = mutableStateListOf<Acc>().apply {
        val typeIdByName = mapOf(
            "Property" to "t-prop", "Mutual Fund" to "t-mf", "PPF" to "t-ppf", "EPF" to "t-epf", "Gold" to "t-gold",
            "Fixed Deposit" to "t-fd", "NPS" to "t-nps", "Savings" to "t-sav", "Home Loan" to "t-home",
            "Vehicle Loan" to "t-veh", "Credit Card" to "t-cc",
        )
        Sample.accounts.forEachIndexed { i, a ->
            val owners = when (a.owner) {
                "Joint" -> if (a.name.startsWith("Flat")) mapOf("m1" to 60, "m2" to 40) else mapOf("m1" to 50, "m2" to 50)
                "Arun" -> mapOf("m1" to 100)
                else -> mapOf("m2" to 100)
            }
            add(Acc("a$i", a.name, typeIdByName.getValue(a.type), owners, a.value))
        }
        add(7, Acc("a90", "Post office RD", "t-rd", mapOf("m1" to 100), 0, archivedFrom = 7))
        add(Acc("a91", "Kotak credit card", "t-cc", mapOf("m1" to 100), 0, archivedFrom = 3))
    }

    fun type(id: String) = types.first { it.id == id }
    fun member(id: String) = members.first { it.id == id }
    fun side(a: Acc) = type(a.typeId).side
    fun active(side: Side) = accounts.filter { it.archivedFrom == null && side(it) == side }
    fun archived() = accounts.filter { it.archivedFrom != null }
    fun accountsOf(m: Mem) = accounts.count { it.archivedFrom == null && m.id in it.owners }
    fun accountsOfType(t: AType) = accounts.count { it.typeId == t.id }

    /** "Arun", "Joint · Arun 60 · Meera 40", or "Joint · equal". */
    fun ownersLabel(a: Acc): String {
        if (a.owners.size == 1) return member(a.owners.keys.first()).name
        val equal = a.owners.values.distinct().size == 1
        return if (equal) "Joint · equal" else "Joint · " + a.owners.entries.joinToString(" · ") { "${member(it.key).name} ${it.value}" }
    }

    fun upsert(a: Acc) { val i = accounts.indexOfFirst { it.id == a.id }; if (i < 0) accounts.add(a) else accounts[i] = a }
    fun upsertType(t: AType) { val i = types.indexOfFirst { it.id == t.id }; if (i < 0) types.add(t) else types[i] = t }
    fun upsertMember(m: Mem) { val i = members.indexOfFirst { it.id == m.id }; if (i < 0) members.add(m) else members[i] = m }
    fun archive(a: Acc, from: Int = THIS_MONTH) = upsert(a.copy(archivedFrom = from))
    fun restore(a: Acc) = upsert(a.copy(archivedFrom = null))

    /** Move an account up/down among the active accounts on the same side. */
    fun move(a: Acc, dir: Int) {
        val peers = active(side(a)); val i = peers.indexOf(a); val j = i + dir
        if (j !in peers.indices) return
        val ia = accounts.indexOf(a); val ib = accounts.indexOf(peers[j])
        accounts[ia] = peers[j]; accounts[ib] = a
    }
    fun moveMember(m: Mem, dir: Int) {
        val i = members.indexOf(m); val j = i + dir
        if (j !in members.indices) return
        members[i] = members[j]; members[j] = m
    }
}

/** Equal split that sums to exactly 100 (first owners absorb the remainder). */
fun equalShares(ids: List<String>): Map<String, Int> {
    if (ids.isEmpty()) return emptyMap()
    val base = 100 / ids.size; val extra = 100 - base * ids.size
    return ids.mapIndexed { i, id -> id to base + if (i < extra) 1 else 0 }.toMap()
}

/** Two owners: set the first owner's share, the other gets the rest. */
fun splitTwo(ids: List<String>, first: Int) = mapOf(ids[0] to first, ids[1] to 100 - first)

fun snap5(x: Float) = ((x / 5f).roundToInt() * 5).coerceIn(5, 95)

// ── Small Ledger widgets shared by the variants ─────────────────────────────────

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, action: String? = null, onAction: () -> Unit = {}) {
    val p = LocalLP.current
    Column(Modifier.fillMaxWidth().background(p.paper).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Box(Modifier.size(48.dp).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                    Text("←", style = Ty.body().copy(fontSize = 22.sp))
                }
            } else Spacer(Modifier.width(16.dp))
            Text(title, style = Ty.serif(24.sp), modifier = Modifier.weight(1f))
            if (action != null) {
                Box(Modifier.height(48.dp).clickable(onClick = onAction).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text(action, style = Ty.body().copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

/** Underlined text field in the Ledger style. */
@Composable
fun LedgerField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, hint: String = "") {
    val p = LocalLP.current
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(label.uppercase(), style = Ty.caps())
        Spacer(Modifier.height(6.dp))
        Box {
            if (value.isEmpty() && hint.isNotEmpty()) Text(hint, style = Ty.body().copy(fontSize = 18.sp, color = p.rule))
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = Ty.body().copy(fontSize = 18.sp),
                cursorBrush = SolidColor(p.ink),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(8.dp))
        Rule()
    }
}

/** Square chip; filled ink when selected. */
@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalLP.current
    Box(
        modifier.height(40.dp).then(if (selected) Modifier.background(p.ink) else Modifier.border(1.dp, p.rule))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Ty.body().copy(fontSize = 14.sp, color = if (selected) p.paper else p.ink, fontWeight = FontWeight.Medium)) }
}

/** − 50% + stepper, 5% steps. */
@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clickable { onChange((value - 5).coerceAtLeast(5)) }, contentAlignment = Alignment.Center) { Text("−", style = Ty.body().copy(fontSize = 22.sp)) }
        Text("$value%", style = Ty.body().copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.width(52.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Box(Modifier.size(44.dp).clickable { onChange((value + 5).coerceAtMost(95)) }, contentAlignment = Alignment.Center) { Text("+", style = Ty.body().copy(fontSize = 22.sp)) }
    }
}

/** Plain text action in the owe colour (destructive-ish) or ink. */
@Composable
fun TextAction(text: String, owe: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalLP.current
    Box(modifier.height(48.dp).clickable(onClick = onClick), contentAlignment = Alignment.CenterStart) {
        Text(text, style = Ty.body().copy(color = if (owe) p.owe else p.ink, fontWeight = FontWeight.SemiBold))
    }
}

@Composable
fun SectionTitle(title: String, aside: String = "") {
    val p = LocalLP.current
    Column(Modifier.padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(28.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(title, style = Ty.serif(24.sp), modifier = Modifier.weight(1f))
            Text(aside, style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
        }
        Spacer(Modifier.height(10.dp))
        Rule(heavy = true)
    }
}

/** Editable owner list with shares — used by A and C's custom split. */
@Composable
fun OwnerShares(h: Household, owners: Map<String, Int>, onChange: (Map<String, Int>) -> Unit) {
    val p = LocalLP.current
    h.members.forEach { m ->
        val on = m.id in owners
        Column {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(22.dp).then(if (on) Modifier.background(p.ink) else Modifier.border(1.5.dp, p.muted))
                        .clickable {
                            val ids = h.members.map { it.id }.filter { if (it == m.id) !on else it in owners }
                            if (ids.isNotEmpty()) onChange(equalShares(ids))
                        },
                    contentAlignment = Alignment.Center,
                ) { if (on) Text("✓", style = Ty.body().copy(fontSize = 13.sp, color = p.paper)) }
                Spacer(Modifier.width(14.dp))
                Text(m.name, style = Ty.body().copy(fontSize = 17.sp), modifier = Modifier.weight(1f))
                if (on && owners.size > 1) Stepper(owners.getValue(m.id)) { v ->
                    val others = owners.keys.filter { it != m.id }
                    val rest = 100 - v
                    val spread = equalShares(others).mapValues { (it.value * rest) / 100 }.toMutableMap()
                    val fix = rest - spread.values.sum(); spread[others.first()] = spread.getValue(others.first()) + fix
                    onChange(spread + (m.id to v))
                }
            }
            Rule()
        }
    }
    if (owners.size > 1) {
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Joint Account · counts in full for the Household", style = Ty.body().copy(fontSize = 13.sp, color = p.muted), modifier = Modifier.weight(1f))
            TextAction("Split equally") { onChange(equalShares(owners.keys.toList())) }
        }
    }
}
