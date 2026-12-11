package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.ModEntity
import com.example.data.model.ModCategory
import com.example.data.model.ModStatus
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "SaModAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class SaModAiEngine(private val context: Context) {

    private val skinSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short, punchy GTA San Andreas skin mod name"),
            "targetSlot" to Schema.string(description = "Target character or ped slot, e.g. 'player.img / cj_torso' or 'gta3.img / fam1.txd'"),
            "fileSlug" to Schema.string(description = "Lowercase snake_case filename without extension, e.g. 'cyber_grove_cj'"),
            "summary" to Schema.string(description = "Concise 2-sentence description of the generated skin style and details"),
            "txdManifest" to Schema.string(description = "Detailed GTA SA TXD texture replacement manifest and UV slot mapping notes"),
            "texturePrompt" to Schema.string(description = "Detailed visual prompt for generating the character outfit texture sheet and preview render")
        )
    )

    private val vehicleSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short vehicle mod name, e.g. 'Grove Apex Infernus GT'"),
            "baseModelName" to Schema.string(description = "Uppercase GTA SA base vehicle ID, e.g. INFERNUS, ELEGY, SAVANNA, SULTAN, BULLET, NRG500"),
            "fileSlug" to Schema.string(description = "Lowercase snake_case slug, e.g. 'grove_infernus_gt'"),
            "summary" to Schema.string(description = "Concise 2-sentence overview of handling changes, power, and visual livery"),
            "handlingCfgLine" to Schema.string(description = "Authentic single-line GTA San Andreas handling.cfg entry starting with the uppercase baseModelName and space-separated numeric columns"),
            "carcolsLine" to Schema.string(description = "Authentic GTA San Andreas carcols.dat color palette entry for the vehicle"),
            "installNotes" to Schema.string(description = "TXD/DFF and vehicles.ide integration details for Android"),
            "liveryPrompt" to Schema.string(description = "Detailed visual prompt for generating the custom vehicle livery and concept render")
        )
    )

    private fun buildJsonConfig(schema: Schema, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySkinModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildJsonConfig(skinSchema, ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are an expert GTA San Andreas Android mod engineer specializing in player.img, peds, " +
                        "and TXD texture packs. Produce accurate GTA SA slot identifiers and rich visual texture prompts."
                )
            }
        )
    }

    private val fallbackSkinModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildJsonConfig(skinSchema, ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are an expert GTA San Andreas Android mod engineer specializing in player.img, peds, " +
                        "and TXD texture packs. Produce accurate GTA SA slot identifiers and rich visual texture prompts."
                )
            }
        )
    }

    private val primaryVehicleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildJsonConfig(vehicleSchema, ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are an expert GTA San Andreas vehicle tuning and modding engineer. " +
                        "Generate valid handling.cfg lines with authentic column formatting (mass, turnMass, dragMult, " +
                        "centerOfMass, percentSubmerged, tractionMultiplier, tractionLoss, tractionBias, gearCount, " +
                        "maxVelocity, engineAcceleration, engineInertia, driveType, engineType, brakeDeceleration, " +
                        "brakeBias, abs, steeringLock, suspensionForceLevel, suspensionDamping, etc.) and valid carcols.dat color pairs."
                )
            }
        )
    }

    private val fallbackVehicleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildJsonConfig(vehicleSchema, ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are an expert GTA San Andreas vehicle tuning and modding engineer. " +
                        "Generate valid handling.cfg lines and carcols.dat color pairs."
                )
            }
        )
    }

    private val primaryScriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text(
                    "You are an expert GTA San Andreas Android CLEO4 / Sanny Builder script developer. " +
                        "Output clean, well-commented Sanny Builder CLEO script source ready for Android (.csa/.csi). " +
                        "Start your response with 3 metadata comment lines:\n" +
                        "// TITLE: <Short Mod Name>\n" +
                        "// TARGET_FILE: cleo/<snake_case_name>.csa\n" +
                        "// SUMMARY: <One sentence summary of what the script does in-game>\n" +
                        "Then provide the {\$CLEO .csa} directive, thread name (03A4:), main loop with 0001: wait, " +
                        "authentic GTA SA opcodes, and brief activation instructions in comments."
                )
            }
        )
    }

    private val fallbackScriptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text(
                    "You are an expert GTA San Andreas Android CLEO4 / Sanny Builder script developer. " +
                        "Start with:\n// TITLE: <Short Mod Name>\n// TARGET_FILE: cleo/<snake_case_name>.csa\n// SUMMARY: <One sentence summary>\n" +
                        "Then output clean {\$CLEO .csa} Sanny Builder code with authentic GTA SA opcodes."
                )
            }
        )
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateSkinMod(
        userPrompt: String,
        targetCharacter: String,
        referenceBitmap: Bitmap? = null,
        onStageUpdate: (String) -> Unit
    ): ModEntity {
        onStageUpdate("Designing TXD skin blueprint with Gemini...")
        val specPrompt = buildString {
            append("Create a custom GTA San Andreas skin mod.\n")
            append("Target character/ped slot: $targetCharacter\n")
            append("User request: $userPrompt\n")
            if (referenceBitmap != null) {
                append("The user also attached a reference image to adapt into this GTA SA skin style.\n")
            }
        }

        val jsonText = runWithFallback(primarySkinModel, fallbackSkinModel) { model ->
            val buffer = StringBuilder()
            val promptContent = if (referenceBitmap != null) {
                content {
                    image(referenceBitmap)
                    text(specPrompt)
                }
            } else {
                content { text(specPrompt) }
            }
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty skin specification.")
        }

        val json = JSONObject(jsonText)
        val title = json.getString("title")
        val targetSlot = json.getString("targetSlot")
        val fileSlug = sanitizeSlug(json.optString("fileSlug", title))
        val summary = json.getString("summary")
        val txdManifest = json.getString("txdManifest")
        val texturePrompt = json.getString("texturePrompt")

        onStageUpdate("Synthesizing custom skin texture artwork (30–60s)...")
        val generatedBitmap = withTimeout(IMAGE_TIMEOUT_MS) {
            val imagePromptText =
                "1990s West Coast open-world video game character outfit & skin texture concept art, " +
                    "clean studio lighting, sharp textile details, $texturePrompt"
            val response = if (referenceBitmap != null) {
                imageModel.generateContent(
                    content {
                        image(referenceBitmap)
                        text("Restyle and transform this character outfit into a GTA San Andreas skin mod texture: $imagePromptText")
                    }
                )
            } else {
                imageModel.generateContent(imagePromptText)
            }
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        } ?: throw IllegalStateException("Image model did not return a skin texture image.")

        val modId = UUID.randomUUID().toString()
        val imagePath = saveBitmapToAppStorage(generatedBitmap, "skin_${fileSlug}_$modId.png")

        return ModEntity(
            id = modId,
            title = title,
            category = ModCategory.SKIN.name,
            prompt = userPrompt,
            summary = summary,
            targetSlot = targetSlot,
            targetRelativePath = "texdb/${fileSlug}.png",
            generatedPayload = txdManifest,
            secondaryPayload = "Target TXD Slot: $targetSlot\nTexture Prompt: $texturePrompt",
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
        val specPrompt = "Create a custom GTA San Andreas vehicle mod replacing or tuning '$baseVehicle'. User concept: $userPrompt"

        val jsonText = runWithFallback(primaryVehicleModel, fallbackVehicleModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(specPrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty vehicle specification.")
        }

        val json = JSONObject(jsonText)
        val title = json.getString("title")
        val baseModelName = json.getString("baseModelName").uppercase()
        val fileSlug = sanitizeSlug(json.optString("fileSlug", title))
        val summary = json.getString("summary")
        val handlingCfgLine = json.getString("handlingCfgLine")
        val carcolsLine = json.getString("carcolsLine")
        val installNotes = json.getString("installNotes")
        val liveryPrompt = json.getString("liveryPrompt")

        onStageUpdate("Rendering custom vehicle livery & concept art (30–60s)...")
        val generatedBitmap = withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(
                "Custom GTA San Andreas modified street car showcase render, 3/4 front studio angle in Los Santos dusk, " +
                    "crisp paint and bodykit details: $liveryPrompt"
            )
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        } ?: throw IllegalStateException("Image model did not return a vehicle concept image.")

        val modId = UUID.randomUUID().toString()
        val imagePath = saveBitmapToAppStorage(generatedBitmap, "veh_${fileSlug}_$modId.png")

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
        val prompt = "Write a GTA San Andreas Android CLEO script.\nActivation trigger: $triggerType\nBehavior requested: $userPrompt"

        val fullScript = runWithFallback(primaryScriptModel, fallbackScriptModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamingText(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (fullScript.isBlank()) {
            throw IllegalStateException("AI returned an empty CLEO script.")
        }

        val lines = fullScript.lines()
        val title = lines.firstOrNull { it.trim().startsWith("// TITLE:") }
            ?.substringAfter("// TITLE:")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: "Custom CLEO Script"

        val targetFileRaw = lines.firstOrNull { it.trim().startsWith("// TARGET_FILE:") }
            ?.substringAfter("// TARGET_FILE:")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: "cleo/${sanitizeSlug(title)}.csa"

        val normalizedTargetPath = if (targetFileRaw.endsWith(".txt")) {
            targetFileRaw
        } else {
            "$targetFileRaw.txt"
        }

        val summary = lines.firstOrNull { it.trim().startsWith("// SUMMARY:") }
            ?.substringAfter("// SUMMARY:")?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: "AI-generated CLEO4 Android script ($triggerType)."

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
