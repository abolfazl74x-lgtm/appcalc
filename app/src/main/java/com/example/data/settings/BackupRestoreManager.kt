package com.example.data.settings

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.BuildConfig
import com.example.colorimeter.colorimeterDataStore
import com.example.data.db.DatabaseProvider
import com.example.ui.calculators.phadjuster.TargetPhAdjusterViewModel
import com.example.ui.calculators.stopwatch.stopwatchDataStore
import com.example.ui.dashboard.dataStore
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Universal Cross-Device & Version-Safe Backup/Restore Manager.
 * Packages and restores Room Databases, SharedPreferences, DataStores,
 * Internal Storage Files (SDS PDFs, Notebook sketches/attachments), and WebView storage
 * into a single portable `.zip` archive via Android's Storage Access Framework (SAF).
 */
class BackupRestoreManager(private val context: Context) {

    private val appContext: Context = context.applicationContext
    private val gson: Gson = GsonBuilder()
        .serializeNulls()
        .setPrettyPrinting()
        .create()

    /**
     * Collects a live summary of local data across Room, Preferences, Internal Storage, and WebView.
     */
    suspend fun getLocalDataOverview(): LocalDataOverview = withContext(Dispatchers.IO) {
        val db = DatabaseProvider.getDatabase(appContext)

        val notesCount = runCatching { db.labNoteDao().getAllNotes().first().size }.getOrDefault(0)
        val tapesCount = runCatching { db.calcTapeDao().getAllTapes().first().size }.getOrDefault(0)
        val materialsCount = runCatching { db.chemicalMaterialDao().getAllMaterials().first().size }.getOrDefault(0)
        val papersCount = runCatching { db.referenceDao().getAllPapers().first().size }.getOrDefault(0) +
            runCatching { db.scientificReferenceDao().getAllReferences().first().size }.getOrDefault(0)
        val workflowsCount = runCatching { db.mindMapWorkflowDao().getAllWorkflows().first().size }.getOrDefault(0) +
            runCatching { db.workflowDao().getAllProjects().first().size }.getOrDefault(0) +
            runCatching { db.labTaskDao().getAllTasks().first().size }.getOrDefault(0)

        // Count Saved SDS PDFs (both physical files in sds_pdfs / sds_documents and Room entities)
        val sdsRoomCount = runCatching { db.sdsDao().getAllOfflineSds().first().size }.getOrDefault(0)
        val sdsPdfsDir = File(appContext.filesDir, "sds_pdfs")
        val sdsDocsDir = File(appContext.filesDir, "sds_documents")
        val physicalSdsFiles = buildSet {
            sdsPdfsDir.listFiles()?.filter { it.isFile && it.extension.equals("pdf", ignoreCase = true) }?.forEach { add(it.name) }
            sdsDocsDir.listFiles()?.filter { it.isFile && it.extension.equals("pdf", ignoreCase = true) }?.forEach { add(it.name) }
        }
        val totalSdsCount = maxOf(sdsRoomCount, physicalSdsFiles.size)

        // Check Empirical Stock Calibration in Target pH Adjuster preferences
        val phPrefs = appContext.getSharedPreferences(TargetPhAdjusterViewModel.PREFS_NAME, Context.MODE_PRIVATE)
        val hasCalibration = phPrefs.getBoolean(TargetPhAdjusterViewModel.KEY_HAS_CALIBRATION, false)
        val calibratedMolarity = phPrefs.getString(TargetPhAdjusterViewModel.KEY_CALIBRATED_MOLARITY, null)?.toDoubleOrNull()
        val calibratedSummary = if (hasCalibration && calibratedMolarity != null) {
            String.format(Locale.US, "%.3f M", calibratedMolarity)
        } else {
            null
        }

        // Count saved sheets in SharedPreferences and add to savedCalculationsCount
        val sheetsPrefs = appContext.getSharedPreferences("lab_calc_sheets_prefs", Context.MODE_PRIVATE)
        val sheetsCount = if (sheetsPrefs.all.isNotEmpty()) 1 else 0

        val favoritesCount = runCatching {
            appContext.dataStore.data.first()[com.example.ui.dashboard.FavoritesManager.FAVORITES_KEY]?.size ?: 0
        }.getOrDefault(0)

        val mediaFiles = collectNotebookAndMediaFiles()
        val webViewFiles = collectWebViewStorageFiles()

        LocalDataOverview(
            labNotesCount = notesCount,
            sdsPdfsCount = totalSdsCount,
            savedCalculationsCount = tapesCount + sheetsCount,
            chemicalMaterialsCount = materialsCount,
            referencePapersCount = papersCount,
            workflowsAndTasksCount = workflowsCount,
            hasEmpiricalStockCalibration = hasCalibration,
            calibratedStockSummary = calibratedSummary,
            favoritesCount = favoritesCount,
            mediaFilesCount = mediaFiles.size,
            webViewDbFilesCount = webViewFiles.size
        )
    }

