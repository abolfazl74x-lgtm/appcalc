package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import com.example.ui.calculators.ruler.DigitalRulerWorkspaceStore
import com.example.ui.calculators.ruler.ParticleDetectionParams
import com.example.ui.calculators.ruler.ParticleRecord
import com.example.ui.calculators.ruler.RulerWorkspaceState
import com.example.ui.calculators.ruler.toDomain
import com.example.ui.calculators.ruler.toSaved
import com.example.ui.components.MeasurementMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DigitalRulerWorkspaceStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        DigitalRulerWorkspaceStore.clearWorkspaceSync(context)
    }

    @After
    fun tearDown() {
        DigitalRulerWorkspaceStore.clearWorkspaceSync(context)
    }

    @Test
    fun testWorkspaceRoundTripPreservesAllStateAndContours() = runBlocking {
        val bmp = Bitmap.createBitmap(120, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.DKGRAY)
        }
        val params = ParticleDetectionParams(
            minRadiusPx = 8f,
            maxRadiusPx = 75f,
            sensitivity = 0.62f,
            separationFactor = 0.42f,
            circularityThreshold = 0.68f,
            solidityThreshold = 0.72f,
            exclusionZones = listOf(RectF(10f, 70f, 90f, 95f)),
            darknessThreshold = 142,
            detectBrightParticles = true,
            excludeEdges = false
        )
        val particles = listOf(
            ParticleRecord(
                id = 1,
                x = 40.5f,
                y = 45.5f,
                radiusPx = 12.5f,
                diameterRealWorld = 12.5f,
                isManual = false,
                areaPx = 490.8f,
                contourPoints = listOf(Offset(30f, 40f), Offset(50f, 40f), Offset(50f, 55f)),
                circularity = 0.88f,
                solidity = 0.94f
            ),
            ParticleRecord(
                id = 2,
                x = 82f,
                y = 33f,
                radiusPx = 15f,
                diameterRealWorld = 15.0f,
                isManual = true,
                areaPx = 706.8f,
                contourPoints = listOf(Offset(70f, 20f), Offset(94f, 20f), Offset(94f, 46f), Offset(70f, 46f)),
                circularity = 0.78f,
                solidity = 0.99f
            )
        )

        val state = RulerWorkspaceState(
            hasActiveImage = true,
            selectedModeName = MeasurementMode.CIRCLE.name,
            imageRotation = 90f,
            customPixelsPerMm = 2.5f,
            selectedUnit = "μm",
            isAxisLocked = true,
            isShiftModifierActive = true,
            showParticleOverlay = true,
            isTuningPanelExpanded = true,
            isTouchFixActive = true,
            isLassoModeActive = false,
            showParticleIds = false,
            hasUserToggledShowIds = true,
            scaleBarExclusionZone = listOf(10f, 70f, 90f, 95f),
            tuningParams = params.toSaved(),
            detectedParticles = particles.map { it.toSaved() }
        )

        assertTrue(DigitalRulerWorkspaceStore.saveWorkingImage(context, bmp))
        assertTrue(DigitalRulerWorkspaceStore.saveProject(context, state))
        assertTrue(DigitalRulerWorkspaceStore.hasSavedProject(context))

        val dir = DigitalRulerWorkspaceStore.workspaceDir(context)
        assertFalse(File(dir, "${DigitalRulerWorkspaceStore.ACTIVE_PROJECT_FILENAME}.tmp").exists())
        assertFalse(File(dir, "${DigitalRulerWorkspaceStore.ACTIVE_IMAGE_FILENAME}.tmp").exists())

        val loadedBmp = DigitalRulerWorkspaceStore.loadWorkingImage(context)
        assertNotNull(loadedBmp)
        assertEquals(120, loadedBmp!!.width)
        assertEquals(100, loadedBmp.height)
        assertTrue(loadedBmp.isMutable)

        val loadedState = DigitalRulerWorkspaceStore.loadProject(context)
        assertNotNull(loadedState)
        assertEquals(MeasurementMode.CIRCLE.name, loadedState!!.selectedModeName)
        assertEquals(90f, loadedState.imageRotation, 0.01f)
        assertEquals(2.5f, loadedState.customPixelsPerMm!!, 0.01f)
        assertEquals("μm", loadedState.selectedUnit)
        assertTrue(loadedState.isAxisLocked)
        assertTrue(loadedState.isShiftModifierActive)
        assertTrue(loadedState.showParticleOverlay)
        assertTrue(loadedState.isTuningPanelExpanded)
        assertTrue(loadedState.isTouchFixActive)
        assertFalse(loadedState.isLassoModeActive)
        assertFalse(loadedState.showParticleIds)
        assertTrue(loadedState.hasUserToggledShowIds)
        assertTrue(loadedState.lastSavedTimestamp > 0L)

        val restoredParams = loadedState.tuningParams.toDomain()
        assertEquals(8f, restoredParams.minRadiusPx, 0.01f)
        assertEquals(75f, restoredParams.maxRadiusPx, 0.01f)
        assertEquals(0.42f, restoredParams.separationFactor, 0.01f)
        assertEquals(0.68f, restoredParams.circularityThreshold, 0.01f)
        assertEquals(142, restoredParams.darknessThreshold)
        assertTrue(restoredParams.detectBrightParticles)
        assertFalse(restoredParams.excludeEdges)
        assertEquals(1, restoredParams.exclusionZones.size)
        assertEquals(RectF(10f, 70f, 90f, 95f), restoredParams.exclusionZones[0])

        val restoredParticles = loadedState.detectedParticles.map { it.toDomain() }
        assertEquals(2, restoredParticles.size)
        assertEquals(3, restoredParticles[0].contourPoints.size)
        assertTrue(restoredParticles[1].isManual)
        assertEquals(4, restoredParticles[1].contourPoints.size)
        assertEquals(Offset(94f, 46f), restoredParticles[1].contourPoints[2])
    }

    @Test
    fun testAtomicOverwriteAndCorruptJsonRecoveryAndClearWorkspace() = runBlocking {
        val dir = DigitalRulerWorkspaceStore.workspaceDir(context)
        dir.mkdirs()
        File(dir, DigitalRulerWorkspaceStore.ACTIVE_PROJECT_FILENAME).writeText("{broken json", Charsets.UTF_8)
        assertNull(DigitalRulerWorkspaceStore.loadProject(context))

        val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        assertTrue(DigitalRulerWorkspaceStore.saveWorkingImage(context, bmp))
        assertTrue(
            DigitalRulerWorkspaceStore.saveProject(
                context,
                RulerWorkspaceState(hasActiveImage = true, imageRotation = 90f)
            )
        )
        assertTrue(
            DigitalRulerWorkspaceStore.saveProject(
                context,
                RulerWorkspaceState(hasActiveImage = true, imageRotation = 180f)
            )
        )
        assertTrue(DigitalRulerWorkspaceStore.hasSavedProject(context))
        assertEquals(180f, DigitalRulerWorkspaceStore.loadProject(context)!!.imageRotation, 0.01f)
        assertFalse(File(dir, "${DigitalRulerWorkspaceStore.ACTIVE_PROJECT_FILENAME}.tmp").exists())

        DigitalRulerWorkspaceStore.clearWorkspace(context)
        assertFalse(DigitalRulerWorkspaceStore.hasSavedProject(context))
        assertNull(DigitalRulerWorkspaceStore.loadProject(context))
        assertNull(DigitalRulerWorkspaceStore.loadWorkingImage(context))
    }
}
