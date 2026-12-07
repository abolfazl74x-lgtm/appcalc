package com.example.data.settings

import com.example.data.calctape.CalcTapeEntity
import com.example.data.calctape.CalculationStep
import com.example.data.db.BlockType
import com.example.data.db.ChemicalSafetyInfo
import com.example.data.db.ColorMeasurementEntity
import com.example.data.db.LabNote
import com.example.data.db.LabTask
import com.example.data.db.LuxMeasurementEntity
import com.example.data.db.MindMapWorkflowEntity
import com.example.data.db.NoteBlock
import com.example.data.db.OfflineSdsEntity
import com.example.data.db.VoicePairLogEntity
import com.example.data.db.WorkflowNodeTypeConverters
import com.example.data.db.WorkflowProject
import com.example.data.db.WorkflowStage
import com.example.data.db.WorkflowTypeConverters
import com.example.data.materials.ChemicalMaterial
import com.example.data.references.FolderEntity
import com.example.data.references.PaperEntity
import com.example.data.references.ScientificReferenceEntity
import com.example.ui.calculators.multitimer.TimerDisplayUnit
import com.example.ui.calculators.multitimer.TimerEntity
import com.example.ui.calculators.multitimer.TimerState
import com.example.ui.calculators.phstrip.PhReferenceEntity
import com.google.gson.annotations.SerializedName
import java.io.File
import java.util.UUID

/**
 * Status callbacks for the Backup & Restore pipeline.
 */
sealed class BackupRestoreStatus {
    data object Idle : BackupRestoreStatus()
    data class InProgress(
        val stepDescription: String,
        val progressFraction: Float = 0f
    ) : BackupRestoreStatus()
    data class Success(
        val isRestore: Boolean,
        val summary: BackupSummary,
        val message: String
    ) : BackupRestoreStatus()
    data class Error(val message: String) : BackupRestoreStatus()
}

/**
 * Live summary of local user data displayed in the Settings & Backup screen.
 */
data class LocalDataOverview(
    val labNotesCount: Int = 0,
    val sdsPdfsCount: Int = 0,
    val savedCalculationsCount: Int = 0,
    val chemicalMaterialsCount: Int = 0,
    val referencePapersCount: Int = 0,
    val workflowsAndTasksCount: Int = 0,
    val hasEmpiricalStockCalibration: Boolean = false,
    val calibratedStockSummary: String? = null,
    val favoritesCount: Int = 0,
    val mediaFilesCount: Int = 0,
    val webViewDbFilesCount: Int = 0
) {
    fun toHeadlineSummary(): String {
        val calibLabel = if (hasEmpiricalStockCalibration) {
            "Stock Calibrated (${calibratedStockSummary ?: "Active"})"
        } else {
            "Calibrations & Calculators"
        }
        return "$labNotesCount Lab Notes • $sdsPdfsCount Saved SDS PDFs • $calibLabel"
    }
}

/**
 * Root `manifest.json` structure inside the `.zip` archive.
 */
data class BackupManifest(
    @SerializedName("backupSchemaVersion")
    val backupSchemaVersion: Int = 1,
    @SerializedName("appVersionCode")
    val appVersionCode: Int = 1,
    @SerializedName("appVersionName")
    val appVersionName: String = "1.0",
    @SerializedName("exportTimestamp")
    val exportTimestamp: Long = System.currentTimeMillis(),
    @SerializedName("exportDateIso")
    val exportDateIso: String = "",
    @SerializedName("includedApiKeys")
    val includedApiKeys: Boolean = false,
    @SerializedName("deviceFilesDirPath")
    val deviceFilesDirPath: String? = null,
    @SerializedName("summary")
    val summary: BackupSummary = BackupSummary()
)

data class BackupSummary(
    @SerializedName("labNotesCount")
    val labNotesCount: Int = 0,
    @SerializedName("sdsPdfsCount")
    val sdsPdfsCount: Int = 0,
    @SerializedName("savedCalculationsCount")
    val savedCalculationsCount: Int = 0,
    @SerializedName("chemicalMaterialsCount")
    val chemicalMaterialsCount: Int = 0,
    @SerializedName("scientificPapersCount")
    val scientificPapersCount: Int = 0,
    @SerializedName("workflowsCount")
    val workflowsCount: Int = 0,
    @SerializedName("tasksCount")
    val tasksCount: Int = 0,
    @SerializedName("timersCount")
    val timersCount: Int = 0,
    @SerializedName("preferencesCount")
    val preferencesCount: Int = 0,
    @SerializedName("mediaFilesCount")
    val mediaFilesCount: Int = 0,
    @SerializedName("webViewEntriesCount")
    val webViewEntriesCount: Int = 0
)

