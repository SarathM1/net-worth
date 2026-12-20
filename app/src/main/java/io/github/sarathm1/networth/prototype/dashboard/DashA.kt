// PROTOTYPE — throwaway (branch prototype/dashboard). Variant A: "Front page".
// One long Household read: net worth + change, 12-month trend (empty month bridged),
// owned/owed, by Member, by Account Type (Assets and Liabilities), what moved.
package io.github.sarathm1.networth.prototype.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.Sample
import io.github.sarathm1.networth.prototype.Side
import io.github.sarathm1.networth.prototype.update.Book
import io.github.sarathm1.networth.prototype.update.DeltaLine
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.MONTHS
import io.github.sarathm1.networth.prototype.update.Rule
import io.github.sarathm1.networth.prototype.update.SerifMoney
import io.github.sarathm1.networth.prototype.update.Ty
import io.github.sarathm1.networth.prototype.update.rs

@Composable
fun DashA(book: Book) {
    val p = LocalLP.current
    val m = book.latest(); val prev = book.latestBefore(m)
    val first = book.recorded().first()
    Paper {
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp, bottom = 190.dp)) {
            item {
                Row {
                    Text("THE HOUSEHOLD LEDGER", style = Ty.caps(), modifier = Modifier.weight(1f))
                    Text("${MONTHS[m].take(3).uppercase()} 2026", style = Ty.caps())
                }
                Spacer(Modifier.height(10.dp)); Rule(); Spacer(Modifier.height(28.dp))
                Text("Net worth", style = Ty.body().copy(color = p.muted))
                SerifMoney(book.net(m), 50.sp)
                Spacer(Modifier.height(6.dp))
                DeltaLine(book.net(m), prev?.let { book.net(it) }, prev?.let { MONTHS[it] })
                Spacer(Modifier.height(2.dp))
                DeltaLine(book.net(m), book.net(first), "${MONTHS[first]} (12 months)", Ty.body().copy(fontSize = 13.sp))
            }
            item {
                Spacer(Modifier.height(28.dp))
                TrendChart(book.series(ALL), Gap.Bridge)
                Spacer(Modifier.height(8.dp))
                Text("○ July has no Snapshot — the dashed line only bridges it.", style = Ty.body().copy(fontSize = 12.sp, color = p.muted))
            }
            item {
                Spacer(Modifier.height(28.dp)); Rule()
                Row(Modifier.fillMaxWidth().height(96.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("OWNED", style = Ty.caps()); Spacer(Modifier.height(4.dp)); SerifMoney(book.total(m, Side.Asset), 22.sp) }
                    Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 16.dp).background(p.rule))
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f)) { Text("OWED", style = Ty.caps()); Spacer(Modifier.height(4.dp)); SerifMoney(book.total(m, Side.Liability), 22.sp, p.owe, negative = false) }
                }
                Rule()
            }
            item {
                Heading("By member", "Joint Accounts split equally")
                val hh = book.net(m)
                BarTable(Sample.members.map { it to book.net(m, it) }, p.gain) { v -> "${v * 100 / hh}%" }
            }
            item {
                Heading("Assets by type", rs(book.total(m, Side.Asset)))
                BarTable(book.byType(m, Side.Asset), p.ink) { v -> "${v * 100 / book.total(m, Side.Asset)}%" }
                Heading("Liabilities by type", rs(book.total(m, Side.Liability)))
                BarTable(book.byType(m, Side.Liability), p.owe)
            }
            item {
                Heading("What moved", "since ${prev?.let { MONTHS[it] } ?: "—"}")
                book.movers(m).forEach { (a, d) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        Text(a.name, style = Ty.body().copy(fontSize = 15.sp), modifier = Modifier.weight(1f))
                        Text(signedRs(d), style = Ty.body().copy(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = if (d > 0) p.gain else p.owe))
                    }
                    Rule()
                }
                Spacer(Modifier.height(8.dp))
                Text("${Sample.accounts.size - book.movers(m).size} Accounts unchanged", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
            }
        }
        PinnedAction("Update ${MONTHS[m]}  →", Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
fun Heading(title: String, aside: String) {
    val p = LocalLP.current
    Spacer(Modifier.height(36.dp))
    Row(verticalAlignment = Alignment.Bottom) {
        Text(title, style = Ty.serif(24.sp), modifier = Modifier.weight(1f))
        Text(aside, style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
    }
    Spacer(Modifier.height(10.dp))
    Rule(heavy = true)
}
