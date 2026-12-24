package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.game.AudioSettings
import com.example.game.Difficulty
import com.example.game.GraphicsPreset
import com.example.game.ProgressionSystem
import com.example.ui.ProfileOverlay
import com.example.ui.TitleOverlay
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class LocalSandboxUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `title overlay shows LOCAL TEST MODE without fake Player ID or sign-in prompts`() {
        composeRule.setContent {
            RhdTheme {
                TitleOverlay(
                    playerId = "",
                    isAuthenticated = false,
                    isPlayUnlocked = true,
                    isLocalTestMode = true,
                    bestScore = 0,
                    bestWave = 1,
                    credits = ProgressionSystem.STARTING_CREDITS,
                    gems = ProgressionSystem.STARTING_GEMS,
                    ownedCount = 1,
                    unlockedStageLabel = "CH 1 • STAGE 1",
                    difficulty = Difficulty.VETERAN,
                    graphicsPreset = GraphicsPreset.HIGH,
                    audioSettings = AudioSettings(),
                    onSelectDifficulty = {},
                    onOpenControls = {},
                    onOpenCampaign = {},
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onDeploy = {},
                    onSignIn = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("local_test_mode_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("LOCAL TEST MODE", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("NO ACCOUNT", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithText("SIGN IN", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithText("RHD-", substring = true, useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
    }

    @Test
    fun `profile overlay shows LOCAL TEST MODE and hides sign-in and sign-out controls`() {
        composeRule.setContent {
            RhdTheme {
                ProfileOverlay(
                    playerId = "",
                    totalPlaytimeSeconds = 0L,
                    stagesCleared = 0,
                    totalStars = 0,
                    totalWins = 0,
                    totalLosses = 0,
                    bestScore = 0,
                    bestWave = 1,
                    credits = ProgressionSystem.STARTING_CREDITS,
                    gems = ProgressionSystem.STARTING_GEMS,
                    ownedWeaponsCount = 1,
                    isAuthenticated = false,
                    isLocalTestMode = true,
                    onSignOut = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_local_test_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("NO ACCOUNT", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("profile_sign_in_button", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("profile_sign_out_button", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
    }
}
