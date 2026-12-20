// ┌──────────────────────────────────────────────────────────────────────────────┐
// │ PROTOTYPE — throwaway. Lives only on branch `prototype/dashboard`.          │
// │ Answers the wayfinder ticket "What does the dashboard show?" (#8).          │
// │ Three structurally different home dashboards in the chosen Ledger style:   │
// │   A  Front page — one long read: trend, owned/owed, members, types, movers │
// │   B  Lens       — Household/Member tabs re-scope every figure and chart    │
// │   C  Statement  — the month as a statement: opening → movers → closing,    │
// │                   then month/type/member tables instead of charts          │
// │ Data: Jan–Dec 2026 recorded except July (empty month), in memory.          │
// │ Launch:  adb shell am start -n io.github.sarathm1.networth/.MainActivity     │
// │            --es variant B                                                     │
// └──────────────────────────────────────────────────────────────────────────────┘
package io.github.sarathm1.networth.prototype.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.Acct
import io.github.sarathm1.networth.prototype.Sample
import io.github.sarathm1.networth.prototype.Side
import io.github.sarathm1.networth.prototype.SwitcherReserve
import io.github.sarathm1.networth.prototype.update.Book
import io.github.sarathm1.networth.prototype.update.CURRENT
import io.github.sarathm1.networth.prototype.update.InkButton
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.Ty
import kotlin.math.abs

const val ALL = "Household"
val LENSES = listOf(ALL) + Sample.members

/** Jan–Nov from the update prototype's book (July empty) plus a recorded December. */
fun demoBook() = Book().apply {
    val dec = snapshots.getValue(10).toMutableMap()
    dec["Index funds"] = 29_31_450; dec["PPF"] = 12_95_000; dec["Home loan"] = 41_82_000
    dec["HDFC savings"] = 2_10_000; dec["Credit card"] = 31_200; dec["Gold"] = 6_04_000
    save(CURRENT, dec)
}

/** Ownership Share of an Account counted for a lens (Joint = equal split). */
fun share(a: Acct, who: String) = when {
    who == ALL -> 1.0
    a.owner == "Joint" -> 0.5
    a.owner == who -> 1.0
    else -> 0.0
}

fun Book.valueOf(a: Acct, m: Int, who: String): Long = ((snapshots.getValue(m).getValue(a.name)) * share(a, who)).toLong()
fun Book.signed(a: Acct, m: Int, who: String) = valueOf(a, m, who).let { if (a.side == Side.Asset) it else -it }
fun Book.net(m: Int, who: String = ALL) = Sample.accounts.sumOf { signed(it, m, who) }
fun Book.total(m: Int, side: Side, who: String = ALL) = Sample.accounts.filter { it.side == side }.sumOf { valueOf(it, m, who) }
fun Book.recorded() = (0..CURRENT).filter { it in snapshots }
fun Book.latest() = recorded().last()
fun Book.series(who: String): List<Long?> = (0..CURRENT).map { if (it in snapshots) net(it, who) else null }

fun Book.byType(m: Int, side: Side, who: String = ALL): List<Pair<String, Long>> =
    Sample.accounts.filter { it.side == side && share(it, who) > 0 }.groupBy { it.type }
        .map { (t, l) -> t to l.sumOf { valueOf(it, m, who) } }.sortedByDescending { it.second }

/** Accounts whose value changed since the previous recorded month, biggest first (signed for net worth). */
fun Book.movers(m: Int, who: String = ALL): List<Pair<Acct, Long>> {
    val prev = latestBefore(m) ?: return emptyList()
    return Sample.accounts.filter { share(it, who) > 0 }
        .map { it to (signed(it, m, who) - signed(it, prev, who)) }
        .filter { it.second != 0L }.sortedByDescending { abs(it.second) }
}

fun signedRs(d: Long) = (if (d > 0) "+" else if (d < 0) "−" else "") + "₹" + io.github.sarathm1.networth.prototype.groupIndian(abs(d))

