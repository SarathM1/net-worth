// PROTOTYPE — throwaway (branch prototype/monthly-update). Variant A: "One page".
// Every Account is an editable amount field on one scrolling page; changed rows show
// what they were; a pinned footer shows the live net worth and the Save button.
// Past months: tap the month title for a menu.
package io.github.sarathm1.networth.prototype.update

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.prototype.Acct
import io.github.sarathm1.networth.prototype.Sample
import io.github.sarathm1.networth.prototype.Side
import io.github.sarathm1.networth.prototype.SwitcherReserve
import kotlinx.coroutines.delay

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun UpdateA(book: Book) {
    val p = LocalLP.current
    var month by remember { mutableIntStateOf(CURRENT) }
    val session = remember(month, book.snapshots[month]) { Session(month, book) }
    var menu by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current
    LaunchedEffect(saved) { if (saved != null) { delay(2500); saved = null } }

    Box(Modifier.fillMaxSize().background(p.paper).imePadding()) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 24.dp, end = 24.dp,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 20.dp, bottom = 260.dp,
            ),
        ) {
            item {
                Text("RECORD SNAPSHOT", style = Ty.caps())
                Spacer(Modifier.height(8.dp))
                Box {
                    Row(Modifier.clickable { menu = true }, verticalAlignment = Alignment.Bottom) {
                        Text("${MONTHS[month]} 2026", style = Ty.serif(36.sp))
                        Text("  ▾", style = Ty.body().copy(fontSize = 18.sp, color = p.muted), modifier = Modifier.padding(bottom = 8.dp))
                    }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        (CURRENT downTo 0).forEach { m ->
                            DropdownMenuItem(
                                text = {
                                    Row(Modifier.widthIn(min = 240.dp)) {
                                        Text(MONTHS[m], style = Ty.body(), modifier = Modifier.weight(1f))
                                        Text(
                                            if (book.isRecorded(m)) "recorded ${book.savedOn[m]}" else "empty",
                                            style = Ty.body().copy(fontSize = 13.sp, color = if (book.isRecorded(m)) p.muted else p.owe),
                                        )
                                    }
                                },
                                onClick = { month = m; menu = false },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(book.status(month), style = Ty.body().copy(color = p.muted, fontSize = 14.sp))
                Spacer(Modifier.height(4.dp))
                Text("Change only what moved.", style = Ty.body().copy(color = p.muted, fontSize = 14.sp))
            }
            listOf("Assets" to Sample.assets, "Liabilities" to Sample.liabilities).forEach { (title, list) ->
                item {
                    Spacer(Modifier.height(32.dp))
                    Text(title, style = Ty.serif(26.sp))
                    Spacer(Modifier.height(10.dp))
                    Rule(heavy = true)
                }
                list.forEachIndexed { i, a ->
                    item(key = "$month-${a.name}") {
                        FieldRow(a, session, last = a == Sample.liabilities.last(), onDone = { focus.clearFocus() })
                    }
                }
            }
        }

        // Pinned footer: live net worth + save.
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(p.paper)
                .navigationBarsPadding().padding(bottom = SwitcherReserve),
        ) {
            Rule()
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("NET WORTH", style = Ty.caps(), modifier = Modifier.weight(1f).padding(bottom = 6.dp))
                    SerifMoney(session.net(), 28.sp)
                }
                Row {
                    Spacer(Modifier.weight(1f))
                    DeltaLine(session.net(), book.prevNet(month), book.prevLabel(month), Ty.body().copy(fontSize = 13.sp))
                }
                // While typing, the footer shrinks to the live total so more rows stay visible.
                if (!WindowInsets.isImeVisible) {
                Spacer(Modifier.height(12.dp))
                val n = session.edits.size
                InkButton(
                    saved ?: when {
                        book.isRecorded(month) -> "Replace ${MONTHS[month]} · $n change${if (n == 1) "" else "s"}"
                        else -> "Save ${MONTHS[month]} · $n change${if (n == 1) "" else "s"}"
                    },
                    Modifier.fillMaxWidth(),
                ) {
                    focus.clearFocus(); session.save(); saved = "✓ ${MONTHS[month]} saved"
                }
                }
            }
        }
    }
}

@Composable
private fun FieldRow(a: Acct, s: Session, last: Boolean, onDone: () -> Unit) {
    val p = LocalLP.current
    var text by remember(a.name, s) { mutableStateOf(s.v(a).toString()) }
    val liab = a.side == Side.Liability
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(a.name, style = Ty.body().copy(fontSize = 16.sp, fontWeight = FontWeight.Medium))
                Spacer(Modifier.height(3.dp))
                Text("${a.type} · ${a.owner}".uppercase(), style = Ty.caps().copy(fontSize = 10.sp))
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("₹", style = Ty.body().copy(fontSize = 17.sp, color = p.muted))
                    Spacer(Modifier.width(4.dp))
                    BasicTextField(
                        value = text,
                        onValueChange = { t ->
                            val d = t.filter(Char::isDigit).trimStart('0').take(13)
                            text = d; s.set(a, d.toLongOrNull() ?: 0L)
                        },
                        singleLine = true,
                        textStyle = Ty.body().copy(
                            fontSize = 17.sp, textAlign = TextAlign.End,
                            color = if (liab) p.owe else p.ink,
                            fontWeight = if (s.changed(a)) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = if (last) ImeAction.Done else ImeAction.Next),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }),
                        visualTransformation = IndianGrouping,
                        cursorBrush = SolidColor(p.ink),
                        modifier = Modifier.width(140.dp),
                        decorationBox = { inner ->
                            Column {
                                inner()
                                Spacer(Modifier.height(4.dp))
                                Box(Modifier.fillMaxWidth().height(1.dp).background(if (s.changed(a)) p.ink else p.rule))
                            }
                        },
                    )
                }
                if (s.changed(a)) {
                    val d = s.v(a) - s.was(a)
                    Spacer(Modifier.height(4.dp))
                    Row {
                        Text(
                            "${s.wasLabel} ${rs(s.was(a))} · ${if (d > 0) "+" else "−"}${rs(d)}",
                            style = Ty.body().copy(fontSize = 12.sp, color = p.muted),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "undo", style = Ty.body().copy(fontSize = 12.sp, color = p.ink, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.clickable { s.set(a, s.was(a)); text = s.was(a).toString() },
                        )
                    }
                }
            }
        }
        Rule()
    }
}
