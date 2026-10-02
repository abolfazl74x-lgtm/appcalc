package com.example.ui.ai

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Exact voice assistant states specified for UI visualization:
 * 'Idle', 'Recording Audio...', 'Transcribing (STT)...', 'Thinking (LLM)...', and 'Speaking (TTS)...'
 */
enum class VoiceAssistantState(val displayTitle: String) {
    IDLE("Idle"),
    RECORDING("Recording Audio..."),
    TRANSCRIBING("Transcribing (STT)..."),
    THINKING("Thinking (LLM)..."),
    SPEAKING("Speaking (TTS)...")
}

object CloudVoiceConfig {
    // 1. Online AI Speech-to-Text REST API (Whisper API placeholder)
    const val DEFAULT_STT_URL = "https://api.openai.com/v1/audio/transcriptions"

    // 2. Online Text-to-Speech REST API placeholder
    const val DEFAULT_TTS_URL = "https://api.example.com/tts?voice=shahrzad&text="

    // 3. Strict LLM System Prompting for Voice Responses
    const val STRICT_VOICE_SYSTEM_PROMPT =
        "You are a helpful laboratory assistant. Respond in Persian. " +
        "Your response will be read aloud by a Text-to-Speech engine. " +
        "Keep your answers extremely concise, conversational, and direct. " +
        "Do NOT use markdown, asterisks, bullet points, tables, or complex chemical formulas that are hard to pronounce. " +
        "Spell out numbers and units naturally."
}

/**
 * Audio recorder capturing microphone input into an M4A file in cache.
 */
class CloudAudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    var isRecording: Boolean = false
        private set

    fun startRecording(): File {
        stopRecording()
        val cacheDir = context.cacheDir
        val audioFile = File(cacheDir, "voice_input_${System.currentTimeMillis()}.m4a")
        currentFile = audioFile

        val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        newRecorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44100)
            setAudioEncodingBitRate(128000)
            setOutputFile(audioFile.absolutePath)
            prepare()
            start()
        }
        recorder = newRecorder
        isRecording = true
        return audioFile
    }

    fun stopRecording(): File? {
        if (!isRecording) return currentFile
        isRecording = false
        try {
            recorder?.stop()
        } catch (_: Exception) {}
        try {
            recorder?.release()
        } catch (_: Exception) {}
        recorder = null
        return currentFile
    }

    fun cancelRecording() {
        if (!isRecording) return
        isRecording = false
        try {
            recorder?.stop()
        } catch (_: Exception) {}
        try {
            recorder?.release()
        } catch (_: Exception) {}
        recorder = null
        currentFile?.delete()
        currentFile = null
    }

    fun getMaxAmplitude(): Int {
        return try {
            recorder?.maxAmplitude ?: 0
        } catch (_: Exception) {
            0
        }
    }
}

/**
 * Speech-to-Text service sending recorded audio to online REST STT API via OkHttp.
 */
