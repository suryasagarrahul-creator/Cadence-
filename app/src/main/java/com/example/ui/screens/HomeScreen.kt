package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AudioOutputState
import com.example.model.EqualizerState
import com.example.model.LiveChartEntry
import com.example.model.LiveSyncStatus
import com.example.model.OnlinePlaylist
import com.example.model.PlaybackUiState
import com.example.model.RecommendedTrack
import com.example.model.SmartMix
import com.example.model.SpeedDialSlot
import com.example.model.Track
import com.example.ui.components.ArtworkImage
import com.example.ui.components.AudioOutputRoutePill
import com.example.ui.components.FreshDropsSection
import com.example.ui.components.LiveChartsSection
import com.example.ui.components.LiveMusicHubSection
import com.example.ui.components.LiveRadioSection
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackSourceBadge
import com.example.ui.components.formatDuration
import com.example.ui.components.openSearchInYouTubeMusic
import com.example.perf.LocalPerformanceProfile
import com.example.data.ArtistSpotlightPlaylist
import com.example.data.TrendingFeedWindow
import com.example.ui.theme.SignalGreen
import com.example.ui.viewmodel.HomeMoodChip
import com.example.ui.viewmodel.HomeUiState
import com.example.ui.viewmodel.PlaylistViewerState
import com.example.ui.viewmodel.UnavailableSongInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    homeState: HomeUiState,
    playbackState: PlaybackUiState,
    outputState: AudioOutputState,
    equalizerState: EqualizerState,
    allTracks: List<Track>,
    pinnedTrackIds: Set<String>,
    playlistViewer: PlaylistViewerState,
    isDarkTheme: Boolean,
    hasAudioPermission: Boolean,
    userDisplayName: String = "",
    isGoogleSignedIn: Boolean = false,
    onEditProfile: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSelectMood: (HomeMoodChip) -> Unit,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onPlayMix: (SmartMix) -> Unit,
    onOpenPlaylist: (OnlinePlaylist) -> Unit,
    onDismissPlaylist: () -> Unit,
    onAssignSpeedDialSlot: (Int, Track) -> Unit,
    onTogglePinSpeedDial: (Track) -> Unit,
    onRefreshOnline: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenLibrary: () -> Unit,
    onToggleTheme: () -> Unit,
    liveCharts: List<LiveChartEntry> = emptyList(),
    liveRadioStations: List<Track> = emptyList(),
    liveFreshDrops: List<Track> = emptyList(),
    liveSyncStatus: LiveSyncStatus = LiveSyncStatus(),
    trendingWindow: TrendingFeedWindow = TrendingFeedWindow.FRESH_WEEK,
    isLoadingMoreTrending: Boolean = false,
    dislikedCount: Int = 0,
    onSelectTrendingWindow: (TrendingFeedWindow) -> Unit = {},
    onLoadMoreNewTrending: () -> Unit = {},
    onDislikeTrack: (Track) -> Unit = {},
    onResetDislikedTracks: () -> Unit = {},
    onSyncLiveFeeds: () -> Unit = {},
    onToggleLiveAutoSync: (Boolean) -> Unit = {},
    onSelectLiveRegion: (String) -> Unit = {},
    spotlightArtwork: Map<String, String> = emptyMap(),
    unavailableSongInfo: UnavailableSongInfo? = null,
    onDismissUnavailableSong: () -> Unit = {},
    onPlaySimilarVibe: (String) -> Unit = {},
    onImportAudioFiles: () -> Unit = {},
    onPlayOrSearchInApp: (
        title: String,
        artist: String,
        subtitle: String,
        language: String,
        labelInfo: String,
        artworkUri: String?
    ) -> Unit = { title, _, _, _, _, _ -> onSearchQueryChange(title) },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingSlotIndex by remember { mutableStateOf<Int?>(null) }
    var selectedArtistPlaylist by remember { mutableStateOf<ArtistSpotlightPlaylist?>(null) }
    val chartMatches = remember(liveCharts, allTracks) {
        liveCharts.mapNotNull { entry ->
            val match = allTracks.firstOrNull { track ->
                track.title.contains(entry.title.substringBefore(" ("), ignoreCase = true)
            }
            match?.let { entry.id to it }
        }.toMap()
    }

    val uniqueSearchResults = remember(homeState.searchResults) {
        homeState.searchResults.distinctBy { it.id }.take(15)
    }
    val uniqueRecs = remember(homeState.recommendations) {
        homeState.recommendations.distinctBy { it.track.id }.take(8)
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val headerBrush = remember(primaryColor, tertiaryColor) {
        Brush.verticalGradient(
            colors = listOf(
                primaryColor.copy(alpha = 0.22f),
                tertiaryColor.copy(alpha = 0.10f),
                Color.Transparent
            )
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Pinned Material 3 Expressive Top Header + Live Output + Search Bar
        Surface(
            shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBrush)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onEditProfile,
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_welcome_header")
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp)) {
                            Text(
                                text = "Welcome",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = userDisplayName.trim().ifBlank { "Music Lover" },
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = onRefreshOnline,
                            modifier = Modifier.testTag("refresh_online_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh online music",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Toggle theme",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AudioOutputRoutePill(
                        outputState = outputState,
                        onClick = onOpenEqualizer,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = onOpenEqualizer,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.testTag("header_eq_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Open Equalizer",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (equalizerState.isEnabled) "EQ On" else "EQ Off",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = homeState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = "Search full songs, artists, Funk, Pop...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        if (homeState.isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = "Search")
                        }
                    },
                    trailingIcon = {
                        if (homeState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_top_search_input")
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("home_lazy_column"),
            contentPadding = PaddingValues(top = 12.dp, bottom = 132.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Colorful Spotify-style quick mood/genre filter pills
            item(key = "home_mood_pills_row", contentType = "mood_pills_row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(HomeMoodChip.entries, key = { it.name }, contentType = { "mood_chip" }) { chip ->
                        val selected = homeState.selectedMood == chip
                        val chipColor = when (chip) {
                            HomeMoodChip.ALL -> MaterialTheme.colorScheme.primary
                            HomeMoodChip.TAMIL -> Color(0xFFFF6B9D)
                            HomeMoodChip.MALAYALAM -> Color(0xFF14B8A6)
                            HomeMoodChip.KANNADA -> Color(0xFFF59E0B)
                            HomeMoodChip.TRENDING -> SignalGreen
                            HomeMoodChip.FUNK -> MaterialTheme.colorScheme.tertiary
                            HomeMoodChip.HIP_HOP -> Color(0xFFFF8A50)
                            HomeMoodChip.ELECTRONIC -> Color(0xFF2EE6D6)
                            HomeMoodChip.POP -> Color(0xFFFF6B9D)
                            HomeMoodChip.RNB -> Color(0xFF10B981)
                        }
                        Surface(
                            onClick = { onSelectMood(chip) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) chipColor else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (selected) chipColor else chipColor.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.testTag("home_mood_${chip.name.lowercase()}")
                        ) {
                            Text(
                                text = chip.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color(0xFF0A0D14) else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // Live Music Feed Hub + 24/7 Radio + Daily Live Charts + Fresh Underground Drops
            if (homeState.searchQuery.isBlank()) {
                item(key = "home_live_music_hub", contentType = "live_music_hub") {
                    LiveMusicHubSection(
                        isGoogleSignedIn = isGoogleSignedIn,
                        syncStatus = liveSyncStatus,
                        onSignInClick = onEditProfile,
                        onSyncNow = onSyncLiveFeeds,
                        onToggleAutoSync = onToggleLiveAutoSync,
                        onSelectRegion = onSelectLiveRegion,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                item(key = "home_live_radio_section", contentType = "live_radio_section") {
                    LiveRadioSection(
                        stations = liveRadioStations,
                        currentTrackId = playbackState.currentTrack?.id,
                        onPlayStation = { station ->
                            onPlayTrack(station, liveRadioStations)
                        },
                        isSyncing = liveSyncStatus.isSyncing,
                        isPlaying = playbackState.isPlaying,
                        onRetry = onSyncLiveFeeds
                    )
                }
                if (liveCharts.isNotEmpty()) {
                    item(key = "home_live_charts_section", contentType = "live_charts_section") {
                        LiveChartsSection(
                            entries = liveCharts,
                            regionCode = liveSyncStatus.regionCode,
                            matchedTracksById = chartMatches,
                            onChartEntryClick = { entry, matched ->
                                if (matched != null) {
                                    onPlayTrack(matched, allTracks)
                                } else {
                                    onPlayOrSearchInApp(
                                        entry.title,
                                        entry.artist,
                                        "${entry.album} • #${entry.rank} ${entry.regionCode} Chart",
                                        entry.genre,
                                        "Commercial Chart Release",
                                        entry.artworkUri
                                    )
                                }
                            }
                        )
                    }
                }
                if (liveFreshDrops.isNotEmpty() || isLoadingMoreTrending) {
                    item(key = "home_fresh_drops_section", contentType = "fresh_drops_section") {
                        FreshDropsSection(
                            tracks = liveFreshDrops,
                            currentTrackId = playbackState.currentTrack?.id,
                            onPlayTrack = { track ->
                                onPlayTrack(track, liveFreshDrops)
                            },
                            selectedWindow = trendingWindow,
                            isLoadingMore = isLoadingMoreTrending,
                            dislikedCount = dislikedCount,
                            onSelectWindow = onSelectTrendingWindow,
                            onLoadMoreNew = onLoadMoreNewTrending,
                            onDislikeTrack = onDislikeTrack,
                            onResetDisliked = onResetDislikedTracks
                        )
                    }
                }
            }

        // LIVE TOP SEARCH RESULTS (when user searches at the top)
        if (homeState.searchQuery.isNotBlank()) {
            item(key = "search_header", contentType = "section_header") {
                Text(
                    text = "Search Results (${homeState.searchResults.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            if (homeState.searchResults.isEmpty()) {
                item(key = "search_empty", contentType = "status_card") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (homeState.isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (homeState.isSearching) {
                                    "Searching full-length songs & playlists..."
                                } else {
                                    "No free full stream found yet for \"${homeState.searchQuery}\""
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (!homeState.isSearching) {
                    item(key = "search_fallback_actions", contentType = "status_actions") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Button(
                                onClick = { openSearchInYouTubeMusic(context, homeState.searchQuery) },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("search_youtube_music_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Search \"${homeState.searchQuery}\" on YouTube Music")
                            }
                            FilledTonalButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("clear_search_back_to_live")
                            ) {
                                Text("Back to Live Music & Radio")
                            }
                        }
                    }
                }
            } else {
                items(uniqueSearchResults, key = { "search_${it.id}" }, contentType = { "search_track_row" }) { track ->
                    val isCurrent = playbackState.currentTrack?.id == track.id
                    val isPinned = track.id in pinnedTrackIds
                    Surface(
                        onClick = { onPlayTrack(track, homeState.searchResults) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(
                                track = track,
                                modifier = Modifier.size(50.dp),
                                cornerRadius = 13.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${track.artist} • ${track.genre}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                TrackSourceBadge(source = track.source)
                            }
                            Text(
                                text = formatDuration(track.durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(onClick = { onTogglePinSpeedDial(track) }) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Rounded.Bolt else Icons.Rounded.Add,
                                    contentDescription = if (isPinned) "Pinned to Speed Dial" else "Pin to Speed Dial",
                                    tint = if (isPinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Loading Indicator (Material 3 Expressive Morphing Polygon Indicator)
        if (homeState.isLoadingOnline && homeState.topCharts.isEmpty() && homeState.fullStreamPicks.isEmpty()) {
            item(key = "home_loading_online", contentType = "status_card") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            strokeWidth = 3.5.dp
                        )
                        Column {
                            Text(
                                text = "Loading Live Charts & Funk Playlists",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Fetching real songs, today's top charts, and full streams...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else if (homeState.onlineLoadFailed && allTracks.isEmpty()) {
            item(key = "home_offline_error", contentType = "status_card") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Offline / Connection Needed", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Connect to load live charts, or scan songs stored on your phone.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        FilledTonalButton(onClick = onRefreshOnline) {
                            Text("Retry")
                        }
                    }
                }
            }
        }

        // SPEED DIAL SECTION
        val slots = homeState.speedDialSlots.ifEmpty {
            allTracks.take(6).mapIndexed { idx, track -> SpeedDialSlot(idx, track) }
        }
        if (slots.isNotEmpty()) {
            item(key = "home_speed_dial", contentType = "speed_dial_grid") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = "Speed Dial",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "One-tap launch • Customize any tile",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!hasAudioPermission) {
                            TextButton(onClick = onOpenLibrary) {
                                Text("Phone Songs")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        slots.chunked(2).forEach { rowSlots ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowSlots.forEach { slot ->
                                    val isCurrent = playbackState.currentTrack?.id == slot.track.id
                                    SpeedDialTile(
                                        slot = slot,
                                        isCurrent = isCurrent,
                                        isPlaying = isCurrent && playbackState.isPlaying,
                                        onPlay = {
                                            onPlayTrack(slot.track, slots.map { it.track })
                                        },
                                        onEdit = { editingSlotIndex = slot.slotIndex },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowSlots.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // REAL PLAYLISTS (Funk & Live Global Playlists)
        if (homeState.playlists.isNotEmpty()) {
            item(key = "home_playlists_section", contentType = "horizontal_playlists") {
                val uniquePlaylists = remember(homeState.playlists) { homeState.playlists.distinctBy { it.id } }
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Real Playlists & Funk",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Live Funk grooves, Top Charts & curated collections",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uniquePlaylists, key = { it.id }, contentType = { "playlist_card" }) { playlist ->
                            OnlinePlaylistCard(
                                playlist = playlist,
                                onClick = { onOpenPlaylist(playlist) }
                            )
                        }
                    }
                }
            }
        }

        // TRENDING FULL-LENGTH SONGS
        if (homeState.topCharts.isNotEmpty()) {
            item(key = "home_top_charts_section", contentType = "horizontal_top_charts") {
                val uniqueCharts = remember(homeState.topCharts) { homeState.topCharts.distinctBy { it.id } }
                Column {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = "Trending Full-Length Songs",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Full songs, ad-free — no 30-second previews",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uniqueCharts, key = { it.id }, contentType = { "top_chart_card" }) { track ->
                            TopChartCard(
                                track = track,
                                isCurrent = playbackState.currentTrack?.id == track.id,
                                onClick = { onPlayTrack(track, homeState.topCharts) }
                            )
                        }
                    }
                }
            }
        }

        // RECOMMENDED FOR YOU (Usage-Based Smart Mixes + Tracks)
        if (homeState.smartMixes.isNotEmpty()) {
            item(key = "home_smart_mixes_section", contentType = "horizontal_smart_mixes") {
                val uniqueMixes = remember(homeState.smartMixes) { homeState.smartMixes.distinctBy { it.id } }
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Recommended From Your Listening",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (homeState.totalPlaysCount > 0) {
                                    "Adapted from ${homeState.totalPlaysCount} plays & your ${outputState.routeType.shortLabel} usage"
                                } else {
                                    "Adapts automatically as you play, skip, and switch earphones"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uniqueMixes, key = { it.id }, contentType = { "smart_mix_card" }) { mix ->
                            SmartMixCard(
                                mix = mix,
                                onPlay = { onPlayMix(mix) }
                            )
                        }
                    }
                }
            }
        }

        // PERSONALIZED TRACK PICKS
        if (uniqueRecs.isNotEmpty()) {
            item(key = "home_recommendations_header", contentType = "section_header") {
                Text(
                    text = "Picked For Right Now",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            items(uniqueRecs, key = { it.track.id }, contentType = { "recommended_track_row" }) { rec ->
                RecommendedTrackRow(
                    rec = rec,
                    isPlaying = playbackState.currentTrack?.id == rec.track.id && playbackState.isPlaying,
                    onClick = {
                        onPlayTrack(rec.track, homeState.recommendations.map { it.track })
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
        }
    }

    selectedArtistPlaylist?.let { artistPl ->
        ModalBottomSheet(
            onDismissRequest = { selectedArtistPlaylist = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(artistPl.startHex),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(artistPl.startHex), Color(artistPl.endHex))
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = artistPl.language.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = artistPl.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "${artistPl.songs.size} curated tracks • Full songs",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.90f)
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        selectedArtistPlaylist = null
                        val query = artistPl.title
                            .substringBefore(" Essentials")
                            .substringBefore(" Vibes")
                            .substringBefore(" Hits")
                            .substringBefore(" OST")
                            .substringBefore(" &")
                            .trim()
                        onSearchQueryChange(query)
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_artist_playlist_in_app")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Find Playable Streams In-App")
                }

                OutlinedButton(
                    onClick = {
                        openSearchInYouTubeMusic(context, artistPl.searchQuery)
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_artist_playlist_youtube_music")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Playlist on YouTube Music")
                }

                val artistMatches = remember(artistPl, allTracks) {
                    artistPl.songs.associate { song ->
                        val key = song.title.substringBefore(" (")
                        song.id to allTracks.firstOrNull { track ->
                            track.title.contains(key, ignoreCase = true) ||
                                (song.title.startsWith("still love you", true) &&
                                    track.title.contains("still love", true))
                        }
                    }
                }
                val uniqueArtistSongs = remember(artistPl.songs) { artistPl.songs.distinctBy { it.id } }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                ) {
                    items(uniqueArtistSongs, key = { it.id }, contentType = { "artist_song_row" }) { song ->
                        val matchedTrack = artistMatches[song.id]
                        val rowArt = matchedTrack?.artworkUri ?: spotlightArtwork[song.id]
                        Surface(
                            onClick = {
                                selectedArtistPlaylist = null
                                if (matchedTrack != null) {
                                    onPlayTrack(matchedTrack, allTracks)
                                } else {
                                    onPlayOrSearchInApp(
                                        song.title,
                                        song.artist,
                                        song.subtitle,
                                        song.language,
                                        song.labelInfo,
                                        rowArt
                                    )
                                }
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (matchedTrack != null) SignalGreen.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ArtworkImage(
                                    artworkUri = rowArt,
                                    contentDescription = "${song.title} cover art",
                                    modifier = Modifier.size(48.dp),
                                    cornerRadius = 12.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${song.artist} • ${song.subtitle}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (matchedTrack != null) "Play" else "Info",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (matchedTrack != null) SignalGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    unavailableSongInfo?.let { info ->
        ModalBottomSheet(
            onDismissRequest = onDismissUnavailableSong,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ArtworkImage(
                        artworkUri = info.artworkUri,
                        contentDescription = "${info.title} official cover",
                        modifier = Modifier.size(84.dp),
                        cornerRadius = 20.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = info.labelInfo.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = info.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${info.artist} • ${info.subtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "This song is a copyrighted label release (licensed to Spotify / Apple Music and protected by DRM), so Cadence cannot stream or pull the full audio file directly without their app. You can play similar full-length ${info.language} music right now, or import your own audio file from your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                Button(
                    onClick = {
                        openSearchInYouTubeMusic(context, "${info.title} ${info.artist}")
                        onDismissUnavailableSong()
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("open_on_youtube_music_info")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open on YouTube Music")
                }

                FilledTonalButton(
                    onClick = { onPlaySimilarVibe(info.language) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("play_similar_full_vibe")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play Similar Full-Length ${info.language} Vibe")
                }

                OutlinedButton(
                    onClick = {
                        onDismissUnavailableSong()
                        onImportAudioFiles()
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("import_audio_from_song_info")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import Your Own Audio File")
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Playlist Detail Modal Sheet with Material 3 Expressive SplitButtonLayout
    playlistViewer.playlist?.let { playlist ->
        ModalBottomSheet(
            onDismissRequest = onDismissPlaylist,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ArtworkImage(
                        artworkUri = playlist.artworkUri,
                        contentDescription = playlist.title,
                        modifier = Modifier.size(76.dp),
                        cornerRadius = 20.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.genre.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(playlist.accentHex)
                        )
                        Text(
                            text = playlist.title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "By ${playlist.curator} • ${playlistViewer.tracks.size} songs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (playlistViewer.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(strokeWidth = 3.5.dp)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                playlistViewer.tracks.firstOrNull()?.let {
                                    onPlayTrack(it, playlistViewer.tracks)
                                    onDismissPlaylist()
                                }
                            },
                            shape = RoundedCornerShape(
                                topStart = 999.dp,
                                bottomStart = 999.dp,
                                topEnd = 10.dp,
                                bottomEnd = 10.dp
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                            Text("Play Playlist")
                        }
                        FilledTonalButton(
                            onClick = {
                                val shuffled = playlistViewer.tracks.shuffled()
                                shuffled.firstOrNull()?.let {
                                    onPlayTrack(it, shuffled)
                                    onDismissPlaylist()
                                }
                            },
                            shape = RoundedCornerShape(
                                topStart = 10.dp,
                                bottomStart = 10.dp,
                                topEnd = 999.dp,
                                bottomEnd = 999.dp
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle playlist",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val uniquePlaylistTracks = remember(playlistViewer.tracks) {
                        playlistViewer.tracks.distinctBy { it.id }
                    }
                    LazyColumn(
                        modifier = Modifier.height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uniquePlaylistTracks, key = { it.id }, contentType = { "playlist_track_row" }) { track ->
                            Surface(
                                onClick = {
                                    onPlayTrack(track, playlistViewer.tracks)
                                    onDismissPlaylist()
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrackArtwork(
                                        track = track,
                                        modifier = Modifier.size(48.dp),
                                        cornerRadius = 12.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            TrackSourceBadge(source = track.source)
                                            Text(
                                                text = track.artist,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatDuration(track.durationMs),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // Speed Dial Slot Picker Modal
    editingSlotIndex?.let { slotIdx ->
        ModalBottomSheet(
            onDismissRequest = { editingSlotIndex = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Pin Song to Speed Dial #${slotIdx + 1}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                val uniquePickerTracks = remember(allTracks) { allTracks.distinctBy { it.id } }
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uniquePickerTracks, key = { it.id }, contentType = { "speed_dial_picker_row" }) { track ->
                        Surface(
                            onClick = {
                                onAssignSpeedDialSlot(slotIdx, track)
                                editingSlotIndex = null
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TrackArtwork(
                                    track = track,
                                    modifier = Modifier.size(44.dp),
                                    cornerRadius = 12.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${track.artist} • ${track.source.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = "Pin track",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun SpeedDialTile(
    slot: SpeedDialSlot,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val perf = LocalPerformanceProfile.current
    val cornerRadius by animateDpAsState(
        targetValue = if (isCurrent) 24.dp else 16.dp,
        animationSpec = if (perf.reduceAnimations) {
            androidx.compose.animation.core.tween(80)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy)
        },
        label = "sd_corner"
    )
    val borderColor = if (isCurrent) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        onClick = onPlay,
        shape = RoundedCornerShape(cornerRadius),
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(if (isCurrent) 1.5.dp else 1.dp, borderColor),
        modifier = modifier.testTag("speed_dial_slot_${slot.slotIndex}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                TrackArtwork(
                    track = slot.track,
                    modifier = Modifier.size(48.dp),
                    cornerRadius = 12.dp
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = slot.track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = slot.track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("speed_dial_edit_${slot.slotIndex}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Change Speed Dial song",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun OnlinePlaylistCard(
    playlist: OnlinePlaylist,
    onClick: () -> Unit
) {
    val accent = Color(playlist.accentHex)
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = Modifier
            .width(196.dp)
            .testTag("playlist_card_${playlist.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box {
                ArtworkImage(
                    artworkUri = playlist.artworkUri,
                    contentDescription = playlist.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp),
                    cornerRadius = 18.dp
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = playlist.genre,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${playlist.curator} • ${playlist.trackCount} songs",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TopChartCard(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Box {
            TrackArtwork(
                track = track,
                modifier = Modifier
                    .size(134.dp)
                    .border(
                        width = if (isCurrent) 2.dp else 0.dp,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(20.dp)
                    ),
                cornerRadius = 20.dp
            )
            TrackSourceBadge(
                source = track.source,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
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
}

@Composable
private fun SmartMixCard(
    mix: SmartMix,
    onPlay: () -> Unit
) {
    val accent = Color(mix.accentHex)
    val mixBrush = remember(accent) {
        Brush.linearGradient(
            listOf(
                accent.copy(alpha = 0.24f),
                Color.Transparent
            )
        )
    }
    Card(
        onClick = onPlay,
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(240.dp)
            .testTag("smart_mix_${mix.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(mixBrush)
                .padding(14.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.20f)
                    ) {
                        Text(
                            text = "FOR YOU",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play ${mix.title}",
                            tint = Color(0xFF0A0D12),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = mix.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = mix.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = mix.subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
            }
        }
    }
}

@Composable
private fun RecommendedTrackRow(
    rec: RecommendedTrack,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackArtwork(
                track = rec.track,
                modifier = Modifier.size(56.dp),
                cornerRadius = 14.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rec.track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${rec.track.artist} • ${rec.track.genre}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TrackSourceBadge(source = rec.track.source)
                    Text(
                        text = rec.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formatDuration(rec.track.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
