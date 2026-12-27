package com.example.game

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Centralized, deterministic difficulty, enemy budget, enemy unlock,
 * spawn-pacing, and boss-scaling director for RHD.
 *
 * All stage, wave, active-cap, enemy-selection, and survivability tuning lives here
 * so campaign data, runtime engine, and regression tests share one source of truth.
 */
object DifficultyProgression {

    const val STAGE_DURATION_SECONDS = 480f
    const val WAVES_PER_STAGE = 4
    const val MAX_ACTIVE_ENEMIES_HARD_CAP = 38
    const val DEFAULT_STAGES_PER_CHAPTER_CURVE = 15

    data class SquadDropRule(
        val chance: Float,
        val maxGroupSize: Int
    )

    private val NON_BOSS_KINDS = listOf(
        EnemyKind.RIFLEMAN,
        EnemyKind.FLANKER,
        EnemyKind.PYRO,
        EnemyKind.BOMBER,
        EnemyKind.DRONE,
        EnemyKind.HEAVY,
        EnemyKind.SNIPER,
        EnemyKind.MORTAR,
        EnemyKind.ROCKETEER,
        EnemyKind.SHIELD_CAPTAIN,
        EnemyKind.ORB,
        EnemyKind.PULSE,
        EnemyKind.SPARK,
        EnemyKind.BOUNCE,
        EnemyKind.GLYPH,
        EnemyKind.ARC,
        EnemyKind.MIST,
        EnemyKind.SPLIT,
        EnemyKind.WISP,
        EnemyKind.NOVA
    )

    /**
     * Earliest 0-based global stage index where each enemy archetype can enter combat.
     *
     * Progression tiers (1-based stage numbers):
     * - Stage 1+ (idx 0): RIFLEMAN + limited FLANKER
     * - Stage 4+ (idx 3): PYRO
     * - Stage 6+ (idx 5): BOMBER
     * - Stage 8+ (idx 7): DRONE
     * - Stage 10+ (idx 9): HEAVY (also gated by StageSpec.allowHeavy)
     * - Stage 12+ (idx 11): SNIPER
     * - Stage 16+ / Ch2 S1+ (idx 15): MORTAR (also gated by StageSpec.allowMortar)
     * - Stage 20+ / Ch2 S5+ (idx 19): ROCKETEER
     * - Stage 31+ / Ch3 S1+ (idx 30): SHIELD_CAPTAIN
     */
    fun unlockGlobalIndex(kind: EnemyKind): Int = when (kind) {
        EnemyKind.RIFLEMAN -> 0
        EnemyKind.FLANKER -> 0
        EnemyKind.PYRO -> 3
        EnemyKind.BOMBER -> 5
        EnemyKind.DRONE -> 7
        EnemyKind.HEAVY -> 9
        EnemyKind.SNIPER -> 11
        EnemyKind.MORTAR -> 15
        EnemyKind.ROCKETEER -> 19
        EnemyKind.SHIELD_CAPTAIN -> 30
        // Gradual sci-fi archetype rollout (never introduced in Stage 1 or all at once)
        EnemyKind.ORB -> 2        // Ch1 S3
        EnemyKind.PULSE -> 5      // Ch1 S6
        EnemyKind.SPARK -> 15     // Ch2 S1
        EnemyKind.BOUNCE -> 20    // Ch2 S6
        EnemyKind.GLYPH -> 30     // Ch3 S1
        EnemyKind.ARC -> 35       // Ch3 S6
        EnemyKind.MIST -> 45      // Ch4 S1
        EnemyKind.SPLIT -> 50     // Ch4 S6
        EnemyKind.WISP -> 60      // Ch5 S1
        EnemyKind.NOVA -> 75      // Ch6 S1
        EnemyKind.BOSS_L1 -> 4
        EnemyKind.BOSS_L2 -> 9
        EnemyKind.BOSS_L3 -> 14
    }

    fun allowHeavyForStage(chapterNumber: Int, stageNumber: Int): Boolean =
        chapterNumber >= 2 || stageNumber >= 10

    fun allowMortarForStage(chapterNumber: Int, @Suppress("UNUSED_PARAMETER") stageNumber: Int): Boolean =
        chapterNumber >= 2

