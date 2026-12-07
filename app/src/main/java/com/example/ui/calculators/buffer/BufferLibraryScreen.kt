package com.example.ui.calculators.buffer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.sin

private enum class BufferLibraryFilter(val label: String) {
    ALL("All Sections"),
    SIMPLE("Simple (H-H)"),
    COMPLEX("Complex & Bio")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BufferLibraryScreen(
    onNavigateToCalculator: (String) -> Unit,
    onBack: () -> Unit
) {
    var showTheorySheet by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(BufferLibraryFilter.ALL) }
    var showAllSimpleBuffers by remember { mutableStateOf(false) }

    if (showTheorySheet) {
        ModalBottomSheet(onDismissRequest = { showTheorySheet = false }) {
            com.example.ui.components.BufferPhTheoryContent()
        }
    }

    val allSimpleBuffers = remember { BufferViewModel.simpleBufferDatabase }
    val allComplexBuffers = remember { BufferViewModel.complexBufferDatabase }

    val filteredSimple = remember(searchQuery, allSimpleBuffers) {
        val q = searchQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) {
            allSimpleBuffers
        } else {
            allSimpleBuffers.filter {
                it.name.lowercase(Locale.US).contains(q) ||
                    it.componentA.lowercase(Locale.US).contains(q) ||
                    it.componentB.lowercase(Locale.US).contains(q) ||
                    it.id.lowercase(Locale.US).contains(q)
            }
        }
    }

    val filteredComplex = remember(searchQuery, allComplexBuffers) {
        val q = searchQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) {
            allComplexBuffers
        } else {
            allComplexBuffers.filter {
                it.name.lowercase(Locale.US).contains(q) ||
                    it.shortName.lowercase(Locale.US).contains(q) ||
                    it.description.lowercase(Locale.US).contains(q) ||
                    it.id.lowercase(Locale.US).contains(q)
            }
        }
    }

    // Featured top buffers in Section A when unexpanded in "ALL" view so both Section A and Section B are visible without scrolling past 40 items
    val featuredSimpleIds = remember { setOf("popso", "citrate", "tris", "phosphate", "hepes", "acetate") }
    val displayedSimpleBuffers = remember(filteredSimple, selectedFilter, showAllSimpleBuffers, searchQuery) {
        if (selectedFilter == BufferLibraryFilter.SIMPLE || showAllSimpleBuffers || searchQuery.isNotBlank()) {
            filteredSimple
        } else {
            val featured = filteredSimple.filter { it.id in featuredSimpleIds }
            if (featured.isNotEmpty()) featured else filteredSimple.take(6)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Buffer Preparation Library",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Henderson-Hasselbalch & Complex Biological Buffers",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showTheorySheet = true }) {
                        Icon(Icons.Outlined.Info, contentDescription = "Theory")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("buffer_library_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search & Quick Category Filter Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    "Search PBS, McIlvaine, Britton-Robinson, TE, TAE, Tris...",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = "Search buffers")
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("buffer_library_search_input")
                        )

                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("buffer_library_section_filter")
                        ) {
                            BufferLibraryFilter.entries.forEachIndexed { index, filter ->
                                SegmentedButton(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = BufferLibraryFilter.entries.size
                                    ),
                                    modifier = Modifier.testTag("buffer_filter_${filter.name.lowercase()}")
                                ) {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // SECTION A: Simple Buffers (Henderson-Hasselbalch)
            if (selectedFilter != BufferLibraryFilter.COMPLEX && filteredSimple.isNotEmpty()) {
                stickyHeader(key = "header_section_a") {
                    BufferSectionStickyHeader(
                        sectionBadge = "Section A",
                        title = BufferCategorySection.SIMPLE_HH.title,
                        subtitle = BufferCategorySection.SIMPLE_HH.subtitle,
                        countLabel = "${filteredSimple.size} Buffers",
                        isComplexSection = false,
                        modifier = Modifier.testTag("section_header_simple_buffers")
                    )
                }

                items(displayedSimpleBuffers, key = { "simple_${it.id}" }) { buffer ->
                    BufferLibraryItemCard(
                        buffer = buffer,
                        onClick = { onNavigateToCalculator(buffer.id) }
                    )
                }

                if (selectedFilter == BufferLibraryFilter.ALL &&
                    searchQuery.isBlank() &&
                    filteredSimple.size > displayedSimpleBuffers.size
                ) {
                    item(key = "toggle_more_simple_buffers") {
                        OutlinedButton(
                            onClick = { showAllSimpleBuffers = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expand_all_simple_buffers_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.ExpandMore, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Show All ${filteredSimple.size} Simple Buffers (Henderson-Hasselbalch)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else if (selectedFilter == BufferLibraryFilter.ALL &&
                    searchQuery.isBlank() &&
                    showAllSimpleBuffers
                ) {
                    item(key = "collapse_simple_buffers") {
                        TextButton(
                            onClick = { showAllSimpleBuffers = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("collapse_simple_buffers_button")
                        ) {
                            Icon(Icons.Default.ExpandLess, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Show Featured Simple Buffers Only",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // SECTION B: Complex & Biological Buffers
            if (selectedFilter != BufferLibraryFilter.SIMPLE && filteredComplex.isNotEmpty()) {
                stickyHeader(key = "header_section_b") {
                    BufferSectionStickyHeader(
                        sectionBadge = "Section B",
                        title = BufferCategorySection.COMPLEX_BIOLOGICAL.title,
                        subtitle = BufferCategorySection.COMPLEX_BIOLOGICAL.subtitle,
                        countLabel = "${filteredComplex.size} Buffers",
                        isComplexSection = true,
                        modifier = Modifier.testTag("section_header_complex_buffers")
                    )
                }

                items(filteredComplex, key = { "complex_${it.id}" }) { complexBuffer ->
                    ComplexBufferLibraryItemCard(
                        buffer = complexBuffer,
                        onClick = { onNavigateToCalculator(complexBuffer.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BufferSectionStickyHeader(
    sectionBadge: String,
    title: String,
    subtitle: String,
    countLabel: String,
    isComplexSection: Boolean,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isComplexSection) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isComplexSection) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 4.dp,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = contentColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = sectionBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = contentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor.copy(alpha = 0.8f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun BufferLibraryItemCard(
    buffer: BufferRecipe,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("buffer_item_${buffer.id}"),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Science,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = buffer.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "pKa = ${buffer.formattedPkas}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            BufferCapacitySparkline(
                pKas = buffer.pKas,
                modifier = Modifier
                    .weight(0.95f)
                    .height(40.dp)
                    .testTag("buffer_sparkline_${buffer.id}")
            )
        }
    }
}

@Composable
fun ComplexBufferLibraryItemCard(
    buffer: ComplexBufferDefinition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modeBadgeText = when (buffer.mode) {
        ComplexBufferMode.CONCENTRATION_SCALING -> buffer.molarityReferenceLabel
        ComplexBufferMode.EMPIRICAL_STOCK_MIX -> "Empirical Mix"
        ComplexBufferMode.UNIVERSAL_TITRATION -> "Universal Titration"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("buffer_item_${buffer.id}"),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ComplexBufferCategoryIcon(
                    iconType = buffer.iconType,
                    modifier = Modifier.size(44.dp)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = buffer.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = buffer.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = modeBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = buffer.formattedPkaRange,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                BufferCapacitySparkline(
                    pKas = buffer.pKas,
                    minEffectivePhOverride = buffer.minPh,
                    maxEffectivePhOverride = buffer.maxPh,
                    modifier = Modifier
                        .width(120.dp)
                        .height(36.dp)
                        .testTag("buffer_sparkline_${buffer.id}")
                )
            }
        }
    }
}

@Composable
fun ComplexBufferCategoryIcon(
    iconType: ComplexBufferIconType,
    modifier: Modifier = Modifier
) {
    val bgColor = when (iconType) {
        ComplexBufferIconType.DNA_HELIX -> MaterialTheme.colorScheme.tertiaryContainer
        ComplexBufferIconType.CELL_BIOLOGY -> MaterialTheme.colorScheme.secondaryContainer
        ComplexBufferIconType.UNIVERSAL -> MaterialTheme.colorScheme.primaryContainer
        ComplexBufferIconType.EMPIRICAL_MIX -> MaterialTheme.colorScheme.primaryContainer
        ComplexBufferIconType.ALKALINE_MIX -> MaterialTheme.colorScheme.secondaryContainer
    }
    val tintColor = when (iconType) {
        ComplexBufferIconType.DNA_HELIX -> MaterialTheme.colorScheme.onTertiaryContainer
        ComplexBufferIconType.CELL_BIOLOGY -> MaterialTheme.colorScheme.onSecondaryContainer
        ComplexBufferIconType.UNIVERSAL -> MaterialTheme.colorScheme.primary
        ComplexBufferIconType.EMPIRICAL_MIX -> MaterialTheme.colorScheme.primary
        ComplexBufferIconType.ALKALINE_MIX -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        when (iconType) {
            ComplexBufferIconType.DNA_HELIX -> {
                // Custom DNA Double-Helix Canvas Icon for TE, TAE, TBE
                Canvas(modifier = Modifier.size(26.dp)) {
                    val w = size.width
                    val h = size.height
                    val path1 = Path()
                    val path2 = Path()
                    val steps = 24
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps
                        val y = t * h
                        val phase = t * 2f * Math.PI.toFloat()
                        val x1 = w * 0.5f + sin(phase) * (w * 0.34f)
                        val x2 = w * 0.5f - sin(phase) * (w * 0.34f)
                        if (i == 0) {
                            path1.moveTo(x1, y)
                            path2.moveTo(x2, y)
                        } else {
                            path1.lineTo(x1, y)
                            path2.lineTo(x2, y)
                        }
                        if (i % 4 == 2) {
                            drawLine(
                                color = tintColor.copy(alpha = 0.55f),
                                start = Offset(x1, y),
                                end = Offset(x2, y),
                                strokeWidth = 1.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    drawPath(
                        path = path1,
                        color = tintColor,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = path2,
                        color = tintColor.copy(alpha = 0.8f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
            ComplexBufferIconType.CELL_BIOLOGY -> {
                Icon(
                    imageVector = Icons.Default.Biotech,
                    contentDescription = "Biological Saline Buffer",
                    tint = tintColor,
                    modifier = Modifier.size(26.dp)
                )
            }
            ComplexBufferIconType.UNIVERSAL -> {
                Icon(
                    imageVector = Icons.Default.Hub,
                    contentDescription = "Universal Buffer",
                    tint = tintColor,
                    modifier = Modifier.size(25.dp)
                )
            }
            ComplexBufferIconType.EMPIRICAL_MIX,
            ComplexBufferIconType.ALKALINE_MIX -> {
                Icon(
                    imageVector = Icons.Default.Science,
                    contentDescription = "Empirical Buffer Mix",
                    tint = tintColor,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }
}

@Composable
fun BufferCapacitySparkline(
    pKas: List<Double>,
    modifier: Modifier = Modifier,
    minScalePh: Float = 0f,
    maxScalePh: Float = 14f,
    minEffectivePhOverride: Double? = null,
    maxEffectivePhOverride: Double? = null
) {
    val curveColor = MaterialTheme.colorScheme.primary
    val axisColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
    val tickColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val labelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
    val textMeasurer = rememberTextMeasurer()

    val sortedPkas = remember(pKas) { pKas.sorted() }
    val minEffectivePh = remember(sortedPkas, minScalePh, maxScalePh, minEffectivePhOverride) {
        (minEffectivePhOverride ?: ((sortedPkas.firstOrNull() ?: 7.0) - 1.0))
            .coerceIn(minScalePh.toDouble(), maxScalePh.toDouble())
    }
    val maxEffectivePh = remember(sortedPkas, minScalePh, maxScalePh, maxEffectivePhOverride) {
        (maxEffectivePhOverride ?: ((sortedPkas.lastOrNull() ?: 7.0) + 1.0))
            .coerceIn(minScalePh.toDouble(), maxScalePh.toDouble())
    }

    val lowLabel = remember(minEffectivePh) { String.format(Locale.US, "%.1f", minEffectivePh) }
    val highLabel = remember(maxEffectivePh) { String.format(Locale.US, "%.1f", maxEffectivePh) }
    val labelStyle = TextStyle(
        color = labelColor,
        fontSize = 9.sp,
        fontWeight = FontWeight.Medium
    )

    Canvas(modifier = modifier) {
        if (sortedPkas.isEmpty()) return@Canvas

        val horizontalPadding = 8.dp.toPx()
        val usableWidth = (size.width - horizontalPadding * 2f).coerceAtLeast(1f)
        val scaleSpan = (maxScalePh - minScalePh).coerceAtLeast(1f)

        fun phToX(ph: Double): Float {
            val fraction = ((ph.toFloat() - minScalePh) / scaleSpan).coerceIn(0f, 1f)
            return horizontalPadding + fraction * usableWidth
        }

        val baselineY = size.height * 0.60f
        val peakY = 4.dp.toPx()

        // 1. Subtle horizontal pH baseline (pH 0 to 14)
        drawLine(
            color = axisColor,
            start = Offset(horizontalPadding, baselineY),
            end = Offset(size.width - horizontalPadding, baselineY),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )

        // 2. Iterate through each pKa value and draw its buffering capacity bell curve (pKa - 1 to pKa + 1)
        sortedPkas.forEach { pKa ->
            val lowPh = (pKa - 1.0).coerceIn(minScalePh.toDouble(), maxScalePh.toDouble())
            val highPh = (pKa + 1.0).coerceIn(minScalePh.toDouble(), maxScalePh.toDouble())
            val peakPh = pKa.coerceIn(minScalePh.toDouble(), maxScalePh.toDouble())

            val xStart = phToX(lowPh)
            val xPeak = phToX(peakPh)
            val xEnd = phToX(highPh)
            val curveSpan = (xEnd - xStart).coerceAtLeast(4f)

            val bellCurvePath = Path().apply {
                moveTo(xStart, baselineY)
                cubicTo(
                    xStart + curveSpan * 0.25f, baselineY,
                    xPeak - curveSpan * 0.20f, peakY,
                    xPeak, peakY
                )
                cubicTo(
                    xPeak + curveSpan * 0.20f, peakY,
                    xEnd - curveSpan * 0.25f, baselineY,
                    xEnd, baselineY
                )
            }

            val fillPath = Path().apply {
                addPath(bellCurvePath)
                lineTo(xEnd, baselineY)
                lineTo(xStart, baselineY)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        curveColor.copy(alpha = 0.38f),
                        curveColor.copy(alpha = 0.06f)
                    ),
                    startY = peakY,
                    endY = baselineY
                ),
                blendMode = BlendMode.Plus
            )

            drawPath(
                path = bellCurvePath,
                color = curveColor.copy(alpha = 0.9f),
                style = Stroke(
                    width = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            drawLine(
                color = tickColor,
                start = Offset(xPeak, baselineY - 2.dp.toPx()),
                end = Offset(xPeak, baselineY + 2.5.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )

            drawCircle(
                color = curveColor,
                radius = 2.dp.toPx(),
                center = Offset(xPeak, peakY)
            )
        }

        val xMinStart = phToX(minEffectivePh)
        val xMaxEnd = phToX(maxEffectivePh)
        val xFirstPeak = phToX(sortedPkas.first().coerceIn(minScalePh.toDouble(), maxScalePh.toDouble()))
        val xLastPeak = phToX(sortedPkas.last().coerceIn(minScalePh.toDouble(), maxScalePh.toDouble()))

        val lowMeasured = textMeasurer.measure(text = lowLabel, style = labelStyle)
        val highMeasured = textMeasurer.measure(text = highLabel, style = labelStyle)
        val labelTopY = (baselineY + 2.dp.toPx()).coerceAtMost(size.height - lowMeasured.size.height)

        val lowX = (xMinStart - lowMeasured.size.width * 0.75f)
            .coerceIn(0f, (xFirstPeak - lowMeasured.size.width - 1.dp.toPx()).coerceAtLeast(0f))
        val minHighX = (lowX + lowMeasured.size.width + 4.dp.toPx())
            .coerceAtLeast(xLastPeak + 1.dp.toPx())
            .coerceAtMost((size.width - highMeasured.size.width).coerceAtLeast(0f))
        val highX = (xMaxEnd - highMeasured.size.width * 0.25f)
            .coerceIn(
                minHighX,
                (size.width - highMeasured.size.width).coerceAtLeast(0f)
            )

        drawText(
            textLayoutResult = lowMeasured,
            topLeft = Offset(lowX, labelTopY)
        )
        drawText(
            textLayoutResult = highMeasured,
            topLeft = Offset(highX, labelTopY)
        )
    }
}
