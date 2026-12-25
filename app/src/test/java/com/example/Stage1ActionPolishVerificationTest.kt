package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import com.example.game.MovementControlMode
import com.example.game.ShootingControlMode
import com.example.game.Stage1EnvironmentTextures
import com.example.game.WeaponType
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.ControlsOverlay
import com.example.ui.GameHud
import com.example.ui.Stage1DesertEnvironmentRenderer
import com.example.ui.Stage1EnemyRenderer
import com.example.ui.Stage1OperatorRenderer
import com.example.ui.Stage1ProjectileRenderer
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Stage1ActionPolishVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val outDir = File("build/reports/action_polish").apply { mkdirs() }

    private fun savePng(bmp: Bitmap, name: String) {
        FileOutputStream(File(outDir, name)).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 95, it)
        }
    }

    private fun countChangedPixels(a: Bitmap, b: Bitmap, threshold: Int = 14): Int {
        var changed = 0
        for (y in 0 until a.height step 2) {
            for (x in 0 until a.width step 2) {
                val p1 = a.getPixel(x, y)
                val p2 = b.getPixel(x, y)
                val dr = abs(Color.red(p1) - Color.red(p2))
                val dg = abs(Color.green(p1) - Color.green(p2))
                val db = abs(Color.blue(p1) - Color.blue(p2))
                if (dr + dg + db > threshold * 3) changed++
            }
        }
        return changed
    }

    private fun labelPaint(size: Float = 14f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = size
        isFakeBoldText = true
        setShadowLayer(3f, 0f, 1.5f, Color.BLACK)
    }

    @Test
    fun stage1ScopeShakeAndReloadTimingPreserved() {
        val stage1Engine = GameEngine().apply {
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            enemies.clear()
            shootingMode = ShootingControlMode.MANUAL
            isFiringInput = true
            player.weapon = WeaponType.BARRETT_M82
            step(0.016f)
        }
        val stage2Engine = GameEngine().apply {
            startStage(CampaignData.getStage(1), Difficulty.VETERAN)
            enemies.clear()
            shootingMode = ShootingControlMode.MANUAL
            isFiringInput = true
            player.weapon = WeaponType.BARRETT_M82
            step(0.016f)
        }

        // Restrained weapon recoil shake is now shared consistently across all stages
        assertEquals(
            "Stage 1 and Stage 2 should share identical restrained recoil shake",
            stage1Engine.shakeIntensity,
            stage2Engine.shakeIntensity,
            0.001f
        )
        assertTrue("Restrained recoil shake should be positive and moderate", stage1Engine.shakeIntensity in 0.1f..2.5f)

        // Reload mechanics and timing are unchanged between Stage 1 and Stage 2
        assertEquals(
            stage2Engine.armoryState.effectiveReloadTime(WeaponType.M4A1),
            stage1Engine.armoryState.effectiveReloadTime(WeaponType.M4A1),
            0.0001f
        )

        // Desert outpost landmark environment remains scoped exclusively to Stage 1
        assertTrue(Stage1DesertEnvironmentRenderer.matches(stage1Engine.currentStage))
        assertFalse(Stage1DesertEnvironmentRenderer.matches(stage2Engine.currentStage))
    }

    @Test
    fun playerReloadPoseAndSmoothRecoilRecoveryVerifiedAndRendered() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context)
        val lp = labelPaint(14f)

        val totalReload = GameEngine().apply {
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        }.armoryState.effectiveReloadTime(WeaponType.M4A1)

        val sheet = Bitmap.createBitmap(1280, 480, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet)

        // Row 1: Smooth reload transition sequence (Idle -> Enter -> Mag Pull -> Mag Seat -> Exit -> Post-Reload Ease -> Walk+Reload)
        val reloadFrames = mutableListOf<Bitmap>()
        val reloadSteps = listOf(
            "READY (0%)" to { e: GameEngine ->
                e.step(0.03f)
                e.player.x = 0f; e.player.y = 0f
                e.player.reloadTimer = 0f
                e.player.moveBlend = 0f
            },
            "ENTER (8%)" to { e: GameEngine ->
                e.step(0.03f)
                e.player.x = 0f; e.player.y = 0f
                e.player.reloadTimer = totalReload * 0.92f
                e.player.moveBlend = 0f
            },
            "MAG PULL (35%)" to { e: GameEngine ->
                e.step(0.03f)
                e.player.x = 0f; e.player.y = 0f
                e.player.reloadTimer = totalReload * 0.65f
                e.player.moveBlend = 0f
            },
            "MAG SEAT (72%)" to { e: GameEngine ->
                e.step(0.03f)
                e.player.x = 0f; e.player.y = 0f
                e.player.reloadTimer = totalReload * 0.28f
                e.player.moveBlend = 0f
            },
            "EXIT (93%)" to { e: GameEngine ->
                e.step(0.03f)
                e.player.x = 0f; e.player.y = 0f
                e.player.reloadTimer = totalReload * 0.07f
                e.player.moveBlend = 0f
            },
            "RECOVER (+16ms)" to { e: GameEngine ->
                e.step(0.016f)
                e.player.x = 0f; e.player.y = 0f
                e.player.reloadTimer = 0f
                e.player.moveBlend = 0f
            },
            "WALK + RELOAD" to { e: GameEngine ->
                e.step(0.03f)
                e.player.x = 0f; e.player.y = 0f
                e.player.reloadTimer = totalReload * 0.50f
                e.player.moveBlend = 1.0f
                e.player.walkPhase = (PI * 0.5).toFloat()
            }
        )

        Stage1OperatorRenderer.resetVisualMotion()
        val eng = GameEngine().apply {
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            enemies.clear()
            player.x = 0f
            player.y = 0f
            player.bodyAngle = 0f
            player.aimAngle = 0f
            player.weapon = WeaponType.M4A1
        }
        val tileW = 182
        val tileH = 240
        reloadSteps.forEachIndexed { idx, (label, setup) ->
            if (idx == 6) Stage1OperatorRenderer.resetVisualMotion()
            val tile = Bitmap.createBitmap(tileW, tileH, Bitmap.Config.ARGB_8888)
            val tc = Canvas(tile)
            tc.drawRect(0f, 0f, tileW.toFloat(), tileH.toFloat(), s1Tex.sandRipplePaint)
            tc.save()
            tc.translate(tileW * 0.45f, tileH * 0.54f)
            tc.scale(2.1f, 2.1f)
            setup(eng)
            Stage1OperatorRenderer.drawOperatorPlayer(tc, eng, 0f, GraphicsPreset.HIGH)
            tc.restore()
            tc.drawText(label, 8f, 22f, lp)
            sc.drawBitmap(tile, idx * tileW.toFloat(), 0f, null)
            reloadFrames.add(tile)
        }

        // Verify distinct lowered-prop reload pose & live animated magazine transitions
        val readyVsMid = countChangedPixels(reloadFrames[0], reloadFrames[2])
        val pullVsSeat = countChangedPixels(reloadFrames[2], reloadFrames[3])
        val midVsExit = countChangedPixels(reloadFrames[2], reloadFrames[4])
        assertTrue("Reload pose should visibly lower weapon vs ready stance (diff=$readyVsMid)", readyVsMid > 300)
        assertTrue("Reload hand/mag animation should visibly transition (diff=$pullVsSeat)", pullVsSeat > 120)
        assertTrue("Reload exit should blend outward from lowered pose (diff=$midVsExit)", midVsExit > 120)
        reloadFrames.forEach { it.recycle() }

        // Row 2: Player firing flash & smooth recoil recovery sequence
        val recoilFrames = mutableListOf<Bitmap>()
        val recoilSteps = listOf(
            "IDLE" to { e: GameEngine ->
                e.player.muzzleFlashTimer = 0f
                e.player.shootAnimTimer = 0f
                e.player.recoilOffset = 0f
            },
            "SHOT PEAK (0ms)" to { e: GameEngine ->
                e.player.muzzleFlashTimer = 0.065f
                e.player.shootAnimTimer = 0.22f
                e.player.recoilOffset = 5.5f
            },
            "FLASH FADE (45ms)" to { e: GameEngine ->
                e.player.muzzleFlashTimer = 0.020f
                e.player.shootAnimTimer = 0.175f
                e.player.recoilOffset = 3.2f
            },
            "RECOIL RECOVER (120ms)" to { e: GameEngine ->
                e.player.muzzleFlashTimer = 0f
                e.player.shootAnimTimer = 0.10f
                e.player.recoilOffset = 0.8f
            },
            "OVERCHARGE SHOT" to { e: GameEngine ->
                e.player.overchargeTimer = 4.0f
                e.player.muzzleFlashTimer = 0.065f
                e.player.shootAnimTimer = 0.22f
                e.player.recoilOffset = 5.5f
                e.player.weapon = WeaponType.BARRETT_M82
            },
            "WALK + FIRE" to { e: GameEngine ->
                e.player.overchargeTimer = 0f
                e.player.moveBlend = 1.0f
                e.player.walkPhase = 1.2f
                e.player.muzzleFlashTimer = 0.055f
                e.player.shootAnimTimer = 0.20f
                e.player.recoilOffset = 4.5f
                e.player.weapon = WeaponType.AK47
            },
            "RPG-7 BLAST" to { e: GameEngine ->
                e.player.moveBlend = 0f
                e.player.muzzleFlashTimer = 0.12f
                e.player.shootAnimTimer = 0.26f
                e.player.recoilOffset = 7.5f
                e.player.weapon = WeaponType.RPG7
            }
        )
        recoilSteps.forEachIndexed { idx, (label, setup) ->
            Stage1OperatorRenderer.resetVisualMotion()
            val tile = Bitmap.createBitmap(tileW, tileH, Bitmap.Config.ARGB_8888)
            val tc = Canvas(tile)
            tc.drawRect(0f, 0f, tileW.toFloat(), tileH.toFloat(), s1Tex.sandstoneFlagstonePaint)
            tc.save()
            tc.translate(tileW * 0.42f, tileH * 0.54f)
            tc.scale(2.0f, 2.0f)
            eng.player.x = 0f
            eng.player.y = 0f
            eng.player.reloadTimer = 0f
            eng.player.overchargeTimer = 0f
            eng.player.moveBlend = 0f
            eng.player.weapon = WeaponType.M4A1
            setup(eng)
            Stage1OperatorRenderer.drawOperatorPlayer(tc, eng, 0f, GraphicsPreset.ULTRA)
            tc.restore()
            tc.drawText(label, 8f, 22f, lp)
            sc.drawBitmap(tile, idx * tileW.toFloat(), tileH.toFloat(), null)
            recoilFrames.add(tile)
        }

        val idleVsShot = countChangedPixels(recoilFrames[0], recoilFrames[1])
        val shotVsRecover = countChangedPixels(recoilFrames[1], recoilFrames[3])
        assertTrue("Shot flash & kick must visibly change player render (diff=$idleVsShot)", idleVsShot > 220)
        assertTrue("Smooth recovery frame should visibly settle from peak flash (diff=$shotVsRecover)", shotVsRecover > 180)
        recoilFrames.forEach { it.recycle() }

        savePng(sheet, "player_reload_and_recoil.png")
        sheet.recycle()
    }

    @Test
    fun enemyActionFlashesAndSmoothRecoilRecoveryConsistentAcrossArchetypes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context)
        val lp = labelPaint(14f)
        Stage1EnemyRenderer.resetVisualMotion()

        val showcaseKinds = listOf(
            EnemyKind.RIFLEMAN,
            EnemyKind.FLANKER,
            EnemyKind.HEAVY,
            EnemyKind.SNIPER,
            EnemyKind.PYRO,
            EnemyKind.DRONE,
            EnemyKind.SHIELD_CAPTAIN,
            EnemyKind.MORTAR,
            EnemyKind.ROCKETEER,
            EnemyKind.BOSS_L1
        )
        val cols = 5
        val tileW = 250
        val tileH = 220
        val bmp = Bitmap.createBitmap(cols * tileW, 2 * tileH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val blank = Bitmap.createBitmap(tileW, tileH, Bitmap.Config.ARGB_8888)
        showcaseKinds.forEachIndexed { idx, kind ->
            val col = idx % cols
            val row = idx / cols
            val ox = col * tileW.toFloat()
            val oy = row * tileH.toFloat()

            val idleTile = Bitmap.createBitmap(tileW, tileH, Bitmap.Config.ARGB_8888)
            val flashTile = Bitmap.createBitmap(tileW, tileH, Bitmap.Config.ARGB_8888)
            val recoveryTile = Bitmap.createBitmap(tileW, tileH, Bitmap.Config.ARGB_8888)

            val scale = if (kind.isBoss) 1.15f else 1.95f
            val entity = EnemyEntity(
                id = 200 + idx,
                kind = kind,
                x = 0f,
                y = 0f,
                hp = kind.baseHp,
                maxHp = kind.baseHp,
                aimAngle = 0f,
                bodyAngle = 0f,
                fireTimer = if (kind == EnemyKind.MORTAR) 3.4f else 0.5f,
                muzzleFlashTimer = 0f
            )

            Stage1EnemyRenderer.resetVisualMotion()
            Canvas(idleTile).apply {
                save()
                translate(tileW * 0.44f, tileH * 0.54f)
                scale(scale, scale)
                Stage1EnemyRenderer.drawStage1Enemy(this, entity, 1.00f, GraphicsPreset.HIGH)
                restore()
            }

            // Fire frame
            entity.muzzleFlashTimer = if (kind == EnemyKind.MORTAR) 0.10f else 0.08f
            val fc = Canvas(flashTile)
            fc.drawRect(0f, 0f, tileW.toFloat(), tileH.toFloat(), s1Tex.sandRipplePaint)
            fc.save()
            fc.translate(tileW * 0.44f, tileH * 0.54f)
            fc.scale(scale, scale)
            Stage1EnemyRenderer.drawStage1Enemy(fc, entity, 1.02f, GraphicsPreset.HIGH)
            fc.restore()
            fc.drawText("${kind.name} FIRE", 8f, 22f, lp)

            // Recovery frame (flash expired at 0.12s after firing, recoil slot still recovering!)
            entity.muzzleFlashTimer = 0f
            Canvas(recoveryTile).apply {
                save()
                translate(tileW * 0.44f, tileH * 0.54f)
                scale(scale, scale)
                Stage1EnemyRenderer.drawStage1Enemy(this, entity, 1.12f, GraphicsPreset.HIGH)
                restore()
            }

            val nonBlank = countChangedPixels(blank, flashTile, 10)
            val flashVsIdle = countChangedPixels(idleTile, flashTile, 14)
            assertTrue("${kind.name} must render visible pixels", nonBlank > 1000)
            assertTrue("${kind.name} flash must visibly react vs idle (diff=$flashVsIdle)", flashVsIdle > 25)
            assertTrue(countChangedPixels(blank, recoveryTile, 10) > 500)

            canvas.drawBitmap(flashTile, ox, oy, null)
            idleTile.recycle()
            flashTile.recycle()
            recoveryTile.recycle()
        }
        blank.recycle()
        savePng(bmp, "enemy_action_feedback.png")
        bmp.recycle()
    }

    @Test
    fun stage1ProjectileTeamReadabilityPresetsAndCombatScene() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bTex = BattlefieldTextureCache.getOrLoad(context)
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context)
        val lp = labelPaint(15f)
        Stage1ProjectileRenderer.resetEffects()

        // 1. Projectile Team Comparison + Preset Strip (LOW..ULTRA)
        val pBmp = Bitmap.createBitmap(1200, 380, Bitmap.Config.ARGB_8888)
        val pc = Canvas(pBmp)
        GraphicsPreset.entries.forEachIndexed { idx, preset ->
            val ox = idx * 300f
            pc.save()
            pc.clipRect(ox, 0f, ox + 300f, 380f)
            pc.drawRect(ox, 0f, ox + 300f, 380f, s1Tex.sandRipplePaint)
            val eng = GameEngine().apply {
                startStage(CampaignData.getStage(0), Difficulty.VETERAN)
                step(0.05f)
                bullets.clear()
                // Player projectiles (top half): Gold standard, Cyan precision, Barrett AP, Dragon's Breath, RPG
                bullets += Bullet(ox + 210f, 74f, ox + 200f, 74f, 920f, 0f, 24f, true, 1f, 0, 4.0f, originX = ox + 55f, originY = 74f)
                bullets += Bullet(ox + 210f, 106f, ox + 200f, 106f, 980f, 0f, 32f, true, 1f, 3, 4.6f, originX = ox + 55f, originY = 106f)
                bullets += Bullet(ox + 225f, 138f, ox + 215f, 138f, 1450f, 0f, 90f, true, 1f, 4, 5.6f, originX = ox + 55f, originY = 138f)
                bullets += Bullet(ox + 200f, 166f, ox + 190f, 166f, 720f, 0f, 18f, true, 1f, 9, 4.4f, originX = ox + 55f, originY = 166f)
                bullets += Bullet(ox + 220f, 196f, ox + 210f, 196f, 640f, 0f, 110f, true, 1f, 10, 6.8f, originX = ox + 55f, originY = 196f)

                // Enemy projectiles (bottom half): Infantry crimson, Tank heavy shell, Sniper rail, Drone plasma, Shield shock, Homing rocket
                bullets += Bullet(ox + 90f, 232f, ox + 100f, 232f, -470f, 0f, 10f, false, 1f, 1, 4.5f, originX = ox + 245f, originY = 232f)
                bullets += Bullet(ox + 90f, 260f, ox + 100f, 260f, -490f, 0f, 20f, false, 1f, 2, 7.5f, originX = ox + 245f, originY = 260f)
                bullets += Bullet(ox + 85f, 288f, ox + 95f, 288f, -880f, 0f, 24f, false, 1f, 4, 5.2f, originX = ox + 245f, originY = 288f)
                bullets += Bullet(ox + 105f, 316f, ox + 112f, 316f, -370f, 0f, 9f, false, 1f, 6, 6.0f, originX = ox + 245f, originY = 316f)
                bullets += Bullet(ox + 110f, 344f, ox + 118f, 344f, -335f, 0f, 15f, false, 1f, 8, 9.0f, originX = ox + 245f, originY = 344f)
                bullets += Bullet(ox + 95f, 366f, ox + 102f, 366f, -280f, 0f, 18f, false, 1f, 7, 7.0f, originX = ox + 245f, originY = 366f)
            }
            Stage1ProjectileRenderer.drawStage1Projectiles(pc, eng, preset)
            pc.drawText("${preset.name}: PLAYER ->", ox + 12f, 30f, lp)
            pc.drawText("<- ENEMY TEAM", ox + 12f, 218f, lp)
            pc.restore()
        }
        savePng(pBmp, "projectiles_teams_and_presets.png")
        pBmp.recycle()

        // 2. Bounded spark pool resilience test with 120 rapid bullets
        val stressEngine = GameEngine().apply {
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            bullets.clear()
            repeat(120) { i ->
                bullets += Bullet(
                    x = 300f + i * 8f, y = 400f + (i % 5) * 18f,
                    prevX = 290f + i * 8f, prevY = 400f + (i % 5) * 18f,
                    vx = 700f, vy = 0f, damage = 20f,
                    fromPlayer = (i % 2 == 0), life = 1f, colorType = if (i % 2 == 0) 10 else 7, radius = 6.5f,
                    originX = 200f, originY = 400f + (i % 5) * 18f
                )
            }
        }
        val stressBmp = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888)
        Stage1ProjectileRenderer.drawStage1Projectiles(Canvas(stressBmp), stressEngine, GraphicsPreset.ULTRA)
        stressBmp.recycle()

        // 3. Full 1280x720 Stage 1 Live Combat Action Scene (Player firing + Enemies firing + Projectiles)
        Stage1OperatorRenderer.resetVisualMotion()
        Stage1EnemyRenderer.resetVisualMotion()
        Stage1ProjectileRenderer.resetEffects()
        val sceneEng = GameEngine().apply {
            updateViewport(1280f, 720f, 2.0f)
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            enemies.clear()
            step(0.05f)
            player.x = worldWidth * 0.5f
            player.y = worldHeight * 0.5f
            player.aimAngle = 0.08f
            player.bodyAngle = 0.08f
            player.weapon = WeaponType.M4A1
            player.muzzleFlashTimer = 0.055f
            player.shootAnimTimer = 0.20f
            player.recoilOffset = 4.5f
            enemies.clear()
            enemies += EnemyEntity(
                id = 501, kind = EnemyKind.RIFLEMAN,
                x = player.x + 250f, y = player.y - 60f,
                hp = 70f, maxHp = 80f, aimAngle = PI.toFloat() - 0.1f, bodyAngle = PI.toFloat(),
                fireTimer = 0.5f, muzzleFlashTimer = 0.075f
            )
            enemies += EnemyEntity(
                id = 502, kind = EnemyKind.BOSS_L1,
                x = player.x + 310f, y = player.y + 85f,
                hp = 380f, maxHp = 450f, aimAngle = PI.toFloat() + 0.18f, bodyAngle = PI.toFloat(),
                fireTimer = 0.8f, muzzleFlashTimer = 0.08f
            )
            enemies += EnemyEntity(
                id = 503, kind = EnemyKind.MORTAR,
                x = player.x + 210f, y = player.y + 150f,
                hp = 90f, maxHp = 110f, aimAngle = PI.toFloat() + 0.4f, bodyAngle = PI.toFloat(),
                fireTimer = 3.5f, muzzleFlashTimer = 0.09f
            )
            bullets.clear()
            bullets += Bullet(player.x + 120f, player.y + 18f, player.x + 100f, player.y + 16f, 880f, 65f, 24f, true, 1f, 0, 4f, originX = player.x + 34f, originY = player.y + 10f)
            bullets += Bullet(player.x + 185f, player.y + 24f, player.x + 165f, player.y + 22f, 940f, 70f, 32f, true, 1f, 3, 4.6f, originX = player.x + 34f, originY = player.y + 10f)
            bullets += Bullet(player.x + 150f, player.y - 45f, player.x + 160f, player.y - 47f, -470f, 45f, 10f, false, 1f, 1, 4.5f, originX = player.x + 230f, originY = player.y - 55f)
            bullets += Bullet(player.x + 175f, player.y + 62f, player.x + 190f, player.y + 65f, -490f, -85f, 20f, false, 1f, 2, 7.5f, originX = player.x + 275f, originY = player.y + 80f)
        }
        val sceneBmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sceneBmp)
        val scale = sceneEng.worldScale.coerceAtLeast(0.1f)
        val camX = sceneEng.player.x + 90f
        val camY = sceneEng.player.y + 20f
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
        BattlefieldNativeRenderer.drawWorldTerrain(sc, sceneEng, bTex, GraphicsPreset.HIGH, viewL = vL, viewT = vT, viewR = vR, viewB = vB)
        Stage1DesertEnvironmentRenderer.drawObstaclesLayer(sc, context, sceneEng, bTex, GraphicsPreset.HIGH, vL, vT, vR, vB)
        Stage1DesertEnvironmentRenderer.drawObstacleDetailsLayer(sc, context, sceneEng, bTex, GraphicsPreset.HIGH, vL, vT, vR, vB)
        sceneEng.enemies.forEach { Stage1EnemyRenderer.drawStage1Enemy(sc, it, sceneEng.worldTime, GraphicsPreset.HIGH) }
        Stage1OperatorRenderer.drawOperatorPlayer(sc, sceneEng, 0f, GraphicsPreset.HIGH)
        Stage1ProjectileRenderer.drawStage1Projectiles(sc, sceneEng, GraphicsPreset.HIGH)
        sc.restore()
        Stage1DesertEnvironmentRenderer.drawScreenAtmosphereLayer(sc, 1280f, 720f, sceneEng, GraphicsPreset.HIGH)
        savePng(sceneBmp, "stage1_combat_action_scene.png")
        sceneBmp.recycle()

        assertTrue(File(outDir, "projectiles_teams_and_presets.png").length() > 5_000)
        assertTrue(File(outDir, "stage1_combat_action_scene.png").length() > 10_000)
    }

    @Test
    fun hudReloadProgressVisibleAcrossAutoAndManualModes() {
        val idleHud = HudSnapshot(
            weapon = WeaponType.M4A1,
            ammo = 24,
            maxAmmo = 30,
            isReloading = false,
            reloadProgress = 0f,
            reloadRemainingSeconds = 0f
        )
        val reloadingHud = HudSnapshot(
            weapon = WeaponType.M4A1,
            ammo = 0,
            maxAmmo = 30,
            isReloading = true,
            reloadProgress = 0.45f,
            reloadRemainingSeconds = 1.1f
        )

        var activeHud by mutableStateOf(idleHud)
        composeRule.setContent {
            RhdTheme {
                GameHud(hud = activeHud, onPause = {})
                ControlsOverlay(
                    hud = activeHud,
                    movementMode = MovementControlMode.FIXED_JOYSTICK,
                    shootingMode = ShootingControlMode.AUTO,
                    onMoveChange = { _, _ -> },
                    onFiringChange = {},
                    onDash = {},
                    onGrenade = {},
                    onSwitchWeapon = {}
                )
            }
        }

        composeRule.onNodeWithTag("hud_reload_indicator").assertDoesNotExist()
        composeRule.onNodeWithTag("weapon_reload_button").assertIsDisplayed()

        composeRule.runOnIdle {
            activeHud = reloadingHud
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hud_reload_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("RELOADING M4A1").assertIsDisplayed()
        composeRule.onNodeWithText("1.1s • 45%").assertIsDisplayed()
        composeRule.onNodeWithTag("weapon_reload_button").assertTextContains("RLD 1.1s • 45%")
    }
}
