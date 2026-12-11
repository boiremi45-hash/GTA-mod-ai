package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mods")
data class ModEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val prompt: String,
    val summary: String,
    val targetSlot: String,
    val targetRelativePath: String,
    val generatedPayload: String,
    val secondaryPayload: String,
    val textureImagePath: String?,
    val status: String,
    val createdAt: Long,
    val patchedAt: Long? = null
)

@Entity(tableName = "backups")
data class BackupEntity(
    @PrimaryKey val id: String,
    val modId: String?,
    val modTitle: String,
    val fileName: String,
    val relativePath: String,
    val safDocumentUri: String,
    val localBackupPath: String,
    val sha256Hash: String,
    val byteSize: Long,
    val createdAt: Long,
    val isRestored: Boolean = false
)

@Entity(tableName = "patch_logs")
data class PatchLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modId: String,
    val modTitle: String,
    val action: String,
    val details: String,
    val success: Boolean,
    val timestamp: Long
)
