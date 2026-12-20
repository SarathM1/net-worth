// ┌──────────────────────────────────────────────────────────────────────────────┐
// │ PROTOTYPE — throwaway. Lives only on branch `prototype/visual-style`.        │
// │ Answers the wayfinder ticket "What visual style should NetWorth have?" (#6). │
// │ Three structurally different visual identities for the home screen,         │
// │ switchable from a floating bar (debug builds only):                          │
// │   A  Material You — wallpaper-driven dynamic colour, stock M3 cards          │
// │   B  Ledger       — fixed paper/ink palette, serif numerals, editorial rules │
// │   C  Vault        — dark-first fintech, gradient hero, tiles, bold sans      │
// │ Also toggles light/dark and full (₹12,34,567) vs compact (₹12.35 L) money.   │
// │ The dashboard *content* is placeholder: that is a separate ticket.           │
// │ Launch a variant directly:                                                   │
// │   adb shell am start -n io.github.sarathm1.networth/.MainActivity --es variant B │
// └──────────────────────────────────────────────────────────────────────────────┘
package io.github.sarathm1.networth.prototype

import android.app.Activity
import android.content.pm.ApplicationInfo
import android.graphics.Color as AColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

// ── Sample Household (fictional) ────────────────────────────────────────────────

enum class Side { Asset, Liability }

data class Acct(val name: String, val type: String, val owner: String, val side: Side, val value: Long)

object Sample {
    const val MONTH = "December 2026"
    val members = listOf("Arun", "Meera")
    val accounts = listOf(
        Acct("Flat, Whitefield", "Property", "Joint", Side.Asset, 85_00_000),
        Acct("Index funds", "Mutual Fund", "Joint", Side.Asset, 28_46_900),
        Acct("PPF", "PPF", "Arun", Side.Asset, 12_84_300),
        Acct("EPF", "EPF", "Meera", Side.Asset, 9_73_120),
        Acct("Gold", "Gold", "Joint", Side.Asset, 6_12_000),
        Acct("Fixed deposit", "Fixed Deposit", "Joint", Side.Asset, 5_00_000),
        Acct("NPS Tier I", "NPS", "Arun", Side.Asset, 4_21_560),
        Acct("SBI savings", "Savings", "Arun", Side.Asset, 3_42_800),
        Acct("HDFC savings", "Savings", "Meera", Side.Asset, 1_86_450),
        Acct("Home loan", "Home Loan", "Joint", Side.Liability, 42_10_000),
        Acct("Car loan", "Vehicle Loan", "Arun", Side.Liability, 3_85_600),
        Acct("Credit card", "Credit Card", "Meera", Side.Liability, 48_230),
    )
    val assets get() = accounts.filter { it.side == Side.Asset }
    val liabilities get() = accounts.filter { it.side == Side.Liability }
    val totalAssets get() = assets.sumOf { it.value }
    val totalLiabilities get() = liabilities.sumOf { it.value }
    val net get() = totalAssets - totalLiabilities

    /** Joint Accounts split equally (default Ownership Share). */
    fun memberNet(m: String): Long = accounts.sumOf { a ->
        val share = when (a.owner) { "Joint" -> a.value / 2; m -> a.value; else -> 0L }
        if (a.side == Side.Asset) share else -share
    }

    val monthLabels = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val history: List<Long> get() = listOf(
        94_20_000L, 95_80_000, 95_10_000, 97_60_000, 99_00_000, 1_00_40_000,
        1_01_90_000, 1_01_20_000, 1_03_80_000, 1_06_10_000, 1_07_90_000, net,
    )
    val delta get() = history[11] - history[10]
    val deltaPct get() = delta * 100.0 / history[10]

    /** Coarse buckets for allocation views. */
    fun bucket(a: Acct) = when (a.type) {
        "Property" -> "Property"
        "PPF", "EPF", "NPS" -> "Retirement"
        "Mutual Fund" -> "Markets"
        "Gold" -> "Gold"
        else -> "Cash & deposits"
    }
}

// ── Money formatting (the thing this prototype is partly judging) ───────────────

enum class MoneyFormat { Full, Compact }

val LocalMoneyFormat = staticCompositionLocalOf { MoneyFormat.Full }

/** 12345678 → "1,23,45,678" (Indian lakh/crore grouping). */
fun groupIndian(n: Long): String {
    val s = n.toString()
    if (s.length <= 3) return s
    val last3 = s.takeLast(3)
    var rest = s.dropLast(3)
    val parts = mutableListOf<String>()
    while (rest.length > 2) { parts.add(0, rest.takeLast(2)); rest = rest.dropLast(2) }
    if (rest.isNotEmpty()) parts.add(0, rest)
    return parts.joinToString(",") + "," + last3
}

/** 11023300 → "1.1 Cr", 4210000 → "42.1 L", 48230 → "48.2 K". */
fun compactIndian(n: Long): String {
    fun f(x: Double, dp: Int) = String.format(java.util.Locale.ROOT, "%.${dp}f", x).trimEnd('0').trimEnd('.')
    return when {
        n >= 1_00_00_000 -> f(n / 1e7, 2) + " Cr"
        n >= 1_00_000 -> f(n / 1e5, 2) + " L"
        n >= 1_000 -> f(n / 1e3, 1) + " K"
        else -> n.toString()
    }
}

