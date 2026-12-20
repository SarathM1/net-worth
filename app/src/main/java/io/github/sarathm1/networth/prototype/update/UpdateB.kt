// PROTOTYPE — throwaway (branch prototype/monthly-update). Variant B: "Walkthrough".
// A start screen (this month, or correct a past one), then one Account per step with a
// big number and an on-screen keypad ("Same as last month" skips), then a review of
// just the changes, then a done screen.
package io.github.sarathm1.networth.prototype.update

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.Sample
import io.github.sarathm1.networth.prototype.Side
import io.github.sarathm1.networth.prototype.SwitcherReserve

private const val START = -1

@Composable
fun UpdateB(book: Book) {
    val p = LocalLP.current
    var month by remember { mutableIntStateOf(CURRENT) }
    var session by remember { mutableStateOf(Session(CURRENT, book)) }
    var stage by remember { mutableIntStateOf(START) } // START, 0..n-1 steps, n review, n+1 done
    val n = Sample.accounts.size
    BackHandler(enabled = stage != START) { stage = if (stage == n + 1) START else stage - 1 }

    Box(
        Modifier.fillMaxSize().background(p.paper)
            .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
            .navigationBarsPadding().padding(bottom = SwitcherReserve),
    ) {
        AnimatedContent(stage, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "stage") { st ->
            when {
                st == START -> StartScreen(book, month) { m -> month = m; session = Session(m, book); stage = 0 }
                st in 0 until n -> StepScreen(session, st, n, onBack = { stage = st - 1 }, onNext = { stage = st + 1 })
                st == n -> ReviewScreen(session, onBack = { stage = n - 1 }, onSave = { session.save(); stage = n + 1 })
                else -> DoneScreen(session) { stage = START; month = CURRENT }
            }
        }
    }
}

@Composable
private fun StartScreen(book: Book, current: Int, onStart: (Int) -> Unit) {
    val p = LocalLP.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text("MONTHLY SNAPSHOT", style = Ty.caps())
        Spacer(Modifier.height(28.dp))
        Text("${MONTHS[current]}\n2026", style = Ty.serif(56.sp))
        Spacer(Modifier.height(14.dp))
        Text(book.status(current), style = Ty.body().copy(color = p.muted))
        Text("${Sample.accounts.size} Accounts · about 2 minutes", style = Ty.body().copy(color = p.muted))
        Spacer(Modifier.height(28.dp))
        InkButton(if (book.isRecorded(current)) "Redo ${MONTHS[current]}  →" else "Start  →", Modifier.fillMaxWidth()) { onStart(current) }
        Spacer(Modifier.height(48.dp))
        Text("Correct a past month", style = Ty.serif(24.sp))
        Spacer(Modifier.height(10.dp))
        Rule(heavy = true)
        Spacer(Modifier.height(16.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (0 until CURRENT).forEach { m ->
                val rec = book.isRecorded(m)
                Box(
                    Modifier.width(100.dp).height(52.dp)
                        .then(if (rec) Modifier.background(p.tint) else Modifier.border(1.dp, p.rule))
                        .clickable { onStart(m) },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(MONTHS[m].take(3), style = Ty.body().copy(fontWeight = FontWeight.Medium))
                        Text(if (rec) "recorded" else "empty", style = Ty.caps().copy(fontSize = 9.sp, color = if (rec) p.muted else p.owe))
                    }
                }
            }
        }
    }
}

