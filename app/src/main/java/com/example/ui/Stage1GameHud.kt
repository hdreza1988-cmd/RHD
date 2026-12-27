package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.HudSnapshot
import com.example.game.MissionType
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalMuted
import kotlinx.coroutines.delay

private fun formatMinimalClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mm = (safe / 60).toString().padStart(2, '0')
    val ss = (safe % 60).toString().padStart(2, '0')
    return "$mm:$ss"
}

/**
 * Clean, minimal, icon-first tactical HUD scoped exclusively to Chapter 1 — Stage 1.
 * Keeps vitals, clock, wave/enemy count, objective + exploration progress, score,
 * pause control, and tactical minimap crisp against desert terrain while moving
 * secondary stats to the pause screen and showing contextual details only when relevant.
 */
@Composable
fun Stage1GameHud(
    hud: HudSnapshot,
    onPause: () -> Unit,
    modifier: Modifier = Modifier,
    graphicsPreset: com.example.game.GraphicsPreset = com.example.game.GraphicsPreset.HIGH,
    onExpandMap: () -> Unit = {},
    onOpenCosmeticPreview: (() -> Unit)? = null
) {
    var showObjectiveDetail by remember { mutableStateOf(false) }

    LaunchedEffect(showObjectiveDetail) {
        if (showObjectiveDetail) {
            delay(3600L)
            showObjectiveDetail = false
        }
    }

    val panelBg = Color(0xAD0D1216)
    val panelBorder = Color(0x5CE2E8F0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("stage1_minimal_hud")
    ) {
        val isCompactWidth = maxWidth < 780.dp

        // TOP-LEFT: Compact 2-row Icon-First Telemetry Cluster
        Column(
            verticalArrangement = Arrangement.spacedBy((-4).dp),
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            // Row 1: Vitals (HP + Shield bars) | Clock | Wave + Remaining Enemies
            val hpRatio = (hud.hp / hud.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val shRatio = (hud.shield / hud.maxShield.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val hpColor = when {
                hpRatio > 0.55f -> TacticalEmerald
                hpRatio > 0.28f -> TacticalAmber
                else -> TacticalCrimson
            }
            val secsLeft = hud.stageTimeRemainingSeconds.toInt().coerceAtLeast(0)
            val timeRatio = (hud.stageTimeRemainingSeconds / hud.stageDurationSeconds.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val timerColor = when {
                secsLeft <= 45 -> TacticalCrimson
                secsLeft <= 120 -> TacticalAmberBright
                else -> TacticalBone
            }
            val hpDesc = stringResource(R.string.hud_health_desc, hud.hp.toInt().coerceAtLeast(0), hud.maxHp.toInt().coerceAtLeast(1))
            val shDesc = stringResource(R.string.hud_shield_desc, hud.shield.toInt().coerceAtLeast(0), hud.maxShield.toInt().coerceAtLeast(1))
            val timerDesc = stringResource(R.string.hud_timer_desc, formatMinimalClock(secsLeft))
            val enemiesDesc = stringResource(R.string.hud_enemies_desc, hud.currentWaveNumber, hud.totalWaves, hud.stageEnemiesRemaining)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(panelBg)
                    .border(0.9.dp, panelBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                // Clean HP & Shield bars with icons + compact values
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = hpDesc }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = hpColor,
                            modifier = Modifier.size(11.dp)
                        )
                        Box(
                            modifier = Modifier
                                .width(72.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFF192026))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(hpRatio)
                                    .background(hpColor)
                            )
                        }
                        Text(
                            text = hud.hp.toInt().coerceAtLeast(0).toString(),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalBone,
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = shDesc }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = TacticalCyan,
                            modifier = Modifier.size(11.dp)
                        )
                        Box(
                            modifier = Modifier
                                .width(72.dp)
                                .height(4.5.dp)
                                .clip(RoundedCornerShape(2.5.dp))
                                .background(Color(0xFF192026))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(shRatio)
                                    .background(TacticalCyan)
                            )
                        }
                        Text(
                            text = hud.shield.toInt().coerceAtLeast(0).toString(),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalCyan,
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(panelBorder)
                )

                val isSandboxHud = hud.missionType == MissionType.SANDBOX || hud.totalWaves == 0
                if (isSandboxHud) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.testTag("hud_sandbox_badge")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Explore,
                            contentDescription = null,
                            tint = TacticalCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "CH ${hud.chapterNumber} • S${hud.stageNumber}",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = TacticalBone,
                                    fontSize = 10.5.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            Text(
                                text = "SANDBOX",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalCyan,
                                    fontSize = 8.sp,
                                    lineHeight = 9.sp,
                                    letterSpacing = 0.6.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                } else {
                // Integrated small clock indicator
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .semantics(mergeDescendants = true) { contentDescription = timerDesc }
                        .testTag("hud_stage_time")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = timerColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = formatMinimalClock(secsLeft),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = timerColor,
                                fontSize = 12.sp,
                                lineHeight = 13.sp,
                                letterSpacing = 0.4.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(50.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(Color(0xFF192026))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(timeRatio)
                                .background(timerColor)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(panelBorder)
                )

                // Combined Wave + Remaining Enemies indicator
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .semantics(mergeDescendants = true) { contentDescription = enemiesDesc }
                        .testTag("hud_enemies_remaining")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = null,
                            tint = TacticalAmberBright,
                            modifier = Modifier.size(12.5.dp)
                        )
                        Text(
                            text = "${hud.stageEnemiesRemaining}",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = TacticalAmberBright,
                                fontSize = 12.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                        Text(
                            text = "W${hud.currentWaveNumber}",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalMuted,
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (w in 1..hud.totalWaves) {
                            Box(
                                modifier = Modifier
                                    .width(8.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(
                                        when {
                                            w < hud.currentWaveNumber -> TacticalEmerald
                                            w == hud.currentWaveNumber -> TacticalAmberBright
                                            else -> Color(0xFF28323B)
                                        }
                                    )
                            )
                        }
                    }
                }
                }
            }

            // Row 2: Compact Icon-First Objective + Exploration + Score Strip
            val missionAccent = when (hud.missionType) {
                MissionType.SANDBOX -> TacticalCyan
                MissionType.ELIMINATION -> TacticalCyan
                MissionType.HOLDOUT -> Color(0xFFF97316)
                MissionType.PRIORITY_TARGET -> TacticalAmberBright
                MissionType.SURVIVAL -> TacticalEmerald
                MissionType.BOSS_HUNT -> TacticalCrimson
            }
            val missionIcon = when (hud.missionType) {
                MissionType.SANDBOX -> Icons.Filled.Explore
                MissionType.ELIMINATION -> Icons.Filled.TrackChanges
                MissionType.HOLDOUT -> Icons.Filled.Shield
                MissionType.PRIORITY_TARGET -> Icons.Filled.GpsFixed
                MissionType.SURVIVAL -> Icons.Filled.Schedule
                MissionType.BOSS_HUNT -> Icons.Filled.Warning
            }
            val compactObjValue = when (hud.missionType) {
                MissionType.SANDBOX -> hud.sandboxExploration?.let { "${it.discoveredCount}/${it.totalCount}" } ?: "LAB"
                MissionType.ELIMINATION -> "${hud.stageDefeatedEnemies}/${hud.stageTotalEnemies}"
                MissionType.HOLDOUT -> "${hud.currentWaveNumber}/${hud.totalWaves}"
                MissionType.PRIORITY_TARGET -> "${hud.hvtKilledCount}/${hud.hvtTargetCount}"
                MissionType.SURVIVAL -> formatMinimalClock(secsLeft)
                MissionType.BOSS_HUNT -> if (hud.activeBossName != null) {
                    "${(hud.activeBossHpRatio * 100f).toInt()}%"
                } else {
                    "W${hud.currentWaveNumber}/${hud.totalWaves}"
                }
            }
            val objDesc = stringResource(R.string.hud_objective_desc, hud.missionTitle, hud.missionProgressText)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Tappable compact objective icon + progress bar (48dp interactive area wrapping compact pill)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 48.dp)
                        .clickable { showObjectiveDetail = !showObjectiveDetail }
                        .semantics(mergeDescendants = true) { contentDescription = objDesc }
                        .testTag("hud_mission_objective")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(panelBg)
                            .border(0.8.dp, missionAccent.copy(alpha = 0.50f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = missionIcon,
                            contentDescription = null,
                            tint = missionAccent,
                            modifier = Modifier.size(12.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = compactObjValue,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalBone,
                                    fontSize = 9.5.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(Color(0xFF192026))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(hud.missionProgressRatio.coerceIn(0f, 1f))
                                        .background(missionAccent)
                                )
                            }
                        }
                    }
                }

                // Compact Recon / Exploration icon + progress bar
                hud.stage1Exploration?.let { exp ->
                    val allMapped = exp.discoveredCount >= exp.totalSectors
                    val reconAccent = if (allMapped) TacticalEmerald else TacticalCyan
                    val reconRatio = (exp.discoveredCount.toFloat() / exp.totalSectors.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val reconDesc = stringResource(R.string.hud_recon_desc, exp.discoveredCount, exp.totalSectors, exp.exploredPercent)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(panelBg)
                            .border(0.8.dp, reconAccent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .semantics(mergeDescendants = true) { contentDescription = reconDesc }
                            .testTag("hud_stage1_recon")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Explore,
                            contentDescription = null,
                            tint = reconAccent,
                            modifier = Modifier.size(12.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${exp.discoveredCount}/${exp.totalSectors}",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = reconAccent,
                                    fontSize = 9.5.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Box(
                                modifier = Modifier
                                    .width(30.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(Color(0xFF192026))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(reconRatio)
                                        .background(reconAccent)
                                )
                            }
                        }
                    }
                }

                // Compact Sandbox Lab current area chip (only when actively exploring sandbox world)
                hud.sandboxExploration?.let { sb ->
                    val allFound = sb.discoveredCount >= sb.totalCount
                    val sbAccent = if (allFound) TacticalEmerald else TacticalCyan
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(panelBg)
                            .border(0.8.dp, sbAccent.copy(alpha = 0.50f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("hud_sandbox_discovery_count")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Explore,
                            contentDescription = null,
                            tint = sbAccent,
                            modifier = Modifier.size(11.5.dp)
                        )
                        Text(
                            text = sb.currentAreaName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalBone,
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            )
                        )
                    }
                }

                // Compact Score icon + numeric readout
                val scoreDesc = stringResource(R.string.hud_score_desc, hud.score)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(panelBg)
                        .border(0.8.dp, panelBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .semantics(mergeDescendants = true) { contentDescription = scoreDesc }
                        .testTag("hud_score_pill")
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = TacticalAmberBright,
                        modifier = Modifier.size(11.5.dp)
                    )
                    Text(
                        text = hud.score.toString(),
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalBone,
                            fontSize = 10.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                if (hud.reserveMedPacks > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(panelBg)
                            .border(0.8.dp, TacticalEmerald.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MedicalServices,
                            contentDescription = null,
                            tint = TacticalEmerald,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "${hud.reserveMedPacks}",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalEmerald,
                                fontSize = 9.5.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            // Contextual Objective Detail Card (shown only when player taps objective icon)
            AnimatedVisibility(
                visible = showObjectiveDetail,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .widthIn(max = 260.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xD80D1216))
                        .border(0.8.dp, missionAccent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                        .testTag("hud_objective_detail_popup")
                ) {
                    Text(
                        text = hud.missionTitle,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = missionAccent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )
                    )
                    Text(
                        text = hud.missionObjectivePrompt,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TacticalBone,
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp
                        )
                    )
                }
            }

            // Contextual Combat Pills (Combo, Overcharge, Sandbox) — visible ONLY when active
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(
                    visible = hud.combo >= 2,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(TacticalAmber.copy(alpha = 0.90f))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("hud_combo_pill")
                    ) {
                        Text(
                            text = "x${hud.combo}",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalBg,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                    }
                }

                AnimatedVisibility(
                    visible = hud.overchargeRatio > 0.01f,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xD80D1216))
                            .border(0.8.dp, TacticalCyan, RoundedCornerShape(7.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("hud_overcharge_pill")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = TacticalCyan,
                            modifier = Modifier.size(11.dp)
                        )
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(Color(0xFF192026))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(hud.overchargeRatio.coerceIn(0f, 1f))
                                    .background(TacticalCyan)
                            )
                        }
                    }
                }

                if (hud.isSandboxTestRun) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(panelBg)
                            .border(0.8.dp, TacticalCyan.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("test_run_badge")
                    ) {
                        Text(
                            text = stringResource(R.string.test_run_badge),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalCyan,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 7.5.sp
                            )
                        )
                    }
                }
            }

            // Contextual Active Reload Pill (fades in/out naturally)
            AnimatedVisibility(
                visible = hud.isReloading,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val rProgress = hud.reloadProgress.coerceIn(0f, 1f)
                val rPct = (rProgress * 100f).toInt().coerceIn(0, 100)
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xD80D1216))
                        .border(0.9.dp, TacticalAmberBright.copy(alpha = 0.78f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("hud_reload_indicator")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = TacticalAmberBright,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = stringResource(R.string.hud_reloading_weapon, hud.weapon.shortName),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalAmberBright,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            )
                        )
                        Text(
                            text = "${"%.1f".format(hud.reloadRemainingSeconds)}s • $rPct%",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalBone,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.5.sp
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(136.dp)
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF192026))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(rProgress)
                                .background(TacticalAmberBright)
                        )
                    }
                }
            }
        }

        // TOP-CENTER: Contextual Boss Bar / Fading Wave & Discovery Notifications ONLY
        val bannerTopOffset = if (isCompactWidth) 74.dp else 4.dp
        val bossName = hud.activeBossName
        val banner = hud.waveBannerText
        if (bossName != null) {
            val bossColor = when (hud.activeBossLevel) {
                1 -> TacticalAmberBright
                2 -> Color(0xFFF97316)
                else -> TacticalCrimson
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = bannerTopOffset)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xD80D1216))
                    .border(1.dp, bossColor.copy(alpha = 0.78f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
                    .testTag("hud_wave_banner")
            ) {
                Text(
                    text = bossName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = bossColor,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                )
                Box(
                    modifier = Modifier
                        .width(190.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF192026))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(hud.activeBossHpRatio.coerceIn(0f, 1f))
                            .background(bossColor)
                    )
                }
            }
        } else if (banner != null && hud.waveBannerAlpha > 0.02f) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = bannerTopOffset)
                    .alpha(hud.waveBannerAlpha)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xD40D1216))
                    .border(0.9.dp, TacticalAmber.copy(alpha = 0.78f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
                    .testTag("hud_wave_banner")
            ) {
                Icon(
                    imageVector = Icons.Filled.Flag,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = banner,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalAmberBright,
                        fontSize = 11.5.sp,
                        letterSpacing = 1.4.sp
                    )
                )
            }
        } else if (hud.waitingForNextWave && hud.currentWaveNumber < hud.totalWaves) {
            val nSecs = hud.nextWaveInSeconds.toInt().coerceAtLeast(0)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = bannerTopOffset)
                    .clip(RoundedCornerShape(8.dp))
                    .background(panelBg)
                    .border(0.8.dp, TacticalAmber.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("hud_wave_banner")
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "W${hud.currentWaveNumber + 1} • ${formatMinimalClock(nSecs)}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = TacticalAmberBright,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        val expToast = hud.stage1Exploration
        if (expToast?.discoveryToastText != null && expToast.discoveryToastAlpha > 0.02f && bossName == null) {
            val topPad = bannerTopOffset + if (banner != null && hud.waveBannerAlpha > 0.02f) 34.dp else 0.dp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topPad)
                    .alpha(expToast.discoveryToastAlpha)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xD80D1216))
                    .border(0.9.dp, TacticalCyan.copy(alpha = 0.78f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("hud_stage1_discovery_toast")
            ) {
                Icon(
                    imageVector = Icons.Filled.Explore,
                    contentDescription = null,
                    tint = TacticalCyan,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = expToast.discoveryToastText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = TacticalCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.9.sp
                    )
                )
            }
        }

        val sbToast = hud.sandboxExploration
        if (sbToast?.toastTitle != null && sbToast.toastAlpha > 0.02f && bossName == null) {
            val toastColor = Color(sbToast.toastAccentArgb)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = bannerTopOffset)
                    .alpha(sbToast.toastAlpha)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xDE0D1216))
                    .border(1.dp, toastColor.copy(alpha = 0.80f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
                    .testTag("hud_sandbox_discovery_toast")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Explore,
                        contentDescription = null,
                        tint = toastColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = sbToast.toastTitle,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = TacticalBone,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.1.sp
                        )
                    )
                }
                val subtitle = sbToast.toastSubtitle
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = toastColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 8.5.sp,
                            letterSpacing = 0.6.sp
                        )
                    )
                }
            }
        }

        // TOP-RIGHT: Optional Sandbox Cosmetic Button + Minimal Pause Control + Tactical Minimap
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            if (hud.missionType == MissionType.SANDBOX && onOpenCosmeticPreview != null) {
                Stage1SandboxCosmeticButton(
                    isPreviewActive = hud.cosmeticPreviewWeapon != null,
                    onClick = onOpenCosmeticPreview
                )
            }

            Stage1MinimalPauseButton(onPause = onPause)

            Stage1TacticalMinimap(
                hud = hud,
                graphicsPreset = graphicsPreset,
                onExpandMap = onExpandMap
            )
        }
    }
}

