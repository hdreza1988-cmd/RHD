package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.game.AudioSettings
import com.example.game.BattlefieldTextureCache
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.HudSnapshot
import com.example.game.MissionType
import com.example.game.MovementControlMode
import com.example.game.MusicCatalog
import com.example.game.MusicPlaybackMode
import com.example.game.MusicSettings
import com.example.game.ShootingControlMode
import com.example.game.Stage1ExplorationHud
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.LegacyPauseOverlay
import com.example.ui.PauseOverlay
import com.example.ui.Stage1DesertEnvironmentRenderer
import com.example.ui.Stage1EnemyRenderer
import com.example.ui.Stage1OperatorRenderer
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Stage1PauseMenuVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val outDir = File("build/reports/pause_redesign").apply { mkdirs() }

    private fun savePng(bmp: Bitmap, name: String) {
        FileOutputStream(File(outDir, name)).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 95, it)
        }
    }

    private fun captureViewToPng(hostView: View, name: String, maxW: Int = Int.MAX_VALUE, maxH: Int = Int.MAX_VALUE) {
        composeRule.runOnIdle {
            val w = minOf(hostView.width.coerceAtLeast(1), maxW)
            val h = minOf(hostView.height.coerceAtLeast(1), maxH)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            hostView.draw(Canvas(bmp))
            savePng(bmp, name)
            bmp.recycle()
        }
    }

    private fun buildStage1PauseScene(): Pair<Bitmap, HudSnapshot> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bTex = BattlefieldTextureCache.getOrLoad(context)
        val eng = GameEngine().apply {
            updateViewport(1280f, 720f, density = 1f)
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            player.x = worldWidth * 0.45f
            player.y = worldHeight * 0.52f
            enemies.clear()
            enemies += EnemyEntity(
                id = 701, kind = EnemyKind.RIFLEMAN,
                x = player.x + 220f, y = player.y - 30f,
                hp = 70f, maxHp = 80f, aimAngle = PI.toFloat(), bodyAngle = PI.toFloat(),
                fireTimer = 0.5f
            )
        }
        val bmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val sc = Canvas(bmp)
        val scale = eng.worldScale.coerceAtLeast(0.1f)
        val camX = eng.player.x + 60f
        val camY = eng.player.y
        val halfW = 640f / scale
        val halfH = 360f / scale
        val vL = camX - halfW
        val vT = camY - halfH
        val vR = camX + halfW
        val vB = camY + halfH
        sc.drawColor(0xFF0E1115.toInt())
        sc.save()
        sc.translate(640f, 360f)
        sc.scale(scale, scale)
        sc.translate(-camX, -camY)
        BattlefieldNativeRenderer.drawWorldTerrain(sc, eng, bTex, GraphicsPreset.HIGH, viewL = vL, viewT = vT, viewR = vR, viewB = vB)
        Stage1DesertEnvironmentRenderer.drawObstaclesLayer(sc, context, eng, bTex, GraphicsPreset.HIGH, vL, vT, vR, vB)
        Stage1DesertEnvironmentRenderer.drawObstacleDetailsLayer(sc, context, eng, bTex, GraphicsPreset.HIGH, vL, vT, vR, vB)
        eng.enemies.forEach { Stage1EnemyRenderer.drawStage1Enemy(sc, it, eng.worldTime, GraphicsPreset.HIGH) }
        Stage1OperatorRenderer.drawOperatorPlayer(sc, eng, 0f, GraphicsPreset.HIGH)
        sc.restore()
        Stage1DesertEnvironmentRenderer.drawScreenAtmosphereLayer(sc, 1280f, 720f, eng, GraphicsPreset.HIGH)

        val hud = eng.buildHudSnapshot().copy(
            chapterNumber = 1,
            stageNumber = 1,
            missionType = MissionType.ELIMINATION,
            missionTitle = "SECTOR SWEEP",
            missionObjectivePrompt = "Neutralize 26 desert hostiles across the perimeter.",
            missionProgressText = "12/26",
            missionProgressRatio = 12f / 26f,
            stageDefeatedEnemies = 12,
            stageTotalEnemies = 26,
            stageEnemiesRemaining = 14,
            currentWaveNumber = 2,
            totalWaves = 4,
            score = 1850,
            earnedCredits = 65,
            kills = 12,
            accuracyPercent = 76,
            stageTimeRemainingSeconds = 218f,
            stageDurationSeconds = 300f,
            stage1Exploration = Stage1ExplorationHud(
                sectors = emptyList(),
                fogCols = 21,
                fogRows = 15,
                fogRevealed = List(21 * 15) { it % 2 == 0 },
                discoveredCount = 2,
                totalSectors = 5,
                exploredPercent = 42
            )
        )
        return bmp to hud
    }

    @Test
    fun renderBeforeAndAfterPause1280x720AndVerifyVisualSimplification() {
        val (backdrop, hud) = buildStage1PauseScene()
        var showAfter by mutableStateOf(false)
        lateinit var hostView: View

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            hostView = LocalView.current
            RhdTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        bitmap = backdrop.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (!showAfter) {
                        LegacyPauseOverlay(
                            hud = hud,
                            movementMode = MovementControlMode.FIXED_JOYSTICK,
                            shootingMode = ShootingControlMode.MANUAL,
                            onSelectMovementMode = {},
                            onSelectShootingMode = {},
                            onResume = {},
                            onRestart = {},
                            onStages = {},
                            onMenu = {}
                        )
                    } else {
                        PauseOverlay(
                            hud = hud,
                            movementMode = MovementControlMode.FIXED_JOYSTICK,
                            shootingMode = ShootingControlMode.MANUAL,
                            activeMusicTrack = MusicCatalog.allTracks.first(),
                            onSelectMovementMode = {},
                            onSelectShootingMode = {},
                            onResume = {},
                            onRestart = {},
                            onStages = {},
                            onMenu = {}
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        captureViewToPng(hostView, "stage1_pause_before_1280x720.png")

        composeRule.runOnIdle { showAfter = true }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        captureViewToPng(hostView, "stage1_pause_after_1280x720.png")

        // Expand Mission Details and capture screenshot
        composeRule.onNodeWithTag("pause_mission_details_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pause_secondary_stats").assertIsDisplayed()
        captureViewToPng(hostView, "stage1_pause_details_1280x720.png")

        // Open separate Settings view and capture screenshot
        composeRule.onNodeWithTag("pause_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stage1_pause_settings_view").assertIsDisplayed()
        captureViewToPng(hostView, "stage1_pause_settings_1280x720.png")

        assertTrue(File(outDir, "stage1_pause_before_1280x720.png").length() > 30_000)
        assertTrue(File(outDir, "stage1_pause_after_1280x720.png").length() > 30_000)
        assertTrue(File(outDir, "stage1_pause_details_1280x720.png").length() > 30_000)
        assertTrue(File(outDir, "stage1_pause_settings_1280x720.png").length() > 30_000)

        backdrop.recycle()
    }

    @Test
    fun stage1PauseActionsMissionDetailsAndSeparateSettingsWorkEndToEnd() {
        val (_, hud) = buildStage1PauseScene()
        var resumeCalls = 0
        var restartCalls = 0
        var stageCalls = 0
        var menuCalls = 0
        var preset by mutableStateOf(GraphicsPreset.HIGH)
        var moveMode by mutableStateOf(MovementControlMode.FIXED_JOYSTICK)
        var shootMode by mutableStateOf(ShootingControlMode.MANUAL)
        var masterVol by mutableFloatStateOf(0.8f)
        var musicSettings by mutableStateOf(MusicSettings(mode = MusicPlaybackMode.RANDOM_ON_LAUNCH))

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                PauseOverlay(
                    hud = hud,
                    graphicsPreset = preset,
                    audioSettings = AudioSettings(masterVolume = masterVol),
                    musicSettings = musicSettings,
                    activeMusicTrack = MusicCatalog.allTracks.first(),
                    movementMode = moveMode,
                    shootingMode = shootMode,
                    onSelectGraphicsPreset = { preset = it },
                    onSelectMovementMode = { moveMode = it },
                    onSelectShootingMode = { shootMode = it },
                    onSelectMusicMode = { musicSettings = musicSettings.copy(mode = it) },
                    onSetMasterVolume = { masterVol = it },
                    onResetAudioDefaults = { masterVol = 1f },
                    onResume = { resumeCalls++ },
                    onRestart = { restartCalls++ },
                    onStages = { stageCalls++ },
                    onMenu = { menuCalls++ }
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        // 1. Minimal default screen: PAUSED title, essential time & progress, no legacy clutter
        composeRule.onNodeWithText("PAUSED").assertIsDisplayed()
        composeRule.onNodeWithTag("pause_essential_progress").assertIsDisplayed()
        composeRule.onNodeWithText("03:38").assertIsDisplayed()
        composeRule.onNodeWithText("12/26").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("OPERATION PAUSED").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("CH 1 • S1").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("GRAPHICS PRESET").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("pause_secondary_stats").fetchSemanticsNodes().size)

        // 2. RESUME is largest & most prominent button
        val resumeBounds = composeRule.onNodeWithTag("resume_button").fetchSemanticsNode().boundsInRoot
        val restartBounds = composeRule.onNodeWithTag("restart_button").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "RESUME (${resumeBounds.width}x${resumeBounds.height}) must be larger than secondary buttons (${restartBounds.width}x${restartBounds.height})",
            resumeBounds.width > restartBounds.width * 2f && resumeBounds.height >= restartBounds.height
        )

        // 3. Accessible 48dp touch targets & descriptions on all compact icon buttons
        composeRule.onNodeWithContentDescription("Restart stage").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Stage select").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Return to main menu").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Open settings").assertIsDisplayed()

        listOf("resume_button", "restart_button", "pause_stages_button", "pause_menu_button", "pause_settings_button").forEach { tag ->
            composeRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }

        // 4. Collapsible Mission Details expands & collapses underlying data
        composeRule.onNodeWithTag("pause_mission_details_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pause_secondary_stats").assertIsDisplayed()
        composeRule.onNodeWithText("1850").assertIsDisplayed()
        composeRule.onNodeWithText("12 • 76%").assertIsDisplayed()
        composeRule.onNodeWithText("+65").assertIsDisplayed()
        composeRule.onNodeWithText("2/5 (42%)").assertIsDisplayed()
        composeRule.onNodeWithText("SECTOR SWEEP: Neutralize 26 desert hostiles across the perimeter.").assertIsDisplayed()

        composeRule.onNodeWithTag("pause_mission_details_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("pause_secondary_stats").fetchSemanticsNodes().size)

        // 5. Open separate Settings view, switch tabs, modify real settings, and press Back
        composeRule.onNodeWithTag("pause_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stage1_pause_settings_view").assertIsDisplayed()
        composeRule.onNodeWithTag("pause_settings_back_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        // Graphics preset update
        composeRule.onNodeWithTag("graphics_card_ultra").performClick()
        assertEquals(GraphicsPreset.ULTRA, preset)

        // Audio tab + reset action
        composeRule.onNodeWithTag("stage1_settings_tab_audio").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(250L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("audio_reset_defaults_button").performClick()
        assertEquals(1.0f, masterVol, 0.001f)

        // Music tab + playback mode toggle
        composeRule.onNodeWithTag("stage1_settings_tab_music").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(250L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("music_mode_single").performClick()
        assertEquals(MusicPlaybackMode.SINGLE_TRACK, musicSettings.mode)

        // Controls tab + mode switches
        composeRule.onNodeWithTag("stage1_settings_tab_controls").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(250L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("move_mode_floating_joystick").performClick()
        composeRule.onNodeWithTag("shoot_mode_auto").performClick()
        assertEquals(MovementControlMode.FLOATING_JOYSTICK, moveMode)
        assertEquals(ShootingControlMode.AUTO, shootMode)

        // Back button returns cleanly to main pause menu
        composeRule.onNodeWithTag("pause_settings_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stage1_pause_card").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("stage1_pause_settings_view").fetchSemanticsNodes().size)

        // 6. All main pause actions fire as expected
        composeRule.onNodeWithTag("resume_button").performClick()
        composeRule.onNodeWithTag("restart_button").performClick()
        composeRule.onNodeWithTag("pause_stages_button").performClick()
        composeRule.onNodeWithTag("pause_menu_button").performClick()

        assertEquals(1, resumeCalls)
        assertEquals(1, restartCalls)
        assertEquals(1, stageCalls)
        assertEquals(1, menuCalls)
    }

    @Test
    fun stage1PauseFitsCompact640x360LandscapePhoneWithoutClippingOrOverlap() {
        val (backdrop, hud) = buildStage1PauseScene()
        lateinit var hostView: View

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            hostView = LocalView.current
            RhdTheme {
                Box(
                    modifier = Modifier
                        .width(640.dp)
                        .height(360.dp)
                ) {
                    Image(
                        bitmap = backdrop.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                    PauseOverlay(
                        hud = hud,
                        movementMode = MovementControlMode.FIXED_JOYSTICK,
                        shootingMode = ShootingControlMode.MANUAL,
                        onSelectMovementMode = {},
                        onSelectShootingMode = {},
                        onResume = {},
                        onRestart = {},
                        onStages = {},
                        onMenu = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()

        val cardBounds = composeRule.onNodeWithTag("stage1_pause_card").fetchSemanticsNode().boundsInRoot
        assertTrue("Pause card left (${cardBounds.left}) must fit inside viewport", cardBounds.left >= 0f)
        assertTrue("Pause card right (${cardBounds.right}) must fit inside 640px", cardBounds.right <= 640f)
        assertTrue("Pause card top (${cardBounds.top}) must fit inside viewport", cardBounds.top >= 0f)
        assertTrue("Pause card bottom (${cardBounds.bottom}) must fit inside 360px", cardBounds.bottom <= 360f)

        val btnTags = listOf("restart_button", "pause_stages_button", "pause_menu_button", "pause_settings_button")
        val btnBounds = btnTags.map { composeRule.onNodeWithTag(it).fetchSemanticsNode().boundsInRoot }
        for (i in 0 until btnBounds.size - 1) {
            assertTrue(
                "Icon button $i right (${btnBounds[i].right}) must not overlap next button (${btnBounds[i + 1].left})",
                btnBounds[i].right <= btnBounds[i + 1].left + 0.5f
            )
        }

        captureViewToPng(hostView, "stage1_pause_small_phone.png", maxW = 640, maxH = 360)
        assertTrue(File(outDir, "stage1_pause_small_phone.png").length() > 20_000)
        backdrop.recycle()
    }

    @Test
    fun stages2To150PreserveLegacyPauseMenuUnchanged() {
        val stage2Hud = HudSnapshot(chapterNumber = 1, stageNumber = 2)
        composeRule.setContent {
            RhdTheme {
                PauseOverlay(
                    hud = stage2Hud,
                    movementMode = MovementControlMode.FIXED_JOYSTICK,
                    shootingMode = ShootingControlMode.MANUAL,
                    onSelectMovementMode = {},
                    onSelectShootingMode = {},
                    onResume = {},
                    onRestart = {},
                    onStages = {},
                    onMenu = {}
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("stage1_pause_overlay").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("OPERATION PAUSED").assertIsDisplayed()
        composeRule.onNodeWithText("CH 1 • S2").assertIsDisplayed()
    }
}
