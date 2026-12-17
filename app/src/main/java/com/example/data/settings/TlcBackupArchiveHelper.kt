package com.example.data.settings

import android.content.Context
import com.example.data.db.DatabaseProvider
import com.example.ui.calculators.tlc.TlcImageStorage
import com.example.ui.calculators.tlc.TlcLane
import com.example.ui.calculators.tlc.TlcPlateEntry
import com.example.ui.calculators.tlc.TlcReactionProfile
import com.example.ui.calculators.tlc.TlcRepository
import com.example.ui.calculators.tlc.TlcSpot
import com.example.ui.calculators.tlc.TlcSpotRole
import com.example.ui.calculators.tlc.TlcStationaryPhase
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Isolated, additive Backup & Restore helper for TLC Analyzer data.
 *
 * Writes and reads exclusively inside the `tlc_analyzer/` ZIP namespace:
 * - `tlc_analyzer/tlc_data.json` (`schemaVersion = 1`)
 * - `tlc_analyzer/images/<imageFileName>`
 *
 * Preserves full backward compatibility with legacy `.zip` archives that omit `tlc_analyzer/`.
 */
object TlcBackupArchiveHelper {

    const val TLC_ARCHIVE_DIR = "tlc_analyzer"
    const val TLC_DATA_ENTRY_PATH = "tlc_analyzer/tlc_data.json"
    const val TLC_IMAGES_ENTRY_PREFIX = "tlc_analyzer/images/"
    const val CURRENT_TLC_SCHEMA_VERSION = 1

    data class TlcArchiveExportSummary(
        val profilesCount: Int = 0,
        val platesCount: Int = 0,
        val spotsCount: Int = 0,
        val imagesCount: Int = 0
    )

    data class TlcArchiveRestoreResult(
        val presentInBackup: Boolean = false,
        val profilesRestored: Int = 0,
        val platesRestored: Int = 0,
        val spotsRestored: Int = 0,
        val imagesRestored: Int = 0
    )

    /**
     * Reads all TLC Analyzer profiles, plates, spots, and referenced plate images
     * and writes them to [zos] under `tlc_analyzer/`.
     */
    suspend fun writeToZip(
        context: Context,
        zos: ZipOutputStream,
        gson: Gson
    ): TlcArchiveExportSummary = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val repository = TlcRepository(appContext)
        repository.ensureInitialized()

        val dao = DatabaseProvider.getDatabase(appContext).tlcDao()
        val profiles = dao.getAllProfilesOnce()
        val plates = dao.getAllPlatesOnce()
        val spots = dao.getAllSpotsOnce()

        val tlcImagesDir = TlcImageStorage.getTlcImagesDir(appContext)
        val imagesToPack = linkedMapOf<String, File>()

        val plateDtos = plates.map { plate ->
            val resolvedFile = resolveExistingPlateImageFile(plate.imagePath, tlcImagesDir)
            val safeImageName = resolvedFile?.let { file ->
                val sanitizedBase = sanitizeSafeFileName(file.name)
                if (sanitizedBase != null) {
                    val existingForName = imagesToPack[sanitizedBase]
                    if (existingForName == null || existingForName.canonicalPath == file.canonicalPath) {
                        imagesToPack[sanitizedBase] = file
                        sanitizedBase
                    } else {
                        val disambiguated = sanitizeSafeFileName("${plate.id}_$sanitizedBase")
                        if (disambiguated != null) {
                            imagesToPack[disambiguated] = file
                        }
                        disambiguated
                    }
                } else {
                    null
                }
            }

            TlcPlateEntryBackupDto.fromEntity(
                entity = plate,
                imageFileName = safeImageName ?: ""
            )
        }

        val archiveDto = TlcArchiveExportDto(
            schemaVersion = CURRENT_TLC_SCHEMA_VERSION,
            exportedAt = System.currentTimeMillis(),
            profiles = profiles.map { TlcReactionProfileBackupDto.fromEntity(it) },
            plates = plateDtos,
            spots = spots.map { TlcSpotBackupDto.fromEntity(it) }
        )

        val jsonEntry = ZipEntry(TLC_DATA_ENTRY_PATH)
        zos.putNextEntry(jsonEntry)
        zos.write(gson.toJson(archiveDto).toByteArray(Charsets.UTF_8))
        zos.closeEntry()

