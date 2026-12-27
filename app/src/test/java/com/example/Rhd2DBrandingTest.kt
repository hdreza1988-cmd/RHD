package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.game.AudioSettings
import com.example.game.Difficulty
import com.example.game.GraphicsPreset
import com.example.game.HudSnapshot
import com.example.game.LoadingState
import com.example.game.MovementControlMode
import com.example.game.PlayerIdGenerator
import com.example.game.ShootingControlMode
import com.example.ui.AuthOverlay
import com.example.ui.LoadingOverlay
import com.example.ui.Stage1PauseOverlay
import com.example.ui.TitleOverlay
import com.example.ui.VersionHistoryModal
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class Rhd2DBrandingTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `android launcher label is RHD 2D and compatibility identifiers remain unchanged`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val launcherLabel = context.applicationInfo.loadLabel(context.packageManager).toString()

        assertEquals("RHD 2D", appName)
        assertEquals("RHD 2D", launcherLabel)
        assertEquals("com.aistudio.rhdwar.kqxmvp", BuildConfig.APPLICATION_ID)
        assertTrue(PlayerIdGenerator.isValidFormat("RHD-1234ABCD"))
    }

    @Test
    fun `main menu displays RHD 2D wordmark and edition badge`() {
        composeRule.setContent {
            RhdTheme {
                TitleOverlay(
                    playerId = "",
                    isAuthenticated = false,
                    isPlayUnlocked = false,
                    bestScore = 0,
                    bestWave = 1,
                    credits = 200,
                    ownedCount = 1,
                    unlockedStageLabel = "CH 1 • STAGE 1",
                    difficulty = Difficulty.VETERAN,
                    graphicsPreset = GraphicsPreset.HIGH,
                    audioSettings = AudioSettings(),
                    activeMusicTitle = "Aphelion",
                    onSelectDifficulty = {},
                    onOpenControls = {},
                    onOpenVersionHistory = {},
                    onOpenCampaign = {},
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onDeploy = {},
                    onSignIn = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_title_rhd", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_title_2d_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("RHD", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("2D", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `loading screen displays RHD 2D wordmark`() {
        composeRule.setContent {
            RhdTheme {
                LoadingOverlay(
                    state = LoadingState.LoadingAssets(
                        progress = 0.5f,
                        statusRes = R.string.loading_world
                    ),
                    onRetry = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("loading_title_rhd", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("loading_title_2d_badge", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `auth screen displays RHD 2D wordmark`() {
        composeRule.setContent {
            RhdTheme {
                AuthOverlay(
                    isSigningIn = false,
                    errorMessage = null,
                    onGoogleSignInClick = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_title_rhd", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("auth_title_2d_badge", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `version history modal displays RHD 2D badge and edition roadmap note`() {
        composeRule.setContent {
            RhdTheme {
                VersionHistoryModal(onDismiss = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("version_history_brand_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("version_history_edition_note", useUnmergedTree = true).assertIsDisplayed()
        val rhd2dMatches = composeRule.onAllNodesWithText(
            "RHD 2D",
            substring = true,
            useUnmergedTree = true
        ).fetchSemanticsNodes()
        assertTrue("Expected at least one RHD 2D text node in VersionHistoryModal", rhd2dMatches.isNotEmpty())
        val rhd3dMatches = composeRule.onAllNodesWithText(
            "RHD 3D",
            substring = true,
            useUnmergedTree = true
        ).fetchSemanticsNodes()
        assertTrue("Expected at least one RHD 3D text node in VersionHistoryModal", rhd3dMatches.isNotEmpty())
    }

    @Test
    fun `pause screen displays compact RHD 2D badge`() {
        composeRule.setContent {
            RhdTheme {
                Stage1PauseOverlay(
                    hud = HudSnapshot(),
                    movementMode = MovementControlMode.FIXED_JOYSTICK,
                    shootingMode = ShootingControlMode.AUTO,
                    onSelectMovementMode = {},
                    onSelectShootingMode = {},
                    onResume = {},
                    onRestart = {},
                    onStages = {},
                    onMenu = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pause_brand_badge", useUnmergedTree = true).assertIsDisplayed()
    }
}
