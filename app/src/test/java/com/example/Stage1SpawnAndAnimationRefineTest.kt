package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.core.app.ApplicationProvider
import com.example.game.BattlefieldTextureCache
import com.example.game.Bullet
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.ShootingControlMode
import com.example.game.Stage1EnvironmentTextures
import com.example.game.WeaponType
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.Stage1DesertEnvironmentRenderer
import com.example.ui.Stage1EnemyRenderer
import com.example.ui.Stage1OperatorRenderer
import com.example.ui.Stage1ProjectileRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Stage1SpawnAndAnimationRefineTest {

    private val outDir = File("build/reports/action_polish").apply { mkdirs() }

    private fun savePng(bmp: Bitmap, name: String) {
        FileOutputStream(File(outDir, name)).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 95, it)
        }
    }

    private fun assertFootprintStrictlyOffscreen(
        engine: GameEngine,
        vw: Float,
        vh: Float,
        wx: Float,
        wy: Float,
        kind: EnemyKind,
        label: String
    ) {
        val sx = engine.worldToScreenX(wx, engine.cameraX + engine.shakeOffsetX)
        val sy = engine.worldToScreenY(wy, engine.cameraY + engine.shakeOffsetY)
        val scale = engine.worldScale.coerceAtLeast(0.1f)
        val padPx = (engine.stage1VisualFootprintRadius(kind) + engine.stage1OffscreenSafetyMargin) * scale
        val anyFootprintPixelOnScreen =
            (sx + padPx > 0f) && (sx - padPx < vw) && (sy + padPx > 0f) && (sy - padPx < vh)
        assertFalse(
            "[$label] ${kind.name} visual footprint overlaps viewport at world=($wx,$wy) screen=($sx,$sy) padPx=$padPx vw=$vw vh=$vh",
            anyFootprintPixelOnScreen
        )
        assertTrue(
            "[$label] isPointOffscreenForStage1 must return true for (${kind.name}) at ($wx,$wy)",
            engine.isPointOffscreenForStage1(wx, wy, kind)
        )
    }

    @Test
    fun stage1AllSpawnsStayOffscreenWithFullFootprintAcrossResolutionsZoomsAndEdgesAndStageCompletes() {
        val configs = listOf(
            Triple("phone_land", 1280f, 720f) to 1.15f,
            Triple("wide_phone", 2400f, 1080f) to 1.15f,
            Triple("portrait_phone", 1080f, 2400f) to 1.15f,
            Triple("tablet_land", 2560f, 1600f) to 0.90f,
            Triple("zoomed_in", 1280f, 720f) to 1.60f
        )

        for ((res, zoom) in configs) {
            val (label, vw, vh) = res
            val engine = GameEngine()
            engine.updateViewport(vw, vh, density = if (vw > 2000f) 2.5f else 1.5f)
            engine.stage1CameraZoomMultiplier = zoom
            engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            engine.shootingMode = ShootingControlMode.MANUAL
            engine.isFiringInput = false

            val seenIds = HashSet<Int>()
            val prevPositions = HashMap<Int, Pair<Float, Float>>()
            val spawnedEdges = HashSet<String>()
            var checkedSpawns = 0
            val dt = 0.05f
            var t = 0f

            // Full 4-wave playthrough with continuous player motion across all directions + dynamic aim look-ahead
            var steps = 0
            while (!engine.isPlayerCelebrating && !engine.isStageClear && steps < 9000) {
                t += dt
                engine.player.invulnTimer = 2f
                engine.player.hp = engine.player.maxHp

                engine.moveInputX = cos(t * 0.65f)
                engine.moveInputY = sin(t * 0.90f)
                engine.player.aimAngle = (t * 1.35f) % (2f * PI.toFloat())

                if (steps > 90 && steps % 18 == 0 && engine.enemies.isNotEmpty()) {
                    for (enemy in engine.enemies) {
                        enemy.hp = -999f
                    }
                }

                engine.step(dt)
                steps++

                for (e in engine.enemies) {
                    val prev = prevPositions[e.id]
                    if (prev != null && e.hp > 0f) {
                        val stepJump = hypot(e.x - prev.first, e.y - prev.second)
                        assertTrue(
                            "[$label] Enemy id=${e.id} kind=${e.kind} teleported $stepJump units in 1 step",
                            stepJump < 65f
                        )
                    }
                    prevPositions[e.id] = e.x to e.y

                    if (seenIds.add(e.id)) {
                        checkedSpawns++
                        assertFootprintStrictlyOffscreen(engine, vw, vh, e.x, e.y, e.kind, "$label/wave${e.waveTier}")
                        // Verify clear of obstacles and world borders
                        assertTrue(e.x in 65f..(engine.worldWidth - 65f) && e.y in 65f..(engine.worldHeight - 65f))
                        if (!e.kind.flies) {
                            for (o in engine.obstacles) {
                                if (o.destructible && o.hp <= 0f) continue
                                val nx = e.x.coerceIn(o.x, o.x + o.w)
                                val ny = e.y.coerceIn(o.y, o.y + o.h)
                                assertTrue(
                                    "[$label] ${e.kind} spawned overlapping obstacle id=${o.id}",
                                    hypot(e.x - nx, e.y - ny) >= e.kind.radius - 3.5f
                                )
                            }
                        }

                        val scale = engine.worldScale.coerceAtLeast(0.1f)
                        val halfW = (vw * 0.5f) / scale
                        val halfH = (vh * 0.5f) / scale
                        if (e.x < engine.cameraX - halfW) spawnedEdges += "LEFT"
                        if (e.x > engine.cameraX + halfW) spawnedEdges += "RIGHT"
                        if (e.y < engine.cameraY - halfH) spawnedEdges += "TOP"
                        if (e.y > engine.cameraY + halfH) spawnedEdges += "BOTTOM"
                    }
                }
            }

            assertTrue("[$label] Stage 1 should complete cleanly (steps=$steps)", engine.isPlayerCelebrating || engine.isStageClear)
            assertEquals("[$label] Exact scheduled Stage 1 enemy quota (48) must spawn", 48, checkedSpawns)
            assertEquals("[$label] Exact scheduled total waveSpawnedCount must be 48", 48, (1..4).sumOf { engine.waveSpawnedCount(it) })
            assertEquals("[$label] Spawns should arrive from all 4 viewport edges (got $spawnedEdges)", 4, spawnedEdges.size)
        }
    }

    @Test
    fun stage1ValidatesEveryEnemyKindCornerEdgeAndCameraShake() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 1.5f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        // Configurable safety margin verification
        assertEquals(GameEngine.DEFAULT_STAGE1_OFFSCREEN_SAFETY_MARGIN, engine.stage1OffscreenSafetyMargin, 0.01f)
        engine.stage1OffscreenSafetyMargin = 110f
        assertEquals(110f, engine.stage1OffscreenSafetyMargin, 0.01f)

        // Test every EnemyKind at center + all 4 corners + all 4 edges + extreme camera shake
        val cornerAndEdgeAnchors = listOf(
            "center" to (2100f to 1500f),
            "corner_nw" to (110f to 110f),
            "corner_ne" to (4090f to 110f),
            "corner_sw" to (110f to 2890f),
            "corner_se" to (4090f to 2890f),
            "edge_w" to (110f to 1500f),
            "edge_e" to (4090f to 1500f),
            "edge_n" to (2100f to 110f),
            "edge_s" to (2100f to 2890f)
        )

        for ((anchorName, pos) in cornerAndEdgeAnchors) {
            engine.player.x = pos.first
            engine.player.y = pos.second
            engine.player.aimAngle = 0.6f
            // Force camera settle
            repeat(30) { engine.step(0.03f) }

            for (kind in EnemyKind.entries) {
                val spot = engine.tryFindValidStage1OffscreenSpawn(kind)
                assertNotNull("Expected valid off-screen spot for ${kind.name} at $anchorName", spot)
                spot!!
                assertFootprintStrictlyOffscreen(engine, 1280f, 720f, spot.first, spot.second, kind, "$anchorName/${kind.name}")
                val pad = max(70f, kind.radius + 16f)
                assertTrue(
                    "Spawn (${spot.first}, ${spot.second}) out of world bounds for ${kind.name}",
                    spot.first in (pad - 0.1f)..(engine.worldWidth - pad + 0.1f) &&
                        spot.second in (pad - 0.1f)..(engine.worldHeight - pad + 0.1f)
                )
            }
        }
    }

    @Test
    fun stage1PendingSpawnsHoldOnBlockedArenaAndEnterOnlyAfterPlayerMoves() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 1.0f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.isFiringInput = false

        // Set arena compact (1340 x 880): centered player leaves 0 valid off-screen spots for any EnemyKind,
        // whereas moving to the bottom-right corner opens top & left off-screen bands for all units!
        engine.obstacles.removeAll { it.x < 900f && it.y < 650f }
        engine.player.x = 670f
        engine.player.y = 440f
        engine.overrideWorldBoundsForTesting(1340f, 880f)
        repeat(10) { engine.step(0.02f) }

        assertNull(
            "Centered player on 1340x880 arena should have NO valid offscreen spawn spot for BOSS_L1",
            engine.tryFindValidStage1OffscreenSpawn(EnemyKind.BOSS_L1)
        )
        assertNull(
            "Centered player on 1340x880 arena should have NO valid offscreen spawn spot for MORTAR",
            engine.tryFindValidStage1OffscreenSpawn(EnemyKind.MORTAR)
        )

        // Step past Wave 1 t=1.0s..2.0s while player stays dead-center: ZERO visible pop-in allowed, must wait pending!
        repeat(40) {
            engine.player.invulnTimer = 2f
            engine.step(0.05f)
        }
        assertEquals(
            "No enemies may spawn inside the visible viewport when no offscreen spot exists (got=${engine.enemies.map { "${it.kind}@(${it.x},${it.y})" }})",
            0,
            engine.enemies.size
        )
        assertTrue("Unplaceable enemies must stay pending until space opens", engine.pendingOffscreenSpawnsCount >= 2)
        val pendingCountAtStart = engine.pendingOffscreenSpawnsCount

        // Now move player smoothly into bottom-right corner so top & left off-screen bands uncover!
        engine.moveInputX = 1f
        engine.moveInputY = 1f
        var spawnedFromPending = false
        repeat(60) {
            engine.player.invulnTimer = 2f
            val beforeCount = engine.enemies.size
            engine.step(0.05f)
            if (engine.enemies.size > beforeCount) {
                spawnedFromPending = true
                for (e in engine.enemies.drop(beforeCount)) {
                    assertFootprintStrictlyOffscreen(engine, 1280f, 720f, e.x, e.y, e.kind, "retry_from_pending")
                }
            }
        }
        assertTrue("Moving player to corner should uncover offscreen space and spawn pending enemies", spawnedFromPending)
        assertTrue("Pending queue should drain once offscreen spots open", engine.pendingOffscreenSpawnsCount < pendingCountAtStart)

        // Now verify impossibly small map (viewport > entire map): never spawns visibly, and never deadlocks wave completion
        val tinyEngine = GameEngine()
        tinyEngine.updateViewport(1280f, 720f, 1.0f)
        tinyEngine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        tinyEngine.overrideWorldBoundsForTesting(900f, 540f)
        assertFalse(tinyEngine.isStage1OffscreenGeometricallyPossible(EnemyKind.BOSS_L1))
        repeat(800) {
            tinyEngine.player.invulnTimer = 2f
            tinyEngine.step(0.05f)
            assertEquals("Impossible tiny map must NEVER spawn enemies inside viewport", 0, tinyEngine.enemies.size)
        }
        // Pending impossible units should resolve cleanly after Wave 1 finishes & deadlock grace elapses
        assertEquals(0, tinyEngine.pendingOffscreenSpawnsCount)
        assertTrue(tinyEngine.buildHudSnapshot().waitingForNextWave)
    }

    @Test
    fun stage1OffscreenArrivalAndNaturalMovementScreenshotsAndStage2Isolation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bTex = BattlefieldTextureCache.getOrLoad(context)
        Stage1EnvironmentTextures.getOrLoad(context)

        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 1.5f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.isFiringInput = false

        // Step to t = 1.05s: Vanguard units spawned strictly OFF-SCREEN; opening screen is clean
        repeat(21) {
            engine.player.invulnTimer = 2f
            engine.step(0.05f)
        }
        assertTrue("Wave 1 vanguard should exist at t=1.05s", engine.enemies.size >= 2)
        for (e in engine.enemies) {
            assertFootprintStrictlyOffscreen(engine, 1280f, 720f, e.x, e.y, e.kind, "t=1.05s")
        }
        val frameT1 = renderMiniViewport(engine, context, bTex, "t=1.05s: SPAWNED OFFSCREEN")

        // Step to t = 2.60s: Units approaching viewport edge naturally
        repeat(31) {
            engine.player.invulnTimer = 2f
            engine.step(0.05f)
        }
        val frameT2 = renderMiniViewport(engine, context, bTex, "t=2.60s: ENTERING EDGE")

        // Step to t = 4.40s: Units rolled naturally into view
        repeat(36) {
            engine.player.invulnTimer = 2f
            engine.step(0.05f)
        }
        val frameT3 = renderMiniViewport(engine, context, bTex, "t=4.40s: IN VIEWPORT")

        // Step to t = 5.60s: Active desert engagement
        repeat(24) {
            engine.player.invulnTimer = 2f
            engine.step(0.05f)
        }
        val frameT4 = renderMiniViewport(engine, context, bTex, "t=5.60s: LIVE COMBAT")

        val strip = Bitmap.createBitmap(1280, 360, Bitmap.Config.ARGB_8888)
        val sc = Canvas(strip)
        listOf(frameT1, frameT2, frameT3, frameT4).forEachIndexed { i, bmp ->
            sc.drawBitmap(bmp, i * 320f, 0f, null)
            bmp.recycle()
        }
        savePng(strip, "stage1_offscreen_to_entry_strip.png")
        strip.recycle()

        // Restrained muzzle/hit flash polish shot
        Stage1OperatorRenderer.resetVisualMotion()
        Stage1EnemyRenderer.resetVisualMotion()
        Stage1ProjectileRenderer.resetEffects()
        engine.enemies.clear()
        engine.player.weapon = WeaponType.M4A1
        engine.player.muzzleFlashTimer = 0.055f
        engine.player.shootAnimTimer = 0.18f
        engine.player.recoilOffset = 3.5f
        engine.enemies += EnemyEntity(
            id = 701, kind = EnemyKind.RIFLEMAN,
            x = engine.player.x + 210f, y = engine.player.y - 45f,
            hp = 60f, maxHp = 80f, aimAngle = PI.toFloat(), bodyAngle = PI.toFloat(),
            fireTimer = 0.5f, muzzleFlashTimer = 0.075f, hitFlash = 0.35f
        )
        engine.enemies += EnemyEntity(
            id = 702, kind = EnemyKind.BOSS_L1,
            x = engine.player.x + 280f, y = engine.player.y + 70f,
            hp = 190f, maxHp = 220f, aimAngle = PI.toFloat() + 0.1f, bodyAngle = PI.toFloat(),
            fireTimer = 0.9f, muzzleFlashTimer = 0.075f
        )
        engine.bullets.clear()
        engine.bullets += Bullet(engine.player.x + 110f, engine.player.y + 12f, engine.player.x + 95f, engine.player.y + 12f, 900f, 0f, 24f, true, 1f, 0, 4.0f, originX = engine.player.x + 30f, originY = engine.player.y + 10f)
        engine.bullets += Bullet(engine.player.x + 165f, engine.player.y - 40f, engine.player.x + 175f, engine.player.y - 40f, -470f, 0f, 10f, false, 1f, 1, 4.5f, originX = engine.player.x + 200f, originY = engine.player.y - 40f)
        val polishShot = renderMiniViewport(engine, context, bTex, "STAGE 1 RESTRAINED FLASH & GLOW", w = 960, h = 540)
        savePng(polishShot, "stage1_restrained_flash_combat.png")
        polishShot.recycle()

        // Confirm Stage 2 isolation
        val stage2 = GameEngine()
        stage2.updateViewport(1280f, 720f, 1.5f)
        stage2.startStage(CampaignData.getStage(1), Difficulty.VETERAN)
        repeat(30) {
            stage2.player.invulnTimer = 2f
            stage2.step(0.05f)
        }
        assertTrue(stage2.enemies.isNotEmpty())
        assertFalse(Stage1DesertEnvironmentRenderer.matches(stage2.currentStage))

        assertTrue(File(outDir, "stage1_offscreen_to_entry_strip.png").length() > 8_000)
        assertTrue(File(outDir, "stage1_restrained_flash_combat.png").length() > 8_000)
    }

    private fun renderMiniViewport(
        engine: GameEngine,
        context: Context,
        bTex: com.example.game.BattlefieldTextures,
        label: String,
        w: Int = 320,
        h: Int = 360
    ): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val scale = if (w >= 900) engine.worldScale.coerceAtLeast(0.1f) else (w / 1280f) * engine.worldScale.coerceAtLeast(0.1f)
        val camX = engine.cameraX + engine.shakeOffsetX
        val camY = engine.cameraY + engine.shakeOffsetY
        val halfW = (w * 0.5f) / scale
        val halfH = (h * 0.5f) / scale
        val vL = camX - halfW
        val vT = camY - halfH
        val vR = camX + halfW
        val vB = camY + halfH

        c.drawColor(0xFF0E1115.toInt())
        c.save()
        c.translate(w * 0.5f, h * 0.5f)
        c.scale(scale, scale)
        c.translate(-camX, -camY)
        BattlefieldNativeRenderer.drawWorldTerrain(c, engine, bTex, GraphicsPreset.HIGH, viewL = vL, viewT = vT, viewR = vR, viewB = vB)
        Stage1DesertEnvironmentRenderer.drawObstaclesLayer(c, context, engine, bTex, GraphicsPreset.HIGH, vL, vT, vR, vB)
        Stage1DesertEnvironmentRenderer.drawObstacleDetailsLayer(c, context, engine, bTex, GraphicsPreset.HIGH, vL, vT, vR, vB)
        for (e in engine.enemies) {
            Stage1EnemyRenderer.drawStage1Enemy(c, e, engine.worldTime, GraphicsPreset.HIGH)
        }
        Stage1OperatorRenderer.drawOperatorPlayer(c, engine, 0f, GraphicsPreset.HIGH)
        Stage1ProjectileRenderer.drawStage1Projectiles(c, engine, GraphicsPreset.HIGH)
        c.restore()

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(185, 14, 18, 22) }
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (w >= 900) 18f else 12.5f
            isFakeBoldText = true
        }
        c.drawRoundRect(RectF(8f, 8f, w - 8f, if (w >= 900) 42f else 34f), 6f, 6f, bg)
        c.drawText(label, 14f, if (w >= 900) 31f else 25f, tp)
        return bmp
    }
}