        for ((fileName, imageFile) in imagesToPack) {
            if (imageFile.exists() && imageFile.isFile) {
                val imgEntry = ZipEntry("$TLC_IMAGES_ENTRY_PREFIX$fileName")
                zos.putNextEntry(imgEntry)
                FileInputStream(imageFile).use { fis ->
                    fis.copyTo(zos)
                }
                zos.closeEntry()
            }
        }

        TlcArchiveExportSummary(
            profilesCount = profiles.size,
            platesCount = plates.size,
            spotsCount = spots.size,
            imagesCount = imagesToPack.size
        )
    }

    /**
     * Restores TLC Analyzer data from an unpacked backup [stagingDir] if `tlc_analyzer/tlc_data.json`
     * is present. Legacy backups without `tlc_analyzer/` are safely skipped with zero errors.
     */
    suspend fun restoreFromStagedBackup(
        context: Context,
        stagingDir: File,
        gson: Gson
    ): TlcArchiveRestoreResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val canonicalStagingPrefix = stagingDir.canonicalPath.trimEnd(File.separatorChar) + File.separator

        val tlcDir = File(stagingDir, TLC_ARCHIVE_DIR)
        val dataFile = File(tlcDir, "tlc_data.json")
        if (!tlcDir.exists() || !dataFile.exists() || !dataFile.isFile) {
            return@withContext TlcArchiveRestoreResult(presentInBackup = false)
        }

        if (!dataFile.canonicalPath.startsWith(canonicalStagingPrefix)) {
            throw SecurityException("Invalid TLC backup metadata path detected.")
        }

        val archiveDto = gson.fromJson(dataFile.readText(Charsets.UTF_8), TlcArchiveExportDto::class.java)
            ?: return@withContext TlcArchiveRestoreResult(presentInBackup = true)

        val tlcImagesDir = TlcImageStorage.getTlcImagesDir(appContext)
        val canonicalTlcImagesPrefix = tlcImagesDir.canonicalPath.trimEnd(File.separatorChar) + File.separator

        // 1. Copy staged TLC images into current device's filesDir/tlc_images/ with Zip-Slip / path-traversal checks
        val stagedImagesDir = File(tlcDir, "images")
        var restoredImagesCount = 0
        if (stagedImagesDir.exists() && stagedImagesDir.isDirectory) {
            val canonicalStagedImagesPrefix =
                stagedImagesDir.canonicalPath.trimEnd(File.separatorChar) + File.separator
            if (!stagedImagesDir.canonicalPath.startsWith(canonicalStagingPrefix)) {
                throw SecurityException("Invalid TLC staged images directory path detected.")
            }

            stagedImagesDir.listFiles()?.forEach { srcFile ->
                if (!srcFile.isFile) return@forEach
                if (!srcFile.canonicalPath.startsWith(canonicalStagedImagesPrefix)) {
                    throw SecurityException("Invalid TLC staged image path detected: ${srcFile.name}")
                }
                val safeFileName = sanitizeSafeFileName(srcFile.name)
                    ?: throw SecurityException("Unsafe TLC image filename detected: ${srcFile.name}")
                val destFile = File(tlcImagesDir, safeFileName)
                if (!destFile.canonicalPath.startsWith(canonicalTlcImagesPrefix)) {
                    throw SecurityException("Zip-Slip path traversal detected for TLC image: ${srcFile.name}")
                }
                srcFile.copyTo(destFile, overwrite = true)
                restoredImagesCount++
            }
        }

        // 2. Convert DTOs into Room entities and remap each plate's imagePath to the local restored file
        val restoredProfiles = (archiveDto.profiles ?: emptyList())
            .mapNotNull { it.toEntityOrNull() }

        val restoredPlates = (archiveDto.plates ?: emptyList())
            .mapNotNull { dto ->
                val remappedImagePath = resolveRestoredImagePath(
                    imageFileName = dto.imageFileName,
                    tlcImagesDir = tlcImagesDir,
                    canonicalTlcImagesPrefix = canonicalTlcImagesPrefix
                )
                dto.toEntityOrNull(remappedImagePath)
            }

        val restoredSpots = (archiveDto.spots ?: emptyList())
            .mapNotNull { it.toEntityOrNull() }

        // 3. Upsert into Room and sync SharedPreferences mirror with remapped local paths
        val dao = DatabaseProvider.getDatabase(appContext).tlcDao()
        if (restoredProfiles.isNotEmpty()) {
            dao.upsertProfiles(restoredProfiles)
        }
        if (restoredPlates.isNotEmpty()) {
            dao.upsertPlates(restoredPlates)
        }
        if (restoredSpots.isNotEmpty()) {
            dao.upsertSpots(restoredSpots)
        }
        TlcRepository(appContext, dao).syncToJsonPrefs()

        TlcArchiveRestoreResult(
            presentInBackup = true,
            profilesRestored = restoredProfiles.size,
            platesRestored = restoredPlates.size,
            spotsRestored = restoredSpots.size,
            imagesRestored = restoredImagesCount
        )
    }

    private fun resolveExistingPlateImageFile(imagePath: String, tlcImagesDir: File): File? {
        if (imagePath.isBlank()) return null
        val direct = File(imagePath)
        if (direct.exists() && direct.isFile) {
            return direct
        }
        val safeName = sanitizeSafeFileName(direct.name) ?: return null
        val inTlcDir = File(tlcImagesDir, safeName)
        return if (inTlcDir.exists() && inTlcDir.isFile) inTlcDir else null
    }

    private fun resolveRestoredImagePath(
        imageFileName: String?,
        tlcImagesDir: File,
        canonicalTlcImagesPrefix: String
    ): String {
        val safeName = sanitizeSafeFileName(imageFileName) ?: return ""
        val destFile = File(tlcImagesDir, safeName)
        val canonicalDest = runCatching { destFile.canonicalPath }.getOrNull() ?: return ""
        if (!canonicalDest.startsWith(canonicalTlcImagesPrefix)) {
            throw SecurityException("Invalid TLC image filename in backup metadata: $imageFileName")
        }
        return if (destFile.exists() && destFile.isFile) destFile.absolutePath else ""
    }

    internal fun sanitizeSafeFileName(rawName: String?): String? {
        if (rawName.isNullOrBlank()) return null
        val trimmed = rawName.trim()
        if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains('\u0000')) {
            return null
        }
        if (trimmed == "." || trimmed == ".." || trimmed.contains("..")) {
            return null
        }
        val fileName = File(trimmed).name
        if (fileName.isBlank() || fileName == "." || fileName == "..") {
            return null
        }
        return fileName
    }
}