/**
 * Root `databases/room_export.json` structure using nullable fields with safe defaults
 * so newer app versions with additional columns can safely import older backups.
 */
data class RoomDatabaseExportDto(
    @SerializedName("roomSchemaVersion")
    val roomSchemaVersion: Int? = 26,
    @SerializedName("labNotes")
    val labNotes: List<LabNoteBackupDto>? = emptyList(),
    @SerializedName("calcTapes")
    val calcTapes: List<CalcTapeBackupDto>? = emptyList(),
    @SerializedName("chemicalMaterials")
    val chemicalMaterials: List<ChemicalMaterialBackupDto>? = emptyList(),
    @SerializedName("offlineSds")
    val offlineSds: List<OfflineSdsBackupDto>? = emptyList(),
    @SerializedName("labTasks")
    val labTasks: List<LabTaskBackupDto>? = emptyList(),
    @SerializedName("mindMapWorkflows")
    val mindMapWorkflows: List<MindMapWorkflowBackupDto>? = emptyList(),
    @SerializedName("workflowProjects")
    val workflowProjects: List<WorkflowProjectBackupDto>? = emptyList(),
    @SerializedName("workflowStages")
    val workflowStages: List<WorkflowStageBackupDto>? = emptyList(),
    @SerializedName("timers")
    val timers: List<TimerBackupDto>? = emptyList(),
    @SerializedName("luxMeasurements")
    val luxMeasurements: List<LuxMeasurementBackupDto>? = emptyList(),
    @SerializedName("voicePairLogs")
    val voicePairLogs: List<VoicePairLogBackupDto>? = emptyList(),
    @SerializedName("colorMeasurements")
    val colorMeasurements: List<ColorMeasurementBackupDto>? = emptyList(),
    @SerializedName("folders")
    val folders: List<FolderBackupDto>? = emptyList(),
    @SerializedName("papers")
    val papers: List<PaperBackupDto>? = emptyList(),
    @SerializedName("scientificReferences")
    val scientificReferences: List<ScientificReferenceBackupDto>? = emptyList(),
    @SerializedName("phReferences")
    val phReferences: List<PhReferenceBackupDto>? = emptyList(),
    @SerializedName("chemicalSafetyInfo")
    val chemicalSafetyInfo: List<ChemicalSafetyBackupDto>? = emptyList(),
    @SerializedName("rawTables")
    val rawTables: Map<String, List<Map<String, Any?>>>? = emptyMap()
)

data class LabNoteBackupDto(
    @SerializedName("id") val id: Int? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("blocks") val blocks: List<NoteBlockBackupDto>? = null,
    @SerializedName("timestamp") val timestamp: Long? = null,
    @SerializedName("imageUris") val imageUris: List<String>? = null
) {
    fun toEntity(oldFilesDir: String?, currentFilesDir: File): LabNote {
        val remappedBlocks = (blocks ?: emptyList()).map { it.toEntity(oldFilesDir, currentFilesDir) }
        val remappedUris = (imageUris ?: emptyList()).map { remapFilePath(it, oldFilesDir, currentFilesDir) }
        return LabNote(
            id = id ?: 0,
            title = title ?: "Untitled Note",
            blocks = remappedBlocks,
            timestamp = timestamp ?: System.currentTimeMillis(),
            imageUris = remappedUris
        )
    }

    companion object {
        fun fromEntity(entity: LabNote) = LabNoteBackupDto(
            id = entity.id,
            title = entity.title,
            blocks = entity.blocks.map { NoteBlockBackupDto.fromEntity(it) },
            timestamp = entity.timestamp,
            imageUris = entity.imageUris
        )
    }
}

