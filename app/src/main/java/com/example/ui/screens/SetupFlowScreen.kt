package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.data.ContentSafetyFilter
import com.example.data.LanguageOption
import com.example.data.LanguageOriginBadge
import com.example.data.RegionLanguagesCatalog
import com.example.data.onGoogleSignInClicked
import com.example.data.signOutGoogle
import com.example.model.Track
import com.example.perf.LocalPerformanceProfile
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.SignalGreen

private val SetupGenreOptions = listOf(
    "Pop", "Funk", "Lo-Fi", "Acoustic", "Indie", "Electronic",
    "Classical", "Jazz", "R&B", "Rock", "Folk", "Instrumental",
    "Devotional", "Film/OST", "Chill", "Workout"
)

fun selectDynamicSongsForSetup(
    tracks: List<Track>,
    selectedLanguages: Set<String>,
    selectedGenres: Set<String>,
    shuffleOffset: Int,
    limit: Int = 4
): List<Track> {
    val safeTracks = tracks.filter { ContentSafetyFilter.isTrackSafe(it) }.distinctBy { it.id }
    if (safeTracks.isEmpty()) return emptyList()

    val langKeywords = selectedLanguages.flatMap { RegionLanguagesCatalog.keywordsForLanguage(it) }
        .map { it.lowercase() }
    val genreKeywords = selectedGenres.map { it.lowercase() }

    val scored = safeTracks.map { track ->
        val haystack = "${track.title} ${track.artist} ${track.album} ${track.genre} ${track.moodTag}".lowercase()
        val langHits = langKeywords.count { kw -> kw.length >= 3 && haystack.contains(kw) }
        val genreHits = genreKeywords.count { kw -> kw.length >= 3 && haystack.contains(kw) }
        val artBonus = if (!track.artworkUri.isNullOrBlank()) 2 else 0
        track to (langHits * 5 + genreHits * 3 + artBonus)
    }.sortedByDescending { it.second }

    val matchedPool = scored.filter { it.second >= 3 }.map { it.first }
    val workingPool = if (matchedPool.size >= limit) matchedPool else scored.map { it.first }
    val shift = if (workingPool.isNotEmpty()) (shuffleOffset * 2) % workingPool.size else 0
    val rotated = if (shift == 0) workingPool else workingPool.drop(shift) + workingPool.take(shift)
    return rotated.take(limit)
}

