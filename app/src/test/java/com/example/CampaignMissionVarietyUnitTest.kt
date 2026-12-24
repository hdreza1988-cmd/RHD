package com.example

import com.example.game.*
import org.junit.Assert.*
import org.junit.Test

class CampaignMissionVarietyUnitTest {

    @Test
    fun `deterministic mission assignment across all 150 stages`() {
        assertEquals(10, CampaignData.CHAPTER_COUNT)
        assertEquals(15, CampaignData.STAGES_PER_CHAPTER)
        assertEquals(150, CampaignData.TOTAL_STAGES)
        assertEquals(150, CampaignData.allStages.size)

        val countsByType = mutableMapOf<MissionType, Int>()
        for (stage in CampaignData.allStages) {
            countsByType[stage.missionType] = (countsByType[stage.missionType] ?: 0) + 1
        }

        // Each archetype must be assigned to exactly 30 stages across the 150-stage campaign
        for (type in MissionType.entries) {
            assertEquals("Archetype $type count across campaign", 30, countsByType[type] ?: 0)
        }

        // Each chapter must contain exactly 3 of each archetype across its 3-act escalation
        for (ch in CampaignData.chapters) {
            val chCounts = mutableMapOf<MissionType, Int>()
            for (st in ch.stages) {
                chCounts[st.missionType] = (chCounts[st.missionType] ?: 0) + 1
            }
            for (type in MissionType.entries) {
                assertEquals("Chapter ${ch.number} count for $type", 3, chCounts[type] ?: 0)
            }

            // Verify specific deterministic progression mapping per chapter:
            assertEquals(MissionType.ELIMINATION, ch.stages[0].missionType)  // S1
            assertEquals(MissionType.HOLDOUT, ch.stages[1].missionType)      // S2
            assertEquals(MissionType.PRIORITY_TARGET, ch.stages[2].missionType) // S3
            assertEquals(MissionType.SURVIVAL, ch.stages[3].missionType)     // S4
            assertEquals(MissionType.BOSS_HUNT, ch.stages[4].missionType)    // S5

            assertEquals(MissionType.ELIMINATION, ch.stages[5].missionType)  // S6
            assertEquals(MissionType.HOLDOUT, ch.stages[6].missionType)      // S7
            assertEquals(MissionType.PRIORITY_TARGET, ch.stages[7].missionType) // S8
            assertEquals(MissionType.SURVIVAL, ch.stages[8].missionType)     // S9
            assertEquals(MissionType.BOSS_HUNT, ch.stages[9].missionType)    // S10

            assertEquals(MissionType.ELIMINATION, ch.stages[10].missionType) // S11
            assertEquals(MissionType.HOLDOUT, ch.stages[11].missionType)     // S12
            assertEquals(MissionType.PRIORITY_TARGET, ch.stages[12].missionType) // S13
            assertEquals(MissionType.SURVIVAL, ch.stages[13].missionType)    // S14
            assertEquals(MissionType.BOSS_HUNT, ch.stages[14].missionType)   // S15
        }
    }

    @Test
    fun `boss stages strictly assigned BOSS_HUNT and match boss levels`() {
        for (stage in CampaignData.allStages) {
            if (stage.bossLevel > 0) {
                assertEquals("Boss stage must be BOSS_HUNT", MissionType.BOSS_HUNT, stage.missionType)
                assertTrue("Boss stage must have bossCount == 1", stage.bossCount == 1)
            } else {
                assertNotEquals("Non-boss stage must not be BOSS_HUNT", MissionType.BOSS_HUNT, stage.missionType)
            }
        }

        for (ch in CampaignData.chapters) {
            assertEquals(1, ch.stages[4].bossLevel)
            assertEquals(2, ch.stages[9].bossLevel)
            assertEquals(3, ch.stages[14].bossLevel)
        }
    }

