package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.game.AppVersionInfo
import com.example.game.AudioSettings
import com.example.game.GameSoundEvent
import com.example.game.GraphicsPreset
import com.example.game.MovementControlMode
import com.example.game.PerformanceSnapshot
import com.example.game.MusicPlaybackMode
import com.example.game.MusicSettings
import com.example.game.MusicTrackId
import com.example.game.MusicTrackSpec
import com.example.game.ShootingControlMode
import com.example.game.SoundCatalog
import com.example.game.SoundCategory
import com.example.game.SoundChannelDescriptor
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSurface
import kotlin.math.roundToInt

enum class SettingsModalTab(val label: String) {
    GRAPHICS("GRAPHICS"),
    MUSIC("MUSIC"),
    AUDIO("AUDIO"),
    CONTROLS("CONTROLS")
}

fun GraphicsPreset.accentColor(): Color = when (this) {
    GraphicsPreset.LOW -> TacticalMuted
    GraphicsPreset.MEDIUM -> TacticalEmerald
    GraphicsPreset.HIGH -> TacticalAmberBright
    GraphicsPreset.ULTRA -> TacticalCyan
}

/**
 * Compact 4-option Graphics Preset segmented selector usable on Home Settings card & Pause Menu.
 */
@Composable
fun GraphicsPresetSelector(
    selectedPreset: GraphicsPreset,
    onSelectPreset: (GraphicsPreset) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0x990A0E12))
            .border(1.dp, TacticalBorder.copy(alpha = 0.6f), RoundedCornerShape(9.dp))
            .padding(3.dp)
    ) {
        GraphicsPreset.entries.forEach { preset ->
            val selected = preset == selectedPreset
            val accent = preset.accentColor()
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) accent.copy(alpha = 0.22f) else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) accent else Color.Transparent,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable { onSelectPreset(preset) }
                    .padding(horizontal = 4.dp)
                    .testTag("${tagPrefix}_${preset.name.lowercase()}")
            ) {
                Text(
                    text = preset.shortLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (selected) accent else TacticalMuted,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 10.sp,
                        letterSpacing = 0.9.sp
                    )
                )
            }
        }
    }
}

/**
 * Full-screen tactical System Settings modal featuring Graphics Presets,
 * Music Selection & Licensing, Slider-Only Individual Audio Mixer,
 * and Movement / Shooting Controls.
 */
