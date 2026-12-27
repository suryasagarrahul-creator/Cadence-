package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TrendingFeedWindow
import com.example.model.LiveChartEntry
import com.example.model.LiveRegionOption
import com.example.model.LiveSyncStatus
import com.example.model.Track
import com.example.perf.LocalPerformanceProfile
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.launch

@Composable
fun LiveMusicHubSection(
    isGoogleSignedIn: Boolean,
    syncStatus: LiveSyncStatus,
    onSignInClick: () -> Unit,
    onSyncNow: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onSelectRegion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isGoogleSignedIn) {
        LiveMusicHubCard(
            syncStatus = syncStatus,
            onSyncNow = onSyncNow,
            onToggleAutoSync = onToggleAutoSync,
            onSelectRegion = onSelectRegion,
            isGoogleSignedIn = true,
            onSignInClick = onSignInClick,
            modifier = modifier
        )
        return
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("live_feed_signin_pager")
        ) { page ->
            when (page) {
                0 -> GoogleNotSignedInNoticeCard(
                    onSignInClick = onSignInClick,
                    onSwipeToLiveFeed = {
                        scope.launch { pagerState.animateScrollToPage(1) }
                    }
                )
                else -> LiveMusicHubCard(
                    syncStatus = syncStatus,
                    onSyncNow = onSyncNow,
                    onToggleAutoSync = onToggleAutoSync,
                    onSelectRegion = onSelectRegion,
                    isGoogleSignedIn = false,
                    onSignInClick = onSignInClick
                )
            }
        }

        // Clear compact page indicator: Notice <-> Live Feed
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(2) { idx ->
                val active = pagerState.currentPage == idx
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 48.dp, height = 28.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .testTag("live_pager_dot_$idx")
                ) {
                    Surface(
                        onClick = { scope.launch { pagerState.animateScrollToPage(idx) } },
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) {
                            if (idx == 0) WarmAmber else SignalGreen
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (active) 24.dp else 8.dp)
                    ) {}
                }
            }
        }
    }
}

