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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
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

fun gearSetAccent(setId: GearSetId): Color = Color(setId.accentHex)

@Composable
fun EquipmentSetsMatrixSection(
    armory: ArmoryState,
    modifier: Modifier = Modifier
) {
    val statuses = remember(armory.gearItems, armory.equippedGearIds, armory.gearInventory, armory.equippedGear) {
        armory.equipmentSetStatuses()
    }
    var expandedSets by remember { mutableStateOf<Set<GearSetId>>(emptySet()) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("equipment_sets_section")
    ) {
        val columns = if (maxWidth >= 480.dp) 2 else 1
        val rows = statuses.chunked(columns)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            rows.forEach { rowStatuses ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowStatuses.forEach { status ->
                        val expanded = status.setId in expandedSets
                        EquipmentSetCompactCard(
                            status = status,
                            expanded = expanded,
                            onToggleExpand = {
                                expandedSets = if (expanded) expandedSets - status.setId
                                else expandedSets + status.setId
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowStatuses.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun EquipmentSetCompactCard(
    status: EquipmentSetStatus,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = gearSetAccent(status.setId)
    val highestActiveTier = status.tiers.lastOrNull { status.equippedCount >= it.requiredPieces }
    val nextTier = status.tiers.firstOrNull { status.equippedCount < it.requiredPieces }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (status.activeTierCount > 0) accent.copy(alpha = 0.11f)
                else EqPalette.NavyPanel
            )
            .border(
                width = if (status.isComplete) 1.7.dp else if (status.activeTierCount > 0) 1.3.dp else 1.dp,
                color = if (status.activeTierCount > 0) accent else EqPalette.BorderNavy,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(10.dp)
            .testTag("set_card_${status.setId.name.lowercase()}")
    ) {
        // Header row with expand/collapse icon button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = status.setId.displayName.uppercase(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = accent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            letterSpacing = 0.9.sp
                        )
                    )
                    MiniBadge(status.setId.roleLabel, accent)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${status.equippedCount}/5 EQP",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (status.equippedCount >= 2) accent else EqPalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    )
                    Text(
                        text = "${status.ownedCount}/5 IN VAULT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = EqPalette.TextMuted,
                            fontSize = 9.sp
                        )
                    )
                }
            }

            IconButton(
                onClick = onToggleExpand,
                modifier = Modifier.testTag("set_expand_${status.setId.name.lowercase()}")
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = stringResource(R.string.eq_set_expand),
                    tint = EqPalette.TextPrimary
                )
            }
        }

        // Visual 5-slot icon matrix
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GearSlot.entries.forEach { slot ->
                val isEquipped = slot in status.equippedSlots
                val isOwned = slot in status.ownedSlots
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            when {
                                isEquipped -> accent.copy(alpha = 0.24f)
                                isOwned -> EqPalette.ObsidianVoid
                                else -> EqPalette.ObsidianVoid.copy(alpha = 0.45f)
                            }
                        )
                        .border(
                            width = if (isEquipped) 1.4.dp else 0.85.dp,
                            color = when {
                                isEquipped -> accent
                                isOwned -> accent.copy(alpha = 0.48f)
                                else -> EqPalette.BorderNavy.copy(alpha = 0.65f)
                            },
                            shape = RoundedCornerShape(7.dp)
                        )
                ) {
                    GearBlueprintIcon(
                        slot = slot,
                        accent = when {
                            isEquipped -> accent
                            isOwned -> EqPalette.TextPrimary.copy(alpha = 0.8f)
                            else -> EqPalette.TextMuted.copy(alpha = 0.32f)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(5.dp)
                    )
                    if (isEquipped) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    } else if (isOwned) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(TacticalEmerald.copy(alpha = 0.85f))
                        )
                    }
                }
            }
        }

        // Concise bonus summary when collapsed
        if (!expanded) {
            if (highestActiveTier != null) {
                SetTierRow(tier = highestActiveTier, active = true, accent = accent)
            }
            if (nextTier != null) {
                SetTierRow(tier = nextTier, active = false, accent = accent)
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                status.tiers.forEach { tier ->
                    SetTierRow(
                        tier = tier,
                        active = status.equippedCount >= tier.requiredPieces,
                        accent = accent
                    )
                }
            }
        }
    }
}