class CloudSpeechToTextService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
) {
    suspend fun transcribeAudio(
        audioFile: File,
        apiKey: String,
        sttEndpointUrl: String = CloudVoiceConfig.DEFAULT_STT_URL,
        language: String = "fa"
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!audioFile.exists() || audioFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("No audio recorded."))
        }

        try {
            val mediaType = "audio/m4a".toMediaType()
            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    audioFile.name,
                    audioFile.asRequestBody(mediaType)
                )
                .addFormDataPart("model", "whisper-1")
                .addFormDataPart("language", language)
                .addFormDataPart("response_format", "json")
                .build()

            val reqBuilder = Request.Builder()
                .url(sttEndpointUrl)
                .post(requestBody)

            if (apiKey.isNotBlank()) {
                reqBuilder.addHeader("Authorization", "Bearer $apiKey")
            }

            val response = client.newCall(reqBuilder.build()).execute()
            val bodyString = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                val errorMsg = try {
                    JSONObject(bodyString).optJSONObject("error")?.optString("message")
                        ?: "STT HTTP ${response.code}"
                } catch (_: Exception) {
                    "STT HTTP ${response.code}: $bodyString"
                }
                return@withContext Result.failure(RuntimeException(errorMsg))
            }

            val json = JSONObject(bodyString)
            val transcription = json.optString("text", "").trim()
            if (transcription.isBlank()) {
                Result.failure(RuntimeException("No speech recognized in audio."))
            } else {
                Result.success(transcription)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

/**
 * Text-to-Speech player that fetches audio from an online TTS REST API
 * and plays it smoothly using Android's MediaPlayer.
 */
class CloudTextToSpeechPlayer(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) {
    private var mediaPlayer: MediaPlayer? = null
    private var fallbackTts: TextToSpeech? = null
    private var isFallbackInitialized = false

    init {
        // Initialize Android TextToSpeech as a graceful fallback if online server is placeholder/unreachable
        try {
            fallbackTts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val faLocale = Locale("fa")
                    val result = fallbackTts?.setLanguage(faLocale)
                    isFallbackInitialized = result != TextToSpeech.LANG_MISSING_DATA &&
                            result != TextToSpeech.LANG_NOT_SUPPORTED
                }
            }
        } catch (_: Exception) {}
    }

    suspend fun playText(
        text: String,
        apiKey: String = "",
        ttsEndpointUrl: String = CloudVoiceConfig.DEFAULT_TTS_URL,
        onStarted: () -> Unit = {},
        onFinished: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        stop()

        try {
            val encodedText = URLEncoder.encode(text, "UTF-8")
            val fullUrl = if (ttsEndpointUrl.contains("text=")) {
                ttsEndpointUrl + encodedText
            } else {
                "$ttsEndpointUrl?voice=shahrzad&text=$encodedText"
            }

            val reqBuilder = Request.Builder()
                .url(fullUrl)
                .get()

            if (apiKey.isNotBlank()) {
                reqBuilder.addHeader("Authorization", "Bearer $apiKey")
            }

            val response = client.newCall(reqBuilder.build()).execute()

            if (response.isSuccessful) {
                val audioBytes = response.body?.bytes()
                if (audioBytes != null && audioBytes.isNotEmpty()) {
                    val tempAudioFile = File(context.cacheDir, "tts_response_${System.currentTimeMillis()}.mp3")
                    FileOutputStream(tempAudioFile).use { it.write(audioBytes) }

                    withContext(Dispatchers.Main) {
                        playAudioFile(tempAudioFile, onStarted, onFinished, onError)
                    }
                    return@withContext
                }
            }

            // If online TTS endpoint is a placeholder or returned non-200, try local fallback
            withContext(Dispatchers.Main) {
                if (isFallbackInitialized && fallbackTts != null) {
                    onStarted()
                    fallbackTts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tts_id")
                    // Release speaking state after speaking duration estimate
                    val estDurationMs = (text.length * 75L).coerceIn(1500L, 12000L)
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        onFinished()
                    }, estDurationMs)
                } else {
                    // Inform the user that cloud TTS placeholder was invoked
                    onFinished()
                }
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                // If offline or network error, attempt local speech synthesis
                if (isFallbackInitialized && fallbackTts != null) {
                    onStarted()
                    fallbackTts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tts_id")
                    val estDurationMs = (text.length * 75L).coerceIn(1500L, 12000L)
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        onFinished()
                    }, estDurationMs)
                } else {
                    onError(e.localizedMessage ?: "TTS error")
                    onFinished()
                }
            }
        }
    }

    private fun playAudioFile(
        file: File,
        onStarted: () -> Unit,
        onFinished: () -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener { mp ->
                    onStarted()
                    mp.start()
                }
                setOnCompletionListener { mp ->
                    mp.release()
                    mediaPlayer = null
                    file.delete()
                    onFinished()
                }
                setOnErrorListener { mp, what, extra ->
                    mp.release()
                    mediaPlayer = null
                    file.delete()
                    onError("MediaPlayer error: $what, $extra")
                    onFinished()
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
        } catch (e: Exception) {
            file.delete()
            onError("Failed to initialize player: ${e.localizedMessage}")
            onFinished()
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null

        try {
            fallbackTts?.stop()
        } catch (_: Exception) {}
    }

    fun release() {
        stop()
        try {
            fallbackTts?.shutdown()
        } catch (_: Exception) {}
        fallbackTts = null
    }
}
