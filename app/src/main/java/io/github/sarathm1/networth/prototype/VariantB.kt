// PROTOTYPE — throwaway (branch prototype/visual-style). Variant B: "Ledger".
// Fixed paper-and-ink palette (ignores wallpaper), DM Serif Display numerals + Inter,
// no cards: hairline rules, small-caps labels, accounting-style (parentheses) Liabilities.
package io.github.sarathm1.networth.prototype

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.R

private data class LedgerPalette(
    val paper: Color, val ink: Color, val muted: Color, val rule: Color, val gain: Color, val owe: Color,
)

private val LedgerLight = LedgerPalette(
    paper = Color(0xFFF5F0E6), ink = Color(0xFF1C2320), muted = Color(0xFF6E6B60),
    rule = Color(0xFFD9D0BE), gain = Color(0xFF1F5A43), owe = Color(0xFFA2382B),
)
private val LedgerDark = LedgerPalette(
    paper = Color(0xFF121512), ink = Color(0xFFECE6D8), muted = Color(0xFF9A9585),
    rule = Color(0xFF2E322C), gain = Color(0xFF86C9A5), owe = Color(0xFFE39080),
)

private val Serif = FontFamily(Font(R.font.dm_serif_display))

private fun inter(w: Int) = Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
private val Inter = FontFamily(inter(400), inter(500), inter(600))

@Composable
fun VariantB(dark: Boolean) {
    val p = if (dark) LedgerDark else LedgerLight
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val body = TextStyle(fontFamily = Inter, color = p.ink, fontSize = 15.sp, fontFeatureSettings = "tnum")
    val caps = body.copy(fontSize = 11.sp, letterSpacing = 0.14.em, color = p.muted, fontWeight = FontWeight.Medium)

    @Composable fun serifMoney(n: Long, size: TextUnit, color: Color, accounting: Boolean = false) {
        // DM Serif Display has no ₹ glyph, so the symbol is set in Inter, a touch smaller and raised.
        val r = rupees(n)
        Text(
            buildAnnotatedString {
                if (accounting) append("(")
                withStyle(SpanStyle(fontFamily = Inter, fontSize = size * 0.62f, fontWeight = FontWeight.Medium)) { append("₹ ") }
                append(r.removePrefix("₹"))
                if (accounting) append(")")
            },
            style = TextStyle(fontFamily = Serif, fontSize = size, color = color, fontFeatureSettings = "tnum", lineHeight = size * 1.1f),
        )
    }

    @Composable fun rule() = Box(Modifier.fillMaxWidth().height(1.dp).background(p.rule))

    @Composable fun section(title: String, total: Long, liability: Boolean) {
        Spacer(Modifier.height(36.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(title, style = TextStyle(fontFamily = Serif, fontSize = 26.sp, color = p.ink), modifier = Modifier.weight(1f))
            Text(
                if (liability) "(${rupees(total)})" else rupees(total),
                style = body.copy(color = if (liability) p.owe else p.muted, fontWeight = FontWeight.Medium),
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(2.dp).background(p.ink))
    }

    @Composable fun row(a: Acct) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(a.name, style = body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(3.dp))
                Text("${a.type} · ${a.owner}".uppercase(), style = caps.copy(fontSize = 10.sp))
            }
            val liab = a.side == Side.Liability
            Text(
                if (liab) "(${rupees(a.value)})" else rupees(a.value),
                style = body.copy(fontSize = 16.sp, color = if (liab) p.owe else p.ink),
            )
        }
        rule()
    }

    Box(Modifier.fillMaxSize().background(p.paper)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = top + 20.dp, bottom = 180.dp),
        ) {
            item {
                Row {
                    Text("THE HOUSEHOLD LEDGER", style = caps, modifier = Modifier.weight(1f))
                    Text("DEC 2026", style = caps)
                }
                Spacer(Modifier.height(10.dp))
                rule()
                Spacer(Modifier.height(28.dp))
                Text("Net worth", style = body.copy(color = p.muted))
                Spacer(Modifier.height(4.dp))
                serifMoney(Sample.net, 50.sp, p.ink)
                Spacer(Modifier.height(8.dp))
                Text(
                    "↑ ${rupees(Sample.delta)}  ·  ${"%.1f".format(Sample.deltaPct)}% since November",
                    style = body.copy(color = p.gain, fontWeight = FontWeight.Medium),
                )
            }
            item {
                Spacer(Modifier.height(28.dp))
                Box(Modifier.fillMaxWidth().height(150.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        listOf(0f, .5f, 1f).forEach { f ->
                            drawLine(
                                p.rule, Offset(0f, size.height * f), Offset(size.width, size.height * f), 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)),
                            )
                        }
                    }
                    LineChart(
                        Sample.history, p.ink, Modifier.fillMaxSize(),
                        fill = Brush.verticalGradient(listOf(p.ink.copy(alpha = .06f), Color.Transparent)),
                        stroke = 1.5.dp, lastDot = p.gain,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Sample.monthLabels.forEach { Text(it.take(1), style = caps.copy(fontSize = 10.sp)) }
                }
            }
            item {
                Spacer(Modifier.height(28.dp))
                rule()
                Row(Modifier.fillMaxWidth().height(96.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("OWNED", style = caps)
                        Spacer(Modifier.height(4.dp))
                        serifMoney(Sample.totalAssets, 24.sp, p.ink)
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 16.dp).background(p.rule))
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f)) {
                        Text("OWED", style = caps)
                        Spacer(Modifier.height(4.dp))
                        serifMoney(Sample.totalLiabilities, 24.sp, p.owe, accounting = true)
                    }
                }
                rule()
            }
            item {
                Spacer(Modifier.height(36.dp))
                Text("By member", style = TextStyle(fontFamily = Serif, fontSize = 26.sp, color = p.ink))
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(p.ink))
                Sample.members.forEach { m ->
                    val v = Sample.memberNet(m)
                    Column(Modifier.padding(vertical = 14.dp)) {
                        Row {
                            Text(m, style = body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                            Text(rupees(v), style = body.copy(fontSize = 16.sp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().height(3.dp).background(p.rule)) {
                            Box(Modifier.fillMaxWidth(v.toFloat() / Sample.net).height(3.dp).background(p.gain))
                        }
                    }
                    rule()
                }
            }
            item { section("Assets", Sample.totalAssets, false) }
            Sample.assets.forEach { a -> item { row(a) } }
            item { section("Liabilities", Sample.totalLiabilities, true) }
            Sample.liabilities.forEach { a -> item { row(a) } }
        }

        // Pinned primary action, sits above the prototype switcher.
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(p.paper.copy(alpha = 0f), p.paper, p.paper)))
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = SwitcherReserve),
        ) {
            Box(
                Modifier.fillMaxWidth().height(56.dp).background(p.ink).border(1.dp, p.ink),
                contentAlignment = Alignment.Center,
            ) {
                Text("Record December  →", style = body.copy(color = p.paper, fontWeight = FontWeight.SemiBold, letterSpacing = 0.02.em))
            }
        }
    }
}
