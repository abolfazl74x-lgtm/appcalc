package com.example.ui.calculators.tlc

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Permanent local storage helper for TLC plate images.
 *
 * Copies, downscales (if needed), and compresses captured or gallery-picked TLC images
 * into `context.filesDir/tlc_images/` so that plate snapshots remain permanently stored
 * on device storage, and cleans up image files when a plate or reaction profile is deleted.
 */
object TlcImageStorage {

    const val TLC_IMAGES_DIR_NAME = "tlc_images"
    private const val DEFAULT_MAX_DIMENSION_PX = 1600
    private const val DEFAULT_JPEG_QUALITY = 90

    /**
     * Returns the permanent `context.filesDir/tlc_images/` directory, creating it if necessary.
     */
    fun getTlcImagesDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, TLC_IMAGES_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    /**
     * Creates a temporary camera capture [File] and its [FileProvider] [Uri] for use with
     * `ActivityResultContracts.TakePicture`.
     */
    fun createTempCameraCaptureFileAndUri(context: Context): Pair<File, Uri> {
        val appContext = context.applicationContext
        val captureDir = File(appContext.cacheDir, "tlc_camera_staging").apply {
            if (!exists()) mkdirs()
        }
        val tempFile = File(captureDir, "tlc_capture_${System.currentTimeMillis()}.jpg")
        val authority = "${appContext.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(appContext, authority, tempFile)
        return tempFile to uri
    }

    /**
     * Copies and compresses an image from a content/file [Uri] into `context.filesDir/tlc_images/`.
     *
     * @return The absolute file path of the saved JPEG image, or `null` if decoding failed.
     */
    fun saveImageFromUri(
        context: Context,
        sourceUri: Uri,
        plateId: String = UUID.randomUUID().toString(),
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        jpegQuality: Int = DEFAULT_JPEG_QUALITY
    ): String? {
        return try {
            val appContext = context.applicationContext
            val resolver = appContext.contentResolver

            // 1. Decode image bounds first to calculate safe inSampleSize
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            resolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOptions)
            }

            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                return null
            }

            val sampleSize = calculateInSampleSize(
                width = boundsOptions.outWidth,
                height = boundsOptions.outHeight,
                maxDimensionPx = maxDimensionPx
            )

            // 2. Decode bitmap with sample size
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decodedBitmap = resolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOptions)
            } ?: return null

            // 3. Resize smoothly if still larger than maxDimensionPx and save
            val finalBitmap = downscaleIfNeeded(decodedBitmap, maxDimensionPx)
            val savedPath = saveBitmap(
                context = appContext,
                bitmap = finalBitmap,
                plateId = plateId,
                maxDimensionPx = maxDimensionPx,
                jpegQuality = jpegQuality
            )
            if (finalBitmap !== decodedBitmap && !decodedBitmap.isRecycled) {
                decodedBitmap.recycle()
            }
            savedPath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Compresses and saves an in-memory [Bitmap] into `context.filesDir/tlc_images/`.
     *
     * @return The absolute file path of the saved JPEG image.
     */
    fun saveBitmap(
        context: Context,
        bitmap: Bitmap,
        plateId: String = UUID.randomUUID().toString(),
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        jpegQuality: Int = DEFAULT_JPEG_QUALITY
    ): String {
        val dir = getTlcImagesDir(context)
        val sanitizedPlateId = plateId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val fileName = "tlc_plate_${sanitizedPlateId}_${System.currentTimeMillis()}.jpg"
        val destFile = File(dir, fileName)

        val scaled = downscaleIfNeeded(bitmap, maxDimensionPx)
        FileOutputStream(destFile).use { out ->
            scaled.compress(
                Bitmap.CompressFormat.JPEG,
                jpegQuality.coerceIn(50, 100),
                out
            )
            out.flush()
        }
        return destFile.absolutePath
    }

    /**
     * Loads a [Bitmap] from a local [imagePath] stored in `tlc_images`.
     */
    fun loadBitmap(imagePath: String?): Bitmap? {
        if (imagePath.isNullOrBlank()) return null
        return try {
            val file = File(imagePath)
            if (!file.exists() || !file.isFile) return null
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Deletes a single TLC plate image file from local storage if it exists.
     *
     * @return `true` if the file existed and was deleted, `false` otherwise.
     */
    fun deleteImageFile(imagePath: String?): Boolean {
        if (imagePath.isNullOrBlank()) return false
        return try {
            val file = File(imagePath)
            if (file.exists() && file.isFile) {
                file.delete()
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Deletes all local image files associated with the given collection of [TlcPlateEntry] records.
     *
     * @return Number of image files deleted.
     */
    fun deleteImagesForPlates(plates: Collection<TlcPlateEntry>): Int {
        var deletedCount = 0
        plates.forEach { plate ->
            if (deleteImageFile(plate.imagePath)) {
                deletedCount++
            }
        }
        return deletedCount
    }

    /**
     * Removes any orphaned files inside `context.filesDir/tlc_images/` that are not referenced
     * by [activeImagePaths].
     */
    fun cleanupOrphanedImages(context: Context, activeImagePaths: Set<String>): Int {
        val dir = getTlcImagesDir(context)
        val canonicalActive = activeImagePaths.mapNotNull { path ->
            runCatching { File(path).canonicalPath }.getOrNull()
        }.toSet()

        var deleted = 0
        dir.listFiles()?.forEach { file ->
            if (file.isFile) {
                val canonical = runCatching { file.canonicalPath }.getOrNull()
                if (canonical != null && canonical !in canonicalActive) {
                    if (file.delete()) {
                        deleted++
                    }
                }
            }
        }
        return deleted
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimensionPx: Int): Int {
        var inSampleSize = 1
        val longestSide = max(width, height)
        if (longestSide > maxDimensionPx) {
            val halfSide = longestSide / 2
            while ((halfSide / inSampleSize) >= maxDimensionPx) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val longestSide = max(width, height)
        if (longestSide <= maxDimensionPx || maxDimensionPx <= 0) {
            return bitmap
        }
        val scale = maxDimensionPx.toFloat() / longestSide.toFloat()
        val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }
}
