package com.example

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import com.example.game.AppVersionInfo
import com.example.game.AudioSettings
import com.example.game.ChangeCategory
import com.example.game.Difficulty
import com.example.game.GraphicsPreset
import com.example.game.MovementControlMode
import com.example.game.MusicCatalog
import com.example.game.MusicSettings
import com.example.game.PlayerFacingCategory
import com.example.game.ShootingControlMode
import com.example.game.VersionHistoryCatalog
import com.example.ui.AuthOverlay
import com.example.ui.SettingsModalTab
import com.example.ui.SystemSettingsModal
import com.example.ui.TitleOverlay
import com.example.ui.VersionHistoryModal
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class VersionHistoryAndUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val forbiddenPublicTerms = listOf(
        ".kt", ".kts", ".xml", ".md", ".properties", ".git",
        "app/src/", "BuildConfig", "DataStore", "ViewModel", "MediaPlayer",
        "BattlefieldCanvas", "GameEngine", "VersionHistoryModels",
        "VersionHistorySection", "DisplayMode", "fadeOutAndPause",
        "HomeMusicPolicy", "SettingsModels", "GamePreferences",
        "Android APK", "APK", "database", "API key", "token",
        "snapshot", "source-code", "source code", "compiled source",
        "FILES CHANGED", "AFFECTED FILES", "TECHNICAL CHANGES",
        "CODE 1", "CODE 2", "CODE 3", "CODE 4", "CODE 5", "CODE 6", "CODE 7", "CODE 8", "CODE 9", "CODE 10", "CODE 11", "CODE 12", "CODE 13", "CODE 14", "versionCode"
    )

    private val forbiddenActionLabels = listOf(
        "RESTORE",
        "ROLLBACK",
        "REVERT",
        "APPLY CHANGES",
        "EDIT"
    )

    @Test
    fun `internal version records are permanently preserved, newest-first for UI, and leak zero technical details`() {
        val records = VersionHistoryCatalog.records
        assertTrue(records.size >= 24)
        assertEquals(BuildConfig.VERSION_CODE, records.size)
        assertEquals((1..BuildConfig.VERSION_CODE).toList(), records.map { it.versionCode })
        assertEquals(
            listOf("1.0.0", "1.0.1", "1.1.0", "1.1.1", "1.1.2", "1.2.0", "1.2.1", "1.2.2", "1.2.3", "1.2.4", "1.3.0", "1.3.1", "1.3.2", "1.3.3", "1.4.0", "1.4.1", "1.5.0", "1.6.0", "1.7.0", "1.8.0", "1.9.0", "1.9.1", "1.10.0", "1.10.1"),
            records.take(24).map { it.versionName }
        )

        val newestFirst = VersionHistoryCatalog.recordsNewestFirst()
        assertEquals((BuildConfig.VERSION_CODE downTo 1).toList(), newestFirst.map { it.versionCode })
        assertEquals(BuildConfig.VERSION_NAME, newestFirst.first().versionName)
        assertEquals("1.0.0", newestFirst.last().versionName)

        records.forEach { rec ->
            assertTrue(rec.releaseDate.isNotBlank())
            // Internal tracking remains intact for developer reference
            assertTrue(rec.summary.isNotBlank())
            assertTrue(rec.changes.isNotEmpty())
            assertTrue(rec.allChangedFiles().isNotEmpty())
            assertTrue(rec.allAffectedFeatures().isNotEmpty())

            // Player-facing descriptions exist and leak zero internal details
            assertTrue(rec.publicSummary.isNotBlank())
            assertTrue(rec.publicPreservedSummary.isNotBlank())
            assertTrue(rec.publicChanges.isNotEmpty())

            val combinedPublic = buildString {
                appendLine(rec.publicSummary)
                appendLine(rec.publicPreservedSummary)
                rec.publicChanges.forEach {
                    appendLine(it.category.label)
                    appendLine(it.title)
                    appendLine(it.description)
                }
            }
            forbiddenPublicTerms.forEach { term ->
                assertFalse(
                    "Player-facing changelog for ${rec.displayVersion} leaked forbidden term '$term'",
                    combinedPublic.contains(term, ignoreCase = true)
                )
            }
        }

        // Verify internal categories cover all 5 technical tracking types
        val internalCategories = records.flatMap { rec -> rec.changes.map { it.category } }.toSet()
        assertEquals(ChangeCategory.entries.toSet(), internalCategories)

        // Verify player-facing categories cover player-friendly groups
        val publicCategories = records.flatMap { rec -> rec.publicChanges.map { it.category } }.toSet()
        assertEquals(PlayerFacingCategory.entries.toSet(), publicCategories)

        // Verify dependencies are tracked internally
        assertTrue(records.flatMap { it.allDependencies() }.isNotEmpty())
    }

    @Test
    fun `clicking version label beneath RHD opens version history and settings card no longer has version history button`() {
        var openedHistoryCount = 0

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
                    onOpenVersionHistory = { openedHistoryCount += 1 },
                    onOpenCampaign = {},
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onDeploy = {},
                    onSignIn = {}
                )
            }
        }
        composeRule.waitForIdle()

        val rhdNode = composeRule.onNodeWithTag("home_title_rhd", useUnmergedTree = true)
        val versionNode = composeRule.onNodeWithTag("home_title_version", useUnmergedTree = true)

        rhdNode.assertIsDisplayed()
        versionNode.assertIsDisplayed()
        composeRule.onNodeWithText(AppVersionInfo.displayTag, useUnmergedTree = true).assertIsDisplayed()

        val rhdBounds = rhdNode.getUnclippedBoundsInRoot()
        val versionBounds = versionNode.getUnclippedBoundsInRoot()
        assertTrue(
            "Expected version label (${versionBounds.top}) directly underneath RHD (${rhdBounds.bottom})",
            versionBounds.top >= rhdBounds.bottom
        )

        val rhdLayoutResults = mutableListOf<TextLayoutResult>()
        val versionLayoutResults = mutableListOf<TextLayoutResult>()
        rhdNode.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(rhdLayoutResults)
        versionNode.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(versionLayoutResults)
        val rhdFontSp = rhdLayoutResults.first().layoutInput.style.fontSize.value
        val versionFontSp = versionLayoutResults.first().layoutInput.style.fontSize.value
        assertTrue(
            "Expected version font size (${versionFontSp}sp) to be noticeably smaller than RHD (${rhdFontSp}sp)",
            versionFontSp < rhdFontSp * 0.5f
        )

        // Clicking version label opens Version History
        composeRule.onNodeWithTag("home_title_version_button").assertIsDisplayed().performClick()
        assertEquals(1, openedHistoryCount)

        // Settings card must no longer include a Version History button
        composeRule.onNodeWithTag("home_section_settings").performClick()
        composeRule.waitForIdle()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("menu_version_history_button", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithText("VERSION HISTORY", substring = true, ignoreCase = true, useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
    }

    @Test
    fun `system settings modal completely removes version history tab and navigation`() {
        assertEquals(
            listOf(
                SettingsModalTab.GRAPHICS,
                SettingsModalTab.MUSIC,
                SettingsModalTab.AUDIO,
                SettingsModalTab.CONTROLS
            ),
            SettingsModalTab.entries
        )

        composeRule.setContent {
            RhdTheme {
                SystemSettingsModal(
                    initialTab = SettingsModalTab.GRAPHICS,
                    graphicsPreset = GraphicsPreset.HIGH,
                    musicSettings = MusicSettings(),
                    activeMusicTrack = MusicCatalog.findById(MusicCatalog.defaultTrackId),
                    previewingTrackId = null,
                    audioSettings = AudioSettings(),
                    movementMode = MovementControlMode.FIXED_JOYSTICK,
                    shootingMode = ShootingControlMode.AUTO,
                    onSelectGraphicsPreset = {},
                    onSelectMusicMode = {},
                    onSelectMusicTrack = {},
                    onToggleMusicPreview = {},
                    onStopMusicPreview = {},
                    onSetMasterVolume = {},
                    onSetMusicVolume = {},
                    onSetChannelVolume = { _, _ -> },
                    onResetAudioDefaults = {},
                    onPreviewSound = {},
                    onSelectMovementMode = {},
                    onSelectShootingMode = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_tab_graphics").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_tab_music").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_tab_audio").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_tab_controls").assertIsDisplayed()

        assertEquals(
            0,
            composeRule.onAllNodesWithTag("settings_tab_versions", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithText("VERSION HISTORY", substring = true, ignoreCase = true, useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithText("VERSIONS", ignoreCase = true, useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
    }

    @Test
    fun `read-only version history modal shows newest version first, hides internal details, has no modification controls, and closes cleanly`() {
        var dismissedCount = 0

        composeRule.setContent {
            RhdTheme {
                VersionHistoryModal(
                    onDismiss = { dismissedCount += 1 }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("version_history_modal").assertIsDisplayed()
        composeRule.onNodeWithTag("version_history_current_pill", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("version_history_readonly_badge", useUnmergedTree = true).assertIsDisplayed()

        // Newest version appears first on screen above older versions
        val latestCard = composeRule.onNodeWithTag("version_record_card_${BuildConfig.VERSION_CODE}", useUnmergedTree = true)
        latestCard.assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText(AppVersionInfo.displayTag, useUnmergedTree = true)
                .fetchSemanticsNodes().size >= 2
        )

        // Confirm zero forbidden technical/confidential details appear in rendered UI
        forbiddenPublicTerms.forEach { forbidden ->
            val count = composeRule.onAllNodesWithText(forbidden, substring = true, ignoreCase = true, useUnmergedTree = true)
                .fetchSemanticsNodes().size
            assertEquals("Expected zero occurrences of '$forbidden' in Version History modal", 0, count)
        }

        // Confirm zero Restore/Rollback/Revert/Apply Changes/Edit actions exist anywhere
        forbiddenActionLabels.forEach { action ->
            val nodes = composeRule.onAllNodesWithText(action, ignoreCase = true, useUnmergedTree = true)
                .fetchSemanticsNodes()
            assertEquals("Expected zero '$action' actions in read-only Version History", 0, nodes.size)
        }
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("rollback_request_button_1", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )

        // Scroll down to verify oldest historical record (v1.0.0) is still preserved and rendered
        composeRule.onNodeWithTag("version_history_list", useUnmergedTree = true)
            .performScrollToNode(hasTestTag("version_record_card_1"))
        composeRule.onNodeWithTag("version_record_card_1", useUnmergedTree = true).assertIsDisplayed()

        // Close button returns cleanly
        composeRule.onNodeWithTag("version_history_done_button").assertIsDisplayed().performClick()
        assertEquals(1, dismissedCount)
    }

    @Test
    fun `auth overlay exposes Google sign-in and back to home without any guest option`() {
        var signInClicks = 0
        var dismissClicks = 0

        composeRule.setContent {
            RhdTheme {
                AuthOverlay(
                    isSigningIn = false,
                    errorMessage = "Sign-in failed. Please try again.",
                    onGoogleSignInClick = { signInClicks += 1 },
                    onDismiss = { dismissClicks += 1 }
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(
            0,
            composeRule.onAllNodesWithText("GUEST", substring = true, ignoreCase = true, useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("auth_guest_player_id", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
        composeRule.onNodeWithText("Sign-in failed. Please try again.", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed().performClick()
        assertEquals(1, signInClicks)
        composeRule.onNodeWithTag("auth_back_to_home_button").assertIsDisplayed().performClick()
        assertEquals(1, dismissClicks)
    }
}