    /**
     * Deterministic mission archetype assignment across the 15 stages of every chapter.
     * Provides an escalating 3-act progression cycle per chapter:
     * - Tier I:  S1 Sweep, S2 Holdout, S3 HVT (3 targets), S4 Survival, S5 L1 Boss
     * - Tier II: S6 Sweep, S7 Holdout, S8 HVT (4 targets), S9 Survival, S10 L2 Boss
     * - Tier III: S11 Sweep, S12 Holdout, S13 HVT (5 targets), S14 Survival, S15 L3 Finale Boss
     */
    fun resolveMissionType(stageNumber: Int): MissionType = when (stageNumber) {
        1, 6, 11 -> MissionType.ELIMINATION
        2, 7, 12 -> MissionType.HOLDOUT
        3, 8, 13 -> MissionType.PRIORITY_TARGET
        4, 9, 14 -> MissionType.SURVIVAL
        5, 10, 15 -> MissionType.BOSS_HUNT
        else -> MissionType.ELIMINATION
    }

    fun resolveHvtTargetCount(stageNumber: Int): Int = when (stageNumber) {
        3 -> 3
        8 -> 4
        13 -> 5
        else -> 0
    }

    fun waveHvtQuotas(hvtTargetCount: Int): IntArray = when (hvtTargetCount) {
        3 -> intArrayOf(1, 1, 1, 0)
        4 -> intArrayOf(1, 1, 1, 1)
        5 -> intArrayOf(1, 1, 1, 2)
        else -> intArrayOf(0, 0, 0, 0)
    }

    /**
     * Stage-dependent total enemy budget across all 4 waves (including boss where applicable).
     *
     * Baseline targets:
     * - Stage 1 (global 0): 48 (12 per wave)
     * - Stage 2 (global 1): 56
     * - Stage 3 (global 2): 64
     * - Stage 4 (global 3): 72
     * - Stage 5 (global 4, Boss L1): 80
     * - Stage 6 (global 5): 88
     *
     * Subsequent stages follow a saturating non-linear milestone curve with chapter
     * progression bonuses and modest fodder trims on L2/L3 boss stages.
     */
    fun totalEnemiesForStage(
        globalIndex: Int,
        chapterIndex: Int = globalIndex / DEFAULT_STAGES_PER_CHAPTER_CURVE,
        bossLevel: Int = 0
    ): Int {
        val idx = globalIndex.coerceAtLeast(0)
        return when (idx) {
            0 -> 48
            1 -> 56
            2 -> 64
            3 -> 72
            4 -> 80
            5 -> 88
            else -> {
                val bp = (idx - 5).toFloat()
                val baseCurve = 88f + (4.2f * bp) / (1f + 0.025f * bp) + chapterIndex.coerceAtLeast(0) * 2.0f
                val bossTrim = when (bossLevel) {
                    1 -> 2
                    2 -> 4
                    3 -> 5
                    else -> 0
                }
                (baseCurve.roundToInt() - bossTrim).coerceAtLeast(88)
            }
        }
    }

    /**
     * Splits a stage's enemy budget into exact per-wave counts summing to [totalEnemiesForStage].
     * Stage 1 is strictly [12, 12, 12, 12]; later stages escalate smoothly across Waves 1..4.
     */
    fun waveEnemyCountsForStage(
        globalIndex: Int,
        chapterIndex: Int = globalIndex / DEFAULT_STAGES_PER_CHAPTER_CURVE,
        bossLevel: Int = 0
    ): IntArray {
        if (globalIndex <= 0) {
            return intArrayOf(12, 12, 12, 12)
        }
        val total = totalEnemiesForStage(globalIndex, chapterIndex, bossLevel)
        var w1 = (total * 0.21f).roundToInt().coerceAtLeast(12)
        var w2 = (total * 0.24f).roundToInt().coerceAtLeast(w1)
        var w3 = (total * 0.26f).roundToInt().coerceAtLeast(w2)
        var w4 = total - w1 - w2 - w3
        // Ensure monotonic wave sizes while preserving exact budget sum
        if (w4 < w3) {
            val needed = w3 - w4
            val take3 = needed / 2
            val take2 = needed - take3
            w3 = (w3 - take3).coerceAtLeast(w2)
            w2 = (w2 - take2).coerceAtLeast(w1)
            w4 = total - w1 - w2 - w3
        }
        return intArrayOf(w1, w2, w3, w4)
    }

