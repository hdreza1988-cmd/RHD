package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.game.AudioSettings
import com.example.game.MusicCatalog
import com.example.game.MusicPlaybackMode
import com.example.game.MusicSettings
import com.example.game.MusicTrackId
import com.example.game.MusicTrackSpec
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

@Composable
internal fun MusicTabContent(
    musicSettings: MusicSettings,
    activeTrack: MusicTrackSpec?,
    previewingTrackId: MusicTrackId?,
    audioSettings: AudioSettings,
    isWide: Boolean,
    onSelectMode: (MusicPlaybackMode) -> Unit,
    onSelectTrack: (MusicTrackId) -> Unit,
    onTogglePreview: (MusicTrackSpec) -> Unit,
    onStopPreview: () -> Unit,
    onSkipNextRandom: () -> Unit = {}
) {
    var inspectedTrack by remember { mutableStateOf<MusicTrackSpec?>(null) }
    var showCreditsDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            onStopPreview()
        }
    }

    val bundledCount = MusicCatalog.bundledTracks.size
    val totalCount = MusicCatalog.allTracks.size
    val musicAudible = audioSettings.shouldPlayMusic()

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("music_settings_list")
    ) {
        item(key = "active_status_banner") {
            ActiveSoundtrackBanner(
                musicSettings = musicSettings,
                activeTrack = activeTrack,
                previewingTrackId = previewingTrackId,
                musicAudible = musicAudible,
                effectiveVolumePercent = (audioSettings.musicVolume * audioSettings.masterVolume * 100f).roundToInt(),
                bundledCount = bundledCount,
                onStopPreview = onStopPreview,
                onSkipNextRandom = onSkipNextRandom
            )
        }

        item(key = "playback_mode_selector") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.music_mode_title),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalAmberBright,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                if (isWide) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MusicPlaybackModeCard(
                            mode = MusicPlaybackMode.SINGLE_TRACK,
                            selected = musicSettings.mode == MusicPlaybackMode.SINGLE_TRACK,
                            detailOverride = activeTrack?.takeIf {
                                musicSettings.mode == MusicPlaybackMode.SINGLE_TRACK
                            }?.let { "Locked track: ${it.title} — ${it.composer}" },
                            onClick = { onSelectMode(MusicPlaybackMode.SINGLE_TRACK) },
                            modifier = Modifier.weight(1f)
                        )
                        MusicPlaybackModeCard(
                            mode = MusicPlaybackMode.RANDOM_ON_LAUNCH,
                            selected = musicSettings.mode == MusicPlaybackMode.RANDOM_ON_LAUNCH,
                            detailOverride = "Shuffles across $bundledCount bundled tracks with zero consecutive repeats.",
                            onClick = { onSelectMode(MusicPlaybackMode.RANDOM_ON_LAUNCH) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MusicPlaybackModeCard(
                            mode = MusicPlaybackMode.SINGLE_TRACK,
                            selected = musicSettings.mode == MusicPlaybackMode.SINGLE_TRACK,
                            detailOverride = activeTrack?.takeIf {
                                musicSettings.mode == MusicPlaybackMode.SINGLE_TRACK
                            }?.let { "Locked track: ${it.title} — ${it.composer}" },
                            onClick = { onSelectMode(MusicPlaybackMode.SINGLE_TRACK) }
                        )
                        MusicPlaybackModeCard(
                            mode = MusicPlaybackMode.RANDOM_ON_LAUNCH,
                            selected = musicSettings.mode == MusicPlaybackMode.RANDOM_ON_LAUNCH,
                            detailOverride = "Shuffles across $bundledCount bundled tracks with zero consecutive repeats.",
                            onClick = { onSelectMode(MusicPlaybackMode.RANDOM_ON_LAUNCH) }
                        )
                    }
                }
            }
        }

        item(key = "library_header") {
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
                    Icon(
                        imageVector = Icons.Filled.LibraryMusic,
                        contentDescription = null,
                        tint = TacticalCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.music_library_title),
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = TacticalBone,
                                fontSize = 10.5.sp,
                                letterSpacing = 1.1.sp
                            )
                        )
                        Text(
                            text = "$bundledCount/$totalCount BUNDLED IN APK • TAP A TRACK TO SELECT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalMuted,
                                fontSize = 8.5.sp,
                                letterSpacing = 0.6.sp
                            )
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showCreditsDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.72f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = TacticalAmber.copy(alpha = 0.12f)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("music_credits_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = TacticalAmberBright,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.music_credits_button),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalAmberBright,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    )
                }
            }
        }

        val tracks = MusicCatalog.allTracks
        items(tracks.size, key = { idx -> tracks[idx].id.storageKey }) { idx ->
            val track = tracks[idx]
            val isSelectedSingle = musicSettings.mode == MusicPlaybackMode.SINGLE_TRACK &&
                musicSettings.selectedTrackId == track.id && track.isBundled
            val isSessionActive = activeTrack?.id == track.id && track.isBundled
            val isPreviewing = previewingTrackId == track.id
            MusicTrackCard(
                track = track,
                isSelectedSingle = isSelectedSingle,
                isSessionActive = isSessionActive,
                isRandomMode = musicSettings.mode == MusicPlaybackMode.RANDOM_ON_LAUNCH,
                isPreviewing = isPreviewing,
                musicAudible = musicAudible,
                onSelect = { onSelectTrack(track.id) },
                onTogglePreview = {
                    if (isPreviewing) onStopPreview() else onTogglePreview(track)
                },
                onOpenLicense = { inspectedTrack = track }
            )
        }
    }

    inspectedTrack?.let { track ->
        TrackLicenseDialog(
            track = track,
            onDismiss = { inspectedTrack = null }
        )
    }

    if (showCreditsDialog) {
        MusicCreditsDialog(
            onDismiss = { showCreditsDialog = false }
        )
    }
}

