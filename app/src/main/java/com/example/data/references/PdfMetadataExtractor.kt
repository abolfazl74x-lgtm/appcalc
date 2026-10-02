package com.example.data.references

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/**
 * Extracted bibliographic metadata and page-by-page text for page-level search indexing.
 */
data class ExtractedReferenceMetadata(
    val title: String,
    val authors: String,
    val journal: String,
    val year: String,
    val doi: String,
    val pages: List<ExtractedPdfPage>,
    val pageCount: Int,
    val isCrossRefMatch: Boolean
)

/**
 * Mendeley-style scientific PDF metadata extractor and text indexing engine.
 *
 * Architecture:
 * 1. Multi-page text extraction via PdfBox-Android (all pages for FTS, pages 1-2 for metadata).
 * 2. Primary DOI detection via regular expression matching on Pages 1-2.
 * 3. CrossRef REST API client querying metadata by DOI (title, authors, container-title/journal, year).
 * 4. Fallback heuristics (embedded metadata dictionary, top-line heuristics, and font-size analysis).
 */
class PdfMetadataExtractor(private val context: Context) {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    init {
        try {
            PDFBoxResourceLoader.init(context.applicationContext)
        } catch (t: Throwable) {
            Log.w(TAG, "PDFBoxResourceLoader warning: ${t.message}")
        }
    }

    /**
     * Extracts full-text content for FTS indexing and bibliographic metadata for reference cards.
     */
    suspend fun extract(uri: Uri): Result<ExtractedReferenceMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = queryDisplayName(uri) ?: "document_${System.currentTimeMillis()}.pdf"

