package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.game.BattlefieldTextureCache
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.SandboxWorldConfig
import com.example.game.SandboxWorldData
import com.example.game.SandboxZoneId
import com.example.ui.SandboxStageRenderer
import com.example.ui.Stage1GameHud
import com.example.ui.Stage1TacticalMinimap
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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class ExpandedSandboxWorldTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `expanded sandbox world defaults to 8400x5400 (9x area) and supports configurable dimensions`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        assertEquals(8400f, engine.worldWidth, 0.01f)
        assertEquals(5400f, engine.worldHeight, 0.01f)
        assertEquals(4200f, engine.activeMap.playerSpawnX, 0.01f)
        assertEquals(2700f, engine.activeMap.playerSpawnY, 0.01f)
        assertEquals(1.38f, engine.stageCameraZoomMultiplier(), 0.001f)
        assertEquals(9f, (engine.worldWidth * engine.worldHeight) / (2800f * 1800f), 0.001f)
        assertEquals(1, CampaignData.TOTAL_STAGES)
        assertEquals(1, CampaignData.CHAPTER_COUNT)
        assertTrue(engine.obstacles.isEmpty())
        assertEquals(0, engine.enemies.size)
        assertNull(engine.stage1Exploration)
        assertNotNull(engine.sandboxExploration)

        // Verify world size remains configurable without changing stage count
        engine.configureSandboxWorldSize(6400f, 4000f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        assertEquals(6400f, engine.worldWidth, 0.01f)
        assertEquals(4000f, engine.worldHeight, 0.01f)
        assertEquals(3200f, engine.activeMap.playerSpawnX, 0.01f)
        assertEquals(2000f, engine.activeMap.playerSpawnY, 0.01f)
        val exp = engine.sandboxExploration!!
        assertEquals(5, exp.totalCount)
        assertTrue(exp.pois.all { it.x in 0f..6400f && it.y in 0f..4000f })
    }

    @Test
    fun `player reaches all four world boundaries with smooth camera clamping and accurate touch transforms`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        val dirs = listOf(
            "EAST" to (1f to 0f),
            "WEST" to (-1f to 0f),
            "NORTH" to (0f to -1f),
            "SOUTH" to (0f to 1f)
        )
        val effScale = engine.worldScale
        val halfW = (1280f * 0.5f) / effScale
        val halfH = (720f * 0.5f) / effScale

        for ((label, dir) in dirs) {
            engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            engine.moveInputX = dir.first
            engine.moveInputY = dir.second
            repeat(900) { engine.step(0.04f) } // 36s simulated run well past edge

            assertTrue("$label player x out of bounds: ${engine.player.x}", engine.player.x in (engine.player.radius + 15.9f)..(engine.worldWidth - engine.player.radius - 15.9f))
            assertTrue("$label player y out of bounds: ${engine.player.y}", engine.player.y in (engine.player.radius + 15.9f)..(engine.worldHeight - engine.player.radius - 15.9f))
            assertTrue("$label camX out of bounds: ${engine.cameraX}", engine.cameraX in (halfW - 0.1f)..(engine.worldWidth - halfW + 0.1f))
            assertTrue("$label camY out of bounds: ${engine.cameraY}", engine.cameraY in (halfH - 0.1f)..(engine.worldHeight - halfH + 0.1f))

            // Touch transform round-trip at corner viewport
            val wx = engine.screenToWorldX(320f)
            val wy = engine.screenToWorldY(510f)
            assertEquals(320f, engine.worldToScreenX(wx), 0.1f)
            assertEquals(510f, engine.worldToScreenY(wy), 0.1f)
        }
    }

    @Test
    fun `all five exploration locations are reachable in any order, track session-only, and measure first discovery time`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val exp = engine.sandboxExploration!!

        // Walk straight north from spawn to measure simulated time to first discovery (SURVEY PLAZA)
        val dt = 0.02f
        var elapsedNorth = 0f
        engine.moveInputX = 0f
        engine.moveInputY = -1f
        while (exp.discoveredCount == 0 && elapsedNorth < 10f) {
            engine.step(dt)
            elapsedNorth += dt
        }
        assertEquals(1, exp.discoveredCount)
        assertTrue("First discovery should be SURVEY PLAZA", exp.isDiscovered("central_plaza"))
        assertTrue("First discovery should occur quickly (<4s), was ${elapsedNorth}s", elapsedNorth in 0.5f..4.0f)
        println("SANDBOX_METRIC first_discovery_north_sec=${"%.2f".format(elapsedNorth)}")

        // Restart resets session-only discovery state cleanly
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val freshExp = engine.sandboxExploration!!
        assertEquals(0, freshExp.discoveredCount)

        // Discover all 5 POIs in custom reverse order (South -> West -> East -> North -> Central)
        val order = listOf(
            SandboxZoneId.SOUTHERN_HIDDEN,
            SandboxZoneId.WESTERN_PASSAGE,
            SandboxZoneId.EASTERN_RUINS,
            SandboxZoneId.NORTHERN_LANDMARK,
            SandboxZoneId.CENTRAL_PLAZA
        )
        var totalWalkTime = 0f
        for ((idx, zone) in order.withIndex()) {
            val target = freshExp.pois.first { it.spec.zone == zone }
            var legTime = 0f
            while (!target.discovered && legTime < 45f) {
                val dx = target.x - engine.player.x
                val dy = target.y - engine.player.y
                val dist = hypot(dx, dy)
                if (dist > 1f) {
                    val ang = atan2(dy, dx)
                    engine.moveInputX = cos(ang)
                    engine.moveInputY = sin(ang)
                }
                engine.step(0.03f)
                legTime += 0.03f
            }
            totalWalkTime += legTime
            assertTrue("Should reach ${target.spec.name}", target.discovered)
            assertEquals(idx + 1, freshExp.discoveredCount)
            assertEquals(target.spec.name, freshExp.activeToastTitle)
            assertFalse("Stage must never auto-complete on discovery", engine.isStageClear)
        }
        println("SANDBOX_METRIC all_5_reverse_order_sec=${"%.2f".format(totalWalkTime)}")
        assertTrue(freshExp.allDiscovered)
        assertEquals(0, engine.enemies.size)
        assertFalse(engine.isStageClear)
        assertFalse(engine.isGameOver)

        // Toast fades out naturally without blocking gameplay
        repeat(150) { engine.step(0.03f) }
        assertNull(freshExp.activeToastTitle)
    }

    @Test
    fun `world layout distributes scenery across chunks with no barren gaps`() {
        val data = SandboxWorldData.build(SandboxWorldConfig())
        assertEquals(7, data.chunkCols)
        assertEquals(6, data.chunkRows)
        assertEquals(42, data.chunks.size)
        assertEquals(5, data.zoneRegions.size)
        assertEquals(4, data.microLandmarks.size)
        assertTrue(data.totalDecorCount > 450)

        var emptyChunks = 0
        var maxDecorInChunk = 0
        for (bucket in data.chunks) {
            if (bucket.isEmpty()) emptyChunks++
            if (bucket.size > maxDecorInChunk) maxDecorInChunk = bucket.size
        }
        val avg = data.totalDecorCount.toFloat() / data.chunks.size
        println(
            "SANDBOX_METRIC total_decor=${data.totalDecorCount} chunks=${data.chunks.size} " +
                "empty_chunks=$emptyChunks avg_per_chunk=${"%.1f".format(avg)} max_per_chunk=$maxDecorInChunk"
        )
        // Almost every chunk should carry natural variation or path/landmark cues
        assertTrue("Too many completely empty chunks: $emptyChunks", emptyChunks <= 6)
    }

    @Test
    fun `renderer performs viewport culling and scales decor density across all graphics presets`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val tex = BattlefieldTextureCache.getOrLoad(context)
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        val bmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val halfW = (1280f * 0.5f) / engine.worldScale
        val halfH = (720f * 0.5f) / engine.worldScale

        val drawnByPreset = mutableMapOf<GraphicsPreset, Int>()
        for (preset in GraphicsPreset.entries) {
            var totalDrawn = 0
            val startNs = System.nanoTime()
            repeat(40) { i ->
                val cx = 4200f + (i % 5 - 2) * 320f
                val cy = 2700f + (i / 5 - 3) * 260f
                canvas.save()
                canvas.translate(640f, 360f)
                canvas.scale(engine.worldScale, engine.worldScale)
                canvas.translate(-cx, -cy)
                SandboxStageRenderer.drawWorldTerrainLayer(
                    c = canvas,
                    context = context,
                    engine = engine,
                    tex = tex,
                    preset = preset,
                    labelPaint = labelPaint,
                    viewL = cx - halfW,
                    viewT = cy - halfH,
                    viewR = cx + halfW,
                    viewB = cy + halfH
                )
                canvas.restore()
                totalDrawn = SandboxStageRenderer.lastDrawnDecorCount
                assertTrue(
                    "Viewport culling must skip off-screen chunks: ${SandboxStageRenderer.lastVisibleChunkCount}/${SandboxStageRenderer.lastTotalChunkCount}",
                    SandboxStageRenderer.lastVisibleChunkCount <= 9
                )
                assertTrue(
                    "Drawn decor ($totalDrawn) must be much smaller than total (${SandboxStageRenderer.lastTotalDecorCount})",
                    totalDrawn < SandboxStageRenderer.lastTotalDecorCount / 2
                )
            }
            val avgMs = (System.nanoTime() - startNs) / 40_000_000.0
            drawnByPreset[preset] = totalDrawn
            println("SANDBOX_METRIC preset=${preset.name} avg_terrain_draw_ms=${"%.3f".format(avgMs)} vis_chunks=${SandboxStageRenderer.lastVisibleChunkCount}/${SandboxStageRenderer.lastTotalChunkCount} drawn_decor=$totalDrawn")
        }
        assertTrue(drawnByPreset[GraphicsPreset.LOW]!! <= drawnByPreset[GraphicsPreset.HIGH]!!)
        assertTrue(drawnByPreset[GraphicsPreset.MEDIUM]!! <= drawnByPreset[GraphicsPreset.ULTRA]!!)
        bmp.recycle()
    }

    @Test
    fun `sandbox hud and minimap render discovery counter and fading toast accurately`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        // Trigger a discovery directly via movement north
        engine.moveInputX = 0f
        engine.moveInputY = -1f
        repeat(100) { engine.step(0.03f) }
        val hud = engine.buildHudSnapshot()
        assertNotNull(hud.sandboxExploration)
        assertEquals(1, hud.sandboxExploration!!.discoveredCount)
        assertNotNull(hud.sandboxExploration!!.toastTitle)

        // Check viewport box proportions accurately match 8400x5400 map
        val vwNorm = hud.cameraViewNormRight - hud.cameraViewNormLeft
        val vhNorm = hud.cameraViewNormBottom - hud.cameraViewNormTop
        assertTrue("Expected compact camera box width <0.20 on 8400w map, got $vwNorm", vwNorm < 0.20f)
        assertTrue("Expected compact camera box height <0.20 on 5400h map, got $vhNorm", vhNorm < 0.20f)

        composeRule.setContent {
            RhdTheme {
                Stage1GameHud(hud = hud, onPause = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hud_sandbox_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("hud_sandbox_discovery_count", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("sandbox_minimap_discovery_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("hud_sandbox_discovery_toast", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("1/5", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("SURVEY PLAZA", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }
}
