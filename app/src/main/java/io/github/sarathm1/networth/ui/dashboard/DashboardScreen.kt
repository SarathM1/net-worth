package io.github.sarathm1.networth.ui.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.sarathm1.networth.ledger.Dashboard
import io.github.sarathm1.networth.ledger.MonthNetWorth
import io.github.sarathm1.networth.ledger.TrendRange
import io.github.sarathm1.networth.ledger.trendStart
import io.github.sarathm1.networth.money.formatRupees
import io.github.sarathm1.networth.money.formatShare
import io.github.sarathm1.networth.ui.components.ChangeLine
import io.github.sarathm1.networth.ui.components.LedgerTopBar
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.PageMargin
import io.github.sarathm1.networth.ui.components.PinnedAction
import io.github.sarathm1.networth.ui.components.Rule
import io.github.sarathm1.networth.ui.components.SectionHeading
import io.github.sarathm1.networth.ui.components.SerifMoney
import io.github.sarathm1.networth.ui.components.fullMonthName
import io.github.sarathm1.networth.ui.components.monthName
import io.github.sarathm1.networth.ui.household.countOf
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors
import io.github.sarathm1.networth.sheet.MirrorStatus
import io.github.sarathm1.networth.ui.sheet.ReadOnlyStrip
import io.github.sarathm1.networth.ui.sheet.SheetNotices
import io.github.sarathm1.networth.ui.sheet.StatusLine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** The front page: the latest recorded month for the Household, or for one Member. */
@Composable
fun DashboardScreen(onUpdate: () -> Unit, onSettings: () -> Unit, readOnly: (() -> Unit)? = null, viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory)) {
    var table by rememberSaveable { mutableStateOf(false) }
    BackHandler(table) { table = false }
    val loaded by viewModel.state.collectAsStateWithLifecycle()
    val state = loaded ?: return
    val page = state.page
    val picked by viewModel.range.collectAsStateWithLifecycle()
    val range = page?.ranges?.let { if (picked in it) picked else TrendRange.All }
    val months = range?.let { page.window(it) }
    if (table && months != null) return MonthTable(page.history.reversed(), shown = months.size, state.thisMonth.year, onBack = { table = false })

    Column(Modifier.fillMaxSize()) {
        LedgerTopBar("NetWorth", onBack = null, action = "Settings", onAction = onSettings)
        if (state.members.size > 1 || state.member != null) Tabs(state, viewModel::show)
        if (page == null || months == null) Empty(state, Modifier.weight(1f))
        else LazyColumn(Modifier.weight(1f).padding(horizontal = PageMargin)) {
            item { Headline(state, page, months) }
            item {
                Spacer(Modifier.height(28.dp))
                TrendChart(months) { table = true }
                if (page.ranges.size > 1) Ranges(page.ranges, range, viewModel::pick, Modifier.padding(top = 12.dp))
                val gaps = months.count { it.netWorth == null }
                Note(if (gaps == 0) "Tap the chart for month by month." else "○ ${countOf(gaps, "month")} without a Snapshot, bridged by the dashed line.", Modifier.padding(top = 8.dp))
            }
            item { OwnedAndOwed(page) }
            if (page.byMember.isNotEmpty()) item {
                SectionHeading("By member", "Joint Accounts by share")
                Bars(page.byMember.map { it.member.name to it.netWorth }, LocalLedgerColors.current.gain, page.netWorth.takeIf { it > 0 })
            }
            if (page.assets.isNotEmpty()) item {
                SectionHeading("Assets by type", formatRupees(page.owned))
                Bars(page.assets.map { it.type.name to it.total }, LocalLedgerColors.current.ink, page.owned)
            }
            if (page.liabilities.isNotEmpty()) item {
                SectionHeading("Liabilities by type", formatRupees(page.owed))
                Bars(page.liabilities.map { it.type.name to it.total }, LocalLedgerColors.current.owe, null)
            }
            page.previous?.let { previous -> item { Moved(state, page, monthName(previous.month, page.month.year)) } }
            item { Spacer(Modifier.height(24.dp)) }
        }
        if (readOnly != null) ReadOnlyStrip(onResolve = readOnly)
        else PinnedAction("Update ${monthName(state.thisMonth, state.thisMonth.year)} →", onClick = onUpdate)
    }
}

