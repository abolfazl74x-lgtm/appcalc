package com.example.ui.references

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.URLEncoder

/**
 * Data model for academic publisher and indexing database targets.
 */
data class AcademicPublisher(
    val id: String,
    val name: String,
    val shortName: String,
    val domain: String,
    val internalSearchUrl: String,
    val brandColor: Color,
    val category: String,
    val supportsPdfFilter: Boolean = true
)

/**
 * Advanced search operator definition for query construction.
 */
data class SearchOperator(
    val id: String,
    val label: String,
    val operatorSyntax: String,
    val icon: ImageVector,
    val description: String
)

/**
 * Search routing mode.
 */
enum class SearchRoutingMode {
    GOOGLE_SITE_SEARCH,
    INTERNAL_PUBLISHER_SEARCH
}

/**
 * Standalone Online Publisher Search Screen for academic literature retrieval.
 * Constructs advanced targeted Boolean queries and dispatches directly to the device browser.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PublisherSearchScreen(
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scrollState = rememberScrollState()

    // --- Predefined Publishers & Databases ---
    val publishers = remember {
        listOf(
            AcademicPublisher(
                id = "sciencedirect",
                name = "ScienceDirect (Elsevier)",
                shortName = "ScienceDirect",
                domain = "sciencedirect.com",
                internalSearchUrl = "https://www.sciencedirect.com/search?qs=",
                brandColor = Color(0xFFFF6D00),
                category = "Multidisciplinary"
            ),
            AcademicPublisher(
                id = "springer",
                name = "Springer / Nature Link",
                shortName = "Springer",
                domain = "link.springer.com",
                internalSearchUrl = "https://link.springer.com/search?query=",
                brandColor = Color(0xFF005691),
                category = "Multidisciplinary"
            ),
            AcademicPublisher(
                id = "wiley",
                name = "Wiley Online Library",
                shortName = "Wiley",
                domain = "onlinelibrary.wiley.com",
                internalSearchUrl = "https://onlinelibrary.wiley.com/action/doSearch?AllField=",
                brandColor = Color(0xFF003865),
                category = "Multidisciplinary"
            ),
            AcademicPublisher(
                id = "acs",
                name = "ACS Publications (American Chemical Society)",
                shortName = "ACS",
                domain = "pubs.acs.org",
                internalSearchUrl = "https://pubs.acs.org/action/doSearch?AllField=",
                brandColor = Color(0xFF0072CE),
                category = "Chemistry & Materials"
            ),
            AcademicPublisher(
                id = "ieee",
                name = "IEEE Xplore Digital Library",
                shortName = "IEEE Xplore",
                domain = "ieeexplore.ieee.org",
                internalSearchUrl = "https://ieeexplore.ieee.org/search/searchresult.jsp?newsearch=true&queryText=",
                brandColor = Color(0xFF006699),
                category = "Engineering & Physics"
            ),
            AcademicPublisher(
                id = "pubmed",
                name = "PubMed / NCBI (NLM)",
                shortName = "PubMed",
                domain = "pubmed.ncbi.nlm.nih.gov",
                internalSearchUrl = "https://pubmed.ncbi.nlm.nih.gov/?term=",
                brandColor = Color(0xFF20558A),
                category = "Biomedical & Life Sci"
            ),
            AcademicPublisher(
                id = "nature",
                name = "Nature Publishing Group",
                shortName = "Nature",
                domain = "nature.com",
                internalSearchUrl = "https://www.nature.com/search?q=",
                brandColor = Color(0xFFE60000),
                category = "High Impact"
            ),
            AcademicPublisher(
                id = "scholar",
                name = "Google Scholar",
                shortName = "Google Scholar",
                domain = "scholar.google.com",
                internalSearchUrl = "https://scholar.google.com/scholar?q=",
                brandColor = Color(0xFF4285F4),
                category = "Broad Index"
            ),
            AcademicPublisher(
                id = "arxiv",
                name = "arXiv Preprints (Cornell)",
                shortName = "arXiv",
                domain = "arxiv.org",
                internalSearchUrl = "https://arxiv.org/search/?searchtype=all&query=",
                brandColor = Color(0xFFB31B1B),
                category = "Open Preprints"
            )
        )
    }

    // --- Available Boolean & Filetype Operators ---
    val availableOperators = remember {
        listOf(
            SearchOperator(
                id = "pdf",
                label = "PDF Only",
                operatorSyntax = "filetype:pdf",
                icon = Icons.Default.PictureAsPdf,
                description = "Forces direct PDF download and preprints"
            ),
            SearchOperator(
                id = "review",
                label = "Review Articles",
                operatorSyntax = "\"review article\" OR review",
                icon = Icons.Default.RateReview,
                description = "Targets comprehensive review literature"
            ),
            SearchOperator(
                id = "open_access",
                label = "Open Access",
                operatorSyntax = "\"open access\"",
                icon = Icons.Default.LockOpen,
                description = "Prioritizes freely accessible full papers"
            ),
            SearchOperator(
                id = "exact_title",
                label = "In Title",
                operatorSyntax = "allintitle:",
                icon = Icons.Default.Title,
                description = "Keywords must appear in paper headline"
            ),
            SearchOperator(
                id = "recent",
                label = "Recent (2023–2026)",
                operatorSyntax = "2023..2026",
                icon = Icons.Default.CalendarToday,
                description = "Restricts citations to current research"
            )
        )
    }

    // --- State Management ---
    var searchQuery by remember { mutableStateOf("Hydrogel synthesis") }
    var selectedPublisher by remember { mutableStateOf(publishers.first()) }
    val selectedOperators = remember { mutableStateListOf<String>("pdf") }
    var searchRoutingMode by remember { mutableStateOf(SearchRoutingMode.GOOGLE_SITE_SEARCH) }

    // Preset quick topics
    val quickTopics = remember {
        listOf(
            "Hydrogel synthesis",
            "CRISPR Cas9 editing",
            "Perovskite solar efficiency",
            "MOF gas adsorption",
            "Graphene oxide reduction",
            "Lithium sulfur battery"
        )
    }

    // Dynamic URL Construction Logic
    val generatedSearchData = remember(searchQuery, selectedPublisher, selectedOperators.toList(), searchRoutingMode) {
        buildSearchUrl(
            query = searchQuery.trim(),
            publisher = selectedPublisher,
            selectedOperatorIds = selectedOperators,
            operatorsList = availableOperators,
            mode = searchRoutingMode
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Publisher Search",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Advanced Academic Literature Gateway",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("pub_search_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            // Requirement 5: Action Button (Search Online)
            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = {
                            launchBrowser(context, generatedSearchData.finalUrl)
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("pub_search_launch_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (searchRoutingMode == SearchRoutingMode.GOOGLE_SITE_SEARCH) {
                                "Search ${selectedPublisher.shortName} via Google"
                            } else {
                                "Search ${selectedPublisher.shortName} Directly"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // =================================================================
            // 1. Keyword Input (Top)
            // =================================================================
            Column {
                Text(
                    text = "Research Keywords",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("e.g., Hydrogel synthesis, photoredox catalyst...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search text"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pub_search_query_input")
                )

                // Quick Topic Suggestions
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(quickTopics) { topic ->
                        SuggestionChip(
                            onClick = { searchQuery = topic },
                            label = { Text(topic, fontSize = 12.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }
            }

            // =================================================================
            // 2. Search Operators (Row of FilterChips)
            // =================================================================
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Advanced Search Operators",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (selectedOperators.isNotEmpty()) {
                        TextButton(
                            onClick = { selectedOperators.clear() },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Reset", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    availableOperators.forEach { op ->
                        val isSelected = selectedOperators.contains(op.id)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) {
                                    selectedOperators.remove(op.id)
                                } else {
                                    selectedOperators.add(op.id)
                                }
                            },
                            label = { Text(op.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = op.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("pub_op_chip_${op.id}")
                        )
                    }
                }
            }

            // =================================================================
            // 3. Search Mode Toggle (Google Site Search vs Internal Search)
            // =================================================================
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Search Routing Mode",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Mode A: Google Site Search
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { searchRoutingMode = SearchRoutingMode.GOOGLE_SITE_SEARCH }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = searchRoutingMode == SearchRoutingMode.GOOGLE_SITE_SEARCH,
                            onClick = { searchRoutingMode = SearchRoutingMode.GOOGLE_SITE_SEARCH }
                        )
                        Column(modifier = Modifier.padding(start = 6.dp)) {
                            Text(
                                text = "Mode A: Google Site Search (Recommended)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Queries Google with 'site:${selectedPublisher.domain}' + operators (best for uncovering direct PDFs and deep full-text articles)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 6.dp)
                    )

                    // Mode B: Internal Publisher Search
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { searchRoutingMode = SearchRoutingMode.INTERNAL_PUBLISHER_SEARCH }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = searchRoutingMode == SearchRoutingMode.INTERNAL_PUBLISHER_SEARCH,
                            onClick = { searchRoutingMode = SearchRoutingMode.INTERNAL_PUBLISHER_SEARCH }
                        )
                        Column(modifier = Modifier.padding(start = 6.dp)) {
                            Text(
                                text = "Mode B: Native Publisher Search",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Routes directly to ${selectedPublisher.shortName}'s built-in search engine",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // =================================================================
            // 4. Publisher Selection (Grid / Cards)
            // =================================================================
            Column {
                Text(
                    text = "Select Publisher / Database",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    publishers.forEach { publisher ->
                        val isSelected = selectedPublisher.id == publisher.id
                        val animatedBorder by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            label = "border"
                        )
                        val animatedBg by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface,
                            label = "bg"
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = animatedBg,
                            border = BorderStroke(if (isSelected) 2.dp else 1.dp, animatedBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedPublisher = publisher }
                                .testTag("pub_select_${publisher.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = publisher.brandColor.copy(alpha = 0.2f),
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = publisher.shortName.take(1),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = publisher.brandColor
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = publisher.shortName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = publisher.domain,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // 5. Live Query & URL Preview Box
            // =================================================================
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Generated Search String",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(generatedSearchData.finalUrl))
                                Toast.makeText(context, "URL copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy URL",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = generatedSearchData.displayQuery,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Target URL: ${generatedSearchData.finalUrl.take(70)}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Result data class containing display query and final encoded browser URL.
 */
