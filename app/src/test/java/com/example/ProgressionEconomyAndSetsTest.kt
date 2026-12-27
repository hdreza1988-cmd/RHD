package com.example

import com.example.game.ArmoryState
import com.example.game.CampaignData
import com.example.game.CombatPowerCalculator
import com.example.game.Difficulty
import com.example.game.EnemyKind
import com.example.game.EquipmentSetCatalog
import com.example.game.GameEngine
import com.example.game.GearCatalog
import com.example.game.GearItemInstance
import com.example.game.GearRarity
import com.example.game.GearSetId
import com.example.game.GearSlot
import com.example.game.MusicCatalog
import com.example.game.MusicPlaybackMode
import com.example.game.MusicSettings
import com.example.game.MusicTrackId
import com.example.game.ProgressionSystem
import com.example.game.UserPlayerProfile
import com.example.game.WeaponType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

class ProgressionEconomyAndSetsTest {

    @Test
    fun `xp curve scales smoothly, resolves multi-level gains, and clamps at max level 60`() {
        val lvl1 = ProgressionSystem.stateFromLifetimeXp(0L)
        assertEquals(1, lvl1.level)
        assertEquals(0, lvl1.currentXp)
        assertEquals(120, lvl1.xpForNextLevel)
        assertFalse(lvl1.isMaxLevel)

        // Strictly increasing per-level requirement across Lv 1..59
        for (lvl in 1 until ProgressionSystem.MAX_PLAYER_LEVEL - 1) {
            assertTrue(
                "XP needed should grow strictly from Lv.$lvl to Lv.${lvl + 1}",
                ProgressionSystem.xpRequiredForNextLevel(lvl + 1) > ProgressionSystem.xpRequiredForNextLevel(lvl)
            )
        }

        // Single level-up crossing exact threshold
        val single = ProgressionSystem.applyXpGain(currentTotalLifetimeXp = 0L, rawXpDelta = 120)
        assertEquals(2, single.state.level)
        assertEquals(1, single.levelsGained)
        assertTrue(single.leveledUp)
        assertEquals(0, single.state.currentXp)

        // Multi-level jump from Lv 1 with large XP award
        val multiXp = ProgressionSystem.totalXpForLevel(5).toInt() + 25
        val multi = ProgressionSystem.applyXpGain(currentTotalLifetimeXp = 0L, rawXpDelta = multiXp)
        assertEquals(5, multi.state.level)
        assertEquals(4, multi.levelsGained)
        assertEquals(25, multi.state.currentXp)
        assertEquals(4, multi.state.totalLevelsGained)

        // Clamping at MAX_PLAYER_LEVEL = 60
        val nearMax = ProgressionSystem.maxCumulativeXp() - 10L
        val capped = ProgressionSystem.applyXpGain(currentTotalLifetimeXp = nearMax, rawXpDelta = 5_000)
        assertEquals(ProgressionSystem.MAX_PLAYER_LEVEL, capped.state.level)
        assertTrue(capped.state.isMaxLevel)
        assertEquals(0, capped.state.currentXp)
        assertEquals(0, capped.state.xpForNextLevel)
        assertEquals(1f, capped.state.progressFraction, 0.0001f)
    }

