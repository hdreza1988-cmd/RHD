package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.*
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald

/**
 * Dedicated VAULT tab for unlimited inventory management across all 6 categories:
 * - Search bar + collapsible advanced filters + 5 sorting options
 * - 6 category selector bar (WEAPONS, EQUIPMENT, UPGRADE_MATERIALS, RESOURCES, CONSUMABLES, COLLECTIBLES)
 * - Multi-select lock / unlock / dismantle controls
 * - Spacious item grid with details shown only upon item selection
 * - Cursor pagination ("LOAD MORE ITEMS")
 */
@Composable
fun VaultInventoryTabContent(
    armory: ArmoryState,
    inMissionPause: Boolean,
    contentWidth: androidx.compose.ui.unit.Dp,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedCategory: InventoryCategory,
    categoryCounts: InventoryCategoryCounts,
    selectedGearSlotFilter: GearSlot?,
    selectedRarityFilter: GearRarity?,
    selectedSetFilter: GearSetId?,
    selectedPropertyFilter: InventoryPropertyFilter,
    sortMode: InventorySortMode,
    legacySortMode: GearSortMode,
    filtersExpanded: Boolean,
    onToggleFiltersExpanded: () -> Unit,
    onSelectCategory: (InventoryCategory) -> Unit,
    onUpdateFilters: ((InventoryFilterPreferences) -> InventoryFilterPreferences) -> Unit,
    multiSelectMode: Boolean,
    selectedBatchIds: Set<String>,
    onToggleMultiSelect: () -> Unit,
    onSelectAllUnlocked: () -> Unit,
    onClearBatchSelection: () -> Unit,
    onToggleBatchItemSelect: (String) -> Unit,
    onBatchLock: () -> Unit,
    onBatchUnlock: () -> Unit,
    onBatchDismantle: () -> Unit,
    allItems: List<GearItemInstance>,
    equippedIds: Map<GearSlot, String>,
    visibleGearItems: List<GearItemInstance>,
    visibleVaultItems: List<InventoryItemInstance>,
    totalFilteredCategoryCount: Int,
    onLoadMore: () -> Unit,
    onInspectGearItem: (GearItemInstance) -> Unit,
    onInspectVaultItem: (InventoryItemInstance) -> Unit,
    onOpenStore: () -> Unit,
    modifier: Modifier = Modifier,
    hasMoreItems: Boolean = totalFilteredCategoryCount > (if (selectedCategory == InventoryCategory.EQUIPMENT) visibleGearItems.size else visibleVaultItems.size),
    isLoadingInitial: Boolean = false,
    isLoadingMore: Boolean = false,
    pageErrorMessage: String? = null,
    totalDisplayCount: Int? = totalFilteredCategoryCount,
    onRetryPageLoad: () -> Unit = {}
) {
    val gridColumns = when {
        contentWidth >= 560.dp -> 4
        contentWidth >= 340.dp -> 3
        else -> 2
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(bottom = 14.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("equipment_inventory_list")
    ) {
        item(key = "vault_category_bar") {
            VaultCategoryBar(
                selectedCategory = selectedCategory,
                counts = categoryCounts,
                onSelectCategory = onSelectCategory
            )
        }

        item(key = "vault_search_bar") {
            VaultSearchInputBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange
            )
        }

        item(key = "eq_filter_sort_bar") {
            GearFilterAndSortBar(
                armory = armory,
                selectedSlot = selectedGearSlotFilter,
                selectedRarity = selectedRarityFilter,
                selectedSet = selectedSetFilter,
                sortMode = legacySortMode,
                filtersExpanded = filtersExpanded,
                onSelectSlot = { slot -> onUpdateFilters { it.copy(slotFilter = slot) } },
                onSelectRarity = { rarity -> onUpdateFilters { it.copy(rarityFilter = rarity) } },
                onSelectSet = { set -> onUpdateFilters { it.copy(setFilter = set) } },
                onSelectSort = { gSort ->
                    val mapped = when (gSort) {
                        GearSortMode.RARITY -> InventorySortMode.RARITY
                        GearSortMode.LEVEL -> InventorySortMode.LEVEL
                        GearSortMode.SET -> InventorySortMode.SET
                    }
                    onUpdateFilters { it.copy(sortMode = mapped) }
                },
                onToggleExpanded = onToggleFiltersExpanded,
                onClearAll = {
                    onSearchQueryChange("")
                    onUpdateFilters {
                        it.copy(
                            slotFilter = null,
                            rarityFilter = null,
                            setFilter = null,
                            propertyFilter = InventoryPropertyFilter.ALL
                        )
                    }
                },
                selectedProperty = selectedPropertyFilter,
                onSelectProperty = { prop -> onUpdateFilters { it.copy(propertyFilter = prop) } },
                inventorySortMode = sortMode,
                onSelectInventorySort = { iSort -> onUpdateFilters { it.copy(sortMode = iSort) } },
                showGearSlotChips = selectedCategory == InventoryCategory.EQUIPMENT
            )
        }

        item(key = "vault_multi_select_bar") {
            VaultMultiSelectBar(
                multiSelectMode = multiSelectMode,
                selectedCount = selectedBatchIds.size,
                inMissionPause = inMissionPause,
                onToggleMultiSelect = onToggleMultiSelect,
                onSelectAllUnlocked = onSelectAllUnlocked,
                onClearSelection = onClearBatchSelection,
                onBatchLock = onBatchLock,
                onBatchUnlock = onBatchUnlock,
                onBatchDismantle = onBatchDismantle
            )
        }

        if (pageErrorMessage != null) {
            item(key = "vault_error_banner") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f))
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("inventory_error_banner")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = pageErrorMessage.ifBlank { stringResource(R.string.eq_load_error) },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = EqPalette.TextPrimary,
                            fontSize = 11.sp
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onRetryPageLoad,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, EqPalette.HoloCyan),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("inventory_retry_button")
                    ) {
                        Text(
                            text = stringResource(R.string.eq_retry),
                            color = EqPalette.HoloCyan,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.5.sp
                        )
                    }
                }
            }
        }

        val shownCount = if (selectedCategory == InventoryCategory.EQUIPMENT) visibleGearItems.size else visibleVaultItems.size
        if (isLoadingInitial && shownCount == 0) {
            item(key = "vault_loading_initial") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp)
                        .testTag("inventory_loading_indicator")
                ) {
                    CircularProgressIndicator(
                        color = EqPalette.HoloCyan,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.eq_loading_items),
                        color = EqPalette.TextMuted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else if (selectedCategory == InventoryCategory.EQUIPMENT) {
            if (visibleGearItems.isEmpty()) {
                if (pageErrorMessage == null) {
                    item(key = "empty_eq_gear") {
                        CompactEmptyCard(
                            icon = Icons.Filled.Inventory2,
                            label = if (allItems.isEmpty() && categoryCounts.equipment == 0) {
                                stringResource(R.string.equipment_empty_title)
                            } else {
                                "No matching gear in Vault."
                            },
                            actionLabel = if (allItems.isEmpty() && categoryCounts.equipment == 0) {
                                stringResource(R.string.action_go_to_store)
                            } else {
                                null
                            },
                            onAction = if (allItems.isEmpty() && categoryCounts.equipment == 0) onOpenStore else null
                        )
                    }
                }
            } else {
                val chunked = visibleGearItems.chunked(gridColumns)
                items(
                    items = chunked,
                    key = { row -> "grid_row_${row.first().id}_${row.size}" }
                ) { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { item ->
                            val isEquipped = equippedIds[item.slot] == item.id
                            val equippedInSlot = armory.equippedItemForSlot(item.slot)
                            val powerDelta = if (isEquipped) {
                                0
                            } else {
                                CombatPowerCalculator.itemPowerScore(item) -
                                    (equippedInSlot?.let { CombatPowerCalculator.itemPowerScore(it) } ?: 0)
                            }
                            val canCombine = !item.isLocked &&
                                item.rarity.nextTier() != null &&
                                (allItems.count { it.slot == item.slot && it.rarity == item.rarity && !it.isLocked } >= GearCatalog.COMBINE_REQUIRED_COUNT ||
                                    armory.gearCount(item.slot, item.rarity) >= GearCatalog.COMBINE_REQUIRED_COUNT)
                            val maxAllowed = ProgressionSystem.allowedEquipmentLevel(armory.playerLevel, item.rarity)
                            val atCap = item.safeLevel >= maxAllowed
                            val isSelected = item.id in selectedBatchIds

                            GearGridTile(
                                item = item,
                                isEquipped = isEquipped,
                                powerDelta = powerDelta,
                                canCombine = canCombine,
                                atLevelCap = atCap,
                                onClick = { onInspectGearItem(item) },
                                modifier = Modifier.weight(1f),
                                isLocked = item.isLocked,
                                multiSelectMode = multiSelectMode,
                                isSelected = isSelected,
                                onToggleSelect = { onToggleBatchItemSelect(item.id) }
                            )
                        }
                        repeat(gridColumns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            if (visibleVaultItems.isEmpty()) {
                if (pageErrorMessage == null) {
                    item(key = "empty_vault_cat_${selectedCategory.name}") {
                        CompactEmptyCard(
                            icon = Icons.Filled.Inventory2,
                            label = stringResource(R.string.eq_vault_empty),
                            actionLabel = stringResource(R.string.action_go_to_store),
                            onAction = onOpenStore
                        )
                    }
                }
            } else {
                val chunkedVault = visibleVaultItems.chunked(gridColumns)
                items(
                    items = chunkedVault,
                    key = { row -> "vault_row_${selectedCategory.name}_${row.first().id}_${row.size}" }
                ) { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { entry ->
                            val isEqWeapon = entry.weaponType != null && entry.weaponType == armory.equippedWeapon
                            val isSelected = entry.id in selectedBatchIds
                            VaultItemGridTile(
                                item = entry,
                                isEquipped = isEqWeapon,
                                multiSelectMode = multiSelectMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (multiSelectMode) {
                                        onToggleBatchItemSelect(entry.id)
                                    } else {
                                        onInspectVaultItem(entry)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(gridColumns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (hasMoreItems || isLoadingMore) {
            item(key = "inventory_load_more") {
                val countSuffix = if (totalDisplayCount != null && totalDisplayCount >= shownCount) {
                    "($shownCount/$totalDisplayCount)"
                } else {
                    "($shownCount+)"
                }
                OutlinedButton(
                    onClick = onLoadMore,
                    enabled = !isLoadingMore,
                    shape = RoundedCornerShape(9.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, EqPalette.HoloCyan.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("inventory_load_more_button")
                ) {
                    if (isLoadingMore) {
                        CircularProgressIndicator(
                            color = EqPalette.HoloCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(16.dp)
                                .testTag("inventory_loading_more_indicator")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.eq_loading_more),
                            color = EqPalette.HoloCyan,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    } else {
                        Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = EqPalette.HoloCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${stringResource(R.string.eq_load_more)} $countSuffix",
                            color = EqPalette.HoloCyan,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultSearchInputBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = {
            Text(
                text = stringResource(R.string.eq_vault_search_hint),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(color = EqPalette.TextMuted, fontSize = 11.5.sp)
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = EqPalette.HoloCyan,
                modifier = Modifier.size(18.dp)
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag("vault_search_clear")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.eq_vault_search_clear),
                        tint = EqPalette.TextMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = EqPalette.NavyPanel,
            unfocusedContainerColor = EqPalette.ObsidianVoid,
            focusedBorderColor = EqPalette.HoloCyan,
            unfocusedBorderColor = EqPalette.BorderNavy,
            focusedTextColor = EqPalette.TextPrimary,
            unfocusedTextColor = EqPalette.TextPrimary,
            cursorColor = EqPalette.HoloCyan
        ),
        shape = RoundedCornerShape(10.dp),
        textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("vault_search_input")
    )
}
