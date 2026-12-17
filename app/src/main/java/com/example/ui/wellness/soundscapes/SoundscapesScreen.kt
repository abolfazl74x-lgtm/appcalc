package com.example.ui.wellness.soundscapes

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.AudioGuidePlaceholderSheet
import com.example.ui.components.ToolScienceSheet
import java.util.Locale

private val SagePrimary = Color(0xFF065F46) // Emerald-800
private val SageContainer = Color(0xFFE2EFE9)
private val SageActiveBg = Color(0xFFD1FAE5) // Emerald-100
private val TealWave = Color(0xFF059669) // Emerald-600
private val HeadphoneBadgeBg = Color(0xFFEDE9FE)
private val HeadphoneBadgeFg = Color(0xFF5B21B6)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundscapesScreen(
    viewModel: SoundscapesViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showAudioGuideSheet by remember { mutableStateOf(false) }
    var showScienceSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.setContext(context)
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopAudio()
        }
    }

    // Zero-permission SAF Audio Picker Launcher
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            var fileName = "Local Audio"
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1 && cursor.moveToFirst()) {
                        fileName = cursor.getString(nameIndex) ?: "Local Audio"
                    }
                }
            } catch (_: Exception) {
                fileName = uri.lastPathSegment ?: "Local Audio"
            }
            viewModel.addCustomTrack(uri, fileName, context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Ambient Soundscapes & Focus",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Binaural Beats & Fume Hood Acoustic Masking",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            viewModel.stopAudio()
                            onBack()
                        },
                        modifier = Modifier.testTag("soundscapes_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showAudioGuideSheet = true },
                            modifier = Modifier.testTag("soundscapes_audio_guide_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.HelpOutline,
                                contentDescription = "Audio Guide"
                            )
                        }
                        IconButton(
                            onClick = { showScienceSheet = true },
                            modifier = Modifier.testTag("soundscapes_science_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = "Science Behind Ambient Soundscapes & Focus"
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .testTag("soundscapes_scroll_container"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Player Control Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = SageContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = uiState.selectedTrack.title,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1B4332),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = uiState.selectedTrack.subtitle,
                                fontSize = 13.sp,
                                color = SagePrimary,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )

                            AnimatedVisibility(visible = uiState.selectedTrack.soundType?.isBinaural == true) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 10.dp)
                                ) {
                                    HeadphonesBinauralPill()
                                    FilterChip(
                                        selected = uiState.binauralWarmBedEnabled,
                                        onClick = {
                                            viewModel.toggleBinauralWarmBed(!uiState.binauralWarmBedEnabled)
                                        },
                                        label = {
                                            Text(
                                                text = "Warm Brown Noise Bed",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (uiState.binauralWarmBedEnabled) Icons.Default.Check else Icons.Default.Waves,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SagePrimary.copy(alpha = 0.16f),
                                            selectedLabelColor = SagePrimary,
                                            selectedLeadingIconColor = SagePrimary
                                        ),
                                        modifier = Modifier.testTag("binaural_brown_bed_chip")
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            // Animated Visualizer Bars
                            val infiniteTransition = rememberInfiniteTransition(label = "audioWave")
                            val phase by infiniteTransition.animateFloat(
                                initialValue = 0f,
                                targetValue = 2f * Math.PI.toFloat(),
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1200, easing = LinearEasing),
                                    repeatMode = RepeatMode.Restart
                                ),
                                label = "phase"
                            )

                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.55f))
                            ) {
                                val barCount = 28
                                val barWidth = size.width / (barCount * 1.5f)
                                val spacing = barWidth * 0.5f

                                for (i in 0 until barCount) {
                                    val x = i * (barWidth + spacing) + spacing
                                    val waveFactor = if (uiState.isPlaying) {
                                        kotlin.math.sin(phase + i * 0.4f) * 0.4f + 0.6f
                                    } else {
                                        0.15f
                                    }
                                    val barHeight = size.height * waveFactor * uiState.volume.coerceAtLeast(0.15f)
                                    val y = (size.height - barHeight) / 2f

                                    drawRoundRect(
                                        color = if (uiState.isPlaying) TealWave else Color.LightGray,
                                        topLeft = Offset(x, y),
                                        size = Size(barWidth, barHeight),
                                        cornerRadius = CornerRadius(4f, 4f)
                                    )
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            // Main Play/Pause Button
                            FilledIconButton(
                                onClick = { viewModel.togglePlay() },
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("soundscapes_play_pause_button"),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = SagePrimary,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = if (uiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Spacer(Modifier.height(12.dp))

                            // Timer status
                            if (uiState.timerDurationMinutes > 0) {
                                val remMin = uiState.timerSecondsRemaining / 60
                                val remSec = uiState.timerSecondsRemaining % 60
                                Text(
                                    text = "Auto-off: ${String.format(Locale.US, "%02d:%02d", remMin, remSec)}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "Continuous Play (∞ Infinite)",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(16.dp))

                            // Volume Slider
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.VolumeDown, contentDescription = "Lower Volume", tint = SagePrimary)
                                Slider(
                                    value = uiState.volume,
                                    onValueChange = { viewModel.setVolume(it) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp),
                                    colors = SliderDefaults.colors(
                                        thumbColor = SagePrimary,
                                        activeTrackColor = SagePrimary
                                    )
                                )
                                Icon(Icons.Default.VolumeUp, contentDescription = "Higher Volume", tint = SagePrimary)
                            }
                        }
                    }
                }

                // Auto-Stop Timer Selection
                item {
                    Text(
                        text = "Auto-Stop Timer:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val timerPresets = listOf(
                            15 to "15 min",
                            30 to "30 min",
                            60 to "60 min",
                            0 to "∞ Infinite"
                        )
                        timerPresets.forEach { (minutes, label) ->
                            val selected = uiState.timerDurationMinutes == minutes
                            Surface(
                                onClick = { viewModel.setTimerDuration(minutes) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) SagePrimary else MaterialTheme.colorScheme.surface,
                                contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) SagePrimary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("soundscape_timer_$minutes")
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Prominent Import Local Audio Card + Header
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Soundscape Library",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(
                                onClick = { audioPickerLauncher.launch("audio/*") },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = SagePrimary),
                                border = BorderStroke(1.dp, SagePrimary),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("import_local_audio_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FileUpload,
                                    contentDescription = "Import Local Audio",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Import Local Audio",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        if (uiState.customTracks.isEmpty()) {
                            Surface(
                                onClick = { audioPickerLauncher.launch("audio/*") },
                                shape = RoundedCornerShape(12.dp),
                                color = SageContainer.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, SagePrimary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LibraryMusic,
                                        contentDescription = null,
                                        tint = SagePrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Prefer real rain or ambient tracks? Tap Import Local Audio to loop your own audio files with the Auto-Stop Timer.",
                                        fontSize = 12.sp,
                                        color = Color(0xFF1B4332),
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Custom Imported Audio Tracks Section
                if (uiState.customTracks.isNotEmpty()) {
                    items(uiState.customTracks, key = { it.id }) { track ->
                        val isSelected = uiState.selectedTrack.id == track.id
                        TrackCard(
                            track = track,
                            isSelected = isSelected,
                            isPlaying = isSelected && uiState.isPlaying,
                            onClick = { viewModel.selectTrack(track, context) },
                            onDeleteCustom = { viewModel.removeCustomTrack(track.id) }
                        )
                    }
                }

                // Default DSP Soundscapes
                items(SoundType.entries, key = { it.name }) { sound ->
                    val presetTrack = remember(sound) { SoundscapeTrack.fromPreset(sound) }
                    val isSelected = uiState.selectedTrack.id == presetTrack.id
                    TrackCard(
                        track = presetTrack,
                        isSelected = isSelected,
                        isPlaying = isSelected && uiState.isPlaying,
                        onClick = { viewModel.selectTrack(presetTrack, context) }
                    )
                }

                item {
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        }
    }

    if (showAudioGuideSheet) {
        AudioGuidePlaceholderSheet(
            toolName = "Binaural Beats & Fume Hood Acoustic Masking",
            title = "Audio Guide — Ambient Soundscapes & Focus",
            accentColor = SagePrimary,
            onDismiss = { showAudioGuideSheet = false }
        )
    }

    if (showScienceSheet) {
        ToolScienceSheet(
            title = "Science Behind Ambient Soundscapes & Focus",
            accentColor = SagePrimary,
            onDismiss = { showScienceSheet = false }
        )
    }
}

@Composable
private fun HeadphonesBinauralPill(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = HeadphoneBadgeBg,
        contentColor = HeadphoneBadgeFg,
        modifier = modifier.testTag("binaural_headphones_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Headphones,
                contentDescription = null,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "Use headphones for binaural effect",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TrackCard(
    track: SoundscapeTrack,
    isSelected: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onDeleteCustom: (() -> Unit)? = null
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) SageActiveBg else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) SagePrimary else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("soundscape_track_${track.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = if (onDeleteCustom != null) 4.dp else 16.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) SagePrimary else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        track.isCustom -> Icons.Default.AudioFile
                        track.soundType?.isBinaural == true -> Icons.Default.GraphicEq
                        else -> Icons.Default.Waves
                    },
                    contentDescription = null,
                    tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = track.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (track.isCustom) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = SagePrimary.copy(alpha = 0.15f),
                            contentColor = SagePrimary
                        ) {
                            Text(
                                text = "Custom",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isPlaying) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = SagePrimary,
                            contentColor = Color.White
                        ) {
                            Text(
                                text = "PLAYING",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = track.subtitle,
                    fontSize = 12.sp,
                    color = SagePrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (track.soundType?.isBinaural == true) {
                    Spacer(Modifier.height(5.dp))
                    HeadphonesBinauralPill()
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = track.description,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (track.isCustom && onDeleteCustom != null) {
                IconButton(onClick = onDeleteCustom) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remove Custom Track",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
