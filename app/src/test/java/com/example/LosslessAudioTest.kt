package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.audio.AudioQualityDetector
import com.example.model.AudioOutputState
import com.example.model.AudioQualityInfo
import com.example.model.AudioQualityTier
import com.example.model.AudioRouteType
import com.example.model.EqualizerState
import com.example.model.PlaybackUiState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.theme.CadenceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class LosslessAudioTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun detectorClassifiesLosslessHiResAndLossyFormats() {
        val hiResFlac = AudioQualityDetector.fromMetadata(
            mimeType = "audio/flac",
            displayNameOrUri = "studio_master.flac",
            sampleRateHz = 96_000,
            bitDepth = 24
        )
        assertEquals(AudioQualityTier.HI_RES_LOSSLESS, hiResFlac.tier)
        assertEquals("FLAC", hiResFlac.codecLabel)
        assertTrue(hiResFlac.isLossless)
        assertEquals("HI-RES • FLAC", hiResFlac.compactBadgeText)
        assertTrue(hiResFlac.formattedSpec.contains("24-bit"))
        assertTrue(hiResFlac.formattedSpec.contains("96 kHz"))

        val cdWav = AudioQualityDetector.fromMetadata(
            mimeType = "audio/wav",
            displayNameOrUri = "album_track.wav",
            sampleRateHz = 44_100,
            bitDepth = 16
        )
        assertEquals(AudioQualityTier.LOSSLESS, cdWav.tier)
        assertEquals("WAV", cdWav.codecLabel)
        assertEquals("LOSSLESS • WAV", cdWav.compactBadgeText)

        val alac = AudioQualityDetector.fromMetadata(
            mimeType = "audio/alac",
            displayNameOrUri = "live.alac",
            sampleRateHz = 48_000,
            bitDepth = 24
        )
        assertEquals(AudioQualityTier.HI_RES_LOSSLESS, alac.tier)
        assertEquals("ALAC", alac.codecLabel)

        val aiff = AudioQualityDetector.fromMetadata(
            mimeType = "audio/aiff",
            displayNameOrUri = "master.aiff",
            sampleRateHz = 44_100,
            bitDepth = 16
        )
        assertEquals(AudioQualityTier.LOSSLESS, aiff.tier)
        assertEquals("AIFF", aiff.codecLabel)

        val dsd = AudioQualityDetector.fromMetadata(
            mimeType = "audio/dsd",
            displayNameOrUri = "sacd.dsf"
        )
        assertEquals(AudioQualityTier.LOSSLESS, dsd.tier)
        assertEquals("DSD", dsd.codecLabel)

        val mp3High = AudioQualityDetector.fromMetadata(
            mimeType = "audio/mpeg",
            displayNameOrUri = "song.mp3",
            sampleRateHz = 44_100,
            bitrateKbps = 320
        )
        assertEquals(AudioQualityTier.HIGH_QUALITY, mp3High.tier)
        assertFalse(mp3High.isLossless)

        val mp3Std = AudioQualityDetector.fromMetadata(
            mimeType = "audio/mpeg",
            displayNameOrUri = "radio.mp3",
            sampleRateHz = 44_100,
            bitrateKbps = 128
        )
        assertEquals(AudioQualityTier.STANDARD, mp3Std.tier)
        assertFalse(mp3Std.isLossless)
        assertEquals("MP3 128k", mp3Std.compactBadgeText)
    }

    @Test
    fun inferFromTrackRecognizesFlacAndLosslessRadio() {
        val flacRadio = Track(
            id = "radio_flac_1",
            title = "Audiophile Lounge FLAC",
            artist = "Live Radio",
            album = "FLAC Stream",
            genre = "Jazz",
            durationMs = 0L,
            uriString = "https://example.com/stream.flac",
            source = TrackSource.LIVE_RADIO,
            audioQuality = AudioQualityInfo(
                tier = AudioQualityTier.LOSSLESS,
                codecLabel = "FLAC",
                sampleRateHz = 44_100,
                bitDepth = 16
            )
        )
        assertTrue(AudioQualityDetector.isTrackLossless(flacRadio))

        val normalTrack = Track(
            id = "stream_1",
            title = "Sunset Pop",
            artist = "Indie Artist",
            album = "Single",
            genre = "Pop",
            durationMs = 180_000L,
            uriString = "https://example.com/track.mp3",
            source = TrackSource.AUDIUS_FULL
        )
        assertFalse(AudioQualityDetector.isTrackLossless(normalTrack))
    }

    @Test
    fun nowPlayingSheetOpensSignalPathAndTogglesLosslessSwitches() {
        var bypassValue = false
        var floatValue = true

        val losslessTrack = Track(
            id = "local_flac_1",
            title = "Midnight Strings",
            artist = "Studio Quartet",
            album = "Master Tape",
            genre = "Lossless • FLAC",
            durationMs = 240_000L,
            uriString = "content://media/external/audio/1",
            source = TrackSource.DEVICE_LOCAL,
            audioQuality = AudioQualityInfo(
                tier = AudioQualityTier.HI_RES_LOSSLESS,
                codecLabel = "FLAC",
                sampleRateHz = 96_000,
                bitDepth = 24,
                isLiveMeasured = true
            )
        )

        composeRule.setContent {
            CadenceTheme(darkTheme = true) {
                NowPlayingSheet(
                    playbackState = PlaybackUiState(
                        currentTrack = losslessTrack,
                        queue = listOf(losslessTrack),
                        currentIndex = 0,
                        isPlaying = true,
                        durationMs = 240_000L,
                        activeAudioQuality = losslessTrack.audioQuality!!,
                        preferLosslessFloatOutput = floatValue,
                        losslessBypassEq = bypassValue
                    ),
                    outputState = AudioOutputState(
                        routeType = AudioRouteType.USB_AUDIO,
                        deviceName = "USB-C DAC",
                        supports24BitOrHigher = true,
                        supportsLosslessOutput = true,
                        losslessOutputSummary = "USB-C DAC Ready • Up to 24/32-bit / 96 kHz"
                    ),
                    equalizerState = EqualizerState(losslessBypassEq = bypassValue),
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
                    onToggleLosslessBypassEq = { bypassValue = it },
                    onTogglePreferLosslessFloat = { floatValue = it }
                )
            }
        }

        composeRule.onNodeWithTag("now_playing_quality_badge")
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithTag("audio_signal_path_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Audio Signal Path").assertIsDisplayed()
        composeRule.onNodeWithText("Hi-Res Lossless").assertIsDisplayed()
        composeRule.onNodeWithText("USB-C DAC Ready • Up to 24/32-bit / 96 kHz").assertIsDisplayed()

        composeRule.onNodeWithTag("signal_path_bypass_eq_switch").performClick()
        assertTrue(bypassValue)

        composeRule.onNodeWithTag("signal_path_float_output_switch").performClick()
        assertFalse(floatValue)
    }
}
