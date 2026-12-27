package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.AudioQualityDetector
import com.example.data.SpotifyApiService
import com.example.model.PlaybackUiState
import com.example.model.SpotifyTrackMetadata
import com.example.model.Track
import com.example.ui.components.ArtworkImage
import com.example.ui.components.LosslessQualityBadge
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackSourceBadge
import com.example.ui.components.formatDuration
import com.example.ui.theme.SignalGreen
import com.example.ui.viewmodel.GenreTile
import com.example.ui.viewmodel.LibraryFilter
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.SpotifyStyleGenres

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    libraryState: LibraryUiState,
    playbackState: PlaybackUiState,
    pinnedTrackIds: Set<String>,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (LibraryFilter) -> Unit,
    onSelectGenre: (String) -> Unit,
    onBrowseGenre: (GenreTile) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onImportAudioFolder: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onRescanDeviceMusic: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTogglePinSpeedDial: (Track) -> Unit,
    isSpotifyConfigured: Boolean = false,
    spotifySearchResults: List<SpotifyTrackMetadata> = emptyList(),
    spotifyNewReleases: List<SpotifyTrackMetadata> = emptyList(),
    isSearchingSpotify: Boolean = false,
    spotifyError: String? = null,
    onResolveSpotifyLink: (String) -> Unit = {},
    onRefreshSpotifyReleases: () -> Unit = {},
    onPlaySpotifyItem: (SpotifyTrackMetadata) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uniqueGenres = remember(libraryState.availableGenres) {
        libraryState.availableGenres.distinct()
    }
    val uniqueFilteredTracks = remember(libraryState.filteredTracks) {
        libraryState.filteredTracks.distinctBy { it.id }
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "library_header", contentType = "library_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Discover & Library",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${libraryState.tracks.size} full-length online & phone songs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (libraryState.hasAudioPermission || libraryState.importedFolderCount > 0) {
                    IconButton(
                        onClick = onRescanDeviceMusic,
                        modifier = Modifier.testTag("rescan_music_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan phone music and folders",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Live Search across Real Artists, Songs, and Genres
        item(key = "library_search", contentType = "library_search") {
            OutlinedTextField(
                value = libraryState.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search songs, artists, or paste Spotify link...") },
                leadingIcon = {
                    if (libraryState.isSearchingOnline || isSearchingSpotify) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    }
                },
                trailingIcon = {
                    if (libraryState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input")
            )
        }

        // One-tap Spotify link resolver when a user pastes an open.spotify.com URL or spotify: URI
        if (SpotifyApiService.isSpotifyLink(libraryState.searchQuery)) {
            item(key = "spotify_link_banner", contentType = "spotify_link_banner") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SignalGreen.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SignalGreen.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "Spotify link detected",
                                style = MaterialTheme.typography.titleSmall,
                                color = SignalGreen
                            )
                            Text(
                                text = "Look up official track art & match inside Cadence",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onResolveSpotifyLink(libraryState.searchQuery) },
                            enabled = !isSearchingSpotify,
                            modifier = Modifier.testTag("spotify_link_lookup_button")
                        ) {
                            Text("Look Up")
                        }
                    }
                }
            }
        }

        // Spotify Web API Catalog & Link Lookup Card
        item(key = "spotify_catalog_section", contentType = "spotify_catalog_section") {
            SpotifyCatalogSection(
                isConfigured = isSpotifyConfigured,
                searchQuery = libraryState.searchQuery,
                searchResults = spotifySearchResults,
                newReleases = spotifyNewReleases,
                isLoading = isSearchingSpotify,
                errorMessage = spotifyError,
                onRefreshReleases = onRefreshSpotifyReleases,
                onPlaySpotifyItem = onPlaySpotifyItem
            )
        }

        // Source & Genre Filters
        item(key = "library_filters", contentType = "library_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LibraryFilter.entries, key = { it.name }, contentType = { "filter_chip" }) { filter ->
                        FilterChip(
                            selected = libraryState.selectedFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uniqueGenres, key = { it }, contentType = { "genre_chip" }) { genre ->
                        FilterChip(
                            selected = libraryState.selectedGenre == genre,
                            onClick = { onSelectGenre(genre) },
                            label = { Text(genre) }
                        )
                    }
                }
            }
        }

        // Colorful Spotify-Style Browse Genres Grid (shown when search is empty)
        if (libraryState.searchQuery.isBlank()) {
            item(key = "library_genre_grid", contentType = "library_genre_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Browse Real Genres",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    SpotifyStyleGenres.chunked(2).forEach { rowTiles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowTiles.forEach { tile ->
                                val tileBrush = remember(tile.startHex, tile.endHex) {
                                    Brush.linearGradient(
                                        listOf(Color(tile.startHex), Color(tile.endHex))
                                    )
                                }
                                Surface(
                                    onClick = { onBrowseGenre(tile) },
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color(tile.startHex),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(68.dp)
                                        .testTag("genre_tile_${tile.id}")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(tileBrush)
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = tile.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (rowTiles.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Device Music Scanner & Zero-Permission Import Card
        item(key = "library_device_card", contentType = "library_device_card") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Smartphone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (libraryState.hasAudioPermission || libraryState.importedFolderCount > 0 || libraryState.deviceTrackCount > 0) {
                                "Phone Music (${libraryState.deviceTrackCount} local • ${libraryState.importedFolderCount} folders)"
                            } else {
                                "Play Full Songs Stored on Your Phone"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (libraryState.isScanning) {
                            "Scanning folders for full-length songs..."
                        } else if (libraryState.hasAudioPermission || libraryState.importedFolderCount > 0) {
                            "Import a music folder once — MP3, M4A, FLAC, ALAC, WAV, AIFF & DSD play ad-free."
                        } else {
                            "Pick a music folder to load lossless & compressed songs, scan your phone, or pick files."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onImportAudioFolder,
                            enabled = !libraryState.isScanning,
                            modifier = Modifier.testTag("import_audio_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CreateNewFolder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import Folder")
                        }
                        if (!libraryState.hasAudioPermission) {
                            OutlinedButton(
                                onClick = onRequestAudioPermission,
                                modifier = Modifier.testTag("scan_phone_music_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LibraryMusic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan Phone")
                            }
                        }
                        OutlinedButton(
                            onClick = onImportAudioFiles,
                            enabled = !libraryState.isScanning,
                            modifier = Modifier.testTag("import_audio_files_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import Files")
                        }
                    }
                }
            }
        }

        if (uniqueFilteredTracks.isEmpty()) {
            item(key = "library_empty", contentType = "library_empty") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (libraryState.isSearchingOnline) "Searching live catalogs..." else "No matching songs yet",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Try searching an artist or song (like Sabrina Carpenter or Funk).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uniqueFilteredTracks, key = { it.id }, contentType = { "library_track_row" }) { track ->
                val isCurrent = playbackState.currentTrack?.id == track.id
                val isPinned = track.id in pinnedTrackIds

                Surface(
                    onClick = { onPlayTrack(track, libraryState.filteredTracks) },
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
                        .testTag("library_track_${track.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(
                            track = track,
                            modifier = Modifier.size(52.dp),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TrackSourceBadge(source = track.source)
                                if (AudioQualityDetector.isTrackLossless(track)) {
                                    LosslessQualityBadge(quality = AudioQualityDetector.inferFromTrack(track))
                                }
                            }
                        }
                        Text(
                            text = formatDuration(track.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(
                            onClick = { onTogglePinSpeedDial(track) },
                            modifier = Modifier.testTag("pin_speed_dial_${track.id}")
                        ) {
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
}

@Composable
private fun SpotifyCatalogSection(
    isConfigured: Boolean,
    searchQuery: String,
    searchResults: List<SpotifyTrackMetadata>,
    newReleases: List<SpotifyTrackMetadata>,
    isLoading: Boolean,
    errorMessage: String?,
    onRefreshReleases: () -> Unit,
    onPlaySpotifyItem: (SpotifyTrackMetadata) -> Unit
) {
    val items = if (searchQuery.trim().length >= 2) searchResults else newReleases
    val showingSearch = searchQuery.trim().length >= 2

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, SignalGreen.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("spotify_catalog_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showingSearch) "Spotify Search Results" else "Spotify Web API Catalog",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = SignalGreen
                    )
                    Text(
                        text = when {
                            isConfigured && showingSearch -> "Matches stream inside Cadence (never opens Spotify)"
                            isConfigured -> "Live new releases with official artwork & in-app matching"
                            else -> "Connect Spotify API keys in Secrets or paste a Spotify link above"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isConfigured) {
                    IconButton(
                        onClick = onRefreshReleases,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("spotify_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Spotify releases",
                            tint = SignalGreen
                        )
                    }
                }
            }

            if (!isConfigured && items.isEmpty()) {
                Text(
                    text = "Add SPOTIFY_CLIENT_ID and SPOTIFY_CLIENT_SECRET in the AI Studio Secrets panel to enable live Spotify track search and new releases. You can also paste any open.spotify.com/track link above right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (!errorMessage.isNullOrBlank() && items.isEmpty()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (isLoading && items.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = SignalGreen
                    )
                    Text(
                        text = "Querying Spotify catalog...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (items.isNotEmpty()) {
                val uniqueItems = remember(items) { items.distinctBy { it.id } }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(uniqueItems, key = { it.id }, contentType = { "spotify_track_card" }) { item ->
                        Surface(
                            onClick = { onPlaySpotifyItem(item) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .width(156.dp)
                                .testTag("spotify_track_${item.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ArtworkImage(
                                    artworkUri = item.artworkUri,
                                    contentDescription = "${item.title} cover art",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp),
                                    cornerRadius = 12.dp
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = when {
                                            item.isLinkResolved -> "LINK MATCH"
                                            item.isAlbumRelease -> "NEW RELEASE"
                                            else -> "SPOTIFY"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SignalGreen
                                    )
                                    if (item.durationMs > 0L) {
                                        Text(
                                            text = formatDuration(item.durationMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
