package io.github.sarathm1.networth.ledger

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

/** A person in the Household who can own Accounts. */
data class Member(val id: String, val name: String)

/** One thing that holds value or debt. [shares] maps each owning Member's ID to their percentage. */
data class Account(
    val id: String,
    val name: String,
    val type: AccountType,
    val shares: Map<String, Int>,
    val note: String,
    /** First month this Account belongs to the Household. */
    val addedIn: YearMonth,
    /** First month an archived Account is left out of; null while it's active. */
    val archivedFrom: YearMonth? = null,
) {
    /** Whether [month]'s Snapshot should include this Account. */
    fun isIn(month: YearMonth) = addedIn <= month && (archivedFrom == null || month < archivedFrom)
}

/** What the owner fills in to add or edit an Account. */
data class AccountDraft(val name: String, val typeId: String, val shares: Map<String, Int>, val note: String = "")

/** Which way to move a row in a reorderable list. */
enum class Direction(internal val step: Int) { Up(-1), Down(1) }

/** A change the Household's rules don't allow. Nothing was saved. */
class RuleBroken(message: String) : IllegalStateException(message)

/**
 * The Household's books: the one place that stores Members and what they own, and enforces the
 * rules about them. Screens and the Sheet mirror use this, never the database.
 */
class HouseholdLedger private constructor(private val db: LedgerDatabase, private val today: () -> LocalDate) {
    private val dao = db.dao()

    /** The calendar month today falls in: the latest one that can be recorded. */
    val thisMonth: YearMonth get() = YearMonth.from(today())

    /** Members, in the owner's order. */
    val members: Flow<List<Member>> = dao.members().map { rows -> rows.map { Member(it.id, it.name) } }

    /** Every type an Account can have: the built-in ones, then the owner's own. */
    val accountTypes: Flow<List<AccountType>> =
        dao.accountTypes().map { rows -> BUILT_IN_TYPES + rows.map { AccountType(it.id, it.name, it.side, builtIn = false) } }

    /** Accounts, in the owner's order. */
    val accounts: Flow<List<Account>> = combine(dao.accounts(), accountTypes) { rows, types ->
        val typeById = types.associateBy { it.id }
        rows.map { (row, owners) ->
            Account(row.id, row.name, typeById.getValue(row.typeId), owners.associate { it.memberId to it.percent }, row.note, row.addedIn, row.archivedFrom)
        }
    }

    suspend fun addMember(name: String): Member = db.withTransaction {
        val row = MemberRow(newId(), cleanName(name), dao.nextMemberPosition())
        dao.insert(row)
        Member(row.id, row.name)
    }

    suspend fun renameMember(id: String, name: String) = dao.renameMember(id, cleanName(name))

    /** Removes a Member who owns no Accounts; otherwise throws [RuleBroken]. */
    suspend fun removeMember(id: String) = db.withTransaction {
        val owned = accounts.first().count { id in it.shares }
        if (owned > 0) {
            val name = members.first().first { it.id == id }.name
            throw RuleBroken("$name owns $owned Account${if (owned == 1) "" else "s"}")
        }
        dao.deleteMember(id)
    }

    /** Swaps a Member with their neighbour; does nothing at either end of the list. */
    suspend fun moveMember(id: String, direction: Direction) = db.withTransaction {
        val rows = dao.members().first()
        val from = rows.indexOfFirst { it.id == id }
        val neighbour = rows.getOrNull(from + direction.step) ?: return@withTransaction
        dao.placeMember(id, neighbour.position)
        dao.placeMember(neighbour.id, rows[from].position)
    }

    /** Every recorded month, oldest first. */
    val snapshots: Flow<List<Snapshot>> = combine(dao.snapshots(), accounts) { rows, accounts ->
        rows.map { (row, valueRows) ->
            // Values from an archived Account's later months stay stored, so restoring it brings them back.
            val present = accounts.filter { it.isIn(row.month) }.map { it.id }.toSet()
            val values = valueRows.filter { it.accountId in present }.associate { it.accountId to it.rupees }
            Snapshot(row.month, row.recordedOn, values, netWorth(accounts, values), memberNetWorth(accounts, values))
        }
    }

    /** Everything the Household holds, for the Sheet mirror. */
    val export: Flow<HouseholdExport> = combine(members, accountTypes, accounts, snapshots, dao.snapshots()) { members, types, accounts, snapshots, stored ->
        HouseholdExport(members, types, accounts, snapshots, stored.map { (row, values) -> StoredMonth(row.month, row.recordedOn, values.associate { it.accountId to it.rupees }) })
    }

    /** The front page for the Household, or for one Member by their Ownership Shares. Null until a month is recorded. */
    fun dashboard(memberId: String? = null): Flow<Dashboard?> =
        combine(members, accounts, snapshots) { members, accounts, snapshots -> dashboard(memberId, members, accounts, snapshots) }

    /** What the monthly update starts from for [month]. */
    fun monthUpdate(month: YearMonth): Flow<MonthUpdate> =
        combine(accounts, snapshots) { accounts, snapshots -> monthUpdate(month, accounts, snapshots) }

    /**
     * Records [month] with a value in whole rupees for each Account, replacing any earlier Snapshot of it.
     * An Account that was only added later starts in [month] instead if it's given a value.
     */
    suspend fun record(month: YearMonth, values: Map<String, Long>) = db.withTransaction {
        val accounts = accounts.first()
        accounts.firstOrNull { it.isIn(month) && it.id !in values }?.let { throw RuleBroken("${it.name} needs a value") }
        if (values.isEmpty()) throw RuleBroken("Enter at least one value")
        accounts.filter { it.id in values && it.addedIn > month }.forEach { dao.startAccount(it.id, month) }
        dao.deleteSnapshot(month)
        dao.insert(SnapshotRow(month, today()))
        dao.insertValues(values.map { (accountId, rupees) -> SnapshotValueRow(month, accountId, rupees) })
    }

