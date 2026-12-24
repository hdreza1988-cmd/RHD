package com.example.game

import androidx.compose.runtime.Immutable
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Single authoritative derived-stats snapshot used by both the live gameplay engine
 * and the Armory / Equipment / Profile UI so displayed values always match real combat.
 */
@Immutable
data class CombatStatsSnapshot(
    val playerLevel: Int,
    val levelBonuses: PlayerLevelBonuses,
    val equippedGearStats: GearAttributes,
    val activeSetBonuses: GearAttributes,
    val combinedGearStats: GearAttributes,
    val maxHp: Float,
    val maxShield: Float,
    val startingShield: Float,
    val damageMitigation: Float,
    val shieldRegenPerSec: Float,
    val hpRegenPerSec: Float,
    val medkitMultiplier: Float,
    val moveSpeedMultiplier: Float,
    val dashCooldownSeconds: Float,
    val startingGrenades: Int,
    val maxGrenadeCapacity: Int,
    val equippedWeapon: WeaponType,
    val effectiveWeaponDamage: Float,
    val effectiveFireInterval: Float,
    val effectiveRange: Float,
    val effectiveRangeMeters: Int,
    val effectiveReloadTime: Float,
    val effectiveMagSize: Int,
    val effectiveBulletSpeed: Float,
    val effectiveSpreadRad: Float,
    val effectiveCritChance: Float,
    val effectiveCritMultiplier: Float,
    val combatPower: Int
)

/**
 * Centralized deterministic Combat Power & attribute calculator connecting:
 * Player Level + Equipped Weapon/Level + 5 Equipped Equipment Pieces (rarity + level)
 * + Active Equipment Set Bonuses + Armor Upgrades + Permanent Health Boosts.
 */
object CombatPowerCalculator {

    private const val MAX_MITIGATION = 0.68f
    private const val MIN_DASH_COOLDOWN_SEC = 0.55f
    private const val MIN_RELOAD_SEC = 0.40f
    private const val MAX_CRIT_CHANCE = 0.90f