@Composable
private fun GoogleNotSignedInNoticeCard(
    onSignInClick: () -> Unit,
    onSwipeToLiveFeed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val cardBrush = remember(primaryColor) {
        Brush.horizontalGradient(
            listOf(
                WarmAmber.copy(alpha = 0.16f),
                primaryColor.copy(alpha = 0.06f),
                Color.Transparent
            )
        )
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("google_not_signed_in_notice")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBrush)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = WarmAmber.copy(alpha = 0.22f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Google account not signed in",
                            tint = WarmAmber,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Google account is not signed in",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "You are not signed in to Google account. Swipe left to show the Live Feed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onSignInClick,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("live_notice_signin_button")
                ) {
                    Text(
                        text = "Sign In",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                FilledTonalButton(
                    onClick = onSwipeToLiveFeed,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("live_notice_swipe_hint")
                ) {
                    Text(
                        text = "Swipe left • Live Feed",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Show Live Feed",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LiveMusicHubCard(
    syncStatus: LiveSyncStatus,
    onSyncNow: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onSelectRegion: (String) -> Unit,
    isGoogleSignedIn: Boolean = true,
    onSignInClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val perf = LocalPerformanceProfile.current
    val hubBrush = remember {
        Brush.horizontalGradient(
            listOf(
                SignalGreen.copy(alpha = 0.12f),
                ElectricCyan.copy(alpha = 0.08f),
                Color.Transparent
            )
        )
    }

    val freshnessLabel = when {
        syncStatus.isSyncing -> "Syncing live feeds..."
        !syncStatus.lastError.isNullOrBlank() -> syncStatus.lastError
        syncStatus.lastSyncedEpochMs == 0L -> "Connecting live charts & FM..."
        else -> {
            val minsAgo = ((System.currentTimeMillis() - syncStatus.lastSyncedEpochMs) / 60_000L).coerceAtLeast(0L)
            val base = when {
                minsAgo == 0L -> "Updated just now"
                minsAgo == 1L -> "Updated 1m ago"
                else -> "Updated ${minsAgo}m ago"
            }
            if (syncStatus.newTracksAddedCount > 0) "$base • +${syncStatus.newTracksAddedCount} new" else base
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, SignalGreen.copy(alpha = 0.32f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_music_hub_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(hubBrush)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isGoogleSignedIn) {
                Surface(
                    onClick = onSignInClick,
                    shape = RoundedCornerShape(14.dp),
                    color = WarmAmber.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_hub_signed_out_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = WarmAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "You are not signed in to Google account",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Sign In",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = WarmAmber
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    LivePulseDot(
                        color = if (syncStatus.autoSyncEnabled) SignalGreen else MaterialTheme.colorScheme.outline,
                        animate = perf.enableLivePulses && syncStatus.autoSyncEnabled,
                        size = 10.dp
                    )
                    Column {
                        Text(
                            text = "Live Music Feed",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = freshnessLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FilledTonalButton(
                    onClick = onSyncNow,
                    enabled = !syncStatus.isSyncing,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("live_sync_now_button")
                ) {
                    if (syncStatus.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Sync live feeds",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Sync",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiveRegionOption.entries.forEach { region ->
                    val selected = syncStatus.regionCode.equals(region.code, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRegion(region.code) },
                        label = { Text(region.shortLabel) },
                        modifier = Modifier.testTag("live_region_${region.code}")
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                FilterChip(
                    selected = syncStatus.autoSyncEnabled,
                    onClick = { onToggleAutoSync(!syncStatus.autoSyncEnabled) },
                    label = {
                        Text(if (syncStatus.autoSyncEnabled) "Auto 5m" else "Paused")
                    },
                    modifier = Modifier.testTag("live_auto_sync_toggle")
                )
            }
        }
    }
}

@Composable
fun LiveRadioSection(
    stations: List<Track>,
    currentTrackId: String?,
    onPlayStation: (Track) -> Unit,
    isSyncing: Boolean = false,
    isPlaying: Boolean = false,
    onRetry: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Radio,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live Radio (24/7 Full Audio)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Continuous FM & HLS streams • Plays inside Cadence with EQ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (stations.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("live_radio_empty_state")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = ElectricCyan
                        )
                        Text(
                            text = "Loading live radio stations...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Radio,
                            contentDescription = "Live radio unavailable",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Live radio couldn't load right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = onRetry,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("live_radio_retry_button")
                        ) {
                            Text("Retry", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        } else {
            val uniqueStations = remember(stations) { stations.distinctBy { it.id } }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.testTag("home_live_radio_row")
            ) {
                items(uniqueStations, key = { it.id }, contentType = { "live_radio_card" }) { station ->
                    val isCurrent = currentTrackId == station.id
                    val accent = Color(station.accentHex)
                    val badgeLabel = when {
                        isCurrent && isPlaying -> "ON AIR"
                        isCurrent -> "TUNED"
                        else -> "LIVE"
                    }
                    Surface(
                        onClick = { onPlayStation(station) },
                        shape = RoundedCornerShape(22.dp),
                        color = if (isCurrent) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            if (isCurrent) 2.dp else 1.dp,
                            if (isCurrent) accent else accent.copy(alpha = 0.42f)
                        ),
                        modifier = Modifier
                            .width(204.dp)
                            .testTag("live_radio_${station.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box {
                                TrackArtwork(
                                    track = station,
                                    modifier = Modifier.size(50.dp),
                                    cornerRadius = 14.dp
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isCurrent && isPlaying) SignalGreen else accent,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(2.dp)
                                ) {
                                    Text(
                                        text = badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0A0D14),
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = station.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = station.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveChartsSection(
    entries: List<LiveChartEntry>,
    regionCode: String,
    matchedTracksById: Map<String, Track>,
    onChartEntryClick: (LiveChartEntry, Track?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (entries.isEmpty()) return
    val regionTitle = LiveRegionOption.entries
        .firstOrNull { it.code.equals(regionCode, ignoreCase = true) }
        ?.fullLabel ?: regionCode.uppercase()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                contentDescription = null,
                tint = SignalGreen,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "Live Charts • $regionTitle Top ${entries.size}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Updated live daily • Zero 30s previews",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val uniqueEntries = remember(entries) { entries.distinctBy { it.id } }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag("home_live_charts_row")
        ) {
            items(uniqueEntries, key = { it.id }, contentType = { "live_chart_card" }) { entry ->
                val matched = matchedTracksById[entry.id]
                Surface(
                    onClick = { onChartEntryClick(entry, matched) },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (matched != null) SignalGreen.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .width(152.dp)
                        .testTag("live_chart_${entry.rank}")
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Box {
                            ArtworkImage(
                                artworkUri = entry.artworkUri,
                                contentDescription = entry.title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(112.dp),
                                cornerRadius = 14.dp
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color(0xCC0A0D14),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = "#${entry.rank}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SignalGreen,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            if (matched != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = SignalGreen,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play full song",
                                            tint = Color(0xFF0A0D14),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = entry.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FreshDropsSection(
    tracks: List<Track>,
    currentTrackId: String?,
    onPlayTrack: (Track) -> Unit,
    selectedWindow: TrendingFeedWindow = TrendingFeedWindow.FRESH_WEEK,
    isLoadingMore: Boolean = false,
    dislikedCount: Int = 0,
    onSelectWindow: (TrendingFeedWindow) -> Unit = {},
    onLoadMoreNew: () -> Unit = {},
    onDislikeTrack: (Track) -> Unit = {},
    onResetDisliked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (tracks.isEmpty() && !isLoadingMore) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "New Trending Full Songs",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${tracks.size} clean tracks • ${selectedWindow.label} • Tap thumb-down to swap out",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            FilledTonalButton(
                onClick = onLoadMoreNew,
                enabled = !isLoadingMore,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("trending_new_batch_button")
            ) {
                if (isLoadingMore) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Load new batch of trending songs",
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Batch", style = MaterialTheme.typography.labelLarge)
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.testTag("trending_window_row")
        ) {
            items(TrendingFeedWindow.entries, key = { it.name }, contentType = { "trending_window_chip" }) { window ->
                FilterChip(
                    selected = window == selectedWindow,
                    onClick = { onSelectWindow(window) },
                    label = { Text(window.label) },
                    modifier = Modifier.testTag("trending_window_${window.name.lowercase()}")
                )
            }
            if (dislikedCount > 0) {
                item(key = "reset_hidden", contentType = "trending_reset_chip") {
                    TextButton(
                        onClick = onResetDisliked,
                        modifier = Modifier.testTag("trending_reset_hidden_button")
                    ) {
                        Text("Reset hidden ($dislikedCount)")
                    }
                }
            }
        }

        val uniqueTracks = remember(tracks) { tracks.distinctBy { it.id } }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag("home_fresh_drops_row")
        ) {
            items(uniqueTracks, key = { "drop_${it.id}" }, contentType = { "fresh_drop_card" }) { track ->
                val isCurrent = currentTrackId == track.id
                Surface(
                    onClick = { onPlayTrack(track) },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        if (isCurrent) 2.dp else 1.dp,
                        if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .width(164.dp)
                        .testTag("trending_track_${track.id}")
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Box {
                            TrackArtwork(
                                track = track,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(114.dp)
                                    .border(
                                        width = if (isCurrent) 2.dp else 0.dp,
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp)
                                    ),
                                cornerRadius = 14.dp
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xCC0A0D14),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = track.moodTag.uppercase().take(12),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalGreen,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = SignalGreen,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play ${track.title}",
                                        tint = Color(0xFF0A0D14),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onDislikeTrack(track) },
                                modifier = Modifier.testTag("dislike_track_${track.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ThumbDownOffAlt,
                                    contentDescription = "Hide ${track.title} — not for me",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
