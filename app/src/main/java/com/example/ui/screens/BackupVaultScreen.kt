package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.local.BackupEntity
import com.example.data.local.PatchLogEntity
import com.example.data.local.StudioPreferences
import com.example.ui.components.formatBytes
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.GroveEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SunsetGold

@Composable
fun BackupVaultScreen(
    backups: List<BackupEntity>,
    logs: List<PatchLogEntity>,
    preferences: StudioPreferences,
    isPatching: Boolean,
    onToggleAutoBackup: (Boolean) -> Unit,
    onVerifyBackup: (BackupEntity) -> Unit,
    onRestoreBackup: (BackupEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingRestore by remember { mutableStateOf<BackupEntity?>(null) }

    pendingRestore?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restore Original Game File?") },
            text = {
                Text(
                    "This will verify the SHA-256 checksum and overwrite '${backup.relativePath}' on your device with the original pre-patch backup (${formatBytes(backup.byteSize)})."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRestoreBackup(backup)
                        pendingRestore = null
                    },
                    modifier = Modifier.testTag("confirm_restore_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SunsetGold,
                        contentColor = Color(0xFF1A0F00)
                    )
                ) {
                    Text("Restore Original")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "CORRUPTION PROTECTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = SunsetGold
                )
                Text(
                    text = "Backup Vault & Rollback",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, GroveEmerald.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = GroveEmerald,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Backup Before Patching",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Captures SHA-256 verified copies of original game files before any mod modifies them.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.autoBackupBeforePatch,
                        onCheckedChange = onToggleAutoBackup,
                        modifier = Modifier.testTag("auto_backup_switch")
                    )
                }
            }
        }

        item {
            Text(
                text = "Original File Snapshots (${backups.size})",
                style = MaterialTheme.typography.titleLarge
            )
        }

        if (backups.isEmpty()) {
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
                        Text("No Backups Captured Yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Backups are created automatically whenever you patch over an existing game file, or when you tap 'Backup Originals' in the Scanner.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(backups, key = { it.id }) { backup ->
                BackupCard(
                    backup = backup,
                    isPatching = isPatching,
                    onVerify = { onVerifyBackup(backup) },
                    onRestore = { pendingRestore = backup }
                )
            }
        }

        if (logs.isNotEmpty()) {
            item {
                Text(
                    text = "Patch & Integrity Audit Log",
                    style = MaterialTheme.typography.titleLarge
                )
            }
            items(logs.take(15), key = { it.id }) { log ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (log.success) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = if (log.success) GroveEmerald else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${log.action} • ${log.modTitle}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatTimestamp(log.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = log.details,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupCard(
    backup: BackupEntity,
    isPatching: Boolean,
    onVerify: () -> Unit,
    onRestore: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(backup.relativePath, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Before: ${backup.modTitle} • ${formatTimestamp(backup.createdAt)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = (if (backup.isRestored) GroveEmerald else SunsetGold).copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (backup.isRestored) "Restored" else formatBytes(backup.byteSize),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (backup.isRestored) GroveEmerald else SunsetGold,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "SHA-256: ${backup.sha256Hash}",
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onVerify,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("verify_backup_${backup.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verify")
                }

                Button(
                    onClick = onRestore,
                    enabled = !isPatching,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("restore_backup_${backup.id}"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SunsetGold,
                        contentColor = Color(0xFF1A0F00)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore")
                }
            }
        }
    }
}
