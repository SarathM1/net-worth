package io.github.sarathm1.networth.ui.household

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.sarathm1.networth.ledger.Account
import io.github.sarathm1.networth.ledger.AccountDraft
import io.github.sarathm1.networth.ledger.AccountType
import io.github.sarathm1.networth.ledger.Direction
import io.github.sarathm1.networth.ledger.Member
import io.github.sarathm1.networth.ledger.Side
import io.github.sarathm1.networth.networthApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

/** What the Household pages show. */
data class HouseholdState(val members: List<Member>, val accounts: List<Account>, val types: List<AccountType>) {
    /** Active Accounts on one side. */
    fun accounts(side: Side) = accounts.filter { it.type.side == side && it.archivedFrom == null }
    val archived get() = accounts.filter { it.archivedFrom != null }
    fun usersOf(type: AccountType) = accounts.count { it.type.id == type.id }
    fun ownedBy(member: Member) = accounts.count { member.id in it.shares }
    fun ownerNames(account: Account) = members.filter { it.id in account.shares }.joinToString(" & ") { it.name }
}

class HouseholdViewModel(app: Application) : AndroidViewModel(app) {
    private val ledger = app.networthApp.ledger

    /** Null until the first read finishes. */
    val state: StateFlow<HouseholdState?> =
        combine(ledger.members, ledger.accounts, ledger.accountTypes, ::HouseholdState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun saveMember(id: String?, name: String) = act { if (id == null) ledger.addMember(name) else ledger.renameMember(id, name) }
    fun removeMember(id: String) = act { ledger.removeMember(id) }
    fun moveMember(id: String, direction: Direction) = act { ledger.moveMember(id, direction) }
    fun saveAccount(id: String?, draft: AccountDraft) = act { if (id == null) ledger.addAccount(draft) else ledger.editAccount(id, draft) }
    fun archiveAccount(id: String) = act { ledger.archiveAccount(id, from = ledger.thisMonth) }
    fun restoreAccount(id: String) = act { ledger.restoreAccount(id) }
    fun addType(name: String, side: Side, onAdded: (String) -> Unit) = act { onAdded(ledger.addAccountType(name, side)) }
    fun editType(id: String, name: String, side: Side) = act { ledger.editAccountType(id, name, side) }
    fun deleteType(id: String) = act { ledger.deleteAccountType(id) }
    /** "Archive this Account" takes effect from this month. */
    val thisMonth: YearMonth get() = ledger.thisMonth

    fun moveAccount(id: String, direction: Direction) = act { ledger.moveAccount(id, direction) }

    private fun act(block: suspend () -> Unit) { viewModelScope.launch { block() } }
}