@Composable
private fun ActiveSoundtrackBanner(
    musicSettings: MusicSettings,
    activeTrack: MusicTrackSpec?,
    previewingTrackId: MusicTrackId?,
    musicAudible: Boolean,
    effectiveVolumePercent: Int,
    bundledCount: Int,
    onStopPreview: () -> Unit,
    onSkipNextRandom: () -> Unit
) {
    val previewTrack = previewingTrackId?.let { MusicCatalog.findById(it) }
    val displayTrack = previewTrack ?: activeTrack
    val isPreview = previewTrack != null
    val accent = when {
        !musicAudible -> TacticalMuted
        isPreview -> TacticalCyan
        musicSettings.mode == MusicPlaybackMode.RANDOM_ON_LAUNCH -> TacticalEmerald
        else -> TacticalAmberBright
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        accent.copy(alpha = 0.14f),
                        Color(0x9E0B1015)
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("music_active_banner")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.18f))
                .border(1.dp, accent.copy(alpha = 0.65f), CircleShape)
        ) {
            Icon(
                imageVector = if (isPreview) Icons.Filled.GraphicEq else Icons.Filled.MusicNote,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            val statusLabel = when {
                !musicAudible -> "MUSIC OUTPUT AT 0% • RAISE AUDIO SLIDER TO HEAR TRACKS"
                isPreview -> "PREVIEWING TRACK"
                musicSettings.mode == MusicPlaybackMode.RANDOM_ON_LAUNCH -> "ACTIVE LAUNCH TRACK (RANDOM)"
                else -> "ACTIVE SOUNDTRACK (SINGLE)"
            }
            Text(
                text = statusLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            )
            Text(
                text = displayTrack?.let { "${it.title} — ${it.composer}" } ?: "No bundled track ready",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = TacticalBone,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        if (isPreview) {
            OutlinedButton(
                onClick = onStopPreview,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.8f)),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("music_stop_active_preview_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Stop,
                    contentDescription = null,
                    tint = TacticalCyan,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "STOP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalCyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (musicSettings.mode == MusicPlaybackMode.RANDOM_ON_LAUNCH && bundledCount >= 2) {
                    OutlinedButton(
                        onClick = onSkipNextRandom,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, TacticalEmerald.copy(alpha = 0.78f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = TacticalEmerald.copy(alpha = 0.14f)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("music_next_random_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = null,
                            tint = TacticalEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "NEXT RANDOM",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalEmerald,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x99080C10))
                        .border(0.8.dp, TacticalBorder.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${effectiveVolumePercent.coerceIn(0, 100)}% MIX",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (musicAudible) accent else TacticalMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicPlaybackModeCard(
    mode: MusicPlaybackMode,
    selected: Boolean,
    detailOverride: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (mode == MusicPlaybackMode.RANDOM_ON_LAUNCH) TacticalEmerald else TacticalAmberBright
    val icon = if (mode == MusicPlaybackMode.RANDOM_ON_LAUNCH) Icons.Filled.Shuffle else Icons.Filled.MusicNote
    val tag = if (mode == MusicPlaybackMode.RANDOM_ON_LAUNCH) "music_mode_random" else "music_mode_single"

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.13f) else Color(0x9E0B1015))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else TacticalBorder.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 9.dp)
            .testTag(tag)
    ) {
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
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accent else TacticalMuted,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = mode.displayName.uppercase(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (selected) accent else TacticalBone,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp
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
                        text = "SELECTED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = accent,
                            fontSize = 7.8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
        Text(
            text = detailOverride ?: mode.description,
            style = MaterialTheme.typography.bodySmall.copy(
                color = TacticalMuted,
                fontSize = 10.sp,
                lineHeight = 13.sp
            )
        )
    }
}

@Composable
private fun MusicTrackCard(
    track: MusicTrackSpec,
    isSelectedSingle: Boolean,
    isSessionActive: Boolean,
    isRandomMode: Boolean,
    isPreviewing: Boolean,
    musicAudible: Boolean,
    onSelect: () -> Unit,
    onTogglePreview: () -> Unit,
    onOpenLicense: () -> Unit
) {
    val accent = when {
        !track.isBundled -> TacticalMuted
        isPreviewing -> TacticalCyan
        isSelectedSingle || isSessionActive -> TacticalAmberBright
        else -> TacticalCyan
    }
    val highlighted = track.isBundled && (isSelectedSingle || isSessionActive || isPreviewing)
    val licenseColor = if (track.attributionRequired) TacticalCyan else TacticalEmerald

    Column(
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (highlighted) accent.copy(alpha = 0.11f)
                else Color(0x9E0B1015)
            )
            .border(
                width = if (highlighted) 1.5.dp else 1.dp,
                color = if (highlighted) accent else TacticalBorder.copy(alpha = 0.65f),
                shape = RoundedCornerShape(11.dp)
            )
            .then(
                if (track.isBundled) Modifier.clickable(onClick = onSelect) else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("music_track_card_${track.id.storageKey}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = track.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = if (track.isBundled) TacticalBone else TacticalMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    )
                    if (!track.isBundled) {
                        StatusPill(
                            label = "PENDING FILE",
                            color = TacticalCrimson
                        )
                    } else if (isSelectedSingle) {
                        StatusPill(
                            label = "SELECTED",
                            color = TacticalAmberBright
                        )
                    } else if (isSessionActive && isRandomMode) {
                        StatusPill(
                            label = "ACTIVE LAUNCH",
                            color = TacticalEmerald
                        )
                    }
                }
                Text(
                    text = "${track.composer} • ${track.moodTag} • ${track.durationLabel}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TacticalMuted,
                        fontSize = 10.sp
                    )
                )
            }

            StatusPill(
                label = track.licenseShortBadge,
                color = licenseColor
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Select / Selected action button (48.dp touch target)
            if (track.isBundled) {
                OutlinedButton(
                    onClick = onSelect,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isSelectedSingle) TacticalAmberBright else TacticalBorder.copy(alpha = 0.8f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isSelectedSingle) TacticalAmber.copy(alpha = 0.18f) else TacticalSurface.copy(alpha = 0.45f)
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("music_select_${track.id.storageKey}")
                ) {
                    Icon(
                        imageVector = if (isSelectedSingle) Icons.Filled.CheckCircle else Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = if (isSelectedSingle) TacticalAmberBright else TacticalBone,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isSelectedSingle) "SELECTED" else "USE TRACK",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isSelectedSingle) TacticalAmberBright else TacticalBone,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            } else {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Official audio download (${track.expectedResourceName}) unverified in build env.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalMuted,
                            fontSize = 9.sp,
                            lineHeight = 12.sp
                        )
                    )
                }
            }

            // Preview Play / Stop button (48.dp touch target)
            OutlinedButton(
                onClick = onTogglePreview,
                enabled = track.isBundled && musicAudible,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    when {
                        !track.isBundled || !musicAudible -> TacticalBorder.copy(alpha = 0.45f)
                        isPreviewing -> TacticalCyan
                        else -> TacticalCyan.copy(alpha = 0.65f)
                    }
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isPreviewing) TacticalCyan.copy(alpha = 0.18f) else Color.Transparent
                ),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("music_preview_${track.id.storageKey}")
            ) {
                Icon(
                    imageVector = if (isPreviewing) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = if (isPreviewing) "Stop preview ${track.title}" else "Preview ${track.title}",
                    tint = if (!track.isBundled || !musicAudible) TacticalMuted.copy(alpha = 0.5f) else TacticalCyan,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isPreviewing) "STOP" else "PREVIEW",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (!track.isBundled || !musicAudible) TacticalMuted.copy(alpha = 0.5f) else TacticalCyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            if (track.isBundled) {
                Spacer(modifier = Modifier.weight(1f))
            }

            // License Info button (48.dp touch target)
            OutlinedButton(
                onClick = onOpenLicense,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, TacticalBorder.copy(alpha = 0.85f)),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("music_license_${track.id.storageKey}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = "License details for ${track.title}",
                    tint = TacticalBone,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "LICENSE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalBone,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    color: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.16f))
            .border(0.8.dp, color.copy(alpha = 0.75f), RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = color,
                fontSize = 7.8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        )
    }
}

