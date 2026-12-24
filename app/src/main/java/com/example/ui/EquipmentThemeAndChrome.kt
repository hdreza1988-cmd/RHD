package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ArmoryState
import com.example.game.GearRarity
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalMuted

/**
 * Diablo IV-inspired dark sci-fi Equipment palette & chrome tokens.
 * Scoped strictly to the Equipment hub so Store / Campaign screens retain their existing styling.
 */
object EqPalette {
    val ObsidianVoid = Color(0xFF04070E)
    val DeepNavy = Color(0xFF080E1C)
    val NavyPanel = Color(0xFF0C1426)
    val NavyElevated = Color(0xFF111C34)
    val HoloCyan = Color(0xFF38BDF8)
    val ElectricBlue = Color(0xFF3B82F6)
    val ElectricBlueBright = Color(0xFF60A5FA)
    val ArcanePurple = Color(0xFFA855F7)
    val ArcanePurpleBright = Color(0xFFC084FC)
    val GoldLegendary = Color(0xFFF59E0B)
    val GoldMythic = Color(0xFFFFD166)
    val BorderNavy = Color(0xFF1E2D4A)
    val BorderCyan = Color(0xFF285B84)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextMuted = Color(0xFF8BA0BE)
}

enum class EquipmentHubTab(
    val labelRes: Int,
    val icon: ImageVector,
    val accent: Color
) {
    GEAR(R.string.eq_tab_gear, Icons.Filled.Shield, EqPalette.HoloCyan),
    WEAPONS(R.string.eq_tab_weapons, Icons.Filled.GpsFixed, EqPalette.ElectricBlueBright),
    VAULT(R.string.eq_tab_vault, Icons.Filled.Inventory2, EqPalette.ArcanePurpleBright),
    SETS(R.string.eq_tab_sets, Icons.Filled.AutoAwesomeMosaic, TacticalEmerald),
    FORGE(R.string.eq_tab_forge, Icons.Filled.AutoAwesome, EqPalette.GoldLegendary)
}

fun eqRarityFrameBrush(rarity: GearRarity): Brush = when (rarity) {
    GearRarity.LEGENDARY -> Brush.linearGradient(
        listOf(EqPalette.GoldLegendary, Color(0xFFB45309), EqPalette.GoldLegendary)
    )
    GearRarity.MYTHIC -> Brush.linearGradient(
        listOf(EqPalette.GoldMythic, Color(0xFFF59E0B), Color(0xFFFB7185), EqPalette.GoldMythic)
    )
    GearRarity.EPIC -> Brush.linearGradient(
        listOf(EqPalette.ArcanePurpleBright, Color(0xFF7E22CE), EqPalette.ArcanePurpleBright)
    )
    GearRarity.RARE -> Brush.linearGradient(
        listOf(EqPalette.HoloCyan, EqPalette.ElectricBlue, EqPalette.HoloCyan)
    )
    else -> {
        val c = gearRarityAccent(rarity)
        Brush.linearGradient(listOf(c.copy(alpha = 0.8f), c.copy(alpha = 0.45f)))
    }
}

@Composable
fun EquipmentDarkSciFiBackdrop(
    accent: Color = EqPalette.HoloCyan,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        EqPalette.ObsidianVoid,
                        EqPalette.DeepNavy,
                        Color(0xFF060A14)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            // Atmospheric central cyan/blue radial aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.14f),
                        EqPalette.ElectricBlue.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.46f),
                    radius = maxOf(size.width, size.height) * 0.58f
                ),
                center = Offset(size.width * 0.5f, size.height * 0.46f),
                radius = maxOf(size.width, size.height) * 0.58f
            )
            // Subtle controlled purple highlight in upper-right vignette
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        EqPalette.ArcanePurple.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.86f, size.height * 0.14f),
                    radius = maxOf(size.width, size.height) * 0.42f
                ),
                center = Offset(size.width * 0.86f, size.height * 0.14f),
                radius = maxOf(size.width, size.height) * 0.42f
            )
            // Precision dark-navy holographic grid
            val step = 56f
            val gridLine = EqPalette.HoloCyan.copy(alpha = 0.035f)
            var x = 0f
            while (x < size.width) {
                drawLine(gridLine, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridLine, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }
    }
}

