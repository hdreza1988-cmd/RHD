package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.example.game.ArmoryState
import com.example.game.Bullet
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.DifficultyProgression
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.Obstacle
import com.example.game.ObstacleKind
import com.example.game.SciFiFieldEffect
import com.example.game.SciFiFieldKind
import com.example.game.ShootingControlMode
import com.example.game.StageMapTheme
import com.example.ui.SciFiEffectRenderer
import com.example.ui.SciFiEnemySpriteCache
import com.example.ui.Stage1EnemyRenderer
import com.example.ui.Stage1OperatorRenderer
import com.example.ui.Stage1ProjectileRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SciFiArchetypesVerificationTest {

    private val sciFiKinds = listOf(
        EnemyKind.PULSE,
        EnemyKind.ORB,
        EnemyKind.SPARK,
        EnemyKind.GLYPH,
        EnemyKind.MIST,
        EnemyKind.BOUNCE,
        EnemyKind.ARC,
        EnemyKind.SPLIT,
        EnemyKind.WISP,
        EnemyKind.NOVA
    )

    private lateinit var outputDir: File

    @Before
    fun setUp() {
        outputDir = File("build/reports/scifi_archetypes")
        outputDir.mkdirs()
    }

    private fun prepareOpenArena(stageIndex: Int = 75): GameEngine {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        val stage = CampaignData.getStage(stageIndex)
        engine.startStage(stage = stage, selectedDifficulty = Difficulty.VETERAN)
        engine.enemies.clear()
        engine.bullets.clear()
        engine.sciFiEffects.clear()
        engine.mortars.clear()
        engine.obstacles.clear()
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.player.invulnTimer = 0f
        return engine
    }

    private fun spawnVisible(engine: GameEngine, id: Int, kind: EnemyKind, dx: Float = 260f, dy: Float = 0f): EnemyEntity {
        val e = EnemyEntity(
            id = id,
            kind = kind,
            x = engine.player.x + dx,
            y = engine.player.y + dy,
            bodyAngle = PI.toFloat(),
            aimAngle = PI.toFloat(),
            hp = kind.baseHp,
            maxHp = kind.baseHp,
            fireTimer = 0.05f,
            waveTier = 1
        )
        engine.enemies.add(e)
        return e
    }

    @Test
    fun gradualCampaignProgressionNeverDumpsAllInStage1() {
        val stage1 = CampaignData.getStage(0)
        val stage2 = CampaignData.getStage(1)
        for (wave in 1..4) {
            val s1Allowed = DifficultyProgression.allowedEnemyKinds(stage1, wave)
            val s2Allowed = DifficultyProgression.allowedEnemyKinds(stage2, wave)
            assertTrue("Stage 1 wave $wave must contain zero sci-fi archetypes", s1Allowed.none { it.isSciFi })
            assertTrue("Stage 2 wave $wave must contain zero sci-fi archetypes", s2Allowed.none { it.isSciFi })
        }

        // Verify staggered unlocks and Wave-1 debut protection across all 10 archetypes
        val unlockIndices = sciFiKinds.map { DifficultyProgression.unlockGlobalIndex(it) }
        assertEquals("Each of the 10 sci-fi archetypes must have a distinct unlock stage", 10, unlockIndices.toSet().size)
        assertTrue("Earliest sci-fi unlock must be after Stage 2", unlockIndices.min() >= 2)

        for (kind in sciFiKinds) {
            val unlock = DifficultyProgression.unlockGlobalIndex(kind)
            val debutStage = CampaignData.getStage(unlock)
            assertFalse("${kind.name} must avoid Wave 1 on its debut stage $unlock", DifficultyProgression.isEnemyAllowed(debutStage, 1, kind))
            assertTrue("${kind.name} must appear by Wave 2 on its debut stage $unlock", DifficultyProgression.isEnemyAllowed(debutStage, 2, kind))
        }

        // By late campaign (e.g. Ch8 S1 idx 105), all 10 sci-fi archetypes are inherited cleanly
        val lateStage = CampaignData.getStage(105)
        val lateAllowed = DifficultyProgression.allowedEnemyKinds(lateStage, 4)
        for (kind in sciFiKinds) {
            assertTrue("Late stage must include ${kind.name}", lateAllowed.contains(kind))
        }
    }

    @Test
    fun all10ArchetypesExecuteDistinctTelegraphedPatterns() {
        // 1. PULSE: charge telegraph -> expanding ring
        run {
            val eng = prepareOpenArena()
            val e = spawnVisible(eng, 101, EnemyKind.PULSE, dx = 220f)
            repeat(6) { eng.step(1f / 60f) }
            assertTrue("Pulse must enter charge telegraph before ring release", e.chargeTimer > 0f)
            repeat(50) { eng.step(1f / 60f) }
            assertTrue("Pulse must spawn PULSE_RING effect", eng.sciFiEffects.any { it.kind == SciFiFieldKind.PULSE_RING })
        }

        // 2. ORB: slow glowing energy orb (colorType 11)
        run {
            val eng = prepareOpenArena()
            spawnVisible(eng, 102, EnemyKind.ORB, dx = 320f)
            repeat(10) { eng.step(1f / 60f) }
            val orb = eng.bullets.firstOrNull { it.colorType == 11 }
            assertTrue("Orb must fire colorType 11 projectile", orb != null)
            val spd = hypot(orb!!.vx, orb.vy)
            assertTrue("Orb speed ($spd) must stay slow and readable", spd in 150f..270f)
        }

        // 3. SPARK: zigzag lateral energy bolt (colorType 12)
        run {
            val eng = prepareOpenArena()
            spawnVisible(eng, 103, EnemyKind.SPARK, dx = 340f)
            repeat(10) { eng.step(1f / 60f) }
            val spark = eng.bullets.firstOrNull { it.colorType == 12 }
            assertTrue("Spark must fire colorType 12 zigzag bolt", spark != null)
            assertTrue("Spark must have positive zigzag amplitude", spark!!.zigzagAmp > 50f)
            val startY = spark.y
            repeat(20) { eng.step(1f / 60f) }
            assertTrue("Spark must deviate laterally during flight", abs(spark.y - startY) > 4f)
        }

        // 4. GLYPH: delayed ground sigil field (telegraph > 1.0s before pulsing)
        run {
            val eng = prepareOpenArena()
            spawnVisible(eng, 104, EnemyKind.GLYPH, dx = 350f)
            repeat(10) { eng.step(1f / 60f) }
            val glyph = eng.sciFiEffects.firstOrNull { it.kind == SciFiFieldKind.GLYPH_FIELD }
            assertTrue("Glyph must spawn GLYPH_FIELD", glyph != null)
            assertTrue("Glyph must telegraph before damage", glyph!!.telegraphTimer > 0.8f)
        }

        // 5. MIST: temporary drifting energy cloud (color/field MIST_CLOUD)
        run {
            val eng = prepareOpenArena()
            spawnVisible(eng, 105, EnemyKind.MIST, dx = 300f)
            repeat(10) { eng.step(1f / 60f) }
            val mist = eng.sciFiEffects.firstOrNull { it.kind == SciFiFieldKind.MIST_CLOUD }
            assertTrue("Mist must spawn drifting MIST_CLOUD", mist != null)
            assertTrue("Mist must persist temporarily", mist!!.activeDuration >= 3.0f)
        }

        // 6. BOUNCE: reflects cleanly off bullet-blocking obstacle
        run {
            val eng = prepareOpenArena()
            val wall = Obstacle(1, eng.player.x + 120f, eng.player.y - 120f, 36f, 240f, ObstacleKind.CONCRETE, blocksBullets = true)
            eng.obstacles.add(wall)
            spawnVisible(eng, 106, EnemyKind.BOUNCE, dx = 280f)
            repeat(10) { eng.step(1f / 60f) }
            val orb = eng.bullets.firstOrNull { it.colorType == 13 }
            assertTrue("Bounce must fire colorType 13 projectile", orb != null)
            val initialVx = orb!!.vx
            assertTrue("Bounce must start with bounces remaining", orb.bouncesRemaining >= 1)
            repeat(40) { eng.step(1f / 60f) }
            assertTrue("Bounce must reflect velocity after hitting obstacle", orb.vx * initialVx < 0f || orb.bouncesRemaining < 2)
        }

        // 7. ARC: crescent-shaped energy sweep (colorType 14)
        run {
            val eng = prepareOpenArena()
            spawnVisible(eng, 107, EnemyKind.ARC, dx = 260f)
            repeat(10) { eng.step(1f / 60f) }
            val arc = eng.bullets.firstOrNull { it.colorType == 14 }
            assertTrue("Arc must fire colorType 14 crescent sweep", arc != null)
            assertTrue("Arc must specify crescent arcHalfAngle", arc!!.arcHalfAngle > 0.3f)
        }

        // 8. SPLIT: branches mid-flight into 3 child bolts
        run {
            val eng = prepareOpenArena()
            spawnVisible(eng, 108, EnemyKind.SPLIT, dx = 420f)
            repeat(10) { eng.step(1f / 60f) }
            val parent = eng.bullets.firstOrNull { it.colorType == 15 }
            assertTrue("Split must fire colorType 15 prism bolt", parent != null)
            assertTrue("Split parent must carry splitRemaining", parent!!.splitRemaining > 0)
            repeat(48) { eng.step(1f / 60f) }
            val children = eng.bullets.count { it.colorType == 15 && it.splitRemaining == 0 }
            assertEquals("Split bolt must branch into 3 child bolts", 3, children)
        }

        // 9. WISP: gentle homing light mote (colorType 16)
        run {
            val eng = prepareOpenArena()
            spawnVisible(eng, 109, EnemyKind.WISP, dx = 360f, dy = -80f)
            repeat(10) { eng.step(1f / 60f) }
            val wisp = eng.bullets.firstOrNull { it.colorType == 16 }
            assertTrue("Wisp must fire colorType 16 homing mote", wisp != null)
            assertTrue("Wisp must home gently", wisp!!.homing && wisp.turnRate <= 1.5f)
            val angBefore = atan2(wisp.vy, wisp.vx)
            eng.player.y += 220f
            repeat(22) { eng.step(1f / 60f) }
            val angAfter = atan2(wisp.vy, wisp.vx)
            assertTrue("Wisp must curve gently toward moved player", abs(angAfter - angBefore) > 0.05f)
        }

        // 10. NOVA: long unmistakable telegraph -> huge expanding NOVA_PULSE
        run {
            val eng = prepareOpenArena()
            val e = spawnVisible(eng, 110, EnemyKind.NOVA, dx = 280f)
            repeat(6) { eng.step(1f / 60f) }
            assertTrue("Nova must telegraph for >1.0s before wave release", e.chargeTimer > 1.0f)
            repeat(105) { eng.step(1f / 60f) }
            val nova = eng.sciFiEffects.firstOrNull { it.kind == SciFiFieldKind.NOVA_PULSE }
            assertTrue("Nova must release NOVA_PULSE after telegraph", nova != null)
            assertTrue("Nova radius must exceed Pulse radius", nova!!.maxRadius > 260f)
        }
    }

    @Test
    fun mixedEncounterBoundedPoolsAndSaveCompatibility() {
        val eng = prepareOpenArena(stageIndex = 120)
        // Spawn all 10 sci-fi types + duplicates in one stressful mixed encounter
        sciFiKinds.forEachIndexed { idx, kind ->
            spawnVisible(eng, 200 + idx, kind, dx = -300f + (idx % 5) * 150f, dy = if (idx < 5) -220f else 220f)
            spawnVisible(eng, 300 + idx, kind, dx = -260f + (idx % 5) * 140f, dy = if (idx < 5) -290f else 290f)
        }

        // Keep player alive during stress test & simulate 12 seconds across graphics presets
        val presets = listOf(GraphicsPreset.LOW, GraphicsPreset.MEDIUM, GraphicsPreset.HIGH, GraphicsPreset.ULTRA)
        val bmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        for (step in 0 until 360) {
            eng.player.invulnTimer = 1f
            eng.step(1f / 30f)
            assertTrue(
                "Sci-fi field pool exceeded cap: ${eng.sciFiEffects.size}",
                eng.sciFiEffects.size <= GameEngine.MAX_SCIFI_EFFECTS
            )
            assertTrue(
                "Projectile pool exceeded split soft cap unreasonably: ${eng.bullets.size}",
                eng.bullets.size <= GameEngine.MAX_PROJECTILES_FOR_SPLIT + 25
            )
            if (step % 60 == 0) {
                val preset = presets[(step / 60) % presets.size]
                SciFiEffectRenderer.drawFieldsAndEffects(canvas, eng, preset)
                Stage1ProjectileRenderer.drawStage1Projectiles(canvas, eng, preset)
                for (e in eng.enemies) {
                    Stage1EnemyRenderer.drawStage1Enemy(canvas, e, eng.worldTime, preset, theme = eng.currentStage.mapTheme)
                }
            }
        }
        bmp.recycle()

        // Existing ArmoryState encode/decode save compatibility remains intact
        val armory = ArmoryState(credits = 1234, totalLifetimeXp = 5600L)
        val encoded = armory.encode()
        val decoded = ArmoryState.decode(encoded)
        assertEquals(1234, decoded.credits)
        assertEquals(5600L, decoded.totalLifetimeXp)
    }

    @Test
    fun renderVisualComparisonAndAttackPatternSheets() {
        // Sheet 1: Player Operator + all 10 sci-fi enemy archetypes side-by-side
        val sheetW = 1480
        val sheetH = 680
        val sheet1 = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val c1 = Canvas(sheet1)
        c1.drawColor(0xFFCBB089.toInt()) // Desert reference ground

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            setShadowLayer(4f, 0f, 1f, Color.BLACK)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            isFakeBoldText = true
            setShadowLayer(4f, 0f, 2f, Color.BLACK)
        }
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3312151B }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x66FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }

        c1.drawText("RHD — 10 New Fictional Sci-Fi Enemy Archetypes vs. Player Operator", 32f, 44f, titlePaint)

        // Draw Player Operator reference card on the left
        val playerCard = RectF(32f, 76f, 212f, 340f)
        c1.drawRoundRect(playerCard, 12f, 12f, cardBg)
        c1.drawRoundRect(playerCard, 12f, 12f, cardStroke)
        val playerEng = prepareOpenArena(0)
        playerEng.player.x = playerCard.centerX()
        playerEng.player.y = playerCard.centerY() - 10f
        playerEng.player.aimAngle = -0.25f
        playerEng.player.bodyAngle = 0f
        Stage1OperatorRenderer.drawOperatorPlayer(c1, playerEng, 0f, GraphicsPreset.HIGH)
        c1.drawText("PLAYER REF", playerCard.centerX(), playerCard.bottom - 18f, labelPaint)

        // Draw 2 rows x 5 columns for the 10 sci-fi archetypes
        val colStart = 236f
        val colW = 240f
        val rowH = 264f
        sciFiKinds.forEachIndexed { idx, kind ->
            val col = idx % 5
            val row = idx / 5
            val left = colStart + col * colW
            val top = 76f + row * (rowH + 22f)
            val card = RectF(left, top, left + colW - 16f, top + rowH)
            c1.drawRoundRect(card, 12f, 12f, cardBg)
            c1.drawRoundRect(card, 12f, 12f, cardStroke)

            val ent = EnemyEntity(
                id = 500 + idx,
                kind = kind,
                x = card.centerX(),
                y = card.centerY() - 14f,
                vx = 40f,
                vy = 0f,
                bodyAngle = 0f,
                aimAngle = -0.18f,
                hp = kind.baseHp,
                maxHp = kind.baseHp,
                fireTimer = 1.0f,
                chargeTimer = if (kind == EnemyKind.PULSE || kind == EnemyKind.NOVA) 0.45f else 0f
            )
            Stage1EnemyRenderer.drawStage1Enemy(
                canvas = c1,
                e = ent,
                worldTime = 1.4f,
                graphicsPreset = GraphicsPreset.HIGH,
                theme = StageMapTheme.DESERT_MILITARY
            )
            c1.drawText(kind.name, card.centerX(), card.bottom - 38f, labelPaint)
            labelPaint.textSize = 14f
            c1.drawText("Ch${DifficultyProgression.unlockGlobalIndex(kind) / 15 + 1} S${DifficultyProgression.unlockGlobalIndex(kind) % 15 + 1}", card.centerX(), card.bottom - 16f, labelPaint)
            labelPaint.textSize = 20f
        }
        savePng(sheet1, "scifi_10_archetypes_vs_player.png")
        sheet1.recycle()

        // Sheet 2: All 10 sci-fi attack patterns rendered live in a tactical dark/slate showcase
        val sheet2 = Bitmap.createBitmap(1500, 640, Bitmap.Config.ARGB_8888)
        val c2 = Canvas(sheet2)
        c2.drawColor(0xFF1F2730.toInt())
        c2.drawText("RHD — 10 Fictional Sci-Fi Attack Patterns (Telegraphs & Active Effects)", 32f, 44f, titlePaint)

        val cellW = 286f
        val cellH = 264f
        sciFiKinds.forEachIndexed { idx, kind ->
            val col = idx % 5
            val row = idx / 5
            val left = 24f + col * (cellW + 6f)
            val top = 74f + row * (cellH + 18f)
            val card = RectF(left, top, left + cellW, top + cellH)
            c2.drawRoundRect(card, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF28323D.toInt() })
            c2.drawRoundRect(card, 12f, 12f, cardStroke)

            val eng = prepareOpenArena(90)
            val cx = card.centerX()
            val cy = card.centerY() - 12f
            when (kind) {
                EnemyKind.PULSE -> eng.sciFiEffects += SciFiFieldEffect(1, SciFiFieldKind.PULSE_RING, cx, cy, maxRadius = 110f, currentRadius = 74f, telegraphTimer = 0f, telegraphDuration = 0.72f, activeTimer = 0.5f, activeDuration = 1.0f, damage = 14f)
                EnemyKind.GLYPH -> eng.sciFiEffects += SciFiFieldEffect(2, SciFiFieldKind.GLYPH_FIELD, cx, cy, maxRadius = 72f, currentRadius = 72f, telegraphTimer = 0.45f, telegraphDuration = 1.35f, activeTimer = 0.45f, activeDuration = 0.45f, damage = 18f)
                EnemyKind.MIST -> eng.sciFiEffects += SciFiFieldEffect(3, SciFiFieldKind.MIST_CLOUD, cx, cy, maxRadius = 76f, currentRadius = 76f, telegraphTimer = 0f, telegraphDuration = 0.55f, activeTimer = 3.0f, activeDuration = 4.2f, damage = 6f)
                EnemyKind.NOVA -> eng.sciFiEffects += SciFiFieldEffect(4, SciFiFieldKind.NOVA_PULSE, cx, cy, maxRadius = 120f, currentRadius = 86f, telegraphTimer = 0f, telegraphDuration = 1.55f, activeTimer = 0.65f, activeDuration = 1.35f, damage = 22f)
                EnemyKind.ORB -> eng.bullets += Bullet(cx + 22f, cy, cx - 10f, cy, 180f, 0f, 14f, false, 3f, colorType = 11, radius = 15f)
                EnemyKind.SPARK -> eng.bullets += Bullet(cx + 34f, cy, cx - 20f, cy, 240f, 0f, 12f, false, 2f, colorType = 12, radius = 7.5f, zigzagAmp = 160f, zigzagFreq = 12f, zigzagPhase = 1.2f, baseDirX = 1f, baseDirY = 0f)
                EnemyKind.BOUNCE -> eng.bullets += Bullet(cx + 18f, cy, cx - 12f, cy + 8f, 220f, -60f, 12f, false, 3f, colorType = 13, radius = 11f, bouncesRemaining = 2)
                EnemyKind.ARC -> eng.bullets += Bullet(cx + 10f, cy, cx - 20f, cy, 260f, 0f, 14f, false, 2f, colorType = 14, radius = 34f, arcHalfAngle = 0.72f)
                EnemyKind.SPLIT -> {
                    eng.bullets += Bullet(cx + 36f, cy - 28f, cx, cy, 220f, -100f, 10f, false, 1.5f, colorType = 15, radius = 8f)
                    eng.bullets += Bullet(cx + 42f, cy, cx, cy, 240f, 0f, 10f, false, 1.5f, colorType = 15, radius = 8f)
                    eng.bullets += Bullet(cx + 36f, cy + 28f, cx, cy, 220f, 100f, 10f, false, 1.5f, colorType = 15, radius = 8f)
                }
                EnemyKind.WISP -> eng.bullets += Bullet(cx + 26f, cy - 8f, cx - 12f, cy + 4f, 200f, -30f, 12f, false, 3f, colorType = 16, radius = 10f, homing = true)
                else -> Unit
            }
            c2.save()
            c2.clipRect(card)
            SciFiEffectRenderer.drawFieldsAndEffects(c2, eng, GraphicsPreset.HIGH)
            Stage1ProjectileRenderer.drawStage1Projectiles(c2, eng, GraphicsPreset.HIGH)
            c2.restore()
            c2.drawText(kind.displayName, card.centerX(), card.bottom - 18f, labelPaint)
        }
        savePng(sheet2, "scifi_10_attack_patterns.png")
        sheet2.recycle()

        // Ensure sprite cache safely supports clear & rebuild
        assertEquals(10, SciFiEnemySpriteCache.getModels().size)
        SciFiEnemySpriteCache.clearCache()
        assertEquals(10, SciFiEnemySpriteCache.getModels().size)
    }

    private fun savePng(bmp: Bitmap, filename: String) {
        val f = File(outputDir, filename)
        FileOutputStream(f).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
    }
}
