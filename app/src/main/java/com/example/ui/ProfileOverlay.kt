package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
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
import com.example.R
import com.example.game.CampaignData
import com.example.game.WeaponType
import com.example.ui.theme.*

fun formatPlaytime(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val minutes = (safe % 3600L) / 60L
    val seconds = safe % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L && seconds > 0L -> "${minutes}m ${seconds}s"
        minutes > 0L -> "${minutes}m"
        else -> "${seconds}s"
    }
}

@Composable
fun ProfileOverlay(
    playerId: String,
    totalPlaytimeSeconds: Long,
    stagesCleared: Int,
    totalStages: Int = CampaignData.TOTAL_STAGES,
    totalStars: Int,
    totalWins: Int,
    totalLosses: Int,
    bestScore: Int,
    bestWave: Int,
    credits: Int,
    gems: Int = 0,
    playerLevel: Int = 1,
    xpCurrent: Int = 0,
    xpForNext: Int = 120,
    xpProgress: Float = 0f,
    isMaxLevel: Boolean = false,
    combatPower: Int = 0,
    activeSetSummary: String = "No active set bonus",
    ownedWeaponsCount: Int,
    totalWeaponsCount: Int = WeaponType.entries.size,
    @DrawableRes stageMapResId: Int = R.drawable.img_map_desert_canyon_1797720029375,
    isAuthenticated: Boolean = true,
    isLocalTestMode: Boolean = false,
    onSignIn: () -> Unit = {},
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val statusAccent = when {
        isLocalTestMode -> TacticalCyan
        isAuthenticated -> TacticalEmerald
        else -> TacticalAmberBright
    }
    val safeTotalStages = totalStages.coerceAtLeast(1)
    val safeCleared = stagesCleared.coerceIn(0, safeTotalStages)
    val maxStars = safeTotalStages * 3
    val stageProgress = (safeCleared.toFloat() / safeTotalStages.toFloat()).coerceIn(0f, 1f)
    val totalMatches = (totalWins.coerceAtLeast(0) + totalLosses.coerceAtLeast(0))
    val winRate = if (totalMatches > 0) {
        ((totalWins.coerceAtLeast(0).toFloat() / totalMatches.toFloat()) * 100f).toInt().coerceIn(0, 100)
    } else {
        0
    }
    val winRatio = if (totalMatches > 0) {
        (totalWins.coerceAtLeast(0).toFloat() / totalMatches.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TacticalBg)
            .testTag("profile_screen")
    ) {
        // Subtle battlefield backdrop matching the active frontier map
        Image(
            painter = painterResource(id = stageMapResId),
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
                            Color(0xF00B1014),
                            Color(0xE611171D),
                            Color(0xF20A0E12)
                        )
                    )
                )
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val step = 52f
            val line = statusAccent.copy(alpha = 0.045f)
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Slim Header Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(TacticalSurface.copy(alpha = 0.92f))
                            .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
                            .testTag("profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = TacticalBone,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = stringResource(R.string.profile_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TacticalBone,
                                letterSpacing = 1.8.sp,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        )
                        Text(
                            text = stringResource(R.string.profile_subtitle),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = statusAccent,
                                letterSpacing = 1.4.sp,
                                fontSize = 9.sp
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (!isLocalTestMode && !isAuthenticated) {
                    Button(
                        onClick = onSignIn,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TacticalAmber,
                            contentColor = TacticalBg
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("profile_sign_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_sign_in),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = TacticalBg,
                                letterSpacing = 1.sp,
                                fontSize = 11.sp
                            )
                        )
                    }
                } else if (!isLocalTestMode) {
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, TacticalCrimson.copy(alpha = 0.75f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = TacticalCrimson.copy(alpha = 0.14f),
                            contentColor = TacticalCrimson
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("profile_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = stringResource(R.string.action_sign_out),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_sign_out).uppercase(),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = TacticalCrimson,
                                letterSpacing = 1.sp,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }

            // Centered compact profile dossier card
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 780.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xEB13191F))
                        .border(1.dp, TacticalBorder.copy(alpha = 0.9f), RoundedCornerShape(14.dp))
                ) {
                    // Top accent hairline
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        statusAccent.copy(alpha = 0.95f),
                                        TacticalAmberBright.copy(alpha = 0.45f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        // Operator Identity Strip
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(TacticalSurface.copy(alpha = 0.72f))
                                .border(1.dp, TacticalBorder.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(statusAccent.copy(alpha = 0.16f))
                                        .border(1.dp, statusAccent.copy(alpha = 0.65f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isLocalTestMode -> Icons.Filled.Science
                                            isAuthenticated -> Icons.Filled.VerifiedUser
                                            else -> Icons.Filled.Badge
                                        },
                                        contentDescription = null,
                                        tint = statusAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = when {
                                                isLocalTestMode -> "NO ACCOUNT"
                                                isAuthenticated -> playerId.ifBlank { "LOADING…" }
                                                else -> "NO ACCOUNT"
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                color = TacticalBone,
                                                letterSpacing = 1.2.sp,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(statusAccent.copy(alpha = 0.16f))
                                                .border(0.8.dp, statusAccent.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                                .then(
                                                    if (isLocalTestMode) Modifier.testTag("profile_local_test_badge")
                                                    else Modifier
                                                )
                                        ) {
                                            Text(
                                                text = when {
                                                    isLocalTestMode -> stringResource(R.string.mode_local_test_badge)
                                                    isAuthenticated -> stringResource(R.string.mode_account_badge)
                                                    else -> stringResource(R.string.mode_signed_out_badge)
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = statusAccent,
                                                    fontSize = 8.sp,
                                                    letterSpacing = 0.8.sp
                                                )
                                            )
                                        }
                                    }
                                    Text(
                                        text = when {
                                            isLocalTestMode -> stringResource(R.string.mode_local_test_sub)
                                            isAuthenticated -> "CLOUD SYNC ACTIVE"
                                            else -> "SIGN IN WITH GOOGLE TO PLAY"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TacticalMuted,
                                            fontSize = 8.5.sp,
                                            letterSpacing = 1.sp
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
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xA60B0F13))
                                        .border(1.dp, TacticalAmber.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 9.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MonetizationOn,
                                        contentDescription = null,
                                        tint = TacticalAmberBright,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "$credits CR",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = TacticalAmberBright,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xA60B0F13))
                                        .border(1.dp, TacticalCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 9.dp, vertical = 6.dp)
                                        .testTag("profile_gems_badge")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Diamond,
                                        contentDescription = stringResource(R.string.currency_gems),
                                        tint = TacticalCyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$gems",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = TacticalCyan,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                            }
                        }

                        // Player Progression & Loadout Summary
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(TacticalSurface.copy(alpha = 0.65f))
                                .border(1.dp, TacticalEmerald.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .testTag("profile_progression_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${stringResource(R.string.label_player_level)} $playerLevel",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = TacticalEmerald,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                )
                                Text(
                                    text = "${stringResource(R.string.label_combat_power)}: $combatPower",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = TacticalAmberBright,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xFF0B1014))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(xpProgress.coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(TacticalEmerald)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isMaxLevel) "MAX LEVEL REACHED" else "XP: $xpCurrent / $xpForNext",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TacticalMuted, fontSize = 9.sp)
                                )
                                Text(
                                    text = activeSetSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFC084FC), fontSize = 9.sp)
                                )
                            }
                        }

                        // Primary 3 Stats Row: Playtime, Stages Cleared, Win/Loss
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                        ) {
                            // 1. Total Playtime
                            PrimaryStatCard(
                                label = stringResource(R.string.profile_playtime_label),
                                value = formatPlaytime(totalPlaytimeSeconds),
                                icon = Icons.Filled.Schedule,
                                accent = TacticalCyan,
                                testTag = "profile_stat_playtime",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Text(
                                    text = stringResource(R.string.profile_playtime_sub),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalMuted,
                                        fontSize = 8.5.sp,
                                        letterSpacing = 0.8.sp
                                    )
                                )
                            }

                            // 2. Stages Cleared
                            PrimaryStatCard(
                                label = stringResource(R.string.profile_stages_label),
                                value = "$safeCleared / $safeTotalStages",
                                icon = Icons.Filled.Flag,
                                accent = TacticalEmerald,
                                testTag = "profile_stat_stages",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(0xFF0B1014))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(stageProgress)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(TacticalEmerald)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = TacticalAmberBright,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "$totalStars / $maxStars",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TacticalMuted,
                                            fontSize = 9.sp
                                        )
                                    )
                                }
                            }

                            // 3. Win / Loss
                            PrimaryStatCard(
                                label = stringResource(R.string.profile_winloss_label),
                                value = "${totalWins.coerceAtLeast(0)}W – ${totalLosses.coerceAtLeast(0)}L",
                                icon = Icons.Filled.EmojiEvents,
                                accent = TacticalAmberBright,
                                testTag = "profile_stat_winloss",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            if (totalMatches > 0) TacticalCrimson.copy(alpha = 0.85f)
                                            else Color(0xFF0B1014)
                                        )
                                ) {
                                    if (totalMatches > 0 && winRatio > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(winRatio)
                                                .fillMaxHeight()
                                                .background(TacticalEmerald)
                                        )
                                    }
                                }
                                Text(
                                    text = if (totalMatches > 0) {
                                        "$winRate% ${stringResource(R.string.profile_win_rate)}"
                                    } else {
                                        "0% ${stringResource(R.string.profile_win_rate)}"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (totalMatches > 0) {
                                            if (winRate >= 50) TacticalEmerald else TacticalCrimson
                                        } else {
                                            TacticalMuted
                                        },
                                        fontSize = 9.sp,
                                        letterSpacing = 0.7.sp
                                    )
                                )
                            }
                        }

                        // Secondary Telemetry Row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SecondaryStatChip(
                                label = stringResource(R.string.profile_battles_label),
                                value = "$totalMatches",
                                accent = TacticalBone,
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryStatChip(
                                label = stringResource(R.string.label_best),
                                value = "$bestScore",
                                accent = TacticalAmberBright,
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryStatChip(
                                label = stringResource(R.string.label_wave),
                                value = "W$bestWave",
                                accent = TacticalCyan,
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryStatChip(
                                label = stringResource(R.string.profile_weapons_label),
                                value = "$ownedWeaponsCount / $totalWeaponsCount",
                                accent = TacticalEmerald,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (totalMatches == 0 && totalPlaytimeSeconds == 0L) {
                            Text(
                                text = stringResource(R.string.profile_empty_tip),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TacticalMuted,
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimaryStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    footer: @Composable ColumnScope.() -> Unit
) {
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(TacticalSurface.copy(alpha = 0.72f))
            .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(11.dp))
            .padding(12.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontSize = 8.5.sp,
                    letterSpacing = 1.sp
                )
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.headlineSmall.copy(
                color = TacticalBone,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        )

        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            footer()
        }
    }
}

@Composable
private fun SecondaryStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xA60B1014))
            .border(1.dp, TacticalBorder.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalMuted,
                fontSize = 8.sp,
                letterSpacing = 0.9.sp
            )
        )
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge.copy(
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}