@Composable
private fun SetTierRow(tier: SetBonusTier, active: Boolean, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) accent.copy(alpha = 0.22f) else EqPalette.ObsidianVoid.copy(alpha = 0.7f))
            .border(
                width = if (active) 1.2.dp else 0.75.dp,
                color = if (active) accent else EqPalette.BorderNavy.copy(alpha = 0.55f),
                shape = RoundedCornerShape(7.dp)
            )
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(if (active) accent else EqPalette.NavyPanel)
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = "${tier.requiredPieces}PC",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (active) EqPalette.ObsidianVoid else EqPalette.TextMuted,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.5.sp
                )
            )
        }
        Text(
            text = tier.summary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (active) EqPalette.TextPrimary else EqPalette.TextMuted.copy(alpha = 0.75f),
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                fontSize = 8.5.sp
            ),
            modifier = Modifier.weight(1f)
        )
        if (active) {
            MiniBadge(stringResource(R.string.label_active), TacticalEmerald)
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = stringResource(R.string.label_active),
                tint = TacticalEmerald,
                modifier = Modifier.size(13.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = EqPalette.TextMuted.copy(alpha = 0.6f),
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
fun ChapterMilestoneBanner(
    rewards: List<ChapterMilestoneReward>,
    isAccount: Boolean,
    canClaimInSandbox: Boolean = false,
    onClaim: (Int) -> Unit,
    onSignIn: () -> Unit = {}
) {
    if (rewards.isEmpty()) return
    val canClaim = isAccount || canClaimInSandbox
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(TacticalEmerald.copy(alpha = 0.11f))
            .border(1.2.dp, TacticalEmerald.copy(alpha = 0.75f), RoundedCornerShape(11.dp))
            .padding(8.dp)
            .testTag("chapter_milestones_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = TacticalAmberBright, modifier = Modifier.size(15.dp))
            Text(
                text = stringResource(R.string.chapter_milestone_title),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalEmerald,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp,
                    fontSize = 10.sp
                )
            )
        }
        rewards.forEach { rw ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalBg.copy(alpha = 0.85f))
                    .border(1.dp, TacticalEmerald.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "CH ${rw.chapterIndex + 1}",
                    style = MaterialTheme.typography.labelLarge.copy(color = TacticalBone, fontSize = 11.sp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    RewardChip(Icons.Filled.Diamond, "+${rw.gems}", TacticalCyan)
                    RewardChip(Icons.Filled.MonetizationOn, "+${rw.credits}", TacticalAmberBright)
                    RewardChip(Icons.Filled.MilitaryTech, "+${rw.xp}", TacticalEmerald)
                }
                Button(
                    onClick = { if (canClaim) onClaim(rw.chapterIndex) else onSignIn() },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (canClaim) TacticalEmerald else TacticalAmber,
                        contentColor = TacticalBg
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("claim_chapter_milestone_${rw.chapterIndex + 1}")
                ) {
                    Text(
                        text = if (canClaim) stringResource(R.string.action_claim) else stringResource(R.string.action_sign_in),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RewardChip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(11.dp))
        Text(text, style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold, fontSize = 9.sp))
    }
}

@Composable
fun GearUpgradeDialog(
    item: GearItemInstance,
    armory: ArmoryState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val quote = remember(item, armory.playerLevel, armory.credits, armory.gems) {
        ProgressionSystem.quoteGearUpgrade(item, armory.playerLevel, armory.credits, armory.gems)
    }
    val accent = gearRarityAccent(item.rarity)
    val setAccent = gearSetAccent(item.setId)
    val currentStats = GearCatalog.describeAttributes(item.slot, item.rarity, item.safeLevel)
    val nextStats = GearCatalog.describeAttributes(item.slot, item.rarity, quote.nextLevel)
    val curPower = CombatPowerCalculator.itemPowerScore(item)
    val nextPower = CombatPowerCalculator.itemPowerScore(item.copy(level = quote.nextLevel))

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
                    .border(1.4.dp, accent, RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(13.dp)
                    .testTag("gear_upgrade_dialog")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(TacticalBg)
                            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    ) {
                        GearBlueprintIcon(
                            slot = item.slot,
                            accent = accent,
                            modifier = Modifier.fillMaxSize().padding(4.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = EquipmentSetCatalog.setPieceTitle(item.setId, item.slot),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TacticalBone,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp
                            )
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            MiniBadge(item.rarity.shortCode, accent)
                            MiniBadge(item.setId.shortTag, setAccent)
                            MiniBadge("CAP ${quote.allowedLevelForPlayer}/${quote.maxLevelForRarity}", TacticalMuted)
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("gear_upgrade_close")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.version_history_close), tint = TacticalMuted)
                    }
                }

                // Level & Power Transition Bar
                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(TacticalBg)
                        .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("LV.${quote.currentLevel}", style = MaterialTheme.typography.titleMedium.copy(color = TacticalBone, fontWeight = FontWeight.Bold, fontSize = 13.sp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = TacticalAmberBright, modifier = Modifier.size(15.dp))
                            Text("LV.${quote.nextLevel}", style = MaterialTheme.typography.titleMedium.copy(color = TacticalEmerald, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp))
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = TacticalAmberBright, modifier = Modifier.size(14.dp))
                            Text(
                                text = "$curPower → $nextPower",
                                style = MaterialTheme.typography.labelLarge.copy(color = TacticalAmberBright, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(TacticalSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((quote.nextLevel.toFloat() / quote.maxLevelForRarity).coerceIn(0f, 1f))
                                .background(TacticalEmerald.copy(alpha = 0.45f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((quote.currentLevel.toFloat() / quote.maxLevelForRarity).coerceIn(0f, 1f))
                                .background(accent)
                        )
                    }
                }

                // Current vs Next stat comparison
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    currentStats.forEachIndexed { idx, cur ->
                        val nxt = nextStats.getOrNull(idx)
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(TacticalBg.copy(alpha = 0.72f))
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = cur.label,
                                style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 9.sp),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (nxt != null && quote.nextLevel > quote.currentLevel) {
                                    "${cur.valueText} → ${nxt.valueText}"
                                } else cur.valueText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (cur.affectsWeapon) TacticalAmberBright else TacticalCyan,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.5.sp
                                )
                            )
                        }
                    }
                }

                // Cost pills
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (quote.creditCost > 0) {
                        CostBadge(
                            icon = Icons.Filled.MonetizationOn,
                            value = "${quote.creditCost}",
                            affordable = armory.credits >= quote.creditCost,
                            accent = TacticalAmberBright
                        )
                    }
                    if (quote.gemCost > 0) {
                        CostBadge(
                            icon = Icons.Filled.Diamond,
                            value = "${quote.gemCost}",
                            affordable = armory.gems >= quote.gemCost,
                            accent = TacticalCyan
                        )
                    }
                }

                if (!quote.eligible && !quote.blockReason.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(TacticalCrimson.copy(alpha = 0.14f))
                            .border(0.75.dp, TacticalCrimson.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = TacticalCrimson, modifier = Modifier.size(14.dp))
                        Text(
                            text = quote.blockReason!!,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalCrimson,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            )
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("gear_upgrade_cancel")
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            onConfirm()
                            onDismiss()
                        },
                        enabled = quote.eligible,
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TacticalAmberBright,
                            contentColor = TacticalBg
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("gear_upgrade_confirm")
                    ) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.armory_upgrade), fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CostBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    affordable: Boolean,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(TacticalBg)
            .border(1.dp, (if (affordable) accent else TacticalCrimson).copy(alpha = 0.65f), RoundedCornerShape(7.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (affordable) accent else TacticalCrimson, modifier = Modifier.size(14.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (affordable) accent else TacticalCrimson,
                fontWeight = FontWeight.ExtraBold
            )
        )
    }
}

