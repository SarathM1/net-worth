// PROTOTYPE — throwaway (branch prototype/monthly-update). Variant C: "Review & tap".
// A month strip on top (filled = recorded, hollow = empty), the live net worth, then a
// read-only list of every Account; tapping a row opens a bottom sheet with a keypad.
// Changed rows show old → new with a margin mark. Save is pinned at the bottom.
package io.github.sarathm1.networth.prototype.update

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.Acct
import io.github.sarathm1.networth.prototype.Sample
import io.github.sarathm1.networth.prototype.Side
import io.github.sarathm1.networth.prototype.SwitcherReserve
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateC(book: Book) {
    val p = LocalLP.current
    var month by remember { mutableIntStateOf(CURRENT) }
    val session = remember(month, book.snapshots[month]) { Session(month, book) }
    var editing by remember { mutableStateOf<Acct?>(null) }
    var saved by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(saved) { if (saved != null) { delay(2500); saved = null } }
    val strip = rememberLazyListState(initialFirstVisibleItemIndex = CURRENT - 3)

    Box(Modifier.fillMaxSize().background(p.paper)) {
        LazyColumn(
            contentPadding = PaddingValues(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp, bottom = 240.dp),
        ) {
            item {
                LazyRow(state = strip, contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CURRENT + 1) { m ->
                        val sel = m == month; val rec = book.isRecorded(m)
                        Column(
                            Modifier.width(52.dp).clickable { month = m }.padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(MONTHS[m].take(3).uppercase(), style = Ty.caps().copy(color = if (sel) p.ink else p.muted, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium))
                            Spacer(Modifier.height(6.dp))
                            Box(
                                Modifier.size(8.dp).clip(CircleShape)
                                    .then(if (rec) Modifier.background(if (sel) p.ink else p.muted) else Modifier.border(1.dp, if (sel) p.ink else p.muted, CircleShape)),
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(Modifier.width(28.dp).height(2.dp).background(if (sel) p.ink else p.paper))
                        }
                    }
                }
                Column(Modifier.padding(horizontal = 24.dp)) {
                    Rule()
                    Spacer(Modifier.height(24.dp))
                    Text("${MONTHS[month].uppercase()} 2026 · NET WORTH", style = Ty.caps())
                    Spacer(Modifier.height(6.dp))
                    SerifMoney(session.net(), 44.sp)
                    DeltaLine(session.net(), book.prevNet(month), book.prevLabel(month))
                    Spacer(Modifier.height(10.dp))
                    Text(book.status(month) + " · tap a row to change it", style = Ty.body().copy(color = p.muted, fontSize = 13.sp))
                }
            }
            listOf("Assets" to Sample.assets, "Liabilities" to Sample.liabilities).forEach { (title, list) ->
                item {
                    Column(Modifier.padding(horizontal = 24.dp)) {
                        Spacer(Modifier.height(32.dp))
                        Text(title, style = Ty.serif(26.sp))
                        Spacer(Modifier.height(10.dp))
                        Rule(heavy = true)
                    }
                }
                list.forEach { a -> item(key = "$month-${a.name}") { TapRow(a, session) { editing = a } } }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(p.paper)
                .navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = SwitcherReserve + 4.dp),
        ) {
            val n = session.edits.size
            InkButton(
                saved ?: if (n == 0 && book.isRecorded(month)) "No changes" else
                    "${if (book.isRecorded(month)) "Replace" else "Save"} ${MONTHS[month]}${if (n > 0) " · $n change${if (n == 1) "" else "s"}" else ""}",
                Modifier.fillMaxWidth(),
            ) { session.save(); saved = "✓ ${MONTHS[month]} saved" }
        }

        editing?.let { a ->
            ModalBottomSheet(
                onDismissRequest = { editing = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                containerColor = p.paper,
                dragHandle = { Box(Modifier.padding(top = 10.dp).width(36.dp).height(3.dp).background(p.rule)) },
            ) { EditSheet(a, session) { editing = null } }
        }
    }
}

@Composable
private fun TapRow(a: Acct, s: Session, onClick: () -> Unit) {
    val p = LocalLP.current
    val ch = s.changed(a); val liab = a.side == Side.Liability
    Column(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().height(68.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(24.dp).fillMaxHeight().padding(vertical = 16.dp), contentAlignment = Alignment.CenterStart) {
                if (ch) Box(Modifier.width(3.dp).fillMaxHeight().background(p.ink))
            }
            Column(Modifier.weight(1f)) {
                Text(a.name, style = Ty.body().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(3.dp))
                Text("${a.type} · ${a.owner}".uppercase(), style = Ty.caps().copy(fontSize = 10.sp))
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 24.dp)) {
                if (ch) Text(rs(s.was(a)), style = Ty.body().copy(fontSize = 12.sp, color = p.muted, textDecoration = TextDecoration.LineThrough))
                Text(rs(s.v(a)), style = Ty.body().copy(fontSize = 16.sp, color = if (liab) p.owe else p.ink, fontWeight = if (ch) FontWeight.SemiBold else FontWeight.Normal))
            }
        }
        Box(Modifier.padding(horizontal = 24.dp)) { Rule() }
    }
}

@Composable
private fun EditSheet(a: Acct, s: Session, onDone: () -> Unit) {
    val p = LocalLP.current
    var fresh by remember(a) { mutableStateOf(true) }
    val liab = a.side == Side.Liability
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding()) {
        Spacer(Modifier.height(16.dp))
        Text("${a.type} · ${a.owner}".uppercase(), style = Ty.caps())
        Text(a.name, style = Ty.serif(30.sp))
        Spacer(Modifier.height(4.dp))
        Text("${if (s.book.isRecorded(s.month)) "Recorded" else MONTHS[s.book.latestBefore(s.month)!!]}: ${rs(s.was(a))}", style = Ty.body().copy(color = p.muted))
        Spacer(Modifier.height(20.dp))
        SerifMoney(s.v(a), 44.sp, if (liab) p.owe else p.ink)
        val d = s.v(a) - s.was(a)
        Text(
            if (d == 0L) "Unchanged" else "${if (d > 0) "+" else "−"}${rs(d)}",
            style = Ty.body().copy(fontSize = 14.sp, color = if (d == 0L) p.muted else if ((d > 0) != liab) p.gain else p.owe),
        )
        Spacer(Modifier.height(12.dp))
        Rule()
        Numpad(onKey = { k -> s.set(a, applyKey(s.v(a), k, fresh)); fresh = false })
        Rule()
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InkButton("Reset", Modifier.weight(1f), outlined = true) { s.set(a, s.was(a)); fresh = true }
            InkButton("Done", Modifier.weight(1f), onClick = onDone)
        }
        Spacer(Modifier.height(16.dp))
    }
}
