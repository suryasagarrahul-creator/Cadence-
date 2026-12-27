package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.model.AudioOutputState
import com.example.model.AudioQualityInfo
import com.example.model.AudioQualityTier
import com.example.model.AudioRouteType
import com.example.model.PlaybackProgressState
import com.example.model.PlaybackUiState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.perf.LocalPerformanceProfile
import kotlinx.coroutines.flow.StateFlow
import com.example.ui.theme.BluetoothBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.VioletPulse
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WiredAmber
import java.net.URLEncoder
import java.util.Locale

fun openSearchInYouTubeMusic(context: Context, query: String) {
    val cleanQuery = query.trim().ifBlank { return }
    val encoded = runCatching { URLEncoder.encode(cleanQuery, "UTF-8") }.getOrDefault(cleanQuery)
    val uri = Uri.parse("https://music.youtube.com/search?q=$encoded")
    val appIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage("com.google.android.apps.youtube.music")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launchedApp = runCatching { context.startActivity(appIntent) }.isSuccess
    if (!launchedApp) {
        val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(browserIntent) }
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}

fun AudioRouteType.icon(): ImageVector = when (this) {
    AudioRouteType.BLUETOOTH_EARBUDS -> Icons.Rounded.BluetoothAudio
    AudioRouteType.WIRED_EARPHONES -> Icons.Rounded.Headphones
    AudioRouteType.USB_AUDIO -> Icons.Rounded.Usb
    AudioRouteType.PHONE_SPEAKER -> Icons.Rounded.Speaker
}