    /**
     * Creates a complete, version-safe `.zip` backup archive and writes it to [destinationUri].
     */
    suspend fun exportBackupToUri(
        destinationUri: Uri,
        includeApiKeys: Boolean,
        onStatusChange: (BackupRestoreStatus) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            onStatusChange(BackupRestoreStatus.InProgress("Exporting Room database entities...", 0.15f))
            val roomExport = buildRoomDatabaseExport()

            onStatusChange(BackupRestoreStatus.InProgress("Exporting app preferences & calibrations...", 0.35f))
            val prefsExport = buildPreferencesExport(includeApiKeys = includeApiKeys)
            val totalPrefKeys = (prefsExport.sharedPreferences?.values?.sumOf { it.size } ?: 0) +
                (prefsExport.dataStorePreferences?.values?.sumOf { it.size } ?: 0)

            onStatusChange(BackupRestoreStatus.InProgress("Capturing WebView databases & localStorage...", 0.50f))
            val webViewRawFiles = collectWebViewStorageFiles()
            val webViewExport = buildWebViewStorageExport(roomExport, webViewRawFiles)

            onStatusChange(BackupRestoreStatus.InProgress("Collecting SDS PDFs & notebook attachments...", 0.65f))
            val sdsFiles = collectSdsPdfFiles()
            val mediaFiles = collectNotebookAndMediaFiles()

            val summary = BackupSummary(
                labNotesCount = roomExport.labNotes?.size ?: 0,
                sdsPdfsCount = maxOf(roomExport.offlineSds?.size ?: 0, sdsFiles.size),
                savedCalculationsCount = roomExport.calcTapes?.size ?: 0,
                chemicalMaterialsCount = roomExport.chemicalMaterials?.size ?: 0,
                scientificPapersCount = (roomExport.papers?.size ?: 0) + (roomExport.scientificReferences?.size ?: 0),
                workflowsCount = (roomExport.mindMapWorkflows?.size ?: 0) + (roomExport.workflowProjects?.size ?: 0),
                tasksCount = roomExport.labTasks?.size ?: 0,
                timersCount = roomExport.timers?.size ?: 0,
                preferencesCount = totalPrefKeys,
                mediaFilesCount = mediaFiles.size,
                webViewEntriesCount = webViewRawFiles.size + (webViewExport.smartLabTapeSessions?.size ?: 0) +
                    (webViewExport.referencePapers?.size ?: 0)
            )

            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val manifest = BackupManifest(
                backupSchemaVersion = CURRENT_BACKUP_SCHEMA_VERSION,
                appVersionCode = BuildConfig.VERSION_CODE,
                appVersionName = BuildConfig.VERSION_NAME,
                exportTimestamp = System.currentTimeMillis(),
                exportDateIso = isoFormat.format(Date()),
                includedApiKeys = includeApiKeys,
                deviceFilesDirPath = appContext.filesDir.absolutePath,
                summary = summary
            )

            onStatusChange(BackupRestoreStatus.InProgress("Packaging universal .zip archive...", 0.85f))

            val outputStream = appContext.contentResolver.openOutputStream(destinationUri)
                ?: throw IllegalStateException("Unable to open output stream for selected backup file.")

            var tlcExportSummary = TlcBackupArchiveHelper.TlcArchiveExportSummary()
            outputStream.use { rawOut ->
                ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
                    // 1. manifest.json
                    writeJsonZipEntry(zos, "manifest.json", gson.toJson(manifest))

                    // 2. databases/room_export.json + raw SQLite checkpoint copy
                    writeJsonZipEntry(zos, "databases/room_export.json", gson.toJson(roomExport))
                    checkpointAndCopyRawSqliteDatabase(zos)

                    // 3. preferences/app_preferences.json
                    writeJsonZipEntry(zos, "preferences/app_preferences.json", gson.toJson(prefsExport))

                    // 4. webview/webview_storage.json + raw app_webview IndexedDB & Local Storage files
                    writeJsonZipEntry(zos, "webview/webview_storage.json", gson.toJson(webViewExport))
                    val dataDir = File(appContext.applicationInfo.dataDir)
                    for (webFile in webViewRawFiles) {
                        val relPath = webFile.absolutePath
                            .removePrefix(dataDir.absolutePath)
                            .trimStart(File.separatorChar)
                            .replace('\\', '/')
                        writeFileZipEntry(zos, "webview/raw/$relPath", webFile)
                    }

                    // 5. files/sds_pdfs/
                    for (sdsFile in sdsFiles) {
                        writeFileZipEntry(zos, "files/sds_pdfs/${sdsFile.name}", sdsFile)
                    }

                    // 6. files/notebook_media/
                    val filesRootPath = appContext.filesDir.absolutePath
                    for (mediaFile in mediaFiles) {
                        val relPath = mediaFile.absolutePath
                            .removePrefix(filesRootPath)
                            .trimStart(File.separatorChar)
                            .replace('\\', '/')
                        writeFileZipEntry(zos, "files/notebook_media/$relPath", mediaFile)
                    }

                    // 7. tlc_analyzer/ (additive, isolated namespace)
                    tlcExportSummary = TlcBackupArchiveHelper.writeToZip(appContext, zos, gson)
                }
            }

