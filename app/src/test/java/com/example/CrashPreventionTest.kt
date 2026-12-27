package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioQualityDetector
import com.example.audio.AudioRouteMonitor
import com.example.audio.EqualizerEngine
import com.example.audio.MusicPlaybackController
import com.example.data.CadenceDatabase
import com.example.data.CadenceRepository
import com.example.data.DeviceMusicScanner
import com.example.data.UserProfileRepository
import com.example.model.AudioOutputState
import com.example.model.AudioQualityTier
import com.example.model.EqualizerState
import com.example.model.LiveChartEntry
import com.example.model.OnlinePlaylist
import com.example.model.PlaybackUiState
import com.example.model.RecommendedTrack
import com.example.model.SmartMix
import com.example.model.SpotifyTrackMetadata
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.components.ArtworkImage
import com.example.ui.components.FreshDropsSection
import com.example.ui.components.LiveChartsSection
import com.example.ui.components.LiveRadioSection
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.theme.CadenceTheme
import com.example.ui.viewmodel.HomeUiState
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.PlaylistViewerState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class CrashPreventionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(id: String, title: String = "Track $id"): Track = Track(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        genre = "Pop",
        durationMs = 180_000L,
        uriString = "https://example.com/$id.mp3",
        source = TrackSource.AUDIUS_FULL
    )

    @Test
    fun userProfileRepositoryDoesNotCrashWithoutFirebase() = runBlocking {
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            CadenceDatabase::class.java
        ).allowMainThreadQueries().build()
        try {
            val repo = UserProfileRepository(db = null, auth = null)
            assertNull(repo.observeProfile("user_1").first())
            val getResult = repo.getProfileOnce("user_1")
            assertTrue(getResult.isFailure)
            val saveResult = repo.saveProfile("Alex", setOf("English"), setOf("Pop"))
            assertTrue(saveResult.isFailure)
        } finally {
            db.close()
        }
    }

    @Test
    fun playbackControllerNotifiesListenerWithNewPlayerWhenLosslessFloatToggled() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val roomDb = androidx.room.Room.inMemoryDatabaseBuilder(context, CadenceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repository = CadenceRepository(
            context = context,
            dao = roomDb.cadenceDao(),
            scanner = DeviceMusicScanner(context)
        )
        val eqEngine = EqualizerEngine()
        val routeMonitor = AudioRouteMonitor(context)
        val controller = MusicPlaybackController(
            context = context,
            repository = repository,
            audioRouteMonitor = routeMonitor,
            equalizerEngine = eqEngine
        )
        try {
            val recreatedPlayers = mutableListOf<ExoPlayer>()
            controller.setOnPlayerRecreatedListener { recreatedPlayers.add(it) }

            val initialPlayer = controller.getOrCreatePlayer()
            val track = sampleTrack("t_lossless_1")
            controller.restoreLastPlayedTrack(track, 0L)

            controller.setLosslessPreferences(preferFloatOutput = false, bypassEq = true)

            assertEquals(2, recreatedPlayers.size)
            assertNotSame(initialPlayer, recreatedPlayers.last())
            assertEquals("t_lossless_1", controller.playbackState.value.currentTrack?.id)
        } finally {
            controller.release()
            roomDb.close()
        }
    }

    @Test
    fun composeScreensHandleDuplicateKeysAndZeroFallbackResIdSafely() {
        val dupTrack = sampleTrack("dup_id", "Duplicate Song")
        val dupTrack2 = sampleTrack("dup_id", "Duplicate Song Copy")
        val dupPlaylist = OnlinePlaylist(
            id = "dup_pl",
            title = "Playlist",
            curator = "Curator",
            description = "Desc",
            genre = "Pop",
            artworkUri = null,
            trackCount = 2,
            tracks = listOf(dupTrack, dupTrack2)
        )
        val dupChart = LiveChartEntry(
            id = "dup_chart",
            title = "Chart Song",
            artist = "Artist",
            album = "Single",
            genre = "Pop",
            artworkUri = null,
            regionCode = "IN",
            rank = 1
        )
        val dupMix = SmartMix(
            id = "dup_mix",
            title = "Mix",
            subtitle = "2 songs",
            reason = "For you",
            tracks = listOf(dupTrack),
            accentHex = 0xFF2EF29B
        )
        val dupSpotify = SpotifyTrackMetadata(
            id = "sp_dup",
            title = "Spotify Song",
            artist = "Artist",
            album = "Album"
        )

        composeRule.setContent {
            CadenceTheme(darkTheme = true) {
                ArtworkImage(
                    artworkUri = null,
                    fallbackResId = 0,
                    contentDescription = "Zero fallback guard"
                )
                HomeScreen(
                    homeState = HomeUiState(
                        recommendations = listOf(
                            RecommendedTrack(dupTrack, "Reason", "Match", 95),
                            RecommendedTrack(dupTrack2, "Reason 2", "Match", 90)
                        ),
                        smartMixes = listOf(dupMix, dupMix),
                        playlists = listOf(dupPlaylist, dupPlaylist),
                        topCharts = listOf(dupTrack, dupTrack2),
                        isLoadingOnline = false,
                        searchQuery = "dup",
                        searchResults = listOf(dupTrack, dupTrack2)
                    ),
                    playbackState = PlaybackUiState(currentTrack = dupTrack),
                    outputState = AudioOutputState(),
                    equalizerState = EqualizerState(),
                    allTracks = listOf(dupTrack, dupTrack2),
                    pinnedTrackIds = emptySet(),
                    playlistViewer = PlaylistViewerState(playlist = dupPlaylist, tracks = listOf(dupTrack, dupTrack2)),
                    isDarkTheme = true,
                    hasAudioPermission = false,
                    onSearchQueryChange = {},
                    onSelectMood = {},
                    onPlayTrack = { _, _ -> },
                    onPlayMix = {},
                    onOpenPlaylist = {},
                    onDismissPlaylist = {},
                    onAssignSpeedDialSlot = { _, _ -> },
                    onTogglePinSpeedDial = {},
                    onRefreshOnline = {},
                    onOpenEqualizer = {},
                    onOpenLibrary = {},
                    onToggleTheme = {}
                )
                LibraryScreen(
                    libraryState = LibraryUiState(
                        tracks = listOf(dupTrack, dupTrack2),
                        filteredTracks = listOf(dupTrack, dupTrack2),
                        availableGenres = listOf("All", "Pop", "Pop"),
                        searchQuery = "sp"
                    ),
                    playbackState = PlaybackUiState(),
                    pinnedTrackIds = emptySet(),
                    onSearchQueryChange = {},
                    onSelectFilter = {},
                    onSelectGenre = {},
                    onBrowseGenre = {},
                    onRequestAudioPermission = {},
                    onImportAudioFolder = {},
                    onImportAudioFiles = {},
                    onRescanDeviceMusic = {},
                    onPlayTrack = { _, _ -> },
                    onTogglePinSpeedDial = {},
                    isSpotifyConfigured = true,
                    spotifySearchResults = listOf(dupSpotify, dupSpotify),
                    spotifyNewReleases = listOf(dupSpotify, dupSpotify)
                )
                LiveRadioSection(
                    stations = listOf(dupTrack, dupTrack2),
                    currentTrackId = null,
                    onPlayStation = {}
                )
                LiveChartsSection(
                    entries = listOf(dupChart, dupChart),
                    regionCode = "IN",
                    matchedTracksById = emptyMap(),
                    onChartEntryClick = { _, _ -> }
                )
                FreshDropsSection(
                    tracks = listOf(dupTrack, dupTrack2),
                    currentTrackId = null,
                    onPlayTrack = {}
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun audioQualityDetectorAvoidsIntegerOverflowOnExtremeRates() {
        val extremeDsd = AudioQualityDetector.fromMetadata(
            mimeType = "audio/dsd",
            displayNameOrUri = "master.dsf",
            sampleRateHz = 11_289_600,
            bitDepth = 32,
            channelCount = 8
        )
        assertEquals(AudioQualityTier.HI_RES_LOSSLESS, extremeDsd.tier)
        assertTrue(extremeDsd.bitrateKbps > 0)
    }

    @Test
    fun seekAndSleepTimerUpdateProgressStateWithoutMutatingPlaybackState() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val roomDb = androidx.room.Room.inMemoryDatabaseBuilder(context, CadenceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repository = CadenceRepository(
            context = context,
            dao = roomDb.cadenceDao(),
            scanner = DeviceMusicScanner(context)
        )
        val controller = MusicPlaybackController(
            context = context,
            repository = repository,
            audioRouteMonitor = AudioRouteMonitor(context),
            equalizerEngine = EqualizerEngine()
        )
        try {
            val track = sampleTrack("t_smooth_1")
            controller.restoreLastPlayedTrack(track, 10_000L)
            val snapshotBefore = controller.playbackState.value

            controller.seekTo(45_000L)
            assertEquals(45_000L, controller.progressState.value.positionMs)
            assertEquals(snapshotBefore, controller.playbackState.value)

            controller.setSleepTimer(15)
            assertEquals(900_000L, controller.progressState.value.sleepTimerRemainingMs)
        } finally {
            controller.release()
            roomDb.close()
        }
    }

    @Test
    fun miniPlayerAndNowPlayingRenderWithIsolatedProgressFlow() {
        val track = sampleTrack("t_ui_progress")
        val progressFlow = kotlinx.coroutines.flow.MutableStateFlow(
            com.example.model.PlaybackProgressState(
                positionMs = 42_000L,
                durationMs = 180_000L,
                sleepTimerRemainingMs = 300_000L
            )
        )
        composeRule.setContent {
            CadenceTheme(darkTheme = true) {
                com.example.ui.components.MiniPlayerBar(
                    playbackState = PlaybackUiState(currentTrack = track, durationMs = 180_000L),
                    outputState = AudioOutputState(),
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onOpenNowPlaying = {},
                    progressStateFlow = progressFlow
                )
                com.example.ui.screens.NowPlayingSheet(
                    playbackState = PlaybackUiState(currentTrack = track, durationMs = 180_000L),
                    outputState = AudioOutputState(),
                    equalizerState = EqualizerState(),
                    isPinnedToSpeedDial = false,
                    onDismiss = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onVolumeChange = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onTogglePinSpeedDial = {},
                    onOpenEqualizer = {},
                    onSelectQueueTrack = {},
                    onSetSleepTimer = {},
                    progressStateFlow = progressFlow
                )
            }
        }
        composeRule.waitForIdle()
    }
}
