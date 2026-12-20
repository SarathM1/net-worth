package io.github.sarathm1.networth.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sarathm1.networth.ledger.MonthNetWorth
import io.github.sarathm1.networth.money.formatRupees
import io.github.sarathm1.networth.ui.components.fullMonthName
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors
import java.time.format.DateTimeFormatter
import java.util.Locale

private val YEAR = DateTimeFormatter.ofPattern("’yy", Locale.ENGLISH)

/**
 * Net worth month by month. An empty month is bridged by a dashed line through a hollow marker, and its label
 * is dimmed. Tapping it opens the table, which is also how a screen reader gets the figures.
 */
@Composable
fun TrendChart(months: List<MonthNetWorth>, onOpenTable: () -> Unit) {
    val p = LocalLedgerColors.current
    val recorded = months.filter { it.netWorth != null }
    val summary = "Net worth from ${fullMonthName(recorded.first().month)}, ${formatRupees(recorded.first().netWorth!!)}, " +
        "to ${fullMonthName(recorded.last().month)}, ${formatRupees(recorded.last().netWorth!!)}"
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onOpenTable).clearAndSetSemantics {
            contentDescription = summary; role = Role.Button; onClick("Show month by month") { onOpenTable(); true }
        },
    ) {
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            val values = recorded.map { it.netWorth!! }
            val low = values.min().toFloat()
            val span = (values.max() - values.min()).toFloat().takeIf { it > 0 } ?: 1f
            val slot = size.width / months.size
            val pad = 10.dp.toPx()
            fun x(i: Int) = slot * (i + 0.5f)
            fun y(v: Long) = if (values.size == 1 || span == 1f && values.distinct().size == 1) size.height / 2 else pad + (1 - (v - low) / span) * (size.height - 2 * pad)
            listOf(0f, 0.5f, 1f).forEach { f ->
                drawLine(p.rule, Offset(0f, size.height * f), Offset(size.width, size.height * f), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
            }
            val dots = months.size <= 24
            var last: Int? = null
            months.forEachIndexed { i, month ->
                val v = month.netWorth ?: return@forEachIndexed
                last?.let { l ->
                    val a = Offset(x(l), y(months[l].netWorth!!))
                    val b = Offset(x(i), y(v))
                    if (i - l == 1) drawLine(p.ink, a, b, 2.dp.toPx(), cap = StrokeCap.Round)
                    else {
                        drawLine(p.muted, a, b, 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                        for (gap in l + 1 until i) {
                            val at = Offset(x(gap), a.y + (b.y - a.y) * (gap - l) / (i - l))
                            drawCircle(p.paper, 4.dp.toPx(), at)
                            drawCircle(p.muted, 4.dp.toPx(), at, style = Stroke(1.2.dp.toPx()))
                        }
                    }
                }
                if (dots) drawCircle(p.ink, 2.5.dp.toPx(), Offset(x(i), y(v)))
                last = i
            }
            last?.let { drawCircle(p.gain, 5.dp.toPx(), Offset(x(it), y(months[it].netWorth!!))) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            months.forEachIndexed { i, month ->
                val label = when {
                    months.size <= 14 -> month.month.month.name.take(1)
                    month.month.monthValue == 1 || i == 0 -> month.month.format(YEAR)
                    else -> ""
                }
                Text(
                    label, maxLines = 1, softWrap = false,
                    style = LedgerType.caps().copy(color = if (month.netWorth == null) p.rule else p.muted, textAlign = TextAlign.Center),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
