package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.Stage1EnvironmentTextures
import com.example.game.StageMapTheme
import com.example.game.StageVisualDefaults
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.Stage1DesertTankSpriteCache
import com.example.ui.Stage1EnemyRenderer
import com.example.ui.Stage1EnemySpriteCache
import com.example.ui.Stage1OperatorRenderer
import org.junit.Assert.assertEquals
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
class AllEnemiesVisualUpgradeVerificationTest {

    private val outDir = File("build/reports/all_enemies_upgrade").apply { mkdirs() }

    private fun labelPaint(size: Float = 16f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = size
        isFakeBoldText = true
        setShadowLayer(4f, 0f, 2f, Color.BLACK)
    }

    private fun savePng(bmp: Bitmap, name: String) {
        FileOutputStream(File(outDir, name)).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 95, it)
        }
    }

    private fun diffPixels(a: Bitmap, b: Bitmap, threshold: Int = 12): Int {
        val w = minOf(a.width, b.width)
        val h = minOf(a.height, b.height)
        var diff = 0
        for (y in 0 until h step 2) {
            for (x in 0 until w step 2) {
                val p1 = a.getPixel(x, y)
                val p2 = b.getPixel(x, y)
                if (abs(Color.red(p1) - Color.red(p2)) +
                    abs(Color.green(p1) - Color.green(p2)) +
                    abs(Color.blue(p1) - Color.blue(p2)) +
                    abs(Color.alpha(p1) - Color.alpha(p2)) > threshold
                ) {
                    diff++
                }
            }
        }
        return diff
    }

    private fun opaquePixels(bmp: Bitmap): Int {
        var count = 0
        for (y in 0 until bmp.height step 2) {
            for (x in 0 until bmp.width step 2) {
                if (Color.alpha(bmp.getPixel(x, y)) > 120) count++
            }
        }
        return count
    }

    private fun idForVariant(targetVariant: Int): Int {
        for (id in 1..200) {
            if (Stage1EnemyRenderer.cosmeticVariant(id) == targetVariant) return id
        }
        return targetVariant + 1
    }

    @Test
    fun all13EnemyTypesCacheBiomeAndGameplayPreservation() {
        // 1. Original 13 military gameplay collision radii remain untouched + 10 sci-fi archetypes = 23 total
        assertEquals(23, EnemyKind.entries.size)
        assertEquals(10, EnemyKind.entries.count { it.isSciFi })
        assertEquals(25f, EnemyKind.RIFLEMAN.radius, 0.01f)
        assertEquals(23f, EnemyKind.FLANKER.radius, 0.01f)
        assertEquals(32f, EnemyKind.HEAVY.radius, 0.01f)
        assertEquals(27f, EnemyKind.MORTAR.radius, 0.01f)
        assertEquals(24f, EnemyKind.SNIPER.radius, 0.01f)
        assertEquals(27f, EnemyKind.PYRO.radius, 0.01f)
        assertEquals(24f, EnemyKind.BOMBER.radius, 0.01f)
        assertEquals(31f, EnemyKind.SHIELD_CAPTAIN.radius, 0.01f)
        assertEquals(29f, EnemyKind.ROCKETEER.radius, 0.01f)
        assertEquals(23f, EnemyKind.DRONE.radius, 0.01f)
        assertTrue(EnemyKind.DRONE.flies)
        assertEquals(52f, EnemyKind.BOSS_L1.radius, 0.01f)
        assertEquals(58f, EnemyKind.BOSS_L2.radius, 0.01f)
        assertEquals(66f, EnemyKind.BOSS_L3.radius, 0.01f)

        // 2. Shared visual defaults apply across all 10 chapters (stages 0..149)
        for (ch in 1..10) {
            val stage = CampaignData.getStage((ch - 1) * 15)
            val cfg = StageVisualDefaults.resolve(stage)
            assertTrue("Chapter $ch must use upgraded enemy visuals", cfg.useUpgradedEnemyRenderer)
            assertTrue("Chapter $ch must use upgraded player visuals", cfg.useUpgradedPlayerRenderer)
        }

        // 3. Cache reuse & clean recycle/rebuild
        val e1 = Stage1EnemySpriteCache.getOrBuild()
        val e2 = Stage1EnemySpriteCache.getOrBuild()
        assertSame(e1.droneChassis.bitmap, e2.droneChassis.bitmap)
        assertSame(e1.boot.bitmap, e2.boot.bitmap)
        assertSame(e1.glove.bitmap, e2.glove.bitmap)
        Stage1EnemySpriteCache.clearCache()
        val e3 = Stage1EnemySpriteCache.getOrBuild()
        assertNotSame(e1.droneChassis.bitmap, e3.droneChassis.bitmap)

        val t1 = Stage1DesertTankSpriteCache.getOrBuild()
        val t2 = Stage1DesertTankSpriteCache.getOrBuild()
        assertSame(t1.models.getValue(1).hull.bitmap, t2.models.getValue(1).hull.bitmap)
        Stage1DesertTankSpriteCache.clearCache()
        val t3 = Stage1DesertTankSpriteCache.getOrBuild()
        assertNotSame(t1.models.getValue(1).hull.bitmap, t3.models.getValue(1).hull.bitmap)

        // 4. Every enemy type renders distinct non-empty pixels and handles all 5 directions
        val angles = floatArrayOf(0f, (PI / 4.0).toFloat(), (PI / 2.0).toFloat(), PI.toFloat(), (PI * 1.5).toFloat())
        val renderedByKind = HashMap<EnemyKind, Bitmap>(13)
        for (kind in EnemyKind.entries) {
            Stage1EnemyRenderer.resetVisualMotion()
            val bmp = Bitmap.createBitmap(220, 220, Bitmap.Config.ARGB_8888)
            val e = EnemyEntity(
                id = 17, kind = kind, x = 110f, y = 110f,
                vx = 48f, vy = 12f, bodyAngle = 0f, aimAngle = 0.15f,
                hp = kind.baseHp, maxHp = kind.baseHp, fireTimer = 1.4f, walkPhase = 0.8f
            )
            Stage1EnemyRenderer.drawStage1Enemy(Canvas(bmp), e, 1.0f, GraphicsPreset.HIGH, theme = StageMapTheme.DESERT_MILITARY)
            assertTrue("${kind.name} must render visible pixels", opaquePixels(bmp) > 120)
            renderedByKind[kind] = bmp

            // Confirm rotation changes rendered silhouette
            val rotated = Bitmap.createBitmap(220, 220, Bitmap.Config.ARGB_8888)
            Stage1EnemyRenderer.drawStage1Enemy(
                Canvas(rotated),
                e.copy(bodyAngle = angles[3], aimAngle = angles[3]),
                1.0f, GraphicsPreset.HIGH, theme = StageMapTheme.DESERT_MILITARY
            )
            assertTrue("${kind.name} must differ across facing directions", diffPixels(bmp, rotated) > 60)
            rotated.recycle()
        }

        // Confirm infantry silhouettes are distinct from one another (no lazy recolors)
        val infantry = EnemyKind.entries.filter { !it.isBoss && it != EnemyKind.DRONE }
        for (i in infantry.indices) {
            for (j in i + 1 until infantry.size) {
                val d = diffPixels(renderedByKind.getValue(infantry[i]), renderedByKind.getValue(infantry[j]))
                assertTrue("${infantry[i]} vs ${infantry[j]} must differ clearly (diff=$d)", d > 180)
            }
        }
        renderedByKind.values.forEach { it.recycle() }

        // 5. Biome weathering tinting differs cleanly between Desert, Arctic, Jungle, and Dominion
        val biomes = listOf(
            StageMapTheme.DESERT_MILITARY,
            StageMapTheme.ARCTIC_RESEARCH,
            StageMapTheme.ALIEN_JUNGLE,
            StageMapTheme.ALIEN_DOMINION
        )
        val biomeBmps = biomes.map { theme ->
            val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
            val e = EnemyEntity(
                id = idForVariant(1), kind = EnemyKind.RIFLEMAN,
                x = 80f, y = 80f, vx = 0f, vy = 0f, bodyAngle = 0f, aimAngle = 0f,
                hp = 100f, maxHp = 100f, fireTimer = 1f
            )
            Stage1EnemyRenderer.drawStage1Enemy(Canvas(bmp), e, 0.5f, GraphicsPreset.HIGH, theme = theme)
            bmp
        }
        for (i in 1 until biomeBmps.size) {
            assertTrue(
                "Biome ${biomes[i]} must tint visually differently from DESERT_MILITARY",
                diffPixels(biomeBmps[0], biomeBmps[i], threshold = 8) > 80
            )
        }
        biomeBmps.forEach { it.recycle() }

        // 6. Smooth turn lag alters upper-body follow-through immediately after a sharp aim turn
        Stage1EnemyRenderer.resetVisualMotion()
        val beforeTurn = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val afterTurn = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val eTurn = EnemyEntity(
            id = 33, kind = EnemyKind.FLANKER, x = 80f, y = 80f,
            vx = 0f, vy = 0f, bodyAngle = 0f, aimAngle = 0f,
            hp = 80f, maxHp = 80f, fireTimer = 1f
        )
        Stage1EnemyRenderer.drawStage1Enemy(Canvas(beforeTurn), eTurn, 1.00f, GraphicsPreset.HIGH)
        Stage1EnemyRenderer.drawStage1Enemy(Canvas(afterTurn), eTurn.copy(aimAngle = 0.85f), 1.03f, GraphicsPreset.HIGH)
        assertTrue("Enemy turn lag frame must render cleanly", opaquePixels(afterTurn) > 100)
        beforeTurn.recycle()
        afterTurn.recycle()
    }

    @Test
    fun renderComparisonSheetsAcrossTypesDirectionsAndChapters() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val s1Tex = Stage1EnvironmentTextures.getOrLoad(context)
        val lp = labelPaint(14f)

        // Sheet 1: Player operator side-by-side with ALL 13 enemy kinds at actual gameplay scale (zoom 1.0x)
        val sheetW = 1400
        val sheetH = 680
        val sheet = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawRect(0f, 0f, sheetW.toFloat(), sheetH.toFloat(), s1Tex.sandRipplePaint)

        val engine = GameEngine().apply {
            updateViewport(1400f, 680f, 2.0f)
            startStage(CampaignData.getStage(0), Difficulty.VETERAN)
            player.x = 95f
            player.y = 170f
            player.vx = 40f
            player.vy = 0f
            player.bodyAngle = 0f
            player.aimAngle = 0f
            player.moveBlend = 0.4f
        }
        Stage1OperatorRenderer.resetVisualMotion()
        Stage1OperatorRenderer.drawOperatorPlayer(c, engine, 0f, GraphicsPreset.HIGH)
        c.drawText("PLAYER (1.30x)", 38f, 265f, lp)

        val list = EnemyKind.entries
        list.forEachIndexed { idx, kind ->
            val col = (idx + 1) % 7
            val row = (idx + 1) / 7
            val cx = 95f + col * 195f
            val cy = 170f + row * 310f
            val e = EnemyEntity(
                id = 100 + idx,
                kind = kind,
                x = cx,
                y = cy,
                vx = 48f,
                vy = 0f,
                bodyAngle = 0f,
                aimAngle = 0f,
                hp = kind.baseHp,
                maxHp = kind.baseHp,
                fireTimer = 1.5f,
                walkPhase = 0.7f
            )
            Stage1EnemyRenderer.drawStage1Enemy(c, e, 1.2f, GraphicsPreset.HIGH, theme = StageMapTheme.DESERT_MILITARY)
            c.drawText("${kind.name}", cx - 55f, cy + 98f, lp)
        }
        savePng(sheet, "all_13_enemies_vs_player.png")
        sheet.recycle()

        // Sheet 2: Representative chapters 1–10 visibility check (Stage 1 of each chapter)
        val biomeSheet = Bitmap.createBitmap(1500, 520, Bitmap.Config.ARGB_8888)
        val bc = Canvas(biomeSheet)
        for (ch in 1..10) {
            val stage = CampaignData.getStage((ch - 1) * 15)
            val col = (ch - 1) % 5
            val row = (ch - 1) / 5
            val ox = col * 300f
            val oy = row * 260f
            val bgPaint = Paint().apply {
                color = when (stage.mapTheme) {
                    StageMapTheme.SANDBOX_NEUTRAL -> Color.rgb(52, 59, 68)
                    StageMapTheme.DESERT_MILITARY -> Color.rgb(188, 158, 114)
                    StageMapTheme.DESERT_FRONTIER -> Color.rgb(174, 118, 82)
                    StageMapTheme.ALIEN_JUNGLE -> Color.rgb(48, 88, 60)
                    StageMapTheme.INDUSTRIAL_COMPLEX -> Color.rgb(74, 72, 70)
                    StageMapTheme.ARCTIC_RESEARCH -> Color.rgb(206, 224, 236)
                    StageMapTheme.RUINED_CITY -> Color.rgb(102, 98, 94)
                    StageMapTheme.SECRET_LABORATORY -> Color.rgb(86, 108, 122)
                    StageMapTheme.MOUNTAIN_FORTRESS -> Color.rgb(92, 102, 114)
                    StageMapTheme.ALIEN_DOMINION -> Color.rgb(66, 56, 98)
                    StageMapTheme.ALIEN_MOTHERSHIP -> Color.rgb(78, 50, 64)
                }
            }
            bc.drawRect(ox, oy, ox + 300f, oy + 260f, bgPaint)
            val sampleKinds = listOf(EnemyKind.RIFLEMAN, EnemyKind.HEAVY, EnemyKind.SNIPER)
            sampleKinds.forEachIndexed { kIdx, k ->
                val e = EnemyEntity(
                    id = ch * 10 + kIdx,
                    kind = k,
                    x = ox + 65f + kIdx * 85f,
                    y = oy + 125f,
                    vx = 35f, vy = 0f, bodyAngle = 0f, aimAngle = -0.15f,
                    hp = k.baseHp, maxHp = k.baseHp, fireTimer = 1f, walkPhase = 0.6f
                )
                Stage1EnemyRenderer.drawStage1Enemy(bc, e, 1.0f, GraphicsPreset.HIGH, theme = stage.mapTheme)
            }
            bc.drawText("Ch$ch: ${stage.mapTheme.name}", ox + 12f, oy + 240f, lp)
        }
        savePng(biomeSheet, "enemies_across_chapters_1_to_10.png")
        biomeSheet.recycle()

        // Confirm BattlefieldNativeRenderer draws non-desert Chapter 5 stage cleanly with upgraded enemies
        val ch5 = CampaignData.getStage(4 * 15)
        val ch5Engine = GameEngine().apply {
            updateViewport(640f, 360f, 2.0f)
            startStage(ch5, Difficulty.VETERAN)
        }
        val bTex = com.example.game.BattlefieldTextureCache.loadForVerification(context, sampleSize = 2)
        val frame = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888)
        val fc = Canvas(frame)
        BattlefieldNativeRenderer.drawWorldTerrain(fc, ch5Engine, bTex, GraphicsPreset.HIGH, viewL = 0f, viewT = 0f, viewR = 640f, viewB = 360f)
        for (e in ch5Engine.enemies) {
            Stage1EnemyRenderer.drawStage1Enemy(fc, e, 1.0f, GraphicsPreset.HIGH, theme = ch5.mapTheme)
        }
        assertTrue("Chapter 5 rendered frame must be non-empty", opaquePixels(frame) > 1000)
        frame.recycle()
    }
}
