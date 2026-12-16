package com.example.ui.notebook

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.data.db.BlockType
import com.example.data.db.LabNote
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.URI
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

data class AiFolderExportResult(
    val folderName: String,
    val displayFolderPath: String,
    val totalFiles: Int,
    val imageCount: Int,
    val audioCount: Int,
    val textEntryCount: Int,
    val shareUris: List<Uri>,
    val aiPrompt: String
)

/**
 * Isolated, strictly read-only exporter that copies a [LabNote]'s text, images, and audio
 * into a flat, AI-friendly public Downloads folder (`Downloads/LabCalcPro/LabNote_<Title>_<yyyyMMdd_HHmm>/`)
 * along with `00_LabNote_For_AI.txt` and FileProvider URIs for direct multi-file sharing.
 *
 * Original note records and app-internal media files are never moved, renamed, or modified.
 */
class LabNoteAiFolderExporter(private val context: Context) {

    companion object {
        private const val ROOT_SUBFOLDER = "LabCalcPro"
        private const val INDEX_FILE_NAME = "00_LabNote_For_AI.txt"

        const val DEFAULT_AI_PROMPT: String =
            "I have attached my lab notebook file (00_LabNote_For_AI.txt) along with its numbered images and audio recordings in chronological order. " +
                "Please read the text, inspect each numbered image, and listen to each numbered audio recording in order, " +
                "then summarize and rewrite everything into a clear, well-structured laboratory report in the exact same language used in my note and audio recordings."
    }

    private data class TimelineMediaItem(
        val indexNumber: Int,
        val timestampLabel: String,
        val blockType: BlockType,
        val exportedFileName: String,
        val sourceUri: String,
        val mimeType: String,
        val caption: String = ""
    )

    private data class TimelineEntry(
        val indexNumber: Int,
        val timestampLabel: String,
        val blockType: BlockType,
        val exportedFileName: String? = null,
        val textContent: String = ""
    )

    fun exportToAiFolder(note: LabNote): AiFolderExportResult {
        val zone = ZoneId.systemDefault()
        val nowInstant = Instant.now()
        val folderTimestamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm", Locale.US)
            .withZone(zone)
            .format(nowInstant)

        val safeTitle = sanitizeForFolderName(note.title)
        val folderName = "LabNote_${safeTitle}_${folderTimestamp}"
        val relativeDownloadsPath = "${Environment.DIRECTORY_DOWNLOADS}/$ROOT_SUBFOLDER/$folderName"
        val displayFolderPath = "Downloads/$ROOT_SUBFOLDER/$folderName"

        val entryTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US).withZone(zone)
        val noteDateFormatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withZone(zone)
        val noteDateStr = try {
            noteDateFormatter.format(Instant.ofEpochMilli(note.timestamp))
        } catch (_: Exception) {
            noteDateFormatter.format(nowInstant)
        }

        // Dedicated temporary staging directory inside cacheDir for FileProvider multi-file sharing
        // (isolated from cacheDir/exports used by existing ZIP/MD/HTML exporters).
        val aiStagingRoot = File(context.cacheDir, "ai_folder_exports").apply { mkdirs() }
        // Clean previous temporary staging folders to prevent unbounded cache growth
        aiStagingRoot.listFiles()?.forEach { old ->
            if (old.isDirectory) old.deleteRecursively() else old.delete()
        }
        val stagingDir = File(aiStagingRoot, folderName).apply { mkdirs() }

        val timelineEntries = mutableListOf<TimelineEntry>()
        val mediaItemsToExport = mutableListOf<TimelineMediaItem>()

        var nextIndex = 1
        var imageCount = 0
        var audioCount = 0
        var textCount = 0