@Composable
fun EquipmentHeaderBar(
    credits: Int,
    gems: Int,
    inMissionPause: Boolean,
    onOpenStore: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(EqPalette.NavyPanel)
                    .border(1.dp, EqPalette.BorderCyan.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .testTag("equipment_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = EqPalette.TextPrimary
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.title_equipment),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = EqPalette.TextPrimary,
                        letterSpacing = 2.2.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.5.sp
                    )
                )
                Text(
                    text = stringResource(R.string.equipment_subtitle),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = EqPalette.HoloCyan,
                        letterSpacing = 1.0.sp,
                        fontSize = 8.5.sp
                    )
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(EqPalette.GoldLegendary.copy(alpha = 0.14f))
                    .border(1.2.dp, EqPalette.GoldLegendary.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenStore)
                    .padding(horizontal = 10.dp)
                    .testTag("equipment_to_store_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Storefront,
                    contentDescription = null,
                    tint = EqPalette.GoldMythic,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(R.string.action_store),
                    maxLines = 1,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = EqPalette.GoldMythic,
                        fontSize = 10.sp,
                        letterSpacing = 0.9.sp
                    )
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(EqPalette.NavyPanel)
                    .border(1.dp, EqPalette.GoldLegendary.copy(alpha = 0.6f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 8.dp)
                    .testTag("hub_credits_badge")
            ) {
                Icon(
                    imageVector = Icons.Filled.MonetizationOn,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$credits",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TacticalAmberBright,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(EqPalette.NavyPanel)
                    .border(1.dp, EqPalette.HoloCyan.copy(alpha = 0.6f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 8.dp)
                    .testTag("hub_gems_badge")
            ) {
                Icon(
                    imageVector = Icons.Filled.Diamond,
                    contentDescription = stringResource(R.string.currency_gems),
                    tint = EqPalette.HoloCyan,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "$gems",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = EqPalette.HoloCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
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
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun EquipmentTabBar(
    selectedTab: EquipmentHubTab,
    equippedCount: Int,
    activeSetTiers: Int,
    readyCombineCount: Int,
    weaponCount: Int,
    vaultTotalCount: Int = 0,
    onSelect: (EquipmentHubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("equipment_tab_bar")
    ) {
        EquipmentHubTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val badgeText = when (tab) {
                EquipmentHubTab.GEAR -> "$equippedCount/5"
                EquipmentHubTab.WEAPONS -> "$weaponCount"
                EquipmentHubTab.VAULT -> if (vaultTotalCount > 0) "$vaultTotalCount" else null
                EquipmentHubTab.SETS -> if (activeSetTiers > 0) "$activeSetTiers" else null
                EquipmentHubTab.FORGE -> if (readyCombineCount > 0) "$readyCombineCount" else null
            }
            val badgeColor = when (tab) {
                EquipmentHubTab.FORGE -> EqPalette.GoldLegendary
                EquipmentHubTab.SETS -> TacticalEmerald
                else -> tab.accent
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) {
                            Brush.horizontalGradient(
                                listOf(
                                    tab.accent.copy(alpha = 0.24f),
                                    EqPalette.ElectricBlue.copy(alpha = 0.14f)
                                )
                            )
                        } else {
                            Brush.horizontalGradient(
                                listOf(EqPalette.NavyPanel, EqPalette.NavyPanel)
                            )
                        }
                    )
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) tab.accent else EqPalette.BorderNavy,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelect(tab) }
                    .padding(horizontal = 11.dp)
                    .testTag("equipment_tab_${tab.name.lowercase()}")
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = null,
                    tint = if (selected) tab.accent else EqPalette.TextMuted,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(tab.labelRes),
                    maxLines = 1,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (selected) EqPalette.TextPrimary else EqPalette.TextMuted,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.9.sp
                    )
                )
                if (badgeText != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor.copy(alpha = if (tab == EquipmentHubTab.FORGE) 0.92f else 0.18f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (tab == EquipmentHubTab.FORGE) EqPalette.ObsidianVoid else badgeColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 8.5.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EquipmentPlayerOverviewStrip(
    armory: ArmoryState,
    showStatsButton: Boolean,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progression = armory.progressionState
    val combatPower = armory.combatPower()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(EqPalette.NavyPanel.copy(alpha = 0.92f))
            .border(1.dp, EqPalette.BorderNavy, RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .testTag("equipment_progression_strip")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(EqPalette.ElectricBlue.copy(alpha = 0.16f))
                .border(1.dp, EqPalette.HoloCyan.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.MilitaryTech,
                contentDescription = stringResource(R.string.label_player_level),
                tint = EqPalette.HoloCyan,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "LV.${progression.level}",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = EqPalette.HoloCyan,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp
                )
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (progression.isMaxLevel) "MAX LEVEL" else "${progression.currentXp}/${progression.xpForNextLevel} XP",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = EqPalette.TextMuted,
                        fontSize = 8.5.sp
                    )
                )
                Text(
                    text = "${progression.progressPercent}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = EqPalette.HoloCyan,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(EqPalette.ObsidianVoid)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progression.progressFraction.coerceIn(0f, 1f))
                        .background(
                            Brush.horizontalGradient(
                                listOf(EqPalette.ElectricBlue, EqPalette.HoloCyan)
                            )
                        )
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(EqPalette.GoldLegendary.copy(alpha = 0.16f))
                .border(1.dp, EqPalette.GoldLegendary.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .testTag("equipment_power_badge")
        ) {
            Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = stringResource(R.string.label_combat_power),
                tint = EqPalette.GoldMythic,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "$combatPower",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = EqPalette.GoldMythic,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp
                )
            )
        }

        if (showStatsButton) {
            IconButton(
                onClick = onOpenStats,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(EqPalette.NavyElevated)
                    .border(1.dp, EqPalette.HoloCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .testTag("equipment_stats_toggle_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Assessment,
                    contentDescription = stringResource(R.string.eq_stats_toggle),
                    tint = EqPalette.HoloCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
