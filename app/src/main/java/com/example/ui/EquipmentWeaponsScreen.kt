package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.example.game.ArmoryState
import com.example.game.WeaponType
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalEmerald
import kotlin.math.roundToInt

/**
 * Dedicated WEAPONS collection screen:
 * - Equipped Weapon Hero Showcase
 * - Responsive owned & locked arsenal grid
 * - Live weapon stats, equip + upgrade actions, and tap-to-inspect comparison modal
 */
@Composable
fun WeaponsCollectionTabContent(
    armory: ArmoryState,
    inMissionPause: Boolean,
    contentWidth: androidx.compose.ui.unit.Dp,
    onEquipWeapon: (WeaponType) -> Unit,
    onUpgradeWeapon: ((WeaponType) -> Unit)?,
    onOpenStore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ownedWeapons = remember(armory.unlockedWeapons) { armory.ownedWeaponsList() }
    val lockedWeapons = remember(armory.unlockedWeapons) {
        WeaponType.entries.filterNot { armory.isWeaponUnlocked(it) }
    }
    var inspectedWeapon by remember { mutableStateOf<WeaponType?>(null) }
    val columns = if (contentWidth >= 480.dp) 2 else 1

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 14.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("equipment_weapons_list")
    ) {
        item(key = "weapons_hero") {
            EquippedWeaponHeroShowcase(
                weapon = armory.equippedWeapon,
                armory = armory,
                inMissionPause = inMissionPause,
                onInspect = { inspectedWeapon = armory.equippedWeapon },
                onUpgrade = onUpgradeWeapon?.let { cb -> { cb(armory.equippedWeapon) } }
            )
        }

        item(key = "weapons_owned_hdr") {
            InventorySectionLabel(
                title = stringResource(R.string.eq_weapons_owned_section),
                countText = "${ownedWeapons.size}/${WeaponType.entries.size}",
                accent = EqPalette.HoloCyan
            )
        }

        val ownedRows = ownedWeapons.chunked(columns)
        items(ownedRows, key = { row -> "wpn_owned_${row.first().name}" }) { rowWeapons ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowWeapons.forEach { weapon ->
                    WeaponCollectionCard(
                        weapon = weapon,
                        armory = armory,
                        unlocked = true,
                        inMissionPause = inMissionPause,
                        onInspect = { inspectedWeapon = weapon },
                        onEquip = { onEquipWeapon(weapon) },
                        onUpgrade = onUpgradeWeapon?.let { cb -> { cb(weapon) } },
                        onOpenStore = onOpenStore,
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(columns - rowWeapons.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        if (lockedWeapons.isNotEmpty()) {
            item(key = "weapons_locked_hdr") {
                InventorySectionLabel(
                    title = stringResource(R.string.eq_weapons_locked_section),
                    countText = "${lockedWeapons.size}",
                    accent = EqPalette.TextMuted
                )
            }
            val lockedRows = lockedWeapons.chunked(columns)
            items(lockedRows, key = { row -> "wpn_locked_${row.first().name}" }) { rowWeapons ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    rowWeapons.forEach { weapon ->
                        WeaponCollectionCard(
                            weapon = weapon,
                            armory = armory,
                            unlocked = false,
                            inMissionPause = inMissionPause,
                            onInspect = { inspectedWeapon = weapon },
                            onEquip = {},
                            onUpgrade = null,
                            onOpenStore = onOpenStore,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowWeapons.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    inspectedWeapon?.let { weapon ->
        WeaponInspectCompareDialog(
            weapon = weapon,
            armory = armory,
            inMissionPause = inMissionPause,
            onEquip = {
                onEquipWeapon(weapon)
                inspectedWeapon = null
            },
            onUpgrade = onUpgradeWeapon?.let { cb -> { cb(weapon) } },
            onOpenStore = {
                inspectedWeapon = null
                onOpenStore()
            },
            onDismiss = { inspectedWeapon = null }
        )
    }
}

@Composable
private fun EquippedWeaponHeroShowcase(
    weapon: WeaponType,
    armory: ArmoryState,
    inMissionPause: Boolean,
    onInspect: () -> Unit,
    onUpgrade: (() -> Unit)?
) {
    val accent = weaponAccent(weapon)
    val lvl = armory.weaponLevel(weapon)
    val upgradeCost = armory.weaponUpgradeCost(weapon)
    val canUpgrade = onUpgrade != null && upgradeCost != null && armory.credits >= upgradeCost && !inMissionPause
    val dmgVal = armory.effectiveDamage(weapon)
    val fireInterval = armory.effectiveFireInterval(weapon).coerceAtLeast(0.04f)
    val dps = ((dmgVal * weapon.pellets.coerceAtLeast(1)) / fireInterval).roundToInt()
    val critPct = (armory.effectiveCritChance(weapon) * 100f).roundToInt()

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(EqPalette.NavyPanel, EqPalette.NavyElevated, EqPalette.NavyPanel)
                )
            )
            .border(1.4.dp, EqPalette.ElectricBlueBright.copy(alpha = 0.78f), RoundedCornerShape(14.dp))
            .clickable(onClick = onInspect)
            .padding(11.dp)
            .testTag("weapons_hero_showcase")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .width(104.dp)
                    .height(64.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(EqPalette.ObsidianVoid)
                    .border(1.2.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(9.dp))
            ) {
                WeaponBlueprintIcon(
                    weapon = weapon,
                    accent = accent,
                    locked = false,
                    modifier = Modifier.fillMaxSize().padding(4.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.eq_weapons_equipped_hero),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = EqPalette.HoloCyan,
                        fontSize = 8.sp,
                        letterSpacing = 1.0.sp
                    )
                )
                Text(
                    text = weapon.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = EqPalette.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MiniBadge(weapon.roleLabel, accent)
                    MiniBadge("LV.$lvl/${ArmoryState.MAX_WEAPON_LEVEL}", EqPalette.GoldMythic)
                    LevelPips(current = lvl, max = ArmoryState.MAX_WEAPON_LEVEL, accent = accent)
                }
            }
            if (onUpgrade != null) {
                Button(
                    onClick = onUpgrade,
                    enabled = canUpgrade,
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EqPalette.GoldLegendary,
                        contentColor = EqPalette.ObsidianVoid,
                        disabledContainerColor = EqPalette.NavyPanel,
                        disabledContentColor = EqPalette.TextMuted
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("weapons_hero_upgrade_button")
                ) {
                    Text(
                        text = if (upgradeCost == null) stringResource(R.string.armory_maxed)
                        else "${stringResource(R.string.armory_upgrade)} $upgradeCost",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
            WeaponHeroStatChip("DPS", "$dps", EqPalette.GoldMythic, Modifier.weight(1f))
            WeaponHeroStatChip("DMG", "${dmgVal.roundToInt()}${if (weapon.pellets > 1) "×${weapon.pellets}" else ""}", EqPalette.ElectricBlueBright, Modifier.weight(1f))
            WeaponHeroStatChip("REL", "${"%.1f".format(armory.effectiveReloadTime(weapon))}s", TacticalEmerald, Modifier.weight(1f))
            WeaponHeroStatChip("RNG", "${armory.effectiveRangeMeters(weapon)}m", EqPalette.HoloCyan, Modifier.weight(1f))
            WeaponHeroStatChip("CRIT", "$critPct%", EqPalette.ArcanePurpleBright, Modifier.weight(1f))
        }
    }
}

@Composable
private fun WeaponHeroStatChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(EqPalette.ObsidianVoid.copy(alpha = 0.9f))
            .border(0.75.dp, color.copy(alpha = 0.38f), RoundedCornerShape(7.dp))
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = EqPalette.TextMuted, fontSize = 7.5.sp))
        Text(value, maxLines = 1, style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp))
    }
}

@Composable
private fun WeaponCollectionCard(
    weapon: WeaponType,
    armory: ArmoryState,
    unlocked: Boolean,
    inMissionPause: Boolean,
    onInspect: () -> Unit,
    onEquip: () -> Unit,
    onUpgrade: (() -> Unit)?,
    onOpenStore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val equipped = unlocked && armory.equippedWeapon == weapon
    val lvl = armory.weaponLevel(weapon)
    val accent = if (unlocked) weaponAccent(weapon) else EqPalette.TextMuted
    val upgradeCost = if (unlocked) armory.weaponUpgradeCost(weapon) else null
    val canEquip = unlocked && !equipped && !inMissionPause
    val canUpgrade = unlocked && onUpgrade != null && upgradeCost != null && armory.credits >= upgradeCost && !inMissionPause
    val dmgText = if (weapon.pellets > 1) {
        "${armory.effectiveDamage(weapon).roundToInt()}×${weapon.pellets}"
    } else {
        "${armory.effectiveDamage(weapon).roundToInt()}"
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (equipped) EqPalette.ElectricBlue.copy(alpha = 0.14f) else EqPalette.NavyPanel)
            .border(
                width = if (equipped) 1.5.dp else 1.dp,
                color = when {
                    equipped -> EqPalette.HoloCyan
                    unlocked -> EqPalette.BorderCyan.copy(alpha = 0.65f)
                    else -> EqPalette.BorderNavy
                },
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onInspect)
            .padding(9.dp)
            .testTag("equipment_weapon_${weapon.name.lowercase()}")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(76.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(EqPalette.ObsidianVoid)
                    .border(1.dp, accent.copy(alpha = if (unlocked) 0.65f else 0.25f), RoundedCornerShape(8.dp))
            ) {
                WeaponBlueprintIcon(
                    weapon = weapon,
                    accent = accent,
                    locked = !unlocked,
                    modifier = Modifier.fillMaxSize().padding(3.dp)
                )
                if (!unlocked) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = stringResource(R.string.campaign_locked),
                        tint = EqPalette.GoldLegendary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = weapon.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (unlocked) EqPalette.TextPrimary else EqPalette.TextMuted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    MiniBadge(weapon.roleLabel, accent)
                    if (unlocked) {
                        LevelPips(current = lvl, max = ArmoryState.MAX_WEAPON_LEVEL, accent = accent)
                    } else {
                        MiniBadge("${weapon.unlockCost} CR", EqPalette.GoldLegendary)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            WeaponHeroStatChip("DMG", dmgText, EqPalette.GoldMythic, Modifier.weight(1f))
            WeaponHeroStatChip("REL", "${"%.1f".format(armory.effectiveReloadTime(weapon))}s", TacticalEmerald, Modifier.weight(1f))
            WeaponHeroStatChip("RNG", "${armory.effectiveRangeMeters(weapon)}m", EqPalette.HoloCyan, Modifier.weight(1f))
            WeaponHeroStatChip("MAG", "${armory.effectiveMagSize(weapon)}", EqPalette.TextPrimary, Modifier.weight(0.9f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            if (unlocked) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                equipped -> TacticalEmerald.copy(alpha = 0.20f)
                                inMissionPause -> EqPalette.NavyElevated
                                else -> EqPalette.HoloCyan
                            }
                        )
                        .border(
                            1.dp,
                            when {
                                equipped -> TacticalEmerald
                                inMissionPause -> EqPalette.BorderNavy
                                else -> EqPalette.HoloCyan
                            },
                            RoundedCornerShape(8.dp)
                        )
                        .clickable(enabled = canEquip, onClick = onEquip)
                        .testTag("equipment_equip_${weapon.name.lowercase()}")
                ) {
                    Text(
                        text = when {
                            equipped -> stringResource(R.string.armory_equipped)
                            inMissionPause -> stringResource(R.string.eq_locked_badge)
                            else -> stringResource(R.string.armory_equip)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = when {
                                equipped -> TacticalEmerald
                                inMissionPause -> EqPalette.TextMuted
                                else -> EqPalette.ObsidianVoid
                            },
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp
                        )
                    )
                }

                if (onUpgrade != null) {
                    Button(
                        onClick = onUpgrade,
                        enabled = canUpgrade,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EqPalette.GoldLegendary,
                            contentColor = EqPalette.ObsidianVoid,
                            disabledContainerColor = EqPalette.NavyElevated,
                            disabledContentColor = EqPalette.TextMuted
                        ),
                        contentPadding = PaddingValues(horizontal = 9.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("equipment_upgrade_weapon_${weapon.name.lowercase()}")
                    ) {
                        Text(
                            text = if (upgradeCost == null) stringResource(R.string.armory_maxed) else "$upgradeCost CR",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onOpenStore,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Storefront, contentDescription = null, tint = EqPalette.GoldLegendary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "${stringResource(R.string.action_store)} • ${weapon.unlockCost} CR",
                        color = EqPalette.GoldMythic,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp
                    )
                }
            }
        }
    }
}

