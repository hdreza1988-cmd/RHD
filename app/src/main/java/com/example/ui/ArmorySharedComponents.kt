package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.R
import com.example.game.ArmoryCategory
import com.example.game.ArmoryState
import com.example.game.GearSlot
import com.example.game.WeaponType
import com.example.ui.theme.*
import kotlin.math.roundToInt

fun weaponAccent(weapon: WeaponType): Color = when (weapon) {
    WeaponType.BARRETT_M82, WeaponType.P90 -> TacticalCyan
    WeaponType.SPAS_12, WeaponType.RPG7 -> Color(0xFFF97316)
    WeaponType.MINIGUN -> TacticalCrimson
    else -> TacticalAmberBright
}

@Composable
fun WorkbenchBackdrop(gridAccent: Color) {
    Image(
        painter = painterResource(id = R.drawable.img_rhd_hero_1797702205540),
        contentDescription = stringResource(R.string.hero_art_desc),
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxSize()
            .alpha(0.18f)
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xF00E1317),
                        Color(0xE8131A20),
                        Color(0xF20D1115)
                    )
                )
            )
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (size.width <= 1f || size.height <= 1f) return@Canvas
        val step = 52f
        val line = gridAccent.copy(alpha = 0.045f)
        var x = 0f
        while (x < size.width) {
            drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }
    }
}

@Composable
fun HubHeaderBar(
    title: String,
    subtitle: String,
    subtitleColor: Color,
    credits: Int,
    gems: Int = 0,
    inMissionPause: Boolean,
    switchButtonLabel: String,
    switchButtonIcon: ImageVector,
    switchButtonAccent: Color,
    switchButtonTag: String,
    backButtonTag: String,
    onSwitchSection: () -> Unit,
    onBack: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(TacticalSurface.copy(alpha = 0.92f))
                    .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
                    .testTag(backButtonTag)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = TacticalBone
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TacticalBone,
                        letterSpacing = 2.sp,
                        fontSize = 17.sp
                    )
                )
                Text(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = subtitleColor,
                        letterSpacing = 1.1.sp,
                        fontSize = 9.sp
                    )
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(switchButtonAccent.copy(alpha = 0.16f))
                    .border(1.5.dp, switchButtonAccent.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onSwitchSection)
                    .padding(horizontal = 10.dp)
                    .testTag(switchButtonTag)
            ) {
                Icon(
                    imageVector = switchButtonIcon,
                    contentDescription = null,
                    tint = switchButtonAccent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = switchButtonLabel,
                    maxLines = 1,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = switchButtonAccent,
                        fontSize = 10.sp,
                        letterSpacing = 0.9.sp
                    )
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xCC0D1217))
                    .border(1.dp, TacticalAmber.copy(alpha = 0.72f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 9.dp)
                    .testTag("hub_credits_badge")
            ) {
                Icon(
                    imageVector = Icons.Filled.MonetizationOn,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "$credits ${stringResource(R.string.armory_credits)}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TacticalAmberBright,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xCC0D1217))
                    .border(1.dp, TacticalCyan.copy(alpha = 0.68f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 9.dp)
                    .testTag("hub_gems_badge")
            ) {
                Icon(
                    imageVector = Icons.Filled.Diamond,
                    contentDescription = stringResource(R.string.currency_gems),
                    tint = TacticalCyan,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$gems",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TacticalCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                )
            }

            if (inMissionPause) {
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TacticalAmber,
                        contentColor = TacticalBg
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hub_resume_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun CategoryFilterRow(
    selectedCategory: ArmoryCategory,
    onSelect: (ArmoryCategory) -> Unit,
    tagPrefix: String,
    rightBadgeText: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
        ) {
            ArmoryCategory.entries.forEach { cat ->
                val selected = cat == selectedCategory
                val accent = when (cat) {
                    ArmoryCategory.ALL -> TacticalBone
                    ArmoryCategory.WEAPONS -> TacticalAmberBright
                    ArmoryCategory.GEAR -> Color(0xFFC084FC)
                    ArmoryCategory.ARMOR -> TacticalCyan
                    ArmoryCategory.HEALTH_BOOSTS -> TacticalEmerald
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) accent.copy(alpha = 0.2f) else TacticalSurface.copy(alpha = 0.85f))
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else TacticalBorder,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelect(cat) }
                        .padding(horizontal = 9.dp)
                        .testTag("${tagPrefix}_tab_${cat.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = when (cat) {
                            ArmoryCategory.ALL -> Icons.Filled.GridView
                            ArmoryCategory.WEAPONS -> Icons.Filled.GpsFixed
                            ArmoryCategory.GEAR -> Icons.Filled.Diamond
                            ArmoryCategory.ARMOR -> Icons.Filled.Shield
                            ArmoryCategory.HEALTH_BOOSTS -> Icons.Filled.MedicalServices
                        },
                        contentDescription = null,
                        tint = if (selected) accent else TacticalMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = cat.label,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (selected) TacticalBone else TacticalMuted,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp
                        )
                    )
                }
            }
        }

        if (rightBadgeText != null) {
            Text(
                text = rightBadgeText,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalEmerald,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
            )
        }
    }
}

