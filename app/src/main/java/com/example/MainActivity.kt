package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.perf.LocalPerformanceProfile
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.foundation.background
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.SetupFlowScreen
import com.example.data.safeCurrentFirebaseUser
import com.example.ui.theme.CadenceTheme
import com.example.ui.viewmodel.MusicViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object LibraryRoute

@Serializable
data object EqualizerRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemStatusBar()
        setContent {
            val viewModel: MusicViewModel = viewModel()
            val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
            val performanceProfile by viewModel.performanceProfile.collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalPerformanceProfile provides performanceProfile) {
                CadenceTheme(darkTheme = isDarkTheme) {
                    CadenceAppRoot(viewModel = viewModel)
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemStatusBar()
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemStatusBar()
        runCatching { volumeControlStream = AudioManager.STREAM_MUSIC }
        runCatching {
            (application as? CadenceApplication)?.container?.audioRouteMonitor?.refreshOutputRoute()
        }
    }

    private fun hideSystemStatusBar() {
        runCatching {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }
    }
}

@Composable
private fun CadenceAppRoot(viewModel: MusicViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()

    val homeState by viewModel.homeUiState.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryUiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val outputState by viewModel.audioOutputState.collectAsStateWithLifecycle()
    val eqState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val pinnedTrackIds by viewModel.pinnedTrackIds.collectAsStateWithLifecycle()
    val playlistViewer by viewModel.playlistViewer.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val performanceProfile by viewModel.performanceProfile.collectAsStateWithLifecycle()
    val forceSmoothMode by viewModel.forceSmoothMode.collectAsStateWithLifecycle()
    val preferLosslessFloatOutput by viewModel.preferLosslessFloatOutput.collectAsStateWithLifecycle()
    val losslessBypassEq by viewModel.losslessBypassEq.collectAsStateWithLifecycle()
    val setupCompleted by viewModel.setupCompleted.collectAsStateWithLifecycle()
    val userDisplayName by viewModel.userDisplayName.collectAsStateWithLifecycle()
    val userCountryCode by viewModel.userCountryCode.collectAsStateWithLifecycle()
    val userStateName by viewModel.userStateName.collectAsStateWithLifecycle()
    val preferredLanguages by viewModel.preferredLanguages.collectAsStateWithLifecycle()
    val preferredGenres by viewModel.preferredGenres.collectAsStateWithLifecycle()
    val importStatusMessage by viewModel.importStatusMessage.collectAsStateWithLifecycle()
    val liveCharts by viewModel.liveCharts.collectAsStateWithLifecycle()
    val liveRadioStations by viewModel.liveRadioStations.collectAsStateWithLifecycle()
    val liveFreshDrops by viewModel.liveFreshDrops.collectAsStateWithLifecycle()
    val liveSyncStatus by viewModel.liveSyncStatus.collectAsStateWithLifecycle()
    val trendingWindow by viewModel.trendingWindow.collectAsStateWithLifecycle()
    val isLoadingMoreTrending by viewModel.isLoadingMoreTrending.collectAsStateWithLifecycle()
    val dislikedTrackIds by viewModel.dislikedTrackIds.collectAsStateWithLifecycle()
    val spotlightArtwork by viewModel.spotlightArtwork.collectAsStateWithLifecycle()
    val unavailableSongInfo by viewModel.unavailableSongInfo.collectAsStateWithLifecycle()
    val spotifySearchResults by viewModel.spotifySearchResults.collectAsStateWithLifecycle()
    val spotifyNewReleases by viewModel.spotifyNewReleases.collectAsStateWithLifecycle()
    val isSearchingSpotify by viewModel.isSearchingSpotify.collectAsStateWithLifecycle()
    val spotifyError by viewModel.spotifyError.collectAsStateWithLifecycle()

    var showSetupEditor by rememberSaveable { mutableStateOf(false) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val isFirebaseReady = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
    var currentFirebaseUser by remember { mutableStateOf(safeCurrentFirebaseUser(context)) }

    if (isFirebaseReady) {
        DisposableEffect(Unit) {
            val listener = FirebaseAuth.AuthStateListener { a ->
                currentFirebaseUser = a.currentUser
            }
            val auth = runCatching {
                Firebase.auth.also { it.addAuthStateListener(listener) }
            }.getOrNull()
            onDispose {
                runCatching { auth?.removeAuthStateListener(listener) }
            }
        }
    }

    if (setupCompleted == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(strokeWidth = 3.dp)
        }
        return
    }

    var isFirstLaunchSetupActive by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(setupCompleted) {
        if (setupCompleted == false) {
            isFirstLaunchSetupActive = true
            viewModel.markHelloSeen()
        }
    }

    if (isFirstLaunchSetupActive && !showSetupEditor) {
        SetupFlowScreen(
            initialName = userDisplayName.ifBlank { currentFirebaseUser?.displayName.orEmpty() },
            initialLanguages = preferredLanguages,
            initialGenres = preferredGenres,
            availableTracks = allTracks,
            isLoadingTracks = homeState.isLoadingOnline,
            googleUserEmail = currentFirebaseUser?.email,
            initialStep = 0,
            initialCountryCode = userCountryCode,
            initialStateName = userStateName,
            onGoogleAuthSuccess = { uid, displayName ->
                currentFirebaseUser = safeCurrentFirebaseUser(context)
                viewModel.syncProfileFromCloud(uid, displayName)
            },
            onGoogleSignedOut = {
                currentFirebaseUser = null
            },
            onLanguagesSelectionChanged = viewModel::fetchTracksForSetupLanguages,
            onPreviewTrack = { track, queue ->
                viewModel.playTrack(track, queue)
            },
            onCompleteSetup = { name, languages, genres, liked, countryCode, stateName ->
                viewModel.completeSetup(name, languages, genres, liked, countryCode, stateName)
                isFirstLaunchSetupActive = false
            }
        )
        return
    }

    if (showSetupEditor) {
        SetupFlowScreen(
            initialName = userDisplayName.ifBlank { currentFirebaseUser?.displayName.orEmpty() },
            initialLanguages = preferredLanguages,
            initialGenres = preferredGenres,
            availableTracks = allTracks,
            isLoadingTracks = homeState.isLoadingOnline,
            googleUserEmail = currentFirebaseUser?.email,
            initialStep = 1,
            initialCountryCode = userCountryCode,
            initialStateName = userStateName,
            onDismiss = { showSetupEditor = false },
            onGoogleAuthSuccess = { uid, displayName ->
                currentFirebaseUser = safeCurrentFirebaseUser(context)
                viewModel.syncProfileFromCloud(uid, displayName)
            },
            onGoogleSignedOut = {
                currentFirebaseUser = null
            },
            onLanguagesSelectionChanged = viewModel::fetchTracksForSetupLanguages,
            onPreviewTrack = { track, queue ->
                viewModel.playTrack(track, queue)
            },
            onCompleteSetup = { name, languages, genres, liked, countryCode, stateName ->
                viewModel.completeSetup(name, languages, genres, liked, countryCode, stateName)
                showSetupEditor = false
            }
        )
        return
    }

    LaunchedEffect(playbackState.playbackError) {
        val err = playbackState.playbackError
        if (!err.isNullOrBlank()) {
            val result = snackbarHostState.showSnackbar(
                message = err,
                actionLabel = "Next",
                duration = SnackbarDuration.Short
            )
            viewModel.clearPlaybackError()
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.skipNext()
            }
        }
    }

    LaunchedEffect(importStatusMessage) {
        val msg = importStatusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
            viewModel.clearImportStatusMessage()
        }
    }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[audioPermission] == true
        viewModel.onPermissionStatusChanged(granted)
    }

    val importAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Throwable) {
                }
            }
            viewModel.importAudioUris(uris.map { it.toString() })
        }
    }

    val importFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {
            }
            viewModel.importAudioFolder(treeUri.toString())
        }
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionStatusChanged(granted)
    }

    fun requestPermissionsFlow() {
        val permissions = buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        runCatching {
            permissionLauncher.launch(permissions)
        }.onFailure {
            viewModel.showStatusMessage("Permission prompt is unavailable on this device")
        }
    }

    fun launchAudioFilePicker() {
        runCatching {
            importAudioLauncher.launch(arrayOf("audio/*"))
        }.onFailure {
            viewModel.showStatusMessage("No file picker app available on this device")
        }
    }

    fun launchAudioFolderPicker() {
        runCatching {
            importFolderLauncher.launch(null)
        }.onFailure {
            viewModel.showStatusMessage("No folder picker app available on this device")
        }
    }

    fun navigateTo(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val currentDestination = backStackEntry?.destination
    val isHome = currentDestination?.hasRoute<HomeRoute>() == true
    val isLibrary = currentDestination?.hasRoute<LibraryRoute>() == true
    val isEqualizer = currentDestination?.hasRoute<EqualizerRoute>() == true

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    Column {
                        if (playbackState.currentTrack != null) {
                            MiniPlayerBar(
                                playbackState = playbackState,
                                outputState = outputState,
                                onOpenNowPlaying = { showNowPlaying = true },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSkipNext = viewModel::skipNext,
                                progressStateFlow = viewModel.playbackProgressState,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NavigationBarItem(
                                selected = isHome,
                                onClick = { navigateTo(HomeRoute) },
                                icon = {
                                    Icon(
                                        imageVector = if (isHome) Icons.Rounded.Home else Icons.Outlined.Home,
                                        contentDescription = "For You"
                                    )
                                },
                                label = { Text("For You") },
                                modifier = Modifier.testTag("nav_home")
                            )
                            NavigationBarItem(
                                selected = isLibrary,
                                onClick = { navigateTo(LibraryRoute) },
                                icon = {
                                    Icon(
                                        imageVector = if (isLibrary) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic,
                                        contentDescription = "Library"
                                    )
                                },
                                label = { Text("Discover") },
                                modifier = Modifier.testTag("nav_library")
                            )
                            NavigationBarItem(
                                selected = isEqualizer,
                                onClick = { navigateTo(EqualizerRoute) },
                                icon = {
                                    Icon(
                                        imageVector = if (isEqualizer) Icons.Rounded.Equalizer else Icons.Outlined.Equalizer,
                                        contentDescription = "Equalizer"
                                    )
                                },
                                label = { Text("Equalizer") },
                                modifier = Modifier.testTag("nav_equalizer")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        NavigationRailItem(
                            selected = isHome,
                            onClick = { navigateTo(HomeRoute) },
                            icon = {
                                Icon(
                                    imageVector = if (isHome) Icons.Rounded.Home else Icons.Outlined.Home,
                                    contentDescription = "For You"
                                )
                            },
                            label = { Text("For You") }
                        )
                        NavigationRailItem(
                            selected = isLibrary,
                            onClick = { navigateTo(LibraryRoute) },
                            icon = {
                                Icon(
                                    imageVector = if (isLibrary) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic,
                                    contentDescription = "Library"
                                )
                            },
                            label = { Text("Discover") }
                        )
                        NavigationRailItem(
                            selected = isEqualizer,
                            onClick = { navigateTo(EqualizerRoute) },
                            icon = {
                                Icon(
                                    imageVector = if (isEqualizer) Icons.Rounded.Equalizer else Icons.Outlined.Equalizer,
                                    contentDescription = "Equalizer"
                                )
                            },
                            label = { Text("Equalizer") }
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        enterTransition = {
                            if (performanceProfile.reduceAnimations) {
                                fadeIn(animationSpec = tween(70))
                            } else {
                                fadeIn(animationSpec = tween(150)) + scaleIn(
                                    initialScale = 0.985f,
                                    animationSpec = tween(150)
                                )
                            }
                        },
                        exitTransition = {
                            fadeOut(animationSpec = tween(if (performanceProfile.reduceAnimations) 50 else 110))
                        },
                        popEnterTransition = {
                            fadeIn(animationSpec = tween(if (performanceProfile.reduceAnimations) 70 else 140))
                        },
                        popExitTransition = {
                            fadeOut(animationSpec = tween(if (performanceProfile.reduceAnimations) 50 else 110))
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                homeState = homeState,
                                playbackState = playbackState,
                                outputState = outputState,
                                equalizerState = eqState,
                                allTracks = allTracks,
                                pinnedTrackIds = pinnedTrackIds,
                                playlistViewer = playlistViewer,
                                isDarkTheme = isDarkTheme,
                                hasAudioPermission = libraryState.hasAudioPermission,
                                userDisplayName = userDisplayName,
                                isGoogleSignedIn = currentFirebaseUser != null,
                                onEditProfile = { showSetupEditor = true },
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectMood = viewModel::selectHomeMood,
                                onPlayTrack = { track, queue ->
                                    viewModel.playTrack(track, queue)
                                },
                                onPlayMix = viewModel::playMix,
                                onOpenPlaylist = viewModel::openPlaylist,
                                onDismissPlaylist = viewModel::closePlaylistViewer,
                                onAssignSpeedDialSlot = { slotIdx, track ->
                                    viewModel.togglePinToSpeedDial(track, slotIdx)
                                },
                                onTogglePinSpeedDial = { track ->
                                    viewModel.togglePinToSpeedDial(track)
                                },
                                onRefreshOnline = viewModel::loadOnlineCatalog,
                                onOpenEqualizer = { navigateTo(EqualizerRoute) },
                                onOpenLibrary = { navigateTo(LibraryRoute) },
                                onToggleTheme = viewModel::toggleDarkTheme,
                                liveCharts = liveCharts,
                                liveRadioStations = liveRadioStations,
                                liveFreshDrops = liveFreshDrops,
                                liveSyncStatus = liveSyncStatus,
                                trendingWindow = trendingWindow,
                                isLoadingMoreTrending = isLoadingMoreTrending,
                                dislikedCount = dislikedTrackIds.size,
                                onSelectTrendingWindow = viewModel::selectTrendingWindow,
                                onLoadMoreNewTrending = viewModel::loadMoreNewTrending,
                                onDislikeTrack = viewModel::dislikeTrack,
                                onResetDislikedTracks = viewModel::clearDislikedTracks,
                                onSyncLiveFeeds = viewModel::syncLiveFeedsNow,
                                onToggleLiveAutoSync = viewModel::setLiveAutoSync,
                                onSelectLiveRegion = viewModel::setLiveChartRegion,
                                spotlightArtwork = spotlightArtwork,
                                unavailableSongInfo = unavailableSongInfo,
                                onDismissUnavailableSong = viewModel::dismissUnavailableSongInfo,
                                onPlaySimilarVibe = viewModel::playSimilarFullLengthVibe,
                                onImportAudioFiles = ::launchAudioFilePicker,
                                onPlayOrSearchInApp = viewModel::playOrSearchInApp
                            )
                        }
                        composable<LibraryRoute> {
                            LibraryScreen(
                                libraryState = libraryState,
                                playbackState = playbackState,
                                pinnedTrackIds = pinnedTrackIds,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectFilter = viewModel::updateLibraryFilter,
                                onSelectGenre = viewModel::updateSelectedGenre,
                                onBrowseGenre = { tile ->
                                    viewModel.browseGenreTile(tile)
                                    navigateTo(HomeRoute)
                                },
                                onRequestAudioPermission = ::requestPermissionsFlow,
                                onImportAudioFolder = ::launchAudioFolderPicker,
                                onImportAudioFiles = ::launchAudioFilePicker,
                                onRescanDeviceMusic = viewModel::scanDeviceLibrary,
                                onPlayTrack = { track, queue ->
                                    viewModel.playTrack(track, queue)
                                },
                                onTogglePinSpeedDial = { track ->
                                    viewModel.togglePinToSpeedDial(track)
                                },
                                isSpotifyConfigured = viewModel.isSpotifyConfigured,
                                spotifySearchResults = spotifySearchResults,
                                spotifyNewReleases = spotifyNewReleases,
                                isSearchingSpotify = isSearchingSpotify,
                                spotifyError = spotifyError,
                                onResolveSpotifyLink = viewModel::resolveSpotifyLink,
                                onRefreshSpotifyReleases = viewModel::refreshSpotifyNewReleases,
                                onPlaySpotifyItem = viewModel::playSpotifyItem
                            )
                        }
                        composable<EqualizerRoute> {
                            EqualizerScreen(
                                outputState = outputState,
                                eqState = eqState,
                                genrePresets = viewModel.genrePresets,
                                performanceProfile = performanceProfile,
                                forceSmoothMode = forceSmoothMode,
                                onToggleForceSmoothMode = viewModel::setForceSmoothMode,
                                onRefreshOutputRoute = { viewModel.audioRouteMonitor.refreshOutputRoute() },
                                onToggleEqualizer = viewModel::setEqualizerEnabled,
                                onToggleAutoSwitch = viewModel::setAutoSwitchEq,
                                onSelectEarphoneType = viewModel::selectEarphoneType,
                                onSelectPreset = viewModel::selectGenrePreset,
                                onBandLevelChange = viewModel::updateBandLevel,
                                onBassBoostChange = viewModel::updateBassBoost,
                                onVirtualizerChange = viewModel::updateVirtualizer,
                                preferLosslessFloatOutput = preferLosslessFloatOutput,
                                onTogglePreferLosslessFloat = viewModel::setPreferLosslessFloatOutput,
                                onToggleLosslessBypassEq = viewModel::setLosslessBypassEq,
                                activeQualitySpec = playbackState.activeAudioQuality.formattedSpec
                            )
                        }
                    }

                    if (useRail && playbackState.currentTrack != null) {
                        MiniPlayerBar(
                            playbackState = playbackState,
                            outputState = outputState,
                            onOpenNowPlaying = { showNowPlaying = true },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext,
                            progressStateFlow = viewModel.playbackProgressState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .padding(16.dp)
                        )
                    }
                }
            }
        }
    }

    AnimatedVisibility(
        visible = showNowPlaying && playbackState.currentTrack != null,
        enter = if (performanceProfile.reduceAnimations) {
            slideInVertically(animationSpec = tween(120)) { it } + fadeIn(tween(120))
        } else {
            slideInVertically(
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = Spring.DampingRatioNoBouncy
                )
            ) { it } + fadeIn(tween(140))
        },
        exit = slideOutVertically(animationSpec = tween(if (performanceProfile.reduceAnimations) 100 else 170)) { it } +
            fadeOut(tween(130))
    ) {
        BackHandler { showNowPlaying = false }
        val isPinned = playbackState.currentTrack?.id in pinnedTrackIds
        NowPlayingSheet(
            playbackState = playbackState,
            outputState = outputState,
            equalizerState = eqState,
            isPinnedToSpeedDial = isPinned,
            onDismiss = { showNowPlaying = false },
            onTogglePlayPause = viewModel::togglePlayPause,
            onSeekTo = viewModel::seekTo,
            onVolumeChange = viewModel::setMediaVolume,
            onSkipNext = viewModel::skipNext,
            onSkipPrevious = viewModel::skipPrevious,
            onToggleShuffle = viewModel::toggleShuffle,
            onCycleRepeat = viewModel::cycleRepeatMode,
            onTogglePinSpeedDial = { track -> viewModel.togglePinToSpeedDial(track) },
            onOpenEqualizer = { navigateTo(EqualizerRoute) },
            onSelectQueueTrack = { track ->
                viewModel.playTrack(track, playbackState.queue)
            },
            onSetSleepTimer = viewModel::setSleepTimer,
            onToggleLosslessBypassEq = viewModel::setLosslessBypassEq,
            onTogglePreferLosslessFloat = viewModel::setPreferLosslessFloatOutput,
            progressStateFlow = viewModel.playbackProgressState
        )
    }
}
