package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ModEntity
import com.example.data.local.StudioPreferences
import com.example.data.model.GameDirectoryScanResult
import com.example.data.model.GameFileType
import com.example.data.model.ModStatus
import com.example.data.model.ScannedGameFile
import com.example.ui.ScannerUiState
import com.example.ui.components.formatBytes
import com.example.ui.theme.GroveEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SunsetGold

private enum class FileFilter(val label: String) {
    ALL("All"),
    CONFIGS("Configs"),
    SCRIPTS("CLEO"),
    TEXTURES("Textures & IMG")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScannerPatcherScreen(
    scannerState: ScannerUiState,
    preferences: StudioPreferences,
    mods: List<ModEntity>,
    isPatching: Boolean,
    onDirectoryPicked: (Uri) -> Unit,
    onRescan: () -> Unit,
    onInitializeStageLayout: () -> Unit,
    onSnapshotConfigs: () -> Unit,
    onPatchMod: (ModEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var fileFilter by remember { mutableStateOf(FileFilter.ALL) }

    val treeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            if (uri != null) {
                onDirectoryPicked(uri)
            }
        }
    )

    val readyMods = remember(mods) {
        mods.filter { it.status != ModStatus.PATCHED.name }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "ON-DEVICE PATCHER",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
                Text(
                    text = "Game File Scanner & Patcher",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Grant access to your GTA San Andreas files folder (e.g., Android/data/com.rockstargames.gtasa/files or a custom mod directory) to scan, back up, and patch mods directly on your phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preferences.gameFolderName ?: "No Game Folder Linked",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = preferences.gameTreeUri ?: "Tap below to choose your GTA SA directory via Storage Access Framework",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = if (preferences.gameTreeUri != null) GroveEmerald else SunsetGold,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { treeLauncher.launch(null) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("select_game_folder_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GroveEmerald,
                                contentColor = Color(0xFF06100C)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (preferences.gameTreeUri == null) "Select Folder" else "Change Folder",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (preferences.gameTreeUri != null) {
                            OutlinedButton(
                                onClick = onRescan,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("rescan_folder_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Re-Scan")
                            }
                        }
                    }

                    if (preferences.gameTreeUri != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSnapshotConfigs,
                                enabled = !isPatching,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("snapshot_configs_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Backup Originals")
                            }

                            OutlinedButton(
                                onClick = onInitializeStageLayout,
                                enabled = !isPatching,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("init_stage_layout_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CreateNewFolder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Init SA Folders")
                            }
                        }
                    }
                }
            }
        }

        if (readyMods.isNotEmpty() && preferences.gameTreeUri != null) {
            item {
                Text(
                    text = "Ready to Patch (${readyMods.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            items(readyMods, key = { "queue_${it.id}" }) { mod ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mod.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Target: ${mod.targetRelativePath}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }
                        Button(
                            onClick = { onPatchMod(mod) },
                            enabled = !isPatching,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("quick_patch_${mod.id}"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GroveEmerald,
                                contentColor = Color(0xFF06100C)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Build,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Apply")
                        }
                    }
                }
            }
        }

        when (scannerState) {
            is ScannerUiState.Idle -> {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Waiting for Game Folder", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Once you select a directory, the scanner inspects handling.cfg, vehicles.ide, carcols.dat, .img archives, texdb textures, and CLEO scripts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is ScannerUiState.Scanning -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = NeonCyan)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Scanning device game files...", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            is ScannerUiState.Error -> {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = scannerState.message,
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            is ScannerUiState.Scanned -> {
                val result = scannerState.result
                item {
                    ScanTelemetrySummaryCard(result = result)
                }

                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FileFilter.entries.forEach { f ->
                            FilterChip(
                                selected = fileFilter == f,
                                onClick = { fileFilter = f },
                                modifier = Modifier.heightIn(min = 48.dp),
                                label = { Text(f.label) }
                            )
                        }
                    }
                }

                val shownFiles = result.discoveredFiles.filter { file ->
                    when (fileFilter) {
                        FileFilter.ALL -> true
                        FileFilter.CONFIGS -> file.fileType in setOf(
                            GameFileType.HANDLING_CFG,
                            GameFileType.VEHICLE_IDE,
                            GameFileType.CARCOLS_DAT,
                            GameFileType.DATA_CONFIG
                        )
                        FileFilter.SCRIPTS -> file.fileType == GameFileType.CLEO_SCRIPT
                        FileFilter.TEXTURES -> file.fileType in setOf(
                            GameFileType.TEXTURE_DB,
                            GameFileType.IMG_ARCHIVE
                        )
                    }
                }

                if (shownFiles.isEmpty()) {
                    item {
                        Text(
                            text = "No matching files found in this folder yet. Tap 'Init SA Folders' to prepare cleo/, data/, and texdb/, or patch a mod directly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(shownFiles, key = { it.uriString }) { file ->
                        ScannedFileRow(file = file)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScanTelemetrySummaryCard(result: GameDirectoryScanResult) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (result.isGtaSaStructureDetected) GroveEmerald.copy(alpha = 0.5f) else SunsetGold.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (result.isGtaSaStructureDetected) {
                        Icons.Filled.CheckCircle
                    } else {
                        Icons.Filled.WarningAmber
                    },
                    contentDescription = null,
                    tint = if (result.isGtaSaStructureDetected) GroveEmerald else SunsetGold
                )
                Text(
                    text = if (result.isGtaSaStructureDetected) {
                        "GTA SA Structure Verified (${result.totalFiles} files)"
                    } else {
                        "Custom Folder (${result.totalFiles} files)"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StructureCheckPill("handling.cfg", result.hasHandlingCfg)
                StructureCheckPill("cleo/", result.hasCleoFolder)
                StructureCheckPill("texdb/", result.hasTexDb)
                StructureCheckPill(".img archives", result.hasImgArchives)
            }
        }
    }
}

@Composable
private fun StructureCheckPill(label: String, present: Boolean) {
    val color = if (present) GroveEmerald else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = if (present) 0.16f else 0.08f)
    ) {
        Text(
            text = if (present) "✓ $label" else "○ $label",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ScannedFileRow(file: ScannedGameFile) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (file.isDirectory) Icons.Filled.Folder else Icons.Filled.Description,
                contentDescription = null,
                tint = if (file.isDirectory) SunsetGold else NeonCyan
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.relativePath,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (file.isDirectory) "Directory" else "${file.fileType.label} • ${formatBytes(file.sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
