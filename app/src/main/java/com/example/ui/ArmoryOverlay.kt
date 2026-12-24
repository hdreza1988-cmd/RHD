package com.example.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.game.ArmoryState
import com.example.game.ArmorUpgradeKind
import com.example.game.GearSlot
import com.example.game.HealthBoostKind
import com.example.game.WeaponType

/**
 * Compatibility bridge for legacy ArmoryOverlay references.
 * Aligned with the current RHD architecture:
 * - Shared components (LoadoutTelemetryPanel, LevelPips, PurchaseActionButton) are defined exclusively in ArmorySharedComponents.kt.
 * - Store catalog and purchasing are in StoreOverlay.kt.
 * - Equipment loadout, inventory, and crafting forge are in EquipmentOverlay.kt.
 * - ArmoryCategory exhaustively covers ALL, WEAPONS, GEAR, ARMOR, HEALTH_BOOSTS.
 * - Obsolete RAILGUN references have been removed; only the 15 standard WeaponType entries are supported.
 */
@Deprecated(
    message = "Migrated to StoreOverlay and EquipmentOverlay in the current modular architecture.",
    replaceWith = ReplaceWith("StoreOverlay(armory, inMissionPause, onUnlockOrUpgradeWeapon, onUpgradeArmor, onBuyHealthBoost, onBuyGear, onOpenEquipment, onBack, modifier)")
)
@Composable
fun ArmoryOverlay(
    armory: ArmoryState,
    inMissionPause: Boolean,
    onUnlockOrUpgradeWeapon: (WeaponType) -> Unit,
    onUpgradeArmor: (ArmorUpgradeKind) -> Unit,
    onBuyHealthBoost: (HealthBoostKind) -> Unit,
    onBuyGear: (GearSlot) -> Unit = {},
    onOpenEquipment: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    StoreOverlay(
        armory = armory,
        inMissionPause = inMissionPause,
        onUnlockOrUpgradeWeapon = onUnlockOrUpgradeWeapon,
        onUpgradeArmor = onUpgradeArmor,
        onBuyHealthBoost = onBuyHealthBoost,
        onBuyGear = onBuyGear,
        onOpenEquipment = onOpenEquipment,
        onBack = onBack,
        modifier = modifier
    )
}
