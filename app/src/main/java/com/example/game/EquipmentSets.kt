package com.example.game

import androidx.compose.runtime.Immutable

/**
 * The four complete RHD Equipment Sets (each spanning all 5 slots: GLOVES, CHEST, PANTS, BOOTS, RING).
 * Only equipped matching pieces count toward activating 2-, 3-, 4-, and 5-piece set bonuses.
 */
enum class GearSetId(
    val displayName: String,
    val shortTag: String,
    val roleLabel: String,
    val description: String,
    val accentHex: Long
) {
    VANGUARD(
        displayName = "Vanguard",
        shortTag = "VNG",
        roleLabel = "OFFENSIVE",
        description = "Assault firepower, rapid handling, and devastating critical strikes.",
        accentHex = 0xFFF59E0B
    ),
    AEGIS(
        displayName = "Aegis",
        shortTag = "AEG",
        roleLabel = "DEFENSIVE",
        description = "Reinforced armor plating, vitality, damage mitigation, and sustain.",
        accentHex = 0xFF38BDF8
    ),
    PHANTOM(
        displayName = "Phantom",
        shortTag = "PHN",
        roleLabel = "MOBILITY",
        description = "High-tempo maneuvering, faster dash recovery, and long-range precision.",
        accentHex = 0xFF10B981
    ),
    SENTINEL(
        displayName = "Sentinel",
        shortTag = "SNT",
        roleLabel = "BALANCED",
        description = "All-round tactical command balancing offense, defense, and ordnance.",
        accentHex = 0xFFA78BFA
    );

    companion object {
        fun fromStorageName(raw: String?): GearSetId =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.shortTag.equals(raw, ignoreCase = true) }
                ?: SENTINEL
    }
}

@Immutable
data class SetBonusTier(
    val requiredPieces: Int,
    val summary: String,
    val attributes: GearAttributes
)

@Immutable
data class EquipmentSetStatus(
    val setId: GearSetId,
    val equippedCount: Int,
    val ownedCount: Int,
    val ownedSlots: Set<GearSlot>,
    val equippedSlots: Set<GearSlot>,
    val tiers: List<SetBonusTier>,
    val activeBonuses: GearAttributes
) {
    val activeTierCount: Int get() = tiers.count { equippedCount >= it.requiredPieces }
    val highestActivePieceCount: Int
        get() = tiers.filter { equippedCount >= it.requiredPieces }.maxOfOrNull { it.requiredPieces } ?: 0
    val isComplete: Boolean get() = equippedCount >= GearSlot.entries.size
}

/**
 * Authoritative catalog defining the 4 complete Equipment Sets and their 2/3/4/5-piece bonuses.
 */
object EquipmentSetCatalog {
    val requiredThresholds: IntArray = intArrayOf(2, 3, 4, 5)

    fun setPieceTitle(setId: GearSetId, slot: GearSlot): String = when (setId) {
        GearSetId.VANGUARD -> when (slot) {
            GearSlot.GLOVES -> "Vanguard Grips"
            GearSlot.CHEST -> "Vanguard Rig"
            GearSlot.PANTS -> "Vanguard Greaves"
            GearSlot.BOOTS -> "Vanguard Treads"
            GearSlot.RING -> "Vanguard Signet"
        }
        GearSetId.AEGIS -> when (slot) {
            GearSlot.GLOVES -> "Aegis Gauntlets"
            GearSlot.CHEST -> "Aegis Cuirass"
            GearSlot.PANTS -> "Aegis Legplates"
            GearSlot.BOOTS -> "Aegis Sabatons"
            GearSlot.RING -> "Aegis Seal"
        }
        GearSetId.PHANTOM -> when (slot) {
            GearSlot.GLOVES -> "Phantom Wraps"
            GearSlot.CHEST -> "Phantom Harness"
            GearSlot.PANTS -> "Phantom Striders"
            GearSlot.BOOTS -> "Phantom Runners"
            GearSlot.RING -> "Phantom Loop"
        }
        GearSetId.SENTINEL -> when (slot) {
            GearSlot.GLOVES -> "Sentinel Gloves"
            GearSlot.CHEST -> "Sentinel Coat"
            GearSlot.PANTS -> "Sentinel Trousers"
            GearSlot.BOOTS -> "Sentinel Boots"
            GearSlot.RING -> "Sentinel Band"
        }
    }

