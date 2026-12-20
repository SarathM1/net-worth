package io.github.sarathm1.networth.ledger

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "member")
internal data class MemberRow(@PrimaryKey val id: String, val name: String, val position: Int)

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
}

@Database(entities = [MemberRow::class], version = 1)
internal abstract class LedgerDatabase : RoomDatabase() {
    abstract fun dao(): LedgerDao
}
