package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.SpotifyApiService
import com.example.model.PlaybackUiState
import com.example.model.SpotifyTrackMetadata
import com.example.ui.screens.LibraryScreen
import com.example.ui.theme.CadenceTheme
import com.example.ui.viewmodel.LibraryUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class SpotifyIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun spotifyLinkNormalizationAcceptsValidLinksAndRejectsUntrustedHosts() {
        assertEquals(
            "https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC",
            SpotifyApiService.normalizeSpotifyUrl("https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC?si=abc123")
        )
        assertEquals(
            "https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC",
            SpotifyApiService.normalizeSpotifyUrl("spotify:track:4uLU6hMCjMI75M1A2tKUQC")
        )
        assertEquals(
            "4uLU6hMCjMI75M1A2tKUQC",
            SpotifyApiService.extractSpotifyTrackId("https://open.spotify.com/intl-en/track/4uLU6hMCjMI75M1A2tKUQC")
        )
        assertTrue(SpotifyApiService.isSpotifyLink("open.spotify.com/album/1ATL5GLyefJaxhQzSPVrLX"))
        assertNull(SpotifyApiService.normalizeSpotifyUrl("https://evil.example.com/track/4uLU6hMCjMI75M1A2tKUQC"))
        assertFalse(SpotifyApiService.isSpotifyLink("not a link"))
    }

    @Test
    fun spotifyConfigurationRejectsPlaceholders() {
        val unconfigured = SpotifyApiService(
            clientIdProvider = { SpotifyApiService.PLACEHOLDER_CLIENT_ID },
            clientSecretProvider = { SpotifyApiService.PLACEHOLDER_CLIENT_SECRET }
        )
        assertFalse(unconfigured.isConfigured)

        val configured = SpotifyApiService(
            clientIdProvider = { "real_id_123" },
            clientSecretProvider = { "real_secret_456" }
        )
        assertTrue(configured.isConfigured)
    }

    @Test
    fun parseSearchTracksFiltersExplicitAndKeepsCleanArtwork() {
        val json = """
            {
              "tracks": {
                "items": [
                  {
                    "id": "clean1",
                    "name": "Sunrise Melody",
                    "explicit": false,
                    "duration_ms": 210000,
                    "popularity": 82,
                    "artists": [{"name": "A. R. Rahman"}],
                    "album": {
                      "name": "Morning Vibes",
                      "release_date": "2026-01-10",
                      "images": [{"url": "https://i.scdn.co/image/clean1.jpg"}]
                    },
                    "external_urls": {"spotify": "https://open.spotify.com/track/clean1"}
                  },
                  {
                    "id": "explicit1",
                    "name": "Blocked Track",
                    "explicit": true,
                    "duration_ms": 180000,
                    "artists": [{"name": "Someone"}],
                    "album": {"name": "Album", "images": []}
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = SpotifyApiService.parseSearchTracksJson(json)
        assertEquals(1, parsed.size)
        assertEquals("Sunrise Melody", parsed[0].title)
        assertEquals("A. R. Rahman", parsed[0].artist)
        assertEquals("https://i.scdn.co/image/clean1.jpg", parsed[0].artworkUri)
        assertEquals(82, parsed[0].popularity)
    }

    @Test
    fun parseNewReleasesAndOEmbedWorkProperly() {
        val releasesJson = """
            {
              "albums": {
                "items": [
                  {
                    "id": "alb1",
                    "name": "Coastal Beats",
                    "album_type": "single",
                    "release_date": "2026-12-01",
                    "artists": [{"name": "Indie Duo"}],
                    "images": [{"url": "https://i.scdn.co/image/alb1.jpg"}],
                    "external_urls": {"spotify": "https://open.spotify.com/album/alb1"}
                  }
                ]
              }
            }
        """.trimIndent()
        val releases = SpotifyApiService.parseNewReleasesJson(releasesJson)
        assertEquals(1, releases.size)
        assertTrue(releases[0].isAlbumRelease)
        assertEquals("Coastal Beats", releases[0].title)

        val oEmbed = SpotifyApiService.parseOEmbedJson(
            rawJson = """{"title":"Ocean Drive","author_name":"Studio Artist","thumbnail_url":"https://i.scdn.co/image/ocean.jpg"}""",
            normalizedUrl = "https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC"
        )
        assertTrue(oEmbed.isLinkResolved)
        assertEquals("Ocean Drive", oEmbed.title)
        assertEquals("Studio Artist", oEmbed.artist)
    }

    @Test
    fun libraryScreenShowsSpotifyLinkLookupAndPlaysSelectedSpotifyItem() {
        var resolvedLink = ""
        var selectedItem: SpotifyTrackMetadata? = null
        val spotifyItem = SpotifyTrackMetadata(
            id = "sp_trk_abc",
            title = "Midnight Waves",
            artist = "Neon Quartet",
            album = "Night EP",
            durationMs = 195_000L,
            artworkUri = null
        )

        composeRule.setContent {
            CadenceTheme(darkTheme = true) {
                LibraryScreen(
                    libraryState = LibraryUiState(
                        searchQuery = "https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC"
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
                    spotifySearchResults = listOf(spotifyItem),
                    onResolveSpotifyLink = { resolvedLink = it },
                    onPlaySpotifyItem = { selectedItem = it }
                )
            }
        }

        composeRule.onNodeWithTag("spotify_link_lookup_button")
            .assertIsDisplayed()
            .performClick()
        assertEquals("https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC", resolvedLink)

        composeRule.onNodeWithTag("spotify_catalog_card").assertIsDisplayed()
        composeRule.onNodeWithText("Midnight Waves").assertIsDisplayed()
        composeRule.onNodeWithTag("spotify_track_sp_trk_abc").performClick()
        assertEquals(spotifyItem.id, selectedItem?.id)
    }
}