    @Test
    fun `replay decay scales XP and gems below first clear rewards and chapter milestones detect cleanly`() {
        val stage0 = CampaignData.getStage(0)
        val firstClearStageXp = ProgressionSystem.stageClearXpReward(stage0, Difficulty.VETERAN, isFirstClear = true)
        val replayStageXp = ProgressionSystem.stageClearXpReward(stage0, Difficulty.VETERAN, isFirstClear = false)
        assertTrue(replayStageXp < firstClearStageXp)
        assertTrue(
            "Expected replay XP ($replayStageXp) to match ${(firstClearStageXp * ProgressionSystem.REPLAY_XP_MULTIPLIER).roundToInt()} within rounding tolerance",
            abs(replayStageXp - (firstClearStageXp * ProgressionSystem.REPLAY_XP_MULTIPLIER).roundToInt()) <= 1
        )

        val firstEnemyXp = ProgressionSystem.enemyXpReward(EnemyKind.RIFLEMAN, stage0, Difficulty.RECRUIT, true)
        val replayEnemyXp = ProgressionSystem.enemyXpReward(EnemyKind.RIFLEMAN, stage0, Difficulty.RECRUIT, false)
        assertTrue(replayEnemyXp < firstEnemyXp)

        val firstClearGems = ProgressionSystem.stageClearGemReward(stage0, Difficulty.VETERAN, isFirstClear = true)
        val replayGems = ProgressionSystem.stageClearGemReward(stage0, Difficulty.VETERAN, isFirstClear = false)
        assertTrue(replayGems < firstClearGems)
        assertEquals(1, replayGems)

        // Empty sandbox stage alone must not falsely complete a chapter milestone
        val ch0 = CampaignData.getChapter(0)
        val sandboxOnlyStars = ch0.stages.associate { it.globalIndex to 2 }
        assertFalse(ProgressionSystem.isChapterCompleted(0, sandboxOnlyStars))
        assertTrue(ProgressionSystem.unclaimedCompletedChapters(sandboxOnlyStars, emptySet()).isEmpty())

        // Once a combat stage is added to the chapter, clearing it triggers chapter mastery rewards
        val combatStage = CampaignData.appendStage(chapterIndex = 0) { chIdx, stNum, _ ->
            CampaignData.createSequentialStage(
                chapterIndex = chIdx,
                stageNumber = stNum,
                mapTheme = com.example.game.StageMapTheme.DESERT_MILITARY,
                isEmptySandboxMap = false
            )
        }
        try {
            val fullStars = mapOf(combatStage.globalIndex to 2)
            assertTrue(ProgressionSystem.isChapterCompleted(0, fullStars))
            val unclaimed = ProgressionSystem.unclaimedCompletedChapters(fullStars, emptySet())
            assertEquals(1, unclaimed.size)
            assertEquals(0, unclaimed.first().chapterIndex)
            assertTrue(unclaimed.first().gems > 0)
            assertTrue(unclaimed.first().credits > 0)
            assertTrue(unclaimed.first().xp > 0)

            // Claimed chapter no longer shows up (anti-duplicate)
            assertTrue(ProgressionSystem.unclaimedCompletedChapters(fullStars, setOf(0)).isEmpty())
        } finally {
            CampaignData.resetToDefaultSandbox()
        }
    }

    @Test
    fun `economy defaults, upgrade quotes, player level gates, and set crate costs match rules`() {
        val fresh = ArmoryState()
        assertEquals(ProgressionSystem.STARTING_CREDITS, fresh.credits)
        assertEquals(ProgressionSystem.STARTING_GEMS, fresh.gems)
        assertEquals(150, fresh.credits)
        assertEquals(40, fresh.gems)
        assertEquals(30, ProgressionSystem.SET_SUPPLY_CRATE_GEM_COST)
        assertEquals(65, ProgressionSystem.SET_UNCOMMON_CRATE_GEM_COST)

        // Eligible upgrade
        val commonItem = GearItemInstance("g1", GearSlot.RING, GearRarity.COMMON, level = 1, setId = GearSetId.VANGUARD)
        val okQuote = ProgressionSystem.quoteGearUpgrade(commonItem, playerLevel = 1, credits = 500, gems = 40)
        assertTrue(okQuote.eligible)
        assertEquals(2, okQuote.nextLevel)
        assertEquals(0, okQuote.gemCost)
        assertNull(okQuote.blockReason)

        // Blocked by player-level allowance (Lv.1 allows up to equipment Lv.5)
        val highLvlItem = GearItemInstance("g2", GearSlot.RING, GearRarity.COMMON, level = 5, setId = GearSetId.VANGUARD)
        val lvlGate = ProgressionSystem.quoteGearUpgrade(highLvlItem, playerLevel = 1, credits = 5_000, gems = 500)
        assertFalse(lvlGate.eligible)
        assertNotNull(lvlGate.blockReason)

        // Blocked by credit shortfall
        val noCredits = ProgressionSystem.quoteGearUpgrade(commonItem, playerLevel = 10, credits = 10, gems = 100)
        assertFalse(noCredits.eligible)
        assertTrue(noCredits.blockReason!!.contains("CR"))

        // Blocked by gem shortfall on Mythic
        val mythicLvl1 = GearItemInstance("g3", GearSlot.CHEST, GearRarity.MYTHIC, level = 1, setId = GearSetId.AEGIS)
        val noGems = ProgressionSystem.quoteGearUpgrade(mythicLvl1, playerLevel = 60, credits = 50_000, gems = 0)
        assertFalse(noGems.eligible)
        assertTrue(noGems.blockReason!!.contains("GEMS"))

        // Blocked at rarity max level
        val mythicMax = mythicLvl1.copy(level = GearRarity.MYTHIC.maxItemLevel)
        val maxQuote = ProgressionSystem.quoteGearUpgrade(mythicMax, playerLevel = 60, credits = 50_000, gems = 500)
        assertFalse(maxQuote.eligible)
        assertTrue(maxQuote.blockReason!!.contains("MAX LEVEL"))
    }