            val tlcExportNote = if (tlcExportSummary.profilesCount > 0 || tlcExportSummary.platesCount > 0) {
                ", ${tlcExportSummary.profilesCount} TLC profiles"
            } else {
                ""
            }

            onStatusChange(
                BackupRestoreStatus.Success(
                    isRestore = false,
                    summary = summary,
                    message = "Full backup archive created successfully (${summary.labNotesCount} notes, ${summary.sdsPdfsCount} SDS PDFs, ${summary.preferencesCount} preference keys$tlcExportNote)."
                )
            )
        } catch (e: Exception) {
            onStatusChange(
                BackupRestoreStatus.Error(
                    "Backup failed: ${e.localizedMessage ?: "Unexpected I/O error while creating archive."}"
                )
            )
        }
    }

    /**
     * Restores all application layers from a `.zip` archive selected via SAF [sourceUri].
     * Cross-device & forward-version safe: validates `manifest.json`, safely merges Room entities
     * with default fallbacks, restores preferences/calibrations, extracts SDS PDFs & media,
     * and restores WebView storage.
     */
    suspend fun restoreBackupFromUri(
        sourceUri: Uri,
        onStatusChange: (BackupRestoreStatus) -> Unit
    ) = withContext(Dispatchers.IO) {
        val stagingDir = File(appContext.cacheDir, "backup_restore_staging_${System.currentTimeMillis()}")
        try {
            stagingDir.mkdirs()
            onStatusChange(BackupRestoreStatus.InProgress("Extracting & verifying backup archive...", 0.15f))

            val inputStream = appContext.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Unable to open selected backup archive.")

            var entryCount = 0
            inputStream.use { rawIn ->
                ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    val canonicalStagingRoot = stagingDir.canonicalPath
                    val canonicalStagingPrefix = canonicalStagingRoot.trimEnd(File.separatorChar) + File.separator
                    while (entry != null) {
                        val safeName = entry.name.replace('\\', '/').trimStart('/')
                        val targetFile = File(stagingDir, safeName)
                        // Zip-Slip security check
                        val canonicalTarget = targetFile.canonicalPath
                        if (canonicalTarget != canonicalStagingRoot && !canonicalTarget.startsWith(canonicalStagingPrefix)) {
                            throw SecurityException("Invalid zip entry path detected: ${entry.name}")
                        }
                        if (entry.isDirectory) {
                            targetFile.mkdirs()
                        } else {
                            targetFile.parentFile?.mkdirs()
                            FileOutputStream(targetFile).use { fos ->
                                zis.copyTo(fos)
                            }
                            entryCount++
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            if (entryCount == 0) {
                throw IllegalArgumentException("The selected file is not a valid LabCalc Pro backup archive.")
            }

            // 1. Validate manifest.json
            val manifestFile = File(stagingDir, "manifest.json")
            if (!manifestFile.exists()) {
                throw IllegalArgumentException("Missing manifest.json: Not a valid LabCalc Pro backup archive.")
            }
            val manifestJson = manifestFile.readText(Charsets.UTF_8)
            val manifest = gson.fromJson(manifestJson, BackupManifest::class.java)
                ?: throw IllegalArgumentException("Corrupted manifest.json in backup archive.")

            if (manifest.backupSchemaVersion < 1) {
                throw IllegalArgumentException("Unsupported backup schema version: ${manifest.backupSchemaVersion}")
            }

            // 2. Restore physical files first so Room entities referencing file paths resolve cleanly
            onStatusChange(BackupRestoreStatus.InProgress("Restoring SDS PDFs & notebook media files...", 0.35f))
            val restoredSdsCount = restoreSdsPdfFiles(File(stagingDir, "files/sds_pdfs"))
            val restoredMediaCount = restoreNotebookMediaFiles(File(stagingDir, "files/notebook_media"))

            // 3. Restore Room database records from room_export.json
            onStatusChange(BackupRestoreStatus.InProgress("Restoring Room database notes & calculations...", 0.60f))
            val roomJsonFile = File(stagingDir, "databases/room_export.json")
            val restoredRoomCounts = if (roomJsonFile.exists()) {
                val roomExport = gson.fromJson(
                    roomJsonFile.readText(Charsets.UTF_8),
                    RoomDatabaseExportDto::class.java
                )
                restoreRoomDatabase(roomExport, manifest.deviceFilesDirPath)
            } else {
                RestoredRoomCounts()
            }

            // 4. Restore SharedPreferences & DataStore preferences
            onStatusChange(BackupRestoreStatus.InProgress("Restoring stock calibrations & preferences...", 0.80f))
            val prefsJsonFile = File(stagingDir, "preferences/app_preferences.json")
            val restoredPrefsCount = if (prefsJsonFile.exists()) {
                val prefsExport = gson.fromJson(
                    prefsJsonFile.readText(Charsets.UTF_8),
                    AppPreferencesExportDto::class.java
                )
                restorePreferences(prefsExport)
            } else {
                0
            }

            // 5. Restore WebView storage (IndexedDB LabCalc_Database & LabCalc_Reference_Center_DB + localStorage)
            onStatusChange(BackupRestoreStatus.InProgress("Restoring WebView databases & sessions...", 0.92f))
            val restoredWebViewCount = restoreWebViewStorage(
                webViewJsonFile = File(stagingDir, "webview/webview_storage.json"),
                webViewRawDir = File(stagingDir, "webview/raw"),
                oldFilesDir = manifest.deviceFilesDirPath
            )

            // 6. Restore TLC Analyzer data & images if present (legacy backups skip cleanly)
            val tlcRestoreResult = TlcBackupArchiveHelper.restoreFromStagedBackup(
                context = appContext,
                stagingDir = stagingDir,
                gson = gson
            )

            // Refresh live repositories so UI reflects restored state immediately
            ThemePreferencesRepository.getInstance(appContext).reloadFromPreferences()
            runCatching {
                com.example.data.ai.AiKeyVaultRepository.getInstance(appContext).reloadFromPreferences()
            }

            val finalSummary = BackupSummary(
                labNotesCount = restoredRoomCounts.labNotes,
                sdsPdfsCount = maxOf(restoredRoomCounts.sdsEntities, restoredSdsCount),
                savedCalculationsCount = restoredRoomCounts.calcTapes,
                chemicalMaterialsCount = restoredRoomCounts.materials,
                scientificPapersCount = restoredRoomCounts.papers,
                workflowsCount = restoredRoomCounts.workflows,
                tasksCount = restoredRoomCounts.tasks,
                timersCount = restoredRoomCounts.timers,
                preferencesCount = restoredPrefsCount,
                mediaFilesCount = restoredMediaCount,
                webViewEntriesCount = restoredWebViewCount
            )

            val tlcRestoreNote = if (
                tlcRestoreResult.presentInBackup &&
                (tlcRestoreResult.profilesRestored > 0 || tlcRestoreResult.platesRestored > 0)
            ) {
                ", and ${tlcRestoreResult.profilesRestored} TLC profiles"
            } else {
                ""
            }

            onStatusChange(
                BackupRestoreStatus.Success(
                    isRestore = true,
                    summary = finalSummary,
                    message = "Backup restored successfully! Merged ${finalSummary.labNotesCount} Lab Notes, ${finalSummary.sdsPdfsCount} SDS PDFs, ${finalSummary.savedCalculationsCount} calculations, ${finalSummary.preferencesCount} preference settings$tlcRestoreNote."
                )
            )
        } catch (e: Exception) {
            onStatusChange(
                BackupRestoreStatus.Error(
                    "Restore failed: ${e.localizedMessage ?: "Invalid or corrupted backup archive."}"
                )
            )
        } finally {
            runCatching { stagingDir.deleteRecursively() }
        }
    }

    // =========================================================================
    // Room Export & Restore Helpers
    // =========================================================================

    private suspend fun buildRoomDatabaseExport(): RoomDatabaseExportDto {
        val db = DatabaseProvider.getDatabase(appContext)

        val labNotes = runCatching {
            db.labNoteDao().getAllNotes().first().map { LabNoteBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val calcTapes = runCatching {
            db.calcTapeDao().getAllTapes().first().map { CalcTapeBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val materials = runCatching {
            db.chemicalMaterialDao().getAllMaterials().first().map { ChemicalMaterialBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val offlineSds = runCatching {
            db.sdsDao().getAllOfflineSds().first().map { OfflineSdsBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val labTasks = runCatching {
            db.labTaskDao().getAllTasks().first().map { LabTaskBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val mindMapWorkflows = runCatching {
            db.mindMapWorkflowDao().getAllWorkflows().first().map { MindMapWorkflowBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val workflowProjects = runCatching {
            db.workflowDao().getAllProjects().first().map { WorkflowProjectBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val workflowStages = runCatching {
            db.workflowStageDao().getAllStages().first().map { WorkflowStageBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val timers = runCatching {
            db.timerDao().getAllTimers().first().map { TimerBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val luxMeasurements = runCatching {
            db.luxMeasurementDao().getAllMeasurements().first().map { LuxMeasurementBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val voiceLogs = runCatching {
            db.voicePairLogDao().getAllLogs().first().map { VoicePairLogBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val colorMeasurements = runCatching {
            db.colorMeasurementDao().getAllMeasurements().first().map { ColorMeasurementBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val folders = runCatching {
            db.referenceDao().getAllFolders().first().map { FolderBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val papers = runCatching {
            db.referenceDao().getAllPapers().first().map { PaperBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val scientificRefs = runCatching {
            db.scientificReferenceDao().getAllReferences().first().map { ScientificReferenceBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val phRefs = runCatching {
            db.phCalibrationDao().getAllCalibrationPoints().first().map { PhReferenceBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        val safetyInfo = runCatching {
            db.chemicalSafetyDao().getAllChemicals().first().map { ChemicalSafetyBackupDto.fromEntity(it) }
        }.getOrDefault(emptyList())

        return RoomDatabaseExportDto(
            roomSchemaVersion = 26,
            labNotes = labNotes,
            calcTapes = calcTapes,
            chemicalMaterials = materials,
            offlineSds = offlineSds,
            labTasks = labTasks,
            mindMapWorkflows = mindMapWorkflows,
            workflowProjects = workflowProjects,
            workflowStages = workflowStages,
            timers = timers,
            luxMeasurements = luxMeasurements,
            voicePairLogs = voiceLogs,
            colorMeasurements = colorMeasurements,
            folders = folders,
            papers = papers,
            scientificReferences = scientificRefs,
            phReferences = phRefs,
            chemicalSafetyInfo = safetyInfo
        )
    }

    private fun checkpointAndCopyRawSqliteDatabase(zos: ZipOutputStream) {
        try {
            val db = DatabaseProvider.getDatabase(appContext)
            val sqliteDb = db.openHelper.writableDatabase
            sqliteDb.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
            val dbFile = appContext.getDatabasePath("lab_calc_database")
            if (dbFile.exists() && dbFile.isFile) {
                writeFileZipEntry(zos, "databases/lab_calc_database.sqlite", dbFile)
            }
        } catch (_: Exception) {
            // JSON export in databases/room_export.json is primary
        }
    }

    private data class RestoredRoomCounts(
        val labNotes: Int = 0,
        val calcTapes: Int = 0,
        val materials: Int = 0,
        val sdsEntities: Int = 0,
        val papers: Int = 0,
        val workflows: Int = 0,
        val tasks: Int = 0,
        val timers: Int = 0
    )

    private suspend fun restoreRoomDatabase(
        dto: RoomDatabaseExportDto?,
        oldFilesDir: String?
    ): RestoredRoomCounts {
        if (dto == null) return RestoredRoomCounts()
        val db = DatabaseProvider.getDatabase(appContext)
        val currentFilesDir = appContext.filesDir

        var notesCount = 0
        dto.labNotes?.forEach { item ->
            runCatching {
                db.labNoteDao().insertNote(item.toEntity(oldFilesDir, currentFilesDir))
                notesCount++
            }
        }

        var tapesCount = 0
        dto.calcTapes?.forEach { item ->
            runCatching {
                db.calcTapeDao().insertTape(item.toEntity())
                tapesCount++
            }
        }

        var materialsCount = 0
        dto.chemicalMaterials?.forEach { item ->
            runCatching {
                db.chemicalMaterialDao().insertMaterial(item.toEntity())
                materialsCount++
            }
        }

        var sdsCount = 0
        dto.offlineSds?.forEach { item ->
            runCatching {
                db.sdsDao().insertSds(item.toEntity(oldFilesDir, currentFilesDir))
                sdsCount++
            }
        }

        var tasksCount = 0
        dto.labTasks?.forEach { item ->
            runCatching {
                db.labTaskDao().insertTask(item.toEntity())
                tasksCount++
            }
        }

        var workflowsCount = 0
        dto.mindMapWorkflows?.forEach { item ->
            runCatching {
                db.mindMapWorkflowDao().saveWorkflow(item.toEntity())
                workflowsCount++
            }
        }
        dto.workflowProjects?.forEach { item ->
            runCatching {
                item.toEntity()?.let {
                    db.workflowDao().insertOrUpdateProject(it)
                    workflowsCount++
                }
            }
        }
        dto.workflowStages?.takeIf { it.isNotEmpty() }?.let { stages ->
            runCatching {
                db.workflowStageDao().insertStages(stages.map { it.toEntity() })
            }
        }

        var timersCount = 0
        dto.timers?.forEach { item ->
            runCatching {
                db.timerDao().insertTimer(item.toEntity())
                timersCount++
            }
        }

        dto.luxMeasurements?.forEach { item ->
            runCatching { db.luxMeasurementDao().insert(item.toEntity()) }
        }

        dto.voicePairLogs?.forEach { item ->
            runCatching { db.voicePairLogDao().insert(item.toEntity(oldFilesDir, currentFilesDir)) }
        }

        dto.colorMeasurements?.forEach { item ->
            runCatching { db.colorMeasurementDao().insert(item.toEntity(oldFilesDir, currentFilesDir)) }
        }

        dto.folders?.forEach { item ->
            runCatching { db.referenceDao().insertFolder(item.toEntity()) }
        }

        var papersCount = 0
        dto.papers?.forEach { item ->
            runCatching {
                db.referenceDao().insertPaper(item.toEntity(oldFilesDir, currentFilesDir))
                papersCount++
            }
        }

        dto.scientificReferences?.forEach { item ->
            runCatching {
                db.scientificReferenceDao().insertReference(item.toEntity(oldFilesDir, currentFilesDir))
                papersCount++
            }
        }

        dto.phReferences?.mapNotNull { it.toEntity() }?.takeIf { it.isNotEmpty() }?.let { refs ->
            runCatching { db.phCalibrationDao().insertCalibration(refs) }
        }

        dto.chemicalSafetyInfo?.map { it.toEntity() }?.takeIf { it.isNotEmpty() }?.let { infos ->
            runCatching { db.chemicalSafetyDao().insertAll(infos) }
        }

        return RestoredRoomCounts(
            labNotes = notesCount,
            calcTapes = tapesCount,
            materials = materialsCount,
            sdsEntities = sdsCount,
            papers = papersCount,
            workflows = workflowsCount,
            tasks = tasksCount,
            timers = timersCount
        )
    }

    // =========================================================================
    // Preferences & DataStore Export / Restore Helpers
    // =========================================================================

    private suspend fun buildPreferencesExport(includeApiKeys: Boolean): AppPreferencesExportDto {
        val sharedPrefsMap = mutableMapOf<String, Map<String, PreferenceEntryDto>>()

        val sharedPrefsDir = File(appContext.applicationInfo.dataDir, "shared_prefs")
        val discoveredNames = buildSet {
            addAll(KNOWN_SHARED_PREFS_NAMES)
            sharedPrefsDir.listFiles()
                ?.filter { it.isFile && it.extension.equals("xml", ignoreCase = true) }
                ?.forEach { file ->
                    val name = file.nameWithoutExtension
                    if (!name.startsWith("com.google.firebase.appcheck") &&
                        !name.startsWith("WebViewChromiumPrefs")
                    ) {
                        add(name)
                    }
                }
        }

        for (prefName in discoveredNames) {
            val sp = appContext.getSharedPreferences(prefName, Context.MODE_PRIVATE)
            val allEntries = sp.all
            if (allEntries.isEmpty()) continue

            val serializedEntries = mutableMapOf<String, PreferenceEntryDto>()
            for ((key, rawValue) in allEntries) {
                if (rawValue == null) continue
                // Filter out AI API Keys unless user explicitly opted in
                if (!includeApiKeys && prefName == "labcalc_ai_vault" && key.startsWith("vault_key_")) {
                    continue
                }
                toPreferenceEntryDto(rawValue)?.let { serializedEntries[key] = it }
            }
            if (serializedEntries.isNotEmpty()) {
                sharedPrefsMap[prefName] = serializedEntries
            }
        }

        val dataStoreMap = mutableMapOf<String, Map<String, PreferenceEntryDto>>()
        exportDataStore("favorites", appContext.dataStore)?.let { dataStoreMap["favorites"] = it }
        exportDataStore("stopwatch_prefs", appContext.stopwatchDataStore)?.let { dataStoreMap["stopwatch_prefs"] = it }
        exportDataStore("colorimeter_preferences", appContext.colorimeterDataStore)?.let { dataStoreMap["colorimeter_preferences"] = it }
        exportDataStore("theme_preferences", appContext.themeDataStore)?.let { dataStoreMap["theme_preferences"] = it }

        return AppPreferencesExportDto(
            sharedPreferences = sharedPrefsMap,
            dataStorePreferences = dataStoreMap
        )
    }

    private suspend fun exportDataStore(
        name: String,
        store: DataStore<Preferences>
    ): Map<String, PreferenceEntryDto>? {
        return runCatching {
            val prefs = store.data.first()
            val map = mutableMapOf<String, PreferenceEntryDto>()
            for ((key, value) in prefs.asMap()) {
                toPreferenceEntryDto(value)?.let { map[key.name] = it }
            }
            map.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun toPreferenceEntryDto(rawValue: Any): PreferenceEntryDto? {
        return when (rawValue) {
            is String -> PreferenceEntryDto("string", rawValue)
            is Boolean -> PreferenceEntryDto("boolean", rawValue)
            is Int -> PreferenceEntryDto("int", rawValue)
            is Long -> PreferenceEntryDto("long", rawValue)
            is Float -> PreferenceEntryDto("float", rawValue)
            is Double -> PreferenceEntryDto("double", rawValue)
            is Set<*> -> PreferenceEntryDto("string_set", rawValue.filterIsInstance<String>())
            else -> null
        }
    }

    private suspend fun restorePreferences(dto: AppPreferencesExportDto?): Int {
        if (dto == null) return 0
        var count = 0

        dto.sharedPreferences?.forEach { (prefName, entries) ->
            if (prefName.startsWith("com.google.firebase.appcheck")) return@forEach
            val sp = appContext.getSharedPreferences(prefName, Context.MODE_PRIVATE)
            val editor = sp.edit()
            entries.forEach { (key, entryDto) ->
                if (applyEntryToSharedPreferences(editor, key, entryDto)) {
                    count++
                }
            }
            editor.apply()
        }

        dto.dataStorePreferences?.forEach { (storeName, entries) ->
            val targetStore: DataStore<Preferences>? = when (storeName) {
                "favorites" -> appContext.dataStore
                "stopwatch_prefs" -> appContext.stopwatchDataStore
                "colorimeter_preferences" -> appContext.colorimeterDataStore
                "theme_preferences" -> appContext.themeDataStore
                else -> null
            }
            if (targetStore != null) {
                runCatching {
                    targetStore.edit { mutablePrefs ->
                        entries.forEach { (key, entryDto) ->
                            if (applyEntryToDataStore(mutablePrefs, key, entryDto)) {
                                count++
                            }
                        }
                    }
                }
            }
        }

        return count
    }

    private fun applyEntryToSharedPreferences(
        editor: SharedPreferences.Editor,
        key: String,
        entry: PreferenceEntryDto
    ): Boolean {
        val v = entry.value ?: return false
        return try {
            when (entry.type) {
                "string" -> editor.putString(key, v.toString())
                "boolean" -> editor.putBoolean(key, v as? Boolean ?: v.toString().toBoolean())
                "int" -> editor.putInt(key, (v as? Number)?.toInt() ?: v.toString().toDouble().toInt())
                "long" -> editor.putLong(key, (v as? Number)?.toLong() ?: v.toString().toDouble().toLong())
                "float" -> editor.putFloat(key, (v as? Number)?.toFloat() ?: v.toString().toFloat())
                "double" -> editor.putString(key, v.toString())
                "string_set" -> {
                    val list = (v as? Collection<*>)?.mapNotNull { it?.toString() }?.toSet() ?: emptySet()
                    editor.putStringSet(key, list)
                }
                else -> return false
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun applyEntryToDataStore(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        key: String,
        entry: PreferenceEntryDto
    ): Boolean {
        val v = entry.value ?: return false
        return try {
            when (entry.type) {
                "string" -> prefs[stringPreferencesKey(key)] = v.toString()
                "boolean" -> prefs[booleanPreferencesKey(key)] = v as? Boolean ?: v.toString().toBoolean()
                "int" -> prefs[intPreferencesKey(key)] = (v as? Number)?.toInt() ?: v.toString().toDouble().toInt()
                "long" -> prefs[longPreferencesKey(key)] = (v as? Number)?.toLong() ?: v.toString().toDouble().toLong()
                "float" -> prefs[floatPreferencesKey(key)] = (v as? Number)?.toFloat() ?: v.toString().toFloat()
                "double" -> prefs[doublePreferencesKey(key)] = (v as? Number)?.toDouble() ?: v.toString().toDouble()
                "string_set" -> {
                    val set = (v as? Collection<*>)?.mapNotNull { it?.toString() }?.toSet() ?: emptySet()
                    prefs[stringSetPreferencesKey(key)] = set
                }
                else -> return false
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    // =========================================================================
    // WebView Storage (IndexedDB LabCalc_Database & LabCalc_Reference_Center_DB)
    // =========================================================================

    private fun collectWebViewStorageFiles(): List<File> {
        val dataDir = File(appContext.applicationInfo.dataDir)
        val candidateDirs = listOf(
            File(dataDir, "app_webview/Default/IndexedDB"),
            File(dataDir, "app_webview/Default/Local Storage"),
            File(dataDir, "app_webview/IndexedDB"),
            File(dataDir, "app_webview/Local Storage")
        )
        val result = mutableListOf<File>()
        candidateDirs.forEach { dir ->
            if (dir.exists() && dir.isDirectory) {
                dir.walkTopDown()
                    .filter { it.isFile && !it.name.endsWith(".lock", ignoreCase = true) }
                    .forEach { result.add(it) }
            }
        }
        return result.distinctBy { it.absolutePath }
    }

    private fun buildWebViewStorageExport(
        roomExport: RoomDatabaseExportDto,
        rawFiles: List<File>
    ): WebViewStorageExportDto {
        val dataDir = File(appContext.applicationInfo.dataDir)
        val relPaths = rawFiles.map {
            it.absolutePath.removePrefix(dataDir.absolutePath).trimStart(File.separatorChar).replace('\\', '/')
        }
        val themeMode = ThemePreferencesRepository.getInstance(appContext).themeMode.value.storageKey.lowercase()
        return WebViewStorageExportDto(
            databases = listOf("LabCalc_Database", "LabCalc_Reference_Center_DB"),
            smartLabTapeSessions = roomExport.calcTapes,
            referencePapers = roomExport.papers,
            referenceFolders = roomExport.folders,
            localStorageSnapshot = mapOf(
                "labcalc_theme_mode" to themeMode
            ),
            archivedRawWebViewPaths = relPaths
        )
    }

    private suspend fun restoreWebViewStorage(
        webViewJsonFile: File,
        webViewRawDir: File,
        oldFilesDir: String?
    ): Int {
        var restoredCount = 0
        val dataDir = File(appContext.applicationInfo.dataDir)

        if (webViewRawDir.exists() && webViewRawDir.isDirectory) {
            val canonicalDataDir = dataDir.canonicalPath
            webViewRawDir.walkTopDown().filter { it.isFile }.forEach { srcFile ->
                runCatching {
                    val relPath = srcFile.absolutePath
                        .removePrefix(webViewRawDir.absolutePath)
                        .trimStart(File.separatorChar)
                    val destFile = File(dataDir, relPath)
                    if (destFile.canonicalPath.startsWith(canonicalDataDir)) {
                        destFile.parentFile?.mkdirs()
                        srcFile.copyTo(destFile, overwrite = true)
                        restoredCount++
                    }
                }
            }
        }

        if (webViewJsonFile.exists()) {
            runCatching {
                val dto = gson.fromJson(
                    webViewJsonFile.readText(Charsets.UTF_8),
                    WebViewStorageExportDto::class.java
                )
                val db = DatabaseProvider.getDatabase(appContext)
                dto?.smartLabTapeSessions?.forEach { tapeDto ->
                    db.calcTapeDao().insertTape(tapeDto.toEntity())
                    restoredCount++
                }
                dto?.referenceFolders?.forEach { folderDto ->
                    db.referenceDao().insertFolder(folderDto.toEntity())
                }
                dto?.referencePapers?.forEach { paperDto ->
                    db.referenceDao().insertPaper(paperDto.toEntity(oldFilesDir, appContext.filesDir))
                    restoredCount++
                }
            }
        }

        return restoredCount
    }

    // =========================================================================
    // Internal Storage Files (SDS PDFs & Notebook Media / Logs)
    // =========================================================================

    private fun collectSdsPdfFiles(): List<File> {
        val sdsDirs = listOf(
            File(appContext.filesDir, "sds_pdfs"),
            File(appContext.filesDir, "sds_documents")
        )
        val filesByName = linkedMapOf<String, File>()
        for (dir in sdsDirs) {
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()
                    ?.filter { it.isFile && it.extension.equals("pdf", ignoreCase = true) }
                    ?.forEach { file ->
                        filesByName.putIfAbsent(file.name, file)
                    }
            }
        }
        return filesByName.values.toList()
    }

    private fun collectNotebookAndMediaFiles(): List<File> {
        val root = appContext.filesDir
        if (!root.exists()) return emptyList()

        return root.walkTopDown()
            .onEnter { dir ->
                // Skip DataStore internal folder and SDS folders (handled in files/sds_pdfs/)
                dir.name != "datastore" &&
                    dir.name != "sds_pdfs" &&
                    dir.name != "sds_documents" &&
                    !dir.name.startsWith("profileInstalled")
            }
            .filter { file ->
                file.isFile &&
                    file.name != "profileInstalled" &&
                    !file.name.endsWith(".preferences_pb") &&
                    !file.name.endsWith(".lock")
            }
            .toList()
    }

    private fun restoreSdsPdfFiles(stagedSdsDir: File): Int {
        if (!stagedSdsDir.exists() || !stagedSdsDir.isDirectory) return 0
        val targetSdsPdfsDir = File(appContext.filesDir, "sds_pdfs").apply { mkdirs() }
        val targetSdsDocsDir = File(appContext.filesDir, "sds_documents").apply { mkdirs() }
        var count = 0
        stagedSdsDir.listFiles()?.filter { it.isFile }?.forEach { pdf ->
            runCatching {
                pdf.copyTo(File(targetSdsPdfsDir, pdf.name), overwrite = true)
                pdf.copyTo(File(targetSdsDocsDir, pdf.name), overwrite = true)
                count++
            }
        }
        return count
    }

    private fun restoreNotebookMediaFiles(stagedMediaDir: File): Int {
        if (!stagedMediaDir.exists() || !stagedMediaDir.isDirectory) return 0
        val targetRoot = appContext.filesDir
        val canonicalTargetRoot = targetRoot.canonicalPath
        var count = 0
        stagedMediaDir.walkTopDown().filter { it.isFile }.forEach { srcFile ->
            runCatching {
                val relPath = srcFile.absolutePath
                    .removePrefix(stagedMediaDir.absolutePath)
                    .trimStart(File.separatorChar)
                val destFile = File(targetRoot, relPath)
                if (destFile.canonicalPath.startsWith(canonicalTargetRoot)) {
                    destFile.parentFile?.mkdirs()
                    srcFile.copyTo(destFile, overwrite = true)
                    count++
                }
            }
        }
        return count
    }

    // =========================================================================
    // ZIP Stream Utilities
    // =========================================================================

    private fun writeJsonZipEntry(zos: ZipOutputStream, entryPath: String, jsonContent: String) {
        val entry = ZipEntry(entryPath)
        zos.putNextEntry(entry)
        zos.write(jsonContent.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun writeFileZipEntry(zos: ZipOutputStream, entryPath: String, file: File) {
        if (!file.exists() || !file.isFile) return
        val entry = ZipEntry(entryPath)
        zos.putNextEntry(entry)
        FileInputStream(file).use { fis ->
            fis.copyTo(zos)
        }
        zos.closeEntry()
    }

    companion object {
        const val CURRENT_BACKUP_SCHEMA_VERSION = 1

        private val KNOWN_SHARED_PREFS_NAMES = listOf(
            ThemePreferencesRepository.SHARED_PREFS_NAME,
            TargetPhAdjusterViewModel.PREFS_NAME,
            "labcalc_ai_vault",
            "lab_calc_sheets_prefs",
            "calibration_sessions_prefs",
            "ph_strip_profiles_prefs",
            "tlc_profiles_prefs",
            "stoichiometry_prefs",
            "lab_multi_timer_prefs",
            "lab_flow_prefs",
            "cipher_lab_prefs",
            "labcalc_wellness",
            "camera_colorimeter_calibration",
            "delta_e_measurements_pref",
            "labcalc_beaker_prefs"
        )

        fun generateDefaultBackupFileName(): String {
            val sdf = SimpleDateFormat("yyyyMMdd", Locale.US)
            return "LabCalcPro_Backup_${sdf.format(Date())}.zip"
        }
    }
}
