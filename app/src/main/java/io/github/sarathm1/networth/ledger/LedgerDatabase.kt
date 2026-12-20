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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "member")
internal data class MemberRow(@PrimaryKey val id: String, val name: String, val position: Int)

@Entity(tableName = "account")
internal data class AccountRow(
    @PrimaryKey val id: String, val name: String, val typeId: String, val note: String, val position: Int,
)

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

    @Transaction
    @Query("SELECT * FROM account ORDER BY position")
    fun accounts(): Flow<List<AccountWithOwners>>

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM account")
    suspend fun nextAccountPosition(): Int

    @Insert suspend fun insert(row: AccountRow)

    @Insert suspend fun insertOwners(rows: List<OwnershipRow>)

    @Query("UPDATE account SET name = :name, typeId = :typeId, note = :note WHERE id = :id")
    suspend fun updateAccount(id: String, name: String, typeId: String, note: String)

    @Query("UPDATE account SET position = :position WHERE id = :id")
    suspend fun placeAccount(id: String, position: Int)

    @Query("DELETE FROM ownership WHERE accountId = :accountId")
    suspend fun deleteOwners(accountId: String)
}

@Database(entities = [MemberRow::class, AccountRow::class, OwnershipRow::class], version = 1)
internal abstract class LedgerDatabase : RoomDatabase() {
    abstract fun dao(): LedgerDao
}
