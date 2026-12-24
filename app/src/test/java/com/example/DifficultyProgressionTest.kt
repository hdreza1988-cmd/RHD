package com.example

import com.example.game.ArmoryState
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.DifficultyProgression
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.ShootingControlMode
import com.example.game.UserPlayerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DifficultyProgressionTest {

    @Test
    fun `1 stage 1 has exactly 48 enemies distributed equally across four waves`() {
        val stage1 = CampaignData.getStage(0)
        val waves = DifficultyProgression.waveEnemyCountsForStage(stage1)

        assertEquals(48, stage1.totalEnemies)
        assertEquals(4, waves.size)
        assertEquals(12, waves[0])
        assertEquals(12, waves[1])
        assertEquals(12, waves[2])
        assertEquals(12, waves[3])
        assertEquals(48, waves.sum())
    }

    @Test
    fun `2 enemy counts increase progressively across early stages 1 through 6`() {
        val expectedTotals = listOf(48, 56, 64, 72, 80, 88)
        for (idx in expectedTotals.indices) {
            val stage = CampaignData.getStage(idx)
            assertEquals("Stage ${idx + 1} totalEnemies", expectedTotals[idx], stage.totalEnemies)
            val waves = stage.waveEnemyCounts()
            assertEquals("Stage ${idx + 1} wave sum", expectedTotals[idx], waves.sum())
            assertTrue(
                "Stage ${idx + 1} waves should be non-decreasing across 1..4",
                waves[0] <= waves[1] && waves[1] <= waves[2] && waves[2] <= waves[3]
            )
        }
    }

    @Test
    fun `3 restricted enemy types never appear before their unlock stages`() {
        val trackedKinds = listOf(
            EnemyKind.PYRO,
            EnemyKind.BOMBER,
            EnemyKind.DRONE,
            EnemyKind.HEAVY,
            EnemyKind.SNIPER,
            EnemyKind.MORTAR,
            EnemyKind.ROCKETEER,
            EnemyKind.SHIELD_CAPTAIN
        )
        val rng = Random(42L)

        for (stage in CampaignData.allStages) {
            for (wave in 1..4) {
                val allowed = DifficultyProgression.allowedEnemyKinds(stage, wave).toSet()
                for (kind in trackedKinds) {
                    val unlockIdx = DifficultyProgression.unlockGlobalIndex(kind)
                    if (stage.globalIndex < unlockIdx) {
                        assertFalse(
                            "${kind.name} must NOT be allowed on stage ${stage.globalIndex + 1} wave $wave",
                            allowed.contains(kind)
                        )
                    }
                }
                // Monte Carlo draw verification against pickEnemyKind
                repeat(60) {
                    val picked = DifficultyProgression.pickEnemyKind(stage, wave, rng)
                    assertTrue(
                        "Picked enemy ${picked.name} violated stage ${stage.globalIndex + 1} wave $wave gate",
                        DifficultyProgression.isEnemyAllowed(stage, wave, picked)
                    )
                }
            }
        }

        // Verify Stage 1 contains only RIFLEMAN and limited FLANKER
        val stage1 = CampaignData.getStage(0)
        for (wave in 1..4) {
            val weights = DifficultyProgression.enemyWeightsFor(stage1, wave).toMap()
            assertEquals(setOf(EnemyKind.RIFLEMAN, EnemyKind.FLANKER), weights.keys)
            assertTrue(
                "Stage 1 Wave $wave must be primarily RIFLEMAN",
                (weights[EnemyKind.RIFLEMAN] ?: 0) > (weights[EnemyKind.FLANKER] ?: 0) * 2
            )
        }
    }

    @Test
    fun `4 allowHeavy and allowMortar restrictions are strictly enforced`() {
        val rng = Random(99L)
        // Custom high-stage overrides with flags forced false
        val noHeavyStage = CampaignData.getStage(149).copy(allowHeavy = false, allowMortar = true)
        val noMortarStage = CampaignData.getStage(149).copy(allowHeavy = true, allowMortar = false)
        val neitherStage = CampaignData.getStage(149).copy(allowHeavy = false, allowMortar = false)

        for (wave in 1..4) {
            assertFalse(DifficultyProgression.allowedEnemyKinds(noHeavyStage, wave).contains(EnemyKind.HEAVY))
            assertFalse(DifficultyProgression.allowedEnemyKinds(noMortarStage, wave).contains(EnemyKind.MORTAR))
            assertFalse(DifficultyProgression.allowedEnemyKinds(neitherStage, wave).contains(EnemyKind.HEAVY))
            assertFalse(DifficultyProgression.allowedEnemyKinds(neitherStage, wave).contains(EnemyKind.MORTAR))

            repeat(150) {
                val p1 = DifficultyProgression.pickEnemyKind(noHeavyStage, wave, rng)
                assertFalse("HEAVY leaked when allowHeavy=false", p1 == EnemyKind.HEAVY)
                val p2 = DifficultyProgression.pickEnemyKind(noMortarStage, wave, rng)
                assertFalse("MORTAR leaked when allowMortar=false", p2 == EnemyKind.MORTAR)
            }
        }

        // Verify CampaignData also honors gates
        for (stage in CampaignData.allStages) {
            if (!stage.allowHeavy) {
                for (w in 1..4) assertFalse(DifficultyProgression.allowedEnemyKinds(stage, w).contains(EnemyKind.HEAVY))
            }
            if (!stage.allowMortar) {
                for (w in 1..4) assertFalse(DifficultyProgression.allowedEnemyKinds(stage, w).contains(EnemyKind.MORTAR))
            }
        }
    }

    @Test
    fun `5 active enemy limits stay within early mid and advanced stage bands and are honored in engine`() {
        // Early Stage 1: 8..12 active enemies across Waves 1..4
        val early = CampaignData.getStage(0)
        for (w in 1..4) {
            val cap = DifficultyProgression.maxActiveForWave(early, w)
            assertTrue("Stage 1 Wave $w cap $cap should be in 8..12", cap in 8..12)
        }

        // Middle Stage (e.g. Ch4 S10, global 54): ~14..22 active enemies
        val mid = CampaignData.getStage(54)
        for (w in 1..4) {
            val cap = DifficultyProgression.maxActiveForWave(mid, w)
            assertTrue("Mid stage Wave $w cap $cap should be in 14..22", cap in 14..22)
        }

        // Advanced Stage (Ch10 S15, global 149): <= hard cap 38 and >= 20
        val late = CampaignData.getStage(149)
        for (w in 1..4) {
            val cap = DifficultyProgression.maxActiveForWave(late, w)
            assertTrue("Late stage Wave $w cap $cap should be in 20..38", cap in 20..DifficultyProgression.MAX_ACTIVE_ENEMIES_HARD_CAP)
        }

        // Simulate live GameEngine on Stage 1 without clearing enemies and verify active enemies never exceed wave cap
        val engine = GameEngine()
        engine.startStage(early, Difficulty.VETERAN)
        engine.viewportWidth = 1280f
        engine.viewportHeight = 720f
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.isFiringInput = false

        var tick = 0
        while (!engine.isStageClear && tick < 9700) {
            engine.player.invulnTimer = 1f
            engine.step(0.05f)
            val hud = engine.buildHudSnapshot()
            val waveCap = DifficultyProgression.maxActiveForWave(early, hud.currentWaveNumber)
            assertTrue(
                "Active enemies (${engine.enemies.size}) exceeded cap ($waveCap) at wave ${hud.currentWaveNumber}",
                engine.enemies.size <= waveCap
            )
            tick++
        }
    }

    @Test
    fun `6 spawned enemy counts never exceed per wave budgets across standard and late stages`() {
        for (globalIdx in listOf(0, 4, 24, 74, 149)) {
            val stage = CampaignData.getStage(globalIdx)
            val expectedWaves = stage.waveEnemyCounts()
            val engine = GameEngine()
            engine.startStage(stage, Difficulty.VETERAN)
            engine.viewportWidth = 1280f
            engine.viewportHeight = 720f
            engine.shootingMode = ShootingControlMode.MANUAL
            engine.isFiringInput = false

            var tick = 0
            while (!engine.isStageClear && tick < 9700) {
                engine.player.invulnTimer = 1f
                engine.step(0.05f)
                if (tick % 12 == 0 && engine.enemies.isNotEmpty()) {
                    engine.enemies.clear()
                }
                for (w in 1..4) {
                    assertTrue(
                        "Stage ${globalIdx + 1} Wave $w spawned (${engine.waveSpawnedCount(w)}) exceeded budget (${expectedWaves[w - 1]})",
                        engine.waveSpawnedCount(w) <= expectedWaves[w - 1]
                    )
                }
                tick++
            }
            val totalSpawned = (1..4).sumOf { engine.waveSpawnedCount(it) }
            assertEquals("Stage ${globalIdx + 1} exact total spawned", stage.totalEnemies, totalSpawned)
        }
    }

    @Test
    fun `7 difficulty progression remains smooth and bounded across all campaign stages and extended 540 curve`() {
        // Verify all 150 campaign stages have smooth, strictly monotonic HP/damage scaling (no chapter-boundary dips or spikes)
        for (i in 0 until CampaignData.TOTAL_STAGES - 1) {
            val cur = CampaignData.getStage(i)
            val next = CampaignData.getStage(i + 1)
            assertTrue("HP scale must increase smoothly at stage ${i + 1}", next.enemyHpScale > cur.enemyHpScale)
            assertTrue("DMG scale must increase smoothly at stage ${i + 1}", next.enemyDmgScale > cur.enemyDmgScale)
            assertTrue("Spawn interval must not abruptly drop at stage ${i + 1}", cur.spawnInterval - next.spawnInterval <= 0.05f)

            val hpRatio = next.enemyHpScale / cur.enemyHpScale
            val dmgRatio = next.enemyDmgScale / cur.enemyDmgScale
            assertTrue("No sudden HP spike at stage ${i + 1}: ratio=$hpRatio", hpRatio <= 1.06f)
            assertTrue("No sudden DMG spike at stage ${i + 1}: ratio=$dmgRatio", dmgRatio <= 1.05f)
            assertTrue(
                "No sudden enemy count jump between consecutive stages ${i + 1}->${i + 2}",
                kotlin.math.abs(next.totalEnemies - cur.totalEnemies) <= 10
            )
        }

        // Verify wave scaling stays restrained without huge late-wave spikes
        assertTrue(DifficultyProgression.waveHpScale(4) <= 1.35f)
        assertTrue(DifficultyProgression.waveDamageScale(4) <= 1.26f)
        assertTrue(DifficultyProgression.waveCooldownScale(1) >= 1.0f)

        // Verify progression functions behave smoothly if evaluated across 540 stage indices (30x18)
        for (idx in 0 until 539) {
            val curHp = DifficultyProgression.stageHpScale(idx)
            val nextHp = DifficultyProgression.stageHpScale(idx + 1)
            val curDmg = DifficultyProgression.stageDmgScale(idx)
            val nextDmg = DifficultyProgression.stageDmgScale(idx + 1)
            val curCount = DifficultyProgression.totalEnemiesForStage(idx, idx / 18, if ((idx + 1) % 6 == 0) 1 else 0)
            val nextCount = DifficultyProgression.totalEnemiesForStage(idx + 1, (idx + 1) / 18, if ((idx + 2) % 6 == 0) 1 else 0)
            assertTrue("Extended HP scale monotonic at $idx", nextHp > curHp && nextHp / curHp <= 1.06f)
            assertTrue("Extended DMG scale monotonic at $idx", nextDmg > curDmg && nextDmg / curDmg <= 1.05f)
            assertTrue("Extended enemy count bounded at $idx: $curCount -> $nextCount", curCount in 48..320 && nextCount in 48..320)
        }
    }

    @Test
    fun `8 boss encounters remain at stages 5 10 15 per chapter and scale smoothly with chapter progression`() {
        for (chIdx in 0 until CampaignData.CHAPTER_COUNT) {
            val chapter = CampaignData.getChapter(chIdx)
            for (stage in chapter.stages) {
                val expectedBossLevel = when (stage.stageNumber) {
                    5 -> 1
                    10 -> 2
                    15 -> 3
                    else -> 0
                }
                assertEquals(
                    "Ch${chapter.number} S${stage.stageNumber} boss level",
                    expectedBossLevel,
                    stage.bossLevel
                )
                assertEquals(if (expectedBossLevel > 0) 1 else 0, stage.bossCount)
            }
        }

        // First boss (Ch1 S5) has gentler boss multipliers than mid/late-game Boss L1 encounters
        val ch1Boss1 = CampaignData.getStage(4)
        val ch5Boss1 = CampaignData.getStage(64)
        val ch10Boss3 = CampaignData.getStage(149)

        assertTrue(DifficultyProgression.bossHpMultiplier(ch1Boss1) < DifficultyProgression.bossHpMultiplier(ch5Boss1))
        assertTrue(DifficultyProgression.bossDamageMultiplier(ch1Boss1) < DifficultyProgression.bossDamageMultiplier(ch5Boss1))
        assertTrue(DifficultyProgression.bossCooldownMultiplier(ch1Boss1) > DifficultyProgression.bossCooldownMultiplier(ch10Boss3))
        assertTrue(DifficultyProgression.bossHpMultiplier(ch5Boss1) < DifficultyProgression.bossHpMultiplier(ch10Boss3))
    }

    @Test
    fun `9 campaign structure armory save encoding and player profile remain fully compatible`() {
        assertEquals(10, CampaignData.CHAPTER_COUNT)
        assertEquals(15, CampaignData.STAGES_PER_CHAPTER)
        assertEquals(150, CampaignData.TOTAL_STAGES)
        assertEquals(480f, DifficultyProgression.STAGE_DURATION_SECONDS, 0.001f)

        // Existing saved ArmoryState & UserPlayerProfile round-trip intact
        val savedArmory = ArmoryState(
            credits = 540,
            unlockedWeapons = setOf("PISTOL", "MP5", "AK47"),
            equippedWeapon = com.example.game.WeaponType.AK47
        )
        val restoredArmory = ArmoryState.decode(savedArmory.encode())
        assertEquals(savedArmory.credits, restoredArmory.credits)
        assertEquals(savedArmory.equippedWeapon, restoredArmory.equippedWeapon)
        assertEquals(savedArmory.unlockedWeapons, restoredArmory.unlockedWeapons)

        val profile = UserPlayerProfile(
            userId = "test-uid-001",
            unlockedGlobalStage = 42,
            bestWave = 18,
            stageStars = mapOf(0 to 3, 14 to 2, 41 to 1)
        )
        assertEquals(42, profile.unlockedGlobalStage)
        assertEquals(3, profile.stageStars[0])
        assertEquals(42, CampaignData.getStage(profile.unlockedGlobalStage).globalIndex)

        // Starting player survivability check on Stage 1 (starter gear should survive normal Wave 1 pressure easily)
        val engine = GameEngine()
        engine.armoryState = ArmoryState()
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.shootingMode = ShootingControlMode.AUTO
        repeat(600) { // 30s simulated combat
            engine.step(0.05f)
        }
        assertFalse("Starter player must not be easily killed in opening 30s of Stage 1", engine.isGameOver)
    }
}