@Composable
fun SystemSettingsModal(
    initialTab: SettingsModalTab,
    graphicsPreset: GraphicsPreset,
    musicSettings: MusicSettings,
    activeMusicTrack: MusicTrackSpec?,
    previewingTrackId: MusicTrackId?,
    audioSettings: AudioSettings,
    movementMode: MovementControlMode,
    shootingMode: ShootingControlMode,
    onSelectGraphicsPreset: (GraphicsPreset) -> Unit,
    onSelectMusicMode: (MusicPlaybackMode) -> Unit,
    onSelectMusicTrack: (MusicTrackId) -> Unit,
    onToggleMusicPreview: (MusicTrackSpec) -> Unit,
    onStopMusicPreview: () -> Unit,
    onSetMasterVolume: (Float) -> Unit,
    onSetMusicVolume: (Float) -> Unit,
    onSetChannelVolume: (GameSoundEvent, Float) -> Unit,
    onResetAudioDefaults: () -> Unit,
    onPreviewSound: (GameSoundEvent) -> Unit,
    onSelectMovementMode: (MovementControlMode) -> Unit,
    onSelectShootingMode: (ShootingControlMode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onSkipNextRandomMusic: () -> Unit = {},
    adaptivePerformanceEnabled: Boolean = true,
    performanceSnapshot: PerformanceSnapshot? = null,
    onToggleAdaptivePerformance: (Boolean) -> Unit = {}
) {
    var activeTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xCE080C10))
            .clickable(onClick = onDismiss)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        val isWide = maxWidth >= 560.dp

        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 780.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFA171E26), Color(0xFA0F141A))
                    )
                )
                .border(1.dp, TacticalAmber.copy(alpha = 0.58f), RoundedCornerShape(14.dp))
                .clickable(enabled = false, onClick = {})
                .testTag("system_settings_modal")
        ) {
            // Top accent hairline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                TacticalAmberBright,
                                TacticalCyan.copy(alpha = 0.65f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Header bar with Title + Tabs + Close button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 6.dp)
            ) {
                Column(modifier = Modifier.weight(0.35f, fill = false)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_modal_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TacticalAmberBright,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp,
                                fontSize = 14.5.sp
                            )
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(TacticalAmber.copy(alpha = 0.14f))
                                .border(0.8.dp, TacticalAmber.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                .testTag("settings_version_badge")
                        ) {
                            Text(
                                text = AppVersionInfo.displayTag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalAmberBright,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.settings_modal_subtitle),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalMuted,
                            fontSize = 8.sp,
                            letterSpacing = 0.8.sp
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                ) {
                    SettingsTabChip(
                        tab = SettingsModalTab.GRAPHICS,
                        icon = Icons.Filled.AutoAwesome,
                        selected = activeTab == SettingsModalTab.GRAPHICS,
                        accent = graphicsPreset.accentColor(),
                        onClick = { activeTab = SettingsModalTab.GRAPHICS },
                        testTag = "settings_tab_graphics"
                    )
                    SettingsTabChip(
                        tab = SettingsModalTab.MUSIC,
                        icon = Icons.Filled.LibraryMusic,
                        selected = activeTab == SettingsModalTab.MUSIC,
                        accent = TacticalCyan,
                        onClick = { activeTab = SettingsModalTab.MUSIC },
                        testTag = "settings_tab_music"
                    )
                    SettingsTabChip(
                        tab = SettingsModalTab.AUDIO,
                        icon = Icons.Filled.GraphicEq,
                        selected = activeTab == SettingsModalTab.AUDIO,
                        accent = TacticalEmerald,
                        onClick = { activeTab = SettingsModalTab.AUDIO },
                        testTag = "settings_tab_audio"
                    )
                    SettingsTabChip(
                        tab = SettingsModalTab.CONTROLS,
                        icon = Icons.Filled.SportsEsports,
                        selected = activeTab == SettingsModalTab.CONTROLS,
                        accent = TacticalAmber,
                        onClick = { activeTab = SettingsModalTab.CONTROLS },
                        testTag = "settings_tab_controls"
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_done),
                        tint = TacticalBone,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))

            // Scrollable Tab Body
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

                    SettingsModalTab.CONTROLS -> ControlsTabContent(
                        movementMode = movementMode,
                        shootingMode = shootingMode,
                        onSelectMovementMode = onSelectMovementMode,
                        onSelectShootingMode = onSelectShootingMode
                    )
                }
            }

            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.5f))

            // Bottom Footer Strip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                val audibleSfxCount = GameSoundEvent.entries.count { audioSettings.isChannelAudible(it) }
                Text(
                    text = when (activeTab) {
                        SettingsModalTab.GRAPHICS -> graphicsPreset.displayName
                        SettingsModalTab.MUSIC -> {
                            val modeTag = if (musicSettings.mode == MusicPlaybackMode.RANDOM_ON_LAUNCH) {
                                "RANDOM ON LAUNCH"
                            } else {
                                "SINGLE TRACK"
                            }
                            "$modeTag • ${activeMusicTrack?.title ?: "No Track"}"
                        }
                        SettingsModalTab.AUDIO -> {
                            val masterPct = (audioSettings.masterVolume * 100).roundToInt()
                            val musicPct = (audioSettings.musicVolume * 100).roundToInt()
                            "MASTER $masterPct% • MUSIC $musicPct% • $audibleSfxCount/${GameSoundEvent.entries.size} SFX ACTIVE"
                        }
                        SettingsModalTab.CONTROLS -> "${movementMode.label} MOVE • ${shootingMode.label} FIRE"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalMuted,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.8.sp
                    ),
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TacticalAmber,
                        contentColor = TacticalBg
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_done_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_done),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TacticalBg,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsTabChip(
    tab: SettingsModalTab,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) accent.copy(alpha = 0.2f) else TacticalSurface.copy(alpha = 0.55f))
            .border(
                width = if (selected) 1.3.dp else 1.dp,
                color = if (selected) accent else TacticalBorder.copy(alpha = 0.7f),
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accent else TacticalMuted,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = tab.label,
            maxLines = 1,
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (selected) TacticalBone else TacticalMuted,
                fontSize = 10.5.sp,
                letterSpacing = 0.9.sp
            )
        )
    }
}

