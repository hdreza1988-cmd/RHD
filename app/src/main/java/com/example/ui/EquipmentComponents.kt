package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import kotlin.math.roundToInt

enum class GearSortMode(val label: String, val shortLabel: String) {
    RARITY("RARITY", "RAR"),
    LEVEL("LEVEL", "LVL"),
    SET("SET", "SET")
}

@Composable
fun EquippedFiveSlotStrip(
    armory: ArmoryState,
    selectedSlotFilter: GearSlot?,
    onTapEquippedSlot: (GearSlot, GearItemInstance?) -> Unit,
    modifier: Modifier = Modifier
) {
    val equippedCount = armory.equippedGearItems().size
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(TacticalSurface.copy(alpha = 0.88f))
            .border(1.dp, Color(0xFFC084FC).copy(alpha = 0.36f), RoundedCornerShape(11.dp))
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .testTag("equipped_gear_set_panel")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Checkroom,
                    contentDescription = null,
                    tint = Color(0xFFC084FC),
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "LOADOUT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color(0xFFC084FC),
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.1.sp,
                        fontSize = 9.sp
                    )
                )
            }
            Text(
                text = "$equippedCount/5",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (equippedCount == 5) TacticalEmerald else TacticalBone,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            for (slot in GearSlot.entries) {
                val eqItem = armory.equippedItemForSlot(slot)
                val eqRarity = eqItem?.rarity ?: armory.equippedGearRarity(slot)
                val accent = eqRarity?.let { gearRarityAccent(it) } ?: TacticalMuted
                val setAccent = eqItem?.let { gearSetAccent(it.setId) }
                val isFiltered = selectedSlotFilter == slot

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                eqRarity != null -> accent.copy(alpha = 0.14f)
                                isFiltered -> Color(0xFFC084FC).copy(alpha = 0.14f)
                                else -> TacticalBg.copy(alpha = 0.78f)
                            }
                        )
                        .border(
                            width = if (isFiltered || eqRarity != null) 1.4.dp else 1.dp,
                            color = when {
                                isFiltered -> TacticalBone
                                eqRarity != null -> accent
                                else -> TacticalBorder.copy(alpha = 0.75f)
                            },
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onTapEquippedSlot(slot, eqItem) }
                        .padding(horizontal = 3.dp, vertical = 3.dp)
                        .testTag("equipped_slot_${slot.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(5.dp))
                                .background(TacticalBg)
                                .border(0.75.dp, accent.copy(alpha = if (eqRarity != null) 0.65f else 0.25f), RoundedCornerShape(5.dp))
                        ) {
                            GearBlueprintIcon(
                                slot = slot,
                                accent = if (eqRarity != null) accent else TacticalMuted.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxSize().padding(2.dp)
                            )
                        }
                        if (eqItem != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xE00A0E12))
                                    .padding(horizontal = 3.dp)
                            ) {
                                Text(
                                    text = "L${eqItem.safeLevel}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalEmerald,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 6.5.sp
                                    )
                                )
                            }
                        }
                        if (eqItem != null && setAccent != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(setAccent)
                                    .border(0.5.dp, TacticalBg, CircleShape)
                            )
                        }
                    }
                    Text(
                        text = slot.shortCode,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (eqRarity != null) TacticalBone else TacticalMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp
                        )
                    )
                    Text(
                        text = eqRarity?.shortCode ?: "—",
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 7.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun VaultCategoryBar(
    selectedCategory: InventoryCategory,
    counts: InventoryCategoryCounts,
    onSelectCategory: (InventoryCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("vault_category_bar")
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            InventoryCategory.entries.forEach { cat ->
                val selected = cat == selectedCategory
                val accent = when (cat) {
                    InventoryCategory.EQUIPMENT -> Color(0xFFC084FC)
                    InventoryCategory.WEAPONS -> TacticalAmber
                    InventoryCategory.UPGRADE_MATERIALS -> TacticalCyan
                    InventoryCategory.RESOURCES -> TacticalEmerald
                    InventoryCategory.CONSUMABLES -> TacticalAmberBright
                    InventoryCategory.COLLECTIBLES -> Color(0xFFF472B6)
                }
                val icon = when (cat) {
                    InventoryCategory.EQUIPMENT -> Icons.Filled.Checkroom
                    InventoryCategory.WEAPONS -> Icons.Filled.GpsFixed
                    InventoryCategory.UPGRADE_MATERIALS -> Icons.Filled.Construction
                    InventoryCategory.RESOURCES -> Icons.Filled.Inventory2
                    InventoryCategory.CONSUMABLES -> Icons.Filled.MedicalServices
                    InventoryCategory.COLLECTIBLES -> Icons.Filled.MilitaryTech
                }
                val count = counts.countFor(cat)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accent.copy(alpha = 0.22f) else TacticalSurface.copy(alpha = 0.85f))
                        .border(
                            width = if (selected) 1.4.dp else 1.dp,
                            color = if (selected) accent else TacticalBorder,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelectCategory(cat) }
                        .padding(horizontal = 8.dp)
                        .testTag("vault_category_${cat.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) accent else TacticalMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${cat.shortCode} $count",
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (selected) TacticalBone else TacticalMuted,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.5.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun VaultMultiSelectBar(
    multiSelectMode: Boolean,
    selectedCount: Int,
    inMissionPause: Boolean,
    onToggleMultiSelect: () -> Unit,
    onSelectAllUnlocked: () -> Unit,
    onClearSelection: () -> Unit,
    onBatchLock: () -> Unit,
    onBatchUnlock: () -> Unit,
    onBatchDismantle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("vault_multi_select_bar")
    ) {
        CompactChipPill(
            label = if (multiSelectMode) "DONE ($selectedCount)" else stringResource(R.string.eq_select_mode),
            selected = multiSelectMode,
            accent = TacticalAmberBright,
            onClick = { if (!inMissionPause || multiSelectMode) onToggleMultiSelect() },
            testTag = "vault_multi_select_toggle"
        )
        if (multiSelectMode) {
            CompactChipPill(
                label = stringResource(R.string.eq_select_unlocked),
                selected = false,
                accent = TacticalCyan,
                onClick = onSelectAllUnlocked,
                testTag = "vault_select_unlocked"
            )
            if (selectedCount > 0) {
                CompactChipPill(
                    label = "CLR",
                    selected = false,
                    accent = TacticalMuted,
                    onClick = onClearSelection,
                    testTag = "vault_clear_selection"
                )
                CompactChipPill(
                    label = "${stringResource(R.string.eq_lock_item)} $selectedCount",
                    selected = false,
                    accent = TacticalCyan,
                    onClick = { if (!inMissionPause) onBatchLock() },
                    testTag = "vault_batch_lock"
                )
                CompactChipPill(
                    label = "${stringResource(R.string.eq_unlock_item)} $selectedCount",
                    selected = false,
                    accent = TacticalEmerald,
                    onClick = { if (!inMissionPause) onBatchUnlock() },
                    testTag = "vault_batch_unlock"
                )
                CompactChipPill(
                    label = "${stringResource(R.string.eq_dismantle_action)} $selectedCount",
                    selected = true,
                    accent = TacticalCrimson,
                    onClick = { if (!inMissionPause) onBatchDismantle() },
                    testTag = "vault_batch_dismantle"
                )
            }
        }
    }
}

@Composable
fun GearFilterAndSortBar(
    armory: ArmoryState,
    selectedSlot: GearSlot?,
    selectedRarity: GearRarity?,
    selectedSet: GearSetId?,
    sortMode: GearSortMode,
    filtersExpanded: Boolean,
    onSelectSlot: (GearSlot?) -> Unit,
    onSelectRarity: (GearRarity?) -> Unit,
    onSelectSet: (GearSetId?) -> Unit,
    onSelectSort: (GearSortMode) -> Unit,
    onToggleExpanded: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
    selectedProperty: InventoryPropertyFilter = InventoryPropertyFilter.ALL,
    onSelectProperty: (InventoryPropertyFilter) -> Unit = {},
    inventorySortMode: InventorySortMode = InventorySortMode.RARITY,
    onSelectInventorySort: ((InventorySortMode) -> Unit)? = null,
    showGearSlotChips: Boolean = true
) {
    val activeFilterCount = listOfNotNull(
        if (showGearSlotChips) selectedSlot else null,
        selectedRarity,
        if (showGearSlotChips) selectedSet else null,
        selectedProperty.takeIf { it != InventoryPropertyFilter.ALL }
    ).size
    val activeSortLabel = onSelectInventorySort?.let { inventorySortMode.shortLabel } ?: sortMode.shortLabel

    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (showGearSlotChips) {
                // Slot chips scrollable row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                ) {
                    CompactChipPill(
                        label = "ALL ${armory.totalGearPieceCount()}",
                        selected = selectedSlot == null,
                        accent = Color(0xFFC084FC),
                        onClick = { onSelectSlot(null) },
                        testTag = "gear_filter_all"
                    )
                    for (slot in GearSlot.entries) {
                        CompactChipPill(
                            label = "${slot.shortCode} ${armory.totalGearCountForSlot(slot)}",
                            selected = selectedSlot == slot,
                            accent = Color(0xFFC084FC),
                            onClick = { onSelectSlot(if (selectedSlot == slot) null else slot) },
                            testTag = "gear_filter_${slot.name.lowercase()}"
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                ) {
                    InventoryPropertyFilter.entries.forEach { prop ->
                        CompactChipPill(
                            label = prop.shortLabel,
                            selected = selectedProperty == prop,
                            accent = TacticalCyan,
                            onClick = { onSelectProperty(prop) },
                            testTag = "gear_property_quick_${prop.name.lowercase()}"
                        )
                    }
                }
            }

            // Sort cycle icon button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalCyan.copy(alpha = 0.14f))
                    .border(1.dp, TacticalCyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .clickable {
                        if (onSelectInventorySort != null) {
                            val next = InventorySortMode.entries[(inventorySortMode.ordinal + 1) % InventorySortMode.entries.size]
                            onSelectInventorySort(next)
                        } else {
                            val next = GearSortMode.entries[(sortMode.ordinal + 1) % GearSortMode.entries.size]
                            onSelectSort(next)
                        }
                    }
                    .padding(horizontal = 8.dp)
                    .testTag("gear_sort_cycle_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapVert,
                    contentDescription = stringResource(R.string.eq_sort_label),
                    tint = TacticalCyan,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = activeSortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalCyan,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 9.sp
                    )
                )
            }

            // Expandable filter drawer toggle button
            val drawerHighlight = filtersExpanded || selectedRarity != null || selectedSet != null ||
                selectedProperty != InventoryPropertyFilter.ALL
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (drawerHighlight) TacticalAmber.copy(alpha = 0.18f)
                        else TacticalSurface
                    )
                    .border(
                        1.dp,
                        if (drawerHighlight) TacticalAmberBright else TacticalBorder,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable(onClick = onToggleExpanded)
                    .testTag("gear_filter_toggle_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.FilterList,
                    contentDescription = stringResource(R.string.eq_filter_toggle),
                    tint = if (drawerHighlight) TacticalAmberBright else TacticalBone,
                    modifier = Modifier.size(18.dp)
                )
                if (activeFilterCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(TacticalAmberBright),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$activeFilterCount",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalBg,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 8.sp
                            )
                        )
                    }
                }
            }

            if (activeFilterCount > 0) {
                IconButton(
                    onClick = onClearAll,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(TacticalSurface)
                        .border(1.dp, TacticalCrimson.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .testTag("gear_filter_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.FilterAltOff,
                        contentDescription = stringResource(R.string.eq_filter_clear),
                        tint = TacticalCrimson,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = filtersExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(TacticalBg.copy(alpha = 0.86f))
                    .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("gear_filter_drawer")
            ) {
                // Rarity filters
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = TacticalMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    CompactChipPill(
                        label = stringResource(R.string.eq_rarity_all),
                        selected = selectedRarity == null,
                        accent = TacticalBone,
                        onClick = { onSelectRarity(null) },
                        testTag = "gear_rarity_filter_all"
                    )
                    GearRarity.entries.forEach { rarity ->
                        CompactChipPill(
                            label = rarity.shortCode,
                            selected = selectedRarity == rarity,
                            accent = gearRarityAccent(rarity),
                            onClick = { onSelectRarity(if (selectedRarity == rarity) null else rarity) },
                            testTag = "gear_rarity_filter_${rarity.name.lowercase()}"
                        )
                    }
                }

                // Set & Sort row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    if (showGearSlotChips) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesomeMosaic,
                            contentDescription = null,
                            tint = TacticalMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        CompactChipPill(
                            label = stringResource(R.string.eq_set_all),
                            selected = selectedSet == null,
                            accent = TacticalBone,
                            onClick = { onSelectSet(null) },
                            testTag = "gear_set_filter_all"
                        )
                        GearSetId.entries.forEach { setId ->
                            CompactChipPill(
                                label = setId.shortTag,
                                selected = selectedSet == setId,
                                accent = gearSetAccent(setId),
                                onClick = { onSelectSet(if (selectedSet == setId) null else setId) },
                                testTag = "gear_set_filter_${setId.name.lowercase()}"
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Icon(
                        imageVector = Icons.Filled.SwapVert,
                        contentDescription = null,
                        tint = TacticalCyan,
                        modifier = Modifier.size(13.dp)
                    )
                    if (onSelectInventorySort != null) {
                        InventorySortMode.entries.forEach { mode ->
                            CompactChipPill(
                                label = mode.label,
                                selected = inventorySortMode == mode,
                                accent = TacticalCyan,
                                onClick = { onSelectInventorySort(mode) },
                                testTag = "gear_sort_${mode.name.lowercase()}"
                            )
                        }
                    } else {
                        GearSortMode.entries.forEach { mode ->
                            CompactChipPill(
                                label = mode.label,
                                selected = sortMode == mode,
                                accent = TacticalCyan,
                                onClick = { onSelectSort(mode) },
                                testTag = "gear_sort_${mode.name.lowercase()}"
                            )
                        }
                    }
                }

                // Property filter row (Equipped, Locked, Upgradable, Forge Ready)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = TacticalAmberBright,
                        modifier = Modifier.size(13.dp)
                    )
                    InventoryPropertyFilter.entries.forEach { prop ->
                        CompactChipPill(
                            label = prop.label,
                            selected = selectedProperty == prop,
                            accent = TacticalAmberBright,
                            onClick = { onSelectProperty(prop) },
                            testTag = "gear_property_filter_${prop.name.lowercase()}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompactChipPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else TacticalSurface.copy(alpha = 0.85f))
            .border(
                width = if (selected) 1.3.dp else 1.dp,
                color = if (selected) accent else TacticalBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (selected) TacticalBone else TacticalMuted,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp
            )
        )
    }
}

@Composable
fun GearGridTile(
    item: GearItemInstance,
    isEquipped: Boolean,
    powerDelta: Int,
    canCombine: Boolean,
    atLevelCap: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLocked: Boolean = item.isLocked,
    multiSelectMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: (() -> Unit)? = null
) {
    val accent = gearRarityAccent(item.rarity)
    val setAccent = gearSetAccent(item.setId)
    val power = CombatPowerCalculator.itemPowerScore(item)
    val borderColor = when {
        isSelected -> EqPalette.ElectricBlueBright
        isEquipped -> TacticalEmerald
        isLocked -> EqPalette.HoloCyan
        else -> accent.copy(alpha = 0.62f)
    }
    val borderWidth = if (isSelected || isEquipped || isLocked) 1.8.dp else 1.1.dp

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 112.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    isSelected -> EqPalette.ElectricBlue.copy(alpha = 0.22f)
                    isEquipped -> accent.copy(alpha = 0.16f)
                    else -> EqPalette.NavyPanel
                }
            )
            .border(
                width = borderWidth,
                color = borderColor,
                shape = RoundedCornerShape(11.dp)
            )
            .clickable {
                if (multiSelectMode && onToggleSelect != null) onToggleSelect() else onClick()
            }
            .padding(6.dp)
            .testTag("equipment_gear_item_${item.id}")
    ) {
        // Artwork box with crisp status badges
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(TacticalBg)
                .border(0.75.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
        ) {
            GearBlueprintIcon(
                slot = item.slot,
                accent = accent,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp)
            )

            // Top-left status badges (distinct Equipped, Locked, Selected, Forgeable, Capped states)
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(3.dp)
            ) {
                if (isEquipped) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(TacticalEmerald),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.armory_equipped),
                            tint = TacticalBg,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
                if (isLocked) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(TacticalCyan)
                            .testTag("gear_locked_badge_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = stringResource(R.string.eq_locked_badge),
                            tint = TacticalBg,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                } else if (!isEquipped && canCombine) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(TacticalAmberBright),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = stringResource(R.string.gear_combine_action),
                            tint = TacticalBg,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                } else if (!isEquipped && atLevelCap) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(TacticalMuted.copy(alpha = 0.28f))
                            .padding(horizontal = 3.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "CAP",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalBone,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 6.5.sp
                            )
                        )
                    }
                }
                if (multiSelectMode) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) TacticalAmberBright else TacticalSurface.copy(alpha = 0.85f))
                            .border(1.dp, if (isSelected) TacticalAmberBright else TacticalMuted, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Done,
                                contentDescription = null,
                                tint = TacticalBg,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }
            }

            // Top-right level pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xE60A0E12))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "L${item.safeLevel}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalEmerald,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 8.sp
                    )
                )
            }

            // Bottom-left rarity bar dot / code
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .background(accent.copy(alpha = 0.9f), RoundedCornerShape(topEnd = 4.dp))
                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
            ) {
                Text(
                    text = item.rarity.shortCode,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalBg,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 7.sp
                    )
                )
            }

            // Bottom-right slot short tag
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .background(Color(0xCC0A0E12), RoundedCornerShape(topStart = 4.dp))
                    .padding(horizontal = 4.dp, vertical = 0.5.dp)
            ) {
                Text(
                    text = item.slot.shortCode,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalMuted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 7.sp
                    )
                )
            }
        }

        Text(
            text = EquipmentSetCatalog.setPieceTitle(item.setId, item.slot),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalBone,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp
            )
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(setAccent.copy(alpha = 0.18f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = item.setId.shortTag,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = setAccent,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 7.5.sp
                    )
                )
            }

            if (!isEquipped && powerDelta != 0) {
                Text(
                    text = if (powerDelta > 0) "+$powerDelta" else "$powerDelta",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (powerDelta > 0) TacticalEmerald else TacticalCrimson,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 9.sp
                    )
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = TacticalAmberBright,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = "$power",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalAmberBright,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun VaultItemGridTile(
    item: InventoryItemInstance,
    isEquipped: Boolean,
    multiSelectMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = gearRarityAccent(item.rarity)
    val catIcon = when (item.category) {
        InventoryCategory.WEAPONS -> Icons.Filled.GpsFixed
        InventoryCategory.UPGRADE_MATERIALS -> Icons.Filled.Construction
        InventoryCategory.RESOURCES -> Icons.Filled.Inventory2
        InventoryCategory.CONSUMABLES -> Icons.Filled.MedicalServices
        InventoryCategory.COLLECTIBLES -> Icons.Filled.MilitaryTech
        InventoryCategory.EQUIPMENT -> Icons.Filled.Checkroom
    }
    val borderColor = when {
        isSelected -> EqPalette.ElectricBlueBright
        isEquipped -> TacticalEmerald
        item.isLocked -> EqPalette.HoloCyan
        else -> accent.copy(alpha = 0.58f)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 108.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    isSelected -> EqPalette.ElectricBlue.copy(alpha = 0.22f)
                    isEquipped -> accent.copy(alpha = 0.15f)
                    else -> EqPalette.NavyPanel
                }
            )
            .border(if (isSelected || isEquipped || item.isLocked) 1.7.dp else 1.1.dp, borderColor, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(6.dp)
            .testTag("vault_item_${item.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(TacticalBg)
                .border(0.75.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(7.dp))
        ) {
            Icon(
                imageVector = catIcon,
                contentDescription = item.displayName,
                tint = accent,
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.Center)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(3.dp)
            ) {
                if (isEquipped) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(TacticalEmerald),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = TacticalBg, modifier = Modifier.size(10.dp))
                    }
                }
                if (item.isLocked) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(TacticalCyan)
                            .testTag("vault_locked_badge_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.eq_locked_badge), tint = TacticalBg, modifier = Modifier.size(10.dp))
                    }
                }
                if (multiSelectMode) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) TacticalAmberBright else TacticalSurface.copy(alpha = 0.85f))
                            .border(1.dp, if (isSelected) TacticalAmberBright else TacticalMuted, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(Icons.Filled.Done, contentDescription = null, tint = TacticalBg, modifier = Modifier.size(10.dp))
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xE60A0E12))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = if (item.level > 1 || item.category == InventoryCategory.WEAPONS) "L${item.level}" else item.rarity.shortCode,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = accent,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 8.sp
                    )
                )
            }
        }
        Text(
            text = item.displayName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalBone,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp
            )
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            MiniBadge(item.category.shortCode, accent)
            Text(
                text = "#${item.id.takeLast(5)}",
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalMuted,
                    fontSize = 7.5.sp
                )
            )
        }
    }
}

