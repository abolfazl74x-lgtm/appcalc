package com.example.ui.wellness.soundscapes

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Pure Kotlin 44.1 kHz stereo DSP engine for Ambient Soundscapes & Focus.
 *
 * Implements:
 * - Brownian (Red) Noise: leaky integrator + 2nd-order 220 Hz Butterworth LPF + soft tanh clip
 * - Pink Noise (1/f): 7-stage Paul Kellet filter + gentle ~4 kHz low-pass smoothing
 * - White Noise: ~7 kHz high-cut filter + soft 0.25f headroom
 * - Binaural Beats: stereo sine pair (200 Hz L / 200+beat Hz R) layered with a warm
 *   harmonic drone (sub-octave + fifth modulated by a 0.1 Hz LFO) and optional Brown bed
 * - Smooth linear fade-in (150 ms) and fade-out (80 ms) envelopes to eliminate clicks/pops
 */
class SoundscapeDspEngine(
    private val soundType: SoundType,
    private val includeBinauralWarmBed: Boolean = true,
    private val sampleRate: Int = SAMPLE_RATE,
    seedLeft: Long = 0x5A17_1234L,
    seedRight: Long = 0x9E37_79B9L
) {
    private val rngLeft = Random(seedLeft)
    private val rngRight = Random(seedRight)

    // Stereo Paul Kellet pink noise state
    private val pinkL = PinkFilterState()
    private val pinkR = PinkFilterState()

    // Stereo Brownian leaky integrator state
    private var brownStateL = 0.0
    private var brownStateR = 0.0

    // 2nd-order Butterworth Low-Pass filters per channel
    private val lpfL = BiquadLowPass.forCutoff(
        cutoffHz = when (soundType) {
            SoundType.BROWN_NOISE -> 220.0
            SoundType.PINK_NOISE -> 4000.0
            SoundType.WHITE_NOISE -> 7000.0
            else -> 220.0 // Brown bed under binaural
        },
        sampleRate = sampleRate
    )
    private val lpfR = BiquadLowPass.forCutoff(
        cutoffHz = when (soundType) {
            SoundType.BROWN_NOISE -> 220.0
            SoundType.PINK_NOISE -> 4000.0
            SoundType.WHITE_NOISE -> 7000.0
            else -> 220.0
        },
        sampleRate = sampleRate
    )

    // Binaural & warm harmonic drone phases
    private var leftCarrierPhase = 0.0
    private var rightCarrierPhase = 0.0
    private var subDronePhase = 0.0
    private var fifthDronePhase = 0.0
    private var octaveDronePhase = 0.0
    private var lfoPhase = 0.0

    private val leftFreq: Double = 200.0
    private val rightFreq: Double = when (soundType) {
        SoundType.ALPHA_BINAURAL -> 210.0
        SoundType.BETA_BINAURAL -> 218.0
        SoundType.THETA_BINAURAL -> 206.0
        else -> 200.0
    }

    // Envelope state for click-free fade-in & fade-out
    private val fadeInFrames = (sampleRate * 0.150).toInt().coerceAtLeast(1) // 150 ms
    private val fadeOutFrames = (sampleRate * 0.080).toInt().coerceAtLeast(1) // 80 ms
    private var fadeInFrameIndex = 0
    private var fadeOutRemaining = fadeOutFrames
    private var fadingOut = false

    fun requestFadeOut() {
        fadingOut = true
    }

    val isFadeOutComplete: Boolean
        get() = fadingOut && fadeOutRemaining <= 0

    /**
     * Fills an interleaved stereo 16-bit PCM [buffer] and returns the number of shorts written.
     */
    fun renderStereoPcm(buffer: ShortArray): Int {
        val frameCount = buffer.size / 2
        val twoPi = 2.0 * PI
        val subFreq = 100.0   // Sub-octave below 200 Hz
        val fifthFreq = 300.0 // Perfect fifth (3:2 over 200 Hz)
        val octaveFreq = 400.0
        val lfoFreq = 0.1     // Slow 10-second breathing LFO

        for (i in 0 until frameCount) {
            var left: Double
            var right: Double

            when (soundType) {
                SoundType.ALPHA_BINAURAL,
                SoundType.BETA_BINAURAL,
                SoundType.THETA_BINAURAL -> {
                    val carrierL = sin(leftCarrierPhase) * 0.28
                    val carrierR = sin(rightCarrierPhase) * 0.28

                    // Gentle 0.1 Hz LFO breathing between 0.65 and 1.00
                    val lfoGain = 0.65 + 0.35 * (0.5 + 0.5 * sin(lfoPhase))
                    val drone = (
                        sin(subDronePhase) * 0.20 +
                            sin(fifthDronePhase) * 0.10 +
                            sin(octaveDronePhase) * 0.04
                        ) * lfoGain

                    val bedL = if (includeBinauralWarmBed) nextBrownSample(isLeft = true) * 0.20 else 0.0
                    val bedR = if (includeBinauralWarmBed) nextBrownSample(isLeft = false) * 0.20 else 0.0

                    left = tanh((carrierL + drone + bedL) * 0.95) * 0.72
                    right = tanh((carrierR + drone + bedR) * 0.95) * 0.72

                    leftCarrierPhase = wrapPhase(leftCarrierPhase + twoPi * leftFreq / sampleRate)
                    rightCarrierPhase = wrapPhase(rightCarrierPhase + twoPi * rightFreq / sampleRate)
                    subDronePhase = wrapPhase(subDronePhase + twoPi * subFreq / sampleRate)
                    fifthDronePhase = wrapPhase(fifthDronePhase + twoPi * fifthFreq / sampleRate)
                    octaveDronePhase = wrapPhase(octaveDronePhase + twoPi * octaveFreq / sampleRate)
                    lfoPhase = wrapPhase(lfoPhase + twoPi * lfoFreq / sampleRate)
                }

                SoundType.BROWN_NOISE -> {
                    left = nextBrownSample(isLeft = true) * 0.72
                    right = nextBrownSample(isLeft = false) * 0.72
                }

                SoundType.PINK_NOISE -> {
                    left = nextPinkSample(isLeft = true) * 0.68
                    right = nextPinkSample(isLeft = false) * 0.68
                }

                SoundType.WHITE_NOISE -> {
                    left = nextWhiteSample(isLeft = true)
                    right = nextWhiteSample(isLeft = false)
                }
            }

            // Smooth fade-in & fade-out envelope (zero clicks/pops)
            val fadeInGain = if (fadeInFrameIndex < fadeInFrames) {
                val g = fadeInFrameIndex.toDouble() / fadeInFrames.toDouble()
                fadeInFrameIndex++
                g
            } else {
                1.0
            }

            val fadeOutGain = if (fadingOut) {
                val g = (fadeOutRemaining.toDouble() / fadeOutFrames.toDouble()).coerceIn(0.0, 1.0)
                if (fadeOutRemaining > 0) fadeOutRemaining--
                g
            } else {
                1.0
            }

            val env = fadeInGain * fadeOutGain
            val pcmL = (left * env * MAX_PCM_SCALE).toInt().coerceIn(-32767, 32767).toShort()
            val pcmR = (right * env * MAX_PCM_SCALE).toInt().coerceIn(-32767, 32767).toShort()
            buffer[i * 2] = pcmL
            buffer[i * 2 + 1] = pcmR
        }
        return frameCount * 2
    }

    private fun nextBrownSample(isLeft: Boolean): Double {
        val white = (if (isLeft) rngLeft else rngRight).nextDouble() * 2.0 - 1.0
        val integrated = if (isLeft) {
            brownStateL = (brownStateL + 0.02 * white) / 1.02
            brownStateL
        } else {
            brownStateR = (brownStateR + 0.02 * white) / 1.02
            brownStateR
        }
        val filtered = if (isLeft) lpfL.process(integrated) else lpfR.process(integrated)
        return tanh(filtered * 3.5)
    }

    private fun nextPinkSample(isLeft: Boolean): Double {
        val white = (if (isLeft) rngLeft else rngRight).nextDouble() * 2.0 - 1.0
        val state = if (isLeft) pinkL else pinkR
        val rawPink = state.next(white)
        val warmShelf = if (isLeft) lpfL.process(rawPink) else lpfR.process(rawPink)
        // Gentle 4 kHz low-pass shelf blend keeps natural air while eliminating harsh hiss
        val blended = 0.85 * warmShelf + 0.15 * rawPink
        return tanh(blended * 1.15)
    }

    private fun nextWhiteSample(isLeft: Boolean): Double {
        val white = (if (isLeft) rngLeft else rngRight).nextDouble() * 2.0 - 1.0
        val filtered = if (isLeft) lpfL.process(white) else lpfR.process(white)
        // Soft 0.25 max amplitude for clean, non-piercing acoustic shielding
        return tanh(filtered * 0.9) * 0.25
    }

    private fun wrapPhase(phase: Double): Double {
        val twoPi = 2.0 * PI
        return if (phase >= twoPi) phase - twoPi else phase
    }

    private class PinkFilterState {
        private var b0 = 0.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var b3 = 0.0
        private var b4 = 0.0
        private var b5 = 0.0
        private var b6 = 0.0

        fun next(white: Double): Double {
            b0 = 0.99886 * b0 + white * 0.0555179
            b1 = 0.99332 * b1 + white * 0.0750759
            b2 = 0.96900 * b2 + white * 0.1538520
            b3 = 0.86650 * b3 + white * 0.3104856
            b4 = 0.55000 * b4 + white * 0.5329522
            b5 = -0.7616 * b5 - white * 0.0168980
            val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.11
            b6 = white * 0.115926
            return pink
        }
    }

    private class BiquadLowPass(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(input: Double): Double {
            val out = b0 * input + z1
            z1 = b1 * input - a1 * out + z2
            z2 = b2 * input - a2 * out
            return out
        }

        companion object {
            fun forCutoff(cutoffHz: Double, sampleRate: Int, q: Double = 0.70710678): BiquadLowPass {
                val omega = 2.0 * PI * cutoffHz.coerceIn(20.0, sampleRate * 0.45) / sampleRate
                val sinOmega = sin(omega)
                val cosOmega = cos(omega)
                val alpha = sinOmega / (2.0 * q)

                val a0 = 1.0 + alpha
                val b0 = ((1.0 - cosOmega) / 2.0) / a0
                val b1 = (1.0 - cosOmega) / a0
                val b2 = ((1.0 - cosOmega) / 2.0) / a0
                val a1 = (-2.0 * cosOmega) / a0
                val a2 = (1.0 - alpha) / a0
                return BiquadLowPass(b0, b1, b2, a1, a2)
            }
        }
    }

    companion object {
        const val SAMPLE_RATE = 44100
        private const val MAX_PCM_SCALE = 18000.0
    }
}
