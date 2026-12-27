package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.game.AudioSettings
import com.example.game.GameSoundEvent
import com.example.game.GraphicsPreset
import com.example.game.HudSnapshot
import com.example.game.MovementControlMode
import com.example.game.MusicPlaybackMode
import com.example.game.MusicSettings
import com.example.game.MusicTrackId
import com.example.game.MusicTrackSpec
import com.example.game.PerformanceSnapshot
import com.example.game.ShootingControlMode
import com.example.ui.theme.*
import kotlin.math.roundToInt

private fun formatOverlayClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mm = (safe / 60).toString().padStart(2, '0')
    val ss = (safe % 60).toString().padStart(2, '0')
    return "$mm:$ss"
}

@Composable
fun PauseOverlay(
    hud: HudSnapshot,
    graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    audioSettings: AudioSettings = AudioSettings(),
    activeMusicTitle: String = "Aphelion",
    movementMode: MovementControlMode,
    shootingMode: ShootingControlMode,
    onSelectGraphicsPreset: (GraphicsPreset) -> Unit = {},
    onSelectMovementMode: (MovementControlMode) -> Unit,
    onSelectShootingMode: (ShootingControlMode) -> Unit,
    onOpenMusicSettings: () -> Unit = {},
    onOpenAudioMixer: () -> Unit = {},
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onStages: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
    adaptivePerformanceEnabled: Boolean = true,
    performanceSnapshot: PerformanceSnapshot? = null,
    musicSettings: MusicSettings = MusicSettings(),
    activeMusicTrack: MusicTrackSpec? = null,
    previewingTrackId: MusicTrackId? = null,
    onToggleAdaptivePerformance: (Boolean) -> Unit = {},
    onSelectMusicMode: (MusicPlaybackMode) -> Unit = {},
    onSelectMusicTrack: (MusicTrackId) -> Unit = {},
    onSkipNextRandomMusic: () -> Unit = {},
    onToggleMusicPreview: (MusicTrackSpec) -> Unit = {},
    onStopMusicPreview: () -> Unit = {},
    onSetMasterVolume: (Float) -> Unit = {},
    onSetMusicVolume: (Float) -> Unit = {},
    onSetChannelVolume: (GameSoundEvent, Float) -> Unit = { _, _ -> },
    onResetAudioDefaults: () -> Unit = {},
    onPreviewSound: (GameSoundEvent) -> Unit = {}
) {
    if (com.example.game.StageVisualDefaults.resolve(hud.chapterNumber, hud.stageNumber).useMinimalPauseMenu) {
        Stage1PauseOverlay(
            hud = hud,
            graphicsPreset = graphicsPreset,
            adaptivePerformanceEnabled = adaptivePerformanceEnabled,
            performanceSnapshot = performanceSnapshot,
            musicSettings = musicSettings,
            activeMusicTrack = activeMusicTrack,
            previewingTrackId = previewingTrackId,
            audioSettings = audioSettings,
            movementMode = movementMode,
            shootingMode = shootingMode,
            onSelectGraphicsPreset = onSelectGraphicsPreset,
            onToggleAdaptivePerformance = onToggleAdaptivePerformance,
            onSelectMusicMode = onSelectMusicMode,
            onSelectMusicTrack = onSelectMusicTrack,
            onSkipNextRandomMusic = onSkipNextRandomMusic,
            onToggleMusicPreview = onToggleMusicPreview,
            onStopMusicPreview = onStopMusicPreview,
            onSetMasterVolume = onSetMasterVolume,
            onSetMusicVolume = onSetMusicVolume,
            onSetChannelVolume = onSetChannelVolume,
            onResetAudioDefaults = onResetAudioDefaults,
            onPreviewSound = onPreviewSound,
            onSelectMovementMode = onSelectMovementMode,
            onSelectShootingMode = onSelectShootingMode,
            onResume = onResume,
            onRestart = onRestart,
            onStages = onStages,
            onMenu = onMenu,
            modifier = modifier
        )
    } else {
        LegacyPauseOverlay(
            hud = hud,
            graphicsPreset = graphicsPreset,
            audioSettings = audioSettings,
            activeMusicTitle = activeMusicTitle,
            movementMode = movementMode,
            shootingMode = shootingMode,
            onSelectGraphicsPreset = onSelectGraphicsPreset,
            onSelectMovementMode = onSelectMovementMode,
            onSelectShootingMode = onSelectShootingMode,
            onOpenMusicSettings = onOpenMusicSettings,
            onOpenAudioMixer = onOpenAudioMixer,
            onResume = onResume,
            onRestart = onRestart,
            onStages = onStages,
            onMenu = onMenu,
            modifier = modifier
        )
    }
}