@Composable
private fun TrackLicenseDialog(
    track: MusicTrackSpec,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val openSafe: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .widthIn(min = 300.dp, max = 600.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFA171E26), Color(0xFA0E1319))))
                .border(1.2.dp, TacticalAmber.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                .testTag("music_license_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.music_license_dialog_title),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalAmberBright,
                            fontSize = 9.sp,
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "${track.title} — ${track.composer}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = TacticalBone,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("music_license_dialog_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_done),
                        tint = TacticalBone
                    )
                }
            }

            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))

            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    LicenseFieldBlock(
                        label = "LICENSE & VERSION",
                        value = track.licenseFullName,
                        accent = if (track.attributionRequired) TacticalCyan else TacticalEmerald
                    )
                }
                item {
                    LicenseFieldBlock(
                        label = "COMMERCIAL GAME & APK DISTRIBUTION",
                        value = track.commercialUseSummary,
                        accent = TacticalEmerald
                    )
                }
                item {
                    LicenseFieldBlock(
                        label = if (track.attributionRequired) "REQUIRED ATTRIBUTION / CREDIT" else "ATTRIBUTION (OPTIONAL COURTESY)",
                        value = track.requiredCreditText,
                        accent = TacticalAmberBright,
                        monospace = true
                    )
                }
                item {
                    LicenseFieldBlock(
                        label = "RESTRICTIONS & ASSET STATUS",
                        value = track.restrictionsSummary,
                        accent = if (track.isBundled) TacticalBone else TacticalCrimson
                    )
                }
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { openSafe(track.officialPageUrl) },
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("music_license_open_source")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = null,
                                tint = TacticalCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "OFFICIAL PAGE",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalCyan,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        OutlinedButton(
                            onClick = { openSafe(track.licenseUrl) },
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("music_license_open_terms")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = null,
                                tint = TacticalAmberBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "LICENSE TERMS",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalAmberBright,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.5f))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_done),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TacticalBg,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LicenseFieldBlock(
    label: String,
    value: String,
    accent: Color,
    monospace: Boolean = false
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0x9E0B1015))
            .border(1.dp, TacticalBorder.copy(alpha = 0.6f), RoundedCornerShape(9.dp))
            .padding(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = accent,
                fontSize = 8.5.sp,
                letterSpacing = 0.9.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                color = TacticalBone,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default
            )
        )
    }
}

