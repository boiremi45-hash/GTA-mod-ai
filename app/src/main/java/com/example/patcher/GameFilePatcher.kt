package com.example.patcher

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.example.data.local.BackupEntity
import com.example.data.local.ModEntity
import com.example.data.model.GameDirectoryScanResult
import com.example.data.model.GameFileType
import com.example.data.model.ModCategory
import com.example.data.model.ModStatus
import com.example.data.model.ScannedGameFile
import com.example.data.repository.ModRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

private const val TAG = "GameFilePatcher"
private const val MAX_SCAN_DEPTH = 4
private const val MAX_SCAN_ENTRIES = 400

data class PatchOutcome(
    val success: Boolean,
    val message: String,
    val patchedPath: String,
    val backupCreated: BackupEntity? = null
)

class GameFilePatcher(
    private val context: Context,
    private val repository: ModRepository
) {
    private val resolver = context.contentResolver

    suspend fun scanGameDirectory(treeUri: Uri): GameDirectoryScanResult = withContext(Dispatchers.IO) {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val folderName = getDocumentDisplayName(treeUri, rootDocId) ?: "Selected Game Folder"
        val discovered = mutableListOf<ScannedGameFile>()

        walkTree(
            treeUri = treeUri,
            parentDocId = rootDocId,
            relativePrefix = "",
            depth = 0,
            out = discovered
        )

        val hasHandling = discovered.any { it.name.equals("handling.cfg", ignoreCase = true) }
        val hasCleo = discovered.any {
            (it.isDirectory && it.name.equals("cleo", ignoreCase = true)) ||
                it.name.endsWith(".csa", ignoreCase = true) ||
                it.name.endsWith(".csi", ignoreCase = true)
        }
        val hasTexDb = discovered.any {
            (it.isDirectory && it.name.equals("texdb", ignoreCase = true)) ||
                it.name.equals("txd.txt", ignoreCase = true) ||
                it.name.endsWith(".txd", ignoreCase = true)
        }
        val hasImgs = discovered.any { it.name.endsWith(".img", ignoreCase = true) }
        val isGtaStructure = hasHandling || hasCleo || hasTexDb || hasImgs ||
            discovered.any {
                it.name.equals("vehicles.ide", ignoreCase = true) ||
                    it.name.equals("carcols.dat", ignoreCase = true) ||
                    it.name.equals("gta3.img", ignoreCase = true)
            }

        repository.logAction(
            modId = "system_scan",
            modTitle = folderName,
            action = "SCAN",
            details = "Scanned ${discovered.size} entries in '$folderName' (GTA SA structure: $isGtaStructure)",
            success = true
        )

        GameDirectoryScanResult(
            rootUri = treeUri.toString(),
            folderName = folderName,
            isGtaSaStructureDetected = isGtaStructure,
            totalFiles = discovered.count { !it.isDirectory },
            hasHandlingCfg = hasHandling,
            hasCleoFolder = hasCleo,
            hasTexDb = hasTexDb,
            hasImgArchives = hasImgs,
            discoveredFiles = discovered.sortedWith(
                compareBy<ScannedGameFile> { !it.isDirectory }.thenBy { it.relativePath.lowercase() }
            ),
            scannedAt = System.currentTimeMillis()
        )
    }

    suspend fun initializeModStageFolder(treeUri: Uri): GameDirectoryScanResult = withContext(Dispatchers.IO) {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val dataDirId = ensureSubdirectory(treeUri, rootDocId, "data")
        ensureSubdirectory(treeUri, rootDocId, "cleo")
        ensureSubdirectory(treeUri, rootDocId, "texdb")
        ensureSubdirectory(treeUri, rootDocId, "models")

        val existingHandling = findChildDocument(treeUri, dataDirId, "handling.cfg")
        if (existingHandling == null) {
            val createdUri = createDocument(treeUri, dataDirId, "text/plain", "handling.cfg")
            val defaultHandling = """
                ; GTA San Andreas Android Mod Stage - handling.cfg
                ; Original baseline vehicle physics rows
                INFERNUS 1400.0 2800.0 1.8 0.0 0.0 -0.25 70 0.85 0.90 0.50 5 240.0 34.0 10.0 4 P 11.0 0.50 0 30.0 1.2 0.19 0.0 0.25 -0.10 0.5 0.4 0.37 0.72 95000 40002804 4000000 1 1 0
                ELEGY 1350.0 2600.0 2.0 0.0 0.0 -0.20 70 0.82 0.88 0.52 5 215.0 28.0 10.0 R P 10.0 0.52 0 35.0 1.3 0.16 0.0 0.28 -0.12 0.5 0.3 0.45 0.65 35000 280000 0 0 1 0
                SAVANNA 1500.0 3400.0 2.1 0.0 0.1 -0.15 75 0.72 0.82 0.48 5 185.0 22.0 10.0 R P 7.5 0.50 0 32.0 1.1 0.14 0.0 0.30 -0.15 0.5 0.3 0.40 0.55 35000 2000 0 0 1 0
                SULTAN 1400.0 2700.0 2.0 0.0 0.0 -0.20 70 0.85 0.90 0.50 5 210.0 30.0 10.0 4 P 11.5 0.53 0 32.0 1.4 0.18 0.0 0.26 -0.11 0.5 0.4 0.42 0.65 35000 20000000 0 0 1 0
            """.trimIndent()
            writeBytesToUri(createdUri, defaultHandling.toByteArray(Charsets.UTF_8))
        }

        val existingCarcols = findChildDocument(treeUri, dataDirId, "carcols.dat")
        if (existingCarcols == null) {
            val createdUri = createDocument(treeUri, dataDirId, "text/plain", "carcols.dat")
            val defaultCarcols = """
                # GTA San Andreas Android - carcols.dat
                col
                0,0,0
                245,245,245
                16,185,129
                245,158,11
                end
                car
                infernus, 1,1, 2,2
                elegy, 0,1, 3,1
                savanna, 2,1, 3,2
                end
            """.trimIndent()
            writeBytesToUri(createdUri, defaultCarcols.toByteArray(Charsets.UTF_8))
        }

        scanGameDirectory(treeUri)
    }

    suspend fun patchModToGameDirectory(
        mod: ModEntity,
        rootTreeUri: Uri,
        autoBackup: Boolean
    ): PatchOutcome = withContext(Dispatchers.IO) {
        val rootDocId = DocumentsContract.getTreeDocumentId(rootTreeUri)
        var createdBackup: BackupEntity? = null

        val patchedPath = when (ModCategory.valueOf(mod.category)) {
            ModCategory.SCRIPT -> {
                val cleoDirId = ensureSubdirectory(rootTreeUri, rootDocId, "cleo")
                val fileName = mod.targetRelativePath.substringAfterLast('/')
                    .ifBlank { "ai_script_${mod.id.take(6)}.csa.txt" }
                val existingDoc = findChildDocument(rootTreeUri, cleoDirId, fileName)
                val targetUri = if (existingDoc != null) {
                    if (autoBackup) {
                        createdBackup = createBackupFromUri(
                            modId = mod.id,
                            modTitle = mod.title,
                            fileName = fileName,
                            relativePath = "cleo/$fileName",
                            sourceUri = existingDoc
                        )
                    }
                    existingDoc
                } else {
                    createDocument(rootTreeUri, cleoDirId, "text/plain", fileName)
                }
                writeBytesToUri(targetUri, mod.generatedPayload.toByteArray(Charsets.UTF_8))
                "cleo/$fileName"
            }

            ModCategory.VEHICLE -> {
                val dataDirId = ensureSubdirectory(rootTreeUri, rootDocId, "data")
                val existingHandling = findChildDocument(rootTreeUri, dataDirId, "handling.cfg")
                val targetUri = if (existingHandling != null) {
                    if (autoBackup) {
                        createdBackup = createBackupFromUri(
                            modId = mod.id,
                            modTitle = mod.title,
                            fileName = "handling.cfg",
                            relativePath = "data/handling.cfg",
                            sourceUri = existingHandling
                        )
                    }
                    val currentText = readTextFromUri(existingHandling)
                    val patchedText = patchHandlingCfgContent(
                        original = currentText,
                        baseModelId = mod.targetSlot.trim().uppercase(),
                        newLine = mod.generatedPayload.trim()
                    )
                    writeBytesToUri(existingHandling, patchedText.toByteArray(Charsets.UTF_8))
                    existingHandling
                } else {
                    val createdUri = createDocument(rootTreeUri, dataDirId, "text/plain", "handling.cfg")
                    val content = "; Patched by SA Mod AI\n${mod.generatedPayload.trim()}\n"
                    writeBytesToUri(createdUri, content.toByteArray(Charsets.UTF_8))
                    createdUri
                }

                // Also write vehicle livery texture if generated
                mod.textureImagePath?.let { imgPath ->
                    val imgFile = File(imgPath)
                    if (imgFile.exists()) {
                        val texDirId = ensureSubdirectory(rootTreeUri, rootDocId, "texdb")
                        val texName = "${mod.targetSlot.lowercase()}_livery_${mod.id.take(4)}.png"
                        val texUri = findChildDocument(rootTreeUri, texDirId, texName)
                            ?: createDocument(rootTreeUri, texDirId, "image/png", texName)
                        writeBytesToUri(texUri, imgFile.readBytes())
                    }
                }
                "data/handling.cfg (${mod.targetSlot})"
            }

            ModCategory.SKIN -> {
                val texDirId = ensureSubdirectory(rootTreeUri, rootDocId, "texdb")
                val pngName = mod.targetRelativePath.substringAfterLast('/')
                    .ifBlank { "skin_${mod.id.take(6)}.png" }
                val existingPng = findChildDocument(rootTreeUri, texDirId, pngName)
                val targetPngUri = if (existingPng != null) {
                    if (autoBackup) {
                        createdBackup = createBackupFromUri(
                            modId = mod.id,
                            modTitle = mod.title,
                            fileName = pngName,
                            relativePath = "texdb/$pngName",
                            sourceUri = existingPng
                        )
                    }
                    existingPng
                } else {
                    createDocument(rootTreeUri, texDirId, "image/png", pngName)
                }

                val localTexture = mod.textureImagePath?.let { File(it) }
                if (localTexture != null && localTexture.exists()) {
                    writeBytesToUri(targetPngUri, localTexture.readBytes())
                }

                val manifestName = "${pngName.removeSuffix(".png")}_txd.txt"
                val existingManifest = findChildDocument(rootTreeUri, texDirId, manifestName)
                    ?: createDocument(rootTreeUri, texDirId, "text/plain", manifestName)
                val manifestContent = buildString {
                    appendLine("# GTA SA Skin Mod Manifest - ${mod.title}")
                    appendLine("# Target Slot: ${mod.targetSlot}")
                    appendLine("# Texture File: texdb/$pngName")
                    appendLine()
                    appendLine(mod.generatedPayload)
                }
                writeBytesToUri(existingManifest, manifestContent.toByteArray(Charsets.UTF_8))
                "texdb/$pngName"
            }
        }

        val now = System.currentTimeMillis()
        repository.updateModStatus(mod.id, ModStatus.PATCHED.name, now)
        repository.logAction(
            modId = mod.id,
            modTitle = mod.title,
            action = "PATCH",
            details = buildString {
                append("Patched '${mod.title}' to $patchedPath.")
                if (createdBackup != null) {
                    append(" Original file backed up (SHA-256: ${createdBackup.sha256Hash.take(10)}...).")
                }
            },
            success = true
        )

        PatchOutcome(
            success = true,
            message = "Successfully patched to $patchedPath",
            patchedPath = patchedPath,
            backupCreated = createdBackup
        )
    }

    suspend fun backupAllDetectedConfigs(
        scanResult: GameDirectoryScanResult
    ): Int = withContext(Dispatchers.IO) {
        val importantFiles = scanResult.discoveredFiles.filter {
            !it.isDirectory && it.fileType in setOf(
                GameFileType.HANDLING_CFG,
                GameFileType.VEHICLE_IDE,
                GameFileType.CARCOLS_DAT,
                GameFileType.CLEO_SCRIPT,
                GameFileType.DATA_CONFIG
            )
        }
        var count = 0
        for (file in importantFiles) {
            runCatching {
                createBackupFromUri(
                    modId = null,
                    modTitle = "Manual Snapshot",
                    fileName = file.name,
                    relativePath = file.relativePath,
                    sourceUri = Uri.parse(file.uriString)
                )
                count++
            }.onFailure { e ->
                Log.w(TAG, "Failed backing up ${file.relativePath}", e)
            }
        }
        repository.logAction(
            modId = "manual_snapshot",
            modTitle = scanResult.folderName,
            action = "BACKUP",
            details = "Created manual integrity snapshot of $count game config/script files.",
            success = count > 0
        )
        count
    }

    suspend fun createBackupFromUri(
        modId: String?,
        modTitle: String,
        fileName: String,
        relativePath: String,
        sourceUri: Uri
    ): BackupEntity = withContext(Dispatchers.IO) {
        val bytes = resolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Unable to read original file $relativePath for backup.")

        val sha256 = sha256Hex(bytes)
        val backupId = UUID.randomUUID().toString()
        val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
        val backupFile = File(backupDir, "${backupId}_$fileName.bak")
        FileOutputStream(backupFile).use { it.write(bytes) }

        val entity = BackupEntity(
            id = backupId,
            modId = modId,
            modTitle = modTitle,
            fileName = fileName,
            relativePath = relativePath,
            safDocumentUri = sourceUri.toString(),
            localBackupPath = backupFile.absolutePath,
            sha256Hash = sha256,
            byteSize = bytes.size.toLong(),
            createdAt = System.currentTimeMillis(),
            isRestored = false
        )
        repository.saveBackup(entity)
        repository.logAction(
            modId = modId ?: "snapshot",
            modTitle = fileName,
            action = "BACKUP",
            details = "Backed up $relativePath (${bytes.size} bytes, SHA-256 ${sha256.take(12)}...)",
            success = true
        )
        entity
    }

    suspend fun verifyBackupIntegrity(backup: BackupEntity): Boolean = withContext(Dispatchers.IO) {
        val file = File(backup.localBackupPath)
        if (!file.exists()) {
            repository.logAction(
                modId = backup.modId ?: backup.id,
                modTitle = backup.fileName,
                action = "VERIFY",
                details = "Backup file missing on disk for ${backup.relativePath}.",
                success = false
            )
            return@withContext false
        }
        val actualHash = sha256Hex(file.readBytes())
        val valid = actualHash.equals(backup.sha256Hash, ignoreCase = true)
        repository.logAction(
            modId = backup.modId ?: backup.id,
            modTitle = backup.fileName,
            action = "VERIFY",
            details = if (valid) {
                "Integrity verified for ${backup.relativePath} (SHA-256 match)."
            } else {
                "Checksum mismatch on ${backup.relativePath}!"
            },
            success = valid
        )
        valid
    }

    suspend fun restoreBackup(backup: BackupEntity): Boolean = withContext(Dispatchers.IO) {
        val file = File(backup.localBackupPath)
        if (!file.exists()) return@withContext false
        val bytes = file.readBytes()
        val actualHash = sha256Hex(bytes)
        if (!actualHash.equals(backup.sha256Hash, ignoreCase = true)) {
            repository.logAction(
                modId = backup.modId ?: backup.id,
                modTitle = backup.fileName,
                action = "RESTORE",
                details = "Aborted restore: backup checksum verification failed.",
                success = false
            )
            return@withContext false
        }

        val targetUri = Uri.parse(backup.safDocumentUri)
        writeBytesToUri(targetUri, bytes)
        repository.markBackupRestored(backup.id, true)
        backup.modId?.let { modId ->
            repository.updateModStatus(modId, ModStatus.ROLLED_BACK.name, null)
        }
        repository.logAction(
            modId = backup.modId ?: backup.id,
            modTitle = backup.fileName,
            action = "RESTORE",
            details = "Restored original ${backup.relativePath} (${bytes.size} bytes) to device game directory.",
            success = true
        )
        true
    }

    private fun patchHandlingCfgContent(
        original: String,
        baseModelId: String,
        newLine: String
    ): String {
        val lines = original.lines().toMutableList()
        val cleanModel = baseModelId.split(Regex("\\s+")).firstOrNull()?.uppercase() ?: baseModelId
        val idx = lines.indexOfFirst { line ->
            val trimmed = line.trim()
            trimmed.isNotEmpty() &&
                !trimmed.startsWith(";") &&
                !trimmed.startsWith("#") &&
                trimmed.split(Regex("\\s+")).firstOrNull()?.equals(cleanModel, ignoreCase = true) == true
        }
        if (idx >= 0) {
            lines[idx] = newLine
        } else {
            lines.add("; Patched by SA Mod AI ($cleanModel)")
            lines.add(newLine)
        }
        return lines.joinToString("\n")
    }

    private fun walkTree(
        treeUri: Uri,
        parentDocId: String,
        relativePrefix: String,
        depth: Int,
        out: MutableList<ScannedGameFile>
    ) {
        if (depth > MAX_SCAN_DEPTH || out.size >= MAX_SCAN_ENTRIES) return

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

            while (cursor.moveToNext() && out.size < MAX_SCAN_ENTRIES) {
                val docId = cursor.getString(idIdx)
                val name = cursor.getString(nameIdx) ?: continue
                val mime = cursor.getString(mimeIdx) ?: ""
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                val relPath = if (relativePrefix.isEmpty()) name else "$relativePrefix/$name"
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                out.add(
                    ScannedGameFile(
                        name = name,
                        relativePath = relPath,
                        uriString = docUri.toString(),
                        sizeBytes = size,
                        fileType = classifyFile(name, relPath),
                        isDirectory = isDir
                    )
                )

                if (isDir) {
                    walkTree(treeUri, docId, relPath, depth + 1, out)
                }
            }
        }
    }

    private fun ensureSubdirectory(treeUri: Uri, parentDocId: String, folderName: String): String {
        val existingUri = findChildDocument(treeUri, parentDocId, folderName)
        if (existingUri != null) {
            return DocumentsContract.getDocumentId(existingUri)
        }
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val created = DocumentsContract.createDocument(
            resolver,
            parentUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            folderName
        ) ?: throw IllegalStateException("Could not create folder '$folderName' in selected directory.")
        return DocumentsContract.getDocumentId(created)
    }

    private fun findChildDocument(treeUri: Uri, parentDocId: String, targetName: String): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)
                if (name != null && name.equals(targetName, ignoreCase = true)) {
                    val docId = cursor.getString(idIdx)
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }
            }
        }
        return null
    }

    private fun createDocument(
        treeUri: Uri,
        parentDocId: String,
        mimeType: String,
        displayName: String
    ): Uri {
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        return DocumentsContract.createDocument(resolver, parentUri, mimeType, displayName)
            ?: throw IllegalStateException("Failed to create file '$displayName'")
    }

    private fun getDocumentDisplayName(treeUri: Uri, docId: String): String? {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        resolver.query(
            docUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getString(0)
            }
        }
        return null
    }

    private fun readTextFromUri(uri: Uri): String {
        return resolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        }.orEmpty()
    }

    private fun writeBytesToUri(uri: Uri, bytes: ByteArray) {
        resolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: throw IllegalStateException("Unable to open output stream for $uri")
    }

    private fun classifyFile(name: String, relPath: String): GameFileType {
        val lower = name.lowercase()
        val relLower = relPath.lowercase()
        return when {
            lower.endsWith(".img") -> GameFileType.IMG_ARCHIVE
            lower == "handling.cfg" -> GameFileType.HANDLING_CFG
            lower == "vehicles.ide" -> GameFileType.VEHICLE_IDE
            lower == "carcols.dat" -> GameFileType.CARCOLS_DAT
            lower.endsWith(".csa") || lower.endsWith(".csi") || lower.endsWith(".csa.txt") ||
                relLower.startsWith("cleo/") -> GameFileType.CLEO_SCRIPT
            lower.endsWith(".txd") || lower == "txd.txt" || relLower.startsWith("texdb/") -> GameFileType.TEXTURE_DB
            lower.endsWith(".cfg") || lower.endsWith(".dat") || lower.endsWith(".ide") -> GameFileType.DATA_CONFIG
            else -> GameFileType.OTHER
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
