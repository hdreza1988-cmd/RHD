package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.game.*
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalEmerald
import kotlin.math.roundToInt

/**
 * Diablo IV-inspired Character-Centered GEAR tab:
 * - Central tactical operator artwork flanked by the 5 canonical equipment slots
 *   (CHEST, GLOVES, PANTS on left; RING, BOOTS + Set Synergy on right)
 * - Separate prominently docked Equipped Weapon slot
 * - Compact authoritative Combat Stat strip (derived directly from CombatPowerCalculator)
 * - Organized secondary section ("DEFENSE & TACTICAL SYSTEMS") housing Armor Upgrades,
 *   Permanent Boosts, and Field Consumables moved out of the removed DEFENSE tab.
 */
@Composable
fun GearCharacterTabContent(
    armory: ArmoryState,
    inMissionPause: Boolean,
    isWide: Boolean,
    unclaimedMilestones: List<ChapterMilestoneReward>,
    isAccount: Boolean,
    isLocalTestMode: Boolean,
    onClaimChapterMilestone: (Int) -> Unit,
    onSignIn: () -> Unit,
    onTapGearSlot: (GearSlot, GearItemInstance?) -> Unit,
    onTapEquippedWeapon: () -> Unit,
    onOpenSetsTab: () -> Unit,
    onOpenStore: () -> Unit,
    onUpgradeArmor: ((ArmorUpgradeKind) -> Unit)?,
    onBuyHealthBoost: ((HealthBoostKind) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val snapshot = remember(armory) { armory.combatStatsSnapshot() }
    val activeSets = remember(armory) { armory.equipmentSetStatuses().filter { it.activeTierCount > 0 } }
    var defenseExpanded by remember { mutableStateOf(true) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 14.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("equipment_gear_scroll")
    ) {
        if (unclaimedMilestones.isNotEmpty()) {
            item(key = "chapter_milestones") {
                ChapterMilestoneBanner(
                    rewards = unclaimedMilestones,
                    isAccount = isAccount,
                    canClaimInSandbox = isLocalTestMode,
                    onClaim = onClaimChapterMilestone,
                    onSignIn = onSignIn
                )
            }
        }

        item(key = "gear_character_paperdoll") {
            CharacterPaperDollArena(
                armory = armory,
                snapshot = snapshot,
                activeSets = activeSets,
                isWide = isWide,
                onTapGearSlot = onTapGearSlot,
                onTapEquippedWeapon = onTapEquippedWeapon,
                onOpenSetsTab = onOpenSetsTab
            )
        }

        item(key = "gear_compact_combat_stats") {
            CompactCombatStatStrip(snapshot = snapshot)
        }

        item(key = "gear_defense_systems_header") {
            DefenseSystemsSectionHeader(
                armory = armory,
                expanded = defenseExpanded,
                onToggle = { defenseExpanded = !defenseExpanded }
            )
        }

        if (defenseExpanded) {
            item(key = "gear_armor_sub_label") {
                InventorySectionLabel(
                    title = stringResource(R.string.eq_armor_section),
                    countText = "${ArmorUpgradeKind.entries.size} SYSTEMS",
                    accent = EqPalette.HoloCyan
                )
            }
            items(ArmorUpgradeKind.entries, key = { "def_armor_${it.name}" }) { kind ->
                DefenseArmorUpgradeRow(
                    kind = kind,
                    armory = armory,
                    inMissionPause = inMissionPause,
                    onUpgrade = onUpgradeArmor?.let { cb -> { cb(kind) } },
                    onOpenStore = onOpenStore
                )
            }

            item(key = "gear_perm_boosts_sub_label") {
                InventorySectionLabel(
                    title = stringResource(R.string.eq_boosts_section),
                    countText = "${HealthBoostKind.entries.count { it.isPermanent }} SYSTEMS",
                    accent = TacticalEmerald
                )
            }
            items(
                items = HealthBoostKind.entries.filter { it.isPermanent },
                key = { "def_perm_${it.name}" }
            ) { kind ->
                DefenseBoostOrConsumableRow(
                    kind = kind,
                    armory = armory,
                    inMissionPause = inMissionPause,
                    onAction = onBuyHealthBoost?.let { cb -> { cb(kind) } },
                    onOpenStore = onOpenStore
                )
            }

            item(key = "gear_consumables_sub_label") {
                InventorySectionLabel(
                    title = stringResource(R.string.eq_consumables_section),
                    countText = "${HealthBoostKind.entries.count { !it.isPermanent }} PACKS",
                    accent = EqPalette.GoldLegendary
                )
            }
            items(
                items = HealthBoostKind.entries.filterNot { it.isPermanent },
                key = { "def_pack_${it.name}" }
            ) { kind ->
                DefenseBoostOrConsumableRow(
                    kind = kind,
                    armory = armory,
                    inMissionPause = inMissionPause,
                    onAction = onBuyHealthBoost?.let { cb -> { cb(kind) } },
                    onOpenStore = onOpenStore
                )
            }
        }
    }
}

@Composable
private fun CharacterPaperDollArena(
    armory: ArmoryState,
    snapshot: CombatStatsSnapshot,
    activeSets: List<EquipmentSetStatus>,
    isWide: Boolean,
    onTapGearSlot: (GearSlot, GearItemInstance?) -> Unit,
    onTapEquippedWeapon: () -> Unit,
    onOpenSetsTab: () -> Unit
) {
    val equippedCount = armory.equippedGearItems().size
    val slotHeight = if (isWide) 54.dp else 74.dp
    val centerHeight = if (isWide) 176.dp else 252.dp
    val slotGap = if (isWide) 5.dp else 6.dp

    Column(
        verticalArrangement = Arrangement.spacedBy(if (isWide) 5.dp else 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    listOf(EqPalette.NavyPanel, EqPalette.ObsidianVoid, EqPalette.NavyPanel)
                )
            )
            .border(1.2.dp, EqPalette.BorderCyan.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
            .padding(if (isWide) 8.dp else 10.dp)
            .testTag("equipped_gear_set_panel")
    ) {
        // Subtle header inside paper-doll arena
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(EqPalette.HoloCyan)
                )
                Text(
                    text = stringResource(R.string.gear_equipped_set_title),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = EqPalette.HoloCyan,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                        fontSize = 9.5.sp
                    )
                )
            }
            Text(
                text = "$equippedCount/5 SLOTS • PWR ${snapshot.combatPower}",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (equippedCount == 5) EqPalette.GoldMythic else EqPalette.TextMuted,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                )
            )
        }

        // Diablo IV Paper-Doll Composition: Left Slots | Central Operator + Weapon | Right Slots
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Left Slot Column: CHEST, GLOVES, PANTS
            Column(
                verticalArrangement = Arrangement.spacedBy(slotGap),
                modifier = Modifier.width(if (isWide) 132.dp else 98.dp)
            ) {
                listOf(GearSlot.CHEST, GearSlot.GLOVES, GearSlot.PANTS).forEach { slot ->
                    val item = armory.equippedItemForSlot(slot)
                    PaperDollGearSlotCard(
                        slot = slot,
                        equippedItem = item,
                        fallbackRarity = armory.equippedGearRarity(slot),
                        onClick = { onTapGearSlot(slot, item) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = slotHeight)
                    )
                }
            }

            // Center Column: Operator Holographic Chamber + Docked Equipped Weapon Slot
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(centerHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .background(EqPalette.ObsidianVoid)
                        .border(
                            1.dp,
                            Brush.verticalGradient(
                                listOf(
                                    EqPalette.HoloCyan.copy(alpha = 0.45f),
                                    EqPalette.ArcanePurple.copy(alpha = 0.28f),
                                    EqPalette.HoloCyan.copy(alpha = 0.55f)
                                )
                            ),
                            RoundedCornerShape(12.dp)
                        )
                        .testTag("equipment_character_centerpiece")
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_operator_centerpiece_1797790698870),
                        contentDescription = stringResource(R.string.eq_operator_art_desc),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    // Subtle top/bottom vignette blending cleanly into obsidian edges
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        EqPalette.ObsidianVoid.copy(alpha = 0.28f),
                                        Color.Transparent,
                                        Color.Transparent,
                                        EqPalette.ObsidianVoid.copy(alpha = 0.62f)
                                    )
                                )
                            )
                    )
                    // Clean weapon socket docked at the bottom edge so operator face/chest stay unobstructed
                    EquippedWeaponSocketBar(
                        armory = armory,
                        snapshot = snapshot,
                        onClick = onTapEquippedWeapon,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(6.dp)
                    )
                }
            }

            // Right Slot Column: RING, BOOTS, Set Synergy Tile
            Column(
                verticalArrangement = Arrangement.spacedBy(slotGap),
                modifier = Modifier.width(if (isWide) 132.dp else 98.dp)
            ) {
                listOf(GearSlot.RING, GearSlot.BOOTS).forEach { slot ->
                    val item = armory.equippedItemForSlot(slot)
                    PaperDollGearSlotCard(
                        slot = slot,
                        equippedItem = item,
                        fallbackRarity = armory.equippedGearRarity(slot),
                        onClick = { onTapGearSlot(slot, item) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = slotHeight)
                    )
                }

                SetSynergyPaperDollTile(
                    activeSets = activeSets,
                    onClick = onOpenSetsTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = slotHeight)
                )
            }
        }
    }
}

