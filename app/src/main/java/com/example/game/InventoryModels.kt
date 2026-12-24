package com.example.game

import androidx.compose.runtime.Immutable
import java.util.UUID

/**
 * The six canonical RHD inventory categories.
 * Every owned item has a unique [InventoryItemInstance.id] and an individual entry
 * without automatic stacking or merging of identical items.
 */
enum class InventoryCategory(
    val displayName: String,
    val shortCode: String
) {
    EQUIPMENT("EQUIPMENT", "EQP"),
    WEAPONS("WEAPONS", "WPN"),
    UPGRADE_MATERIALS("UPGRADE MATERIALS", "MAT"),
    RESOURCES("RESOURCES", "RES"),
    CONSUMABLES("CONSUMABLES", "CON"),
    COLLECTIBLES("COLLECTIBLES", "COL");

    companion object {
        fun fromStorageName(raw: String?): InventoryCategory? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.shortCode.equals(raw, ignoreCase = true) }
    }
}

enum class InventoryPropertyFilter(val label: String, val shortLabel: String) {
    ALL("ALL", "ALL"),
    EQUIPPED("EQUIPPED", "EQP"),
    LOCKED("LOCKED", "LCK"),
    UPGRADABLE("UPGRADABLE", "UPG"),
    FORGE_READY("FORGE READY", "FRG")
}

enum class InventorySortMode(val label: String, val shortLabel: String) {
    RARITY("RARITY", "RAR"),
    LEVEL("LEVEL", "LVL"),
    SET("SET", "SET"),
    NEWEST("NEWEST", "NEW"),
    NAME("NAME", "A-Z")
}

/**
 * Non-equipment catalog definitions for Upgrade Materials, Resources, and Collectibles.
 */
