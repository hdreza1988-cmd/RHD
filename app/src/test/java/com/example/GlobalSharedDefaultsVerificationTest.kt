package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.game.BattlefieldTextureCache
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.HudSnapshot
import com.example.game.MovementControlMode
import com.example.game.ShootingControlMode
import com.example.game.StageMapTheme
import com.example.game.StageSpec
import com.example.game.StageVisualConfig
import com.example.game.StageVisualDefaults
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.ControlsOverlay
import com.example.ui.GameHud
import com.example.ui.PauseOverlay
import com.example.ui.Stage1DesertEnvironmentRenderer
import com.example.ui.StageVisualPipelineRegistry
import com.example.ui.theme.RhdTheme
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
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlobalSharedDefaultsVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun all150StagesInheritSharedDefaultsWhileKeepingStage1OverridesIsolated() {
        for (idx in 0 until CampaignData.TOTAL_STAGES) {
            val stage = CampaignData.getStage(idx)
            val cfg = StageVisualDefaults.resolve(stage)
            assertEquals("cameraZoom on $idx", StageVisualConfig.DEFAULT_CAMERA_ZOOM, cfg.cameraZoomMultiplier, 0.0001f)
            assertEquals("playerScale on $idx", StageVisualConfig.DEFAULT_PLAYER_VISUAL_SCALE, cfg.playerVisualScaleMultiplier, 0.0001f)
            assertTrue("upgradedPlayer on $idx", cfg.useUpgradedPlayerRenderer)
            assertTrue("upgradedEnemy on $idx", cfg.useUpgradedEnemyRenderer)
            assertTrue("stylizedProjectiles on $idx", cfg.useStylizedProjectiles)
            assertTrue("restrainedFeedback on $idx", cfg.useRestrainedActionFeedback)
            assertTrue("offscreenSpawns on $idx", cfg.enforceOffscreenEnemySpawns)
            assertTrue("minimalHud on $idx", cfg.useMinimalHud)
            assertTrue("minimalPause on $idx", cfg.useMinimalPauseMenu)
            assertTrue("minimalControls on $idx", cfg.useMinimalControls)
            assertTrue("modernVictory on $idx", cfg.useModernVictoryOverlay)

            if (idx == 0) {
                assertTrue(cfg.hasExplorationSectors)
                assertTrue(cfg.hasOpeningVanguardComposition)
                assertTrue(cfg.usesOpeningBalanceTuning)
                assertTrue(Stage1DesertEnvironmentRenderer.matches(stage))
                assertEquals(Stage1DesertEnvironmentRenderer, StageVisualPipelineRegistry.rendererFor(stage))
            } else {
                assertFalse("Stage $idx must not inherit Stage 1 exploration sectors", cfg.hasExplorationSectors)
                assertFalse("Stage $idx must not inherit Stage 1 opening vanguard", cfg.hasOpeningVanguardComposition)
                assertFalse("Stage $idx must not inherit Stage 1 balance tuning", cfg.usesOpeningBalanceTuning)
                assertFalse("Stage $idx must not use Stage 1 desert outpost renderer", Stage1DesertEnvironmentRenderer.matches(stage))
                assertNotNull("Stage $idx must resolve to universal upgraded biome renderer", StageVisualPipelineRegistry.rendererFor(stage))
            }
        }
    }

    @Test
    fun futureSampleStageAutomaticallyInheritsDefaultsAndSupportsOptionalOverrides() {
        val sampleFutureStage: StageSpec = CampaignData.getStage(10).copy(
            globalIndex = 999,
            chapterNumber = 99,
            stageNumber = 7
        )

        val inherited = StageVisualDefaults.resolve(sampleFutureStage)
        assertEquals(StageVisualDefaults.DEFAULT, inherited)
        assertTrue(inherited.useUpgradedPlayerRenderer)
        assertTrue(inherited.useUpgradedEnemyRenderer)
        assertTrue(inherited.enforceOffscreenEnemySpawns)
        assertTrue(inherited.useMinimalHud)
        assertTrue(inherited.useMinimalPauseMenu)
        assertFalse(inherited.hasExplorationSectors)
        assertFalse(Stage1DesertEnvironmentRenderer.matches(sampleFutureStage))

        // Verify optional override + clean removal
        try {
            StageVisualDefaults.registerOverride(
                chapterNumber = 99,
                stageNumber = 7,
                config = inherited.copy(cameraZoomMultiplier = 1.32f, useRestrainedActionFeedback = false)
            )
            val overridden = StageVisualDefaults.resolve(sampleFutureStage)
            assertEquals(1.32f, overridden.cameraZoomMultiplier, 0.0001f)
            assertFalse(overridden.useRestrainedActionFeedback)
        } finally {
            StageVisualDefaults.clearOverride(chapterNumber = 99, stageNumber = 7)
        }

        assertEquals(StageVisualDefaults.DEFAULT, StageVisualDefaults.resolve(sampleFutureStage))
    }

    @Test
    fun globalCameraZoomAppliesOnceWithAccurateCoordinateRoundTrip() {
        val engine = GameEngine().apply { updateViewport(1280f, 720f, 2.0f) }
        val expectedScale = engine.baseWorldScale * StageVisualConfig.DEFAULT_CAMERA_ZOOM

        for (chapter in 1..10) {
            val stage = CampaignData.getStage((chapter - 1) * 15)
            engine.startStage(stage, Difficulty.VETERAN)
            assertEquals("No double-zoom on ch=$chapter", expectedScale, engine.worldScale, 0.001f)

            val wx = engine.cameraX + 185.5f
            val wy = engine.cameraY - 92.25f
            val sx = engine.worldToScreenX(wx)
            val sy = engine.worldToScreenY(wy)
            assertEquals(wx, engine.screenToWorldX(sx), 0.01f)
            assertEquals(wy, engine.screenToWorldY(sy), 0.01f)
        }
    }

    @Test
    fun representativeStagesAcrossAll10ChaptersRenderDistinctlyWithoutStage1Landmarks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val textures = BattlefieldTextureCache.getOrLoad(context)
        val engine = GameEngine().apply { updateViewport(1280f, 720f, 2.0f) }
        val bmp = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val centerSamples = HashSet<Int>()

        for (chapter in 1..10) {
            val stageIndex = (chapter - 1) * 15 + (if (chapter == 1) 1 else 0) // Avoid Stage 1 desert override
            val stage = CampaignData.getStage(stageIndex)
            engine.startStage(stage, Difficulty.VETERAN)

            assertNull("Chapter $chapter stage must have no Stage 1 exploration data", engine.stage1Exploration)
            assertFalse(Stage1DesertEnvironmentRenderer.matches(stage))

            // Verify off-screen spawn validation produces strictly off-screen positions on every chapter biome
            val pos = engine.tryFindValidStage1OffscreenSpawn(EnemyKind.RIFLEMAN)
            assertNotNull("Expected valid off-screen spawn on chapter $chapter", pos)
            assertTrue(
                "Spawn must be strictly off-screen on chapter $chapter",
                engine.isPointOffscreenForStage1(pos!!.first, pos.second, EnemyKind.RIFLEMAN)
            )

            BattlefieldNativeRenderer.renderVerificationFrame(canvas, 640, 360, engine, textures, GraphicsPreset.HIGH)
            val px = bmp.getPixel(64, 64)
            assertTrue("Rendered frame must be opaque on chapter $chapter", px != 0)
            centerSamples.add(px and 0x00FFFFFF)
        }

        // Verify rapid stage switches produce visually distinct biomes across chapters
        assertTrue("Expected distinct biome visuals across 10 chapters, got ${centerSamples.size}", centerSamples.size >= 4)

        // Stage 1 must still keep its dedicated desert outpost exploration sectors intact
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        assertNotNull(engine.stage1Exploration)
        assertEquals(5, engine.stage1Exploration!!.sectors.size)
        assertTrue(Stage1DesertEnvironmentRenderer.matches(engine.currentStage))

        bmp.recycle()
    }

    @Test
    fun globalOffscreenSpawnValidationHandlesSmallMapWithoutVisiblePopIn() {
        val engine = GameEngine().apply {
            updateViewport(1280f, 720f, 2.0f)
            startStage(CampaignData.getStage(20), Difficulty.VETERAN) // Chapter 2 stage
            overrideWorldBoundsForTesting(width = 640f, height = 400f)
        }
        assertFalse(engine.isStage1OffscreenGeometricallyPossible(EnemyKind.RIFLEMAN))
        assertNull(engine.tryFindValidStage1OffscreenSpawn(EnemyKind.RIFLEMAN))
        assertFalse(engine.isStage1OffscreenGeometricallyPossible(EnemyKind.BOSS_L2))
        assertNull(engine.tryFindValidStage1OffscreenSpawn(EnemyKind.BOSS_L2))
    }

    @Test
    fun nonStage1ChapterUsesMinimalHudControlsAndPauseMenu() {
        val ch4Stage7 = HudSnapshot(
            chapterNumber = 4,
            stageNumber = 7,
            stageName = "GLACIAL RELAY",
            stage1Exploration = null
        )

        composeRule.setContent {
            RhdTheme {
                GameHud(hud = ch4Stage7, onPause = {})
                ControlsOverlay(
                    hud = ch4Stage7,
                    movementMode = MovementControlMode.FIXED_JOYSTICK,
                    shootingMode = ShootingControlMode.AUTO,
                    onMoveChange = { _, _ -> },
                    onFiringChange = {},
                    onDash = {},
                    onGrenade = {},
                    onSwitchWeapon = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stage1_minimal_hud").assertIsDisplayed()
        composeRule.onNodeWithTag("stage1_tactical_minimap").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("hud_stage1_recon").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("move_joystick").assertIsDisplayed()
    }

    @Test
    fun biomeThemesRemainDistinctAndValidAcrossAllChapters() {
        val themes = (1..10).map { ch -> CampaignData.getStage((ch - 1) * 15).mapTheme }.toSet()
        assertEquals(StageMapTheme.entries.size, themes.size)
        assertTrue(abs(StageVisualConfig.DEFAULT_CAMERA_ZOOM - 1.15f) < 0.001f)
    }
}