@Composable
private fun PaperDollGearSlotCard(
    slot: GearSlot,
    equippedItem: GearItemInstance?,
    fallbackRarity: GearRarity?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveRarity = equippedItem?.rarity ?: fallbackRarity
    val accent = effectiveRarity?.let { gearRarityAccent(it) } ?: EqPalette.TextMuted
    val setAccent = equippedItem?.let { gearSetAccent(it.setId) }
    val isEquipped = effectiveRarity != null
    val isHighTier = effectiveRarity == GearRarity.LEGENDARY || effectiveRarity == GearRarity.MYTHIC

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isEquipped) {
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = if (isHighTier) 0.19f else 0.12f), EqPalette.NavyElevated)
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(EqPalette.ObsidianVoid.copy(alpha = 0.85f), EqPalette.NavyPanel)
                    )
                }
            )
            .then(
                if (isEquipped) {
                    Modifier.border(
                        width = if (isHighTier) 1.5.dp else 1.2.dp,
                        brush = eqRarityFrameBrush(effectiveRarity),
                        shape = RoundedCornerShape(10.dp)
                    )
                } else {
                    Modifier.border(1.dp, EqPalette.BorderNavy, RoundedCornerShape(10.dp))
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .testTag("equipped_slot_${slot.name.lowercase()}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(EqPalette.ObsidianVoid)
                .border(1.dp, if (isEquipped) accent.copy(alpha = 0.7f) else EqPalette.BorderNavy, RoundedCornerShape(7.dp))
        ) {
            GearBlueprintIcon(
                slot = slot,
                accent = accent,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .alpha(if (isEquipped) 1f else 0.35f)
            )
            if (equippedItem != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .clip(RoundedCornerShape(topStart = 4.dp))
                        .background(EqPalette.ObsidianVoid.copy(alpha = 0.9f))
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "${equippedItem.safeLevel}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.sp
                        )
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = slot.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (isEquipped) EqPalette.TextPrimary else EqPalette.TextMuted,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 9.sp
                    )
                )
                if (setAccent != null) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(setAccent)
                    )
                }
            }
            Text(
                text = effectiveRarity?.shortCode ?: stringResource(R.string.eq_slot_empty_hint),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (isEquipped) accent else EqPalette.HoloCyan.copy(alpha = 0.72f),
                    fontWeight = if (isEquipped) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 8.sp
                )
            )
        }
    }
}