enum class InventorySupplyDef(
    val category: InventoryCategory,
    val displayName: String,
    val subtitle: String,
    val rarity: GearRarity,
    val salvageCredits: Int
) {
    // Upgrade Materials
    TACTICAL_ALLOY(
        category = InventoryCategory.UPGRADE_MATERIALS,
        displayName = "Tactical Alloy",
        subtitle = "Reinforced frame plating recovered from field gear",
        rarity = GearRarity.COMMON,
        salvageCredits = 12
    ),
    REACTIVE_FIBER(
        category = InventoryCategory.UPGRADE_MATERIALS,
        displayName = "Reactive Fiber",
        subtitle = "High-tensile tactical weave for armor conditioning",
        rarity = GearRarity.UNCOMMON,
        salvageCredits = 22
    ),
    PLASMA_CORE(
        category = InventoryCategory.UPGRADE_MATERIALS,
        displayName = "Plasma Core",
        subtitle = "Stabilized thermal capacitor used in high-tier upgrades",
        rarity = GearRarity.RARE,
        salvageCredits = 36
    ),
    QUANTUM_MATRIX(
        category = InventoryCategory.UPGRADE_MATERIALS,
        displayName = "Quantum Matrix",
        subtitle = "Micro-etched guidance lattice for precision calibration",
        rarity = GearRarity.EPIC,
        salvageCredits = 55
    ),
    AETHER_INGOT(
        category = InventoryCategory.UPGRADE_MATERIALS,
        displayName = "Aether Ingot",
        subtitle = "Dense experimental alloy salvaged from legendary rigs",
        rarity = GearRarity.LEGENDARY,
        salvageCredits = 85
    ),
    MYTHIC_SHARD(
        category = InventoryCategory.UPGRADE_MATERIALS,
        displayName = "Mythic Shard",
        subtitle = "Apex resonance crystal extracted from Mythic components",
        rarity = GearRarity.MYTHIC,
        salvageCredits = 140
    ),

    // Resources
    SALVAGE_SCRAP(
        category = InventoryCategory.RESOURCES,
        displayName = "Salvage Scrap",
        subtitle = "Reclaimed battlefield hardware and fast-swap fasteners",
        rarity = GearRarity.COMMON,
        salvageCredits = 10
    ),
    PRECISION_CELL(
        category = InventoryCategory.RESOURCES,
        displayName = "Precision Cell",
        subtitle = "Regulated power cell fueling field armory benches",
        rarity = GearRarity.UNCOMMON,
        salvageCredits = 18
    ),
    TACTICAL_CHIP(
        category = InventoryCategory.RESOURCES,
        displayName = "Tactical Chip",
        subtitle = "Encrypted telemetry module decrypted after combat clears",
        rarity = GearRarity.RARE,
        salvageCredits = 30
    ),
    ORBITAL_RELAY(
        category = InventoryCategory.RESOURCES,
        displayName = "Orbital Relay",
        subtitle = "Deep-sector uplink transponder salvaged from command units",
        rarity = GearRarity.EPIC,
        salvageCredits = 48
    ),

    // Collectibles
    SECTOR_DOG_TAG(
        category = InventoryCategory.COLLECTIBLES,
        displayName = "Sector Dog Tag",
        subtitle = "Stamped field insignia recovered from neutralized patrols",
        rarity = GearRarity.COMMON,
        salvageCredits = 15
    ),
    VANGUARD_MEDALLION(
        category = InventoryCategory.COLLECTIBLES,
        displayName = "Vanguard Medallion",
        subtitle = "Commemorative bronze crest awarded to frontline squads",
        rarity = GearRarity.UNCOMMON,
        salvageCredits = 28
    ),
    BOSS_EMBLEM(
        category = InventoryCategory.COLLECTIBLES,
        displayName = "Boss Command Emblem",
        subtitle = "Confirmed trophy taken from a defeated sector commander",
        rarity = GearRarity.RARE,
        salvageCredits = 50
    ),
    COMMANDER_SIGIL(
        category = InventoryCategory.COLLECTIBLES,
        displayName = "Commander Sigil",
        subtitle = "High-clearance war-room seal from elite strike zones",
        rarity = GearRarity.EPIC,
        salvageCredits = 80
    ),
    CHAPTER_RELIC(
        category = InventoryCategory.COLLECTIBLES,
        displayName = "Chapter Conquest Relic",
        subtitle = "Historic campaign artifact commemorating total chapter mastery",
        rarity = GearRarity.LEGENDARY,
        salvageCredits = 120
    ),
    APHELION_CORE_RELIC(
        category = InventoryCategory.COLLECTIBLES,
        displayName = "Aphelion Core Relic",
        subtitle = "Apex artifact recovered from supreme threat engagements",
        rarity = GearRarity.MYTHIC,
        salvageCredits = 200
    );

    companion object {
        fun fromKey(key: String?): InventorySupplyDef? =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) }

        fun materialForRarity(rarity: GearRarity): InventorySupplyDef = when (rarity) {
            GearRarity.COMMON -> TACTICAL_ALLOY
            GearRarity.UNCOMMON -> REACTIVE_FIBER
            GearRarity.RARE -> PLASMA_CORE
            GearRarity.EPIC -> QUANTUM_MATRIX
            GearRarity.LEGENDARY -> AETHER_INGOT
            GearRarity.MYTHIC -> MYTHIC_SHARD
        }
    }
}

/**
 * Individual unique-ID inventory entry across all six RHD inventory categories.
 * Identical items always remain distinct instances with distinct [id]s.
 */
@Immutable
data class InventoryItemInstance(
    val id: String,
    val category: InventoryCategory,
    val itemKey: String,
    val displayName: String,
    val subtitle: String = "",
    val rarity: GearRarity = GearRarity.COMMON,
    val level: Int = 1,
    val slot: GearSlot? = null,
    val setId: GearSetId? = null,
    val weaponType: WeaponType? = null,
    val armorKind: ArmorUpgradeKind? = null,
    val boostKind: HealthBoostKind? = null,
    val isLocked: Boolean = false,
    val createdAtMs: Long = 0L
) {
    fun toGearItemInstanceOrNull(): GearItemInstance? {
        val gSlot = slot ?: return null
        if (category != InventoryCategory.EQUIPMENT) return null
        return GearItemInstance(
            id = id,
            slot = gSlot,
            rarity = rarity,
            level = level.coerceIn(1, rarity.maxItemLevel),
            setId = setId ?: GearSetId.SENTINEL,
            isLocked = isLocked,
            createdAtMs = createdAtMs
        )
    }

    fun canSalvage(equippedIds: Map<GearSlot, String>, equippedWeapon: WeaponType): Boolean {
        if (isLocked) return false
        return when (category) {
            InventoryCategory.EQUIPMENT -> slot != null && equippedIds[slot] != id
            InventoryCategory.UPGRADE_MATERIALS,
            InventoryCategory.RESOURCES,
            InventoryCategory.COLLECTIBLES -> true
            InventoryCategory.WEAPONS -> weaponType != WeaponType.PISTOL && weaponType != equippedWeapon && false
            InventoryCategory.CONSUMABLES -> false
        }
    }
}