data class NoteBlockBackupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("textContent") val textContent: String? = null,
    @SerializedName("mediaUri") val mediaUri: String? = null,
    @SerializedName("imageUris") val imageUris: List<String>? = null,
    @SerializedName("timestamp") val timestamp: String? = null
) {
    fun toEntity(oldFilesDir: String?, currentFilesDir: File): NoteBlock {
        val parsedType = try {
            if (type != null) BlockType.valueOf(type) else BlockType.TEXT
        } catch (_: Exception) {
            BlockType.TEXT
        }
        return NoteBlock(
            id = id ?: UUID.randomUUID().toString(),
            type = parsedType,
            textContent = textContent ?: "",
            mediaUri = mediaUri?.let { remapFilePath(it, oldFilesDir, currentFilesDir) },
            imageUris = (imageUris ?: emptyList()).map { remapFilePath(it, oldFilesDir, currentFilesDir) },
            timestamp = timestamp ?: ""
        )
    }

    companion object {
        fun fromEntity(block: NoteBlock) = NoteBlockBackupDto(
            id = block.id,
            type = block.type.name,
            textContent = block.textContent,
            mediaUri = block.mediaUri,
            imageUris = block.imageUris,
            timestamp = block.timestamp
        )
    }
}

data class CalcTapeBackupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("timestamp") val timestamp: Long? = null,
    @SerializedName("steps") val steps: List<CalculationStepBackupDto>? = null
) {
    fun toEntity(): CalcTapeEntity = CalcTapeEntity(
        id = id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
        title = title ?: "Saved Calculation",
        timestamp = timestamp ?: System.currentTimeMillis(),
        steps = (steps ?: emptyList()).map { it.toEntity() }
    )

    companion object {
        fun fromEntity(entity: CalcTapeEntity) = CalcTapeBackupDto(
            id = entity.id,
            title = entity.title,
            timestamp = entity.timestamp,
            steps = entity.steps.map { CalculationStepBackupDto.fromEntity(it) }
        )
    }
}

data class CalculationStepBackupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("variableName") val variableName: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("expression") val expression: String? = null,
    @SerializedName("result") val result: Double? = null,
    @SerializedName("resultFormatted") val resultFormatted: String? = null,
    @SerializedName("unit") val unit: String? = null,
    @SerializedName("isValid") val isValid: Boolean? = null,
    @SerializedName("errorMessage") val errorMessage: String? = null,
    @SerializedName("toolMetadata") val toolMetadata: Map<String, String>? = null,
    @SerializedName("importedToolName") val importedToolName: String? = null
) {
    fun toEntity(): CalculationStep = CalculationStep(
        id = id ?: UUID.randomUUID().toString(),
        variableName = variableName ?: "R1",
        title = title ?: "",
        expression = expression ?: "",
        result = result,
        resultFormatted = resultFormatted ?: "",
        unit = unit ?: "none",
        isValid = isValid ?: true,
        errorMessage = errorMessage,
        toolMetadata = toolMetadata,
        importedToolName = importedToolName
    )

    companion object {
        fun fromEntity(step: CalculationStep) = CalculationStepBackupDto(
            id = step.id,
            variableName = step.variableName,
            title = step.title,
            expression = step.expression,
            result = step.result,
            resultFormatted = step.resultFormatted,
            unit = step.unit,
            isValid = step.isValid,
            errorMessage = step.errorMessage,
            toolMetadata = step.toolMetadata,
            importedToolName = step.importedToolName
        )
    }
}

data class ChemicalMaterialBackupDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("manufacturer") val manufacturer: String? = null,
    @SerializedName("molarMass") val molarMass: Double? = null,
    @SerializedName("casNumber") val casNumber: String? = null,
    @SerializedName("structureSmiles") val structureSmiles: String? = null,
    @SerializedName("quantity") val quantity: String? = null,
    @SerializedName("unit") val unit: String? = null,
    @SerializedName("notes") val notes: String? = null,
    @SerializedName("createdAt") val createdAt: Long? = null
) {
    fun toEntity(): ChemicalMaterial = ChemicalMaterial(
        id = id ?: 0L,
        name = name ?: "Unknown Reagent",
        manufacturer = manufacturer ?: "",
        molarMass = molarMass ?: 0.0,
        casNumber = casNumber ?: "",
        structureSmiles = structureSmiles ?: "",
        quantity = quantity ?: "",
        unit = unit ?: "g",
        notes = notes ?: "",
        createdAt = createdAt ?: System.currentTimeMillis()
    )

    companion object {
        fun fromEntity(e: ChemicalMaterial) = ChemicalMaterialBackupDto(
            id = e.id,
            name = e.name,
            manufacturer = e.manufacturer,
            molarMass = e.molarMass,
            casNumber = e.casNumber,
            structureSmiles = e.structureSmiles,
            quantity = e.quantity,
            unit = e.unit,
            notes = e.notes,
            createdAt = e.createdAt
        )
    }
}