@Composable
fun SetupFlowScreen(
    initialName: String,
    initialLanguages: Set<String>,
    initialGenres: Set<String>,
    availableTracks: List<Track>,
    isLoadingTracks: Boolean,
    googleUserEmail: String? = null,
    initialStep: Int = 0,
    initialCountryCode: String = RegionLanguagesCatalog.detectDefaultCountryCode(),
    initialStateName: String = RegionLanguagesCatalog.detectDefaultState(initialCountryCode),
    onGoogleAuthSuccess: (uid: String, displayName: String) -> Unit = { _, _ -> },
    onGoogleSignedOut: () -> Unit = {},
    onDismiss: (() -> Unit)? = null,
    onLanguagesSelectionChanged: (Set<String>) -> Unit = {},
    onPreviewTrack: (Track, List<Track>) -> Unit,
    onCompleteSetup: (
        displayName: String,
        languages: Set<String>,
        genres: Set<String>,
        likedTracks: List<Track>,
        countryCode: String,
        stateName: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val perf = LocalPerformanceProfile.current
    var step by rememberSaveable(initialStep) { mutableIntStateOf(initialStep.coerceIn(0, 2)) }
    var displayName by rememberSaveable { mutableStateOf(initialName) }
    var selectedCountryCode by rememberSaveable { mutableStateOf(RegionLanguagesCatalog.getCountry(initialCountryCode).code) }
    var selectedStateName by rememberSaveable { mutableStateOf(initialStateName.ifBlank { RegionLanguagesCatalog.detectDefaultState(selectedCountryCode) }) }
    var selectedLanguages by remember {
        mutableStateOf(
            initialLanguages.ifEmpty {
                RegionLanguagesCatalog.defaultSelectedLanguages(selectedCountryCode, selectedStateName)
            }
        )
    }
    var selectedGenres by remember { mutableStateOf(initialGenres.ifEmpty { setOf("Pop", "Lo-Fi", "Funk") }) }
    var selectedTrackIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var shuffleOffset by rememberSaveable { mutableIntStateOf(0) }
    var showAllLanguages by rememberSaveable { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }

    val selectedCountry = remember(selectedCountryCode) {
        RegionLanguagesCatalog.getCountry(selectedCountryCode)
    }
    val languageOptions = remember(selectedCountryCode, selectedStateName, showAllLanguages) {
        val ordered = RegionLanguagesCatalog.languagesForCountryAndState(selectedCountryCode, selectedStateName)
        if (showAllLanguages) ordered else ordered.take(6)
    }
    val totalLanguageCount = RegionLanguagesCatalog.allLanguages.size

    val dynamicFeaturedTracks = remember(availableTracks, selectedLanguages, selectedGenres, shuffleOffset) {
        selectDynamicSongsForSetup(
            tracks = availableTracks,
            selectedLanguages = selectedLanguages,
            selectedGenres = selectedGenres,
            shuffleOffset = shuffleOffset,
            limit = 4
        )
    }

    BackHandler(enabled = step > initialStep || onDismiss != null) {
        if (step > initialStep) {
            step -= 1
        } else {
            onDismiss?.invoke()
        }
    }

    val bgColor = MaterialTheme.colorScheme.background
    val setupBgBrush = remember(bgColor) {
        Brush.verticalGradient(
            listOf(
                Color(0xFF14182B),
                bgColor,
                Color(0xFF0A0D14)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(setupBgBrush)
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top step dots + optional back arrow
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > initialStep || onDismiss != null) {
                    IconButton(
                        onClick = {
                            if (step > initialStep) {
                                step -= 1
                            } else {
                                onDismiss?.invoke()
                            }
                        },
                        modifier = Modifier.testTag("setup_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { index ->
                        val active = index == step
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (active) 28.dp else 8.dp)
                                .background(
                                    color = if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(999.dp)
                                )
                        )
                    }
                }

                TextButton(
                    onClick = {
                        onCompleteSetup(
                            displayName,
                            selectedLanguages,
                            selectedGenres,
                            availableTracks.filter { it.id in selectedTrackIds },
                            selectedCountryCode,
                            selectedStateName
                        )
                    },
                    modifier = Modifier.testTag("setup_skip_button")
                ) {
                    Text(
                        text = "Skip",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val dur = if (perf.reduceAnimations) 90 else 220
                    (fadeIn(tween(dur)) + slideInHorizontally(tween(dur)) { it / 4 }) togetherWith
                        (fadeOut(tween(dur)) + slideOutHorizontally(tween(dur)) { -it / 4 })
                },
                label = "setup_step_transition",
                modifier = Modifier.weight(1f)
            ) { currentStep ->
                when (currentStep) {
                    0 -> WelcomeStepPage(
                        onContinue = { step = 1 }
                    )

                    1 -> AccountStepPage(
                        displayName = displayName,
                        onDisplayNameChange = { displayName = it },
                        googleUserEmail = googleUserEmail,
                        isSigningIn = isSigningIn,
                        authErrorMessage = authErrorMessage,
                        onGoogleContinueClick = {
                            val manager = runCatching { CredentialManager.create(context) }.getOrNull()
                            if (manager == null) {
                                authErrorMessage = "Google Sign-In is unavailable on this device right now."
                                return@AccountStepPage
                            }
                            authErrorMessage = null
                            isSigningIn = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = manager,
                                scope = scope,
                                onAuthSuccess = { user ->
                                    isSigningIn = false
                                    val gName = user.displayName.orEmpty().trim()
                                    if (gName.isNotBlank()) {
                                        displayName = gName
                                    }
                                    onGoogleAuthSuccess(user.uid, displayName.ifBlank { gName })
                                },
                                onAuthError = { msg ->
                                    isSigningIn = false
                                    authErrorMessage = msg
                                },
                                onAuthCancelled = {
                                    isSigningIn = false
                                }
                            )
                        },
                        onSignOutClick = {
                            val manager = runCatching { CredentialManager.create(context) }.getOrNull()
                            if (manager != null) {
                                signOutGoogle(
                                    credentialManager = manager,
                                    scope = scope,
                                    onSignOutComplete = onGoogleSignedOut
                                )
                            } else {
                                onGoogleSignedOut()
                            }
                        },
                        onContinue = { step = 2 }
                    )

                    else -> TasteStepPage(
                        countryName = selectedCountry.name,
                        selectedCountryCode = selectedCountryCode,
                        selectedStateName = selectedStateName,
                        onSelectCountry = { code ->
                            selectedCountryCode = code
                            val nextState = RegionLanguagesCatalog.detectDefaultState(code)
                            selectedStateName = nextState
                            val defaults = RegionLanguagesCatalog.defaultSelectedLanguages(code, nextState)
                            selectedLanguages = defaults
                            shuffleOffset = 0
                            onLanguagesSelectionChanged(defaults)
                        },
                        onSelectState = { stateName ->
                            selectedStateName = stateName
                            val defaults = RegionLanguagesCatalog.defaultSelectedLanguages(selectedCountryCode, stateName)
                            selectedLanguages = defaults
                            shuffleOffset = 0
                            onLanguagesSelectionChanged(defaults)
                        },
                        featuredTracks = dynamicFeaturedTracks,
                        isLoadingTracks = isLoadingTracks,
                        selectedTrackIds = selectedTrackIds,
                        onToggleTrack = { id ->
                            selectedTrackIds = if (id in selectedTrackIds) {
                                selectedTrackIds - id
                            } else {
                                selectedTrackIds + id
                            }
                        },
                        onShuffleSongs = { shuffleOffset += 1 },
                        onPreviewTrack = { track ->
                            onPreviewTrack(track, dynamicFeaturedTracks)
                        },
                        languageOptions = languageOptions,
                        showAllLanguages = showAllLanguages,
                        totalLanguageCount = totalLanguageCount,
                        onToggleShowAllLanguages = { showAllLanguages = !showAllLanguages },
                        selectedLanguages = selectedLanguages,
                        onToggleLanguage = { lang ->
                            val next = if (lang in selectedLanguages && selectedLanguages.size > 1) {
                                selectedLanguages - lang
                            } else {
                                selectedLanguages + lang
                            }
                            selectedLanguages = next
                            shuffleOffset = 0
                            onLanguagesSelectionChanged(next)
                        },
                        selectedGenres = selectedGenres,
                        onToggleGenre = { genre ->
                            selectedGenres = if (genre in selectedGenres && selectedGenres.size > 1) {
                                selectedGenres - genre
                            } else {
                                selectedGenres + genre
                            }
                            shuffleOffset = 0
                        },
                        onFinish = {
                            onCompleteSetup(
                                displayName,
                                selectedLanguages,
                                selectedGenres,
                                availableTracks.filter { it.id in selectedTrackIds },
                                selectedCountryCode,
                                selectedStateName
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeStepPage(
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            modifier = Modifier.size(68.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Cadence music",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // "Hello  →" row
        Surface(
            onClick = onContinue,
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            modifier = Modifier.testTag("setup_hello_arrow_button")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Text(
                    text = "Hello",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 54.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Next step",
                            tint = Color(0xFF0A0D14),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Welcome to",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Tappable App Name Card: "Cadence Music" ->
        Surface(
            onClick = onContinue,
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("setup_hello_next_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.20f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
                            )
                        )
                    )
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cadence Music",
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Full-length songs • Tap to set up",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Open account setup",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

@Composable
private fun AccountStepPage(
    displayName: String,
    onDisplayNameChange: (String) -> Unit,
    googleUserEmail: String?,
    isSigningIn: Boolean,
    authErrorMessage: String?,
    onGoogleContinueClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Sign in to Cadence",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Sign in once with your Google account to sync your name, languages, and greeting on your Home screen.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))

            if (!googleUserEmail.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Connected with Google",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = googleUserEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        TextButton(
                            onClick = onSignOutClick,
                            modifier = Modifier.testTag("setup_sign_out_button")
                        ) {
                            Text("Sign out")
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onGoogleContinueClick,
                    enabled = !isSigningIn,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(vertical = 13.dp, horizontal = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_google_signin_button")
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Connecting to Google...",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Continue with Google",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            if (!authErrorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = authErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                Text(
                    text = "YOUR NAME",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = displayName,
                onValueChange = onDisplayNameChange,
                label = { Text("First name or nickname") },
                placeholder = { Text("e.g. Karthik, Priya, Raj...") },
                leadingIcon = {
                    Icon(Icons.Rounded.Person, contentDescription = null)
                },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_name_input")
            )
        }

        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(999.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color(0xFF0A0D14)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .testTag("setup_account_continue_button")
        ) {
            Text(
                text = "Choose Your Music",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TasteStepPage(
    countryName: String,
    selectedCountryCode: String,
    selectedStateName: String,
    onSelectCountry: (String) -> Unit,
    onSelectState: (String) -> Unit,
    featuredTracks: List<Track>,
    isLoadingTracks: Boolean,
    selectedTrackIds: Set<String>,
    onToggleTrack: (String) -> Unit,
    onShuffleSongs: () -> Unit,
    onPreviewTrack: (Track) -> Unit,
    languageOptions: List<LanguageOption>,
    showAllLanguages: Boolean,
    totalLanguageCount: Int,
    onToggleShowAllLanguages: () -> Unit,
    selectedLanguages: Set<String>,
    onToggleLanguage: (String) -> Unit,
    selectedGenres: Set<String>,
    onToggleGenre: (String) -> Unit,
    onFinish: () -> Unit
) {
    val selectedCountryInfo = remember(selectedCountryCode) {
        RegionLanguagesCatalog.getCountry(selectedCountryCode)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("setup_taste_lazy_column"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "setup_taste_header", contentType = "setup_header") {
                Column {
                    Text(
                        text = "Personalize your clean feed",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pick your country, state, languages, genres & songs. Every choice updates your music live.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Section 1: Country & State selector (zero GPS permission)
            item(key = "setup_region_section", contentType = "setup_region") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_region_box")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Country & State",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Adds English + $countryName language + $selectedStateName home language",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = "COUNTRY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("setup_country_row")
                        ) {
                            items(RegionLanguagesCatalog.countries, key = { it.code }, contentType = { "setup_country_chip" }) { country ->
                                val selected = country.code.equals(selectedCountryCode, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectCountry(country.code) },
                                    label = { Text(country.name) },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    modifier = Modifier.testTag("setup_country_${country.code.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "STATE / REGION",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("setup_state_row")
                        ) {
                            items(selectedCountryInfo.states, key = { it.name }, contentType = { "setup_state_chip" }) { state ->
                                val selected = state.name.equals(selectedStateName, ignoreCase = true)
                                val stateSlug = state.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectState(state.name) },
                                    label = { Text(state.name) },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    modifier = Modifier.testTag("setup_state_$stateSlug")
                                )
                            }
                        }
                    }
                }
            }

            // Section 2: Country, State, English & Global Languages Box
            item(key = "setup_languages_section", contentType = "setup_languages") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_languages_box")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Languages (${selectedLanguages.size} selected)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = if (showAllLanguages) "Showing all $totalLanguageCount languages"
                                        else "Suggested for $selectedStateName, $countryName",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(
                                onClick = onToggleShowAllLanguages,
                                modifier = Modifier.testTag("setup_more_languages_toggle")
                            ) {
                                Text(
                                    text = if (showAllLanguages) "Show less" else "All $totalLanguageCount"
                                )
                            }
                        }

                        languageOptions.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { lang ->
                                    val selected = lang.id in selectedLanguages
                                    val badgeText = when (lang.badge) {
                                        LanguageOriginBadge.STATE -> "STATE • ${selectedStateName.uppercase()}"
                                        LanguageOriginBadge.COUNTRY -> "COUNTRY • ${selectedCountryCode.uppercase()}"
                                        LanguageOriginBadge.GLOBAL -> "GLOBAL"
                                        LanguageOriginBadge.REGIONAL -> "POPULAR"
                                    }
                                    Surface(
                                        onClick = { onToggleLanguage(lang.id) },
                                        shape = RoundedCornerShape(18.dp),
                                        color = Color(lang.startHex),
                                        border = BorderStroke(
                                            if (selected) 2.5.dp else 0.dp,
                                            if (selected) Color.White else Color.Transparent
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(86.dp)
                                            .testTag("setup_lang_${lang.id.lowercase()}")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(
                                                            Color(lang.startHex),
                                                            Color(lang.endHex)
                                                        )
                                                    )
                                                )
                                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .padding(end = if (selected) 22.dp else 0.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = Color(0x550A0D14)
                                                ) {
                                                    Text(
                                                        text = badgeText,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Text(
                                                    text = lang.label,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = lang.nativeSubtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.White.copy(alpha = 0.90f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (selected) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color.White,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(22.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = "Selected",
                                                            tint = Color(0xFF0A0D14),
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Genres (16 clean genres)
            item(key = "setup_genres_section", contentType = "setup_genres") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Favorite Genres (${selectedGenres.size} selected)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SetupGenreOptions.forEach { genre ->
                            val selected = genre in selectedGenres
                            val genreSlug = genre.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleGenre(genre) },
                                label = { Text(genre) },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                modifier = Modifier.testTag("setup_genre_$genreSlug")
                            )
                        }
                    }
                }
            }

            // Section 4: Dynamic Clean Songs Matched to Selection
            item(key = "setup_songs_section", contentType = "setup_songs") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pick Clean Songs For You",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Explicit content blocked • Changes with your picks",
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalGreen
                            )
                        }
                        OutlinedButton(
                            onClick = onShuffleSongs,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("setup_shuffle_songs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle songs",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Shuffle", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (featuredTracks.isEmpty() && isLoadingTracks) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp
                                )
                                Text(
                                    text = "Finding clean songs for ${selectedLanguages.joinToString(", ")}...",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else if (featuredTracks.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null)
                                Text(
                                    text = "Clean songs for your languages will load as soon as Cadence connects.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    } else {
                        featuredTracks.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { track ->
                                    val selected = track.id in selectedTrackIds
                                    Surface(
                                        onClick = { onToggleTrack(track.id) },
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                        border = BorderStroke(
                                            if (selected) 2.dp else 1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("setup_song_${track.id}")
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                TrackArtwork(
                                                    track = track,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(88.dp),
                                                    cornerRadius = 14.dp
                                                )
                                                IconButton(
                                                    onClick = { onPreviewTrack(track) },
                                                    modifier = Modifier.align(Alignment.BottomEnd)
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color(0xCC0A0D14),
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.PlayArrow,
                                                                contentDescription = "Play ${track.title}",
                                                                tint = SignalGreen,
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                if (selected) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(6.dp)
                                                            .size(24.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Check,
                                                                contentDescription = "Selected",
                                                                tint = Color(0xFF0A0D14),
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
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
                                            if (track.genre.isNotBlank()) {
                                                Text(
                                                    text = track.genre,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val summaryText = "$countryName • $selectedStateName • ${selectedLanguages.size} languages • ${selectedGenres.size} genres • ${selectedTrackIds.size} songs"
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("setup_live_summary_text")
            )
            Button(
                onClick = onFinish,
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color(0xFF0A0D14)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_finish_button")
            ) {
                Text(
                    text = "Open Cadence",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