/** Unsigned "₹…" in the currently selected format. */
@Composable
fun rupees(n: Long): String =
    "₹" + if (LocalMoneyFormat.current == MoneyFormat.Full) groupIndian(abs(n)) else compactIndian(abs(n))

// ── Shared tiny chart ───────────────────────────────────────────────────────────

@Composable
fun LineChart(
    values: List<Long>,
    color: Color,
    modifier: Modifier = Modifier,
    fill: Brush? = null,
    stroke: Dp = 2.dp,
    lastDot: Color? = null,
) {
    Canvas(modifier) {
        val min = values.min().toFloat(); val max = values.max().toFloat()
        val pad = stroke.toPx() * 3
        fun pt(i: Int) = Offset(
            pad + i * (size.width - 2 * pad) / (values.size - 1),
            pad + (1 - (values[i] - min) / (max - min)) * (size.height - 2 * pad),
        )
        val line = Path().apply {
            moveTo(pt(0).x, pt(0).y)
            for (i in 1 until values.size) {
                val p0 = pt(i - 1); val p1 = pt(i); val mx = (p0.x + p1.x) / 2
                cubicTo(mx, p0.y, mx, p1.y, p1.x, p1.y)
            }
        }
        if (fill != null) {
            val area = Path().apply { addPath(line); lineTo(pt(values.lastIndex).x, size.height); lineTo(pt(0).x, size.height); close() }
            drawPath(area, fill)
        }
        drawPath(line, color, style = Stroke(stroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (lastDot != null) {
            drawCircle(lastDot, stroke.toPx() * 3.2f, pt(values.lastIndex))
        }
    }
}

// ── Host + floating switcher ───────────────────────────────────────────────────

enum class ThemeMode { System, Light, Dark }

/** Space every variant must leave at the bottom for the switcher pill. */
val SwitcherReserve = 64.dp

private val variants = listOf("A" to "Material You", "B" to "Ledger", "C" to "Vault")

@Composable
fun VisualStylePrototypeHost(initialVariant: String?) {
    var variant by rememberSaveable { mutableStateOf(variants.indexOfFirst { it.first == initialVariant?.uppercase() }.coerceAtLeast(0)) }
    var mode by rememberSaveable { mutableStateOf(ThemeMode.System) }
    var format by rememberSaveable { mutableStateOf(MoneyFormat.Full) }
    val dark = when (mode) { ThemeMode.System -> isSystemInDarkTheme(); ThemeMode.Light -> false; ThemeMode.Dark -> true }

    val activity = LocalContext.current as Activity
    LaunchedEffect(dark) {
        val bar = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
        (activity as ComponentActivity).enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
    }
    val debuggable = (activity.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    androidx.compose.runtime.CompositionLocalProvider(LocalMoneyFormat provides format) {
        Box(Modifier.fillMaxSize()) {
            when (variant) {
                0 -> VariantA(dark)
                1 -> VariantB(dark)
                else -> VariantC(dark)
            }
            if (debuggable) {
                PrototypeSwitcher(
                    label = "${variants[variant].first} · ${variants[variant].second}",
                    onPrev = { variant = (variant + variants.size - 1) % variants.size },
                    onNext = { variant = (variant + 1) % variants.size },
                    modeLabel = when (mode) { ThemeMode.System -> "Auto"; ThemeMode.Light -> "Light"; ThemeMode.Dark -> "Dark" },
                    onMode = { mode = ThemeMode.entries[(mode.ordinal + 1) % 3] },
                    formatLabel = if (format == MoneyFormat.Full) "₹ 12,34,567" else "₹ 12.3 L",
                    onFormat = { format = if (format == MoneyFormat.Full) MoneyFormat.Compact else MoneyFormat.Full },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@Composable
private fun PrototypeSwitcher(
    label: String, onPrev: () -> Unit, onNext: () -> Unit,
    modeLabel: String, onMode: () -> Unit,
    formatLabel: String, onFormat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pill = RoundedCornerShape(50)
    Row(
        modifier
            .navigationBarsPadding()
            .padding(bottom = 8.dp)
            .shadow(12.dp, pill)
            .clip(pill)
            .background(Color(0xF0101010))
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        @Composable fun seg(text: String, minW: Dp = 40.dp, bold: Boolean = false, onClick: () -> Unit) =
            Box(
                Modifier.clickable(onClick = onClick).height(48.dp).widthIn(min = minW).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text(text, color = Color(0xFFFFEB3B).takeIf { bold } ?: Color.White, fontSize = 13.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium) }
        seg("‹", onClick = onPrev)
        seg(label, bold = true, onClick = onNext)
        seg("›", onClick = onNext)
        Box(Modifier.height(24.dp).padding(horizontal = 2.dp).background(Color(0x33FFFFFF)).widthIn(min = 1.dp))
        seg(modeLabel, onClick = onMode)
        seg(formatLabel, onClick = onFormat)
    }
}