@Immutable
data class DismantleBatchPreview(
    val eligibleIds: List<String>,
    val skippedLockedCount: Int,
    val skippedEquippedCount: Int,
    val totalCredits: Int,
    val yieldedItems: List<InventoryItemInstance>
)

@Immutable
data class InventoryFilterPreferences(
    val selectedCategory: InventoryCategory = InventoryCategory.EQUIPMENT,
    val slotFilter: GearSlot? = null,
    val rarityFilter: GearRarity? = null,
    val setFilter: GearSetId? = null,
    val propertyFilter: InventoryPropertyFilter = InventoryPropertyFilter.ALL,
    val sortMode: InventorySortMode = InventorySortMode.RARITY
)

@Immutable
data class InventoryCategoryCounts(
    val equipment: Int = 0,
    val weapons: Int = 0,
    val upgradeMaterials: Int = 0,
    val resources: Int = 0,
    val consumables: Int = 0,
    val collectibles: Int = 0
) {
    val total: Int
        get() = equipment + weapons + upgradeMaterials + resources + consumables + collectibles

    fun countFor(category: InventoryCategory): Int = when (category) {
        InventoryCategory.EQUIPMENT -> equipment
        InventoryCategory.WEAPONS -> weapons
        InventoryCategory.UPGRADE_MATERIALS -> upgradeMaterials
        InventoryCategory.RESOURCES -> resources
        InventoryCategory.CONSUMABLES -> consumables
        InventoryCategory.COLLECTIBLES -> collectibles
    }

    fun withCountFor(category: InventoryCategory, count: Int): InventoryCategoryCounts {
        val safe = count.coerceAtLeast(0)
        return when (category) {
            InventoryCategory.EQUIPMENT -> copy(equipment = safe)
            InventoryCategory.WEAPONS -> copy(weapons = safe)
            InventoryCategory.UPGRADE_MATERIALS -> copy(upgradeMaterials = safe)
            InventoryCategory.RESOURCES -> copy(resources = safe)
            InventoryCategory.CONSUMABLES -> copy(consumables = safe)
            InventoryCategory.COLLECTIBLES -> copy(collectibles = safe)
        }
    }
}

@Immutable
data class InventoryCategoryPaginationState(
    val category: InventoryCategory,
    val items: List<InventoryItemInstance> = emptyList(),
    val hasMore: Boolean = false,
    val isLoadingInitial: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val initialized: Boolean = false,
    val querySignature: String = "",
    val totalMatchingCount: Int? = null
) {
    val isLoading: Boolean
        get() = isLoadingInitial || isLoadingMore
}

object InventoryCatalog {
    const val DEFAULT_PAGE_SIZE = 24

