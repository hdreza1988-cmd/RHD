package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.AppVersionInfo
import com.example.game.AudioSettings
import com.example.game.Difficulty
import com.example.game.GraphicsPreset
import com.example.ui.theme.*
import kotlin.math.roundToInt

private enum class HomeSection {
    COMBAT,
    SHOP,
    EQUIPMENT,
    SETTINGS,
    PROFILE
}

@Composable
fun TitleOverlay(
    playerId: String,
    isAuthenticated: Boolean,
    isPlayUnlocked: Boolean = isAuthenticated,
    isLocalTestMode: Boolean = false,
    bestScore: Int,
    bestWave: Int,
    credits: Int,
    gems: Int = 0,
    playerLevel: Int = 1,
    ownedCount: Int,
    unlockedStageLabel: String,
    difficulty: Difficulty,
    graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    audioSettings: AudioSettings = AudioSettings(),
    activeMusicTitle: String = "Aphelion",
    onSelectDifficulty: (Difficulty) -> Unit,
    onSelectGraphicsPreset: (GraphicsPreset) -> Unit = {},
    onOpenGraphicsSettings: () -> Unit = {},
    onOpenMusicSettings: () -> Unit = {},
    onOpenAudioSettings: () -> Unit = {},
    onOpenControls: () -> Unit,
    onOpenVersionHistory: () -> Unit = {},
    onOpenCampaign: () -> Unit,
    onOpenStore: () -> Unit,
    onOpenEquipment: () -> Unit,
    onDeploy: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit = {},
    totalPlaytimeSeconds: Long = 0L,
    stagesCleared: Int = 0,
    totalWins: Int = 0,
    totalLosses: Int = 0,
    onOpenProfile: () -> Unit = {},
    @DrawableRes stageMapResId: Int = R.drawable.img_map_desert_canyon_1797720029375,
    stageMapTint: Color = Color.Transparent,
    stageMapLabel: String = "",
    modifier: Modifier = Modifier
) {
    var selectedSection by rememberSaveable { mutableStateOf(HomeSection.COMBAT) }

    BackHandler(enabled = selectedSection != HomeSection.COMBAT) {
        selectedSection = HomeSection.COMBAT
    }

    val infiniteTransition = rememberInfiniteTransition(label = "radar")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Full-bleed background artwork matching the current stage's unique map
        Crossfade(
            targetState = stageMapResId,
            animationSpec = tween(durationMillis = 420),
            label = "stage_map_bg",
            modifier = Modifier.fillMaxSize()
        ) { resId ->
            Image(
                painter = painterResource(id = resId),
                contentDescription = stringResource(R.string.hero_art_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle atmospheric ground tint matching the stage's map theme
        if (stageMapTint.alpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(stageMapTint)
            )
        }

        // Refined cinematic vignette — keeps the center stage map vivid while anchoring edges
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0x990B0F13),
                            0.24f to Color(0x2810161C),
                            0.58f to Color(0x3010161C),
                            0.82f to Color(0xB80B0F13),
                            1.0f to Color(0xE8080B0F)
                        )
                    )
                )
        )

        // Subtle left-to-right framing wash so title mark pops cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0x660B0F13),
                            0.42f to Color.Transparent,
                            1.0f to Color(0x380B0F13)
                        )
                    )
                )
        )

        // Compact ambient radar & tactical corner ticks
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val tickLen = 14.dp.toPx()
            val inset = 16.dp.toPx()
            val tickColor = TacticalAmberBright.copy(alpha = 0.24f)
            // Subtle viewport crosshair brackets
            drawLine(tickColor, Offset(inset, inset), Offset(inset + tickLen, inset), 1.5f)
            drawLine(tickColor, Offset(inset, inset), Offset(inset, inset + tickLen), 1.5f)
            drawLine(tickColor, Offset(size.width - inset, inset), Offset(size.width - inset - tickLen, inset), 1.5f)
            drawLine(tickColor, Offset(size.width - inset, inset), Offset(size.width - inset, inset + tickLen), 1.5f)
            drawLine(tickColor, Offset(inset, size.height - inset), Offset(inset + tickLen, size.height - inset), 1.5f)
            drawLine(tickColor, Offset(inset, size.height - inset), Offset(inset, size.height - inset - tickLen), 1.5f)
            drawLine(tickColor, Offset(size.width - inset, size.height - inset), Offset(size.width - inset - tickLen, size.height - inset), 1.5f)
            drawLine(tickColor, Offset(size.width - inset, size.height - inset), Offset(size.width - inset, size.height - inset - tickLen), 1.5f)

            // Compact radar sweep tucked cleanly in upper-right clear zone
            val r = 56.dp.toPx()
            val c = Offset(size.width - r - 36.dp.toPx(), r + 52.dp.toPx())
            drawCircle(TacticalAmber.copy(alpha = 0.14f), r, c, style = Stroke(1.2f))
            drawCircle(TacticalAmber.copy(alpha = 0.09f), r * 0.62f, c, style = Stroke(1f))
            drawLine(TacticalAmber.copy(alpha = 0.08f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1f)
            drawLine(TacticalAmber.copy(alpha = 0.08f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1f)
            rotate(degrees = sweepAngle, pivot = c) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.84f to Color.Transparent,
                        1.0f to TacticalAmberBright.copy(alpha = 0.30f),
                        center = c
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f)
                )
            }
        }

        // Foreground safe layout: slim top brand bar + compact organized bottom dock
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Slim, crisp Top Header Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Brand mark + compact sector tag
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(2.5.dp)
                                .background(TacticalAmberBright)
                        )
                        Text(
                            text = stringResource(R.string.title_subtitle),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalAmberBright,
                                letterSpacing = 2.sp,
                                fontSize = 9.sp
                            )
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    color = TacticalBone,
                                    fontSize = 38.sp,
                                    lineHeight = 36.sp,
                                    letterSpacing = 6.sp
                                ),
                                modifier = Modifier.testTag("home_title_rhd")
                            )
                            if (stageMapLabel.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier
                                        .padding(bottom = 5.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xA60E1318))
                                        .border(1.dp, TacticalAmber.copy(alpha = 0.42f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 7.dp, vertical = 2.5.dp)
                                        .testTag("menu_stage_map_badge")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(TacticalAmberBright)
                                    )
                                    Text(
                                        text = stageMapLabel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TacticalAmberBright,
                                            letterSpacing = 1.sp,
                                            fontSize = 8.5.sp
                                        )
                                    )
                                }
                            }
                        }

                        val openHistoryDesc = stringResource(
                            R.string.version_history_open_desc,
                            AppVersionInfo.displayTag
                        )
                        Box(
                            contentAlignment = Alignment.TopStart,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = openHistoryDesc,
                                    onClick = onOpenVersionHistory
                                )
                                .semantics(mergeDescendants = true) {
                                    contentDescription = openHistoryDesc
                                }
                                .padding(top = 1.dp, end = 8.dp)
                                .testTag("home_title_version_button")
                        ) {
                            Text(
                                text = AppVersionInfo.displayTag,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalMuted.copy(alpha = 0.88f),
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    letterSpacing = 1.2.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = Modifier.testTag("home_title_version")
                            )
                        }
                    }
                }

                // Compact translucent telemetry pill (Player ID + Credits + Best)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xB80E1318))
                        .border(1.dp, TacticalBorder.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                        .clickable(onClick = if (isAuthenticated || isLocalTestMode) onOpenProfile else onSignIn)
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                        .testTag("menu_player_id_badge")
                ) {
                    val statusColor = when {
                        isLocalTestMode -> TacticalCyan
                        isAuthenticated -> TacticalEmerald
                        else -> TacticalAmberBright
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isLocalTestMode -> Icons.Filled.Science
                                isAuthenticated -> Icons.Filled.VerifiedUser
                                else -> Icons.Filled.Lock
                            },
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Column {
                            Text(
                                text = when {
                                    isLocalTestMode -> stringResource(R.string.mode_local_test_badge)
                                    isAuthenticated -> stringResource(R.string.mode_account_badge)
                                    else -> stringResource(R.string.mode_signed_out_badge)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = statusColor,
                                    fontSize = 7.5.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                modifier = if (isLocalTestMode) Modifier.testTag("local_test_mode_badge") else Modifier
                            )
                            Text(
                                text = when {
                                    isLocalTestMode -> "NO ACCOUNT"
                                    isAuthenticated -> playerId.ifBlank { "LOADING…" }
                                    else -> stringResource(R.string.action_sign_in)
                                },
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = TacticalBone,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(TacticalBorder.copy(alpha = 0.7f))
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MonetizationOn,
                            contentDescription = null,
                            tint = TacticalAmberBright,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$credits CR",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = TacticalAmberBright,
                                fontSize = 10.sp
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(TacticalBorder.copy(alpha = 0.7f))
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.testTag("menu_gems_badge")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Diamond,
                            contentDescription = stringResource(R.string.currency_gems),
                            tint = TacticalCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "$gems",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = TacticalCyan,
                                fontSize = 10.sp
                            )
                        )
                    }

                    Text(
                        text = "LV.$playerLevel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalEmerald,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp
                        ),
                        modifier = Modifier.testTag("menu_level_badge")
                    )
                }
            }

            // Bottom Compact Command Area: Horizontal Icon-Only Dock (left) + Sleek Action Card (right)
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Compact horizontal icon-only navigation dock (no text labels)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xC20D1217))
                        .border(1.dp, TacticalBorder.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                        .padding(6.dp)
                ) {
                    HomeCategoryButton(
                        title = stringResource(R.string.home_cat_combat),
                        icon = Icons.Filled.MilitaryTech,
                        accentColor = TacticalAmberBright,
                        selected = selectedSection == HomeSection.COMBAT,
                        showAttentionDot = !isPlayUnlocked,
                        testTag = "home_section_combat",
                        onClick = { selectedSection = HomeSection.COMBAT }
                    )
                    HomeCategoryButton(
                        title = stringResource(R.string.home_cat_shop),
                        icon = Icons.Filled.Storefront,
                        accentColor = TacticalAmberBright,
                        selected = selectedSection == HomeSection.SHOP,
                        testTag = "home_section_shop",
                        onClick = { selectedSection = HomeSection.SHOP }
                    )
                    HomeCategoryButton(
                        title = stringResource(R.string.home_cat_equipment_menu),
                        icon = Icons.Filled.Checkroom,
                        accentColor = TacticalCyan,
                        selected = selectedSection == HomeSection.EQUIPMENT,
                        testTag = "home_section_equipment",
                        onClick = { selectedSection = HomeSection.EQUIPMENT }
                    )
                    HomeCategoryButton(
                        title = stringResource(R.string.home_cat_settings),
                        icon = Icons.Filled.Tune,
                        accentColor = TacticalAmber,
                        selected = selectedSection == HomeSection.SETTINGS,
                        testTag = "home_section_settings",
                        onClick = { selectedSection = HomeSection.SETTINGS }
                    )
                    HomeCategoryButton(
                        title = stringResource(R.string.home_cat_profile),
                        icon = when {
                            isLocalTestMode -> Icons.Filled.Science
                            isAuthenticated -> Icons.Filled.VerifiedUser
                            else -> Icons.Filled.Badge
                        },
                        accentColor = when {
                            isLocalTestMode -> TacticalCyan
                            isAuthenticated -> TacticalEmerald
                            else -> TacticalAmberBright
                        },
                        selected = selectedSection == HomeSection.PROFILE,
                        showAttentionDot = !isAuthenticated && !isLocalTestMode,
                        testTag = "home_section_profile",
                        onClick = { selectedSection = HomeSection.PROFILE }
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Compact, organized floating Action Card anchored bottom-right
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier.weight(1f)
                ) {
                    AnimatedContent(
                        targetState = selectedSection,
                        transitionSpec = {
                            fadeIn(tween(170)) togetherWith fadeOut(tween(130))
                        },
                        label = "home_section_panel",
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .fillMaxWidth()
                    ) { section ->
                        when (section) {
                            HomeSection.COMBAT -> CombatSectionCard(
                                unlockedStageLabel = unlockedStageLabel,
                                playLocked = !isPlayUnlocked,
                                difficulty = difficulty,
                                onSelectDifficulty = onSelectDifficulty,
                                onDeploy = onDeploy,
                                onOpenCampaign = onOpenCampaign
                            )

                            HomeSection.SHOP -> ShopSectionCard(
                                credits = credits,
                                onOpenStore = onOpenStore
                            )

                            HomeSection.EQUIPMENT -> EquipmentSectionCard(
                                ownedCount = ownedCount,
                                onOpenEquipment = onOpenEquipment
                            )

                            HomeSection.SETTINGS -> SettingsSectionCard(
                                graphicsPreset = graphicsPreset,
                                audioSettings = audioSettings,
                                activeMusicTitle = activeMusicTitle,
                                onSelectGraphicsPreset = onSelectGraphicsPreset,
                                onOpenGraphicsSettings = onOpenGraphicsSettings,
                                onOpenMusicSettings = onOpenMusicSettings,
                                onOpenAudioSettings = onOpenAudioSettings,
                                onOpenControls = onOpenControls
                            )

                            HomeSection.PROFILE -> ProfileSectionCard(
                                playerId = playerId,
                                isAuthenticated = isAuthenticated,
                                isLocalTestMode = isLocalTestMode,
                                bestScore = bestScore,
                                bestWave = bestWave,
                                totalPlaytimeSeconds = totalPlaytimeSeconds,
                                stagesCleared = stagesCleared,
                                totalWins = totalWins,
                                totalLosses = totalLosses,
                                onOpenProfile = onOpenProfile,
                                onSignIn = onSignIn,
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeCategoryButton(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    showAttentionDot: Boolean = false
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) accentColor.copy(alpha = 0.22f)
                else TacticalSurface.copy(alpha = 0.45f)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accentColor else TacticalBorder.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (selected) accentColor else TacticalMuted.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp)
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .width(16.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(accentColor)
            )
        }
        if (showAttentionDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 5.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(TacticalAmberBright)
            )
        }
    }
}

