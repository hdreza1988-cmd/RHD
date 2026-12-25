package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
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
import com.example.ui.Stage1EnemyRenderer
import com.example.ui.Stage1EnemySpriteCache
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
class Stage1EnemyVisualVerificationTest {

    private val outDir = File("build/reports/enemy_upgrade").apply { mkdirs() }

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

    private fun idForVariant(targetVariant: Int): Int {
        for (id in 1..200) {
            if (Stage1EnemyRenderer.cosmeticVariant(id) == targetVariant) return id
        }
        return targetVariant + 1
    }

    private fun countNonTransparentDiff(a: Bitmap, b: Bitmap): Int {
        val w = minOf(a.width, b.width)
        val h = minOf(a.height, b.height)
        var diff = 0
        for (y in 0 until h step 2) {
            for (x in 0 until w step 2) {
                val pa = a.getPixel(x, y)
                val pb = b.getPixel(x, y)
                if (abs(Color.red(pa) - Color.red(pb)) +
                    abs(Color.green(pa) - Color.green(pb)) +
                    abs(Color.blue(pa) - Color.blue(pb)) +
                    abs(Color.alpha(pa) - Color.alpha(pb)) > 16
                ) {
                    diff++
                }
            }
        }
        return diff
    }

    @Test
    fun stage1IsolationCacheReuseAndVariantDeterminism() {
        val stage1 = CampaignData.getStage(0)
        assertTrue(Stage1DesertEnvironmentRenderer.matches(stage1))
        for (idx in 1 until 150) {
            assertFalse(
                "Stage index $idx must remain unchanged",
                Stage1DesertEnvironmentRenderer.matches(CampaignData.getStage(idx))
            )
        }

        val first = Stage1EnemySpriteCache.getOrBuild()
        val second = Stage1EnemySpriteCache.getOrBuild()
        assertSame(first.shadowSoft.bitmap, second.shadowSoft.bitmap)
        assertSame(first.shadowCrisp.bitmap, second.shadowCrisp.bitmap)
        assertSame(first.boot.bitmap, second.boot.bitmap)
        assertSame(first.glove.bitmap, second.glove.bitmap)
        assertSame(first.droneChassis.bitmap, second.droneChassis.bitmap)
        for (k in EnemyKind.entries.filter { !it.isBoss && it != EnemyKind.DRONE && !it.isSciFi }) {
            assertSame(first.models.getValue(k).torso.bitmap, second.models.getValue(k).torso.bitmap)
            assertSame(first.models.getValue(k).head.bitmap, second.models.getValue(k).head.bitmap)
        }

        Stage1EnemySpriteCache.clearCache()
        val rebuilt = Stage1EnemySpriteCache.getOrBuild()
        assertNotSame(first.droneChassis.bitmap, rebuilt.droneChassis.bitmap)

        // All 4 cosmetic variants are reachable and deterministic
        val seen = mutableSetOf<Int>()
        for (id in 1..40) {
            val v = Stage1EnemyRenderer.cosmeticVariant(id)
            assertEquals(v, Stage1EnemyRenderer.cosmeticVariant(id))
            assertTrue(v in 0..3)
            seen.add(v)
        }
        assertEquals(setOf(0, 1, 2, 3), seen)

        // Render all 13 EnemyKinds and confirm non-blank + measurable diff vs baseline for non-bosses
        for (kind in EnemyKind.entries) {
            val upgraded = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
            val e = EnemyEntity(
                id = 7,
                kind = kind,
                x = 90f,
                y = 90f,
                vx = 48f,
                vy = 18f,
                bodyAngle = 0.2f,
                aimAngle = -0.25f,
                hp = kind.baseHp,
                maxHp = kind.baseHp,
                fireTimer = 1f,
                walkPhase = 0.9f
            )
            Stage1EnemyRenderer.drawStage1Enemy(Canvas(upgraded), e, 1.5f, GraphicsPreset.HIGH)
            var opaque = 0
            for (y in 0 until 180 step 3) {
                for (x in 0 until 180 step 3) {
                    if (Color.alpha(upgraded.getPixel(x, y)) > 120) opaque++
                }
            }
            assertTrue("Upgraded ${kind.name} must draw visible pixels", opaque > 40)

            if (!kind.isBoss) {
                val baseline = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
                CanvasDrawScope().draw(
                    density = Density(1f),
                    layoutDirection = LayoutDirection.Ltr,
                    canvas = ComposeCanvas(Canvas(baseline)),
                    size = Size(180f, 180f)
                ) {
                    drawDistinctEnemy(e, 1.5f)
                }
                assertTrue(
                    "Upgraded ${kind.name} must differ visually from baseline",
                    countNonTransparentDiff(upgraded, baseline) > 100
                )
                baseline.recycle()
            }
            upgraded.recycle()
        }

        // Confirm cosmetic variants produce distinguishable pixels on RIFLEMAN
        val vBmps = (0..3).map { v ->
            val bmp = Bitmap.createBitmap(140, 140, Bitmap.Config.ARGB_8888)
            val e = EnemyEntity(
                id = idForVariant(v),
                kind = EnemyKind.RIFLEMAN,
                x = 70f,
                y = 70f,
                vx = 0f,
                vy = 0f,
                bodyAngle = 0f,
                aimAngle = 0f,
                hp = 100f,
                maxHp = 100f,
                fireTimer = 1f
            )
            Stage1EnemyRenderer.drawStage1Enemy(Canvas(bmp), e, 0.5f, GraphicsPreset.HIGH)
            bmp
        }
        assertTrue("Variant 0 vs 1 must differ", countNonTransparentDiff(vBmps[0], vBmps[1]) > 20)
        assertTrue("Variant 0 vs 2 must differ", countNonTransparentDiff(vBmps[0], vBmps[2]) > 20)
        assertTrue("Variant 0 vs 3 must differ", countNonTransparentDiff(vBmps[0], vBmps[3]) > 20)
        vBmps.forEach { it.recycle() }
    }

