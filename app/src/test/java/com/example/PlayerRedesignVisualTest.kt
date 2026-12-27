package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.test.core.app.ApplicationProvider
import com.example.game.BattlefieldTextureCache
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.WeaponType
import com.example.ui.SandboxStageRenderer
import com.example.ui.Stage1OperatorRenderer
import com.example.ui.Stage1OperatorSpriteCache
import org.junit.Assert.assertEquals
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerRedesignVisualTest {

    private fun outDir(): File = File("build/reports/player_redesign").apply { mkdirs() }

    private fun savePng(bmp: Bitmap, name: String) {
        FileOutputStream(File(outDir(), name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun createEngine(context: Context): GameEngine {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2.0f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.player.weapon = WeaponType.M4A1
        Stage1OperatorRenderer.resetVisualMotion()
        return engine
    }

    private fun drawTexturedBg(canvas: Canvas, w: Int, h: Int, sandPaint: Paint?, darkSlate: Boolean) {
        if (darkSlate) {
            canvas.drawColor(0xFF303740.toInt())
            val gridPaint = Paint().apply {
                color = 0xFF3B4450.toInt()
                strokeWidth = 1.5f
            }
            var x = 0f
            while (x <= w) {
                canvas.drawLine(x, 0f, x, h.toFloat(), gridPaint)
                x += 80f
            }
            var y = 0f
            while (y <= h) {
                canvas.drawLine(0f, y, w.toFloat(), y, gridPaint)
                y += 80f
            }
        } else if (sandPaint != null) {
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), sandPaint)
        } else {
            canvas.drawColor(0xFFD2A466.toInt())
        }
    }

    @Test
    fun `preserves camera zoom, collision radius, movement speed, and sprite cache identity`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = createEngine(context)

        assertEquals(1.38f, engine.stageCameraZoomMultiplier(), 0.0001f)
        assertEquals(1.30f, engine.stage1PlayerVisualScaleMultiplier, 0.0001f)
        assertEquals(26f, engine.player.radius, 0.0001f)
        assertEquals(8400f, engine.worldWidth, 0.01f)
        assertEquals(5400f, engine.worldHeight, 0.01f)

        val bundle1 = Stage1OperatorSpriteCache.getOrBuild()
        val bundle2 = Stage1OperatorSpriteCache.getOrBuild()
        assertSame("Sprite bundle must remain cached across frames", bundle1, bundle2)

        val startX = engine.player.x
        engine.moveInputX = 1f
        engine.moveInputY = 0f
        repeat(60) { engine.step(1f / 60f) }
        val movedDist = engine.player.x - startX
        assertTrue("Player movement speed should stay responsive (moved=$movedDist)", movedDist > 120f)
    }

    @Test
    fun `renders 8-direction and strafe previews on light and dark ground`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tex = BattlefieldTextureCache.getOrLoad(context)
        val sand = tex.sandPaint

        val poses = listOf(
            Triple("E (0 deg)", 0f, 0f),
            Triple("SE (45 deg)", 45f, 45f),
            Triple("S (90 deg)", 90f, 90f),
            Triple("SW (135 deg)", 135f, 135f),
            Triple("W (180 deg)", 180f, 180f),
            Triple("NW (-135 deg)", -135f, -135f),
            Triple("N (-90 deg)", -90f, -90f),
            Triple("NE (-45 deg)", -45f, -45f),
            Triple("STRAFE E / AIM N", 0f, -90f),
            Triple("STRAFE SE / AIM W", 45f, 180f)
        )

        val cols = 5
        val rows = 2
        val cellW = 240
        val cellH = 250
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            setShadowLayer(3f, 1f, 1f, 0xCC000000.toInt())
        }

        for (darkSlate in listOf(false, true)) {
            val bmp = Bitmap.createBitmap(cols * cellW, rows * cellH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawTexturedBg(canvas, bmp.width, bmp.height, sand, darkSlate)

            val engine = createEngine(context)
            val divider = Paint().apply {
                color = if (darkSlate) 0x44FFFFFF else 0x441B140C
                strokeWidth = 1.5f
            }

            poses.forEachIndexed { idx, (label, bodyDeg, aimDeg) ->
                val col = idx % cols
                val row = idx / cols
                val ox = col * cellW
                val oy = row * cellH
                val cx = ox + cellW * 0.5f
                val cy = oy + cellH * 0.54f

                if (col > 0) canvas.drawLine(ox.toFloat(), oy.toFloat(), ox.toFloat(), (oy + cellH).toFloat(), divider)
                if (row > 0) canvas.drawLine(ox.toFloat(), oy.toFloat(), (ox + cellW).toFloat(), oy.toFloat(), divider)

                engine.player.x = 0f
                engine.player.y = 0f
                engine.player.bodyAngle = bodyDeg * (PI / 180.0).toFloat()
                engine.player.aimAngle = aimDeg * (PI / 180.0).toFloat()
                engine.player.moveBlend = if (idx >= 8) 0.72f else 0.55f
                engine.player.walkPhase = (PI * 0.42).toFloat()
                engine.player.idlePhase = 0.8f
                Stage1OperatorRenderer.resetVisualMotion()

                canvas.save()
                canvas.clipRect(ox.toFloat(), oy.toFloat(), (ox + cellW).toFloat(), (oy + cellH).toFloat())
                canvas.translate(cx, cy)
                canvas.scale(2.75f, 2.75f)
                Stage1OperatorRenderer.drawOperatorPlayer(canvas, engine, 0f, GraphicsPreset.HIGH)
                canvas.restore()

                canvas.drawText(label, ox + 12f, oy + 26f, labelPaint)
            }

            savePng(bmp, if (darkSlate) "new_8_directions_slate.png" else "new_8_directions.png")
            val refineDir = File("build/reports/player_anatomy_refine").apply { mkdirs() }
            FileOutputStream(File(refineDir, if (darkSlate) "after_8_directions_slate.png" else "after_8_directions.png")).use {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bmp.recycle()
        }
    }

    @Test
    fun `renders idle walk run and action animation sequences`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tex = BattlefieldTextureCache.getOrLoad(context)
        val engine = createEngine(context)

        val cols = 4
        val rows = 4
        val cellW = 240
        val cellH = 220
        val bmp = Bitmap.createBitmap(cols * cellW, rows * cellH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawTexturedBg(canvas, bmp.width, bmp.height, tex.sandPaint, darkSlate = false)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f
            setShadowLayer(3f, 1f, 1f, 0xCC000000.toInt())
        }
        val rowLabels = listOf(
            listOf("IDLE t=0.0", "IDLE t=0.7", "IDLE t=1.4", "IDLE t=2.1"),
            listOf("WALK ph=0", "WALK ph=90", "WALK ph=180", "WALK ph=270"),
            listOf("RUN ph=0", "RUN ph=90", "RUN ph=180", "RUN ph=270"),
            listOf("FIRE + FLASH", "RELOAD MID", "HURT FLINCH", "DASH / COLLECT")
        )

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val ox = c * cellW
                val oy = r * cellH
                val cx = ox + cellW * 0.5f
                val cy = oy + cellH * 0.56f

                engine.player.x = 0f
                engine.player.y = 0f
                engine.player.bodyAngle = 0f
                engine.player.aimAngle = 0f
                engine.player.idlePhase = 0.4f
                engine.player.walkPhase = 0f
                engine.player.moveBlend = 0f
                engine.player.shootAnimTimer = 0f
                engine.player.muzzleFlashTimer = 0f
                engine.player.reloadTimer = 0f
                engine.player.hurtAnimTimer = 0f
                engine.player.hurtDirX = 0f
                engine.player.hurtDirY = 0f
                engine.player.hitFlash = 0f
                engine.player.collectAnimTimer = 0f
                engine.player.dashTimer = 0f
                Stage1OperatorRenderer.resetVisualMotion()

                when (r) {
                    0 -> { // Idle subtle breath/sway
                        engine.player.moveBlend = 0f
                        engine.player.idlePhase = c * 0.7f
                    }
                    1 -> { // Walk stride phases
                        engine.player.moveBlend = 0.55f
                        engine.player.walkPhase = (c * PI * 0.5).toFloat()
                    }
                    2 -> { // Full run stride phases
                        engine.player.moveBlend = 1.0f
                        engine.player.walkPhase = (c * PI * 0.5).toFloat()
                    }
                    3 -> when (c) {
                        0 -> {
                            engine.player.moveBlend = 0.35f
                            engine.player.shootAnimTimer = 0.14f
                            engine.player.muzzleFlashTimer = 0.055f
                        }
                        1 -> {
                            val total = engine.armoryState.effectiveReloadTime(engine.player.weapon)
                            engine.player.reloadTimer = total * 0.50f
                        }
                        2 -> {
                            engine.player.hurtAnimTimer = 0.24f
                            engine.player.hurtDirX = -1f
                            engine.player.hurtDirY = 0.3f
                            engine.player.hitFlash = 0.45f
                        }
                        3 -> {
                            engine.player.moveBlend = 1.0f
                            engine.player.walkPhase = (PI * 0.5).toFloat()
                            engine.player.dashTimer = 0.12f
                            engine.player.collectAnimTimer = 0.30f
                            engine.player.collectAnimKind = 1
                        }
                    }
                }

                canvas.save()
                canvas.clipRect(ox.toFloat(), oy.toFloat(), (ox + cellW).toFloat(), (oy + cellH).toFloat())
                canvas.translate(ox + cellW * 0.44f, cy)
                canvas.scale(2.20f, 2.20f)
                Stage1OperatorRenderer.drawOperatorPlayer(canvas, engine, 0f, GraphicsPreset.HIGH)
                canvas.restore()

                canvas.drawText(rowLabels[r][c], ox + 12f, oy + 24f, titlePaint)
            }
        }

        savePng(bmp, "new_poses_idle_walk_run.png")
        val refineDir = File("build/reports/player_anatomy_refine").apply { mkdirs() }
        FileOutputStream(File(refineDir, "after_poses_animation.png")).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bmp.recycle()
    }

    @Test
    fun `renders actual gameplay size 1_38x and old vs new comparison sheet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tex = BattlefieldTextureCache.getOrLoad(context)
        val engine = createEngine(context)

        // 1. Full 1280x720 phone frame at exact 1.38x zoom on Sandbox Lab
        val w = 1280
        val h = 720
        val gameplayBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        run {
            val canvas = Canvas(gameplayBmp)
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = 20f
            }
            val scale = engine.worldScale.coerceAtLeast(0.1f)
            val camX = engine.cameraX
            val camY = engine.cameraY
            val halfW = (w * 0.5f) / scale
            val halfH = (h * 0.5f) / scale

            canvas.drawColor(0xFF0E1115.toInt())
            canvas.save()
            canvas.translate(w * 0.5f, h * 0.5f)
            canvas.scale(scale, scale)
            canvas.translate(-camX, -camY)
            SandboxStageRenderer.drawWorldTerrainLayer(
                c = canvas,
                context = context,
                engine = engine,
                tex = tex,
                preset = GraphicsPreset.HIGH,
                labelPaint = labelPaint,
                viewL = camX - halfW,
                viewT = camY - halfH,
                viewR = camX + halfW,
                viewB = camY + halfH
            )
            Stage1OperatorRenderer.drawOperatorPlayer(canvas, engine, 0f, GraphicsPreset.HIGH)
            SandboxStageRenderer.drawWorldBorderLayer(canvas, context, engine, tex, GraphicsPreset.HIGH)
            canvas.restore()

            // Add small desert-ground inset at exact 1.38x gameplay scale to verify readability on bright ground too
            val insetW = 300
            val insetH = 220
            val insetRect = RectF(w - insetW - 24f, 24f, w - 24f, 24f + insetH)
            canvas.save()
            canvas.clipRect(insetRect)
            canvas.translate(insetRect.left, insetRect.top)
            drawTexturedBg(canvas, insetW, insetH, tex.sandPaint, darkSlate = false)
            canvas.translate(insetW * 0.5f, insetH * 0.54f)
            canvas.scale(scale, scale)
            engine.player.x = 0f
            engine.player.y = 0f
            engine.player.bodyAngle = 0f
            engine.player.aimAngle = 0f
            engine.player.moveBlend = 0.65f
            engine.player.walkPhase = (PI * 0.45).toFloat()
            Stage1OperatorRenderer.resetVisualMotion()
            Stage1OperatorRenderer.drawOperatorPlayer(canvas, engine, 0f, GraphicsPreset.HIGH)
            canvas.restore()

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = 0xAAFFFFFF.toInt()
                strokeWidth = 2f
            }
            canvas.drawRect(insetRect, borderPaint)
            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 15f
                setShadowLayer(2f, 1f, 1f, 0xCC000000.toInt())
            }
            canvas.drawText("BRIGHT GROUND (1.38x ACTUAL)", insetRect.left + 10f, insetRect.top + 22f, tagPaint)
            canvas.drawText("SANDBOX LAB DARK SLATE (1.38x ACTUAL)", 24f, 34f, tagPaint)
        }
        savePng(gameplayBmp, "actual_gameplay_scale_1_38x.png")

        // 2. Old vs New side-by-side comparison sheet (closeup + actual 1.38x phone scale)
        val legacyDirBmp = File("build/reports/player_redesign/baseline/legacy_8_directions.png")
            .takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
        val legacyPhoneBmp = File("build/reports/player_redesign/baseline/legacy_1_38x.png")
            .takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }

        val cmpW = 1280
        val cmpH = 760
        val cmpBmp = Bitmap.createBitmap(cmpW, cmpH, Bitmap.Config.ARGB_8888)
        val cmpCanvas = Canvas(cmpBmp)
        cmpCanvas.drawColor(0xFF171C22.toInt())

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF3F4F6.toInt()
            textSize = 22f
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 16f
        }

        cmpCanvas.drawText("OLD CHARACTER DESIGN (CROWDED SILHOUETTE)", 28f, 34f, headerPaint)
        cmpCanvas.drawText("NEW REDESIGNED OPERATOR (CLEAN SEPARATION)", 660f, 34f, headerPaint)

        // Left top: legacy zoomed closeup E, SE, N from legacy_8_directions.png (or placeholder label if missing)
        if (legacyDirBmp != null) {
            val lw = legacyDirBmp.width / 5
            val lh = legacyDirBmp.height / 2
            // Cell 0 (E), Cell 1 (SE) side by side
            cmpCanvas.drawBitmap(legacyDirBmp, Rect(0, 0, lw * 2, lh), Rect(28, 52, 616, 346), null)
        }

        // Right top: NEW zoomed closeup E, SE at identical scale on matching sand
        run {
            val newSand = Bitmap.createBitmap(588, 294, Bitmap.Config.ARGB_8888)
            val c = Canvas(newSand)
            drawTexturedBg(c, newSand.width, newSand.height, tex.sandPaint, darkSlate = false)
            val testEng = createEngine(context)
            listOf(0f to "NEW E (0 deg)", 45f to "NEW SE (45 deg)").forEachIndexed { i, (deg, lbl) ->
                testEng.player.x = 0f
                testEng.player.y = 0f
                testEng.player.bodyAngle = deg * (PI / 180.0).toFloat()
                testEng.player.aimAngle = deg * (PI / 180.0).toFloat()
                testEng.player.moveBlend = 0.72f
                testEng.player.walkPhase = (PI * 0.45).toFloat()
                Stage1OperatorRenderer.resetVisualMotion()
                c.save()
                c.clipRect(i * 294f, 0f, (i + 1) * 294f, 294f)
                c.translate(147f + i * 294f, 155f)
                c.scale(3.1f, 3.1f)
                Stage1OperatorRenderer.drawOperatorPlayer(c, testEng, 0f, GraphicsPreset.HIGH)
                c.restore()
                c.drawText(lbl, 16f + i * 294f, 26f, subPaint)
            }
            cmpCanvas.drawBitmap(newSand, 660f, 52f, null)
            newSand.recycle()
        }

        // Bottom row: Actual 1.38x phone gameplay scale comparison (360px wide center crop around player)
        cmpCanvas.drawText("ACTUAL GAMEPLAY SCALE 1.38x — OLD", 28f, 386f, subPaint)
        cmpCanvas.drawText("ACTUAL GAMEPLAY SCALE 1.38x — NEW", 660f, 386f, subPaint)
        val cropW = 340
        val cropH = 220
        val srcRect = Rect(w / 2 - cropW / 2, h / 2 - cropH / 2, w / 2 + cropW / 2, h / 2 + cropH / 2)
        if (legacyPhoneBmp != null) {
            cmpCanvas.drawBitmap(legacyPhoneBmp, srcRect, Rect(28, 400, 616, 730), null)
        }
        cmpCanvas.drawBitmap(gameplayBmp, srcRect, Rect(660, 400, 1248, 730), null)

        savePng(cmpBmp, "comparison_old_vs_new.png")

        // 3. Dedicated v2.3.0 -> Refined Anatomy comparison at 1.38x + closeup
        val refineDir = File("build/reports/player_anatomy_refine").apply { mkdirs() }
        fun saveRefine(b: Bitmap, fileName: String) {
            FileOutputStream(File(refineDir, fileName)).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        saveRefine(gameplayBmp, "after_1_38x.png")

        val beforeDirBmp = File(refineDir, "before/before_8_directions.png")
            .takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
        val beforePhoneBmp = File(refineDir, "before/before_1_38x.png")
            .takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }

        val refCmp = Bitmap.createBitmap(cmpW, cmpH, Bitmap.Config.ARGB_8888)
        val refCanvas = Canvas(refCmp)
        refCanvas.drawColor(0xFF171C22.toInt())
        refCanvas.drawText("BEFORE (v2.3.0 GEOMETRIC JOINTS)", 28f, 34f, headerPaint)
        refCanvas.drawText("AFTER (ANATOMICAL SILHOUETTE & GLOVES)", 660f, 34f, headerPaint)
        if (beforeDirBmp != null) {
            val lw = beforeDirBmp.width / 5
            val lh = beforeDirBmp.height / 2
            refCanvas.drawBitmap(beforeDirBmp, Rect(0, 0, lw * 2, lh), Rect(28, 52, 616, 346), null)
        }
        run {
            val newSand = Bitmap.createBitmap(588, 294, Bitmap.Config.ARGB_8888)
            val c = Canvas(newSand)
            drawTexturedBg(c, newSand.width, newSand.height, tex.sandPaint, darkSlate = false)
            val testEng = createEngine(context)
            listOf(0f to "AFTER E (0 deg)", 45f to "AFTER SE (45 deg)").forEachIndexed { i, (deg, lbl) ->
                testEng.player.x = 0f
                testEng.player.y = 0f
                testEng.player.bodyAngle = deg * (PI / 180.0).toFloat()
                testEng.player.aimAngle = deg * (PI / 180.0).toFloat()
                testEng.player.moveBlend = 0.72f
                testEng.player.walkPhase = (PI * 0.45).toFloat()
                Stage1OperatorRenderer.resetVisualMotion()
                c.save()
                c.clipRect(i * 294f, 0f, (i + 1) * 294f, 294f)
                c.translate(147f + i * 294f, 155f)
                c.scale(3.1f, 3.1f)
                Stage1OperatorRenderer.drawOperatorPlayer(c, testEng, 0f, GraphicsPreset.HIGH)
                c.restore()
                c.drawText(lbl, 16f + i * 294f, 26f, subPaint)
            }
            refCanvas.drawBitmap(newSand, 660f, 52f, null)
            newSand.recycle()
        }
        refCanvas.drawText("ACTUAL GAMEPLAY SCALE 1.38x — BEFORE", 28f, 386f, subPaint)
        refCanvas.drawText("ACTUAL GAMEPLAY SCALE 1.38x — AFTER", 660f, 386f, subPaint)
        if (beforePhoneBmp != null) {
            refCanvas.drawBitmap(beforePhoneBmp, srcRect, Rect(28, 400, 616, 730), null)
        }
        refCanvas.drawBitmap(gameplayBmp, srcRect, Rect(660, 400, 1248, 730), null)
        saveRefine(refCmp, "before_vs_after_1_38x.png")
        refCmp.recycle()
        beforeDirBmp?.recycle()
        beforePhoneBmp?.recycle()

        legacyDirBmp?.recycle()
        legacyPhoneBmp?.recycle()
        gameplayBmp.recycle()
        cmpBmp.recycle()
    }

    @Test
    fun `renders large 5x closeup artwork inspection sheet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tex = BattlefieldTextureCache.getOrLoad(context)
        val refineDir = File("build/reports/player_anatomy_refine").apply { mkdirs() }

        val cols = 3
        val rows = 2
        val cellW = 440
        val cellH = 420
        val bmp = Bitmap.createBitmap(cols * cellW, rows * cellH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawTexturedBg(canvas, bmp.width, bmp.height, tex.sandPaint, darkSlate = false)

        // Bottom row uses dark slate to verify edge legibility & shoulder continuity on both grounds
        val slateArea = Bitmap.createBitmap(bmp.width, cellH, Bitmap.Config.ARGB_8888)
        run {
            val sc = Canvas(slateArea)
            drawTexturedBg(sc, slateArea.width, slateArea.height, tex.sandPaint, darkSlate = true)
            canvas.drawBitmap(slateArea, 0f, cellH.toFloat(), null)
        }
        slateArea.recycle()

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            isFakeBoldText = true
            setShadowLayer(3f, 1f, 1f, 0xCC000000.toInt())
        }
        val divider = Paint().apply {
            color = 0x55FFFFFF
            strokeWidth = 2f
        }
        for (c in 1 until cols) {
            canvas.drawLine((c * cellW).toFloat(), 0f, (c * cellW).toFloat(), bmp.height.toFloat(), divider)
        }
        canvas.drawLine(0f, cellH.toFloat(), bmp.width.toFloat(), cellH.toFloat(), divider)

        val engine = createEngine(context)
        data class Spec(val label: String, val bodyDeg: Float, val aimDeg: Float, val setup: () -> Unit)
        val specs = listOf(
            Spec("CLOSE-UP 5.0x — IDLE / READY (E)", 0f, 0f) {
                engine.player.moveBlend = 0f
                engine.player.idlePhase = 0.25f
            },
            Spec("CLOSE-UP 5.0x — STRIDE & AIM (SE)", 45f, 45f) {
                engine.player.moveBlend = 0.85f
                engine.player.walkPhase = (PI * 0.48).toFloat()
            },
            Spec("CLOSE-UP 5.0x — STRAFE N / AIM E", -90f, 0f) {
                engine.player.moveBlend = 0.78f
                engine.player.walkPhase = (PI * 0.35).toFloat()
            },
            Spec("CLOSE-UP 5.0x — RELOAD SHOULDER/GLOVES", 0f, 0f) {
                val total = engine.armoryState.effectiveReloadTime(engine.player.weapon)
                engine.player.reloadTimer = total * 0.50f
            },
            Spec("CLOSE-UP 5.0x — HURT FLINCH JOINTS", -25f, 0f) {
                engine.player.hurtAnimTimer = 0.24f
                engine.player.hurtDirX = -1f
                engine.player.hurtDirY = 0.3f
            },
            Spec("CLOSE-UP 5.0x — RUN TURN & RIFLE GRIP (NE)", -45f, -15f) {
                engine.player.moveBlend = 1.0f
                engine.player.walkPhase = (PI * 0.90).toFloat()
            }
        )

        specs.forEachIndexed { idx, spec ->
            val col = idx % cols
            val row = idx / cols
            val ox = col * cellW
            val oy = row * cellH
            engine.player.x = 0f
            engine.player.y = 0f
            engine.player.bodyAngle = spec.bodyDeg * (PI / 180.0).toFloat()
            engine.player.aimAngle = spec.aimDeg * (PI / 180.0).toFloat()
            engine.player.idlePhase = 0.4f
            engine.player.walkPhase = 0f
            engine.player.moveBlend = 0f
            engine.player.shootAnimTimer = 0f
            engine.player.muzzleFlashTimer = 0f
            engine.player.reloadTimer = 0f
            engine.player.hurtAnimTimer = 0f
            engine.player.hurtDirX = 0f
            engine.player.hurtDirY = 0f
            engine.player.hitFlash = 0f
            engine.player.collectAnimTimer = 0f
            engine.player.dashTimer = 0f
            spec.setup()
            Stage1OperatorRenderer.resetVisualMotion()

            canvas.save()
            canvas.clipRect(ox.toFloat(), oy.toFloat(), (ox + cellW).toFloat(), (oy + cellH).toFloat())
            canvas.translate(ox + cellW * 0.46f, oy + cellH * 0.53f)
            canvas.scale(5.0f, 5.0f)
            Stage1OperatorRenderer.drawOperatorPlayer(canvas, engine, 0f, GraphicsPreset.HIGH)
            canvas.restore()

            canvas.drawText(spec.label, ox + 16f, oy + 32f, labelPaint)
        }

        FileOutputStream(File(refineDir, "large_closeup_artwork.png")).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bmp.recycle()
    }

    @Test
    fun `renders held item before vs after at 1_38x gameplay scale and weapon showcase`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tex = BattlefieldTextureCache.getOrLoad(context)
        val polishDir = File("build/reports/held_item_polish").apply { mkdirs() }
        fun savePolish(b: Bitmap, name: String) {
            FileOutputStream(File(polishDir, name)).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        // 1. Render full 1280x720 phone gameplay frame at exact 1.38x zoom (after)
        val w = 1280
        val h = 720
        val afterGameplayBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        run {
            val engine = createEngine(context)
            val canvas = Canvas(afterGameplayBmp)
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = 20f
            }
            val scale = engine.worldScale.coerceAtLeast(0.1f)
            val camX = engine.cameraX
            val camY = engine.cameraY
            val halfW = (w * 0.5f) / scale
            val halfH = (h * 0.5f) / scale

            canvas.drawColor(0xFF0E1115.toInt())
            canvas.save()
            canvas.translate(w * 0.5f, h * 0.5f)
            canvas.scale(scale, scale)
            canvas.translate(-camX, -camY)
            SandboxStageRenderer.drawWorldTerrainLayer(
                c = canvas,
                context = context,
                engine = engine,
                tex = tex,
                preset = GraphicsPreset.HIGH,
                labelPaint = labelPaint,
                viewL = camX - halfW,
                viewT = camY - halfH,
                viewR = camX + halfW,
                viewB = camY + halfH
            )
            Stage1OperatorRenderer.drawOperatorPlayer(canvas, engine, 0f, GraphicsPreset.HIGH)
            SandboxStageRenderer.drawWorldBorderLayer(canvas, context, engine, tex, GraphicsPreset.HIGH)
            canvas.restore()

            val insetW = 300
            val insetH = 220
            val insetRect = RectF(w - insetW - 24f, 24f, w - 24f, 24f + insetH)
            canvas.save()
            canvas.clipRect(insetRect)
            canvas.translate(insetRect.left, insetRect.top)
            drawTexturedBg(canvas, insetW, insetH, tex.sandPaint, darkSlate = false)
            canvas.translate(insetW * 0.5f, insetH * 0.54f)
            canvas.scale(scale, scale)
            engine.player.x = 0f
            engine.player.y = 0f
            engine.player.bodyAngle = 0f
            engine.player.aimAngle = 0f
            engine.player.moveBlend = 0.65f
            engine.player.walkPhase = (PI * 0.45).toFloat()
            Stage1OperatorRenderer.resetVisualMotion()
            Stage1OperatorRenderer.drawOperatorPlayer(canvas, engine, 0f, GraphicsPreset.HIGH)
            canvas.restore()

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = 0xAAFFFFFF.toInt()
                strokeWidth = 2f
            }
            canvas.drawRect(insetRect, borderPaint)
        }
        savePolish(afterGameplayBmp, "after_1_38x.png")

        // 2. Render BEFORE vs AFTER comparison sheet (5.0x closeup + actual 1.38x dark slate + actual 1.38x sand)
        val beforeGameplayBmp = File(polishDir, "before/before_1_38x.png")
            .takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
        val beforeCloseupBmp = File(polishDir, "before/before_closeup.png")
            .takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }

        val cmpW = 1280
        val cmpH = 780
        val cmpBmp = Bitmap.createBitmap(cmpW, cmpH, Bitmap.Config.ARGB_8888)
        val cmpCanvas = Canvas(cmpBmp)
        cmpCanvas.drawColor(0xFF171C22.toInt())

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF3F4F6.toInt()
            textSize = 22f
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 16f
        }
        cmpCanvas.drawText("BEFORE (v2.3.1 HELD ITEM)", 28f, 34f, headerPaint)
        cmpCanvas.drawText("AFTER (POLISHED HELD-ITEM SILHOUETTE)", 660f, 34f, headerPaint)

        // Top left: Before 5.0x cell 0 & cell 1 from before_closeup.png (880x420 -> scaled into 588x280)
        if (beforeCloseupBmp != null) {
            val cw = beforeCloseupBmp.width / 3
            val ch = beforeCloseupBmp.height / 2
            cmpCanvas.drawBitmap(beforeCloseupBmp, Rect(0, 0, cw * 2, ch), Rect(28, 52, 616, 332), null)
        }
        // Top right: After 5.0x E (Idle) & SE (Stride)
        run {
            val afterSheet = Bitmap.createBitmap(880, 420, Bitmap.Config.ARGB_8888)
            val ac = Canvas(afterSheet)
            drawTexturedBg(ac, afterSheet.width, afterSheet.height, tex.sandPaint, darkSlate = false)
            val eng = createEngine(context)
            listOf(
                Triple("AFTER E (IDLE)", 0f, 0f) to 0f,
                Triple("AFTER SE (STRIDE)", 45f, 45f) to 0.85f
            ).forEachIndexed { idx, (triple, mb) ->
                val (lbl, bd, ad) = triple
                eng.player.x = 0f
                eng.player.y = 0f
                eng.player.bodyAngle = bd * (PI / 180.0).toFloat()
                eng.player.aimAngle = ad * (PI / 180.0).toFloat()
                eng.player.moveBlend = mb
                eng.player.walkPhase = (PI * 0.48).toFloat()
                Stage1OperatorRenderer.resetVisualMotion()
                ac.save()
                ac.clipRect(idx * 440f, 0f, (idx + 1) * 440f, 420f)
                ac.translate(idx * 440f + 202f, 222f)
                ac.scale(5.0f, 5.0f)
                Stage1OperatorRenderer.drawOperatorPlayer(ac, eng, 0f, GraphicsPreset.HIGH)
                ac.restore()
                ac.drawText(lbl, idx * 440f + 16f, 30f, headerPaint)
            }
            cmpCanvas.drawBitmap(afterSheet, null, Rect(660, 52, 1248, 332), null)
            afterSheet.recycle()
        }

        // Bottom row: Actual 1.38x gameplay scale side-by-side (dark slate center + bright sand inset crop)
        cmpCanvas.drawText("GAMEPLAY SIZE 1.38x (DARK & BRIGHT) — BEFORE", 28f, 366f, subPaint)
        cmpCanvas.drawText("GAMEPLAY SIZE 1.38x (DARK & BRIGHT) — AFTER", 660f, 366f, subPaint)
        val darkCrop = Rect(w / 2 - 150, h / 2 - 110, w / 2 + 150, h / 2 + 110)
        val sandCrop = Rect(w - 300 - 24, 24, w - 24, 24 + 220)
        if (beforeGameplayBmp != null) {
            cmpCanvas.drawBitmap(beforeGameplayBmp, darkCrop, Rect(28, 382, 318, 742), null)
            cmpCanvas.drawBitmap(beforeGameplayBmp, sandCrop, Rect(326, 382, 616, 742), null)
        }
        cmpCanvas.drawBitmap(afterGameplayBmp, darkCrop, Rect(660, 382, 950, 742), null)
        cmpCanvas.drawBitmap(afterGameplayBmp, sandCrop, Rect(958, 382, 1248, 742), null)

        savePolish(cmpBmp, "held_item_before_vs_after.png")
        cmpBmp.recycle()
        afterGameplayBmp.recycle()
        beforeGameplayBmp?.recycle()
        beforeCloseupBmp?.recycle()

        // 3. Render 12-weapon showcase grid (4.0x zoom across distinct categories & hand grips)
        val showcaseWeapons = listOf(
            WeaponType.M4A1,
            WeaponType.AK47,
            WeaponType.FAMAS,
            WeaponType.M14,
            WeaponType.MP5,
            WeaponType.P90,
            WeaponType.REMINGTON_870,
            WeaponType.SPAS_12,
            WeaponType.M249,
            WeaponType.BARRETT_M82,
            WeaponType.RPG7,
            WeaponType.MINIGUN,
            WeaponType.PISTOL,
            WeaponType.REVOLVER,
            WeaponType.UZI
        )
        val sCols = 5
        val sRows = 3
        val sCellW = 280
        val sCellH = 260
        val gridBmp = Bitmap.createBitmap(sCols * sCellW, sRows * sCellH, Bitmap.Config.ARGB_8888)
        val gridCanvas = Canvas(gridBmp)
        drawTexturedBg(gridCanvas, gridBmp.width, gridBmp.height, tex.sandPaint, darkSlate = false)
        // Middle row dark slate to prove contrast across both light & dark grounds
        val midSlate = Bitmap.createBitmap(gridBmp.width, sCellH, Bitmap.Config.ARGB_8888)
        run {
            val sc = Canvas(midSlate)
            drawTexturedBg(sc, midSlate.width, midSlate.height, tex.sandPaint, darkSlate = true)
            gridCanvas.drawBitmap(midSlate, 0f, sCellH.toFloat(), null)
        }
        midSlate.recycle()

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            isFakeBoldText = true
            setShadowLayer(3f, 1f, 1f, 0xCC000000.toInt())
        }
        val eng = createEngine(context)
        showcaseWeapons.forEachIndexed { idx, wp ->
            val col = idx % sCols
            val row = idx / sCols
            val ox = col * sCellW
            val oy = row * sCellH
            eng.player.x = 0f
            eng.player.y = 0f
            eng.player.weapon = wp
            eng.player.bodyAngle = 0f
            eng.player.aimAngle = 0f
            eng.player.moveBlend = 0.45f
            eng.player.walkPhase = (PI * 0.4).toFloat()
            Stage1OperatorRenderer.resetVisualMotion()

            gridCanvas.save()
            gridCanvas.clipRect(ox.toFloat(), oy.toFloat(), (ox + sCellW).toFloat(), (oy + sCellH).toFloat())
            gridCanvas.translate(ox + sCellW * 0.31f, oy + sCellH * 0.54f)
            gridCanvas.scale(3.4f, 3.4f)
            Stage1OperatorRenderer.drawOperatorPlayer(gridCanvas, eng, 0f, GraphicsPreset.HIGH)
            gridCanvas.restore()
            gridCanvas.drawText(wp.displayName, ox + 14f, oy + 28f, labelPaint)
        }
        savePolish(gridBmp, "weapon_showcase_grid.png")
        gridBmp.recycle()
    }
}
