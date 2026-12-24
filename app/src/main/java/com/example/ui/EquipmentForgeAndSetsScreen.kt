package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.R
import com.example.game.*
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalEmerald

/**
 * Dedicated SETS tab showcasing all 4 equipment sets (VANGUARD, AEGIS, PHANTOM, SENTINEL),
 * equipped/collected 5-slot matrices, and clearly distinct active/inactive 2/3/4/5-piece tiers.
 */
@Composable
fun SetsCollectionTabContent(
    armory: ArmoryState,
    modifier: Modifier = Modifier
) {
    val statuses = remember(armory.gearItems, armory.equippedGearIds, armory.gearInventory, armory.equippedGear) {
        armory.equipmentSetStatuses()
    }
    val activeTierCount = statuses.sumOf { it.activeTierCount }
    val activeSetNames = statuses.filter { it.activeTierCount > 0 }
        .joinToString(" • ") { "${it.setId.displayName} ${it.equippedCount}/5" }
        .ifBlank { "Equip 2+ matching set pieces to unlock bonuses" }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 14.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("equipment_sets_list")
    ) {
        item(key = "sets_overview_banner") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EqPalette.NavyPanel)
                    .border(1.dp, TacticalEmerald.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.eq_sets_overview_subtitle),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalEmerald,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.0.sp,
                            fontSize = 9.5.sp
                        )
                    )
                    Text(
                        text = activeSetNames,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = EqPalette.TextPrimary,
                            fontSize = 11.sp
                        )
                    )
                }
                MiniBadge("$activeTierCount ACTIVE TIERS", TacticalEmerald)
            }
        }

        item(key = "eq_sets_matrix") {
            EquipmentSetsMatrixSection(armory = armory)
        }
    }
}

/**
 * Dedicated FORGE tab combining:
 * 1) Equipment Level Upgrades (credit + gem upgrade quote & player-level cap check)
 * 2) Manual 3-to-1 Rarity Combination Forge (explicit locked-item exclusion warnings, never auto-combining)
 */
