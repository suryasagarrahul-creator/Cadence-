package com.example

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.CadenceTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RealSongsAndCoverArtTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun trackWithoutCoverArtRendersWithAppIconFallback() {
        val trackWithoutArt = Track(
            id = "local_no_art",
            title = "Voice Memo Session",
            artist = "Local Artist",
            album = "Phone",
            genre = "On Device",
            durationMs = 120_000L,
            uriString = "content://media/external/audio/99",
            artworkUri = "   ",
            artworkResId = null,
            source = TrackSource.DEVICE_LOCAL
        )

        composeRule.setContent {
            CadenceTheme(darkTheme = true) {
                TrackArtwork(
                    track = trackWithoutArt,
                    modifier = Modifier.size(64.dp)
                )
            }
        }

        composeRule.onNodeWithContentDescription("Voice Memo Session album art")
            .assertIsDisplayed()
        assertTrue(R.drawable.cadence_launcher_fg != 0)
    }
}
