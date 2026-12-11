package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.local.ModEntity
import com.example.data.model.ModCategory
import com.example.data.model.ModStatus
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CodeConsoleCard
import com.example.ui.components.LocalFileBitmapImage
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.GroveEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SunsetGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModDetailScreen(
    mod: ModEntity?,
    hasBackup: Boolean,
    isPatching: Boolean,
    onBack: () -> Unit,
    onPatchMod: (ModEntity) -> Unit,
    onRollbackMod: (String) -> Unit,
    onDeleteMod: (ModEntity) -> Unit,
    onCopiedMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(mod?.title ?: "Mod Inspector") },
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (mod != null) {
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(mod.generatedPayload))
                                onCopiedMessage("Copied generated mod code/config to clipboard.")
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("detail_copy_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy mod payload"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (mod == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Mod not found.", style = MaterialTheme.typography.titleLarge)
            }
            return@Scaffold
        }

        val category = runCatching { ModCategory.valueOf(mod.category) }.getOrDefault(ModCategory.SCRIPT)
        val status = runCatching { ModStatus.valueOf(mod.status) }.getOrDefault(ModStatus.READY)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (mod.textureImagePath != null) {
                item {
                    LocalFileBitmapImage(
                        filePath = mod.textureImagePath,
                        contentDescription = "${mod.title} texture preview",
                        fallbackCategory = category,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryBadge(category = category)
                    StatusPill(status = status)
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = formatTimestamp(mod.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(mod.title, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = mod.summary,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Slot: ${mod.targetSlot}  •  File: ${mod.targetRelativePath}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                        Text(
                            text = "AI Prompt: \"${mod.prompt}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                CodeConsoleCard(
                    title = "GENERATED PAYLOAD (${mod.targetRelativePath})",
                    code = mod.generatedPayload
                )
            }

            if (mod.secondaryPayload.isNotBlank()) {
                item {
                    CodeConsoleCard(
                        title = "ADDITIONAL CONFIG & METADATA",
                        code = mod.secondaryPayload
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onPatchMod(mod) },
                        enabled = !isPatching,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("detail_patch_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GroveEmerald,
                            contentColor = Color(0xFF06100C)
                        )
                    ) {
                        Icon(imageVector = Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (status == ModStatus.PATCHED) "Re-Patch Device" else "Patch to Device")
                    }

                    if (hasBackup) {
                        OutlinedButton(
                            onClick = { onRollbackMod(mod.id) },
                            enabled = !isPatching,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("detail_rollback_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Restore,
                                contentDescription = null,
                                tint = SunsetGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore Backup", color = SunsetGold)
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        onDeleteMod(mod)
                        onBack()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("detail_delete_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete from Vault", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
