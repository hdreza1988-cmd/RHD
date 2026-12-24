package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.example.R
import com.example.game.ArmoryCategory
import com.example.game.ArmoryState
import com.example.game.ArmorUpgradeKind
import com.example.game.EquipmentSetCatalog
import com.example.game.GearCatalog
import com.example.game.GearRarity
import com.example.game.GearSetId
import com.example.game.GearSlot
import com.example.game.HealthBoostKind
import com.example.game.ProgressionSystem
import com.example.game.WeaponType
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun StoreOverlay(
    armory: ArmoryState,
    inMissionPause: Boolean,
    onUnlockOrUpgradeWeapon: (WeaponType) -> Unit,
    onUpgradeArmor: (ArmorUpgradeKind) -> Unit,
    onBuyHealthBoost: (HealthBoostKind) -> Unit,
    onBuyGear: (GearSlot) -> Unit,
    onBuySetCrate: (GearSetId, GearSlot, GearRarity) -> Unit = { _, _, _ -> },
    favoredSetId: GearSetId = GearSetId.VANGUARD,
    onOpenEquipment: () -> Unit,
    onBack: () -> Unit,
    earnedInMissionCredits: Int = 0,
    playerHpRatio: Float = 1f,
    playerShieldRatio: Float = 1f,
    purchaseFeedback: String? = null,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(ArmoryCategory.ALL) }
    var crateSet by remember { mutableStateOf(favoredSetId) }
    var crateSlot by remember { mutableStateOf(GearSlot.CHEST) }
    val ownedCount = armory.totalOwnedItemsCount()

    Box(modifier = modifier.fillMaxSize()) {
        WorkbenchBackdrop(gridAccent = TacticalAmber)

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            HubHeaderBar(
                title = stringResource(R.string.title_store),
                subtitle = stringResource(R.string.store_subtitle),
                subtitleColor = TacticalAmberBright,
                credits = armory.credits,
                gems = armory.gems,
                inMissionPause = inMissionPause,
                switchButtonLabel = "${stringResource(R.string.action_equipment)} ($ownedCount)",
                switchButtonIcon = Icons.Filled.Checkroom,
                switchButtonAccent = TacticalCyan,
                switchButtonTag = "store_to_equipment_button",
                backButtonTag = "store_back_button",
                onSwitchSection = onOpenEquipment,
                onBack = onBack
            )

            CategoryFilterRow(
                selectedCategory = selectedCategory,
                onSelect = { selectedCategory = it },
                tagPrefix = "store",
                rightBadgeText = if (inMissionPause) "LIVE SHOP • INSTANT APPLY" else null
            )

            if (inMissionPause) {
                LiveShopTelemetryBar(
                    hpRatio = playerHpRatio,
                    shieldRatio = playerShieldRatio,
                    activeWeaponName = armory.equippedWeapon.displayName,
                    earnedCredits = earnedInMissionCredits
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val sideWidth = (maxWidth * 0.28f).coerceIn(206.dp, 252.dp)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("store_catalog_list")
                    ) {
                        val showWeapons = selectedCategory == ArmoryCategory.ALL || selectedCategory == ArmoryCategory.WEAPONS
                        val showGear = selectedCategory == ArmoryCategory.ALL || selectedCategory == ArmoryCategory.GEAR
                        val showArmor = selectedCategory == ArmoryCategory.ALL || selectedCategory == ArmoryCategory.ARMOR
                        val showBoosts = selectedCategory == ArmoryCategory.ALL || selectedCategory == ArmoryCategory.HEALTH_BOOSTS

                        if (showWeapons) {
                            item(key = "hdr_store_weapons") {
                                InventorySectionLabel(
                                    title = "WEAPONS",
                                    countText = "${armory.ownedWeaponsList().size}/${WeaponType.entries.size} OWNED",
                                    accent = TacticalAmberBright
                                )
                            }
                            items(WeaponType.entries, key = { "sw_${it.name}" }) { weapon ->
                                StoreWeaponCard(
                                    weapon = weapon,
                                    armory = armory,
                                    onUnlockOrUpgrade = { onUnlockOrUpgradeWeapon(weapon) }
                                )
                            }
                        }

                        if (showArmor) {
                            item(key = "hdr_store_armor") {
                                InventorySectionLabel(
                                    title = "UPGRADES & ARMOR PROTECTION",
                                    countText = "${ArmorUpgradeKind.entries.size} TIERED UPGRADES",
                                    accent = TacticalCyan
                                )
                            }
                            items(ArmorUpgradeKind.entries, key = { "sa_${it.name}" }) { kind ->
                                StoreArmorCard(
                                    kind = kind,
                                    armory = armory,
                                    onUpgrade = { onUpgradeArmor(kind) }
                                )
                            }
                        }

                        if (showBoosts) {
                            item(key = "hdr_store_boosts") {
                                InventorySectionLabel(
                                    title = "SPECIAL BOOSTS & CONSUMABLES",
                                    countText = if (inMissionPause) "${HealthBoostKind.entries.size} ITEMS • INSTANT IN BATTLE" else "${HealthBoostKind.entries.size} ITEMS",
                                    accent = TacticalEmerald
                                )
                            }
                            items(HealthBoostKind.entries, key = { "sb_${it.name}" }) { kind ->
                                StoreHealthBoostCard(
                                    kind = kind,
                                    armory = armory,
                                    inMissionPause = inMissionPause,
                                    playerHpRatio = playerHpRatio,
                                    onBuy = { onBuyHealthBoost(kind) }
                                )
                            }
                        }

                        if (showGear) {
                            item(key = "hdr_store_gear") {
                                InventorySectionLabel(
                                    title = stringResource(R.string.store_gear_section),
                                    countText = "${GearSlot.entries.size} SLOTS • COMBINE 3→1 IN EQUIPMENT",
                                    accent = Color(0xFFC084FC)
                                )
                            }
                            item(key = "hint_store_gear") {
                                Text(
                                    text = "${stringResource(R.string.store_gear_hint)} • CURRENT SET: ${favoredSetId.displayName.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalMuted,
                                        fontSize = 9.sp,
                                        letterSpacing = 0.5.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            items(GearSlot.entries, key = { "sg_${it.name}" }) { slot ->
                                StoreGearCard(
                                    slot = slot,
                                    armory = armory,
                                    onBuy = { onBuyGear(slot) }
                                )
                            }
                            item(key = "hdr_store_set_crates") {
                                InventorySectionLabel(
                                    title = stringResource(R.string.store_set_crates_section),
                                    countText = stringResource(R.string.store_set_crates_hint),
                                    accent = TacticalCyan
                                )
                            }
                            item(key = "store_set_crate_card") {
                                SetSupplyCrateCard(
                                    gems = armory.gems,
                                    selectedSet = crateSet,
                                    selectedSlot = crateSlot,
                                    onSelectSet = { crateSet = it },
                                    onSelectSlot = { crateSlot = it },
                                    onBuyCommon = { onBuySetCrate(crateSet, crateSlot, GearRarity.COMMON) },
                                    onBuyUncommon = { onBuySetCrate(crateSet, crateSlot, GearRarity.UNCOMMON) }
                                )
                            }
                        }
                    }

                    LoadoutTelemetryPanel(
                        armory = armory,
                        modifier = Modifier
                            .width(sideWidth)
                            .fillMaxHeight()
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !purchaseFeedback.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xF2101A14))
                    .border(1.2.dp, TacticalEmerald.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("store_purchase_toast")
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = TacticalEmerald,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = purchaseFeedback.orEmpty(),
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        fontSize = 11.sp,
                        letterSpacing = 0.9.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun LiveShopTelemetryBar(
    hpRatio: Float,
    shieldRatio: Float,
    activeWeaponName: String,
    earnedCredits: Int
) {
    val safeHp = hpRatio.coerceIn(0f, 1f)
    val safeShield = shieldRatio.coerceIn(0f, 1f)
    val hpColor = when {
        safeHp > 0.55f -> TacticalEmerald
        safeHp > 0.28f -> TacticalAmberBright
        else -> TacticalCrimson
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xCC0E1419))
            .border(1.dp, TacticalAmber.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("store_live_telemetry_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(Icons.Filled.Favorite, contentDescription = null, tint = hpColor, modifier = Modifier.size(13.dp))
            Text(
                text = "HP ${(safeHp * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = hpColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(Icons.Filled.Shield, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(13.dp))
            Text(
                text = "ARMOR ${(safeShield * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            )
        }
        Text(
            text = "ACTIVE: $activeWeaponName",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalBone.copy(alpha = 0.9f),
                fontSize = 10.sp
            ),
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = TacticalAmberBright, modifier = Modifier.size(13.dp))
            Text(
                text = "+$earnedCredits CR RUN",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalAmberBright,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            )
        }
    }
}

@Composable
private fun StoreWeaponCard(
    weapon: WeaponType,
    armory: ArmoryState,
    onUnlockOrUpgrade: () -> Unit
) {
    val unlocked = armory.isWeaponUnlocked(weapon)
    val lvl = armory.weaponLevel(weapon)
    val cost = if (unlocked) armory.weaponUpgradeCost(weapon) else weapon.unlockCost
    val canAfford = cost != null && armory.credits >= cost
    val accent = weaponAccent(weapon)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TacticalSurface.copy(alpha = 0.90f))
            .border(1.dp, if (unlocked) accent.copy(alpha = 0.4f) else TacticalBorder, RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("store_weapon_${weapon.name.lowercase()}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(102.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(TacticalBg)
                .border(1.dp, accent.copy(alpha = if (unlocked) 0.42f else 0.18f), RoundedCornerShape(8.dp))
        ) {
            WeaponBlueprintIcon(
                weapon = weapon,
                accent = accent,
                locked = !unlocked,
                modifier = Modifier.fillMaxSize().padding(4.dp)
            )
            if (!unlocked) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = stringResource(R.string.campaign_locked),
                    tint = TacticalAmberBright.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = weapon.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (unlocked) TacticalBone else TacticalMuted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(weapon.roleLabel, style = MaterialTheme.typography.labelSmall.copy(color = accent, fontSize = 8.sp))
                }
                Text(
                    text = weapon.caliber,
                    maxLines = 1,
                    style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 8.5.sp)
                )
                if (unlocked) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(TacticalEmerald.copy(alpha = 0.18f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text("OWNED", style = MaterialTheme.typography.labelSmall.copy(color = TacticalEmerald, fontSize = 8.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }

            if (unlocked) {
                LevelPips(current = lvl, max = ArmoryState.MAX_WEAPON_LEVEL, accent = accent)
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .border(0.75.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(weapon.specialTitle, maxLines = 1, style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold, fontSize = 8.sp))
                }
                Text(
                    text = weapon.specialDesc,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(color = TacticalBone.copy(alpha = 0.78f), fontSize = 9.sp)
                )
            }

            WeaponSpecRow(weapon = weapon, armory = armory)
        }

        PurchaseActionButton(
            label = when {
                !unlocked -> stringResource(R.string.armory_unlock)
                cost == null -> stringResource(R.string.armory_maxed)
                else -> stringResource(R.string.armory_upgrade)
            },
            cost = cost,
            accent = accent,
            enabled = canAfford,
            onClick = onUnlockOrUpgrade,
            testTag = "store_weapon_action_${weapon.name.lowercase()}"
        )
    }
}

@Composable
private fun StoreArmorCard(
    kind: ArmorUpgradeKind,
    armory: ArmoryState,
    onUpgrade: () -> Unit
) {
    val lvl = armory.armorLevel(kind)
    val cost = kind.costForNext(lvl)
    val canAfford = cost != null && armory.credits >= cost
    val statSummary = when (kind) {
        ArmorUpgradeKind.KEVLAR_CARRIER -> "MAX ARMOR: ${armory.maxShield().roundToInt()}"
        ArmorUpgradeKind.REACTIVE_PLATING -> "MITIGATION: ${(armory.damageMitigation() * 100f).roundToInt()}%"
        ArmorUpgradeKind.SHIELD_CAPACITOR -> "RECHARGE: ${"%.1f".format(armory.shieldRegenPerSec())}/s"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TacticalSurface.copy(alpha = 0.90f))
            .border(1.dp, TacticalBorder, RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("store_armor_${kind.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .width(90.dp)
                .height(62.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(TacticalBg)
                .border(1.dp, TacticalCyan.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
        ) {
            ArmorBlueprintIcon(kind = kind, accent = TacticalCyan, modifier = Modifier.fillMaxSize().padding(4.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            Text(kind.title, style = MaterialTheme.typography.titleMedium.copy(color = TacticalBone, fontWeight = FontWeight.Bold, fontSize = 14.sp))
            Text(kind.subtitle, style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 10.sp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LevelPips(current = lvl, max = kind.maxLevel, accent = TacticalCyan)
                Text(statSummary, style = MaterialTheme.typography.labelSmall.copy(color = TacticalCyan, fontWeight = FontWeight.Bold, fontSize = 10.sp))
            }
        }

        PurchaseActionButton(
            label = if (cost == null) stringResource(R.string.armory_maxed) else stringResource(R.string.armory_upgrade),
            cost = cost,
            accent = TacticalCyan,
            enabled = canAfford,
            onClick = onUpgrade,
            testTag = "store_armor_action_${kind.name.lowercase()}"
        )
    }
}

@Composable
private fun StoreHealthBoostCard(
    kind: HealthBoostKind,
    armory: ArmoryState,
    inMissionPause: Boolean,
    playerHpRatio: Float,
    onBuy: () -> Unit
) {
    val current = armory.boostLevel(kind)
    val cost = kind.costForNext(current)
    val canAfford = cost != null && armory.credits >= cost
    val accent = if (kind == HealthBoostKind.OVERCHARGE_CELL) TacticalAmberBright else TacticalEmerald
    val canUseInstant = inMissionPause && !kind.isPermanent &&
        (kind != HealthBoostKind.AUTO_MEDKIT || playerHpRatio < 0.85f)
    val badgeText = when {
        kind == HealthBoostKind.COMBAT_VITALITY -> "MAX HP: ${armory.maxHp().roundToInt()}"
        kind == HealthBoostKind.MED_STIM_REGEN -> "REGEN: ${"%.1f".format(armory.hpRegenPerSec())}/s"
        else -> "OWNED: $current/${kind.maxCount}"
    }
    val actionLabel = when {
        canUseInstant -> "USE NOW"
        cost == null -> stringResource(R.string.armory_maxed)
        kind.isPermanent -> stringResource(R.string.armory_upgrade)
        else -> stringResource(R.string.armory_buy)
    }
    val effCost = if (canUseInstant) kind.baseCost else cost
    val effEnabled = if (canUseInstant) {
        armory.credits >= kind.baseCost
    } else {
        canAfford
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TacticalSurface.copy(alpha = 0.90f))
            .border(1.dp, TacticalBorder, RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("store_boost_${kind.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .width(90.dp)
                .height(62.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(TacticalBg)
                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
        ) {
            HealthBoostBlueprintIcon(kind = kind, accent = accent, modifier = Modifier.fillMaxSize().padding(4.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(kind.title, style = MaterialTheme.typography.titleMedium.copy(color = TacticalBone, fontWeight = FontWeight.Bold, fontSize = 14.sp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(if (kind.isPermanent) "PERM" else "PACK", style = MaterialTheme.typography.labelSmall.copy(color = accent, fontSize = 8.sp))
                }
            }
            Text(kind.subtitle, style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 10.sp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LevelPips(current = current, max = kind.maxCount, accent = accent)
                Text(badgeText, style = MaterialTheme.typography.labelSmall.copy(color = accent, fontWeight = FontWeight.Bold, fontSize = 10.sp))
            }
        }

        PurchaseActionButton(
            label = actionLabel,
            cost = effCost,
            accent = accent,
            enabled = effEnabled,
            onClick = onBuy,
            testTag = "store_boost_action_${kind.name.lowercase()}"
        )
    }
}

@Composable
private fun StoreGearCard(
    slot: GearSlot,
    armory: ArmoryState,
    onBuy: () -> Unit
) {
    val cost = slot.storeCost
    val canAfford = armory.credits >= cost
    val accent = gearRarityAccent(GearRarity.COMMON)
    val totalOwnedSlotPieces = GearRarity.entries.sumOf { armory.gearCount(slot, it) }
    val commonCount = armory.gearCount(slot, GearRarity.COMMON)
    val stats = GearCatalog.describeAttributes(slot, GearRarity.COMMON)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TacticalSurface.copy(alpha = 0.90f))
            .border(1.dp, TacticalBorder, RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("store_gear_${slot.name.lowercase()}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(TacticalBg)
                .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
        ) {
            GearBlueprintIcon(
                slot = slot,
                accent = accent,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = slot.itemTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TacticalBone,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFFC084FC).copy(alpha = 0.16f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = slot.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFFC084FC),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent.copy(alpha = 0.18f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = GearRarity.COMMON.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accent,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                if (totalOwnedSlotPieces > 0) {
                    Text(
                        text = "OWNED: $totalOwnedSlotPieces ($commonCount COMMON)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalEmerald,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }

            Text(
                text = slot.primaryFocus,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalBone.copy(alpha = 0.85f),
                    fontSize = 9.sp
                )
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (stat in stats.take(3)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(TacticalBg)
                            .border(0.5.dp, if (stat.affectsWeapon) TacticalAmber.copy(alpha = 0.4f) else TacticalCyan.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${stat.label}: ${stat.valueText}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (stat.affectsWeapon) TacticalAmberBright else TacticalCyan,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }

        PurchaseActionButton(
            label = stringResource(R.string.armory_buy),
            cost = cost,
            accent = Color(0xFFC084FC),
            enabled = canAfford,
            onClick = onBuy,
            testTag = "store_gear_buy_${slot.name.lowercase()}"
        )
    }
}

@Composable
private fun SetSupplyCrateCard(
    gems: Int,
    selectedSet: GearSetId,
    selectedSlot: GearSlot,
    onSelectSet: (GearSetId) -> Unit,
    onSelectSlot: (GearSlot) -> Unit,
    onBuyCommon: () -> Unit,
    onBuyUncommon: () -> Unit
) {
    val setAccent = gearSetAccent(selectedSet)
    val commonCost = ProgressionSystem.SET_SUPPLY_CRATE_GEM_COST
    val uncommonCost = ProgressionSystem.SET_UNCOMMON_CRATE_GEM_COST
    val canCommon = gems >= commonCost
    val canUncommon = gems >= uncommonCost

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TacticalSurface.copy(alpha = 0.92f))
            .border(1.2.dp, setAccent.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .padding(11.dp)
            .testTag("store_set_crate_card")
    ) {
        Text(
            text = "${EquipmentSetCatalog.setPieceTitle(selectedSet, selectedSlot)} (${selectedSet.roleLabel})",
            style = MaterialTheme.typography.titleMedium.copy(
                color = setAccent,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp
            )
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            GearSetId.entries.forEach { setId ->
                val selected = setId == selectedSet
                val color = gearSetAccent(setId)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) color.copy(alpha = 0.2f) else TacticalBg)
                        .border(1.dp, if (selected) color else TacticalBorder, RoundedCornerShape(8.dp))
                        .clickable { onSelectSet(setId) }
                        .padding(horizontal = 10.dp)
                        .testTag("crate_set_${setId.name.lowercase()}")
                ) {
                    Text(
                        text = setId.displayName.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (selected) color else TacticalMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp
                        )
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            GearSlot.entries.forEach { slot ->
                val selected = slot == selectedSlot
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) TacticalCyan.copy(alpha = 0.2f) else TacticalBg)
                        .border(1.dp, if (selected) TacticalCyan else TacticalBorder, RoundedCornerShape(8.dp))
                        .clickable { onSelectSlot(slot) }
                        .padding(horizontal = 10.dp)
                        .testTag("crate_slot_${slot.name.lowercase()}")
                ) {
                    Text(
                        text = slot.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (selected) TacticalBone else TacticalMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp
                        )
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            CrateGemButton(
                label = "COMMON",
                gemCost = commonCost,
                accent = gearRarityAccent(GearRarity.COMMON),
                enabled = canCommon,
                onClick = onBuyCommon,
                testTag = "buy_crate_common",
                modifier = Modifier.weight(1f)
            )
            CrateGemButton(
                label = "UNCOMMON",
                gemCost = uncommonCost,
                accent = gearRarityAccent(GearRarity.UNCOMMON),
                enabled = canUncommon,
                onClick = onBuyUncommon,
                testTag = "buy_crate_uncommon",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CrateGemButton(
    label: String,
    gemCost: Int,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (enabled) accent.copy(alpha = 0.22f) else TacticalBg.copy(alpha = 0.7f))
            .border(1.dp, if (enabled) accent else TacticalBorder, RoundedCornerShape(9.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Filled.Diamond,
            contentDescription = stringResource(R.string.currency_gems),
            tint = if (enabled) TacticalCyan else TacticalMuted,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = "$label • $gemCost",
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (enabled) TacticalBone else TacticalMuted,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
        )
    }
}