    fun newItemId(prefix: String = "inv"): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(14)}"

    fun fromGearItem(item: GearItemInstance): InventoryItemInstance = InventoryItemInstance(
        id = item.id,
        category = InventoryCategory.EQUIPMENT,
        itemKey = item.storageKey,
        displayName = EquipmentSetCatalog.setPieceTitle(item.setId, item.slot),
        subtitle = "${item.rarity.label} • ${item.slot.itemTitle}",
        rarity = item.rarity,
        level = item.safeLevel,
        slot = item.slot,
        setId = item.setId,
        isLocked = item.isLocked,
        createdAtMs = item.createdAtMs
    )

    fun createSupplyItem(
        def: InventorySupplyDef,
        id: String = newItemId(
            when (def.category) {
                InventoryCategory.UPGRADE_MATERIALS -> "mat"
                InventoryCategory.RESOURCES -> "res"
                InventoryCategory.COLLECTIBLES -> "col"
                else -> "sup"
            }
        ),
        isLocked: Boolean = false,
        createdAtMs: Long = System.currentTimeMillis()
    ): InventoryItemInstance = InventoryItemInstance(
        id = id,
        category = def.category,
        itemKey = def.name,
        displayName = def.displayName,
        subtitle = def.subtitle,
        rarity = def.rarity,
        level = 1,
        isLocked = isLocked,
        createdAtMs = createdAtMs
    )

    fun salvageCreditsForGear(item: GearItemInstance): Int =
        16 * item.rarity.tier + (item.safeLevel - 1) * 7

    fun salvageCreditsForSupply(item: InventoryItemInstance): Int =
        InventorySupplyDef.fromKey(item.itemKey)?.salvageCredits ?: (10 * item.rarity.tier)

    fun previewGearDismantle(
        allGear: List<GearItemInstance>,
        equippedIds: Map<GearSlot, String>,
        selectedIds: Collection<String>,
        idPrefix: String = "mat_slv"
    ): DismantleBatchPreview {
        val uniqueIds = selectedIds.distinct()
        var lockedSkipped = 0
        var equippedSkipped = 0
        val eligibleItems = mutableListOf<GearItemInstance>()
        for (id in uniqueIds) {
            val item = allGear.firstOrNull { it.id == id } ?: continue
            when {
                equippedIds[item.slot] == item.id -> equippedSkipped++
                item.isLocked -> lockedSkipped++
                else -> eligibleItems += item
            }
        }
        var totalCredits = 0
        val yielded = mutableListOf<InventoryItemInstance>()
        val now = System.currentTimeMillis()
        for (item in eligibleItems) {
            totalCredits += salvageCreditsForGear(item)
            val matDef = InventorySupplyDef.materialForRarity(item.rarity)
            yielded += createSupplyItem(
                def = matDef,
                id = newItemId(idPrefix),
                createdAtMs = now
            )
            if (item.rarity.tier >= GearRarity.RARE.tier) {
                yielded += createSupplyItem(
                    def = InventorySupplyDef.SALVAGE_SCRAP,
                    id = newItemId("res_slv"),
                    createdAtMs = now
                )
            }
        }
        return DismantleBatchPreview(
            eligibleIds = eligibleItems.map { it.id },
            skippedLockedCount = lockedSkipped,
            skippedEquippedCount = equippedSkipped,
            totalCredits = totalCredits,
            yieldedItems = yielded
        )
    }

    fun buildQuerySignature(
        userId: String,
        category: InventoryCategory,
        filterPrefs: InventoryFilterPreferences,
        searchQuery: String
    ): String {
        val normQuery = searchQuery.trim().lowercase()
        val slotKey = if (category == InventoryCategory.EQUIPMENT) filterPrefs.slotFilter?.name.orEmpty() else ""
        val setKey = if (category == InventoryCategory.EQUIPMENT) filterPrefs.setFilter?.name.orEmpty() else ""
        return listOf(
            userId,
            category.name,
            normQuery,
            slotKey,
            filterPrefs.rarityFilter?.name.orEmpty(),
            setKey,
            filterPrefs.propertyFilter.name,
            filterPrefs.sortMode.name
        ).joinToString("|")
    }

    fun hasActiveFilterOrSearch(
        category: InventoryCategory,
        filterPrefs: InventoryFilterPreferences,
        searchQuery: String
    ): Boolean {
        if (searchQuery.trim().isNotEmpty()) return true
        if (filterPrefs.rarityFilter != null) return true
        if (filterPrefs.propertyFilter != InventoryPropertyFilter.ALL) return true
        if (category == InventoryCategory.EQUIPMENT && (filterPrefs.slotFilter != null || filterPrefs.setFilter != null)) {
            return true
        }
        return false
    }

    fun buildWeaponInventoryItems(armory: ArmoryState): List<InventoryItemInstance> =
        armory.ownedWeaponsList().map { weapon ->
            val wLvl = armory.weaponLevel(weapon)
            val derivedRarity = when {
                wLvl >= 5 || weapon == WeaponType.MINIGUN || weapon == WeaponType.RPG7 -> GearRarity.LEGENDARY
                wLvl >= 4 || weapon == WeaponType.BARRETT_M82 || weapon == WeaponType.M249 -> GearRarity.EPIC
                wLvl >= 3 || weapon == WeaponType.M14 || weapon == WeaponType.FAMAS || weapon == WeaponType.M4A1 -> GearRarity.RARE
                wLvl >= 2 || weapon.unlockCost > 0 -> GearRarity.UNCOMMON
                else -> GearRarity.COMMON
            }
            val wId = "wpn_${weapon.name.lowercase()}"
            InventoryItemInstance(
                id = wId,
                category = InventoryCategory.WEAPONS,
                itemKey = weapon.name,
                displayName = weapon.displayName,
                subtitle = "${weapon.roleLabel} • LV.$wLvl/${ArmoryState.MAX_WEAPON_LEVEL}",
                rarity = derivedRarity,
                level = wLvl,
                weaponType = weapon,
                isLocked = wId in armory.lockedItemIds
            )
        }

    fun buildReserveConsumableItems(
        armory: ArmoryState,
        existingExplicitConsumables: Collection<InventoryItemInstance> = armory.vaultItems
    ): List<InventoryItemInstance> {
        val out = mutableListOf<InventoryItemInstance>()
        val consumableKinds = listOf(
            HealthBoostKind.AUTO_MEDKIT to armory.boostCount(HealthBoostKind.AUTO_MEDKIT),
            HealthBoostKind.NANO_SHIELD_PACK to armory.boostCount(HealthBoostKind.NANO_SHIELD_PACK),
            HealthBoostKind.OVERCHARGE_CELL to armory.boostCount(HealthBoostKind.OVERCHARGE_CELL)
        )
        for ((kind, count) in consumableKinds) {
            val alreadyTracked = existingExplicitConsumables.count {
                it.category == InventoryCategory.CONSUMABLES && it.itemKey == kind.name
            }
            val missing = (count - alreadyTracked).coerceAtLeast(0)
            repeat(missing) { idx ->
                val cid = "con_${kind.name.lowercase()}_${alreadyTracked + idx + 1}"
                val rarity = when (kind) {
                    HealthBoostKind.OVERCHARGE_CELL -> GearRarity.RARE
                    HealthBoostKind.NANO_SHIELD_PACK -> GearRarity.UNCOMMON
                    else -> GearRarity.COMMON
                }
                out += InventoryItemInstance(
                    id = cid,
                    category = InventoryCategory.CONSUMABLES,
                    itemKey = kind.name,
                    displayName = kind.title,
                    subtitle = kind.subtitle,
                    rarity = rarity,
                    level = 1,
                    boostKind = kind,
                    isLocked = cid in armory.lockedItemIds
                )
            }
        }
        return out
    }

    fun buildPermanentModuleItems(armory: ArmoryState): List<InventoryItemInstance> {
        val out = mutableListOf<InventoryItemInstance>()
        for (armor in armory.purchasedArmorList()) {
            val lvl = armory.armorLevel(armor)
            val aid = "arm_${armor.name.lowercase()}"
            out += InventoryItemInstance(
                id = aid,
                category = InventoryCategory.UPGRADE_MATERIALS,
                itemKey = armor.name,
                displayName = armor.title,
                subtitle = "Defense Module • Tier $lvl/${armor.maxLevel}",
                rarity = GearRarity.entries[lvl.coerceIn(0, GearRarity.entries.lastIndex)],
                level = lvl,
                armorKind = armor,
                isLocked = true
            )
        }
        for (boost in armory.purchasedPermanentBoostsList()) {
            val lvl = armory.boostLevel(boost)
            val bid = "bst_${boost.name.lowercase()}"
            out += InventoryItemInstance(
                id = bid,
                category = InventoryCategory.UPGRADE_MATERIALS,
                itemKey = boost.name,
                displayName = boost.title,
                subtitle = "Permanent Bio-Module • Tier $lvl/${boost.maxCount}",
                rarity = GearRarity.entries[lvl.coerceIn(0, GearRarity.entries.lastIndex)],
                level = lvl,
                boostKind = boost,
                isLocked = true
            )
        }
        return out
    }

    fun buildLocalCategoryItems(
        armory: ArmoryState,
        category: InventoryCategory
    ): List<InventoryItemInstance> {
        val seen = mutableSetOf<String>()
        val out = mutableListOf<InventoryItemInstance>()
        fun addUnique(entry: InventoryItemInstance) {
            val effectiveLocked = entry.isLocked || entry.id in armory.lockedItemIds
            if (seen.add(entry.id)) {
                out += if (effectiveLocked == entry.isLocked) entry else entry.copy(isLocked = true)
            }
        }
        when (category) {
            InventoryCategory.EQUIPMENT -> {
                for (gear in armory.resolvedGearItems()) {
                    addUnique(fromGearItem(gear))
                }
            }
            InventoryCategory.WEAPONS -> {
                for (w in buildWeaponInventoryItems(armory)) {
                    addUnique(w)
                }
            }
            InventoryCategory.UPGRADE_MATERIALS -> {
                for (v in armory.vaultItems) {
                    if (v.category == InventoryCategory.UPGRADE_MATERIALS) addUnique(v)
                }
                for (m in buildPermanentModuleItems(armory)) {
                    addUnique(m)
                }
            }
            InventoryCategory.CONSUMABLES -> {
                val explicit = armory.vaultItems.filter { it.category == InventoryCategory.CONSUMABLES }
                for (v in explicit) {
                    addUnique(v)
                }
                for (c in buildReserveConsumableItems(armory, explicit)) {
                    addUnique(c)
                }
            }
            InventoryCategory.RESOURCES,
            InventoryCategory.COLLECTIBLES -> {
                for (v in armory.vaultItems) {
                    if (v.category == category) addUnique(v)
                }
            }
        }
        return out
    }

    fun matchesFilter(
        item: InventoryItemInstance,
        category: InventoryCategory,
        filterPrefs: InventoryFilterPreferences,
        searchQuery: String,
        armory: ArmoryState,
        equippedIds: Map<GearSlot, String> = armory.resolvedEquippedGearIds(),
        forgeReadyUnlockedCounts: Map<Pair<GearSlot, GearRarity>, Int>? = null
    ): Boolean {
        if (item.category != category) return false
        val trimmedQuery = searchQuery.trim().lowercase()
        val rarityOk = filterPrefs.rarityFilter == null || item.rarity == filterPrefs.rarityFilter
        if (!rarityOk) return false
        val effectiveLocked = item.isLocked || item.id in armory.lockedItemIds

        return if (category == InventoryCategory.EQUIPMENT) {
            val gSlot = item.slot ?: return false
            val gSet = item.setId ?: GearSetId.SENTINEL
            val slotOk = filterPrefs.slotFilter == null || gSlot == filterPrefs.slotFilter
            val setOk = filterPrefs.setFilter == null || gSet == filterPrefs.setFilter
            val queryOk = trimmedQuery.isEmpty() ||
                item.displayName.lowercase().contains(trimmedQuery) ||
                gSlot.displayName.lowercase().contains(trimmedQuery) ||
                item.rarity.label.lowercase().contains(trimmedQuery) ||
                gSet.displayName.lowercase().contains(trimmedQuery) ||
                item.id.lowercase().contains(trimmedQuery)
            val propOk = when (filterPrefs.propertyFilter) {
                InventoryPropertyFilter.ALL -> true
                InventoryPropertyFilter.EQUIPPED -> equippedIds[gSlot] == item.id
                InventoryPropertyFilter.LOCKED -> effectiveLocked
                InventoryPropertyFilter.UPGRADABLE -> item.toGearItemInstanceOrNull()?.let {
                    ProgressionSystem.quoteGearUpgrade(it, armory.playerLevel, armory.credits, armory.gems).eligible
                } ?: false
                InventoryPropertyFilter.FORGE_READY -> {
                    if (effectiveLocked || item.rarity.nextTier() == null) {
                        false
                    } else {
                        val unlockedCount = forgeReadyUnlockedCounts?.get(gSlot to item.rarity)
                            ?: armory.gearCount(gSlot, item.rarity)
                        unlockedCount >= GearCatalog.COMBINE_REQUIRED_COUNT
                    }
                }
            }
            slotOk && setOk && queryOk && propOk
        } else {
            val isEq = item.weaponType != null && item.weaponType == armory.equippedWeapon
            val queryOk = trimmedQuery.isEmpty() ||
                item.displayName.lowercase().contains(trimmedQuery) ||
                item.subtitle.lowercase().contains(trimmedQuery) ||
                item.itemKey.lowercase().contains(trimmedQuery) ||
                item.rarity.label.lowercase().contains(trimmedQuery) ||
                item.id.lowercase().contains(trimmedQuery)
            val propOk = when (filterPrefs.propertyFilter) {
                InventoryPropertyFilter.ALL -> true
                InventoryPropertyFilter.EQUIPPED -> isEq
                InventoryPropertyFilter.LOCKED -> effectiveLocked
                InventoryPropertyFilter.UPGRADABLE -> item.weaponType != null &&
                    armory.weaponUpgradeCost(item.weaponType) != null
                InventoryPropertyFilter.FORGE_READY -> false
            }
            queryOk && propOk
        }
    }

    fun sortInventoryItems(
        items: List<InventoryItemInstance>,
        category: InventoryCategory,
        sortMode: InventorySortMode,
        armory: ArmoryState,
        equippedIds: Map<GearSlot, String> = armory.resolvedEquippedGearIds()
    ): List<InventoryItemInstance> {
        if (items.size <= 1) return items
        return if (category == InventoryCategory.EQUIPMENT) {
            when (sortMode) {
                InventorySortMode.RARITY -> items.sortedWith(
                    compareByDescending<InventoryItemInstance> { it.slot != null && it.id == equippedIds[it.slot] }
                        .thenByDescending { it.rarity.tier }
                        .thenByDescending { it.level }
                        .thenBy { it.slot?.ordinal ?: Int.MAX_VALUE }
                        .thenBy { it.id }
                )
                InventorySortMode.LEVEL -> items.sortedWith(
                    compareByDescending<InventoryItemInstance> { it.level }
                        .thenByDescending { it.rarity.tier }
                        .thenBy { it.slot?.ordinal ?: Int.MAX_VALUE }
                        .thenBy { it.id }
                )
                InventorySortMode.SET -> items.sortedWith(
                    compareBy<InventoryItemInstance> { (it.setId ?: GearSetId.SENTINEL).ordinal }
                        .thenBy { it.slot?.ordinal ?: Int.MAX_VALUE }
                        .thenByDescending { it.rarity.tier }
                        .thenByDescending { it.level }
                        .thenBy { it.id }
                )
                InventorySortMode.NEWEST -> items.sortedWith(
                    compareByDescending<InventoryItemInstance> { it.createdAtMs }
                        .thenByDescending { it.rarity.tier }
                        .thenByDescending { it.id }
                )
                InventorySortMode.NAME -> items.sortedWith(
                    compareBy<InventoryItemInstance> { it.displayName }
                        .thenByDescending { it.rarity.tier }
                        .thenByDescending { it.level }
                        .thenBy { it.id }
                )
            }
        } else {
            when (sortMode) {
                InventorySortMode.RARITY -> items.sortedWith(
                    compareByDescending<InventoryItemInstance> { it.weaponType != null && it.weaponType == armory.equippedWeapon }
                        .thenByDescending { it.rarity.tier }
                        .thenByDescending { it.level }
                        .thenBy { it.displayName }
                        .thenBy { it.id }
                )
                InventorySortMode.LEVEL -> items.sortedWith(
                    compareByDescending<InventoryItemInstance> { it.level }
                        .thenByDescending { it.rarity.tier }
                        .thenBy { it.displayName }
                        .thenBy { it.id }
                )
                InventorySortMode.NEWEST -> items.sortedWith(
                    compareByDescending<InventoryItemInstance> { it.createdAtMs }
                        .thenByDescending { it.rarity.tier }
                        .thenByDescending { it.id }
                )
                InventorySortMode.NAME, InventorySortMode.SET -> items.sortedWith(
                    compareBy<InventoryItemInstance> { it.displayName }
                        .thenByDescending { it.rarity.tier }
                        .thenBy { it.id }
                )
            }
        }
    }

    /**
     * Expands all owned items across the 6 canonical categories into unique-ID [InventoryItemInstance]s.
     * Identical weapons/consumables/materials/resources/collectibles/gear never auto-stack.
     */
    fun resolveAllInventoryItems(armory: ArmoryState): List<InventoryItemInstance> {
        val out = mutableListOf<InventoryItemInstance>()
        val seenIds = mutableSetOf<String>()

        fun addUnique(entry: InventoryItemInstance) {
            if (seenIds.add(entry.id)) {
                out += entry
            }
        }

        // 1. Equipment (5 armor/ring slots)
        for (gear in armory.resolvedGearItems()) {
            addUnique(fromGearItem(gear))
        }

        // 2. Weapons (separate category, each owned weapon has a deterministic unique instance ID)
        for (weaponEntry in buildWeaponInventoryItems(armory)) {
            addUnique(weaponEntry)
        }

        // 3. Explicit vault items (Upgrade Materials, Resources, Collectibles, plus any explicitly tracked consumables)
        for (vaultItem in armory.vaultItems) {
            val lockedState = vaultItem.isLocked || (vaultItem.id in armory.lockedItemIds)
            addUnique(vaultItem.copy(isLocked = lockedState))
        }

        // 4. Consumables from active combat reserve counters (expanded individually with unique IDs, zero auto-stacking)
        for (consumable in buildReserveConsumableItems(armory, out)) {
            addUnique(consumable)
        }

        // 5. Permanent tactical armor/boost modules also surfaced cleanly under Upgrade Materials / Defense if unlocked
        for (module in buildPermanentModuleItems(armory)) {
            addUnique(module)
        }

        return out
    }

    fun categoryCounts(items: Collection<InventoryItemInstance>): InventoryCategoryCounts {
        var eqp = 0
        var wpn = 0
        var mat = 0
        var res = 0
        var con = 0
        var col = 0
        for (item in items) {
            when (item.category) {
                InventoryCategory.EQUIPMENT -> eqp++
                InventoryCategory.WEAPONS -> wpn++
                InventoryCategory.UPGRADE_MATERIALS -> mat++
                InventoryCategory.RESOURCES -> res++
                InventoryCategory.CONSUMABLES -> con++
                InventoryCategory.COLLECTIBLES -> col++
            }
        }
        return InventoryCategoryCounts(
            equipment = eqp,
            weapons = wpn,
            upgradeMaterials = mat,
            resources = res,
            consumables = con,
            collectibles = col
        )
    }

    fun encodeVaultItems(items: Collection<InventoryItemInstance>): String =
        items.sortedBy { it.id }.joinToString(",") { item ->
            val cleanName = item.displayName.replace("|", " ").replace(",", " ")
            val cleanSub = item.subtitle.replace("|", " ").replace(",", " ")
            listOf(
                item.id,
                item.category.name,
                item.itemKey,
                cleanName,
                item.rarity.name,
                item.level.toString(),
                if (item.isLocked) "1" else "0",
                item.createdAtMs.toString(),
                cleanSub
            ).joinToString("|")
        }

    fun decodeVaultItems(raw: String?): List<InventoryItemInstance> {
        if (raw.isNullOrBlank()) return emptyList()
        val seen = mutableSetOf<String>()
        val out = mutableListOf<InventoryItemInstance>()
        for (token in raw.split(',')) {
            if (token.isBlank()) continue
            val parts = token.split('|')
            if (parts.size < 6) continue
            val id = parts[0].trim()
            if (id.isEmpty() || !seen.add(id)) continue
            val cat = InventoryCategory.fromStorageName(parts[1]) ?: continue
            val key = parts[2].trim()
            val def = InventorySupplyDef.fromKey(key)
            val name = parts[3].ifBlank { def?.displayName ?: key }
            val rarity = GearRarity.fromStorageName(parts[4]) ?: def?.rarity ?: GearRarity.COMMON
            val level = (parts[5].toIntOrNull() ?: 1).coerceIn(1, rarity.maxItemLevel)
            val locked = parts.getOrNull(6) == "1"
            val createdMs = parts.getOrNull(7)?.toLongOrNull() ?: 0L
            val subtitle = parts.getOrNull(8)?.takeIf { it.isNotBlank() } ?: def?.subtitle.orEmpty()
            out += InventoryItemInstance(
                id = id,
                category = cat,
                itemKey = key,
                displayName = name,
                subtitle = subtitle,
                rarity = rarity,
                level = level,
                boostKind = if (cat == InventoryCategory.CONSUMABLES) {
                    HealthBoostKind.entries.firstOrNull { it.name == key }
                } else null,
                isLocked = locked,
                createdAtMs = createdMs
            )
        }
        return out
    }
}