@Composable
fun ForgeWorkspaceTabContent(
    armory: ArmoryState,
    inMissionPause: Boolean,
    allItems: List<GearItemInstance>,
    equippedIds: Map<GearSlot, String>,
    readyToCombine: List<Pair<GearSlot, GearRarity>>,
    nearReadyRecipes: List<Pair<Triple<GearSlot, GearRarity, Int>, GearRarity>>,
    onOpenUpgradeDialog: (GearItemInstance) -> Unit,
    onOpenCombineDialog: (GearSlot, GearRarity) -> Unit,
    onOpenStore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val upgradeCandidates = remember(allItems, equippedIds, armory.playerLevel, armory.credits, armory.gems) {
        allItems.map { item ->
            val quote = ProgressionSystem.quoteGearUpgrade(item, armory.playerLevel, armory.credits, armory.gems)
            Triple(item, item.id == equippedIds[item.slot], quote)
        }.sortedWith(
            compareByDescending<Triple<GearItemInstance, Boolean, GearUpgradeQuote>> { it.second }
                .thenByDescending { it.third.eligible }
                .thenByDescending { it.first.rarity.tier }
                .thenByDescending { it.first.safeLevel }
        )
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 14.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("equipment_forge_list")
    ) {
        // Section A: 3-to-1 Combination Forge
        item(key = "forge_combine_hdr") {
            InventorySectionLabel(
                title = stringResource(R.string.eq_forge_combine_section),
                countText = "${readyToCombine.size} READY",
                accent = EqPalette.GoldLegendary
            )
        }

        if (readyToCombine.isEmpty() && nearReadyRecipes.isEmpty()) {
            item(key = "forge_empty") {
                CompactEmptyCard(
                    icon = Icons.Filled.AutoAwesome,
                    label = stringResource(R.string.eq_forge_empty),
                    actionLabel = stringResource(R.string.action_go_to_store),
                    onAction = onOpenStore
                )
            }
        } else {
            if (readyToCombine.isNotEmpty()) {
                items(
                    items = readyToCombine,
                    key = { "fr_${it.first.name}_${it.second.name}" }
                ) { (slot, sourceRarity) ->
                    val targetRarity = sourceRarity.nextTier() ?: return@items
                    val totalMatching = allItems.count { it.slot == slot && it.rarity == sourceRarity }
                    val unlockedOwned = allItems.count {
                        it.slot == slot && it.rarity == sourceRarity && !it.isLocked
                    }
                    val lockedCount = (totalMatching - unlockedOwned).coerceAtLeast(0)
                    ForgeRecipeCard(
                        slot = slot,
                        sourceRarity = sourceRarity,
                        targetRarity = targetRarity,
                        ownedCount = unlockedOwned,
                        lockedExcludedCount = lockedCount,
                        ready = !inMissionPause && unlockedOwned >= GearCatalog.COMBINE_REQUIRED_COUNT,
                        onCombineClick = { onOpenCombineDialog(slot, sourceRarity) }
                    )
                }
            }

            if (nearReadyRecipes.isNotEmpty()) {
                item(key = "forge_near_hdr") {
                    InventorySectionLabel(
                        title = stringResource(R.string.eq_forge_progress),
                        countText = "${nearReadyRecipes.size}",
                        accent = EqPalette.TextMuted
                    )
                }
                items(
                    items = nearReadyRecipes,
                    key = { "fn_${it.first.first.name}_${it.first.second.name}" }
                ) { (triple, targetRarity) ->
                    val (slot, sourceRarity, totalCount) = triple
                    val unlockedOwned = allItems.count {
                        it.slot == slot && it.rarity == sourceRarity && !it.isLocked
                    }
                    val lockedCount = (totalCount - unlockedOwned).coerceAtLeast(0)
                    ForgeRecipeCard(
                        slot = slot,
                        sourceRarity = sourceRarity,
                        targetRarity = targetRarity,
                        ownedCount = unlockedOwned,
                        lockedExcludedCount = lockedCount,
                        ready = false,
                        onCombineClick = {}
                    )
                }
            }
        }

        // Section B: Equipment Level Upgrades
        item(key = "forge_upgrades_hdr") {
            InventorySectionLabel(
                title = stringResource(R.string.eq_forge_upgrades_section),
                countText = "${upgradeCandidates.count { it.third.eligible }} READY",
                accent = EqPalette.HoloCyan
            )
        }

        if (upgradeCandidates.isEmpty()) {
            item(key = "forge_upgrades_empty") {
                CompactEmptyCard(
                    icon = Icons.Filled.Upgrade,
                    label = stringResource(R.string.equipment_empty_title),
                    actionLabel = stringResource(R.string.action_go_to_store),
                    onAction = onOpenStore
                )
            }
        } else {
            items(
                items = upgradeCandidates.take(24),
                key = { "fu_${it.first.id}" }
            ) { (item, isEquipped, quote) ->
                ForgeGearUpgradeCard(
                    item = item,
                    isEquipped = isEquipped,
                    quote = quote,
                    inMissionPause = inMissionPause,
                    onUpgradeClick = { onOpenUpgradeDialog(item) }
                )
            }
        }
    }
}

