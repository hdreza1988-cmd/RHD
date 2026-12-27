package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.HudSnapshot
import com.example.game.MissionType
import com.example.ui.theme.*

private fun formatHudClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mm = (safe / 60).toString().padStart(2, '0')
    val ss = (safe % 60).toString().padStart(2, '0')
    return "$mm:$ss"
}

@Composable
fun GameHud(
    hud: HudSnapshot,
    onPause: () -> Unit,
    modifier: Modifier = Modifier,
    graphicsPreset: com.example.game.GraphicsPreset = com.example.game.GraphicsPreset.HIGH,
    onExpandMap: () -> Unit = {},
    onOpenCosmeticPreview: (() -> Unit)? = null
) {
    val visualCfg = com.example.game.StageVisualDefaults.resolve(hud.chapterNumber, hud.stageNumber)
    if (visualCfg.useMinimalHud) {
        Stage1GameHud(
            hud = hud,
            onPause = onPause,
            modifier = modifier,
            graphicsPreset = graphicsPreset,
            onExpandMap = onExpandMap,
            onOpenCosmeticPreview = onOpenCosmeticPreview
        )
        return
    }
    LegacyGameHud(
        hud = hud,
        onPause = onPause,
        modifier = modifier,
        graphicsPreset = graphicsPreset,
        onExpandMap = onExpandMap
    )
}