        note.blocks.forEach { block ->
            val timeLabel = formatBlockTime(block.timestamp, entryTimeFormatter)

            when (block.type) {
                BlockType.TEXT -> {
                    val trimmed = block.textContent.trim()
                    if (trimmed.isNotEmpty()) {
                        timelineEntries.add(
                            TimelineEntry(
                                indexNumber = nextIndex,
                                timestampLabel = timeLabel,
                                blockType = BlockType.TEXT,
                                textContent = trimmed
                            )
                        )
                        nextIndex++
                        textCount++
                    }
                }

                BlockType.IMAGE -> {
                    val uris = block.getAllImageUris()
                    val caption = block.textContent.trim()
                    uris.forEachIndexed { idx, uriStr ->
                        val ext = resolveExtension(uriStr, fallback = "jpg")
                        val prefix = String.format(Locale.US, "%02d", nextIndex)
                        val fileName = "${prefix}_image.$ext"
                        val mime = resolveMimeType(ext, isAudio = false)

                        val stagedFile = File(stagingDir, fileName)
                        if (copyReadOnlyToFile(uriStr, stagedFile)) {
                            mediaItemsToExport.add(
                                TimelineMediaItem(
                                    indexNumber = nextIndex,
                                    timestampLabel = timeLabel,
                                    blockType = BlockType.IMAGE,
                                    exportedFileName = fileName,
                                    sourceUri = uriStr,
                                    mimeType = mime,
                                    caption = if (idx == uris.lastIndex) caption else ""
                                )
                            )
                            timelineEntries.add(
                                TimelineEntry(
                                    indexNumber = nextIndex,
                                    timestampLabel = timeLabel,
                                    blockType = BlockType.IMAGE,
                                    exportedFileName = fileName,
                                    textContent = if (idx == uris.lastIndex) caption else ""
                                )
                            )
                            nextIndex++
                            imageCount++
                        }
                    }
                }

                BlockType.AUDIO -> {
                    val audioUriStr = block.mediaUri
                    if (!audioUriStr.isNullOrBlank()) {
                        val ext = resolveExtension(audioUriStr, fallback = "m4a")
                        val prefix = String.format(Locale.US, "%02d", nextIndex)
                        val fileName = "${prefix}_audio.$ext"
                        val mime = resolveMimeType(ext, isAudio = true)

                        val stagedFile = File(stagingDir, fileName)
                        if (copyReadOnlyToFile(audioUriStr, stagedFile)) {
                            mediaItemsToExport.add(
                                TimelineMediaItem(
                                    indexNumber = nextIndex,
                                    timestampLabel = timeLabel,
                                    blockType = BlockType.AUDIO,
                                    exportedFileName = fileName,
                                    sourceUri = audioUriStr,
                                    mimeType = mime
                                )
                            )
                            timelineEntries.add(
                                TimelineEntry(
                                    indexNumber = nextIndex,
                                    timestampLabel = timeLabel,
                                    blockType = BlockType.AUDIO,
                                    exportedFileName = fileName
                                )
                            )
                            nextIndex++
                            audioCount++
                        }
                    }
                }
            }
        }

        // Build UTF-8 00_LabNote_For_AI.txt content (supports English, Persian/RTL, and Unicode)
        val indexTextContent = buildIndexText(
            noteTitle = note.title.ifBlank { "Untitled Note" },
            noteDateStr = noteDateStr,
            displayFolderPath = displayFolderPath,
            timelineEntries = timelineEntries,
            textCount = textCount,
            imageCount = imageCount,
            audioCount = audioCount
        )

        val stagedIndexFile = File(stagingDir, INDEX_FILE_NAME)
        stagedIndexFile.writeBytes(indexTextContent.toByteArray(StandardCharsets.UTF_8))

        // Write flat folder contents to public Downloads/LabCalcPro/<folderName>/
        val shareFilesInOrder = mutableListOf<File>()
        writeFileToPublicDownloads(
            sourceFile = stagedIndexFile,
            fileName = INDEX_FILE_NAME,
            mimeType = "text/plain",
            relativeDownloadsPath = relativeDownloadsPath,
            folderName = folderName
        )
        shareFilesInOrder.add(stagedIndexFile)

