package com.example.data.model

enum class ModCategory(val label: String) {
    SKIN("Skin"),
    VEHICLE("Vehicle"),
    SCRIPT("CLEO Script")
}

enum class ModStatus(val label: String) {
    READY("Ready"),
    PATCHED("Patched"),
    ROLLED_BACK("Rolled Back")
}

enum class GameFileType(val label: String) {
    IMG_ARCHIVE("IMG Archive"),
    HANDLING_CFG("Handling Config"),
    VEHICLE_IDE("Vehicle IDE"),
    CARCOLS_DAT("Car Colors"),
    TEXTURE_DB("Texture DB"),
    CLEO_SCRIPT("CLEO Script"),
    DATA_CONFIG("Game Data"),
    OTHER("Game Asset")
}

data class ScannedGameFile(
    val name: String,
    val relativePath: String,
    val uriString: String,
    val sizeBytes: Long,
    val fileType: GameFileType,
    val isDirectory: Boolean = false
)

data class GameDirectoryScanResult(
    val rootUri: String,
    val folderName: String,
    val isGtaSaStructureDetected: Boolean,
    val totalFiles: Int,
    val hasHandlingCfg: Boolean,
    val hasCleoFolder: Boolean,
    val hasTexDb: Boolean,
    val hasImgArchives: Boolean,
    val discoveredFiles: List<ScannedGameFile>,
    val scannedAt: Long
)