    @Test
    fun renderAllEnemyVisualComparisonSheets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context)
        val bTex = BattlefieldTextureCache.loadForVerification(context, sampleSize = 2)
        val lp = labelPaint()
        val sp = subLabelPaint()

        // 1. AFTER grid matching before_enemies_grid.png (10 non-boss enemies)
        val nonBoss = EnemyKind.entries.filter { !it.isBoss }
        val afterGrid = Bitmap.createBitmap(1250, 540, Bitmap.Config.ARGB_8888)
        val agc = Canvas(afterGrid)
        nonBoss.forEachIndexed { idx, kind ->
            val col = idx % 5
            val row = idx / 5
            val ox = col * 250f
            val oy = row * 270f
            val bg = if ((col + row) % 2 == 0) s1Tex.sandRipplePaint else bTex.concretePaint
            agc.save()
            agc.clipRect(ox, oy, ox + 250f, oy + 270f)
            agc.drawRect(ox, oy, ox + 250f, oy + 270f, bg)
            agc.translate(ox + 125f, oy + 148f)
            agc.scale(1.65f, 1.65f)
            val e = EnemyEntity(
                id = idx + 1,
                kind = kind,
                x = 0f,
                y = 0f,
                vx = 45f,
                vy = -12f,
                bodyAngle = -0.25f,
                aimAngle = -0.25f,
                hp = kind.baseHp,
                maxHp = kind.baseHp,
                fireTimer = 1f,
                walkPhase = 0.7f,
                chargeTimer = if (kind == EnemyKind.SNIPER) 0.45f else 0f
            )
            Stage1EnemyRenderer.drawStage1Enemy(agc, e, 1.2f, GraphicsPreset.HIGH)
            agc.restore()
            agc.drawText("${kind.name} (AFTER)", ox + 10f, oy + 28f, lp)
            agc.drawText("scale ${Stage1EnemyRenderer.visualScaleFor(kind)}x | r=${kind.radius.toInt()}", ox + 10f, oy + 256f, sp)
        }
        savePng(afterGrid, "after_enemies_grid.png")

        // 2. Side-by-side BEFORE vs AFTER sheet
        val beforeFile = File(outDir, "before_enemies_grid.png")
        if (beforeFile.exists()) {
            val beforeBmp = BitmapFactory.decodeFile(beforeFile.absolutePath)
            val compare = Bitmap.createBitmap(1250, 1140, Bitmap.Config.ARGB_8888)
            val cc = Canvas(compare)
            cc.drawColor(Color.rgb(20, 22, 26))
            cc.drawText("BEFORE — Baseline Flat Canvas Enemy Models (Stages 2–150 unchanged)", 20f, 34f, labelPaint(22f))
            cc.drawBitmap(beforeBmp, null, Rect(0, 46, 1250, 586), null)
            cc.drawText("AFTER — Chapter 1 Stage 1 Pure 2D Layered Raiders", 20f, 622f, labelPaint(22f))
            cc.drawBitmap(afterGrid, null, Rect(0, 634, 1250, 1140), null)
            savePng(compare, "before_after_enemies.png")
            beforeBmp.recycle()
            compare.recycle()
        }
        afterGrid.recycle()

        // 3. Upgraded Tank Bosses (L1 / L2 / L3)
        val bosses = listOf(EnemyKind.BOSS_L1, EnemyKind.BOSS_L2, EnemyKind.BOSS_L3)
        val bossSheet = Bitmap.createBitmap(1260, 420, Bitmap.Config.ARGB_8888)
        val bc = Canvas(bossSheet)
        bosses.forEachIndexed { idx, kind ->
            val ox = idx * 420f
            val bg = if (idx % 2 == 0) s1Tex.sandRipplePaint else bTex.concretePaint
            bc.save()
            bc.clipRect(ox, 0f, ox + 420f, 420f)
            bc.drawRect(ox, 0f, ox + 420f, 420f, bg)
            bc.translate(ox + 210f, 225f)
            bc.scale(1.18f, 1.18f)
            val e = EnemyEntity(
                id = 100 + idx,
                kind = kind,
                x = 0f,
                y = 0f,
                vx = 38f,
                vy = 10f,
                bodyAngle = 0.16f,
                aimAngle = -0.32f,
                hp = kind.baseHp,
                maxHp = kind.baseHp,
                fireTimer = 1f,
                walkPhase = 1.1f,
                muzzleFlashTimer = if (idx == 2) 0.12f else 0f
            )
            Stage1EnemyRenderer.drawStage1Enemy(bc, e, 1.4f, GraphicsPreset.ULTRA)
            bc.restore()
            bc.drawText("${kind.name} (LV ${kind.bossLevel})", ox + 16f, 34f, lp)
            bc.drawText("r=${kind.radius.toInt()} | scale ${Stage1EnemyRenderer.visualScaleFor(kind)}x", ox + 16f, 402f, sp)
        }
        savePng(bossSheet, "after_boss_tanks.png")
        bossSheet.recycle()

        // 4. Deterministic Cosmetic Wear Variety (4 variants x 4 types)
        val varKinds = listOf(EnemyKind.RIFLEMAN, EnemyKind.HEAVY, EnemyKind.FLANKER, EnemyKind.SNIPER)
        val varLabels = listOf("Base Crisp", "Sand Dust", "Scorch / Soot", "Rust / Wear")
        val varSheet = Bitmap.createBitmap(960, 760, Bitmap.Config.ARGB_8888)
        val vc = Canvas(varSheet)
        varKinds.forEachIndexed { rIdx, kind ->
            for (v in 0..3) {
                val ox = v * 240f
                val oy = rIdx * 190f
                val bg = if (v % 2 == 0) s1Tex.sandRipplePaint else bTex.concretePaint
                vc.save()
                vc.clipRect(ox, oy, ox + 240f, oy + 190f)
                vc.drawRect(ox, oy, ox + 240f, oy + 190f, bg)
                vc.translate(ox + 120f, oy + 108f)
                vc.scale(1.42f, 1.42f)
                val e = EnemyEntity(
                    id = idForVariant(v),
                    kind = kind,
                    x = 0f,
                    y = 0f,
                    vx = 28f,
                    vy = 0f,
                    bodyAngle = -0.15f,
                    aimAngle = -0.15f,
                    hp = kind.baseHp,
                    maxHp = kind.baseHp,
                    fireTimer = 1f,
                    walkPhase = 0.6f
                )
                Stage1EnemyRenderer.drawStage1Enemy(vc, e, 1.1f, GraphicsPreset.HIGH)
                vc.restore()
                if (rIdx == 0) vc.drawText("V$v: ${varLabels[v]}", ox + 10f, oy + 24f, lp)
                if (v == 0) vc.drawText(kind.name, ox + 10f, oy + 178f, sp)
            }
        }
        savePng(varSheet, "after_cosmetic_variety.png")
        varSheet.recycle()

        // 5. Directions & Action States (8 compass angles + action strip)
        val dirSheet = Bitmap.createBitmap(1280, 500, Bitmap.Config.ARGB_8888)
        val dc = Canvas(dirSheet)
        val dirNames = listOf("E", "SE", "S", "SW", "W", "NW", "N", "NE")
        dirNames.forEachIndexed { idx, name ->
            val ang = (idx * PI / 4.0).toFloat()
            val ox = idx * 160f
            dc.save()
            dc.clipRect(ox, 0f, ox + 160f, 240f)
            dc.drawRect(ox, 0f, ox + 160f, 240f, s1Tex.sandRipplePaint)
            dc.translate(ox + 80f, 130f)
            dc.scale(1.38f, 1.38f)
            val e = EnemyEntity(
                id = 1,
                kind = EnemyKind.RIFLEMAN,
                x = 0f,
                y = 0f,
                vx = kotlin.math.cos(ang) * 65f,
                vy = kotlin.math.sin(ang) * 65f,
                bodyAngle = ang,
                aimAngle = ang + 0.12f,
                hp = 100f,
                maxHp = 100f,
                fireTimer = 1f,
                walkPhase = idx * 0.9f
            )
            Stage1EnemyRenderer.drawStage1Enemy(dc, e, 1.0f + idx * 0.12f, GraphicsPreset.HIGH)
            dc.restore()
            dc.drawText("DIR $name", ox + 10f, 28f, lp)
        }
        val stateSpecs = listOf(
            "SNIPER CHARGE" to EnemyEntity(12, EnemyKind.SNIPER, 0f, 0f, 0f, 0f, 0f, 0f, 90f, 90f, 1f, chargeTimer = 0.28f),
            "SHIELD AURA" to EnemyEntity(13, EnemyKind.SHIELD_CAPTAIN, 0f, 0f, 40f, 0f, 0f, 0f, 200f, 200f, 1f, walkPhase = 0.5f),
            "HEAVY FIRE" to EnemyEntity(14, EnemyKind.HEAVY, 0f, 0f, 12f, 0f, 0f, 0f, 200f, 200f, 1f, muzzleFlashTimer = 0.11f),
            "ROCKET BLAST" to EnemyEntity(15, EnemyKind.ROCKETEER, 0f, 0f, 0f, 0f, 0f, 0f, 120f, 120f, 1f, muzzleFlashTimer = 0.11f),
            "HIT FLASH" to EnemyEntity(16, EnemyKind.PYRO, 0f, 0f, 40f, 0f, 0f, 0f, 120f, 120f, 1f, hitFlash = 0.8f)
        )
        stateSpecs.forEachIndexed { idx, (label, entity) ->
            val ox = idx * 256f
            dc.save()
            dc.clipRect(ox, 240f, ox + 256f, 500f)
            dc.drawRect(ox, 240f, ox + 256f, 500f, if (idx % 2 == 0) bTex.concretePaint else s1Tex.sandRipplePaint)
            dc.translate(ox + 118f, 382f)
            dc.scale(1.42f, 1.42f)
            Stage1EnemyRenderer.drawStage1Enemy(dc, entity, 1.3f, GraphicsPreset.ULTRA)
            dc.restore()
            dc.drawText(label, ox + 12f, 270f, lp)
        }
        savePng(dirSheet, "after_enemy_directions_anim.png")
        dirSheet.recycle()

        // 6. Graphics Preset comparison (LOW / MEDIUM / HIGH / ULTRA)
        val presets = listOf(GraphicsPreset.LOW, GraphicsPreset.MEDIUM, GraphicsPreset.HIGH, GraphicsPreset.ULTRA)
        val presetSheet = Bitmap.createBitmap(1040, 280, Bitmap.Config.ARGB_8888)
        val pc = Canvas(presetSheet)
        presets.forEachIndexed { idx, preset ->
            val ox = idx * 260f
            pc.save()
            pc.clipRect(ox, 0f, ox + 260f, 280f)
            pc.drawRect(ox, 0f, ox + 260f, 280f, s1Tex.sandRipplePaint)
            pc.translate(ox + 130f, 152f)
            pc.scale(1.55f, 1.55f)
            val e = EnemyEntity(
                id = 5,
                kind = EnemyKind.HEAVY,
                x = 0f,
                y = 0f,
                vx = 55f,
                vy = 0f,
                bodyAngle = 0f,
                aimAngle = -0.18f,
                hp = 200f,
                maxHp = 200f,
                fireTimer = 1f,
                walkPhase = 0.8f,
                muzzleFlashTimer = 0.10f
            )
            Stage1EnemyRenderer.drawStage1Enemy(pc, e, 1.25f, preset)
            pc.restore()
            pc.drawText(preset.name, ox + 14f, 30f, lp)
        }
        savePng(presetSheet, "after_enemy_presets.png")
        presetSheet.recycle()

        // 7. Full 1280x720 Stage 1 Gameplay Scene (enlarged 1.30x player vs mixed upgraded squad + L1 Boss)
        val engine = GameEngine().apply {
            updateViewport(1280f, 720f, 2.0f)
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            player.x = worldWidth * 0.44f
            player.y = worldHeight * 0.50f
            player.bodyAngle = 0.0f
            player.aimAngle = -0.05f
            player.moveBlend = 0.4f
            enemies.clear()
            enemies.add(EnemyEntity(1, EnemyKind.RIFLEMAN, player.x + 185f, player.y - 78f, -40f, 10f, PI.toFloat(), PI.toFloat() + 0.15f, 90f, 90f, 1f, walkPhase = 0.6f))
            enemies.add(EnemyEntity(2, EnemyKind.FLANKER, player.x + 150f, player.y + 84f, -68f, -20f, -2.8f, -2.6f, 80f, 80f, 1f, walkPhase = 1.4f))
            enemies.add(EnemyEntity(3, EnemyKind.HEAVY, player.x + 255f, player.y + 12f, -24f, 0f, PI.toFloat(), PI.toFloat(), 220f, 220f, 1f, walkPhase = 0.3f, muzzleFlashTimer = 0.09f))
            enemies.add(EnemyEntity(4, EnemyKind.SNIPER, player.x + 340f, player.y - 115f, 0f, 0f, PI.toFloat(), 2.82f, 80f, 80f, 1f, chargeTimer = 0.38f))
            enemies.add(EnemyEntity(5, EnemyKind.PYRO, player.x + 215f, player.y + 138f, -32f, -18f, -2.6f, -2.5f, 130f, 130f, 1f, walkPhase = 0.9f))
            enemies.add(EnemyEntity(6, EnemyKind.DRONE, player.x + 132f, player.y - 148f, -25f, 20f, 2.3f, 2.3f, 70f, 70f, 1f, specialTimer = 1.2f))
            enemies.add(EnemyEntity(7, EnemyKind.SHIELD_CAPTAIN, player.x + 305f, player.y + 108f, -18f, -6f, PI.toFloat(), -2.9f, 220f, 220f, 1f, walkPhase = 0.7f))
            enemies.add(EnemyEntity(8, EnemyKind.BOMBER, player.x + 175f, player.y - 18f, -65f, 4f, PI.toFloat(), PI.toFloat(), 60f, 60f, 1f, walkPhase = 1.9f))
            enemies.add(EnemyEntity(9, EnemyKind.BOSS_L1, player.x + 390f, player.y - 8f, -20f, 0f, PI.toFloat(), PI.toFloat(), 800f, 800f, 1f, walkPhase = 0.4f))
        }
        Stage1OperatorRenderer.resetVisualMotion()
        val sceneBmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sceneBmp)
        val camX = engine.player.x + 150f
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
            Stage1EnemyRenderer.drawStage1Enemy(sc, e, 1.35f, GraphicsPreset.HIGH, engine.adaptiveProfile.allowCloudShadows)
        }
        Stage1OperatorRenderer.drawOperatorPlayer(sc, engine, 0f, GraphicsPreset.HIGH)
        sc.restore()
        sc.drawText("STAGE 1 BATTLE SCENE — 1.30x Player vs Upgraded Raiders & Desert Tank Boss (zoom 1.15x)", 18f, 32f, labelPaint(20f))
        savePng(sceneBmp, "after_stage1_battle_scene.png")
        sceneBmp.recycle()
    }
}