data class TlcArchiveExportDto(
    @SerializedName("schemaVersion")
    val schemaVersion: Int? = TlcBackupArchiveHelper.CURRENT_TLC_SCHEMA_VERSION,
    @SerializedName("exportedAt")
    val exportedAt: Long? = null,
    @SerializedName("profiles")
    val profiles: List<TlcReactionProfileBackupDto>? = emptyList(),
    @SerializedName("plates")
    val plates: List<TlcPlateEntryBackupDto>? = emptyList(),
    @SerializedName("spots")
    val spots: List<TlcSpotBackupDto>? = emptyList()
)

data class TlcReactionProfileBackupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("reactionName") val reactionName: String? = null,
    @SerializedName("solventSystem") val solventSystem: String? = null,
    @SerializedName("stationaryPhase") val stationaryPhase: String? = null,
    @SerializedName("notes") val notes: String? = null,
    @SerializedName("createdAt") val createdAt: Long? = null,
    @SerializedName("updatedAt") val updatedAt: Long? = null
) {
    fun toEntityOrNull(): TlcReactionProfile? {
        val profileId = id?.takeIf { it.isNotBlank() } ?: return null
        val now = System.currentTimeMillis()
        return TlcReactionProfile(
            id = profileId,
            reactionName = reactionName?.takeIf { it.isNotBlank() } ?: "Untitled Reaction",
            solventSystem = solventSystem?.takeIf { it.isNotBlank() } ?: "Hexanes : EtOAc (7:3)",
            stationaryPhase = TlcStationaryPhase.fromNameOrDefault(stationaryPhase),
            notes = notes ?: "",
            createdAt = createdAt ?: now,
            updatedAt = updatedAt ?: now
        )
    }

    companion object {
        fun fromEntity(entity: TlcReactionProfile) = TlcReactionProfileBackupDto(
            id = entity.id,
            reactionName = entity.reactionName,
            solventSystem = entity.solventSystem,
            stationaryPhase = entity.stationaryPhase.name,
            notes = entity.notes,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt
        )
    }
}