@Composable
private fun MusicCreditsDialog(
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val openSafe: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }
    val bundled = MusicCatalog.bundledTracks
    val pending = MusicCatalog.pendingTracks

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .widthIn(min = 300.dp, max = 640.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFA171E26), Color(0xFA0E1319))))
                .border(1.2.dp, TacticalCyan.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                .testTag("music_credits_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.music_credits_title),
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = TacticalAmberBright,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            fontSize = 14.sp
                        )
                    )
                    Text(
                        text = "${bundled.size} VERIFIED APK SOUNDTRACKS • OFFLINE CREDITS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalMuted,
                            fontSize = 8.5.sp,
                            letterSpacing = 0.7.sp
                        )
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("music_credits_dialog_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_done),
                        tint = TacticalBone
                    )
                }
            }

            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))

            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(bundled.size, key = { idx -> bundled[idx].id.storageKey }) { idx ->
                    val track = bundled[idx]
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x9E0B1015))
                            .border(1.dp, TacticalBorder.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .padding(11.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${track.title} — ${track.composer}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = TacticalBone,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(
                                label = track.licenseShortBadge,
                                color = if (track.attributionRequired) TacticalCyan else TacticalEmerald
                            )
                        }
                        Text(
                            text = track.requiredCreditText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TacticalAmberBright,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            )
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { openSafe(track.officialPageUrl) },
                                shape = RoundedCornerShape(7.dp),
                                border = BorderStroke(0.9.dp, TacticalBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = TacticalCyan,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "SOURCE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalCyan,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                            OutlinedButton(
                                onClick = { openSafe(track.licenseUrl) },
                                shape = RoundedCornerShape(7.dp),
                                border = BorderStroke(0.9.dp, TacticalBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = TacticalAmberBright,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "LICENSE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalAmberBright,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }

                if (pending.isNotEmpty()) {
                    item(key = "pending_note") {
                        Text(
                            text = "Omitted pending asset verification: ${pending.joinToString { "${it.title} (${it.expectedResourceName})" }}.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalMuted,
                                fontSize = 9.5.sp,
                                lineHeight = 13.sp
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.5f))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.action_done),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TacticalBg,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}