@Composable
private fun CombatSectionCard(
    unlockedStageLabel: String,
    playLocked: Boolean,
    difficulty: Difficulty,
    onSelectDifficulty: (Difficulty) -> Unit,
    onDeploy: () -> Unit,
    onOpenCampaign: () -> Unit
) {
    val accent = if (playLocked) TacticalAmberBright else TacticalAmberBright
    SectionCardShell(
        title = stringResource(R.string.home_section_combat_title),
        badgeText = if (playLocked) stringResource(R.string.home_deploy_gate_sub) else unlockedStageLabel,
        badgeColor = accent
    ) {
        // Compact segmented difficulty selector
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(Color(0x990A0E12))
                .border(1.dp, TacticalBorder.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                .padding(3.dp)
        ) {
            Difficulty.entries.forEach { diff ->
                val selected = diff == difficulty
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (selected) TacticalAmber.copy(alpha = 0.24f)
                            else Color.Transparent
                        )
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) TacticalAmber else Color.Transparent,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .clickable { onSelectDifficulty(diff) }
                        .padding(horizontal = 4.dp)
                        .testTag("difficulty_${diff.name.lowercase()}")
                ) {
                    Text(
                        text = diff.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (selected) TacticalAmberBright else TacticalMuted,
                            fontSize = 10.sp,
                            letterSpacing = 0.9.sp
                        )
                    )
                }
            }
        }

        // Compact Deploy + Campaign buttons
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onDeploy,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TacticalAmber,
                    contentColor = TacticalBg
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1.25f)
                    .heightIn(min = 48.dp)
                    .testTag("deploy_button")
            ) {
                Icon(
                    imageVector = if (playLocked) Icons.Filled.Lock else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (playLocked) stringResource(R.string.home_deploy_gate_title) else stringResource(R.string.action_deploy),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = TacticalBg,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                )
            }

            OutlinedButton(
                onClick = onOpenCampaign,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.2.dp, TacticalAmber.copy(alpha = 0.72f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = TacticalSurface.copy(alpha = 0.65f),
                    contentColor = TacticalBone
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("campaign_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.GridView,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.action_campaign),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        letterSpacing = 1.1.sp,
                        fontSize = 11.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun ShopSectionCard(
    credits: Int,
    onOpenStore: () -> Unit
) {
    SectionCardShell(
        title = "SHOP",
        badgeText = "$credits CR",
        badgeColor = TacticalAmberBright
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Weapons • Armor • Gear • Boosts",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = TacticalMuted,
                    fontSize = 11.sp
                ),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onOpenStore,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TacticalAmber,
                    contentColor = TacticalBg
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("home_open_store_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Storefront,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "OPEN",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBg,
                        letterSpacing = 1.2.sp,
                        fontSize = 11.5.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun EquipmentSectionCard(
    ownedCount: Int,
    onOpenEquipment: () -> Unit
) {
    SectionCardShell(
        title = "EQUIPMENT",
        badgeText = "$ownedCount OWNED",
        badgeColor = TacticalCyan
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "5 Slots • Forge 3→1 • Loadout",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = TacticalMuted,
                    fontSize = 11.sp
                ),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onOpenEquipment,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TacticalCyan,
                    contentColor = TacticalBg
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("home_open_equipment_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Checkroom,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "OPEN",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBg,
                        letterSpacing = 1.2.sp,
                        fontSize = 11.5.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    graphicsPreset: GraphicsPreset,
    audioSettings: AudioSettings,
    activeMusicTitle: String,
    onSelectGraphicsPreset: (GraphicsPreset) -> Unit,
    onOpenGraphicsSettings: () -> Unit,
    onOpenMusicSettings: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onOpenControls: () -> Unit
) {
    val masterPct = (audioSettings.masterVolume.coerceIn(0f, 1f) * 100f).roundToInt()
    val audioActive = audioSettings.isAudioAudible()

    SectionCardShell(
        title = stringResource(R.string.home_section_settings_title),
        badgeText = "${graphicsPreset.shortLabel} • MIX $masterPct%",
        badgeColor = if (audioActive) graphicsPreset.accentColor() else TacticalMuted
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.home_graphics_label),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TacticalMuted,
                    fontSize = 8.sp,
                    letterSpacing = 1.sp
                )
            )
            GraphicsPresetSelector(
                selectedPreset = graphicsPreset,
                onSelectPreset = onSelectGraphicsPreset,
                tagPrefix = "menu_graphics"
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onOpenMusicSettings,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.2.dp, TacticalCyan.copy(alpha = 0.72f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = TacticalSurface.copy(alpha = 0.65f),
                    contentColor = TacticalBone
                ),
                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("menu_music_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.LibraryMusic,
                    contentDescription = activeMusicTitle,
                    tint = TacticalCyan,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.action_music),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        letterSpacing = 0.7.sp,
                        fontSize = 9.5.sp
                    )
                )
            }

            OutlinedButton(
                onClick = onOpenAudioSettings,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(
                    1.2.dp,
                    if (audioActive) TacticalEmerald.copy(alpha = 0.72f) else TacticalBorder
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = TacticalSurface.copy(alpha = 0.65f),
                    contentColor = TacticalBone
                ),
                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("menu_audio_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = if (audioActive) TacticalEmerald else TacticalMuted,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.action_audio),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        letterSpacing = 0.7.sp,
                        fontSize = 9.5.sp
                    )
                )
            }

            OutlinedButton(
                onClick = onOpenGraphicsSettings,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.2.dp, graphicsPreset.accentColor().copy(alpha = 0.75f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = TacticalSurface.copy(alpha = 0.65f),
                    contentColor = TacticalBone
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1.05f)
                    .heightIn(min = 48.dp)
                    .testTag("menu_graphics_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = graphicsPreset.accentColor(),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.action_graphics),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        letterSpacing = 0.7.sp,
                        fontSize = 9.5.sp
                    )
                )
            }

            OutlinedButton(
                onClick = onOpenControls,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.2.dp, TacticalAmber.copy(alpha = 0.72f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = TacticalSurface.copy(alpha = 0.65f),
                    contentColor = TacticalBone
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1.05f)
                    .heightIn(min = 48.dp)
                    .testTag("menu_controls_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SportsEsports,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.action_controls),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        letterSpacing = 0.7.sp,
                        fontSize = 9.5.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun ProfileSectionCard(
    playerId: String,
    isAuthenticated: Boolean,
    isLocalTestMode: Boolean,
    bestScore: Int,
    bestWave: Int,
    totalPlaytimeSeconds: Long,
    stagesCleared: Int,
    totalWins: Int,
    totalLosses: Int,
    onOpenProfile: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    val totalMatches = totalWins + totalLosses
    val statsSummary = if (!isAuthenticated && !isLocalTestMode) {
        stringResource(R.string.home_deploy_gate_sub)
    } else if (totalMatches > 0 || totalPlaytimeSeconds > 0L || stagesCleared > 0) {
        "${formatPlaytime(totalPlaytimeSeconds)} • $stagesCleared CLRD • ${totalWins}W/${totalLosses}L"
    } else if (bestScore > 0) {
        "${stringResource(R.string.label_best)} $bestScore • W$bestWave"
    } else if (isLocalTestMode) {
        stringResource(R.string.mode_local_test_sub)
    } else {
        stringResource(R.string.home_no_record_yet)
    }

    SectionCardShell(
        title = stringResource(R.string.home_section_profile_title),
        badgeText = when {
            isLocalTestMode -> stringResource(R.string.mode_local_test_badge)
            isAuthenticated -> stringResource(R.string.mode_account_badge)
            else -> stringResource(R.string.mode_signed_out_badge)
        },
        badgeColor = when {
            isLocalTestMode -> TacticalCyan
            isAuthenticated -> TacticalEmerald
            else -> TacticalAmberBright
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(TacticalSurface.copy(alpha = 0.62f))
                .border(1.dp, TacticalBorder.copy(alpha = 0.7f), RoundedCornerShape(9.dp))
                .clickable(onClick = onOpenProfile)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = if (totalMatches > 0 || bestScore > 0) TacticalAmberBright else TacticalMuted,
                modifier = Modifier.size(17.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isLocalTestMode -> "NO ACCOUNT"
                        isAuthenticated -> playerId.ifBlank { "LOADING…" }
                        else -> stringResource(R.string.mode_signed_out_badge)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        fontSize = 11.sp
                    )
                )
                Text(
                    text = statsSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (totalMatches > 0 || totalPlaytimeSeconds > 0L || stagesCleared > 0 || bestScore > 0) {
                            TacticalAmberBright
                        } else {
                            TacticalMuted
                        },
                        fontSize = 8.5.sp
                    )
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onOpenProfile,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.2.dp, TacticalCyan.copy(alpha = 0.72f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = TacticalCyan.copy(alpha = 0.14f),
                    contentColor = TacticalCyan
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("home_open_profile_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.BarChart,
                    contentDescription = null,
                    tint = TacticalCyan,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.profile_view_button),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalCyan,
                        letterSpacing = 0.9.sp,
                        fontSize = 10.5.sp
                    )
                )
            }

            if (!isLocalTestMode && !isAuthenticated) {
                Button(
                    onClick = onSignIn,
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TacticalAmber,
                        contentColor = TacticalBg
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("menu_sign_in_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.action_sign_in),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TacticalBg,
                            letterSpacing = 0.9.sp,
                            fontSize = 10.5.sp
                        )
                    )
                }
            } else if (!isLocalTestMode) {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.2.dp, TacticalCrimson.copy(alpha = 0.72f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = TacticalCrimson.copy(alpha = 0.14f),
                        contentColor = TacticalCrimson
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("menu_sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = stringResource(R.string.action_sign_out),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.action_sign_out).uppercase(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = TacticalCrimson,
                            letterSpacing = 0.9.sp,
                            fontSize = 10.5.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCardShell(
    title: String,
    badgeText: String,
    badgeColor: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xC90D1217))
            .border(1.dp, TacticalBorder.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
    ) {
        // Sleek accent top hairline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            badgeColor.copy(alpha = 0.9f),
                            badgeColor.copy(alpha = 0.25f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        letterSpacing = 1.4.sp,
                        fontSize = 10.sp
                    )
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .border(0.8.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = badgeColor,
                            fontSize = 8.sp,
                            letterSpacing = 0.8.sp
                        )
                    )
                }
            }
            content()
        }
    }
}