@Composable
internal fun GraphicsTabContent(
    selectedPreset: GraphicsPreset,
    isWide: Boolean,
    adaptivePerformanceEnabled: Boolean,
    performanceSnapshot: PerformanceSnapshot?,
    onSelectPreset: (GraphicsPreset) -> Unit,
    onToggleAdaptivePerformance: (Boolean) -> Unit
) {
    val presets = GraphicsPreset.entries
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = "adaptive_optimization_card") {
            AdaptiveOptimizationCard(
                enabled = adaptivePerformanceEnabled,
                snapshot = performanceSnapshot,
                onToggle = onToggleAdaptivePerformance
            )
        }
        if (isWide) {
            val rows = presets.chunked(2)
            items(rows.size) { rowIndex ->
                val pair = rows[rowIndex]
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    pair.forEach { preset ->
                        GraphicsPresetDetailCard(
                            preset = preset,
                            selected = preset == selectedPreset,
                            onClick = { onSelectPreset(preset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(presets.size) { idx ->
                val preset = presets[idx]
                GraphicsPresetDetailCard(
                    preset = preset,
                    selected = preset == selectedPreset,
                    onClick = { onSelectPreset(preset) }
                )
            }
        }
    }
}

@Composable
private fun AdaptiveOptimizationCard(
    enabled: Boolean,
    snapshot: PerformanceSnapshot?,
    onToggle: (Boolean) -> Unit
) {
    val accent = if (enabled) TacticalCyan else TacticalMuted
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(Color(0xA60B1015))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(11.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("adaptive_optimization_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        ) {
            Text(
                text = "ADAPTIVE OPTIMIZATION",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (enabled) TacticalCyan else TacticalBone,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.9.sp
                )
            )
            val detailText = if (snapshot != null) {
                "Target ${snapshot.targetFpsTier.label} (${snapshot.displayMaxHz.roundToInt()} Hz max) • ${snapshot.statusLabel} • Mem ${snapshot.memoryPressure.label}"
            } else {
                "Tunes effects inside your chosen preset without lowering the preset."
            }
            Text(
                text = detailText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TacticalMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp
                )
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TacticalBg,
                checkedTrackColor = TacticalCyan,
                uncheckedThumbColor = TacticalMuted,
                uncheckedTrackColor = Color(0xFF1A222B)
            ),
            modifier = Modifier.testTag("adaptive_optimization_toggle")
        )
    }
}

@Composable
private fun GraphicsPresetDetailCard(
    preset: GraphicsPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = preset.accentColor()
    Column(
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (selected) accent.copy(alpha = 0.12f)
                else Color(0x9E0B1015)
            )
            .border(
                width = if (selected) 1.6.dp else 1.dp,
                color = if (selected) accent else TacticalBorder.copy(alpha = 0.72f),
                shape = RoundedCornerShape(11.dp)
            )
            .clickable(onClick = onClick)
            .padding(11.dp)
            .testTag("graphics_card_${preset.name.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = preset.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (selected) accent else TacticalBone,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.9.sp
                    )
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(0.8.dp, accent, RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "ACTIVE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accent,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        Text(
            text = preset.tagline,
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
            GraphicsSpecChip(
                label = "PARTICLES",
                value = "${(preset.particleScale * 100).roundToInt()}%",
                highlight = preset.particleScale >= 1f,
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            GraphicsSpecChip(
                label = "LIGHTING",
                value = when {
                    !preset.showDynamicLighting -> "OFF"
                    preset == GraphicsPreset.ULTRA -> "MAX"
                    preset == GraphicsPreset.HIGH -> "DYNAMIC"
                    else -> "BASIC"
                },
                highlight = preset.showDynamicLighting,
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            GraphicsSpecChip(
                label = "SHADOWS",
                value = when {
                    preset.showCloudShadows -> "FULL+CLD"
                    preset.showShadows -> "GROUND"
                    else -> "OFF"
                },
                highlight = preset.showShadows,
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            GraphicsSpecChip(
                label = "SUN & FX",
                value = when {
                    preset == GraphicsPreset.ULTRA -> "ULTRA"
                    preset.showSunShafts -> "HIGH"
                    preset.showGroundDecals -> "DECALS"
                    else -> "MIN"
                },
                highlight = preset.showSunShafts,
                accent = accent,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GraphicsSpecChip(
    label: String,
    value: String,
    highlight: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0x99080B0E))
            .border(0.8.dp, TacticalBorder.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(vertical = 4.dp, horizontal = 3.dp)
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalMuted,
                fontSize = 7.sp,
                letterSpacing = 0.4.sp
            )
        )
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (highlight) accent else TacticalBone.copy(alpha = 0.72f),
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp
            )
        )
    }
}

@Composable
internal fun AudioTabContent(
    audioSettings: AudioSettings,
    activeTrackTitle: String,
    isWide: Boolean,
    onSetMasterVolume: (Float) -> Unit,
    onSetMusicVolume: (Float) -> Unit,
    onSetChannelVolume: (GameSoundEvent, Float) -> Unit,
    onResetAudioDefaults: () -> Unit,
    onPreviewSound: (GameSoundEvent) -> Unit
) {
    val weaponChannels = SoundCatalog.channels.filter { it.category == SoundCategory.WEAPONS }
    val combatChannels = SoundCatalog.channels.filter { it.category == SoundCategory.COMBAT }
    val tacticalChannels = SoundCatalog.channels.filter { it.category == SoundCategory.TACTICAL }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("audio_mixer_list")
    ) {
        // Master & Background Music volume cards (purely slider-driven)
        item(key = "master_music") {
            if (isWide) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MasterAudioCard(
                        volume = audioSettings.masterVolume,
                        onVolumeChange = onSetMasterVolume,
                        modifier = Modifier.weight(1f)
                    )
                    BackgroundMusicCard(
                        masterVolume = audioSettings.masterVolume,
                        musicVolume = audioSettings.musicVolume,
                        activeTrackTitle = activeTrackTitle,
                        onVolumeChange = onSetMusicVolume,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MasterAudioCard(
                        volume = audioSettings.masterVolume,
                        onVolumeChange = onSetMasterVolume
                    )
                    BackgroundMusicCard(
                        masterVolume = audioSettings.masterVolume,
                        musicVolume = audioSettings.musicVolume,
                        activeTrackTitle = activeTrackTitle,
                        onVolumeChange = onSetMusicVolume
                    )
                }
            }
        }

        // Individual SFX Header + Reset button (zero ALL ON / MUTE SFX buttons)
        item(key = "sfx_section_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = TacticalAmberBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.audio_individual_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TacticalBone,
                            fontSize = 10.5.sp,
                            letterSpacing = 1.1.sp
                        )
                    )
                }

                OutlinedButton(
                    onClick = onResetAudioDefaults,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("audio_reset_defaults_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = TacticalAmberBright,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "RESET",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalAmberBright,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        // Categorized sections covering all 13 individual GameSoundEvents
        val sections = listOf(
            SoundCategory.WEAPONS to weaponChannels,
            SoundCategory.COMBAT to combatChannels,
            SoundCategory.TACTICAL to tacticalChannels
        )
        sections.forEach { (category, list) ->
            item(key = "cat_header_${category.name}") {
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = when (category) {
                            SoundCategory.WEAPONS -> TacticalAmberBright
                            SoundCategory.COMBAT -> TacticalCrimson
                            SoundCategory.TACTICAL -> TacticalCyan
                        },
                        fontSize = 9.5.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            if (isWide) {
                val rows = list.chunked(2)
                items(rows.size, key = { idx -> "${category.name}_row_$idx" }) { idx ->
                    val pair = rows[idx]
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        pair.forEach { descriptor ->
                            val channelVol = audioSettings.channelVolume(descriptor.event)
                            SoundChannelControlCard(
                                descriptor = descriptor,
                                masterVolume = audioSettings.masterVolume,
                                volume = channelVol,
                                onVolumeChange = { vol -> onSetChannelVolume(descriptor.event, vol) },
                                onPreview = { onPreviewSound(descriptor.event) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(list.size, key = { idx -> list[idx].event.name }) { idx ->
                    val descriptor = list[idx]
                    val channelVol = audioSettings.channelVolume(descriptor.event)
                    SoundChannelControlCard(
                        descriptor = descriptor,
                        masterVolume = audioSettings.masterVolume,
                        volume = channelVol,
                        onVolumeChange = { vol -> onSetChannelVolume(descriptor.event, vol) },
                        onPreview = { onPreviewSound(descriptor.event) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MasterAudioCard(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val pct = (volume.coerceIn(0f, 1f) * 100f).roundToInt()
    val silenced = volume <= AudioSettings.SILENCE_EPSILON
    val accent = if (silenced) TacticalMuted else TacticalEmerald

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (silenced) Color(0x990B1015) else TacticalEmerald.copy(alpha = 0.09f))
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = stringResource(R.string.audio_master_label),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        fontSize = 11.sp
                    )
                )
            }
            Text(
                text = if (silenced) "0% (SILENCED)" else "$pct%",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            )
        }

        TacticalVolumeSlider(
            value = volume,
            onValueChange = onVolumeChange,
            accentStart = TacticalAmberBright,
            accentEnd = TacticalCyan,
            testTag = "audio_master_slider",
            contentDescriptionLabel = "Master Volume $pct percent"
        )
    }
}

@Composable
private fun BackgroundMusicCard(
    masterVolume: Float,
    musicVolume: Float,
    activeTrackTitle: String,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val pct = (musicVolume.coerceIn(0f, 1f) * 100f).roundToInt()
    val silenced = musicVolume <= AudioSettings.SILENCE_EPSILON || masterVolume <= AudioSettings.SILENCE_EPSILON
    val accent = if (silenced) TacticalMuted else TacticalAmberBright

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (silenced) Color(0x990B1015) else TacticalAmber.copy(alpha = 0.10f))
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.audio_music_label),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TacticalBone,
                            fontSize = 11.sp
                        )
                    )
                    Text(
                        text = activeTrackTitle.uppercase(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accent,
                            fontSize = 8.5.sp
                        )
                    )
                }
            }
            Text(
                text = if (musicVolume <= AudioSettings.SILENCE_EPSILON) "0% (SILENCED)" else "$pct%",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            )
        }

        TacticalVolumeSlider(
            value = musicVolume,
            onValueChange = onVolumeChange,
            accentStart = TacticalAmber,
            accentEnd = TacticalAmberBright,
            testTag = "audio_music_slider",
            contentDescriptionLabel = "Background Music Volume $pct percent"
        )
    }
}

