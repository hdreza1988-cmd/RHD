package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.game.AdaptivePerformanceProfile
import com.example.game.BattlefieldTextureCache
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.Stage1EnvironmentTextures
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.Stage1DesertEnvironmentRenderer
import com.example.ui.Stage1DesertGroundWindLayer
import com.example.ui.Stage1DesertTankSpriteCache
import com.example.ui.Stage1EnemyRenderer
import com.example.ui.Stage1OperatorRenderer
import com.example.ui.drawDistinctEnemy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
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
class Stage1WindTankMortarVerificationTest {

    private val outDir = File("build/reports/wind_tank_mortar").apply { mkdirs() }

    private fun labelPaint(size: Float = 18f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = size
        isFakeBoldText = true
        setShadowLayer(4f, 0f, 2f, Color.BLACK)
    }

    private fun subLabelPaint(size: Float = 14f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(245, 224, 185)
        textSize = size
        isFakeBoldText = true
        setShadowLayer(3f, 0f, 1.5f, Color.BLACK)
    }

    private fun savePng(bmp: Bitmap, name: String) {
        FileOutputStream(File(outDir, name)).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 95, it)
        }
    }

    private fun diffCount(a: Bitmap, b: Bitmap, threshold: Int = 14): Int {
        val w = minOf(a.width, b.width)
        val h = minOf(a.height, b.height)
        var count = 0
        for (y in 0 until h step 2) {
            for (x in 0 until w step 2) {
                val p1 = a.getPixel(x, y)
                val p2 = b.getPixel(x, y)
                if (abs(Color.red(p1) - Color.red(p2)) +
                    abs(Color.green(p1) - Color.green(p2)) +
                    abs(Color.blue(p1) - Color.blue(p2)) +
                    abs(Color.alpha(p1) - Color.alpha(p2)) > threshold
                ) {
                    count++
                }
            }
        }
        return count
    }

    @Test
    fun cacheIsolationWindScalingAndStateAnimations() {
        // 1. Strict Stage 1 isolation
        assertTrue(Stage1DesertEnvironmentRenderer.matches(CampaignData.getStage(0)))
        for (i in 1 until 150) {
            assertFalse(Stage1DesertEnvironmentRenderer.matches(CampaignData.getStage(i)))
        }

        // 2. Tank sprite cache reuse + rebuild on clearCache
        val t1 = Stage1DesertTankSpriteCache.getOrBuild()
        val t2 = Stage1DesertTankSpriteCache.getOrBuild()
        assertSame(t1.shadowSoft.bitmap, t2.shadowSoft.bitmap)
        assertSame(t1.models.getValue(1).hull.bitmap, t2.models.getValue(1).hull.bitmap)
        assertSame(t1.models.getValue(2).turret.bitmap, t2.models.getValue(2).turret.bitmap)
        assertSame(t1.models.getValue(3).hull.bitmap, t2.models.getValue(3).hull.bitmap)
        Stage1DesertTankSpriteCache.clearCache()
        val t3 = Stage1DesertTankSpriteCache.getOrBuild()
        assertNotSame(t1.models.getValue(1).hull.bitmap, t3.models.getValue(1).hull.bitmap)

        // 3. Wind layer preset & adaptive performance gating
        val fullAdaptive = AdaptivePerformanceProfile()
        val lowAdaptive = AdaptivePerformanceProfile(allowAmbientDust = false, ambientDustMultiplier = 0f)
        assertEquals(0, Stage1DesertGroundWindLayer.ribbonCount(GraphicsPreset.LOW, fullAdaptive))
        assertEquals(0, Stage1DesertGroundWindLayer.grainCount(GraphicsPreset.LOW, fullAdaptive))
        assertEquals(0, Stage1DesertGroundWindLayer.ribbonCount(GraphicsPreset.ULTRA, lowAdaptive))
        assertEquals(0, Stage1DesertGroundWindLayer.grainCount(GraphicsPreset.ULTRA, lowAdaptive))
        assertTrue(Stage1DesertGroundWindLayer.ribbonCount(GraphicsPreset.MEDIUM, fullAdaptive) > 0)
        assertTrue(
            Stage1DesertGroundWindLayer.grainCount(GraphicsPreset.ULTRA, fullAdaptive) >
                Stage1DesertGroundWindLayer.grainCount(GraphicsPreset.HIGH, fullAdaptive)
        )

        // 4. Verify wind layer draws non-zero subtle pixels at HIGH/ULTRA and zero at LOW
        val lowWind = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888)
        val highWind = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888)
        Stage1DesertGroundWindLayer.drawGroundWindAndDust(Canvas(lowWind), 2.0f, 1600f, 1200f, GraphicsPreset.LOW, fullAdaptive, 0f, 0f, 640f, 360f)
        Stage1DesertGroundWindLayer.drawGroundWindAndDust(Canvas(highWind), 2.0f, 1600f, 1200f, GraphicsPreset.HIGH, fullAdaptive, 0f, 0f, 640f, 360f)
        assertTrue("Ground wind layer must draw subtle visible pixels at HIGH", diffCount(lowWind, highWind, 4) > 80)
        lowWind.recycle()
        highWind.recycle()

        // 5. Verify tank track animation produces visible difference across walkPhase
        val tankA = Bitmap.createBitmap(260, 220, Bitmap.Config.ARGB_8888)
        val tankB = Bitmap.createBitmap(260, 220, Bitmap.Config.ARGB_8888)
        Stage1EnemyRenderer.drawStage1Enemy(
            Canvas(tankA),
            EnemyEntity(50, EnemyKind.BOSS_L1, 130f, 110f, 35f, 0f, 0f, 0f, 500f, 500f, 1f, walkPhase = 0.0f),
            1.0f, GraphicsPreset.HIGH
        )
        Stage1EnemyRenderer.drawStage1Enemy(
            Canvas(tankB),
            EnemyEntity(50, EnemyKind.BOSS_L1, 130f, 110f, 35f, 0f, 0f, 0f, 500f, 500f, 1f, walkPhase = 0.85f),
            1.0f, GraphicsPreset.HIGH
        )
        assertTrue("Tank tracks must visually animate with walkPhase", diffCount(tankA, tankB) > 20)
        tankA.recycle()
        tankB.recycle()

        // 6. Verify mortar cosmetic states (march, brace/load, fire/smoke) differ cleanly
        val mMarch = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
        val mBrace = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
        val mFire = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
        Stage1EnemyRenderer.drawStage1Enemy(
            Canvas(mMarch),
            EnemyEntity(9, EnemyKind.MORTAR, 90f, 90f, 45f, 0f, 0f, 0f, 85f, 85f, fireTimer = 2.1f, walkPhase = 0.6f),
            1.0f, GraphicsPreset.HIGH
        )
        Stage1EnemyRenderer.drawStage1Enemy(
            Canvas(mBrace),
            EnemyEntity(9, EnemyKind.MORTAR, 90f, 90f, 10f, 0f, 0f, 0f, 85f, 85f, fireTimer = 0.45f, walkPhase = 0.0f),
            1.0f, GraphicsPreset.HIGH
        )
        Stage1EnemyRenderer.drawStage1Enemy(
            Canvas(mFire),
            EnemyEntity(9, EnemyKind.MORTAR, 90f, 90f, 0f, 0f, 0f, 0f, 85f, 85f, fireTimer = 3.55f, walkPhase = 0.0f),
            1.0f, GraphicsPreset.HIGH
        )
        assertTrue("Mortar march vs brace must visually differ", diffCount(mMarch, mBrace) > 60)
        assertTrue("Mortar brace vs firing smoke must visually differ", diffCount(mBrace, mFire) > 60)
        mMarch.recycle()
        mBrace.recycle()
        mFire.recycle()
    }

    @Test
    fun renderVisualComparisonSheets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context)
        val bTex = BattlefieldTextureCache.loadForVerification(context, sampleSize = 2)
        val lp = labelPaint()
        val sp = subLabelPaint()

        // 1. Desert Camouflage Heavy Vehicles (BOSS_L1 / BOSS_L2 / BOSS_L3)
        val bosses = listOf(EnemyKind.BOSS_L1, EnemyKind.BOSS_L2, EnemyKind.BOSS_L3)
        val tankBmp = Bitmap.createBitmap(1260, 440, Bitmap.Config.ARGB_8888)
        val tc = Canvas(tankBmp)
        bosses.forEachIndexed { idx, kind ->
            val ox = idx * 420f
            val bg = if (idx % 2 == 0) s1Tex.sandRipplePaint else bTex.concretePaint
            tc.save()
            tc.clipRect(ox, 0f, ox + 420f, 440f)
            tc.drawRect(ox, 0f, ox + 420f, 440f, bg)
            tc.translate(ox + 210f, 232f)
            tc.scale(1.22f, 1.22f)
            val e = EnemyEntity(
                id = 200 + idx,
                kind = kind,
                x = 0f,
                y = 0f,
                vx = 42f,
                vy = 10f,
                bodyAngle = 0.14f,
                aimAngle = -0.34f,
                hp = kind.baseHp,
                maxHp = kind.baseHp,
                fireTimer = 1f,
                walkPhase = 0.55f + idx * 0.45f,
                muzzleFlashTimer = if (idx == 2) 0.12f else 0f
            )
            Stage1EnemyRenderer.drawStage1Enemy(tc, e, 1.4f, GraphicsPreset.ULTRA)
            tc.restore()
            tc.drawText("${kind.displayName} (STAGE 1)", ox + 16f, 34f, lp)
            tc.drawText("Desert Camo | Animated Treads | r=${kind.radius.toInt()}", ox + 16f, 422f, sp)
        }
        savePng(tankBmp, "desert_camo_tanks.png")
        tankBmp.recycle()

        // 2. Mortar Specialist States (Baseline vs March vs Brace/Load vs Launch/Smoke)
        val mBmp = Bitmap.createBitmap(1120, 320, Bitmap.Config.ARGB_8888)
        val mc = Canvas(mBmp)
        val labels = listOf("BASELINE (STAGES 2–150)", "MARCH (AFTER)", "BRACE & LOAD SHELL", "LAUNCH & SMOKE PUFF")
        labels.forEachIndexed { idx, title ->
            val ox = idx * 280f
            val bg = if (idx % 2 == 0) s1Tex.sandRipplePaint else bTex.concretePaint
            mc.save()
            mc.clipRect(ox, 0f, ox + 280f, 320f)
            mc.drawRect(ox, 0f, ox + 280f, 320f, bg)
            mc.translate(ox + 140f, 174f)
            mc.scale(1.85f, 1.85f)
            val e = EnemyEntity(
                id = 17,
                kind = EnemyKind.MORTAR,
                x = 0f,
                y = 0f,
                vx = if (idx == 1) 52f else if (idx == 2) 10f else 0f,
                vy = 0f,
                bodyAngle = -0.2f,
                aimAngle = -0.2f,
                hp = 85f,
                maxHp = 85f,
                fireTimer = when (idx) {
                    2 -> 0.42f
                    3 -> 3.55f
                    else -> 2.1f
                },
                walkPhase = if (idx == 1) 0.9f else 0f
            )
            if (idx == 0) {
                CanvasDrawScope().draw(
                    density = Density(1f),
                    layoutDirection = LayoutDirection.Ltr,
                    canvas = ComposeCanvas(mc),
                    size = Size(200f, 200f)
                ) {
                    drawDistinctEnemy(e, 1.2f)
                }
            } else {
                Stage1EnemyRenderer.drawStage1Enemy(mc, e, 1.2f, GraphicsPreset.HIGH)
            }
            mc.restore()
            mc.drawText(title, ox + 12f, 28f, lp)
        }
        savePng(mBmp, "mortar_states.png")
        mBmp.recycle()

        // 3. World-space blowing ground wind & dust particle layers across presets
        val wBmp = Bitmap.createBitmap(1280, 320, Bitmap.Config.ARGB_8888)
        val wc = Canvas(wBmp)
        val adaptive = AdaptivePerformanceProfile()
        listOf(GraphicsPreset.LOW, GraphicsPreset.MEDIUM, GraphicsPreset.HIGH, GraphicsPreset.ULTRA).forEachIndexed { idx, preset ->
            val ox = idx * 320f
            wc.save()
            wc.clipRect(ox, 0f, ox + 320f, 320f)
            wc.drawRect(ox, 0f, ox + 320f, 320f, s1Tex.sandRipplePaint)
            wc.translate(ox, 0f)
            Stage1DesertGroundWindLayer.drawGroundWindAndDust(
                wc, 2.3f, 1600f, 1200f, preset, adaptive, 0f, 0f, 320f, 320f
            )
            wc.restore()
            val rc = Stage1DesertGroundWindLayer.ribbonCount(preset, adaptive)
            val gc = Stage1DesertGroundWindLayer.grainCount(preset, adaptive)
            wc.drawText("${preset.name} WIND & DUST", ox + 12f, 28f, lp)
            wc.drawText("$rc ribbons | $gc sand grains", ox + 12f, 304f, sp)
        }
        savePng(wBmp, "ground_wind_dust_presets.png")
        wBmp.recycle()

        // 4. Full 1280x720 Stage 1 Gameplay Scene with ground wind/dust + 1.30x player + camo tanks + mortar states
        val engine = GameEngine().apply {
            updateViewport(1280f, 720f, 2.0f)
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            player.x = worldWidth * 0.43f
            player.y = worldHeight * 0.50f
            player.bodyAngle = 0f
            player.aimAngle = -0.04f
            player.moveBlend = 0.25f
            enemies.clear()
            enemies.add(EnemyEntity(10, EnemyKind.BOSS_L1, player.x + 285f, player.y - 86f, -35f, 4f, PI.toFloat(), PI.toFloat() + 0.14f, 560f, 560f, 1f, walkPhase = 0.5f))
            enemies.add(EnemyEntity(11, EnemyKind.BOSS_L2, player.x + 315f, player.y + 110f, -28f, -6f, PI.toFloat() - 0.12f, PI.toFloat() - 0.22f, 920f, 920f, 1f, walkPhase = 1.2f, muzzleFlashTimer = 0.1f))
            enemies.add(EnemyEntity(12, EnemyKind.MORTAR, player.x + 150f, player.y - 108f, 0f, 0f, PI.toFloat(), PI.toFloat() + 0.2f, 85f, 85f, fireTimer = 0.42f))
            enemies.add(EnemyEntity(13, EnemyKind.MORTAR, player.x + 178f, player.y + 84f, 0f, 0f, PI.toFloat(), PI.toFloat() - 0.15f, 85f, 85f, fireTimer = 3.55f))
        }
        Stage1OperatorRenderer.resetVisualMotion()
        val scene = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val sc = Canvas(scene)
        val camX = engine.player.x + 145f
        val camY = engine.player.y
        val ws = engine.worldScale.coerceAtLeast(0.1f)
        val halfW = 640f / ws
        val halfH = 360f / ws
        val viewL = camX - halfW
        val viewT = camY - halfH
        val viewR = camX + halfW
        val viewB = camY + halfH
        sc.save()
        sc.translate(640f, 360f)
        sc.scale(ws, ws)
        sc.translate(-camX, -camY)
        BattlefieldNativeRenderer.drawWorldTerrain(sc, engine, bTex, GraphicsPreset.HIGH, viewL = viewL, viewT = viewT, viewR = viewR, viewB = viewB)
        Stage1DesertEnvironmentRenderer.drawObstaclesLayer(sc, bTex.appContext, engine, bTex, GraphicsPreset.HIGH, viewL, viewT, viewR, viewB)
        for (e in engine.enemies) {
            Stage1EnemyRenderer.drawStage1Enemy(sc, e, engine.worldTime, GraphicsPreset.HIGH, engine.adaptiveProfile.allowCloudShadows)
        }
        Stage1OperatorRenderer.drawOperatorPlayer(sc, engine, 0f, GraphicsPreset.HIGH)
        sc.restore()
        Stage1DesertEnvironmentRenderer.drawScreenAtmosphereLayer(sc, 1280f, 720f, engine, GraphicsPreset.HIGH)
        sc.drawText("STAGE 1 — Blowing Wind/Dust + Desert Camo Tanks + Mortar Crew States (1.15x zoom)", 18f, 32f, labelPaint(20f))
        savePng(scene, "stage1_full_scene_showcase.png")
        scene.recycle()
    }
}
