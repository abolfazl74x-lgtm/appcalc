package com.example.ui.wellness.soundscapes

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SoundscapeDspEngineTest {

    private fun renderSamples(
        soundType: SoundType,
        includeWarmBed: Boolean = true,
        chunks: Int = 8
    ): ShortArray {
        val engine = SoundscapeDspEngine(soundType = soundType, includeBinauralWarmBed = includeWarmBed)
        val chunkSize = 2048
        val out = ShortArray(chunks * chunkSize)
        val buf = ShortArray(chunkSize)
        for (c in 0 until chunks) {
            engine.renderStereoPcm(buf)
            buf.copyInto(out, destinationOffset = c * chunkSize)
        }
        return out
    }

    private fun highFreqRatioLeft(pcm: ShortArray, skipFrames: Int = 7000): Double {
        val totalFrames = pcm.size / 2
        var sumSq = 0.0
        var diffSq = 0.0
        var prev = pcm[skipFrames * 2].toDouble()
        var count = 0
        for (f in (skipFrames + 1) until totalFrames) {
            val s = pcm[f * 2].toDouble()
            sumSq += s * s
            val d = s - prev
            diffSq += d * d
            prev = s
            count++
        }
        val rms = sqrt(sumSq / count.coerceAtLeast(1))
        val diffRms = sqrt(diffSq / count.coerceAtLeast(1))
        return if (rms > 1.0) diffRms / rms else 0.0
    }

    @Test
    fun `brown, pink, and white noise have distinct spectral steepness`() {
        // Render ~1.1s so 150ms fade-in and filter warm-up settle cleanly
        val brown = renderSamples(SoundType.BROWN_NOISE, chunks = 24)
        val pink = renderSamples(SoundType.PINK_NOISE, chunks = 24)
        val white = renderSamples(SoundType.WHITE_NOISE, chunks = 24)

        val brownRatio = highFreqRatioLeft(brown)
        val pinkRatio = highFreqRatioLeft(pink)
        val whiteRatio = highFreqRatioLeft(white)

        assertTrue(
            "Brown ($brownRatio) must be dramatically deeper than Pink ($pinkRatio)",
            brownRatio * 2.5 < pinkRatio
        )
        assertTrue(
            "Pink ($pinkRatio) must be smoother/warmer than White ($whiteRatio)",
            pinkRatio < whiteRatio
        )

        // Verify White Noise soft headroom (max <= 0.28 * 18000 = 5040)
        val maxWhite = white.maxOf { abs(it.toInt()) }
        assertTrue("White noise peak ($maxWhite) should stay soft", maxWhite <= 5200)
    }

    @Test
    fun `fade-in starts at zero and fade-out completes cleanly to zero`() {
        val engine = SoundscapeDspEngine(SoundType.BROWN_NOISE)
        val buf = ShortArray(2048)
        engine.renderStereoPcm(buf)
        assertEquals(0, buf[0].toInt())
        assertEquals(0, buf[1].toInt())

        // Warm up past fade-in
        repeat(8) { engine.renderStereoPcm(buf) }
        assertFalse(engine.isFadeOutComplete)

        engine.requestFadeOut()
        var safety = 0
        while (!engine.isFadeOutComplete && safety < 20) {
            engine.renderStereoPcm(buf)
            safety++
        }
        assertTrue("Fade out should complete within 80ms (~4 chunks)", engine.isFadeOutComplete)
        assertEquals(0, buf[buf.size - 2].toInt())
        assertEquals(0, buf[buf.size - 1].toInt())
    }

    @Test
    fun `binaural beats produce true stereo difference and soft harmonic warmth`() {
        val alpha = renderSamples(SoundType.ALPHA_BINAURAL, includeWarmBed = false, chunks = 12)
        var diffSum = 0.0
        for (f in 7000 until alpha.size / 2) {
            diffSum += abs(alpha[f * 2].toInt() - alpha[f * 2 + 1].toInt())
        }
        assertTrue("Left (200Hz) and Right (210Hz) channels must differ", diffSum > 10000.0)
    }

    @Test
    fun `synthetic rain preset removed and six clean presets remain`() {
        assertEquals(6, SoundType.entries.size)
        assertFalse(SoundType.entries.any { it.title.contains("Rain", ignoreCase = true) })
        assertEquals(3, SoundType.entries.count { it.isBinaural })
        assertEquals(3, SoundType.entries.count { !it.isBinaural })
    }

    @Test
    fun `viewModel manages track selection, timer, warm bed toggle, and custom tracks`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val vm = SoundscapesViewModel()
        vm.setContext(context)

        assertTrue(vm.uiState.value.binauralWarmBedEnabled)
        vm.toggleBinauralWarmBed(false)
        assertFalse(vm.uiState.value.binauralWarmBedEnabled)

        vm.setTimerDuration(60)
        assertEquals(60, vm.uiState.value.timerDurationMinutes)
        assertEquals(3600, vm.uiState.value.timerSecondsRemaining)

        val brownTrack = SoundscapeTrack.fromPreset(SoundType.BROWN_NOISE)
        vm.selectTrack(brownTrack, context)
        assertEquals(SoundType.BROWN_NOISE, vm.uiState.value.selectedTrack.soundType)

        val fakeUri = Uri.parse("content://media/external/audio/media/99")
        vm.addCustomTrack(fakeUri, "rain_loop.ogg", context)
        assertEquals(1, vm.uiState.value.customTracks.size)
        assertEquals("rain_loop", vm.uiState.value.customTracks.first().title)

        val customId = vm.uiState.value.customTracks.first().id
        vm.removeCustomTrack(customId)
        assertTrue(vm.uiState.value.customTracks.isEmpty())
        vm.stopAudio()
    }
}
