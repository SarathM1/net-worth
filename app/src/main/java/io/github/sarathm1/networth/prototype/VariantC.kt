// PROTOTYPE — throwaway (branch prototype/visual-style). Variant C: "Vault".
// Dark-first fintech look: fixed navy/indigo/lime palette, Space Grotesk throughout,
// gradient hero with month bars, allocation strip, 2-column tiles, Member switcher.
package io.github.sarathm1.networth.prototype

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.R

private data class VaultPalette(
    val bg: Color, val surface: Color, val surfaceHi: Color, val text: Color, val muted: Color,
    val accent: Color, val onAccent: Color, val owe: Color, val heroA: Color, val heroB: Color,
    val buckets: List<Color>,
)

private val VaultDark = VaultPalette(
    bg = Color(0xFF0B1020), surface = Color(0xFF151B2E), surfaceHi = Color(0xFF1E2640),
    text = Color(0xFFEEF0F8), muted = Color(0xFF8A93B0), accent = Color(0xFFC8F169), onAccent = Color(0xFF0B1020),
    owe = Color(0xFFFF7A6B), heroA = Color(0xFF4B3BD6), heroB = Color(0xFF7A2FB8),
    buckets = listOf(Color(0xFF7C7CFF), Color(0xFFC8F169), Color(0xFF4FD1C5), Color(0xFFFFC857), Color(0xFFB794F6)),
)
private val VaultLight = VaultPalette(
    bg = Color(0xFFF3F4F9), surface = Color(0xFFFFFFFF), surfaceHi = Color(0xFFE8EAF3),
    text = Color(0xFF0B1020), muted = Color(0xFF5D6582), accent = Color(0xFFC8F169), onAccent = Color(0xFF0B1020),
    owe = Color(0xFFD9483A), heroA = Color(0xFF3B2FC9), heroB = Color(0xFF6D28B0),
    buckets = listOf(Color(0xFF5B5BF6), Color(0xFF8DBF2E), Color(0xFF14A79B), Color(0xFFE0A82E), Color(0xFF9F6EF0)),
)

