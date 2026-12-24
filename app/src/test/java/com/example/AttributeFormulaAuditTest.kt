package com.example

import com.example.game.ArmorUpgradeKind
import com.example.game.ArmoryState
import com.example.game.CampaignData
import com.example.game.CombatPowerCalculator
import com.example.game.Difficulty
import com.example.game.EquipmentSetCatalog
import com.example.game.GameEngine
import com.example.game.GearAttributes
import com.example.game.GearCatalog
import com.example.game.GearItemInstance
import com.example.game.GearRarity
import com.example.game.GearSetId
import com.example.game.GearSlot
import com.example.game.HealthBoostKind
import com.example.game.ProgressionSystem
import com.example.game.UserPlayerProfile
import com.example.game.WeaponType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil
import kotlin.math.roundToInt

class AttributeFormulaAuditTest {

    @Test
    fun gearAttributesPlusSumsAllSixteenFieldsExactly() {
        val a = GearAttributes(
            reloadSpeedBonusPct = 1,
            fireRateBonusPct = 2,
            spreadReductionPct = 3,
            maxArmorBonus = 4,
            damageMitigationBonusPct = 5,
            magCapacityBonusPct = 6,
            maxHpBonus = 7,
            weaponRangeBonusPct = 8,
            bonusGrenades = 9,
            moveSpeedBonusPct = 10,
            dashCooldownReductionPct = 11,
            bulletVelocityBonusPct = 12,
            weaponDamageBonusPct = 13,
            critChanceBonusPct = 14,
            critDamageBonusPct = 15,
            hpRegenBonusPerSec = 1.25f
        )
        val b = GearAttributes(
            reloadSpeedBonusPct = 10,
            fireRateBonusPct = 20,
            spreadReductionPct = 30,
            maxArmorBonus = 40,
            damageMitigationBonusPct = 50,
            magCapacityBonusPct = 60,
            maxHpBonus = 70,
            weaponRangeBonusPct = 80,
            bonusGrenades = 90,
            moveSpeedBonusPct = 100,
            dashCooldownReductionPct = 110,
            bulletVelocityBonusPct = 120,
            weaponDamageBonusPct = 130,
            critChanceBonusPct = 140,
            critDamageBonusPct = 150,
            hpRegenBonusPerSec = 2.5f
        )
        val sum = a + b
        assertEquals(11, sum.reloadSpeedBonusPct)
        assertEquals(22, sum.fireRateBonusPct)
        assertEquals(33, sum.spreadReductionPct)
        assertEquals(44, sum.maxArmorBonus)
        assertEquals(55, sum.damageMitigationBonusPct)
        assertEquals(66, sum.magCapacityBonusPct)
        assertEquals(77, sum.maxHpBonus)
        assertEquals(88, sum.weaponRangeBonusPct)
        assertEquals(99, sum.bonusGrenades)
        assertEquals(110, sum.moveSpeedBonusPct)
        assertEquals(121, sum.dashCooldownReductionPct)
        assertEquals(132, sum.bulletVelocityBonusPct)
        assertEquals(143, sum.weaponDamageBonusPct)
        assertEquals(154, sum.critChanceBonusPct)
        assertEquals(165, sum.critDamageBonusPct)
        assertEquals(3.75f, sum.hpRegenBonusPerSec, 0.0001f)
    }

    @Test
    fun aggregateActiveSetBonusesDeduplicatesDuplicateSlots() {
        val dupRings = listOf(
            GearItemInstance("r1", GearSlot.RING, GearRarity.RARE, level = 1, setId = GearSetId.VANGUARD),
            GearItemInstance("r2", GearSlot.RING, GearRarity.RARE, level = 1, setId = GearSetId.VANGUARD)
        )
        assertEquals(GearAttributes(), EquipmentSetCatalog.aggregateActiveSetBonuses(dupRings))

        val twoSlots = listOf(
            GearItemInstance("r1", GearSlot.RING, GearRarity.RARE, level = 1, setId = GearSetId.VANGUARD),
            GearItemInstance("g1", GearSlot.GLOVES, GearRarity.RARE, level = 1, setId = GearSetId.VANGUARD)
        )
        val expected2pc = GearAttributes(weaponDamageBonusPct = 8, critChanceBonusPct = 4)
        assertEquals(expected2pc, EquipmentSetCatalog.aggregateActiveSetBonuses(twoSlots))
    }

