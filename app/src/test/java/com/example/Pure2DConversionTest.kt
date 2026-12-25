package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.game.AudioSettings
import com.example.game.BattlefieldTextureCache
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.StageMapTheme
import com.example.ui.BattlefieldCanvas
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.TitleOverlay
import com.example.ui.resolveSandboxStageOverride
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
import java.io.File
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Pure2DConversionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `version matches baseline or later and all 150 stages start on pure 2D engine`() {
        assertTrue(Regex("""^\d+\.\d+\.\d+$""").matches(BuildConfig.VERSION_NAME))
        assertTrue(BuildConfig.VERSION_CODE >= 24)
        assertEquals(150, CampaignData.TOTAL_STAGES)

        val engine = GameEngine()
        for (i in 0 until CampaignData.TOTAL_STAGES) {
            val stage = CampaignData.getStage(i)
            engine.startStage(stage, Difficulty.VETERAN)
            assertEquals(i, engine.currentStage.globalIndex)
            if (i == 0) {
                val exploration = engine.stage1Exploration
                assertNotNull("Stage 1 must preserve fog-of-war and Recon Beacons", exploration)
                assertEquals(5, exploration!!.sectors.size)
                assertTrue(exploration.fogGrid.revealedCount > 0)
            } else {
                assertNull("Stage ${i + 1} must not instantiate Stage 1 exploration state", engine.stage1Exploration)
            }
        }
    }

    @Test
    fun `BattlefieldCanvas renders Stage 1, mid-campaign, and final stage without any 3D viewport`() {
        val sampleIndices = listOf(0, 1, 74, 149)
        val engine = GameEngine()
        composeRule.setContent {
            RhdTheme {
                BattlefieldCanvas(
                    engine = engine,
                    renderTick = 1L,
                    graphicsPreset = GraphicsPreset.MEDIUM
                )
            }
        }
        for (idx in sampleIndices) {
            composeRule.runOnIdle {
                engine.startStage(CampaignData.getStage(idx), Difficulty.VETERAN)
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("battlefield_2d_canvas").assertIsDisplayed()
            assertEquals(
                0,
                composeRule.onAllNodesWithTag("stage1_25d_viewport", useUnmergedTree = true)
                    .fetchSemanticsNodes().size
            )
            assertEquals(
                0,
                composeRule.onAllNodesWithTag("stage1_3d_loading_overlay", useUnmergedTree = true)
                    .fetchSemanticsNodes().size
            )
        }
    }

    @Test
    fun `TitleOverlay removes 2_5D lab button even in local test mode and sandbox stage override is unlocked`() {
        assertTrue(resolveSandboxStageOverride(isLocalTestMode = true, isDebugBuild = true, enabled = true))
        assertFalse(resolveSandboxStageOverride(isLocalTestMode = false, isDebugBuild = true, enabled = true))

        composeRule.setContent {
            RhdTheme {
                TitleOverlay(
                    playerId = "LOCAL-TEST",
                    isAuthenticated = false,
                    isPlayUnlocked = true,
                    isLocalTestMode = true,
                    bestScore = 0,
                    bestWave = 1,
                    credits = 200,
                    ownedCount = 1,
                    unlockedStageLabel = "CH 1 • STAGE 1",
                    difficulty = Difficulty.VETERAN,
                    graphicsPreset = GraphicsPreset.HIGH,
                    audioSettings = AudioSettings(),
                    activeMusicTitle = "Aphelion",
                    onSelectDifficulty = {},
                    onOpenControls = {},
                    onOpenCampaign = {},
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onDeploy = {},
                    onSignIn = {}
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(
            0,
            composeRule.onAllNodesWithTag("dev_open_25d_prototype_button", useUnmergedTree = true)
                .fetchSemanticsNodes().size
        )
    }

    @Test
    fun `overhead 2D camera smoothly follows player movement and stays clamped to world bounds`() {
        val engine = GameEngine()
        engine.viewportWidth = 1280f
        engine.viewportHeight = 720f
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        val startCamX = engine.cameraX
        val startCamY = engine.cameraY
        engine.moveInputX = 1f
        engine.moveInputY = 0f
        repeat(30) { engine.step(1f / 60f) }

        val movedDist = hypot(engine.cameraX - startCamX, engine.cameraY - startCamY)
        assertTrue("Expected smooth 2D camera follow to track player movement, delta=$movedDist", movedDist > 10f)
        assertTrue(engine.cameraX in 0f..engine.worldWidth)
        assertTrue(engine.cameraY in 0f..engine.worldHeight)
    }

    @Test
    fun `Stage 1 fog-of-war and Recon Beacons render cleanly in 2D Canvas`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = GameEngine()
        engine.viewportWidth = 1280f
        engine.viewportHeight = 720f
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val exploration = engine.stage1Exploration!!
        val firstSector = exploration.sectors.first()

        val textures = BattlefieldTextureCache.getOrLoad(context)
        val bmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        BattlefieldNativeRenderer.renderVerificationFrame(
            c = canvas,
            width = 1280,
            height = 720,
            engine = engine,
            textures = textures,
            graphicsPreset = GraphicsPreset.MEDIUM,
            overrideCamX = firstSector.x,
            overrideCamY = firstSector.y
        )

        // Confirm frame actually rendered non-empty pixels around the beacon
        val centerPixel = bmp.getPixel(640, 360)
        assertTrue("Expected rendered beacon pixel at center of frame", centerPixel != 0)
        bmp.recycle()
    }

    @Test
    fun `prototype25d package and all glb 3D assets are completely removed`() {
        val rootCandidates = listOf(File("."), File(".."))
        val repoRoot = rootCandidates.firstOrNull { File(it, "app/src/main").exists() }
        assertNotNull("Could not locate project root", repoRoot)

        val protoDir = File(repoRoot!!, "app/src/main/java/com/example/prototype25d")
        assertFalse("prototype25d directory must be deleted", protoDir.exists())

        val assetsDir = File(repoRoot, "app/src/main/assets")
        val glbFiles = if (assetsDir.exists()) {
            assetsDir.walkTopDown().filter { it.isFile && it.extension.equals("glb", ignoreCase = true) }.toList()
        } else {
            emptyList()
        }
        assertTrue("No .glb 3D assets should remain under assets/, found: $glbFiles", glbFiles.isEmpty())

        val mainActivity = File(repoRoot, "app/src/main/java/com/example/MainActivity.kt")
        assertTrue(mainActivity.exists())
        val imports = mainActivity.readLines().filter { it.startsWith("import ") }
        val duplicates = imports.groupingBy { it }.eachCount().filter { it.value > 1 }
        assertTrue("MainActivity.kt must have no duplicate imports, found: $duplicates", duplicates.isEmpty())
    }

    @Test
    fun `camera boundary clamping and viewport scaling hold across all four corners`() {
        val engine = GameEngine()
        val viewports = listOf(
            Triple(1280f, 720f, 2.0f),
            Triple(2400f, 1080f, 3.5f),
            Triple(800f, 480f, 1.5f),
            Triple(2560f, 1600f, 2.0f),
            Triple(1080f, 2400f, 3.0f)
        )
        for ((w, h, density) in viewports) {
            engine.updateViewport(w, h, density)
            val expectedBase = (h / 720f).coerceIn(0.75f, 1.85f) * (if (density > 3.2f) 1.0f else 1.04f)

            // Stage 1 uses configurable 1.15f zoom multiplier without double-applying
            engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            assertEquals(GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM, engine.stageCameraZoomMultiplier(), 0.0001f)
            assertEquals(expectedBase * GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM, engine.worldScale, 0.001f)

            // Re-applying updateViewport & restarting Stage 1 must never double-multiply 1.15f
            engine.updateViewport(w, h, density)
            engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            assertEquals(expectedBase * GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM, engine.worldScale, 0.001f)

            // Stages 2..150 now inherit the shared 1.15f camera zoom baseline (applied once)
            engine.startStage(CampaignData.getStage(1), Difficulty.VETERAN)
            assertEquals(GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM, engine.stageCameraZoomMultiplier(), 0.0001f)
            assertEquals(expectedBase * GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM, engine.worldScale, 0.001f)

            // Switch back to Stage 1 and test 4-corner clamping + world/screen round-trip
            engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            assertEquals(expectedBase * GameEngine.DEFAULT_STAGE1_CAMERA_ZOOM, engine.worldScale, 0.001f)

            val halfW = (w * 0.5f) / engine.worldScale
            val halfH = (h * 0.5f) / engine.worldScale
            val minCamX = if (halfW * 2f >= engine.worldWidth) engine.worldWidth * 0.5f else halfW
            val maxCamX = if (halfW * 2f >= engine.worldWidth) engine.worldWidth * 0.5f else engine.worldWidth - halfW
            val minCamY = if (halfH * 2f >= engine.worldHeight) engine.worldHeight * 0.5f else halfH
            val maxCamY = if (halfH * 2f >= engine.worldHeight) engine.worldHeight * 0.5f else engine.worldHeight - halfH

            val corners = listOf(
                0f to 0f,
                engine.worldWidth to 0f,
                0f to engine.worldHeight,
                engine.worldWidth to engine.worldHeight
            )
            for ((cx, cy) in corners) {
                engine.player.x = cx
                engine.player.y = cy
                repeat(45) { engine.step(1f / 60f) }
                assertTrue(
                    "cameraX=${engine.cameraX} out of [$minCamX, $maxCamX] for ${w}x$h",
                    engine.cameraX in (minCamX - 0.01f)..(maxCamX + 0.01f)
                )
                assertTrue(
                    "cameraY=${engine.cameraY} out of [$minCamY, $maxCamY] for ${w}x$h",
                    engine.cameraY in (minCamY - 0.01f)..(maxCamY + 0.01f)
                )
            }

            // Verify screen<->world coordinate round-trip & normalized minimap coords under 1.15f zoom
            val sx = engine.worldToScreenX(engine.player.x)
            val sy = engine.worldToScreenY(engine.player.y)
            assertEquals(engine.player.x, engine.screenToWorldX(sx), 0.1f)
            assertEquals(engine.player.y, engine.screenToWorldY(sy), 0.1f)

            val snap = engine.buildHudSnapshot()
            assertEquals(engine.player.x / engine.worldWidth, snap.playerNormX, 0.0001f)
            assertEquals(engine.player.y / engine.worldHeight, snap.playerNormY, 0.0001f)
        }
    }

    @Test
    fun `Stage 1 camera smooth follow has zero jitter and touch movement remains accurate`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2.0f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        val startX = engine.player.x
        val startCameraX = engine.cameraX
        engine.moveInputX = 1f
        engine.moveInputY = 0f

        var previousStepDelta = Float.MAX_VALUE
        repeat(20) { stepIdx ->
            val prevCamX = engine.cameraX
            engine.step(1f / 60f)
            val stepDelta = engine.cameraX - prevCamX
            if (stepIdx > 2) {
                assertTrue("Camera should move smoothly forward without reversing jitter (stepDelta=$stepDelta)", stepDelta >= -0.05f)
            }
            previousStepDelta = stepDelta
        }
        assertTrue("Touch stick movement must advance player right cleanly", engine.player.x > startX + 20f)
        assertTrue("Camera must smoothly follow zoomed Stage 1 player", engine.cameraX > startCameraX + 10f)
    }

    @Test
    fun `Stage 1 fog-of-war reveals and Recon Beacons grant discovery rewards and completion bonus`() {
        val engine = GameEngine()
        engine.viewportWidth = 1280f
        engine.viewportHeight = 720f
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        val exploration = engine.stage1Exploration!!
        val initialRevealed = exploration.fogGrid.revealedCount
        var expectedCredits = 0
        var expectedXp = 0

        for ((index, sector) in exploration.sectors.withIndex()) {
            val pickupsBefore = engine.pickups.size
            val scoreBefore = engine.score
            engine.player.x = sector.x
            engine.player.y = sector.y
            engine.step(1f / 60f)

            assertTrue("Sector ${sector.spec.id} must be marked discovered", sector.spec.id in exploration.runDiscoveredIds)
            assertTrue("Sector ${sector.spec.id} must be persisted", sector.spec.id in exploration.persistedDiscoveredIds)
            assertTrue("Score must increase on beacon discovery", engine.score >= scoreBefore + 250)
            assertTrue("Discovery must spawn a tactical pickup", engine.pickups.size > pickupsBefore)
            assertEquals(sector.spec.pickupKind, engine.pickups.last().kind)

            expectedCredits += sector.spec.rewardCredits
            expectedXp += sector.spec.rewardXp
            if (index == exploration.sectors.lastIndex) {
                expectedCredits += 50
                expectedXp += 60
                assertTrue("All-sectors bonus must be claimed", exploration.fullReconBonusClaimed)
            }
        }

        assertTrue("Fog-of-war revealed count must grow after exploring all sectors", exploration.fogGrid.revealedCount > initialRevealed)
        assertEquals(expectedCredits, engine.earnedCredits)
        assertEquals(expectedXp, engine.earnedXp)
        assertEquals(5, engine.currentStage1PersistedDiscoveredSectors().size)
    }

    @Test
    fun `existing 2D ground textures remain intact and loadable across all themes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val textures = BattlefieldTextureCache.getOrLoad(context)
        for (theme in StageMapTheme.entries) {
            assertNotNull("Ground paint must be loaded for $theme", textures.groundPaintFor(theme))
        }
    }
}