@Composable
private fun ForgeGearUpgradeCard(
    item: GearItemInstance,
    isEquipped: Boolean,
    quote: GearUpgradeQuote,
    inMissionPause: Boolean,
    onUpgradeClick: () -> Unit
) {
    val accent = gearRarityAccent(item.rarity)
    val atRarityMax = quote.currentLevel >= quote.maxLevelForRarity
    val atPlayerCap = !atRarityMax && quote.currentLevel >= quote.allowedLevelForPlayer
    val canOpenDialog = !inMissionPause && !atRarityMax && !atPlayerCap

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(EqPalette.NavyPanel)
            .border(1.dp, if (quote.eligible) EqPalette.HoloCyan.copy(alpha = 0.65f) else EqPalette.BorderNavy, RoundedCornerShape(11.dp))
            .padding(9.dp)
            .testTag("forge_upgrade_row_${item.id}")
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(EqPalette.ObsidianVoid)
                .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
        ) {
            GearBlueprintIcon(slot = item.slot, accent = accent, modifier = Modifier.fillMaxSize().padding(4.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = item.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(color = EqPalette.TextPrimary, fontSize = 11.5.sp),
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isEquipped) {
                    MiniBadge("EQP", TacticalEmerald)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                MiniBadge("LV.${item.safeLevel}/${quote.allowedLevelForPlayer}", accent)
                if (!atRarityMax && !atPlayerCap) {
                    MiniBadge("${quote.creditCost} CR", EqPalette.GoldMythic)
                    if (quote.gemCost > 0) {
                        MiniBadge("${quote.gemCost} GEM", EqPalette.HoloCyan)
                    }
                } else if (quote.blockReason != null) {
                    Text(
                        text = quote.blockReason,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(color = EqPalette.TextMuted, fontSize = 8.5.sp)
                    )
                }
            }
        }

        Button(
            onClick = onUpgradeClick,
            enabled = canOpenDialog,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (quote.eligible) EqPalette.HoloCyan else EqPalette.NavyElevated,
                contentColor = if (quote.eligible) EqPalette.ObsidianVoid else EqPalette.TextPrimary,
                disabledContainerColor = EqPalette.NavyElevated,
                disabledContentColor = EqPalette.TextMuted
            ),
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("forge_upgrade_item_${item.id}")
        ) {
            Text(
                text = when {
                    atRarityMax -> stringResource(R.string.armory_maxed)
                    atPlayerCap -> stringResource(R.string.eq_capped_label)
                    else -> stringResource(R.string.armory_upgrade)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
            )
        }
    }
}

@Composable
private fun ForgeRecipeCard(
    slot: GearSlot,
    sourceRarity: GearRarity,
    targetRarity: GearRarity,
    ownedCount: Int,
    lockedExcludedCount: Int,
    ready: Boolean,
    onCombineClick: () -> Unit
) {
    val srcAccent = gearRarityAccent(sourceRarity)
    val dstAccent = gearRarityAccent(targetRarity)
    val progress = (ownedCount.toFloat() / GearCatalog.COMBINE_REQUIRED_COUNT).coerceIn(0f, 1f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(if (ready) dstAccent.copy(alpha = 0.12f) else EqPalette.NavyPanel)
            .border(
                width = if (ready) 1.4.dp else 1.dp,
                color = if (ready) dstAccent.copy(alpha = 0.85f) else EqPalette.BorderNavy,
                shape = RoundedCornerShape(11.dp)
            )
            .padding(9.dp)
            .testTag(
                if (ready) "gear_combination_forge_row_${slot.name.lowercase()}_${sourceRarity.name.lowercase()}"
                else "forge_progress_${slot.name.lowercase()}_${sourceRarity.name.lowercase()}"
            )
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(EqPalette.ObsidianVoid)
                .border(1.dp, srcAccent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
        ) {
            GearBlueprintIcon(
                slot = slot,
                accent = srcAccent,
                modifier = Modifier.fillMaxSize().padding(4.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Text(
                text = slot.itemTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.copy(color = EqPalette.TextPrimary, fontSize = 12.sp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                MiniBadge("$ownedCount/3 ${sourceRarity.shortCode}", srcAccent)
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = if (ready) EqPalette.GoldMythic else EqPalette.TextMuted,
                    modifier = Modifier.size(12.dp)
                )
                MiniBadge(targetRarity.shortCode, dstAccent)
            }
            if (lockedExcludedCount > 0) {
                Text(
                    text = stringResource(R.string.eq_forge_locked_notice, lockedExcludedCount),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(color = EqPalette.GoldLegendary, fontSize = 8.5.sp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(EqPalette.ObsidianVoid)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .background(if (ready) dstAccent else srcAccent.copy(alpha = 0.7f))
                )
            }
        }

        if (ready) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(EqPalette.GoldLegendary)
                    .clickable(onClick = onCombineClick)
                    .padding(horizontal = 11.dp)
                    .testTag("forge_combine_${slot.name.lowercase()}_${sourceRarity.name.lowercase()}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = EqPalette.ObsidianVoid, modifier = Modifier.size(14.dp))
                    Text(
                        text = stringResource(R.string.gear_combine_action),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = EqPalette.ObsidianVoid,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.5.sp
                        )
                    )
                }
            }
        } else {
            val needCount = (GearCatalog.COMBINE_REQUIRED_COUNT - ownedCount).coerceAtLeast(1)
            MiniBadge("$needCount MORE", EqPalette.TextMuted)
        }
    }
}