@Composable
private fun EquippedWeaponSocketBar(
    armory: ArmoryState,
    snapshot: CombatStatsSnapshot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val weapon = armory.equippedWeapon
    val lvl = armory.weaponLevel(weapon)
    val accent = weaponAccent(weapon)
    val dmg = if (weapon.pellets > 1) {
        "${snapshot.effectiveWeaponDamage.roundToInt()}×${weapon.pellets}"
    } else {
        "${snapshot.effectiveWeaponDamage.roundToInt()}"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(EqPalette.NavyPanel.copy(alpha = 0.94f))
            .border(1.2.dp, EqPalette.ElectricBlueBright.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("equipped_weapon_slot")
    ) {
        Box(
            modifier = Modifier
                .width(54.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(EqPalette.ObsidianVoid)
                .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
        ) {
            WeaponBlueprintIcon(
                weapon = weapon,
                accent = accent,
                locked = false,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(1.dp), modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.eq_equipped_weapon_label),
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = EqPalette.HoloCyan,
                    fontSize = 7.5.sp,
                    letterSpacing = 0.8.sp
                )
            )
            Text(
                text = "${weapon.displayName} • LV.$lvl",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = EqPalette.TextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.5.sp
                )
            )
        }

        MiniBadge("DMG $dmg", EqPalette.GoldMythic)
    }
}