    @Test
    fun `equipment level scaling and 3-to-1 instance combine transfer level, inherit majority set, and auto-equip`() {
        // +6.5% scaling per level above 1
        assertEquals(1.0f, GearCatalog.levelStatMultiplier(1), 0.0001f)
        assertEquals(1.585f, GearCatalog.levelStatMultiplier(10), 0.0001f)
        val lvl1Attrs = GearCatalog.attributesFor(GearSlot.RING, GearRarity.RARE, level = 1)
        val lvl10Attrs = GearCatalog.attributesFor(GearSlot.RING, GearRarity.RARE, level = 10)
        assertTrue(lvl10Attrs.weaponDamageBonusPct > lvl1Attrs.weaponDamageBonusPct)
        assertTrue(lvl10Attrs.critChanceBonusPct > lvl1Attrs.critChanceBonusPct)

        // Level transfer formula: highest + floor((excess2 + excess3) / 4)
        // Inputs [7, 5, 5] => excess (4 + 4) = 8 => 8/4 = 2 => 7 + 2 = 9
        assertEquals(9, ProgressionSystem.computeCombinedLevel(listOf(7, 5, 5), GearRarity.UNCOMMON))
        // Inputs [10, 5, 4] => excess (4 + 3) = 7 => floor(7/4) = 1 => 10 + 1 = 11
        assertEquals(11, ProgressionSystem.computeCombinedLevel(listOf(10, 5, 4), GearRarity.UNCOMMON))
        // Clamped to target max
        assertEquals(10, ProgressionSystem.computeCombinedLevel(listOf(10, 10, 10), GearRarity.COMMON))

        // Majority set inheritance + auto-equip when equipped piece consumed
        val i1 = GearItemInstance("id_1", GearSlot.GLOVES, GearRarity.RARE, level = 4, setId = GearSetId.VANGUARD)
        val i2 = GearItemInstance("id_2", GearSlot.GLOVES, GearRarity.RARE, level = 7, setId = GearSetId.AEGIS)
        val i3 = GearItemInstance("id_3", GearSlot.GLOVES, GearRarity.RARE, level = 5, setId = GearSetId.VANGUARD)
        val combined = GearCatalog.combineInstances(
            allItems = listOf(i1, i2, i3),
            equippedIds = mapOf(GearSlot.GLOVES to "id_2"),
            itemIdsToConsume = listOf("id_1", "id_2", "id_3"),
            newItemId = "crafted_epic"
        )
        assertNotNull(combined)
        assertEquals(GearRarity.EPIC, combined!!.craftedItem.rarity)
        assertEquals(GearSetId.VANGUARD, combined.craftedItem.setId) // 2x Vanguard majority
        // [7, 5, 4] -> excess = 4 + 3 = 7 -> bonus = 1 -> level 8
        assertEquals(8, combined.craftedItem.level)
        assertEquals("crafted_epic", combined.updatedEquippedIds[GearSlot.GLOVES])
        assertEquals(1, combined.updatedItems.size)

        // All-distinct sets tie-break picks highest-level item's set
        val t1 = GearItemInstance("t1", GearSlot.BOOTS, GearRarity.EPIC, level = 3, setId = GearSetId.SENTINEL)
        val t2 = GearItemInstance("t2", GearSlot.BOOTS, GearRarity.EPIC, level = 9, setId = GearSetId.PHANTOM)
        val t3 = GearItemInstance("t3", GearSlot.BOOTS, GearRarity.EPIC, level = 5, setId = GearSetId.VANGUARD)
        val tieBreak = GearCatalog.combineInstances(
            allItems = listOf(t1, t2, t3),
            equippedIds = emptyMap(),
            itemIdsToConsume = listOf("t1", "t2", "t3"),
            newItemId = "crafted_lgd"
        )
        assertNotNull(tieBreak)
        assertEquals(GearSetId.PHANTOM, tieBreak!!.craftedItem.setId)

        // MYTHIC cannot combine further
        val m1 = GearItemInstance("m1", GearSlot.RING, GearRarity.MYTHIC, level = 1, setId = GearSetId.AEGIS)
        val m2 = GearItemInstance("m2", GearSlot.RING, GearRarity.MYTHIC, level = 1, setId = GearSetId.AEGIS)
        val m3 = GearItemInstance("m3", GearSlot.RING, GearRarity.MYTHIC, level = 1, setId = GearSetId.AEGIS)
        assertNull(GearCatalog.combineInstances(listOf(m1, m2, m3), emptyMap(), listOf("m1", "m2", "m3")))
    }

