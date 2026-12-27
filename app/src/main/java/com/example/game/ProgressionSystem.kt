package com.example.game

import androidx.compose.runtime.Immutable
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Snapshot of a player's permanent progression state derived deterministically
 * from their lifetime XP across the 10-chapter / 150-stage campaign.
 */
@Immutable
data class ProgressionState(
    val level: Int,
    val currentXp: Int,
    val totalLifetimeXp: Long,
    val xpForNextLevel: Int,
    val totalLevelsGained: Int
) {
    val isMaxLevel: Boolean get() = level >= ProgressionSystem.MAX_PLAYER_LEVEL

    val progressFraction: Float
        get() = if (isMaxLevel || xpForNextLevel <= 0) {
            1f
        } else {
            (currentXp.toFloat() / xpForNextLevel.toFloat()).coerceIn(0f, 1f)
        }

    val progressPercent: Int get() = (progressFraction * 100f).roundToInt().coerceIn(0, 100)
}

/**
 * Stat bonuses granted directly by Player Level (levels 1..MAX_PLAYER_LEVEL).
 */
@Immutable
data class PlayerLevelBonuses(
    val maxHpBonus: Float,
    val maxArmorBonus: Float,
    val weaponDamageBonusPct: Float,
    val critChanceBonusPct: Float,
    val critDamageBonusPct: Float,
    val hpRegenBonusPerSec: Float
)

/**
 * One-time chapter mastery reward claimable when all 15 stages of a chapter are cleared.
 */
@Immutable
data class ChapterMilestoneReward(
    val chapterIndex: Int,
    val gems: Int,
    val credits: Int,
    val xp: Int
)

/**
 * Result of applying an XP award to a player's lifetime XP total.
 */
data class XpGainOutcome(
    val state: ProgressionState,
    val xpAwarded: Int,
    val levelsGained: Int,
    val leveledUp: Boolean
)

/**
 * Result of evaluating whether a player can upgrade a specific equipment item.
 */
@Immutable
data class GearUpgradeQuote(
    val currentLevel: Int,
    val nextLevel: Int,
    val maxLevelForRarity: Int,
    val allowedLevelForPlayer: Int,
    val creditCost: Int,
    val gemCost: Int,
    val eligible: Boolean,
    val blockReason: String? = null
)

/**
 * Single authoritative system governing RHD Player Level, XP, Gems economy,
 * chapter milestone bonuses, replay scaling, and level-aware equipment limits.
 *
 * Designed specifically around the 10-chapter × 15-stage campaign (150 stages).
 */
object ProgressionSystem {
    const val MIN_PLAYER_LEVEL = 1
    const val MAX_PLAYER_LEVEL = 60

    const val STARTING_CREDITS = 150
    const val STARTING_GEMS = 40
    const val MAX_CREDITS = 500_000
    const val MAX_GEMS = 100_000
    const val MAX_LIFETIME_XP = 5_000_000L
    const val MAX_REWARD_XP_DELTA = 12_000
    const val MAX_REWARD_GEMS_DELTA = 250

    /** Optional targeted set supply crate cost in Gems (never mandatory to win). */
    const val SET_SUPPLY_CRATE_GEM_COST = 30
    /** Optional targeted set supply crate cost in Gems for a guaranteed Uncommon piece. */
    const val SET_UNCOMMON_CRATE_GEM_COST = 65

    /** Replay XP and Gem scaling to discourage repetitive low-stage farming. */
    const val REPLAY_XP_MULTIPLIER = 0.45f
    const val REPLAY_CREDIT_MULTIPLIER = 0.70f

    private val levelThresholds: LongArray = buildLevelThresholds()

    private fun buildLevelThresholds(): LongArray {
        val arr = LongArray(MAX_PLAYER_LEVEL + 1)
        arr[0] = 0L
        arr[1] = 0L
        var cumulative = 0L
        for (lvl in 1 until MAX_PLAYER_LEVEL) {
            cumulative += xpRequiredForNextLevel(lvl).toLong()
            arr[lvl + 1] = cumulative
        }
        return arr
    }