@Composable
internal fun LegacyGameHud(
    hud: HudSnapshot,
    onPause: () -> Unit,
    modifier: Modifier = Modifier,
    graphicsPreset: com.example.game.GraphicsPreset = com.example.game.GraphicsPreset.HIGH,
    onExpandMap: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        // Top-Left: Vitals, Stage Time, & Remaining Enemies Telemetry
        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(TacticalBg.copy(alpha = 0.74f))
                    .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // HP Bar
                    val hpRatio = (hud.hp / hud.maxHp).coerceIn(0f, 1f)
                    val hpColor = when {
                        hpRatio > 0.55f -> TacticalEmerald
                        hpRatio > 0.28f -> TacticalAmber
                        else -> TacticalCrimson
                    }
                    Box(
                        modifier = Modifier
                            .width(106.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF0D1114))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(hpRatio)
                                .background(hpColor)
                        )
                    }
                    // Armor / Shield Bar
                    val shRatio = (hud.shield / hud.maxShield).coerceIn(0f, 1f)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = TacticalCyan,
                            modifier = Modifier.size(12.dp)
                        )
                        Box(
                            modifier = Modifier
                                .width(90.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFF0D1114))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(shRatio)
                                    .background(TacticalCyan)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(TacticalBorder)
                )

                // Stage Time Telemetry (Remaining / Total Stage Duration)
                Column(
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.testTag("hud_stage_time")
                ) {
                    val secsLeft = hud.stageTimeRemainingSeconds.toInt().coerceAtLeast(0)
                    val totalSecs = hud.stageDurationSeconds.toInt().coerceAtLeast(1)
                    val timeRatio = (hud.stageTimeRemainingSeconds / hud.stageDurationSeconds.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val timerColor = when {
                        secsLeft <= 45 -> TacticalCrimson
                        secsLeft <= 120 -> TacticalAmberBright
                        else -> TacticalBone
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = timerColor,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "CH${hud.chapterNumber}-S${hud.stageNumber} TIME",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalMuted,
                                fontSize = 8.5.sp,
                                letterSpacing = 0.8.sp
                            )
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = formatHudClock(secsLeft),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = timerColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "/ ${formatHudClock(totalSecs)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalMuted,
                                fontSize = 9.5.sp
                            ),
                            modifier = Modifier.padding(bottom = 1.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF0D1114))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(timeRatio)
                                .background(timerColor)
                        )
                    }
                }
            }

            // Remaining Enemies & Wave State Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalBg.copy(alpha = 0.74f))
                    .border(1.dp, TacticalBorder.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("hud_enemies_remaining")
            ) {
                Icon(
                    imageVector = Icons.Filled.Groups,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${hud.stageEnemiesRemaining} ENEMIES LEFT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalAmberBright,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.6.sp
                    )
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(12.dp)
                        .background(TacticalBorder)
                )
                // 4-Wave progress pips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (w in 1..hud.totalWaves) {
                        Box(
                            modifier = Modifier
                                .width(7.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    when {
                                        w < hud.currentWaveNumber -> TacticalEmerald
                                        w == hud.currentWaveNumber -> TacticalAmberBright
                                        else -> TacticalBorder
                                    }
                                )
                        )
                    }
                }
                Text(
                    text = "W${hud.currentWaveNumber}/${hud.totalWaves}: ${hud.waveEnemiesRemaining} • ${hud.enemiesRemaining} LIVE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalBone.copy(alpha = 0.85f),
                        fontSize = 9.5.sp
                    )
                )
            }

            // Mission Objective Telemetry Card
            val missionAccent = when (hud.missionType) {
                MissionType.SANDBOX -> TacticalCyan
                MissionType.ELIMINATION -> TacticalCyan
                MissionType.HOLDOUT -> Color(0xFFF97316)
                MissionType.PRIORITY_TARGET -> TacticalAmberBright
                MissionType.SURVIVAL -> TacticalEmerald
                MissionType.BOSS_HUNT -> TacticalCrimson
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalBg.copy(alpha = 0.76f))
                    .border(1.dp, missionAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
                    .testTag("hud_mission_objective")
            ) {
                // Archetype Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(missionAccent.copy(alpha = 0.18f))
                        .border(1.dp, missionAccent.copy(alpha = 0.70f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = hud.missionType.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = missionAccent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.5.sp,
                            letterSpacing = 0.8.sp
                        )
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = hud.missionTitle,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalBone,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.6.sp
                            )
                        )
                        Text(
                            text = hud.missionProgressText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = missionAccent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.sp
                            )
                        )
                        if (hud.isSandboxTestRun) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(TacticalCyan.copy(alpha = 0.16f))
                                    .border(0.8.dp, TacticalCyan.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                    .testTag("test_run_badge")
                            ) {
                                Text(
                                    text = stringResource(R.string.test_run_badge),
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalCyan,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 7.5.sp,
                                        letterSpacing = 0.5.sp
                                    )
                                )
                            }
                        }
                    }

                    // Compact progress bar
                    Box(
                        modifier = Modifier
                            .width(130.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0xFF0D1114))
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

            // Stage 1 only: compact Recon & Map Exploration pill
            hud.stage1Exploration?.let { exp ->
                val allMapped = exp.discoveredCount >= exp.totalSectors
                val reconAccent = if (allMapped) TacticalEmerald else TacticalCyan
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(TacticalBg.copy(alpha = 0.74f))
                        .border(1.dp, reconAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                        .testTag("hud_stage1_recon")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Explore,
                        contentDescription = null,
                        tint = reconAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "RECON ${exp.discoveredCount}/${exp.totalSectors} • ${exp.exploredPercent}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = reconAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.6.sp
                        )
                    )
                }
            }

            // Score + Combo row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(TacticalBg.copy(alpha = 0.68f))
                        .border(1.dp, TacticalBorder.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = hud.score.toString().padStart(5, '0'),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TacticalBone,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            letterSpacing = 1.6.sp
                        )
                    )
                }

                AnimatedVisibility(
                    visible = hud.combo >= 2,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(TacticalAmber)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "x${hud.combo}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = TacticalBg,
                                fontSize = 13.sp
                            )
                        )
                    }
                }

                if (hud.hasTargetLock) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(TacticalBg.copy(alpha = 0.72f))
                            .border(1.dp, TacticalAmber.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(TacticalAmberBright)
                        )
                        Text(
                            text = "AUTO-LOCK",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalAmberBright,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                if (hud.overchargeRatio > 0.01f) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(TacticalCyan.copy(alpha = 0.9f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "OVERCHARGE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalBg,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                // Live mission credits pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(TacticalBg.copy(alpha = 0.72f))
                        .border(1.dp, TacticalAmber.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MonetizationOn,
                        contentDescription = null,
                        tint = TacticalAmberBright,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "+${hud.earnedCredits} CR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalAmberBright,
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
                            .background(TacticalBg.copy(alpha = 0.72f))
                            .border(1.dp, TacticalEmerald.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MedicalServices,
                            contentDescription = null,
                            tint = TacticalEmerald,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "×${hud.reserveMedPacks}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            // Active reload telemetry pill (always visible in AUTO and MANUAL modes)
            AnimatedVisibility(
                visible = hud.isReloading,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val rProgress = hud.reloadProgress.coerceIn(0f, 1f)
                val rPct = (rProgress * 100f).toInt().coerceIn(0, 100)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(TacticalBg.copy(alpha = 0.86f))
                        .border(1.dp, TacticalAmberBright.copy(alpha = 0.82f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("hud_reload_indicator")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = TacticalAmberBright,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.hud_reloading_weapon, hud.weapon.shortName),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalAmberBright,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                letterSpacing = 0.7.sp
                            )
                        )
                        Text(
                            text = "${"%.1f".format(hud.reloadRemainingSeconds)}s • $rPct%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalBone,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(146.dp)
                            .height(4.5.dp)
                            .clip(RoundedCornerShape(2.5.dp))
                            .background(Color(0xFF0D1114))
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

        // Top-Center: Active Boss Health Bar OR Wave/Stage announcement flash banner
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
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TacticalBg.copy(alpha = 0.85f))
                    .border(1.5.dp, bossColor.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    text = bossName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = bossColor,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.8.sp
                    )
                )
                Box(
                    modifier = Modifier
                        .width(210.dp)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF0E1115))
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
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .alpha(hud.waveBannerAlpha)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalBg.copy(alpha = 0.85f))
                    .border(1.5.dp, TacticalAmber, RoundedCornerShape(8.dp))
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Text(
                    text = banner,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TacticalAmberBright,
                        letterSpacing = 2.sp
                    )
                )
            }
        } else if (hud.waitingForNextWave && hud.currentWaveNumber < hud.totalWaves) {
            val nSecs = hud.nextWaveInSeconds.toInt().coerceAtLeast(0)
            val nmm = (nSecs / 60).toString().padStart(2, '0')
            val nss = (nSecs % 60).toString().padStart(2, '0')
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalBg.copy(alpha = 0.78f))
                    .border(1.dp, TacticalAmber.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "WAVE ${hud.currentWaveNumber + 1} IN $nmm:$nss",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalAmberBright,
                        letterSpacing = 1.6.sp,
                        fontSize = 12.sp
                    )
                )
            }
        }

        val expToast = hud.stage1Exploration
        if (expToast?.discoveryToastText != null && expToast.discoveryToastAlpha > 0.02f && bossName == null) {
            val topPad = if (banner != null && hud.waveBannerAlpha > 0.02f) 46.dp else 6.dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topPad)
                    .alpha(expToast.discoveryToastAlpha)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalBg.copy(alpha = 0.86f))
                    .border(1.5.dp, TacticalCyan, RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 5.dp)
                    .testTag("hud_stage1_discovery_toast")
            ) {
                Text(
                    text = expToast.discoveryToastText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalCyan,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.3.sp,
                        fontSize = 11.sp
                    )
                )
            }
        }

        // Top-Right: Tactical Minimap + Pause control (48dp touch target)
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            IconButton(
                onClick = onPause,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(TacticalBg.copy(alpha = 0.7f))
                    .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
                    .testTag("hud_pause_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Pause,
                    contentDescription = stringResource(R.string.action_pause),
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(24.dp)
                )
            }

            if (com.example.game.StageVisualDefaults.resolve(hud.chapterNumber, hud.stageNumber).useMinimalHud) {
                Stage1TacticalMinimap(
                    hud = hud,
                    graphicsPreset = graphicsPreset,
                    onExpandMap = onExpandMap
                )
            } else {
                TacticalMinimap(hud = hud)
            }
        }
    }
}
