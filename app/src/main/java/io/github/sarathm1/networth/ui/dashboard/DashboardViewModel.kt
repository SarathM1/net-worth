package io.github.sarathm1.networth.ui.dashboard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.sarathm1.networth.ledger.Dashboard
import io.github.sarathm1.networth.ledger.HouseholdLedger
import io.github.sarathm1.networth.ledger.Member
import io.github.sarathm1.networth.ledger.TrendRange
import io.github.sarathm1.networth.networthApp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import io.github.sarathm1.networth.sheet.MirrorStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

/**
 * One tab of the front page. [page] is null until the first month is recorded, or while the tab's Member owns nothing.
 * [hasAccounts] is whether the tab has any Accounts: the Household's, or the Member's own.
 */
data class DashboardState(val members: List<Member>, val member: Member?, val page: Dashboard?, val thisMonth: YearMonth, val sheet: MirrorStatus, val hasAccounts: Boolean = true)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(private val ledger: HouseholdLedger, sheet: Flow<MirrorStatus>, private val saved: SavedStateHandle) : ViewModel() {
    private val tab = saved.getStateFlow<String?>(TAB, null)

    /** Null until the first read finishes. */
    val state: StateFlow<DashboardState?> = combine(ledger.members, tab) { members, id -> members to members.firstOrNull { it.id == id } }
        .flatMapLatest { (members, member) ->
            combine(ledger.dashboard(member?.id), sheet, ledger.accounts) { page, status, accounts ->
                DashboardState(members, member, page, ledger.thisMonth, status, hasAccounts = accounts.any { member == null || member.id in it.shares })
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Null is the Household. */
    fun show(memberId: String?) { saved[TAB] = memberId }

    /** How far back the trend looks; a page that doesn't offer it shows All. */
    val range: StateFlow<TrendRange> = saved.getStateFlow(RANGE, TrendRange.Y1)

    fun pick(range: TrendRange) { saved[RANGE] = range }

    companion object {
        private const val TAB = "tab"
        private const val RANGE = "range"
        val Factory = viewModelFactory {
            initializer { this[APPLICATION_KEY]!!.networthApp.let { DashboardViewModel(it.ledger, it.mirror.status, createSavedStateHandle()) } }
        }
    }
}
