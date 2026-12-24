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
        assertNotNull(s1Tex.compactedDirtPaint.shader)
        assertNotNull(s1Tex.sandstoneFlagstonePaint.shader)

        val engine = GameEngine()
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val baselineMap = MapBuilder.buildMap(CampaignData.getStage(0))
        assertEquals(baselineMap.obstacles.size, engine.obstacles.size)
        assertEquals(baselineMap.lanes, engine.mapLanes)
        assertEquals(baselineMap.pads, engine.concretePads)

        val layout = Stage1DesertSceneLayout.buildFreshForVerification(engine)
        assertTrue("Expected organic spline terrain patches", layout.organicPatches.size >= 16)
        assertTrue("Expected wind-blown sand drifts", layout.sandDrifts.size >= 30)
        assertTrue("Expected desert props/flora/rocks", layout.decorItems.size >= 100)

        // Ensure decorative rocks/flora stay clear of player spawn and obstacles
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
        }

        // Verify decorative detail density scales cleanly across GraphicsPreset
        val lowDecor = layout.decorItems.count { it.minPreset == GraphicsPreset.LOW }
        val medDecor = layout.decorItems.count { it.minPreset.ordinal <= GraphicsPreset.MEDIUM.ordinal }
        val ultraDecor = layout.decorItems.size
        assertTrue("MEDIUM must render more Stage 1 detail than LOW ($medDecor vs $lowDecor)", medDecor > lowDecor)
        assertTrue("ULTRA must render more Stage 1 detail than MEDIUM ($ultraDecor vs $medDecor)", ultraDecor > medDecor)
    }

    @Test
    fun `Stage 1 and Stage 2 DESERT_MILITARY render distinctly in 2D Canvas across presets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val textures = BattlefieldTextureCache.getOrLoad(context)

        val eng1 = GameEngine().apply {
            viewportWidth = 1280f
            viewportHeight = 720f
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        }
        val eng2 = GameEngine().apply {
            viewportWidth = 1280f
            viewportHeight = 720f
            startStage(CampaignData.getStage(1), Difficulty.VETERAN)
        }

        val bmp1 = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val bmp2 = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val c1 = Canvas(bmp1)
        val c2 = Canvas(bmp2)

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

        val previewDir = java.io.File("build/reports/stage1_preview").apply { mkdirs() }
        java.io.File(previewDir, "stage1_center_high.png").outputStream().use {
            bmp1.compress(Bitmap.CompressFormat.PNG, 95, it)
        }
        val nwBeacon = eng1.stage1Exploration!!.sectors.last()
        eng1.stage1Exploration!!.fogGrid.revealAround(nwBeacon.x, nwBeacon.y)
        BattlefieldNativeRenderer.renderVerificationFrame(
            c1, 1280, 720, eng1, textures, GraphicsPreset.HIGH,
            overrideCamX = nwBeacon.x, overrideCamY = nwBeacon.y
        )
        java.io.File(previewDir, "stage1_oasis_beacon.png").outputStream().use {
            bmp1.compress(Bitmap.CompressFormat.PNG, 95, it)
        }

        // Also ensure LOW preset renders cleanly on Stage 1 without errors
        BattlefieldNativeRenderer.renderVerificationFrame(c1, 1280, 720, eng1, textures, GraphicsPreset.LOW)
        val lowCenter = bmp1.getPixel(640, 360)
        assertTrue(lowCenter != 0)

        bmp1.recycle()
        bmp2.recycle()
    }
}