    @Test
    fun allFourSetsAccumulateExactFivePieceBonuses() {
        fun fullSetItems(setId: GearSetId) = GearSlot.entries.map { slot ->
            GearItemInstance("${setId.shortTag}_${slot.shortCode}", slot, GearRarity.EPIC, level = 1, setId = setId)
        }

        assertEquals(
            GearAttributes(
                weaponDamageBonusPct = 22,
                critChanceBonusPct = 4,
                fireRateBonusPct = 12,
                critDamageBonusPct = 35,
                reloadSpeedBonusPct = 10,
                magCapacityBonusPct = 10,
                bulletVelocityBonusPct = 8
            ),
            EquipmentSetCatalog.aggregateActiveSetBonuses(fullSetItems(GearSetId.VANGUARD))
        )
        assertEquals(
            GearAttributes(
                maxArmorBonus = 100,
                damageMitigationBonusPct = 10,
                maxHpBonus = 125,
                hpRegenBonusPerSec = 3.7f,
                bonusGrenades = 1,
                reloadSpeedBonusPct = 12
            ),
            EquipmentSetCatalog.aggregateActiveSetBonuses(fullSetItems(GearSetId.AEGIS))
        )
        assertEquals(
            GearAttributes(
                moveSpeedBonusPct = 16,
                dashCooldownReductionPct = 22,
                spreadReductionPct = 12,
                bulletVelocityBonusPct = 10,
                critChanceBonusPct = 6,
                weaponRangeBonusPct = 14,
                fireRateBonusPct = 12,
                critDamageBonusPct = 10
            ),
            EquipmentSetCatalog.aggregateActiveSetBonuses(fullSetItems(GearSetId.PHANTOM))
        )
        assertEquals(
            GearAttributes(
                maxHpBonus = 75,
                maxArmorBonus = 60,
                weaponDamageBonusPct = 11,
                reloadSpeedBonusPct = 8,
                weaponRangeBonusPct = 8,
                bonusGrenades = 1,
                damageMitigationBonusPct = 4,
                moveSpeedBonusPct = 5,
                critChanceBonusPct = 5,
                hpRegenBonusPerSec = 1.5f
            ),
            EquipmentSetCatalog.aggregateActiveSetBonuses(fullSetItems(GearSetId.SENTINEL))
        )
    }

    @Test
    fun resolvedEquippedGearIdsFallsBackForMismatchedSlotsOfEqualSize() {
        val ring = GearItemInstance("ring_1", GearSlot.RING, GearRarity.RARE, level = 1, setId = GearSetId.VANGUARD)
        val chest = GearItemInstance("chest_1", GearSlot.CHEST, GearRarity.EPIC, level = 3, setId = GearSetId.AEGIS)
        val armory = ArmoryState(
            gearItems = listOf(ring, chest),
            equippedGearIds = mapOf(GearSlot.RING to "ring_1"),
            equippedGear = mapOf(GearSlot.CHEST to GearRarity.EPIC)
        )
        val resolved = armory.resolvedEquippedGearIds()
        assertEquals(mapOf(GearSlot.RING to "ring_1", GearSlot.CHEST to "chest_1"), resolved)
    }

    @Test
    fun gearCatalogClampsPantsBonusGrenadesToRarityMaxLevel() {
        val commonMax = GearCatalog.attributesFor(GearSlot.PANTS, GearRarity.COMMON, level = GearRarity.COMMON.maxItemLevel)
        val commonOver = GearCatalog.attributesFor(GearSlot.PANTS, GearRarity.COMMON, level = 99)
        assertEquals(commonMax.bonusGrenades, commonOver.bonusGrenades)
        assertEquals(1, commonOver.bonusGrenades)

        val mythicMax = GearCatalog.attributesFor(GearSlot.PANTS, GearRarity.MYTHIC, level = GearRarity.MYTHIC.maxItemLevel)
        val mythicOver = GearCatalog.attributesFor(GearSlot.PANTS, GearRarity.MYTHIC, level = 120)
        assertEquals(mythicMax.bonusGrenades, mythicOver.bonusGrenades)
        assertEquals(6 + ((GearRarity.MYTHIC.maxItemLevel - 1) / 15), mythicOver.bonusGrenades)
    }