    @Test
    fun `four equipment sets activate 2-3-4-5 piece bonuses strictly from equipped items and flow into GameEngine`() {
        assertEquals(4, GearSetId.entries.size)
        val fullVanguard = GearSlot.entries.mapIndexed { idx, slot ->
            GearItemInstance("v_$idx", slot, GearRarity.COMMON, level = 1, setId = GearSetId.VANGUARD)
        }

        // Owning 5 pieces with 0 equipped activates zero set bonuses
        val ownedOnlyState = ArmoryState(gearItems = fullVanguard, equippedGearIds = emptyMap())
        val zeroBonus = ownedOnlyState.activeSetBonuses()
        assertEquals(0, zeroBonus.weaponDamageBonusPct)
        assertEquals(0, zeroBonus.critChanceBonusPct)
        assertEquals(0, zeroBonus.fireRateBonusPct)

        // Verify cumulative tier activation for 2, 3, 4, 5 equipped pieces
        val b2 = EquipmentSetCatalog.aggregateActiveSetBonuses(fullVanguard.take(2))
        val b3 = EquipmentSetCatalog.aggregateActiveSetBonuses(fullVanguard.take(3))
        val b4 = EquipmentSetCatalog.aggregateActiveSetBonuses(fullVanguard.take(4))
        val b5 = EquipmentSetCatalog.aggregateActiveSetBonuses(fullVanguard)
        assertEquals(8, b2.weaponDamageBonusPct)
        assertEquals(12, b3.fireRateBonusPct)
        assertEquals(22, b4.weaponDamageBonusPct)
        assertEquals(35, b5.critDamageBonusPct)

        // Unequipping one piece drops 5pc bonus back to 4pc
        val equipped5 = ownedOnlyState.copy(
            equippedGearIds = fullVanguard.associate { it.slot to it.id }
        )
        val equipped4 = equipped5.copy(
            equippedGearIds = equipped5.equippedGearIds - GearSlot.RING
        )
        assertTrue(equipped5.combatPower() > equipped4.combatPower())
        assertEquals(
            CombatPowerCalculator.calculate(equipped5).combatPower,
            equipped5.combatPower()
        )

        // Verify live GameEngine picks up stats from CombatPowerCalculator incl. set bonuses
        val aegisFull = GearSlot.entries.mapIndexed { idx, slot ->
            GearItemInstance("a_$idx", slot, GearRarity.UNCOMMON, level = 3, setId = GearSetId.AEGIS)
        }
        val aegisArmory = ArmoryState(
            totalLifetimeXp = ProgressionSystem.totalXpForLevel(10),
            gearItems = aegisFull,
            equippedGearIds = aegisFull.associate { it.slot to it.id }
        )
        val snapshot = CombatPowerCalculator.calculate(aegisArmory)
        val engine = GameEngine()
        engine.applyArmoryUpdate(aegisArmory)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        assertEquals(snapshot.maxHp, engine.player.maxHp, 0.01f)
        assertEquals(snapshot.maxShield, engine.player.maxShield, 0.01f)
        assertEquals(snapshot.startingGrenades, engine.player.grenades)
    }