    fun calculate(armory: ArmoryState): CombatStatsSnapshot {
        val playerLevel = armory.playerLevel
        val levelBonus = ProgressionSystem.levelBonuses(playerLevel)
        val equippedItems = armory.equippedGearItems().distinctBy { it.slot }

        val gearStats = if (equippedItems.isNotEmpty()) {
            GearCatalog.aggregateEquippedInstances(equippedItems)
        } else {
            GearCatalog.aggregateEquipped(armory.validEquippedGearMap())
        }
        val setBonuses = EquipmentSetCatalog.aggregateActiveSetBonuses(equippedItems)
        val combinedGear = gearStats + setBonuses

        val maxHp = (
            100f +
                levelBonus.maxHpBonus +
                armory.boostLevel(HealthBoostKind.COMBAT_VITALITY) * 20f +
                combinedGear.maxHpBonus
            ).coerceAtLeast(100f)

        val maxShield = (
            60f +
                levelBonus.maxArmorBonus +
                armory.armorLevel(ArmorUpgradeKind.KEVLAR_CARRIER) * 18f +
                combinedGear.maxArmorBonus
            ).coerceAtLeast(60f)

        val startingShield = (
            40f +
                levelBonus.maxArmorBonus +
                armory.armorLevel(ArmorUpgradeKind.KEVLAR_CARRIER) * 18f +
                armory.armorLevel(ArmorUpgradeKind.SHIELD_CAPACITOR) * 4f +
                combinedGear.maxArmorBonus
            ).coerceAtMost(maxShield)

        val damageMitigation = (
            armory.armorLevel(ArmorUpgradeKind.REACTIVE_PLATING) * 0.06f +
                combinedGear.damageMitigationBonusPct / 100f
            ).coerceIn(0f, MAX_MITIGATION)

        val shieldRegenPerSec = armory.armorLevel(ArmorUpgradeKind.SHIELD_CAPACITOR) * 1.8f
        val hpRegenPerSec = (
            levelBonus.hpRegenBonusPerSec +
                armory.boostLevel(HealthBoostKind.MED_STIM_REGEN) * 1.3f +
                combinedGear.hpRegenBonusPerSec
            ).coerceAtLeast(0f)

        val medkitMultiplier = 1f + armory.boostLevel(HealthBoostKind.MED_STIM_REGEN) * 0.15f
        val moveSpeedMultiplier = 1f + combinedGear.moveSpeedBonusPct / 100f
        val dashCooldownSeconds = (1.45f * (1f - combinedGear.dashCooldownReductionPct / 100f))
            .coerceAtLeast(MIN_DASH_COOLDOWN_SEC)
        val startingGrenades = (3 + combinedGear.bonusGrenades).coerceAtMost(12)
        val maxGrenadeCapacity = maxOf(6, startingGrenades + 2)

        val weapon = armory.equippedWeapon
        val effDamage = effectiveDamage(armory, weapon, levelBonus, combinedGear)
        val effFireInterval = effectiveFireInterval(armory, weapon, combinedGear)
        val effRange = effectiveRange(armory, weapon, combinedGear)
        val effRangeMeters = effectiveRangeMeters(armory, weapon, combinedGear)
        val effReload = effectiveReloadTime(armory, weapon, combinedGear)
        val effMag = effectiveMagSize(armory, weapon, combinedGear)
        val effBulletSpeed = effectiveBulletSpeed(weapon, combinedGear)
        val effSpread = effectiveSpreadRad(weapon, combinedGear)
        val effCritChance = effectiveCritChance(weapon, levelBonus, combinedGear)
        val effCritMult = effectiveCritMultiplier(weapon, levelBonus, combinedGear)

        // Weighted Combat Power derived directly from live effective stats
        val dps = (effDamage * weapon.pellets.coerceAtLeast(1)) / effFireInterval.coerceAtLeast(0.04f)
        val expectedCritFactor = 1f + effCritChance * (effCritMult - 1f)
        val sustainScore = (effMag.toFloat() / (effMag.toFloat() * effFireInterval + effReload).coerceAtLeast(0.5f)) * 18f
        val offenseScore = dps * expectedCritFactor * 1.45f + sustainScore
        val effectiveHp = (maxHp + maxShield * 0.9f) / (1f - damageMitigation * 0.85f).coerceAtLeast(0.32f)
        val defenseScore = effectiveHp * 1.05f + hpRegenPerSec * 14f + shieldRegenPerSec * 11f
        val mobilityUtilityScore = (moveSpeedMultiplier - 1f) * 260f +
            (1.45f - dashCooldownSeconds) * 70f +
            startingGrenades * 18f +
            (effRangeMeters - 20).coerceAtLeast(0) * 1.5f
        val weaponTierScore = (armory.weaponLevel(weapon) - 1) * 40f
        val gearTierScore = equippedItems.sumOf { item ->
            item.rarity.tier * 22 + (item.safeLevel - 1) * 6
        }.toFloat()
        val setTierScore = EquipmentSetCatalog.evaluateAllSets(emptyList(), equippedItems)
            .sumOf { it.activeTierCount * 55 }
            .toFloat()
        val levelScore = (playerLevel - 1) * 14f

        val totalPower = (
            offenseScore +
                defenseScore +
                mobilityUtilityScore +
                weaponTierScore +
                gearTierScore +
                setTierScore +
                levelScore
            ).roundToInt().coerceAtLeast(1)

        return CombatStatsSnapshot(
            playerLevel = playerLevel,
            levelBonuses = levelBonus,
            equippedGearStats = gearStats,
            activeSetBonuses = setBonuses,
            combinedGearStats = combinedGear,
            maxHp = maxHp,
            maxShield = maxShield,
            startingShield = startingShield,
            damageMitigation = damageMitigation,
            shieldRegenPerSec = shieldRegenPerSec,
            hpRegenPerSec = hpRegenPerSec,
            medkitMultiplier = medkitMultiplier,
            moveSpeedMultiplier = moveSpeedMultiplier,
            dashCooldownSeconds = dashCooldownSeconds,
            startingGrenades = startingGrenades,
            maxGrenadeCapacity = maxGrenadeCapacity,
            equippedWeapon = weapon,
            effectiveWeaponDamage = effDamage,
            effectiveFireInterval = effFireInterval,
            effectiveRange = effRange,
            effectiveRangeMeters = effRangeMeters,
            effectiveReloadTime = effReload,
            effectiveMagSize = effMag,
            effectiveBulletSpeed = effBulletSpeed,
            effectiveSpreadRad = effSpread,
            effectiveCritChance = effCritChance,
            effectiveCritMultiplier = effCritMult,
            combatPower = totalPower
        )
    }

    fun effectiveDamage(
        armory: ArmoryState,
        weapon: WeaponType,
        levelBonus: PlayerLevelBonuses = ProgressionSystem.levelBonuses(armory.playerLevel),
        combinedGear: GearAttributes = armory.effectiveGearAttributes()
    ): Float {
        val lvl = armory.weaponLevel(weapon)
        val weaponMult = 1f + (lvl - 1) * 0.12f
        val levelMult = 1f + levelBonus.weaponDamageBonusPct / 100f
        val gearMult = 1f + combinedGear.weaponDamageBonusPct / 100f
        return weapon.damage * weaponMult * levelMult * gearMult
    }

    fun effectiveFireInterval(
        armory: ArmoryState,
        weapon: WeaponType,
        combinedGear: GearAttributes = armory.effectiveGearAttributes()
    ): Float {
        val lvl = armory.weaponLevel(weapon)
        val lvlScale = (1f - (lvl - 1) * 0.055f).coerceAtLeast(0.72f)
        val gearDivisor = 1f + combinedGear.fireRateBonusPct / 100f
        return (weapon.fireInterval * lvlScale) / gearDivisor
    }

    fun effectiveRange(
        armory: ArmoryState,
        weapon: WeaponType,
        combinedGear: GearAttributes = armory.effectiveGearAttributes()
    ): Float {
        val lvl = armory.weaponLevel(weapon)
        val gearMult = 1f + combinedGear.weaponRangeBonusPct / 100f
        return weapon.range * (1f + (lvl - 1) * 0.05f) * gearMult
    }

