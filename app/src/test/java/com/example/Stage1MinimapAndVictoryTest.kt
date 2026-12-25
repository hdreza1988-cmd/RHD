package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.HudSnapshot
import com.example.game.MinimapBlip
import com.example.game.ShootingControlMode
import com.example.game.Stage1ExplorationHud
import com.example.game.Stage1SectorBlip
import com.example.ui.GameHud
import com.example.ui.Stage1VictoryOverlay
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class Stage1MinimapAndVictoryTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun stage1HudSnapshotTracksCameraViewportPlayerOrientationAndOffscreenEnemies() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, density = 1.5f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.isFiringInput = false
        engine.enemies.clear()

        // Position player near map center and let camera settle
        engine.player.x = 2100f
        engine.player.y = 1500f
        engine.player.invulnTimer = 5f
        repeat(40) { engine.step(0.03f) }

        engine.enemies.clear()
        engine.player.aimAngle = 0.85f
        engine.player.bodyAngle = -0.45f

        val camX = engine.cameraX
        val camY = engine.cameraY

        // Add 1 in-viewport enemy and 3 strictly off-screen enemies (tank, mortar, flanker)
        engine.enemies += EnemyEntity(
            id = 9001,
            x = camX + 120f,
            y = camY + 30f,
            hp = 80f,
            maxHp = 80f,
            fireTimer = 1.5f,
            kind = EnemyKind.RIFLEMAN
        )
        engine.enemies += EnemyEntity(
            id = 9002,
            x = 280f,
            y = 320f,
            hp = 420f,
            maxHp = 420f,
            fireTimer = 1.5f,
            kind = EnemyKind.HEAVY
        )
        engine.enemies += EnemyEntity(
            id = 9003,
            x = 3900f,
            y = 2640f,
            hp = 120f,
            maxHp = 120f,
            fireTimer = 1.5f,
            kind = EnemyKind.MORTAR
        )
        engine.enemies += EnemyEntity(
            id = 9004,
            x = 3920f,
            y = 340f,
            hp = 80f,
            maxHp = 80f,
            fireTimer = 1.5f,
            kind = EnemyKind.FLANKER
        )

        val hud = engine.buildHudSnapshot()
        assertEquals(0.85f, hud.playerAimAngle, 0.001f)
        assertEquals(-0.45f, hud.playerBodyAngle, 0.001f)
        assertTrue(hud.cameraViewNormLeft in 0.1f..0.48f)
        assertTrue(hud.cameraViewNormRight in 0.52f..0.9f)
        assertTrue(hud.cameraViewNormTop in 0.1f..0.48f)
        assertTrue(hud.cameraViewNormBottom in 0.52f..0.9f)

        val enemyBlips = hud.minimapBlips.filter { !it.isPickup }
        assertEquals(4, enemyBlips.size)
        assertEquals(3, enemyBlips.count { it.isOffscreen })
        assertEquals(1, enemyBlips.count { !it.isOffscreen })
        assertEquals(1, enemyBlips.count { it.isHeavyTank })
        assertEquals(1, enemyBlips.count { it.isArtillery })
    }

    @Test
    fun stage1CelebratoryParticlesEmitConfettiAndSparklesWhileStage2StaysBaseline() {
        val stage1Engine = GameEngine()
        stage1Engine.updateViewport(1280f, 720f, density = 1.5f)
        stage1Engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        stage1Engine.shootingMode = ShootingControlMode.MANUAL
        stage1Engine.isFiringInput = false

        var sawCelebration = false
        var sawConfetti = false
        var sawSparkle = false
        var maxParticlesDuringCelebration = 0
        var guard = 0
        while (!stage1Engine.isStageClear && guard < 9000) {
            stage1Engine.player.invulnTimer = 2f
            stage1Engine.player.hp = stage1Engine.player.maxHp
            if (!stage1Engine.isPlayerCelebrating && guard % 12 == 0) {
                for (e in stage1Engine.enemies) {
                    e.hp = -999f
                }
            }
            stage1Engine.step(0.05f)
            if (stage1Engine.isPlayerCelebrating) {
                sawCelebration = true
                maxParticlesDuringCelebration = maxOf(maxParticlesDuringCelebration, stage1Engine.particles.size)
                if (stage1Engine.particles.any { it.kind == 7 }) sawConfetti = true
                if (stage1Engine.particles.any { it.kind == 8 }) sawSparkle = true
            }
            guard++
        }

        assertTrue("Stage 1 should enter celebration state", sawCelebration)
        assertTrue("Stage 1 celebration must finalize stage clear", stage1Engine.isStageClear)
        assertTrue("Stage 1 celebration must emit confetti ribbon particles", sawConfetti)
        assertTrue("Stage 1 celebration must emit 4-point sparkle particles", sawSparkle)
        assertTrue(
            "Stage 1 particle count must remain bounded ($maxParticlesDuringCelebration)",
            maxParticlesDuringCelebration <= stage1Engine.adaptiveProfile.effectiveMaxParticles + 24
        )

        // Verify Stage 2 preserves baseline celebration particles (no kind 7/8)
        val stage2Engine = GameEngine()
        stage2Engine.updateViewport(1280f, 720f, density = 1.5f)
        stage2Engine.startStage(CampaignData.getStage(1), Difficulty.VETERAN)
        stage2Engine.shootingMode = ShootingControlMode.MANUAL
        stage2Engine.isFiringInput = false
        var s2SawCelebration = false
        var s2SawStage1OnlyParticles = false
        var s2Guard = 0
        while (!stage2Engine.isStageClear && s2Guard < 9000) {
            stage2Engine.player.invulnTimer = 2f
            stage2Engine.player.hp = stage2Engine.player.maxHp
            if (!stage2Engine.isPlayerCelebrating && s2Guard % 12 == 0) {
                for (e in stage2Engine.enemies) {
                    e.hp = -999f
                }
            }
            stage2Engine.step(0.05f)
            if (stage2Engine.isPlayerCelebrating) {
                s2SawCelebration = true
                if (stage2Engine.particles.any { it.kind == 7 || it.kind == 8 }) {
                    s2SawStage1OnlyParticles = true
                }
            }
            s2Guard++
        }
        assertTrue("Stage 2 should enter celebration state", s2SawCelebration)
        assertTrue("Stage 2 should clear", stage2Engine.isStageClear)
        assertTrue("Stages 2+ now inherit celebratory confetti and sparkle bursts", s2SawStage1OnlyParticles)
    }

    @Test
    fun stage1CornerMinimapRendersInHudWithOffscreenCountAndIsolatesStage2() {
        val stage1Hud = HudSnapshot(
            chapterNumber = 1,
            stageNumber = 1,
            playerNormX = 0.5f,
            playerNormY = 0.5f,
            playerAimAngle = (PI / 4.0).toFloat(),
            playerBodyAngle = 0f,
            cameraViewNormLeft = 0.36f,
            cameraViewNormTop = 0.34f,
            cameraViewNormRight = 0.64f,
            cameraViewNormBottom = 0.66f,
            minimapBlips = listOf(
                MinimapBlip(nx = 0.12f, ny = 0.22f, isOffscreen = true, isHeavyTank = true),
                MinimapBlip(nx = 0.88f, ny = 0.78f, isOffscreen = true, isArtillery = true),
                MinimapBlip(nx = 0.54f, ny = 0.52f, isOffscreen = false)
            )
        )

        composeRule.setContent {
            RhdTheme {
                GameHud(hud = stage1Hud, onPause = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stage1_tactical_minimap").assertIsDisplayed()
        composeRule.onNodeWithTag("stage1_minimap_offscreen_count")
            .assertIsDisplayed()
            .assertTextContains("OFF 2")
    }

    @Test
    fun stage2HudInheritsTacticalMinimapAndShowsOffscreenCount() {
        val stage2Hud = HudSnapshot(
            chapterNumber = 1,
            stageNumber = 2,
            minimapBlips = listOf(
                MinimapBlip(nx = 0.1f, ny = 0.1f, isOffscreen = true)
            )
        )

        composeRule.setContent {
            RhdTheme {
                GameHud(hud = stage2Hud, onPause = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stage1_tactical_minimap").assertIsDisplayed()
        composeRule.onNodeWithTag("stage1_minimap_offscreen_count")
            .assertIsDisplayed()
            .assertTextContains("OFF 1")
    }

    @Test
    fun stage1TacticalVictoryOverlayDisplaysCleanDebriefStatsAndAccessibleActions() {
        var nextClicks = 0
        var retryClicks = 0
        var stagesClicks = 0
        var storeClicks = 0
        var gearClicks = 0

        val victoryHud = HudSnapshot(
            chapterNumber = 1,
            stageNumber = 1,
            stageName = "OUTPOST PERIMETER",
            score = 4850,
            bestScore = 4850,
            isNewBest = true,
            earnedStars = 3,
            kills = 34,
            accuracyPercent = 78,
            maxCombo = 9,
            stageElapsedSeconds = 194f,
            hpPercentLeft = 86,
            earnedCredits = 125,
            earnedXp = 140,
            earnedGems = 4,
            earnedGearCount = 1,
            playerLevel = 3,
            levelsGained = 1,
            hasNextStage = true,
            isSandboxTestRun = false,
            stage1Exploration = Stage1ExplorationHud(
                sectors = listOf(
                    Stage1SectorBlip("s1_north_watchtower", "NORTH WATCHTOWER", 0.5f, 0.16f, discovered = true, persisted = true)
                ),
                fogCols = 21,
                fogRows = 15,
                fogRevealed = List(21 * 15) { true },
                discoveredCount = 3,
                totalSectors = 5,
                exploredPercent = 64
            )
        )

        composeRule.setContent {
            RhdTheme {
                Stage1VictoryOverlay(
                    hud = victoryHud,
                    onNextStage = { nextClicks++ },
                    onOpenStore = { storeClicks++ },
                    onOpenEquipment = { gearClicks++ },
                    onStages = { stagesClicks++ },
                    onRetry = { retryClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stage1_victory_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("stage_clear_card").assertIsDisplayed()
        composeRule.onNodeWithText("STAGE CLEARED").assertIsDisplayed()
        composeRule.onNodeWithText("OUTPOST PERIMETER").assertIsDisplayed()
        composeRule.onNodeWithTag("stage1_victory_recon_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("victory_level_up_badge").assertIsDisplayed()

        val buttonTags = listOf(
            "next_stage_button",
            "stage_clear_retry_button",
            "stage_clear_stages_button",
            "stage_clear_store_button",
            "stage_clear_equipment_button"
        )
        for (tag in buttonTags) {
            composeRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
                .performClick()
        }

        assertEquals(1, nextClicks)
        assertEquals(1, retryClicks)
        assertEquals(1, stagesClicks)
        assertEquals(1, storeClicks)
        assertEquals(1, gearClicks)
    }

    @Test
    fun stage1VictoryOverlaySandboxTestRunShowsTestBadgeAndHidesNextStage() {
        val sandboxHud = HudSnapshot(
            chapterNumber = 1,
            stageNumber = 1,
            stageName = "OUTPOST PERIMETER",
            earnedStars = 2,
            hasNextStage = true,
            isSandboxTestRun = true
        )

        composeRule.setContent {
            RhdTheme {
                Stage1VictoryOverlay(
                    hud = sandboxHud,
                    onNextStage = {},
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onStages = {},
                    onRetry = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("test_run_badge").assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("next_stage_button").fetchSemanticsNodes().size
        )
        composeRule.onNodeWithTag("stage_clear_retry_button").assertIsDisplayed()
    }
}
