package com.example.game

import androidx.compose.runtime.Immutable
import java.security.SecureRandom

enum class RewardReason {
    MISSION_CHECKPOINT,
    STAGE_CLEAR,
    MISSION_END,
    CHAPTER_MILESTONE
}

enum class ArmoryActionType {
    UNLOCK_WEAPON,
    UPGRADE_WEAPON,
    UPGRADE_ARMOR,
    BUY_PERMANENT_BOOST,
    BUY_CONSUMABLE,
    BUY_GEAR,
    UPGRADE_GEAR,
    BUY_SET_CRATE
}

object PlayerIdGenerator {
    private const val ALPHABET = "0123456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private val ID_REGEX = Regex("^RHD-[A-Z0-9]{8}$")
    private val rng = SecureRandom()

    fun generate(): String {
        val sb = StringBuilder(12)
        sb.append("RHD-")
        repeat(8) {
            sb.append(ALPHABET[rng.nextInt(ALPHABET.length)])
        }
        return sb.toString()
    }

    fun isValidFormat(playerId: String?): Boolean =
        playerId != null && ID_REGEX.matches(playerId)
}

@Immutable
data class UserPlayerProfile(
    val userId: String,
    val playerId: String = "",
    val credits: Int = ProgressionSystem.STARTING_CREDITS,
    val gems: Int = ProgressionSystem.STARTING_GEMS,
    val totalLifetimeXp: Long = 0L,
    val totalLevelsGained: Int = 0,
    val claimedChapterMilestones: Set<Int> = emptySet(),
    val unlockedWeapons: Set<String> = setOf(WeaponType.PISTOL.name),
    val equippedWeapon: WeaponType = WeaponType.PISTOL,
    val weaponLevels: Map<String, Int> = mapOf(WeaponType.PISTOL.name to 1),
    val armorLevels: Map<String, Int> = emptyMap(),
    val permanentBoostLevels: Map<String, Int> = emptyMap(),
    val reserveMedPacks: Int = 0,
    val nanoArmorBoosts: Int = 0,
    val overchargeCells: Int = 0,
    val gearInventory: Map<String, Int> = emptyMap(),
    val equippedGear: Map<GearSlot, GearRarity> = emptyMap(),
    val gearItems: List<GearItemInstance> = emptyList(),
    val equippedGearIds: Map<GearSlot, String> = emptyMap(),
    val vaultItems: List<InventoryItemInstance> = emptyList(),
    val vaultInventoryMigrated: Boolean = false,
    val lockedItemIds: Set<String> = emptySet(),
    val unlockedGlobalStage: Int = 0,
    val stageStars: Map<Int, Int> = emptyMap(),
    val bestScore: Int = 0,
    val bestWave: Int = 1,
    val totalPlaytimeSeconds: Long = 0L,
    val totalWins: Int = 0,
    val totalLosses: Int = 0,
    val settings: ClientUiSettings? = null,
    val lastRewardTxnId: String = "NONE",
    val lastPurchaseTxnId: String = "NONE",
    val lastCraftTxnId: String = "NONE"
) {
    val progressionState: ProgressionState
        get() = ProgressionSystem.stateFromLifetimeXp(totalLifetimeXp, totalLevelsGained)
    val playerLevel: Int get() = progressionState.level
    val stagesCleared: Int get() = stageStars.count { it.value > 0 }
    val totalStars: Int get() = stageStars.values.sum()
    val totalMatches: Int get() = totalWins + totalLosses
    val winRatePercent: Int get() = if (totalMatches > 0) {
        ((totalWins.toFloat() / totalMatches.toFloat()) * 100f).toInt().coerceIn(0, 100)
    } else {
        0
    }

    fun toArmoryState(): ArmoryState {
        val safeEquipped = if (unlockedWeapons.contains(equippedWeapon.name)) {
            equippedWeapon
        } else {
            WeaponType.PISTOL
        }
        val cleanGearInv = GearCatalog.normalizeInventoryMap(gearInventory)
        val cleanEquippedGear = equippedGear.filter { (slot, rarity) ->
            (cleanGearInv[GearCatalog.itemKey(slot, rarity)] ?: 0) >= 1
        }
        val (migratedItems, migratedEqIds) = if (gearItems.isNotEmpty() || cleanGearInv.isNotEmpty()) {
            GearCatalog.migrateLegacyToInstances(
                legacyInventory = cleanGearInv,
                legacyEquipped = cleanEquippedGear,
                existingItems = gearItems,
                existingEquippedIds = equippedGearIds
            )
        } else {
            emptyList<GearItemInstance>() to emptyMap()
        }
        val mergedLocked = buildSet {
            addAll(lockedItemIds)
            migratedItems.filter { it.isLocked }.forEach { add(it.id) }
            vaultItems.filter { it.isLocked }.forEach { add(it.id) }
        }
        val syncedItems = if (mergedLocked.isEmpty()) {
            migratedItems
        } else {
            migratedItems.map { if (it.id in mergedLocked) it.copy(isLocked = true) else it }
        }
        val syncedVault = if (mergedLocked.isEmpty()) {
            vaultItems
        } else {
            vaultItems.map { if (it.id in mergedLocked) it.copy(isLocked = true) else it }
        }
        val syncedInv = cleanGearInv.toMutableMap()
        for ((k, count) in GearCatalog.countsFromInstances(syncedItems)) {
            syncedInv[k] = maxOf(syncedInv[k] ?: 0, count)
        }
        val syncedEq = cleanEquippedGear.toMutableMap()
        for ((slot, id) in migratedEqIds) {
            syncedItems.firstOrNull { it.id == id && it.slot == slot }?.let { syncedEq[slot] = it.rarity }
        }
        return ArmoryState(
            credits = credits.coerceIn(0, ProgressionSystem.MAX_CREDITS),
            gems = gems.coerceIn(0, ProgressionSystem.MAX_GEMS),
            totalLifetimeXp = totalLifetimeXp.coerceIn(0L, ProgressionSystem.MAX_LIFETIME_XP),
            totalLevelsGained = totalLevelsGained.coerceAtLeast(0),
            claimedChapterMilestones = claimedChapterMilestones.filter { it in 0 until CampaignData.CHAPTER_COUNT }.toSet(),
            unlockedWeapons = unlockedWeapons + WeaponType.PISTOL.name,
            equippedWeapon = safeEquipped,
            weaponLevels = weaponLevels.ifEmpty { mapOf(WeaponType.PISTOL.name to 1) },
            armorLevels = armorLevels,
            permanentBoostLevels = permanentBoostLevels,
            reserveMedPacks = reserveMedPacks.coerceIn(0, HealthBoostKind.AUTO_MEDKIT.maxCount),
            nanoArmorBoosts = nanoArmorBoosts.coerceIn(0, HealthBoostKind.NANO_SHIELD_PACK.maxCount),
            overchargeCells = overchargeCells.coerceIn(0, HealthBoostKind.OVERCHARGE_CELL.maxCount),
            gearInventory = syncedInv,
            equippedGear = syncedEq,
            gearItems = syncedItems,
            equippedGearIds = migratedEqIds,
            vaultItems = syncedVault,
            vaultInventoryMigrated = vaultInventoryMigrated,
            lockedItemIds = mergedLocked
        )
    }

}
