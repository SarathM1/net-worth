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
import io.github.sarathm1.networth.networthApp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

/** One tab of the front page. [page] is null until the first month is recorded. */
data class DashboardState(val members: List<Member>, val member: Member?, val page: Dashboard?, val thisMonth: YearMonth)

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(private val ledger: HouseholdLedger, private val saved: SavedStateHandle) : ViewModel() {
    private val tab = saved.getStateFlow<String?>(TAB, null)

    /** Null until the first read finishes. */
    val state: StateFlow<DashboardState?> = combine(ledger.members, tab) { members, id -> members to members.firstOrNull { it.id == id } }
        .flatMapLatest { (members, member) ->
            ledger.dashboard(member?.id).map { DashboardState(members, member, it, ledger.thisMonth) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Null is the Household. */
    fun show(memberId: String?) { saved[TAB] = memberId }

    companion object {
        private const val TAB = "tab"
        val Factory = viewModelFactory {
            initializer { DashboardViewModel(this[APPLICATION_KEY]!!.networthApp.ledger, createSavedStateHandle()) }
        }
    }
}