@Composable
fun LegacyPauseOverlay(
    hud: HudSnapshot,
    graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    audioSettings: AudioSettings = AudioSettings(),
    activeMusicTitle: String = "Aphelion",
    movementMode: MovementControlMode,
    shootingMode: ShootingControlMode,
    onSelectGraphicsPreset: (GraphicsPreset) -> Unit = {},
    onSelectMovementMode: (MovementControlMode) -> Unit,
    onSelectShootingMode: (ShootingControlMode) -> Unit,
    onOpenMusicSettings: () -> Unit = {},
    onOpenAudioMixer: () -> Unit = {},
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onStages: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val secsLeft = hud.stageTimeRemainingSeconds.toInt().coerceAtLeast(0)
    val totalSecs = hud.stageDurationSeconds.toInt().coerceAtLeast(1)

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xC2090D11))
            .windowInsetsPadding(WindowInsets.displayCutout)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        val isWideLayout = maxWidth >= 560.dp

        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = if (isWideLayout) 620.dp else 430.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xF5181F26),
                            Color(0xF710151A)
                        )
                    )
                )
                .border(1.dp, TacticalBorder.copy(alpha = 0.9f), RoundedCornerShape(14.dp))
                .verticalScroll(rememberScrollState())
        ) {
            // Subtle accent top hairline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                TacticalAmberBright.copy(alpha = 0.9f),
                                TacticalAmber.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 10.dp)
            ) {
                // Compact Header Strip: Title + Stage Chip + Live Telemetry
                if (isWideLayout) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PauseHeaderTitle(
                            chapterNumber = hud.chapterNumber,
                            stageNumber = hud.stageNumber,
                            isSandboxTestRun = hud.isSandboxTestRun
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PauseTelemetryPill(
                                icon = Icons.Filled.Schedule,
                                label = stringResource(R.string.pause_stage_time),
                                value = "${formatOverlayClock(secsLeft)}/${formatOverlayClock(totalSecs)}",
                                valueColor = TacticalBone
                            )
                            PauseTelemetryPill(
                                icon = Icons.Filled.Groups,
                                label = stringResource(R.string.pause_enemies_left),
                                value = "${hud.stageEnemiesRemaining} (W${hud.currentWaveNumber}:${hud.waveEnemiesRemaining})",
                                valueColor = TacticalAmberBright
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PauseHeaderTitle(
                            chapterNumber = hud.chapterNumber,
                            stageNumber = hud.stageNumber,
                            isSandboxTestRun = hud.isSandboxTestRun
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            PauseTelemetryPill(
                                icon = Icons.Filled.Schedule,
                                label = stringResource(R.string.pause_stage_time),
                                value = "${formatOverlayClock(secsLeft)}/${formatOverlayClock(totalSecs)}",
                                valueColor = TacticalBone,
                                modifier = Modifier.weight(1f)
                            )
                            PauseTelemetryPill(
                                icon = Icons.Filled.Groups,
                                label = stringResource(R.string.pause_enemies_left),
                                value = "${hud.stageEnemiesRemaining} (W${hud.currentWaveNumber}:${hud.waveEnemiesRemaining})",
                                valueColor = TacticalAmberBright,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Compact Secondary Stats & Mission Brief (Score, Credits, Kills/Accuracy, Recon, Objective)
                PauseSecondaryStatsStrip(hud = hud)

                HorizontalDivider(color = TacticalBorder.copy(alpha = 0.55f))

                if (isWideLayout) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            PauseMissionCategoryCard(
                                onResume = onResume,
                                onRestart = onRestart,
                                onStages = onStages,
                                onMenu = onMenu
                            )
                        }

                        PauseSettingsCategoryCard(
                            graphicsPreset = graphicsPreset,
                            audioSettings = audioSettings,
                            activeMusicTitle = activeMusicTitle,
                            movementMode = movementMode,
                            shootingMode = shootingMode,
                            onSelectGraphicsPreset = onSelectGraphicsPreset,
                            onOpenMusicSettings = onOpenMusicSettings,
                            onOpenAudioMixer = onOpenAudioMixer,
                            onSelectMovementMode = onSelectMovementMode,
                            onSelectShootingMode = onSelectShootingMode,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PauseMissionCategoryCard(
                            onResume = onResume,
                            onRestart = onRestart,
                            onStages = onStages,
                            onMenu = onMenu
                        )
                        PauseSettingsCategoryCard(
                            graphicsPreset = graphicsPreset,
                            audioSettings = audioSettings,
                            activeMusicTitle = activeMusicTitle,
                            movementMode = movementMode,
                            shootingMode = shootingMode,
                            onSelectGraphicsPreset = onSelectGraphicsPreset,
                            onOpenMusicSettings = onOpenMusicSettings,
                            onOpenAudioMixer = onOpenAudioMixer,
                            onSelectMovementMode = onSelectMovementMode,
                            onSelectShootingMode = onSelectShootingMode
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PauseHeaderTitle(
    chapterNumber: Int,
    stageNumber: Int,
    isSandboxTestRun: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.status_paused),
            style = MaterialTheme.typography.headlineSmall.copy(
                color = TacticalAmberBright,
                fontSize = 17.sp,
                letterSpacing = 1.6.sp
            )
        )
        Rhd2DHeaderBadge(testTag = "legacy_pause_brand_badge")
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(TacticalAmber.copy(alpha = 0.16f))
                .border(0.8.dp, TacticalAmber.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = "CH $chapterNumber • S$stageNumber",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalAmberBright,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp
                )
            )
        }
        if (isSandboxTestRun) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(TacticalCyan.copy(alpha = 0.16f))
                    .border(0.8.dp, TacticalCyan.copy(alpha = 0.72f), RoundedCornerShape(5.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("test_run_badge")
            ) {
                Text(
                    text = stringResource(R.string.test_run_badge),
                    maxLines = 1,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalCyan,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun PauseTelemetryPill(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xB80B0F13))
            .border(0.8.dp, TacticalBorder.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TacticalMuted,
            modifier = Modifier.size(12.dp)
        )
        Column {
            Text(
                text = label,
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalMuted,
                    fontSize = 7.5.sp,
                    letterSpacing = 0.6.sp
                )
            )
            Text(
                text = value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = valueColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
private fun PauseSecondaryStatsStrip(hud: HudSnapshot) {
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x940B0F13))
            .border(0.8.dp, TacticalBorder.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp, vertical = 6.dp)
            .testTag("pause_secondary_stats")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Filled.TrackChanges,
                contentDescription = null,
                tint = TacticalCyan,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "${hud.missionTitle}: ${hud.missionObjectivePrompt}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalBone,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = hud.missionProgressText,
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalCyan,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            PauseMiniStatChip(
                icon = Icons.Filled.EmojiEvents,
                label = stringResource(R.string.label_score),
                value = hud.score.toString(),
                accent = TacticalBone,
                modifier = Modifier.weight(1f)
            )
            PauseMiniStatChip(
                icon = Icons.Filled.Groups,
                label = stringResource(R.string.label_kills),
                value = "${hud.kills} • ${hud.accuracyPercent}%",
                accent = TacticalEmerald,
                modifier = Modifier.weight(1.1f)
            )
            PauseMiniStatChip(
                icon = Icons.Filled.MonetizationOn,
                label = stringResource(R.string.pause_credits_label),
                value = "+${hud.earnedCredits}",
                accent = TacticalAmberBright,
                modifier = Modifier.weight(0.9f)
            )
            hud.stage1Exploration?.let { exp ->
                PauseMiniStatChip(
                    icon = Icons.Filled.Explore,
                    label = stringResource(R.string.pause_recon_label),
                    value = "${exp.discoveredCount}/${exp.totalSectors} (${exp.exploredPercent}%)",
                    accent = TacticalCyan,
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

@Composable
private fun PauseMiniStatChip(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xA60E1318))
            .border(0.6.dp, TacticalBorder.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(11.dp)
        )
        Column {
            Text(
                text = label,
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalMuted,
                    fontSize = 7.sp,
                    letterSpacing = 0.5.sp
                )
            )
            Text(
                text = value,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
private fun PauseCategoryCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x880B0F13))
            .border(0.8.dp, TacticalBorder.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .padding(9.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accentColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            )
        }
        content()
    }
}

@Composable
private fun PauseMissionCategoryCard(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onStages: () -> Unit,
    onMenu: () -> Unit
) {
    PauseCategoryCard(
        title = stringResource(R.string.pause_cat_mission),
        icon = Icons.Filled.Flag,
        accentColor = TacticalAmberBright
    ) {
        Button(
            onClick = onResume,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = TacticalBg),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("resume_button")
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.action_resume),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.3.sp, fontSize = 12.sp)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onRestart,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("restart_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.action_restart),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                )
            }

            OutlinedButton(
                onClick = onStages,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("pause_stages_button")
            ) {
                Icon(Icons.Filled.GridView, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.action_stages),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                )
            }

            OutlinedButton(
                onClick = onMenu,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                border = BorderStroke(1.dp, TacticalBorder),
                modifier = Modifier
                    .weight(1.05f)
                    .heightIn(min = 48.dp)
                    .testTag("pause_menu_button")
            ) {
                Icon(Icons.Filled.Home, contentDescription = null, tint = TacticalMuted, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.action_menu),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = TacticalBone.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                )
            }
        }
    }
}