data class OfflineSdsBackupDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("chemicalName") val chemicalName: String? = null,
    @SerializedName("casNumber") val casNumber: String? = null,
    @SerializedName("molecularFormula") val molecularFormula: String? = null,
    @SerializedName("sourceName") val sourceName: String? = null,
    @SerializedName("localPdfPath") val localPdfPath: String? = null,
    @SerializedName("fileSizeFormatted") val fileSizeFormatted: String? = null,
    @SerializedName("ghsSymbolsJson") val ghsSymbolsJson: String? = null,
    @SerializedName("dateAddedTimestamp") val dateAddedTimestamp: Long? = null,
    @SerializedName("customTags") val customTags: String? = null
) {
    fun toEntity(oldFilesDir: String?, currentFilesDir: File): OfflineSdsEntity {
        val remappedPdfPath = localPdfPath?.let { remapSdsFilePath(it, oldFilesDir, currentFilesDir) } ?: ""
        return OfflineSdsEntity(
            id = id ?: 0L,
            chemicalName = chemicalName ?: "Unknown Chemical",
            casNumber = casNumber ?: "",
            molecularFormula = molecularFormula ?: "",
            sourceName = sourceName ?: "Local Backup",
            localPdfPath = remappedPdfPath,
            fileSizeFormatted = fileSizeFormatted ?: "",
            ghsSymbolsJson = ghsSymbolsJson ?: "[]",
            dateAddedTimestamp = dateAddedTimestamp ?: System.currentTimeMillis(),
            customTags = customTags ?: ""
        )
    }

    companion object {
        fun fromEntity(e: OfflineSdsEntity) = OfflineSdsBackupDto(
            id = e.id,
            chemicalName = e.chemicalName,
            casNumber = e.casNumber,
            molecularFormula = e.molecularFormula,
            sourceName = e.sourceName,
            localPdfPath = e.localPdfPath,
            fileSizeFormatted = e.fileSizeFormatted,
            ghsSymbolsJson = e.ghsSymbolsJson,
            dateAddedTimestamp = e.dateAddedTimestamp,
            customTags = e.customTags
        )
    }
}

data class LabTaskBackupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("isCompleted") val isCompleted: Boolean? = null,
    @SerializedName("creationTimestamp") val creationTimestamp: Long? = null
) {
    fun toEntity() = LabTask(
        id = id ?: UUID.randomUUID().toString(),
        text = text ?: "",
        isCompleted = isCompleted ?: false,
        creationTimestamp = creationTimestamp ?: System.currentTimeMillis()
    )

    companion object {
        fun fromEntity(e: LabTask) = LabTaskBackupDto(
            id = e.id,
            text = e.text,
            isCompleted = e.isCompleted,
            creationTimestamp = e.creationTimestamp
        )
    }
}

data class MindMapWorkflowBackupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("rootNodeId") val rootNodeId: String? = null,
    @SerializedName("nodesJson") val nodesJson: String? = null,
    @SerializedName("updatedAt") val updatedAt: Long? = null
) {
    fun toEntity(): MindMapWorkflowEntity {
        val converter = WorkflowNodeTypeConverters()
        return MindMapWorkflowEntity(
            id = id ?: UUID.randomUUID().toString(),
            title = title ?: "Workflow",
            rootNodeId = rootNodeId,
            nodes = converter.toNodeMap(nodesJson ?: "{}"),
            updatedAt = updatedAt ?: System.currentTimeMillis()
        )
    }

    companion object {
        fun fromEntity(e: MindMapWorkflowEntity): MindMapWorkflowBackupDto {
            val converter = WorkflowNodeTypeConverters()
            return MindMapWorkflowBackupDto(
                id = e.id,
                title = e.title,
                rootNodeId = e.rootNodeId,
                nodesJson = converter.fromNodeMap(e.nodes),
                updatedAt = e.updatedAt
            )
        }
    }
}

