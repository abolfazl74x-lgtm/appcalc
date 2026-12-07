package com.example.data.settings

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiKeyVaultRepository
import com.example.data.ai.AiProviderId
import com.example.data.db.BlockType
import com.example.data.db.DatabaseProvider
import com.example.data.db.LabNote
import com.example.data.db.NoteBlock
import com.example.ui.calculators.phadjuster.TargetPhAdjusterViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
class BackupRestoreAndThemeTest {

    @Test
    fun themePreferencesRepository_persistsAndSwitchesThemeModePaletteAndTextureImmediately() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ThemePreferencesRepository.getInstance(context)

        repo.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, repo.themeMode.value)

        repo.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, repo.themeMode.value)

        repo.setThemeMode(ThemeMode.SYSTEM)
        assertEquals(ThemeMode.SYSTEM, repo.themeMode.value)

        for (palette in AppScientificPalette.entries) {
            repo.setScientificPalette(palette)
            assertEquals(palette, repo.selectedPalette.value)
        }

        repo.setEnableSurfaceTexture(false)
        assertFalse(repo.enableSurfaceTexture.value)

        repo.setEnableSurfaceTexture(true)
        assertTrue(repo.enableSurfaceTexture.value)
    }

    @Test
    fun backupAndRestore_exportsAllLayersAndRestoresCrossDeviceSafely() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = DatabaseProvider.getDatabase(context)
        val themeRepo = ThemePreferencesRepository.getInstance(context)
        themeRepo.setThemeMode(ThemeMode.DARK)
        themeRepo.setScientificPalette(AppScientificPalette.BIOTECHNOLOGY)
        themeRepo.setEnableSurfaceTexture(false)

        // 1. Seed Room LabNote
        val testNote = LabNote(
            title = "HEPES Buffer Synthesis Log",
            blocks = listOf(
                NoteBlock(type = BlockType.TEXT, textContent = "Prepared 500 mL of 50 mM HEPES at pH 7.40")
            ),
            imageUris = listOf("${context.filesDir.absolutePath}/sketch_hepes.png")
        )
        db.labNoteDao().insertNote(testNote)

        // 2. Seed Empirical Stock Calibration in SharedPreferences
        val phPrefs = context.getSharedPreferences(TargetPhAdjusterViewModel.PREFS_NAME, Context.MODE_PRIVATE)
        phPrefs.edit()
            .putBoolean(TargetPhAdjusterViewModel.KEY_HAS_CALIBRATION, true)
            .putString(TargetPhAdjusterViewModel.KEY_CALIBRATED_MOLARITY, "0.942")
            .putString(TargetPhAdjusterViewModel.KEY_PREVIOUS_MOLARITY, "1.000")
            .putString(TargetPhAdjusterViewModel.KEY_CORRECTION_FACTOR, "0.942")
            .commit()

        // 3. Seed AI Key Vault to verify API key filtering when includeApiKeys = false
        val aiVault = AiKeyVaultRepository.getInstance(context)
        aiVault.saveApiKey(AiProviderId.GEMINI, "AIzaSyTestSecretKey12345")

        // 4. Seed an Offline SDS PDF and a notebook media attachment in context.filesDir
        val sdsDir = File(context.filesDir, "sds_pdfs").apply { mkdirs() }
        val samplePdf = File(sdsDir, "Hydrochloric_Acid_SDS.pdf").apply {
            writeText("%PDF-1.4 mock SDS content")
        }
        val sampleMedia = File(context.filesDir, "sketch_hepes.png").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }

        val manager = BackupRestoreManager(context)
        val overview = manager.getLocalDataOverview()
        assertTrue(overview.labNotesCount >= 1)
        assertTrue(overview.sdsPdfsCount >= 1)
        assertTrue(overview.hasEmpiricalStockCalibration)

        // 5. Export Backup to a temporary .zip file (includeApiKeys = false)
        val zipFile = File(context.cacheDir, "test_backup.zip")
        var lastStatus: BackupRestoreStatus = BackupRestoreStatus.Idle
        manager.exportBackupToUri(
            destinationUri = Uri.fromFile(zipFile),
            includeApiKeys = false,
            onStatusChange = { lastStatus = it }
        )

        assertTrue("Expected BackupRestoreStatus.Success but got $lastStatus", lastStatus is BackupRestoreStatus.Success)
        assertTrue(zipFile.exists() && zipFile.length() > 0)

        // Verify zip structure
        ZipFile(zipFile).use { zf ->
            assertNotNull(zf.getEntry("manifest.json"))
            assertNotNull(zf.getEntry("databases/room_export.json"))
            assertNotNull(zf.getEntry("preferences/app_preferences.json"))
            assertNotNull(zf.getEntry("webview/webview_storage.json"))
            assertNotNull(zf.getEntry("files/sds_pdfs/Hydrochloric_Acid_SDS.pdf"))
            assertNotNull(zf.getEntry("files/notebook_media/sketch_hepes.png"))

            val prefsJson = zf.getInputStream(zf.getEntry("preferences/app_preferences.json"))
                .bufferedReader().readText()
            assertFalse("API key should not be exported when includeApiKeys = false", prefsJson.contains("AIzaSyTestSecretKey12345"))
            assertTrue("Empirical calibration should be exported", prefsJson.contains("0.942"))
            assertTrue("Scientific palette should be exported", prefsJson.contains("BIOTECHNOLOGY"))
        }

        // 6. Delete local files, reset theme palette, and clear calibration, then restore from the .zip archive
        samplePdf.delete()
        sampleMedia.delete()
        phPrefs.edit().clear().commit()
        themeRepo.setThemeMode(ThemeMode.LIGHT)
        themeRepo.setScientificPalette(AppScientificPalette.CLASSIC_LABCALC)
        themeRepo.setEnableSurfaceTexture(true)

        var restoreStatus: BackupRestoreStatus = BackupRestoreStatus.Idle
        manager.restoreBackupFromUri(
            sourceUri = Uri.fromFile(zipFile),
            onStatusChange = { restoreStatus = it }
        )

        assertTrue("Expected restore Success but got $restoreStatus", restoreStatus is BackupRestoreStatus.Success)
        assertTrue(samplePdf.exists())
        assertTrue(sampleMedia.exists())
        assertTrue(phPrefs.getBoolean(TargetPhAdjusterViewModel.KEY_HAS_CALIBRATION, false))
        assertEquals("0.942", phPrefs.getString(TargetPhAdjusterViewModel.KEY_CALIBRATED_MOLARITY, null))
        assertEquals(ThemeMode.DARK, themeRepo.themeMode.value)
        assertEquals(AppScientificPalette.BIOTECHNOLOGY, themeRepo.selectedPalette.value)
        assertFalse(themeRepo.enableSurfaceTexture.value)

        val restoredNotes = db.labNoteDao().getAllNotes().first()
        assertTrue(restoredNotes.any { it.title == "HEPES Buffer Synthesis Log" })
    }
}
