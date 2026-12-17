package com.example.ui.wellness.soundscapes

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

enum class SoundType(
    val title: String,
    val subtitle: String,
    val description: String,
    val isBinaural: Boolean
) {
    ALPHA_BINAURAL(
        title = "Alpha Waves (10 Hz)",
        subtitle = "Calm Alertness & Pipetting",
        description = "200 Hz Left / 210 Hz Right with warm harmonic drone. Supports steady motor focus and stress reduction.",
        isBinaural = true
    ),
    BETA_BINAURAL(
        title = "Beta Waves (18 Hz)",
        subtitle = "Analytical Data Processing",
        description = "200 Hz Left / 218 Hz Right with soft harmonic drone. Ideal for statistical analysis, coding, and writing.",
        isBinaural = true
    ),
    THETA_BINAURAL(
        title = "Theta Waves (6 Hz)",
        subtitle = "Deep Insight & Flow State",
        description = "200 Hz Left / 206 Hz Right with gentle breathing drone. Supports reflective synthesis and problem-solving.",
        isBinaural = true
    ),
    BROWN_NOISE(
        title = "Brownian (Red) Noise",
        subtitle = "Warm Deep Cabin & Bench Masking",
        description = "220 Hz low-pass filtered rumble with zero harsh hiss. Softly masks corridor footsteps and HVAC hum.",
        isBinaural = false
    ),
    PINK_NOISE(
        title = "Pink Noise (1/f)",
        subtitle = "Balanced Waterfall Softness",
        description = "7-stage Paul Kellet 1/f curve gently smoothed above 4 kHz for natural fume hood & shaker masking.",
        isBinaural = false
    ),
    WHITE_NOISE(
        title = "White Noise",
        subtitle = "Clean Acoustic Shielding",
        description = "7 kHz high-cut filtered noise at soft headroom for clean isolation without piercing radio static.",
        isBinaural = false
    )
}

data class SoundscapeTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val soundType: SoundType? = null,
    val audioUri: Uri? = null,
    val rawResName: String? = null,
    val isCustom: Boolean = false
) {
    companion object {
        fun fromPreset(soundType: SoundType): SoundscapeTrack {
            return SoundscapeTrack(
                id = soundType.name,
                title = soundType.title,
                subtitle = soundType.subtitle,
                description = soundType.description,
                soundType = soundType,
                isCustom = false
            )
        }
    }
}

data class SoundscapesUiState(
    val selectedTrack: SoundscapeTrack = SoundscapeTrack.fromPreset(SoundType.ALPHA_BINAURAL),
    val customTracks: List<SoundscapeTrack> = emptyList(),
    val isPlaying: Boolean = false,
    val volume: Float = 0.7f,
    val timerDurationMinutes: Int = 30, // 0 means continuous / infinite
    val timerSecondsRemaining: Int = 30 * 60,
    val binauralWarmBedEnabled: Boolean = true
)

class SoundscapesViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(SoundscapesUiState())
    val uiState: StateFlow<SoundscapesUiState> = _uiState.asStateFlow()

    private var activeAudioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null
    private var synthesisJob: Job? = null
    private var playbackCoordinatorJob: Job? = null
    private var timerJob: Job? = null
    private var appContext: Context? = null
    private val stopSignal = AtomicBoolean(false)

    fun setContext(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    fun selectTrack(track: SoundscapeTrack, context: Context? = null) {
        if (context != null) {
            setContext(context)
        }
        val wasPlaying = _uiState.value.isPlaying
        _uiState.update { it.copy(selectedTrack = track) }
        if (wasPlaying) {
            playAudio()
        }
    }

    fun toggleBinauralWarmBed(enabled: Boolean) {
        if (_uiState.value.binauralWarmBedEnabled == enabled) return
        val wasPlayingBinaural = _uiState.value.isPlaying &&
            _uiState.value.selectedTrack.soundType?.isBinaural == true
        _uiState.update { it.copy(binauralWarmBedEnabled = enabled) }
        if (wasPlayingBinaural) {
            playAudio()
        }
    }

    fun addCustomTrack(uri: Uri, fileName: String, context: Context) {
        setContext(context)
        val cleanName = fileName.replace(Regex("\\.[^/.]+$"), "").ifBlank { "Local Audio Track" }
        val newTrack = SoundscapeTrack(
            id = "custom_${System.currentTimeMillis()}_${cleanName.hashCode()}",
            title = cleanName,
            subtitle = "Imported Local Audio",
            description = "Your own local rain, ambiance, or focus audio synced with the Auto-Stop Timer.",
            soundType = null,
            audioUri = uri,
            isCustom = true
        )

        _uiState.update { state ->
            val updatedCustom = state.customTracks + newTrack
            state.copy(
                customTracks = updatedCustom,
                selectedTrack = newTrack
            )
        }

        playAudio()
    }

    fun removeCustomTrack(trackId: String) {
        val current = _uiState.value
        val removingSelected = current.selectedTrack.id == trackId
        if (removingSelected && current.isPlaying) {
            stopAudio()
        }
        _uiState.update { state ->
            val remaining = state.customTracks.filterNot { it.id == trackId }
            val nextSelected = if (state.selectedTrack.id == trackId) {
                remaining.firstOrNull() ?: SoundscapeTrack.fromPreset(SoundType.ALPHA_BINAURAL)
            } else {
                state.selectedTrack
            }
            state.copy(
                customTracks = remaining,
                selectedTrack = nextSelected
            )
        }
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _uiState.update { it.copy(volume = clamped) }
        try {
            activeAudioTrack?.setVolume(clamped)
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.setVolume(clamped, clamped)
        } catch (_: Exception) {
        }
    }

    fun setTimerDuration(minutes: Int) {
        _uiState.update {
            it.copy(
                timerDurationMinutes = minutes,
                timerSecondsRemaining = if (minutes > 0) minutes * 60 else 0
            )
        }
    }

    fun togglePlay() {
        if (_uiState.value.isPlaying) {
            stopAudio()
        } else {
            playAudio()
        }
    }

    fun playAudio() {
        val trackToPlay = _uiState.value.selectedTrack
        val includeWarmBed = _uiState.value.binauralWarmBedEnabled

        // Restore countdown if expired before re-starting
        if (_uiState.value.timerDurationMinutes > 0 && _uiState.value.timerSecondsRemaining <= 0) {
            _uiState.update { it.copy(timerSecondsRemaining = it.timerDurationMinutes * 60) }
        }
        _uiState.update { it.copy(isPlaying = true) }

        startAutoStopTimerIfNeeded()

        playbackCoordinatorJob?.cancel()
        playbackCoordinatorJob = viewModelScope.launch {
            // Gracefully fade out any active DSP / MediaPlayer stream before opening the next one
            fadeOutAndReleaseCurrentStreams()

            if (!_uiState.value.isPlaying) return@launch

            val ctx = appContext
            // 1. Custom imported user audio file
            if (trackToPlay.isCustom && trackToPlay.audioUri != null && ctx != null) {
                startMediaPlayerFromUri(ctx, trackToPlay.audioUri)
                return@launch
            }

            // 2. Optional res/raw/*.ogg seamless loop hook (if resource exists)
            val rawResName = trackToPlay.rawResName
            if (!rawResName.isNullOrBlank() && ctx != null) {
                val resId = resolveRawLoopResId(ctx, rawResName)
                if (resId != 0) {
                    startMediaPlayerFromRaw(ctx, resId)
                    return@launch
                }
            }

            // 3. Real-time 44.1 kHz stereo DSP synthesis
            val soundType = trackToPlay.soundType ?: SoundType.ALPHA_BINAURAL
            startDspSynthesis(soundType = soundType, includeWarmBed = includeWarmBed)
        }
    }

    private fun startAutoStopTimerIfNeeded() {
        timerJob?.cancel()
        if (_uiState.value.timerDurationMinutes <= 0) return

        timerJob = viewModelScope.launch {
            while (_uiState.value.timerSecondsRemaining > 0 && _uiState.value.isPlaying) {
                delay(1000L)
                if (!_uiState.value.isPlaying) break
                val next = _uiState.value.timerSecondsRemaining - 1
                if (next <= 0) {
                    _uiState.update { it.copy(timerSecondsRemaining = 0) }
                    stopAudio()
                    break
                } else {
                    _uiState.update { it.copy(timerSecondsRemaining = next) }
                }
            }
        }
    }

    private suspend fun fadeOutAndReleaseCurrentStreams() {
        stopSignal.set(true)
        synthesisJob?.let { job ->
            withContext(Dispatchers.Default) {
                runCatching { job.join() }
            }
        }
        synthesisJob = null
        activeAudioTrack = null

        mediaPlayer?.let { player ->
            runCatching {
                player.setVolume(0f, 0f)
                player.stop()
                player.release()
            }
        }
        mediaPlayer = null
    }

    private fun startMediaPlayerFromUri(context: Context, uri: Uri) {
        try {
            val vol = _uiState.value.volume
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = true
                setVolume(vol, vol)
                prepare()
                start()
            }
        } catch (_: Exception) {
            _uiState.update { it.copy(isPlaying = false) }
        }
    }

    private fun startMediaPlayerFromRaw(context: Context, rawResId: Int) {
        try {
            val vol = _uiState.value.volume
            mediaPlayer = MediaPlayer.create(context, rawResId)?.apply {
                isLooping = true
                setVolume(vol, vol)
                start()
            }
            if (mediaPlayer == null) {
                _uiState.update { it.copy(isPlaying = false) }
            }
        } catch (_: Exception) {
            _uiState.update { it.copy(isPlaying = false) }
        }
    }

    internal fun resolveRawLoopResId(context: Context, rawResName: String): Int {
        return context.resources.getIdentifier(rawResName, "raw", context.packageName)
    }

    private fun startDspSynthesis(soundType: SoundType, includeWarmBed: Boolean) {
        stopSignal.set(false)
        synthesisJob = viewModelScope.launch(Dispatchers.Default) {
            val sampleRate = SoundscapeDspEngine.SAMPLE_RATE
            val channelConfig = AudioFormat.CHANNEL_OUT_STEREO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val minBuf = AudioTrack.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            // Keep write chunk ~23-46 ms so fade-out finishes briskly with zero clicks
            val bufferSizeBytes = maxOf(minBuf, 4096)

            val track = AudioTrack(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(audioFormat)
                    .setChannelMask(channelConfig)
                    .build(),
                bufferSizeBytes,
                AudioTrack.MODE_STREAM,
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )

            activeAudioTrack = track
            val engine = SoundscapeDspEngine(
                soundType = soundType,
                includeBinauralWarmBed = includeWarmBed
            )
            // Short chunk (1024 stereo frames = 2048 shorts = ~23 ms) for smooth low-latency fade-out
            val pcmBuffer = ShortArray(2048)

            try {
                track.setVolume(_uiState.value.volume)
                track.play()

                while (!engine.isFadeOutComplete) {
                    if (stopSignal.get() || !_uiState.value.isPlaying) {
                        engine.requestFadeOut()
                    }
                    val writtenShorts = engine.renderStereoPcm(pcmBuffer)
                    val writeResult = track.write(pcmBuffer, 0, writtenShorts)
                    if (writeResult < 0) break
                }
            } catch (_: Exception) {
                // Stream stopped safely
            } finally {
                if (activeAudioTrack === track) {
                    activeAudioTrack = null
                }
                runCatching {
                    track.pause()
                    track.flush()
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun stopAudio() {
        _uiState.update { it.copy(isPlaying = false) }
        timerJob?.cancel()
        timerJob = null
        stopSignal.set(true)

        playbackCoordinatorJob?.cancel()
        playbackCoordinatorJob = viewModelScope.launch {
            fadeOutAndReleaseCurrentStreams()
        }
    }

    private fun stopAudioImmediate() {
        _uiState.update { it.copy(isPlaying = false) }
        stopSignal.set(true)
        timerJob?.cancel()
        timerJob = null
        playbackCoordinatorJob?.cancel()
        playbackCoordinatorJob = null
        synthesisJob?.cancel()
        synthesisJob = null

        runCatching {
            activeAudioTrack?.setVolume(0f)
            activeAudioTrack?.pause()
            activeAudioTrack?.flush()
            activeAudioTrack?.stop()
            activeAudioTrack?.release()
        }
        activeAudioTrack = null

        runCatching {
            mediaPlayer?.setVolume(0f, 0f)
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    override fun onCleared() {
        super.onCleared()
        stopAudioImmediate()
    }
}
