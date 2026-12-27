package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.audio.RadioStreamResolver
import com.example.data.LiveMusicFeedsService
import com.example.model.AudioQualityTier
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.components.LiveRadioSection
import com.example.ui.theme.CadenceTheme
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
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
class LiveRadioTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun plsAndM3uAndXspfUnwrapHttpsStreams() {
        val pls = """
            [playlist]
            NumberOfEntries=2
            File1=http://insecure.example.com/live.mp3
            File2=https://secure.example.com/live.aac
            Title2=Secure Radio
        """.trimIndent()
        assertEquals(
            "https://secure.example.com/live.aac",
            RadioStreamResolver.unwrapPlaylistBody(pls, "https://radio.example/listen.pls", "audio/x-scpls")
        )

        val m3u = """
            #EXTM3U
            #EXTINF:-1,My FM
            https://cdn.example.com/stream.mp3
        """.trimIndent()
        assertEquals(
            "https://cdn.example.com/stream.mp3",
            RadioStreamResolver.unwrapPlaylistBody(m3u, "https://radio.example/listen.m3u", "audio/x-mpegurl")
        )

        val xspf = """
            <?xml version="1.0" encoding="UTF-8"?>
            <playlist><trackList><track>
              <location>https://xspf.example.com/audio.ogg?token=1&amp;fmt=ogg</location>
            </track></trackList></playlist>
        """.trimIndent()
        assertEquals(
            "https://xspf.example.com/audio.ogg?token=1&fmt=ogg",
            RadioStreamResolver.unwrapPlaylistBody(xspf, "https://radio.example/listen.xspf", "application/xspf+xml")
        )
    }

    @Test
    fun hlsPlaylistIsNotUnwrappedAndCleartextOnlyPlaylistIsFlagged() {
        val hlsManifest = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-TARGETDURATION:6
            segment_001.aac
        """.trimIndent()
        assertNull(RadioStreamResolver.parseM3uStreamUrl(hlsManifest))
        assertTrue(RadioStreamResolver.isHlsUrl("https://live.example.com/radio/master.m3u8?auth=abc"))
        assertFalse(RadioStreamResolver.isPlaylistUrl("https://live.example.com/radio/master.m3u8?auth=abc"))

        val httpOnlyPls = """
            [playlist]
            File1=http://legacy.example.com/stream.mp3
        """.trimIndent()
        assertNull(RadioStreamResolver.parsePlsStreamUrl(httpOnlyPls))
        assertTrue(RadioStreamResolver.containsOnlyCleartextStream(httpOnlyPls))
    }

    @Test
    fun resolveRadioStreamFollowsRedirectAndUnwrapsPls() {
        val client = OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor { chain ->
                val req = chain.request()
                val url = req.url.toString()
                when {
                    url == "https://entry.example.com/start" -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(302)
                        .message("Found")
                        .header("Location", "https://entry.example.com/playlist.pls")
                        .body("".toResponseBody("text/plain".toMediaType()))
                        .build()
                    url == "https://entry.example.com/playlist.pls" -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "audio/x-scpls")
                        .body("[playlist]\nFile1=https://stream.example.com/live.mp3".toResponseBody("audio/x-scpls".toMediaType()))
                        .build()
                    url == "https://entry.example.com/cleartext" -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(302)
                        .message("Found")
                        .header("Location", "http://plain.example.com/live.mp3")
                        .body("".toResponseBody("text/plain".toMediaType()))
                        .build()
                    else -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "audio/mpeg")
                        .body("".toResponseBody("audio/mpeg".toMediaType()))
                        .build()
                }
            }
            .build()

        val resolved = RadioStreamResolver.resolveRadioStream("https://entry.example.com/start", client)
        assertEquals("https://stream.example.com/live.mp3", resolved.streamUrl)
        assertFalse(resolved.isHls)
        assertFalse(resolved.blockedCleartextRedirect)

        val blocked = RadioStreamResolver.resolveRadioStream("https://entry.example.com/cleartext", client)
        assertTrue(blocked.blockedCleartextRedirect)

        val hls = RadioStreamResolver.resolveRadioStream("https://stream.example.com/channel/index.m3u8", client)
        assertEquals("https://stream.example.com/channel/index.m3u8", hls.streamUrl)
        assertTrue(hls.isHls)
    }

    @Test
    fun parseRadioBrowserStationsPrioritizesDirectKeepsHlsAndMapsMimeAndFallback() {
        val json = """
            [
              {
                "stationuuid": "pls-1",
                "name": "Playlist FM",
                "url_resolved": "https://cdn.example.com/listen.pls",
                "url": "https://alt.example.com/direct.aac",
                "lastcheckok": 1,
                "codec": "AAC+",
                "bitrate": 128,
                "countrycode": "IN",
                "tags": "tamil,hits",
                "favicon": "https://cdn.example.com/icon.png"
              },
              {
                "stationuuid": "hls-1",
                "name": "HLS Pop Live",
                "url_resolved": "https://hls.example.com/live/master.m3u8",
                "url": "",
                "lastcheckok": 1,
                "hls": 1,
                "codec": "AAC",
                "bitrate": 192,
                "countrycode": "US",
                "tags": "pop"
              },
              {
                "stationuuid": "flac-1",
                "name": "HiRes Jazz FLAC",
                "url_resolved": "http://insecure.example.com/jazz.flac",
                "url": "https://secure.example.com/jazz.flac",
                "lastcheckok": 1,
                "codec": "FLAC",
                "bitrate": 960,
                "countrycode": "DE",
                "tags": "jazz,flac"
              },
              {
                "stationuuid": "broken-1",
                "name": "Dead Station",
                "url_resolved": "https://dead.example.com/live.mp3",
                "lastcheckok": 0,
                "codec": "MP3"
              },
              {
                "stationuuid": "wma-1",
                "name": "Legacy WMA",
                "url_resolved": "https://legacy.example.com/stream.asx",
                "lastcheckok": 1,
                "codec": "MP3"
              }
            ]
        """.trimIndent()

        val service = LiveMusicFeedsService()
        val stations = service.parseRadioBrowserStations(json, "Tamil FM")
        assertEquals(3, stations.size)

        // Direct streams come before .pls playlist streams
        assertEquals("radio_hls-1", stations[0].id)
        assertEquals("Live HLS", stations[0].moodTag)

        assertEquals("radio_flac-1", stations[1].id)
        assertEquals("https://secure.example.com/jazz.flac", stations[1].uriString)
        assertEquals(AudioQualityTier.LOSSLESS, stations[1].audioQuality?.tier)

        assertEquals("radio_pls-1", stations[2].id)
        assertEquals("https://alt.example.com/direct.aac", stations[2].externalUrl)
        assertEquals("audio/aac", service.radioMimeTypeForCodec("AAC+", isFlac = false, isHls = false))
        assertEquals("audio/ogg", service.radioMimeTypeForCodec("OGG", isFlac = false, isHls = false))
    }

    @Test
    fun liveRadioSectionShowsRetryWhenEmptyAndOnAirWhenPlaying() {
        var retried = false
        val station = Track(
            id = "radio_demo",
            title = "Cadence Live FM",
            artist = "Live Pop • 128kbps • IN",
            album = "24/7 Live Radio",
            genre = "Live Pop",
            durationMs = 0L,
            uriString = "https://stream.example.com/live.mp3",
            source = TrackSource.LIVE_RADIO,
            moodTag = "Live"
        )

        var showStations by mutableStateOf(false)
        composeRule.setContent {
            CadenceTheme {
                LiveRadioSection(
                    stations = if (showStations) listOf(station) else emptyList(),
                    currentTrackId = if (showStations) station.id else null,
                    onPlayStation = {},
                    isSyncing = false,
                    isPlaying = true,
                    onRetry = { retried = true }
                )
            }
        }

        composeRule.onNodeWithTag("live_radio_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("live_radio_retry_button").performClick()
        assertTrue(retried)

        composeRule.runOnIdle { showStations = true }
        composeRule.onNodeWithTag("live_radio_radio_demo").assertIsDisplayed()
        composeRule.onNodeWithText("ON AIR", useUnmergedTree = true).assertIsDisplayed()
    }
}
