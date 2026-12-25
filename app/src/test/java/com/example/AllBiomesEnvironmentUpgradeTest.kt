package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.example.game.BattlefieldTextureCache
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.MapBuilder
import com.example.game.StageMapTheme
import com.example.game.StageSpec
import com.example.game.StageVisualConfig
import com.example.game.StageVisualDefaults
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.Stage1DesertEnvironmentRenderer
import com.example.ui.StageVisualPipelineRegistry
import com.example.ui.UniversalBiomeEnvironmentRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AllBiomesEnvironmentUpgradeTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun all150StagesResolveToUpgradedEnvironmentRenderer() {
        for (i in 0 until CampaignData.TOTAL_STAGES) {
            val stage = CampaignData.getStage(i)
            val renderer = StageVisualPipelineRegistry.rendererFor(stage)
            assertNotNull("Stage $i must resolve to a valid environment renderer", renderer)
            if (i == 0) {
                assertSame("Stage 1 must use Stage1DesertEnvironmentRenderer", Stage1DesertEnvironmentRenderer, renderer)
            } else {
                assertSame("Stage ${i + 1} must use UniversalBiomeEnvironmentRenderer", UniversalBiomeEnvironmentRenderer, renderer)
            }
            assertTrue("Stage $i must report hasCustomRenderer = true", StageVisualPipelineRegistry.hasCustomRenderer(stage))
        }
    }

    @Test
    fun all10BiomeThemesResolveProperlyAndRenderWithoutErrors() {
        val textures = BattlefieldTextureCache.getOrLoad(context)
        val engine = GameEngine().apply { updateViewport(1280f, 720f, 2.0f) }
        val bmp = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val distinctColors = mutableSetOf<Int>()

        for (ch in 1..10) {
            val stageIdx = (ch - 1) * 15 + (if (ch == 1) 1 else 0)
            val stage = CampaignData.getStage(stageIdx)
            engine.startStage(stage, Difficulty.VETERAN)

            val renderer = StageVisualPipelineRegistry.rendererFor(stage)
            assertNotNull(renderer)
            assertSame(UniversalBiomeEnvironmentRenderer, renderer)

            BattlefieldNativeRenderer.renderVerificationFrame(canvas, 640, 360, engine, textures, GraphicsPreset.HIGH)
            val sample = bmp.getPixel(120, 120)
            assertTrue("Rendered pixel must be opaque for chapter $ch (${stage.mapTheme})", sample != 0)
            distinctColors.add(sample and 0x00FFFFFF)
        }
        assertTrue("Expected distinct color palettes across 10 biomes", distinctColors.size >= 6)
        bmp.recycle()
    }

    @Test
    fun originalMapLayoutsAndCollisionsRemainIntact() {
        for (ch in 1..10) {
            val stageIdx = (ch - 1) * 15
            val stage = CampaignData.getStage(stageIdx)
            val baseline = MapBuilder.buildMap(stage)

            val engine = GameEngine()
            engine.startStage(stage, Difficulty.VETERAN)

            assertEquals("Obstacle count must match for ch=$ch", baseline.obstacles.size, engine.obstacles.size)
            assertEquals("Concrete pad count must match for ch=$ch", baseline.pads.size, engine.concretePads.size)
            assertEquals("Floor zone count must match for ch=$ch", baseline.floorZones.size, engine.mapFloorZones.size)
            assertEquals("Lane count must match for ch=$ch", baseline.lanes.size, engine.mapLanes.size)
            assertEquals("Landmark count must match for ch=$ch", baseline.landmarks.size, engine.mapLandmarks.size)
            assertEquals("World width must match for ch=$ch", MapBuilder.WORLD_WIDTH, engine.worldWidth, 0.01f)
            assertEquals("World height must match for ch=$ch", MapBuilder.WORLD_HEIGHT, engine.worldHeight, 0.01f)
        }
    }

    @Test
    fun differentLayoutsWithinSameChapterPreserved() {
        // In Chapter 2 (Alien Jungle), stages 15, 16, and 20 have different map topologies
        val stage15 = CampaignData.getStage(15)
        val stage16 = CampaignData.getStage(16)
        val stage20 = CampaignData.getStage(20)

        val map15 = MapBuilder.buildMap(stage15)
        val map16 = MapBuilder.buildMap(stage16)
        val map20 = MapBuilder.buildMap(stage20)

        // Verifying they are distinct topological maps
        assertTrue("Stage 15 vs 16 must have distinct layouts or objectives",
            map15.obstacles.size != map16.obstacles.size || map15.floorZones.size != map16.floorZones.size || stage15.totalEnemies != stage16.totalEnemies
        )
        assertTrue("Stage 15 vs 20 must have distinct layouts or objectives",
            map15.obstacles.size != map20.obstacles.size || map15.floorZones.size != map20.floorZones.size || stage15.totalEnemies != stage20.totalEnemies
        )
    }

    @Test
    fun graphicsPresetsScalingLowMediumHighUltra() {
        val textures = BattlefieldTextureCache.getOrLoad(context)
        val engine = GameEngine().apply { updateViewport(1280f, 720f, 2.0f) }
        engine.startStage(CampaignData.getStage(15), Difficulty.VETERAN) // Chapter 2 Alien Jungle
        val bmp = Bitmap.createBitmap(400, 225, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        for (preset in GraphicsPreset.entries) {
            BattlefieldNativeRenderer.renderVerificationFrame(canvas, 400, 225, engine, textures, preset)
            assertTrue("Frame must render without crashing at preset $preset", bmp.getPixel(100, 100) != 0)
        }
        bmp.recycle()
    }

    @Test
    fun futureStageInheritance() {
        val futureStage = CampaignData.getStage(10).copy(
            globalIndex = 999,
            chapterNumber = 99,
            stageNumber = 5,
            mapTheme = StageMapTheme.ALIEN_DOMINION
        )
        val config = StageVisualDefaults.resolve(futureStage)
        assertEquals(StageVisualDefaults.DEFAULT, config)

        val renderer = StageVisualPipelineRegistry.rendererFor(futureStage)
        assertNotNull(renderer)
        assertSame("Future stage must automatically inherit UniversalBiomeEnvironmentRenderer", UniversalBiomeEnvironmentRenderer, renderer)
    }

    @Test
    fun captureGameplayScreenshotsForEveryBiome() {
        val textures = BattlefieldTextureCache.getOrLoad(context)
        val engine = GameEngine().apply { updateViewport(1280f, 720f, 2.0f) }
        val outDir = File("build/reports/screenshots").apply { mkdirs() }

        val chapterFiles = listOf(
            "biome_01_desert_military.png",
            "biome_02_alien_jungle.png",
            "biome_03_industrial_complex.png",
            "biome_04_arctic_research.png",
            "biome_05_ruined_city.png",
            "biome_06_secret_laboratory.png",
            "biome_07_desert_frontier.png",
            "biome_08_mountain_fortress.png",
            "biome_09_alien_dominion.png",
            "biome_10_alien_mothership.png"
        )

        for (ch in 1..10) {
            val stageIdx = (ch - 1) * 15 + (if (ch == 1) 0 else 2) // Stage 1 for Chapter 1, Stage 3 for others
            val stage = CampaignData.getStage(stageIdx)
            engine.startStage(stage, Difficulty.VETERAN)

            val bmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            BattlefieldNativeRenderer.renderVerificationFrame(canvas, 1280, 720, engine, textures, GraphicsPreset.ULTRA)

            val file = File(outDir, chapterFiles[ch - 1])
            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            assertTrue("Screenshot ${file.name} must exist and have content", file.exists() && file.length() > 10_000L)
            bmp.recycle()
        }
    }
}