        mediaItemsToExport.forEach { item ->
            val stagedMedia = File(stagingDir, item.exportedFileName)
            if (stagedMedia.exists()) {
                writeFileToPublicDownloads(
                    sourceFile = stagedMedia,
                    fileName = item.exportedFileName,
                    mimeType = item.mimeType,
                    relativeDownloadsPath = relativeDownloadsPath,
                    folderName = folderName
                )
                shareFilesInOrder.add(stagedMedia)
            }
        }

        val authority = "${context.packageName}.fileprovider"
        val shareUris = shareFilesInOrder.map { file ->
            FileProvider.getUriForFile(context, authority, file)
        }

        return AiFolderExportResult(
            folderName = folderName,
            displayFolderPath = displayFolderPath,
            totalFiles = shareFilesInOrder.size,
            imageCount = imageCount,
            audioCount = audioCount,
            textEntryCount = textCount,
            shareUris = shareUris,
            aiPrompt = DEFAULT_AI_PROMPT
        )
    }

    /**
     * Builds an [Intent.ACTION_SEND_MULTIPLE] chooser intent that attaches all exported files
     * directly using [FileProvider] URIs without zipping.
     */
    fun createShareMultipleIntent(result: AiFolderExportResult): Intent {
        val urisArrayList = ArrayList(result.shareUris)
        val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, urisArrayList)
            putExtra(Intent.EXTRA_SUBJECT, result.folderName)
            putExtra(Intent.EXTRA_TEXT, result.aiPrompt)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

            // Attach ClipData so Android reliably grants URI read permissions to all items
            if (urisArrayList.isNotEmpty()) {
                val clip = ClipData.newUri(context.contentResolver, result.folderName, urisArrayList[0])
                for (i in 1 until urisArrayList.size) {
                    clip.addItem(ClipData.Item(urisArrayList[i]))
                }
                clipData = clip
            }
        }
        return Intent.createChooser(sendIntent, "Share LabNote Files to AI App")
    }

    private fun buildIndexText(
        noteTitle: String,
        noteDateStr: String,
        displayFolderPath: String,
        timelineEntries: List<TimelineEntry>,
        textCount: Int,
        imageCount: Int,
        audioCount: Int
    ): String = buildString {
        appendLine("============================================================")
        appendLine("AI INSTRUCTIONS")
        appendLine("============================================================")
        appendLine("Please read the lab note text below, inspect all numbered image files,")
        appendLine("and listen to all numbered audio files in strict chronological order.")
        appendLine("Each numbered file in this folder matches its entry in the timeline.")
        appendLine("Summarize or rewrite the experiment into a clear, well-structured lab report")
        appendLine("in the exact same language used in the note and audio recordings.")
        appendLine()
        appendLine("============================================================")
        appendLine("NOTE METADATA")
        appendLine("============================================================")
        appendLine("Title: $noteTitle")
        appendLine("Date: $noteDateStr")
        appendLine("Total Entries: ${timelineEntries.size} (Text: $textCount, Images: $imageCount, Audio: $audioCount)")
        appendLine("Folder: $displayFolderPath")
        appendLine()
        appendLine("============================================================")
        appendLine("CHRONOLOGICAL TIMELINE")
        appendLine("============================================================")
        if (timelineEntries.isEmpty()) {
            appendLine("(No content entries recorded in this note.)")
        } else {
            timelineEntries.forEach { entry ->
                val idxStr = String.format(Locale.US, "%02d", entry.indexNumber)
                when (entry.blockType) {
                    BlockType.IMAGE -> {
                        appendLine("[$idxStr | ${entry.timestampLabel}] Image: ${entry.exportedFileName}")
                        if (entry.textContent.isNotBlank()) {
                            appendLine("Caption: ${entry.textContent}")
                        }
                        appendLine()
                    }

                    BlockType.AUDIO -> {
                        appendLine("[$idxStr | ${entry.timestampLabel}] Audio: ${entry.exportedFileName}")
                        appendLine()
                    }

                    BlockType.TEXT -> {
                        appendLine("[$idxStr | ${entry.timestampLabel}] Text:")
                        appendLine(entry.textContent)
                        appendLine()
                    }
                }
            }
        }
    }

    private fun writeFileToPublicDownloads(
        sourceFile: File,
        fileName: String,
        mimeType: String,
        relativeDownloadsPath: String,
        folderName: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, relativeDownloadsPath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val itemUri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Could not create MediaStore entry for $fileName")

            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                } ?: throw IllegalStateException("Could not open output stream for $fileName")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(itemUri, doneValues, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(itemUri, null, null) }
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetDir = File(File(publicDownloads, ROOT_SUBFOLDER), folderName).apply { mkdirs() }
            val destFile = File(targetDir, fileName)
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    private fun copyReadOnlyToFile(uriString: String, destFile: File): Boolean {
        return try {
            openReadOnlyInputStream(uriString)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
                true
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    private fun openReadOnlyInputStream(uriString: String): InputStream? {
        if (uriString.startsWith("/")) {
            val directFile = File(uriString)
            return if (directFile.exists() && directFile.isFile) FileInputStream(directFile) else null
        }

        val parsedUri = Uri.parse(uriString)
        if (parsedUri.scheme.equals("file", ignoreCase = true)) {
            val fromPath = parsedUri.path?.let { File(it) }
            if (fromPath != null && fromPath.exists() && fromPath.isFile) {
                return FileInputStream(fromPath)
            }
            val fromJavaUri = runCatching { File(URI(uriString)) }.getOrNull()
            if (fromJavaUri != null && fromJavaUri.exists() && fromJavaUri.isFile) {
                return FileInputStream(fromJavaUri)
            }
        }

        return context.contentResolver.openInputStream(parsedUri)
    }

    private fun formatBlockTime(rawTimestamp: String?, formatter: DateTimeFormatter): String {
        if (rawTimestamp.isNullOrBlank()) return "Unknown Time"
        return try {
            formatter.format(Instant.parse(rawTimestamp))
        } catch (_: Exception) {
            rawTimestamp.toLongOrNull()?.let { millis ->
                runCatching { formatter.format(Instant.ofEpochMilli(millis)) }.getOrNull()
            } ?: rawTimestamp
        }
    }

    private fun sanitizeForFolderName(rawTitle: String): String {
        val cleaned = rawTitle
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]+"), "_")
            .replace(Regex("\\s+"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(36)
        return cleaned.ifBlank { "Untitled" }
    }

    private fun resolveExtension(uriString: String, fallback: String): String {
        val parsed = Uri.parse(uriString)
        val path = parsed.path
        if (!path.isNullOrBlank()) {
            val dotIdx = path.lastIndexOf('.')
            if (dotIdx != -1 && dotIdx < path.lastIndex) {
                val rawExt = path.substring(dotIdx + 1)
                    .lowercase(Locale.US)
                    .filter { it.isLetterOrDigit() }
                if (rawExt.length in 2..5) {
                    return rawExt
                }
            }
        }
        val mime = runCatching { context.contentResolver.getType(parsed) }.getOrNull()
        val fromMime = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        return fromMime?.lowercase(Locale.US)?.takeIf { it.isNotBlank() } ?: fallback
    }

    private fun resolveMimeType(ext: String, isAudio: Boolean): String {
        return when (ext.lowercase(Locale.US)) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "heic", "heif" -> "image/heic"
            "bmp" -> "image/bmp"
            "m4a", "mp4" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg", "oga" -> "audio/ogg"
            "3gp", "3gpp" -> "audio/3gpp"
            "aac" -> "audio/aac"
            "amr" -> "audio/amr"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase(Locale.US))
                ?: if (isAudio) "audio/*" else "image/*"
        }
    }
}