    /** Adds the owner's own Account Type and returns its ID. */
    suspend fun addAccountType(name: String, side: Side): String = db.withTransaction {
        newId().also { dao.insert(AccountTypeRow(it, cleanName(name), side, dao.nextAccountTypePosition())) }
    }

    /** Renames a custom type, or switches its side while no Account uses it. */
    suspend fun editAccountType(id: String, name: String, side: Side) = db.withTransaction {
        if (accountTypes.first().first { it.id == id }.side != side) requireUnused(id)
        dao.updateAccountType(id, cleanName(name), side)
    }

    /** Deletes a custom type no Account uses; otherwise throws [RuleBroken]. */
    suspend fun deleteAccountType(id: String) = db.withTransaction { requireUnused(id); dao.deleteAccountType(id) }

    /** Archived Accounts count as using their type: earlier Snapshots still need it. */
    private suspend fun requireUnused(typeId: String) {
        val users = accounts.first().filter { it.type.id == typeId }
        if (users.isNotEmpty()) throw RuleBroken("${users.first().type.name} is used by ${users.size} Account${if (users.size == 1) "" else "s"}")
    }

    /** Adds an Account that belongs to the Household [from] that month on; earlier months don't have it. */
    suspend fun addAccount(draft: AccountDraft, from: YearMonth = thisMonth): String = db.withTransaction {
        val id = newId()
        dao.insert(AccountRow(id, cleanName(draft.name), draft.typeId, draft.note, dao.nextAccountPosition(), from))
        dao.insertOwners(draft.ownersOf(id))
        id
    }

    suspend fun editAccount(id: String, draft: AccountDraft) = db.withTransaction {
        dao.updateAccount(id, cleanName(draft.name), draft.typeId, draft.note)
        dao.deleteOwners(id)
        dao.insertOwners(draft.ownersOf(id))
    }

    /** Leaves an Account out [from] that month onward. Earlier Snapshots keep it. */
    suspend fun archiveAccount(id: String, from: YearMonth) = dao.archiveAccount(id, from)

    /** Makes an archived Account active again, in every month since it was archived. */
    suspend fun restoreAccount(id: String) = dao.archiveAccount(id, from = null)

    /** Swaps an Account with its neighbour in the same list: Assets, Liabilities and archived Accounts are separate. */
    suspend fun moveAccount(id: String, direction: Direction) = db.withTransaction {
        val listOf = accounts.first().associate { it.id to (it.type.side to (it.archivedFrom != null)) }
        val rows = dao.accounts().first().map { it.account }.filter { listOf[it.id] == listOf[id] }
        val from = rows.indexOfFirst { it.id == id }
        val neighbour = rows.getOrNull(from + direction.step) ?: return@withTransaction
        dao.placeAccount(id, neighbour.position)
        dao.placeAccount(neighbour.id, rows[from].position)
    }

    /**
     * Replaces everything on this phone with [backup], as a restore from the Sheet does. It all goes
     * in or none of it does: a backup that breaks the Household's rules throws [RuleBroken].
     */
    suspend fun replaceAll(backup: HouseholdBackup) = db.withTransaction {
        dao.deleteAllValues(); dao.deleteAllSnapshots(); dao.deleteAllOwners(); dao.deleteAllAccounts(); dao.deleteAllAccountTypes(); dao.deleteAllMembers()
        backup.members.forEachIndexed { i, m -> dao.insert(MemberRow(m.id, cleanName(m.name), i)) }
        val builtIn = BUILT_IN_TYPES.map { it.id }.toSet()
        backup.types.filter { it.id !in builtIn }.forEachIndexed { i, t -> dao.insert(AccountTypeRow(t.id, cleanName(t.name), t.side, i)) }
        val known = builtIn + backup.types.map { it.id }
        backup.accounts.forEachIndexed { i, a ->
            if (a.type.id !in known) throw RuleBroken("${a.name} has an unknown Account Type")
            dao.insert(AccountRow(a.id, cleanName(a.name), a.type.id, a.note, i, a.addedIn, a.archivedFrom))
            dao.insertOwners(AccountDraft(a.name, a.type.id, a.shares).ownersOf(a.id))
        }
        backup.stored.forEach { month ->
            dao.insert(SnapshotRow(month.month, month.recordedOn))
            dao.insertValues(month.values.map { (accountId, rupees) -> SnapshotValueRow(month.month, accountId, rupees) })
        }
    }

    private fun AccountDraft.ownersOf(accountId: String): List<OwnershipRow> {
        if (shares.values.sum() != 100 || shares.values.any { it <= 0 }) throw RuleBroken("Ownership Shares must add up to 100%")
        return shares.map { (memberId, percent) -> OwnershipRow(accountId, memberId, percent) }
    }

    fun close() = db.close()

    companion object {
        /** The phone's own copy, kept between launches. */
        fun open(context: Context) =
            HouseholdLedger(Room.databaseBuilder(context, LedgerDatabase::class.java, "household.db").build(), LocalDate::now)

        fun inMemory(context: Context, today: () -> LocalDate = LocalDate::now) =
            HouseholdLedger(Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java).build(), today)
    }
}

private fun cleanName(name: String) = name.trim().ifEmpty { throw RuleBroken("A name is needed") }

private val ID_ALPHABET = ('a'..'z') + ('0'..'9')

/** Short random ID (ADR 0002): readable in the Sheet, and never reused for something else. */
private fun newId(): String = String(CharArray(8) { ID_ALPHABET.random() })
