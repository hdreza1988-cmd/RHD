package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.game.AppVersionInfo
import com.example.game.PlayerFacingCategory
import com.example.game.PlayerFacingChangeItem
import com.example.game.VersionHistoryCatalog
import com.example.game.VersionRecord
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSurface

private fun PlayerFacingCategory.accentColor(): Color = when (this) {
    PlayerFacingCategory.NEW_FEATURES -> TacticalEmerald
    PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS -> TacticalCyan
    PlayerFacingCategory.BUG_FIXES -> TacticalAmberBright
    PlayerFacingCategory.CONTENT_CHANGES -> TacticalBone.copy(alpha = 0.9f)
}

private fun PlayerFacingCategory.icon(): ImageVector = when (this) {
    PlayerFacingCategory.NEW_FEATURES -> Icons.Filled.AddCircleOutline
    PlayerFacingCategory.GAMEPLAY_IMPROVEMENTS -> Icons.Filled.AutoFixHigh
    PlayerFacingCategory.BUG_FIXES -> Icons.Filled.BugReport
    PlayerFacingCategory.CONTENT_CHANGES -> Icons.Filled.Update
}

/**
 * Strictly read-only, player-facing Version History overlay.
 * Displays releases newest-first with only version number, release date, and
 * player-friendly descriptions. Contains zero restore, rollback, edit, or
 * game-modification controls and exposes zero internal technical details.
 */
@Composable
fun VersionHistoryModal(
    onDismiss: () -> Unit,
    history: List<VersionRecord> = VersionHistoryCatalog.records,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val orderedHistory = remember(history) {
        VersionHistoryCatalog.recordsNewestFirst(history)
    }
    val currentCode = AppVersionInfo.versionCode

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xCE080C10))
            .clickable(onClick = onDismiss)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("version_history_modal_backdrop")
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 760.dp)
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
                .testTag("version_history_modal")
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

            // Header bar with title, read-only & version badges, and close button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = TacticalAmberBright,
                        modifier = Modifier.size(19.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.version_history_header),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = TacticalBone,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    letterSpacing = 1.2.sp
                                )
                            )
                            Rhd2DHeaderBadge(testTag = "version_history_brand_badge")
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(TacticalAmber.copy(alpha = 0.16f))
                                    .border(1.dp, TacticalAmberBright.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 6.dp, vertical = 1.5.dp)
                                    .testTag("version_history_current_pill")
                            ) {
                                Text(
                                    text = AppVersionInfo.displayTag,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalAmberBright,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        letterSpacing = 0.6.sp
                                    )
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(TacticalSurface.copy(alpha = 0.85f))
                                    .border(0.8.dp, TacticalBorder.copy(alpha = 0.75f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                    .testTag("version_history_readonly_badge")
                            ) {
                                Text(
                                    text = stringResource(R.string.version_history_readonly_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalMuted,
                                        fontSize = 7.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp
                                    )
                                )
                            }
                        }
                        Text(
                            text = stringResource(
                                R.string.version_history_subtitle,
                                orderedHistory.size,
                                orderedHistory.firstOrNull()?.displayVersion ?: AppVersionInfo.displayTag
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TacticalMuted,
                                fontSize = 9.5.sp
                            )
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("version_history_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.version_history_close),
                        tint = TacticalBone,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TacticalSurface.copy(alpha = 0.45f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("version_history_edition_note")
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(TacticalAmberBright)
                )
                Text(
                    text = stringResource(R.string.about_edition_note),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalMuted,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.3.sp
                    )
                )
            }

            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.45f))

            // Scrollable chronological list (newest version first)
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("version_history_list")
            ) {
                items(
                    items = orderedHistory,
                    key = { "${it.versionCode}_${it.versionName}" }
                ) { record ->
                    VersionRecordCard(
                        record = record,
                        isCurrent = record.versionCode == currentCode
                    )
                }
            }

            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.5f))

            // Simple footer with close button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.version_history_footer, AppVersionInfo.displayTag),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalMuted,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.6.sp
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
                        .testTag("version_history_done_button")
                ) {
                    Text(
                        text = stringResource(R.string.version_history_close),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TacticalBg,
                            letterSpacing = 1.3.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun VersionRecordCard(
    record: VersionRecord,
    isCurrent: Boolean
) {
    val borderColor = if (isCurrent) TacticalAmberBright.copy(alpha = 0.78f) else TacticalBorder.copy(alpha = 0.75f)

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (isCurrent) TacticalAmber.copy(alpha = 0.08f) else TacticalSurface.copy(alpha = 0.68f)
            )
            .border(if (isCurrent) 1.4.dp else 1.dp, borderColor, RoundedCornerShape(11.dp))
            .padding(12.dp)
            .testTag("version_record_card_${record.versionCode}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isCurrent) TacticalAmberBright else TacticalCyan)
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = record.displayVersion,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = if (isCurrent) TacticalAmberBright else TacticalBone,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    )
                    if (isCurrent) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(TacticalEmerald.copy(alpha = 0.2f))
                                .border(0.8.dp, TacticalEmerald, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.version_current_badge),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalEmerald,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
                Text(
                    text = "${stringResource(R.string.version_released_label)} ${record.releaseDate}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalMuted,
                        fontSize = 9.5.sp
                    )
                )
            }
        }

        Text(
            text = record.publicSummary,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = TacticalBone,
                fontSize = 11.5.sp
            )
        )

        HorizontalDivider(color = TacticalBorder.copy(alpha = 0.4f))

        PlayerFacingCategory.entries.forEach { category ->
            val items = record.publicChanges.filter { it.category == category }
            if (items.isNotEmpty()) {
                PlayerFacingCategoryBlock(category = category, items = items)
            }
        }
    }
}

@Composable
private fun PlayerFacingCategoryBlock(
    category: PlayerFacingCategory,
    items: List<PlayerFacingChangeItem>
) {
    val accent = category.accentColor()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = category.icon(),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = category.label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 0.9.sp
                )
            )
        }
        items.forEach { item ->
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(start = 18.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TacticalMuted,
                        fontSize = 10.sp
                    )
                )
            }
        }
    }
}
