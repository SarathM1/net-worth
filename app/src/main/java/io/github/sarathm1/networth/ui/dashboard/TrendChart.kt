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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.ui.layout.Layout
import io.github.sarathm1.networth.money.formatRupeesShort
import kotlin.math.ceil
import kotlin.math.roundToInt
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
    val values = recorded.map { it.netWorth!! }
    val flat = values.distinct().size == 1
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpenTable).clearAndSetSemantics {
            contentDescription = summary; role = Role.Button; onClick("Show month by month") { onOpenTable(); true }
        },
    ) {
        Column(Modifier.weight(1f)) {
            Canvas(Modifier.fillMaxWidth().height(ChartHeight)) {
                val low = values.min().toFloat()
                val span = (values.max() - values.min()).toFloat()
                val slot = size.width / months.size
                val pad = ChartPad.toPx()
                fun x(i: Int) = slot * (i + 0.5f)
                fun y(v: Long) = if (flat) size.height / 2 else pad + (1 - (v - low) / span) * (size.height - 2 * pad)
                // Rules at the highest month, halfway, and the lowest month, which the scale beside the chart names.
                listOf(pad, size.height / 2, size.height - pad).forEach { at ->
                    drawLine(p.rule, Offset(0f, at), Offset(size.width, at), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
                }
                // Markers need room: a long view draws each month as a point on the line, and a gap as the dashed bridge alone.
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
                            if (dots) for (gap in l + 1 until i) {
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
            MonthAxis(months, Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        Scale(if (flat) null else values.max(), values.min(), Modifier.padding(start = 8.dp).width(ScaleWidth))
    }
}

private val ChartHeight = 150.dp
private val ChartPad = 10.dp
private val ScaleWidth = 56.dp
private val YearGap = 40.dp

/** The highest and lowest months' values, level with their rules. A flat line gets one value, at its middle. */
@Composable
private fun Scale(high: Long?, low: Long, modifier: Modifier) {
    val style = LedgerType.caps().copy(color = LocalLedgerColors.current.muted, textAlign = TextAlign.End)
    Layout(
        content = {
            high?.let { Text(formatRupeesShort(it), style = style, maxLines = 1, softWrap = false) }
            Text(formatRupeesShort(low), style = style, maxLines = 1, softWrap = false)
        },
        modifier = modifier.height(ChartHeight),
    ) { measurables, constraints ->
        val labels = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val pad = ChartPad.roundToPx()
        val rows = if (labels.size == 1) listOf(constraints.maxHeight / 2) else listOf(pad, constraints.maxHeight - pad)
        layout(constraints.maxWidth, constraints.maxHeight) {
            labels.zip(rows).forEach { (label, at) ->
                label.place(constraints.maxWidth - label.width, (at - label.height / 2).coerceIn(0, constraints.maxHeight - label.height))
            }
        }
    }
}

/**
 * Month initials under a year or so of months; under a longer view, years at their Januaries, every so many years so
 * the labels never crowd. Each label is centred on its month, and an empty month's label is dimmed.
 */
@Composable
private fun MonthAxis(months: List<MonthNetWorth>, modifier: Modifier) {
    val p = LocalLedgerColors.current
    val short = months.size <= 14
    BoxWithConstraints(modifier) {
        val yearWidth = maxWidth / months.size * 12
        val every = if (short) 1 else ceil(YearGap / yearWidth).toInt().coerceAtLeast(1)
        val labelled = months.withIndex().filter { (_, m) -> short || m.month.monthValue == 1 && m.month.year % every == 0 }
        Layout(
            content = {
                labelled.forEach { (_, month) ->
                    Text(
                        if (short) month.month.month.name.take(1) else month.month.format(YEAR), maxLines = 1, softWrap = false,
                        style = LedgerType.caps().copy(color = if (month.netWorth == null) p.rule else p.muted),
                    )
                }
            },
        ) { measurables, constraints ->
            val labels = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
            val slot = constraints.maxWidth.toFloat() / months.size
            layout(constraints.maxWidth, labels.maxOfOrNull { it.height } ?: 0) {
                labels.zip(labelled).forEach { (label, at) ->
                    val centre = slot * (at.index + 0.5f)
                    label.place((centre - label.width / 2f).roundToInt().coerceIn(0, constraints.maxWidth - label.width), 0)
                }
            }
        }
    }
}