    @Test
    fun `legacy slot migration is idempotent and ArmoryState encode-decode and profile mapping preserve all fields`() {
        val rawLegacy = mapOf(
            "SHIRT_COMMON" to 2,
            "CHEST_COMMON" to 1,
            "TROUSERS_RARE" to 3,
            "SHOES_EPIC" to 1,
            "GLOVES_UNCOMMON" to 2,
            "RING_MYTHIC" to 1
        )
        val normalized = GearCatalog.normalizeInventoryMap(rawLegacy)
        assertEquals(3, normalized["CHEST_COMMON"])
        assertEquals(3, normalized["PANTS_RARE"])
        assertEquals(1, normalized["BOOTS_EPIC"])
        assertEquals(2, normalized["GLOVES_UNCOMMON"])
        assertEquals(1, normalized["RING_MYTHIC"])

        // Idempotent migration preserves existing instance levels & sets
        val existingChest = GearItemInstance("keep_me", GearSlot.CHEST, GearRarity.COMMON, level = 6, setId = GearSetId.AEGIS)
        val (firstItems, firstEq) = GearCatalog.migrateLegacyToInstances(
            legacyInventory = rawLegacy,
            legacyEquipped = mapOf(GearSlot.CHEST to GearRarity.COMMON),
            existingItems = listOf(existingChest),
            existingEquippedIds = mapOf(GearSlot.CHEST to "keep_me")
        )
        val (secondItems, secondEq) = GearCatalog.migrateLegacyToInstances(
            legacyInventory = normalized,
            legacyEquipped = mapOf(GearSlot.CHEST to GearRarity.COMMON),
            existingItems = firstItems,
            existingEquippedIds = firstEq
        )
        assertEquals(firstItems.size, secondItems.size)
        assertEquals(firstEq, secondEq)
        val kept = secondItems.first { it.id == "keep_me" }
        assertEquals(6, kept.level)
        assertEquals(GearSetId.AEGIS, kept.setId)

        // Full encode/decode round trip for v1.2.0 ArmoryState
        val g1 = GearItemInstance("g_ring", GearSlot.RING, GearRarity.EPIC, level = 9, setId = GearSetId.VANGUARD)
        val g2 = GearItemInstance("g_boots", GearSlot.BOOTS, GearRarity.MYTHIC, level = 12, setId = GearSetId.PHANTOM)
        val original = ArmoryState(
            credits = 3450,
            gems = 275,
            totalLifetimeXp = ProgressionSystem.totalXpForLevel(12) + 88,
            totalLevelsGained = 11,
            claimedChapterMilestones = setOf(0),
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.AK47.name),
            equippedWeapon = WeaponType.AK47,
            gearItems = listOf(g1, g2),
            equippedGearIds = mapOf(GearSlot.RING to "g_ring", GearSlot.BOOTS to "g_boots")
        )
        val decoded = ArmoryState.decode(original.encode())
        assertEquals(3450, decoded.credits)
        assertEquals(275, decoded.gems)
        assertEquals(original.totalLifetimeXp, decoded.totalLifetimeXp)
        assertEquals(11, decoded.totalLevelsGained)
        assertEquals(setOf(0), decoded.claimedChapterMilestones)
        assertEquals(original.gearItems.sortedBy { it.id }, decoded.gearItems.sortedBy { it.id })
        assertEquals(original.equippedGearIds, decoded.equippedGearIds)