data class BuiltSearchUrl(
    val displayQuery: String,
    val finalUrl: String
)

/**
 * Builder logic that constructs targeted search strings and URLs.
 */
fun buildSearchUrl(
    query: String,
    publisher: AcademicPublisher,
    selectedOperatorIds: List<String>,
    operatorsList: List<SearchOperator>,
    mode: SearchRoutingMode
): BuiltSearchUrl {
    val cleanKeyword = query.ifBlank { "scientific research" }

    // Collect active syntax snippets
    val operatorSyntaxes = selectedOperatorIds.mapNotNull { opId ->
        operatorsList.find { it.id == opId }?.operatorSyntax
    }

    return when (mode) {
        SearchRoutingMode.GOOGLE_SITE_SEARCH -> {
            // Google site search format:
            // "Keyword" site:sciencedirect.com filetype:pdf [other operators]
            val queryParts = mutableListOf<String>()
            if (selectedOperatorIds.contains("exact_title")) {
                queryParts.add("allintitle:\"$cleanKeyword\"")
            } else {
                queryParts.add("\"$cleanKeyword\"")
            }

            queryParts.add("site:${publisher.domain}")

            // Add other operators (skip exact_title as it's already integrated)
            operatorSyntaxes.forEach { op ->
                if (!op.startsWith("allintitle:")) {
                    queryParts.add(op)
                }
            }

            val fullQuery = queryParts.joinToString(" ")
            val encodedQuery = URLEncoder.encode(fullQuery, "UTF-8")
            BuiltSearchUrl(
                displayQuery = fullQuery,
                finalUrl = "https://www.google.com/search?q=$encodedQuery"
            )
        }

        SearchRoutingMode.INTERNAL_PUBLISHER_SEARCH -> {
            // Direct publisher search format:
            // Passes keyword and relevant keywords into publisher's search engine
            val extraTerms = mutableListOf<String>()
            if (selectedOperatorIds.contains("review")) {
                extraTerms.add("review")
            }
            if (selectedOperatorIds.contains("open_access")) {
                extraTerms.add("open access")
            }

            val internalTerm = if (extraTerms.isEmpty()) {
                cleanKeyword
            } else {
                "$cleanKeyword ${extraTerms.joinToString(" ")}"
            }

            val encodedTerm = URLEncoder.encode(internalTerm, "UTF-8")
            BuiltSearchUrl(
                displayQuery = "${publisher.shortName} Search: $internalTerm",
                finalUrl = "${publisher.internalSearchUrl}$encodedTerm"
            )
        }
    }
}

/**
 * Dispatches an ACTION_VIEW intent to open the web browser.
 */
private fun launchBrowser(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "No web browser found: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
    }
}
