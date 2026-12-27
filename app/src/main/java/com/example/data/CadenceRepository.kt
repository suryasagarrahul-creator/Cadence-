package com.example.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AudioOutputState
import com.example.model.AudioRouteType
import com.example.model.EarphoneType
import com.example.model.EqualizerState
import com.example.model.LiveChartEntry
import com.example.model.LiveSyncStatus
import com.example.model.OnlinePlaylist
import com.example.model.SpotifyTrackMetadata
import com.example.model.Track
import com.example.model.TrackSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Calendar

private val Context.cadencePrefs: DataStore<Preferences> by preferencesDataStore(
    name = "cadence_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

private inline fun <T> runCatchingCancelable(block: () -> T): Result<T> {
    return try {
        Result.success(block())
    } catch (c: CancellationException) {
        throw c
    } catch (t: Throwable) {
        Result.failure(t)
    }
}

class CadenceRepository(
    private val context: Context,
    private val dao: CadenceDao,
    private val scanner: DeviceMusicScanner,
    private val onlineMusicService: OnlineMusicService = OnlineMusicService(),
    private val liveMusicFeedsService: LiveMusicFeedsService = LiveMusicFeedsService(),
    private val spotifyApiService: SpotifyApiService = SpotifyApiService(),
    val recommendationEngine: RecommendationEngine = RecommendationEngine()
) {
    private val autoSwitchEqKey = booleanPreferencesKey("auto_switch_eq")
    private val darkThemeKey = booleanPreferencesKey("dark_theme")
    private val smoothModeKey = booleanPreferencesKey("force_smooth_mode")
    private val setupCompletedKey = booleanPreferencesKey("setup_completed")
    private val helloSeenKey = booleanPreferencesKey("hello_seen")
    private val userDisplayNameKey = stringPreferencesKey("user_display_name")
    private val userCountryCodeKey = stringPreferencesKey("user_country_code")
    private val userStateNameKey = stringPreferencesKey("user_state_name")
    private val preferredLanguagesKey = stringSetPreferencesKey("preferred_languages")
    private val preferredGenresKey = stringSetPreferencesKey("preferred_genres")
    private val importedFolderUrisKey = stringSetPreferencesKey("imported_folder_uris")
    private val liveAutoSyncKey = booleanPreferencesKey("live_auto_sync_enabled")
    private val liveChartRegionKey = stringPreferencesKey("live_chart_region")
    private val lastPlayedTrackIdKey = stringPreferencesKey("last_played_track_id")
    private val lastPlayedPositionMsKey = longPreferencesKey("last_played_position_ms")
    private val dislikedTrackIdsKey = stringSetPreferencesKey("disliked_track_ids")
    private val preferLosslessFloatKey = booleanPreferencesKey("prefer_lossless_float_output")
    private val losslessBypassEqKey = booleanPreferencesKey("lossless_bypass_eq")

    private val _deviceTracks = MutableStateFlow<List<Track>>(emptyList())
    private val _importedTracks = MutableStateFlow<List<Track>>(emptyList())
    private val _onlineTracks = MutableStateFlow<List<Track>>(emptyList())
    private val _onlinePlaylists = MutableStateFlow<List<OnlinePlaylist>>(emptyList())
    private val _topChartTracks = MutableStateFlow<List<Track>>(emptyList())
    private val _searchResults = MutableStateFlow<List<Track>>(emptyList())
    private val _liveCharts = MutableStateFlow<List<LiveChartEntry>>(emptyList())
    private val _liveRadioStations = MutableStateFlow<List<Track>>(emptyList())
    private val _liveFreshDrops = MutableStateFlow<List<Track>>(emptyList())
    private val _liveSyncStatus = MutableStateFlow(LiveSyncStatus())
    private val _spotlightArtwork = MutableStateFlow<Map<String, String>>(emptyMap())
    private val _trendingWindow = MutableStateFlow(TrendingFeedWindow.FRESH_WEEK)
    private val _spotifySearchResults = MutableStateFlow<List<SpotifyTrackMetadata>>(emptyList())
    private val _spotifyNewReleases = MutableStateFlow<List<SpotifyTrackMetadata>>(emptyList())
    private val _spotifyError = MutableStateFlow<String?>(null)
    private var trendingOffset: Int = 0

    val isSpotifyConfigured: Boolean get() = spotifyApiService.isConfigured
    val onlinePlaylists: StateFlow<List<OnlinePlaylist>> = _onlinePlaylists.asStateFlow()
    val topChartTracks: StateFlow<List<Track>> = _topChartTracks.asStateFlow()
    val searchResults: StateFlow<List<Track>> = _searchResults.asStateFlow()
    val liveCharts: StateFlow<List<LiveChartEntry>> = _liveCharts.asStateFlow()
    val liveRadioStations: StateFlow<List<Track>> = _liveRadioStations.asStateFlow()
    val liveFreshDrops: StateFlow<List<Track>> = _liveFreshDrops.asStateFlow()
    val liveSyncStatus: StateFlow<LiveSyncStatus> = _liveSyncStatus.asStateFlow()
    val spotlightArtwork: StateFlow<Map<String, String>> = _spotlightArtwork.asStateFlow()
    val trendingWindow: StateFlow<TrendingFeedWindow> = _trendingWindow.asStateFlow()
    val spotifySearchResults: StateFlow<List<SpotifyTrackMetadata>> = _spotifySearchResults.asStateFlow()
    val spotifyNewReleases: StateFlow<List<SpotifyTrackMetadata>> = _spotifyNewReleases.asStateFlow()
    val spotifyError: StateFlow<String?> = _spotifyError.asStateFlow()

    val dislikedTrackIds: Flow<Set<String>> = context.cadencePrefs.data.map { prefs ->
        prefs[dislikedTrackIdsKey].orEmpty()
    }

    val allTracks: Flow<List<Track>> = combine(
        _deviceTracks,
        _importedTracks,
        _onlineTracks,
        dao.observeCachedTracks(),
        dislikedTrackIds
    ) { device, imported, online, cached, disliked ->
        val cachedTracks = cached.map { it.toTrack() }
        (device + imported + online + cachedTracks)
            .filter {
                it.source != TrackSource.ITUNES_PREVIEW &&
                    it.id !in disliked &&
                    ContentSafetyFilter.isTrackSafe(it)
            }
            .distinctBy { it.id }
    }

    val speedDialEntities: Flow<List<SpeedDialEntity>> = dao.observeSpeedDial()
    val usageHistory: Flow<List<TrackUsageEntity>> = dao.observeTrackUsage()
    val eqProfiles: Flow<List<EarphoneEqProfileEntity>> = dao.observeEqProfiles()

    val autoSwitchEq: Flow<Boolean> = context.cadencePrefs.data.map { prefs ->
        prefs[autoSwitchEqKey] ?: true
    }

    val isDarkTheme: Flow<Boolean> = context.cadencePrefs.data.map { prefs ->
        prefs[darkThemeKey] ?: true
    }

    val forceSmoothMode: Flow<Boolean> = context.cadencePrefs.data.map { prefs ->
        prefs[smoothModeKey] ?: false
    }

    val preferLosslessFloatOutput: Flow<Boolean> = context.cadencePrefs.data.map { prefs ->
        prefs[preferLosslessFloatKey] ?: true
    }

    val losslessBypassEq: Flow<Boolean> = context.cadencePrefs.data.map { prefs ->
        prefs[losslessBypassEqKey] ?: false
    }

    val setupCompleted: Flow<Boolean?> = context.cadencePrefs.data.map { prefs ->
        (prefs[setupCompletedKey] ?: false) || (prefs[helloSeenKey] ?: false)
    }

    val helloSeen: Flow<Boolean> = context.cadencePrefs.data.map { prefs ->
        prefs[helloSeenKey] ?: false
    }

    val userDisplayName: Flow<String> = context.cadencePrefs.data.map { prefs ->
        prefs[userDisplayNameKey].orEmpty()
    }

    val userCountryCode: Flow<String> = context.cadencePrefs.data.map { prefs ->
        prefs[userCountryCodeKey] ?: RegionLanguagesCatalog.detectDefaultCountryCode()
    }

    val userStateName: Flow<String> = context.cadencePrefs.data.map { prefs ->
        val country = prefs[userCountryCodeKey] ?: RegionLanguagesCatalog.detectDefaultCountryCode()
        prefs[userStateNameKey] ?: RegionLanguagesCatalog.detectDefaultState(country)
    }

    val preferredLanguages: Flow<Set<String>> = context.cadencePrefs.data.map { prefs ->
        prefs[preferredLanguagesKey] ?: run {
            val country = prefs[userCountryCodeKey] ?: RegionLanguagesCatalog.detectDefaultCountryCode()
            val state = prefs[userStateNameKey] ?: RegionLanguagesCatalog.detectDefaultState(country)
            RegionLanguagesCatalog.defaultSelectedLanguages(country, state)
        }
    }

    val preferredGenres: Flow<Set<String>> = context.cadencePrefs.data.map { prefs ->
        prefs[preferredGenresKey] ?: emptySet()
    }

    val importedFolderCount: Flow<Int> = context.cadencePrefs.data.map { prefs ->
        prefs[importedFolderUrisKey]?.size ?: 0
    }

    val liveAutoSyncEnabled: Flow<Boolean> = context.cadencePrefs.data.map { prefs ->
        prefs[liveAutoSyncKey] ?: true
    }

    val liveChartRegion: Flow<String> = context.cadencePrefs.data.map { prefs ->
        prefs[liveChartRegionKey] ?: "in"
    }

    suspend fun setAutoSwitchEq(enabled: Boolean) {
        context.cadencePrefs.edit { it[autoSwitchEqKey] = enabled }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.cadencePrefs.edit { it[darkThemeKey] = dark }
    }

    suspend fun setForceSmoothMode(enabled: Boolean) {
        context.cadencePrefs.edit { it[smoothModeKey] = enabled }
    }

    suspend fun setPreferLosslessFloatOutput(enabled: Boolean) {
        context.cadencePrefs.edit { it[preferLosslessFloatKey] = enabled }
    }

    suspend fun setLosslessBypassEq(enabled: Boolean) {
        context.cadencePrefs.edit { it[losslessBypassEqKey] = enabled }
    }

    suspend fun setLiveAutoSyncEnabled(enabled: Boolean) {
        context.cadencePrefs.edit { it[liveAutoSyncKey] = enabled }
        _liveSyncStatus.value = _liveSyncStatus.value.copy(autoSyncEnabled = enabled)
    }

    suspend fun setLiveChartRegion(regionCode: String) {
        val safe = regionCode.lowercase().takeIf { it in setOf("in", "us", "gb") } ?: "in"
        context.cadencePrefs.edit { it[liveChartRegionKey] = safe }
        _liveSyncStatus.value = _liveSyncStatus.value.copy(regionCode = safe)
    }

    suspend fun dislikeTrack(trackId: String) {
        context.cadencePrefs.edit { prefs ->
            prefs[dislikedTrackIdsKey] = prefs[dislikedTrackIdsKey].orEmpty() + trackId
        }
        _liveFreshDrops.value = _liveFreshDrops.value.filterNot { it.id == trackId }
        _topChartTracks.value = _topChartTracks.value.filterNot { it.id == trackId }
        _searchResults.value = _searchResults.value.filterNot { it.id == trackId }
    }

    suspend fun undoDislikeTrack(trackId: String) {
        context.cadencePrefs.edit { prefs ->
            prefs[dislikedTrackIdsKey] = prefs[dislikedTrackIdsKey].orEmpty() - trackId
        }
    }

    suspend fun clearDislikedTracks() {
        context.cadencePrefs.edit { prefs ->
            prefs[dislikedTrackIdsKey] = emptySet()
        }
    }

    suspend fun markHelloSeen() {
        context.cadencePrefs.edit { prefs ->
            prefs[helloSeenKey] = true
        }
    }

    suspend fun saveSetupPreferences(
        displayName: String,
        languages: Set<String>,
        genres: Set<String>,
        countryCode: String? = null,
        stateName: String? = null
    ) {
        context.cadencePrefs.edit { prefs ->
            prefs[setupCompletedKey] = true
            prefs[helloSeenKey] = true
            prefs[userDisplayNameKey] = displayName.trim()
            if (!countryCode.isNullOrBlank()) prefs[userCountryCodeKey] = countryCode.uppercase()
            if (!stateName.isNullOrBlank()) prefs[userStateNameKey] = stateName
            prefs[preferredLanguagesKey] = languages
            prefs[preferredGenresKey] = genres
        }
    }

    suspend fun loadLanguageTracks(languages: Set<String>): List<Track> = runCatchingCancelable {
        val fetched = onlineMusicService.fetchLanguageTracks(languages)
        if (fetched.isNotEmpty()) {
            _onlineTracks.value = (fetched + _onlineTracks.value).distinctBy { it.id }
            _topChartTracks.value = (fetched + _topChartTracks.value).distinctBy { it.id }.take(28)
            dao.upsertCachedTracks(fetched.take(30).map { CachedTrackEntity.fromTrack(it) })
            ensureSpeedDialPopulated(fetched)
        }
        fetched
    }.getOrElse { emptyList() }

    suspend fun refreshOnlineCatalog(): Boolean = runCatchingCancelable {
        coroutineScope {
            dao.deletePreviewTracks()
            val bundle = onlineMusicService.fetchFullLengthCatalogBundle()
            if (bundle.tracks.isNotEmpty()) {
                _topChartTracks.value = bundle.topCharts
                _onlineTracks.value = bundle.tracks
                _onlinePlaylists.value = bundle.playlists
                dao.upsertCachedTracks(bundle.tracks.take(40).map { CachedTrackEntity.fromTrack(it) })
                ensureSpeedDialPopulated(bundle.tracks)
            }
            bundle.tracks.isNotEmpty()
        }
    }.getOrElse { false }

    suspend fun refreshExtendedCatalogExtras() {
        runCatchingCancelable {
            coroutineScope {
                val extras = onlineMusicService.fetchExtendedCatalogExtras()
                if (extras.tracks.isNotEmpty()) {
                    _onlineTracks.value = (_onlineTracks.value + extras.tracks).distinctBy { it.id }
                    _onlinePlaylists.value = (_onlinePlaylists.value + extras.playlists).distinctBy { it.id }
                    dao.upsertCachedTracks(extras.tracks.take(30).map { CachedTrackEntity.fromTrack(it) })
                }
            }
        }
    }

    suspend fun refreshSpotlightArtwork() {
        // Hardcoded spotlight song cards were removed so only real live & local tracks appear.
        return
    }

    suspend fun fetchSimilarFullLengthTracks(language: String): List<Track> {
        val fetched = when (language.lowercase()) {
            "tamil" -> onlineMusicService.fetchTamilSongs()
            "malayalam" -> onlineMusicService.fetchMalayalamSongs()
            "kannada", "hindi", "telugu" -> onlineMusicService.fetchLanguageTracks(setOf(language))
            else -> onlineMusicService.searchOnline(language.ifBlank { "Trending" })
        }
        if (fetched.isNotEmpty()) {
            _onlineTracks.value = (fetched + _onlineTracks.value).distinctBy { it.id }
        }
        return fetched.ifEmpty { _onlineTracks.value.filter { it.source == TrackSource.AUDIUS_FULL } }
    }

    suspend fun syncLiveMusicFeeds(regionCode: String? = null): Int {
        val targetRegion = (regionCode ?: liveChartRegion.first()).lowercase()
        val autoEnabled = liveAutoSyncEnabled.first()
        val currentWindow = _trendingWindow.value
        val disliked = dislikedTrackIds.first()
        _liveSyncStatus.value = _liveSyncStatus.value.copy(
            isSyncing = true,
            autoSyncEnabled = autoEnabled,
            regionCode = targetRegion,
            lastError = null
        )
        return try {
            val previousIds = (_onlineTracks.value.map { it.id } + _liveCharts.value.map { it.id } + _liveRadioStations.value.map { it.id }).toSet()
            val bundle = liveMusicFeedsService.fetchLiveFeedBundle(
                regionCode = targetRegion,
                window = currentWindow,
                onRadioStationsReady = { stations ->
                    _liveRadioStations.value = stations
                }
            )

            if (bundle.charts.isNotEmpty()) {
                _liveCharts.value = bundle.charts
            }
            if (bundle.radioStations.isNotEmpty()) {
                _liveRadioStations.value = bundle.radioStations
            }
            val cleanDrops = bundle.freshDrops.filter { it.id !in disliked }
            if (cleanDrops.isNotEmpty()) {
                _liveFreshDrops.value = cleanDrops
                _onlineTracks.value = (cleanDrops + _onlineTracks.value).distinctBy { it.id }
                dao.upsertCachedTracks(cleanDrops.take(25).map { CachedTrackEntity.fromTrack(it) })
            }

            val incomingIds = (cleanDrops.map { it.id } + bundle.charts.map { it.id } + bundle.radioStations.map { it.id }).toSet()
            val newCount = (incomingIds - previousIds).size
            val anySuccess = bundle.charts.isNotEmpty() || bundle.radioStations.isNotEmpty() || cleanDrops.isNotEmpty()

            _liveSyncStatus.value = _liveSyncStatus.value.copy(
                isSyncing = false,
                lastSyncedEpochMs = if (anySuccess) System.currentTimeMillis() else _liveSyncStatus.value.lastSyncedEpochMs,
                newTracksAddedCount = newCount,
                lastError = if (anySuccess) null else "Live feeds unreachable right now"
            )
            newCount
        } catch (t: Throwable) {
            _liveSyncStatus.value = _liveSyncStatus.value.copy(
                isSyncing = false,
                lastError = "Live sync interrupted"
            )
            0
        }
    }

    suspend fun loadTrendingWindow(
        window: TrendingFeedWindow,
        loadNextBatch: Boolean = false
    ): Int = runCatchingCancelable {
        if (window != _trendingWindow.value) {
            _trendingWindow.value = window
            trendingOffset = 0
        } else if (loadNextBatch) {
            trendingOffset = (trendingOffset + 24) % 96
        }
        val disliked = dislikedTrackIds.first()
        val fetched = liveMusicFeedsService.fetchAudiusFreshDrops(
            window = window,
            offset = trendingOffset
        ).filter { it.id !in disliked }
        if (fetched.isNotEmpty()) {
            val previousIds = _liveFreshDrops.value.map { it.id }.toSet()
            _liveFreshDrops.value = if (loadNextBatch) {
                val freshFirst = fetched.filter { it.id !in previousIds }
                (freshFirst + fetched).distinctBy { it.id }
            } else {
                fetched
            }
            _onlineTracks.value = (fetched + _onlineTracks.value).distinctBy { it.id }
            _topChartTracks.value = (fetched + _topChartTracks.value).distinctBy { it.id }.take(36)
            dao.upsertCachedTracks(fetched.take(25).map { CachedTrackEntity.fromTrack(it) })
            (fetched.map { it.id }.toSet() - previousIds).size.coerceAtLeast(fetched.size)
        } else {
            0
        }
    }.getOrElse { 0 }

    suspend fun searchOnline(query: String): List<Track> = runCatchingCancelable {
        val results = onlineMusicService.searchOnline(query)
            .filter { ContentSafetyFilter.isTrackSafe(it) }
        _searchResults.value = results
        if (results.isNotEmpty()) {
            dao.upsertCachedTracks(results.take(20).map { CachedTrackEntity.fromTrack(it) })
        }
        results
    }.getOrElse { emptyList() }

    fun clearSearchResults() {
        _searchResults.value = emptyList()
        _spotifySearchResults.value = emptyList()
        _spotifyError.value = null
    }

    suspend fun searchSpotify(query: String, market: String = "IN"): List<SpotifyTrackMetadata> {
        if (!spotifyApiService.isConfigured) {
            _spotifyError.value = SpotifyApiService.MISSING_KEYS_MESSAGE
            _spotifySearchResults.value = emptyList()
            return emptyList()
        }
        val result = spotifyApiService.searchTracks(query = query, limit = 12, market = market)
        return result.fold(
            onSuccess = { list ->
                _spotifyError.value = null
                _spotifySearchResults.value = list
                list
            },
            onFailure = { err ->
                _spotifyError.value = err.message ?: "Spotify search unavailable"
                _spotifySearchResults.value = emptyList()
                emptyList()
            }
        )
    }

    suspend fun refreshSpotifyNewReleases(market: String = "IN"): List<SpotifyTrackMetadata> {
        if (!spotifyApiService.isConfigured) {
            _spotifyNewReleases.value = emptyList()
            return emptyList()
        }
        val result = spotifyApiService.fetchNewReleases(country = market, limit = 12)
        return result.fold(
            onSuccess = { list ->
                _spotifyError.value = null
                _spotifyNewReleases.value = list
                list
            },
            onFailure = { err ->
                _spotifyError.value = err.message ?: "Spotify new releases unavailable"
                emptyList()
            }
        )
    }

    suspend fun resolveSpotifyLink(rawInput: String): Result<SpotifyTrackMetadata> {
        val result = spotifyApiService.resolveSpotifyLink(rawInput)
        result.onSuccess { meta ->
            _spotifyError.value = null
            _spotifySearchResults.value = listOf(meta) + _spotifySearchResults.value.filterNot { it.id == meta.id }
        }.onFailure { err ->
            _spotifyError.value = err.message ?: "Could not resolve Spotify link"
        }
        return result
    }

    suspend fun loadGenreTracks(genreName: String, audiusGenre: String?): List<Track> = runCatchingCancelable {
        val fetched = onlineMusicService.fetchGenreTracks(genreName, audiusGenre)
        if (fetched.isNotEmpty()) {
            _onlineTracks.value = (fetched + _onlineTracks.value).distinctBy { it.id }
            dao.upsertCachedTracks(fetched.take(20).map { CachedTrackEntity.fromTrack(it) })
        }
        fetched
    }.getOrElse { emptyList() }

    suspend fun loadPlaylistTracks(playlist: OnlinePlaylist): List<Track> = runCatchingCancelable {
        if (playlist.tracks.isNotEmpty()) return@runCatchingCancelable playlist.tracks
        val fetched = onlineMusicService.fetchAudiusPlaylistTracks(playlist.id)
        if (fetched.isNotEmpty()) {
            _onlinePlaylists.value = _onlinePlaylists.value.map {
                if (it.id == playlist.id) it.copy(tracks = fetched, trackCount = fetched.size) else it
            }
            dao.upsertCachedTracks(fetched.take(20).map { CachedTrackEntity.fromTrack(it) })
        }
        fetched
    }.getOrElse { playlist.tracks }

    suspend fun ensureSpeedDialPopulated(seedTracks: List<Track>) {
        val existing = dao.getSpeedDialOnce()
        if (existing.isEmpty() && seedTracks.isNotEmpty()) {
            val diverse = seedTracks.distinctBy { it.artist.lowercase().trim() }
            val picked = (diverse + seedTracks).distinctBy { it.id }.take(6)
            val defaults = picked.mapIndexed { idx, track ->
                SpeedDialEntity(slotIndex = idx, trackId = track.id)
            }
            dao.upsertSpeedDialAll(defaults)
        }
    }

    suspend fun refreshDeviceMusic(): Int = runCatchingCancelable {
        val scanned = scanner.scanDeviceMusic()
        _deviceTracks.value = scanned
        if (scanned.isNotEmpty()) {
            ensureSpeedDialPopulated(scanned)
        }
        scanned.size
    }.getOrElse { 0 }

    suspend fun refreshImportedMusic() {
        runCatchingCancelable {
            val fileUris = dao.observeImportedUris().first().map { it.uriString }
            val folderUris = context.cadencePrefs.data.first()[importedFolderUrisKey].orEmpty()
            val scannedFromFolders = folderUris.flatMap { folderUri ->
                runCatching { scanner.scanAudioUrisInFolder(Uri.parse(folderUri)) }.getOrDefault(emptyList())
            }
            val combinedUris = (fileUris + scannedFromFolders).distinct()
            _importedTracks.value = scanner.loadImportedTracks(combinedUris)
            if (_importedTracks.value.isNotEmpty()) {
                ensureSpeedDialPopulated(_importedTracks.value)
            }
        }
    }

    suspend fun addImportedUris(uris: List<String>) {
        runCatchingCancelable {
            uris.forEach { uri ->
                dao.insertImportedUri(ImportedUriEntity(uriString = uri))
            }
            refreshImportedMusic()
        }
    }

    suspend fun addImportedFolder(treeUri: String): Int = runCatchingCancelable {
        val scanned = runCatching { scanner.scanAudioUrisInFolder(Uri.parse(treeUri)) }.getOrDefault(emptyList())
        if (scanned.isEmpty()) return@runCatchingCancelable 0
        context.cadencePrefs.edit { prefs ->
            val current = prefs[importedFolderUrisKey].orEmpty()
            prefs[importedFolderUrisKey] = current + treeUri
        }
        scanned.forEach { uri ->
            dao.insertImportedUri(ImportedUriEntity(uriString = uri))
        }
        refreshImportedMusic()
        scanned.size
    }.getOrElse { 0 }

    suspend fun pinTrackToSpeedDial(track: Track, targetSlot: Int? = null) {
        dao.upsertCachedTrack(CachedTrackEntity.fromTrack(track))
        val current = dao.getSpeedDialOnce()
        if (targetSlot != null) {
            dao.upsertSpeedDial(SpeedDialEntity(slotIndex = targetSlot, trackId = track.id))
            return
        }
        if (current.any { it.trackId == track.id }) {
            dao.deleteSpeedDialByTrackId(track.id)
            return
        }
        val usedSlots = current.map { it.slotIndex }.toSet()
        val freeSlot = (0 until 6).firstOrNull { it !in usedSlots } ?: 5
        dao.upsertSpeedDial(SpeedDialEntity(slotIndex = freeSlot, trackId = track.id))
    }

    suspend fun removeSpeedDialSlot(slotIndex: Int) {
        dao.deleteSpeedDialSlot(slotIndex)
    }

    suspend fun recordTrackPlayed(track: Track, routeType: AudioRouteType) {
        dao.upsertCachedTrack(CachedTrackEntity.fromTrack(track))
        context.cadencePrefs.edit { prefs ->
            prefs[lastPlayedTrackIdKey] = track.id
            prefs[lastPlayedPositionMsKey] = 0L
        }
        val existing = dao.getTrackUsage(track.id)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val bucket = recommendationEngine.hourBucket(hour)
        val updated = if (existing == null) {
            TrackUsageEntity(
                trackId = track.id,
                playCount = 1,
                skipCount = 0,
                totalListenMs = 0L,
                lastPlayedAt = System.currentTimeMillis(),
                lastHourBucket = bucket,
                lastRouteType = routeType.name,
                genre = track.genre,
                artist = track.artist
            )
        } else {
            existing.copy(
                playCount = existing.playCount + 1,
                lastPlayedAt = System.currentTimeMillis(),
                lastHourBucket = bucket,
                lastRouteType = routeType.name,
                genre = track.genre,
                artist = track.artist
            )
        }
        dao.upsertTrackUsage(updated)
    }

    suspend fun saveLastPlayedPosition(trackId: String, positionMs: Long) {
        context.cadencePrefs.edit { prefs ->
            prefs[lastPlayedTrackIdKey] = trackId
            prefs[lastPlayedPositionMsKey] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun getLastPlayedTrackWithPosition(): Pair<Track, Long>? {
        val prefs = context.cadencePrefs.data.first()
        val id = prefs[lastPlayedTrackIdKey]?.takeIf { it.isNotBlank() } ?: return null
        val savedPos = (prefs[lastPlayedPositionMsKey] ?: 0L).coerceAtLeast(0L)
        val track = dao.getCachedTrackById(id)?.toTrack() ?: return null
        val effectivePos = if (track.source == TrackSource.LIVE_RADIO) 0L else savedPos
        return track to effectivePos
    }

    suspend fun recordTrackListenTime(track: Track, addedListenMs: Long, wasSkippedQuickly: Boolean) {
        val existing = dao.getTrackUsage(track.id) ?: return
        val updated = existing.copy(
            totalListenMs = existing.totalListenMs + addedListenMs.coerceAtLeast(0L),
            skipCount = if (wasSkippedQuickly) existing.skipCount + 1 else existing.skipCount
        )
        dao.upsertTrackUsage(updated)
    }

    suspend fun getSavedEqProfileForOutput(outputState: AudioOutputState): EarphoneEqProfileEntity? {
        return dao.getEqProfile(outputState.deviceKey)
            ?: dao.getEqProfile("type_${outputState.suggestedEarphoneType.name}")
    }

    suspend fun getSavedEqProfileForType(earphoneType: EarphoneType): EarphoneEqProfileEntity? {
        return dao.getEqProfile("type_${earphoneType.name}")
    }

    suspend fun saveEqProfile(
        deviceKey: String?,
        state: EqualizerState
    ) {
        val csv = state.bands.joinToString(",") { it.levelMb.toString() }
        val typeEntity = EarphoneEqProfileEntity(
            profileKey = "type_${state.activeEarphoneType.name}",
            earphoneType = state.activeEarphoneType.name,
            presetId = state.activePresetId,
            bandLevelsCsv = csv,
            bassBoost = state.bassBoostStrength,
            virtualizer = state.virtualizerStrength,
            enabled = state.isEnabled
        )
        dao.upsertEqProfile(typeEntity)

        if (!deviceKey.isNullOrBlank()) {
            dao.upsertEqProfile(typeEntity.copy(profileKey = deviceKey))
        }
    }
}
