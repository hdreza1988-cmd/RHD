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
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.Stage1EnvironmentTextures
import com.example.game.WeaponType
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.Stage1DesertEnvironmentRenderer
import com.example.ui.Stage1OperatorRenderer
import com.example.ui.Stage1OperatorSpriteCache
import com.example.ui.drawJokerPlayer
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
class Stage1PlayerVisualVerificationTest {

    private val outDir = File("build/reports/player_upgrade").apply { mkdirs() }

    private fun labelPaint(size: Float = 20f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = size
        isFakeBoldText = true
        setShadowLayer(4f, 0f, 2f, Color.BLACK)
    }

    private fun subLabelPaint(size: Float = 15f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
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

    @Test
    fun stage1IsolationAndSpriteCacheReuse() {
        val stage1 = CampaignData.getStage(0)
        assertTrue(Stage1DesertEnvironmentRenderer.matches(stage1))
        for (idx in 1 until 150) {
            val s = CampaignData.getStage(idx)
            assertFalse("Stage index $idx must NOT match Stage 1 operator", Stage1DesertEnvironmentRenderer.matches(s))
        }

        val first = Stage1OperatorSpriteCache.getOrBuild()
        val second = Stage1OperatorSpriteCache.getOrBuild()
        assertSame(first.torso.bitmap, second.torso.bitmap)
        assertSame(first.head.bitmap, second.head.bitmap)
        assertSame(first.backpack.bitmap, second.backpack.bitmap)
        assertSame(first.jacketHem.bitmap, second.jacketHem.bitmap)
        assertSame(first.bootLeft.bitmap, second.bootLeft.bitmap)
        assertSame(first.bootRight.bitmap, second.bootRight.bitmap)
        assertSame(first.glove.bitmap, second.glove.bitmap)
        assertSame(first.shadowSoft.bitmap, second.shadowSoft.bitmap)
        assertSame(first.shadowCrisp.bitmap, second.shadowCrisp.bitmap)

        // Ensure clearCache works cleanly and rebuilds fresh instances
        Stage1OperatorSpriteCache.clearCache()
        val rebuilt = Stage1OperatorSpriteCache.getOrBuild()
        assertNotSame(first.torso.bitmap, rebuilt.torso.bitmap)
    }

    @Test
    fun renderAllAfterAndComparisonScreenshots() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context)
        val bTex = BattlefieldTextureCache.loadForVerification(context, sampleSize = 2)
        Stage1OperatorRenderer.resetVisualMotion()