@Composable
fun GearCombineDialog(
    slot: GearSlot,
    sourceRarity: GearRarity,
    allItems: List<GearItemInstance>,
    equippedIds: Map<GearSlot, String>,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    inMissionPause: Boolean = false
) {
    val targetRarity = sourceRarity.nextTier() ?: return
    val candidates = remember(allItems, equippedIds, slot, sourceRarity) {
        allItems.filter { it.slot == slot && it.rarity == sourceRarity }
            .sortedWith(
                compareBy<GearItemInstance> { it.isLocked }
                    .thenByDescending { it.id == equippedIds[slot] }
                    .thenByDescending { it.safeLevel }
                    .thenBy { it.id }
            )
    }
    var selectedIds by remember(candidates) {
        mutableStateOf(
            candidates.filterNot { it.isLocked }
                .take(GearCatalog.COMBINE_REQUIRED_COUNT)
                .map { it.id }
        )
    }
    val selectedItems = remember(selectedIds, candidates) {
        selectedIds.mapNotNull { id -> candidates.firstOrNull { it.id == id } }
    }
    val validationError = remember(selectedIds, allItems) {
        if (selectedIds.size == GearCatalog.COMBINE_REQUIRED_COUNT) {
            GearCatalog.combineValidationError(allItems, selectedIds)
        } else {
            val unlockedCount = candidates.count { !it.isLocked }
            if (unlockedCount < GearCatalog.COMBINE_REQUIRED_COUNT) {
                "Need ${GearCatalog.COMBINE_REQUIRED_COUNT} unlocked items ($unlockedCount unlocked)."
            } else null
        }
    }
    val preview = remember(selectedIds, allItems, equippedIds, validationError) {
        if (validationError == null && selectedIds.size == GearCatalog.COMBINE_REQUIRED_COUNT) {
            GearCatalog.combineInstances(allItems, equippedIds, selectedIds, newItemId = "preview_craft")
        } else null
    }
    val srcAccent = gearRarityAccent(sourceRarity)
    val targetAccent = gearRarityAccent(targetRarity)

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
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .widthIn(min = 310.dp, max = 500.dp)
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(TacticalSurface)
                    .border(1.4.dp, targetAccent, RoundedCornerShape(14.dp))
                    .padding(13.dp)
                    .testTag("gear_combine_dialog")
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = targetAccent, modifier = Modifier.size(16.dp))
                        Text(
                            text = "3× ${sourceRarity.shortCode} ${slot.shortCode} → ${targetRarity.label}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TacticalBone,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.5.sp
                            )
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.version_history_close), tint = TacticalMuted)
                    }
                }

                // Visual 3 → 1 Fusion Diagram
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(TacticalBg)
                        .border(1.dp, targetAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(8.dp)
                ) {
                    repeat(3) { idx ->
                        val picked = selectedItems.getOrNull(idx)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (picked != null) srcAccent.copy(alpha = 0.14f) else TacticalSurface.copy(alpha = 0.5f))
                                .border(
                                    1.dp,
                                    if (picked != null) srcAccent else TacticalBorder.copy(alpha = 0.5f),
                                    RoundedCornerShape(8.dp)
                                )
                        ) {
                            if (picked != null) {
                                GearBlueprintIcon(
                                    slot = slot,
                                    accent = srcAccent,
                                    modifier = Modifier.fillMaxSize().padding(6.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .background(Color(0xE00A0E12), RoundedCornerShape(topStart = 4.dp))
                                        .padding(horizontal = 3.dp)
                                ) {
                                    Text("L${picked.safeLevel}", style = MaterialTheme.typography.labelSmall.copy(color = TacticalEmerald, fontSize = 7.5.sp, fontWeight = FontWeight.Bold))
                                }
                            } else {
                                Text("+", style = MaterialTheme.typography.titleMedium.copy(color = TacticalMuted))
                            }
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = targetAccent,
                        modifier = Modifier.size(18.dp)
                    )

                    // Crafted Result Slot
                    val crafted = preview?.craftedItem
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (crafted != null) targetAccent.copy(alpha = 0.2f) else TacticalSurface.copy(alpha = 0.5f))
                            .border(1.4.dp, if (crafted != null) targetAccent else TacticalBorder, RoundedCornerShape(8.dp))
                    ) {
                        if (crafted != null) {
                            GearBlueprintIcon(
                                slot = slot,
                                accent = targetAccent,
                                modifier = Modifier.fillMaxSize().padding(6.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .background(gearSetAccent(crafted.setId), RoundedCornerShape(bottomEnd = 4.dp))
                                    .padding(horizontal = 3.dp)
                            ) {
                                Text(crafted.setId.shortTag, style = MaterialTheme.typography.labelSmall.copy(color = TacticalBg, fontSize = 6.5.sp, fontWeight = FontWeight.ExtraBold))
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .background(Color(0xE60A0E12), RoundedCornerShape(topStart = 4.dp))
                                    .padding(horizontal = 3.dp)
                            ) {
                                Text("L${crafted.safeLevel}", style = MaterialTheme.typography.labelSmall.copy(color = TacticalEmerald, fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold))
                            }
                        } else {
                            Text("?", style = MaterialTheme.typography.titleMedium.copy(color = TacticalMuted))
                        }
                    }
                }

                // Preview summary strip or validation error
                if (preview != null) {
                    val crafted = preview.craftedItem
                    val cSetAccent = gearSetAccent(crafted.setId)
                    val equippedConsumed = equippedIds[slot]?.let { it in selectedIds } == true
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            MiniBadge(crafted.setId.displayName.uppercase(), cSetAccent)
                            MiniBadge("LV.${crafted.safeLevel}", TacticalEmerald)
                            if (equippedConsumed) {
                                MiniBadge("AUTO-EQP", TacticalAmberBright)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = TacticalAmberBright, modifier = Modifier.size(13.dp))
                            Text(
                                text = "${CombatPowerCalculator.itemPowerScore(crafted)}",
                                style = MaterialTheme.typography.labelLarge.copy(color = TacticalAmberBright, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                            )
                        }
                    }
                } else if (!validationError.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(TacticalCrimson.copy(alpha = 0.14f))
                            .border(0.75.dp, TacticalCrimson.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = TacticalCrimson, modifier = Modifier.size(14.dp))
                        Text(
                            text = validationError,
                            style = MaterialTheme.typography.labelSmall.copy(color = TacticalCrimson, fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
                        )
                    }
                }

                // Selectable candidate list
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(candidates, key = { it.id }) { item ->
                        val isSelected = item.id in selectedIds
                        val isEquipped = equippedIds[slot] == item.id
                        val isLocked = item.isLocked
                        val sColor = gearSetAccent(item.setId)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        isLocked -> TacticalSurface.copy(alpha = 0.5f)
                                        isSelected -> targetAccent.copy(alpha = 0.14f)
                                        else -> TacticalBg
                                    }
                                )
                                .border(
                                    width = if (isSelected) 1.3.dp else 1.dp,
                                    color = when {
                                        isLocked -> TacticalCyan.copy(alpha = 0.45f)
                                        isSelected -> targetAccent
                                        else -> TacticalBorder
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable(enabled = !isLocked) {
                                    selectedIds = if (isSelected) {
                                        selectedIds - item.id
                                    } else if (selectedIds.size < GearCatalog.COMBINE_REQUIRED_COUNT) {
                                        selectedIds + item.id
                                    } else {
                                        selectedIds.drop(1) + item.id
                                    }
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .testTag("combine_pick_${item.id}")
                        ) {
                            MiniBadge(item.setId.shortTag, sColor)
                            Text(
                                text = "${EquipmentSetCatalog.setPieceTitle(item.setId, item.slot)} • L${item.safeLevel}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (isLocked) TacticalMuted else TacticalBone,
                                    fontSize = 11.sp
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            if (isLocked) {
                                MiniBadge(stringResource(R.string.eq_locked_badge), TacticalCyan)
                            }
                            if (isEquipped) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = stringResource(R.string.armory_equipped), tint = TacticalEmerald, modifier = Modifier.size(14.dp))
                            }
                            Checkbox(checked = isSelected, enabled = !isLocked, onCheckedChange = null)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, TacticalBorder),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            if (preview != null && selectedIds.size == GearCatalog.COMBINE_REQUIRED_COUNT && !inMissionPause) {
                                onConfirm(selectedIds)
                                onDismiss()
                            }
                        },
                        enabled = preview != null && !inMissionPause,
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = targetAccent,
                            contentColor = TacticalBg
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("gear_combine_confirm")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.gear_combine_action), fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
fun VaultItemDetailDialog(
    item: InventoryItemInstance,
    armory: ArmoryState,
    inMissionPause: Boolean,
    onEquipWeapon: ((WeaponType) -> Unit)? = null,
    onToggleLock: () -> Unit,
    onDismantle: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val accent = gearRarityAccent(item.rarity)
    val equippedIds = armory.resolvedEquippedGearIds()
    val isEquippedWeapon = item.weaponType != null && armory.equippedWeapon == item.weaponType
    val canSalvage = !inMissionPause && item.canSalvage(equippedIds, armory.equippedWeapon) && onDismantle != null
    val salvageCredits = if (item.category in setOf(InventoryCategory.UPGRADE_MATERIALS, InventoryCategory.RESOURCES, InventoryCategory.COLLECTIBLES)) {
        InventoryCatalog.salvageCreditsForSupply(item)
    } else 0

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
                    .widthIn(min = 300.dp, max = 440.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(TacticalSurface)
                    .border(1.4.dp, accent, RoundedCornerShape(14.dp))
                    .padding(13.dp)
                    .testTag("vault_detail_dialog")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.displayName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TacticalBone,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            MiniBadge(item.category.displayName, accent)
                            MiniBadge(item.rarity.label, accent)
                            if (item.isLocked) {
                                MiniBadge(stringResource(R.string.eq_locked_badge), TacticalCyan)
                            }
                        }
                        Text(
                            text = "ID #${item.id}",
                            style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 8.sp)
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("vault_detail_close")) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.version_history_close), tint = TacticalMuted)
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
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = TacticalAmberBright, modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(R.string.eq_mission_inspect_banner),
                            style = MaterialTheme.typography.labelSmall.copy(color = TacticalAmberBright, fontWeight = FontWeight.ExtraBold, fontSize = 9.5.sp)
                        )
                    }
                }

                Text(
                    text = item.subtitle.ifBlank { item.category.displayName },
                    style = MaterialTheme.typography.bodySmall.copy(color = TacticalBone.copy(alpha = 0.85f), fontSize = 11.5.sp)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    if (item.weaponType != null && onEquipWeapon != null) {
                        Button(
                            onClick = {
                                onEquipWeapon(item.weaponType)
                                onDismiss()
                            },
                            enabled = !inMissionPause && !isEquippedWeapon,
                            shape = RoundedCornerShape(9.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isEquippedWeapon) TacticalBg else TacticalAmber,
                                contentColor = if (isEquippedWeapon) TacticalEmerald else TacticalBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("vault_equip_weapon_${item.weaponType.name.lowercase()}")
                        ) {
                            Text(
                                text = if (isEquippedWeapon) stringResource(R.string.armory_equipped) else stringResource(R.string.armory_equip),
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onToggleLock,
                        enabled = !inMissionPause,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, if (item.isLocked) TacticalCyan else TacticalBorder),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("vault_lock_item_${item.id}")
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
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (onDismantle != null && salvageCredits > 0) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onDismantle()
                            },
                            enabled = canSalvage,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, if (canSalvage) TacticalCrimson.copy(alpha = 0.75f) else TacticalBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("vault_dismantle_item_${item.id}")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = if (canSalvage) TacticalCrimson else TacticalMuted, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "+$salvageCredits CR",
                                color = if (canSalvage) TacticalCrimson else TacticalMuted,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DismantleConfirmDialog(
    preview: DismantleBatchPreview,
    inMissionPause: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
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
                    .widthIn(min = 300.dp, max = 440.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(TacticalSurface)
                    .border(1.4.dp, TacticalCrimson, RoundedCornerShape(14.dp))
                    .padding(13.dp)
                    .testTag("dismantle_confirm_dialog")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = TacticalCrimson, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.eq_dismantle_confirm_title),
                            style = MaterialTheme.typography.titleMedium.copy(color = TacticalBone, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.version_history_close), tint = TacticalMuted)
                    }
                }

                Text(
                    text = "${preview.eligibleIds.size} item(s) selected for permanent dismantling.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TacticalBone, fontSize = 11.5.sp)
                )

                if (preview.skippedLockedCount > 0 || preview.skippedEquippedCount > 0) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(TacticalAmber.copy(alpha = 0.12f))
                            .border(0.75.dp, TacticalAmber.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        if (preview.skippedLockedCount > 0) {
                            Text(
                                text = "• ${preview.skippedLockedCount} locked item(s) protected and skipped.",
                                style = MaterialTheme.typography.labelSmall.copy(color = TacticalCyan, fontSize = 9.5.sp)
                            )
                        }
                        if (preview.skippedEquippedCount > 0) {
                            Text(
                                text = "• ${preview.skippedEquippedCount} equipped item(s) protected and skipped.",
                                style = MaterialTheme.typography.labelSmall.copy(color = TacticalAmberBright, fontSize = 9.5.sp)
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(TacticalBg)
                        .border(1.dp, TacticalBorder, RoundedCornerShape(9.dp))
                        .padding(9.dp)
                ) {
                    Text(
                        text = "RECOVERED YIELD",
                        style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        MiniBadge("+${preview.totalCredits} CREDITS", TacticalAmberBright)
                        if (preview.yieldedItems.isNotEmpty()) {
                            MiniBadge("+${preview.yieldedItems.size} MATERIALS", TacticalCyan)
                        }
                    }
                    preview.yieldedItems.groupingBy { it.displayName }.eachCount().forEach { (matName, cnt) ->
                        Text(
                            text = "+${cnt}× $matName",
                            style = MaterialTheme.typography.labelSmall.copy(color = TacticalBone, fontSize = 10.sp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = {
                            onConfirm()
                            onDismiss()
                        },
                        enabled = !inMissionPause && preview.eligibleIds.isNotEmpty(),
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TacticalCrimson,
                            contentColor = TacticalBone
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("dismantle_confirm_button")
                    ) {
                        Text(stringResource(R.string.eq_dismantle_confirm_cta), fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
