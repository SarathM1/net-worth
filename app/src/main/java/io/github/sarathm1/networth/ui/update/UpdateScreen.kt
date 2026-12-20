package io.github.sarathm1.networth.ui.update

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.sarathm1.networth.ledger.Account
import io.github.sarathm1.networth.ledger.Side
import io.github.sarathm1.networth.money.formatRupees
import io.github.sarathm1.networth.ui.components.ChangeLine
import io.github.sarathm1.networth.ui.components.LedgerTopBar
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.PageMargin
import io.github.sarathm1.networth.ui.components.PinnedAction
import io.github.sarathm1.networth.ui.components.Rule
import io.github.sarathm1.networth.ui.components.SectionHeading
import io.github.sarathm1.networth.ui.components.SerifMoney
import io.github.sarathm1.networth.ui.components.TextAction
import io.github.sarathm1.networth.ui.components.dayName
import io.github.sarathm1.networth.ui.components.fullMonthName
import io.github.sarathm1.networth.ui.components.monthName
import io.github.sarathm1.networth.ui.household.AccountEditor
import io.github.sarathm1.networth.ui.household.MemberEditor
import io.github.sarathm1.networth.ui.household.RowTitle
import io.github.sarathm1.networth.ui.household.countOf
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors
import kotlinx.coroutines.delay
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class Page { Month, Review, AddAccount, AddMember }

/** "Review & tap": open a month, tap the Accounts that changed, review the changes, save. */
@Composable
fun UpdateScreen(onExit: () -> Unit, viewModel: UpdateViewModel = viewModel(factory = UpdateViewModel.Factory)) {
    var page by rememberSaveable { mutableStateOf(Page.Month) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var justSaved by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(justSaved) { if (justSaved != null) { delay(2_500); justSaved = null } }
    val back: () -> Unit = {
        when (page) {
            Page.Month -> { viewModel.close(); onExit() }
            Page.AddMember -> page = Page.AddAccount
            else -> page = Page.Month
        }
    }
    BackHandler(onBack = back)
    val strip = rememberLazyListState()
    val list = rememberLazyListState()

    val loaded by viewModel.state.collectAsStateWithLifecycle()
    val state = loaded ?: return
    val month = monthName(state.month, state.thisYear)
    when (page) {
        Page.Month -> MonthPage(
            state, strip, list, justSaved, back,
            onMonth = { viewModel.open(it); justSaved = null },
            onAccount = { editing = it },
            onAdd = { page = Page.AddAccount },
            onReview = { page = Page.Review },
        )
        Page.Review -> ReviewPage(state, back) { viewModel.save(state); justSaved = "✓ $month saved"; page = Page.Month }
        Page.AddAccount -> AccountEditor(
            state.household, id = null, back, addLabel = "Add to $month",
            onSave = { viewModel.addAccount(it, from = state.month); page = Page.Month },
            onAddMember = { page = Page.AddMember },
            onAddType = viewModel::addType,
        )
        Page.AddMember -> MemberEditor(state.household, id = null, back, onSave = { viewModel.addMember(it); page = Page.AddAccount }, onRemove = {})
    }
    state.update.accounts.firstOrNull { it.id == editing }?.let { account ->
        ValueSheet(
            state, account,
            onEnter = { viewModel.enter(state.month, account.id, it) },
            onArchive = { viewModel.archive(account.id, from = state.month); editing = null },
            onClose = { editing = null },
        )
    }
}

@Composable
private fun MonthPage(
    state: UpdateState, strip: LazyListState, list: LazyListState, justSaved: String?, onBack: () -> Unit,
    onMonth: (YearMonth) -> Unit, onAccount: (String) -> Unit, onAdd: () -> Unit, onReview: () -> Unit,
) = Column(Modifier.fillMaxSize()) {
    val month = monthName(state.month, state.thisYear)
    LedgerTopBar("Update", onBack)
    MonthStrip(state, strip, onMonth)
    LazyColumn(Modifier.weight(1f), list) {
        item {
            Column(Modifier.padding(horizontal = PageMargin).padding(top = 24.dp)) {
                Headline(state)
                Note(statusOf(state), Modifier.padding(top = 10.dp))
            }
        }
        Side.entries.forEach { side ->
            val accounts = state.accounts(side)
            if (accounts.isNotEmpty()) {
                item(key = side) {
                    Column(Modifier.padding(horizontal = PageMargin)) { SectionHeading(if (side == Side.Asset) "Assets" else "Liabilities") }
                }
                items(accounts, key = { it.id }) { AccountRow(state, it) { onAccount(it.id) } }
            }
        }
        item { TextAction("+ Add an Account", Modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = 12.dp), onClick = onAdd) }
    }
    Rule()
    val changes = state.changed.size
    val missing = state.missing
    when {
        justSaved != null && changes == 0 -> PinnedAction(justSaved, enabled = false) {}
        missing != null -> PinnedAction("Enter a value for ${missing.name}") { onAccount(missing.id) }
        state.values.isEmpty() -> PinnedAction("Nothing to save yet", enabled = false) {}
        !state.canSave -> PinnedAction("No changes", enabled = false) {}
        else -> PinnedAction("${if (state.recorded) "Replace" else "Save"} $month${if (changes > 0) " · ${countOf(changes, "change")}" else ""}", onClick = onReview)
    }
}

private fun statusOf(state: UpdateState): String {
    val recordedOn = state.update.recordedOn
    val prefilledFrom = state.update.prefilledFrom
    return when {
        recordedOn != null -> "Recorded ${dayName(recordedOn, state.thisYear)} · saving replaces it"
        prefilledFrom != null -> "Not recorded yet · pre-filled from ${monthName(prefilledFrom, state.thisYear)}"
        state.update.accounts.isEmpty() -> "Not recorded yet · add your first Account below"
        state.update.optional.isNotEmpty() -> "Not recorded yet · enter what you know, leave the rest"
        else -> "Not recorded yet · tap each Account to enter its value"
    }
}

