package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Waves
import com.example.game.MissionType
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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
import com.example.BuildConfig
import com.example.R
import com.example.game.CampaignData
import com.example.game.CampaignPage
import com.example.game.ChapterSpec
import com.example.game.DevelopmentAccessConfig
import com.example.game.Difficulty
import com.example.game.StageSpec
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
import kotlinx.coroutines.flow.distinctUntilChanged

internal fun resolveSandboxStageOverride(
    isLocalTestMode: Boolean,
    isDebugBuild: Boolean = BuildConfig.DEBUG,
    enabled: Boolean = DevelopmentAccessConfig.ENABLED
): Boolean = isLocalTestMode && DevelopmentAccessConfig.isSandboxActive(
    isDebugBuild = isDebugBuild,
    enabled = enabled
)

@Composable
fun CampaignSelectOverlay(
    selectedChapterIndex: Int,
    selectedStage: StageSpec,
    unlockedGlobalStage: Int,
    stageStars: Map<Int, Int>,
    difficulty: Difficulty,
    credits: Int,
    ownedCount: Int,
    onSelectChapter: (Int) -> Unit,
    onSelectStage: (StageSpec) -> Unit,
    onDeployStage: (StageSpec) -> Unit,
    onOpenStore: () -> Unit,
    onOpenEquipment: () -> Unit,
    onBack: () -> Unit,
    campaignPage: CampaignPage = CampaignPage.CHAPTERS,
    onOpenChapterStages: (Int) -> Unit = onSelectChapter,
    onBackToChapters: () -> Unit = {},
    isAuthenticated: Boolean = true,
    isLocalTestMode: Boolean = false,
    playerId: String = "",
    onSignIn: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // System Back on the Stage Selection page returns to Chapter Selection
    BackHandler(enabled = campaignPage == CampaignPage.STAGES) {
        onBackToChapters()
    }

    val sandboxStageOverride = resolveSandboxStageOverride(isLocalTestMode = isLocalTestMode)
    val hasPlayAccess = isAuthenticated || sandboxStageOverride
    val clampedSelectedChapter = CampaignData.sanitizeSavedChapterIndex(selectedChapterIndex)
    val activeChapter = CampaignData.getChapter(clampedSelectedChapter)
    val totalStars = stageStars.entries.sumOf { (idx, stars) ->
        if (idx in 0 until CampaignData.TOTAL_STAGES && stars > 0) stars.coerceAtMost(3) else 0
    }
    val maxTotalStars = (CampaignData.TOTAL_STAGES * 3).coerceAtLeast(3)
    val totalCleared = stageStars.count { (idx, stars) ->
        idx in 0 until CampaignData.TOTAL_STAGES && stars > 0
    }

    // Hoisted pagerState preserves the focused chapter across Chapter <-> Stage round-trips
    val pagerState = rememberPagerState(
        initialPage = clampedSelectedChapter,
        pageCount = { CampaignData.CHAPTER_COUNT }
    )

    // Swiping navigates chapters and updates selectedChapterIndex WITHOUT opening Stage Selection
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                if (settled != selectedChapterIndex) {
                    onSelectChapter(settled)
                }
            }
    }

    // Keep carousel aligned when returning from Stages or when selectedChapterIndex changes externally
    LaunchedEffect(clampedSelectedChapter, campaignPage) {
        if (campaignPage == CampaignPage.CHAPTERS &&
            !pagerState.isScrollInProgress &&
            pagerState.currentPage != clampedSelectedChapter
        ) {
            pagerState.scrollToPage(clampedSelectedChapter)
        }
    }

    val backdropChapter = if (campaignPage == CampaignPage.CHAPTERS) {
        CampaignData.getChapter(pagerState.currentPage.coerceIn(0, CampaignData.CHAPTER_COUNT - 1))
    } else {
        activeChapter
    }
    val backdropUnlocked = backdropChapter.stages.first().globalIndex <= unlockedGlobalStage

    val animatedAccent by animateColorAsState(
        targetValue = if (backdropUnlocked) backdropChapter.accentColor else MonoMid,
        animationSpec = tween(durationMillis = 320),
        label = "chapter_accent"
    )
    val animatedAtmoTop by animateColorAsState(
        targetValue = if (backdropUnlocked) backdropChapter.atmosphereTop else Color(0x18181818),
        animationSpec = tween(durationMillis = 380),
        label = "chapter_atmo_top"
    )
    val animatedAtmoBottom by animateColorAsState(
        targetValue = if (backdropUnlocked) backdropChapter.atmosphereBottom else Color(0x180C0C0C),
        animationSpec = tween(durationMillis = 380),
        label = "chapter_atmo_bottom"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Active chapter map image as full-bleed subtle backdrop (grayscale if chapter is locked)
        Image(
            painter = painterResource(id = backdropChapter.mapBackgroundRes),
            contentDescription = stringResource(R.string.campaign_map_bg_desc),
            contentScale = ContentScale.Crop,
            colorFilter = if (backdropUnlocked) null else GrayscaleColorFilter,
            modifier = Modifier
                .fillMaxSize()
                .alpha(
                    when {
                        campaignPage == CampaignPage.CHAPTERS && backdropUnlocked -> 0.30f
                        campaignPage == CampaignPage.CHAPTERS -> 0.16f
                        backdropUnlocked -> 0.24f
                        else -> 0.16f
                    }
                )
        )

        // Deep atmospheric vignette tinted by active chapter (neutral monochrome when locked)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (campaignPage == CampaignPage.CHAPTERS) {
                            listOf(
                                Color(0xEA060A0F),
                                Color(0xD80A1016),
                                Color(0xF206090D)
                            )
                        } else {
                            listOf(
                                Color(0xF00B0F13),
                                Color(0xE810161C),
                                Color(0xF20B0E12)
                            )
                        }
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            animatedAtmoTop.copy(alpha = (animatedAtmoTop.alpha * 1.45f).coerceAtMost(0.42f)),
                            Color.Transparent,
                            animatedAtmoBottom.copy(alpha = (animatedAtmoBottom.alpha * 1.45f).coerceAtMost(0.45f))
                        )
                    )
                )
        )

        // Animated topographic map, coordinate grid, radar sweep, drifting motes
        WarRoomMapBackdrop(
            accentColor = animatedAccent,
            chapterNumber = backdropChapter.number
        )

        // Strict page separation: full-screen Chapter Selection vs full-screen Stage Selection
        AnimatedContent(
            targetState = campaignPage,
            transitionSpec = {
                if (targetState == CampaignPage.STAGES) {
                    (fadeIn(tween(240)) + slideInHorizontally(tween(280)) { it / 8 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(240)) { -it / 10 })
                } else {
                    (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { -it / 10 }) togetherWith
                        (fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 8 })
                }
            },
            label = "campaign_page_transition",
            modifier = Modifier.fillMaxSize()
        ) { page ->
            when (page) {
                CampaignPage.CHAPTERS -> {
                    CampaignChapterSelectPage(
                        chapters = CampaignData.chapters,
                        pagerState = pagerState,
                        unlockedGlobalStage = unlockedGlobalStage,
                        stageStars = stageStars,
                        isAuthRequired = !hasPlayAccess,
                        onSignIn = onSignIn,
                        onOpenChapterStages = { idx -> onOpenChapterStages(idx) },
                        onBack = onBack,
                        isStageOverrideActive = sandboxStageOverride
                    )
                }

                CampaignPage.STAGES -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.displayCutout)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .testTag("stage_selection_page")
                    ) {
                        // Existing Stage Selection header (Back returns to Chapter Selection)
                        CampaignHeaderBar(
                            totalCleared = totalCleared,
                            totalStars = totalStars,
                            maxTotalStars = maxTotalStars,
                            difficulty = difficulty,
                            credits = credits,
                            ownedCount = ownedCount,
                            accentColor = animatedAccent,
                            isAuthenticated = hasPlayAccess,
                            isStageOverrideActive = sandboxStageOverride,
                            playerId = playerId,
                            onSignIn = onSignIn,
                            onOpenStore = onOpenStore,
                            onOpenEquipment = onOpenEquipment,
                            onBack = onBackToChapters
                        )

                        // Active Chapter Operations Board (15 stages + banner + briefing dock)
                        AnimatedContent(
                            targetState = activeChapter,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(140))
                            },
                            label = "active_chapter_stages",
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) { chapter ->
                            val chapterUnlocked = chapter.stages.first().globalIndex <= unlockedGlobalStage
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (chapterUnlocked) {
                                            Brush.verticalGradient(
                                                listOf(Color(0xE00A1017), Color(0xEC070C12))
                                            )
                                        } else {
                                            Brush.verticalGradient(
                                                listOf(Color(0xE20E0E10), Color(0xEC09090B))
                                            )
                                        }
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (chapterUnlocked) chapter.accentColor.copy(alpha = 0.46f) else MonoDim.copy(alpha = 0.68f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                ChapterTheaterBanner(
                                    chapter = chapter,
                                    chapterUnlocked = chapterUnlocked,
                                    isStageOverrideActive = sandboxStageOverride,
                                    stageStars = stageStars
                                )

                                TacticalStageMap(
                                    chapter = chapter,
                                    selectedStage = selectedStage,
                                    unlockedGlobalStage = unlockedGlobalStage,
                                    stageStars = stageStars,
                                    onSelectStage = onSelectStage,
                                    isStageOverrideActive = sandboxStageOverride,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                )

                                MissionBriefingDock(
                                    chapter = chapter,
                                    stage = selectedStage,
                                    unlockedGlobalStage = unlockedGlobalStage,
                                    earnedStars = stageStars[selectedStage.globalIndex] ?: 0,
                                    isAuthRequired = !hasPlayAccess,
                                    isStageOverrideActive = sandboxStageOverride,
                                    onDeploy = { if (hasPlayAccess) onDeployStage(selectedStage) else onSignIn() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CampaignHeaderBar(
    totalCleared: Int,
    totalStars: Int,
    maxTotalStars: Int,
    difficulty: Difficulty,
    credits: Int,
    ownedCount: Int,
    accentColor: Color,
    isAuthenticated: Boolean,
    isStageOverrideActive: Boolean,
    playerId: String,
    onSignIn: () -> Unit,
    onOpenStore: () -> Unit,
    onOpenEquipment: () -> Unit,
    onBack: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(TacticalSurface.copy(alpha = 0.92f))
                    .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
                    .testTag("campaign_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = TacticalBone
                )
            }

            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.title_campaign),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = TacticalBone,
                            letterSpacing = 2.6.sp,
                            fontSize = 18.sp
                        )
                    )
                    if (isStageOverrideActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(TacticalCyan.copy(alpha = 0.16f))
                                .border(0.8.dp, TacticalCyan.copy(alpha = 0.72f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                .testTag("campaign_test_access_badge")
                        ) {
                            Text(
                                text = stringResource(R.string.campaign_test_access),
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalCyan,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 8.sp,
                                    letterSpacing = 0.7.sp
                                )
                            )
                        }
                    }
                }
                Text(
                    text = if (playerId.isNotBlank()) {
                        "${stringResource(R.string.campaign_subtitle)} • $playerId"
                    } else {
                        stringResource(R.string.campaign_subtitle)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = accentColor,
                        letterSpacing = 1.2.sp,
                        fontSize = 9.5.sp
                    )
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!isAuthenticated) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TacticalAmber.copy(alpha = 0.2f))
                        .border(1.dp, TacticalAmberBright, RoundedCornerShape(8.dp))
                        .clickable(onClick = onSignIn)
                        .padding(horizontal = 9.dp)
                        .testTag("campaign_sign_in_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_sign_in),
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalAmberBright,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp
                        )
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalSurface.copy(alpha = 0.92f))
                    .border(1.dp, TacticalAmber.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenStore)
                    .padding(horizontal = 9.dp)
                    .testTag("campaign_store_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Storefront,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${stringResource(R.string.action_store)} • $credits",
                    maxLines = 1,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalAmberBright,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp
                    )
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalSurface.copy(alpha = 0.92f))
                    .border(1.dp, TacticalCyan.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenEquipment)
                    .padding(horizontal = 9.dp)
                    .testTag("campaign_equipment_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Checkroom,
                    contentDescription = null,
                    tint = TacticalCyan,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${stringResource(R.string.action_equipment)} ($ownedCount)",
                    maxLines = 1,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp
                    )
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalSurface.copy(alpha = 0.88f))
                    .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "$totalCleared/${CampaignData.TOTAL_STAGES}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalBone,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                )
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(TacticalBg)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(
                                (totalCleared.toFloat() / CampaignData.TOTAL_STAGES.toFloat()).coerceIn(0f, 1f)
                            )
                            .background(TacticalEmerald)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalSurface.copy(alpha = 0.88f))
                    .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = difficulty.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalMuted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(TacticalSurface.copy(alpha = 0.92f))
                    .border(1.dp, TacticalAmber.copy(alpha = 0.68f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = TacticalAmberBright,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "$totalStars / $maxTotalStars",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        fontSize = 10.5.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun ChapterTheaterBanner(
    chapter: ChapterSpec,
    chapterUnlocked: Boolean,
    isStageOverrideActive: Boolean,
    stageStars: Map<Int, Int>
) {
    val chapterClearedCount = chapter.stages.count { (stageStars[it.globalIndex] ?: 0) > 0 }
    val allCleared = chapterUnlocked && chapterClearedCount == chapter.stages.size
    val statusText = when {
        allCleared -> stringResource(R.string.campaign_cleared)
        chapterUnlocked -> stringResource(R.string.campaign_active)
        isStageOverrideActive -> stringResource(R.string.campaign_test_locked_status)
        else -> stringResource(R.string.campaign_locked)
    }
    val statusColor = when {
        allCleared -> TacticalEmerald
        chapterUnlocked -> chapter.accentColor
        isStageOverrideActive -> TacticalCyan
        else -> MonoMid
    }
    val bannerAccent = when {
        chapterUnlocked -> chapter.accentColor
        isStageOverrideActive -> TacticalCyan
        else -> MonoMid
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        if (chapterUnlocked) chapter.accentColor.copy(alpha = 0.16f) else MonoDark.copy(alpha = 0.85f),
                        if (chapterUnlocked) TacticalBg.copy(alpha = 0.72f) else Color(0xCC0D0D0D)
                    )
                )
            )
            .border(1.dp, bannerAccent.copy(alpha = if (chapterUnlocked) 0.34f else 0.50f), RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = chapter.number.toString().padStart(2, '0'),
            style = MaterialTheme.typography.displayLarge.copy(
                color = bannerAccent.copy(alpha = 0.10f),
                fontSize = 36.sp,
                lineHeight = 32.sp
            ),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = (-4).dp, y = 1.dp)
        )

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
                        .clip(RoundedCornerShape(4.dp))
                        .background(bannerAccent.copy(alpha = 0.22f))
                        .border(1.dp, bannerAccent, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = chapter.code,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = bannerAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    )
                }
                Text(
                    text = chapter.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (chapterUnlocked) TacticalBone else MonoBright.copy(alpha = 0.85f),
                        fontSize = 13.5.sp,
                        letterSpacing = 1.sp
                    )
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(statusColor.copy(alpha = 0.18f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp
                        )
                    )
                }
                Text(
                    text = "${chapter.primaryMapTheme.displayName} • ${chapter.theaterBrief}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = if (chapterUnlocked) TacticalMuted else MonoMid,
                        fontSize = 10.sp
                    )
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                chapter.stages.filter { it.isBossStage }.forEach { bossStage ->
                    val lvl = bossStage.bossLevel
                    val cleared = chapterUnlocked && (stageStars[bossStage.globalIndex] ?: 0) > 0
                    val c = if (!chapterUnlocked) {
                        MonoDim
                    } else {
                        when (lvl) {
                            1 -> TacticalAmberBright
                            2 -> Color(0xFFF97316)
                            else -> TacticalCrimson
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (cleared) c.copy(alpha = 0.24f) else Color(0xAA0C0F12))
                            .border(
                                width = 1.dp,
                                color = c.copy(alpha = if (cleared) 0.9f else 0.55f),
                                shape = RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = if (chapterUnlocked) c.copy(alpha = if (cleared) 1f else 0.7f) else MonoMid,
                            modifier = Modifier.size(9.dp)
                        )
                        Text(
                            text = "S${bossStage.stageNumber.toString().padStart(2, '0')} L$lvl",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (cleared) TacticalBone else if (chapterUnlocked) TacticalMuted else MonoMid,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionBriefingDock(
    chapter: ChapterSpec,
    stage: StageSpec,
    unlockedGlobalStage: Int,
    earnedStars: Int,
    isAuthRequired: Boolean,
    isStageOverrideActive: Boolean,
    onDeploy: () -> Unit
) {
    val isUnlocked = stage.globalIndex <= unlockedGlobalStage
    val isTestAccess = !isUnlocked && isStageOverrideActive
    val canDeploy = (isUnlocked || isTestAccess) && !isAuthRequired
    val dockAccent = when {
        isUnlocked -> chapter.accentColor
        isTestAccess -> TacticalCyan
        else -> MonoMid
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isUnlocked) {
                    Brush.horizontalGradient(
                        listOf(
                            chapter.accentColor.copy(alpha = 0.12f),
                            TacticalBg.copy(alpha = 0.92f),
                            Color(0xEC091016)
                        )
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(Color(0xE0101012), Color(0xE80C0C0E))
                    )
                }
            )
            .border(
                width = 1.dp,
                color = when {
                    canDeploy && isUnlocked -> chapter.accentColor.copy(alpha = 0.56f)
                    isTestAccess -> TacticalCyan.copy(alpha = 0.56f)
                    else -> MonoDim.copy(alpha = 0.68f)
                },
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("mission_briefing_dock")
    ) {
        // Mini map thumbnail for selected stage (color if active/completed, grayscale if locked)
        Box(
            modifier = Modifier
                .width(58.dp)
                .height(38.dp)
                .clip(RoundedCornerShape(7.dp))
                .border(
                    width = 1.2.dp,
                    color = when {
                        isUnlocked -> chapter.accentColor.copy(alpha = 0.80f)
                        isTestAccess -> TacticalCyan.copy(alpha = 0.68f)
                        else -> MonoDim
                    },
                    shape = RoundedCornerShape(7.dp)
                )
        ) {
            Image(
                painter = painterResource(id = stage.mapBackgroundRes),
                contentDescription = stage.mapTheme.displayName,
                contentScale = ContentScale.Crop,
                colorFilter = if (isUnlocked) null else GrayscaleColorFilter,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        AnimatedContent(
            targetState = stage,
            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
            modifier = Modifier.weight(1f),
            label = "stage_brief"
        ) { st ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val missionColor = when (st.missionType) {
                    MissionType.SANDBOX -> TacticalCyan
                    MissionType.ELIMINATION -> TacticalCyan
                    MissionType.HOLDOUT -> Color(0xFFF97316)
                    MissionType.PRIORITY_TARGET -> TacticalAmberBright
                    MissionType.SURVIVAL -> TacticalEmerald
                    MissionType.BOSS_HUNT -> TacticalCrimson
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "CH ${st.chapterNumber.toString().padStart(2, '0')} • STAGE ${st.stageNumber.toString().padStart(2, '0')}",
                        maxLines = 1,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = when {
                                canDeploy && isUnlocked -> chapter.accentColor
                                isTestAccess -> TacticalCyan
                                else -> MonoBright.copy(alpha = 0.85f)
                            },
                            fontSize = 12.5.sp,
                            letterSpacing = 0.9.sp
                        )
                    )

                    // Mission Archetype Chip
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(missionColor.copy(alpha = 0.20f))
                            .border(1.dp, missionColor.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                            .testTag("mission_type_chip")
                    ) {
                        Text(
                            text = st.missionType.shortLabel,
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = missionColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 8.sp,
                                letterSpacing = 0.8.sp
                            )
                        )
                    }

                    if (isTestAccess) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(TacticalCyan.copy(alpha = 0.16f))
                                .border(0.8.dp, TacticalCyan.copy(alpha = 0.72f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                .testTag("briefing_test_access_badge")
                        ) {
                            Text(
                                text = stringResource(R.string.campaign_test_access),
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalCyan,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 7.5.sp,
                                    letterSpacing = 0.6.sp
                                )
                            )
                        }
                    }

                    Text(
                        text = buildString {
                            if (st.stageName.isNotBlank()) {
                                append(st.stageName.uppercase())
                                append(" • ")
                            }
                            if (st.location.isNotBlank()) append(st.location) else append(st.mapTheme.displayName)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isUnlocked) TacticalBone.copy(alpha = 0.85f) else MonoMid,
                            fontSize = 9.sp
                        )
                    )
                    if (st.isBossStage) {
                        val bossColor = if (!isUnlocked) {
                            MonoMid
                        } else {
                            when (st.bossLevel) {
                                1 -> TacticalAmberBright
                                2 -> Color(0xFFF97316)
                                else -> TacticalCrimson
                            }
                        }
                        val bossLabel = if (st.bossName.isNotBlank()) {
                            st.bossName.uppercase()
                        } else when (st.bossLevel) {
                            1 -> stringResource(R.string.campaign_boss_l1)
                            2 -> stringResource(R.string.campaign_boss_l2)
                            else -> stringResource(R.string.campaign_boss_l3)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(bossColor.copy(alpha = 0.2f))
                                .border(1.dp, bossColor.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = bossColor,
                                modifier = Modifier.size(9.dp)
                            )
                            Text(
                                text = bossLabel,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = bossColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp
                                )
                            )
                        }
                    }

                    if (isUnlocked && !isAuthRequired && earnedStars > 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                            for (i in 1..3) {
                                Icon(
                                    imageVector = if (i <= earnedStars) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = null,
                                    tint = if (i <= earnedStars) TacticalAmberBright else TacticalBorder,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (st.missionType == MissionType.SANDBOX || st.isEmptySandboxMap) {
                        IntelChip(icon = Icons.Filled.Shield, text = "EMPTY ARENA")
                        IntelChip(icon = Icons.Filled.Groups, text = "NO AUTO-ENEMIES")
                    } else {
                        when (st.missionType) {
                            MissionType.SANDBOX -> Unit
                            MissionType.PRIORITY_TARGET -> {
                                IntelChip(icon = Icons.Filled.Adjust, text = "${st.hvtTargetCount} HVTs")
                            }
                            MissionType.HOLDOUT -> {
                                IntelChip(icon = Icons.Filled.Shield, text = "PERIMETER HOLD")
                            }
                            MissionType.SURVIVAL -> {
                                IntelChip(icon = Icons.Filled.Timer, text = "HOLD EXTRACTION")
                            }
                            MissionType.BOSS_HUNT -> {
                                IntelChip(icon = Icons.Filled.Warning, text = "LV.${st.bossLevel} TITAN")
                            }
                            MissionType.ELIMINATION -> {
                                IntelChip(icon = Icons.Filled.Groups, text = "${st.totalEnemies} FOES")
                            }
                        }
                        IntelChip(icon = Icons.Filled.Waves, text = stringResource(R.string.campaign_waves_intel))
                        IntelChip(icon = Icons.Filled.Schedule, text = "08:00 TIME")
                        Text(
                            text = "+${st.rewardScore} PTS",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isUnlocked) TacticalEmerald else MonoMid,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Button(
            onClick = onDeploy,
            enabled = isUnlocked || isTestAccess,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = when {
                    isAuthRequired -> TacticalAmberBright
                    isTestAccess -> TacticalCyan
                    else -> dockAccent
                },
                contentColor = TacticalBg,
                disabledContainerColor = MonoDark,
                disabledContentColor = MonoMid
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("campaign_deploy_button")
        ) {
            Icon(
                imageVector = if (canDeploy) Icons.Filled.PlayArrow else Icons.Filled.Lock,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = when {
                    isAuthRequired -> stringResource(R.string.campaign_account_required)
                    isTestAccess -> stringResource(R.string.campaign_test_deploy)
                    !isUnlocked -> stringResource(R.string.campaign_locked)
                    earnedStars > 0 -> stringResource(R.string.campaign_redeploy)
                    else -> stringResource(R.string.action_deploy)
                },
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (isUnlocked || isTestAccess) TacticalBg else MonoMid,
                    letterSpacing = 1.2.sp,
                    fontSize = 11.5.sp
                )
            )
        }
    }
}

@Composable
private fun IntelChip(
    icon: ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TacticalMuted,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalMuted,
                fontSize = 9.sp
            )
        )
    }
}