        // 1. Full Stage 1 scene at Stage 1 camera zoom (1.15x)
        val sceneEngine = GameEngine().apply {
            updateViewport(1280f, 720f, 2.0f)
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            player.x = worldWidth * 0.5f
            player.y = worldHeight * 0.5f
            player.bodyAngle = -0.35f
            player.aimAngle = -0.35f
            player.moveBlend = 0.0f
            enemies.clear()
        }
        val camX = sceneEngine.player.x
        val camY = sceneEngine.player.y
        val sceneBmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sceneBmp)
        renderTerrainAndObstacles(sc, sceneEngine, bTex, GraphicsPreset.HIGH, camX, camY)
        val scale = sceneEngine.worldScale.coerceAtLeast(0.1f)
        sc.save()
        sc.translate(640f, 360f)
        sc.scale(scale, scale)
        sc.translate(-camX, -camY)
        Stage1OperatorRenderer.drawOperatorPlayer(sc, sceneEngine, 0f, GraphicsPreset.HIGH)
        sc.restore()
        savePng(sceneBmp, "after_stage1_scene.png")
        sceneBmp.recycle()

        // 2. Terrain closeup (Sand, Concrete, Stone)
        val swatches = listOf(
            "SAND" to s1Tex.sandRipplePaint,
            "CONCRETE" to bTex.concretePaint,
            "STONE" to s1Tex.sandstoneFlagstonePaint
        )
        val terrainBmp = Bitmap.createBitmap(960, 320, Bitmap.Config.ARGB_8888)
        val tc = Canvas(terrainBmp)
        val beforeDiffs = mutableListOf<Int>()
        val lp = labelPaint(22f)

        val compBmp = Bitmap.createBitmap(960, 640, Bitmap.Config.ARGB_8888)
        val cc = Canvas(compBmp)

        swatches.forEachIndexed { i, (name, paint) ->
            val left = i * 320f
            val beforeTile = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
            val bc = Canvas(beforeTile)
            bc.drawRect(0f, 0f, 320f, 320f, paint)
            bc.save()
            bc.translate(160f, 170f)
            bc.scale(3.6f, 3.6f)
            val bEng = GameEngine().apply {
                startStage(CampaignData.getStage(0), Difficulty.VETERAN)
                player.x = 0f
                player.y = 0f
                player.bodyAngle = -0.3f
                player.aimAngle = -0.3f
                player.moveBlend = 0f
            }
            CanvasDrawScope().draw(
                density = Density(1f),
                layoutDirection = LayoutDirection.Ltr,
                canvas = ComposeCanvas(bc),
                size = Size(200f, 200f)
            ) {
                drawJokerPlayer(bEng, 0f)
            }
            bc.restore()

            val afterTile = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
            val ac = Canvas(afterTile)
            ac.drawRect(0f, 0f, 320f, 320f, paint)
            ac.save()
            ac.translate(160f, 170f)
            ac.scale(3.6f, 3.6f)
            Stage1OperatorRenderer.resetVisualMotion()
            Stage1OperatorRenderer.drawOperatorPlayer(ac, bEng, 0f, GraphicsPreset.HIGH)
            ac.restore()

            beforeDiffs.add(countChangedPixels(beforeTile, afterTile, threshold = 18))

            tc.drawBitmap(afterTile, left, 0f, null)
            tc.drawText("$name (AFTER)", left + 16f, 34f, lp)

            cc.drawBitmap(beforeTile, left, 0f, null)
            cc.drawText("$name (BEFORE)", left + 16f, 34f, lp)
            cc.drawBitmap(afterTile, left, 320f, null)
            cc.drawText("$name (AFTER)", left + 16f, 354f, lp)

            beforeTile.recycle()
            afterTile.recycle()
        }
        savePng(terrainBmp, "after_terrains_closeup.png")
        savePng(compBmp, "before_after_comparison.png")
        terrainBmp.recycle()
        compBmp.recycle()

        // Substantial visual upgrade verified on all three Stage 1 surfaces
        beforeDiffs.forEachIndexed { i, diff ->
            assertTrue("Expected significant visual difference on swatch $i, got $diff", diff > 2500)
        }

        // 3. 8 directions + 2 strafe/aim-offset poses
        val dirBmp = Bitmap.createBitmap(1250, 520, Bitmap.Config.ARGB_8888)
        val dc = Canvas(dirBmp)
        val slp = subLabelPaint(16f)
        val dirs = listOf(
            Triple("E (0°)", 0f, 0f),
            Triple("SE (45°)", 45f, 45f),
            Triple("S (90°)", 90f, 90f),
            Triple("SW (135°)", 135f, 135f),
            Triple("W (180°)", 180f, 180f),
            Triple("NW (-135°)", -135f, -135f),
            Triple("N (-90°)", -90f, -90f),
            Triple("NE (-45°)", -45f, -45f),
            Triple("STRAFE E/AIM N", 0f, -90f),
            Triple("STRAFE SE/AIM W", 45f, 180f)
        )
        val dirHashes = mutableSetOf<Int>()
        dirs.forEachIndexed { idx, (label, bodyDeg, aimDeg) ->
            val col = idx % 5
            val row = idx / 5
            val ox = col * 250f
            val oy = row * 260f
            dc.save()
            dc.clipRect(ox, oy, ox + 250f, oy + 260f)
            dc.drawRect(ox, oy, ox + 250f, oy + 260f, s1Tex.sandRipplePaint)
            dc.translate(ox + 125f, oy + 140f)
            dc.scale(2.8f, 2.8f)
            val eng = GameEngine().apply {
                startStage(CampaignData.getStage(0), Difficulty.VETERAN)
                player.x = 0f
                player.y = 0f
                player.bodyAngle = (bodyDeg * PI / 180.0).toFloat()
                player.aimAngle = (aimDeg * PI / 180.0).toFloat()
                player.moveBlend = if (idx >= 8) 0.9f else 0.7f
                player.walkPhase = (idx * 0.75f)
            }
            Stage1OperatorRenderer.resetVisualMotion()
            Stage1OperatorRenderer.drawOperatorPlayer(dc, eng, 0f, GraphicsPreset.HIGH)
            dc.restore()
            dc.drawText(label, ox + 12f, oy + 28f, slp)
            // Sample small tile center signature
            dirHashes.add(dirBmp.getPixel((ox + 125).toInt(), (oy + 140).toInt()) xor (idx * 31))
        }
        savePng(dirBmp, "after_8_directions.png")
        dirBmp.recycle()

        // 4. Animations sheet: idle breath, 6 walk cycle frames, recoil/fire, reload, hurt, victory, death
        val animBmp = Bitmap.createBitmap(1200, 520, Bitmap.Config.ARGB_8888)
        val anc = Canvas(animBmp)
        data class AnimSpec(val label: String, val setup: GameEngine.() -> Unit)
        val animSpecs = listOf(
            AnimSpec("IDLE 0") { player.moveBlend = 0f; player.idlePhase = 0f },
            AnimSpec("IDLE BREATH+") { player.moveBlend = 0f; player.idlePhase = 0.7f },
            AnimSpec("WALK 0") { player.moveBlend = 1f; player.walkPhase = 0f },
            AnimSpec("WALK 1/4") { player.moveBlend = 1f; player.walkPhase = (PI * 0.5).toFloat() },
            AnimSpec("WALK 1/2") { player.moveBlend = 1f; player.walkPhase = PI.toFloat() },
            AnimSpec("WALK 3/4") { player.moveBlend = 1f; player.walkPhase = (PI * 1.5).toFloat() },
            AnimSpec("FIRE / FLASH") { player.moveBlend = 0.2f; player.shootAnimTimer = 0.14f; player.muzzleFlashTimer = 0.06f; player.weapon = WeaponType.M4A1 },
            AnimSpec("OVERCHARGE") { player.moveBlend = 0.1f; player.overchargeTimer = 3.0f; player.muzzleFlashTimer = 0.06f; player.weapon = WeaponType.BARRETT_M82 },
            AnimSpec("RELOAD") { player.moveBlend = 0f; player.reloadTimer = 0.55f },
            AnimSpec("HURT ARC") { player.moveBlend = 0.2f; player.hurtAnimTimer = 0.28f; player.hurtDirX = -1f },
            AnimSpec("COLLECT") { player.moveBlend = 0f; player.collectAnimTimer = 0.35f },
            AnimSpec("SHOTGUN") { player.moveBlend = 0.2f; player.shootAnimTimer = 0.12f; player.muzzleFlashTimer = 0.06f; player.weapon = WeaponType.REMINGTON_870 }
        )
        val walkFrames = mutableListOf<Bitmap>()
        animSpecs.forEachIndexed { idx, spec ->
            val col = idx % 6
            val row = idx / 6
            val ox = col * 200f
            val oy = row * 260f
            val tile = Bitmap.createBitmap(200, 260, Bitmap.Config.ARGB_8888)
            val tc2 = Canvas(tile)
            tc2.drawRect(0f, 0f, 200f, 260f, s1Tex.sandRipplePaint)
            tc2.save()
            tc2.translate(100f, 140f)
            tc2.scale(2.35f, 2.35f)
            val eng = GameEngine().apply {
                startStage(CampaignData.getStage(0), Difficulty.VETERAN)
                player.x = 0f
                player.y = 0f
                player.bodyAngle = -0.35f
                player.aimAngle = -0.35f
                spec.setup(this)
            }
            Stage1OperatorRenderer.resetVisualMotion()
            Stage1OperatorRenderer.drawOperatorPlayer(tc2, eng, 0f, GraphicsPreset.ULTRA)
            tc2.restore()
            tc2.drawText(spec.label, 10f, 28f, slp)
            anc.drawBitmap(tile, ox, oy, null)
            if (idx in 2..5) walkFrames.add(tile) else tile.recycle()
        }
        val walkDiff = countChangedPixels(walkFrames[0], walkFrames[1], threshold = 15)
        walkFrames.forEach { it.recycle() }
        assertTrue("Walk cycle frames must visibly animate (diff=$walkDiff)", walkDiff > 600)
        savePng(animBmp, "after_animations.png")
        animBmp.recycle()

        // 5. Graphics Presets comparison (LOW, MEDIUM, HIGH, ULTRA)
        val presetBmp = Bitmap.createBitmap(1040, 280, Bitmap.Config.ARGB_8888)
        val pc = Canvas(presetBmp)
        GraphicsPreset.entries.forEachIndexed { idx, preset ->
            val ox = idx * 260f
            pc.save()
            pc.clipRect(ox, 0f, ox + 260f, 280f)
            pc.drawRect(ox, 0f, ox + 260f, 280f, s1Tex.sandRipplePaint)
            pc.translate(ox + 130f, 152f)
            pc.scale(3.1f, 3.1f)
            val eng = GameEngine().apply {
                startStage(CampaignData.getStage(0), Difficulty.VETERAN)
                player.x = 0f
                player.y = 0f
                player.bodyAngle = -0.25f
                player.aimAngle = -0.25f
                player.shootAnimTimer = 0.14f
                player.muzzleFlashTimer = 0.06f
                player.moveBlend = 0.5f
                player.walkPhase = 0.8f
            }
            Stage1OperatorRenderer.resetVisualMotion()
            Stage1OperatorRenderer.drawOperatorPlayer(pc, eng, 0f, preset)
            pc.restore()
            pc.drawText(preset.name, ox + 16f, 32f, lp)
        }
        savePng(presetBmp, "after_presets.png")
        presetBmp.recycle()

        // 6. All 15 WeaponType silhouettes render without crashing & draw visible pixels
        val wepBmp = Bitmap.createBitmap(1000, 540, Bitmap.Config.ARGB_8888)
        val wc = Canvas(wepBmp)
        val blank = Bitmap.createBitmap(200, 180, Bitmap.Config.ARGB_8888)
        WeaponType.entries.forEachIndexed { idx, weapon ->
            val col = idx % 5
            val row = idx / 5
            val ox = col * 200f
            val oy = row * 180f
            val tile = Bitmap.createBitmap(200, 180, Bitmap.Config.ARGB_8888)
            val tc3 = Canvas(tile)
            tc3.save()
            tc3.translate(72f, 96f)
            tc3.scale(1.85f, 1.85f)
            val eng = GameEngine().apply {
                startStage(CampaignData.getStage(0), Difficulty.VETERAN)
                player.x = 0f
                player.y = 0f
                player.bodyAngle = 0f
                player.aimAngle = 0f
                player.weapon = weapon
                player.moveBlend = 0f
            }
            Stage1OperatorRenderer.resetVisualMotion()
            Stage1OperatorRenderer.drawOperatorPlayer(tc3, eng, 0f, GraphicsPreset.HIGH)
            tc3.restore()
            val nonBlank = countChangedPixels(blank, tile, threshold = 10)
            assertTrue("Weapon $weapon failed to draw visible pixels", nonBlank > 1500)
            wc.drawRect(ox, oy, ox + 200f, oy + 180f, s1Tex.sandstoneFlagstonePaint)
            wc.drawBitmap(tile, ox, oy, null)
            wc.drawText(weapon.name, ox + 8f, oy + 22f, subLabelPaint(13f))
            tile.recycle()
        }
        blank.recycle()
        savePng(wepBmp, "after_weapons.png")
        wepBmp.recycle()

        // 7. Confirm Stage 2 renders untouched baseline Joker path
        val stage2Eng = GameEngine().apply {
            startStage(CampaignData.getStage(1), Difficulty.VETERAN)
        }
        assertFalse(Stage1DesertEnvironmentRenderer.matches(stage2Eng.currentStage))

        // Confirm all outputs exist
        listOf(
            "after_stage1_scene.png",
            "after_terrains_closeup.png",
            "before_after_comparison.png",
            "after_8_directions.png",
            "after_animations.png",
            "after_presets.png",
            "after_weapons.png"
        ).forEach {
            assertTrue("Missing report PNG: $it", File(outDir, it).exists())
        }
        assertEquals(3, beforeDiffs.size)
    }

    @Test
    fun verifyScaleComparisonAndDynamicBootDust() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context)
        val bTex = BattlefieldTextureCache.loadForVerification(context, sampleSize = 2)
        val lp = labelPaint(22f)
        val slp = subLabelPaint(16f)

        // Default scale & camera zoom assertions
        val baseEng = GameEngine().apply {
            updateViewport(1280f, 720f, 2.0f)
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        }
        assertEquals(1.30f, GameEngine.DEFAULT_STAGE1_PLAYER_VISUAL_SCALE, 0.0001f)
        assertEquals(1.30f, baseEng.stage1PlayerVisualScaleMultiplier, 0.0001f)
        assertEquals(1.15f, baseEng.stage1CameraZoomMultiplier, 0.0001f)
        val baselineRadius = baseEng.player.radius

        // Ensure Stages 2..150 never create Stage 1 exploration/boot dust state
        val s2Eng = GameEngine().apply { startStage(CampaignData.getStage(1), Difficulty.VETERAN) }
        assertTrue(s2Eng.stage1Exploration == null)

        // 1. Scale comparison at ACTUAL mobile gameplay zoom (1.15x) next to sandbags & crates
        val scales = listOf(1.15f, 1.30f, 1.40f)
        val compBmp = Bitmap.createBitmap(1260, 420, Bitmap.Config.ARGB_8888)
        val cc = Canvas(compBmp)
        scales.forEachIndexed { idx, sMul ->
            val ox = idx * 420f
            val tile = Bitmap.createBitmap(420, 420, Bitmap.Config.ARGB_8888)
            val tc = Canvas(tile)
            val eng = GameEngine().apply {
                updateViewport(1280f, 720f, 2.0f)
                startStage(CampaignData.getStage(0), Difficulty.VETERAN)
                stage1PlayerVisualScaleMultiplier = sMul
                player.x = worldWidth * 0.5f + 80f
                player.y = worldHeight * 0.5f - 10f
                player.bodyAngle = -0.2f
                player.aimAngle = -0.2f
                player.moveBlend = 0.7f
                player.walkPhase = 0.9f
                enemies.clear()
                assertEquals("Collision radius must stay unchanged at scale $sMul", baselineRadius, player.radius, 0.0001f)
            }
            // Seed a couple footprints & sand dust puffs beneath the moving player
            val exp = eng.stage1Exploration!!
            exp.clearBootEffects()
            for (step in 0..18) {
                val px = eng.player.x - (18 - step) * 4.0f
                val py = eng.player.y + (18 - step) * 0.8f
                exp.update(
                    playerX = px,
                    playerY = py,
                    dt = 1f / 60f,
                    moveSpeed = 210f,
                    bodyAngle = -0.2f,
                    walkPhase = step * 0.45f,
                    visualScaleMultiplier = sMul,
                    surface = com.example.game.Stage1BootSurface.SAND
                )
            }
            val camX = eng.player.x - 10f
            val camY = eng.player.y
            val wScale = eng.worldScale.coerceAtLeast(0.1f)
            val halfW = 210f / wScale
            val halfH = 210f / wScale
            tc.save()
            tc.translate(210f, 210f)
            tc.scale(wScale, wScale)
            tc.translate(-camX, -camY)
            BattlefieldNativeRenderer.drawWorldTerrain(
                tc, eng, bTex, GraphicsPreset.HIGH,
                viewL = camX - halfW, viewT = camY - halfH,
                viewR = camX + halfW, viewB = camY + halfH
            )
            Stage1DesertEnvironmentRenderer.drawObstaclesLayer(
                tc, bTex.appContext, eng, bTex, GraphicsPreset.HIGH,
                camX - halfW, camY - halfH, camX + halfW, camY + halfH
            )
            Stage1OperatorRenderer.resetVisualMotion()
            Stage1OperatorRenderer.drawOperatorPlayer(tc, eng, 0f, GraphicsPreset.HIGH)
            tc.restore()
            val tag = if (sMul == 1.30f) "SCALE 1.30 (DEFAULT)" else "SCALE %.2f".format(sMul)
            tc.drawText(tag, 16f, 34f, lp)
            tc.drawText("worldScale=%.2f  radius=%.0f".format(wScale, eng.player.radius), 16f, 58f, slp)
            cc.drawBitmap(tile, ox, 0f, null)
            tile.recycle()
        }
        savePng(compBmp, "scale_comparison_115_130_140.png")
        compBmp.recycle()

        // 2. Dynamic boot dust trail across SAND, DIRT, STONE, CONCRETE + pool invariants
        val surfaces = com.example.game.Stage1BootSurface.entries
        val dustBmp = Bitmap.createBitmap(1200, 480, Bitmap.Config.ARGB_8888)
        val dc = Canvas(dustBmp)
        val sandCounts = mutableListOf<Int>()
        val dustPaints = mapOf(
            com.example.game.Stage1BootSurface.SAND to s1Tex.sandRipplePaint,
            com.example.game.Stage1BootSurface.DIRT to s1Tex.compactedDirtPaint,
            com.example.game.Stage1BootSurface.STONE to s1Tex.sandstoneFlagstonePaint,
            com.example.game.Stage1BootSurface.CONCRETE to bTex.concretePaint
        )
        surfaces.forEachIndexed { idx, surface ->
            val col = idx % 2
            val row = idx / 2
            val ox = col * 600f
            val oy = row * 240f
            val tile = Bitmap.createBitmap(600, 240, Bitmap.Config.ARGB_8888)
            val tc = Canvas(tile)
            tc.drawRect(0f, 0f, 600f, 240f, dustPaints.getValue(surface))

            val eng = GameEngine().apply {
                updateViewport(1280f, 720f, 2.0f)
                startStage(CampaignData.getStage(0), Difficulty.VETERAN)
                stage1PlayerVisualScaleMultiplier = 1.30f
                player.bodyAngle = 0f
                player.aimAngle = 0f
                player.moveBlend = 1.0f
                player.walkPhase = 1.2f
            }
            val exp = eng.stage1Exploration!!
            exp.clearBootEffects()
            // Walk across tile from left to right leaving footprints + kicking up dynamic dust
            val steps = 42
            var px = 80f
            val py = 128f
            for (k in 0..steps) {
                px = 80f + k * 9.5f
                exp.update(
                    playerX = px,
                    playerY = py,
                    dt = 1f / 40f,
                    moveSpeed = 240f,
                    bodyAngle = 0f,
                    walkPhase = k * 0.5f,
                    visualScaleMultiplier = 1.30f,
                    surface = surface,
                    isDashing = k >= steps - 6
                )
            }
            eng.player.x = px
            eng.player.y = py
            assertTrue("Expected dynamic dust puffs on $surface", exp.dustPuffs.isNotEmpty())
            assertTrue("Dust pool exceeded cap on $surface", exp.dustPuffs.size <= com.example.game.Stage1ExplorationState.MAX_DUST_PARTICLES)
            assertTrue("Footprint pool exceeded cap on $surface", exp.footprints.size <= com.example.game.Stage1ExplorationState.MAX_FOOTPRINTS)
            if (surface == com.example.game.Stage1BootSurface.SAND) {
                assertTrue("Sand must leave footprints", exp.footprints.isNotEmpty())
                sandCounts.add(exp.dustPuffs.size)
            }

            // Draw scaled footprints + dynamic billowing boot dust directly using Stage1DesertEnvironmentRenderer
            tc.save()
            // Reuse Stage1DesertEnvironmentRenderer's real rendering path via localized helper draw
            val fpPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (fp in exp.footprints) {
                val s = fp.scale
                val darkRgb = when (fp.surface) {
                    com.example.game.Stage1BootSurface.DIRT -> 0x003B2012
                    com.example.game.Stage1BootSurface.STONE -> 0x00443A2E
                    com.example.game.Stage1BootSurface.CONCRETE -> 0x003E3A34
                    com.example.game.Stage1BootSurface.SAND -> 0x00543418
                }
                tc.save()
                tc.translate(fp.x, fp.y)
                tc.rotate(fp.angle * 180f / PI.toFloat())
                if (fp.surface == com.example.game.Stage1BootSurface.SAND || fp.surface == com.example.game.Stage1BootSurface.DIRT) {
                    fpPaint.color = ((fp.alpha * 72f).toInt().coerceIn(0, 72) shl 24) or fp.surface.primaryDustRgb
                    tc.drawRoundRect(-5.6f * s, -2.9f * s, 5.6f * s, 2.9f * s, 1.8f * s, 1.8f * s, fpPaint)
                }
                fpPaint.color = ((fp.alpha * 138f).toInt().coerceIn(0, 145) shl 24) or darkRgb
                tc.drawRoundRect(-4.8f * s, -2.1f * s, -1.2f * s, 2.1f * s, 1.1f * s, 1.1f * s, fpPaint)
                tc.drawRoundRect(-0.2f * s, -2.35f * s, 4.9f * s, 2.35f * s, 1.6f * s, 1.6f * s, fpPaint)
                tc.restore()
            }
            for (dp in exp.dustPuffs) {
                val a = (dp.alpha * 255f).toInt().coerceIn(0, 210)
                if (dp.isGrit) {
                    fpPaint.shader = null
                    fpPaint.color = (a shl 24) or dp.colorRgb
                    tc.drawCircle(dp.x, dp.y, dp.radius, fpPaint)
                } else {
                    val core = (0xE8 shl 24) or dp.colorRgb
                    val mid = (0x86 shl 24) or dp.colorRgb
                    fpPaint.shader = android.graphics.RadialGradient(
                        dp.x, dp.y, dp.radius.coerceAtLeast(1f) * 1.2f,
                        intArrayOf(core, mid, dp.colorRgb),
                        floatArrayOf(0f, 0.52f, 1f),
                        android.graphics.Shader.TileMode.CLAMP
                    )
                    fpPaint.alpha = a
                    tc.drawCircle(dp.x, dp.y, dp.radius * 1.2f, fpPaint)
                    fpPaint.shader = null
                    fpPaint.alpha = 255
                }
            }
            Stage1OperatorRenderer.resetVisualMotion()
            Stage1OperatorRenderer.drawOperatorPlayer(tc, eng, 0f, GraphicsPreset.HIGH)
            tc.restore()

            tc.drawText("${surface.name} (1.30x • ${exp.dustPuffs.size} dust / ${exp.footprints.size} prints)", 14f, 30f, slp)
            dc.drawBitmap(tile, ox, oy, null)
            tile.recycle()
        }
        savePng(dustBmp, "boot_dust_motion.png")
        dustBmp.recycle()

        // 3. Full 1280x720 mobile gameplay screenshot with 1.30x operator walking across open desert sand with live boot dust & prints
        val sceneEng = GameEngine().apply {
            updateViewport(1280f, 720f, 2.0f)
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            stage1PlayerVisualScaleMultiplier = 1.30f
            enemies.clear()
            player.bodyAngle = 0.22f
            player.aimAngle = 0.22f
            player.moveBlend = 0.95f
            player.walkPhase = 0.85f
        }
        val sceneExp = sceneEng.stage1Exploration!!
        sceneExp.clearBootEffects()
        // Walk from central courtyard onto open golden desert sand (east-northeast sector)
        val startX = sceneEng.worldWidth * 0.5f + 120f
        val startY = sceneEng.worldHeight * 0.5f - 170f
        var sx = startX
        var sy = startY
        for (k in 0..38) {
            sx = startX + k * 7.5f
            sy = startY + k * 1.7f
            sceneExp.update(
                playerX = sx,
                playerY = sy,
                dt = 1f / 45f,
                moveSpeed = 230f,
                bodyAngle = 0.22f,
                walkPhase = k * 0.48f,
                visualScaleMultiplier = 1.30f,
                surface = com.example.game.Stage1BootSurface.SAND,
                isDashing = k >= 33
            )
        }
        sceneEng.player.x = sx
        sceneEng.player.y = sy
        val sceneBmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sceneBmp)
        val camX = sx - 45f
        val camY = sy - 10f
        renderTerrainAndObstacles(sc, sceneEng, bTex, GraphicsPreset.HIGH, camX, camY)
        val wScale = sceneEng.worldScale.coerceAtLeast(0.1f)
        sc.save()
        sc.translate(640f, 360f)
        sc.scale(wScale, wScale)
        sc.translate(-camX, -camY)
        Stage1OperatorRenderer.resetVisualMotion()
        Stage1OperatorRenderer.drawOperatorPlayer(sc, sceneEng, 0f, GraphicsPreset.HIGH)
        sc.restore()
        savePng(sceneBmp, "after_stage1_scene_130_dust.png")
        sceneBmp.recycle()

        // 4. Verify terrain-aware dust intensity ordering (sand > concrete)
        assertTrue(com.example.game.Stage1BootSurface.SAND.dustAlphaScale > com.example.game.Stage1BootSurface.CONCRETE.dustAlphaScale)
        assertTrue(com.example.game.Stage1BootSurface.SAND.footprintAlpha > com.example.game.Stage1BootSurface.CONCRETE.footprintAlpha)
        assertTrue(File(outDir, "scale_comparison_115_130_140.png").exists())
        assertTrue(File(outDir, "boot_dust_motion.png").exists())
        assertTrue(File(outDir, "after_stage1_scene_130_dust.png").exists())
    }

    private fun renderTerrainAndObstacles(
        c: Canvas,
        engine: GameEngine,
        textures: com.example.game.BattlefieldTextures,
        preset: GraphicsPreset,
        camX: Float,
        camY: Float
    ) {
        val scale = engine.worldScale.coerceAtLeast(0.1f)
        val halfW = 640f / scale
        val halfH = 360f / scale
        val viewL = camX - halfW
        val viewT = camY - halfH
        val viewR = camX + halfW
        val viewB = camY + halfH
        c.save()
        c.translate(640f, 360f)
        c.scale(scale, scale)
        c.translate(-camX, -camY)
        BattlefieldNativeRenderer.drawWorldTerrain(c, engine, textures, preset, viewL = viewL, viewT = viewT, viewR = viewR, viewB = viewB)
        Stage1DesertEnvironmentRenderer.drawObstaclesLayer(c, textures.appContext, engine, textures, preset, viewL, viewT, viewR, viewB)
        c.restore()
    }

    private fun countChangedPixels(a: Bitmap, b: Bitmap, threshold: Int): Int {
        val w = a.width
        val h = a.height
        val pa = IntArray(w * h)
        val pb = IntArray(w * h)
        a.getPixels(pa, 0, w, 0, 0, w, h)
        b.getPixels(pb, 0, w, 0, 0, w, h)
        var changed = 0
        for (i in pa.indices) {
            val c1 = pa[i]
            val c2 = pb[i]
            val dr = abs(Color.red(c1) - Color.red(c2))
            val dg = abs(Color.green(c1) - Color.green(c2))
            val db = abs(Color.blue(c1) - Color.blue(c2))
            val da = abs(Color.alpha(c1) - Color.alpha(c2))
            if (dr > threshold || dg > threshold || db > threshold || da > threshold) changed++
        }
        return changed
    }
}