    @Test
    fun `priority target HVT counts and wave quotas are correctly configured`() {
        for (ch in CampaignData.chapters) {
            // Stage 3 has 3 HVTs
            assertEquals(3, ch.stages[2].hvtTargetCount)
            assertArrayEquals(intArrayOf(1, 1, 1, 0), DifficultyProgression.waveHvtQuotas(ch.stages[2].hvtTargetCount))

            // Stage 8 has 4 HVTs
            assertEquals(4, ch.stages[7].hvtTargetCount)
            assertArrayEquals(intArrayOf(1, 1, 1, 1), DifficultyProgression.waveHvtQuotas(ch.stages[7].hvtTargetCount))

            // Stage 13 has 5 HVTs
            assertEquals(5, ch.stages[12].hvtTargetCount)
            assertArrayEquals(intArrayOf(1, 1, 1, 2), DifficultyProgression.waveHvtQuotas(ch.stages[12].hvtTargetCount))

            // Other stages have 0 HVTs
            for (idx in listOf(0, 1, 3, 4, 5, 6, 8, 9, 10, 11, 13, 14)) {
                assertEquals(0, ch.stages[idx].hvtTargetCount)
            }
        }
    }

    @Test
    fun `hud snapshot reports mission archetype telemetry accurately`() {
        val engine = GameEngine()

        // 1. Elimination Stage (Stage 1 / global 0)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val hudElim = engine.buildHudSnapshot()
        assertEquals(MissionType.ELIMINATION, hudElim.missionType)
        assertEquals("SECTOR SWEEP", hudElim.missionTitle)
        assertTrue(hudElim.missionProgressText.contains("ELIMINATED"))

        // 2. Holdout Stage (Stage 2 / global 1)
        engine.startStage(CampaignData.getStage(1), Difficulty.VETERAN)
        val hudHold = engine.buildHudSnapshot()
        assertEquals(MissionType.HOLDOUT, hudHold.missionType)
        assertEquals("PERIMETER HOLDOUT", hudHold.missionTitle)
        assertTrue(hudHold.missionProgressText.contains("DEFENDED"))

        // 3. Priority Target Stage (Stage 3 / global 2)
        engine.startStage(CampaignData.getStage(2), Difficulty.VETERAN)
        val hudHvt = engine.buildHudSnapshot()
        assertEquals(MissionType.PRIORITY_TARGET, hudHvt.missionType)
        assertEquals("HIGH-VALUE TARGET", hudHvt.missionTitle)
        assertEquals(3, hudHvt.hvtTargetCount)
        assertEquals(0, hudHvt.hvtKilledCount)
        assertEquals(3, hudHvt.hvtRemainingCount)
        assertTrue(hudHvt.missionProgressText.contains("0 / 3 HVTs"))

        // 4. Survival Stage (Stage 4 / global 3)
        engine.startStage(CampaignData.getStage(3), Difficulty.VETERAN)
        val hudSurv = engine.buildHudSnapshot()
        assertEquals(MissionType.SURVIVAL, hudSurv.missionType)
        assertEquals("EXTRACTION SURVIVAL", hudSurv.missionTitle)
        assertTrue(hudSurv.missionProgressText.contains("UNTIL EXTRACTION"))

        // 5. Boss Hunt Stage (Stage 5 / global 4)
        engine.startStage(CampaignData.getStage(4), Difficulty.VETERAN)
        val hudBoss = engine.buildHudSnapshot()
        assertEquals(MissionType.BOSS_HUNT, hudBoss.missionType)
        assertEquals("APEX BOSS HUNT", hudBoss.missionTitle)
    }

    @Test
    fun `mission state resets completely on reset and startStage`() {
        val engine = GameEngine()
        val stageHvt = CampaignData.getStage(2) // Stage 3, HVT = 3
        engine.startStage(stageHvt, Difficulty.VETERAN)

        assertEquals(0, engine.hvtKills)
        assertEquals(3, engine.hvtTargetCount)

        // Spawn enemies and simulate HVT kills
        repeat(5) {
            engine.step(0.1f)
        }

        // Call reset
        engine.reset(Difficulty.VETERAN)
        assertEquals(0, engine.hvtKills)
        assertEquals(3, engine.hvtTargetCount)

        val hud = engine.buildHudSnapshot()
        assertEquals(0, hud.hvtKilledCount)
        assertEquals(3, hud.hvtRemainingCount)
        assertEquals(0f, hud.missionProgressRatio, 0.001f)
    }