data class WorkflowProjectBackupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("createdAt") val createdAt: Long? = null,
    @SerializedName("updatedAt") val updatedAt: Long? = null,
    @SerializedName("rootNodeJson") val rootNodeJson: String? = null
) {
    fun toEntity(): WorkflowProject? {
        val converter = WorkflowTypeConverters()
        val node = rootNodeJson?.let {
            try { converter.toWorkflowNode(it) } catch (_: Exception) { null }
        } ?: return null
        val now = System.currentTimeMillis()
        return WorkflowProject(
            id = id ?: UUID.randomUUID().toString(),
            title = title ?: "Project",
            description = description ?: "",
            createdAt = createdAt ?: now,
            updatedAt = updatedAt ?: now,
            rootNode = node
        )
    }

    companion object {
        fun fromEntity(e: WorkflowProject): WorkflowProjectBackupDto {
            val converter = WorkflowTypeConverters()
            return WorkflowProjectBackupDto(
                id = e.id,
                title = e.title,
                description = e.description,
                createdAt = e.createdAt,
                updatedAt = e.updatedAt,
                rootNodeJson = converter.fromWorkflowNode(e.rootNode)
            )
        }
    }
}

data class WorkflowStageBackupDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("notes") val notes: String? = null,
    @SerializedName("orderIndex") val orderIndex: Int? = null
) {
    fun toEntity() = WorkflowStage(
        id = id ?: UUID.randomUUID().toString(),
        title = title ?: "",
        status = status ?: "PENDING",
        notes = notes ?: "",
        orderIndex = orderIndex ?: 0
    )

    companion object {
        fun fromEntity(e: WorkflowStage) = WorkflowStageBackupDto(
            id = e.id,
            title = e.title,
            status = e.status,
            notes = e.notes,
            orderIndex = e.orderIndex
        )
    }
}

data class TimerBackupDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("totalDurationMs") val totalDurationMs: Long? = null,
    @SerializedName("remainingDurationMs") val remainingDurationMs: Long? = null,
    @SerializedName("displayUnit") val displayUnit: String? = null,
    @SerializedName("targetEndTimeMs") val targetEndTimeMs: Long? = null,
    @SerializedName("state") val state: String? = null,
    @SerializedName("isRinging") val isRinging: Boolean? = null,
    @SerializedName("createdAt") val createdAt: Long? = null
) {
    fun toEntity(): TimerEntity {
        val unit = try {
            displayUnit?.let { TimerDisplayUnit.valueOf(it) } ?: TimerDisplayUnit.SECONDS
        } catch (_: Exception) {
            TimerDisplayUnit.SECONDS
        }
        val timerState = try {
            val parsed = state?.let { TimerState.valueOf(it) } ?: TimerState.IDLE
            if (parsed == TimerState.RUNNING || parsed == TimerState.RINGING) TimerState.PAUSED else parsed
        } catch (_: Exception) {
            TimerState.IDLE
        }
        val total = totalDurationMs ?: 60_000L
        return TimerEntity(
            id = id ?: 0L,
            title = title ?: "Timer",
            totalDurationMs = total,
            remainingDurationMs = remainingDurationMs ?: total,
            displayUnit = unit,
            targetEndTimeMs = null,
            state = timerState,
            isRinging = false,
            createdAt = createdAt ?: System.currentTimeMillis()
        )
    }

    companion object {
        fun fromEntity(e: TimerEntity) = TimerBackupDto(
            id = e.id,
            title = e.title,
            totalDurationMs = e.totalDurationMs,
            remainingDurationMs = e.remainingDurationMs,
            displayUnit = e.displayUnit.name,
            targetEndTimeMs = e.targetEndTimeMs,
            state = e.state.name,
            isRinging = e.isRinging,
            createdAt = e.createdAt
        )
    }
}

data class LuxMeasurementBackupDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("lux") val lux: Float? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("footCandle") val footCandle: Float? = null,
    @SerializedName("exposureValue") val exposureValue: Float? = null,
    @SerializedName("timestamp") val timestamp: Long? = null
) {
    fun toEntity() = LuxMeasurementEntity(
        id = id ?: 0L,
        title = title ?: "Lux Measurement",
        lux = lux ?: 0f,
        category = category ?: "",
        footCandle = footCandle ?: 0f,
        exposureValue = exposureValue ?: 0f,
        timestamp = timestamp ?: System.currentTimeMillis()
    )

    companion object {
        fun fromEntity(e: LuxMeasurementEntity) = LuxMeasurementBackupDto(
            id = e.id,
            title = e.title,
            lux = e.lux,
            category = e.category,
            footCandle = e.footCandle,
            exposureValue = e.exposureValue,
            timestamp = e.timestamp
        )
    }
}

