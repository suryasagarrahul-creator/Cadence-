package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AudioOutputState
import com.example.model.AudioQualityInfo
import com.example.model.AudioQualityTier
import com.example.model.EqualizerState
import com.example.model.PlaybackProgressState
import com.example.model.PlaybackUiState
import com.example.model.RepeatModeState
import com.example.model.Track
import com.example.perf.LocalPerformanceProfile
import com.example.ui.components.AudioOutputRoutePill
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackSourceBadge
import com.example.ui.components.formatDuration
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NowPlayingSheet(
    playbackState: PlaybackUiState,
    outputState: AudioOutputState,
    equalizerState: EqualizerState,
    isPinnedToSpeedDial: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onTogglePinSpeedDial: (Track) -> Unit,
    onOpenEqualizer: () -> Unit,
    onSelectQueueTrack: (Track) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onToggleLosslessBypassEq: (Boolean) -> Unit = {},
    onTogglePreferLosslessFloat: (Boolean) -> Unit = {},
    progressStateFlow: StateFlow<PlaybackProgressState>? = null
) {
    val track = playbackState.currentTrack ?: return
    var lastNonZeroVolume by remember { mutableStateOf(0.75f) }
    var showQueue by remember { mutableStateOf(false) }
    var showTimerMenu by remember { mutableStateOf(false) }
    var showSignalPath by remember { mutableStateOf(false) }

    val trackAccent = Color(track.accentHex)
    val bgColor = MaterialTheme.colorScheme.background
    val bgBrush = remember(trackAccent, bgColor) {
        Brush.verticalGradient(
            listOf(
                trackAccent.copy(alpha = 0.28f),
                bgColor,
                bgColor
            )
        )
    }
    val perf = LocalPerformanceProfile.current
    val playCorner by animateDpAsState(
        targetValue = if (playbackState.isPlaying) 22.dp else 36.dp,
        animationSpec = if (perf.reduceAnimations) tween(90) else spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "now_playing_morph"
    )

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("now_playing_collapse")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Collapse Now Playing",
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "NOW PLAYING",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = track.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { showQueue = !showQueue },
                        modifier = Modifier.testTag("now_playing_queue_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Up Next Queue",
                            tint = if (showQueue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (showQueue) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 12.dp)
                    ) {
                        Text(
                            text = "Up Next (${playbackState.queue.size})",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(
                                items = playbackState.queue,
                                key = { idx, item -> "${idx}_${item.id}" },
                                contentType = { _, _ -> "queue_track" }
                            ) { idx, item ->
                                val isCurrent = idx == playbackState.currentIndex
                                Surface(
                                    onClick = { onSelectQueueTrack(item) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isCurrent) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TrackArtwork(
                                            track = item,
                                            modifier = Modifier.size(44.dp),
                                            cornerRadius = 12.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.artist,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = formatDuration(item.durationMs),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Artwork + Live Output Pill + Source Info
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        TrackArtwork(
                            track = track,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth(0.80f)
                                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                                .then(
                                    if (perf.enableHeavyShadows) {
                                        Modifier.shadow(24.dp, RoundedCornerShape(32.dp))
                                    } else {
                                        Modifier
                                    }
                                ),
                            cornerRadius = 32.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AudioOutputRoutePill(
                                outputState = outputState,
                                onClick = {
                                    onDismiss()
                                    onOpenEqualizer()
                                }
                            )
                            val quality = playbackState.activeAudioQuality
                            val qualityAccent = when {
                                quality.tier == AudioQualityTier.HI_RES_LOSSLESS -> ElectricCyan
                                quality.tier == AudioQualityTier.LOSSLESS -> SignalGreen
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(
                                onClick = { showSignalPath = true },
                                shape = RoundedCornerShape(999.dp),
                                color = if (quality.isLossless) {
                                    qualityAccent.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (quality.isLossless) qualityAccent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.testTag("now_playing_quality_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (quality.isLossless) Icons.Rounded.HighQuality else Icons.Rounded.Info,
                                        contentDescription = "Open Audio Signal Path",
                                        tint = qualityAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = quality.compactBadgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = qualityAccent
                                    )
                                }
                            }
                            TrackSourceBadge(source = track.source)
                        }
                    }
                }

                // Track Info + Scrubber + Transport + Utility Actions
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${track.artist} • ${track.genre}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onTogglePinSpeedDial(track) },
                            modifier = Modifier.testTag("now_playing_pin_speed_dial")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = if (isPinnedToSpeedDial) "Pinned to Speed Dial" else "Pin to Speed Dial",
                                tint = if (isPinnedToSpeedDial) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (track.source == com.example.model.TrackSource.LIVE_RADIO) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "● LIVE 24/7 BROADCAST • EQUALIZER ACTIVE",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    } else {
                        NowPlayingScrubberSection(
                            trackId = track.id,
                            fallbackPositionMs = playbackState.positionMs,
                            fallbackDurationMs = playbackState.durationMs,
                            progressStateFlow = progressStateFlow,
                            onSeekTo = onSeekTo
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Expressive Transport Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onToggleShuffle,
                            modifier = Modifier.testTag("now_playing_shuffle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (playbackState.shuffleEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier.testTag("now_playing_prev")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous track",
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = onTogglePlayPause,
                            shape = RoundedCornerShape(playCorner),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .size(74.dp)
                                .testTag("now_playing_play_pause")
                        ) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(38.dp)
                            )
                        }

                        IconButton(
                            onClick = onSkipNext,
                            modifier = Modifier.testTag("now_playing_next")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next track",
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        IconButton(
                            onClick = onCycleRepeat,
                            modifier = Modifier.testTag("now_playing_repeat")
                        ) {
                            Icon(
                                imageVector = if (playbackState.repeatMode == RepeatModeState.ONE) {
                                    Icons.Rounded.RepeatOne
                                } else {
                                    Icons.Rounded.Repeat
                                },
                                contentDescription = "Repeat mode",
                                tint = if (playbackState.repeatMode != RepeatModeState.OFF) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Live Hardware Media Volume Slider (local drag state prevents Binder spam during glide)
                    var dragVolume by remember { mutableStateOf<Float?>(null) }
                    val vol = (dragVolume ?: playbackState.mediaVolume).coerceIn(0f, 1f)
                    val isMuted = vol <= 0.01f
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                dragVolume = null
                                if (isMuted) {
                                    onVolumeChange(lastNonZeroVolume.coerceIn(0.25f, 1f))
                                } else {
                                    lastNonZeroVolume = vol
                                    onVolumeChange(0f)
                                }
                            },
                            modifier = Modifier.testTag("now_playing_volume_mute_button")
                        ) {
                            Icon(
                                imageVector = when {
                                    isMuted -> Icons.AutoMirrored.Rounded.VolumeOff
                                    vol < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
                                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = if (isMuted) "Unmute volume" else "Mute volume",
                                tint = if (isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = vol,
                            onValueChange = { nextVol ->
                                val clamped = nextVol.coerceIn(0f, 1f)
                                val prevStep = ((dragVolume ?: playbackState.mediaVolume) * 15f).roundToInt()
                                val nextStep = (clamped * 15f).roundToInt()
                                dragVolume = clamped
                                if (clamped > 0.02f) lastNonZeroVolume = clamped
                                if (nextStep != prevStep) {
                                    onVolumeChange(clamped)
                                }
                            },
                            onValueChangeFinished = {
                                dragVolume?.let { finalVol ->
                                    onVolumeChange(finalVol)
                                }
                                dragVolume = null
                            },
                            valueRange = 0f..1f,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("now_playing_volume_slider")
                        )
                        Text(
                            text = "${(vol * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(38.dp)
                        )
                    }

                    if (showTimerMenu) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(null to "Off", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (mins, label) ->
                                Surface(
                                    onClick = {
                                        onSetSleepTimer(mins)
                                        showTimerMenu = false
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Utility Bar (EQ + Sleep Timer)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = {
                                onDismiss()
                                onOpenEqualizer()
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("now_playing_eq_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = equalizerState.activeEarphoneType.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            onClick = { showTimerMenu = !showTimerMenu },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.testTag("now_playing_timer_button")
                        ) {
                            NowPlayingSleepTimerContent(
                                fallbackRemainingMs = playbackState.sleepTimerRemainingMs,
                                progressStateFlow = progressStateFlow
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSignalPath) {
        val signalPathSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSignalPath = false },
            sheetState = signalPathSheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.testTag("audio_signal_path_sheet")
        ) {
            AudioSignalPathContent(
                quality = playbackState.activeAudioQuality,
                outputState = outputState,
                preferLosslessFloatOutput = playbackState.preferLosslessFloatOutput,
                losslessBypassEq = playbackState.losslessBypassEq || equalizerState.losslessBypassEq,
                onToggleLosslessBypassEq = onToggleLosslessBypassEq,
                onTogglePreferLosslessFloat = onTogglePreferLosslessFloat
            )
        }
    }
}

@Composable
private fun NowPlayingScrubberSection(
    trackId: String,
    fallbackPositionMs: Long,
    fallbackDurationMs: Long,
    progressStateFlow: StateFlow<PlaybackProgressState>?,
    onSeekTo: (Long) -> Unit
) {
    val progressState = progressStateFlow?.collectAsStateWithLifecycle()?.value
    val livePos = progressState?.positionMs ?: fallbackPositionMs
    val rawDuration = (progressState?.durationMs?.takeIf { it > 0L }) ?: fallbackDurationMs
    val duration = rawDuration.coerceAtLeast(1L)
    var dragPositionMs by remember(trackId) { mutableStateOf<Long?>(null) }
    val shownPos = (dragPositionMs ?: livePos).coerceIn(0L, duration)

    Slider(
        value = shownPos.toFloat(),
        onValueChange = { dragPositionMs = it.toLong() },
        onValueChangeFinished = {
            dragPositionMs?.let { target -> onSeekTo(target) }
            dragPositionMs = null
        },
        valueRange = 0f..duration.toFloat(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("now_playing_scrubber")
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = formatDuration(shownPos),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = formatDuration(rawDuration),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NowPlayingSleepTimerContent(
    fallbackRemainingMs: Long?,
    progressStateFlow: StateFlow<PlaybackProgressState>?
) {
    val progressState = progressStateFlow?.collectAsStateWithLifecycle()?.value
    val remaining = progressState?.sleepTimerRemainingMs ?: fallbackRemainingMs
    Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Timer,
            contentDescription = "Sleep Timer",
            tint = if (remaining != null) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(18.dp)
        )
        remaining?.let { rem ->
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = formatDuration(rem),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
private fun AudioSignalPathContent(
    quality: AudioQualityInfo,
    outputState: AudioOutputState,
    preferLosslessFloatOutput: Boolean,
    losslessBypassEq: Boolean,
    onToggleLosslessBypassEq: (Boolean) -> Unit,
    onTogglePreferLosslessFloat: (Boolean) -> Unit
) {
    val tierColor = when {
        quality.tier == AudioQualityTier.HI_RES_LOSSLESS -> ElectricCyan
        quality.tier == AudioQualityTier.LOSSLESS -> SignalGreen
        else -> MaterialTheme.colorScheme.primary
    }
    val channelLabel = when (quality.channelCount) {
        1 -> "Mono (1.0)"
        2 -> "Stereo (2.0)"
        else -> "${quality.channelCount} channels"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.HighQuality,
                contentDescription = null,
                tint = tierColor,
                modifier = Modifier.size(26.dp)
            )
            Column {
                Text(
                    text = "Audio Signal Path",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (quality.isLiveMeasured) "Live measured from playback decoder" else "Detected from file / stream metadata",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SignalPathRow(
                    label = "Source Format",
                    value = quality.tier.badgeLabel,
                    detail = quality.formattedSpec.ifBlank { "Auto negotiated stream • $channelLabel" },
                    accent = tierColor
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SignalPathRow(
                    label = "Audio Pipeline",
                    value = when {
                        losslessBypassEq -> "Direct Lossless Bypass"
                        preferLosslessFloatOutput -> "32-bit Float PCM + EQ"
                        else -> "16-bit PCM + EQ"
                    },
                    detail = if (losslessBypassEq) {
                        "EQ, Bass Boost & Virtualizer disabled for clean output"
                    } else {
                        "Equalizer and spatial DSP active in pipeline"
                    },
                    accent = if (losslessBypassEq) SignalGreen else MaterialTheme.colorScheme.secondary
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HARDWARE OUTPUT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = outputState.deviceName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = outputState.losslessOutputSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (outputState.supportsLosslessOutput) SignalGreen else WarmAmber
                        )
                    }
                    if (!outputState.supportsLosslessOutput) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Bluetooth compression notice",
                            tint = WarmAmber,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Direct Lossless Mode (Bypass EQ)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Skip EQ, Bass Boost, and Virtualizer",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = losslessBypassEq,
                        onCheckedChange = onToggleLosslessBypassEq,
                        modifier = Modifier.testTag("signal_path_bypass_eq_switch")
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "32-bit Float PCM Output",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Higher headroom on USB DACs & Hi-Res hardware",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferLosslessFloatOutput,
                        onCheckedChange = onTogglePreferLosslessFloat,
                        modifier = Modifier.testTag("signal_path_float_output_switch")
                    )
                }
            }
        }
    }
}

@Composable
private fun SignalPathRow(
    label: String,
    value: String,
    detail: String,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = accent,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
