package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.game.CampaignData
import com.example.game.CampaignPage
import com.example.game.DevelopmentAccessConfig
import com.example.game.Difficulty
import com.example.game.GameScreen
import com.example.game.GameViewModel
import com.example.game.HudSnapshot
import com.example.game.MissionType
import com.example.game.MovementControlMode
import com.example.game.ShootingControlMode
import com.example.game.StageSpec
import com.example.ui.CampaignSelectOverlay
import com.example.ui.GameOverOverlay
import com.example.ui.PauseOverlay
import com.example.ui.StageClearOverlay
import com.example.ui.resolveSandboxStageOverride
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class SandboxStageOverrideTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun app(): Application = ApplicationProvider.getApplicationContext()

    private inline fun withSandboxVm(block: (GameViewModel) -> Unit) {
        val store = ViewModelStore()
        val vm = GameViewModel(
            application = app(),
            repository = null,
            currentUserId = null,
            isLocalSandboxMode = true
        )
        store.put("override_sbx_vm", vm)
        try {
            awaitSandboxReady(vm)
            block(vm)
        } finally {
            store.clear()
        }
    }

    private fun awaitSandboxReady(vm: GameViewModel, timeoutMs: Long = 15_000L) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250))
            if (vm.profileLoaded.value && vm.screen.value == GameScreen.MENU && vm.isPlayUnlocked()) {
                return
            }
            Thread.sleep(25L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        assertTrue(
            "Timed out waiting for sandbox bootstrap",
            vm.profileLoaded.value && vm.screen.value == GameScreen.MENU && vm.isPlayUnlocked()
        )
    }

    @Test
    fun `1 - sandbox can select all 150 stages across all 10 chapters`() {
        withSandboxVm { vm ->
            assertTrue(vm.isSandboxStageOverrideEnabled())
            assertEquals(0, vm.unlockedGlobalStage.value)

            assertEquals(150, CampaignData.allStages.size)
            for (stage in CampaignData.allStages) {
                vm.selectStage(stage)
                assertEquals(stage.globalIndex, vm.selectedStage.value.globalIndex)
                assertEquals(stage.chapterIndex, vm.selectedChapterIndex.value)
            }
        }
    }

    @Test
    fun `2 - sandbox can deploy any locked stage and enters isolated test run`() {
        withSandboxVm { vm ->
            val lockedBossStage = CampaignData.getStage(CampaignData.TOTAL_STAGES - 1) // Ch 10 Stage 15
            assertTrue(lockedBossStage.globalIndex > vm.unlockedGlobalStage.value)

            vm.deployStage(lockedBossStage)

            assertEquals(GameScreen.PLAYING, vm.screen.value)
            assertEquals(lockedBossStage.globalIndex, vm.engine.currentStage.globalIndex)
            assertTrue(vm.isStageOverrideTestRun.value)
            assertTrue(vm.hud.value.isSandboxTestRun)
            assertFalse(vm.hud.value.isNewBest)
        }
    }

    @Test
    fun `3 - test-stage victory does not change campaign progression, rewards, stars, or profile stats`() {
        withSandboxVm { vm ->
            val beforeProfile = vm.activeProfileForTest()
            val beforeCredits = vm.armory.value.credits
            val beforeGems = vm.armory.value.gems
            val beforeXp = vm.armory.value.totalLifetimeXp
            val beforeLevel = vm.armory.value.playerLevel
            val beforeGearCount = vm.armory.value.resolvedGearItems().size
            val beforePlaytime = vm.totalPlaytimeSeconds.value

            // Chapter 4 Stage 4 is a locked Survival mission (globalIndex = 48)
            val lockedSurvivalStage = CampaignData.getChapter(3).stages[3]
            assertEquals(MissionType.SURVIVAL, lockedSurvivalStage.missionType)
            assertTrue(lockedSurvivalStage.globalIndex > vm.unlockedGlobalStage.value)

            vm.deployStage(lockedSurvivalStage)
            assertTrue(vm.isStageOverrideTestRun.value)

            // Drive simulation with AUTO fire until survival timer finishes and victory triggers
            repeat(9800) {
                if (vm.screen.value != GameScreen.PLAYING) return@repeat
                vm.engine.player.invulnTimer = 1f
                vm.tickFrame(0.05f)
            }

            assertEquals(GameScreen.STAGE_CLEAR, vm.screen.value)
            assertTrue(vm.isStageOverrideTestRun.value)
            assertTrue(vm.hud.value.isSandboxTestRun)
            assertFalse(vm.hud.value.isNewBest)

            // Progression, stars, rewards, and stats must be 100% untouched
            assertEquals(0, vm.unlockedGlobalStage.value)
            assertTrue(vm.stageStars.value.isEmpty())
            assertEquals(0, vm.totalWins.value)
            assertEquals(0, vm.totalLosses.value)
            assertEquals(0, vm.bestScore.value)
            assertEquals(1, vm.bestWave.value)
            assertEquals(beforePlaytime, vm.totalPlaytimeSeconds.value)
            assertEquals(beforeCredits, vm.armory.value.credits)
            assertEquals(beforeGems, vm.armory.value.gems)
            assertEquals(beforeXp, vm.armory.value.totalLifetimeXp)
            assertEquals(beforeLevel, vm.armory.value.playerLevel)
            assertEquals(beforeGearCount, vm.armory.value.resolvedGearItems().size)
            assertEquals(beforeProfile.unlockedGlobalStage, vm.activeProfileForTest().unlockedGlobalStage)
            assertEquals(beforeProfile.stageStars, vm.activeProfileForTest().stageStars)
            assertEquals(beforeProfile.credits, vm.activeProfileForTest().credits)
            assertEquals(beforeProfile.gems, vm.activeProfileForTest().gems)
            assertEquals(beforeProfile.totalWins, vm.activeProfileForTest().totalWins)
            assertEquals(beforeProfile.bestScore, vm.activeProfileForTest().bestScore)
        }
    }

    @Test
    fun `4 - test-stage defeat does not change losses, playtime, best score, or profile stats`() {
        withSandboxVm { vm ->
            val beforeProfile = vm.activeProfileForTest()
            val beforeCredits = vm.armory.value.credits

            // Chapter 4 Stage 3 is a locked Priority Target mission (globalIndex = 47)
            val lockedHvtStage = CampaignData.getChapter(3).stages[2]
            assertEquals(MissionType.PRIORITY_TARGET, lockedHvtStage.missionType)
            vm.selectShootingMode(ShootingControlMode.MANUAL)
            vm.setFiring(false)
            vm.deployStage(lockedHvtStage)
            assertTrue(vm.isStageOverrideTestRun.value)

            repeat(9800) {
                if (vm.screen.value != GameScreen.PLAYING) return@repeat
                vm.engine.player.invulnTimer = 1f
                vm.tickFrame(0.05f)
            }

            assertEquals(GameScreen.GAME_OVER, vm.screen.value)
            assertTrue(vm.isStageOverrideTestRun.value)
            assertTrue(vm.hud.value.isSandboxTestRun)

            assertEquals(0, vm.unlockedGlobalStage.value)
            assertTrue(vm.stageStars.value.isEmpty())
            assertEquals(0, vm.totalWins.value)
            assertEquals(0, vm.totalLosses.value)
            assertEquals(0, vm.bestScore.value)
            assertEquals(0L, vm.totalPlaytimeSeconds.value)
            assertEquals(beforeCredits, vm.armory.value.credits)
            assertEquals(beforeProfile.totalLosses, vm.activeProfileForTest().totalLosses)
            assertEquals(beforeProfile.totalPlaytimeSeconds, vm.activeProfileForTest().totalPlaytimeSeconds)
        }
    }

    @Test
    fun `5 - retry works on a test stage and remains isolated from normal progression`() {
        withSandboxVm { vm ->
            val lockedSurvival = CampaignData.getChapter(5).stages[3] // Chapter 6 Stage 4 (Survival)
            vm.deployStage(lockedSurvival)
            assertTrue(vm.isStageOverrideTestRun.value)

            // Pause -> open/close hub -> resume -> retry -> clear
            vm.tickFrame(0.25f)
            vm.pause()
            assertEquals(GameScreen.PAUSED, vm.screen.value)
            vm.openStore(GameScreen.PAUSED)
            vm.closeHubSection()
            assertEquals(GameScreen.PAUSED, vm.screen.value)
            assertTrue(vm.isStageOverrideTestRun.value)
            vm.resume()
            assertEquals(GameScreen.PLAYING, vm.screen.value)

            // Retry the locked test stage
            vm.retryCurrentStage()
            assertEquals(GameScreen.PLAYING, vm.screen.value)
            assertEquals(lockedSurvival.globalIndex, vm.engine.currentStage.globalIndex)
            assertTrue("Retry of test stage must stay isolated", vm.isStageOverrideTestRun.value)
            assertTrue(vm.hud.value.isSandboxTestRun)

            // Clear the retried test stage
            repeat(9800) {
                if (vm.screen.value != GameScreen.PLAYING) return@repeat
                vm.engine.player.invulnTimer = 1f
                vm.tickFrame(0.05f)
            }
            assertEquals(GameScreen.STAGE_CLEAR, vm.screen.value)
            assertEquals(0, vm.unlockedGlobalStage.value)
            assertTrue(vm.stageStars.value.isEmpty())
            assertEquals(0, vm.totalWins.value)

            // deployNextStage during a test run must never start next stage as progression
            vm.deployNextStage()
            assertEquals(GameScreen.CAMPAIGN, vm.screen.value)
            assertFalse(vm.isStageOverrideTestRun.value)
        }
    }

    @Test
    fun `6 - normal campaign users still cannot select or deploy locked stages`() {
        val store = ViewModelStore()
        // Manipulated non-sandbox / signed-out VM with isLocalSandboxMode = true + userId != null
        val nonSandboxWithUid = GameViewModel(
            application = app(),
            repository = null,
            currentUserId = "real_uid_123",
            isLocalSandboxMode = true
        )
        store.put("non_sandbox_uid", nonSandboxWithUid)
        try {
            assertFalse(nonSandboxWithUid.isLocalSandbox)
            assertFalse(nonSandboxWithUid.isSandboxStageOverrideEnabled())
            val locked = CampaignData.getStage(25)
            nonSandboxWithUid.selectStage(locked)
            assertEquals(0, nonSandboxWithUid.selectedStage.value.globalIndex)
        } finally {
            store.clear()
        }

        // UI lock check for normal authenticated user
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                CampaignSelectOverlay(
                    selectedChapterIndex = 2,
                    selectedStage = CampaignData.getChapter(2).stages[0],
                    unlockedGlobalStage = 0,
                    stageStars = emptyMap(),
                    difficulty = Difficulty.VETERAN,
                    credits = 150,
                    ownedCount = 1,
                    campaignPage = CampaignPage.STAGES,
                    onSelectChapter = {},
                    onSelectStage = {},
                    onDeployStage = {},
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onBack = {},
                    isAuthenticated = true,
                    isLocalTestMode = false
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("campaign_test_access_badge").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("stage_tile_3_1").assertIsNotEnabled()
        composeRule.onNodeWithTag("campaign_deploy_button").assertIsNotEnabled()
    }

    @Test
    fun `7 - release builds can never activate sandbox stage override even if flags are manipulated`() {
        assertFalse(DevelopmentAccessConfig.isSandboxActive(isDebugBuild = false, enabled = true))
        assertFalse(DevelopmentAccessConfig.isSandboxActive(isDebugBuild = false, enabled = false))
        assertFalse(DevelopmentAccessConfig.isSandboxActive(isDebugBuild = true, enabled = false))

        assertFalse(
            resolveSandboxStageOverride(
                isLocalTestMode = true,
                isDebugBuild = false,
                enabled = true
            )
        )

        withSandboxVm { vm ->
            assertFalse(vm.isSandboxStageOverrideAllowed(isDebugBuild = false, enabled = true))
            assertFalse(vm.isSandboxStageOverrideAllowed(isDebugBuild = true, enabled = false))
        }
    }

    @Test
    fun `8 - test-session state resets when returning to campaign, menu, or starting normal stage`() {
        withSandboxVm { vm ->
            val lockedStage = CampaignData.getStage(90)
            vm.deployStage(lockedStage)
            assertTrue(vm.isStageOverrideTestRun.value)

            // openCampaign resets test-session flag
            vm.openCampaign()
            assertEquals(GameScreen.CAMPAIGN, vm.screen.value)
            assertFalse(vm.isStageOverrideTestRun.value)

            // Deploy locked stage again, then returnToMenu resets test-session flag
            vm.deployStage(lockedStage)
            assertTrue(vm.isStageOverrideTestRun.value)
            vm.returnToMenu()
            assertEquals(GameScreen.MENU, vm.screen.value)
            assertFalse(vm.isStageOverrideTestRun.value)

            // Deploy locked stage, then launch normal unlocked Stage 1 via deploy()
            vm.deployStage(lockedStage)
            assertTrue(vm.isStageOverrideTestRun.value)
            vm.deploy()
            assertEquals(GameScreen.PLAYING, vm.screen.value)
            assertEquals(0, vm.engine.currentStage.globalIndex)
            assertFalse(vm.isStageOverrideTestRun.value)
            assertFalse(vm.hud.value.isSandboxTestRun)
        }
    }

    @Test
    fun `ui displays TEST ACCESS across chapters and stages and deploys selected locked stage`() {
        var page by mutableStateOf(CampaignPage.CHAPTERS)
        var selectedChapter by mutableIntStateOf(0)
        var selectedStage by mutableStateOf(CampaignData.getStage(0))
        var deployedStage: StageSpec? = null

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                CampaignSelectOverlay(
                    selectedChapterIndex = selectedChapter,
                    selectedStage = selectedStage,
                    unlockedGlobalStage = 0, // Only Stage 1 unlocked normally
                    stageStars = emptyMap(),
                    difficulty = Difficulty.VETERAN,
                    credits = 150,
                    ownedCount = 1,
                    campaignPage = page,
                    onSelectChapter = { selectedChapter = it },
                    onOpenChapterStages = { ch ->
                        selectedChapter = ch
                        selectedStage = CampaignData.getChapter(ch).stages.first()
                        page = CampaignPage.STAGES
                    },
                    onBackToChapters = { page = CampaignPage.CHAPTERS },
                    onSelectStage = { selectedStage = it },
                    onDeployStage = { deployedStage = it },
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onBack = {},
                    isAuthenticated = false,
                    isLocalTestMode = true
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        // Chapters page shows TEST ACCESS badge
        composeRule.onNodeWithTag("campaign_test_access_badge", useUnmergedTree = true).assertIsDisplayed()

        // Open locked Chapter 2
        composeRule.onNodeWithTag("chapter_item_2").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        // Stage page shows TEST ACCESS badge and allows selecting & deploying locked Stage 15 (Boss Hunt)
        composeRule.onNodeWithTag("campaign_test_access_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("stage_tile_2_15").assertIsEnabled().performClick()
        composeRule.mainClock.advanceTimeBy(250L)
        composeRule.waitForIdle()

        assertEquals(CampaignData.getChapter(1).stages[14].globalIndex, selectedStage.globalIndex)
        composeRule.onNodeWithTag("briefing_test_access_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("mission_type_chip", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("TEST DEPLOY", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("campaign_deploy_button").assertIsEnabled().performClick()

        assertNotNull(deployedStage)
        assertEquals(CampaignData.getChapter(1).stages[14].globalIndex, deployedStage?.globalIndex)
    }

    @Test
    fun `test-run overlays show TEST RUN badge and victory hides NEXT STAGE button`() {
        val testHud = HudSnapshot(
            chapterNumber = 5,
            stageNumber = 15,
            earnedStars = 3,
            hasNextStage = true,
            isSandboxTestRun = true
        )
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                StageClearOverlay(
                    hud = testHud,
                    onNextStage = {},
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onStages = {},
                    onRetry = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(900L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("test_run_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("stage_clear_retry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("stage_clear_stages_button").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("next_stage_button").fetchSemanticsNodes().size)
    }

    @Test
    fun `pause and game over overlays show TEST RUN badge during sandbox test runs`() {
        val testHud = HudSnapshot(
            chapterNumber = 8,
            stageNumber = 12,
            hasNextStage = true,
            isSandboxTestRun = true
        )
        var showGameOver by mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                if (!showGameOver) {
                    PauseOverlay(
                        hud = testHud,
                        movementMode = MovementControlMode.FLOATING_JOYSTICK,
                        shootingMode = ShootingControlMode.AUTO,
                        onSelectMovementMode = {},
                        onSelectShootingMode = {},
                        onResume = {},
                        onRestart = {},
                        onStages = {},
                        onMenu = {}
                    )
                } else {
                    GameOverOverlay(
                        hud = testHud,
                        onOpenStore = {},
                        onOpenEquipment = {},
                        onRedeploy = {},
                        onStages = {},
                        onMenu = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_run_badge", useUnmergedTree = true).assertIsDisplayed()

        showGameOver = true
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_run_badge", useUnmergedTree = true).assertIsDisplayed()
    }
}