@Composable
fun InventorySectionLabel(title: String, countText: String, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .width(16.dp)
                .height(3.dp)
                .background(accent)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                color = accent,
                letterSpacing = 1.4.sp,
                fontSize = 11.sp
            )
        )
        Text(
            text = countText,
            style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 10.sp)
        )
    }
}

@Composable
fun LoadoutTelemetryPanel(
    armory: ArmoryState,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val snapshot = armory.combatStatsSnapshot()
    val eq = snapshot.equippedWeapon
    val eqDmg = snapshot.effectiveWeaponDamage
    val eqReload = snapshot.effectiveReloadTime
    val eqRangeMeters = snapshot.effectiveRangeMeters
    val eqMag = snapshot.effectiveMagSize
    val eqRps = (1f / snapshot.effectiveFireInterval).coerceAtLeast(0.1f)
    val eqCritPct = (snapshot.effectiveCritChance * 100f).roundToInt()
    val movePct = ((snapshot.moveSpeedMultiplier - 1f) * 100f).roundToInt()
    val activeSets = armory.equipmentSetStatuses().filter { it.activeTierCount > 0 }

    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 12.dp else 14.dp))
            .background(Color(0xDE11171D))
            .border(1.dp, TacticalAmber.copy(alpha = 0.35f), RoundedCornerShape(if (compact) 12.dp else 14.dp))
            .verticalScroll(rememberScrollState())
            .padding(if (compact) 9.dp else 11.dp)
            .testTag("loadout_telemetry_panel")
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
                    imageVector = Icons.Filled.Assessment,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(if (compact) 13.dp else 14.dp)
                )
                Text(
                    text = if (compact) "LOADOUT" else stringResource(R.string.armory_loadout),
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalAmberBright,
                        letterSpacing = 1.4.sp,
                        fontSize = if (compact) 10.sp else 10.5.sp
                    )
                )
            }
            Text(
                text = "LV.${snapshot.playerLevel}",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalEmerald,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(TacticalAmber.copy(alpha = 0.14f))
                .border(1.dp, TacticalAmberBright.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .testTag("loadout_combat_power_badge")
        ) {
            Text(
                text = stringResource(R.string.label_combat_power),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalMuted,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.9.sp
                )
            )
            Text(
                text = "${snapshot.combatPower}",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TacticalAmberBright,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.5.sp
                )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(TacticalBg)
                .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
        ) {
            WeaponBlueprintIcon(
                weapon = eq,
                accent = weaponAccent(eq),
                locked = false,
                modifier = Modifier.fillMaxSize().padding(4.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "${eq.displayName}  LV.${armory.weaponLevel(eq)}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.copy(color = TacticalBone, fontSize = 11.5.sp),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = eq.caliber,
                style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 8.5.sp)
            )
        }

        TelemetryBar(
            label = "DAMAGE",
            value = "${eqDmg.roundToInt()}${if (eq.pellets > 1) "×${eq.pellets}" else ""}",
            ratio = (eqDmg * eq.pellets / 280f).coerceIn(0.08f, 1f),
            color = TacticalAmberBright
        )
        TelemetryBar(
            label = "FIRE RATE / CRIT",
            value = "${"%.1f".format(eqRps)}/s • $eqCritPct%",
            ratio = (eqRps / 18f).coerceIn(0.08f, 1f),
            color = Color(0xFFC084FC)
        )
        TelemetryBar(
            label = "RELOAD SPEED",
            value = "${"%.2f".format(eqReload)}s",
            ratio = (1f - (eqReload - 0.7f) / 4.2f).coerceIn(0.12f, 1f),
            color = TacticalEmerald
        )
        TelemetryBar(
            label = "FIRING RANGE",
            value = "${eqRangeMeters} m",
            ratio = (eqRangeMeters / 1900f).coerceIn(0.06f, 1f),
            color = TacticalCyan
        )
        TelemetryBar(
            label = "MAG CAPACITY",
            value = if (eqMag == 1) "1 rd" else "$eqMag rds",
            ratio = (eqMag / 220f).coerceIn(0.05f, 1f),
            color = TacticalBone
        )

        HorizontalDivider(color = TacticalBorder.copy(alpha = 0.7f), thickness = 1.dp)

        TelemetryBar("MAX HP", "${snapshot.maxHp.roundToInt()}", (snapshot.maxHp / 420f).coerceIn(0.1f, 1f), TacticalEmerald)
        TelemetryBar("MAX ARMOR", "${snapshot.maxShield.roundToInt()}", (snapshot.maxShield / 320f).coerceIn(0.1f, 1f), TacticalCyan)
        TelemetryBar(
            label = "MITIGATION / SPD",
            value = "${(snapshot.damageMitigation * 100f).roundToInt()}% • +$movePct%",
            ratio = (snapshot.damageMitigation / 0.68f).coerceIn(0.03f, 1f),
            color = TacticalAmber
        )

        // Compact 5-slot Equipped Gear Set strip
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            for (slot in GearSlot.entries) {
                val eqItem = armory.equippedItemForSlot(slot)
                val eqRarity = eqItem?.rarity ?: armory.equippedGearRarity(slot)
                val accent = eqRarity?.let { gearRarityAccent(it) } ?: TacticalMuted
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (eqRarity != null) accent.copy(alpha = 0.14f) else TacticalBg)
                        .border(0.75.dp, if (eqRarity != null) accent else TacticalBorder, RoundedCornerShape(5.dp))
                        .padding(vertical = 3.dp)
                ) {
                    Text(slot.shortCode, style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 7.sp))
                    Text(
                        text = eqItem?.let { "L${it.safeLevel}" } ?: eqRarity?.let { "T${it.tier}" } ?: "--",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (eqRarity != null) accent else TacticalMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp
                        )
                    )
                }
            }
        }

        if (activeSets.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                activeSets.forEach { setStatus ->
                    val sColor = Color(setStatus.setId.accentHex)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(5.dp))
                            .background(sColor.copy(alpha = 0.14f))
                            .border(0.75.dp, sColor.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = setStatus.setId.displayName.uppercase(),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = sColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp
                            )
                        )
                        Text(
                            text = "${setStatus.equippedCount}/5 PC",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalBone,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp
                            )
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            MiniStockChip("MED", armory.reserveMedPacks, TacticalEmerald, Modifier.weight(1f))
            MiniStockChip("NANO", armory.nanoArmorBoosts, TacticalCyan, Modifier.weight(1f))
            MiniStockChip("CHG", armory.overchargeCells, TacticalAmberBright, Modifier.weight(1f))
        }
    }
}

