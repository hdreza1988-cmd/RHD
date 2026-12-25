package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import androidx.test.core.app.ApplicationProvider
import com.example.game.ArmoryState
import com.example.game.BattlefieldTextureCache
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
import com.example.game.Stage1EnvironmentTextures
import com.example.game.StageMapTheme
import com.example.game.SoundEffects
import com.example.game.GameSoundEvent
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.SciFiEffectRenderer
import com.example.ui.SciFiEnemyRenderer
import com.example.ui.SciFiEnemySpriteCache
import com.example.ui.Stage1DesertEnvironmentRenderer
import com.example.ui.Stage1EnemyRenderer
import com.example.ui.Stage1EnemySpriteCache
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

    private fun bitmapFingerprint(bmp: Bitmap): Long {
        var hash = 1125899906842597L
        val stepX = (bmp.width / 24).coerceAtLeast(1)
        val stepY = (bmp.height / 24).coerceAtLeast(1)
        for (y in 0 until bmp.height step stepY) {
            for (x in 0 until bmp.width step stepX) {
                hash = 31L * hash + bmp.getPixel(x, y).toLong()
            }
        }
        return hash
    }

    @Test
    fun bespokeModelsAreUniqueAndCacheReloadsCleanly() {
        val sprites = SciFiEnemySpriteCache.getSprites()
        assertEquals(10, sprites.size)
        val soldierBundle = Stage1EnemySpriteCache.getOrBuild()
        val soldierHash = bitmapFingerprint(soldierBundle.models.getValue(EnemyKind.RIFLEMAN).torso.bitmap)

        val bodyHashes = mutableSetOf<Long>()
        val renderedHashes = mutableSetOf<Long>()
        for (kind in sciFiKinds) {
            val s = sprites.getValue(kind)
            val bh = bitmapFingerprint(s.baseBody.bitmap)
            assertTrue("${kind.name} must not share a bitmap hash with another sci-fi archetype", bodyHashes.add(bh))
            assertTrue("${kind.name} must not reuse the soldier rifleman torso bitmap", bh != soldierHash)

            // Verify actual Stage1EnemyRenderer dispatches to bespoke SciFiEnemyRenderer output
            val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val e = EnemyEntity(
                id = 700 + kind.ordinal,
                kind = kind,
                x = 80f, y = 80f, vx = 25f, vy = 0f,
                bodyAngle = 0f, aimAngle = 0f,
                hp = kind.baseHp, maxHp = kind.baseHp,
                fireTimer = 1f
            )
            Stage1EnemyRenderer.drawStage1Enemy(c, e, 1.25f, GraphicsPreset.HIGH, theme = StageMapTheme.DESERT_MILITARY)
            renderedHashes += bitmapFingerprint(bmp)
            bmp.recycle()
        }
        assertEquals("All 10 sci-fi models must render distinct visual outputs", 10, renderedHashes.size)

        SciFiEnemySpriteCache.clearCache()
        assertEquals(10, SciFiEnemySpriteCache.getSprites().size)
    }

    @Test
    fun stage1Wave1SpawnsAll10DistinctArchetypesOffscreenAndCompletesWave() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = GameEngine()
        val stage1 = CampaignData.getStage(0)
        assertEquals(1, stage1.chapterNumber)
        assertEquals(1, stage1.stageNumber)

        // Normal gameplay start — NO developer mode, NO manual enemy injection
        engine.updateViewport(1280f, 720f, 1.0f)
        engine.startStage(stage1, Difficulty.VETERAN)
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.isFiringInput = false

        val seenKinds = linkedMapOf<EnemyKind, Int>()
        val spawnedOffscreenByKind = mutableMapOf<EnemyKind, Boolean>()
        val enteredViewByKind = mutableMapOf<EnemyKind, Boolean>()
        var capturedFirstGroup = false
        var capturedLateGroup = false

        val scale = engine.worldScale.coerceAtLeast(0.1f)
        val halfW = 640f / scale
        val halfH = 360f / scale

        // Step normal gameplay in Wave 1: clear older enemies in controlled waves so all 12 spawn cleanly under maxActive=8
        val dt = 0.05f
        for (tick in 0 until 900) {
            engine.player.invulnTimer = 2f
            val prevIds = engine.enemies.mapTo(mutableSetOf()) { it.id }
            engine.step(dt)

            val viewL = engine.cameraX - halfW
            val viewR = engine.cameraX + halfW
            val viewT = engine.cameraY - halfH
            val viewB = engine.cameraY + halfH

            // Check newly spawned enemies strictly spawned OFF-SCREEN
            for (e in engine.enemies) {
                if (e.id !in prevIds) {
                    val inView = e.x in (viewL - 20f)..(viewR + 20f) && e.y in (viewT - 20f)..(viewB + 20f)
                    assertFalse("${e.kind.name} spawned inside viewport at (${e.x},${e.y}) vs [$viewL..$viewR]x[$viewT..$viewB]", inView)
                    spawnedOffscreenByKind[e.kind] = true
                    seenKinds[e.kind] = (seenKinds[e.kind] ?: 0) + 1
                }
                if (e.x in (viewL + 20f)..(viewR - 20f) && e.y in (viewT + 20f)..(viewB - 20f)) {
                    enteredViewByKind[e.kind] = true
                }
            }

            val visibleSciFi = engine.enemies.count {
                it.kind.isSciFi &&
                    it.x in (viewL + 24f)..(viewR - 24f) &&
                    it.y in (viewT + 24f)..(viewB - 24f)
            }

            if (!capturedFirstGroup && visibleSciFi >= 3) {
                val bmp = renderLiveStage1Scene(
                    engine, context,
                    "Ch 1 Stage 1 Wave 1 — Opening Sci-Fi Group",
                    "Visible sci-fi: $visibleSciFi | Wave 1 spawned: ${engine.waveSpawnedCount(1)}/12"
                )
                savePng(bmp, "scifi_stage1_wave1_opening.png")
                bmp.recycle()
                capturedFirstGroup = true
            }

            if (capturedFirstGroup && !capturedLateGroup && seenKinds.keys.containsAll(sciFiKinds) && visibleSciFi >= 3) {
                val bmp = renderLiveStage1Scene(
                    engine, context,
                    "Ch 1 Stage 1 Wave 1 — Later Sci-Fi Group",
                    "All 10 sci-fi seen | Active: ${engine.enemies.size} | Wave 1 spawned: ${engine.waveSpawnedCount(1)}/12"
                )
                savePng(bmp, "scifi_stage1_wave1_late.png")
                bmp.recycle()
                capturedLateGroup = true
            }

            // Once we have seen at least 5 enemies enter view and we still have unspawned kinds,
            // simulate player defeating the oldest visible enemy so the remaining Wave 1 pairs spawn under maxActive.
            val curSnap = engine.buildHudSnapshot()
            val curWave = curSnap.currentWaveNumber
            if (curWave == 1 && engine.waveSpawnedCount(1) < 12 && engine.enemies.size >= 6) {
                val oldestEntered = engine.enemies.firstOrNull { enteredViewByKind[it.kind] == true }
                if (oldestEntered != null && tick % 24 == 0) {
                    engine.enemies.remove(oldestEntered)
                }
            }

            // Capture an extra frame once WISP or NOVA enter the desert viewport live
            val sawHeavyPair = engine.enemies.any {
                (it.kind == EnemyKind.NOVA || it.kind == EnemyKind.WISP) &&
                    it.x in (viewL + 24f)..(viewR - 24f) &&
                    it.y in (viewT + 24f)..(viewB - 24f)
            }
            if (capturedFirstGroup && !capturedLateGroup && sawHeavyPair) {
                val bmp = renderLiveStage1Scene(
                    engine, context,
                    "Ch 1 Stage 1 Wave 1 — Wisp & Nova Live Entry",
                    "All 10 sci-fi seen | Active: ${engine.enemies.size} | Wave 1 spawned: ${engine.waveSpawnedCount(1)}/12"
                )
                savePng(bmp, "scifi_stage1_wave1_late.png")
                bmp.recycle()
                capturedLateGroup = true
            }

            // After all 10 sci-fi have been seen & entered view, simulate player clearing remaining Wave 1 enemies
            if (seenKinds.keys.containsAll(sciFiKinds) && sciFiKinds.all { enteredViewByKind[it] == true }) {
                if (capturedLateGroup && curWave == 1 && engine.enemies.isNotEmpty()) {
                    engine.enemies.clear()
                    break
                }
            }
        }

        // Assert ALL 10 distinct sci-fi models appeared during Stage 1 Wave 1 (plus Tank & Mortar = 12)
        assertTrue("Expected BOSS_L1 in Stage 1 Wave 1", seenKinds.containsKey(EnemyKind.BOSS_L1))
        assertTrue("Expected MORTAR in Stage 1 Wave 1", seenKinds.containsKey(EnemyKind.MORTAR))
        for (kind in sciFiKinds) {
            assertEquals("Stage 1 Wave 1 must spawn exactly 1 ${kind.name}", 1, seenKinds[kind])
            assertEquals("${kind.name} must spawn strictly off-screen", true, spawnedOffscreenByKind[kind])
            assertTrue("${kind.name} must enter viewport naturally", enteredViewByKind[kind] == true)
        }
        assertEquals("Stage 1 Wave 1 total spawned count must be 12", 12, engine.waveSpawnedCount(1))

        // Confirm Wave 1 shows inter-wave completion state, then advances cleanly to Wave 2 at the 2:00 mark
        engine.step(0.05f)
        val clearedSnap = engine.buildHudSnapshot()
        assertEquals("Wave 1 must have zero enemies remaining after clearing", 0, clearedSnap.waveEnemiesRemaining)
        assertTrue("Engine must enter waitingForNextWave after clearing Wave 1 early", clearedSnap.waitingForNextWave)

        var safetySteps = 0
        while (engine.buildHudSnapshot().currentWaveNumber < 2 && safetySteps < 2400) {
            engine.player.invulnTimer = 2f
            engine.step(0.05f)
            safetySteps++
        }
        assertTrue("Wave 1 must advance cleanly to Wave 2 at wave timer boundary", engine.buildHudSnapshot().currentWaveNumber >= 2)

        // Confirm Stages 2–150 remain untouched (zero Stage 1 sci-fi evaluation lineup)
        for (idx in listOf(1, 2, 15, 30, 75)) {
            val other = CampaignData.getStage(idx)
            val otherEng = GameEngine()
            otherEng.updateViewport(1280f, 720f, 1.0f)
            otherEng.startStage(other, Difficulty.VETERAN)
            repeat(60) {
                otherEng.player.invulnTimer = 2f
                otherEng.step(0.05f)
            }
            if (idx == 1) {
                assertTrue("Stage 2 must contain zero sci-fi enemies", otherEng.enemies.none { it.kind.isSciFi })
            }
            assertFalse("Stage $idx must not inherit Stage 1 opening vanguard", otherEng.currentStageVisualConfig.hasOpeningVanguardComposition)
        }
    }

    @Test
    fun gradualCampaignProgressionTableRemainsUnchanged() {
        val stage1 = CampaignData.getStage(0)
        val stage2 = CampaignData.getStage(1)
        for (wave in 1..4) {
            val s1Allowed = DifficultyProgression.allowedEnemyKinds(stage1, wave)
            val s2Allowed = DifficultyProgression.allowedEnemyKinds(stage2, wave)
            assertTrue("Stage 1 wave $wave progression table must stay unchanged", s1Allowed.none { it.isSciFi })
            assertTrue("Stage 2 wave $wave progression table must stay unchanged", s2Allowed.none { it.isSciFi })
        }

        val unlockIndices = sciFiKinds.map { DifficultyProgression.unlockGlobalIndex(it) }
        assertEquals("Each of the 10 sci-fi archetypes must have a distinct unlock stage", 10, unlockIndices.toSet().size)
        assertTrue("Earliest sci-fi unlock must be after Stage 2", unlockIndices.min() >= 2)
    }

    @Test
    fun all10ArchetypesExecuteDistinctTelegraphedPatterns() {
        // 1. PULSE
        run {
            val eng = prepareOpenArena()
            val e = spawnVisible(eng, 101, EnemyKind.PULSE, dx = 220f)
            repeat(6) { eng.step(1f / 60f) }
            assertTrue("Pulse must enter charge telegraph before ring release", e.chargeTimer > 0f)
            repeat(50) { eng.step(1f / 60f) }
            assertTrue("Pulse must spawn PULSE_RING effect", eng.sciFiEffects.any { it.kind == SciFiFieldKind.PULSE_RING })
        }
        // 2. ORB
        run {
            val eng = prepareOpenArena()
            spawnVisible(eng, 102, EnemyKind.ORB, dx = 320f)
            repeat(10) { eng.step(1f / 60f) }
            val orb = eng.bullets.firstOrNull { it.colorType == 11 }
            assertTrue("Orb must fire colorType 11 projectile", orb != null)
            val spd = hypot(orb!!.vx, orb.vy)
            assertTrue("Orb speed ($spd) must stay slow and readable", spd in 150f..270f)
        }
        // 3. SPARK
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
        // 4. GLYPH
        run {
            val eng = prepareOpenArena()
            spawnVisible(eng, 104, EnemyKind.GLYPH, dx = 350f)
            repeat(10) { eng.step(1f / 60f) }
            val glyph = eng.sciFiEffects.firstOrNull { it.kind == SciFiFieldKind.GLYPH_FIELD }
            assertTrue("Glyph must spawn GLYPH_FIELD", glyph != null)
            assertTrue("Glyph must telegraph before damage", glyph!!.telegraphTimer > 0.8f)
        }
        // 5. MIST
        run {
            val eng = prepareOpenArena()
            spawnVisible(eng, 105, EnemyKind.MIST, dx = 300f)
            repeat(10) { eng.step(1f / 60f) }
            val mist = eng.sciFiEffects.firstOrNull { it.kind == SciFiFieldKind.MIST_CLOUD }
            assertTrue("Mist must spawn drifting MIST_CLOUD", mist != null)
            assertTrue("Mist must persist temporarily", mist!!.activeDuration >= 3.0f)
        }
        // 6. BOUNCE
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
        // 7. ARC
        run {
            val eng = prepareOpenArena()
            spawnVisible(eng, 107, EnemyKind.ARC, dx = 260f)
            repeat(10) { eng.step(1f / 60f) }
            val arc = eng.bullets.firstOrNull { it.colorType == 14 }
            assertTrue("Arc must fire colorType 14 crescent sweep", arc != null)
            assertTrue("Arc must specify crescent arcHalfAngle", arc!!.arcHalfAngle > 0.3f)
        }
        // 8. SPLIT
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
        // 9. WISP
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
        // 10. NOVA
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
        sciFiKinds.forEachIndexed { idx, kind ->
            spawnVisible(eng, 200 + idx, kind, dx = -300f + (idx % 5) * 150f, dy = if (idx < 5) -220f else 220f)
            spawnVisible(eng, 300 + idx, kind, dx = -260f + (idx % 5) * 140f, dy = if (idx < 5) -290f else 290f)
        }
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

        val armory = ArmoryState(credits = 1234, totalLifetimeXp = 5600L)
        val decoded = ArmoryState.decode(armory.encode())
        assertEquals(1234, decoded.credits)
        assertEquals(5600L, decoded.totalLifetimeXp)
    }

    @Test
    fun renderRedesignedContactSheetAndSilhouetteCheck() {
        val sheetW = 1480
        val sheetH = 680
        val sheet = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(0xFFCBB089.toInt())

        val silSheet = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val cs = Canvas(silSheet)
        cs.drawColor(0xFFE7ECF2.toInt())

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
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
        val silPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = PorterDuffColorFilter(0xFF101620.toInt(), PorterDuff.Mode.SRC_IN)
        }

        c.drawText("RHD — 10 Redesigned Bespoke Sci-Fi Enemy Models vs. Player Operator", 32f, 44f, titlePaint)
        cs.drawText("RHD — Silhouette Readability Check (10 Bespoke Archetypes vs. Player)", 32f, 44f, titlePaint.apply { color = 0xFF101620.toInt(); clearShadowLayer() })

        val playerCard = RectF(32f, 76f, 212f, 340f)
        c.drawRoundRect(playerCard, 12f, 12f, cardBg)
        c.drawRoundRect(playerCard, 12f, 12f, cardStroke)
        val playerEng = prepareOpenArena(0)
        playerEng.player.x = playerCard.centerX()
        playerEng.player.y = playerCard.centerY() - 10f
        playerEng.player.aimAngle = -0.2f
        playerEng.player.bodyAngle = 0f
        Stage1OperatorRenderer.drawOperatorPlayer(c, playerEng, 0f, GraphicsPreset.HIGH)
        c.drawText("PLAYER REF", playerCard.centerX(), playerCard.bottom - 18f, labelPaint)

        // Player silhouette stamp
        val pTmp = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
        val pc = Canvas(pTmp)
        playerEng.player.x = 90f; playerEng.player.y = 90f
        Stage1OperatorRenderer.drawOperatorPlayer(pc, playerEng, 0f, GraphicsPreset.HIGH)
        cs.drawBitmap(pTmp, playerCard.centerX() - 90f, playerCard.centerY() - 100f, silPaint)
        pTmp.recycle()
        cs.drawText("PLAYER", playerCard.centerX(), playerCard.bottom - 18f, Paint(labelPaint).apply { color = 0xFF101620.toInt(); clearShadowLayer() })

        val descriptions = mapOf(
            EnemyKind.PULSE to "Hex Resonator",
            EnemyKind.ORB to "Pearl Talon",
            EnemyKind.SPARK to "Tesla Coils",
            EnemyKind.GLYPH to "Rune Mantle",
            EnemyKind.MIST to "3 Bio-Domes",
            EnemyKind.BOUNCE to "Bumper Wheel",
            EnemyKind.ARC to "Scythe Wings",
            EnemyKind.SPLIT to "Tri-Star Prism",
            EnemyKind.WISP to "Moth Lantern",
            EnemyKind.NOVA to "6-Petal Core"
        )

        val colStart = 236f
        val colW = 240f
        val rowH = 264f
        sciFiKinds.forEachIndexed { idx, kind ->
            val col = idx % 5
            val row = idx / 5
            val left = colStart + col * colW
            val top = 76f + row * (rowH + 22f)
            val card = RectF(left, top, left + colW - 16f, top + rowH)
            c.drawRoundRect(card, 12f, 12f, cardBg)
            c.drawRoundRect(card, 12f, 12f, cardStroke)

            val ent = EnemyEntity(
                id = 500 + idx,
                kind = kind,
                x = card.centerX(),
                y = card.centerY() - 18f,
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
                canvas = c,
                e = ent,
                worldTime = 1.4f,
                graphicsPreset = GraphicsPreset.HIGH,
                theme = StageMapTheme.DESERT_MILITARY
            )
            c.drawText(kind.name, card.centerX(), card.bottom - 38f, labelPaint)
            labelPaint.textSize = 13f
            c.drawText(descriptions.getValue(kind), card.centerX(), card.bottom - 16f, labelPaint)
            labelPaint.textSize = 18f

            // Silhouette cell
            val eTmp = Bitmap.createBitmap(180, 180, Bitmap.Config.ARGB_8888)
            val ec = Canvas(eTmp)
            Stage1EnemyRenderer.drawStage1Enemy(
                canvas = ec,
                e = ent.copy(x = 90f, y = 90f, chargeTimer = 0f),
                worldTime = 1.4f,
                graphicsPreset = GraphicsPreset.LOW,
                theme = StageMapTheme.DESERT_MILITARY
            )
            cs.drawBitmap(eTmp, card.centerX() - 90f, card.centerY() - 108f, silPaint)
            eTmp.recycle()
            cs.drawText(kind.name, card.centerX(), card.bottom - 24f, Paint(labelPaint).apply { color = 0xFF101620.toInt(); clearShadowLayer() })
        }

        savePng(sheet, "scifi_10_redesigned_contact_sheet.png")
        savePng(silSheet, "scifi_10_silhouette_check.png")
        sheet.recycle()
        silSheet.recycle()

        // Also render the Stage 1 showcase frame with all 10 side-by-side in the real desert battlefield!
        val sceneEng = prepareOpenArena(0)
        val cx = sceneEng.cameraX
        val cy = sceneEng.cameraY
        sceneEng.player.x = cx
        sceneEng.player.y = cy
        val positions = listOf(
            -380f to -145f, -190f to -145f, 0f to -155f, 190f to -145f, 380f to -145f,
            -380f to 145f, -190f to 145f, 0f to 155f, 190f to 145f, 380f to 145f
        )
        sciFiKinds.forEachIndexed { idx, kind ->
            val (dx, dy) = positions[idx]
            val ang = atan2(-dy, -dx)
            sceneEng.enemies += EnemyEntity(
                id = 900 + idx,
                kind = kind,
                x = cx + dx,
                y = cy + dy,
                vx = 25f, vy = 0f,
                bodyAngle = ang, aimAngle = ang,
                hp = kind.baseHp, maxHp = kind.baseHp,
                fireTimer = 1f,
                chargeTimer = if (kind == EnemyKind.NOVA) 0.8f else 0f
            )
        }
        val lineUpBmp = renderLiveStage1Scene(
            sceneEng, ApplicationProvider.getApplicationContext(),
            "RHD Stage 1 Desert Scale Check — All 10 Models vs. Player",
            "Live battlefield terrain, real camera zoom & contact shadows"
        )
        savePng(lineUpBmp, "scifi_10_desert_lineup.png")
        lineUpBmp.recycle()
    }

    @Test
    fun all10ArchetypesEmitUniqueAudioCuesDuringCombat() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val soundEffects = SoundEffects(context)
        soundEffects.preload()
        assertTrue("SoundEffects must preload successfully", soundEffects.isLoaded)

        val soundEventMap = mapOf(
            EnemyKind.PULSE to GameSoundEvent.SCIFI_PULSE,
            EnemyKind.ORB to GameSoundEvent.SCIFI_ORB,
            EnemyKind.SPARK to GameSoundEvent.SCIFI_SPARK,
            EnemyKind.GLYPH to GameSoundEvent.SCIFI_GLYPH,
            EnemyKind.MIST to GameSoundEvent.SCIFI_MIST,
            EnemyKind.BOUNCE to GameSoundEvent.SCIFI_BOUNCE,
            EnemyKind.ARC to GameSoundEvent.SCIFI_ARC,
            EnemyKind.SPLIT to GameSoundEvent.SCIFI_SPLIT,
            EnemyKind.WISP to GameSoundEvent.SCIFI_WISP,
            EnemyKind.NOVA to GameSoundEvent.SCIFI_NOVA
        )

        for (kind in sciFiKinds) {
            val eng = prepareOpenArena(0) // Chapter 1 Stage 1 arena
            val expectedEvent = soundEventMap.getValue(kind)
            spawnVisible(eng, 800 + kind.ordinal, kind, dx = 240f)

            var emitted = false
            for (step in 0 until 120) {
                eng.step(1f / 60f)
                val drained = eng.drainSounds()
                if (drained.contains(expectedEvent)) {
                    emitted = true
                    break
                }
            }
            assertTrue("${kind.name} must emit its unique audio cue (${expectedEvent.name}) during combat in Stage 1", emitted)
            soundEffects.play(expectedEvent)
        }
        soundEffects.release()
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

        BattlefieldNativeRenderer.drawWorldTerrain(
            c, engine, bTex, GraphicsPreset.HIGH, viewL = viewL, viewT = viewT, viewR = viewR, viewB = viewB
        )
        Stage1DesertEnvironmentRenderer.drawObstaclesLayer(c, context, engine, bTex, GraphicsPreset.HIGH, viewL, viewT, viewR, viewB)
        Stage1DesertEnvironmentRenderer.drawObstacleDetailsLayer(c, context, engine, bTex, GraphicsPreset.HIGH, viewL, viewT, viewR, viewB)
        SciFiEffectRenderer.drawFieldsAndEffects(c, engine, GraphicsPreset.HIGH)
        Stage1ProjectileRenderer.drawStage1Projectiles(c, engine, GraphicsPreset.HIGH)
        for (e in engine.enemies) {
            Stage1EnemyRenderer.drawStage1Enemy(c, e, engine.worldTime, GraphicsPreset.HIGH, engine.adaptiveProfile.allowCloudShadows, engine.currentStage.mapTheme)
        }
        Stage1OperatorRenderer.drawOperatorPlayer(c, engine, 0f, GraphicsPreset.HIGH)
        c.restore()

        Stage1DesertEnvironmentRenderer.drawScreenAtmosphereLayer(c, w.toFloat(), h.toFloat(), engine, GraphicsPreset.HIGH)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(185, 12, 16, 20) }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 20f; isFakeBoldText = true }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 214, 150); textSize = 14f; isFakeBoldText = true }
        c.drawRoundRect(RectF(18f, 16f, 650f, 76f), 10f, 10f, bgPaint)
        c.drawText(title, 34f, 42f, titlePaint)
        c.drawText(subtitle, 34f, 64f, subPaint)
        return bmp
    }

    private fun savePng(bmp: Bitmap, filename: String) {
        val f = File(outputDir, filename)
        FileOutputStream(f).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
    }
}