@Composable
private fun SetSynergyPaperDollTile(
    activeSets: List<EquipmentSetStatus>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = activeSets.maxByOrNull { it.equippedCount }
    val accent = primary?.let { gearSetAccent(it.setId) } ?: EqPalette.ArcanePurpleBright

    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (primary != null) accent.copy(alpha = 0.14f) else EqPalette.NavyPanel)
            .border(1.dp, if (primary != null) accent.copy(alpha = 0.78f) else EqPalette.BorderNavy, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("gear_set_synergy_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesomeMosaic,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = primary?.setId?.displayName?.uppercase() ?: "NO SET",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.5.sp
                )
            )
        }
        Text(
            text = if (primary != null) "${primary.equippedCount}/5 ACTIVE" else "VIEW SETS",
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = EqPalette.TextPrimary.copy(alpha = 0.85f),
                fontSize = 8.sp
            )
        )
    }
}

@Composable
private fun CompactCombatStatStrip(snapshot: CombatStatsSnapshot) {
    val dps = ((snapshot.effectiveWeaponDamage * snapshot.equippedWeapon.pellets.coerceAtLeast(1)) /
        snapshot.effectiveFireInterval.coerceAtLeast(0.04f)).roundToInt()
    val critPct = (snapshot.effectiveCritChance * 100f).roundToInt()
    val mitPct = (snapshot.damageMitigation * 100f).roundToInt()

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gear_compact_stats_strip")
    ) {
        CombatMetricPill(
            icon = Icons.Filled.Bolt,
            label = stringResource(R.string.eq_power_short),
            value = "${snapshot.combatPower}",
            sub = "LV.${snapshot.playerLevel}",
            accent = EqPalette.GoldMythic,
            modifier = Modifier.weight(1f)
        )
        CombatMetricPill(
            icon = Icons.Filled.Favorite,
            label = "HP",
            value = "${snapshot.maxHp.roundToInt()}",
            sub = "+${"%.1f".format(snapshot.hpRegenPerSec)}/s",
            accent = TacticalEmerald,
            modifier = Modifier.weight(1f)
        )
        CombatMetricPill(
            icon = Icons.Filled.Whatshot,
            label = stringResource(R.string.eq_stat_attack),
            value = "$dps DPS",
            sub = "$critPct% CRIT",
            accent = EqPalette.ElectricBlueBright,
            modifier = Modifier.weight(1f)
        )
        CombatMetricPill(
            icon = Icons.Filled.Shield,
            label = stringResource(R.string.eq_stat_defense),
            value = "${snapshot.maxShield.roundToInt()}",
            sub = "$mitPct% MIT",
            accent = EqPalette.HoloCyan,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CombatMetricPill(
    icon: ImageVector,
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(EqPalette.NavyPanel)
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(11.dp))
            Text(
                text = label,
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = EqPalette.TextMuted,
                    fontSize = 8.sp,
                    letterSpacing = 0.6.sp
                )
            )
        }
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge.copy(
                color = EqPalette.TextPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.5.sp
            )
        )
        Text(
            text = sub,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = accent,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp
            )
        )
    }
}