    @Test
    fun quoteGearUpgradeReportsExactPlayerLevelThatUnlocksNextUpgrade() {
        val lv5Common = GearItemInstance("g1", GearSlot.GLOVES, GearRarity.COMMON, level = 5, setId = GearSetId.VANGUARD)
        val blockedAtLv1 = ProgressionSystem.quoteGearUpgrade(lv5Common, playerLevel = 1, credits = 10_000, gems = 500)
        assertFalse(blockedAtLv1.eligible)
        assertEquals("REACH LV.2 TO UPGRADE", blockedAtLv1.blockReason)

        val allowedAtLv2 = ProgressionSystem.quoteGearUpgrade(lv5Common, playerLevel = 2, credits = 10_000, gems = 500)
        assertTrue(allowedAtLv2.eligible)
    }

    @Test
    fun combatPowerCalculatorAndProfileApplyExactFormulasAndCaps() {
        val mythicSet = GearSlot.entries.map { slot ->
            GearItemInstance("m_${slot.shortCode}", slot, GearRarity.MYTHIC, level = GearRarity.MYTHIC.maxItemLevel, setId = GearSetId.VANGUARD)
        }
        val profile = UserPlayerProfile(
            userId = "u1",
            playerId = "RHD-AUDIT1",
            totalLifetimeXp = ProgressionSystem.totalXpForLevel(25),
            unlockedWeapons = setOf(WeaponType.PISTOL.name, WeaponType.AK47.name, WeaponType.RPG7.name),
            equippedWeapon = WeaponType.AK47,
            weaponLevels = mapOf(WeaponType.AK47.name to 4),
            armorLevels = mapOf(
                ArmorUpgradeKind.KEVLAR_CARRIER.name to 3,
                ArmorUpgradeKind.REACTIVE_PLATING.name to 5,
                ArmorUpgradeKind.SHIELD_CAPACITOR.name to 2
            ),
            permanentBoostLevels = mapOf(
                HealthBoostKind.COMBAT_VITALITY.name to 2,
                HealthBoostKind.MED_STIM_REGEN.name to 2
            ),
            gearItems = mythicSet,
            equippedGearIds = mythicSet.associate { it.slot to it.id },
            equippedGear = mythicSet.associate { it.slot to it.rarity }
        )

        val armory = profile.toArmoryState()
        val snap = CombatPowerCalculator.calculate(armory)
        val lvlBonus = ProgressionSystem.levelBonuses(25)
        val expectedGear = GearCatalog.aggregateEquippedInstances(mythicSet)
        val expectedSet = EquipmentSetCatalog.aggregateActiveSetBonuses(mythicSet)
        val combined = expectedGear + expectedSet

        assertEquals(expectedGear, snap.equippedGearStats)
        assertEquals(expectedSet, snap.activeSetBonuses)
        assertEquals(combined, snap.combinedGearStats)

        // Core survivability stats
        assertEquals(100f + lvlBonus.maxHpBonus + 40f + combined.maxHpBonus, snap.maxHp, 0.01f)
        assertEquals(60f + lvlBonus.maxArmorBonus + 54f + combined.maxArmorBonus, snap.maxShield, 0.01f)
        assertEquals(0.68f, snap.damageMitigation, 0.0001f) // capped at 68%
        assertEquals(3.6f, snap.shieldRegenPerSec, 0.01f)
        assertEquals(lvlBonus.hpRegenBonusPerSec + 2.6f + combined.hpRegenBonusPerSec, snap.hpRegenPerSec, 0.01f)
        assertEquals(1.30f, snap.medkitMultiplier, 0.001f)
        assertEquals(0.55f, snap.dashCooldownSeconds, 0.001f) // capped at 0.55s

        // AK47 effective stats (multiplicative damage, divisor reload/fire rate, ceil mag)
        val expectedDmg = WeaponType.AK47.damage * (1f + 3 * 0.12f) * (1f + lvlBonus.weaponDamageBonusPct / 100f) * (1f + combined.weaponDamageBonusPct / 100f)
        assertEquals(expectedDmg, snap.effectiveWeaponDamage, 0.01f)
        val akBaseMag = WeaponType.AK47.magSize + 3 * 3
        val expectedMag = akBaseMag + ceil(akBaseMag * (combined.magCapacityBonusPct / 100f)).toInt()
        assertEquals(expectedMag, snap.effectiveMagSize)
        val expectedAkReload = ((WeaponType.AK47.reloadTime * (1f - 3 * 0.07f).coerceAtLeast(0.72f)) / (1f + combined.reloadSpeedBonusPct / 100f)).coerceAtLeast(0.40f)
        assertEquals(expectedAkReload, snap.effectiveReloadTime, 0.001f)
        val expectedPistolReload = (WeaponType.PISTOL.reloadTime / (1f + combined.reloadSpeedBonusPct / 100f)).coerceAtLeast(0.40f)
        assertEquals(expectedPistolReload, CombatPowerCalculator.effectiveReloadTime(armory, WeaponType.PISTOL, combined), 0.001f)
        assertEquals(0.40f, CombatPowerCalculator.effectiveReloadTime(armory, WeaponType.PISTOL, GearAttributes(reloadSpeedBonusPct = 500)), 0.001f) // capped at 0.40s
        assertEquals(0.90f, snap.effectiveCritChance, 0.0001f) // capped at 90%
        assertEquals(3.50f, snap.effectiveCritMultiplier, 0.001f) // capped at 3.50x
        assertEquals(
            (WeaponType.AK47.effectiveRangeMeters * (1f + 3 * 0.05f) * (1f + combined.weaponRangeBonusPct / 100f)).roundToInt(),
            snap.effectiveRangeMeters
        )

        // Single-shot RPG7 gains 0 bonus rounds from % mag capacity
        assertEquals(1, CombatPowerCalculator.effectiveMagSize(armory, WeaponType.RPG7, combined))
    }