@Composable
fun WeaponInspectCompareDialog(
    weapon: WeaponType,
    armory: ArmoryState,
    inMissionPause: Boolean,
    onEquip: () -> Unit,
    onUpgrade: (() -> Unit)?,
    onOpenStore: () -> Unit,
    onDismiss: () -> Unit
) {
    val unlocked = armory.isWeaponUnlocked(weapon)
    val equipped = unlocked && armory.equippedWeapon == weapon
    val eq = armory.equippedWeapon
    val accent = weaponAccent(weapon)
    val lvl = armory.weaponLevel(weapon)
    val upgradeCost = if (unlocked) armory.weaponUpgradeCost(weapon) else null
    val canUpgrade = unlocked && onUpgrade != null && upgradeCost != null && armory.credits >= upgradeCost && !inMissionPause

    val targetDmg = armory.effectiveDamage(weapon) * weapon.pellets.coerceAtLeast(1)
    val eqDmg = armory.effectiveDamage(eq) * eq.pellets.coerceAtLeast(1)
    val targetDps = targetDmg / armory.effectiveFireInterval(weapon).coerceAtLeast(0.04f)
    val eqDps = eqDmg / armory.effectiveFireInterval(eq).coerceAtLeast(0.04f)
    val targetRel = armory.effectiveReloadTime(weapon)
    val eqRel = armory.effectiveReloadTime(eq)
    val targetRng = armory.effectiveRangeMeters(weapon)
    val eqRng = armory.effectiveRangeMeters(eq)
    val targetMag = armory.effectiveMagSize(weapon)
    val eqMag = armory.effectiveMagSize(eq)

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
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier
                    .widthIn(min = 300.dp, max = 470.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EqPalette.NavyPanel)
                    .border(1.4.dp, accent, RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(13.dp)
                    .testTag("weapon_inspect_dialog")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .width(86.dp)
                            .height(54.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(EqPalette.ObsidianVoid)
                            .border(1.dp, accent, RoundedCornerShape(8.dp))
                    ) {
                        WeaponBlueprintIcon(weapon = weapon, accent = accent, locked = !unlocked, modifier = Modifier.fillMaxSize().padding(3.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(weapon.displayName, style = MaterialTheme.typography.titleMedium.copy(color = EqPalette.TextPrimary, fontWeight = FontWeight.ExtraBold))
                        Text("${weapon.roleLabel} • ${weapon.caliber} • LV.$lvl", style = MaterialTheme.typography.labelSmall.copy(color = accent, fontSize = 9.5.sp))
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("weapon_inspect_close")) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.version_history_close), tint = EqPalette.TextMuted)
                    }
                }

                // Special perk
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(EqPalette.ObsidianVoid)
                        .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    MiniBadge(weapon.specialTitle, accent)
                    Text(weapon.specialDesc, style = MaterialTheme.typography.labelSmall.copy(color = EqPalette.TextPrimary, fontSize = 9.5.sp))
                }

                if (!equipped) {
                    Text(
                        text = "${stringResource(R.string.eq_weapons_compare_title)} VS ${eq.displayName}",
                        style = MaterialTheme.typography.labelSmall.copy(color = EqPalette.HoloCyan, fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
                    )
                }

                WeaponDeltaRow("DPS", "${targetDps.roundToInt()}", if (equipped) 0f else targetDps - eqDps)
                WeaponDeltaRow("DAMAGE", "${targetDmg.roundToInt()}", if (equipped) 0f else targetDmg - eqDmg)
                WeaponDeltaRow("RELOAD", "${"%.2f".format(targetRel)}s", if (equipped) 0f else eqRel - targetRel, suffix = "s faster")
                WeaponDeltaRow("RANGE", "${targetRng}m", if (equipped) 0f else (targetRng - eqRng).toFloat(), suffix = "m")
                WeaponDeltaRow("MAGAZINE", "$targetMag", if (equipped) 0f else (targetMag - eqMag).toFloat())

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (unlocked) {
                        Button(
                            onClick = onEquip,
                            enabled = !equipped && !inMissionPause,
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EqPalette.HoloCyan, contentColor = EqPalette.ObsidianVoid),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (equipped) stringResource(R.string.armory_equipped) else stringResource(R.string.armory_equip),
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        if (onUpgrade != null) {
                            Button(
                                onClick = onUpgrade,
                                enabled = canUpgrade,
                                shape = RoundedCornerShape(9.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EqPalette.GoldLegendary, contentColor = EqPalette.ObsidianVoid),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = if (upgradeCost == null) stringResource(R.string.armory_maxed) else "${stringResource(R.string.armory_upgrade)} $upgradeCost",
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = onOpenStore,
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EqPalette.GoldLegendary, contentColor = EqPalette.ObsidianVoid),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("${stringResource(R.string.action_go_to_store)} • ${weapon.unlockCost} CR", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeaponDeltaRow(label: String, value: String, positiveBetterDelta: Float, suffix: String = "") {
    val deltaColor = when {
        positiveBetterDelta > 0.05f -> TacticalEmerald
        positiveBetterDelta < -0.05f -> TacticalCrimson
        else -> EqPalette.TextMuted
    }
    val deltaText = when {
        positiveBetterDelta > 0.05f -> "+${"%.1f".format(positiveBetterDelta).removeSuffix(".0")}$suffix"
        positiveBetterDelta < -0.05f -> "${"%.1f".format(positiveBetterDelta).removeSuffix(".0")}$suffix"
        else -> "—"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(EqPalette.ObsidianVoid)
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = EqPalette.TextMuted, fontSize = 9.5.sp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(value, style = MaterialTheme.typography.labelLarge.copy(color = EqPalette.TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp))
            if (deltaText != "—") {
                Text(deltaText, style = MaterialTheme.typography.labelSmall.copy(color = deltaColor, fontWeight = FontWeight.Bold, fontSize = 9.5.sp))
            }
        }
    }
}