private fun grotesk(w: Int) = Font(R.font.space_grotesk, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
private val Grotesk = FontFamily(grotesk(400), grotesk(500), grotesk(700))

@Composable
fun VariantC(dark: Boolean) {
    val p = if (dark) VaultDark else VaultLight
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val t = TextStyle(fontFamily = Grotesk, color = p.text, fontSize = 15.sp, fontFeatureSettings = "tnum")
    var who by rememberSaveable { mutableStateOf("Household") }
    val shown = if (who == "Household") Sample.net else Sample.memberNet(who)

    Box(Modifier.fillMaxSize().background(p.bg)) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = top + 16.dp, bottom = 200.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Good evening", style = t.copy(color = p.muted, fontSize = 14.sp))
                        Text("Arun & Meera", style = t.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold))
                    }
                    Box(Modifier.size(44.dp).clip(CircleShape).background(p.surfaceHi), contentAlignment = Alignment.Center) {
                        Text("A·M", style = t.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }
            item {
                Row(Modifier.clip(RoundedCornerShape(50)).background(p.surface).padding(4.dp)) {
                    listOf("Household", *Sample.members.toTypedArray()).forEach { m ->
                        val sel = m == who
                        Box(
                            Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(50))
                                .background(if (sel) p.text else Color.Transparent).clickable { who = m },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(m, style = t.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (sel) p.bg else p.muted))
                        }
                    }
                }
            }
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(p.heroA, p.heroB)))
                        .padding(22.dp),
                ) {
                    Text("Net worth · Dec 2026", style = t.copy(color = Color.White.copy(alpha = .75f), fontSize = 14.sp))
                    Spacer(Modifier.height(6.dp))
                    Text(rupees(shown), style = t.copy(color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em))
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.clip(RoundedCornerShape(50)).background(p.accent).padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(
                            "▲ ${rupees(Sample.delta)}  ${"%.1f".format(Sample.deltaPct)}%",
                            style = t.copy(color = p.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Canvas(Modifier.fillMaxWidth().height(72.dp)) {
                        val h = Sample.history; val min = h.min() * 0.92f; val max = h.max().toFloat()
                        val gap = 6.dp.toPx(); val w = (size.width - gap * (h.size - 1)) / h.size
                        h.forEachIndexed { i, v ->
                            val bh = (v - min) / (max - min) * size.height
                            drawRoundRect(
                                if (i == h.lastIndex) p.accent else Color.White.copy(alpha = .28f),
                                topLeft = Offset(i * (w + gap), size.height - bh), size = Size(w, bh),
                                cornerRadius = CornerRadius(w / 2, w / 2),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Sample.monthLabels.forEach {
                            Text(it.take(1), style = t.copy(color = Color.White.copy(alpha = .6f), fontSize = 10.sp))
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(
                        Triple("You own", rupees(Sample.totalAssets), p.text),
                        Triple("You owe", "−" + rupees(Sample.totalLiabilities), p.owe),
                    ).forEach { (label, v, c) ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(p.surface).padding(16.dp)) {
                            Text(label, style = t.copy(color = p.muted, fontSize = 13.sp))
                            Spacer(Modifier.height(4.dp))
                            Text(v, style = t.copy(color = c, fontSize = 19.sp, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item {
                val groups = Sample.assets.groupBy(Sample::bucket).mapValues { (_, v) -> v.sumOf { it.value } }
                    .entries.sortedByDescending { it.value }
                Column(Modifier.clip(RoundedCornerShape(20.dp)).background(p.surface).padding(16.dp)) {
                    Text("Where it sits", style = t.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold))
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(50)), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        groups.forEachIndexed { i, e ->
                            Box(Modifier.weight(e.value.toFloat()).height(14.dp).background(p.buckets[i % p.buckets.size]))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    groups.chunked(2).forEachIndexed { r, pair ->
                        Row(Modifier.padding(vertical = 4.dp)) {
                            pair.forEachIndexed { c, e ->
                                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(p.buckets[(r * 2 + c) % p.buckets.size]))
                                    Spacer(Modifier.width(8.dp))
                                    Text(e.key, style = t.copy(fontSize = 13.sp, color = p.muted), modifier = Modifier.weight(1f))
                                    Text("${e.value * 100 / Sample.totalAssets}%", style = t.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium))
                                    Spacer(Modifier.width(12.dp))
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("Accounts", style = t.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                    Text("${Sample.accounts.size}", style = t.copy(color = p.muted))
                }
            }
            Sample.accounts.chunked(2).forEach { pair ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { a -> Tile(a, p, t, Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(p.bg.copy(alpha = 0f), p.bg, p.bg)))
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = SwitcherReserve),
        ) {
            Box(
                Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(50)).background(p.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text("Log December  →", style = t.copy(color = p.onAccent, fontSize = 17.sp, fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun Tile(a: Acct, p: VaultPalette, t: TextStyle, modifier: Modifier) {
    val liab = a.side == Side.Liability
    Column(
        modifier.clip(RoundedCornerShape(20.dp))
            .background(if (liab) p.owe.copy(alpha = .12f) else p.surface)
            .padding(16.dp),
    ) {
        Box(Modifier.clip(RoundedCornerShape(50)).background(if (liab) p.owe.copy(alpha = .18f) else p.surfaceHi).padding(horizontal = 8.dp, vertical = 3.dp)) {
            Text(a.type, style = t.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = if (liab) p.owe else p.muted), maxLines = 1)
        }
        Spacer(Modifier.height(14.dp))
        Text(a.name, style = t.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(a.owner, style = t.copy(fontSize = 12.sp, color = p.muted))
        Spacer(Modifier.height(10.dp))
        Text(
            (if (liab) "−" else "") + rupees(a.value),
            style = t.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (liab) p.owe else p.text),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
