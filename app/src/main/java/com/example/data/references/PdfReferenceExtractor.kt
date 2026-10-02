package com.example.data.references

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.regex.Pattern

/**
 * Result data class containing extracted bibliographic metadata and the entire text.
 */
data class ExtractedPdfData(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val authors: String,
    val journal: String,
    val year: String,
    val doi: String,
    val pageCount: Int,
    val fullText: String,
    val fileSizeFormatted: String,
    val localFilePath: String
)

/**
 * Mendeley-style PDF text and metadata extractor.
 * Uses native PDFBox-Android to parse PDF metadata headers and extract
 * the complete text stream for Room FTS indexing.
 */
object PdfReferenceExtractor {

    @Volatile
    private var isInitialized = false

    private fun ensureInitialized(context: Context) {
        if (!isInitialized) {
            synchronized(this) {
                if (!isInitialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    isInitialized = true
                }
            }
        }
    }

    /**
     * Parses a PDF from a given [Uri], extracts all available metadata and full text,
     * caches a local copy in internal storage, and returns [ExtractedPdfData].
     */
    suspend fun extractFromUri(
        context: Context,
        uri: Uri,
        folderId: String? = null
    ): Result<ExtractedPdfData> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized(context)

            // 1. Resolve original display name & size
            var originalFileName = "paper_${System.currentTimeMillis()}.pdf"
            var fileSizeBytes = 0L

            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        cursor.getString(nameIndex)?.let { originalFileName = it }
                    }
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex != -1) {
                        fileSizeBytes = cursor.getLong(sizeIndex)
                    }
                }
            }

            // 2. Persist local copy in internal storage
            val safeName = originalFileName.replace(Regex("[^a-zA-Z0-9.-]"), "_")
            val targetDir = File(context.filesDir, "scientific_references").apply { mkdirs() }
            val localFile = File(targetDir, "${System.currentTimeMillis()}_$safeName")

            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                localFile.outputStream().use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            } ?: throw IllegalStateException("Could not open input stream for URI: $uri")

            if (fileSizeBytes <= 0L) {
                fileSizeBytes = localFile.length()
            }
            val formattedSize = formatFileSize(fileSizeBytes)

            // 3. Load PDF via PDFBox and extract full text + metadata
            PDDocument.load(localFile).use { document ->
                val pageCount = document.numberOfPages
                val info = document.documentInformation

                // Extract complete text stream using PDFTextStripper
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                }
                val fullText = stripper.getText(document).orEmpty()

                // Extract or infer Title
                val rawTitle = info?.title?.trim()
                val title = if (!rawTitle.isNullOrBlank() && !rawTitle.equals("untitled", ignoreCase = true)) {
                    cleanMetadataString(rawTitle)
                } else {
                    inferTitleFromText(fullText, originalFileName)
                }

                // Extract or infer Authors
                val rawAuthor = info?.author?.trim()
                val authors = if (!rawAuthor.isNullOrBlank()) {
                    cleanMetadataString(rawAuthor)
                } else {
                    inferAuthorsFromText(fullText)
                }

                // Extract DOI and Year using regex heuristics
                val doi = extractDoi(fullText)
                val year = extractYear(info?.creationDate?.time?.toString(), fullText)
                val journal = inferJournal(info?.subject, fullText)

                ExtractedPdfData(
                    title = title,
                    authors = authors,
                    journal = journal,
                    year = year,
                    doi = doi,
                    pageCount = pageCount,
                    fullText = fullText,
                    fileSizeFormatted = formattedSize,
                    localFilePath = localFile.absolutePath
                )
            }
        }
    }

    private fun inferTitleFromText(fullText: String, fallbackFileName: String): String {
        val lines = fullText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && it.length > 5 }

        // Scientific papers usually have the title in the first 1-3 lines before authors/abstract
        for (line in lines.take(6)) {
            // Skip common headers or DOI lines
            if (line.startsWith("http", ignoreCase = true) ||
                line.contains("doi:", ignoreCase = true) ||
                line.contains("ISSN", ignoreCase = true) ||
                line.contains("Volume", ignoreCase = true) ||
                line.length < 10
            ) {
                continue
            }
            return line.take(180)
        }

        return fallbackFileName.substringBeforeLast(".")
            .replace("_", " ")
            .replace("-", " ")
            .trim()
    }

    private fun inferAuthorsFromText(fullText: String): String {
        // Look for common patterns near beginning of document
        val lines = fullText.lines().map { it.trim() }.filter { it.isNotBlank() }
        for (i in 1..lines.take(8).lastIndex) {
            val line = lines[i]
            if (line.contains("Department of", ignoreCase = true) ||
                line.contains("University", ignoreCase = true) ||
                line.contains("Abstract", ignoreCase = true)
            ) {
                // Preceding line often contains authors
                val candidate = lines.getOrNull(i - 1)
                if (candidate != null && candidate.length in 5..120 && candidate.any { it == ',' || it == '&' }) {
                    return candidate
                }
            }
        }
        return "Unknown Authors"
    }

    private fun extractDoi(text: String): String {
        val doiPattern = Pattern.compile("10\\.\\d{4,9}/[-._;()/:A-Za-z0-9]+")
        val matcher = doiPattern.matcher(text)
        return if (matcher.find()) matcher.group(0).orEmpty() else ""
    }

    private fun extractYear(creationDateStr: String?, text: String): String {
        if (!creationDateStr.isNullOrBlank()) {
            val yearMatcher = Pattern.compile("\\b(19|20)\\d{2}\\b").matcher(creationDateStr)
            if (yearMatcher.find()) return yearMatcher.group(0)
        }
        val firstPage = text.take(2000)
        val yearMatcher = Pattern.compile("\\b(19|20)\\d{2}\\b").matcher(firstPage)
        return if (yearMatcher.find()) yearMatcher.group(0) else ""
    }

    private fun inferJournal(subject: String?, text: String): String {
        if (!subject.isNullOrBlank() && subject.length < 80) {
            return subject.trim()
        }
        val firstPart = text.take(1500)
        val journals = listOf(
            "J. Am. Chem. Soc.", "ACS Catalysis", "Nature", "Science",
            "Angew. Chem. Int. Ed.", "Anal. Chem.", "J. Org. Chem.",
            "Chemical Science", "Nature Chemistry", "Org. Lett."
        )
        for (j in journals) {
            if (firstPart.contains(j, ignoreCase = true)) {
                return j
            }
        }
        return ""
    }

    private fun cleanMetadataString(s: String): String {
        return s.replace("\n", " ")
            .replace("\r", " ")
            .replace("\\s+".toRegex(), " ")
            .trim()
    }

    private fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            "%.1f MB".format(mb)
        } else {
            val kb = bytes / 1024.0
            "%.0f KB".format(kb)
        }
    }
}