    fun tiersFor(setId: GearSetId): List<SetBonusTier> = when (setId) {
        GearSetId.VANGUARD -> listOf(
            SetBonusTier(
                requiredPieces = 2,
                summary = "+8% Weapon DMG • +4% Crit Chance",
                attributes = GearAttributes(weaponDamageBonusPct = 8, critChanceBonusPct = 4)
            ),
            SetBonusTier(
                requiredPieces = 3,
                summary = "+12% Fire Rate • +15% Crit DMG",
                attributes = GearAttributes(fireRateBonusPct = 12, critDamageBonusPct = 15)
            ),
            SetBonusTier(
                requiredPieces = 4,
                summary = "+14% Weapon DMG • +10% Reload SPD",
                attributes = GearAttributes(weaponDamageBonusPct = 14, reloadSpeedBonusPct = 10)
            ),
            SetBonusTier(
                requiredPieces = 5,
                summary = "+20% Crit DMG • +10% Mag • +8% Velocity",
                attributes = GearAttributes(
                    critDamageBonusPct = 20,
                    magCapacityBonusPct = 10,
                    bulletVelocityBonusPct = 8
                )
            )
        )
        GearSetId.AEGIS -> listOf(
            SetBonusTier(
                requiredPieces = 2,
                summary = "+35 Max Armor • +4% Mitigation",
                attributes = GearAttributes(maxArmorBonus = 35, damageMitigationBonusPct = 4)
            ),
            SetBonusTier(
                requiredPieces = 3,
                summary = "+45 Max HP • +1.2/s HP Regen",
                attributes = GearAttributes(maxHpBonus = 45, hpRegenBonusPerSec = 1.2f)
            ),
            SetBonusTier(
                requiredPieces = 4,
                summary = "+65 Max Armor • +6% Mitigation • +1 Frag",
                attributes = GearAttributes(
                    maxArmorBonus = 65,
                    damageMitigationBonusPct = 6,
                    bonusGrenades = 1
                )
            ),
            SetBonusTier(
                requiredPieces = 5,
                summary = "+80 Max HP • +2.5/s Regen • +12% Reload",
                attributes = GearAttributes(
                    maxHpBonus = 80,
                    hpRegenBonusPerSec = 2.5f,
                    reloadSpeedBonusPct = 12
                )
            )
        )
        GearSetId.PHANTOM -> listOf(
            SetBonusTier(
                requiredPieces = 2,
                summary = "+7% Move SPD • -10% Dash CD",
                attributes = GearAttributes(moveSpeedBonusPct = 7, dashCooldownReductionPct = 10)
            ),
            SetBonusTier(
                requiredPieces = 3,
                summary = "-12% Spread • +10% Bullet Velocity",
                attributes = GearAttributes(spreadReductionPct = 12, bulletVelocityBonusPct = 10)
            ),
            SetBonusTier(
                requiredPieces = 4,
                summary = "+9% Move SPD • -12% Dash CD • +6% Crit",
                attributes = GearAttributes(
                    moveSpeedBonusPct = 9,
                    dashCooldownReductionPct = 12,
                    critChanceBonusPct = 6
                )
            ),
            SetBonusTier(
                requiredPieces = 5,
                summary = "+14% Range • +12% Fire Rate • +10% Crit DMG",
                attributes = GearAttributes(
                    weaponRangeBonusPct = 14,
                    fireRateBonusPct = 12,
                    critDamageBonusPct = 10
                )
            )
        )
        GearSetId.SENTINEL -> listOf(
            SetBonusTier(
                requiredPieces = 2,
                summary = "+25 HP • +20 Armor • +5% DMG",
                attributes = GearAttributes(
                    maxHpBonus = 25,
                    maxArmorBonus = 20,
                    weaponDamageBonusPct = 5
                )
            ),
            SetBonusTier(
                requiredPieces = 3,
                summary = "+8% Reload • +8% Range • +1 Frag",
                attributes = GearAttributes(
                    reloadSpeedBonusPct = 8,
                    weaponRangeBonusPct = 8,
                    bonusGrenades = 1
                )
            ),
            SetBonusTier(
                requiredPieces = 4,
                summary = "+4% Mitigation • +5% Move • +6% DMG",
                attributes = GearAttributes(
                    damageMitigationBonusPct = 4,
                    moveSpeedBonusPct = 5,
                    weaponDamageBonusPct = 6
                )
            ),
            SetBonusTier(
                requiredPieces = 5,
                summary = "+50 HP • +40 Armor • +5% Crit • +1.5/s Regen",
                attributes = GearAttributes(
                    maxHpBonus = 50,
                    maxArmorBonus = 40,
                    critChanceBonusPct = 5,
                    hpRegenBonusPerSec = 1.5f
                )
            )
        )
    }

    /** Computes active set bonus attributes strictly from currently equipped pieces. */
    fun aggregateActiveSetBonuses(equippedItems: Collection<GearItemInstance>): GearAttributes {
        if (equippedItems.isEmpty()) return GearAttributes()
        val countsBySet = equippedItems
            .distinctBy { it.slot }
            .groupingBy { it.setId }
            .eachCount()
        var total = GearAttributes()
        for ((setId, count) in countsBySet) {
            if (count < 2) continue
            for (tier in tiersFor(setId)) {
                if (count >= tier.requiredPieces) {
                    total += tier.attributes
                }
            }
        }
        return total
    }

    /** Builds full UI & progression status across all 4 equipment sets. */
    fun evaluateAllSets(
        allOwnedItems: Collection<GearItemInstance>,
        equippedItems: Collection<GearItemInstance>
    ): List<EquipmentSetStatus> = GearSetId.entries.map { setId ->
        val ownedOfSet = allOwnedItems.filter { it.setId == setId }
        val equippedOfSet = equippedItems.filter { it.setId == setId }
        val ownedSlots = ownedOfSet.map { it.slot }.toSet()
        val equippedSlots = equippedOfSet.map { it.slot }.toSet()
        val eqCount = equippedSlots.size
        val tiers = tiersFor(setId)
        var active = GearAttributes()
        for (tier in tiers) {
            if (eqCount >= tier.requiredPieces) {
                active += tier.attributes
            }
        }
        EquipmentSetStatus(
            setId = setId,
            equippedCount = eqCount,
            ownedCount = ownedSlots.size,
            ownedSlots = ownedSlots,
            equippedSlots = equippedSlots,
            tiers = tiers,
            activeBonuses = active
        )
    }
}