@Composable
private fun SoundChannelControlCard(
    descriptor: SoundChannelDescriptor,
    masterVolume: Float,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pct = (volume.coerceIn(0f, 1f) * 100f).roundToInt()
    val audible = masterVolume > AudioSettings.SILENCE_EPSILON && volume > AudioSettings.SILENCE_EPSILON
    val accent = when (descriptor.category) {
        SoundCategory.WEAPONS -> TacticalAmberBright
        SoundCategory.COMBAT -> TacticalCrimson
        SoundCategory.TACTICAL -> TacticalCyan
    }
    val gradientEnd = when (descriptor.category) {
        SoundCategory.WEAPONS -> TacticalCyan
        SoundCategory.COMBAT -> TacticalAmberBright
        SoundCategory.TACTICAL -> TacticalEmerald
    }
    val effectiveAccent = if (audible) accent else TacticalMuted
    val key = descriptor.event.name.lowercase()

    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x9E0B1015))
            .border(
                width = 1.dp,
                color = if (audible) accent.copy(alpha = 0.42f) else TacticalBorder.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(start = 11.dp, end = 8.dp, top = 6.dp, bottom = 5.dp)
            .testTag("audio_card_$key")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = descriptor.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (audible) TacticalBone else TacticalMuted,
                        fontSize = 11.sp
                    )
                )
                Text(
                    text = descriptor.description,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TacticalMuted.copy(alpha = if (audible) 0.9f else 0.55f),
                        fontSize = 9.sp
                    )
                )
            }

            IconButton(
                onClick = onPreview,
                enabled = audible,
                modifier = Modifier.testTag("audio_preview_$key")
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Test ${descriptor.title}",
                    tint = if (audible) effectiveAccent else TacticalMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            TacticalVolumeSlider(
                value = volume,
                onValueChange = onVolumeChange,
                accentStart = accent,
                accentEnd = gradientEnd,
                testTag = "audio_slider_$key",
                contentDescriptionLabel = "${descriptor.title} volume $pct percent",
                modifier = Modifier.weight(1f)
            )

            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = effectiveAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                ),
                modifier = Modifier.width(38.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TacticalVolumeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    accentStart: Color,
    accentEnd: Color,
    testTag: String,
    contentDescriptionLabel: String,
    modifier: Modifier = Modifier
) {
    val safeValue = value.coerceIn(0f, 1f)
    val interactionSource = remember { MutableInteractionSource() }
    val isDragged by interactionSource.collectIsDraggedAsState()
    val silenced = safeValue <= AudioSettings.SILENCE_EPSILON
    val activeBrush = Brush.horizontalGradient(
        colors = if (silenced) {
            listOf(TacticalMuted.copy(alpha = 0.45f), TacticalMuted.copy(alpha = 0.45f))
        } else {
            listOf(accentStart, accentEnd)
        }
    )

    Slider(
        value = safeValue,
        onValueChange = onValueChange,
        valueRange = 0f..1f,
        interactionSource = interactionSource,
        thumb = { sliderState ->
            val fraction = ((sliderState.value - sliderState.valueRange.start) /
                (sliderState.valueRange.endInclusive - sliderState.valueRange.start).coerceAtLeast(0.0001f))
                .coerceIn(0f, 1f)
            val thumbGlow = if (fraction <= AudioSettings.SILENCE_EPSILON) TacticalMuted else accentEnd
            val outerSize = if (isDragged) 26.dp else 22.dp
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(28.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(outerSize)
                        .shadow(
                            elevation = if (isDragged) 8.dp else 4.dp,
                            shape = CircleShape,
                            ambientColor = thumbGlow,
                            spotColor = thumbGlow
                        )
                        .clip(CircleShape)
                        .background(thumbGlow.copy(alpha = if (isDragged) 0.36f else 0.22f))
                        .border(1.5.dp, thumbGlow, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (fraction <= AudioSettings.SILENCE_EPSILON) TacticalMuted else TacticalBg)
                            .border(1.5.dp, TacticalBone, CircleShape)
                    )
                }
            }
        },
        track = { sliderState ->
            val fraction = ((sliderState.value - sliderState.valueRange.start) /
                (sliderState.valueRange.endInclusive - sliderState.valueRange.start).coerceAtLeast(0.0001f))
                .coerceIn(0f, 1f)
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xD9070A0E))
                        .border(0.8.dp, TacticalBorder.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                ) {
                    if (fraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(activeBrush)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(Color(0x38FFFFFF))
                            )
                        }
                    }
                }
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { contentDescription = contentDescriptionLabel }
            .testTag(testTag)
    )
}