data class VoicePairLogBackupDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("labelAudioPath") val labelAudioPath: String? = null,
    @SerializedName("labelDurationMs") val labelDurationMs: Long? = null,
    @SerializedName("dataAudioPath") val dataAudioPath: String? = null,
    @SerializedName("dataDurationMs") val dataDurationMs: Long? = null,
    @SerializedName("createdAt") val createdAt: Long? = null
) {
    fun toEntity(oldFilesDir: String?, currentFilesDir: File) = VoicePairLogEntity(
        id = id ?: 0L,
        labelAudioPath = labelAudioPath?.let { remapFilePath(it, oldFilesDir, currentFilesDir) },
        labelDurationMs = labelDurationMs ?: 0L,
        dataAudioPath = dataAudioPath?.let { remapFilePath(it, oldFilesDir, currentFilesDir) },
        dataDurationMs = dataDurationMs ?: 0L,
        createdAt = createdAt ?: System.currentTimeMillis()
    )

    companion object {
        fun fromEntity(e: VoicePairLogEntity) = VoicePairLogBackupDto(
            id = e.id,
            labelAudioPath = e.labelAudioPath,
            labelDurationMs = e.labelDurationMs,
            dataAudioPath = e.dataAudioPath,
            dataDurationMs = e.dataDurationMs,
            createdAt = e.createdAt
        )
    }
}

data class ColorMeasurementBackupDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("sampleName") val sampleName: String? = null,
    @SerializedName("hex") val hex: String? = null,
    @SerializedName("red") val red: Int? = null,
    @SerializedName("green") val green: Int? = null,
    @SerializedName("blue") val blue: Int? = null,
    @SerializedName("hue") val hue: Float? = null,
    @SerializedName("saturation") val saturation: Float? = null,
    @SerializedName("value") val value: Float? = null,
    @SerializedName("cyan") val cyan: Int? = null,
    @SerializedName("magenta") val magenta: Int? = null,
    @SerializedName("yellow") val yellow: Int? = null,
    @SerializedName("black") val black: Int? = null,
    @SerializedName("cielabL") val cielabL: Double? = null,
    @SerializedName("cielabA") val cielabA: Double? = null,
    @SerializedName("cielabB") val cielabB: Double? = null,
    @SerializedName("timestamp") val timestamp: Long? = null,
    @SerializedName("imagePath") val imagePath: String? = null
) {
    fun toEntity(oldFilesDir: String?, currentFilesDir: File) = ColorMeasurementEntity(
        id = id ?: 0L,
        sampleName = sampleName ?: "Sample",
        hex = hex ?: "#000000",
        red = red ?: 0,
        green = green ?: 0,
        blue = blue ?: 0,
        hue = hue ?: 0f,
        saturation = saturation ?: 0f,
        value = value ?: 0f,
        cyan = cyan ?: 0,
        magenta = magenta ?: 0,
        yellow = yellow ?: 0,
        black = black ?: 100,
        cielabL = cielabL ?: 0.0,
        cielabA = cielabA ?: 0.0,
        cielabB = cielabB ?: 0.0,
        timestamp = timestamp ?: System.currentTimeMillis(),
        imagePath = imagePath?.let { remapFilePath(it, oldFilesDir, currentFilesDir) }
    )

    companion object {
        fun fromEntity(e: ColorMeasurementEntity) = ColorMeasurementBackupDto(
            id = e.id,
            sampleName = e.sampleName,
            hex = e.hex,
            red = e.red,
            green = e.green,
            blue = e.blue,
            hue = e.hue,
            saturation = e.saturation,
            value = e.value,
            cyan = e.cyan,
            magenta = e.magenta,
            yellow = e.yellow,
            black = e.black,
            cielabL = e.cielabL,
            cielabA = e.cielabA,
            cielabB = e.cielabB,
            timestamp = e.timestamp,
            imagePath = e.imagePath
        )
    }
}

data class FolderBackupDto(
    @SerializedName("id") val id: Int? = null,
    @SerializedName("name") val name: String? = null
) {
    fun toEntity() = FolderEntity(
        id = id ?: 0,
        name = name ?: "General"
    )

    companion object {
        fun fromEntity(e: FolderEntity) = FolderBackupDto(id = e.id, name = e.name)
    }
}

