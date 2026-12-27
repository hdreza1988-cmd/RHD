package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.game.ChapterSpec
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalMuted
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private fun chamferedCardShape(cutDp: Dp): Shape = GenericShape { size, _ ->
    val c = (cutDp.value / 16f).coerceIn(0.6f, 2f) * (size.minDimension * 0.068f)
    moveTo(c, 0f)
    lineTo(size.width - c, 0f)
    lineTo(size.width, c)
    lineTo(size.width, size.height - c)
    lineTo(size.width - c, size.height)
    lineTo(c, size.height)
    lineTo(0f, size.height - c)
    lineTo(0f, c)
    close()
}

/**
 * Full-screen cinematic holographic Chapter Selection page (Model 5 × Model 6).
 *
 * Displays tall vertical atmospheric cards inside a center-snapping [HorizontalPager]
 * with partial previews of neighboring chapters on both sides.
 * Swiping navigates chapters without opening Stage Selection; tapping a card selects
 * the chapter and transitions to the separate Stage Selection page.
 */
@Composable
fun CampaignChapterSelectPage(
    chapters: List<ChapterSpec>,
    pagerState: PagerState,
    unlockedGlobalStage: Int,
    stageStars: Map<Int, Int>,
    isAuthRequired: Boolean,
    onSignIn: () -> Unit,
    onOpenChapterStages: (Int) -> Unit,
    onBack: () -> Unit,
    isStageOverrideActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val activeIdx = pagerState.currentPage.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
    val activeChapter = chapters[activeIdx]
    val activeUnlocked = activeChapter.stages.first().globalIndex <= unlockedGlobalStage
    val activeAllCleared = activeUnlocked &&
        activeChapter.stages.all { (stageStars[it.globalIndex] ?: 0) > 0 }

    val activeAccent by animateColorAsState(
        targetValue = when {
            activeAllCleared -> TacticalEmerald
            activeUnlocked -> activeChapter.accentColor
            isStageOverrideActive -> com.example.ui.theme.TacticalCyan
            else -> MonoMid
        },
        animationSpec = tween(durationMillis = 320),
        label = "carousel_active_accent"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(top = 6.dp, bottom = 6.dp)
            .testTag("chapter_selection_page")
    ) {
        // Minimal floating top navigation bar — no Store/Equipment/dashboard clutter
        ChapterSelectTopBar(
            activeNumber = activeChapter.number,
            totalChapters = chapters.size,
            activeCode = activeChapter.code,
            accentColor = activeAccent,
            isAuthRequired = isAuthRequired,
            isStageOverrideActive = isStageOverrideActive,
            onSignIn = onSignIn,
            onBack = onBack
        )

        // Full-height responsive horizontal swipe carousel
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val verticalPadding = 8.dp
            val availableH = (maxHeight - verticalPadding * 2).coerceAtLeast(180.dp)
            // Keep cards tall & vertical (portrait ratio ~0.70–0.76) while ensuring
            // both neighboring chapters remain clearly previewed on left & right.
            val idealWidth = availableH * 0.72f
            val maxAllowedWidth = (maxWidth * 0.44f).coerceAtLeast(190.dp)
            val cardWidth = idealWidth.coerceIn(190.dp, maxAllowedWidth)
            val horizontalPad = ((maxWidth - cardWidth) / 2f).coerceAtLeast(16.dp)
            val pageGap = (maxWidth * 0.028f).coerceIn(14.dp, 28.dp)

            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = horizontalPad, vertical = verticalPadding),
                pageSpacing = pageGap,
                beyondViewportPageCount = 2,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapPositionalThreshold = 0.28f
                ),
                key = { page -> chapters[page].index },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("chapter_carousel_pager")
            ) { page ->
                val chapter = chapters[page]
                val firstStageIdx = chapter.stages.first().globalIndex
                val chapterUnlocked = firstStageIdx <= unlockedGlobalStage
                val chapterStars = chapter.stages.sumOf { stageStars[it.globalIndex] ?: 0 }
                val chapterCleared = chapter.stages.count { (stageStars[it.globalIndex] ?: 0) > 0 }

                val rawOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                val absOffset = rawOffset.absoluteValue.coerceIn(0f, 1.5f)
                val focusFraction = (1f - absOffset).coerceIn(0f, 1f)
                val scale = lerp(0.84f, 1.0f, focusFraction)
                val cardAlpha = lerp(0.58f, 1.0f, focusFraction)
                val yOffsetPx = lerp(10f, 0f, focusFraction)

                HolographicChapterCard(
                    chapter = chapter,
                    unlocked = chapterUnlocked,
                    clearedCount = chapterCleared,
                    stars = chapterStars,
                    stageStars = stageStars,
                    focusFraction = focusFraction,
                    parallaxFraction = rawOffset.coerceIn(-1.2f, 1.2f),
                    cardHeight = availableH,
                    isStageOverrideActive = isStageOverrideActive,
                    onClick = { onOpenChapterStages(chapter.index) },
                    modifier = Modifier
                        .width(cardWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = cardAlpha
                            translationY = yOffsetPx.dp.toPx()
                        }
                )
            }
        }

        // Sleek holographic 10-chapter pagination rail (tapping navigates carousel only)
        ChapterCarouselPagination(
            chapters = chapters,
            currentIndex = activeIdx,
            unlockedGlobalStage = unlockedGlobalStage,
            stageStars = stageStars,
            accentColor = activeAccent,
            onJumpToChapter = { targetIndex ->
                scope.launch {
                    pagerState.animateScrollToPage(
                        page = targetIndex,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 320f)
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        )
    }
}