@Composable
private fun DefenseSystemsSectionHeader(
    armory: ArmoryState,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val armorCount = armory.purchasedArmorList().size
    val boostCount = armory.purchasedPermanentBoostsList().size + armory.ownedConsumablesList().size

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(EqPalette.NavyElevated)
            .border(1.dp, EqPalette.HoloCyan.copy(alpha = 0.45f), RoundedCornerShape(11.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 11.dp, vertical = 6.dp)
            .testTag("gear_defense_systems_section")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = EqPalette.HoloCyan,
                modifier = Modifier.size(16.dp)
            )
            Column {
                Text(
                    text = stringResource(R.string.eq_defense_systems_title),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = EqPalette.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.9.sp
                    )
                )
                Text(
                    text = stringResource(R.string.eq_defense_systems_sub),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = EqPalette.TextMuted,
                        fontSize = 8.5.sp
                    )
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MiniBadge("$armorCount ARM • $boostCount BST", EqPalette.HoloCyan)
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = EqPalette.TextPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DefenseArmorUpgradeRow(
    kind: ArmorUpgradeKind,
    armory: ArmoryState,
    inMissionPause: Boolean,
    onUpgrade: (() -> Unit)?,
    onOpenStore: () -> Unit
) {
    val lvl = armory.armorLevel(kind)
    val cost = kind.costForNext(lvl)
    val canAfford = cost != null && armory.credits >= cost && !inMissionPause
    val statSummary = when (kind) {
        ArmorUpgradeKind.KEVLAR_CARRIER -> "MAX ARMOR: ${armory.maxShield().roundToInt()}"
        ArmorUpgradeKind.REACTIVE_PLATING -> "MITIGATION: ${(armory.damageMitigation() * 100f).roundToInt()}%"
        ArmorUpgradeKind.SHIELD_CAPACITOR -> "RECHARGE: ${"%.1f".format(armory.shieldRegenPerSec())}/s"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(EqPalette.NavyPanel)
            .border(1.dp, EqPalette.HoloCyan.copy(alpha = if (lvl > 0) 0.55f else 0.25f), RoundedCornerShape(11.dp))
            .padding(9.dp)
            .testTag("equipment_armor_${kind.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .width(62.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(EqPalette.ObsidianVoid)
                .border(1.dp, EqPalette.HoloCyan.copy(alpha = 0.4f), RoundedCornerShape(7.dp))
        ) {
            ArmorBlueprintIcon(kind = kind, accent = EqPalette.HoloCyan, modifier = Modifier.fillMaxSize().padding(3.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = kind.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = EqPalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                )
                MiniBadge("LV.$lvl/${kind.maxLevel}", EqPalette.HoloCyan)
            }
            Text(
                text = "$statSummary • ${kind.subtitle}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(color = EqPalette.TextMuted, fontSize = 9.sp)
            )
            LevelPips(current = lvl, max = kind.maxLevel, accent = EqPalette.HoloCyan)
        }
        if (onUpgrade != null) {
            Button(
                onClick = onUpgrade,
                enabled = canAfford,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EqPalette.HoloCyan,
                    contentColor = EqPalette.ObsidianVoid,
                    disabledContainerColor = EqPalette.NavyElevated,
                    disabledContentColor = EqPalette.TextMuted
                ),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("equipment_armor_upgrade_${kind.name.lowercase()}")
            ) {
                Text(
                    text = if (cost == null) stringResource(R.string.armory_maxed) else "${stringResource(R.string.armory_upgrade)} $cost",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
                )
            }
        } else {
            OutlinedButton(
                onClick = onOpenStore,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_store), fontSize = 9.5.sp, color = EqPalette.HoloCyan)
            }
        }
    }
}

@Composable
private fun DefenseBoostOrConsumableRow(
    kind: HealthBoostKind,
    armory: ArmoryState,
    inMissionPause: Boolean,
    onAction: (() -> Unit)?,
    onOpenStore: () -> Unit
) {
    val current = armory.boostLevel(kind)
    val cost = kind.costForNext(current)
    val canAfford = cost != null && armory.credits >= cost && !inMissionPause
    val accent = if (kind == HealthBoostKind.OVERCHARGE_CELL) EqPalette.GoldLegendary else TacticalEmerald
    val badge = if (kind.isPermanent) "LV.$current/${kind.maxCount}" else "×$current/${kind.maxCount}"
    val detail = when (kind) {
        HealthBoostKind.COMBAT_VITALITY -> "MAX HP: ${armory.maxHp().roundToInt()}"
        HealthBoostKind.MED_STIM_REGEN -> "REGEN: ${"%.1f".format(armory.hpRegenPerSec())}/s"
        HealthBoostKind.AUTO_MEDKIT -> "+50 HP AUTO-HEAL"
        HealthBoostKind.NANO_SHIELD_PACK -> "+45 ARMOR PACK"
        HealthBoostKind.OVERCHARGE_CELL -> "10s SURGE CELL"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(EqPalette.NavyPanel)
            .border(1.dp, accent.copy(alpha = if (current > 0) 0.52f else 0.25f), RoundedCornerShape(11.dp))
            .padding(9.dp)
            .testTag("equipment_boost_${kind.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .width(62.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(EqPalette.ObsidianVoid)
                .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(7.dp))
        ) {
            HealthBoostBlueprintIcon(kind = kind, accent = accent, modifier = Modifier.fillMaxSize().padding(3.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = kind.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = EqPalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                )
                MiniBadge(badge, accent)
            }
            Text(
                text = detail,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(color = EqPalette.TextMuted, fontSize = 9.sp)
            )
            LevelPips(current = current, max = kind.maxCount, accent = accent)
        }
        if (onAction != null) {
            Button(
                onClick = onAction,
                enabled = canAfford,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = EqPalette.ObsidianVoid,
                    disabledContainerColor = EqPalette.NavyElevated,
                    disabledContentColor = EqPalette.TextMuted
                ),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("equipment_boost_action_${kind.name.lowercase()}")
            ) {
                val cta = when {
                    cost == null -> stringResource(R.string.armory_maxed)
                    kind.isPermanent -> "${stringResource(R.string.armory_upgrade)} $cost"
                    else -> "${stringResource(R.string.armory_buy)} $cost"
                }
                Text(
                    text = cta,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
                )
            }
        } else {
            OutlinedButton(
                onClick = onOpenStore,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_store), fontSize = 9.5.sp, color = accent)
            }
        }
    }
}