            // Step 1: Stage sequential SAF stream to a temporary disk file for random access
            val tempFile = File(context.cacheDir, "metadata_stage_${System.currentTimeMillis()}.pdf")
            try {
                val inputStream: InputStream = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalArgumentException("Cannot open stream for URI: $uri")

                inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                // Step 2: Load document and extract text
                PDDocument.load(tempFile).use { document ->
                    val totalPages = document.numberOfPages
                    val docInfo = document.documentInformation

                    // 2a. Specifically extract Pages 1 and 2 for DOI & metadata analysis
                    val pages1And2Text = extractPagesText(document, startPage = 1, endPage = minOf(2, totalPages))

                    // 2b. Extract each page as a discrete ExtractedPdfPage for page-level FTS indexing
                    val extractedPages = extractAllPages(document, totalPages)

                    // Step 3: DOI Detection (Primary Strategy)
                    val detectedDoi = detectDoi(pages1And2Text)
                    Log.d(TAG, "Detected DOI: '$detectedDoi' in $fileName")

                    // Step 4: CrossRef API Integration (if DOI exists)
                    var crossRefMetadata: CrossRefResult? = null
                    if (detectedDoi.isNotBlank()) {
                        crossRefMetadata = fetchCrossRefMetadata(detectedDoi)
                    }

                    if (crossRefMetadata != null && crossRefMetadata.title.isNotBlank()) {
                        Log.i(TAG, "Successfully enriched from CrossRef: ${crossRefMetadata.title}")
                        ExtractedReferenceMetadata(
                            title = crossRefMetadata.title,
                            authors = crossRefMetadata.authors.ifBlank { "Unknown Author" },
                            journal = crossRefMetadata.journal,
                            year = crossRefMetadata.year,
                            doi = detectedDoi,
                            pages = extractedPages,
                            pageCount = totalPages,
                            isCrossRefMatch = true
                        )
                    } else {
                        // Step 5: Fallback Heuristic when DOI is absent or CrossRef lookup fails
                        val fallbackMetadata = extractFallbackMetadata(
                            document = document,
                            page1Text = pages1And2Text,
                            fallbackFileName = fileName,
                            docInfoTitle = docInfo?.title,
                            docInfoAuthor = docInfo?.author
                        )

                        ExtractedReferenceMetadata(
                            title = fallbackMetadata.title,
                            authors = fallbackMetadata.authors,
                            journal = fallbackMetadata.journal,
                            year = fallbackMetadata.year,
                            doi = detectedDoi,
                            pages = extractedPages,
                            pageCount = totalPages,
                            isCrossRefMatch = false
                        )
                    }
                }
            } finally {
                if (tempFile.exists()) {
                    tempFile.delete()
                }
            }
        }
    }

    /**
     * Extracts text within a specific page range (inclusive).
     */
    private fun extractPagesText(document: PDDocument, startPage: Int, endPage: Int): String {
        return try {
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
                this.startPage = startPage
                this.endPage = endPage
            }
            stripper.getText(document).orEmpty()
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to extract text for pages $startPage..$endPage: ${e.message}")
            ""
        }
    }

    /**
     * Extracts text page-by-page and sanitizes null characters for SQLite FTS.
     */
    private fun extractAllPages(document: PDDocument, totalPages: Int): List<ExtractedPdfPage> {
        val stripper = PDFTextStripper().apply { sortByPosition = true }
        val pagesList = mutableListOf<ExtractedPdfPage>()

        for (page in 1..totalPages) {
            try {
                stripper.startPage = page
                stripper.endPage = page
                val text = stripper.getText(document).orEmpty()
                val cleanText = text.replace("\u0000", " ").trim()
                if (cleanText.isNotBlank()) {
                    pagesList.add(ExtractedPdfPage(pageNumber = page, text = cleanText))
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Error on page $page: ${e.message}")
            }
        }
        return pagesList
    }

    /**
     * Requirement 2: Exact DOI Regex detection on text of Pages 1-2.
     * Evaluates: /\b(10\.\d{4,9}\/[-._;()/:A-Za-z0-9]+)\b/i
     */
    fun detectDoi(text: String): String {
        if (text.isBlank()) return ""
        val pattern = Pattern.compile("\\b(10\\.\\d{4,9}/[-._;()/:A-Za-z0-9]+)\\b", Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(text)
        if (matcher.find()) {
            val raw = matcher.group(1).orEmpty()
            // Clean common trailing punctuation from bibliography or line endings
            return raw.trimEnd('.', ',', ';', ')', '}', ']')
        }
        return ""
    }

    /**
     * Requirement 3: CrossRef REST API Integration.
     * Fetches metadata from https://api.crossref.org/works/{doi} and parses JSON.
     */
    private suspend fun fetchCrossRefMetadata(doi: String): CrossRefResult? = withContext(Dispatchers.IO) {
        try {
            val encodedDoi = URLEncoder.encode(doi, "UTF-8")
            val url = "https://api.crossref.org/works/$encodedDoi"

            val request = Request.Builder()
                .url(url)
                // Polite pool header per CrossRef API guidelines
                .header("User-Agent", "ScientificReferenceCenter/1.0 (mailto:lab-research@example.com)")
                .header("Accept", "application/json")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                Log.w(TAG, "CrossRef HTTP ${response.code} for DOI: $doi")
                return@withContext null
            }

            val body = response.body?.string() ?: return@withContext null
            val root = JSONObject(body)
            val message = root.optJSONObject("message") ?: return@withContext null

            // 1. Extract Title
            val titleArray = message.optJSONArray("title")
            val title = if (titleArray != null && titleArray.length() > 0) {
                cleanMetadata(titleArray.optString(0))
            } else ""

            // 2. Extract Authors into a single formatted string
            val authorsList = mutableListOf<String>()
            val authorArray = message.optJSONArray("author")
            if (authorArray != null) {
                for (i in 0 until authorArray.length()) {
                    val aObj = authorArray.optJSONObject(i) ?: continue
                    val given = aObj.optString("given", "").trim()
                    val family = aObj.optString("family", "").trim()
                    val name = when {
                        given.isNotBlank() && family.isNotBlank() -> "$given $family"
                        family.isNotBlank() -> family
                        given.isNotBlank() -> given
                        else -> aObj.optString("name", "").trim()
                    }
                    if (name.isNotBlank()) {
                        authorsList.add(name)
                    }
                }
            }
            val formattedAuthors = authorsList.joinToString(", ")

            // 3. Extract Journal / Container Title
            val containerArray = message.optJSONArray("container-title")
            val journal = if (containerArray != null && containerArray.length() > 0) {
                cleanMetadata(containerArray.optString(0))
            } else ""

            // 4. Extract Publication Year
            var year = ""
            val publishedPrint = message.optJSONObject("published-print")
            val publishedOnline = message.optJSONObject("published-online")
            val issued = message.optJSONObject("issued")

            val targetDateObj = publishedPrint ?: publishedOnline ?: issued
            val dateParts = targetDateObj?.optJSONArray("date-parts")
            if (dateParts != null && dateParts.length() > 0) {
                val firstDatePart = dateParts.optJSONArray(0)
                if (firstDatePart != null && firstDatePart.length() > 0) {
                    year = firstDatePart.optInt(0).toString()
                }
            }

            CrossRefResult(
                title = title,
                authors = formattedAuthors,
                journal = journal,
                year = year
            )
        } catch (e: Throwable) {
            Log.w(TAG, "Error fetching from CrossRef for DOI $doi: ${e.message}")
            null
        }
    }

    /**
     * Requirement 4: Fallback Heuristics.
     *
     * =========================================================================
     * FONT-SIZE HEURISTIC EXPLANATION (When no DOI is found):
     * =========================================================================
     * In academic research papers, document titles are formatted in the largest
     * font point size on Page 1 (e.g., 18pt–24pt), positioned in the upper half
     * before the author list and abstract (typically 10pt–12pt).
     *
     * How to implement this in PdfBox-Android:
     * 1. Subclass `PDFTextStripper` (see [FontSizeTitleExtractor] below).
     * 2. Override `processTextPosition(text: TextPosition)`.
     * 3. For Page 1 (`getCurrentPageNo() == 1`), evaluate `text.fontSizeInPt`.
     * 4. Record the glyphs associated with the highest font size into a buffer.
     * 5. The largest text run in the top half of the page is selected as the Title.
     * 6. The immediately subsequent text run (with smaller font size, e.g. 11pt)
     *    located prior to the "Abstract" heading is extracted as the Authors.
     * =========================================================================
     */
    private fun extractFallbackMetadata(
        document: PDDocument,
        page1Text: String,
        fallbackFileName: String,
        docInfoTitle: String?,
        docInfoAuthor: String?
    ): FallbackResult {
        // Attempt Font-Size Heuristic on Page 1 first
        val fontSizeTitle = try {
            val titleExtractor = FontSizeTitleExtractor()
            titleExtractor.extractLargestTextOnPage1(document)
        } catch (_: Throwable) {
            ""
        }

        // Title Selection Hierarchy:
        // 1. Font-size heuristic title (if length is plausible for an article title)
        // 2. Embedded PDF Document Information title (if not generic/empty)
        // 3. First non-metadata line from page 1
        // 4. File name
        val title = when {
            fontSizeTitle.isNotBlank() && fontSizeTitle.length in 10..250 -> fontSizeTitle
            !docInfoTitle.isNullOrBlank() && !docInfoTitle.equals("untitled", ignoreCase = true) -> cleanMetadata(docInfoTitle)
            else -> inferTitleFromText(page1Text, fallbackFileName)
        }

        val authors = if (!docInfoAuthor.isNullOrBlank()) {
            cleanMetadata(docInfoAuthor)
        } else {
            inferAuthorsFromText(page1Text)
        }

        val year = extractYearFromText(page1Text)
        val journal = inferJournalFromText(page1Text)

        return FallbackResult(
            title = title,
            authors = authors,
            journal = journal,
            year = year
        )
    }

    private fun inferTitleFromText(text: String, fallbackFileName: String): String {
        val lines = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && it.length in 8..220 }
            .filter { line ->
                !line.startsWith("http", ignoreCase = true) &&
                !line.startsWith("doi:", ignoreCase = true) &&
                !line.contains("ISSN", ignoreCase = true) &&
                !line.contains("Vol.", ignoreCase = true)
            }
        return lines.firstOrNull() ?: fallbackFileName.substringBeforeLast(".")
            .replace("_", " ").replace("-", " ").trim()
    }

    private fun inferAuthorsFromText(text: String): String {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        for (i in 1..minOf(10, lines.lastIndex)) {
            val line = lines[i]
            if (line.contains("Department", ignoreCase = true) ||
                line.contains("University", ignoreCase = true) ||
                line.contains("Abstract", ignoreCase = true)
            ) {
                val candidate = lines.getOrNull(i - 1)
                if (candidate != null && candidate.length in 4..140 && (candidate.contains(",") || candidate.contains("&"))) {
                    return candidate
                }
            }
        }
        return "Unknown Author"
    }

    private fun extractYearFromText(text: String): String {
        val matcher = Pattern.compile("\\b(19|20)\\d{2}\\b").matcher(text.take(2000))
        return if (matcher.find()) matcher.group(0).orEmpty() else ""
    }

    private fun inferJournalFromText(text: String): String {
        val sample = text.take(1500)
        val knownJournals = listOf(
            "Nature", "Science", "Cell", "ACS Nano", "J. Am. Chem. Soc.",
            "Chemical Science", "Angewandte Chemie", "Advanced Materials",
            "Physical Review Letters", "Biomaterials", "Polymer Chemistry"
        )
        for (j in knownJournals) {
            if (sample.contains(j, ignoreCase = true)) return j
        }
        return ""
    }

    private fun cleanMetadata(value: String): String {
        return value.replace("\r", " ").replace("\n", " ").replace("\\s+".toRegex(), " ").trim()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx != -1) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private data class CrossRefResult(
        val title: String,
        val authors: String,
        val journal: String,
        val year: String
    )

    private data class FallbackResult(
        val title: String,
        val authors: String,
        val journal: String,
        val year: String
    )

    companion object {
        private const val TAG = "PdfMetadataExtractor"
    }
}

