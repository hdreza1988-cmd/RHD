package com.example

import android.app.Application
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.GameEngine
import com.example.game.GameScreen
import com.example.game.GameViewModel
import com.example.game.GraphicsPreset
import com.example.game.MinimapViewportMath
import com.example.game.SandboxWorldConfig
import com.example.ui.FullWorldMapOverlay
import com.example.ui.Stage1GameHud
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class LocalAndFullMapTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun withSandboxVm(block: (GameViewModel) -> Unit) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val store = androidx.lifecycle.ViewModelStore()
        val vm = GameViewModel(
            application = app,
            repository = null,
            currentUserId = null,
            isLocalSandboxMode = true
        )
        store.put("local_map_test_vm", vm)
        try {
            val deadline = System.currentTimeMillis() + 15_000L
            while (System.currentTimeMillis() < deadline) {
                shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(250))
                if (vm.profileLoaded.value && vm.screen.value == GameScreen.MENU && vm.isPlayUnlocked()) {
                    break
                }
                Thread.sleep(25L)
            }
            assertTrue(
                "Timed out waiting for sandbox VM: profileLoaded=${vm.profileLoaded.value}, screen=${vm.screen.value}",
                vm.profileLoaded.value && vm.screen.value == GameScreen.MENU && vm.isPlayUnlocked()
            )
            block(vm)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `local minimap shows approximately 2x gameplay viewport and tracks player smoothly in all directions`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        // Preserve exact 1.38x zoom and 8400x5400 world
        assertEquals(1.38f, engine.stageCameraZoomMultiplier(), 0.0001f)
        assertEquals(SandboxWorldConfig.DEFAULT_WIDTH, engine.worldWidth, 0.01f)
        assertEquals(SandboxWorldConfig.DEFAULT_HEIGHT, engine.worldHeight, 0.01f)

        val hudStart = engine.buildHudSnapshot()
        assertEquals(2.0f, hudStart.localMinimapSpanMultiplier, 0.001f)
        val startWin = MinimapViewportMath.computeLocalWindow(
            playerNormX = hudStart.playerNormX,
            playerNormY = hudStart.playerNormY,
            worldWidth = hudStart.worldWidth,
            worldHeight = hudStart.worldHeight,
            viewportWorldWidth = hudStart.viewportWorldWidth,
            viewportWorldHeight = hudStart.viewportWorldHeight,
            spanMultiplier = hudStart.localMinimapSpanMultiplier
        )
        // Must be ~2x gameplay viewport (much smaller than the full 8400x5400 world)
        assertEquals(hudStart.viewportWorldWidth * 2.0f, startWin.width, 1.0f)
        assertEquals(hudStart.viewportWorldHeight * 2.0f, startWin.height, 1.0f)
        assertTrue("Local window must stay much smaller than full world width", startWin.width < hudStart.worldWidth * 0.30f)
        assertTrue("Local window must stay much smaller than full world height", startWin.height < hudStart.worldHeight * 0.30f)
        // Player centered when away from world edges
        assertEquals(0.5f, startWin.normToLocalNormX(hudStart.playerNormX), 0.001f)
        assertEquals(0.5f, startWin.normToLocalNormY(hudStart.playerNormY), 0.001f)

        // Smooth tracking across N, S, E, W
        val dirs = listOf(0f to -1f, 0f to 1f, 1f to 0f, -1f to 0f)
        for ((dx, dy) in dirs) {
            engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            val before = engine.buildHudSnapshot()
            val winBefore = MinimapViewportMath.computeLocalWindow(
                before.playerNormX, before.playerNormY,
                before.worldWidth, before.worldHeight,
                before.viewportWorldWidth, before.viewportWorldHeight,
                before.localMinimapSpanMultiplier
            )
            engine.moveInputX = dx
            engine.moveInputY = dy
            repeat(40) { engine.step(0.03f) }
            val after = engine.buildHudSnapshot()
            val winAfter = MinimapViewportMath.computeLocalWindow(
                after.playerNormX, after.playerNormY,
                after.worldWidth, after.worldHeight,
                after.viewportWorldWidth, after.viewportWorldHeight,
                after.localMinimapSpanMultiplier
            )
            if (dx > 0) assertTrue("Moving E shifts local window right", winAfter.centerX > winBefore.centerX)
            if (dx < 0) assertTrue("Moving W shifts local window left", winAfter.centerX < winBefore.centerX)
            if (dy > 0) assertTrue("Moving S shifts local window down", winAfter.centerY > winBefore.centerY)
            if (dy < 0) assertTrue("Moving N shifts local window up", winAfter.centerY < winBefore.centerY)
            assertEquals("Player remains centered horizontally", 0.5f, winAfter.normToLocalNormX(after.playerNormX), 0.002f)
            assertEquals("Player remains centered vertically", 0.5f, winAfter.normToLocalNormY(after.playerNormY), 0.002f)
        }
    }

    @Test
    fun `local minimap clamps cleanly at all four boundaries and corners and respects span config`() {
        val worldW = 8400f
        val worldH = 5400f
        val viewW = 892f
        val viewH = 502f

        // Configurable span multiplier (and safe clamping bounds)
        val engine = GameEngine()
        engine.localMinimapSpanMultiplier = 3.2f
        assertEquals(3.2f, engine.localMinimapSpanMultiplier, 0.001f)
        engine.localMinimapSpanMultiplier = 0.2f
        assertEquals(MinimapViewportMath.MIN_LOCAL_SPAN_MULTIPLIER, engine.localMinimapSpanMultiplier, 0.001f)
        engine.localMinimapSpanMultiplier = 20f
        assertEquals(MinimapViewportMath.MAX_LOCAL_SPAN_MULTIPLIER, engine.localMinimapSpanMultiplier, 0.001f)

        // Test all 4 edges + all 4 corners
        val edgePoints = listOf(
            0.0f to 0.5f, // West edge
            1.0f to 0.5f, // East edge
            0.5f to 0.0f, // North edge
            0.5f to 1.0f, // South edge
            0.0f to 0.0f, // NW corner
            1.0f to 0.0f, // NE corner
            0.0f to 1.0f, // SW corner
            1.0f to 1.0f  // SE corner
        )
        for ((nx, ny) in edgePoints) {
            val win = MinimapViewportMath.computeLocalWindow(
                playerNormX = nx,
                playerNormY = ny,
                worldWidth = worldW,
                worldHeight = worldH,
                viewportWorldWidth = viewW,
                viewportWorldHeight = viewH,
                spanMultiplier = 2.0f,
                canvasAspect = 144f / 90f
            )
            assertTrue("Window left must be >= 0 for ($nx,$ny), got ${win.left}", win.left >= -0.001f)
            assertTrue("Window top must be >= 0 for ($nx,$ny), got ${win.top}", win.top >= -0.001f)
            assertTrue("Window right must be <= worldW for ($nx,$ny), got ${win.right}", win.right <= worldW + 0.001f)
            assertTrue("Window bottom must be <= worldH for ($nx,$ny), got ${win.bottom}", win.bottom <= worldH + 0.001f)
            // Player remains strictly inside clamped local window
            val px = win.normToLocalNormX(nx)
            val py = win.normToLocalNormY(ny)
            assertTrue("Player local X must be in [0..1] for ($nx,$ny), got $px", px in -0.001f..1.001f)
            assertTrue("Player local Y must be in [0..1] for ($nx,$ny), got $py", py in -0.001f..1.001f)
        }
    }

    @Test
    fun `full map preserves exact world aspect ratio, clamps pan, recenters on player, and reuses cached data`() {
        val fitted = MinimapViewportMath.computeFittedMapRect(
            containerW = 1000f,
            containerH = 600f,
            worldWidth = 8400f,
            worldHeight = 5400f,
            paddingPx = 20f
        )
        val expectedAspect = 8400f / 5400f
        val actualAspect = fitted.width / fitted.height
        assertEquals("Full map must preserve exact 8400:5400 aspect ratio", expectedAspect, actualAspect, 0.001f)

        // Recenter on an off-center player places them directly at container center when zoomed
        val zoom = 2.5f
        val (panX, panY) = MinimapViewportMath.computeRecenterPan(
            normX = 0.65f,
            normY = 0.35f,
            fittedWidth = fitted.width,
            fittedHeight = fitted.height,
            zoom = zoom,
            containerWidth = 1000f,
            containerHeight = 600f
        )
        val mapLeft = 1000f * 0.5f - (fitted.width * zoom) * 0.5f + panX
        val mapTop = 600f * 0.5f - (fitted.height * zoom) * 0.5f + panY
        val playerScreenX = mapLeft + 0.65f * (fitted.width * zoom)
        val playerScreenY = mapTop + 0.35f * (fitted.height * zoom)
        assertTrue("Recenter must align player X near center (got $playerScreenX)", abs(playerScreenX - 500f) < 1f)
        assertTrue("Recenter must align player Y near center (got $playerScreenY)", abs(playerScreenY - 300f) < 1f)

        // Cached static map geometry is reused across frames (no duplicate allocations)
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val hud1 = engine.buildHudSnapshot().sandboxExploration
        val hud2 = engine.buildHudSnapshot().sandboxExploration
        assertNotNull(hud1)
        assertNotNull(hud2)
        assertSame(hud1!!.zones, hud2!!.zones)
        assertSame(hud1.paths, hud2.paths)
        assertSame(hud1.microLandmarks, hud2.microLandmarks)
        assertEquals(5, hud1.pois.size)
    }

    @Test
    fun `opening full map pauses gameplay, blocks inputs, and closing restores exact playing state`() {
        withSandboxVm { vm ->
            vm.deployStage(CampaignData.getStage(0))
            assertEquals(GameScreen.PLAYING, vm.screen.value)
            assertFalse(vm.isFullMapOpen.value)

            vm.tickFrame(0.05f)
            val elapsedBefore = vm.hud.value.stageElapsedSeconds
            val playerXBefore = vm.engine.player.x

            vm.openFullMap()
            assertTrue(vm.isFullMapOpen.value)
            // Must NOT enter PAUSED menu screen
            assertEquals(GameScreen.PLAYING, vm.screen.value)

            // Gameplay inputs and ticks must be completely ignored while map is open
            vm.updateMoveStick(1f, 0f)
            vm.setFiring(true)
            vm.triggerDash()
            repeat(20) { vm.tickFrame(0.05f) }
            assertEquals(elapsedBefore, vm.hud.value.stageElapsedSeconds, 0.0001f)
            assertEquals(playerXBefore, vm.engine.player.x, 0.0001f)
            assertEquals(0f, vm.engine.moveInputX, 0.0001f)
            assertFalse(vm.engine.isFiringInput)

            // Closing restores exact gameplay state immediately
            vm.closeFullMap()
            assertFalse(vm.isFullMapOpen.value)
            assertEquals(GameScreen.PLAYING, vm.screen.value)

            vm.updateMoveStick(1f, 0f)
            vm.tickFrame(0.05f)
            assertTrue("Simulation resumes immediately after closing map", vm.hud.value.stageElapsedSeconds > elapsedBefore)
            assertTrue("Player moves immediately after closing map", vm.engine.player.x > playerXBefore)
        }
    }

    @Test
    fun `tapping local minimap expands full world map with all 5 landmarks, recenter, fit, and close`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        // Discover central plaza so both found and unfound states appear on full map
        engine.moveInputY = -1f
        repeat(100) { engine.step(0.03f) }
        val hud = engine.buildHudSnapshot()
        assertEquals(1, hud.sandboxExploration!!.discoveredCount)

        composeRule.setContent {
            RhdTheme {
                var expanded by remember { mutableStateOf(false) }
                if (!expanded) {
                    Stage1GameHud(
                        hud = hud,
                        graphicsPreset = GraphicsPreset.HIGH,
                        onPause = {},
                        onExpandMap = { expanded = true }
                    )
                } else {
                    FullWorldMapOverlay(
                        hud = hud,
                        graphicsPreset = GraphicsPreset.HIGH,
                        onClose = { expanded = false }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Default state: local minimap shown, full map NOT open
        composeRule.onNodeWithTag("stage1_tactical_minimap", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("minimap_expand_icon", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("sandbox_minimap_discovery_badge", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("full_world_map_overlay", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // Tap minimap to expand
        composeRule.onNodeWithTag("stage1_tactical_minimap", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        // Full map overlay visible with all 5 landmark labels, discovery badge, recenter & close buttons
        composeRule.onNodeWithTag("full_world_map_overlay", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("full_map_discovery_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("full_map_recenter_button", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("full_map_close_button", useUnmergedTree = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("1/5", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        for (poi in hud.sandboxExploration!!.pois) {
            composeRule.onNodeWithTag("full_map_poi_label_${poi.id}", useUnmergedTree = true).assertIsDisplayed()
        }

        // Recenter zooms in to player and reveals FIT reset button
        composeRule.onNodeWithTag("full_map_recenter_button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("full_map_fit_button", useUnmergedTree = true).assertIsDisplayed()

        // FIT returns to full world zoom
        composeRule.onNodeWithTag("full_map_fit_button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("full_map_fit_button", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

        // Close returns immediately to local minimap
        composeRule.onNodeWithTag("full_map_close_button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("full_world_map_overlay", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("stage1_tactical_minimap", useUnmergedTree = true).assertIsDisplayed()
    }
}