        // Profile mapping preserves v1.2.0 fields cleanly
        val profile = UserPlayerProfile(
            userId = "uid_test",
            playerId = "RHD-ABCD1234",
            credits = 900,
            gems = 125,
            totalLifetimeXp = original.totalLifetimeXp,
            totalLevelsGained = 11,
            claimedChapterMilestones = setOf(0),
            gearItems = listOf(g1),
            equippedGearIds = mapOf(GearSlot.RING to "g_ring")
        )
        val mapped = profile.toArmoryState()
        assertEquals(125, mapped.gems)
        assertEquals(12, mapped.playerLevel)
        assertEquals(setOf(0), mapped.claimedChapterMilestones)
        assertEquals("g_ring", mapped.equippedGearIds[GearSlot.RING])
    }

    @Test
    fun `music random selection never repeats consecutively across 100 draws and excludes unbundled tracks`() {
        val bundled = MusicCatalog.bundledTracks
        assertEquals("Expected all 7 tracks bundled including Black Vortex", 7, bundled.size)
        assertTrue(bundled.any { it.id == MusicTrackId.BLACK_VORTEX })
        val rng = Random(42)

        val seenLaunch = mutableSetOf<MusicTrackId>()
        var previousLaunchId: MusicTrackId? = null
        repeat(150) {
            val pick = MusicCatalog.pickRandomLaunchTrack(
                lastPlayedTrackId = previousLaunchId,
                availableTracks = MusicCatalog.allTracks,
                random = rng
            )
            assertNotNull(pick)
            assertTrue("Picked track must be bundled", pick!!.isBundled)
            if (previousLaunchId != null) {
                assertNotEquals("Launch random must not repeat previous track", previousLaunchId, pick.id)
            }
            seenLaunch.add(pick.id)
            previousLaunchId = pick.id
        }
        assertEquals("All 7 bundled tracks including Black Vortex should be reachable", bundled.map { it.id }.toSet(), seenLaunch)

        // Synthetic unbundled track must always be excluded from selection
        val syntheticUnbundled = bundled.first().copy(rawResId = null)
        val poolWithUnbundled = listOf(syntheticUnbundled, MusicCatalog.findById(MusicTrackId.BLACK_VORTEX))
        repeat(20) {
            val pick = MusicCatalog.pickNextRandomTrack(
                currentTrackId = null,
                availableTracks = poolWithUnbundled,
                random = rng
            )
            assertEquals(MusicTrackId.BLACK_VORTEX, pick?.id)
        }

        var currentId: MusicTrackId? = bundled.first().id
        val seenNext = mutableSetOf<MusicTrackId>()
        repeat(150) {
            val next = MusicCatalog.pickNextRandomTrack(
                currentTrackId = currentId,
                availableTracks = MusicCatalog.allTracks,
                random = rng
            )
            assertNotNull(next)
            assertTrue(next!!.isBundled)
            assertNotEquals("Next random must not repeat current track", currentId, next.id)
            seenNext.add(next.id)
            currentId = next.id
        }
        assertEquals(bundled.map { it.id }.toSet(), seenNext)

        // Single-track fallback returns the only available bundled track gracefully
        val singleOnly = listOf(bundled.first())
        val fallback = MusicCatalog.pickNextRandomTrack(
            currentTrackId = bundled.first().id,
            availableTracks = singleOnly,
            random = rng
        )
        assertEquals(bundled.first().id, fallback?.id)

        // Fresh launch resolution updates lastLaunchRandomTrackId
        val settings = MusicSettings(
            mode = MusicPlaybackMode.RANDOM_ON_LAUNCH,
            lastLaunchRandomTrackId = bundled.first().id
        )
        val resolved = MusicCatalog.resolveSessionTrack(
            settings = settings,
            currentSessionTrackId = null,
            availableTracks = bundled,
            random = rng
        )
        assertNotNull(resolved.activeTrack)
        assertNotEquals(bundled.first().id, resolved.activeTrack!!.id)
        assertEquals(resolved.activeTrack.id, resolved.updatedLastLaunchRandomTrackId)
    }
}