@Composable
fun GearItemDetailDialog(
    item: GearItemInstance,
    armory: ArmoryState,
    onEquipOrUnequip: () -> Unit,
    onUpgrade: () -> Unit,
    onCombine: () -> Unit,
    onDismiss: () -> Unit,
    inMissionPause: Boolean = false,
    onToggleLock: (() -> Unit)? = null,
    onDismantle: (() -> Unit)? = null,
    onSwapSlot: (() -> Unit)? = null
) {
    val equippedIds = armory.resolvedEquippedGearIds()
    val isEquipped = equippedIds[item.slot] == item.id
    val equippedInSlot = armory.equippedItemForSlot(item.slot)
    val accent = gearRarityAccent(item.rarity)
    val setAccent = gearSetAccent(item.setId)
    val stats = GearCatalog.describeAttributes(item)
    val equippedStats = equippedInSlot?.let { GearCatalog.describeAttributes(it) }.orEmpty()
    val power = CombatPowerCalculator.itemPowerScore(item)
    val eqPower = equippedInSlot?.let { CombatPowerCalculator.itemPowerScore(it) } ?: 0
    val delta = if (isEquipped) 0 else power - eqPower
    val nextTier = item.rarity.nextTier()
    val unlockedCount = armory.resolvedGearItems().count { it.slot == item.slot && it.rarity == item.rarity && !it.isLocked }
    val canCombine = !inMissionPause && !item.isLocked && nextTier != null && unlockedCount >= GearCatalog.COMBINE_REQUIRED_COUNT
    val quote = ProgressionSystem.quoteGearUpgrade(item, armory.playerLevel, armory.credits, armory.gems)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xC205080B))
                .padding(14.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier
                    .widthIn(min = 300.dp, max = 460.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(TacticalSurface)
                    .border(1.5.dp, accent, RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(13.dp)
                    .testTag("gear_detail_dialog")
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(TacticalBg)
                            .border(1.2.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    ) {
                        GearBlueprintIcon(
                            slot = item.slot,
                            accent = accent,
                            modifier = Modifier.fillMaxSize().padding(6.dp)
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = EquipmentSetCatalog.setPieceTitle(item.setId, item.slot),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TacticalBone,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            MiniBadge(item.rarity.label, accent)
                            MiniBadge(item.setId.displayName.uppercase(), setAccent)
                            MiniBadge("LV.${item.safeLevel}/${item.rarity.maxItemLevel}", TacticalEmerald)
                            if (item.isLocked) {
                                MiniBadge(stringResource(R.string.eq_locked_badge), TacticalCyan)
                            }
                        }
                        Text(
                            text = "ID #${item.id.takeLast(10)}",
                            style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 8.sp)
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("gear_detail_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.version_history_close),
                            tint = TacticalMuted
                        )
                    }
                }

                if (inMissionPause) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(TacticalAmber.copy(alpha = 0.14f))
                            .border(1.dp, TacticalAmberBright.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("gear_detail_mission_lock")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = TacticalAmberBright, modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(R.string.eq_mission_inspect_banner),
                            style = MaterialTheme.typography.labelSmall.copy(color = TacticalAmberBright, fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
                        )
                    }
                }

                // Power comparison strip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(TacticalBg)
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = TacticalAmberBright, modifier = Modifier.size(15.dp))
                        Text(
                            text = "$power PWR",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TacticalAmberBright,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        )
                    }
                    if (isEquipped) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = TacticalEmerald, modifier = Modifier.size(14.dp))
                            Text(
                                text = stringResource(R.string.armory_equipped),
                                style = MaterialTheme.typography.labelSmall.copy(color = TacticalEmerald, fontWeight = FontWeight.Bold)
                            )
                        }
                    } else {
                        val deltaColor = when {
                            delta > 0 -> TacticalEmerald
                            delta < 0 -> TacticalCrimson
                            else -> TacticalMuted
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (equippedInSlot != null) stringResource(R.string.eq_compare_title) else stringResource(R.string.eq_compare_empty),
                                style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 8.5.sp)
                            )
                            Text(
                                text = if (delta > 0) "+$delta" else "$delta",
                                style = MaterialTheme.typography.labelLarge.copy(color = deltaColor, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            )
                        }
                    }
                }

                // Stats comparison list
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    stats.forEachIndexed { idx, stat ->
                        val eqStat = if (!isEquipped) equippedStats.getOrNull(idx) else null
                        val statColor = if (stat.affectsWeapon) TacticalAmberBright else TacticalCyan
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(TacticalBg.copy(alpha = 0.72f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = stat.label,
                                style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 9.5.sp),
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (eqStat != null) {
                                    Text(
                                        text = eqStat.valueText,
                                        style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 9.sp)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = TacticalMuted,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                                Text(
                                    text = stat.valueText,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = statColor,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.5.sp
                                    )
                                )
                            }
                        }
                    }
                }

                // Primary action buttons (all 48.dp min)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            onEquipOrUnequip()
                            onDismiss()
                        },
                        enabled = !inMissionPause,
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isEquipped) TacticalBg else accent,
                            contentColor = if (isEquipped) TacticalBone else TacticalBg
                        ),
                        border = if (isEquipped) BorderStroke(1.dp, TacticalCrimson.copy(alpha = 0.7f)) else null,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(if (isEquipped) "unequip_slot_${item.slot.name.lowercase()}" else "equip_item_${item.id}")
                    ) {
                        Icon(
                            imageVector = if (isEquipped) Icons.Filled.RemoveCircleOutline else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (isEquipped) TacticalCrimson else TacticalBg,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isEquipped) stringResource(R.string.gear_unequip) else stringResource(R.string.armory_equip),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isEquipped) TacticalBone else TacticalBg
                            )
                        )
                    }

                    Button(
                        onClick = {
                            onDismiss()
                            onUpgrade()
                        },
                        enabled = !inMissionPause,
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (quote.eligible && !inMissionPause) TacticalAmberBright else TacticalBg,
                            contentColor = if (quote.eligible && !inMissionPause) TacticalBg else TacticalMuted
                        ),
                        border = if (!quote.eligible || inMissionPause) BorderStroke(1.dp, TacticalBorder) else null,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("upgrade_gear_${item.id}")
                    ) {
                        Icon(
                            imageVector = if (quote.eligible && !inMissionPause) Icons.Filled.ArrowUpward else Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.armory_upgrade),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                }

                // Lock / Unlock & Dismantle utility row
                if (onToggleLock != null || onDismantle != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (onToggleLock != null) {
                            OutlinedButton(
                                onClick = onToggleLock,
                                enabled = !inMissionPause,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (item.isLocked) TacticalCyan else TacticalBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("lock_item_${item.id}")
                            ) {
                                Icon(
                                    imageVector = if (item.isLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = if (item.isLocked) TacticalCyan else TacticalBone,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (item.isLocked) stringResource(R.string.eq_unlock_item) else stringResource(R.string.eq_lock_item),
                                    color = if (item.isLocked) TacticalCyan else TacticalBone,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                        if (onDismantle != null) {
                            val canDismantle = !inMissionPause && !isEquipped && !item.isLocked
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onDismantle()
                                },
                                enabled = canDismantle,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (canDismantle) TacticalCrimson.copy(alpha = 0.75f) else TacticalBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("dismantle_item_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = null,
                                    tint = if (canDismantle) TacticalCrimson else TacticalMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${stringResource(R.string.eq_dismantle_action)} (+${InventoryCatalog.salvageCreditsForGear(item)})",
                                    maxLines = 1,
                                    color = if (canDismantle) TacticalCrimson else TacticalMuted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }

                if (onSwapSlot != null && isEquipped) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSwapSlot()
                        },
                        enabled = !inMissionPause,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, EqPalette.HoloCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("swap_slot_${item.slot.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = null,
                            tint = EqPalette.HoloCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${stringResource(R.string.eq_swap_gear)} ${item.slot.displayName}",
                            color = EqPalette.HoloCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }

                if (nextTier != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onCombine()
                        },
                        enabled = canCombine,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(
                            1.dp,
                            if (canCombine) gearRarityAccent(nextTier) else TacticalBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("combine_item_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = if (canCombine) gearRarityAccent(nextTier) else TacticalMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                item.isLocked -> "UNLOCK ITEM TO FORGE"
                                canCombine -> "${stringResource(R.string.gear_combine_action)} → ${nextTier.label}"
                                else -> "${stringResource(R.string.gear_combine_need)} ($unlockedCount/3)"
                            },
                            color = if (canCombine) gearRarityAccent(nextTier) else TacticalMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MiniBadge(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(0.75.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = accent,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 8.sp
            )
        )
    }
}

@Composable
fun CompactWeaponTile(
    weapon: WeaponType,
    armory: ArmoryState,
    onEquip: () -> Unit,
    modifier: Modifier = Modifier,
    inMissionPause: Boolean = false
) {
    val equipped = armory.equippedWeapon == weapon
    val lvl = armory.weaponLevel(weapon)
    val accent = weaponAccent(weapon)
    val dmg = armory.effectiveDamage(weapon).roundToInt()
    val dmgText = if (weapon.pellets > 1) "$dmg×${weapon.pellets}" else "$dmg"
    val canEquip = !equipped && !inMissionPause

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (equipped) accent.copy(alpha = 0.12f) else TacticalSurface.copy(alpha = 0.90f))
            .border(
                width = if (equipped) 1.5.dp else 1.dp,
                color = if (equipped) accent else TacticalBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(9.dp)
            .testTag("equipment_weapon_${weapon.name.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(TacticalBg)
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
            ) {
                WeaponBlueprintIcon(
                    weapon = weapon,
                    accent = accent,
                    locked = false,
                    modifier = Modifier.fillMaxSize().padding(3.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = weapon.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TacticalBone,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MiniBadge(weapon.roleLabel, accent)
                    LevelPips(current = lvl, max = ArmoryState.MAX_WEAPON_LEVEL, accent = accent)
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconStatChip(Icons.Filled.Whatshot, dmgText, TacticalAmberBright, Modifier.weight(1f))
            IconStatChip(Icons.Filled.Sync, "${"%.1f".format(armory.effectiveReloadTime(weapon))}s", TacticalEmerald, Modifier.weight(1f))
            IconStatChip(Icons.Filled.Adjust, "${armory.effectiveRangeMeters(weapon)}m", TacticalCyan, Modifier.weight(1f))
            IconStatChip(Icons.Filled.Inventory2, "${armory.effectiveMagSize(weapon)}", TacticalBone, Modifier.weight(0.9f))
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        equipped -> TacticalEmerald.copy(alpha = 0.2f)
                        inMissionPause -> TacticalSurface
                        else -> TacticalAmber
                    }
                )
                .border(
                    1.dp,
                    when {
                        equipped -> TacticalEmerald
                        inMissionPause -> TacticalBorder
                        else -> TacticalAmber
                    },
                    RoundedCornerShape(8.dp)
                )
                .clickable(enabled = canEquip, onClick = onEquip)
                .testTag("equipment_equip_${weapon.name.lowercase()}")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = when {
                        equipped -> Icons.Filled.CheckCircle
                        inMissionPause -> Icons.Filled.Lock
                        else -> Icons.Filled.RadioButtonUnchecked
                    },
                    contentDescription = null,
                    tint = when {
                        equipped -> TacticalEmerald
                        inMissionPause -> TacticalMuted
                        else -> TacticalBg
                    },
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = when {
                        equipped -> stringResource(R.string.armory_equipped)
                        inMissionPause -> stringResource(R.string.eq_locked_badge)
                        else -> stringResource(R.string.armory_equip)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = when {
                            equipped -> TacticalEmerald
                            inMissionPause -> TacticalMuted
                            else -> TacticalBg
                        },
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun IconStatChip(
    icon: ImageVector,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(TacticalBg.copy(alpha = 0.85f))
            .border(0.75.dp, TacticalBorder.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
            .padding(horizontal = 4.dp, vertical = 3.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(10.dp))
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = color,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp
            )
        )
    }
}

@Composable
fun CompactArmorCard(kind: ArmorUpgradeKind, armory: ArmoryState) {
    val lvl = armory.armorLevel(kind)
    val statSummary = when (kind) {
        ArmorUpgradeKind.KEVLAR_CARRIER -> "${armory.maxShield().roundToInt()} ARMOR"
        ArmorUpgradeKind.REACTIVE_PLATING -> "${(armory.damageMitigation() * 100f).roundToInt()}% MITIG."
        ArmorUpgradeKind.SHIELD_CAPACITOR -> "${"%.1f".format(armory.shieldRegenPerSec())}/s REGEN"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(TacticalSurface.copy(alpha = 0.90f))
            .border(1.dp, TacticalCyan.copy(alpha = 0.42f), RoundedCornerShape(11.dp))
            .padding(9.dp)
            .testTag("equipment_armor_${kind.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(TacticalBg)
                .border(1.dp, TacticalCyan.copy(alpha = 0.4f), RoundedCornerShape(7.dp))
        ) {
            ArmorBlueprintIcon(kind = kind, accent = TacticalCyan, modifier = Modifier.fillMaxSize().padding(3.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Text(
                text = kind.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(color = TacticalBone, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            )
            LevelPips(current = lvl, max = kind.maxLevel, accent = TacticalCyan)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MiniBadge("LV.$lvl", TacticalCyan)
            Text(statSummary, style = MaterialTheme.typography.labelSmall.copy(color = TacticalCyan, fontWeight = FontWeight.Bold, fontSize = 9.sp))
        }
    }
}

@Composable
fun CompactBoostCard(kind: HealthBoostKind, armory: ArmoryState) {
    val valCount = armory.boostLevel(kind)
    val accent = if (kind == HealthBoostKind.OVERCHARGE_CELL) TacticalAmberBright else TacticalEmerald
    val badge = if (kind.isPermanent) "LV.$valCount" else "×$valCount"
    val detail = when (kind) {
        HealthBoostKind.COMBAT_VITALITY -> "${armory.maxHp().roundToInt()} HP"
        HealthBoostKind.MED_STIM_REGEN -> "${"%.1f".format(armory.hpRegenPerSec())}/s"
        HealthBoostKind.AUTO_MEDKIT -> "+50 HP"
        HealthBoostKind.NANO_SHIELD_PACK -> "+45 SHD"
        HealthBoostKind.OVERCHARGE_CELL -> "10s SURGE"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(TacticalSurface.copy(alpha = 0.90f))
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(11.dp))
            .padding(9.dp)
            .testTag("equipment_boost_${kind.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(TacticalBg)
                .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(7.dp))
        ) {
            HealthBoostBlueprintIcon(kind = kind, accent = accent, modifier = Modifier.fillMaxSize().padding(3.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Text(
                text = kind.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(color = TacticalBone, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            )
            LevelPips(current = valCount, max = kind.maxCount, accent = accent)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MiniBadge(badge, accent)
            Text(detail, style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold, fontSize = 9.sp))
        }
    }
}

@Composable
fun CompactEmptyCard(
    icon: ImageVector,
    label: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(TacticalBg.copy(alpha = 0.72f))
            .border(1.dp, TacticalBorder, RoundedCornerShape(11.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = TacticalMuted, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = TacticalBone.copy(alpha = 0.85f), fontSize = 10.5.sp),
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = TacticalBg),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Storefront, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(actionLabel, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.5.sp))
            }
        }
    }
}