@Composable
private fun Stage1SandboxCosmeticButton(
    isPreviewActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val openDesc = stringResource(R.string.sandbox_cosmetic_open_desc)
    val accent = if (isPreviewActive) TacticalAmberBright else TacticalCyan
    Box(
        contentAlignment = Alignment.TopEnd,
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                role = Role.Button,
                onClickLabel = openDesc,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) { contentDescription = openDesc }
            .testTag("hud_sandbox_cosmetic_button")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (isPreviewActive) Color(0xCC241C0E) else Color(0xA80D1216))
                .border(0.9.dp, accent.copy(alpha = if (isPreviewActive) 0.85f else 0.55f), RoundedCornerShape(9.dp))
        ) {
            Icon(
                imageVector = Icons.Filled.Checkroom,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun Stage1MinimalPauseButton(
    onPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pauseDesc = stringResource(R.string.action_pause)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 550f),
        label = "stage1_pause_press_scale"
    )
    val containerBg by animateColorAsState(
        targetValue = if (isPressed) Color(0xCC16202A) else Color(0xA80D1216),
        animationSpec = tween(durationMillis = 90),
        label = "stage1_pause_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isPressed) TacticalAmberBright.copy(alpha = 0.76f) else Color(0x5CE2E8F0),
        animationSpec = tween(durationMillis = 90),
        label = "stage1_pause_border"
    )

    // 48dp minimum interactive touch target; compact 36dp visual button aligned to TopEnd
    // so its top edge matches the minimap top edge and preserves a 10dp visual gap.
    Box(
        contentAlignment = Alignment.TopEnd,
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 22.dp, color = TacticalBone),
                role = Role.Button,
                onClickLabel = pauseDesc,
                onClick = onPause
            )
            .semantics(mergeDescendants = true) { contentDescription = pauseDesc }
            .testTag("hud_pause_button")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(RoundedCornerShape(9.dp))
                .background(containerBg)
                .border(0.9.dp, borderColor, RoundedCornerShape(9.dp))
                .testTag("stage1_pause_visual")
        ) {
            // Crisp, geometrically symmetrical two-bar pause glyph readable over bright desert sand
            Canvas(modifier = Modifier.size(16.dp)) {
                val barW = 2.8.dp.toPx()
                val barH = 12.5.dp.toPx()
                val gap = 3.8.dp.toPx()
                val totalW = barW * 2f + gap
                val leftX = (size.width - totalW) * 0.5f
                val topY = (size.height - barH) * 0.5f
                val corner = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx())
                drawRoundRect(
                    color = TacticalBone,
                    topLeft = Offset(leftX, topY),
                    size = Size(barW, barH),
                    cornerRadius = corner
                )
                drawRoundRect(
                    color = TacticalBone,
                    topLeft = Offset(leftX + barW + gap, topY),
                    size = Size(barW, barH),
                    cornerRadius = corner
                )
            }
        }
    }
}
