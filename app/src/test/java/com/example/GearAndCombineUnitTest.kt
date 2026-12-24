package com.example

import com.example.game.ArmoryState
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.GameEngine
import com.example.game.GearCatalog
import com.example.game.GearRarity
import com.example.game.GearSlot
import com.example.game.WeaponType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GearAndCombineUnitTest {

    @Test
    fun allFiveSlotsHaveDistinctAttributesAndHigherRarityIncreasesValuesStrictly() {
        val slots = GearSlot.entries
        assertEquals(5, slots.size)
        assertTrue(slots.containsAll(listOf(GearSlot.GLOVES, GearSlot.CHEST, GearSlot.PANTS, GearSlot.BOOTS, GearSlot.RING)))

        val commonDescs = slots.map { slot ->
            GearCatalog.describeAttributes(slot, GearRarity.COMMON).map { it.label }
        }.toSet()
        assertEquals("Each slot must have distinct attribute labels", 5, commonDescs.size)

        for (slot in slots) {
            val baseLabels = GearCatalog.describeAttributes(slot, GearRarity.COMMON).map { it.label }
            val tiers = GearRarity.entries
            assertEquals("Expected 6 rarities including MYTHIC", 6, tiers.size)
            for (idx in 0 until tiers.size - 1) {
                val lower = tiers[idx]
                val higher = tiers[idx + 1]
                assertEquals(
                    "Attribute set must remain identical across rarities for $slot",
                    baseLabels,
                    GearCatalog.describeAttributes(slot, higher).map { it.label }
                )

                val aLow = GearCatalog.attributesFor(slot, lower)
                val aHigh = GearCatalog.attributesFor(slot, higher)
                when (slot) {
                    GearSlot.GLOVES -> {
                        assertTrue(aHigh.reloadSpeedBonusPct > aLow.reloadSpeedBonusPct)
                        assertTrue(aHigh.fireRateBonusPct > aLow.fireRateBonusPct)
                        assertTrue(aHigh.spreadReductionPct > aLow.spreadReductionPct)
                    }
                    GearSlot.CHEST -> {
                        assertTrue(aHigh.maxArmorBonus > aLow.maxArmorBonus)
                        assertTrue(aHigh.damageMitigationBonusPct > aLow.damageMitigationBonusPct)
                        assertTrue(aHigh.magCapacityBonusPct > aLow.magCapacityBonusPct)
                    }
                    GearSlot.PANTS -> {
                        assertTrue(aHigh.maxHpBonus > aLow.maxHpBonus)
                        assertTrue(aHigh.weaponRangeBonusPct > aLow.weaponRangeBonusPct)
                        assertTrue(aHigh.bonusGrenades > aLow.bonusGrenades)
                    }
                    GearSlot.BOOTS -> {
                        assertTrue(aHigh.moveSpeedBonusPct > aLow.moveSpeedBonusPct)
                        assertTrue(aHigh.dashCooldownReductionPct > aLow.dashCooldownReductionPct)
                        assertTrue(aHigh.bulletVelocityBonusPct > aLow.bulletVelocityBonusPct)
                    }
                    GearSlot.RING -> {
                        assertTrue(aHigh.weaponDamageBonusPct > aLow.weaponDamageBonusPct)
                        assertTrue(aHigh.critChanceBonusPct > aLow.critChanceBonusPct)
                        assertTrue(aHigh.hpRegenBonusPerSec > aLow.hpRegenBonusPerSec)
                    }
                }
            }
        }
    }

    @Test
    fun equippedGearModifiesWeaponAndPlayerCombatAttributes() {
        val base = ArmoryState()
        val fullLegendaryInventory = GearSlot.entries.associate {
            GearCatalog.itemKey(it, GearRarity.LEGENDARY) to 1
        }
        val geared = base.copy(
            gearInventory = fullLegendaryInventory,
            equippedGear = GearSlot.entries.associateWith { GearRarity.LEGENDARY }
        )

        val rifle = WeaponType.AK47
        // Weapon attributes affected by equipped gear:
        assertTrue(geared.effectiveDamage(rifle) > base.effectiveDamage(rifle))
        assertTrue(geared.effectiveFireInterval(rifle) < base.effectiveFireInterval(rifle))
        assertTrue(geared.effectiveReloadTime(rifle) < base.effectiveReloadTime(rifle))
        assertTrue(geared.effectiveRange(rifle) > base.effectiveRange(rifle))
        assertTrue(geared.effectiveRangeMeters(rifle) > base.effectiveRangeMeters(rifle))
        assertTrue(geared.effectiveMagSize(rifle) > base.effectiveMagSize(rifle))
        assertTrue(geared.effectiveBulletSpeed(rifle) > base.effectiveBulletSpeed(rifle))
        assertTrue(geared.effectiveSpreadRad(rifle) < base.effectiveSpreadRad(rifle))
        assertTrue(geared.effectiveCritChance(rifle) > base.effectiveCritChance(rifle))
        assertTrue(geared.effectiveCritMultiplier(rifle) > base.effectiveCritMultiplier(rifle))

        // Player combat attributes affected by equipped gear:
        assertTrue(geared.maxHp() > base.maxHp())
        assertTrue(geared.maxShield() > base.maxShield())
        assertTrue(geared.damageMitigation() > base.damageMitigation())
        assertTrue(geared.hpRegenPerSec() > base.hpRegenPerSec())
        assertTrue(geared.moveSpeedMultiplier() > base.moveSpeedMultiplier())
        assertTrue(geared.dashCooldownSeconds() < base.dashCooldownSeconds())
        assertTrue(geared.startingGrenades() > base.startingGrenades())
        assertTrue(geared.maxGrenadeCapacity() > base.maxGrenadeCapacity())

        // GameEngine picks up starting grenades & maxHp from equipped gear on deploy
        val engine = GameEngine()
        engine.applyArmoryUpdate(geared)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        assertEquals(geared.startingGrenades(), engine.player.grenades)
        assertEquals(geared.maxHp(), engine.player.maxHp, 0.01f)
        assertEquals(geared.maxShield(), engine.player.maxShield, 0.01f)
    }

    @Test
    fun combineThreeUpgradesRarityAndAutoUpgradesEquippedSlot() {
        // Needs at least 3 of the same (slot, rarity)
        val tooFew = mapOf(GearCatalog.itemKey(GearSlot.GLOVES, GearRarity.COMMON) to 2)
        assertNull(GearCatalog.combineThree(tooFew, emptyMap(), GearSlot.GLOVES, GearRarity.COMMON))

        // Chain 3->1 across all tiers COMMON -> UNCOMMON -> RARE -> EPIC -> LEGENDARY -> MYTHIC
        var inv = mapOf(GearCatalog.itemKey(GearSlot.RING, GearRarity.COMMON) to 3)
        var eq = mapOf(GearSlot.RING to GearRarity.COMMON)

        // Common (3) -> Uncommon (1) + equipped auto-upgrades
        val step1 = GearCatalog.combineThree(inv, eq, GearSlot.RING, GearRarity.COMMON)
        assertNotNull(step1)
        inv = step1!!.first
        eq = step1.second
        assertEquals(0, inv[GearCatalog.itemKey(GearSlot.RING, GearRarity.COMMON)] ?: 0)
        assertEquals(1, inv[GearCatalog.itemKey(GearSlot.RING, GearRarity.UNCOMMON)])
        assertEquals(GearRarity.UNCOMMON, eq[GearSlot.RING])

        // 243 Common -> 1 Mythic full chain check
        var largeInv = mapOf(GearCatalog.itemKey(GearSlot.BOOTS, GearRarity.COMMON) to 243)
        var largeEq = emptyMap<GearSlot, GearRarity>()
        repeat(81) {
            largeInv = GearCatalog.combineThree(largeInv, largeEq, GearSlot.BOOTS, GearRarity.COMMON)!!.first
        }
        repeat(27) {
            largeInv = GearCatalog.combineThree(largeInv, largeEq, GearSlot.BOOTS, GearRarity.UNCOMMON)!!.first
        }
        repeat(9) {
            largeInv = GearCatalog.combineThree(largeInv, largeEq, GearSlot.BOOTS, GearRarity.RARE)!!.first
        }
        repeat(3) {
            largeInv = GearCatalog.combineThree(largeInv, largeEq, GearSlot.BOOTS, GearRarity.EPIC)!!.first
        }
        val mythicStep = GearCatalog.combineThree(largeInv, largeEq, GearSlot.BOOTS, GearRarity.LEGENDARY)!!
        largeInv = mythicStep.first
        assertEquals(1, largeInv[GearCatalog.itemKey(GearSlot.BOOTS, GearRarity.MYTHIC)])

        // Cannot combine Mythic further
        assertNull(GearCatalog.combineThree(largeInv, largeEq, GearSlot.BOOTS, GearRarity.MYTHIC))
    }

    @Test
    fun unlimitedInventorySupportsHighItemCountsAndRoundTripsEncodeDecode() {
        val hugeInventory = mapOf(
            GearCatalog.itemKey(GearSlot.GLOVES, GearRarity.COMMON) to 1200,
            GearCatalog.itemKey(GearSlot.CHEST, GearRarity.RARE) to 450,
            GearCatalog.itemKey(GearSlot.PANTS, GearRarity.EPIC) to 325,
            GearCatalog.itemKey(GearSlot.BOOTS, GearRarity.UNCOMMON) to 800,
            GearCatalog.itemKey(GearSlot.RING, GearRarity.LEGENDARY) to 99
        )
        val original = ArmoryState(
            credits = 4200,
            gearInventory = hugeInventory,
            equippedGear = mapOf(
                GearSlot.GLOVES to GearRarity.COMMON,
                GearSlot.RING to GearRarity.LEGENDARY
            )
        )
        assertEquals(2874, original.totalGearPieceCount())
        val encoded = original.encode()
        val decoded = ArmoryState.decode(encoded)
        assertEquals(hugeInventory, decoded.gearInventory)
        assertEquals(original.equippedGear, decoded.equippedGear)
        assertEquals(2874, decoded.totalGearPieceCount())
    }
}
