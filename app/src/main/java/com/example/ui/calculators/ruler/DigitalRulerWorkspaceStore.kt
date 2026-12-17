package com.example.ui.calculators.ruler

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import com.example.ui.components.MeasurementMode
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Serializable representation of [ParticleDetectionParams] for local JSON persistence.
 */
data class SavedParticleDetectionParams(
    val minRadiusPx: Float = 6f,
    val maxRadiusPx: Float = 55f,
    val sensitivity: Float = 0.5f,
    val separationFactor: Float = 0.50f,
    val circularityThreshold: Float = 0.55f,
    val solidityThreshold: Float = 0.65f,
    val exclusionZones: List<List<Float>> = emptyList(),
    val darknessThreshold: Int? = 128,
    val claheClipLimit: Double = 2.0,
    val adaptiveBlockSize: Int = 35,
    val adaptiveC: Double = 12.0,
    val detectBrightParticles: Boolean = false,
    val excludeEdges: Boolean = true,
    val useLocalAdaptive: Boolean = false
)

/**
 * Serializable representation of [ParticleRecord] preserving exact irregular contours and manual edits.
 */
data class SavedParticleRecord(
    val id: Int = 1,
    val x: Float = 0f,
    val y: Float = 0f,
    val radiusPx: Float = 10f,
    val diameterRealWorld: Float = 0f,
    val isManual: Boolean = false,
    val areaPx: Float = 0f,
    val contourPoints: List<List<Float>> = emptyList(),
    val circularity: Float = 1.0f,
    val solidity: Float = 1.0f
)

/**
 * Complete snapshot of an active Digital Ruler & Particle Size workspace.
 */
data class RulerWorkspaceState(
    val hasActiveImage: Boolean = false,
    val imageFileName: String = DigitalRulerWorkspaceStore.ACTIVE_IMAGE_FILENAME,
    val selectedModeName: String = MeasurementMode.LINE.name,
    val imageRotation: Float = 0f,
    val customPixelsPerMm: Float? = null,
    val selectedUnit: String = "nm",
    val isAxisLocked: Boolean = false,
    val isShiftModifierActive: Boolean = false,
    val showParticleOverlay: Boolean = false,
    val isTuningPanelExpanded: Boolean = false,
    val isTouchFixActive: Boolean = true,
    val isLassoModeActive: Boolean = false,
    val showParticleIds: Boolean = true,
    val hasUserToggledShowIds: Boolean = false,
    val scaleBarExclusionZone: List<Float>? = null,
    val tuningParams: SavedParticleDetectionParams = SavedParticleDetectionParams(),
    val detectedParticles: List<SavedParticleRecord> = emptyList(),
    val lastSavedTimestamp: Long = 0L
)

fun ParticleDetectionParams.toSaved(): SavedParticleDetectionParams {
    return SavedParticleDetectionParams(
        minRadiusPx = minRadiusPx,
        maxRadiusPx = maxRadiusPx,
        sensitivity = sensitivity,
        separationFactor = separationFactor,
        circularityThreshold = circularityThreshold,
        solidityThreshold = solidityThreshold,
        exclusionZones = exclusionZones.map { listOf(it.left, it.top, it.right, it.bottom) },
        darknessThreshold = darknessThreshold,
        claheClipLimit = claheClipLimit,
        adaptiveBlockSize = adaptiveBlockSize,
        adaptiveC = adaptiveC,
        detectBrightParticles = detectBrightParticles,
        excludeEdges = excludeEdges,
        useLocalAdaptive = useLocalAdaptive
    )
}

fun SavedParticleDetectionParams.toDomain(): ParticleDetectionParams {
    return ParticleDetectionParams(
        minRadiusPx = minRadiusPx,
        maxRadiusPx = maxRadiusPx,
        sensitivity = sensitivity,
        separationFactor = separationFactor,
        circularityThreshold = circularityThreshold,
        solidityThreshold = solidityThreshold,
        exclusionZones = exclusionZones.mapNotNull { coords ->
            if (coords.size >= 4) RectF(coords[0], coords[1], coords[2], coords[3]) else null
        },
        darknessThreshold = darknessThreshold,
        claheClipLimit = claheClipLimit,
        adaptiveBlockSize = adaptiveBlockSize,
        adaptiveC = adaptiveC,
        detectBrightParticles = detectBrightParticles,
        excludeEdges = excludeEdges,
        useLocalAdaptive = useLocalAdaptive
    )
}

fun ParticleRecord.toSaved(): SavedParticleRecord {
    return SavedParticleRecord(
        id = id,
        x = x,
        y = y,
        radiusPx = radiusPx,
        diameterRealWorld = diameterRealWorld,
        isManual = isManual,
        areaPx = areaPx,
        contourPoints = contourPoints.map { listOf(it.x, it.y) },
        circularity = circularity,
        solidity = solidity
    )
}

fun SavedParticleRecord.toDomain(): ParticleRecord {
    return ParticleRecord(
        id = id,
        x = x,
        y = y,
        radiusPx = radiusPx,
        diameterRealWorld = diameterRealWorld,
        isManual = isManual,
        areaPx = areaPx,
        contourPoints = contourPoints.mapNotNull { pt ->
            if (pt.size >= 2) Offset(pt[0], pt[1]) else null
        },
        circularity = circularity,
        solidity = solidity
    )
}