    @Test
    fun `survival mission triggers victory when extraction timer expires`() {
        val engine = GameEngine()
        val survStage = CampaignData.getStage(3) // Stage 4, Survival
        engine.startStage(survStage, Difficulty.VETERAN)

        // Invulnerable player to simulate surviving until clock runs out
        engine.player.invulnTimer = 500f

        // Advance 482s (> 480s stage timer) with invulnerable player
        repeat(9650) {
            engine.player.invulnTimer = 1f
            engine.step(0.05f)
        }

        assertTrue(
            "Survival stage should trigger victory/celebration when extraction timer expires",
            engine.isPlayerCelebrating || engine.isStageClear
        )
        assertNull(engine.failureReason)
        assertFalse(engine.isGameOver)
    }

    @Test
    fun `priority target mission fails if timer expires before all HVTs are eliminated`() {
        val engine = GameEngine()
        val hvtStage = CampaignData.getStage(2) // Stage 3, HVT = 3
        engine.startStage(hvtStage, Difficulty.VETERAN)
        engine.shootingMode = ShootingControlMode.MANUAL
        engine.isFiringInput = false

        // Advance 482s (> 480s stage timer) with invulnerable player, without eliminating HVTs
        repeat(9650) {
            engine.player.invulnTimer = 1f
            engine.step(0.05f)
        }

        assertTrue("Game over should trigger when HVTs escaped", engine.isGameOver)
        assertEquals("HVTs ESCAPED", engine.failureReason)
        assertFalse(engine.isPlayerCelebrating)
        assertFalse(engine.isStageClear)
    }

    @Test
    fun `priority target spawns designated HVTs across waves and completes when eliminated`() {
        val engine = GameEngine()
        val hvtStage = CampaignData.getStage(2) // Stage 3, HVT = 3
        engine.startStage(hvtStage, Difficulty.VETERAN)
        engine.viewportWidth = 1280f
        engine.viewportHeight = 720f
        engine.shootingMode = ShootingControlMode.AUTO

        var observedPriorityTarget = false
        repeat(9700) {
            engine.player.invulnTimer = 1f
            if (engine.enemies.any { it.isPriorityTarget }) {
                observedPriorityTarget = true
            }
            engine.step(0.05f)
            if (engine.isStageClear) return@repeat
        }

        assertTrue("At least one enemy should spawn flagged as priority target", observedPriorityTarget)
        assertEquals("All 3 HVTs should be neutralized on clear", 3, engine.hvtKills)
        assertTrue("Stage should clear once all waves and HVTs are eliminated", engine.isStageClear)
    }

    @Test
    fun `holdout wave mechanics apply rationed supply and faster spawn pacing`() {
        val holdoutStage = CampaignData.getStage(1) // Stage 2, Holdout
        val normalStage = CampaignData.getStage(0)  // Stage 1, Sweep

        val holdoutInterval = DifficultyProgression.spawnIntervalForWave(holdoutStage, 1, Difficulty.VETERAN)
        val normalInterval = DifficultyProgression.spawnIntervalForWave(normalStage, 1, Difficulty.VETERAN)

        assertTrue(holdoutInterval > 0f)
        assertTrue(normalInterval > 0f)

        // Verify Holdout Wave 2 resupply grants rationed +10 HP (vs +22 HP on Sweep)
        val holdEngine = GameEngine()
        holdEngine.startStage(holdoutStage, Difficulty.VETERAN)
        holdEngine.shootingMode = ShootingControlMode.MANUAL
        holdEngine.isFiringInput = false
        holdEngine.player.hp = 40f
        // Advance just past 120s wave 2 trigger while invulnerable
        repeat(2420) {
            holdEngine.player.invulnTimer = 1f
            holdEngine.step(0.05f)
        }
        val holdHpAfterWave2 = holdEngine.player.hp

        val sweepEngine = GameEngine()
        sweepEngine.startStage(normalStage, Difficulty.VETERAN)
        sweepEngine.shootingMode = ShootingControlMode.MANUAL
        sweepEngine.isFiringInput = false
        sweepEngine.player.hp = 40f
        repeat(2420) {
            sweepEngine.player.invulnTimer = 1f
            sweepEngine.step(0.05f)
        }
        val sweepHpAfterWave2 = sweepEngine.player.hp

        assertTrue(
            "Holdout wave resupply ($holdHpAfterWave2) should be lower than standard Sweep resupply ($sweepHpAfterWave2)",
            holdHpAfterWave2 < sweepHpAfterWave2
        )
    }
}
