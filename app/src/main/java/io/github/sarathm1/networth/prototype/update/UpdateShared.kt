// ┌──────────────────────────────────────────────────────────────────────────────┐
// │ PROTOTYPE — throwaway. Lives only on branch `prototype/monthly-update`.     │
// │ Answers the wayfinder ticket "What does the monthly update flow look like?" │
// │ (#7). Three structurally different flows, all in the chosen "Ledger" style:│
// │   A  One page      — every Account as an editable field, live total footer │
// │   B  Walkthrough   — one Account per step with a keypad, then review       │
// │   C  Review & tap  — month strip + read-only list, tap a row to edit       │
// │ In-memory only: Jan–Nov 2026 are recorded except July (an empty month).    │
// │ Launch:  adb shell am start -n io.github.sarathm1.networth/.MainActivity     │
// │            --es variant B                                                     │
// └──────────────────────────────────────────────────────────────────────────────┘
package io.github.sarathm1.networth.prototype.update

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.R
import io.github.sarathm1.networth.prototype.Acct
import io.github.sarathm1.networth.prototype.Sample
import io.github.sarathm1.networth.prototype.Side
import io.github.sarathm1.networth.prototype.groupIndian
import kotlin.math.abs
import kotlin.math.roundToLong

// ── Ledger style (decided in #6) ────────────────────────────────────────────────

data class LP(val paper: Color, val ink: Color, val muted: Color, val rule: Color, val gain: Color, val owe: Color, val tint: Color)

val LedgerLightP = LP(Color(0xFFF5F0E6), Color(0xFF1C2320), Color(0xFF6E6B60), Color(0xFFD9D0BE), Color(0xFF1F5A43), Color(0xFFA2382B), Color(0xFFEDE6D8))
val LedgerDarkP = LP(Color(0xFF121512), Color(0xFFECE6D8), Color(0xFF9A9585), Color(0xFF2E322C), Color(0xFF86C9A5), Color(0xFFE39080), Color(0xFF1B1F1B))

val LocalLP = staticCompositionLocalOf { LedgerLightP }

val SerifF = FontFamily(Font(R.font.dm_serif_display))
private fun inter(w: Int) = Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val InterF = FontFamily(inter(400), inter(500), inter(600))

object Ty {
    @Composable fun body() = TextStyle(fontFamily = InterF, color = LocalLP.current.ink, fontSize = 15.sp, fontFeatureSettings = "tnum")
    @Composable fun caps() = body().copy(fontSize = 11.sp, letterSpacing = 0.14.em, color = LocalLP.current.muted, fontWeight = FontWeight.Medium)
    @Composable fun serif(size: TextUnit) = TextStyle(fontFamily = SerifF, fontSize = size, color = LocalLP.current.ink, lineHeight = size * 1.12f)
}

/** Material theme mapped onto the Ledger palette so menus/sheets/keyboard chrome match. */
@Composable
fun LedgerMaterial(dark: Boolean, content: @Composable () -> Unit) {
    val p = if (dark) LedgerDarkP else LedgerLightP
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val cs = base.copy(
        primary = p.ink, onPrimary = p.paper, background = p.paper, onBackground = p.ink,
        surface = p.paper, onSurface = p.ink, onSurfaceVariant = p.muted, surfaceContainerLow = p.tint,
        surfaceContainer = p.tint, surfaceContainerHigh = p.tint, surfaceContainerHighest = p.tint,
        outline = p.rule, outlineVariant = p.rule, error = p.owe,
    )
    MaterialTheme(colorScheme = cs) {
        androidx.compose.runtime.CompositionLocalProvider(LocalLP provides p, content = content)
    }
}

fun rs(n: Long) = "₹" + groupIndian(abs(n))

/** Serif numerals with the ₹ set in Inter (DM Serif Display has no ₹ glyph). */
@Composable
fun SerifMoney(n: Long, size: TextUnit, color: Color = LocalLP.current.ink, negative: Boolean = n < 0) {
    Text(
        buildAnnotatedString {
            if (negative) append("−")
            withStyle(SpanStyle(fontFamily = InterF, fontSize = size * 0.62f, fontWeight = FontWeight.Medium)) { append("₹ ") }
            append(groupIndian(abs(n)))
        },
        style = Ty.serif(size).copy(color = color, fontFeatureSettings = "tnum"),
    )
}

@Composable fun Rule(heavy: Boolean = false) =
    Box(Modifier.fillMaxWidth().height(if (heavy) 2.dp else 1.dp).background(if (heavy) LocalLP.current.ink else LocalLP.current.rule))

/** "↑ ₹2,33,300 · 2.2% since November" */
@Composable
fun DeltaLine(now: Long, prev: Long?, prevLabel: String?, style: TextStyle = Ty.body()) {
    val p = LocalLP.current
    if (prev == null) { Text("First Snapshot", style = style.copy(color = p.muted)); return }
    val d = now - prev
    val pct = if (prev != 0L) d * 100.0 / abs(prev) else 0.0
    val (arrow, c) = when { d > 0 -> "↑" to p.gain; d < 0 -> "↓" to p.owe; else -> "=" to p.muted }
    Text("$arrow ${rs(d)}  ·  ${"%.1f".format(abs(pct))}% since $prevLabel", style = style.copy(color = c, fontWeight = FontWeight.Medium))
}

