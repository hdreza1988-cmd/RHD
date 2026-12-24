package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.game.*
import com.example.ui.theme.*

@Composable
fun EquipmentOverlay(
    armory: ArmoryState,
    inMissionPause: Boolean,
    stageStars: Map<Int, Int> = emptyMap(),
    isAccount: Boolean = false,
    isLocalTestMode: Boolean = false,
    onEquipWeapon: (WeaponType) -> Unit,
    onEquipGear: (GearSlot, GearRarity?) -> Unit,
    onEquipGearItem: (String?) -> Unit = {},
    onUpgradeGearItem: (String) -> Unit = {},
    onCombineGear: (GearSlot, GearRarity) -> Unit,
    onCombineGearInstances: (GearSlot, GearRarity, List<String>) -> Unit = { s, r, _ -> onCombineGear(s, r) },
    onClaimChapterMilestone: (Int) -> Unit = {},
    onSignIn: () -> Unit = {},
    onOpenStore: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    inventoryFilterPrefs: InventoryFilterPreferences = InventoryFilterPreferences(),
    visibleInventoryLimit: Int = InventoryCatalog.DEFAULT_PAGE_SIZE,
    onUpdateInventoryFilterPrefs: ((InventoryFilterPreferences) -> InventoryFilterPreferences) -> Unit = {},
    onLoadMoreInventoryItems: (Int) -> Unit = {},
    onToggleItemsLock: (Collection<String>, Boolean) -> Unit = { _, _ -> },
    onDismantleItems: (Collection<String>) -> Unit = {},
    onUpgradeWeapon: ((WeaponType) -> Unit)? = null,
    onUpgradeArmor: ((ArmorUpgradeKind) -> Unit)? = null,
    onBuyHealthBoost: ((HealthBoostKind) -> Unit)? = null,
    inventoryPages: Map<InventoryCategory, InventoryCategoryPaginationState> = emptyMap(),
    inventoryCategoryCounts: InventoryCategoryCounts? = null,
    inventorySearchQuery: String? = null,
    onInventorySearchQueryChange: ((String) -> Unit)? = null,
    onEnsureInventoryCategoryLoaded: ((InventoryCategory) -> Unit)? = null,
    onLoadMoreInventoryPage: ((InventoryCategory) -> Unit)? = null,
    onRetryInventoryPage: ((InventoryCategory) -> Unit)? = null
) {
    var selectedTab by remember { mutableStateOf(EquipmentHubTab.GEAR) }
    var localPrefs by remember(inventoryFilterPrefs) { mutableStateOf(inventoryFilterPrefs) }
    var localVisibleLimit by remember(visibleInventoryLimit) { mutableStateOf(visibleInventoryLimit) }
    var searchQuery by remember { mutableStateOf("") }
    val effectiveSearchQuery = inventorySearchQuery ?: searchQuery
    val usesExternalPagination = inventoryPages.isNotEmpty() || onLoadMoreInventoryPage != null || onEnsureInventoryCategoryLoaded != null
    var filtersExpanded by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }

    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedBatchIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var slotPickerTarget by remember { mutableStateOf<GearSlot?>(null) }
    var inspectedGearItem by remember { mutableStateOf<GearItemInstance?>(null) }
    var inspectedVaultItem by remember { mutableStateOf<InventoryItemInstance?>(null) }
    var upgradeTarget by remember { mutableStateOf<GearItemInstance?>(null) }
    var combineTarget by remember { mutableStateOf<Pair<GearSlot, GearRarity>?>(null) }
    var dismantlePreview by remember { mutableStateOf<DismantleBatchPreview?>(null) }

    fun updateFilters(transform: (InventoryFilterPreferences) -> InventoryFilterPreferences) {
        val next = transform(localPrefs)
        if (next != localPrefs) {
            localPrefs = next
            localVisibleLimit = InventoryCatalog.DEFAULT_PAGE_SIZE
            selectedBatchIds = emptySet()
            onUpdateInventoryFilterPrefs(transform)
        }
    }

    val selectedCategory = localPrefs.selectedCategory
    val selectedGearSlotFilter = localPrefs.slotFilter
    val selectedRarityFilter = localPrefs.rarityFilter
    val selectedSetFilter = localPrefs.setFilter
    val selectedPropertyFilter = localPrefs.propertyFilter
    val sortMode = localPrefs.sortMode
    val legacySortMode = when (sortMode) {
        InventorySortMode.LEVEL -> GearSortMode.LEVEL
        InventorySortMode.SET -> GearSortMode.SET
        else -> GearSortMode.RARITY
    }
    val effectiveVisibleLimit = maxOf(visibleInventoryLimit, localVisibleLimit)

    val ownedWeapons = armory.ownedWeaponsList()
    val readyToCombine = armory.readyToCombineList()
    val allItems = armory.resolvedGearItems()
    val allVaultEntries = remember(
        usesExternalPagination,
        inventoryCategoryCounts,
        armory.gearItems,
        armory.equippedGearIds,
        armory.gearInventory,
        armory.equippedGear,
        armory.unlockedWeapons,
        armory.weaponLevels,
        armory.armorLevels,
        armory.permanentBoostLevels,
        armory.reserveMedPacks,
        armory.nanoArmorBoosts,
        armory.overchargeCells,
        armory.vaultItems,
        armory.lockedItemIds
    ) {
        if (usesExternalPagination && inventoryCategoryCounts != null) {
            emptyList()
        } else {
            armory.allInventoryItems()
        }
    }
    val categoryCounts = remember(inventoryCategoryCounts, allVaultEntries) {
        inventoryCategoryCounts ?: InventoryCatalog.categoryCounts(allVaultEntries)
    }
    val activePageState = if (usesExternalPagination) inventoryPages[selectedCategory] else null

    LaunchedEffect(selectedTab, selectedCategory, onEnsureInventoryCategoryLoaded) {
        if (selectedTab == EquipmentHubTab.VAULT && onEnsureInventoryCategoryLoaded != null) {
            onEnsureInventoryCategoryLoaded(selectedCategory)
        }
    }

    val equippedIds = armory.resolvedEquippedGearIds()
    val equippedCount = armory.equippedGearItems().size
    val activeSetTiers = remember(armory.gearItems, armory.equippedGearIds, armory.gearInventory, armory.equippedGear) {
        armory.equipmentSetStatuses().sumOf { it.activeTierCount }
    }
    val unclaimedMilestones = remember(stageStars, armory.claimedChapterMilestones) {
        ProgressionSystem.unclaimedCompletedChapters(stageStars, armory.claimedChapterMilestones)
    }

    val trimmedQuery = effectiveSearchQuery.trim().lowercase()

    val filteredGearItems = remember(
        allItems,
        trimmedQuery,
        selectedGearSlotFilter,
        selectedRarityFilter,
        selectedSetFilter,
        selectedPropertyFilter,
        sortMode,
        equippedIds,
        armory.playerLevel,
        armory.credits,
        armory.gems
    ) {
        val unlockedCounts = allItems.filterNot { it.isLocked }
            .groupingBy { it.slot to it.rarity }
            .eachCount()
        val base = allItems.filter { item ->
            val slotOk = selectedGearSlotFilter == null || item.slot == selectedGearSlotFilter
            val rarityOk = selectedRarityFilter == null || item.rarity == selectedRarityFilter
            val setOk = selectedSetFilter == null || item.setId == selectedSetFilter
            val queryOk = trimmedQuery.isEmpty() ||
                item.displayName.lowercase().contains(trimmedQuery) ||
                item.slot.displayName.lowercase().contains(trimmedQuery) ||
                item.rarity.label.lowercase().contains(trimmedQuery) ||
                item.setId.displayName.lowercase().contains(trimmedQuery) ||
                item.id.lowercase().contains(trimmedQuery)
            val propOk = when (selectedPropertyFilter) {
                InventoryPropertyFilter.ALL -> true
                InventoryPropertyFilter.EQUIPPED -> equippedIds[item.slot] == item.id
                InventoryPropertyFilter.LOCKED -> item.isLocked
                InventoryPropertyFilter.UPGRADABLE -> ProgressionSystem.quoteGearUpgrade(
                    item, armory.playerLevel, armory.credits, armory.gems
                ).eligible
                InventoryPropertyFilter.FORGE_READY -> !item.isLocked &&
                    item.rarity.nextTier() != null &&
                    (unlockedCounts[item.slot to item.rarity] ?: 0) >= GearCatalog.COMBINE_REQUIRED_COUNT
            }
            slotOk && rarityOk && setOk && propOk && queryOk
        }
        when (sortMode) {
            InventorySortMode.RARITY -> base.sortedWith(
                compareByDescending<GearItemInstance> { it.id == equippedIds[it.slot] }
                    .thenByDescending { it.rarity.tier }
                    .thenByDescending { it.safeLevel }
                    .thenBy { it.slot.ordinal }
            )
            InventorySortMode.LEVEL -> base.sortedWith(
                compareByDescending<GearItemInstance> { it.safeLevel }
                    .thenByDescending { it.rarity.tier }
                    .thenBy { it.slot.ordinal }
            )
            InventorySortMode.SET -> base.sortedWith(
                compareBy<GearItemInstance> { it.setId.ordinal }
                    .thenBy { it.slot.ordinal }
                    .thenByDescending { it.rarity.tier }
                    .thenByDescending { it.safeLevel }
            )
            InventorySortMode.NEWEST -> base.sortedWith(
                compareByDescending<GearItemInstance> { it.createdAtMs }
                    .thenByDescending { it.rarity.tier }
                    .thenByDescending { it.id }
            )
            InventorySortMode.NAME -> base.sortedWith(
                compareBy<GearItemInstance> { EquipmentSetCatalog.setPieceTitle(it.setId, it.slot) }
                    .thenByDescending { it.rarity.tier }
                    .thenByDescending { it.safeLevel }
            )
        }
    }

    val filteredVaultCategoryItems = remember(
        allVaultEntries,
        trimmedQuery,
        selectedCategory,
        selectedRarityFilter,
        selectedPropertyFilter,
        sortMode,
        armory.equippedWeapon
    ) {
        if (selectedCategory == InventoryCategory.EQUIPMENT) {
            emptyList()
        } else {
            val base = allVaultEntries.filter { entry ->
                if (entry.category != selectedCategory) return@filter false
                val rarityOk = selectedRarityFilter == null || entry.rarity == selectedRarityFilter
                val isEq = entry.weaponType != null && entry.weaponType == armory.equippedWeapon
                val queryOk = trimmedQuery.isEmpty() ||
                    entry.displayName.lowercase().contains(trimmedQuery) ||
                    entry.subtitle.lowercase().contains(trimmedQuery) ||
                    entry.itemKey.lowercase().contains(trimmedQuery) ||
                    entry.rarity.label.lowercase().contains(trimmedQuery) ||
                    entry.id.lowercase().contains(trimmedQuery)
                val propOk = when (selectedPropertyFilter) {
                    InventoryPropertyFilter.ALL -> true
                    InventoryPropertyFilter.EQUIPPED -> isEq
                    InventoryPropertyFilter.LOCKED -> entry.isLocked
                    InventoryPropertyFilter.UPGRADABLE -> entry.weaponType != null &&
                        armory.weaponUpgradeCost(entry.weaponType) != null
                    InventoryPropertyFilter.FORGE_READY -> false
                }
                rarityOk && propOk && queryOk
            }
            when (sortMode) {
                InventorySortMode.RARITY -> base.sortedWith(
                    compareByDescending<InventoryItemInstance> { it.weaponType != null && it.weaponType == armory.equippedWeapon }
                        .thenByDescending { it.rarity.tier }
                        .thenByDescending { it.level }
                        .thenBy { it.displayName }
                )
                InventorySortMode.LEVEL -> base.sortedWith(
                    compareByDescending<InventoryItemInstance> { it.level }
                        .thenByDescending { it.rarity.tier }
                        .thenBy { it.displayName }
                )
                InventorySortMode.NEWEST -> base.sortedWith(
                    compareByDescending<InventoryItemInstance> { it.createdAtMs }
                        .thenByDescending { it.rarity.tier }
                        .thenByDescending { it.id }
                )
                InventorySortMode.NAME, InventorySortMode.SET -> base.sortedWith(
                    compareBy<InventoryItemInstance> { it.displayName }
                        .thenByDescending { it.rarity.tier }
                        .thenBy { it.id }
                )
            }
        }
    }

    val totalFilteredCategoryCount = if (usesExternalPagination) {
        val loadedSize = activePageState?.items?.size ?: 0
        activePageState?.totalMatchingCount
            ?: if (activePageState?.hasMore == false) {
                loadedSize
            } else {
                maxOf(categoryCounts.countFor(selectedCategory), loadedSize)
            }
    } else if (selectedCategory == InventoryCategory.EQUIPMENT) {
        filteredGearItems.size
    } else {
        filteredVaultCategoryItems.size
    }
    val visibleGearItems = remember(usesExternalPagination, activePageState, selectedCategory, filteredGearItems, effectiveVisibleLimit) {
        if (usesExternalPagination) {
            if (selectedCategory == InventoryCategory.EQUIPMENT) {
                activePageState?.items.orEmpty().mapNotNull { it.toGearItemInstanceOrNull() }
            } else {
                emptyList()
            }
        } else {
            filteredGearItems.take(effectiveVisibleLimit)
        }
    }
    val visibleVaultItems = remember(usesExternalPagination, activePageState, selectedCategory, filteredVaultCategoryItems, effectiveVisibleLimit) {
        if (usesExternalPagination) {
            if (selectedCategory != InventoryCategory.EQUIPMENT) {
                activePageState?.items.orEmpty()
            } else {
                emptyList()
            }
        } else {
            filteredVaultCategoryItems.take(effectiveVisibleLimit)
        }
    }
    val knownGearPool = remember(allItems, visibleGearItems) {
        if (visibleGearItems.isEmpty()) allItems else (visibleGearItems + allItems).distinctBy { it.id }
    }
    val knownVaultPool = remember(allVaultEntries, visibleVaultItems) {
        if (visibleVaultItems.isEmpty()) allVaultEntries else (visibleVaultItems + allVaultEntries).distinctBy { it.id }
    }
    val hasMoreItems = if (usesExternalPagination) {
        activePageState?.hasMore ?: false
    } else {
        totalFilteredCategoryCount > (if (selectedCategory == InventoryCategory.EQUIPMENT) visibleGearItems.size else visibleVaultItems.size)
    }
    val totalDisplayCountForButton: Int? = if (usesExternalPagination) {
        activePageState?.totalMatchingCount
            ?: if (activePageState?.hasMore == false) {
                activePageState.items.size
            } else if (!InventoryCatalog.hasActiveFilterOrSearch(selectedCategory, localPrefs, effectiveSearchQuery)) {
                maxOf(categoryCounts.countFor(selectedCategory), activePageState?.items?.size ?: 0)
            } else {
                null
            }
    } else {
        totalFilteredCategoryCount
    }

    fun buildBatchDismantlePreview(ids: Collection<String>): DismantleBatchPreview {
        val gearPreview = InventoryCatalog.previewGearDismantle(
            allGear = knownGearPool,
            equippedIds = equippedIds,
            selectedIds = ids
        )
        val extraSupply = knownVaultPool.filter { entry ->
            entry.category in setOf(
                InventoryCategory.UPGRADE_MATERIALS,
                InventoryCategory.RESOURCES,
                InventoryCategory.COLLECTIBLES
            ) && entry.id in ids
        }
        val lockedSupply = extraSupply.count { it.isLocked }
        val salvageableSupply = extraSupply.filter { !it.isLocked && it.canSalvage(equippedIds, armory.equippedWeapon) }
        val supplyCredits = salvageableSupply.sumOf { InventoryCatalog.salvageCreditsForSupply(it) }
        return gearPreview.copy(
            eligibleIds = (gearPreview.eligibleIds + salvageableSupply.map { it.id }).distinct(),
            skippedLockedCount = gearPreview.skippedLockedCount + lockedSupply,
            totalCredits = gearPreview.totalCredits + supplyCredits
        )
    }

    val nearReadyRecipes = remember(allItems) {
        GearSlot.entries.flatMap { slot ->
            GearRarity.entries.mapNotNull { rarity ->
                val next = rarity.nextTier() ?: return@mapNotNull null
                val count = allItems.count { it.slot == slot && it.rarity == rarity }
                if (count in 1 until GearCatalog.COMBINE_REQUIRED_COUNT) {
                    Triple(slot, rarity, count) to next
                } else {
                    null
                }
            }
        }.sortedByDescending { it.first.third }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val sideWidth = (maxWidth * 0.27f).coerceIn(196.dp, 240.dp)

        EquipmentDarkSciFiBackdrop(accent = selectedTab.accent)

        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = if (isWide) 14.dp else 10.dp, vertical = 6.dp)
        ) {
            EquipmentHeaderBar(
                credits = armory.credits,
                gems = armory.gems,
                inMissionPause = inMissionPause,
                onOpenStore = onOpenStore,
                onBack = onBack
            )

            EquipmentPlayerOverviewStrip(
                armory = armory,
                showStatsButton = !isWide,
                onOpenStats = { showStatsSheet = true }
            )

            if (inMissionPause) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(EqPalette.GoldLegendary.copy(alpha = 0.14f))
                        .border(1.dp, EqPalette.GoldLegendary.copy(alpha = 0.72f), RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("equipment_mission_inspect_banner")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = EqPalette.GoldMythic,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.eq_mission_inspect_banner),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = EqPalette.GoldMythic,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp
                            )
                        )
                        Text(
                            text = stringResource(R.string.eq_mission_inspect_sub),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = EqPalette.TextPrimary.copy(alpha = 0.85f),
                                fontSize = 8.5.sp
                            )
                        )
                    }
                }
            }

            EquipmentTabBar(
                selectedTab = selectedTab,
                equippedCount = equippedCount,
                activeSetTiers = activeSetTiers,
                readyCombineCount = readyToCombine.size,
                weaponCount = ownedWeapons.size,
                vaultTotalCount = categoryCounts.total,
                onSelect = { selectedTab = it }
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val contentWidth = maxWidth
                    when (selectedTab) {
                        EquipmentHubTab.GEAR -> {
                            GearCharacterTabContent(
                                armory = armory,
                                inMissionPause = inMissionPause,
                                isWide = isWide,
                                unclaimedMilestones = unclaimedMilestones,
                                isAccount = isAccount,
                                isLocalTestMode = isLocalTestMode,
                                onClaimChapterMilestone = onClaimChapterMilestone,
                                onSignIn = onSignIn,
                                onTapGearSlot = { slot, eqItem ->
                                    if (eqItem != null) {
                                        inspectedGearItem = eqItem
                                    } else {
                                        slotPickerTarget = slot
                                    }
                                },
                                onTapEquippedWeapon = { selectedTab = EquipmentHubTab.WEAPONS },
                                onOpenSetsTab = { selectedTab = EquipmentHubTab.SETS },
                                onOpenStore = onOpenStore,
                                onUpgradeArmor = onUpgradeArmor,
                                onBuyHealthBoost = onBuyHealthBoost
                            )
                        }

                        EquipmentHubTab.WEAPONS -> {
                            WeaponsCollectionTabContent(
                                armory = armory,
                                inMissionPause = inMissionPause,
                                contentWidth = contentWidth,
                                onEquipWeapon = onEquipWeapon,
                                onUpgradeWeapon = onUpgradeWeapon,
                                onOpenStore = onOpenStore
                            )
                        }

                        EquipmentHubTab.VAULT -> {
                            VaultInventoryTabContent(
                                armory = armory,
                                inMissionPause = inMissionPause,
                                contentWidth = contentWidth,
                                searchQuery = effectiveSearchQuery,
                                onSearchQueryChange = { nextQ ->
                                    selectedBatchIds = emptySet()
                                    if (onInventorySearchQueryChange != null) {
                                        onInventorySearchQueryChange(nextQ)
                                    } else {
                                        searchQuery = nextQ
                                        localVisibleLimit = InventoryCatalog.DEFAULT_PAGE_SIZE
                                    }
                                },
                                selectedCategory = selectedCategory,
                                categoryCounts = categoryCounts,
                                selectedGearSlotFilter = selectedGearSlotFilter,
                                selectedRarityFilter = selectedRarityFilter,
                                selectedSetFilter = selectedSetFilter,
                                selectedPropertyFilter = selectedPropertyFilter,
                                sortMode = sortMode,
                                legacySortMode = legacySortMode,
                                filtersExpanded = filtersExpanded,
                                onToggleFiltersExpanded = { filtersExpanded = !filtersExpanded },
                                onSelectCategory = { cat ->
                                    updateFilters {
                                        it.copy(
                                            selectedCategory = cat,
                                            slotFilter = if (cat == InventoryCategory.EQUIPMENT) it.slotFilter else null,
                                            setFilter = if (cat == InventoryCategory.EQUIPMENT) it.setFilter else null
                                        )
                                    }
                                },
                                onUpdateFilters = ::updateFilters,
                                multiSelectMode = multiSelectMode,
                                selectedBatchIds = selectedBatchIds,
                                onToggleMultiSelect = {
                                    multiSelectMode = !multiSelectMode
                                    if (!multiSelectMode) selectedBatchIds = emptySet()
                                },
                                onSelectAllUnlocked = {
                                    selectedBatchIds = if (selectedCategory == InventoryCategory.EQUIPMENT) {
                                        val pool = if (usesExternalPagination) visibleGearItems else filteredGearItems
                                        pool.filter { item ->
                                            !item.isLocked && equippedIds[item.slot] != item.id
                                        }.map { it.id }.toSet()
                                    } else {
                                        val pool = if (usesExternalPagination) visibleVaultItems else filteredVaultCategoryItems
                                        pool.filter { entry ->
                                            !entry.isLocked && entry.canSalvage(equippedIds, armory.equippedWeapon)
                                        }.map { it.id }.toSet()
                                    }
                                },
                                onClearBatchSelection = { selectedBatchIds = emptySet() },
                                onToggleBatchItemSelect = { id ->
                                    selectedBatchIds = if (id in selectedBatchIds) selectedBatchIds - id else selectedBatchIds + id
                                },
                                onBatchLock = {
                                    if (selectedBatchIds.isNotEmpty()) {
                                        onToggleItemsLock(selectedBatchIds, true)
                                        selectedBatchIds = emptySet()
                                        multiSelectMode = false
                                    }
                                },
                                onBatchUnlock = {
                                    if (selectedBatchIds.isNotEmpty()) {
                                        onToggleItemsLock(selectedBatchIds, false)
                                        selectedBatchIds = emptySet()
                                        multiSelectMode = false
                                    }
                                },
                                onBatchDismantle = {
                                    if (selectedBatchIds.isNotEmpty()) {
                                        dismantlePreview = buildBatchDismantlePreview(selectedBatchIds)
                                    }
                                },
                                allItems = knownGearPool,
                                equippedIds = equippedIds,
                                visibleGearItems = visibleGearItems,
                                visibleVaultItems = visibleVaultItems,
                                totalFilteredCategoryCount = totalFilteredCategoryCount,
                                onLoadMore = {
                                    if (usesExternalPagination && onLoadMoreInventoryPage != null) {
                                        onLoadMoreInventoryPage(selectedCategory)
                                    } else {
                                        localVisibleLimit = (localVisibleLimit + InventoryCatalog.DEFAULT_PAGE_SIZE)
                                            .coerceAtMost(totalFilteredCategoryCount)
                                        onLoadMoreInventoryItems(totalFilteredCategoryCount)
                                    }
                                },
                                onInspectGearItem = { inspectedGearItem = it },
                                onInspectVaultItem = { inspectedVaultItem = it },
                                onOpenStore = onOpenStore,
                                hasMoreItems = hasMoreItems,
                                isLoadingInitial = activePageState?.isLoadingInitial ?: false,
                                isLoadingMore = activePageState?.isLoadingMore ?: false,
                                pageErrorMessage = activePageState?.errorMessage,
                                totalDisplayCount = totalDisplayCountForButton,
                                onRetryPageLoad = { onRetryInventoryPage?.invoke(selectedCategory) }
                            )
                        }

                        EquipmentHubTab.SETS -> {
                            SetsCollectionTabContent(armory = armory)
                        }

                        EquipmentHubTab.FORGE -> {
                            ForgeWorkspaceTabContent(
                                armory = armory,
                                inMissionPause = inMissionPause,
                                allItems = allItems,
                                equippedIds = equippedIds,
                                readyToCombine = readyToCombine,
                                nearReadyRecipes = nearReadyRecipes,
                                onOpenUpgradeDialog = { upgradeTarget = it },
                                onOpenCombineDialog = { slot, rarity -> combineTarget = slot to rarity },
                                onOpenStore = onOpenStore
                            )
                        }
                    }
                }

                if (isWide) {
                    LoadoutTelemetryPanel(
                        armory = armory,
                        compact = true,
                        modifier = Modifier
                            .width(sideWidth)
                            .fillMaxHeight()
                    )
                }
            }
        }

        // Portrait modal for full Loadout Telemetry
        if (showStatsSheet && !isWide) {
            Dialog(
                onDismissRequest = { showStatsSheet = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xC903060E))
                        .padding(16.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .widthIn(min = 290.dp, max = 380.dp)
                            .fillMaxWidth()
                            .heightIn(max = 580.dp)
                    ) {
                        LoadoutTelemetryPanel(
                            armory = armory,
                            compact = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                        )
                        Button(
                            onClick = { showStatsSheet = false },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EqPalette.HoloCyan,
                                contentColor = EqPalette.ObsidianVoid
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("equipment_stats_close_button")
                        ) {
                            Text(stringResource(R.string.version_history_close), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        slotPickerTarget?.let { slot ->
            GearSlotQuickPickerDialog(
                slot = slot,
                armory = armory,
                inMissionPause = inMissionPause,
                onEquipItem = { id -> onEquipGearItem(id) },
                onOpenVaultForSlot = {
                    updateFilters {
                        it.copy(
                            selectedCategory = InventoryCategory.EQUIPMENT,
                            slotFilter = slot
                        )
                    }
                    selectedTab = EquipmentHubTab.VAULT
                },
                onOpenStore = onOpenStore,
                onDismiss = { slotPickerTarget = null }
            )
        }

        inspectedGearItem?.let { item ->
            val liveItem = knownGearPool.firstOrNull { it.id == item.id }
            if (liveItem == null) {
                inspectedGearItem = null
            } else {
                GearItemDetailDialog(
                    item = liveItem,
                    armory = armory,
                    onEquipOrUnequip = {
                        val isEq = equippedIds[liveItem.slot] == liveItem.id
                        if (isEq) onEquipGear(liveItem.slot, null) else onEquipGearItem(liveItem.id)
                    },
                    onUpgrade = { upgradeTarget = liveItem },
                    onCombine = { combineTarget = liveItem.slot to liveItem.rarity },
                    onDismiss = { inspectedGearItem = null },
                    inMissionPause = inMissionPause,
                    onToggleLock = { onToggleItemsLock(listOf(liveItem.id), !liveItem.isLocked) },
                    onDismantle = { dismantlePreview = buildBatchDismantlePreview(listOf(liveItem.id)) },
                    onSwapSlot = { slotPickerTarget = liveItem.slot }
                )
            }
        }

        inspectedVaultItem?.let { vItem ->
            val liveVault = knownVaultPool.firstOrNull { it.id == vItem.id }
            if (liveVault == null) {
                inspectedVaultItem = null
            } else {
                VaultItemDetailDialog(
                    item = liveVault,
                    armory = armory,
                    inMissionPause = inMissionPause,
                    onEquipWeapon = if (liveVault.weaponType != null) onEquipWeapon else null,
                    onToggleLock = { onToggleItemsLock(listOf(liveVault.id), !liveVault.isLocked) },
                    onDismantle = if (liveVault.category in setOf(
                            InventoryCategory.UPGRADE_MATERIALS,
                            InventoryCategory.RESOURCES,
                            InventoryCategory.COLLECTIBLES
                        ) && liveVault.armorKind == null && liveVault.boostKind == null
                    ) {
                        { dismantlePreview = buildBatchDismantlePreview(listOf(liveVault.id)) }
                    } else null,
                    onDismiss = { inspectedVaultItem = null }
                )
            }
        }

        upgradeTarget?.let { target ->
            val liveTarget = allItems.firstOrNull { it.id == target.id } ?: target
            GearUpgradeDialog(
                item = liveTarget,
                armory = armory,
                onConfirm = { onUpgradeGearItem(liveTarget.id) },
                onDismiss = { upgradeTarget = null }
            )
        }

        combineTarget?.let { (slot, rarity) ->
            GearCombineDialog(
                slot = slot,
                sourceRarity = rarity,
                allItems = allItems,
                equippedIds = equippedIds,
                onConfirm = { pickedIds -> onCombineGearInstances(slot, rarity, pickedIds) },
                onDismiss = { combineTarget = null },
                inMissionPause = inMissionPause
            )
        }

        dismantlePreview?.let { preview ->
            DismantleConfirmDialog(
                preview = preview,
                inMissionPause = inMissionPause,
                onConfirm = {
                    if (preview.eligibleIds.isNotEmpty()) {
                        onDismantleItems(preview.eligibleIds)
                        selectedBatchIds = emptySet()
                        multiSelectMode = false
                    }
                },
                onDismiss = { dismantlePreview = null }
            )
        }
    }
}
