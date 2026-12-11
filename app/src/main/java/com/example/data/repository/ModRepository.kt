package com.example.data.repository

import com.example.data.local.BackupEntity
import com.example.data.local.ModDao
import com.example.data.local.ModEntity
import com.example.data.local.PatchLogEntity
import kotlinx.coroutines.flow.Flow

class ModRepository(private val modDao: ModDao) {
    val allMods: Flow<List<ModEntity>> = modDao.observeAllMods()
    val allBackups: Flow<List<BackupEntity>> = modDao.observeAllBackups()
    val recentLogs: Flow<List<PatchLogEntity>> = modDao.observeRecentLogs()

    fun observeMod(id: String): Flow<ModEntity?> = modDao.observeModById(id)

    suspend fun getMod(id: String): ModEntity? = modDao.getModById(id)

    suspend fun saveMod(mod: ModEntity) = modDao.upsertMod(mod)

    suspend fun updateModStatus(id: String, status: String, patchedAt: Long? = null) =
        modDao.updateModStatus(id, status, patchedAt)

    suspend fun deleteMod(id: String) = modDao.deleteModById(id)

    suspend fun saveBackup(backup: BackupEntity) = modDao.insertBackup(backup)

    suspend fun getBackupsForMod(modId: String): List<BackupEntity> = modDao.getBackupsForMod(modId)

    suspend fun getBackup(backupId: String): BackupEntity? = modDao.getBackupById(backupId)

    suspend fun markBackupRestored(backupId: String, restored: Boolean) =
        modDao.markBackupRestored(backupId, restored)

    suspend fun deleteBackup(backupId: String) = modDao.deleteBackupById(backupId)

    suspend fun logAction(
        modId: String,
        modTitle: String,
        action: String,
        details: String,
        success: Boolean
    ) {
        modDao.insertLog(
            PatchLogEntity(
                modId = modId,
                modTitle = modTitle,
                action = action,
                details = details,
                success = success,
                timestamp = System.currentTimeMillis()
            )
        )
    }
}
