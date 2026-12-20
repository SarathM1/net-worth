package io.github.sarathm1.networth.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sarathm1.networth.ledger.Account
import io.github.sarathm1.networth.ledger.Side
import io.github.sarathm1.networth.money.formatRupees
import io.github.sarathm1.networth.ui.components.InkButton
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.PageMargin
import io.github.sarathm1.networth.ui.components.Rule
import io.github.sarathm1.networth.ui.components.SerifMoney
import io.github.sarathm1.networth.ui.components.TextAction
import io.github.sarathm1.networth.ui.components.monthName
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors

/** Bottom sheet for one Account's value: what it was, what it is now, and a keypad. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ValueSheet(state: UpdateState, account: Account, onEnter: (Long?) -> Unit, onArchive: () -> Unit, onClose: () -> Unit) {
    val p = LocalLedgerColors.current
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
        containerColor = p.paper,
        contentColor = p.ink,
        dragHandle = { Box(Modifier.padding(top = 10.dp).width(36.dp).height(3.dp).background(p.rule)) },
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = PageMargin)) {
            var archiving by rememberSaveable(account.id) { mutableStateOf(false) }
            Spacer(Modifier.height(12.dp))
            Text("${account.type.name} · ${state.household.ownerNames(account)}".uppercase(), style = LedgerType.caps())
            Text(account.name, style = LedgerType.serif(30f))
            if (archiving) ArchiveQuestion(state, account, onArchive, onKeep = { archiving = false })
            else ValueEntry(state, account, onEnter, onClose, onAskArchive = { archiving = true })
        }
    }
}

@Composable
private fun ValueEntry(state: UpdateState, account: Account, onEnter: (Long?) -> Unit, onClose: () -> Unit, onAskArchive: () -> Unit) {
    val p = LocalLedgerColors.current
    // The first key replaces the value; later ones add to it.
    var fresh by rememberSaveable(account.id) { mutableStateOf(true) }
    val before = state.update.values[account.id]
    val value = state.values[account.id]
    val owed = account.type.side == Side.Liability

    if (before != null) Note("${if (state.recorded) "Recorded" else "Last recorded"}: ${formatRupees(before)}", Modifier.padding(top = 4.dp))
    Spacer(Modifier.height(20.dp))
    SerifMoney(value ?: 0, 44f, color = when { value == null -> p.muted; owed -> p.owe; else -> p.ink })
    val change = (value ?: 0) - (before ?: 0)
    Text(
        when {
            before == null -> if (value == null) "Type its value" else "First value"
            change == 0L -> "Unchanged"
            change > 0 -> "+${formatRupees(change)}"
            else -> formatRupees(change)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = if (before == null || change == 0L) p.muted else if ((change > 0) != owed) p.gain else p.owe,
    )
    Spacer(Modifier.height(12.dp))
    Rule()
    Keypad { key -> onEnter(pressKey(value ?: 0, key, fresh)); fresh = false }
    Rule()
    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        InkButton("Reset", Modifier.weight(1f), outlined = true) { onEnter(null); fresh = true }
        InkButton("Done", Modifier.weight(1f), onClick = onClose)
    }
    TextAction("Archive from ${monthName(state.month, state.thisYear)}", Modifier.fillMaxWidth().padding(vertical = 4.dp), owe = true, onClick = onAskArchive)
}

@Composable
private fun ArchiveQuestion(state: UpdateState, account: Account, onArchive: () -> Unit, onKeep: () -> Unit) {
    val month = monthName(state.month, state.thisYear)
    Note(
        "${account.name} is left out from $month onward. Earlier months keep it, and you can restore it from Household.",
        Modifier.padding(top = 12.dp, bottom = 24.dp),
    )
    Row(Modifier.padding(bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        InkButton("Keep it", Modifier.weight(1f), outlined = true, onClick = onKeep)
        InkButton("Archive", Modifier.weight(1f), onClick = onArchive)
    }
}

private const val DELETE = "⌫"
private val KEYS = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("00", "0", DELETE))

/** Largest amount the keypad accepts: 13 digits, ₹9,99,99,99,99,99,999. */
private const val MOST = 9_999_999_999_999

private fun pressKey(value: Long, key: String, fresh: Boolean): Long {
    if (key == DELETE) return if (fresh) 0 else value / 10
    val start = if (fresh) 0 else value
    val next = if (key == "00") start * 100 else start * 10 + key.toLong()
    return if (next > MOST) value else next
}

@Composable
private fun Keypad(onKey: (String) -> Unit) {
    val p = LocalLedgerColors.current
    KEYS.forEach { row ->
        Row {
            row.forEach { key ->
                Box(
                    Modifier.weight(1f).heightIn(min = 58.dp).clickable(role = Role.Button) { onKey(key) }
                        .then(if (key == DELETE) Modifier.semantics { contentDescription = "Delete last digit" } else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(key, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MaterialTheme.typography.bodyLarge.fontFamily), color = if (key == DELETE) p.muted else p.ink)
                }
            }
        }
    }
}