@Composable
private fun StepScreen(s: Session, i: Int, n: Int, onBack: () -> Unit, onNext: () -> Unit) {
    val p = LocalLP.current
    val a = Sample.accounts[i]
    var fresh by remember(i) { mutableStateOf(true) }
    val liab = a.side == Side.Liability
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("←", style = Ty.body().copy(fontSize = 22.sp), modifier = Modifier.clickable(onClick = onBack).padding(end = 16.dp, top = 8.dp, bottom = 8.dp))
            Text("${MONTHS[s.month].uppercase()} · ${i + 1} OF $n", style = Ty.caps(), modifier = Modifier.weight(1f))
            Text("${s.edits.size} changed", style = Ty.caps())
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(2.dp).background(p.rule)) {
            Box(Modifier.fillMaxWidth((i + 1f) / n).height(2.dp).background(p.ink))
        }
        Spacer(Modifier.height(36.dp))
        Text(("${a.type} · ${a.owner}" + if (liab) " · LIABILITY" else "").uppercase(), style = Ty.caps().copy(color = if (liab) p.owe else p.muted))
        Spacer(Modifier.height(6.dp))
        Text(a.name, style = Ty.serif(34.sp))
        Spacer(Modifier.height(6.dp))
        Text("${if (s.book.isRecorded(s.month)) "Recorded" else "Last month"}: ${rs(s.was(a))}", style = Ty.body().copy(color = p.muted))
        Spacer(Modifier.weight(1f))
        SerifMoney(s.v(a), 46.sp, if (liab) p.owe else p.ink)
        val d = s.v(a) - s.was(a)
        Text(
            if (d == 0L) (if (fresh) "Type the new value, or keep it" else "Unchanged") else "${if (d > 0) "+" else "−"}${rs(d)}",
            style = Ty.body().copy(fontSize = 14.sp, color = if (d == 0L) p.muted else if ((d > 0) != liab) p.gain else p.owe),
        )
        Spacer(Modifier.height(16.dp))
        Rule()
        Numpad(onKey = { k -> s.set(a, applyKey(s.v(a), k, fresh)); fresh = false })
        Rule()
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InkButton("Same as before", Modifier.weight(1f), outlined = true) { s.set(a, s.was(a)); onNext() }
            InkButton(if (i == n - 1) "Review  →" else "Next  →", Modifier.weight(1f), onClick = onNext)
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ReviewScreen(s: Session, onBack: () -> Unit, onSave: () -> Unit) {
    val p = LocalLP.current
    val changed = Sample.accounts.filter { s.changed(it) }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(12.dp))
            Text("←", style = Ty.body().copy(fontSize = 22.sp), modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Spacer(Modifier.height(16.dp))
            Text("REVIEW", style = Ty.caps())
            Text("${MONTHS[s.month]} 2026", style = Ty.serif(36.sp))
            Spacer(Modifier.height(24.dp))
            Text("Net worth", style = Ty.body().copy(color = p.muted))
            SerifMoney(s.net(), 44.sp)
            DeltaLine(s.net(), s.book.prevNet(s.month), s.book.prevLabel(s.month))
            Spacer(Modifier.height(32.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Changes", style = Ty.serif(24.sp), modifier = Modifier.weight(1f))
                Text("${changed.size} of ${Sample.accounts.size}", style = Ty.body().copy(color = p.muted))
            }
            Spacer(Modifier.height(10.dp))
            Rule(heavy = true)
            if (changed.isEmpty()) {
                Text("Nothing changed — the values are carried over as they are.", style = Ty.body().copy(color = p.muted), modifier = Modifier.padding(vertical = 16.dp))
            }
            changed.forEach { a ->
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.name, style = Ty.body().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(rs(s.was(a)), style = Ty.body().copy(fontSize = 12.sp, color = p.muted, textDecoration = TextDecoration.LineThrough))
                        Text(rs(s.v(a)), style = Ty.body().copy(fontSize = 16.sp, color = if (a.side == Side.Liability) p.owe else p.ink))
                    }
                }
                Rule()
            }
            Spacer(Modifier.height(16.dp))
            Text("${Sample.accounts.size - changed.size} Accounts unchanged", style = Ty.body().copy(color = p.muted, fontSize = 14.sp))
            Spacer(Modifier.height(24.dp))
        }
        if (s.book.isRecorded(s.month)) {
            Text("Replaces the ${MONTHS[s.month]} Snapshot recorded ${s.book.savedOn[s.month]}.", style = Ty.body().copy(color = p.owe, fontSize = 13.sp))
            Spacer(Modifier.height(8.dp))
        }
        InkButton("Save ${MONTHS[s.month]}", Modifier.fillMaxWidth(), onClick = onSave)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DoneScreen(s: Session, onDone: () -> Unit) {
    val p = LocalLP.current
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("✓  RECORDED", style = Ty.caps().copy(color = p.gain))
        Spacer(Modifier.height(10.dp))
        Text("${MONTHS[s.month]} 2026", style = Ty.serif(36.sp))
        Spacer(Modifier.height(28.dp))
        SerifMoney(s.net(), 50.sp)
        DeltaLine(s.net(), s.book.prevNet(s.month), s.book.prevLabel(s.month))
        Spacer(Modifier.height(48.dp))
        InkButton("Done", Modifier.fillMaxWidth(), outlined = true, onClick = onDone)
    }
}
