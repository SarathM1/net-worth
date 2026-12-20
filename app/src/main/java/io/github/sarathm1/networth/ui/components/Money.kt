package io.github.sarathm1.networth.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import io.github.sarathm1.networth.money.formatRupees
import io.github.sarathm1.networth.ui.theme.Inter
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Headline figure in serif numerals. The ₹ is set in Inter, because DM Serif Display has no ₹. */
@Composable
fun SerifMoney(rupees: Long, size: Float, modifier: Modifier = Modifier, color: Color = LocalLedgerColors.current.ink) {
    val plain = formatRupees(rupees)
    Text(
        buildAnnotatedString {
            append(plain.substringBefore('₹'))
            withStyle(SpanStyle(fontFamily = Inter, fontSize = (size * 0.62f).sp, fontWeight = FontWeight.Medium)) { append("₹ ") }
            append(plain.substringAfter('₹'))
        },
        style = LedgerType.serif(size).copy(color = color, fontFeatureSettings = "tnum"),
        modifier = modifier.semantics { contentDescription = plain },
    )
}

/** "↑ ₹2,33,300 · 2.2% since November", or [over] some other span. */
@Composable
fun ChangeLine(now: Long, before: Long, since: String, modifier: Modifier = Modifier, over: String = "since $since") {
    val p = LocalLedgerColors.current
    val change = now - before
    val percent = if (before == 0L) "" else " · ${"%.1f".format(Locale.ENGLISH, abs(change * 100.0 / before))}%"
    val (text, color) = when {
        change > 0 -> "↑ ${formatRupees(change)}$percent $over" to p.gain
        change < 0 -> "↓ ${formatRupees(-change)}$percent $over" to p.owe
        else -> "No change $over" to p.muted
    }
    Text(text, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = color, modifier = modifier)
}

private val MONTH = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)
private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val DAY_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

/** "December", or "December 2025" when it isn't in [year]. */
fun monthName(month: YearMonth, year: Int): String = month.format(if (month.year == year) MONTH else MONTH_YEAR)
fun fullMonthName(month: YearMonth): String = month.format(MONTH_YEAR)

/** "5 Dec", or "5 Dec 2025" when it isn't in [year]. */
fun dayName(date: LocalDate, year: Int): String = date.format(if (date.year == year) DAY else DAY_YEAR)
