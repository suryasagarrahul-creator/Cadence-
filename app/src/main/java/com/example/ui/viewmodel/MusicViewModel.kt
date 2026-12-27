package com.example.ui.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.CadenceApplication
import com.example.audio.AudioQualityDetector
import com.example.data.SpotifyApiService
import com.example.model.AudioOutputState
import com.example.model.EarphoneType
import com.example.model.EqPreset
import com.example.model.EqualizerState
import com.example.model.LiveChartEntry
import com.example.model.LiveSyncStatus
import com.example.model.OnlinePlaylist
import com.example.model.PlaybackProgressState
import com.example.model.PlaybackUiState
import com.example.model.RecommendedTrack
import com.example.model.SmartMix
import com.example.model.SpeedDialSlot
import com.example.model.SpotifyTrackMetadata
import com.example.model.Track
import com.example.model.TrackSource
import android.util.Log
import com.example.perf.DevicePerformanceProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter(val label: String) {
    ALL("All"),
    FULL_ONLINE("Full Songs"),
    LOSSLESS("Lossless"),
    ON_PHONE("On Phone")
}

@Immutable
data class GenreTile(
    val id: String,
    val title: String,
    val audiusGenre: String?,
    val startHex: Long,
    val endHex: Long
)

val SpotifyStyleGenres: List<GenreTile> = listOf(
    GenreTile("tamil", "Tamil Hits", "Tamil", 0xFFFF6B9D, 0xFFF97316),
    GenreTile("malayalam", "Malayalam Hits", "Malayalam", 0xFF14B8A6, 0xFF0EA5E9),
    GenreTile("kannada", "Kannada Songs", "Kannada", 0xFFF59E0B, 0xFFEF4444),
    GenreTile("hindi", "Hindi & Desi", "Hindi", 0xFFA855F7, 0xFFEC4899),
    GenreTile("funk", "Funk & Groove", "Funk", 0xFF8B5CF6, 0xFFEC4899),
    GenreTile("hiphop", "Hip-Hop", "Hip-Hop/Rap", 0xFFF97316, 0xFFEF4444),
    GenreTile("electronic", "Electronic", "Electronic", 0xFF06B6D4, 0xFF3B82F6),
    GenreTile("pop", "Pop Hits", "Pop", 0xFFEC4899, 0xFFA855F7),
    GenreTile("rnb", "R&B & Soul", "R&B/Soul", 0xFF10B981, 0xFF06B6D4)
)

enum class HomeMoodChip(val label: String, val audiusGenre: String?) {
    ALL("For You", null),
    TAMIL("Tamil", "Tamil"),
    MALAYALAM("Malayalam", "Malayalam"),
    KANNADA("Kannada", "Kannada"),
    TRENDING("Trending", null),
    FUNK("Funk", "Funk"),
    HIP_HOP("Hip-Hop", "Hip-Hop/Rap"),
    ELECTRONIC("Electronic", "Electronic"),
    POP("Pop", "Pop"),
    RNB("R&B", "R&B/Soul")
}

@Immutable
data class HomeUiState(
    val speedDialSlots: List<SpeedDialSlot> = emptyList(),
    val recommendations: List<RecommendedTrack> = emptyList(),
    val smartMixes: List<SmartMix> = emptyList(),
    val playlists: List<OnlinePlaylist> = emptyList(),
    val topCharts: List<Track> = emptyList(),
    val fullStreamPicks: List<Track> = emptyList(),
    val totalPlaysCount: Int = 0,
    val isLoadingOnline: Boolean = true,
    val onlineLoadFailed: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<Track> = emptyList(),
    val isSearching: Boolean = false,
    val selectedMood: HomeMoodChip = HomeMoodChip.ALL
)

@Immutable
data class LibraryUiState(
    val tracks: List<Track> = emptyList(),
    val filteredTracks: List<Track> = emptyList(),
    val onlineSearchResults: List<Track> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val selectedGenre: String = "All",
    val availableGenres: List<String> = listOf("All"),
    val hasAudioPermission: Boolean = false,
    val deviceTrackCount: Int = 0,
    val importedFolderCount: Int = 0,
    val isScanning: Boolean = false,
    val isSearchingOnline: Boolean = false
)

@Immutable
data class PlaylistViewerState(
    val playlist: OnlinePlaylist? = null,
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = false
)

