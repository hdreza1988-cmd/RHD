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
    fun `version matches 1_10_0 code 23 and all 150 stages start on pure 2D engine`() {
        assertEquals("1.10.0", BuildConfig.VERSION_NAME)
        assertEquals(23, BuildConfig.VERSION_CODE)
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
    }
}
