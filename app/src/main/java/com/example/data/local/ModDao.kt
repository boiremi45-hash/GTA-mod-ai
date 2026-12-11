package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ModDao {
    @Query("SELECT * FROM mods ORDER BY createdAt DESC")
    fun observeAllMods(): Flow<List<ModEntity>>

    @Query("SELECT * FROM mods WHERE id = :id LIMIT 1")
    fun observeModById(id: String): Flow<ModEntity?>

    @Query("SELECT * FROM mods WHERE id = :id LIMIT 1")
    suspend fun getModById(id: String): ModEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMod(mod: ModEntity)

    @Query("UPDATE mods SET status = :status, patchedAt = :patchedAt WHERE id = :id")
    suspend fun updateModStatus(id: String, status: String, patchedAt: Long?)

    @Query("DELETE FROM mods WHERE id = :id")
    suspend fun deleteModById(id: String)

    @Query("SELECT * FROM backups ORDER BY createdAt DESC")
    fun observeAllBackups(): Flow<List<BackupEntity>>

    @Query("SELECT * FROM backups WHERE modId = :modId ORDER BY createdAt DESC")
    suspend fun getBackupsForMod(modId: String): List<BackupEntity>

    @Query("SELECT * FROM backups WHERE id = :backupId LIMIT 1")
    suspend fun getBackupById(backupId: String): BackupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackup(backup: BackupEntity)

    @Query("UPDATE backups SET isRestored = :restored WHERE id = :backupId")
    suspend fun markBackupRestored(backupId: String, restored: Boolean)

    @Query("DELETE FROM backups WHERE id = :backupId")
    suspend fun deleteBackupById(backupId: String)

    @Query("SELECT * FROM patch_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeRecentLogs(): Flow<List<PatchLogEntity>>

    @Insert
    suspend fun insertLog(log: PatchLogEntity)
}