enum class Gap { Bridge, Break }

/**
 * Month-by-month net worth. Empty months either get a dashed bridge with a hollow marker
 * (Gap.Bridge) or simply break the line (Gap.Break).
 */
@Composable
fun TrendChart(values: List<Long?>, gap: Gap, modifier: Modifier = Modifier, height: Dp = 150.dp) {
    val p = LocalLP.current
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val known = values.filterNotNull()
            val min = known.min().toFloat(); val max = known.max().toFloat()
            val slot = size.width / values.size
            val padY = 10.dp.toPx()
            fun x(i: Int) = slot * (i + 0.5f)
            fun y(v: Float) = padY + (1 - (v - min) / (max - min)) * (size.height - 2 * padY)
            listOf(0f, .5f, 1f).forEach { f ->
                drawLine(p.rule, Offset(0f, size.height * f), Offset(size.width, size.height * f), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
            }
            val line = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round)
            var last: Int? = null
            values.forEachIndexed { i, v ->
                if (v == null) return@forEachIndexed
                val l = last
                if (l != null) {
                    val a = Offset(x(l), y(values[l]!!.toFloat())); val b = Offset(x(i), y(v.toFloat()))
                    if (i - l == 1) drawLine(p.ink, a, b, line.width, cap = StrokeCap.Round)
                    else if (gap == Gap.Bridge) {
                        drawLine(p.muted, a, b, 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                        for (g in l + 1 until i) {
                            val t = (g - l).toFloat() / (i - l)
                            drawCircle(p.paper, 4.dp.toPx(), Offset(x(g), a.y + (b.y - a.y) * t))
                            drawCircle(p.muted, 4.dp.toPx(), Offset(x(g), a.y + (b.y - a.y) * t), style = Stroke(1.2.dp.toPx()))
                        }
                    }
                }
                drawCircle(p.ink, 2.2.dp.toPx(), Offset(x(i), y(v.toFloat())))
                last = i
            }
            last?.let { drawCircle(p.gain, 5.dp.toPx(), Offset(x(it), y(values[it]!!.toFloat()))) }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            values.forEachIndexed { i, v ->
                Text(
                    io.github.sarathm1.networth.prototype.update.MONTHS[i].take(1),
                    style = Ty.caps().copy(fontSize = 10.sp, color = if (v == null) p.rule else p.muted, textAlign = TextAlign.Center),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Label · value rows each with a thin proportional bar underneath. */
@Composable
fun BarTable(rows: List<Pair<String, Long>>, color: Color, note: (Long) -> String? = { null }) {
    val p = LocalLP.current
    val max = rows.maxOfOrNull { abs(it.second) }?.coerceAtLeast(1) ?: 1
    rows.forEach { (label, v) ->
        Column(Modifier.padding(vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(label, style = Ty.body().copy(fontSize = 15.sp), modifier = Modifier.weight(1f))
                note(v)?.let { Text(it, style = Ty.body().copy(fontSize = 13.sp, color = p.muted)); Spacer(Modifier.padding(start = 10.dp)) }
                Text("₹" + io.github.sarathm1.networth.prototype.groupIndian(abs(v)), style = Ty.body().copy(fontSize = 15.sp, color = color))
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(3.dp).background(p.rule)) {
                Box(Modifier.fillMaxWidth(abs(v).toFloat() / max).height(3.dp).background(color))
            }
        }
    }
}

/** Pinned "Update <month>" action above the prototype switcher. */
@Composable
fun PinnedAction(text: String, modifier: Modifier = Modifier) {
    val p = LocalLP.current
    Column(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(p.paper.copy(alpha = 0f), p.paper, p.paper)))
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = SwitcherReserve),
    ) { InkButton(text, Modifier.fillMaxWidth()) {} }
}

@Composable
fun Paper(content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) =
    Box(Modifier.fillMaxSize().background(LocalLP.current.paper)) { content() }