@Composable
internal fun ControlsTabContent(
    movementMode: MovementControlMode,
    shootingMode: ShootingControlMode,
    onSelectMovementMode: (MovementControlMode) -> Unit,
    onSelectShootingMode: (ShootingControlMode) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ControlSettingsSelector(
                movementMode = movementMode,
                shootingMode = shootingMode,
                onSelectMovementMode = onSelectMovementMode,
                onSelectShootingMode = onSelectShootingMode
            )
        }
        item {
            val moveHint = when (movementMode) {
                MovementControlMode.FIXED_JOYSTICK -> "Stationary pad at bottom-left."
                MovementControlMode.FLOATING_JOYSTICK -> "Joystick appears where you touch."
                MovementControlMode.NO_JOYSTICK -> "Touch and drag anywhere to move."
            }
            val shootHint = when (shootingMode) {
                ShootingControlMode.AUTO -> "Fires automatically at locked targets in range."
                ShootingControlMode.MANUAL -> "Hold the FIRE button to shoot."
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0x880B1015))
                    .border(1.dp, TacticalBorder.copy(alpha = 0.6f), RoundedCornerShape(9.dp))
                    .padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$moveHint $shootHint",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = TacticalMuted,
                        fontSize = 11.5.sp
                    )
                )
            }
        }
    }
}