data class PaperBackupDto(
    @SerializedName("id") val id: Int? = null,
    @SerializedName("folderId") val folderId: Int? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("authors") val authors: String? = null,
    @SerializedName("journal") val journal: String? = null,
    @SerializedName("year") val year: String? = null,
    @SerializedName("uri") val uri: String? = null,
    @SerializedName("addedDate") val addedDate: Long? = null,
    @SerializedName("doi") val doi: String? = null,
    @SerializedName("fileSize") val fileSize: String? = null,
    @SerializedName("abstractText") val abstractText: String? = null,
    @SerializedName("keywords") val keywords: String? = null,
    @SerializedName("volume") val volume: String? = null,
    @SerializedName("issue") val issue: String? = null,
    @SerializedName("pagesRange") val pagesRange: String? = null,
    @SerializedName("publisher") val publisher: String? = null
) {
    fun toEntity(oldFilesDir: String?, currentFilesDir: File) = PaperEntity(
        id = id ?: 0,
        folderId = folderId,
        title = title ?: "Untitled Paper",
        authors = authors ?: "",
        journal = journal ?: "",
        year = year ?: "",
        uri = uri?.let { remapFilePath(it, oldFilesDir, currentFilesDir) } ?: "",
        addedDate = addedDate ?: System.currentTimeMillis(),
        doi = doi ?: "",
        fileSize = fileSize ?: "",
        abstractText = abstractText ?: "",
        keywords = keywords ?: "",
        volume = volume ?: "",
        issue = issue ?: "",
        pagesRange = pagesRange ?: "",
        publisher = publisher ?: ""
    )

    companion object {
        fun fromEntity(e: PaperEntity) = PaperBackupDto(
            id = e.id,
            folderId = e.folderId,
            title = e.title,
            authors = e.authors,
            journal = e.journal,
            year = e.year,
            uri = e.uri,
            addedDate = e.addedDate,
            doi = e.doi,
            fileSize = e.fileSize,
            abstractText = e.abstractText,
            keywords = e.keywords,
            volume = e.volume,
            issue = e.issue,
            pagesRange = e.pagesRange,
            publisher = e.publisher
        )
    }
}

data class ScientificReferenceBackupDto(
    @SerializedName("rowid") val rowid: Int? = null,
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("authors") val authors: String? = null,
    @SerializedName("journal") val journal: String? = null,
    @SerializedName("year") val year: String? = null,
    @SerializedName("doi") val doi: String? = null,
    @SerializedName("folderId") val folderId: String? = null,
    @SerializedName("filePath") val filePath: String? = null,
    @SerializedName("fileSize") val fileSize: String? = null,
    @SerializedName("dateAdded") val dateAdded: Long? = null,
    @SerializedName("pageCount") val pageCount: Int? = null,
    @SerializedName("fullText") val fullText: String? = null
) {
    fun toEntity(oldFilesDir: String?, currentFilesDir: File) = ScientificReferenceEntity(
        rowid = rowid ?: 0,
        id = id ?: UUID.randomUUID().toString(),
        title = title ?: "Reference",
        authors = authors ?: "",
        journal = journal ?: "",
        year = year ?: "",
        doi = doi ?: "",
        folderId = folderId,
        filePath = filePath?.let { remapFilePath(it, oldFilesDir, currentFilesDir) } ?: "",
        fileSize = fileSize ?: "",
        dateAdded = dateAdded ?: System.currentTimeMillis(),
        pageCount = pageCount ?: 1,
        fullText = fullText ?: ""
    )

    companion object {
        fun fromEntity(e: ScientificReferenceEntity) = ScientificReferenceBackupDto(
            rowid = e.rowid,
            id = e.id,
            title = e.title,
            authors = e.authors,
            journal = e.journal,
            year = e.year,
            doi = e.doi,
            folderId = e.folderId,
            filePath = e.filePath,
            fileSize = e.fileSize,
            dateAdded = e.dateAdded,
            pageCount = e.pageCount,
            fullText = e.fullText
        )
    }
}

data class PhReferenceBackupDto(
    @SerializedName("phValue") val phValue: Double? = null,
    @SerializedName("colorsLabJson") val colorsLabJson: String? = null
) {
    fun toEntity(): PhReferenceEntity? {
        val ph = phValue ?: return null
        return PhReferenceEntity(
            phValue = ph,
            colorsLabJson = colorsLabJson ?: "[]"
        )
    }

    companion object {
        fun fromEntity(e: PhReferenceEntity) = PhReferenceBackupDto(
            phValue = e.phValue,
            colorsLabJson = e.colorsLabJson
        )
    }
}