    fun waveEnemyCountsForStage(stage: StageSpec): IntArray {
        if (!stage.autoSpawnEnemies || stage.isEmptySandboxMap || stage.missionType == MissionType.SANDBOX) {
            return IntArray(WAVES_PER_STAGE) { 0 }
        }
        return waveEnemyCountsForStage(stage.globalIndex, stage.chapterIndex, stage.bossLevel)
    }

    /**
     * Smooth, strictly monotonic HP multiplier across global stage index (no chapter-boundary dips).
     */
    fun stageHpScale(globalIndex: Int): Float {
        val p = globalIndex.coerceAtLeast(0).toFloat()
        return 0.72f + 0.022f * p + (0.000045f * p * p) / (1f + 0.0012f * p)
    }

    /**
     * Smooth, bounded damage multiplier scaled to player armor/HP growth.
     */
    fun stageDmgScale(globalIndex: Int): Float {
        val p = globalIndex.coerceAtLeast(0).toFloat()
        return 0.58f + (0.0145f * p) / (1f + 0.0025f * p)
    }

    fun stageSpawnInterval(globalIndex: Int): Float {
        val p = globalIndex.coerceAtLeast(0).toFloat()
        return (3.10f - (0.024f * p) / (1f + 0.006f * p)).coerceAtLeast(1.05f)
    }

    fun stageMaxActiveEnemies(globalIndex: Int): Int {
        val p = globalIndex.coerceAtLeast(0).toFloat()
        return (8f + 19f * (p / (p + 85f))).roundToInt().coerceIn(8, 28)
    }

    fun waveHpScale(waveNum: Int): Float = when (waveNum.coerceIn(1, WAVES_PER_STAGE)) {
        1 -> 1.00f
        2 -> 1.10f
        3 -> 1.21f
        else -> 1.32f
    }

    fun waveDamageScale(waveNum: Int): Float = when (waveNum.coerceIn(1, WAVES_PER_STAGE)) {
        1 -> 1.00f
        2 -> 1.07f
        3 -> 1.15f
        else -> 1.24f
    }

    fun waveSpeedScale(waveNum: Int): Float = when (waveNum.coerceIn(1, WAVES_PER_STAGE)) {
        1 -> 1.00f
        2 -> 1.04f
        3 -> 1.08f
        else -> 1.12f
    }

    fun waveCooldownScale(waveNum: Int): Float = when (waveNum.coerceIn(1, WAVES_PER_STAGE)) {
        1 -> 1.08f
        2 -> 1.00f
        3 -> 0.93f
        else -> 0.86f
    }

    /**
     * Stage- and wave-dependent active enemy cap:
     * - Early stages: 8..12 active enemies
     * - Middle stages: ~14..22 active enemies
     * - Advanced stages: up to ~30 active enemies (hard-capped at 38)
     */
    fun maxActiveForWave(stage: StageSpec, waveNum: Int, bossActiveNow: Boolean = false): Int {
        val w = waveNum.coerceIn(1, WAVES_PER_STAGE)
        val idx = stage.globalIndex
        val waveBonus = when {
            idx < 15 -> when (w) {
                1 -> 0
                2 -> 1
                3 -> 2
                else -> 4
            }
            idx < 45 -> when (w) {
                1 -> 0
                2 -> 2
                3 -> 4
                else -> 6
            }
            idx < 90 -> when (w) {
                1 -> 0
                2 -> 2
                3 -> 4
                else -> 5
            }
            else -> when (w) {
                1 -> 1
                2 -> 3
                3 -> 6
                else -> 10
            }
        }
        val bossHeadroom = if (bossActiveNow && idx < 15) 2 else 0
        return (stage.maxActiveEnemies + waveBonus - bossHeadroom)
            .coerceIn(6, MAX_ACTIVE_ENEMIES_HARD_CAP)
    }