    /**
     * Smooth quadratic XP curve calibrated across 150 campaign stages:
     * - Lv 1 -> 2: 120 XP (reachable in Stage 1)
     * - Lv 10 -> 11: ~875 XP
     * - Lv 30 -> 31: ~4,406 XP
     * - Lv 59 -> 60: ~14,449 XP
     */
    fun xpRequiredForNextLevel(level: Int): Int {
        val clamped = level.coerceIn(MIN_PLAYER_LEVEL, MAX_PLAYER_LEVEL)
        if (clamped >= MAX_PLAYER_LEVEL) return 0
        val step = (clamped - 1)
        return 120 + step * 55 + (step * step * 3.2f).roundToInt()
    }

    /** Cumulative lifetime XP required to reach [level]. */
    fun totalXpForLevel(level: Int): Long {
        val clamped = level.coerceIn(MIN_PLAYER_LEVEL, MAX_PLAYER_LEVEL)
        return levelThresholds[clamped]
    }

    fun maxCumulativeXp(): Long = levelThresholds[MAX_PLAYER_LEVEL]

    /**
     * Derives the exact [ProgressionState] from a non-negative lifetime XP total.
     */
    fun stateFromLifetimeXp(rawTotalXp: Long, previousTotalLevelsGained: Int = 0): ProgressionState {
        val safeTotal = rawTotalXp.coerceIn(0L, MAX_LIFETIME_XP)
        var lvl = MIN_PLAYER_LEVEL
        while (lvl < MAX_PLAYER_LEVEL && safeTotal >= levelThresholds[lvl + 1]) {
            lvl++
        }
        val floorXp = levelThresholds[lvl]
        val currentXp = if (lvl >= MAX_PLAYER_LEVEL) {
            0
        } else {
            (safeTotal - floorXp).toInt().coerceAtLeast(0)
        }
        val needed = if (lvl >= MAX_PLAYER_LEVEL) 0 else xpRequiredForNextLevel(lvl)
        val computedGained = (lvl - MIN_PLAYER_LEVEL).coerceAtLeast(0)
        return ProgressionState(
            level = lvl,
            currentXp = currentXp,
            totalLifetimeXp = safeTotal,
            xpForNextLevel = needed,
            totalLevelsGained = maxOf(previousTotalLevelsGained, computedGained)
        )
    }

    /**
     * Applies a non-negative XP award, resolving single or multiple level-ups cleanly.
     */
    fun applyXpGain(
        currentTotalLifetimeXp: Long,
        rawXpDelta: Int,
        previousTotalLevelsGained: Int = 0
    ): XpGainOutcome {
        val before = stateFromLifetimeXp(currentTotalLifetimeXp, previousTotalLevelsGained)
        val safeDelta = rawXpDelta.coerceIn(0, MAX_REWARD_XP_DELTA)
        val afterTotal = (before.totalLifetimeXp + safeDelta).coerceIn(0L, MAX_LIFETIME_XP)
        val after = stateFromLifetimeXp(
            rawTotalXp = afterTotal,
            previousTotalLevelsGained = before.totalLevelsGained
        )
        val gained = (after.level - before.level).coerceAtLeast(0)
        return XpGainOutcome(
            state = after.copy(totalLevelsGained = maxOf(before.totalLevelsGained + gained, after.level - 1)),
            xpAwarded = safeDelta,
            levelsGained = gained,
            leveledUp = gained > 0
        )
    }

    /** Meaningful combat benefits granted by the operator's permanent Player Level. */
    fun levelBonuses(playerLevel: Int): PlayerLevelBonuses {
        val bonusLevels = (playerLevel.coerceIn(MIN_PLAYER_LEVEL, MAX_PLAYER_LEVEL) - 1)
        return PlayerLevelBonuses(
            maxHpBonus = bonusLevels * 3.5f,
            maxArmorBonus = bonusLevels * 2.0f,
            weaponDamageBonusPct = bonusLevels * 1.1f,
            critChanceBonusPct = bonusLevels * 0.15f,
            critDamageBonusPct = bonusLevels * 0.5f,
            hpRegenBonusPerSec = bonusLevels * 0.04f
        )
    }

    /** Target player level curve across chapters (Ch1=6, Ch5=30, Ch10=60). */
    fun recommendedLevelForChapter(chapterIndex: Int): Int =
        ((chapterIndex.coerceIn(0, CampaignData.CHAPTER_COUNT - 1) + 1) * 6)
            .coerceIn(MIN_PLAYER_LEVEL, MAX_PLAYER_LEVEL)

