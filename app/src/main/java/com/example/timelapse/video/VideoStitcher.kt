package com.example.timelapse.video

import android.content.Context
import android.util.Log
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

private const val TAG = "VideoStitcher"

object VideoStitcher {

    data class StitchResult(
        val success: Boolean,
        val outputFile: File?,
        val frameCount: Int,
        val logs: String
    )

    /**
     * Stitches sequentially named JPEG images (img_0001.jpg, img_0002.jpg, ...)
     * inside [sessionDir] into a 30fps .mp4 video using FFmpegKit.
     *
     * @param sessionDir Directory containing the sequentially numbered images.
     * @param frameRate Target playback frame rate (default: 30 fps).
     * @param onProgress Optional callback for progress logging.
     */
    suspend fun stitchImagesToVideo(
        context: Context,
        sessionDir: File,
        frameRate: Int = 30,
        onProgress: ((String) -> Unit)? = null
    ): StitchResult = withContext(Dispatchers.IO) {
        val imageFiles = sessionDir.listFiles { file ->
            file.name.matches(Regex("img_\\d{4}\\.jpg"))
        }?.sortedBy { it.name } ?: emptyList()

        if (imageFiles.isEmpty()) {
            return@withContext StitchResult(
                success = false,
                outputFile = null,
                frameCount = 0,
                logs = "No sequential images (img_0001.jpg, ...) found in ${sessionDir.absolutePath}"
            )
        }

        val firstFile = imageFiles.first()
        val startNum = Regex("img_(\\d+)\\.jpg").find(firstFile.name)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
        val outputVideoFile = File(sessionDir, "timelapse_stitched_${System.currentTimeMillis()}.mp4")
        val inputPattern = File(sessionDir, "img_%04d.jpg").absolutePath

        fun createCommand(useLibx264: Boolean): String = buildString {
            append("-y ") // Overwrite output if exists
            append("-framerate $frameRate ") // Read inputs at frameRate
            append("-start_number $startNum ")
            append("-i \"$inputPattern\" ") // Sequential input pattern
            append("-vf \"scale=trunc(iw/2)*2:trunc(ih/2)*2\" ") // Guarantee even dimensions for H.264 / YUV420p
            if (useLibx264) {
                append("-c:v libx264 ") // Standard H.264 video codec
                append("-pix_fmt yuv420p ") // Standard pixel format for maximum compatibility
                append("-crf 20 ") // High quality visual output
            } else {
                append("-c:v mpeg4 ") // Universal fallback encoder
                append("-q:v 3 ")
                append("-pix_fmt yuv420p ")
            }
            append("-movflags +faststart ") // Web/mobile streaming optimized header
            append("\"${outputVideoFile.absolutePath}\"")
        }

        val primaryCommand = createCommand(useLibx264 = true)
        Log.d(TAG, "Executing FFmpegKit command: $primaryCommand")
        onProgress?.invoke("Initializing video encoding for ${imageFiles.size} frames at ${frameRate}fps...")

        val logAccumulator = StringBuilder()

        return@withContext suspendCoroutine { continuation ->
            fun executeCommand(command: String, isRetry: Boolean) {
                try {
                    FFmpegKit.executeAsync(
                        command,
                        { session ->
                            val state = session.state
                            val returnCode = session.returnCode
                            val fullLogs = session.allLogsAsString ?: session.output ?: logAccumulator.toString()
                            if (ReturnCode.isSuccess(returnCode)) {
                                Log.i(TAG, "FFmpeg video stitching SUCCEEDED! Video saved at: ${outputVideoFile.absolutePath}")
                                continuation.resume(
                                    StitchResult(
                                        success = true,
                                        outputFile = outputVideoFile,
                                        frameCount = imageFiles.size,
                                        logs = fullLogs
                                    )
                                )
                            } else if (ReturnCode.isCancel(returnCode)) {
                                Log.w(TAG, "FFmpeg video stitching was CANCELLED.")
                                continuation.resume(
                                    StitchResult(
                                        success = false,
                                        outputFile = null,
                                        frameCount = imageFiles.size,
                                        logs = "Operation was cancelled. Logs:\n$fullLogs"
                                    )
                                )
                            } else {
                                Log.e(TAG, "FFmpeg stitching failed with returnCode: $returnCode. State: $state. Logs:\n$fullLogs")
                                if (!isRetry) {
                                    Log.w(TAG, "Retrying video stitch with universal mpeg4 encoder fallback...")
                                    onProgress?.invoke("Retrying with universal encoder...")
                                    executeCommand(createCommand(useLibx264 = false), isRetry = true)
                                } else {
                                    continuation.resume(
                                        StitchResult(
                                            success = false,
                                            outputFile = null,
                                            frameCount = imageFiles.size,
                                            logs = "FFmpeg error (code $returnCode):\n$fullLogs"
                                        )
                                    )
                                }
                            }
                        },
                        { log ->
                            val message = log.message
                            logAccumulator.append(message).append("\n")
                            onProgress?.invoke(message)
                        },
                        { statistics ->
                            Log.v(TAG, "FFmpeg progress frame: ${statistics.videoFrameNumber}, speed: ${statistics.speed}x")
                        }
                    )
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to launch FFmpeg execution: ${t.message}", t)
                    continuation.resume(
                        StitchResult(
                            success = false,
                            outputFile = null,
                            frameCount = imageFiles.size,
                            logs = "Error initializing FFmpeg: ${t.message}"
                        )
                    )
                }
            }

            executeCommand(primaryCommand, isRetry = false)
        }
    }
}