    fun spawnIntervalForWave(
        stage: StageSpec,
        waveNum: Int,
        difficulty: Difficulty,
        jitterMultiplier: Float = 1f
    ): Float {
        val paceFactor = when (waveNum.coerceIn(1, WAVES_PER_STAGE)) {
            1 -> 1.08f
            2 -> 0.94f
            3 -> 0.82f
            else -> 0.72f
        }
        val base = stage.spawnInterval * paceFactor / difficulty.spawnRateScale
        return (base * jitterMultiplier).coerceAtLeast(0.48f)
    }

    fun squadDropRule(stage: StageSpec, waveNum: Int): SquadDropRule {
        val idx = stage.globalIndex
        val w = waveNum.coerceIn(1, WAVES_PER_STAGE)
        return when {
            idx <= 1 -> if (w <= 2) SquadDropRule(0f, 1) else SquadDropRule(0.16f, 2)
            idx <= 4 -> if (w == 1) SquadDropRule(0.08f, 2) else SquadDropRule(0.16f + (w - 2) * 0.04f, 2)
            idx < 15 -> SquadDropRule(0.16f + (w - 1) * 0.045f, 2)
            idx < 60 -> SquadDropRule(
                chance = 0.22f + (w - 1) * 0.05f,
                maxGroupSize = if (w <= 2) 2 else 3
            )
            else -> SquadDropRule(
                chance = 0.28f + (w - 1) * 0.06f,
                maxGroupSize = if (w <= 2) 3 else 4
            )
        }
    }

    fun bossHpMultiplier(stage: StageSpec): Float =
        (0.90f + stage.chapterIndex * 0.052f).coerceIn(0.90f, 1.45f)

    fun bossDamageMultiplier(stage: StageSpec): Float =
        (0.88f + stage.chapterIndex * 0.026f).coerceIn(0.88f, 1.18f)

    fun bossCooldownMultiplier(stage: StageSpec): Float =
        (1.12f - stage.chapterIndex * 0.030f).coerceIn(0.82f, 1.12f)

    fun bossMortarChance(stage: StageSpec, bossLevel: Int): Float = when (bossLevel) {
        2 -> (0.35f + stage.chapterIndex * 0.025f).coerceIn(0.35f, 0.62f)
        3 -> (0.48f + stage.chapterIndex * 0.030f).coerceIn(0.48f, 0.78f)
        else -> 0f
    }

    /**
     * Checks whether a non-boss [kind] is permitted on [stage] and [waveNum].
     * Enforces both stage unlock thresholds and [StageSpec.allowHeavy] / [StageSpec.allowMortar].
     */
    fun isEnemyAllowed(stage: StageSpec, waveNum: Int, kind: EnemyKind): Boolean {
        if (kind.isBoss) return false
        if (kind == EnemyKind.HEAVY && !stage.allowHeavy) return false
        if (kind == EnemyKind.MORTAR && !stage.allowMortar) return false

        val unlockIdx = unlockGlobalIndex(kind)
        if (stage.globalIndex < unlockIdx) return false

        val w = waveNum.coerceIn(1, WAVES_PER_STAGE)
        // Debut pacing: newly unlocked specialist units avoid Wave 1 on their debut stage
        if (stage.globalIndex == unlockIdx && unlockIdx > 0 && w == 1) {
            return false
        }
        return true
    }

    fun allowedEnemyKinds(stage: StageSpec, waveNum: Int): List<EnemyKind> =
        NON_BOSS_KINDS.filter { isEnemyAllowed(stage, waveNum, it) }

    /**
     * Computes chapter-, stage-, and wave-dependent enemy spawn weights strictly filtered
     * by unlock gates and CampaignData restrictions.
     */
    fun enemyWeightsFor(stage: StageSpec, waveNum: Int): List<Pair<EnemyKind, Int>> {
        val w = waveNum.coerceIn(1, WAVES_PER_STAGE)
        val idx = stage.globalIndex
        val ch = stage.chapterIndex

        val weights = ArrayList<Pair<EnemyKind, Int>>(NON_BOSS_KINDS.size)
        for (kind in NON_BOSS_KINDS) {
            if (!isEnemyAllowed(stage, w, kind)) continue
            val weight = computeKindWeight(kind, idx, ch, w, stage.flankerWeight)
            if (weight > 0) {
                weights += kind to weight
            }
        }
        return if (weights.isNotEmpty()) weights else listOf(EnemyKind.RIFLEMAN to 1)
    }