data class ChemicalSafetyBackupDto(
    @SerializedName("id") val id: Int? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("casNumber") val casNumber: String? = null,
    @SerializedName("formula") val formula: String? = null,
    @SerializedName("ghsPictogramCodes") val ghsPictogramCodes: List<String>? = null,
    @SerializedName("hazards") val hazards: String? = null,
    @SerializedName("firstAid") val firstAid: String? = null
) {
    fun toEntity() = ChemicalSafetyInfo(
        id = id ?: 0,
        name = name ?: "",
        casNumber = casNumber ?: "",
        formula = formula ?: "",
        ghsPictogramCodes = ghsPictogramCodes ?: emptyList(),
        hazards = hazards ?: "",
        firstAid = firstAid ?: ""
    )

    companion object {
        fun fromEntity(e: ChemicalSafetyInfo) = ChemicalSafetyBackupDto(
            id = e.id,
            name = e.name,
            casNumber = e.casNumber,
            formula = e.formula,
            ghsPictogramCodes = e.ghsPictogramCodes,
            hazards = e.hazards,
            firstAid = e.firstAid
        )
    }
}

/**
 * Root `preferences/app_preferences.json` structure.
 */
data class AppPreferencesExportDto(
    @SerializedName("sharedPreferences")
    val sharedPreferences: Map<String, Map<String, PreferenceEntryDto>>? = emptyMap(),
    @SerializedName("dataStorePreferences")
    val dataStorePreferences: Map<String, Map<String, PreferenceEntryDto>>? = emptyMap()
)

data class PreferenceEntryDto(
    @SerializedName("type") val type: String,
    @SerializedName("value") val value: Any?
)

/**
 * Root `webview/webview_storage.json` structure preserving metadata and snapshots
 * for `LabCalc_Database`, `LabCalc_Reference_Center_DB`, and `localStorage`.
 */
data class WebViewStorageExportDto(
    @SerializedName("databases")
    val databases: List<String> = listOf("LabCalc_Database", "LabCalc_Reference_Center_DB"),
    @SerializedName("smartLabTapeSessions")
    val smartLabTapeSessions: List<CalcTapeBackupDto>? = emptyList(),
    @SerializedName("referencePapers")
    val referencePapers: List<PaperBackupDto>? = emptyList(),
    @SerializedName("referenceFolders")
    val referenceFolders: List<FolderBackupDto>? = emptyList(),
    @SerializedName("localStorageSnapshot")
    val localStorageSnapshot: Map<String, String>? = emptyMap(),
    @SerializedName("archivedRawWebViewPaths")
    val archivedRawWebViewPaths: List<String>? = emptyList()
)

/**
 * Remaps an absolute path from a previous device's `context.filesDir` to the current device's `context.filesDir`.
 */
internal fun remapFilePath(originalPath: String, oldFilesDir: String?, currentFilesDir: File): String {
    if (originalPath.isBlank()) return originalPath
    val currentAbs = currentFilesDir.absolutePath.trimEnd('/')
    if (!oldFilesDir.isNullOrBlank()) {
        val cleanOld = oldFilesDir.trimEnd('/')
        if (originalPath.startsWith(cleanOld)) {
            val rel = originalPath.removePrefix(cleanOld).trimStart('/')
            return File(currentFilesDir, rel).absolutePath
        }
    }
    val filesMarker = "/files/"
    val markerIdx = originalPath.indexOf(filesMarker)
    if (markerIdx >= 0) {
        val rel = originalPath.substring(markerIdx + filesMarker.length)
        return "$currentAbs/$rel"
    }
    return originalPath
}

internal fun remapSdsFilePath(originalPath: String, oldFilesDir: String?, currentFilesDir: File): String {
    val remapped = remapFilePath(originalPath, oldFilesDir, currentFilesDir)
    val file = File(remapped)
    if (file.exists()) return file.absolutePath
    val fallbackInSdsPdfs = File(File(currentFilesDir, "sds_pdfs"), file.name)
    if (fallbackInSdsPdfs.exists()) return fallbackInSdsPdfs.absolutePath
    val fallbackInSdsDocs = File(File(currentFilesDir, "sds_documents"), file.name)
    if (fallbackInSdsDocs.exists()) return fallbackInSdsDocs.absolutePath
    return remapped
}