/**
 * Quick Slot Picker dialog when tapping an empty gear slot (or "SWAP" inside an equipped slot detail).
 */
@Composable
fun GearSlotQuickPickerDialog(
    slot: GearSlot,
    armory: ArmoryState,
    inMissionPause: Boolean,
    onEquipItem: (String) -> Unit,
    onOpenVaultForSlot: () -> Unit,
    onOpenStore: () -> Unit,
    onDismiss: () -> Unit
) {
    val slotItems = remember(armory.gearItems, armory.equippedGearIds, slot) {
        val eqId = armory.resolvedEquippedGearIds()[slot]
        armory.resolvedGearItems()
            .filter { it.slot == slot }
            .sortedWith(
                compareByDescending<GearItemInstance> { it.id == eqId }
                    .thenByDescending { it.rarity.tier }
                    .thenByDescending { it.safeLevel }
            )
    }
    val equippedInSlot = armory.equippedItemForSlot(slot)
    val equippedPower = equippedInSlot?.let { CombatPowerCalculator.itemPowerScore(it) } ?: 0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xC903060E))
                .padding(14.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .widthIn(min = 300.dp, max = 480.dp)
                    .fillMaxWidth()
                    .heightIn(max = 540.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(EqPalette.NavyPanel)
                    .border(1.4.dp, EqPalette.HoloCyan, RoundedCornerShape(14.dp))
                    .padding(13.dp)
                    .testTag("gear_slot_picker_dialog")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.eq_slot_picker_title, slot.displayName),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = EqPalette.TextPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("gear_slot_picker_close")) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.version_history_close), tint = EqPalette.TextMuted)
                    }
                }

                if (slotItems.isEmpty()) {
                    CompactEmptyCard(
                        icon = Icons.Filled.Inventory2,
                        label = stringResource(R.string.eq_slot_picker_empty, slot.displayName),
                        actionLabel = stringResource(R.string.action_go_to_store),
                        onAction = {
                            onDismiss()
                            onOpenStore()
                        }
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    ) {
                        items(slotItems, key = { "pick_${it.id}" }) { item ->
                            val isEq = equippedInSlot?.id == item.id
                            val pwr = CombatPowerCalculator.itemPowerScore(item)
                            val delta = pwr - equippedPower
                            val accent = gearRarityAccent(item.rarity)

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isEq) accent.copy(alpha = 0.14f) else EqPalette.ObsidianVoid)
                                    .border(1.dp, if (isEq) accent else EqPalette.BorderNavy, RoundedCornerShape(10.dp))
                                    .padding(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(EqPalette.NavyPanel)
                                        .border(1.dp, accent, RoundedCornerShape(7.dp))
                                ) {
                                    GearBlueprintIcon(slot = item.slot, accent = accent, modifier = Modifier.fillMaxSize().padding(3.dp))
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelLarge.copy(color = EqPalette.TextPrimary, fontSize = 11.5.sp)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        MiniBadge("LV.${item.safeLevel}", accent)
                                        MiniBadge("PWR $pwr", EqPalette.GoldMythic)
                                        if (!isEq && delta != 0) {
                                            MiniBadge(
                                                if (delta > 0) "+$delta" else "$delta",
                                                if (delta > 0) TacticalEmerald else Color(0xFFF87171)
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        onEquipItem(item.id)
                                        onDismiss()
                                    },
                                    enabled = !inMissionPause && !isEq,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isEq) TacticalEmerald else EqPalette.HoloCyan,
                                        contentColor = EqPalette.ObsidianVoid
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("slot_picker_equip_${item.id}")
                                ) {
                                    Text(
                                        text = if (isEq) stringResource(R.string.armory_equipped) else stringResource(R.string.armory_equip),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 9.5.sp
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenVaultForSlot()
                    },
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("slot_picker_open_vault")
                ) {
                    Text(stringResource(R.string.eq_open_vault), color = EqPalette.ArcanePurpleBright, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