    /**
     * Enemy kill XP scaled by enemy threat, chapter progression, difficulty, and replay status.
     */
    fun enemyXpReward(
        kind: EnemyKind,
        stage: StageSpec,
        difficulty: Difficulty,
        isFirstClearRun: Boolean = true
    ): Int {
        val base = when (kind) {
            EnemyKind.RIFLEMAN -> 8
            EnemyKind.FLANKER -> 10
            EnemyKind.BOMBER -> 12
            EnemyKind.PYRO -> 14
            EnemyKind.MORTAR -> 15
            EnemyKind.DRONE -> 16
            EnemyKind.SNIPER -> 17
            EnemyKind.HEAVY -> 18
            EnemyKind.ROCKETEER -> 20
            EnemyKind.SHIELD_CAPTAIN -> 24
            EnemyKind.ORB -> 14
            EnemyKind.PULSE -> 16
            EnemyKind.SPARK -> 17
            EnemyKind.BOUNCE -> 18
            EnemyKind.GLYPH -> 19
            EnemyKind.ARC -> 20
            EnemyKind.MIST -> 20
            EnemyKind.SPLIT -> 21
            EnemyKind.WISP -> 22
            EnemyKind.NOVA -> 28
            EnemyKind.BOSS_L1 -> 140
            EnemyKind.BOSS_L2 -> 240
            EnemyKind.BOSS_L3 -> 420
        }
        val chapterScale = 1f + stage.chapterIndex * 0.16f
        val replayScale = if (isFirstClearRun) 1f else REPLAY_XP_MULTIPLIER
        return (base * chapterScale * difficulty.scoreMultiplier * replayScale)
            .roundToInt()
            .coerceAtLeast(1)
    }

    /**
     * Stage completion XP award scaled by chapter, stage, boss presence, difficulty, and replay decay.
     */
    fun stageClearXpReward(
        stage: StageSpec,
        difficulty: Difficulty,
        isFirstClear: Boolean
    ): Int {
        val base = 110 + stage.chapterIndex * 55 + stage.stageNumber * 14 + stage.bossLevel * 120
        val replayScale = if (isFirstClear) 1f else REPLAY_XP_MULTIPLIER
        return (base * difficulty.scoreMultiplier * replayScale)
            .roundToInt()
            .coerceAtLeast(10)
    }

    /** In-combat Gem bonus when defeating a boss. */
    fun bossGemReward(kind: EnemyKind): Int = when (kind) {
        EnemyKind.BOSS_L1 -> 2
        EnemyKind.BOSS_L2 -> 4
        EnemyKind.BOSS_L3 -> 7
        else -> 0
    }

    /** Stage clear Gem award (generous on first clear, modest on replay to curb farming). */
    fun stageClearGemReward(
        stage: StageSpec,
        difficulty: Difficulty,
        isFirstClear: Boolean
    ): Int {
        if (!isFirstClear) {
            return if (stage.isBossStage) 2 else 1
        }
        val diffBonus = when (difficulty) {
            Difficulty.RECRUIT -> 0
            Difficulty.VETERAN -> 1
            Difficulty.ELITE -> 2
        }
        return (3 + stage.chapterIndex + stage.bossLevel * 4 + diffBonus).coerceAtLeast(1)
    }

    /** Chapter mastery reward earned once per chapter upon clearing all 15 stages. */
    fun chapterMilestoneReward(chapterIndex: Int): ChapterMilestoneReward {
        val c = chapterIndex.coerceIn(0, CampaignData.CHAPTER_COUNT - 1)
        return ChapterMilestoneReward(
            chapterIndex = c,
            gems = 25 + c * 10,
            credits = 300 + c * 150,
            xp = 250 + c * 120
        )
    }

    fun isChapterCompleted(chapterIndex: Int, stageStars: Map<Int, Int>): Boolean {
        if (chapterIndex !in 0 until CampaignData.CHAPTER_COUNT) return false
        val chapter = CampaignData.getChapter(chapterIndex)
        if (chapter.stages.isEmpty()) return false
        val combatStages = chapter.stages.filter { !it.isEmptySandboxMap }
        if (combatStages.isEmpty()) return false
        return combatStages.all { (stageStars[it.globalIndex] ?: 0) >= 1 }
    }

    fun unclaimedCompletedChapters(
        stageStars: Map<Int, Int>,
        claimedMilestones: Set<Int>
    ): List<ChapterMilestoneReward> = (0 until CampaignData.CHAPTER_COUNT)
        .filter { it !in claimedMilestones && isChapterCompleted(it, stageStars) }
        .map { chapterMilestoneReward(it) }

