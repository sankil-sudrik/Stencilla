package com.stencilla.app.data.local.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/** What the server already has of one record, so only changes are sent. It lives in this database on purpose:
 * if the closet here is ever wiped, this is wiped with it and the closet is fetched again instead of being deleted there. */
@Entity(tableName = "backup_state")
data class BackupStateEntity(
    @PrimaryKey val key: String,    // "item:<id>", "outfit:<id>", "feedback:<id>"; "owner" holds the account's email
    val data: String,
    val photoSent: Boolean = false, // unused since photos stay on the phone; removing it needs a database migration
)

@Dao
interface BackupStateDao {
    @Query("SELECT * FROM backup_state")
    fun observeAll(): Flow<List<BackupStateEntity>>

    @Query("SELECT * FROM backup_state")
    suspend fun getAll(): List<BackupStateEntity>

    @Query("SELECT * FROM backup_state WHERE `key` = :key")
    suspend fun get(key: String): BackupStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: BackupStateEntity)

    @Query("DELETE FROM backup_state WHERE `key` = :key")
    suspend fun delete(key: String)
}