/**
 * Persistent local storage for the active Digital Ruler & Particle Size project.
 * Saves the working PNG bitmap and project state JSON atomically under `filesDir/ruler_workspace`
 * so the workspace resumes at the exact stage across tool switches and app restarts.
 */
object DigitalRulerWorkspaceStore {

    const val WORKSPACE_DIR_NAME = "ruler_workspace"
    const val ACTIVE_IMAGE_FILENAME = "active_image.png"
    const val ACTIVE_PROJECT_FILENAME = "active_project.json"

    private val fileLock = Any()
    private val gson: Gson = GsonBuilder().create()

    fun workspaceDir(context: Context): File {
        return File(context.filesDir, WORKSPACE_DIR_NAME)
    }

    fun hasSavedProject(context: Context): Boolean {
        val dir = workspaceDir(context)
        return File(dir, ACTIVE_PROJECT_FILENAME).exists() && File(dir, ACTIVE_IMAGE_FILENAME).exists()
    }

    suspend fun saveWorkingImage(
        context: Context,
        bitmap: Bitmap,
        fileName: String = ACTIVE_IMAGE_FILENAME
    ): Boolean = withContext(Dispatchers.IO) {
        saveWorkingImageSync(context, bitmap, fileName)
    }

    fun saveWorkingImageSync(
        context: Context,
        bitmap: Bitmap,
        fileName: String = ACTIVE_IMAGE_FILENAME
    ): Boolean = synchronized(fileLock) {
        return try {
            val dir = workspaceDir(context)
            if (!dir.exists()) dir.mkdirs()

            val targetFile = File(dir, fileName)
            val tmpFile = File(dir, "$fileName.tmp")

            val ok = FileOutputStream(tmpFile).use { out ->
                val compressed = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
                compressed
            }
            if (!ok) {
                tmpFile.delete()
                return false
            }

            atomicReplace(tmpFile, targetFile)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun loadWorkingImage(
        context: Context,
        fileName: String = ACTIVE_IMAGE_FILENAME
    ): Bitmap? = withContext(Dispatchers.IO) {
        synchronized(fileLock) {
            try {
                val file = File(workspaceDir(context), fileName)
                if (!file.exists()) return@withContext null
                val options = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inMutable = true
                }
                val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return@withContext null
                if (decoded.config == Bitmap.Config.ARGB_8888 && decoded.isMutable) {
                    decoded
                } else {
                    decoded.copy(Bitmap.Config.ARGB_8888, true)
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun saveProject(
        context: Context,
        state: RulerWorkspaceState
    ): Boolean = withContext(Dispatchers.IO) {
        saveProjectSync(context, state)
    }

    fun saveProjectSync(
        context: Context,
        state: RulerWorkspaceState
    ): Boolean = synchronized(fileLock) {
        return try {
            val dir = workspaceDir(context)
            if (!dir.exists()) dir.mkdirs()

            val targetFile = File(dir, ACTIVE_PROJECT_FILENAME)
            val tmpFile = File(dir, "$ACTIVE_PROJECT_FILENAME.tmp")
            val stamped = state.copy(lastSavedTimestamp = System.currentTimeMillis())
            val json = gson.toJson(stamped)

            tmpFile.writeText(json, Charsets.UTF_8)
            atomicReplace(tmpFile, targetFile)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun loadProject(context: Context): RulerWorkspaceState? = withContext(Dispatchers.IO) {
        synchronized(fileLock) {
            try {
                val file = File(workspaceDir(context), ACTIVE_PROJECT_FILENAME)
                if (!file.exists()) return@withContext null
                val json = file.readText(Charsets.UTF_8)
                if (json.isBlank()) return@withContext null
                gson.fromJson(json, RulerWorkspaceState::class.java)
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun clearWorkspace(context: Context) = withContext(Dispatchers.IO) {
        clearWorkspaceSync(context)
    }

    fun clearWorkspaceSync(context: Context): Unit = synchronized(fileLock) {
        try {
            val dir = workspaceDir(context)
            if (!dir.exists()) return@synchronized
            File(dir, ACTIVE_IMAGE_FILENAME).delete()
            File(dir, "$ACTIVE_IMAGE_FILENAME.tmp").delete()
            File(dir, ACTIVE_PROJECT_FILENAME).delete()
            File(dir, "$ACTIVE_PROJECT_FILENAME.tmp").delete()
        } catch (_: Exception) {
        }
    }

    private fun atomicReplace(tmpFile: File, targetFile: File): Boolean {
        if (tmpFile.renameTo(targetFile)) {
            return true
        }
        // Fallback when targetFile cannot be overwritten atomically by renameTo
        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (tmpFile.renameTo(targetFile)) {
            return true
        }
        return try {
            tmpFile.copyTo(targetFile, overwrite = true)
            tmpFile.delete()
            true
        } catch (_: Exception) {
            tmpFile.delete()
            false
        }
    }
}
