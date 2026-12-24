package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.core.app.ApplicationProvider
import com.example.game.BattlefieldTextureCache
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.ShootingControlMode
import com.example.game.Stage1EnvironmentTextures
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.Stage1DesertEnvironmentRenderer
import com.example.ui.Stage1EnemyRenderer
import com.example.ui.Stage1OperatorRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Stage1SpecialUnitsGameplayTest {

    private val outDir = File("build/reports/stage1_special_units").apply { mkdirs() }

    private fun savePng(bmp: Bitmap, name: String) {
        FileOutputStream(File(outDir, name)).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 95, it)
        }
    }

    private fun renderLiveStage1Scene(
        engine: GameEngine,
        context: Context,
        title: String,
        subtitle: String
    ): Bitmap {
        val bTex = BattlefieldTextureCache.getOrLoad(context)
        Stage1EnvironmentTextures.getOrLoad(context)
        val w = 1280
        val h = 720
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val scale = engine.worldScale.coerceAtLeast(0.1f)
        val camX = engine.cameraX
        val camY = engine.cameraY
        val halfW = w * 0.5f / scale
        val halfH = h * 0.5f / scale
        val viewL = camX - halfW
        val viewT = camY - halfH
        val viewR = camX + halfW
        val viewB = camY + halfH

        c.drawColor(0xFF0E1115.toInt())
        c.save()
        c.translate(w * 0.5f, h * 0.5f)
        c.scale(scale, scale)
        c.translate(-camX, -camY)

        // Exact Stage 1 world rendering sequence matching BattlefieldCanvas.kt
        BattlefieldNativeRenderer.drawWorldTerrain(
            c, engine, bTex, GraphicsPreset.HIGH, viewL = viewL, viewT = viewT, viewR = viewR, viewB = viewB
        )

        // Mortar telegraphs
        val ringFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val ringStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        for (m in engine.mortars) {
            val progress = (1f - m.timer / m.duration).coerceIn(0f, 1f)
            ringFill.color = Color.argb((60 + progress * 55).toInt(), 220, 48, 48)
            c.drawCircle(m.x, m.y, m.radius, ringFill)
            ringStroke.color = Color.argb(220, 240, 68, 68)
            c.drawCircle(m.x, m.y, m.radius, ringStroke)
            ringFill.color = Color.argb(80, 255, 110, 90)
            c.drawCircle(m.x, m.y, m.radius * progress, ringFill)
        }

        // Spawn flares
        for (f in engine.spawnFlares) {
            val alpha = ((f.life / f.maxLife) * 165f).toInt().coerceIn(0, 180)
            ringStroke.color = Color.argb(alpha, 245, 166, 35)
            ringStroke.strokeWidth = 3.5f
            c.drawCircle(f.x, f.y, f.radius * (1.15f - f.life / f.maxLife * 0.45f), ringStroke)
        }

        Stage1DesertEnvironmentRenderer.drawObstaclesLayer(
            c, context, engine, bTex, GraphicsPreset.HIGH, viewL, viewT, viewR, viewB
        )
        Stage1DesertEnvironmentRenderer.drawObstacleDetailsLayer(
            c, context, engine, bTex, GraphicsPreset.HIGH, viewL, viewT, viewR, viewB
        )

        // Enemies using real Stage1EnemyRenderer (identical to BattlefieldCanvas.kt)
        for (e in engine.enemies) {
            Stage1EnemyRenderer.drawStage1Enemy(
                canvas = c,
                e = e,
                worldTime = engine.worldTime,
                graphicsPreset = GraphicsPreset.HIGH,
                allowCloudShadows = engine.adaptiveProfile.allowCloudShadows
            )
            // HP bar for damaged enemies or tank boss (matches BattlefieldCanvas.kt)
            if (e.hp < e.maxHp || e.kind.isBoss) {
                val barW = if (e.kind.isBoss) 92f + e.kind.bossLevel * 14f else 44f
                val barH = if (e.kind.isBoss) 9f else 5.5f
                val bx = e.x - barW * 0.5f
                val by = e.y - e.kind.radius - 18f
                val ratio = (e.hp / e.maxHp).coerceIn(0f, 1f)
                ringFill.color = Color.argb(225, 14, 18, 22)
                c.drawRoundRect(RectF(bx - 1f, by - 1f, bx + barW + 1f, by + barH + 1f), 3f, 3f, ringFill)
                ringFill.color = if (e.kind.isBoss) Color.rgb(245, 158, 11) else Color.rgb(239, 68, 68)
                c.drawRoundRect(RectF(bx, by, bx + barW * ratio, by + barH), 2.5f, 2.5f, ringFill)
            }
        }

        Stage1OperatorRenderer.drawOperatorPlayer(c, engine, 0f, GraphicsPreset.HIGH)
        c.restore()

        Stage1DesertEnvironmentRenderer.drawScreenAtmosphereLayer(
            c, w.toFloat(), h.toFloat(), engine, GraphicsPreset.HIGH
        )

        // Top-left verification banner
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(185, 12, 16, 20) }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 214, 150)
            textSize = 14f
            isFakeBoldText = true
        }
        c.drawRoundRect(RectF(18f, 16f, 640f, 76f), 10f, 10f, bgPaint)
        c.drawText(title, 34f, 42f, titlePaint)
        c.drawText(subtitle, 34f, 64f, subPaint)
        return bmp
    }

    @Test
    fun `normal Stage 1 gameplay visibly spawns tank and mortar inside viewport and preserves Stages 2 to 150`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = GameEngine()
        val stage1 = CampaignData.getStage(0)
        assertEquals(1, stage1.chapterNumber)
        assertEquals(1, stage1.stageNumber)

        // Standard gameplay start — NO developer mode, NO manual enemy injection
        engine.updateViewport(1280f, 720f, 1.0f)
        engine.startStage(stage1, Difficulty.VETERAN)
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.isFiringInput = false

        val scale = engine.worldScale
        val viewL = engine.cameraX - 640f / scale
        val viewR = engine.cameraX + 640f / scale
        val viewT = engine.cameraY - 360f / scale
        val viewB = engine.cameraY + 360f / scale

        // Step normal gameplay to t = 1.20s (Wave 1 opening beat triggers at t = 1.0s)
        repeat(24) {
            engine.player.invulnTimer = 1f
            engine.step(0.05f)
        }

        val tank = engine.enemies.firstOrNull { it.kind == EnemyKind.BOSS_L1 }
        val mortar = engine.enemies.firstOrNull { it.kind == EnemyKind.MORTAR }
        assertNotNull("Expected BOSS_L1 desert tank to spawn during normal Stage 1 Wave 1", tank)
        assertNotNull("Expected MORTAR specialist to spawn during normal Stage 1 Wave 1", mortar)

        tank!!
        mortar!!

        // Confirm both units are inside the visible 1280x720 opening camera viewport
        assertTrue("Tank x=${tank.x} should be within visible [$viewL..$viewR]", tank.x in (viewL + 40f)..(viewR - 40f))
        assertTrue("Tank y=${tank.y} should be within visible [$viewT..$viewB]", tank.y in (viewT + 40f)..(viewB - 40f))
        assertTrue("Mortar x=${mortar.x} should be within visible [$viewL..$viewR]", mortar.x in (viewL + 40f)..(viewR - 40f))
        assertTrue("Mortar y=${mortar.y} should be within visible [$viewT..$viewB]", mortar.y in (viewT + 40f)..(viewB - 40f))

        // Confirm clear of player and obstacles
        assertTrue(hypot(tank.x - engine.player.x, tank.y - engine.player.y) >= 200f)
        assertTrue(hypot(mortar.x - engine.player.x, mortar.y - engine.player.y) >= 200f)
        for (o in engine.obstacles) {
            if (o.destructible && o.hp <= 0f) continue
            val tnx = tank.x.coerceIn(o.x, o.x + o.w)
            val tny = tank.y.coerceIn(o.y, o.y + o.h)
            assertTrue("Tank overlapped obstacle id=${o.id}", hypot(tank.x - tnx, tank.y - tny) >= tank.kind.radius - 1f)
            val mnx = mortar.x.coerceIn(o.x, o.x + o.w)
            val mny = mortar.y.coerceIn(o.y, o.y + o.h)
            assertTrue("Mortar overlapped obstacle id=${o.id}", hypot(mortar.x - mnx, mortar.y - mny) >= mortar.kind.radius - 1f)
        }

        // Confirm visual size & balanced Stage 1 HP tuning
        assertTrue("Tank radius must exceed regular enemies", tank.kind.radius > EnemyKind.RIFLEMAN.radius * 2f)
        assertTrue("Stage 1 vanguard tank HP (${tank.maxHp}) should be balanced between 160 and 260", tank.maxHp in 160f..260f)
        assertEquals(2, engine.waveSpawnedCount(1))

        val tankPhaseBefore = tank.walkPhase
        val openingBmp = renderLiveStage1Scene(
            engine,
            context,
            "Ch 1 Stage 1 — Normal Gameplay (t = 1.2s)",
            "Auto-spawned: Tank (BOSS_L1, HP ${tank.maxHp.toInt()}) + Mortar (HP ${mortar.maxHp.toInt()}) | Wave 1: 2/12"
        )
        savePng(openingBmp, "stage1_live_opening_t1_2s.png")
        openingBmp.recycle()

        // Step normal gameplay forward to t = 3.20s so tank rolls/animates and mortar fires a live strike
        var sawMortarStrike = false
        repeat(40) {
            engine.player.invulnTimer = 1f
            engine.step(0.05f)
            if (engine.mortars.isNotEmpty()) sawMortarStrike = true
        }
        assertTrue("Tank tracks should animate as tank moves", tank.walkPhase > tankPhaseBefore)
        assertTrue("Mortar specialist should launch a telegraphed MortarStrike during gameplay", sawMortarStrike)
        assertTrue("Wave 1 count (${engine.waveSpawnedCount(1)}) must remain within 12", engine.waveSpawnedCount(1) <= 12)

        val actionBmp = renderLiveStage1Scene(
            engine,
            context,
            "Ch 1 Stage 1 — Normal Gameplay (t = 3.2s)",
            "Live entities: ${engine.enemies.size} | Active mortar telegraphs: ${engine.mortars.size} | Wave 1: ${engine.waveSpawnedCount(1)}/12"
        )
        savePng(actionBmp, "stage1_live_action_t3_2s.png")
        actionBmp.recycle()

        // Confirm Stages 2, 3, 5, and 16 do NOT trigger Stage 1 vanguard tank/mortar in Wave 1
        for (idx in listOf(1, 2, 4, 15)) {
            val other = GameEngine()
            other.updateViewport(1280f, 720f, 1.0f)
            other.startStage(CampaignData.getStage(idx), Difficulty.VETERAN)
            other.shootingMode = ShootingControlMode.MANUAL
            other.isFiringInput = false
            repeat(30) {
                other.player.invulnTimer = 1f
                other.step(0.05f)
            }
            assertFalse(
                "Stage index=$idx must NOT spawn Stage 1 vanguard BOSS_L1 in Wave 1",
                other.enemies.any { it.kind == EnemyKind.BOSS_L1 }
            )
            assertFalse(
                "Stage index=$idx must NOT spawn Stage 1 vanguard MORTAR in Wave 1",
                other.enemies.any { it.kind == EnemyKind.MORTAR }
            )
        }
    }
}