@Composable
private fun Tabs(state: DashboardState, onShow: (String?) -> Unit) {
    val p = LocalLedgerColors.current
    val tabs = listOf(null to "Household") + state.members.map { it.id to it.name }
    LazyRow(Modifier.padding(start = PageMargin - 4.dp, end = PageMargin)) {
        items(tabs, key = { it.first ?: "" }) { (id, name) ->
            val chosen = id == state.member?.id
            Column(Modifier.selectable(chosen, role = Role.Tab) { onShow(id) }.heightIn(min = 48.dp).padding(horizontal = 4.dp).padding(end = 16.dp)) {
                Text(name, style = LedgerType.serif(24f).copy(color = if (chosen) p.ink else p.muted))
                Box(Modifier.padding(top = 6.dp).width(28.dp).height(2.dp).background(if (chosen) p.ink else Color.Transparent))
            }
        }
    }
    Box(Modifier.padding(horizontal = PageMargin)) { Rule() }
}

/** How far back the chart and the headline look; the chosen one is marked like a tab. */
@Composable
private fun Ranges(ranges: List<TrendRange>, chosen: TrendRange, onPick: (TrendRange) -> Unit, modifier: Modifier) {
    val p = LocalLedgerColors.current
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
        ranges.forEach { range ->
            val on = range == chosen
            Column(
                Modifier.selectable(on, role = Role.Tab) { onPick(range) }.heightIn(min = 48.dp).padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text(range.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal), color = if (on) p.ink else p.muted)
                Box(Modifier.padding(top = 4.dp).width(16.dp).height(2.dp).background(if (on) p.ink else Color.Transparent))
            }
        }
    }
}

@Composable
private fun Headline(state: DashboardState, page: Dashboard, months: List<MonthNetWorth>) {
    val whose = state.member?.name ?: "Household"
    Text("$whose net worth · ${fullMonthName(page.month)}".uppercase(), style = LedgerType.caps(), modifier = Modifier.padding(top = 24.dp))
    SerifMoney(page.netWorth, 48f, Modifier.padding(top = 6.dp))
    val year = page.month.year
    page.previous?.let { ChangeLine(page.netWorth, it.netWorth!!, monthName(it.month, year)) } ?: Note("First month on record")
    val start = trendStart(months)
    val span = months.size - 1 - months.indexOf(start)
    if (span > 1 && start.month != page.previous?.month) {
        ChangeLine(page.netWorth, start.netWorth!!, monthName(start.month, year), Modifier.padding(top = 2.dp), over = "over ${countOf(span, "month")}")
    }
    StatusLine(state.sheet, Modifier.padding(top = 8.dp))
    SheetNotices(Modifier.padding(top = 12.dp))
    state.member?.let { Note("Own Accounts in full, Joint Accounts at ${it.name}’s share.", Modifier.padding(top = 8.dp)) }
}

@Composable
private fun OwnedAndOwed(page: Dashboard) {
    val p = LocalLedgerColors.current
    Column(Modifier.padding(top = 28.dp)) {
        Rule()
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 18.dp)) {
            Column(Modifier.weight(1f)) { Text("OWNED", style = LedgerType.caps()); SerifMoney(page.owned, 22f, Modifier.padding(top = 4.dp)) }
            Box(Modifier.width(1.dp).fillMaxHeight().background(p.rule))
            Column(Modifier.weight(1f).padding(start = 20.dp)) { Text("OWED", style = LedgerType.caps()); SerifMoney(page.owed, 22f, Modifier.padding(top = 4.dp), color = p.owe) }
        }
        Rule()
    }
}

/** Label, optional share of [whole], amount, and a thin bar scaled to the largest row. */
@Composable
private fun Bars(rows: List<Pair<String, Long>>, color: Color, whole: Long?) {
    val p = LocalLedgerColors.current
    val largest = rows.maxOf { abs(it.second) }.coerceAtLeast(1)
    rows.forEach { (label, value) ->
        Column(Modifier.padding(vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (whole != null && whole > 0) Note(formatShare(value, whole), Modifier.padding(end = 12.dp))
                Text(formatRupees(value), style = MaterialTheme.typography.bodyLarge, color = if (color == p.owe) p.owe else p.ink)
            }
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(3.dp).background(p.rule)) {
                Box(Modifier.fillMaxWidth(abs(value).toFloat() / largest).height(3.dp).background(color))
            }
        }
    }
}