/**
 * Concrete PdfBox-Android Font-Size Title Extractor.
 *
 * Scans Page 1 text positions and accumulates glyphs formatted with the maximum font size
 * to identify academic titles formatted with dominant display typefaces.
 */
class FontSizeTitleExtractor : PDFTextStripper() {

    private var maxFontSize = 0f
    private val largestTextRuns = mutableListOf<Pair<Float, String>>()
    private val currentRunBuilder = StringBuilder()
    private var currentRunFontSize = 0f

    init {
        sortByPosition = true
        startPage = 1
        endPage = 1
    }

    fun extractLargestTextOnPage1(document: PDDocument): String {
        maxFontSize = 0f
        largestTextRuns.clear()
        currentRunBuilder.clear()
        currentRunFontSize = 0f

        getText(document)
        flushCurrentRun()

        // Filter text runs matching the maximum font size (with a 0.5pt tolerance)
        val titleCandidates = largestTextRuns.filter { it.first >= maxFontSize - 0.5f }
            .map { it.second.trim() }
            .filter { it.length > 5 && !it.startsWith("http", ignoreCase = true) }

        return titleCandidates.joinToString(" ").replace("\\s+".toRegex(), " ").trim()
    }

    override fun processTextPosition(text: TextPosition) {
        val fontSize = text.fontSizeInPt

        if (fontSize > maxFontSize) {
            maxFontSize = fontSize
        }

        if (Math.abs(fontSize - currentRunFontSize) < 0.5f) {
            currentRunBuilder.append(text.unicode)
        } else {
            flushCurrentRun()
            currentRunFontSize = fontSize
            currentRunBuilder.append(text.unicode)
        }

        super.processTextPosition(text)
    }

    private fun flushCurrentRun() {
        if (currentRunBuilder.isNotBlank()) {
            largestTextRuns.add(Pair(currentRunFontSize, currentRunBuilder.toString()))
            currentRunBuilder.clear()
        }
    }
}
