package io.github.sarathm1.networth.ledger

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

@Entity(tableName = "member")
internal data class MemberRow(@PrimaryKey val id: String, val name: String, val position: Int)

@Entity(tableName = "account")
internal data class AccountRow(
    @PrimaryKey val id: String, val name: String, val typeId: String, val note: String, val position: Int,
    /** First month this Account belongs to. */
    val addedIn: YearMonth,
    /** First month it's left out of, or null while active. */
    val archivedFrom: YearMonth? = null,
)

/** A type the owner added; built-in ones are in code. */
@Entity(tableName = "account_type")
internal data class AccountTypeRow(@PrimaryKey val id: String, val name: String, val side: Side, val position: Int)

/** One recorded month. Its values are in [SnapshotValueRow]; a month with no Snapshot has no rows at all. */
@Entity(tableName = "snapshot")
internal data class SnapshotRow(@PrimaryKey val month: YearMonth, val recordedOn: LocalDate)

@Entity(
    tableName = "snapshot_value", primaryKeys = ["month", "accountId"], indices = [Index("accountId")],
    foreignKeys = [
        ForeignKey(SnapshotRow::class, parentColumns = ["month"], childColumns = ["month"], onDelete = ForeignKey.CASCADE),
        ForeignKey(AccountRow::class, parentColumns = ["id"], childColumns = ["accountId"]),
    ],
)
internal data class SnapshotValueRow(val month: YearMonth, val accountId: String, val rupees: Long)

internal data class SnapshotWithValues(
    @Embedded val snapshot: SnapshotRow,
    @Relation(parentColumn = "month", entityColumn = "month") val values: List<SnapshotValueRow>,
)

/** Months are stored as 2026-12 and dates as 2026-12-20, so they sort correctly and read plainly. */
internal class DateConverters {
    @TypeConverter fun month(value: String?): YearMonth? = value?.let(YearMonth::parse)
    @TypeConverter fun month(value: YearMonth?): String? = value?.toString()
    @TypeConverter fun date(value: String): LocalDate = LocalDate.parse(value)
    @TypeConverter fun date(value: LocalDate): String = value.toString()
}

/** One owner of one Account. The percentages of an Account's owners add up to 100. */
@Entity(
    tableName = "ownership", primaryKeys = ["accountId", "memberId"], indices = [Index("memberId")],
    foreignKeys = [
        ForeignKey(AccountRow::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(MemberRow::class, parentColumns = ["id"], childColumns = ["memberId"]),
    ],
)
internal data class OwnershipRow(val accountId: String, val memberId: String, val percent: Int)

internal data class AccountWithOwners(
    @Embedded val account: AccountRow,
    @Relation(parentColumn = "id", entityColumn = "accountId") val owners: List<OwnershipRow>,
)

@Dao
internal interface LedgerDao {
    @Query("SELECT * FROM member ORDER BY position")
    fun members(): Flow<List<MemberRow>>

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM member")
    suspend fun nextMemberPosition(): Int

    @Insert suspend fun insert(row: MemberRow)

    @Query("UPDATE member SET name = :name WHERE id = :id")
    suspend fun renameMember(id: String, name: String)

    @Query("UPDATE member SET position = :position WHERE id = :id")
    suspend fun placeMember(id: String, position: Int)

    @Query("DELETE FROM member WHERE id = :id")
    suspend fun deleteMember(id: String)

    @Query("SELECT * FROM account_type ORDER BY position")
    fun accountTypes(): Flow<List<AccountTypeRow>>

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM account_type")
    suspend fun nextAccountTypePosition(): Int

    @Insert suspend fun insert(row: AccountTypeRow)

    @Query("UPDATE account_type SET name = :name, side = :side WHERE id = :id")
    suspend fun updateAccountType(id: String, name: String, side: Side)

    @Query("DELETE FROM account_type WHERE id = :id")
    suspend fun deleteAccountType(id: String)

    @Transaction
    @Query("SELECT * FROM account ORDER BY position")
    fun accounts(): Flow<List<AccountWithOwners>>

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM account")
    suspend fun nextAccountPosition(): Int

    @Insert suspend fun insert(row: AccountRow)

    @Insert suspend fun insertOwners(rows: List<OwnershipRow>)

    @Query("UPDATE account SET name = :name, typeId = :typeId, note = :note WHERE id = :id")
    suspend fun updateAccount(id: String, name: String, typeId: String, note: String)

    @Query("UPDATE account SET addedIn = :month WHERE id = :id")
    suspend fun startAccount(id: String, month: YearMonth)

    @Query("UPDATE account SET archivedFrom = :from WHERE id = :id")
    suspend fun archiveAccount(id: String, from: YearMonth?)

    @Query("UPDATE account SET position = :position WHERE id = :id")
    suspend fun placeAccount(id: String, position: Int)

    @Transaction
    @Query("SELECT * FROM snapshot ORDER BY month")
    fun snapshots(): Flow<List<SnapshotWithValues>>

    @Query("DELETE FROM snapshot WHERE month = :month")
    suspend fun deleteSnapshot(month: YearMonth)

    @Insert suspend fun insert(row: SnapshotRow)

    @Insert suspend fun insertValues(rows: List<SnapshotValueRow>)

    @Query("DELETE FROM ownership WHERE accountId = :accountId")
    suspend fun deleteOwners(accountId: String)

    @Query("DELETE FROM snapshot_value") suspend fun deleteAllValues()
    @Query("DELETE FROM snapshot") suspend fun deleteAllSnapshots()
    @Query("DELETE FROM ownership") suspend fun deleteAllOwners()
    @Query("DELETE FROM account") suspend fun deleteAllAccounts()
    @Query("DELETE FROM account_type") suspend fun deleteAllAccountTypes()
    @Query("DELETE FROM member") suspend fun deleteAllMembers()
}

@Database(
    entities = [MemberRow::class, AccountTypeRow::class, AccountRow::class, OwnershipRow::class, SnapshotRow::class, SnapshotValueRow::class],
    version = 1,
)
@TypeConverters(DateConverters::class)
internal abstract class LedgerDatabase : RoomDatabase() {
    abstract fun dao(): LedgerDao
}
