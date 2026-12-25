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
import com.example.game.BattlefieldTextureCache
import com.example.game.Bullet
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.HudSnapshot
import com.example.game.MinimapBlip
import com.example.game.MissionType
import com.example.game.MovementControlMode
import com.example.game.ShootingControlMode
import com.example.game.Stage1ExplorationHud
import com.example.game.Stage1SectorBlip
import com.example.game.WeaponType
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.ControlsOverlay
import com.example.ui.GameHud
import com.example.ui.LegacyGameHud
import com.example.ui.PauseOverlay
import com.example.ui.Stage1DesertEnvironmentRenderer
import com.example.ui.Stage1EnemyRenderer
import com.example.ui.Stage1OperatorRenderer
import com.example.ui.Stage1ProjectileRenderer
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
class Stage1HudRedesignVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val outDir = File("build/reports/hud_redesign").apply { mkdirs() }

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

    private fun buildStage1BackdropBitmap(): Pair<Bitmap, HudSnapshot> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bTex = BattlefieldTextureCache.getOrLoad(context)
        val eng = GameEngine().apply {
            updateViewport(1280f, 720f, density = 1f)
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            shootingMode = ShootingControlMode.MANUAL
            player.x = worldWidth * 0.45f
            player.y = worldHeight * 0.52f
            player.hp = 88f
            player.maxHp = 100f
            player.shield = 36f
            player.maxShield = 50f
            player.aimAngle = 0.14f
            player.bodyAngle = 0.08f
            player.weapon = WeaponType.M4A1
            player.grenades = 3
            enemies.clear()
            enemies += EnemyEntity(
                id = 701, kind = EnemyKind.RIFLEMAN,
                x = player.x + 250f, y = player.y - 45f,
                hp = 70f, maxHp = 80f, aimAngle = PI.toFloat() - 0.1f, bodyAngle = PI.toFloat(),
                fireTimer = 0.5f
            )
            enemies += EnemyEntity(
                id = 702, kind = EnemyKind.HEAVY,
                x = 260f, y = 260f,
                hp = 400f, maxHp = 420f, fireTimer = 1.2f
            )
            enemies += EnemyEntity(
                id = 703, kind = EnemyKind.MORTAR,
                x = 3820f, y = 2520f,
                hp = 110f, maxHp = 120f, fireTimer = 2.0f
            )
            bullets.clear()
            bullets += Bullet(
                player.x + 115f, player.y + 18f,
                player.x + 95f, player.y + 16f,
                880f, 65f, 24f, true, 1f, 0, 4f,
                originX = player.x + 34f, originY = player.y + 10f
            )
        }

        val bmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val sc = Canvas(bmp)
        val scale = eng.worldScale.coerceAtLeast(0.1f)
        val camX = eng.player.x + 90f
        val camY = eng.player.y + 15f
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
        Stage1ProjectileRenderer.drawStage1Projectiles(sc, eng, GraphicsPreset.HIGH)
        sc.restore()
        Stage1DesertEnvironmentRenderer.drawScreenAtmosphereLayer(sc, 1280f, 720f, eng, GraphicsPreset.HIGH)

        val hud = eng.buildHudSnapshot().copy(
            chapterNumber = 1,
            stageNumber = 1,
            stageName = "OUTPOST PERIMETER",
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
            waveEnemiesRemaining = 5,
            enemiesRemaining = 3,
            hp = 88f,
            maxHp = 100f,
            shield = 36f,
            maxShield = 50f,
            ammo = 22,
            maxAmmo = 30,
            grenades = 3,
            dashReadyRatio = 1f,
            score = 1850,
            earnedCredits = 65,
            kills = 12,
            accuracyPercent = 76,
            combo = 3,
            hasTargetLock = true,
            overchargeRatio = 0.65f,
            stageTimeRemainingSeconds = 218f,
            stageDurationSeconds = 300f,
            stage1Exploration = Stage1ExplorationHud(
                sectors = listOf(
                    Stage1SectorBlip("s1", "NORTH WATCHTOWER", 0.50f, 0.18f, discovered = true, persisted = true),
                    Stage1SectorBlip("s2", "EAST DEPOT", 0.80f, 0.50f, discovered = false, persisted = false)
                ),
                fogCols = 21,
                fogRows = 15,
                fogRevealed = List(21 * 15) { it % 2 == 0 },
                discoveredCount = 2,
                totalSectors = 5,
                exploredPercent = 42
            ),
            minimapBlips = listOf(
                MinimapBlip(nx = 0.14f, ny = 0.20f, isOffscreen = true, isHeavyTank = true),
                MinimapBlip(nx = 0.88f, ny = 0.80f, isOffscreen = true, isArtillery = true),
                MinimapBlip(nx = 0.53f, ny = 0.50f, isOffscreen = false)
            )
        )
        return bmp to hud
    }

    @Test
    fun renderBeforeAndAfter1280x720ScreenshotsAndVerifyFootprintReduction() {
        val (backdrop, hud) = buildStage1BackdropBitmap()
        val legacyControlsHud = hud.copy(stageNumber = 2)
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
                        LegacyGameHud(hud = hud, onPause = {})
                        ControlsOverlay(
                            hud = legacyControlsHud,
                            movementMode = MovementControlMode.FIXED_JOYSTICK,
                            shootingMode = ShootingControlMode.MANUAL,
                            onMoveChange = { _, _ -> },
                            onFiringChange = {},
                            onDash = {},
                            onGrenade = {},
                            onSwitchWeapon = {}
                        )
                    } else {
                        GameHud(hud = hud, onPause = {})
                        ControlsOverlay(
                            hud = hud,
                            movementMode = MovementControlMode.FIXED_JOYSTICK,
                            shootingMode = ShootingControlMode.MANUAL,
                            onMoveChange = { _, _ -> },
                            onFiringChange = {},
                            onDash = {},
                            onGrenade = {},
                            onSwitchWeapon = {}
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        val beforeObjBounds = composeRule.onNodeWithTag("hud_mission_objective").fetchSemanticsNode().boundsInRoot
        val beforeReconBounds = composeRule.onNodeWithTag("hud_stage1_recon").fetchSemanticsNode().boundsInRoot
        val beforeTopLeftBottom = maxOf(beforeObjBounds.bottom, beforeReconBounds.bottom)
        captureViewToPng(hostView, "stage1_hud_before_1280x720.png")

        // Switch to redesigned Stage 1 icon-first HUD + minimal controls
        showAfter = true
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        val afterObjBounds = composeRule.onNodeWithTag("hud_mission_objective").fetchSemanticsNode().boundsInRoot
        val afterReconBounds = composeRule.onNodeWithTag("hud_stage1_recon").fetchSemanticsNode().boundsInRoot
        val afterComboBounds = composeRule.onNodeWithTag("hud_combo_pill").fetchSemanticsNode().boundsInRoot
        val afterTopLeftBottom = maxOf(afterObjBounds.bottom, afterReconBounds.bottom, afterComboBounds.bottom)

        captureViewToPng(hostView, "stage1_hud_after_1280x720.png")

        assertTrue("Before 1280x720 PNG should exist", File(outDir, "stage1_hud_before_1280x720.png").length() > 30_000)
        assertTrue("After 1280x720 PNG should exist", File(outDir, "stage1_hud_after_1280x720.png").length() > 30_000)
        assertTrue(
            "Top-left HUD stack bottom must shrink significantly (before=$beforeTopLeftBottom, after=$afterTopLeftBottom)",
            afterTopLeftBottom < beforeTopLeftBottom
        )

        backdrop.recycle()
    }

    @Test
    fun stage1HudIsIconFirstMinimalAccessibleAndInteractive() {
        var pauseClicks = 0
        var dashClicks = 0
        var grenadeClicks = 0
        var reloadClicks = 0
        var activeHud by mutableStateOf(
            HudSnapshot(
                chapterNumber = 1,
                stageNumber = 1,
                missionType = MissionType.ELIMINATION,
                missionTitle = "SECTOR SWEEP",
                missionObjectivePrompt = "Neutralize 26 desert hostiles across the perimeter.",
                missionProgressText = "12/26",
                missionProgressRatio = 0.46f,
                stageDefeatedEnemies = 12,
                stageTotalEnemies = 26,
                stageEnemiesRemaining = 14,
                currentWaveNumber = 2,
                totalWaves = 4,
                hp = 85f,
                maxHp = 100f,
                shield = 30f,
                maxShield = 50f,
                ammo = 14,
                maxAmmo = 30,
                grenades = 2,
                score = 1420,
                earnedCredits = 55,
                combo = 1,
                hasTargetLock = true,
                overchargeRatio = 0f,
                isReloading = false,
                stageTimeRemainingSeconds = 210f,
                stageDurationSeconds = 300f,
                stage1Exploration = Stage1ExplorationHud(
                    sectors = emptyList(),
                    fogCols = 21,
                    fogRows = 15,
                    fogRevealed = List(21 * 15) { false },
                    discoveredCount = 2,
                    totalSectors = 5,
                    exploredPercent = 40
                ),
                minimapBlips = listOf(
                    MinimapBlip(nx = 0.12f, ny = 0.22f, isOffscreen = true)
                )
            )
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    GameHud(hud = activeHud, onPause = { pauseClicks++ })
                    ControlsOverlay(
                        hud = activeHud,
                        movementMode = MovementControlMode.FIXED_JOYSTICK,
                        shootingMode = ShootingControlMode.MANUAL,
                        onMoveChange = { _, _ -> },
                        onFiringChange = {},
                        onDash = { dashClicks++ },
                        onGrenade = { grenadeClicks++ },
                        onSwitchWeapon = { reloadClicks++ }
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        // Redundant legacy labels must NOT be cluttering Stage 1
        assertEquals(0, composeRule.onAllNodesWithText("ENEMIES LEFT", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("CH1-S1 TIME", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("AUTO-LOCK", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("OVERCHARGE", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("+55 CR", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("RADAR", substring = true).fetchSemanticsNodes().size)

        // Core icon-first elements & accessibility labels are present
        composeRule.onNodeWithTag("stage1_minimal_hud").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_stage_time").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_enemies_remaining").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_score_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_stage1_recon").assertIsDisplayed()
        composeRule.onNodeWithTag("stage1_tactical_minimap").assertIsDisplayed()
        composeRule.onNodeWithTag("stage1_minimap_offscreen_count").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Health: 85 of 100").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Armor shield: 30 of 50").assertIsDisplayed()

        // Contextual pills are hidden when inactive
        assertEquals(0, composeRule.onAllNodesWithTag("hud_combo_pill").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("hud_overcharge_pill").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("hud_reload_indicator").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("hud_objective_detail_popup").fetchSemanticsNodes().size)

        // Tapping objective reveals full mission description contextually
        composeRule.onNodeWithTag("hud_mission_objective")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_objective_detail_popup").assertIsDisplayed()
        composeRule.onNodeWithText("Neutralize 26 desert hostiles across the perimeter.").assertIsDisplayed()

        // Zero "PAUSE" text anywhere; accessible Pause button with 48dp target + compact top-aligned 36dp visual beside minimap
        assertEquals(0, composeRule.onAllNodesWithText("PAUSE", ignoreCase = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithContentDescription("Pause game").assertIsDisplayed()
        val pauseVisualBounds = composeRule.onNodeWithTag("stage1_pause_visual", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val minimapBounds = composeRule.onNodeWithTag("stage1_tactical_minimap")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Compact pause visual (${pauseVisualBounds.width}) should stay <= 38px at 1x density",
            pauseVisualBounds.width <= 38f && pauseVisualBounds.height <= 38f
        )
        assertTrue(
            "Pause visual top (${pauseVisualBounds.top}) must align precisely with minimap top (${minimapBounds.top})",
            kotlin.math.abs(pauseVisualBounds.top - minimapBounds.top) <= 1.5f
        )
        assertTrue(
            "Comfortable gap between pause visual (${pauseVisualBounds.right}) and minimap (${minimapBounds.left})",
            minimapBounds.left - pauseVisualBounds.right >= 8f
        )

        // Touch targets and controls remain functional
        composeRule.onNodeWithTag("hud_pause_button")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithTag("dash_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithTag("grenade_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithTag("weapon_reload_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithTag("move_joystick").assertIsDisplayed()
        composeRule.onNodeWithTag("manual_fire_button").assertIsDisplayed()

        assertEquals(1, pauseClicks)
        assertEquals(1, dashClicks)
        assertEquals(1, grenadeClicks)
        assertEquals(1, reloadClicks)

        // Contextual pills appear when active
        activeHud = activeHud.copy(
            combo = 4,
            overchargeRatio = 0.7f,
            isReloading = true,
            reloadProgress = 0.5f,
            reloadRemainingSeconds = 0.9f
        )
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hud_combo_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_overcharge_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("hud_reload_indicator").assertIsDisplayed()
    }

    @Test
    fun smallPhoneViewportRemainsReadableWithoutElementOverlap() {
        val (backdrop, hud) = buildStage1BackdropBitmap()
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
                    GameHud(hud = hud, onPause = {})
                    ControlsOverlay(
                        hud = hud,
                        movementMode = MovementControlMode.FIXED_JOYSTICK,
                        shootingMode = ShootingControlMode.MANUAL,
                        onMoveChange = { _, _ -> },
                        onFiringChange = {},
                        onDash = {},
                        onGrenade = {},
                        onSwitchWeapon = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        val leftObjBounds = composeRule.onNodeWithTag("hud_score_pill").fetchSemanticsNode().boundsInRoot
        val pauseBounds = composeRule.onNodeWithTag("hud_pause_button").fetchSemanticsNode().boundsInRoot
        val minimapBounds = composeRule.onNodeWithTag("stage1_tactical_minimap").fetchSemanticsNode().boundsInRoot
        val fireBounds = composeRule.onNodeWithTag("manual_fire_button").fetchSemanticsNode().boundsInRoot
        val joystickBounds = composeRule.onNodeWithTag("move_joystick").fetchSemanticsNode().boundsInRoot

        // Top-left cluster must not touch top-right pause/minimap
        assertTrue(
            "Top-left HUD (${leftObjBounds.right}) must stay well left of Pause (${pauseBounds.left})",
            leftObjBounds.right < pauseBounds.left - 8f
        )
        // Top-right minimap must not touch bottom-right fire button
        assertTrue(
            "Minimap bottom (${minimapBounds.bottom}) must stay above Fire button (${fireBounds.top})",
            minimapBounds.bottom < fireBounds.top - 8f
        )
        // Contextual wave banner must not overlap top-left vitals, Row 2 score pill, or pause button on 640dp small phones
        val waveBannerNodes = composeRule.onAllNodesWithTag("hud_wave_banner").fetchSemanticsNodes()
        if (waveBannerNodes.isNotEmpty()) {
            val wb = waveBannerNodes.first().boundsInRoot
            val overlapsPause = wb.right > pauseBounds.left && wb.top < pauseBounds.bottom
            assertTrue("Wave banner must not overlap pause button on 640dp", !overlapsPause)
            val topLeftRow1Right = composeRule.onNodeWithTag("hud_enemies_remaining").fetchSemanticsNode().boundsInRoot.right
            val topLeftRow1Bottom = composeRule.onNodeWithTag("hud_enemies_remaining").fetchSemanticsNode().boundsInRoot.bottom
            val overlapsRow1 = wb.left < topLeftRow1Right && wb.top < topLeftRow1Bottom
            assertTrue("Wave banner must not overlap top-left vitals row on 640dp", !overlapsRow1)
            val overlapsRow2 = wb.left < leftObjBounds.right && wb.top < leftObjBounds.bottom
            assertTrue("Wave banner must not overlap Row 2 score pill on 640dp", !overlapsRow2)
        }
        // Bottom-left joystick must not overlap weapon/reload cluster
        val reloadBounds = composeRule.onNodeWithTag("weapon_reload_button").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Joystick right (${joystickBounds.right}) must stay left of Reload button (${reloadBounds.left})",
            joystickBounds.right < reloadBounds.left - 8f
        )

        captureViewToPng(hostView, "stage1_hud_small_phone.png", maxW = 640, maxH = 360)
        assertTrue(File(outDir, "stage1_hud_small_phone.png").length() > 20_000)
        backdrop.recycle()
    }

    @Test
    fun pauseScreenDisplaysSecondaryStatisticsCleanlyWithAccessibleButtons() {
        val (_, hud) = buildStage1BackdropBitmap()
        var resumed = false
        lateinit var hostView: View

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            hostView = LocalView.current
            RhdTheme {
                PauseOverlay(
                    hud = hud,
                    movementMode = MovementControlMode.FIXED_JOYSTICK,
                    shootingMode = ShootingControlMode.MANUAL,
                    onSelectMovementMode = {},
                    onSelectShootingMode = {},
                    onResume = { resumed = true },
                    onRestart = {},
                    onStages = {},
                    onMenu = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("pause_secondary_stats").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("pause_mission_details_toggle")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pause_secondary_stats").assertIsDisplayed()
        composeRule.onNodeWithText("1850").assertIsDisplayed()
        composeRule.onNodeWithText("12 • 76%").assertIsDisplayed()
        composeRule.onNodeWithText("+65").assertIsDisplayed()
        composeRule.onNodeWithText("2/5 (42%)").assertIsDisplayed()
        composeRule.onNodeWithTag("resume_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(resumed)

        captureViewToPng(hostView, "stage1_pause_stats.png")
        assertTrue(File(outDir, "stage1_pause_stats.png").length() > 20_000)
    }

    @Test
    fun stages2To150InheritMinimalHudWithoutStage1Recon() {
        val stage2Hud = HudSnapshot(chapterNumber = 1, stageNumber = 2, stage1Exploration = null)
        composeRule.setContent {
            RhdTheme {
                GameHud(hud = stage2Hud, onPause = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("stage1_minimal_hud").assertIsDisplayed()
        composeRule.onNodeWithTag("stage1_tactical_minimap").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("hud_stage1_recon").fetchSemanticsNodes().size)
    }
}
