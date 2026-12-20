// PROTOTYPE — throwaway (branch prototype/dashboard). Variant B: "Lens".
// Household / Member tabs at the top re-scope every figure (Ownership Shares applied):
// net worth, trend (empty month breaks the line), a composition bar by Account Type,
// and the Account list with each Member's share.
package io.github.sarathm1.networth.prototype.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
fun DashB(book: Book) {
    val p = LocalLP.current
    var who by rememberSaveable { mutableStateOf(ALL) }
    val m = book.latest(); val prev = book.latestBefore(m)
    val tones = listOf(p.gain, p.gain.copy(alpha = .72f), p.gain.copy(alpha = .5f), p.gain.copy(alpha = .32f), p.ink.copy(alpha = .55f), p.ink.copy(alpha = .35f), p.ink.copy(alpha = .2f), p.rule)
    val oweTones = listOf(p.owe, p.owe.copy(alpha = .6f), p.owe.copy(alpha = .3f))
    Paper {
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp, bottom = 190.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    LENSES.forEach { l ->
                        val sel = l == who
                        Column(Modifier.clickable { who = l }.padding(vertical = 8.dp)) {
                            Text(l, style = Ty.serif(22.sp).copy(color = if (sel) p.ink else p.muted))
                            Spacer(Modifier.height(4.dp))
                            Box(Modifier.width(if (sel) 28.dp else 0.dp).height(2.dp).background(p.ink))
                        }
                    }
                }
                Rule()
                Spacer(Modifier.height(24.dp))
                Text(if (who == ALL) "Household net worth · ${MONTHS[m]}" else "$who's net worth · ${MONTHS[m]}", style = Ty.body().copy(color = p.muted))
                SerifMoney(book.net(m, who), 46.sp)
                DeltaLine(book.net(m, who), prev?.let { book.net(it, who) }, prev?.let { MONTHS[it] })
                if (who != ALL) {
                    Text("Own Accounts in full, Joint Accounts at 50%", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
                }
                Spacer(Modifier.height(24.dp))
                TrendChart(book.series(who), Gap.Break, height = 130.dp)
                Spacer(Modifier.height(6.dp))
                Text("July not recorded — gap left in the line", style = Ty.body().copy(fontSize = 12.sp, color = p.muted))
            }
            item {
                Heading("Composition", "")
                Composition("Owned", book.byType(m, Side.Asset, who), tones, p.ink)
                Spacer(Modifier.height(20.dp))
                Composition("Owed", book.byType(m, Side.Liability, who), oweTones, p.owe)
            }
            item { Heading("Accounts", if (who == ALL) "${Sample.accounts.size}" else "$who's share") }
            Sample.accounts.filter { share(it, who) > 0 }.forEach { a ->
                item {
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.name, style = Ty.body().copy(fontSize = 15.sp, fontWeight = FontWeight.Medium))
                            Text(
                                "${a.type} · ${a.owner}".uppercase() + if (share(a, who) < 1) "  ·  50% OF ${rs(book.valueOf(a, m, ALL))}" else "",
                                style = Ty.caps().copy(fontSize = 10.sp),
                            )
                        }
                        Text(rs(book.valueOf(a, m, who)), style = Ty.body().copy(fontSize = 15.sp, color = if (a.side == Side.Liability) p.owe else p.ink))
                    }
                    Rule()
                }
            }
        }
        PinnedAction("Update ${MONTHS[m]}  →", Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Composition(label: String, rows: List<Pair<String, Long>>, tones: List<Color>, valueColor: Color) {
    val p = LocalLP.current
    val total = rows.sumOf { it.second }.coerceAtLeast(1)
    Row(verticalAlignment = Alignment.Bottom) {
        Text(label.uppercase(), style = Ty.caps(), modifier = Modifier.weight(1f))
        Text(rs(total), style = Ty.body().copy(color = valueColor, fontWeight = FontWeight.Medium))
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().height(14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { i, (_, v) -> Box(Modifier.weight(v.toFloat().coerceAtLeast(1f)).height(14.dp).background(tones[i % tones.size])) }
    }
    Spacer(Modifier.height(10.dp))
    rows.forEachIndexed { i, (t, v) ->
        Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(tones[i % tones.size]))
            Spacer(Modifier.width(10.dp))
            Text(t, style = Ty.body().copy(fontSize = 14.sp), modifier = Modifier.weight(1f))
            Text("${v * 100 / total}%", style = Ty.body().copy(fontSize = 13.sp, color = p.muted))
            Spacer(Modifier.width(14.dp))
            Text(rs(v), style = Ty.body().copy(fontSize = 14.sp), modifier = Modifier.width(110.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
    }
}
