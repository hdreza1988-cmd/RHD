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
import com.example.game.Stage1DesertSceneLayout
import com.example.game.Stage1EnvironmentTextures
import com.example.game.StageMapTheme
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.Stage1DesertEnvironmentRenderer
import com.example.ui.StageVisualPipelineRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Stage1VisualIsolationTest {

    @Test
    fun `custom environment renderer applies strictly to Chapter 1 Stage 1 and never Stages 2 to 150`() {
        val stage1 = CampaignData.getStage(0)
        assertEquals(1, stage1.chapterNumber)
        assertEquals(1, stage1.stageNumber)
        assertEquals(StageMapTheme.DESERT_MILITARY, stage1.mapTheme)

        assertSame(Stage1DesertEnvironmentRenderer, StageVisualPipelineRegistry.rendererFor(stage1))
        assertTrue(StageVisualPipelineRegistry.hasCustomRenderer(stage1))

        for (index in 1 until CampaignData.TOTAL_STAGES) {
            val otherStage = CampaignData.getStage(index)
            assertNull(
                "Stage ${otherStage.chapterNumber}-${otherStage.stageNumber} (globalIndex=$index, theme=${otherStage.mapTheme}) must keep default renderer",
                StageVisualPipelineRegistry.rendererFor(otherStage)
            )
            assertFalse(StageVisualPipelineRegistry.hasCustomRenderer(otherStage))
        }
    }

    @Test
    fun `Stage 1 upgraded desert textures, organic patches, and preset scaling preserve collisions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context)
        assertNotNull(s1Tex.sandRipplePaint.shader)
        assertNotNull(s1Tex.sandAntiTilePaint.shader)
        assertNotNull(s1Tex.sandLightWindPaint.shader)
        assertNotNull(s1Tex.compactedDirtPaint.shader)
        assertNotNull(s1Tex.dirtAntiTilePaint.shader)
        assertNotNull(s1Tex.sandstoneFlagstonePaint.shader)
        assertNotNull(s1Tex.stoneWarmConcretePaint.shader)

        val engine = GameEngine()
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val baselineMap = MapBuilder.buildMap(CampaignData.getStage(0))
        assertEquals(baselineMap.obstacles.size, engine.obstacles.size)
        for (i in baselineMap.obstacles.indices) {
            val base = baselineMap.obstacles[i]
            val live = engine.obstacles[i]
            assertEquals(base.id, live.id)
            assertEquals(base.x, live.x, 0.001f)
            assertEquals(base.y, live.y, 0.001f)
            assertEquals(base.w, live.w, 0.001f)
            assertEquals(base.h, live.h, 0.001f)
            assertEquals(base.kind, live.kind)
            assertEquals(base.role, live.role)
            assertEquals(base.destructible, live.destructible)
        }
        assertEquals(baselineMap.lanes, engine.mapLanes)
        assertEquals(baselineMap.pads, engine.concretePads)

        val layout = Stage1DesertSceneLayout.buildFreshForVerification(engine)
        assertTrue("Expected organic spline terrain patches", layout.organicPatches.size >= 16)
        assertTrue("Expected distinct sector washes", layout.sectorWashes.size == 5)
        assertTrue("Expected wind-blown sand drifts", layout.sandDrifts.size >= 30)
        assertTrue("Expected wind wave bands", layout.windWaveBands.size >= 24)
        assertTrue("Expected eroded road shoulder segments", layout.roadEdgeWear.size >= 24)
        assertTrue("Expected desert props/flora/rocks", layout.decorItems.size >= 100)
        assertTrue("Expected sector storytelling props", layout.storyProps.size >= 12)
        assertTrue("Expected directional road markings", layout.roadMarkings.size >= 4)
        assertTrue("Expected heat shimmer zones", layout.heatShimmerZones.size >= 4)
        assertTrue("Expected soft cloud shadows", layout.cloudShadows.size >= 4)

        // Ensure decorative rocks/flora & storytelling props stay clear of player spawn, obstacles, and barbed wire
        for (item in layout.decorItems) {
            assertTrue(
                "Decor item must clear player spawn",
                hypot(item.x - engine.activeMap.playerSpawnX, item.y - engine.activeMap.playerSpawnY) >= 200f
            )
            for (o in engine.obstacles) {
                val cx = item.x.coerceIn(o.x, o.x + o.w)
                val cy = item.y.coerceIn(o.y, o.y + o.h)
                assertTrue(
                    "Decor item must not overlap obstacle bounds",
                    hypot(item.x - cx, item.y - cy) >= 35f
                )
            }
            for (wire in engine.barbedWireStrips) {
                val wx = item.x.coerceIn(wire.x, wire.x + wire.w)
                assertTrue(
                    "Decor item must not overlap barbed wire fence",
                    hypot(item.x - wx, item.y - wire.y) >= 40f
                )
            }
        }
        for (sp in layout.storyProps) {
            assertTrue(
                "Story prop must clear player spawn",
                hypot(sp.x - engine.activeMap.playerSpawnX, sp.y - engine.activeMap.playerSpawnY) >= 180f
            )
            for (o in engine.obstacles) {
                val cx = sp.x.coerceIn(o.x, o.x + o.w)
                val cy = sp.y.coerceIn(o.y, o.y + o.h)
                assertTrue(
                    "Story prop must not overlap obstacle bounds",
                    hypot(sp.x - cx, sp.y - cy) >= 36f
                )
            }
            for (item in layout.decorItems) {
                assertTrue(
                    "Story prop must not overlap decorative item",
                    hypot(sp.x - item.x, sp.y - item.y) >= item.radius + 32f
                )
            }
        }

        // Verify decorative detail density & wind-driven dust particles scale cleanly across GraphicsPreset
        val lowDecor = layout.decorItems.count { it.minPreset == GraphicsPreset.LOW }
        val medDecor = layout.decorItems.count { it.minPreset.ordinal <= GraphicsPreset.MEDIUM.ordinal }
        val ultraDecor = layout.decorItems.size
        assertTrue("MEDIUM must render more Stage 1 detail than LOW ($medDecor vs $lowDecor)", medDecor > lowDecor)
        assertTrue("ULTRA must render more Stage 1 detail than MEDIUM ($ultraDecor vs $medDecor)", ultraDecor > medDecor)

        assertEquals(44, layout.windDustParticles.size)
        val fullLow = com.example.game.AdaptivePerformanceProfile.forPresetAndTier(GraphicsPreset.LOW, true, 0)
        val fullMed = com.example.game.AdaptivePerformanceProfile.forPresetAndTier(GraphicsPreset.MEDIUM, true, 0)
        val fullHigh = com.example.game.AdaptivePerformanceProfile.forPresetAndTier(GraphicsPreset.HIGH, true, 0)
        val fullUltra = com.example.game.AdaptivePerformanceProfile.forPresetAndTier(GraphicsPreset.ULTRA, true, 0)
        assertEquals(0, Stage1DesertEnvironmentRenderer.windDustParticleCount(GraphicsPreset.LOW, fullLow))
        assertEquals(0, Stage1DesertEnvironmentRenderer.windDustWispCount(GraphicsPreset.LOW, fullLow))
        assertEquals(14, Stage1DesertEnvironmentRenderer.windDustParticleCount(GraphicsPreset.MEDIUM, fullMed))
        assertEquals(5, Stage1DesertEnvironmentRenderer.windDustWispCount(GraphicsPreset.MEDIUM, fullMed))
        assertEquals(28, Stage1DesertEnvironmentRenderer.windDustParticleCount(GraphicsPreset.HIGH, fullHigh))
        assertEquals(9, Stage1DesertEnvironmentRenderer.windDustWispCount(GraphicsPreset.HIGH, fullHigh))
        assertEquals(44, Stage1DesertEnvironmentRenderer.windDustParticleCount(GraphicsPreset.ULTRA, fullUltra))
        assertEquals(12, Stage1DesertEnvironmentRenderer.windDustWispCount(GraphicsPreset.ULTRA, fullUltra))

        val trimmedHigh = com.example.game.AdaptivePerformanceProfile.forPresetAndTier(GraphicsPreset.HIGH, true, 1)
        val heavyTrimUltra = com.example.game.AdaptivePerformanceProfile.forPresetAndTier(GraphicsPreset.ULTRA, true, 3)
        assertTrue(
            Stage1DesertEnvironmentRenderer.windDustParticleCount(GraphicsPreset.HIGH, trimmedHigh) < 28
        )
        assertEquals(0, Stage1DesertEnvironmentRenderer.windDustParticleCount(GraphicsPreset.ULTRA, heavyTrimUltra))
    }

    @Test
    fun `Stage 1 exploration Recon Beacons and fog reveal remain intact`() {
        val engine = GameEngine()
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val exploration = engine.stage1Exploration
        assertNotNull(exploration)
        assertEquals(5, exploration!!.sectors.size)
        val initialRevealed = exploration.fogGrid.revealedCount
        val target = exploration.sectors.first()
        exploration.fogGrid.revealAround(target.x, target.y)
        assertTrue(exploration.fogGrid.revealedCount > initialRevealed)
    }

    @Test
    fun `Stage 1 and Stage 2 DESERT_MILITARY render distinctly in 2D Canvas across all 4 presets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val textures = BattlefieldTextureCache.getOrLoad(context)

        val eng1 = GameEngine().apply {
            updateViewport(1280f, 720f, 2.0f)
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        }
        val eng2 = GameEngine().apply {
            updateViewport(1280f, 720f, 2.0f)
            startStage(CampaignData.getStage(1), Difficulty.VETERAN)
        }

        // Confirm Stage 1 uses 1.15f configurable zoom while Stages 2..150 retain baseline scale
        assertEquals(1.04f * GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM, eng1.worldScale, 0.001f)
        assertEquals(1.04f, eng2.worldScale, 0.001f)
        val probeEngine = GameEngine().apply { updateViewport(1280f, 720f, 2.0f) }
        probeEngine.stage1CameraZoomMultiplier = 1.25f
        for (idx in 1 until CampaignData.TOTAL_STAGES) {
            probeEngine.startStage(CampaignData.getStage(idx), Difficulty.VETERAN)
            assertEquals("Stage index=$idx must ignore Stage 1 zoom multiplier", 1.04f, probeEngine.worldScale, 0.001f)
        }
        probeEngine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        assertEquals(1.04f * 1.25f, probeEngine.worldScale, 0.001f)

        val bmp1 = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val bmp2 = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val bmpBeforeZoom = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val c1 = Canvas(bmp1)
        val c2 = Canvas(bmp2)
        val cBefore = Canvas(bmpBeforeZoom)

        // Render Stage 1 before (1.0f) vs after (1.15f) comparison at 1280x720
        eng1.stage1CameraZoomMultiplier = 1.0f
        BattlefieldNativeRenderer.renderVerificationFrame(cBefore, 1280, 720, eng1, textures, GraphicsPreset.HIGH)
        eng1.stage1CameraZoomMultiplier = GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM
        BattlefieldNativeRenderer.renderVerificationFrame(c1, 1280, 720, eng1, textures, GraphicsPreset.HIGH)
        BattlefieldNativeRenderer.renderVerificationFrame(c2, 1280, 720, eng2, textures, GraphicsPreset.HIGH)

        var diffSamples = 0
        for (y in 40 until 680 step 24) {
            for (x in 40 until 1240 step 24) {
                val p1 = bmp1.getPixel(x, y)
                val p2 = bmp2.getPixel(x, y)
                val delta = abs(((p1 shr 16) and 0xFF) - ((p2 shr 16) and 0xFF)) +
                    abs(((p1 shr 8) and 0xFF) - ((p2 shr 8) and 0xFF)) +
                    abs((p1 and 0xFF) - (p2 and 0xFF))
                if (delta > 16) diffSamples++
            }
        }
        assertTrue(
            "Stage 1 upgraded desert should visibly differ from untouched Stage 2 desert (diffSamples=$diffSamples)",
            diffSamples > 150
        )

        var zoomDiffSamples = 0
        for (y in 40 until 680 step 24) {
            for (x in 40 until 1240 step 24) {
                val pBefore = bmpBeforeZoom.getPixel(x, y)
                val pAfter = bmp1.getPixel(x, y)
                val delta = abs(((pBefore shr 16) and 0xFF) - ((pAfter shr 16) and 0xFF)) +
                    abs(((pBefore shr 8) and 0xFF) - ((pAfter shr 8) and 0xFF)) +
                    abs((pBefore and 0xFF) - (pAfter and 0xFF))
                if (delta > 16) zoomDiffSamples++
            }
        }
        assertTrue(
            "Stage 1 1.15f zoom must noticeably rescale world viewport vs 1.0f (zoomDiffSamples=$zoomDiffSamples)",
            zoomDiffSamples > 200
        )

        val previewDir = java.io.File("build/reports/stage1_preview").apply { mkdirs() }
        java.io.File(previewDir, "stage1_before_zoom_1_00.png").outputStream().use {
            bmpBeforeZoom.compress(Bitmap.CompressFormat.PNG, 95, it)
        }
        java.io.File(previewDir, "stage1_after_zoom_1_15.png").outputStream().use {
            bmp1.compress(Bitmap.CompressFormat.PNG, 95, it)
        }
        for (preset in GraphicsPreset.entries) {
            eng1.applyGraphicsPreset(preset)
            BattlefieldNativeRenderer.renderVerificationFrame(c1, 1280, 720, eng1, textures, preset)
            assertTrue(bmp1.getPixel(640, 360) != 0)
            java.io.File(previewDir, "stage1_${preset.name.lowercase()}.png").outputStream().use {
                bmp1.compress(Bitmap.CompressFormat.PNG, 95, it)
            }
        }
        eng1.applyGraphicsPreset(GraphicsPreset.HIGH)

        val sectors = eng1.stage1Exploration!!.sectors
        val fileMap = mapOf(
            "s1_nw_oasis" to "stage1_oasis_beacon.png",
            "s1_east_depot" to "stage1_east_depot.png",
            "s1_west_convoy" to "stage1_west_convoy.png",
            "s1_north_watchtower" to "stage1_north_watchtower.png",
            "s1_south_relay" to "stage1_south_relay.png"
        )
        for (sector in sectors) {
            val fname = fileMap[sector.spec.id] ?: continue
            eng1.stage1Exploration!!.fogGrid.revealAround(sector.x, sector.y)
            BattlefieldNativeRenderer.renderVerificationFrame(
                c1, 1280, 720, eng1, textures, GraphicsPreset.HIGH,
                overrideCamX = sector.x, overrideCamY = sector.y
            )
            java.io.File(previewDir, fname).outputStream().use {
                bmp1.compress(Bitmap.CompressFormat.PNG, 95, it)
            }
        }

        bmpBeforeZoom.recycle()
        bmp1.recycle()
        bmp2.recycle()
    }
}
