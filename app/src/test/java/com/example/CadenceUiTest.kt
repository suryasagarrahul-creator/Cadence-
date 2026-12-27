package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.perf.DevicePerformanceProfile
import com.example.perf.PerformanceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CadenceUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun setupFlowOpensHomeWithWelcomeNameAndFullResponsiveNavigation() {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("setup_hello_next_card").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("home_welcome_header").fetchSemanticsNodes().isNotEmpty()
        }

        if (composeRule.onAllNodesWithTag("setup_hello_next_card").fetchSemanticsNodes().isNotEmpty()) {
            // Page 0: Hello -> Cadence Music
            composeRule.onNodeWithTag("setup_hello_arrow_button").assertIsDisplayed()
            composeRule.onNodeWithTag("setup_hello_next_card")
                .assertIsDisplayed()
                .performClick()

            // Page 1: Continue with Google notice + Name input
            composeRule.onNodeWithTag("setup_google_signin_button")
                .assertIsDisplayed()
                .performClick()

            composeRule.onNodeWithTag("setup_name_input")
                .performScrollTo()
                .assertIsDisplayed()
                .performTextInput("Karthik")

            composeRule.onNodeWithTag("setup_account_continue_button")
                .assertIsDisplayed()
                .performClick()

            // Page 2: Country/State & Regional Languages Box
            composeRule.onNodeWithTag("setup_taste_lazy_column")
                .performScrollToNode(hasTestTag("setup_region_box"))
            if (composeRule.onAllNodesWithTag("setup_lang_tamil").fetchSemanticsNodes().isEmpty()) {
                composeRule.onNodeWithTag("setup_country_row")
                    .performScrollToNode(hasTestTag("setup_country_in"))
                composeRule.onNodeWithTag("setup_country_in").performClick()
            }
            composeRule.onNodeWithTag("setup_taste_lazy_column")
                .performScrollToNode(hasTestTag("setup_languages_box"))
            composeRule.onNodeWithTag("setup_languages_box")
                .assertIsDisplayed()
            composeRule.onNodeWithTag("setup_lang_tamil")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()
            composeRule.onNodeWithTag("setup_lang_kannada")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()

            composeRule.onNodeWithTag("setup_finish_button")
                .assertIsDisplayed()
                .performClick()
        }

        // Home screen after setup
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("home_welcome_header").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_welcome_header").assertIsDisplayed()
        composeRule.onNodeWithText("Welcome").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodes(androidx.compose.ui.test.hasText("Karthik")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Karthik").assertIsDisplayed()

        composeRule.onNodeWithTag("home_top_search_input")
            .assertIsDisplayed()
            .performTextInput("Tamil")

        composeRule.onNodeWithTag("home_lazy_column")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("nav_equalizer")
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithTag("eq_live_output_card")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("nav_library")
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithTag("library_search_input")
            .assertIsDisplayed()

        composeRule.onNodeWithTag("nav_home")
            .assertIsDisplayed()
            .performClick()

        composeRule.onNodeWithTag("home_welcome_header")
            .assertIsDisplayed()
    }

    @Test
    fun smoothModeOverrideReducesMotionAndHeavyShadows() {
        val base = DevicePerformanceProfile.Default.copy(
            tier = PerformanceTier.HIGH_EXPRESSIVE,
            reduceAnimations = false,
            enableCrossfade = true,
            enableLivePulses = true,
            enableHeavyShadows = true
        )
        val overridden = base.withSmoothModeOverride(true)
        assertEquals(PerformanceTier.LOW_GLITCH_SMOOTH, overridden.tier)
        assertTrue(overridden.reduceAnimations)
        assertTrue(!overridden.enableLivePulses)
        assertTrue(!overridden.enableHeavyShadows)
    }
}
