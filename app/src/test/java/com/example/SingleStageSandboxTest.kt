package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.game.CampaignData
import com.example.game.CampaignPage
import com.example.game.CampaignSaveSection
import com.example.game.ClientUiSettings
import com.example.game.Difficulty
import com.example.game.EquipmentSaveSection
import com.example.game.GameEngine
import com.example.game.InventorySaveSection
import com.example.game.LocalSaveMigration
import com.example.game.LocalSavePayload
import com.example.game.MapBuilder
import com.example.game.MissionType
import com.example.game.ProgressionSaveSection
import com.example.game.SettingsSaveSection
import com.example.game.StageMapTheme
import com.example.game.StageVisualDefaults
import com.example.game.UserPlayerProfile
import com.example.game.WeaponType
import com.example.ui.CampaignSelectOverlay
import com.example.ui.SandboxStageRenderer
import com.example.ui.Stage1GameHud
import com.example.ui.StageVisualPipelineRegistry
import com.example.ui.theme.RhdTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class SingleStageSandboxTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun tearDown() {
        CampaignData.resetToDefaultSandbox()
    }

    @Test
    fun `campaign resets to exactly one chapter and one empty sandbox stage`() {
        assertEquals(1, CampaignData.CHAPTER_COUNT)
        assertEquals(1, CampaignData.TOTAL_STAGES)
        assertEquals(1, CampaignData.chapters.size)
        assertEquals(1, CampaignData.allStages.size)

        val stage = CampaignData.getStage(0)
        assertEquals(1, stage.chapterNumber)
        assertEquals(1, stage.stageNumber)
        assertEquals(MissionType.SANDBOX, stage.missionType)
        assertTrue(stage.isEmptySandboxMap)
        assertFalse(stage.autoSpawnEnemies)
        assertFalse(stage.autoCompleteWhenCleared)
        assertFalse(stage.hasExplorationSectors)
        assertEquals(0, stage.totalEnemies)
        assertEquals(0, stage.bossCount)
        assertEquals(0, stage.waveCount)
        assertNull(CampaignData.nextStage(stage))
        assertEquals(SandboxStageRenderer, StageVisualPipelineRegistry.rendererFor(stage))
    }

    @Test
    fun `empty sandbox map has neutral bounds center spawn and zero clutter`() {
        val stage = CampaignData.getStage(0)
        val map = MapBuilder.buildMap(stage)

        assertEquals(CampaignData.DEFAULT_SANDBOX_WORLD_WIDTH, map.worldWidth, 0.01f)
        assertEquals(CampaignData.DEFAULT_SANDBOX_WORLD_HEIGHT, map.worldHeight, 0.01f)
        assertEquals(map.worldWidth * 0.5f, map.playerSpawnX, 0.01f)
        assertEquals(map.worldHeight * 0.5f, map.playerSpawnY, 0.01f)
        assertTrue(map.obstacles.isEmpty())
        assertTrue(map.lanes.isEmpty())
        assertTrue(map.pads.isEmpty())
        assertTrue(map.floorZones.isEmpty())
        assertTrue(map.envProps.isEmpty())
        assertTrue(map.barbedWireStrips.isEmpty())
        assertTrue(map.groundPatches.isEmpty())
        assertTrue(map.landmarks.isEmpty())
        assertTrue(map.enemySpawnPoints.isEmpty())
    }

    @Test
    fun `sandbox stage never auto spawns enemies or auto completes over extended simulation`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        assertEquals(0, engine.enemies.size)
        assertNull(engine.stage1Exploration)
        assertTrue(engine.obstacles.isEmpty())
        assertFalse(engine.isStageClear)
        assertFalse(engine.isGameOver)

        // Simulate past the old 8-minute (480s) survival timer using step(0.05f)
        repeat(11_000) {
            engine.step(0.05f)
        }
        assertEquals(0, engine.enemies.size)
        assertFalse(engine.isStageClear)
        assertFalse(engine.isGameOver)
        assertFalse(engine.isPlayerCelebrating)

        val hud = engine.buildHudSnapshot()
        assertEquals(MissionType.SANDBOX, hud.missionType)
        assertEquals(0, hud.stageTotalEnemies)
        assertEquals(0, hud.stageEnemiesRemaining)
        assertEquals(0, hud.totalWaves)
        assertFalse(hud.waitingForNextWave)
        assertNull(hud.stage1Exploration)
    }

    @Test
    fun `player moves freely and clamps cleanly to sandbox map boundaries`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        val startX = engine.player.x
        val startY = engine.player.y

        engine.moveInputX = 1f
        engine.moveInputY = 0f
        repeat(30) { engine.step(0.03f) }
        assertTrue("Player should move freely east", engine.player.x > startX + 80f)
        assertEquals(startY, engine.player.y, 1.0f)

        // Push well past right boundary and verify safe clamping
        repeat(400) { engine.step(0.04f) }
        assertTrue(engine.player.x <= engine.worldWidth - engine.player.radius - 15.9f)
        assertTrue(engine.player.x >= engine.player.radius + 15.9f)

        // Restart returns player cleanly to spawn
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        assertEquals(startX, engine.player.x, 0.5f)
        assertEquals(startY, engine.player.y, 0.5f)
        assertEquals(0, engine.enemies.size)
    }

    @Test
    fun `old saves referencing removed campaign stages validate and clamp safely`() {
        val secondaryWeapon = WeaponType.entries.first { it != WeaponType.PISTOL }
        val legacyPayload = LocalSavePayload(
            userId = "legacy-uid-1",
            playerId = "RHD-1234ABCD",
            campaign = CampaignSaveSection(
                unlockedGlobalStage = 149,
                lastSelectedChapter = 9,
                stageStars = mapOf(0 to 3, 14 to 2, 149 to 1),
                claimedChapterMilestones = setOf(0, 1, 9)
            ),
            progression = ProgressionSaveSection(
                credits = 4500,
                gems = 120,
                totalLifetimeXp = 15000L,
                totalLevelsGained = 8,
                bestScore = 99999,
                bestWave = 149,
                totalPlaytimeSeconds = 7200L,
                totalWins = 50,
                totalLosses = 4
            ),
            inventory = InventorySaveSection(
                reserveMedPacks = 2,
                nanoArmorBoosts = 1,
                overchargeCells = 1
            ),
            equipment = EquipmentSaveSection(
                unlockedWeapons = setOf(WeaponType.PISTOL.name, secondaryWeapon.name),
                equippedWeapon = secondaryWeapon.name,
                weaponLevels = mapOf(WeaponType.PISTOL.name to 2, secondaryWeapon.name to 3)
            ),
            settings = SettingsSaveSection(
                difficulty = Difficulty.ELITE.name,
                soundEnabled = true
            )
        )

        val validation = LocalSaveMigration.validatePayload(legacyPayload)
        assertTrue("Legacy save must validate cleanly: ${validation.exceptionOrNull()}", validation.isSuccess)
        assertEquals(0, CampaignData.sanitizeSavedStageIndex(legacyPayload.campaign.unlockedGlobalStage))
        assertEquals(0, CampaignData.sanitizeSavedChapterIndex(legacyPayload.campaign.lastSelectedChapter))
        assertEquals(CampaignData.getStage(0), CampaignData.getStage(149))

        val legacyProfile = UserPlayerProfile(
            userId = "legacy-uid-1",
            playerId = "RHD-1234ABCD",
            credits = 4500,
            gems = 120,
            unlockedWeapons = setOf(WeaponType.PISTOL.name, secondaryWeapon.name),
            equippedWeapon = secondaryWeapon,
            unlockedGlobalStage = 149,
            stageStars = mapOf(0 to 3, 14 to 2, 149 to 1),
            claimedChapterMilestones = setOf(0, 1, 9),
            settings = ClientUiSettings(lastSelectedChapter = 9, difficulty = Difficulty.ELITE)
        )
        val armory = legacyProfile.toArmoryState()
        assertEquals(4500, armory.credits)
        assertEquals(120, armory.gems)
        assertEquals(secondaryWeapon, armory.equippedWeapon)
        assertTrue(armory.claimedChapterMilestones.all { it in 0 until CampaignData.CHAPTER_COUNT })
    }

    @Test
    fun `future stages can be appended dynamically without hardcoded limits`() {
        assertEquals(1, CampaignData.TOTAL_STAGES)
        val stage2 = CampaignData.appendStage(chapterIndex = 0) { chIdx, stNum, _ ->
            CampaignData.createSequentialStage(
                chapterIndex = chIdx,
                stageNumber = stNum,
                stageName = "Future Desert Test",
                mapTheme = StageMapTheme.DESERT_MILITARY,
                missionType = MissionType.ELIMINATION
            )
        }
        assertEquals(2, CampaignData.TOTAL_STAGES)
        assertEquals(1, stage2.globalIndex)
        assertEquals(2, stage2.stageNumber)
        assertNotNull(CampaignData.nextStage(CampaignData.getStage(0)))
        assertEquals(StageVisualDefaults.DEFAULT, StageVisualDefaults.resolve(stage2))
        assertTrue(CampaignData.getStage(0).isEmptySandboxMap)
        assertFalse(stage2.isEmptySandboxMap)
    }

    @Test
    fun `campaign selector displays exactly one stage and deploys cleanly`() {
        var deployedGlobalIndex: Int? = null
        val stage1 = CampaignData.getStage(0)
        composeRule.setContent {
            RhdTheme {
                CampaignSelectOverlay(
                    selectedChapterIndex = 0,
                    selectedStage = stage1,
                    unlockedGlobalStage = 0,
                    stageStars = mapOf(0 to 3, 149 to 3), // legacy extra star ignored in active count
                    difficulty = Difficulty.VETERAN,
                    credits = 200,
                    ownedCount = 1,
                    onSelectChapter = {},
                    onSelectStage = {},
                    onDeployStage = { deployedGlobalIndex = it.globalIndex },
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onBack = {},
                    campaignPage = CampaignPage.STAGES
                )
            }
        }
        composeRule.waitForIdle()

        assertTrue(composeRule.onAllNodesWithText("1/1", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("EMPTY ARENA", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("NO AUTO-ENEMIES", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())

        composeRule.onNodeWithTag("campaign_deploy_button", useUnmergedTree = true).performClick()
        assertEquals(0, deployedGlobalIndex)
    }

    @Test
    fun `sandbox hud displays clean sandbox badge without wave timer`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val hud = engine.buildHudSnapshot()

        composeRule.setContent {
            RhdTheme {
                Stage1GameHud(hud = hud, onPause = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hud_sandbox_badge", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("SANDBOX", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("CH 1 • S1", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }
}
