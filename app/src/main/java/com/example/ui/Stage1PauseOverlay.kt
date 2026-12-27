package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalMuted

private fun formatStage1PauseClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mm = (safe / 60).toString().padStart(2, '0')
    val ss = (safe % 60).toString().padStart(2, '0')
    return "$mm:$ss"
}

/**
 * Clean, minimal, icon-first Pause Menu scoped exclusively to Chapter 1 — Stage 1.
 * Keeps RESUME prominent, groups Restart/Stages/Menu/Settings as uniform compact icon buttons,
 * collapses secondary stats into a "Mission Details" drawer, and opens Graphics/Audio/Music/Controls
 * in a dedicated Settings sub-view with a clear Back button.
 */
@Composable
fun Stage1PauseOverlay(
    hud: HudSnapshot,
    graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    adaptivePerformanceEnabled: Boolean = true,
    performanceSnapshot: PerformanceSnapshot? = null,
    musicSettings: MusicSettings = MusicSettings(),
    activeMusicTrack: MusicTrackSpec? = null,
    previewingTrackId: MusicTrackId? = null,
    audioSettings: AudioSettings = AudioSettings(),
    movementMode: MovementControlMode,
    shootingMode: ShootingControlMode,
    onSelectGraphicsPreset: (GraphicsPreset) -> Unit = {},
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
    onPreviewSound: (GameSoundEvent) -> Unit = {},
    onSelectMovementMode: (MovementControlMode) -> Unit,
    onSelectShootingMode: (ShootingControlMode) -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onStages: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showCodex by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showSettings || showCodex) {
        onStopMusicPreview()
        if (showCodex) showCodex = false else showSettings = false
    }

    DisposableEffect(showSettings, showCodex) {
        onDispose {
            if (showSettings || showCodex) {
                onStopMusicPreview()
            }
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x9E080C10))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("stage1_pause_overlay")
    ) {
        val compactHeight = maxHeight < 430.dp
        val isWideSettings = maxWidth >= 560.dp

        if (showCodex) {
            TacticalCodexScreen(onBack = { showCodex = false })
        } else {
            AnimatedContent(
                targetState = showSettings,
                transitionSpec = {
                    (fadeIn(tween(170)) + scaleIn(initialScale = 0.97f, animationSpec = tween(170)))
                        .togetherWith(fadeOut(tween(130)))
                },
                label = "stage1_pause_view_transition"
            ) { inSettings ->
                if (!inSettings) {
                    Stage1PauseMainCard(
                        hud = hud,
                        onResume = {
                            onStopMusicPreview()
                            onResume()
                        },
                        onRestart = {
                            onStopMusicPreview()
                            onRestart()
                        },
                        onStages = {
                            onStopMusicPreview()
                            onStages()
                        },
                        onMenu = {
                            onStopMusicPreview()
                            onMenu()
                        },
                        onOpenSettings = { showSettings = true },
                        onOpenCodex = { showCodex = true }
                    )
                } else {
                    Stage1PauseSettingsCard(
                        isWide = isWideSettings,
                        compactHeight = compactHeight,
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
                        onBack = {
                            onStopMusicPreview()
                            showSettings = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Stage1PauseMainCard(
    hud: HudSnapshot,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onStages: () -> Unit,
    onMenu: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCodex: () -> Unit
) {
    var detailsExpanded by rememberSaveable { mutableStateOf(false) }
    val cardBg = Color(0xE60D1216)
    val cardBorder = Color(0x5CE2E8F0)
    val secsLeft = hud.stageTimeRemainingSeconds.toInt().coerceAtLeast(0)
    val timeText = formatStage1PauseClock(secsLeft)
    val timerDesc = stringResource(R.string.hud_timer_desc, timeText)
    val progressDesc = stringResource(R.string.hud_objective_desc, hud.missionTitle, hud.missionProgressText)

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .widthIn(min = 300.dp, max = 420.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(0.9.dp, cardBorder, RoundedCornerShape(14.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("stage1_pause_card")
    ) {
        // Minimal Header: Clear "PAUSED" title + Essential Time & Progress
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.pause_title_minimal),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TacticalBone,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.0.sp
                    )
                )
                Rhd2DHeaderBadge(testTag = "pause_brand_badge")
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("pause_essential_progress")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = timerDesc }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = TacticalMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = timeText,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TacticalBone,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(14.dp)
                        .background(cardBorder)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = progressDesc }
                ) {
                    Icon(
                        imageVector = Icons.Filled.TrackChanges,
                        contentDescription = null,
                        tint = TacticalCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = hud.missionProgressText,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TacticalCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        // Primary CTA: Prominent Amber RESUME Button
        Button(
            onClick = onResume,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TacticalAmber,
                contentColor = TacticalBg
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("resume_button")
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_resume),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp
                )
            )
        }

        // Compact Icon-First Secondary Action Bar (Restart, Stages, Menu, Settings, Codex)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            PauseIconActionButton(
                icon = Icons.Filled.Refresh,
                label = stringResource(R.string.pause_action_restart_short),
                contentDescriptionText = stringResource(R.string.pause_restart_desc),
                onClick = onRestart,
                testTag = "restart_button",
                modifier = Modifier.weight(1f)
            )
            PauseIconActionButton(
                icon = Icons.Filled.GridView,
                label = stringResource(R.string.pause_action_stages_short),
                contentDescriptionText = stringResource(R.string.pause_stages_desc),
                onClick = onStages,
                testTag = "pause_stages_button",
                modifier = Modifier.weight(1f)
            )
            PauseIconActionButton(
                icon = Icons.Filled.Home,
                label = stringResource(R.string.pause_action_menu_short),
                contentDescriptionText = stringResource(R.string.pause_menu_desc),
                onClick = onMenu,
                testTag = "pause_menu_button",
                modifier = Modifier.weight(1f)
            )
            PauseIconActionButton(
                icon = Icons.Filled.Tune,
                label = stringResource(R.string.pause_action_settings_short),
                contentDescriptionText = stringResource(R.string.pause_settings_desc),
                onClick = onOpenSettings,
                testTag = "pause_settings_button",
                modifier = Modifier.weight(1f)
            )
            PauseIconActionButton(
                icon = Icons.Filled.Info,
                label = "CODEX",
                contentDescriptionText = "Tactical Enemy Codex",
                onClick = onOpenCodex,
                testTag = "pause_codex_button",
                modifier = Modifier.weight(1f)
            )
        }

        // Collapsible Mission Details Toggle & Secondary Statistics Drawer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x7312181F))
                .border(0.8.dp, Color(0x3BE2E8F0), RoundedCornerShape(10.dp))
        ) {
            val toggleDesc = stringResource(R.string.pause_mission_details_toggle_desc)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(
                        role = Role.Button,
                        onClick = { detailsExpanded = !detailsExpanded }
                    )
                    .semantics(mergeDescendants = true) { contentDescription = toggleDesc }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("pause_mission_details_toggle")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = TacticalCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.pause_mission_details),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TacticalBone,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp
                        )
                    )
                }
                Icon(
                    imageVector = if (detailsExpanded) {
                        Icons.Filled.KeyboardArrowUp
                    } else {
                        Icons.Filled.KeyboardArrowDown
                    },
                    contentDescription = null,
                    tint = TacticalMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(
                visible = detailsExpanded,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(120))
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                        .testTag("pause_secondary_stats")
                ) {
                    HorizontalDivider(color = Color(0x2EE2E8F0))

                    Text(
                        text = "${hud.missionTitle}: ${hud.missionObjectivePrompt}",
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TacticalMuted,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp
                        )
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PauseDetailStatItem(
                            icon = Icons.Filled.EmojiEvents,
                            label = stringResource(R.string.label_score),
                            value = hud.score.toString(),
                            accent = TacticalBone,
                            modifier = Modifier.weight(1f)
                        )
                        PauseDetailStatItem(
                            icon = Icons.Filled.Groups,
                            label = stringResource(R.string.label_kills),
                            value = "${hud.kills} • ${hud.accuracyPercent}%",
                            accent = TacticalEmerald,
                            modifier = Modifier.weight(1.1f)
                        )
                        PauseDetailStatItem(
                            icon = Icons.Filled.MonetizationOn,
                            label = stringResource(R.string.pause_credits_label),
                            value = "+${hud.earnedCredits}",
                            accent = TacticalAmberBright,
                            modifier = Modifier.weight(0.9f)
                        )
                        hud.stage1Exploration?.let { exp ->
                            PauseDetailStatItem(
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
        }
    }
}

