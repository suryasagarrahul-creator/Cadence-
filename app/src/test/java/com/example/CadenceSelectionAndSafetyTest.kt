package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.ContentSafetyFilter
import com.example.data.RegionLanguagesCatalog
import com.example.data.TrendingFeedWindow
import com.example.data.sortTrendingFreshFirst
import com.example.model.LiveChartEntry
import com.example.model.Track
import com.example.ui.components.FreshDropsSection
import com.example.ui.screens.SetupFlowScreen
import com.example.ui.screens.selectDynamicSongsForSetup
import com.example.ui.theme.CadenceTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CadenceSelectionAndSafetyTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String,
        artist: String = "Clean Artist",
        genre: String = "Pop",
        moodTag: String = ""
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        album = "Clean Album",
        durationMs = 200_000L,
        uriString = "https://example.com/$id.mp3",
        genre = genre,
        moodTag = moodTag
    )

    @Test
    fun contentSafetyFilterBlocksExplicitAndPreservesCleanSubstrings() {
        // Explicit / profane / inappropriate titles & tags must be blocked
        assertFalse(ContentSafetyFilter.isTextSafe("Bad Explicit Track"))
        assertFalse(ContentSafetyFilter.isTextSafe("Midnight NSFW Party"))
        assertFalse(ContentSafetyFilter.isTextSafe("Rated 18+"))
        assertFalse(ContentSafetyFilter.isTextSafe("Uncensored Freestyle"))
        assertFalse(ContentSafetyFilter.isTextSafe("Parental Advisory Intro"))
        assertFalse(ContentSafetyFilter.isTextSafe("Fuck The Rules"))
        assertFalse(ContentSafetyFilter.isTextSafe("Dirty Talk Radio"))

        // Clean titles containing safe substrings must NOT be falsely blocked
        assertTrue(ContentSafetyFilter.isTextSafe("Classic Symphony", "Chennai Strings", "Classical"))
        assertTrue(ContentSafetyFilter.isTextSafe("Passage of Time", "Ambient Works", "Instrumental"))
        assertTrue(ContentSafetyFilter.isTextSafe("Cocktail Lounge Jazz", "Blue Trio", "Jazz"))
        assertTrue(ContentSafetyFilter.isTextSafe("Bass Groove", "Funk Lab", "Funk"))

        // Track & Chart entry wrappers
        assertFalse(ContentSafetyFilter.isTrackSafe(sampleTrack("x1", "Wild Night (Explicit)")))
        assertTrue(ContentSafetyFilter.isTrackSafe(sampleTrack("c1", "Morning Raga", "Kochi Ensemble", "Classical")))
        assertFalse(
            ContentSafetyFilter.isChartEntrySafe(
                LiveChartEntry(
                    id = "e1",
                    rank = 1,
                    title = "Adult Only Mix",
                    artist = "DJ",
                    album = "Club",
                    genre = "Dance",
                    artworkUri = null,
                    regionCode = "US"
                )
            )
        )

        // Audius JSON safety flags
        val explicitFlagObj = JSONObject()
            .put("title", "Clean Looking Title")
            .put("explicit", true)
        assertFalse(ContentSafetyFilter.isAudiusJsonTrackSafe(explicitFlagObj))

        val isExplicitFlagObj = JSONObject()
            .put("title", "Clean Looking Title")
            .put("is_explicit", true)
        assertFalse(ContentSafetyFilter.isAudiusJsonTrackSafe(isExplicitFlagObj))

        val parentalObj = JSONObject()
            .put("title", "Clean Looking Title")
            .put("parental_warning_type", "Explicit")
        assertFalse(ContentSafetyFilter.isAudiusJsonTrackSafe(parentalObj))

        val cleanObj = JSONObject()
            .put("title", "Malayalam Monsoon")
            .put("genre", "Acoustic")
            .put("mood", "Peaceful")
            .put("user", JSONObject().put("name", "Kochi Strings"))
        assertTrue(ContentSafetyFilter.isAudiusJsonTrackSafe(cleanObj))
    }

    @Test
    fun regionLanguagesCatalogAlwaysIncludesEnglishCountryAndStateHomeLanguages() {
        val expectations = listOf(
            Triple("IN", "Kerala", setOf("English", "Hindi", "Malayalam")),
            Triple("IN", "Tamil Nadu", setOf("English", "Hindi", "Tamil")),
            Triple("IN", "Karnataka", setOf("English", "Hindi", "Kannada")),
            Triple("IN", "Maharashtra", setOf("English", "Hindi", "Marathi")),
            Triple("IN", "West Bengal", setOf("English", "Hindi", "Bengali")),
            Triple("US", "California", setOf("English", "Spanish")),
            Triple("GB", "Wales", setOf("English", "Welsh")),
            Triple("JP", "Tokyo", setOf("English", "Japanese"))
        )

        expectations.forEach { (country, state, expected) ->
            val defaults = RegionLanguagesCatalog.defaultSelectedLanguages(country, state)
            assertEquals("Expected $expected for $country / $state", expected, defaults)

            val orderedIds = RegionLanguagesCatalog.languagesForCountryAndState(country, state)
                .take(4)
                .map { it.id }
                .toSet()
            assertTrue(
                "Top suggestions for $country / $state ($orderedIds) must contain $expected",
                orderedIds.containsAll(expected)
            )
        }
        assertTrue(RegionLanguagesCatalog.allLanguages.size >= 25)
    }

    @Test
    fun selectDynamicSongsChangesByLanguageGenreAndShuffleAndBlocksExplicit() {
        val catalog = listOf(
            sampleTrack("ml_1", "Kerala Breeze", "Mollywood Keys", "Acoustic", "malayalam"),
            sampleTrack("ml_2", "Kochi Rain", "Mollywood Keys", "Lo-Fi", "malayalam"),
            sampleTrack("ml_3", "Backwater Sunrise", "Kerala Folk", "Folk", "malayalam"),
            sampleTrack("ml_4", "Malabar Evening", "Kerala Strings", "Classical", "malayalam"),
            sampleTrack("ta_1", "Chennai Dawn", "Kollywood Beat", "Pop", "tamil"),
            sampleTrack("ta_2", "Madras Funk", "Kollywood Band", "Funk", "tamil"),
            sampleTrack("ta_3", "Marina Glow", "Tamil Indie", "Indie", "tamil"),
            sampleTrack("ta_4", "Cauvery Melody", "Tamil Acoustic", "Acoustic", "tamil"),
            sampleTrack("bad_1", "NSFW Explicit Track", "Bad Artist", "Pop", "malayalam tamil")
        )

        val malayalamPicks = selectDynamicSongsForSetup(
            tracks = catalog,
            selectedLanguages = setOf("Malayalam"),
            selectedGenres = setOf("Acoustic"),
            shuffleOffset = 0,
            limit = 4
        )
        val tamilPicks = selectDynamicSongsForSetup(
            tracks = catalog,
            selectedLanguages = setOf("Tamil"),
            selectedGenres = setOf("Funk"),
            shuffleOffset = 0,
            limit = 4
        )
        val malayalamShuffled = selectDynamicSongsForSetup(
            tracks = catalog,
            selectedLanguages = setOf("Malayalam"),
            selectedGenres = setOf("Acoustic"),
            shuffleOffset = 1,
            limit = 4
        )

        assertTrue(malayalamPicks.none { it.id == "bad_1" })
        assertTrue(tamilPicks.none { it.id == "bad_1" })
        assertNotEquals(
            "Changing language/genre must show different songs",
            malayalamPicks.map { it.id },
            tamilPicks.map { it.id }
        )
        assertNotEquals(
            "Shuffle must rotate featured songs",
            malayalamPicks.map { it.id },
            malayalamShuffled.map { it.id }
        )
        assertTrue(malayalamPicks.first().id.startsWith("ml_"))
        assertTrue(tamilPicks.first().id.startsWith("ta_"))
    }

    @Test
    fun setupFlowSavesNameCountryStateLanguagesGenresAndPickedCleanSongs() {
        var savedName = ""
        var savedCountry = ""
        var savedState = ""
        var savedLanguages: Set<String> = emptySet()
        var savedGenres: Set<String> = emptySet()
        var savedSongs: List<Track> = emptyList()
        var lastFetchedLanguages: Set<String> = emptySet()

        val tracks = listOf(
            sampleTrack("ml_1", "Kerala Breeze", "Mollywood Keys", "Acoustic", "malayalam"),
            sampleTrack("ml_2", "Kochi Rain", "Mollywood Keys", "Lo-Fi", "malayalam"),
            sampleTrack("ml_3", "Backwater Sunrise", "Kerala Folk", "Folk", "malayalam"),
            sampleTrack("ml_4", "Malabar Evening", "Kerala Strings", "Classical", "malayalam"),
            sampleTrack("ta_1", "Chennai Dawn", "Kollywood Beat", "Pop", "tamil"),
            sampleTrack("ta_2", "Madras Funk", "Kollywood Band", "Funk", "tamil"),
            sampleTrack("bad_1", "Explicit Bad Song", "Blocked", "Pop", "malayalam")
        )

        composeRule.setContent {
            CadenceTheme {
                SetupFlowScreen(
                    initialName = "",
                    initialLanguages = emptySet(),
                    initialGenres = setOf("Pop"),
                    availableTracks = tracks,
                    isLoadingTracks = false,
                    initialCountryCode = "US",
                    initialStateName = "California",
                    onLanguagesSelectionChanged = { lastFetchedLanguages = it },
                    onPreviewTrack = { _, _ -> },
                    onCompleteSetup = { name, langs, genres, songs, country, state ->
                        savedName = name
                        savedLanguages = langs
                        savedGenres = genres
                        savedSongs = songs
                        savedCountry = country
                        savedState = state
                    }
                )
            }
        }

        // Step 0 -> Step 1
        composeRule.onNodeWithTag("setup_hello_next_card").assertIsDisplayed().performClick()

        // Step 1: Enter Name -> Step 2
        composeRule.onNodeWithTag("setup_name_input").performScrollTo().performTextInput("Ananya")
        composeRule.onNodeWithTag("setup_account_continue_button").assertIsDisplayed().performClick()

        // Step 2: Switch Country to India & State to Kerala
        composeRule.onNodeWithTag("setup_taste_lazy_column")
            .performScrollToNode(hasTestTag("setup_region_box"))
        composeRule.onNodeWithTag("setup_country_row")
            .performScrollToNode(hasTestTag("setup_country_in"))
        composeRule.onNodeWithTag("setup_country_in").performClick()

        composeRule.onNodeWithTag("setup_state_row")
            .performScrollToNode(hasTestTag("setup_state_kerala"))
        composeRule.onNodeWithTag("setup_state_kerala").performClick()

        // Verify English + Country (Hindi) + State (Malayalam) are shown & auto-fetched
        composeRule.onNodeWithTag("setup_taste_lazy_column")
            .performScrollToNode(hasTestTag("setup_languages_box"))
        composeRule.onNodeWithTag("setup_lang_malayalam").assertIsDisplayed()
        composeRule.onNodeWithTag("setup_lang_hindi").assertIsDisplayed()
        composeRule.onNodeWithTag("setup_lang_english").assertIsDisplayed()
        assertEquals(setOf("English", "Hindi", "Malayalam"), lastFetchedLanguages)

        // Expand All 25 languages and toggle Japanese too
        composeRule.onNodeWithTag("setup_more_languages_toggle").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Show less").assertIsDisplayed()
        composeRule.onNodeWithTag("setup_more_languages_toggle").performClick()

        // Toggle Acoustic genre
        composeRule.onNodeWithTag("setup_taste_lazy_column")
            .performScrollToNode(hasTestTag("setup_genre_acoustic"))
        composeRule.onNodeWithTag("setup_genre_acoustic").performClick()

        // Verify explicit song is never shown, shuffle works, and select a clean Malayalam song
        composeRule.onNodeWithTag("setup_taste_lazy_column")
            .performScrollToNode(hasTestTag("setup_shuffle_songs_button"))
        assertTrue(composeRule.onAllNodesWithTag("setup_song_bad_1").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("setup_shuffle_songs_button").performClick()
        composeRule.onNodeWithTag("setup_taste_lazy_column")
            .performScrollToNode(hasTestTag("setup_song_ml_1"))
        composeRule.onNodeWithTag("setup_song_ml_1").performClick()

        // Finish setup & verify every choice was saved cleanly
        composeRule.onNodeWithTag("setup_finish_button").assertIsDisplayed().performClick()

        assertEquals("Ananya", savedName)
        assertEquals("IN", savedCountry)
        assertEquals("Kerala", savedState)
        assertEquals(setOf("English", "Hindi", "Malayalam"), savedLanguages)
        assertEquals(setOf("Pop", "Acoustic"), savedGenres)
        assertEquals(listOf("ml_1"), savedSongs.map { it.id })
    }

    @Test
    fun sortTrendingFreshFirstBlocksExplicitAndRanksNewestArtworkTracksFirst() {
        val raw = listOf(
            sampleTrack("old_art", "Old Song", genre = "Pop").copy(
                artworkUri = "https://example.com/1.jpg",
                releaseDate = "2024-05-01T00:00:00Z",
                playCountHint = 50_000
            ),
            sampleTrack("new_no_art", "New No Art", genre = "Pop").copy(
                artworkUri = null,
                releaseDate = "2026-12-20T00:00:00Z",
                playCountHint = 100_000
            ),
            sampleTrack("new_art", "Fresh 2026 Hit", genre = "Pop").copy(
                artworkUri = "https://example.com/2.jpg",
                releaseDate = "2026-12-20T00:00:00Z",
                playCountHint = 5_000
            ),
            sampleTrack("bad_new", "Explicit 18+ Hit", genre = "Pop").copy(
                artworkUri = "https://example.com/3.jpg",
                releaseDate = "2026-12-25T00:00:00Z",
                playCountHint = 999_999
            )
        )

        val sorted = sortTrendingFreshFirst(raw)
        assertEquals(listOf("new_art", "old_art", "new_no_art"), sorted.map { it.id })
    }

    @Test
    fun freshDropsSectionSupportsWindowSwitchNewBatchDislikeAndReset() {
        var selectedWindow: TrendingFeedWindow? = null
        var newBatchTapped = false
        var dislikedId: String? = null
        var resetTapped = false

        val items = listOf(
            sampleTrack("t1", "Fresh Breeze", "Indie Artist", "Pop", "Weekly Hot"),
            sampleTrack("t2", "Ocean Pulse", "Wave Lab", "Electronic", "Fresh Drop")
        )

        composeRule.setContent {
            CadenceTheme {
                FreshDropsSection(
                    tracks = items,
                    currentTrackId = null,
                    onPlayTrack = {},
                    selectedWindow = TrendingFeedWindow.FRESH_WEEK,
                    isLoadingMore = false,
                    dislikedCount = 2,
                    onSelectWindow = { selectedWindow = it },
                    onLoadMoreNew = { newBatchTapped = true },
                    onDislikeTrack = { dislikedId = it.id },
                    onResetDisliked = { resetTapped = true }
                )
            }
        }

        composeRule.onNodeWithTag("trending_new_batch_button").assertIsDisplayed().performClick()
        assertTrue(newBatchTapped)

        composeRule.onNodeWithTag("trending_window_row")
            .performScrollToNode(hasTestTag("trending_window_hot_month"))
        composeRule.onNodeWithTag("trending_window_hot_month").performClick()
        assertEquals(TrendingFeedWindow.HOT_MONTH, selectedWindow)

        composeRule.onNodeWithTag("trending_window_row")
            .performScrollToNode(hasTestTag("trending_reset_hidden_button"))
        composeRule.onNodeWithTag("trending_reset_hidden_button").performClick()
        assertTrue(resetTapped)

        composeRule.onNodeWithTag("dislike_track_t1").assertIsDisplayed().performClick()
        assertEquals("t1", dislikedId)
    }
}
