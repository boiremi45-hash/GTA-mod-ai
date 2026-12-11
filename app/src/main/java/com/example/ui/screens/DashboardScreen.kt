package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BackupEntity
import com.example.data.local.ModEntity
import com.example.data.local.StudioPreferences
import com.example.data.model.ModCategory
import com.example.data.model.ModStatus
import com.example.ui.components.CategoryBadge
import com.example.ui.components.LocalFileBitmapImage
import com.example.ui.components.StatusPill
import com.example.ui.theme.GroveEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SunsetGold

private enum class DashboardFilter(val label: String) {
    ALL("All"),
    SKINS("Skins"),
    VEHICLES("Vehicles"),
    SCRIPTS("CLEO Scripts"),
    PATCHED("Patched")
}

@Composable
fun DashboardScreen(
    mods: List<ModEntity>,
    backups: List<BackupEntity>,
    preferences: StudioPreferences,
    isPatching: Boolean,
    onOpenForge: () -> Unit,
    onOpenScanner: () -> Unit,
    onModClick: (String) -> Unit,
    onPatchMod: (ModEntity) -> Unit,
    onRollbackMod: (String) -> Unit,
    onDeleteMod: (ModEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(DashboardFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredMods = remember(mods, selectedFilter, searchQuery) {
        mods.filter { mod ->
            val matchesFilter = when (selectedFilter) {
                DashboardFilter.ALL -> true
                DashboardFilter.SKINS -> mod.category == ModCategory.SKIN.name
                DashboardFilter.VEHICLES -> mod.category == ModCategory.VEHICLE.name
                DashboardFilter.SCRIPTS -> mod.category == ModCategory.SCRIPT.name
                DashboardFilter.PATCHED -> mod.status == ModStatus.PATCHED.name
            }
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                mod.title.lowercase().contains(q) ||
                mod.targetSlot.lowercase().contains(q) ||
                mod.summary.lowercase().contains(q)
            matchesFilter && matchesSearch
        }
    }

    val patchedCount = remember(mods) { mods.count { it.status == ModStatus.PATCHED.name } }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                DashboardHeroCard(
                    preferences = preferences,
                    totalMods = mods.size,
                    patchedCount = patchedCount,
                    backupCount = backups.size,
                    onOpenForge = onOpenForge,
                    onOpenScanner = onOpenScanner
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_search_input"),
                    placeholder = { Text("Search generated skins, vehicles, CLEO scripts...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search mods"
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DashboardFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("filter_${filter.name.lowercase()}"),
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GroveEmerald.copy(alpha = 0.2f),
                                selectedLabelColor = GroveEmerald
                            )
                        )
                    }
                }
            }

            if (filteredMods.isEmpty()) {
                item {
                    EmptyVaultCard(
                        hasAnyMods = mods.isNotEmpty(),
                        onOpenForge = onOpenForge
                    )
                }
            } else if (isWide) {
                val rows = filteredMods.chunked(2)
                items(rows, key = { row -> row.joinToString("-") { it.id } }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { mod ->
                            ModVaultCard(
                                mod = mod,
                                hasBackup = backups.any { it.modId == mod.id },
                                isPatching = isPatching,
                                onInspect = { onModClick(mod.id) },
                                onPatch = { onPatchMod(mod) },
                                onRollback = { onRollbackMod(mod.id) },
                                onDelete = { onDeleteMod(mod) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(filteredMods, key = { it.id }) { mod ->
                    ModVaultCard(
                        mod = mod,
                        hasBackup = backups.any { it.modId == mod.id },
                        isPatching = isPatching,
                        onInspect = { onModClick(mod.id) },
                        onPatch = { onPatchMod(mod) },
                        onRollback = { onRollbackMod(mod.id) },
                        onDelete = { onDeleteMod(mod) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardHeroCard(
    preferences: StudioPreferences,
    totalMods: Int,
    patchedCount: Int,
    backupCount: Int,
    onOpenForge: () -> Unit,
    onOpenScanner: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero),
                contentDescription = "San Andreas AI Modding Garage Banner",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x660B0E14),
                                Color(0xF00B0E14)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SAN ANDREAS AI STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = GroveEmerald
                        )
                        Text(
                            text = "Mod Vault & Patcher",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (preferences.gameFolderName != null) {
                            GroveEmerald.copy(alpha = 0.22f)
                        } else {
                            SunsetGold.copy(alpha = 0.22f)
                        },
                        modifier = Modifier
                            .clickable(onClick = onOpenScanner)
                            .testTag("hero_folder_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = "Target folder",
                                tint = if (preferences.gameFolderName != null) GroveEmerald else SunsetGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = preferences.gameFolderName ?: "Link Game Folder",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatTile(
                        label = "Generated",
                        value = totalMods.toString(),
                        accent = NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Patched",
                        value = patchedCount.toString(),
                        accent = GroveEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Backups",
                        value = backupCount.toString(),
                        accent = SunsetGold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenForge,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hero_create_mod_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GroveEmerald,
                            contentColor = Color(0xFF06100C)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Mod", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = onOpenScanner,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hero_scan_device_button"),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scan Files", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xCC141923),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFCBD5E1)
            )
        }
    }
}

@Composable
private fun ModVaultCard(
    mod: ModEntity,
    hasBackup: Boolean,
    isPatching: Boolean,
    onInspect: () -> Unit,
    onPatch: () -> Unit,
    onRollback: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = runCatching { ModCategory.valueOf(mod.category) }.getOrDefault(ModCategory.SCRIPT)
    val status = runCatching { ModStatus.valueOf(mod.status) }.getOrDefault(ModStatus.READY)

    Card(
        modifier = modifier
            .clickable(onClick = onInspect)
            .testTag("mod_card_${mod.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                LocalFileBitmapImage(
                    filePath = mod.textureImagePath,
                    contentDescription = "${mod.title} preview",
                    fallbackCategory = category,
                    modifier = Modifier
                        .size(74.dp)
                        .clip(RoundedCornerShape(14.dp))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(category = category)
                        StatusPill(status = status)
                    }
                    Text(
                        text = mod.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = mod.targetRelativePath,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = mod.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPatch,
                    enabled = !isPatching,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("patch_mod_${mod.id}"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (status == ModStatus.PATCHED) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            GroveEmerald
                        },
                        contentColor = if (status == ModStatus.PATCHED) {
                            GroveEmerald
                        } else {
                            Color(0xFF06100C)
                        }
                    )
                ) {
                    Icon(
                        imageVector = if (status == ModStatus.PATCHED) Icons.Filled.CheckCircle else Icons.Filled.Build,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (status == ModStatus.PATCHED) "Re-Patch" else "Patch Device")
                }

                if (hasBackup) {
                    IconButton(
                        onClick = onRollback,
                        enabled = !isPatching,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("rollback_mod_${mod.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Restore,
                            contentDescription = "Restore backup for ${mod.title}",
                            tint = SunsetGold
                        )
                    }
                }

                IconButton(
                    onClick = onInspect,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("inspect_mod_${mod.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Visibility,
                        contentDescription = "Inspect ${mod.title}"
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_mod_${mod.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete ${mod.title}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyVaultCard(
    hasAnyMods: Boolean,
    onOpenForge: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (hasAnyMods) Icons.Filled.Search else Icons.Filled.Shield,
                contentDescription = null,
                tint = GroveEmerald,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = if (hasAnyMods) "No mods match your filter" else "Your Mod Vault is Ready",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasAnyMods) {
                    "Try clearing the search bar or switching category filters."
                } else {
                    "Generate custom CJ skins, tuned GTA SA vehicles, or CLEO4 scripts with Gemini AI, then patch them straight to your device."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasAnyMods) {
                Button(
                    onClick = onOpenForge,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("empty_open_forge_button")
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open AI Forge")
                }
            }
        }
    }
}