@Composable
private fun PauseIconActionButton(
    icon: ImageVector,
    label: String,
    contentDescriptionText: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pause_icon_btn_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(10.dp))
            .background(if (pressed) Color(0xCC1E2832) else Color(0x8C151C23))
            .border(0.9.dp, Color(0x47E2E8F0), RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = TacticalBone),
                role = Role.Button,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) { contentDescription = contentDescriptionText }
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TacticalBone,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        )
    }
}

@Composable
private fun PauseDetailStatItem(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0x880B0F13))
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalMuted,
                    fontSize = 7.5.sp,
                    letterSpacing = 0.4.sp
                )
            )
        }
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

@Composable
private fun Stage1PauseSettingsCard(
    isWide: Boolean,
    compactHeight: Boolean,
    graphicsPreset: GraphicsPreset,
    adaptivePerformanceEnabled: Boolean,
    performanceSnapshot: PerformanceSnapshot?,
    musicSettings: MusicSettings,
    activeMusicTrack: MusicTrackSpec?,
    previewingTrackId: MusicTrackId?,
    audioSettings: AudioSettings,
    movementMode: MovementControlMode,
    shootingMode: ShootingControlMode,
    onSelectGraphicsPreset: (GraphicsPreset) -> Unit,
    onToggleAdaptivePerformance: (Boolean) -> Unit,
    onSelectMusicMode: (MusicPlaybackMode) -> Unit,
    onSelectMusicTrack: (MusicTrackId) -> Unit,
    onSkipNextRandomMusic: () -> Unit,
    onToggleMusicPreview: (MusicTrackSpec) -> Unit,
    onStopMusicPreview: () -> Unit,
    onSetMasterVolume: (Float) -> Unit,
    onSetMusicVolume: (Float) -> Unit,
    onSetChannelVolume: (GameSoundEvent, Float) -> Unit,
    onResetAudioDefaults: () -> Unit,
    onPreviewSound: (GameSoundEvent) -> Unit,
    onSelectMovementMode: (MovementControlMode) -> Unit,
    onSelectShootingMode: (ShootingControlMode) -> Unit,
    onBack: () -> Unit
) {
    var activeTab by rememberSaveable { mutableStateOf(SettingsModalTab.GRAPHICS) }
    val cardBg = Color(0xEB0D1216)
    val cardBorder = Color(0x5CE2E8F0)

    Column(
        modifier = Modifier
            .widthIn(min = 310.dp, max = 680.dp)
            .fillMaxWidth()
            .fillMaxHeight(if (compactHeight) 0.94f else 0.86f)
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(0.9.dp, cardBorder, RoundedCornerShape(14.dp))
            .testTag("stage1_pause_settings_view")
    ) {
        // Header with Clear Back Button + Title
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            val backDesc = stringResource(R.string.pause_settings_back_desc)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0x8C151C23))
                    .border(0.9.dp, cardBorder, RoundedCornerShape(9.dp))
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics(mergeDescendants = true) { contentDescription = backDesc }
                    .padding(horizontal = 12.dp)
                    .testTag("pause_settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = TacticalBone,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.action_back),
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            Text(
                text = stringResource(R.string.pause_settings_title),
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TacticalBone,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.8.sp
                )
            )
        }

        // Icon-first 4-Tab Selector: Graphics, Audio, Music, Controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 8.dp)
        ) {
            Stage1SettingsTabButton(
                icon = Icons.Filled.AutoAwesome,
                label = stringResource(R.string.pause_settings_tab_graphics),
                selected = activeTab == SettingsModalTab.GRAPHICS,
                accent = graphicsPreset.accentColor(),
                onClick = { activeTab = SettingsModalTab.GRAPHICS },
                testTag = "stage1_settings_tab_graphics",
                modifier = Modifier.weight(1f)
            )
            Stage1SettingsTabButton(
                icon = Icons.Filled.GraphicEq,
                label = stringResource(R.string.pause_settings_tab_audio),
                selected = activeTab == SettingsModalTab.AUDIO,
                accent = TacticalEmerald,
                onClick = { activeTab = SettingsModalTab.AUDIO },
                testTag = "stage1_settings_tab_audio",
                modifier = Modifier.weight(1f)
            )
            Stage1SettingsTabButton(
                icon = Icons.Filled.LibraryMusic,
                label = stringResource(R.string.pause_settings_tab_music),
                selected = activeTab == SettingsModalTab.MUSIC,
                accent = TacticalCyan,
                onClick = { activeTab = SettingsModalTab.MUSIC },
                testTag = "stage1_settings_tab_music",
                modifier = Modifier.weight(1f)
            )
            Stage1SettingsTabButton(
                icon = Icons.Filled.SportsEsports,
                label = stringResource(R.string.pause_settings_tab_controls),
                selected = activeTab == SettingsModalTab.CONTROLS,
                accent = TacticalAmberBright,
                onClick = { activeTab = SettingsModalTab.CONTROLS },
                testTag = "stage1_settings_tab_controls",
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (activeTab) {
                SettingsModalTab.GRAPHICS -> GraphicsTabContent(
                    selectedPreset = graphicsPreset,
                    isWide = isWide,
                    adaptivePerformanceEnabled = adaptivePerformanceEnabled,
                    performanceSnapshot = performanceSnapshot,
                    onSelectPreset = onSelectGraphicsPreset,
                    onToggleAdaptivePerformance = onToggleAdaptivePerformance
                )

                SettingsModalTab.AUDIO -> AudioTabContent(
                    audioSettings = audioSettings,
                    activeTrackTitle = activeMusicTrack?.title ?: "Aphelion",
                    isWide = isWide,
                    onSetMasterVolume = onSetMasterVolume,
                    onSetMusicVolume = onSetMusicVolume,
                    onSetChannelVolume = onSetChannelVolume,
                    onResetAudioDefaults = onResetAudioDefaults,
                    onPreviewSound = onPreviewSound
                )

                SettingsModalTab.MUSIC -> MusicTabContent(
                    musicSettings = musicSettings,
                    activeTrack = activeMusicTrack,
                    previewingTrackId = previewingTrackId,
                    audioSettings = audioSettings,
                    isWide = isWide,
                    onSelectMode = onSelectMusicMode,
                    onSelectTrack = onSelectMusicTrack,
                    onTogglePreview = onToggleMusicPreview,
                    onStopPreview = onStopMusicPreview,
                    onSkipNextRandom = onSkipNextRandomMusic
                )

                SettingsModalTab.CONTROLS -> ControlsTabContent(
                    movementMode = movementMode,
                    shootingMode = shootingMode,
                    onSelectMovementMode = onSelectMovementMode,
                    onSelectShootingMode = onSelectShootingMode
                )
            }
        }
    }
}

@Composable
private fun Stage1SettingsTabButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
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
            .background(if (selected) accent.copy(alpha = 0.18f) else Color(0x7312181F))
            .border(
                width = if (selected) 1.2.dp else 0.8.dp,
                color = if (selected) accent else Color(0x40E2E8F0),
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accent else TacticalMuted,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (selected) TacticalBone else TacticalMuted,
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        )
    }
}