@Composable
private fun Moved(state: DashboardState, page: Dashboard, since: String) {
    val p = LocalLedgerColors.current
    SectionHeading("What moved", "since $since")
    if (page.moved.isEmpty()) Note("Nothing changed.", Modifier.padding(vertical = 14.dp))
    page.moved.forEach { move ->
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(move.account.name, style = MaterialTheme.typography.bodyLarge)
                if (state.member != null && move.percent < 100) Note("${move.percent}% of ${signed(move.fullEffect)}")
            }
            Text(signed(move.effect), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = if (move.effect > 0) p.gain else p.owe)
        }
        Rule()
    }
    if (page.unchanged > 0) Note("${countOf(page.unchanged, "Account")} unchanged", Modifier.padding(vertical = 14.dp))
}

/** The Sheet's state, in one line under net worth. */
fun statusLine(status: MirrorStatus): String = when (status) {
    MirrorStatus.NotConnected -> "Only on this phone · connect Google in Settings"
    is MirrorStatus.Saved -> "Saved to ${if (status.newSheet) "a new Sheet" else "Sheet"} · ${savedWhen(status.at)}"
    MirrorStatus.Behind -> "Not in Sheet yet · will retry when online"
    MirrorStatus.SignInNeeded -> "Not saving to Sheet · sign in needed"
    is MirrorStatus.TakenOver -> "Not saving to Sheet · another phone took over"
    MirrorStatus.Trashed -> "Not saving to Sheet · it’s in Drive’s trash"
}

private val TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

private fun savedWhen(at: Instant): String {
    val local = at.atZone(ZoneId.systemDefault())
    return (if (local.toLocalDate() == LocalDate.now()) TIME else DAY).format(local).replace("AM", "am").replace("PM", "pm")
}

private fun signed(rupees: Long) = (if (rupees > 0) "+" else "") + formatRupees(rupees)

@Composable
private fun Empty(state: DashboardState, modifier: Modifier) =
    Column(modifier.fillMaxWidth().padding(horizontal = PageMargin), verticalArrangement = Arrangement.Center) {
        val member = state.member
        if (member != null && !state.hasAccounts) {
            Text("NO ACCOUNTS", style = LedgerType.caps())
            Text("${member.name} doesn’t own any Accounts yet", style = LedgerType.serif(36f), modifier = Modifier.padding(top = 6.dp))
            Note("Give ${member.name} a share of an Account in the update to see a net worth here.", Modifier.padding(top = 10.dp))
            return@Column
        }
        Text("NOTHING RECORDED YET", style = LedgerType.caps())
        Text(if (state.hasAccounts) "Your first month" else "No Accounts yet", style = LedgerType.serif(36f), modifier = Modifier.padding(top = 6.dp))
        Note(
            if (!state.hasAccounts) "Open the update to add your Accounts and their values for ${fullMonthName(state.thisMonth)}."
            else "Record ${fullMonthName(state.thisMonth)} to see the Household's net worth here.",
            Modifier.padding(top = 10.dp),
        )
    }

/** The newest [shown] of [months] (newest first). A change across an empty month gets a * and a footnote. */
@Composable
private fun MonthTable(months: List<MonthNetWorth>, shown: Int, year: Int, onBack: () -> Unit) = Column(Modifier.fillMaxSize()) {
    val p = LocalLedgerColors.current
    LedgerTopBar("Month by month", onBack)
    // The earlier recorded month each change is measured against, and whether an empty month lies between.
    val earlier = (0 until shown).map { i -> months.drop(i + 1).firstOrNull { it.netWorth != null } }
    val skipped = (0 until shown).map { i -> earlier[i] != null && months[i + 1] !== earlier[i] && months[i].netWorth != null }
    LazyColumn(Modifier.weight(1f).padding(horizontal = PageMargin)) {
        item { SectionHeading("Net worth", "change") }
        items(shown) { i ->
            val month = months[i]
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(monthName(month.month, year), style = MaterialTheme.typography.bodyLarge, color = if (month.netWorth == null) p.muted else p.ink, modifier = Modifier.weight(1f))
                val value = month.netWorth
                if (value == null) Note("not recorded")
                else {
                    Text(formatRupees(value), style = MaterialTheme.typography.bodyLarge)
                    val change = earlier[i]?.let { value - it.netWorth!! }
                    Text(
                        change?.let { signed(it) + if (skipped[i]) "*" else "" } ?: "—",
                        style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End,
                        color = when { change == null || change == 0L -> p.muted; change > 0 -> p.gain; else -> p.owe },
                        modifier = Modifier.width(120.dp),
                    )
                }
            }
            Rule()
        }
        item { if (skipped.any { it }) Note("* change since the last recorded month", Modifier.padding(vertical = 14.dp)) }
    }
}