    fun effectiveRangeMeters(
        armory: ArmoryState,
        weapon: WeaponType,
        combinedGear: GearAttributes = armory.effectiveGearAttributes()
    ): Int {
        val lvl = armory.weaponLevel(weapon)
        val gearMult = 1f + combinedGear.weaponRangeBonusPct / 100f
        return kotlin.math.round(weapon.effectiveRangeMeters * (1f + (lvl - 1) * 0.05f) * gearMult).toInt()
    }

    fun effectiveReloadTime(
        armory: ArmoryState,
        weapon: WeaponType,
        combinedGear: GearAttributes = armory.effectiveGearAttributes()
    ): Float {
        val lvl = armory.weaponLevel(weapon)
        val lvlScale = (1f - (lvl - 1) * 0.07f).coerceAtLeast(0.72f)
        val gearDivisor = 1f + combinedGear.reloadSpeedBonusPct / 100f
        return ((weapon.reloadTime * lvlScale) / gearDivisor).coerceAtLeast(MIN_RELOAD_SEC)
    }

    fun effectiveMagSize(
        armory: ArmoryState,
        weapon: WeaponType,
        combinedGear: GearAttributes = armory.effectiveGearAttributes()
    ): Int {
        val lvl = armory.weaponLevel(weapon)
        val upgradeBonus = when (weapon) {
            WeaponType.REVOLVER, WeaponType.RPG7 -> 0
            WeaponType.REMINGTON_870, WeaponType.SPAS_12, WeaponType.BARRETT_M82 -> (lvl - 1)
            WeaponType.MINIGUN -> (lvl - 1) * 25
            WeaponType.M249 -> (lvl - 1) * 15
            WeaponType.P90 -> (lvl - 1) * 5
            else -> (lvl - 1) * 3
        }
        val baseWithUpgrade = weapon.magSize + upgradeBonus
        val gearPct = combinedGear.magCapacityBonusPct
        val gearMagBonus = if (gearPct > 0 && baseWithUpgrade > 1) {
            ceil(baseWithUpgrade * (gearPct / 100f)).toInt()
        } else {
            0
        }
        return baseWithUpgrade + gearMagBonus
    }

    fun effectiveBulletSpeed(
        weapon: WeaponType,
        combinedGear: GearAttributes
    ): Float {
        val gearMult = 1f + combinedGear.bulletVelocityBonusPct / 100f
        return weapon.bulletSpeed * gearMult
    }

    fun effectiveSpreadRad(
        weapon: WeaponType,
        combinedGear: GearAttributes
    ): Float {
        val reduction = (combinedGear.spreadReductionPct / 100f).coerceIn(0f, 0.72f)
        return weapon.spreadRad * (1f - reduction)
    }

    fun effectiveCritChance(
        weapon: WeaponType,
        levelBonus: PlayerLevelBonuses,
        combinedGear: GearAttributes
    ): Float {
        val baseCrit = when (weapon) {
            WeaponType.M14 -> 0.30f
            WeaponType.M4A1 -> 0.18f
            else -> 0f
        }
        return (baseCrit + (levelBonus.critChanceBonusPct + combinedGear.critChanceBonusPct) / 100f)
            .coerceIn(0f, MAX_CRIT_CHANCE)
    }

    fun effectiveCritMultiplier(
        weapon: WeaponType,
        levelBonus: PlayerLevelBonuses,
        combinedGear: GearAttributes
    ): Float {
        val base = when {
            weapon == WeaponType.M14 -> 1.80f
            weapon == WeaponType.M4A1 -> 1.60f
            combinedGear.critChanceBonusPct > 0 || levelBonus.critChanceBonusPct > 0f -> 1.60f
            else -> 1.50f
        }
        val bonus = (levelBonus.critDamageBonusPct + combinedGear.critDamageBonusPct) / 100f
        return (base + bonus).coerceIn(1.50f, 3.50f)
    }

    /**
     * Quick single-item power rating used for sorting and side-by-side comparison deltas.
     */
    fun itemPowerScore(item: GearItemInstance): Int {
        val a = GearCatalog.attributesFor(item)
        val statScore =
            a.weaponDamageBonusPct * 4.5f +
                a.critChanceBonusPct * 4.0f +
                a.critDamageBonusPct * 2.5f +
                a.fireRateBonusPct * 3.2f +
                a.reloadSpeedBonusPct * 2.4f +
                a.spreadReductionPct * 1.8f +
                a.maxArmorBonus * 1.15f +
                a.damageMitigationBonusPct * 6.5f +
                a.magCapacityBonusPct * 1.5f +
                a.maxHpBonus * 0.9f +
                a.weaponRangeBonusPct * 1.6f +
                a.bonusGrenades * 18f +
                a.moveSpeedBonusPct * 2.6f +
                a.dashCooldownReductionPct * 2.1f +
                a.bulletVelocityBonusPct * 1.3f +
                a.hpRegenBonusPerSec * 14f
        val tierBonus = item.rarity.tier * 22 + (item.safeLevel - 1) * 6
        return (statScore + tierBonus).roundToInt().coerceAtLeast(1)
    }
}
