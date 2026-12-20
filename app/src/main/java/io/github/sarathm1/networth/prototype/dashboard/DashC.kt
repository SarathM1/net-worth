// PROTOTYPE — throwaway (branch prototype/dashboard). Variant C: "Statement".
// The latest month as a bank-style statement: opening net worth → each Account that
// moved → closing net worth. Then tables instead of charts: twelve months (empty month
// is a row of its own), holdings by type with change, and Members.
package io.github.sarathm1.networth.prototype.dashboard

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.Sample
import io.github.sarathm1.networth.prototype.Side
import io.github.sarathm1.networth.prototype.update.Book
import io.github.sarathm1.networth.prototype.update.LocalLP
import io.github.sarathm1.networth.prototype.update.MONTHS
import io.github.sarathm1.networth.prototype.update.Rule
import io.github.sarathm1.networth.prototype.update.SerifMoney
import io.github.sarathm1.networth.prototype.update.Ty
import io.github.sarathm1.networth.prototype.update.rs

@Composable
fun DashC(book: Book) {
    val p = LocalLP.current
    val m = book.latest(); val prev = book.latestBefore(m)!!
    val movers = book.movers(m)
    Paper {
        LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp, bottom = 190.dp)) {
            item {
                Text("STATEMENT", style = Ty.caps())
                Text("${MONTHS[m]} 2026", style = Ty.serif(38.sp))
                Spacer(Modifier.height(20.dp))
                Rule(heavy = true)
                Line("Net worth, end of ${MONTHS[prev]}", rs(book.net(prev)), Ty.body().copy(color = p.muted))
                Rule()
                movers.forEach { (a, d) ->
                    Line(a.name, signedRs(d), Ty.body().copy(color = if (d > 0) p.gain else p.owe), indent = 12.dp)
                }
                Line("${Sample.accounts.size - movers.size} other Accounts", "unchanged", Ty.body().copy(color = p.muted), indent = 12.dp)
                Rule(heavy = true)
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Net worth, end of ${MONTHS[m]}", style = Ty.body().copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                    SerifMoney(book.net(m), 26.sp)
                }
                Rule(heavy = true)
            }
            item {
                Heading("Twelve months", "net worth · change")
                book.series(ALL).withIndex().reversed().forEach { (i, v) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(MONTHS[i], style = Ty.body().copy(color = if (v == null) p.muted else p.ink), modifier = Modifier.weight(1f))
                        if (v == null) {
                            Text("not recorded", style = Ty.body().copy(color = p.muted, fontSize = 13.sp))
                        } else {
                            val before = book.latestBefore(i)
                            Text(rs(v), style = Ty.body(), modifier = Modifier.width(130.dp), textAlign = TextAlign.End)
                            val d = before?.let { v - book.net(it) }
                            Text(
                                when { d == null -> "—"; before != i - 1 -> signedRs(d) + "*"; else -> signedRs(d) },
                                style = Ty.body().copy(fontSize = 13.sp, color = when { d == null || d == 0L -> p.muted; d > 0 -> p.gain; else -> p.owe }),
                                modifier = Modifier.width(110.dp), textAlign = TextAlign.End,
                            )
                        }
                    }
                    Rule()
                }
                Spacer(Modifier.height(6.dp))
                Text("* change since the last recorded month (July is empty)", style = Ty.body().copy(fontSize = 12.sp, color = p.muted))
            }
            item {
                Heading("Holdings by type", "value · change")
                listOf(Side.Asset, Side.Liability).forEach { side ->
                    val now = book.byType(m, side).toMap(); val before = book.byType(prev, side).toMap()
                    now.forEach { (t, v) ->
                        val d = v - (before[t] ?: 0)
                        Row(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
                            Text(t, style = Ty.body(), modifier = Modifier.weight(1f))
                            Text(rs(v), style = Ty.body().copy(color = if (side == Side.Liability) p.owe else p.ink), modifier = Modifier.width(130.dp), textAlign = TextAlign.End)
                            Text(if (d == 0L) "—" else signedRs(d), style = Ty.body().copy(fontSize = 13.sp, color = if (d == 0L) p.muted else p.ink),
                                modifier = Modifier.width(110.dp), textAlign = TextAlign.End)
                        }
                        Rule()
                    }
                    if (side == Side.Asset) Spacer(Modifier.height(14.dp))
                }
            }
            item {
                Heading("Members", "net worth · share")
                Sample.members.forEach { who ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
                        Text(who, style = Ty.body(), modifier = Modifier.weight(1f))
                        Text(rs(book.net(m, who)), style = Ty.body(), modifier = Modifier.width(130.dp), textAlign = TextAlign.End)
                        Text("${book.net(m, who) * 100 / book.net(m)}%", style = Ty.body().copy(fontSize = 13.sp, color = p.muted), modifier = Modifier.width(110.dp), textAlign = TextAlign.End)
                    }
                    Rule()
                }
            }
        }
        PinnedAction("Update ${MONTHS[m]}  →", Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Line(label: String, value: String, valueStyle: TextStyle, indent: Dp = 0.dp) {
    Row(Modifier.fillMaxWidth().padding(start = indent, top = 10.dp, bottom = 10.dp)) {
        Text(label, style = Ty.body().copy(fontSize = 15.sp), modifier = Modifier.weight(1f))
        Text(value, style = valueStyle.copy(fontSize = 15.sp))
    }
}