@Composable
private fun PauseSettingsCategoryCard(
    graphicsPreset: GraphicsPreset,
    audioSettings: AudioSettings,
    activeMusicTitle: String,
    movementMode: MovementControlMode,
    shootingMode: ShootingControlMode,
    onSelectGraphicsPreset: (GraphicsPreset) -> Unit,
    onOpenMusicSettings: () -> Unit,
    onOpenAudioMixer: () -> Unit,
    onSelectMovementMode: (MovementControlMode) -> Unit,
    onSelectShootingMode: (ShootingControlMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val masterPct = (audioSettings.masterVolume.coerceIn(0f, 1f) * 100f).roundToInt()
    val audioActive = audioSettings.isAudioAudible()

    PauseCategoryCard(
        title = stringResource(R.string.pause_cat_settings),
        icon = Icons.Filled.Tune,
        accentColor = TacticalBone,
        modifier = modifier
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onOpenMusicSettings,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 6.dp),
                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = TacticalCyan.copy(alpha = 0.11f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("pause_music_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.LibraryMusic,
                    contentDescription = activeMusicTitle,
                    tint = TacticalCyan,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.action_music),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = TacticalBone,
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp, fontSize = 9.5.sp)
                )
            }

            OutlinedButton(
                onClick = onOpenAudioMixer,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 6.dp),
                border = BorderStroke(1.dp, if (audioActive) TacticalAmber.copy(alpha = 0.65f) else TacticalBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = TacticalAmber.copy(alpha = 0.12f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("pause_audio_mixer_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${stringResource(R.string.action_audio)} $masterPct%",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = TacticalAmberBright,
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp, fontSize = 9.5.sp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = stringResource(R.string.pause_graphics_label),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalMuted,
                    fontSize = 8.sp,
                    letterSpacing = 0.8.sp
                )
            )
            GraphicsPresetSelector(
                selectedPreset = graphicsPreset,
                onSelectPreset = onSelectGraphicsPreset,
                tagPrefix = "pause_graphics"
            )
        }

        ControlSettingsSelector(
            movementMode = movementMode,
            shootingMode = shootingMode,
            onSelectMovementMode = onSelectMovementMode,
            onSelectShootingMode = onSelectShootingMode
        )
    }
}

