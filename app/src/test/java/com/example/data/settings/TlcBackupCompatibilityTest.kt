package com.example.data.settings

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.DatabaseProvider
import com.example.ui.calculators.tlc.TlcImageStorage
import com.example.ui.calculators.tlc.TlcLane
import com.example.ui.calculators.tlc.TlcPlateEntry
import com.example.ui.calculators.tlc.TlcReactionProfile
import com.example.ui.calculators.tlc.TlcRepository
import com.example.ui.calculators.tlc.TlcSpot
import com.example.ui.calculators.tlc.TlcSpotRole
import com.example.ui.calculators.tlc.TlcStationaryPhase
import com.google.gson.GsonBuilder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class TlcBackupCompatibilityTest {

    private val gson = GsonBuilder().serializeNulls().setPrettyPrinting().create()

    @Test
    fun backupAndRestore_exportsTlcNamespaceAndRemapsImagePathsOnRestore() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = DatabaseProvider.getDatabase(context)
        val dao = db.tlcDao()
        val manager = BackupRestoreManager(context)

        // Seed TLC image + profile + plate + spots
        val imagesDir = TlcImageStorage.getTlcImagesDir(context)
        val plateId = "plate-backup-001"
        val profileId = "profile-backup-001"
        val spotSmId = "spot-sm-001"
        val spotProdId = "spot-prod-001"
        val plateImageFile = File(imagesDir, "tlc_plate_backup_test.jpg").apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3))
        }

        val profile = TlcReactionProfile(
            id = profileId,
            reactionName = "Suzuki Coupling #14",
            solventSystem = "Hexanes : EtOAc (4:1)",
            stationaryPhase = TlcStationaryPhase.NORMAL_PHASE_SILICA,
            notes = "Pd(dppf)Cl2 2 mol%"
        )
        val plate = TlcPlateEntry(
            id = plateId,
            profileId = profileId,
            timestamp = 1_700_000_000_000L,
            timeLabel = "t = 2 h",
            imagePath = plateImageFile.absolutePath,
            baselineY = 0.86f,
            solventFrontY = 0.14f,
            notes = "Clean conversion",
            estimatedProgressPercent = 82,
            progressStatus = "82% (Nearly Complete)"
        )
        val spots = listOf(
            TlcSpot(
                id = spotSmId,
                plateId = plateId,
                x = 0.30f,
                y = 0.65f,
                radius = 0.045f,
                name = "Aryl Bromide",
                role = TlcSpotRole.STARTING_MATERIAL,
                lane = TlcLane.REACTANT_REF,
                rfValue = 0.29f,
                relativeIntensity = 0.21f
            ),
            TlcSpot(
                id = spotProdId,
                plateId = plateId,
                x = 0.62f,
                y = 0.42f,
                radius = 0.05f,
                name = "Biaryl Product",
                role = TlcSpotRole.PRODUCT,
                lane = TlcLane.REACTION_MIX,
                rfValue = 0.61f,
                relativeIntensity = 0.88f
            )
        )

        dao.upsertProfile(profile)
        dao.upsertPlate(plate)
        dao.upsertSpots(spots)
        TlcRepository(context, dao).syncToJsonPrefs()

        // Export archive
        val zipFile = File(context.cacheDir, "tlc_full_backup_test.zip")
        var exportStatus: BackupRestoreStatus = BackupRestoreStatus.Idle
        manager.exportBackupToUri(
            destinationUri = Uri.fromFile(zipFile),
            includeApiKeys = false,
            onStatusChange = { exportStatus = it }
        )

        assertTrue("Expected export Success but got $exportStatus", exportStatus is BackupRestoreStatus.Success)

        ZipFile(zipFile).use { zf ->
            // Existing core entries remain untouched
            assertNotNull(zf.getEntry("manifest.json"))
            assertNotNull(zf.getEntry("databases/room_export.json"))
            assertNotNull(zf.getEntry("preferences/app_preferences.json"))

            // Additive TLC entries exist
            val tlcJsonEntry = zf.getEntry("tlc_analyzer/tlc_data.json")
            assertNotNull("Expected tlc_analyzer/tlc_data.json in ZIP", tlcJsonEntry)
            assertNotNull(
                "Expected plate image in tlc_analyzer/images/",
                zf.getEntry("tlc_analyzer/images/tlc_plate_backup_test.jpg")
            )

            val tlcJsonText = zf.getInputStream(tlcJsonEntry).bufferedReader().readText()
            val dto = gson.fromJson(tlcJsonText, TlcArchiveExportDto::class.java)
            assertEquals(1, dto.schemaVersion)
            val exportedPlate = dto.plates?.firstOrNull { it.id == plateId }
            assertNotNull(exportedPlate)
            assertEquals("tlc_plate_backup_test.jpg", exportedPlate?.imageFileName)
            assertFalse(
                "tlc_data.json must store relative imageFileName, not raw device path",
                tlcJsonText.contains(context.filesDir.absolutePath)
            )
        }

        // Wipe local TLC DB, prefs, and image
        dao.deleteSpotsByPlateId(plateId)
        dao.deletePlateById(plateId)
        dao.deleteProfileById(profileId)
        plateImageFile.delete()
        context.getSharedPreferences(TlcRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()

        assertNull(dao.getProfileById(profileId))
        assertNull(dao.getPlateById(plateId))
        assertTrue(dao.getSpotsForPlateOnce(plateId).isEmpty())
        assertFalse(plateImageFile.exists())

        // Restore archive
        var restoreStatus: BackupRestoreStatus = BackupRestoreStatus.Idle
        manager.restoreBackupFromUri(
            sourceUri = Uri.fromFile(zipFile),
            onStatusChange = { restoreStatus = it }
        )

        assertTrue("Expected restore Success but got $restoreStatus", restoreStatus is BackupRestoreStatus.Success)
        assertTrue("Expected restored image file to exist", plateImageFile.exists())

        val restoredProfile = dao.getProfileById(profileId)
        assertNotNull(restoredProfile)
        assertEquals("Suzuki Coupling #14", restoredProfile?.reactionName)
        assertEquals(TlcStationaryPhase.NORMAL_PHASE_SILICA, restoredProfile?.stationaryPhase)

        val restoredPlate = dao.getPlateById(plateId)
        assertNotNull(restoredPlate)
        assertEquals(plateImageFile.absolutePath, restoredPlate?.imagePath)
        assertEquals(82, restoredPlate?.estimatedProgressPercent)

        val restoredSpots = dao.getSpotsForPlateOnce(plateId)
        assertEquals(2, restoredSpots.size)
        assertEquals("Biaryl Product", restoredSpots.first { it.id == spotProdId }.name)

        // Verify JSON prefs mirror also received the remapped path
        val prefsJson = context.getSharedPreferences(TlcRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(TlcRepository.KEY_SAVED_TLC_JSON, "") ?: ""
        val prefsPlates = JSONObject(prefsJson).getJSONArray("plates")
        val mirroredPlate = (0 until prefsPlates.length())
            .map { prefsPlates.getJSONObject(it) }
            .firstOrNull { it.optString("id") == plateId }
        assertNotNull(mirroredPlate)
        assertEquals(plateImageFile.absolutePath, mirroredPlate?.getString("imagePath"))
    }

    @Test
    fun restoreBackup_crossDeviceTlcArchive_remapsOldDevicePathToCurrentTlcImagesDir() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = DatabaseProvider.getDatabase(context)
        val dao = db.tlcDao()
        val manager = BackupRestoreManager(context)

        val zipFile = File(context.cacheDir, "tlc_cross_device_backup.zip")
        val manifest = BackupManifest(
            backupSchemaVersion = 1,
            deviceFilesDirPath = "/data/user/0/com.other.device/files"
        )
        val tlcArchive = TlcArchiveExportDto(
            schemaVersion = 1,
            profiles = listOf(
                TlcReactionProfileBackupDto(
                    id = "remote-prof-1",
                    reactionName = "Aldol Condensation",
                    solventSystem = "DCM : MeOH (95:5)",
                    stationaryPhase = "REVERSE_PHASE_C18"
                )
            ),
            plates = listOf(
                TlcPlateEntryBackupDto(
                    id = "remote-plate-1",
                    profileId = "remote-prof-1",
                    timeLabel = "30 min",
                    imageFileName = "tlc_remote_snapshot.jpg",
                    baselineY = 0.88f,
                    solventFrontY = 0.12f,
                    estimatedProgressPercent = 55,
                    progressStatus = "55% (In Progress)"
                )
            ),
            spots = listOf(
                TlcSpotBackupDto(
                    id = "remote-spot-1",
                    plateId = "remote-plate-1",
                    x = 0.5f,
                    y = 0.4f,
                    name = "Enone",
                    role = "PRODUCT",
                    lane = "REACTION_MIX",
                    rfValue = 0.63f,
                    relativeIntensity = 0.72f
                )
            )
        )
        val prefsExport = AppPreferencesExportDto(
            sharedPreferences = mapOf(
                TlcRepository.PREFS_NAME to mapOf(
                    TlcRepository.KEY_SAVED_TLC_JSON to PreferenceEntryDto(
                        type = "string",
                        value = """{"profiles":[],"plates":[{"id":"remote-plate-1","imagePath":"/data/user/0/com.other.device/files/tlc_images/tlc_remote_snapshot.jpg"}],"spots":[]}"""
                    )
                )
            )
        )

        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(gson.toJson(manifest).toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("databases/room_export.json"))
            zos.write(gson.toJson(RoomDatabaseExportDto()).toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("preferences/app_preferences.json"))
            zos.write(gson.toJson(prefsExport).toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("tlc_analyzer/tlc_data.json"))
            zos.write(gson.toJson(tlcArchive).toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("tlc_analyzer/images/tlc_remote_snapshot.jpg"))
            zos.write(byteArrayOf(9, 8, 7, 6))
            zos.closeEntry()
        }

        var status: BackupRestoreStatus = BackupRestoreStatus.Idle
        manager.restoreBackupFromUri(Uri.fromFile(zipFile)) { status = it }

        assertTrue("Expected Success but got $status", status is BackupRestoreStatus.Success)
        val expectedLocalFile = File(TlcImageStorage.getTlcImagesDir(context), "tlc_remote_snapshot.jpg")
        assertTrue(expectedLocalFile.exists())

        val restoredPlate = dao.getPlateById("remote-plate-1")
        assertNotNull(restoredPlate)
        assertEquals(expectedLocalFile.absolutePath, restoredPlate?.imagePath)

        val prefsJson = context.getSharedPreferences(TlcRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(TlcRepository.KEY_SAVED_TLC_JSON, "") ?: ""
        val prefsPlates = JSONObject(prefsJson).getJSONArray("plates")
        val mirroredPlate = (0 until prefsPlates.length())
            .map { prefsPlates.getJSONObject(it) }
            .firstOrNull { it.optString("id") == "remote-plate-1" }
        assertNotNull(mirroredPlate)
        assertEquals(expectedLocalFile.absolutePath, mirroredPlate?.getString("imagePath"))
        assertFalse(prefsJson.contains("com.other.device"))
    }

    @Test
    fun restoreBackup_legacyZipWithoutTlcNamespace_succeedsCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = BackupRestoreManager(context)
        val legacyZip = File(context.cacheDir, "legacy_backup_no_tlc.zip")

        val manifest = BackupManifest(backupSchemaVersion = 1)
        val roomDto = RoomDatabaseExportDto(
            labNotes = listOf(LabNoteBackupDto(id = 901, title = "Legacy Note"))
        )

        ZipOutputStream(FileOutputStream(legacyZip)).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(gson.toJson(manifest).toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("databases/room_export.json"))
            zos.write(gson.toJson(roomDto).toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("preferences/app_preferences.json"))
            zos.write(gson.toJson(AppPreferencesExportDto()).toByteArray())
            zos.closeEntry()
        }

        var status: BackupRestoreStatus = BackupRestoreStatus.Idle
        manager.restoreBackupFromUri(Uri.fromFile(legacyZip)) { status = it }

        assertTrue("Legacy backup without TLC namespace should succeed cleanly, got $status", status is BackupRestoreStatus.Success)
    }

    @Test
    fun restoreBackup_zipSlipEntryInArchive_isRejectedSafely() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = BackupRestoreManager(context)
        val maliciousZip = File(context.cacheDir, "zip_slip_test.zip")
        val escapedFile = File(context.cacheDir.parentFile, "zip_slip_escaped.txt").apply {
            if (exists()) delete()
        }

        ZipOutputStream(FileOutputStream(maliciousZip)).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(gson.toJson(BackupManifest()).toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("tlc_analyzer/images/../../zip_slip_escaped.txt"))
            zos.write("malicious".toByteArray())
            zos.closeEntry()
        }

        var status: BackupRestoreStatus = BackupRestoreStatus.Idle
        manager.restoreBackupFromUri(Uri.fromFile(maliciousZip)) { status = it }

        assertTrue("Zip-Slip archive must fail cleanly with Error, got $status", status is BackupRestoreStatus.Error)
        assertFalse("Escaped file must not be written outside staging directory", escapedFile.exists())
        assertNull(TlcBackupArchiveHelper.sanitizeSafeFileName("../evil.jpg"))
        assertNull(TlcBackupArchiveHelper.sanitizeSafeFileName("sub/dir.jpg"))
    }
}