    @Test
    fun gameEngineClampsCurrentHpAndShieldDownWhenGearIsUnequippedMidMission() {
        val aegisItems = listOf(
            GearItemInstance("c1", GearSlot.CHEST, GearRarity.LEGENDARY, level = 10, setId = GearSetId.AEGIS),
            GearItemInstance("p1", GearSlot.PANTS, GearRarity.LEGENDARY, level = 10, setId = GearSetId.AEGIS),
            GearItemInstance("g1", GearSlot.GLOVES, GearRarity.LEGENDARY, level = 10, setId = GearSetId.AEGIS)
        )
        val geared = ArmoryState(
            gearItems = aegisItems,
            equippedGearIds = aegisItems.associate { it.slot to it.id },
            equippedGear = aegisItems.associate { it.slot to it.rarity }
        )
        val stripped = ArmoryState(gearItems = aegisItems)

        val engine = GameEngine()
        engine.applyArmoryUpdate(geared)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        assertTrue(engine.player.hp > stripped.maxHp())
        assertTrue(engine.player.shield > stripped.maxShield())

        engine.applyArmoryUpdate(stripped)
        assertEquals(stripped.maxHp(), engine.player.maxHp, 0.01f)
        assertEquals(stripped.maxHp(), engine.player.hp, 0.01f)
        assertEquals(stripped.maxShield(), engine.player.maxShield, 0.01f)
        assertEquals(stripped.maxShield(), engine.player.shield, 0.01f)
        assertEquals(stripped.maxGrenadeCapacity(), engine.player.maxGrenades)
        assertTrue(engine.player.grenades <= stripped.maxGrenadeCapacity())
    }
}