@Composable
fun WeaponSpecRow(
    weapon: WeaponType,
    armory: ArmoryState,
    modifier: Modifier = Modifier
) {
    val dmg = armory.effectiveDamage(weapon).roundToInt()
    val dmgText = if (weapon.pellets > 1) "$dmg×${weapon.pellets}" else "$dmg"
    val reloadText = "${"%.2f".format(armory.effectiveReloadTime(weapon))}s"
    val rangeText = "${armory.effectiveRangeMeters(weapon)}m"
    val mag = armory.effectiveMagSize(weapon)
    val magText = if (mag == 1) "1 rd" else "$mag rds"

    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        WeaponStatPill("DMG", dmgText, TacticalAmberBright, Modifier.weight(1f))
        WeaponStatPill("RELOAD", reloadText, TacticalEmerald, Modifier.weight(1.05f))
        WeaponStatPill("RANGE", rangeText, TacticalCyan, Modifier.weight(1f))
        WeaponStatPill("MAG", magText, TacticalBone, Modifier.weight(1f))
    }
}

@Composable
private fun WeaponStatPill(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(TacticalBg.copy(alpha = 0.85f))
            .border(0.75.dp, TacticalBorder.copy(alpha = 0.85f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalMuted,
                fontSize = 7.5.sp
            )
        )
        Text(
            text = value,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = valueColor,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp
            )
        )
    }
}

@Composable
private fun TelemetryBar(label: String, value: String, ratio: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 9.sp))
            Text(value, style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold, fontSize = 10.sp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(TacticalBg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                    .background(color)
            )
        }
    }
}

@Composable
private fun MiniStockChip(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(TacticalBg)
            .border(1.dp, if (count > 0) color.copy(alpha = 0.6f) else TacticalBorder, RoundedCornerShape(6.dp))
            .padding(vertical = 4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 8.sp))
        Text("×$count", style = MaterialTheme.typography.labelSmall.copy(color = if (count > 0) color else TacticalMuted, fontWeight = FontWeight.Bold, fontSize = 10.sp))
    }
}

@Composable
fun LevelPips(current: Int, max: Int, accent: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..max) {
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (i <= current) accent else TacticalBg)
                    .border(0.75.dp, if (i <= current) accent else TacticalBorder, RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
fun PurchaseActionButton(
    label: String,
    cost: Int?,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .widthIn(min = 84.dp)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    cost == null -> TacticalBg.copy(alpha = 0.7f)
                    enabled -> accent
                    else -> TacticalBg.copy(alpha = 0.65f)
                }
            )
            .border(
                width = 1.dp,
                color = when {
                    cost == null -> TacticalBorder
                    enabled -> accent
                    else -> TacticalBorder
                },
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(enabled = enabled && cost != null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (enabled && cost != null) TacticalBg else TacticalMuted,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
        )
        if (cost != null) {
            Text(
                text = "$cost CR",
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (enabled) TacticalBg.copy(alpha = 0.85f) else TacticalCrimson,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
            )
        }
    }
}
