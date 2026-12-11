package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.SaModAiEngine
import com.example.data.local.AppDatabase
import com.example.data.local.BackupEntity
import com.example.data.local.ModEntity
import com.example.data.local.PatchLogEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.StudioPreferences
import com.example.data.model.GameDirectoryScanResult
import com.example.data.model.ModCategory
import com.example.data.repository.ModRepository
import com.example.patcher.GameFilePatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "SaModViewModel"

sealed interface ForgeUiState {
    data object Idle : ForgeUiState
    data class Loading(val stage: String) : ForgeUiState
    data class StreamingScript(val partialCode: String) : ForgeUiState
    data class Generated(val mod: ModEntity) : ForgeUiState
    data class Error(val message: String) : ForgeUiState
}

sealed interface ScannerUiState {
    data object Idle : ScannerUiState
    data object Scanning : ScannerUiState
    data class Scanned(val result: GameDirectoryScanResult) : ScannerUiState
    data class Error(val message: String) : ScannerUiState
}

class SaModViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val repository = ModRepository(db.modDao())
    private val prefsStore = PreferencesStore(application)
    private val aiEngine = SaModAiEngine(application)
    private val patcher = GameFilePatcher(application, repository)

    val mods: StateFlow<List<ModEntity>> = repository.allMods
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val backups: StateFlow<List<BackupEntity>> = repository.allBackups
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val patchLogs: StateFlow<List<PatchLogEntity>> = repository.recentLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val preferences: StateFlow<StudioPreferences> = prefsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StudioPreferences())

    private val _forgeState = MutableStateFlow<ForgeUiState>(ForgeUiState.Idle)
    val forgeState: StateFlow<ForgeUiState> = _forgeState.asStateFlow()

    private val _scannerState = MutableStateFlow<ScannerUiState>(ScannerUiState.Idle)
    val scannerState: StateFlow<ScannerUiState> = _scannerState.asStateFlow()

    private val _isPatching = MutableStateFlow(false)
    val isPatching: StateFlow<Boolean> = _isPatching.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            val savedPrefs = prefsStore.preferencesFlow.first()
            savedPrefs.gameTreeUri?.let { uriStr ->
                runCatching {
                    scanDirectoryInternal(Uri.parse(uriStr))
                }.onFailure {
                    Log.w(TAG, "Saved SAF URI no longer accessible", it)
                }
            }
        }
    }

    fun observeMod(modId: String) = repository.observeMod(modId)

    fun resetForge() {
        _forgeState.value = ForgeUiState.Idle
    }

    fun generateSkinMod(prompt: String, targetSlot: String, referenceUri: Uri?) {
        if (prompt.isBlank()) {
            _forgeState.value = ForgeUiState.Error("Describe the custom skin or outfit you want to create.")
            return
        }
        viewModelScope.launch {
            _forgeState.value = ForgeUiState.Loading("Initializing Skin Forge...")
            try {
                val refBitmap = referenceUri?.let { loadScaledBitmap(it) }
                val mod = aiEngine.generateSkinMod(
                    userPrompt = prompt.trim(),
                    targetCharacter = targetSlot,
                    referenceBitmap = refBitmap
                ) { stage ->
                    _forgeState.value = ForgeUiState.Loading(stage)
                }
                repository.saveMod(mod)
                _forgeState.value = ForgeUiState.Generated(mod)
                _snackbarEvents.tryEmit("Skin '${mod.title}' saved to Mod Vault.")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Skin generation timed out", e)
                _forgeState.value = ForgeUiState.Error("Generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Skin generation failed", e)
                _forgeState.value = ForgeUiState.Error(e.localizedMessage ?: "Failed to generate skin mod.")
            }
        }
    }

    fun generateVehicleMod(prompt: String, baseVehicle: String) {
        if (prompt.isBlank()) {
            _forgeState.value = ForgeUiState.Error("Describe the vehicle tuning, handling, or livery style.")
            return
        }
        viewModelScope.launch {
            _forgeState.value = ForgeUiState.Loading("Initializing Vehicle Forge...")
            try {
                val mod = aiEngine.generateVehicleMod(
                    userPrompt = prompt.trim(),
                    baseVehicle = baseVehicle
                ) { stage ->
                    _forgeState.value = ForgeUiState.Loading(stage)
                }
                repository.saveMod(mod)
                _forgeState.value = ForgeUiState.Generated(mod)
                _snackbarEvents.tryEmit("Vehicle '${mod.title}' saved to Mod Vault.")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Vehicle generation timed out", e)
                _forgeState.value = ForgeUiState.Error("Generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vehicle generation failed", e)
                _forgeState.value = ForgeUiState.Error(e.localizedMessage ?: "Failed to generate vehicle mod.")
            }
        }
    }

    fun generateCleoScript(prompt: String, triggerType: String) {
        if (prompt.isBlank()) {
            _forgeState.value = ForgeUiState.Error("Describe what you want your CLEO script to do in-game.")
            return
        }
        viewModelScope.launch {
            _forgeState.value = ForgeUiState.Loading("Compiling CLEO4 opcodes with Gemini...")
            try {
                val mod = aiEngine.generateCleoScriptStream(
                    userPrompt = prompt.trim(),
                    triggerType = triggerType
                ) { partial ->
                    _forgeState.value = ForgeUiState.StreamingScript(partial)
                }
                repository.saveMod(mod)
                _forgeState.value = ForgeUiState.Generated(mod)
                _snackbarEvents.tryEmit("CLEO Script '${mod.title}' saved to Mod Vault.")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "CLEO script generation timed out", e)
                _forgeState.value = ForgeUiState.Error("Script generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "CLEO script generation failed", e)
                _forgeState.value = ForgeUiState.Error(e.localizedMessage ?: "Failed to generate CLEO script.")
            }
        }
    }

    fun onGameDirectorySelected(treeUri: Uri) {
        viewModelScope.launch {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                getApplication<Application>().contentResolver.takePersistableUriPermission(treeUri, flags)
            } catch (e: SecurityException) {
                Log.w(TAG, "Could not persist URI permission; using session grant", e)
            }
            scanDirectoryInternal(treeUri)
        }
    }

    fun rescanConnectedDirectory() {
        val uriStr = preferences.value.gameTreeUri ?: return
        viewModelScope.launch {
            scanDirectoryInternal(Uri.parse(uriStr))
        }
    }

    private suspend fun scanDirectoryInternal(treeUri: Uri) {
        _scannerState.value = ScannerUiState.Scanning
        try {
            val result = patcher.scanGameDirectory(treeUri)
            prefsStore.setGameDirectory(result.rootUri, result.folderName)
            _scannerState.value = ScannerUiState.Scanned(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Directory scan failed", e)
            _scannerState.value = ScannerUiState.Error(e.localizedMessage ?: "Failed to scan selected folder.")
        }
    }

    fun initializeModStageLayout() {
        val uriStr = preferences.value.gameTreeUri ?: run {
            _snackbarEvents.tryEmit("Select a game folder first.")
            return
        }
        viewModelScope.launch {
            _scannerState.value = ScannerUiState.Scanning
            try {
                val result = patcher.initializeModStageFolder(Uri.parse(uriStr))
                _scannerState.value = ScannerUiState.Scanned(result)
                _snackbarEvents.tryEmit("Initialized cleo/, data/, texdb/, and baseline configs.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize folder layout", e)
                _scannerState.value = ScannerUiState.Error(e.localizedMessage ?: "Folder initialization failed.")
            }
        }
    }

    fun patchModToDevice(mod: ModEntity) {
        val uriStr = preferences.value.gameTreeUri
        if (uriStr.isNullOrBlank()) {
            _snackbarEvents.tryEmit("Link your GTA San Andreas folder in Scanner first.")
            return
        }
        viewModelScope.launch {
            _isPatching.value = true
            try {
                val outcome = patcher.patchModToGameDirectory(
                    mod = mod,
                    rootTreeUri = Uri.parse(uriStr),
                    autoBackup = preferences.value.autoBackupBeforePatch
                )
                _snackbarEvents.tryEmit(outcome.message)
                scanDirectoryInternal(Uri.parse(uriStr))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Patch failed", e)
                repository.logAction(
                    modId = mod.id,
                    modTitle = mod.title,
                    action = "PATCH",
                    details = e.localizedMessage ?: "Patch failed",
                    success = false
                )
                _snackbarEvents.tryEmit("Patch failed: ${e.localizedMessage ?: "Unknown error"}")
            } finally {
                _isPatching.value = false
            }
        }
    }

    fun createManualSnapshot() {
        val scanState = _scannerState.value as? ScannerUiState.Scanned ?: run {
            _snackbarEvents.tryEmit("Scan your GTA SA folder first to snapshot game files.")
            return
        }
        viewModelScope.launch {
            _isPatching.value = true
            try {
                val count = patcher.backupAllDetectedConfigs(scanState.result)
                _snackbarEvents.tryEmit(
                    if (count > 0) "Backed up $count original config & script files."
                    else "No config or script files found to snapshot."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Snapshot failed", e)
                _snackbarEvents.tryEmit("Snapshot failed: ${e.localizedMessage ?: "Error"}")
            } finally {
                _isPatching.value = false
            }
        }
    }

    fun verifyBackup(backup: BackupEntity) {
        viewModelScope.launch {
            val valid = patcher.verifyBackupIntegrity(backup)
            _snackbarEvents.tryEmit(
                if (valid) "SHA-256 verified: ${backup.fileName} is intact."
                else "Integrity check failed for ${backup.fileName}!"
            )
        }
    }

    fun restoreBackup(backup: BackupEntity) {
        viewModelScope.launch {
            _isPatching.value = true
            try {
                val ok = patcher.restoreBackup(backup)
                _snackbarEvents.tryEmit(
                    if (ok) "Restored original ${backup.fileName}."
                    else "Could not restore ${backup.fileName} (file missing or corrupted)."
                )
                preferences.value.gameTreeUri?.let { scanDirectoryInternal(Uri.parse(it)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Restore failed", e)
                _snackbarEvents.tryEmit("Restore failed: ${e.localizedMessage ?: "Error"}")
            } finally {
                _isPatching.value = false
            }
        }
    }

    fun rollbackMod(modId: String) {
        viewModelScope.launch {
            val modBackups = repository.getBackupsForMod(modId)
            val latest = modBackups.firstOrNull()
            if (latest == null) {
                _snackbarEvents.tryEmit("No pre-patch backup recorded for this mod.")
                return@launch
            }
            restoreBackup(latest)
        }
    }

    fun deleteMod(mod: ModEntity) {
        viewModelScope.launch {
            mod.textureImagePath?.let { path ->
                withContext(Dispatchers.IO) {
                    runCatching { File(path).delete() }
                }
            }
            repository.deleteMod(mod.id)
            _snackbarEvents.tryEmit("Deleted '${mod.title}'.")
        }
    }

    fun setAutoBackup(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setAutoBackup(enabled)
        }
    }

    private suspend fun loadScaledBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val resolver = getApplication<Application>().contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        var sample = 1
        while (opts.outWidth / sample > 1024 || opts.outHeight / sample > 1024) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }
}