// ── In-memory Snapshot book ─────────────────────────────────────────────────────

val MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
const val CURRENT = 11 // December 2026

fun netOf(v: Map<String, Long>) = Sample.accounts.sumOf { if (it.side == Side.Asset) v.getValue(it.name) else -v.getValue(it.name) }

class Book {
    val snapshots = mutableStateMapOf<Int, Map<String, Long>>()
    val savedOn = mutableStateMapOf<Int, String>()

    init {
        for (m in 0..10) if (m != 6) {
            snapshots[m] = Sample.accounts.associate { a ->
                val f = if (a.side == Side.Asset) Sample.history[m].toDouble() / Sample.history[10] else 1 + (10 - m) * 0.012
                a.name to if (m == 10) a.value else (a.value * f / 100).roundToLong() * 100
            }
            savedOn[m] = "${2 + m % 4} ${MONTHS[(m + 1) % 12].take(3)}"
        }
    }

    fun latestBefore(m: Int) = (m - 1 downTo 0).firstOrNull { it in snapshots }
    fun isRecorded(m: Int) = m in snapshots
    fun prefill(m: Int): Map<String, Long> = snapshots[m] ?: snapshots.getValue(latestBefore(m)!!)
    fun prevNet(m: Int) = latestBefore(m)?.let { netOf(snapshots.getValue(it)) }
    fun prevLabel(m: Int) = latestBefore(m)?.let { MONTHS[it] }
    fun save(m: Int, v: Map<String, Long>) { snapshots[m] = v; savedOn[m] = "20 Dec" }

    /** One-line status shown wherever a month is opened. */
    fun status(m: Int) = if (isRecorded(m)) "Recorded ${savedOn[m]} · saving replaces it"
    else "Not recorded yet · pre-filled from ${prevLabel(m)}"
}

/** Edits for one month, on top of its pre-filled values. */
class Session(val month: Int, val book: Book) {
    val base: Map<String, Long> = book.prefill(month)
    val edits = mutableStateMapOf<String, Long>()
    fun v(a: Acct) = edits[a.name] ?: base.getValue(a.name)
    fun was(a: Acct) = base.getValue(a.name)
    fun set(a: Acct, x: Long) { if (x == base[a.name]) edits.remove(a.name) else edits[a.name] = x }
    fun changed(a: Acct) = a.name in edits
    fun net() = netOf(Sample.accounts.associate { it.name to v(it) })
    fun save() = book.save(month, Sample.accounts.associate { it.name to v(it) })
    val wasLabel get() = if (book.isRecorded(month)) "was" else MONTHS[book.latestBefore(month)!!].take(3)
}

// ── Inputs ──────────────────────────────────────────────────────────────────────

/** Digits → Indian grouping while typing, with a correct cursor mapping. */
object IndianGrouping : VisualTransformation {
    fun group(d: String): String {
        if (d.length <= 3) return d
        val last3 = d.takeLast(3); var rest = d.dropLast(3); val parts = mutableListOf<String>()
        while (rest.length > 2) { parts.add(0, rest.takeLast(2)); rest = rest.dropLast(2) }
        if (rest.isNotEmpty()) parts.add(0, rest)
        return parts.joinToString(",") + "," + last3
    }

    override fun filter(text: AnnotatedString): TransformedText {
        val out = group(text.text)
        return TransformedText(AnnotatedString(out), object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset == 0) return 0
                var digits = 0
                out.forEachIndexed { i, c -> if (c.isDigit()) { digits++; if (digits == offset) return i + 1 } }
                return out.length
            }
            override fun transformedToOriginal(offset: Int) = out.take(offset).count { it.isDigit() }
        })
    }
}

fun applyKey(cur: Long, key: String, fresh: Boolean): Long {
    val c = if (fresh && key != "⌫") 0L else cur
    return when (key) {
        "⌫" -> if (fresh) 0L else c / 10
        "00" -> if (c > 99_99_99_99_999L) c else c * 100
        else -> if (c > 9_99_99_99_99_999L) c else c * 10 + key.toLong()
    }
}

@Composable
fun Numpad(onKey: (String) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalLP.current
    Column(modifier) {
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("00", "0", "⌫")).forEach { row ->
            Row {
                row.forEach { k ->
                    Box(Modifier.weight(1f).height(60.dp).clickable { onKey(k) }, contentAlignment = Alignment.Center) {
                        Text(k, style = Ty.body().copy(fontSize = 26.sp, color = if (k == "⌫") p.muted else p.ink))
                    }
                }
            }
        }
    }
}

/** Square-cornered ink button (Ledger primary action). */
@Composable
fun InkButton(text: String, modifier: Modifier = Modifier, outlined: Boolean = false, onClick: () -> Unit) {
    val p = LocalLP.current
    Box(
        modifier.height(56.dp)
            .then(if (outlined) Modifier.border(1.dp, p.ink) else Modifier.background(p.ink))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Ty.body().copy(color = if (outlined) p.ink else p.paper, fontWeight = FontWeight.SemiBold))
    }
}