    private fun computeKindWeight(
        kind: EnemyKind,
        globalIdx: Int,
        chapterIdx: Int,
        waveNum: Int,
        flankerWeight: Float
    ): Int {
        val ch = chapterIdx.coerceAtLeast(0)
        return when (kind) {
            EnemyKind.RIFLEMAN -> when {
                globalIdx == 0 -> when (waveNum) {
                    1 -> 88
                    2 -> 82
                    3 -> 78
                    else -> 74
                }
                globalIdx <= 2 -> when (waveNum) {
                    1 -> 78
                    2 -> 70
                    3 -> 64
                    else -> 58
                }
                else -> (46 - ch * 2 - (waveNum - 1) * 5).coerceAtLeast(16)
            }

            EnemyKind.FLANKER -> {
                val flankerScale = (flankerWeight / 0.20f).coerceIn(0.8f, 1.8f)
                val base = when {
                    globalIdx == 0 -> when (waveNum) {
                        1 -> 12
                        2 -> 18
                        3 -> 22
                        else -> 26
                    }
                    globalIdx <= 2 -> when (waveNum) {
                        1 -> 18
                        2 -> 24
                        3 -> 28
                        else -> 32
                    }
                    else -> 14 + waveNum * 2
                }
                (base * (if (globalIdx <= 2) 1f else flankerScale)).roundToInt().coerceAtLeast(6)
            }

            EnemyKind.PYRO -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 12) / 12f)
                val chBonus = if (ch == 6) 4 else 0 // Cinder Valley
                ((6 + waveNum * 2 + chBonus) * (0.65f + 0.55f * maturity)).roundToInt().coerceAtLeast(4)
            }

            EnemyKind.BOMBER -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 14) / 14f)
                val chBonus = if (ch == 4) 4 else 0 // Scorpion Trench
                ((5 + waveNum * 2 + chBonus) * (0.55f + 0.65f * maturity)).roundToInt().coerceAtLeast(3)
            }

            EnemyKind.DRONE -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 14) / 14f)
                val chBonus = if (ch == 5 || ch == 7) 4 else 0 // Mirage Relay / Blackstone Pass
                ((5 + waveNum * 2 + chBonus) * (0.60f + 0.65f * maturity)).roundToInt().coerceAtLeast(3)
            }

            EnemyKind.HEAVY -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 16) / 16f)
                val chBonus = if (ch == 3 || ch == 9) 5 else 0 // Iron Depot / Apex Citadel
                val waveFactor = if (waveNum == 1) 0.55f else 0.85f + (waveNum - 2) * 0.2f
                ((6 + chBonus + ch / 2) * (0.55f + 0.70f * maturity) * waveFactor).roundToInt().coerceAtLeast(3)
            }

            EnemyKind.SNIPER -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 16) / 16f)
                val chBonus = if (ch == 5 || ch == 7) 4 else 0
                val waveFactor = if (waveNum == 1) 0.50f else 0.85f + (waveNum - 2) * 0.22f
                ((5 + chBonus + ch / 2) * (0.55f + 0.65f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.MORTAR -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 18) / 18f)
                val chBonus = if (ch == 2 || ch == 6) 4 else 0 // Salt Flat / Cinder Valley
                val waveFactor = if (waveNum == 1) 0.45f else 0.80f + (waveNum - 2) * 0.25f
                ((5 + chBonus + ch / 2) * (0.50f + 0.65f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.ROCKETEER -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 20) / 20f)
                val chBonus = if (ch >= 8) 3 else 0
                val waveFactor = if (waveNum <= 2) 0.55f else 0.90f + (waveNum - 3) * 0.35f
                ((4 + chBonus + ch / 2) * (0.50f + 0.70f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.SHIELD_CAPTAIN -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 24) / 24f)
                val chBonus = if (ch >= 8) 4 else 0
                val waveFactor = when (waveNum) {
                    1 -> 0.35f
                    2 -> 0.65f
                    3 -> 1.00f
                    else -> 1.35f
                }
                ((4 + chBonus + ch / 2) * (0.50f + 0.80f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.ORB -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 14) / 14f)
                val waveFactor = if (waveNum == 1) 0.55f else 0.90f + (waveNum - 2) * 0.14f
                ((6 + waveNum + ch / 3) * (0.55f + 0.55f * maturity) * waveFactor).roundToInt().coerceAtLeast(3)
            }

            EnemyKind.PULSE -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 14) / 14f)
                val chBonus = if (ch == 5 || ch == 6) 3 else 0
                val waveFactor = if (waveNum == 1) 0.50f else 0.85f + (waveNum - 2) * 0.18f
                ((5 + chBonus + ch / 3) * (0.50f + 0.65f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.SPARK -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 16) / 16f)
                val chBonus = if (ch == 3 || ch == 6) 3 else 0
                val waveFactor = if (waveNum == 1) 0.50f else 0.85f + (waveNum - 2) * 0.18f
                ((5 + chBonus + ch / 3) * (0.50f + 0.65f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.BOUNCE -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 16) / 16f)
                val chBonus = if (ch == 4 || ch == 7) 3 else 0
                val waveFactor = if (waveNum == 1) 0.50f else 0.85f + (waveNum - 2) * 0.18f
                ((5 + chBonus + ch / 3) * (0.50f + 0.65f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.GLYPH -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 18) / 18f)
                val chBonus = if (ch == 6 || ch == 8) 3 else 0
                val waveFactor = if (waveNum == 1) 0.45f else 0.82f + (waveNum - 2) * 0.20f
                ((4 + chBonus + ch / 3) * (0.50f + 0.70f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.ARC -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 18) / 18f)
                val chBonus = if (ch == 5 || ch == 8) 3 else 0
                val waveFactor = if (waveNum == 1) 0.50f else 0.88f + (waveNum - 2) * 0.20f
                ((5 + chBonus + ch / 3) * (0.50f + 0.68f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.MIST -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 20) / 20f)
                val chBonus = if (ch == 5 || ch == 9) 3 else 0
                val waveFactor = if (waveNum == 1) 0.45f else 0.80f + (waveNum - 2) * 0.20f
                ((4 + chBonus + ch / 3) * (0.50f + 0.68f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.SPLIT -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 20) / 20f)
                val chBonus = if (ch == 7 || ch == 9) 3 else 0
                val waveFactor = if (waveNum == 1) 0.45f else 0.85f + (waveNum - 2) * 0.22f
                ((4 + chBonus + ch / 3) * (0.50f + 0.72f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.WISP -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 22) / 22f)
                val chBonus = if (ch >= 8) 3 else 0
                val waveFactor = if (waveNum <= 2) 0.58f else 0.90f + (waveNum - 3) * 0.28f
                ((4 + chBonus + ch / 3) * (0.50f + 0.72f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.NOVA -> {
                val maturity = ((globalIdx - unlockGlobalIndex(kind)).coerceIn(0, 24) / 24f)
                val chBonus = if (ch >= 8) 3 else 0
                val waveFactor = when (waveNum) {
                    1 -> 0.30f
                    2 -> 0.58f
                    3 -> 0.90f
                    else -> 1.25f
                }
                ((3 + chBonus + ch / 4) * (0.48f + 0.78f * maturity) * waveFactor).roundToInt().coerceAtLeast(2)
            }

            EnemyKind.BOSS_L1, EnemyKind.BOSS_L2, EnemyKind.BOSS_L3 -> 0
        }
    }

    fun pickEnemyKind(stage: StageSpec, waveNum: Int, rng: Random): EnemyKind {
        val weights = enemyWeightsFor(stage, waveNum)
        val total = weights.sumOf { it.second }
        if (total <= 0) return EnemyKind.RIFLEMAN
        var pick = rng.nextInt(total)
        for ((kind, w) in weights) {
            pick -= w
            if (pick < 0) return kind
        }
        return weights.first().first
    }
}