@Composable
fun GameOverOverlay(
    hud: HudSnapshot,
    onOpenStore: () -> Unit,
    onOpenEquipment: () -> Unit,
    onRedeploy: () -> Unit,
    onStages: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xC6100C0C))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 440.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xF6171C22))
                .border(1.dp, TacticalCrimson.copy(alpha = 0.68f), RoundedCornerShape(14.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(TacticalCrimson, TacticalAmber.copy(alpha = 0.35f), Color.Transparent)
                        )
                    )
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp)
            ) {
                if (hud.isNewBest) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(TacticalAmber.copy(alpha = 0.18f))
                            .border(0.8.dp, TacticalAmber, RoundedCornerShape(20.dp))
                            .padding(horizontal = 9.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = TacticalAmberBright,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.label_new_best),
                            style = MaterialTheme.typography.labelSmall.copy(color = TacticalAmberBright, fontSize = 8.5.sp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when (hud.failureReason) {
                            "TIME EXPIRED" -> "TIME EXPIRED"
                            "HVTs ESCAPED" -> "HVTs ESCAPED"
                            else -> stringResource(R.string.status_game_over)
                        },
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = TacticalCrimson,
                            fontSize = 23.sp,
                            letterSpacing = 1.6.sp
                        )
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(TacticalBg)
                            .border(0.8.dp, TacticalBorder, RoundedCornerShape(5.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "CH ${hud.chapterNumber} • S${hud.stageNumber}",
                            style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 8.5.sp)
                        )
                    }
                    if (hud.isSandboxTestRun) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(TacticalCyan.copy(alpha = 0.16f))
                                .border(0.8.dp, TacticalCyan.copy(alpha = 0.72f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("test_run_badge")
                        ) {
                            Text(
                                text = stringResource(R.string.test_run_badge),
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalCyan,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val left = hud.stageTimeRemainingSeconds.toInt().coerceAtLeast(0)
                    val total = hud.stageDurationSeconds.toInt().coerceAtLeast(1)
                    StatChip("EARNED", "+${hud.earnedCredits}", TacticalAmberBright, Modifier.weight(0.95f))
                    if (hud.earnedGearCount > 0) {
                        StatChip("GEAR", "+${hud.earnedGearCount}", Color(0xFFC084FC), Modifier.weight(0.8f))
                    }
                    StatChip("TIME", "${formatOverlayClock(left)}/${formatOverlayClock(total)}", TacticalCyan, Modifier.weight(1.15f))
                    StatChip("LEFT", "${hud.stageEnemiesRemaining}", TacticalBone, Modifier.weight(0.8f))
                    StatChip(stringResource(R.string.label_kills), hud.kills.toString(), TacticalEmerald, Modifier.weight(0.8f))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onOpenStore,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.72f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("gameover_store_button")
                    ) {
                        Icon(Icons.Filled.Storefront, contentDescription = null, tint = TacticalAmberBright, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(stringResource(R.string.action_store), maxLines = 1, color = TacticalAmberBright, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                    }

                    OutlinedButton(
                        onClick = onOpenEquipment,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.72f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("gameover_equipment_button")
                    ) {
                        Icon(Icons.Filled.Checkroom, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(stringResource(R.string.action_equipment), maxLines = 1, color = TacticalCyan, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                    }

                    OutlinedButton(
                        onClick = onStages,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                            .testTag("gameover_stages_button")
                    ) {
                        Icon(Icons.Filled.GridView, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(stringResource(R.string.action_stages), maxLines = 1, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onMenu,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier
                            .weight(0.7f)
                            .heightIn(min = 48.dp)
                            .testTag("gameover_menu_button")
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = stringResource(R.string.action_menu), modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(stringResource(R.string.action_menu), maxLines = 1, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp))
                    }

                    Button(
                        onClick = onRedeploy,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = TacticalBg),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("redeploy_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_redeploy), maxLines = 1, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xB80B0F13))
            .border(0.8.dp, TacticalBorder.copy(alpha = 0.72f), RoundedCornerShape(7.dp))
            .padding(vertical = 5.dp, horizontal = 4.dp)
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 7.5.sp)
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium.copy(
                color = valueColor,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp
            )
        )
    }
}