@Composable
fun routeAccentColor(routeType: AudioRouteType): Color = when (routeType) {
    AudioRouteType.BLUETOOTH_EARBUDS -> BluetoothBlue
    AudioRouteType.WIRED_EARPHONES -> WiredAmber
    AudioRouteType.USB_AUDIO -> ElectricCyan
    AudioRouteType.PHONE_SPEAKER -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
fun TrackSourceBadge(source: TrackSource, modifier: Modifier = Modifier) {
    val (bg, fg) = when (source) {
        TrackSource.AUDIUS_FULL -> SignalGreen.copy(alpha = 0.16f) to SignalGreen
        TrackSource.LIVE_RADIO -> ElectricCyan.copy(alpha = 0.18f) to ElectricCyan
        TrackSource.ITUNES_PREVIEW -> WarmAmber.copy(alpha = 0.18f) to WarmAmber
        TrackSource.DEVICE_LOCAL -> VioletPulse.copy(alpha = 0.18f) to VioletPulse
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        modifier = modifier
    ) {
        Text(
            text = source.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun LosslessQualityBadge(
    quality: AudioQualityInfo,
    modifier: Modifier = Modifier
) {
    if (quality.tier == AudioQualityTier.UNKNOWN && quality.codecLabel.isBlank()) return
    val (bg, fg) = when {
        quality.tier == AudioQualityTier.HI_RES_LOSSLESS -> ElectricCyan.copy(alpha = 0.20f) to ElectricCyan
        quality.tier == AudioQualityTier.LOSSLESS -> SignalGreen.copy(alpha = 0.18f) to SignalGreen
        quality.tier == AudioQualityTier.HIGH_QUALITY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        modifier = modifier
    ) {
        Text(
            text = quality.compactBadgeText,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun TrackArtwork(
    track: Track?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp
) {
    ArtworkImage(
        artworkUri = track?.artworkUri?.trim()?.takeIf { it.isNotBlank() },
        fallbackResId = track?.artworkResId ?: R.drawable.cadence_launcher_fg,
        contentDescription = track?.let { "${it.title} album art" } ?: "Cadence album artwork",
        modifier = modifier,
        cornerRadius = cornerRadius
    )
}

@Composable
fun ArtworkImage(
    artworkUri: String?,
    fallbackResId: Int = R.drawable.cadence_launcher_fg,
    contentDescription: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp
) {
    val context = LocalContext.current
    val perf = LocalPerformanceProfile.current
    val cleanUri = artworkUri?.trim()?.takeIf { it.isNotBlank() }
    val safeResId = if (fallbackResId != 0) fallbackResId else R.drawable.cadence_launcher_fg
    val fallbackPainter = painterResource(safeResId)
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val surfaceBase = MaterialTheme.colorScheme.surfaceContainer
    val bgBrush = remember(surfaceHigh, surfaceBase) {
        Brush.linearGradient(listOf(surfaceHigh, surfaceBase))
    }
    val model: Any = remember(context, cleanUri, safeResId, perf.enableCrossfade) {
        if (cleanUri != null) {
            ImageRequest.Builder(context)
                .data(cleanUri)
                .crossfade(if (perf.enableCrossfade) 110 else 0)
                .precision(Precision.INEXACT)
                .build()
        } else {
            safeResId
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgBrush),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            placeholder = fallbackPainter,
            error = fallbackPainter,
            fallback = fallbackPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun LivePulseDot(
    color: Color,
    animate: Boolean,
    size: Dp = 7.dp,
    modifier: Modifier = Modifier
) {
    if (animate) {
        val pulseTransition = rememberInfiniteTransition(label = "live_dot_pulse")
        val dotAlpha = pulseTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_alpha"
        )
        Box(
            modifier = modifier
                .size(size)
                .graphicsLayer { alpha = dotAlpha.value }
                .clip(CircleShape)
                .background(color)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun AudioOutputRoutePill(
    outputState: AudioOutputState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val perf = LocalPerformanceProfile.current
    val accent by animateColorAsState(
        targetValue = routeAccentColor(outputState.routeType),
        label = "route_accent"
    )
    val dotColor = if (outputState.isExternalConnected) SignalGreen else accent

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        modifier = modifier
            .border(1.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(999.dp))
            .testTag("audio_output_route_pill")
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else 12.dp,
                vertical = if (compact) 6.dp else 8.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LivePulseDot(
                color = dotColor,
                animate = perf.enableLivePulses,
                size = 7.dp
            )
            Icon(
                imageVector = outputState.routeType.icon(),
                contentDescription = outputState.routeType.fullLabel,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (compact) outputState.routeType.shortLabel else "${outputState.routeType.shortLabel}: ${outputState.deviceName}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MiniPlayerBar(
    playbackState: PlaybackUiState,
    outputState: AudioOutputState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
    progressStateFlow: StateFlow<PlaybackProgressState>? = null
) {
    val track = playbackState.currentTrack ?: return
    val perf = LocalPerformanceProfile.current
    val routeColor = routeAccentColor(outputState.routeType)
    val trackAccent = Color(track.accentHex)
    val barBrush = remember(trackAccent) {
        Brush.horizontalGradient(
            listOf(
                trackAccent.copy(alpha = 0.18f),
                Color.Transparent
            )
        )
    }
    val playCorner by animateDpAsState(
        targetValue = if (playbackState.isPlaying) 14.dp else 24.dp,
        animationSpec = if (perf.reduceAnimations) tween(90) else spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "mini_play_corner"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = if (perf.enableHeavyShadows) 8.dp else 2.dp,
        shadowElevation = if (perf.enableHeavyShadows) 12.dp else 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = trackAccent.copy(alpha = 0.48f),
                shape = RoundedCornerShape(24.dp)
            )
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onOpenNowPlaying)
            .testTag("mini_player_bar")
    ) {
        Column(modifier = Modifier.background(barBrush)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtwork(
                    track = track,
                    modifier = Modifier.size(50.dp),
                    cornerRadius = 14.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = outputState.routeType.icon(),
                            contentDescription = outputState.routeType.fullLabel,
                            tint = routeColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${track.artist} • ${outputState.routeType.shortLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    shape = RoundedCornerShape(playCorner),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("mini_player_play_pause")
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play"
                    )
                }
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            MiniPlayerProgressStrip(
                trackSource = track.source,
                fallbackPositionMs = playbackState.positionMs,
                fallbackDurationMs = playbackState.durationMs,
                progressStateFlow = progressStateFlow
            )
        }
    }
}

@Composable
private fun MiniPlayerProgressStrip(
    trackSource: TrackSource,
    fallbackPositionMs: Long,
    fallbackDurationMs: Long,
    progressStateFlow: StateFlow<PlaybackProgressState>?
) {
    if (trackSource == TrackSource.LIVE_RADIO) {
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp),
            color = ElectricCyan,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    } else {
        val progressState = progressStateFlow?.collectAsStateWithLifecycle()?.value
        val pos = progressState?.positionMs ?: fallbackPositionMs
        val dur = (progressState?.durationMs?.takeIf { it > 0L }) ?: fallbackDurationMs
        val progress = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    }
}
