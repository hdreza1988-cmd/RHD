package com.example

import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.DifficultyProgression
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.game.ShootingControlMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveDirectorUnitTest {

    @Test
    fun `stage 1 sets exact 48 enemy budget with 12 per wave`() {
        val stage1 = CampaignData.getStage(0)
        val waveCounts = stage1.waveEnemyCounts()
        assertEquals(4, waveCounts.size)
        assertTrue("Stage 1 must have 12 enemies per wave", waveCounts.all { it == 12 })
        assertEquals(48, stage1.totalEnemies)
        assertEquals(48, waveCounts.sum())
    }

    @Test
    fun `each wave respects stage wave budget on standard stage and shows inter-wave wait when cleared`() {
        val engine = GameEngine()
        val stage1 = CampaignData.getStage(0)
        val expectedCounts = stage1.waveEnemyCounts()
        engine.startStage(stage1, Difficulty.VETERAN)
        engine.viewportWidth = 1280f
        engine.viewportHeight = 720f
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.isFiringInput = false

        var sawWaitingBetweenWaves = false
        var tick = 0
        // Simulate up to 8 minutes in 0.05s steps, periodically clearing active enemies so waves aren't throttled
        while (!engine.isStageClear && tick < 9700) {
            engine.player.invulnTimer = 1f
            engine.step(0.05f)
            if (tick % 25 == 0) {
                engine.enemies.clear()
            }
            val hud = engine.buildHudSnapshot()
            val expectedWaveCap = expectedCounts[(hud.currentWaveNumber - 1).coerceIn(0, 3)]
            assertEquals(expectedWaveCap, hud.waveEnemyCap)
            assertTrue(
                "Wave entered count exceeded cap $expectedWaveCap: ${hud.waveEnemiesEntered}",
                hud.waveEnemiesEntered <= expectedWaveCap
            )
            if (hud.waitingForNextWave && hud.currentWaveNumber < 4) {
                sawWaitingBetweenWaves = true
            }
            tick++
        }

        assertTrue("Stage should complete once Wave 4 is cleared or time expires", engine.isStageClear)
        assertTrue("Clearing Wave 1-3 early should expose waitingForNextWave state", sawWaitingBetweenWaves)
        for (wave in 1..4) {
            val spawned = engine.waveSpawnedCount(wave)
            assertEquals("Wave $wave should spawn exact budget", expectedCounts[wave - 1], spawned)
        }
    }

    @Test
    fun `boss stage spawns boss within wave 4 budget of 80 total enemies on stage 5`() {
        val engine = GameEngine()
        val stage5 = CampaignData.getStage(4)
        assertEquals(80, stage5.totalEnemies)
        val expectedCounts = stage5.waveEnemyCounts()
        assertEquals(80, expectedCounts.sum())

        engine.startStage(stage5, Difficulty.ELITE)
        engine.viewportWidth = 1280f
        engine.viewportHeight = 720f
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.isFiringInput = false

        var sawBossSpawn = false
        var tick = 0
        while (!engine.isStageClear && tick < 9700) {
            engine.player.invulnTimer = 1f
            engine.step(0.05f)
            if (engine.enemies.any { it.kind == EnemyKind.BOSS_L1 }) {
                sawBossSpawn = true
            }
            // Clear active enemies periodically so all wave enemies can enter cleanly
            if (tick % 20 == 0 && engine.enemies.isNotEmpty()) {
                engine.enemies.clear()
            }
            tick++
        }

        assertTrue("Boss should spawn in Wave 4 on boss stage", sawBossSpawn)
        assertTrue("Stage should clear after Wave 4 + boss are defeated", engine.isStageClear)
        assertTrue(
            "Stage should clear before full 8-minute expiration once Wave 4 enemies are eliminated",
            engine.buildHudSnapshot().stageTimeRemainingSeconds > 0f
        )
        for (wave in 1..4) {
            val spawned = engine.waveSpawnedCount(wave)
            assertTrue(
                "Boss stage Wave $wave spawned $spawned enemies, expected in 1..${expectedCounts[wave - 1]}",
                spawned in 1..expectedCounts[wave - 1]
            )
        }
    }

    @Test
    fun `hud snapshot reports accurate stage time and remaining enemy counts`() {
        val engine = GameEngine()
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.viewportWidth = 1280f
        engine.viewportHeight = 720f
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.isFiringInput = false

        val initialHud = engine.buildHudSnapshot()
        assertEquals(480f, initialHud.stageDurationSeconds, 0.01f)
        assertEquals(0f, initialHud.stageElapsedSeconds, 0.01f)
        assertEquals(480f, initialHud.stageTimeRemainingSeconds, 0.01f)
        assertEquals(48, initialHud.stageTotalEnemies)
        assertEquals(48, initialHud.stageEnemiesRemaining)
        assertEquals(12, initialHud.waveEnemyCap)
        assertEquals(12, initialHud.waveEnemiesRemaining)

        // Advance 20 seconds so Wave 1 enemies have entered
        repeat(400) {
            engine.player.invulnTimer = 1f
            engine.step(0.05f)
        }
        val midHud = engine.buildHudSnapshot()
        assertEquals(20f, midHud.stageElapsedSeconds, 0.1f)
        assertEquals(460f, midHud.stageTimeRemainingSeconds, 0.1f)
        assertTrue(midHud.enemiesRemaining > 0)
        assertTrue(midHud.enemiesRemaining <= DifficultyProgression.maxActiveForWave(CampaignData.getStage(0), 1))
        val unspawnedWave1 = 12 - engine.waveSpawnedCount(1)
        assertEquals(midHud.enemiesRemaining + unspawnedWave1, midHud.waveEnemiesRemaining)
        assertEquals(midHud.waveEnemiesRemaining + 36, midHud.stageEnemiesRemaining)

        // Eliminate currently active enemies manually to verify remaining counters drop accurately
        val activeNow = engine.enemies.size
        val waveRemBefore = midHud.waveEnemiesRemaining
        val stageRemBefore = midHud.stageEnemiesRemaining
        engine.enemies.clear()
        val afterClearHud = engine.buildHudSnapshot()
        assertEquals(0, afterClearHud.enemiesRemaining)
        assertEquals(waveRemBefore - activeNow, afterClearHud.waveEnemiesRemaining)
        assertEquals(stageRemBefore - activeNow, afterClearHud.stageEnemiesRemaining)
    }
}
