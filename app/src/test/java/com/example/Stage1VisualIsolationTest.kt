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
import com.example.ui.UniversalBiomeEnvironmentRenderer
import com.example.ui.StageVisualPipelineRegistry
import com.example.game.Stage1BushVariant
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
    fun `Stage 1 uses dedicated desert outpost renderer while all other stages inherit UniversalBiomeEnvironmentRenderer`() {
        val stage1 = CampaignData.getStage(0)
        assertEquals(1, stage1.chapterNumber)
        assertEquals(1, stage1.stageNumber)
        assertEquals(StageMapTheme.DESERT_MILITARY, stage1.mapTheme)

        assertSame(Stage1DesertEnvironmentRenderer, StageVisualPipelineRegistry.rendererFor(stage1))
        assertTrue(StageVisualPipelineRegistry.hasCustomRenderer(stage1))

        for (index in 1 until CampaignData.TOTAL_STAGES) {
            val otherStage = CampaignData.getStage(index)
            assertNotNull(
                "Stage ${otherStage.chapterNumber}-${otherStage.stageNumber} (globalIndex=$index, theme=${otherStage.mapTheme}) must resolve to upgraded universal environment renderer",
                StageVisualPipelineRegistry.rendererFor(otherStage)
            )
            assertSame(UniversalBiomeEnvironmentRenderer, StageVisualPipelineRegistry.rendererFor(otherStage))
            assertTrue(StageVisualPipelineRegistry.hasCustomRenderer(otherStage))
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

        // Confirm Stage 1 and Stages 2..150 all inherit the shared 1.15f camera zoom baseline (applied once)
        assertEquals(1.04f * GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM, eng1.worldScale, 0.001f)
        assertEquals(1.04f * GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM, eng2.worldScale, 0.001f)
        val probeEngine = GameEngine().apply { updateViewport(1280f, 720f, 2.0f) }
        probeEngine.stage1CameraZoomMultiplier = 1.25f
        for (idx in 0 until CampaignData.TOTAL_STAGES) {
            probeEngine.startStage(CampaignData.getStage(idx), Difficulty.VETERAN)
            assertEquals("Stage index=$idx must apply shared zoom multiplier exactly once", 1.04f * 1.25f, probeEngine.worldScale, 0.001f)
        }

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

    @Test
    fun `Stage 1 small desert bushes layout, variant distribution, clearance, and preset scaling`() {
        val engine = GameEngine()
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val layout = Stage1DesertSceneLayout.buildFreshForVerification(engine)
        val bushes = layout.desertBushes

        assertTrue("Expected >= 110 small desert bushes, found ${bushes.size}", bushes.size >= 110)

        // Ensure all 5 natural desert shrub variants are present
        val variants = bushes.map { it.variant }.toSet()
        assertTrue(variants.contains(Stage1BushVariant.LOW_DRY_BUSH))
        assertTrue(variants.contains(Stage1BushVariant.SMALL_GREEN_SHRUB))
        assertTrue(variants.contains(Stage1BushVariant.DRY_GRASS_CLUSTER))
        assertTrue(variants.contains(Stage1BushVariant.DESERT_SAGE_SHRUB))
        assertTrue(variants.contains(Stage1BushVariant.OASIS_FLORA_SHRUB))

        // Preset tier scaling (Low -> Medium -> High -> Ultra)
        val lowCount = bushes.count { it.minPreset == GraphicsPreset.LOW }
        val medCount = bushes.count { it.minPreset.ordinal <= GraphicsPreset.MEDIUM.ordinal }
        val highCount = bushes.count { it.minPreset.ordinal <= GraphicsPreset.HIGH.ordinal }
        val ultraCount = bushes.size
        assertTrue("MEDIUM must include more bushes than LOW ($medCount vs $lowCount)", medCount > lowCount)
        assertTrue("HIGH must include more bushes than MEDIUM ($highCount vs $medCount)", highCount > medCount)
        assertTrue("ULTRA must include more bushes than HIGH ($ultraCount vs $highCount)", ultraCount > highCount)

        // Bush clearance verification
        for (bush in bushes) {
            assertTrue("Bush radius must be decorative and non-obstructive (radius=${bush.radius})", bush.radius in 9f..20f)
            assertTrue(
                "Bush must clear player spawn",
                hypot(bush.x - engine.activeMap.playerSpawnX, bush.y - engine.activeMap.playerSpawnY) >= 190f
            )
            for (o in engine.obstacles) {
                val cx = bush.x.coerceIn(o.x, o.x + o.w)
                val cy = bush.y.coerceIn(o.y, o.y + o.h)
                assertTrue(
                    "Bush must not overlap obstacle (id=${o.id})",
                    hypot(bush.x - cx, bush.y - cy) >= 36f
                )
            }
            for (wire in engine.barbedWireStrips) {
                val wx = bush.x.coerceIn(wire.x, wire.x + wire.w)
                assertTrue(
                    "Bush must not overlap barbed wire fence",
                    hypot(bush.x - wx, bush.y - wire.y) >= 40f
                )
            }
            for (sec in engine.stage1Exploration!!.sectors) {
                assertTrue(
                    "Bush must not overlap Recon Beacon plaza (sector=${sec.spec.id})",
                    hypot(bush.x - sec.x, bush.y - sec.y) >= 80f
                )
            }
        }

        // Clustered density near Northwest Oasis
        val oasisX = 740f
        val oasisY = 540f
        val oasisBushes = bushes.count { hypot(it.x - oasisX, it.y - oasisY) < 450f }
        assertTrue("Oasis must feature clustered flora ($oasisBushes bushes)", oasisBushes >= 20)

        // Industrial center remains clear
        val industrialBushes = bushes.count { it.x in 1700f..2500f && it.y in 1100f..1900f }
        assertTrue("Industrial center must remain mostly clear for combat clarity", industrialBushes <= 4)
    }

    @Test
    fun `Stage 1 gradual sector proximity discovery and entry notifications`() {
        val engine = GameEngine()
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val exploration = engine.stage1Exploration
        assertNotNull(exploration)
        val oasis = exploration!!.sectors.first { it.spec.id == "s1_nw_oasis" }

        // Far away from oasis (at player spawn): reveal factor must be near 0
        exploration.update(engine.player.x, engine.player.y, 0.1f)
        assertEquals(0f, exploration.sectorRevealFactor("s1_nw_oasis"), 0.05f)

        // Approaching oasis: reveal factor scales smoothly between 0 and 1
        val approachDist = oasis.spec.triggerRadius * 1.8f
        exploration.update(oasis.x + approachDist, oasis.y, 0.1f)
        val midFactor = exploration.sectorRevealFactor("s1_nw_oasis")
        assertTrue("Approach reveal factor must be between 0 and 1, was $midFactor", midFactor in 0.05f..0.95f)

        // Entering oasis triggers discovery event, banner, and locks reveal factor to 1.0f
        val events = exploration.update(oasis.x, oasis.y, 0.1f)
        assertEquals(1f, exploration.sectorRevealFactor("s1_nw_oasis"), 0.001f)
        assertTrue("Oasis should be recorded as discovered", "s1_nw_oasis" in exploration.runDiscoveredIds)
        assertEquals(1, events.size)
        assertEquals("LOCATION DISCOVERED • ${oasis.spec.name}", exploration.discoveryBannerText)
        assertTrue("Banner timer should be active", exploration.discoveryBannerTimer > 0f)

        // Subsequent updates retain full reveal and do not re-trigger banner
        val reEvents = exploration.update(oasis.x + 800f, oasis.y, 0.1f)
        assertEquals(1f, exploration.sectorRevealFactor("s1_nw_oasis"), 0.001f)
        assertTrue("No duplicate discovery events should be emitted", reEvents.isEmpty())
    }
}