/** The month's net worth, following every value as it's typed. */
@Composable
private fun Headline(state: UpdateState) {
    Text("${fullMonthName(state.month)} · Net worth".uppercase(), style = LedgerType.caps())
    SerifMoney(state.netWorth, 44f, Modifier.padding(top = 6.dp))
    val previous = state.update.previous
    if (previous == null) Note("First month on record") else ChangeLine(state.netWorth, previous.netWorth, monthName(previous.month, state.thisYear))
}

private val SHORT = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
private val SHORT_YEAR = DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH)

/** Filled dot: recorded. Hollow dot: empty. January carries its year. */
@Composable
private fun MonthStrip(state: UpdateState, strip: LazyListState, onMonth: (YearMonth) -> Unit) {
    val p = LocalLedgerColors.current
    val selected = state.months.indexOfFirst { it.first == state.month }
    LaunchedEffect(state.months.size) { strip.scrollToItem((selected - 3).coerceAtLeast(0)) }
    LazyRow(state = strip, contentPadding = PaddingValues(horizontal = 16.dp)) {
        items(state.months, key = { it.first.toString() }) { (month, recorded) ->
            val chosen = month == state.month
            val color = if (chosen) p.ink else p.muted
            Column(
                Modifier.defaultMinSize(minWidth = 58.dp, minHeight = 48.dp).width(IntrinsicSize.Max)
                    .selectable(chosen, role = Role.Tab) { onMonth(month) }
                    .semantics { contentDescription = "${fullMonthName(month)}, ${if (recorded) "recorded" else "empty"}" }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    month.format(if (month.monthValue == 1) SHORT_YEAR else SHORT).uppercase(), maxLines = 1,
                    style = LedgerType.caps().copy(color = color, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium),
                    modifier = Modifier.clearAndSetSemantics {},
                )
                Box(Modifier.size(8.dp).then(if (recorded) Modifier.background(color, CircleShape) else Modifier.border(1.dp, color, CircleShape)))
                Box(Modifier.width(28.dp).height(2.dp).background(if (chosen) p.ink else p.paper))
            }
        }
    }
    Rule()
}

@Composable
private fun AccountRow(state: UpdateState, account: Account, onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    val edited = account.id in state.edits
    val value = state.values[account.id]
    Column(Modifier.clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).defaultMinSize(minHeight = 68.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(PageMargin).fillMaxHeight().padding(vertical = 14.dp)) {
                if (edited) Box(Modifier.width(3.dp).fillMaxHeight().background(p.ink))
            }
            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RowTitle(account.name)
                    if (state.isNew(account)) Text("NEW", style = LedgerType.caps().copy(color = p.gain))
                }
                Spacer(Modifier.height(3.dp))
                Text("${account.type.name} · ${state.household.ownerNames(account)}".uppercase(), style = LedgerType.caps())
            }
            Column(Modifier.padding(start = 12.dp, end = PageMargin), horizontalAlignment = Alignment.End) {
                if (value == null) Text("Enter value", style = MaterialTheme.typography.bodyLarge, color = p.muted)
                else OldAndNew(account, state.update.values[account.id].takeIf { edited }, value)
            }
        }
        Box(Modifier.padding(horizontal = PageMargin)) { Rule() }
    }
}

/** A value, under the struck-through one it replaces (if any). */
@Composable
private fun OldAndNew(account: Account, old: Long?, new: Long) {
    val p = LocalLedgerColors.current
    if (old != null) Text(formatRupees(old), style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough), color = p.muted)
    Text(formatRupees(new), style = MaterialTheme.typography.bodyLarge, color = if (account.type.side == Side.Liability) p.owe else p.ink)
}

@Composable
private fun ReviewPage(state: UpdateState, onBack: () -> Unit, onSave: () -> Unit) = Column(Modifier.fillMaxSize()) {
    val month = monthName(state.month, state.thisYear)
    LedgerTopBar("Review", onBack)
    LazyColumn(Modifier.weight(1f).padding(horizontal = PageMargin)) {
        item {
            Column(Modifier.padding(top = 16.dp)) {
                Headline(state)
                SectionHeading("Changes", "${state.changed.size} of ${state.update.accounts.size}")
                if (state.changed.isEmpty()) Note("Nothing changed. The values are carried over as they are.", Modifier.padding(vertical = 16.dp))
            }
        }
        items(state.changed, key = { it.id }) { account ->
            Column {
                Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 64.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { RowTitle(account.name) }
                    Column(Modifier.padding(start = 12.dp), horizontalAlignment = Alignment.End) {
                        OldAndNew(account, state.update.values[account.id], state.values.getValue(account.id))
                    }
                }
                Rule()
            }
        }
        item {
            val unchanged = state.update.accounts.count { it.id in state.values } - state.changed.size
            if (state.changed.isNotEmpty() && unchanged > 0) Note("${countOf(unchanged, "Account")} unchanged", Modifier.padding(vertical = 16.dp))
        }
    }
    state.update.recordedOn?.let {
        Text(
            "Replaces the $month Snapshot recorded ${dayName(it, state.thisYear)}.",
            style = MaterialTheme.typography.bodyMedium, color = LocalLedgerColors.current.owe, modifier = Modifier.padding(horizontal = PageMargin),
        )
    }
    PinnedAction("${if (state.recorded) "Replace" else "Save"} $month", onClick = onSave)
}
