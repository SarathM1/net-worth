package io.github.sarathm1.networth.ui.update

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.sarathm1.networth.ledger.Account
import io.github.sarathm1.networth.ledger.AccountDraft
import io.github.sarathm1.networth.ledger.HouseholdLedger
import io.github.sarathm1.networth.ledger.MonthUpdate
import io.github.sarathm1.networth.ledger.Side
import io.github.sarathm1.networth.networthApp
import io.github.sarathm1.networth.ui.household.HouseholdState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

/** One month being updated: where it started, plus what has been typed so far. */
data class UpdateState(
    val update: MonthUpdate,
    val household: HouseholdState,
    /** Every month that can be opened, oldest first, with whether it's recorded. */
    val months: List<Pair<YearMonth, Boolean>>,
    val edits: Map<String, Long>,
) {
    val month get() = update.month
    val recorded get() = update.recordedOn != null
    /** The year whose months are written without their year. */
    val thisYear get() = months.last().first.year
    val values = update.values + edits
    val netWorth = update.netWorth(values)
    val changed = update.accounts.filter { it.id in edits }
    /** The first Account that still has to be filled in before the month can be saved. */
    val missing = update.accounts.firstOrNull { it.id !in values && it.id !in update.optional }
    val canSave get() = missing == null && values.isNotEmpty() && (changed.isNotEmpty() || !recorded)

    fun accounts(side: Side) = update.accounts.filter { it.type.side == side }
    /** New this month, when there's an earlier month it wasn't in. */
    fun isNew(account: Account) = update.previous != null && account.id !in update.previous.values && account.id !in update.optional
}

/**
 * Holds the month being updated. Typed values live in [saved], so they survive the system closing
 * the app while the owner looks up a balance elsewhere.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModel(private val ledger: HouseholdLedger, private val saved: SavedStateHandle) : ViewModel() {
    private val selected = saved.getStateFlow<String?>(MONTH, null)
    /** Typed values, keyed "2026-12/accountId", so switching months keeps them. */
    private val typed = saved.getStateFlow(TYPED, HashMap<String, Long>())

    private val household = combine(ledger.members, ledger.accounts, ledger.accountTypes, ::HouseholdState)

    /** Null until the first read finishes. */
    val state: StateFlow<UpdateState?> = selected.flatMapLatest { chosen ->
        val month = chosen?.let(YearMonth::parse) ?: ledger.thisMonth
        combine(ledger.monthUpdate(month), household, ledger.snapshots, typed) { update, household, snapshots, typed ->
            val recorded = snapshots.map { it.month }.toSet()
            val latest = maxOf(ledger.thisMonth, month)
            val first = minOf(latest.minusMonths(11), recorded.minOrNull() ?: latest)
            val months = generateSequence(first) { it.plusMonths(1) }.takeWhile { it <= latest }.map { it to (it in recorded) }.toList()
            val edits = update.accounts.mapNotNull { account -> typed[key(month, account.id)]?.let { account.id to it } }
                .filter { (id, value) -> update.values[id] != value }.toMap()
            UpdateState(update, household, months, edits)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun open(month: YearMonth) { saved[MONTH] = month.toString() }

    /** Next time, start again at the current month. */
    fun close() { saved[MONTH] = null }

    /** Null puts the Account back to the value the month started with. */
    fun enter(month: YearMonth, accountId: String, rupees: Long?) {
        saved[TYPED] = HashMap(typed.value).apply { if (rupees == null) remove(key(month, accountId)) else put(key(month, accountId), rupees) }
    }

    fun save(state: UpdateState) = viewModelScope.launch {
        ledger.record(state.month, state.values)
        saved[TYPED] = HashMap(typed.value.filterKeys { !it.startsWith("${state.month}/") })
    }

    fun archive(accountId: String, from: YearMonth) { viewModelScope.launch { ledger.archiveAccount(accountId, from) } }
    fun addAccount(draft: AccountDraft, from: YearMonth) { viewModelScope.launch { ledger.addAccount(draft, from) } }
    fun addType(name: String, side: Side, onAdded: (String) -> Unit) { viewModelScope.launch { onAdded(ledger.addAccountType(name, side)) } }
    fun addMember(name: String) { viewModelScope.launch { ledger.addMember(name) } }

    private fun key(month: YearMonth, accountId: String) = "$month/$accountId"

    companion object {
        private const val MONTH = "month"
        private const val TYPED = "typed"
        val Factory = viewModelFactory {
            initializer { UpdateViewModel(this[APPLICATION_KEY]!!.networthApp.ledger, createSavedStateHandle()) }
        }
    }
}