@Immutable
data class UnavailableSongInfo(
    val title: String,
    val artist: String,
    val subtitle: String,
    val language: String,
    val labelInfo: String,
    val artworkUri: String?
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as CadenceApplication).container
    private val repository = container.repository
    private val playbackController = container.playbackController
    val equalizerEngine = container.equalizerEngine
    val audioRouteMonitor = container.audioRouteMonitor

    val playbackState: StateFlow<PlaybackUiState> = playbackController.playbackState
    val playbackProgressState: StateFlow<PlaybackProgressState> = playbackController.progressState
    val audioOutputState: StateFlow<AudioOutputState> = audioRouteMonitor.outputState
    val equalizerState: StateFlow<EqualizerState> = equalizerEngine.state
    val genrePresets: List<EqPreset> = equalizerEngine.genrePresets

    val isDarkTheme: StateFlow<Boolean> = repository.isDarkTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val forceSmoothMode: StateFlow<Boolean> = repository.forceSmoothMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val preferLosslessFloatOutput: StateFlow<Boolean> = repository.preferLosslessFloatOutput
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val losslessBypassEq: StateFlow<Boolean> = repository.losslessBypassEq
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val performanceProfile: StateFlow<DevicePerformanceProfile> = repository.forceSmoothMode
        .combine(MutableStateFlow(container.performanceProfile)) { forced, detected ->
            detected.withSmoothModeOverride(forced)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), container.performanceProfile)

    val setupCompleted: StateFlow<Boolean?> = repository.setupCompleted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val userDisplayName: StateFlow<String> = repository.userDisplayName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val userCountryCode: StateFlow<String> = repository.userCountryCode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.example.data.RegionLanguagesCatalog.detectDefaultCountryCode())

    val userStateName: StateFlow<String> = repository.userStateName
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            com.example.data.RegionLanguagesCatalog.detectDefaultState(
                com.example.data.RegionLanguagesCatalog.detectDefaultCountryCode()
            )
        )

    val preferredLanguages: StateFlow<Set<String>> = repository.preferredLanguages
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            com.example.data.RegionLanguagesCatalog.defaultSelectedLanguages(
                com.example.data.RegionLanguagesCatalog.detectDefaultCountryCode(),
                com.example.data.RegionLanguagesCatalog.detectDefaultState(
                    com.example.data.RegionLanguagesCatalog.detectDefaultCountryCode()
                )
            )
        )

    val preferredGenres: StateFlow<Set<String>> = repository.preferredGenres
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _selectedMood = MutableStateFlow(HomeMoodChip.ALL)
    private val _hasAudioPermission = MutableStateFlow(false)
    private val _isScanning = MutableStateFlow(false)
    private val _isLoadingOnline = MutableStateFlow(true)
    private val _onlineLoadFailed = MutableStateFlow(false)
    private val _isSearchingOnline = MutableStateFlow(false)
    private val _searchQuery = MutableStateFlow("")
    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    private val _selectedGenre = MutableStateFlow("All")
    private val _importStatusMessage = MutableStateFlow<String?>(null)
    val importStatusMessage: StateFlow<String?> = _importStatusMessage.asStateFlow()
    private val _playlistViewer = MutableStateFlow(PlaylistViewerState())
    val playlistViewer: StateFlow<PlaylistViewerState> = _playlistViewer.asStateFlow()

    val liveCharts: StateFlow<List<LiveChartEntry>> = repository.liveCharts
    val liveRadioStations: StateFlow<List<Track>> = repository.liveRadioStations
    val liveFreshDrops: StateFlow<List<Track>> = repository.liveFreshDrops
    val liveSyncStatus: StateFlow<LiveSyncStatus> = repository.liveSyncStatus
    val spotlightArtwork: StateFlow<Map<String, String>> = repository.spotlightArtwork
    val trendingWindow: StateFlow<com.example.data.TrendingFeedWindow> = repository.trendingWindow
    val dislikedTrackIds: StateFlow<Set<String>> = repository.dislikedTrackIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    private val _isLoadingMoreTrending = MutableStateFlow(false)
    val isLoadingMoreTrending: StateFlow<Boolean> = _isLoadingMoreTrending.asStateFlow()

    val isSpotifyConfigured: Boolean get() = repository.isSpotifyConfigured
    val spotifySearchResults: StateFlow<List<SpotifyTrackMetadata>> = repository.spotifySearchResults
    val spotifyNewReleases: StateFlow<List<SpotifyTrackMetadata>> = repository.spotifyNewReleases
    val spotifyError: StateFlow<String?> = repository.spotifyError
    private val _isSearchingSpotify = MutableStateFlow(false)
    val isSearchingSpotify: StateFlow<Boolean> = _isSearchingSpotify.asStateFlow()

    private val _unavailableSongInfo = MutableStateFlow<UnavailableSongInfo?>(null)
    val unavailableSongInfo: StateFlow<UnavailableSongInfo?> = _unavailableSongInfo.asStateFlow()

    private var searchJob: Job? = null
    private var catalogRefreshJob: Job? = null
    private var liveSyncJob: Job? = null
    private var liveAutoSyncLoopJob: Job? = null
    private var persistEqJob: Job? = null

    private val vmExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            Log.e("MusicViewModel", "Recovered from coroutine error", throwable)
        }
    }

    private fun launchSafe(block: suspend CoroutineScope.() -> Unit): Job {
        return viewModelScope.launch(vmExceptionHandler, block = block)
    }

    fun showStatusMessage(message: String) {
        if (message.isNotBlank()) {
            _importStatusMessage.value = message
        }
    }

    val allTracks: StateFlow<List<Track>> = repository.allTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedTrackIds: StateFlow<Set<String>> = repository.speedDialEntities
        .combine(allTracks) { slots, _ -> slots.map { it.trackId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val homeUiState: StateFlow<HomeUiState> = combine(
        allTracks,
        repository.speedDialEntities,
        repository.usageHistory,
        audioOutputState,
        repository.onlinePlaylists,
        repository.topChartTracks,
        _isLoadingOnline,
        _onlineLoadFailed,
        _searchQuery,
        repository.searchResults,
        _isSearchingOnline,
        _selectedMood
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val tracks = values[0] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val speedDialEntities = values[1] as List<com.example.data.SpeedDialEntity>
        @Suppress("UNCHECKED_CAST")
        val usageList = values[2] as List<com.example.data.TrackUsageEntity>
        val output = values[3] as AudioOutputState
        @Suppress("UNCHECKED_CAST")
        val playlists = values[4] as List<OnlinePlaylist>
        @Suppress("UNCHECKED_CAST")
        val topCharts = values[5] as List<Track>
        val loading = values[6] as Boolean
        val failed = values[7] as Boolean
        val query = values[8] as String
        @Suppress("UNCHECKED_CAST")
        val onlineSearch = values[9] as List<Track>
        val searching = values[10] as Boolean
        val mood = values[11] as HomeMoodChip

        val moodFilteredTracks = when (mood) {
            HomeMoodChip.ALL -> tracks
            HomeMoodChip.TRENDING -> topCharts.ifEmpty { tracks }
            HomeMoodChip.TAMIL -> tracks.filter {
                it.title.contains("Tamil", ignoreCase = true) ||
                    it.artist.contains("Tamil", ignoreCase = true) ||
                    it.genre.contains("Tamil", ignoreCase = true) ||
                    it.title.contains("Kollywood", ignoreCase = true) ||
                    it.title.contains("Veezha", ignoreCase = true)
            }.ifEmpty { tracks }
            HomeMoodChip.MALAYALAM -> tracks.filter {
                it.title.contains("Malayalam", ignoreCase = true) ||
                    it.artist.contains("Malayalam", ignoreCase = true) ||
                    it.genre.contains("Malayalam", ignoreCase = true) ||
                    it.title.contains("Disco", ignoreCase = true) ||
                    it.title.contains("Bethlehem", ignoreCase = true) ||
                    it.title.contains("Cha Cha", ignoreCase = true)
            }.ifEmpty { tracks }
            HomeMoodChip.KANNADA -> tracks.filter {
                it.title.contains("Kannada", ignoreCase = true) ||
                    it.artist.contains("Kannada", ignoreCase = true) ||
                    it.genre.contains("Kannada", ignoreCase = true)
            }.ifEmpty { tracks }
            else -> tracks.filter {
                it.genre.contains(mood.label, ignoreCase = true) ||
                    (mood.audiusGenre != null && it.genre.contains(mood.audiusGenre, ignoreCase = true)) ||
                    it.moodTag.contains(mood.label, ignoreCase = true)
            }.ifEmpty { tracks }
        }

        val trackMap = tracks.associateBy { it.id }
        val slots = speedDialEntities.mapNotNull { entity ->
            trackMap[entity.trackId]?.let { SpeedDialSlot(entity.slotIndex, it) }
        }
        val recommendations = repository.recommendationEngine.generateRecommendations(
            allTracks = moodFilteredTracks,
            usageList = usageList,
            currentRoute = output.routeType
        )
        val mixes = repository.recommendationEngine.buildSmartMixes(
            allTracks = tracks,
            usageList = usageList,
            currentRoute = output.routeType
        )
        val fullStreams = tracks.filter { it.source == TrackSource.AUDIUS_FULL }
        val totalPlays = usageList.sumOf { it.playCount }
        val matchingTracks = if (query.isBlank()) {
            emptyList()
        } else {
            (onlineSearch + tracks).distinctBy { it.id }.filter { track ->
                track.title.contains(query, ignoreCase = true) ||
                    track.artist.contains(query, ignoreCase = true) ||
                    track.album.contains(query, ignoreCase = true) ||
                    track.genre.contains(query, ignoreCase = true)
            }
        }

        HomeUiState(
            speedDialSlots = slots,
            recommendations = recommendations.distinctBy { it.track.id },
            smartMixes = mixes.distinctBy { it.id },
            playlists = playlists.distinctBy { it.id },
            topCharts = topCharts.distinctBy { it.id },
            fullStreamPicks = fullStreams,
            totalPlaysCount = totalPlays,
            isLoadingOnline = loading,
            onlineLoadFailed = failed,
            searchQuery = query,
            searchResults = matchingTracks,
            isSearching = searching,
            selectedMood = mood
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    val libraryUiState: StateFlow<LibraryUiState> = combine(
        allTracks,
        repository.searchResults,
        _searchQuery,
        _selectedFilter,
        _selectedGenre,
        _hasAudioPermission,
        _isScanning,
        _isSearchingOnline,
        repository.importedFolderCount,
        liveRadioStations
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val tracks = values[0] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val onlineSearch = values[1] as List<Track>
        val query = values[2] as String
        val filter = values[3] as LibraryFilter
        val genre = values[4] as String
        val hasPermission = values[5] as Boolean
        val scanning = values[6] as Boolean
        val searchingOnline = values[7] as Boolean
        val folderCount = values[8] as Int
        @Suppress("UNCHECKED_CAST")
        val radioStations = values[9] as List<Track>

        val losslessRadio = radioStations.filter { AudioQualityDetector.isTrackLossless(it) }
        val genres = listOf("All") + tracks.map { it.genre }.filter { it.isNotBlank() }.distinct().sorted()
        val basePool = if (filter == LibraryFilter.LOSSLESS) {
            (tracks + losslessRadio).distinctBy { it.id }
        } else {
            tracks
        }
        val combinedPool = if (query.isNotBlank()) {
            (onlineSearch + basePool).distinctBy { it.id }
        } else {
            basePool
        }

        val filtered = combinedPool.filter { track ->
            val matchesFilter = when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.FULL_ONLINE -> track.source == TrackSource.AUDIUS_FULL
                LibraryFilter.LOSSLESS -> AudioQualityDetector.isTrackLossless(track)
                LibraryFilter.ON_PHONE -> track.source == TrackSource.DEVICE_LOCAL
            }
            val matchesGenre = genre == "All" || track.genre.equals(genre, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                track.title.contains(query, ignoreCase = true) ||
                track.artist.contains(query, ignoreCase = true) ||
                track.album.contains(query, ignoreCase = true) ||
                track.genre.contains(query, ignoreCase = true)
            matchesFilter && matchesGenre && matchesQuery
        }

        LibraryUiState(
            tracks = tracks,
            filteredTracks = filtered.distinctBy { it.id },
            onlineSearchResults = onlineSearch,
            searchQuery = query,
            selectedFilter = filter,
            selectedGenre = genre,
            availableGenres = genres,
            hasAudioPermission = hasPermission,
            deviceTrackCount = tracks.count { it.source == TrackSource.DEVICE_LOCAL },
            importedFolderCount = folderCount,
            isScanning = scanning,
            isSearchingOnline = searchingOnline
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    init {
        playbackController.connect()
        launchSafe {
            val saved = repository.getLastPlayedTrackWithPosition()
            if (saved != null) {
                playbackController.restoreLastPlayedTrack(saved.first, saved.second)
            }
            allTracks
                .distinctUntilChangedBy { it.isNotEmpty() }
                .collect { tracks ->
                    playbackController.seedInitialQueueIfEmpty(tracks)
                }
        }
        loadOnlineCatalog()
        launchSafe {
            repository.refreshImportedMusic()
        }
        launchSafe {
            combine(audioOutputState, repository.autoSwitchEq) { output, autoSwitch ->
                output to autoSwitch
            }.collect { (output, autoSwitch) ->
                equalizerEngine.setAutoSwitch(autoSwitch)
                if (autoSwitch) {
                    applySavedOrSuggestedProfile(output)
                }
            }
        }
        launchSafe {
            combine(
                repository.preferLosslessFloatOutput,
                repository.losslessBypassEq
            ) { preferFloat, bypassEq ->
                preferFloat to bypassEq
            }.collect { (preferFloat, bypassEq) ->
                playbackController.setLosslessPreferences(
                    preferFloatOutput = preferFloat,
                    bypassEq = bypassEq
                )
            }
        }
        launchSafe {
            repository.liveAutoSyncEnabled.collect { enabled ->
                liveAutoSyncLoopJob?.cancel()
                if (enabled) {
                    liveAutoSyncLoopJob = launchSafe {
                        while (true) {
                            delay(5 * 60_000L)
                            if (liveSyncJob?.isActive != true) {
                                repository.syncLiveMusicFeeds()
                            }
                        }
                    }
                }
            }
        }
    }

    fun loadOnlineCatalog() {
        if (catalogRefreshJob?.isActive == true) return
        catalogRefreshJob = launchSafe {
            _isLoadingOnline.value = true
            _onlineLoadFailed.value = false
            try {
                val ok = repository.refreshOnlineCatalog()
                _onlineLoadFailed.value = !ok
                if (ok) {
                    launchSafe { repository.refreshExtendedCatalogExtras() }
                }
                launchSafe { repository.refreshSpotlightArtwork() }
                syncLiveFeedsInternal(showBanner = false, regionOverride = null)
                if (repository.isSpotifyConfigured) {
                    launchSafe {
                        repository.refreshSpotifyNewReleases(
                            market = repository.liveSyncStatus.value.regionCode.uppercase()
                        )
                    }
                }
            } finally {
                _isLoadingOnline.value = false
            }
        }
    }

    fun syncLiveFeedsNow() {
        syncLiveFeedsInternal(showBanner = true, regionOverride = null)
    }

    fun setLiveAutoSync(enabled: Boolean) {
        launchSafe {
            repository.setLiveAutoSyncEnabled(enabled)
            _importStatusMessage.value = if (enabled) {
                "Auto live sync enabled (every 5 min)"
            } else {
                "Auto live sync paused"
            }
        }
    }

    fun setLiveChartRegion(regionCode: String) {
        launchSafe {
            repository.setLiveChartRegion(regionCode)
            syncLiveFeedsInternal(showBanner = true, regionOverride = regionCode)
        }
    }

    private fun syncLiveFeedsInternal(showBanner: Boolean, regionOverride: String?) {
        if (liveSyncJob?.isActive == true) return
        liveSyncJob = launchSafe {
            val newCount = repository.syncLiveMusicFeeds(regionOverride)
            if (showBanner) {
                val err = repository.liveSyncStatus.value.lastError
                _importStatusMessage.value = when {
                    !err.isNullOrBlank() -> err
                    newCount > 0 -> "Live feeds updated • $newCount new items"
                    else -> "Live charts & FM stations are up to date"
                }
            }
        }
    }

    fun selectTrendingWindow(window: com.example.data.TrendingFeedWindow) {
        launchSafe {
            _isLoadingMoreTrending.value = true
            try {
                val count = repository.loadTrendingWindow(window = window, loadNextBatch = false)
                _importStatusMessage.value = if (count > 0) {
                    "Loaded $count ${window.label.lowercase()} songs"
                } else {
                    "Couldn't refresh ${window.label} right now"
                }
            } finally {
                _isLoadingMoreTrending.value = false
            }
        }
    }

    fun loadMoreNewTrending() {
        if (_isLoadingMoreTrending.value) return
        launchSafe {
            _isLoadingMoreTrending.value = true
            try {
                val window = repository.trendingWindow.value
                val count = repository.loadTrendingWindow(window = window, loadNextBatch = true)
                _importStatusMessage.value = if (count > 0) {
                    "Swapped in $count fresh trending songs"
                } else {
                    "No new batch reachable right now"
                }
            } finally {
                _isLoadingMoreTrending.value = false
            }
        }
    }

    fun dislikeTrack(track: Track) {
        launchSafe {
            repository.dislikeTrack(track.id)
            if (playbackState.value.currentTrack?.id == track.id) {
                playbackController.skipNext()
            }
            _importStatusMessage.value = "Hidden \"${track.title}\" — we'll show fresher songs"
        }
    }

    fun clearDislikedTracks() {
        launchSafe {
            repository.clearDislikedTracks()
            _isLoadingMoreTrending.value = true
            try {
                repository.loadTrendingWindow(window = repository.trendingWindow.value, loadNextBatch = false)
                _importStatusMessage.value = "Restored hidden songs"
            } finally {
                _isLoadingMoreTrending.value = false
            }
        }
    }

    fun openPlaylist(playlist: OnlinePlaylist) {
        launchSafe {
            _playlistViewer.value = PlaylistViewerState(
                playlist = playlist,
                tracks = playlist.tracks,
                isLoading = playlist.tracks.isEmpty()
            )
            val tracks = try {
                repository.loadPlaylistTracks(playlist)
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                playlist.tracks
            }
            _playlistViewer.value = PlaylistViewerState(
                playlist = playlist.copy(tracks = tracks, trackCount = tracks.size),
                tracks = tracks,
                isLoading = false
            )
        }
    }

    fun closePlaylistViewer() {
        _playlistViewer.value = PlaylistViewerState()
    }

    private suspend fun applySavedOrSuggestedProfile(output: AudioOutputState) {
        val saved = repository.getSavedEqProfileForOutput(output)
        if (saved != null) {
            val type = runCatching { EarphoneType.valueOf(saved.earphoneType) }
                .getOrDefault(output.suggestedEarphoneType)
            val bands = saved.bandLevelsCsv.split(",").mapNotNull { it.toIntOrNull() }
            equalizerEngine.applyEarphoneType(
                earphoneType = type,
                savedBandLevels = bands.takeIf { it.isNotEmpty() },
                savedBass = saved.bassBoost,
                savedVirtualizer = saved.virtualizer,
                savedPresetId = saved.presetId,
                savedEnabled = saved.enabled
            )
        } else {
            equalizerEngine.applyEarphoneType(output.suggestedEarphoneType)
        }
    }

    fun onPermissionStatusChanged(granted: Boolean) {
        _hasAudioPermission.value = granted
        if (granted) {
            scanDeviceLibrary()
        }
    }

    fun scanDeviceLibrary() {
        launchSafe {
            _isScanning.value = true
            try {
                repository.refreshDeviceMusic()
                repository.refreshImportedMusic()
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun importAudioUris(uris: List<String>) {
        if (uris.isEmpty()) return
        launchSafe {
            _isScanning.value = true
            try {
                repository.addImportedUris(uris)
                _importStatusMessage.value = "Added ${uris.size} audio ${if (uris.size == 1) "file" else "files"} to your library"
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun importAudioFolder(treeUri: String) {
        if (treeUri.isBlank()) return
        launchSafe {
            _isScanning.value = true
            try {
                val count = repository.addImportedFolder(treeUri)
                _importStatusMessage.value = if (count > 0) {
                    "Added $count full ${if (count == 1) "song" else "songs"} from folder"
                } else {
                    "No audio files found in that folder"
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun clearImportStatusMessage() {
        _importStatusMessage.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        if (SpotifyApiService.isSpotifyLink(query)) {
            _isSearchingOnline.value = false
            return
        }
        if (query.trim().length >= 2) {
            searchJob = launchSafe {
                delay(300L)
                _isSearchingOnline.value = true
                try {
                    if (repository.isSpotifyConfigured) {
                        launchSafe {
                            _isSearchingSpotify.value = true
                            try {
                                repository.searchSpotify(
                                    query = query,
                                    market = repository.liveSyncStatus.value.regionCode.uppercase()
                                )
                            } finally {
                                _isSearchingSpotify.value = false
                            }
                        }
                    }
                    repository.searchOnline(query)
                } finally {
                    _isSearchingOnline.value = false
                }
            }
        } else {
            _isSearchingOnline.value = false
            _isSearchingSpotify.value = false
            if (query.isBlank()) {
                repository.clearSearchResults()
            }
        }
    }

    fun resolveSpotifyLink(rawInput: String) {
        launchSafe {
            _isSearchingSpotify.value = true
            try {
                val result = repository.resolveSpotifyLink(rawInput)
                result.fold(
                    onSuccess = { meta ->
                        _importStatusMessage.value = "Found \"${meta.title}\" on Spotify — matching inside Cadence"
                        playSpotifyItem(meta)
                    },
                    onFailure = { err ->
                        _importStatusMessage.value = err.message ?: "Could not look up that Spotify link"
                    }
                )
            } finally {
                _isSearchingSpotify.value = false
            }
        }
    }

    fun refreshSpotifyNewReleases() {
        launchSafe {
            _isSearchingSpotify.value = true
            try {
                val list = repository.refreshSpotifyNewReleases(
                    market = repository.liveSyncStatus.value.regionCode.uppercase()
                )
                _importStatusMessage.value = if (list.isNotEmpty()) {
                    "Loaded ${list.size} Spotify new releases"
                } else {
                    repository.spotifyError.value ?: "No Spotify releases reachable right now"
                }
            } finally {
                _isSearchingSpotify.value = false
            }
        }
    }

    fun playSpotifyItem(item: SpotifyTrackMetadata) {
        playOrSearchInApp(
            title = item.title,
            artist = item.artist,
            subtitle = item.album,
            language = "Music",
            labelInfo = if (item.releaseDate != null) "Spotify Catalog • ${item.releaseDate}" else "Spotify Catalog",
            artworkUri = item.artworkUri
        )
    }

    fun updateLibraryFilter(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun updateSelectedGenre(genre: String) {
        _selectedGenre.value = genre
    }

    fun dismissUnavailableSongInfo() {
        _unavailableSongInfo.value = null
    }

    fun playSimilarFullLengthVibe(language: String) {
        launchSafe {
            _unavailableSongInfo.value = null
            _importStatusMessage.value = "Starting full-length $language vibe..."
            val tracks = repository.fetchSimilarFullLengthTracks(language)
            val firstPlayable = tracks.firstOrNull { it.source == TrackSource.AUDIUS_FULL }
                ?: tracks.firstOrNull()
            if (firstPlayable != null) {
                playTrack(firstPlayable, tracks)
            } else {
                _importStatusMessage.value = "No online stream reachable right now — try Live FM Radio"
            }
        }
    }

    fun playOrSearchInApp(
        title: String,
        artist: String,
        subtitle: String = "",
        language: String = "Music",
        labelInfo: String = "Commercial Label Release",
        artworkUri: String? = null
    ) {
        launchSafe {
            _isSearchingOnline.value = true
            try {
                val cleanTitle = title.substringBefore(" (").trim()
                val results = repository.searchOnline("$cleanTitle $artist")
                    .ifEmpty { repository.searchOnline(cleanTitle) }
                val best = results.firstOrNull { track ->
                    track.title.contains(cleanTitle, ignoreCase = true)
                }
                if (best != null) {
                    playTrack(best, results)
                    _importStatusMessage.value = "Playing \"${best.title}\" inside Cadence"
                } else {
                    _unavailableSongInfo.value = UnavailableSongInfo(
                        title = title,
                        artist = artist,
                        subtitle = subtitle.ifBlank { language },
                        language = language,
                        labelInfo = labelInfo,
                        artworkUri = artworkUri
                    )
                }
            } finally {
                _isSearchingOnline.value = false
            }
        }
    }

    fun playTrack(track: Track, contextQueue: List<Track>? = null) {
        val queue = contextQueue?.takeIf { it.isNotEmpty() } ?: allTracks.value
        val index = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackController.playQueue(queue, index)
    }

    fun playMix(mix: SmartMix) {
        if (mix.tracks.isNotEmpty()) {
            playbackController.playQueue(mix.tracks, 0)
        }
    }

    fun togglePlayPause() = playbackController.togglePlayPause()

    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)

    fun setMediaVolume(fraction: Float) = playbackController.setMediaVolume(fraction)

    fun skipNext() = playbackController.skipNext()

    fun skipPrevious() = playbackController.skipPrevious()

    fun toggleShuffle() = playbackController.toggleShuffle()

    fun cycleRepeatMode() = playbackController.cycleRepeatMode()

    fun setSleepTimer(minutes: Int?) = playbackController.setSleepTimer(minutes)

    fun clearPlaybackError() = playbackController.clearPlaybackError()

    fun togglePinToSpeedDial(track: Track, slotIndex: Int? = null) {
        launchSafe {
            repository.pinTrackToSpeedDial(track, slotIndex)
        }
    }

    fun toggleDarkTheme() {
        launchSafe {
            repository.setDarkTheme(!isDarkTheme.value)
        }
    }

    fun setForceSmoothMode(enabled: Boolean) {
        launchSafe {
            repository.setForceSmoothMode(enabled)
        }
    }

    fun setPreferLosslessFloatOutput(enabled: Boolean) {
        launchSafe {
            repository.setPreferLosslessFloatOutput(enabled)
            playbackController.setLosslessPreferences(
                preferFloatOutput = enabled,
                bypassEq = losslessBypassEq.value
            )
            _importStatusMessage.value = if (enabled) {
                "32-bit float PCM output enabled"
            } else {
                "Standard 16-bit PCM output enabled"
            }
        }
    }

    fun setLosslessBypassEq(enabled: Boolean) {
        launchSafe {
            repository.setLosslessBypassEq(enabled)
            playbackController.setLosslessPreferences(
                preferFloatOutput = preferLosslessFloatOutput.value,
                bypassEq = enabled
            )
            _importStatusMessage.value = if (enabled) {
                "Direct Lossless Mode on — EQ bypassed"
            } else {
                "Equalizer & DSP processing re-enabled"
            }
        }
    }

    fun syncProfileFromCloud(userId: String, fallbackName: String) {
        if (userId.isBlank()) return
        launchSafe {
            val result = container.userProfileRepository.getProfileOnce(userId)
            val remote = result.getOrNull()
            if (remote != null && remote.setupCompleted) {
                repository.saveSetupPreferences(
                    displayName = remote.displayName.ifBlank { fallbackName },
                    languages = remote.preferredLanguages.toSet().ifEmpty { preferredLanguages.value },
                    genres = remote.preferredGenres.toSet().ifEmpty { preferredGenres.value }
                )
            } else if (fallbackName.isNotBlank()) {
                repository.saveSetupPreferences(
                    displayName = fallbackName,
                    languages = preferredLanguages.value,
                    genres = preferredGenres.value
                )
            }
        }
    }

    fun markHelloSeen() {
        launchSafe {
            repository.markHelloSeen()
        }
    }

    fun fetchTracksForSetupLanguages(languages: Set<String>) {
        if (languages.isEmpty()) return
        launchSafe {
            _isSearchingOnline.value = true
            try {
                repository.loadLanguageTracks(languages)
            } finally {
                _isSearchingOnline.value = false
            }
        }
    }

    fun completeSetup(
        displayName: String,
        languages: Set<String>,
        genres: Set<String>,
        likedTracks: List<Track>,
        countryCode: String? = null,
        stateName: String? = null
    ) {
        launchSafe {
            repository.saveSetupPreferences(
                displayName = displayName,
                languages = languages,
                genres = genres,
                countryCode = countryCode,
                stateName = stateName
            )
            val currentUser = com.example.data.safeCurrentFirebaseUser(getApplication())
            if (currentUser != null) {
                container.userProfileRepository.saveProfile(
                    displayName = displayName,
                    languages = languages,
                    genres = genres,
                    setupCompleted = true
                )
            }
            likedTracks.take(6).forEachIndexed { idx, track ->
                repository.pinTrackToSpeedDial(track, idx)
            }
            if (languages.isNotEmpty()) {
                repository.loadLanguageTracks(languages)
            }
            val firstPreferredMood = HomeMoodChip.entries.firstOrNull { chip ->
                languages.any { it.equals(chip.label, ignoreCase = true) } ||
                    genres.any { it.equals(chip.label, ignoreCase = true) }
            }
            if (firstPreferredMood != null) {
                _selectedMood.value = firstPreferredMood
            }
        }
    }

    fun selectHomeMood(mood: HomeMoodChip) {
        _selectedMood.value = mood
        if (!mood.audiusGenre.isNullOrBlank()) {
            launchSafe {
                _isSearchingOnline.value = true
                try {
                    when (mood) {
                        HomeMoodChip.TAMIL -> repository.loadLanguageTracks(setOf("Tamil"))
                        HomeMoodChip.MALAYALAM -> repository.loadLanguageTracks(setOf("Malayalam"))
                        HomeMoodChip.KANNADA -> repository.loadLanguageTracks(setOf("Kannada"))
                        else -> repository.loadGenreTracks(mood.label, mood.audiusGenre)
                    }
                } finally {
                    _isSearchingOnline.value = false
                }
            }
        }
    }

    fun browseGenreTile(tile: GenreTile) {
        launchSafe {
            val placeholder = OnlinePlaylist(
                id = "genre_${tile.id}",
                title = tile.title,
                curator = "Real Live Streams",
                description = "Full streams & top hits in ${tile.title}",
                genre = tile.title,
                artworkUri = null,
                trackCount = 0,
                tracks = emptyList(),
                isAudiusPlaylist = false,
                accentHex = tile.startHex
            )
            _playlistViewer.value = PlaylistViewerState(
                playlist = placeholder,
                tracks = emptyList(),
                isLoading = true
            )
            val fetched = try {
                repository.loadGenreTracks(tile.title, tile.audiusGenre)
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                emptyList()
            }
            _playlistViewer.value = PlaylistViewerState(
                playlist = placeholder.copy(
                    artworkUri = fetched.firstOrNull()?.artworkUri,
                    trackCount = fetched.size,
                    tracks = fetched
                ),
                tracks = fetched,
                isLoading = false
            )
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        equalizerEngine.setEnabled(enabled)
        persistCurrentEq()
    }

    fun setAutoSwitchEq(enabled: Boolean) {
        launchSafe {
            repository.setAutoSwitchEq(enabled)
        }
        equalizerEngine.setAutoSwitch(enabled)
    }

    fun selectEarphoneType(earphoneType: EarphoneType) {
        launchSafe {
            val saved = repository.getSavedEqProfileForType(earphoneType)
            if (saved != null) {
                val bands = saved.bandLevelsCsv.split(",").mapNotNull { it.toIntOrNull() }
                equalizerEngine.applyEarphoneType(
                    earphoneType = earphoneType,
                    savedBandLevels = bands.takeIf { it.isNotEmpty() },
                    savedBass = saved.bassBoost,
                    savedVirtualizer = saved.virtualizer,
                    savedPresetId = saved.presetId,
                    savedEnabled = saved.enabled
                )
            } else {
                equalizerEngine.applyEarphoneType(earphoneType)
            }
            persistCurrentEq()
        }
    }

    fun selectGenrePreset(preset: EqPreset) {
        equalizerEngine.applyPreset(preset)
        persistCurrentEq()
    }

    fun updateBandLevel(bandIndex: Int, levelMb: Int) {
        equalizerEngine.setBandLevel(bandIndex, levelMb)
        persistCurrentEq()
    }

    fun updateBassBoost(strength: Int) {
        equalizerEngine.setBassBoost(strength)
        persistCurrentEq()
    }

    fun updateVirtualizer(strength: Int) {
        equalizerEngine.setVirtualizer(strength)
        persistCurrentEq()
    }

    private fun persistCurrentEq() {
        persistEqJob?.cancel()
        persistEqJob = launchSafe {
            delay(320L)
            repository.saveEqProfile(
                deviceKey = audioOutputState.value.deviceKey,
                state = equalizerEngine.state.value
            )
        }
    }
}
