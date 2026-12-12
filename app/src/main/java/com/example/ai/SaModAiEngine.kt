package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.data.local.ModEntity
import com.example.data.model.ModCategory
import com.example.data.model.ModStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "SaModAiEngine"

   class SaModAiEngine(private val context: Context) {

    suspend fun generateSkinMod(
        userPrompt: String,
        targetCharacter: String,
        referenceBitmap: Bitmap? = null,
        onStageUpdate: (String) -> Unit
    ): ModEntity {
        onStageUpdate("Designing TXD skin blueprint...")
        delay(600)

        val fileSlug = sanitizeSlug(userPrompt)
        val title = "Custom Skin - ${userPrompt.take(30)}"
        val targetSlot = targetCharacter.ifBlank { "player.img / cj_torso" }
        val summary = "Offline skin for $targetSlot. Style: $userPrompt. Connect OpenRouter key in Settings for real AI generation."
        val txdManifest = "TXD MANIFEST\nTarget: $targetSlot\nFile: $fileSlug.png\nPrompt: $userPrompt\n\nInstall: Copy texture to GTA SA texdb folder via Patcher."

        onStageUpdate("Creating skin texture preview...")
        delay(600)
        val bitmap = createPlaceholderBitmap(userPrompt, "SKIN")
        val modId = UUID.randomUUID().toString()
        val imagePath = saveBitmapToAppStorage(bitmap, "skin_${fileSlug}_$modId.png")

        return ModEntity(
            id = modId,
            title = title,
            category = ModCategory.SKIN.name,
            prompt = userPrompt,
            summary = summary,
            targetSlot = targetSlot,
            targetRelativePath = "texdb/${fileSlug}.png",
            generatedPayload = txdManifest,
            secondaryPayload = "Target TXD Slot: $targetSlot\nTexture Prompt: $userPrompt",
            textureImagePath = imagePath,
            status = ModStatus.READY.name,
            createdAt = System.currentTimeMillis()
        )
    }

    suspend fun generateVehicleMod(
        userPrompt: String,
        baseVehicle: String,
        onStageUpdate: (String) -> Unit
    ): ModEntity {
        onStageUpdate("Engineering handling.cfg & carcols.dat physics...")
        delay(600)

        val baseModelName = baseVehicle.ifBlank { "INFERNUS" }.uppercase()
        val fileSlug = sanitizeSlug(userPrompt)
        val title = "Custom Vehicle - ${userPrompt.take(30)}"
        val summary = "Offline vehicle tune for $baseModelName. Concept: $userPrompt"
        // Safe default handling line - valid GTA SA format, user can edit in Vault
        val handlingCfgLine = "$baseModelName  1500.0  7.0  85  0.0 0.0 -0.2  0.35  5  0.85  0.6  0.5  35.0  200.0  20.0  R  P  11.0  0.5  0  35.0  1.2  0.15  0.0  0.28 -0.15  0.5  0.3  0.25  0.0  35000  0  1"
        val carcolsLine = "$baseModelName, 1, 1"
        val installNotes = "TXD/DFF and vehicles.ide integration for Android. Use Patcher to apply handling.cfg + carcols.dat."

        onStageUpdate("Rendering vehicle livery preview...")
        delay(600)
        val bitmap = createPlaceholderBitmap(userPrompt, "VEHICLE")
        val modId = UUID.randomUUID().toString()
        val imagePath = saveBitmapToAppStorage(bitmap, "veh_${fileSlug}_$modId.png")

        return ModEntity(
            id = modId,
            title = title,
            category = ModCategory.VEHICLE.name,
            prompt = userPrompt,
            summary = summary,
            targetSlot = baseModelName,
            targetRelativePath = "data/handling.cfg",
            generatedPayload = handlingCfgLine,
            secondaryPayload = "CARCOLS.DAT:\n$carcolsLine\n\nINSTALL NOTES:\n$installNotes",
            textureImagePath = imagePath,
            status = ModStatus.READY.name,
            createdAt = System.currentTimeMillis()
        )
    }

    suspend fun generateCleoScriptStream(
        userPrompt: String,
        triggerType: String,
        onStreamingText: (String) -> Unit
    ): ModEntity {
        val title = "Custom CLEO - ${userPrompt.take(30)}"
        val targetFileRaw = "cleo/${sanitizeSlug(title)}.csa"
        val normalizedTargetPath = "$targetFileRaw.txt"
        val summary = "Offline CLEO4 Android script ($triggerType). Concept: $userPrompt"

        val fullScript = buildString {
            append("// TITLE: $title\n")
            append("// TARGET_FILE: $targetFileRaw\n")
            append("// SUMMARY: $summary\n")
            append("{\$CLEO .csa}\n")
            append("0000: NOP\n")
            append("// User request: $userPrompt\n")
            append("// Trigger: $triggerType\n")
            append("03A4: name_thread 'CUSTOM'\n")
            append(":MAIN_LOOP\n")
            append("0001: wait 0 ms\n")
            append("00D6: if\n")
            append("0256: player \$PLAYER_CHAR defined\n")
            append("004D: jump_if_false @MAIN_LOOP\n")
            append("// TODO: Add your CLEO logic here - connect OpenRouter in Settings for full AI script generation\n")
            append("0002: jump @MAIN_LOOP\n")
        }

        // Simulate streaming so UI still shows typing effect
        val chunks = fullScript.chunked(80)
        val buffer = StringBuilder()
        for (chunk in chunks) {
            buffer.append(chunk)
            onStreamingText(buffer.toString())
            delay(20)
        }

        return ModEntity(
            id = UUID.randomUUID().toString(),
            title = title,
            category = ModCategory.SCRIPT.name,
            prompt = userPrompt,
            summary = summary,
            targetSlot = targetFileRaw,
            targetRelativePath = normalizedTargetPath,
            generatedPayload = fullScript,
            secondaryPayload = "Trigger: $triggerType\nTarget CLEO Slot: $targetFileRaw",
            textureImagePath = null,
            status = ModStatus.READY.name,
            createdAt = System.currentTimeMillis()
        )
    }

    private fun createPlaceholderBitmap(prompt: String, label: String): Bitmap {
        val size = 512
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val hash = prompt.hashCode()
        val r = (hash shr 16 and 0xFF).coerceIn(40, 220)
        val g = (hash shr 8 and 0xFF).coerceIn(40, 220)
        val b = (hash and 0xFF).coerceIn(40, 220)
        canvas.drawColor(Color.rgb(r, g, b))
        val paint = Paint().apply {
            color = Color.WHITE
            textSize = 42f
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("SA MOD AI", size / 2f, size / 2f - 20f, paint)
        canvas.drawText(label, size / 2f, size / 2f + 30f, paint)
        return bitmap
    }

    private suspend fun saveBitmapToAppStorage(bitmap: Bitmap, filename: String): String =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "mod_textures").apply { mkdirs() }
            val outFile = File(dir, filename)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            outFile.absolutePath
        }

    private fun sanitizeSlug(input: String): String {
        val cleaned = input.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        return cleaned.ifBlank { "custom_mod" }.take(32)
    }
}