@Composable
private fun ChapterSelectTopBar(
    activeNumber: Int,
    totalChapters: Int,
    activeCode: String,
    accentColor: Color,
    isAuthRequired: Boolean,
    isStageOverrideActive: Boolean,
    onSignIn: () -> Unit,
    onBack: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xCC0D1319))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .testTag("campaign_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = TacticalBone
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = stringResource(R.string.title_campaign),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TacticalBone,
                        letterSpacing = 3.2.sp,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = stringResource(R.string.campaign_select_chapter_subtitle),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = accentColor.copy(alpha = 0.9f),
                        letterSpacing = 1.6.sp,
                        fontSize = 8.5.sp
                    )
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isStageOverrideActive) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(com.example.ui.theme.TacticalCyan.copy(alpha = 0.16f))
                        .border(1.dp, com.example.ui.theme.TacticalCyan.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                        .testTag("campaign_test_access_badge")
                ) {
                    Text(
                        text = stringResource(R.string.campaign_test_access),
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = com.example.ui.theme.TacticalCyan,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp,
                            letterSpacing = 1.sp
                        )
                    )
                }
            }
            if (isAuthRequired) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TacticalAmber.copy(alpha = 0.18f))
                        .border(1.dp, TacticalAmberBright, RoundedCornerShape(8.dp))
                        .clickable(onClick = onSignIn)
                        .padding(horizontal = 12.dp)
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

            // Minimal chapter index readout pill (e.g. CH 01 / 10 • OP-01)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xC20B1016))
                    .border(1.dp, accentColor.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("chapter_index_indicator")
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = "${activeNumber.toString().padStart(2, '0')} / ${totalChapters.toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = TacticalBone,
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp
                    )
                )
                Text(
                    text = activeCode,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = accentColor,
                        fontSize = 9.sp,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

/**
 * Tall vertical cinematic chapter card framed with restrained holographic sci-fi details.
 */
@Composable
private fun HolographicChapterCard(
    chapter: ChapterSpec,
    unlocked: Boolean,
    clearedCount: Int,
    stars: Int,
    stageStars: Map<Int, Int>,
    focusFraction: Float,
    parallaxFraction: Float,
    cardHeight: Dp,
    isStageOverrideActive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalStages = chapter.stages.size.coerceAtLeast(1)
    val allCleared = unlocked && clearedCount == totalStages
    val progressFraction = (clearedCount.toFloat() / totalStages.toFloat()).coerceIn(0f, 1f)
    val isFocused = focusFraction > 0.72f
    val compact = cardHeight < 250.dp

    val accentTint = when {
        allCleared -> TacticalEmerald
        unlocked -> chapter.accentColor
        else -> MonoMid
    }
    val statusText = when {
        allCleared -> stringResource(R.string.campaign_status_completed)
        unlocked -> stringResource(R.string.campaign_status_available)
        else -> stringResource(R.string.campaign_locked)
    }
    val statusColor = when {
        allCleared -> TacticalEmerald
        unlocked -> chapter.accentColor
        else -> MonoBright.copy(alpha = 0.85f)
    }

    val shape = remember(compact) { chamferedCardShape(if (compact) 14.dp else 18.dp) }

    // Restrained animated holographic scan sweep on the focused card only
    val infiniteTransition = rememberInfiniteTransition(label = "holo_scan_${chapter.number}")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scan_line"
    )

    val borderAlpha = lerp(0.28f, if (unlocked) 0.92f else 0.56f, focusFraction)
    val cornerColor = if (unlocked) accentTint else MonoBright.copy(alpha = 0.65f)
    val bossIndices = chapter.stages.mapIndexedNotNull { idx, st -> if (st.isBossStage) idx else null }

    Box(
        modifier = modifier
            .drawBehind {
                // Subtle outer halo only on the centered card (restrained, non-garish)
                if (focusFraction > 0.35f) {
                    val haloAlpha = (focusFraction - 0.35f) * if (unlocked) 0.24f else 0.10f
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentTint.copy(alpha = haloAlpha),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height * 0.52f),
                            radius = size.maxDimension * 0.68f
                        )
                    )
                }
            }
            .clip(shape)
            .background(if (unlocked) Color(0xFF0A1016) else Color(0xFF0B0B0C))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(color = accentTint.copy(alpha = 0.35f)),
                onClick = onClick
            )
            .drawWithContent {
                drawContent()

                // Holographic chamfered perimeter frame
                val c = size.minDimension * 0.068f
                val framePath = Path().apply {
                    moveTo(c, 0f)
                    lineTo(size.width - c, 0f)
                    lineTo(size.width, c)
                    lineTo(size.width, size.height - c)
                    lineTo(size.width - c, size.height)
                    lineTo(c, size.height)
                    lineTo(0f, size.height - c)
                    lineTo(0f, c)
                    close()
                }
                drawPath(
                    path = framePath,
                    color = accentTint.copy(alpha = borderAlpha),
                    style = Stroke(width = if (isFocused) 2.2.dp.toPx() else 1.2.dp.toPx())
                )

                // Subtle inner hairline frame
                val inset = 5.dp.toPx()
                val ci = (c - inset * 0.5f).coerceAtLeast(4f)
                val innerPath = Path().apply {
                    moveTo(inset + ci, inset)
                    lineTo(size.width - inset - ci, inset)
                    lineTo(size.width - inset, inset + ci)
                    lineTo(size.width - inset, size.height - inset - ci)
                    lineTo(size.width - inset - ci, size.height - inset)
                    lineTo(inset + ci, size.height - inset)
                    lineTo(inset, size.height - inset - ci)
                    lineTo(inset, inset + ci)
                    close()
                }
                drawPath(
                    path = innerPath,
                    color = accentTint.copy(alpha = lerp(0.06f, if (unlocked) 0.28f else 0.16f, focusFraction)),
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // Precision futuristic corner brackets on focused/near-focused cards
                if (focusFraction > 0.25f) {
                    val bracketAlpha = ((focusFraction - 0.25f) / 0.75f).coerceIn(0f, 1f)
                    val bLen = 14.dp.toPx()
                    val strokeW = 2.6.dp.toPx()
                    val bColor = cornerColor.copy(alpha = bracketAlpha * 0.95f)
                    // Top-left bevel accent
                    drawLine(bColor, Offset(c - 1f, 1.5f), Offset(c + bLen, 1.5f), strokeW)
                    drawLine(bColor, Offset(1.5f, c - 1f), Offset(1.5f, c + bLen), strokeW)
                    // Top-right bevel accent
                    drawLine(bColor, Offset(size.width - c - bLen, 1.5f), Offset(size.width - c + 1f, 1.5f), strokeW)
                    drawLine(bColor, Offset(size.width - 1.5f, c - 1f), Offset(size.width - 1.5f, c + bLen), strokeW)
                    // Bottom-left bevel accent
                    drawLine(bColor, Offset(1.5f, size.height - c - bLen), Offset(1.5f, size.height - c + 1f), strokeW)
                    drawLine(bColor, Offset(c - 1f, size.height - 1.5f), Offset(c + bLen, size.height - 1.5f), strokeW)
                    // Bottom-right bevel accent
                    drawLine(bColor, Offset(size.width - c - bLen, size.height - 1.5f), Offset(size.width - c + 1f, size.height - 1.5f), strokeW)
                    drawLine(bColor, Offset(size.width - 1.5f, size.height - c - bLen), Offset(size.width - 1.5f, size.height - c + 1f), strokeW)
                }

                // Restrained animated holographic light sweep across focused card
                if (isFocused) {
                    val beamY = size.height * (-0.18f + scanProgress * 1.36f)
                    val beamH = size.height * 0.18f
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                accentTint.copy(alpha = if (unlocked) 0.085f else 0.035f),
                                Color.Transparent
                            ),
                            startY = beamY,
                            endY = beamY + beamH
                        ),
                        topLeft = Offset(0f, beamY),
                        size = Size(size.width, beamH)
                    )
                }
            }
            .testTag("chapter_item_${chapter.number}")
    ) {
        // Full-bleed atmospheric chapter artwork (subtle parallax + desaturated grayscale when locked)
        Image(
            painter = painterResource(id = chapter.mapBackgroundRes),
            contentDescription = "${chapter.title} artwork",
            contentScale = ContentScale.Crop,
            colorFilter = if (unlocked) null else GrayscaleColorFilter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.14f
                    scaleY = 1.14f
                    translationX = parallaxFraction * 26f
                }
                .alpha(
                    if (unlocked) lerp(0.55f, 0.92f, focusFraction)
                    else lerp(0.28f, 0.48f, focusFraction)
                )
        )

        // Subtle sci-fi scanline texture overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 6.dp.toPx()
            val lineColor = if (unlocked) Color(0x0AFFFFFF) else Color(0x06FFFFFF)
            var y = 0f
            while (y < size.height) {
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
            // Side telemetry micro-ticks on focused card
            if (isFocused) {
                val tickColor = accentTint.copy(alpha = 0.45f)
                for (i in 0..4) {
                    val ty = size.height * (0.30f + i * 0.09f)
                    val tLen = if (i % 2 == 0) 8.dp.toPx() else 4.dp.toPx()
                    drawLine(tickColor, Offset(7.dp.toPx(), ty), Offset(7.dp.toPx() + tLen, ty), 1.3f)
                    drawLine(tickColor, Offset(size.width - 7.dp.toPx() - tLen, ty), Offset(size.width - 7.dp.toPx(), ty), 1.3f)
                }
            }
        }

        // Carefully balanced dark vertical readability gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (unlocked) {
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xC2070C12),
                                0.24f to Color(0x30070C12),
                                0.46f to chapter.accentColor.copy(alpha = if (isFocused) 0.11f else 0.04f),
                                0.68f to Color(0x9E080D14),
                                1.0f to Color(0xF5060A0F)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xD80A0A0B),
                                0.28f to Color(0x700A0A0B),
                                0.56f to Color(0x9E0A0A0B),
                                1.0f to Color(0xFA060607)
                            )
                        )
                    }
                )
        )

        // Centered holographic lock emblem for locked chapters (keeps artwork recognizable behind)
        if (!unlocked) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = if (compact) 40.dp else 56.dp)
                    .size(if (compact) 46.dp else 58.dp)
                    .clip(CircleShape)
                    .background(Color(0x990A0A0C))
                    .border(1.2.dp, MonoBright.copy(alpha = 0.42f), CircleShape)
                    .testTag("chapter_lock_icon_${chapter.number}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = stringResource(R.string.campaign_locked),
                    tint = MonoBright.copy(alpha = 0.88f),
                    modifier = Modifier.size(if (compact) 20.dp else 26.dp)
                )
            }
        }

        // Foreground card typography & holographic details
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 12.dp else 15.dp, vertical = if (compact) 12.dp else 15.dp)
        ) {
            // Top bar: chapter code + status badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xB8080D12))
                        .border(1.dp, accentTint.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = chapter.code,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (unlocked) accentTint else MonoBright.copy(alpha = 0.85f),
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 8.5.sp else 9.5.sp,
                            letterSpacing = 1.sp
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (allCleared) TacticalEmerald.copy(alpha = 0.24f)
                            else if (unlocked) chapter.accentColor.copy(alpha = 0.22f)
                            else MonoDark.copy(alpha = 0.92f)
                        )
                        .border(
                            width = 0.9.dp,
                            color = if (unlocked) accentTint.copy(alpha = 0.72f) else MonoDim,
                            shape = RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                        .testTag("chapter_status_${chapter.number}")
                ) {
                    when {
                        allCleared -> Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = stringResource(R.string.campaign_status_completed),
                            tint = TacticalEmerald,
                            modifier = Modifier.size(10.dp)
                        )
                        !unlocked -> Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = stringResource(R.string.campaign_locked),
                            tint = MonoBright.copy(alpha = 0.9f),
                            modifier = Modifier.size(10.dp)
                        )
                    }
                    Text(
                        text = statusText,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 7.5.sp else 8.sp,
                            letterSpacing = 0.7.sp
                        )
                    )
                }
            }

            // Bottom cinematic identity & completion progress
            Column(
                verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = chapter.number.toString().padStart(2, '0'),
                        style = MaterialTheme.typography.displayMedium.copy(
                            color = if (unlocked) accentTint else MonoBright.copy(alpha = 0.7f),
                            fontSize = if (compact) 26.sp else 34.sp,
                            lineHeight = if (compact) 26.sp else 32.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 2.dp)
                    ) {
                        Text(
                            text = "CHAPTER ${chapter.number.toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (unlocked) TacticalBone.copy(alpha = 0.72f) else MonoMid,
                                fontSize = 8.sp,
                                letterSpacing = 1.6.sp
                            )
                        )
                        Text(
                            text = chapter.title,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = if (unlocked) TacticalBone else MonoBright.copy(alpha = 0.86f),
                                fontSize = if (compact) 12.5.sp else 14.5.sp,
                                lineHeight = if (compact) 14.sp else 17.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp
                            )
                        )
                        Text(
                            text = chapter.primaryMapTheme.displayName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (unlocked) accentTint.copy(alpha = 0.88f) else MonoMid,
                                fontSize = if (compact) 7.5.sp else 8.5.sp,
                                letterSpacing = 1.sp
                            )
                        )
                    }
                }

                // Hairline accent divider + holographic progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 3.5.dp else 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (unlocked) Color(0xCC0D151D) else MonoDark)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressFraction)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        accentTint.copy(alpha = 0.75f),
                                        accentTint
                                    )
                                )
                            )
                    )
                }

                // Progress stats: cleared stages, boss pips, and star count
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        bossIndices.forEachIndexed { idx, sIdx ->
                            val bossStage = chapter.stages[sIdx]
                            val bossCleared = unlocked && (stageStars[bossStage.globalIndex] ?: 0) > 0
                            val bossColor = when (idx) {
                                0 -> TacticalAmberBright
                                1 -> Color(0xFFF97316)
                                else -> TacticalCrimson
                            }
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(if (bossCleared) bossColor else Color.Transparent)
                                    .border(
                                        width = 1.dp,
                                        color = if (unlocked) bossColor.copy(alpha = 0.85f) else MonoDim,
                                        shape = RoundedCornerShape(1.5.dp)
                                    )
                            )
                        }
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "$clearedCount/$totalStages",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (unlocked) TacticalBone.copy(alpha = 0.92f) else MonoMid,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (compact) 8.5.sp else 9.5.sp
                            )
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = if (unlocked && stars > 0) TacticalAmberBright else if (unlocked) MonoMid else MonoDim,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "$stars/45",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (unlocked && stars > 0) TacticalAmberBright else MonoMid,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (compact) 8.5.sp else 9.5.sp
                            )
                        )
                    }
                }

                // Focused card entry callout (clear tap affordance without crowding artwork)
                val testAccessEntry = !unlocked && isStageOverrideActive
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(lerp(0.28f, 1f, focusFraction))
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when {
                                unlocked && isFocused -> accentTint.copy(alpha = 0.22f)
                                testAccessEntry -> com.example.ui.theme.TacticalCyan.copy(alpha = 0.16f)
                                else -> Color(0x990D1218)
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (testAccessEntry) {
                                com.example.ui.theme.TacticalCyan.copy(alpha = if (isFocused) 0.78f else 0.40f)
                            } else {
                                accentTint.copy(alpha = if (isFocused) 0.72f else 0.28f)
                            },
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(vertical = if (compact) 4.dp else 6.dp)
                ) {
                    Text(
                        text = when {
                            unlocked -> stringResource(R.string.campaign_tap_to_enter)
                            testAccessEntry -> stringResource(R.string.campaign_test_enter)
                            else -> stringResource(R.string.campaign_view_locked)
                        },
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = when {
                                unlocked -> TacticalBone
                                testAccessEntry -> com.example.ui.theme.TacticalCyan
                                else -> MonoBright.copy(alpha = 0.78f)
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 8.sp else 9.sp,
                            letterSpacing = 1.3.sp
                        )
                    )
                    if (unlocked || testAccessEntry) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = if (testAccessEntry) com.example.ui.theme.TacticalCyan else accentTint,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterCarouselPagination(
    chapters: List<ChapterSpec>,
    currentIndex: Int,
    unlockedGlobalStage: Int,
    stageStars: Map<Int, Int>,
    accentColor: Color,
    onJumpToChapter: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .testTag("chapter_carousel_pagination")
    ) {
        chapters.forEachIndexed { index, chapter ->
            val isSelected = index == currentIndex
            val unlocked = chapter.stages.first().globalIndex <= unlockedGlobalStage
            val completed = unlocked && chapter.stages.all { (stageStars[it.globalIndex] ?: 0) > 0 }
            val dotWidth by animateDpAsState(
                targetValue = if (isSelected) 26.dp else 8.dp,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                label = "dot_w_$index"
            )
            val dotColor by animateColorAsState(
                targetValue = when {
                    isSelected -> accentColor
                    completed -> TacticalEmerald.copy(alpha = 0.65f)
                    unlocked -> chapter.accentColor.copy(alpha = 0.42f)
                    else -> MonoDim.copy(alpha = 0.65f)
                },
                label = "dot_c_$index"
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onJumpToChapter(index) }
                    )
                    .padding(horizontal = 3.dp)
                    .testTag("chapter_pagination_dot_${chapter.number}")
            ) {
                Box(
                    modifier = Modifier
                        .width(dotWidth)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(dotColor)
                )
            }
        }
    }
}