data class TlcPlateEntryBackupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("profileId") val profileId: String? = null,
    @SerializedName("timestamp") val timestamp: Long? = null,
    @SerializedName("timeLabel") val timeLabel: String? = null,
    @SerializedName("imageFileName") val imageFileName: String? = null,
    @SerializedName("baselineY") val baselineY: Float? = null,
    @SerializedName("solventFrontY") val solventFrontY: Float? = null,
    @SerializedName("notes") val notes: String? = null,
    @SerializedName("estimatedProgressPercent") val estimatedProgressPercent: Int? = null,
    @SerializedName("progressStatus") val progressStatus: String? = null
) {
    fun toEntityOrNull(remappedImagePath: String): TlcPlateEntry? {
        val plateId = id?.takeIf { it.isNotBlank() } ?: return null
        val parentProfileId = profileId?.takeIf { it.isNotBlank() } ?: return null
        return TlcPlateEntry(
            id = plateId,
            profileId = parentProfileId,
            timestamp = timestamp ?: System.currentTimeMillis(),
            timeLabel = timeLabel ?: "",
            imagePath = remappedImagePath,
            baselineY = (baselineY ?: 0.85f).coerceIn(0f, 1f),
            solventFrontY = (solventFrontY ?: 0.15f).coerceIn(0f, 1f),
            notes = notes ?: "",
            estimatedProgressPercent = estimatedProgressPercent,
            progressStatus = progressStatus ?: "0% (Not Started)"
        )
    }

    companion object {
        fun fromEntity(entity: TlcPlateEntry, imageFileName: String) = TlcPlateEntryBackupDto(
            id = entity.id,
            profileId = entity.profileId,
            timestamp = entity.timestamp,
            timeLabel = entity.timeLabel,
            imageFileName = imageFileName,
            baselineY = entity.baselineY,
            solventFrontY = entity.solventFrontY,
            notes = entity.notes,
            estimatedProgressPercent = entity.estimatedProgressPercent,
            progressStatus = entity.progressStatus
        )
    }
}

data class TlcSpotBackupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("plateId") val plateId: String? = null,
    @SerializedName("x") val x: Float? = null,
    @SerializedName("y") val y: Float? = null,
    @SerializedName("radius") val radius: Float? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("role") val role: String? = null,
    @SerializedName("lane") val lane: String? = null,
    @SerializedName("rfValue") val rfValue: Float? = null,
    @SerializedName("relativeIntensity") val relativeIntensity: Float? = null
) {
    fun toEntityOrNull(): TlcSpot? {
        val spotId = id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val parentPlateId = plateId?.takeIf { it.isNotBlank() } ?: return null
        val parsedRole = TlcSpotRole.fromNameOrDefault(role)
        return TlcSpot(
            id = spotId,
            plateId = parentPlateId,
            x = (x ?: 0.5f).coerceIn(0f, 1f),
            y = (y ?: 0.5f).coerceIn(0f, 1f),
            radius = (radius ?: 0.04f).coerceIn(0.01f, 0.25f),
            name = name?.takeIf { it.isNotBlank() } ?: parsedRole.displayName,
            role = parsedRole,
            lane = TlcLane.fromNameOrDefault(lane),
            rfValue = (rfValue ?: 0f).coerceIn(0f, 1f),
            relativeIntensity = (relativeIntensity ?: 0.5f).coerceIn(0f, 1f)
        )
    }

    companion object {
        fun fromEntity(entity: TlcSpot) = TlcSpotBackupDto(
            id = entity.id,
            plateId = entity.plateId,
            x = entity.x,
            y = entity.y,
            radius = entity.radius,
            name = entity.name,
            role = entity.role.name,
            lane = entity.lane.name,
            rfValue = entity.rfValue,
            relativeIntensity = entity.relativeIntensity
        )
    }
}
