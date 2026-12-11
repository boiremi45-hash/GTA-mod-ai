package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ModEntity
import com.example.data.model.ModCategory
import com.example.ui.ForgeUiState
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CodeConsoleCard
import com.example.ui.components.LocalFileBitmapImage
import com.example.ui.theme.GroveEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SunsetGold

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiForgeScreen(
    forgeState: ForgeUiState,
    isPatching: Boolean,
    onGenerateSkin: (prompt: String, targetSlot: String, referenceUri: Uri?) -> Unit,
    onGenerateVehicle: (prompt: String, baseVehicle: String) -> Unit,
    onGenerateScript: (prompt: String, triggerType: String) -> Unit,
    onPatchGeneratedMod: (ModEntity) -> Unit,
    onInspectGeneratedMod: (String) -> Unit,
    onResetForge: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(ModCategory.SKIN) }

    // Skin Forge State
    var skinSlot by remember { mutableStateOf("CJ (player.img / torso)") }
    var skinPrompt by remember { mutableStateOf("") }
    var skinRefUri by remember { mutableStateOf<Uri?>(null) }

    // Vehicle Forge State
    var baseVehicle by remember { mutableStateOf("INFERNUS") }
    var vehiclePrompt by remember { mutableStateOf("") }

    // Script Forge State
    var scriptTrigger by remember { mutableStateOf("Touch Screen Zone") }
    var scriptPrompt by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> skinRefUri = uri }
    )

    val isLoading = forgeState is ForgeUiState.Loading || forgeState is ForgeUiState.StreamingScript

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "AI MOD FORGE",
                    style = MaterialTheme.typography.labelSmall,
                    color = GroveEmerald
                )
                Text(
                    text = "Generate Skins, Vehicles & CLEO Scripts",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ModCategory.entries.forEachIndexed { index, category ->
                    val icon = when (category) {
                        ModCategory.SKIN -> Icons.Filled.FaceRetouchingNatural
                        ModCategory.VEHICLE -> Icons.Filled.DirectionsCar
                        ModCategory.SCRIPT -> Icons.Filled.Code
                    }
                    SegmentedButton(
                        selected = activeTab == category,
                        onClick = {
                            if (!isLoading) {
                                activeTab = category
                                onResetForge()
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ModCategory.entries.size
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("forge_tab_${category.name.lowercase()}"),
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    ) {
                        Text(category.label)
                    }
                }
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
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (activeTab) {
                        ModCategory.SKIN -> {
                            Text(
                                text = "Target Character / Ped Slot",
                                style = MaterialTheme.typography.titleMedium
                            )
                            val skinSlots = listOf(
                                "CJ (player.img / torso)",
                                "Grove Homie (fam1.txd)",
                                "Ballas (ballas1.txd)",
                                "LSPD (lapd1.txd)"
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                skinSlots.forEach { slot ->
                                    FilterChip(
                                        selected = skinSlot == slot,
                                        onClick = { skinSlot = slot },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        label = { Text(slot) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = skinPrompt,
                                onValueChange = { skinPrompt = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("skin_prompt_input"),
                                label = { Text("Describe custom skin & outfit texture") },
                                placeholder = {
                                    Text("e.g., Cyber Grove Street emerald tactical hoodie with gold chains and carbon sneakers")
                                },
                                minLines = 3,
                                maxLines = 5
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "Neon Grove tactical bomber jacket & cargo pants",
                                    "90s West Coast chrome lowrider leather vest",
                                    "Midnight carbon stealth merc outfit"
                                ).forEach { preset ->
                                    AssistChip(
                                        onClick = { skinPrompt = preset },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        label = { Text(preset) }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("skin_reference_picker_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (skinRefUri != null) "Reference Attached" else "Optional Photo Ref")
                                }

                                if (skinRefUri != null) {
                                    IconButton(
                                        onClick = { skinRefUri = null },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear reference image"
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { onGenerateSkin(skinPrompt, skinSlot, skinRefUri) },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("generate_skin_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GroveEmerald,
                                    contentColor = Color(0xFF06100C)
                                )
                            ) {
                                Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generate Skin & Texture", fontWeight = FontWeight.Bold)
                            }
                        }

                        ModCategory.VEHICLE -> {
                            Text(
                                text = "Base GTA SA Vehicle Replacement",
                                style = MaterialTheme.typography.titleMedium
                            )
                            val vehicles = listOf("INFERNUS", "ELEGY", "SAVANNA", "SULTAN", "BULLET", "NRG500")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                vehicles.forEach { veh ->
                                    FilterChip(
                                        selected = baseVehicle == veh,
                                        onClick = { baseVehicle = veh },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        label = { Text(veh) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = vehiclePrompt,
                                onValueChange = { vehiclePrompt = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vehicle_prompt_input"),
                                label = { Text("Describe handling tuning & custom livery") },
                                placeholder = {
                                    Text("e.g., Twin-turbo widebody drift spec with emerald pearl paint and stiff rear suspension")
                                },
                                minLines = 3,
                                maxLines = 5
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "Midnight drift spec with 310 km/h top speed & widebody livery",
                                    "Gold flake Grove Street hydraulic lowrider",
                                    "Heavy armored V8 pursuit interceptor"
                                ).forEach { preset ->
                                    AssistChip(
                                        onClick = { vehiclePrompt = preset },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        label = { Text(preset) }
                                    )
                                }
                            }

                            Button(
                                onClick = { onGenerateVehicle(vehiclePrompt, baseVehicle) },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("generate_vehicle_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SunsetGold,
                                    contentColor = Color(0xFF1A0F00)
                                )
                            ) {
                                Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generate Vehicle Mod", fontWeight = FontWeight.Bold)
                            }
                        }

                        ModCategory.SCRIPT -> {
                            Text(
                                text = "CLEO4 Activation Trigger",
                                style = MaterialTheme.typography.titleMedium
                            )
                            val triggers = listOf(
                                "Touch Screen Zone",
                                "Auto-Spawn Loop",
                                "In-Game Cheat Code",
                                "On Vehicle Entry"
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                triggers.forEach { trig ->
                                    FilterChip(
                                        selected = scriptTrigger == trig,
                                        onClick = { scriptTrigger = trig },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        label = { Text(trig) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = scriptPrompt,
                                onValueChange = { scriptPrompt = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("script_prompt_input"),
                                label = { Text("Describe CLEO script behavior") },
                                placeholder = {
                                    Text("e.g., Spawn a tuned Infernus in front of CJ, auto-repair damage, and boost speed on touch")
                                },
                                minLines = 3,
                                maxLines = 5
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "Spawn tuned Infernus with unlimited nitrous boost",
                                    "Summon 3 armed Grove Street bodyguards",
                                    "Instant vehicle flip, repair, and neon underglow"
                                ).forEach { preset ->
                                    AssistChip(
                                        onClick = { scriptPrompt = preset },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        label = { Text(preset) }
                                    )
                                }
                            }

                            Button(
                                onClick = { onGenerateScript(scriptPrompt, scriptTrigger) },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("generate_script_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonCyan,
                                    contentColor = Color(0xFF04141D)
                                )
                            ) {
                                Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generate CLEO Script", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        item {
            AnimatedVisibility(visible = forgeState !is ForgeUiState.Idle) {
                when (forgeState) {
                    is ForgeUiState.Idle -> Unit
                    is ForgeUiState.Loading -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, GroveEmerald.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = GroveEmerald,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(
                                        text = forgeState.stage,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Powered by Firebase AI Logic",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    is ForgeUiState.StreamingScript -> {
                        CodeConsoleCard(
                            title = "STREAMING SANNY BUILDER / CLEO4 SOURCE...",
                            code = forgeState.partialCode
                        )
                    }

                    is ForgeUiState.Error -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = forgeState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    is ForgeUiState.Generated -> {
                        GeneratedModPreviewCard(
                            mod = forgeState.mod,
                            isPatching = isPatching,
                            onPatchNow = { onPatchGeneratedMod(forgeState.mod) },
                            onInspect = { onInspectGeneratedMod(forgeState.mod.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratedModPreviewCard(
    mod: ModEntity,
    isPatching: Boolean,
    onPatchNow: () -> Unit,
    onInspect: () -> Unit
) {
    val category = runCatching { ModCategory.valueOf(mod.category) }.getOrDefault(ModCategory.SCRIPT)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, GroveEmerald)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = GroveEmerald
                )
                Text(
                    text = "Saved to Mod Vault",
                    style = MaterialTheme.typography.labelLarge,
                    color = GroveEmerald
                )
                Spacer(modifier = Modifier.weight(1f))
                CategoryBadge(category = category)
            }

            if (mod.textureImagePath != null) {
                LocalFileBitmapImage(
                    filePath = mod.textureImagePath,
                    contentDescription = "${mod.title} generated artwork",
                    fallbackCategory = category,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }

            Text(
                text = mod.title,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = mod.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            CodeConsoleCard(
                title = "TARGET: ${mod.targetRelativePath}",
                code = mod.generatedPayload.lines().take(12).joinToString("\n")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPatchNow,
                    enabled = !isPatching,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("forge_patch_now_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GroveEmerald,
                        contentColor = Color(0xFF06100C)
                    )
                ) {
                    Icon(imageVector = Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Patch to Device")
                }

                OutlinedButton(
                    onClick = onInspect,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("forge_inspect_button")
                ) {
                    Text("Full Inspector")
                }
            }
        }
    }
}