    /**
     * Highest equipment level allowed for a given player level & item rarity.
     * Ensures items never outpace player progression excessively while leaving generous headroom.
     */
    fun allowedEquipmentLevel(playerLevel: Int, rarity: GearRarity): Int {
        val safePlayer = playerLevel.coerceIn(MIN_PLAYER_LEVEL, MAX_PLAYER_LEVEL)
        val playerAllowance = (safePlayer + 4).coerceAtLeast(5)
        return min(rarity.maxItemLevel, playerAllowance)
    }

    /**
     * Authoritative cost & eligibility quote for upgrading a single [GearItemInstance] by +1 level.
     */
    fun quoteGearUpgrade(
        item: GearItemInstance,
        playerLevel: Int,
        credits: Int,
        gems: Int
    ): GearUpgradeQuote {
        val maxForRarity = item.rarity.maxItemLevel
        val allowed = allowedEquipmentLevel(playerLevel, item.rarity)
        val creditCost = GearCatalog.upgradeCreditCost(item.rarity, item.level)
        val gemCost = GearCatalog.upgradeGemCost(item.rarity, item.level)

        return when {
            item.level >= maxForRarity -> GearUpgradeQuote(
                currentLevel = item.level,
                nextLevel = item.level,
                maxLevelForRarity = maxForRarity,
                allowedLevelForPlayer = allowed,
                creditCost = 0,
                gemCost = 0,
                eligible = false,
                blockReason = "MAX LEVEL FOR ${item.rarity.label}"
            )
            item.level >= allowed -> GearUpgradeQuote(
                currentLevel = item.level,
                nextLevel = item.level + 1,
                maxLevelForRarity = maxForRarity,
                allowedLevelForPlayer = allowed,
                creditCost = creditCost,
                gemCost = gemCost,
                eligible = false,
                blockReason = "REACH LV.${(item.level - 3).coerceAtLeast(1)} TO UPGRADE"
            )
            credits < creditCost -> GearUpgradeQuote(
                currentLevel = item.level,
                nextLevel = item.level + 1,
                maxLevelForRarity = maxForRarity,
                allowedLevelForPlayer = allowed,
                creditCost = creditCost,
                gemCost = gemCost,
                eligible = false,
                blockReason = "NEED ${creditCost - credits} MORE CR"
            )
            gems < gemCost -> GearUpgradeQuote(
                currentLevel = item.level,
                nextLevel = item.level + 1,
                maxLevelForRarity = maxForRarity,
                allowedLevelForPlayer = allowed,
                creditCost = creditCost,
                gemCost = gemCost,
                eligible = false,
                blockReason = "NEED ${gemCost - gems} MORE GEMS"
            )
            else -> GearUpgradeQuote(
                currentLevel = item.level,
                nextLevel = item.level + 1,
                maxLevelForRarity = maxForRarity,
                allowedLevelForPlayer = allowed,
                creditCost = creditCost,
                gemCost = gemCost,
                eligible = true,
                blockReason = null
            )
        }
    }

    /**
     * Picks a balanced Equipment Set for drops inside a specific chapter so players
     * naturally assemble full sets as they advance through the campaign.
     */
    fun favoredSetForChapter(chapterIndex: Int): GearSetId = when (chapterIndex) {
        0, 1 -> GearSetId.VANGUARD
        2, 3 -> GearSetId.AEGIS
        4, 5 -> GearSetId.PHANTOM
        else -> GearSetId.SENTINEL
    }

    /**
     * Fair level-transfer rule on 3-to-1 rarity combine:
     * preserves the highest invested level among the 3 inputs, plus +1 bonus level
     * for every 4 excess levels contributed by the other 2 items (clamped to target max).
     */
    fun computeCombinedLevel(inputLevels: List<Int>, targetRarity: GearRarity): Int {
        if (inputLevels.isEmpty()) return 1
        val sorted = inputLevels.map { it.coerceAtLeast(1) }.sortedDescending()
        val highest = sorted.first()
        val excessFromMaterials = sorted.drop(1).sumOf { (it - 1).coerceAtLeast(0) }
        val transferBonus = floor(excessFromMaterials / 4.0).toInt()
        return (highest + transferBonus).coerceIn(1, targetRarity.maxItemLevel)
    }
}
