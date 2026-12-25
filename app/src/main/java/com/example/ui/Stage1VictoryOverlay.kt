package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.HudSnapshot
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class Stage1ConfettiSpec(
    val xSeed: Float,
    val yOffset: Float,
    val speed: Float,
    val swayAmp: Float,
    val size: Float,
    val kind: Int, // 0 ribbon, 1 sparkle, 2 warm ember
    val colorIdx: Int
)

private fun formatStage1Clock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mm = (safe / 60).toString().padStart(2, '0')
    val ss = (safe % 60).toString().padStart(2, '0')
    return "$mm:$ss"
}

/**
 * Clean, uncluttered tactical victory debrief overlay exclusively for Chapter 1 — Stage 1,
 * layered over celebratory confetti ribbons, sparkles, and desert-gold ambient glow.
 * Stages 2–150 preserve the baseline [StageClearOverlay].
 */
@Composable
fun Stage1VictoryOverlay(
    hud: HudSnapshot,
    onNextStage: () -> Unit,
    onOpenStore: () -> Unit,
    onOpenEquipment: () -> Unit,
    onStages: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backdropAlpha = remember { Animatable(0f) }
    val cardScale = remember { Animatable(0.90f) }
    val countProgress = remember { Animatable(0f) }
    val actionsAlpha = remember { Animatable(0f) }
    val starScales = remember { List(3) { Animatable(0f) } }
    val starFlash = remember { List(3) { Animatable(0f) } }

    LaunchedEffect(Unit) {
        launch { backdropAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
        launch {
            cardScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        for (i in 0..2) {
            launch {
                delay(180L + i * 140L)
                if (i < hud.earnedStars) {
                    launch {
                        starFlash[i].snapTo(1f)
                        starFlash[i].animateTo(0f, tween(420, easing = FastOutSlowInEasing))
                    }
                    starScales[i].animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.52f,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                } else {
                    starScales[i].animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                }
            }
        }
        launch {
            delay(260)
            countProgress.animateTo(1f, tween(640, easing = FastOutSlowInEasing))
        }
        launch {
            delay(360)
            actionsAlpha.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "stage1_victory_fx")
    val particlePhase = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confetti_phase"
    )
    val crestPulse = infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "crest_pulse"
    )

    val confetti = remember {
        List(38) { i ->
            val fx = (i * 0.6180339f) % 1f
            val fy = (i * 0.3819660f) % 1f
            Stage1ConfettiSpec(
                xSeed = fx,
                yOffset = fy,
                speed = 0.58f + (i % 5) * 0.13f,
                swayAmp = 0.015f + (i % 3) * 0.008f,
                size = 4.2f + (i % 4) * 1.8f,
                kind = i % 3,
                colorIdx = i % 4
            )
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .alpha(backdropAlpha.value)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("stage1_victory_overlay")
    ) {
        // Celebratory desert-gold & emerald confetti / sparkle backdrop over the battlefield
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cw = size.width
            val ch = size.height
            val center = Offset(cw * 0.5f, ch * 0.45f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xC2131E18),
                        Color(0xD80A1012),
                        Color(0xEA06090B)
                    ),
                    center = center,
                    radius = maxOf(cw, ch) * 0.82f
                )
            )
            // Soft desert sunlight celebration halo behind the card
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        TacticalAmberBright.copy(alpha = 0.16f * crestPulse.value),
                        TacticalEmerald.copy(alpha = 0.08f * crestPulse.value),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minOf(cw, ch) * 0.52f
                ),
                radius = minOf(cw, ch) * 0.52f,
                center = center
            )

            val phase = particlePhase.value
            for (pt in confetti) {
                val t = (pt.yOffset + phase * pt.speed) % 1f
                val px = (pt.xSeed + sin((t * 2f + pt.yOffset) * PI.toFloat() * 2f) * pt.swayAmp) * cw
                val py = (1.06f - t * 1.14f) * ch
                val fade = sin(t * PI.toFloat()).coerceIn(0f, 1f)
                val col = when (pt.colorIdx) {
                    0 -> TacticalAmberBright
                    1 -> TacticalEmerald
                    2 -> TacticalCyan
                    else -> Color(0xFFFFF0C2)
                }.copy(alpha = fade * 0.82f)

                when (pt.kind) {
                    0 -> {
                        val spinDeg = t * 300f + pt.xSeed * 180f
                        val flutter = (0.55f + 0.45f * abs(cos(spinDeg * (PI.toFloat() / 180f))))
                        val rw = pt.size * 1.6f
                        val rh = pt.size * 0.68f * flutter
                        rotate(degrees = spinDeg, pivot = Offset(px, py)) {
                            drawRoundRect(
                                color = col,
                                topLeft = Offset(px - rw * 0.5f, py - rh * 0.5f),
                                size = Size(rw, rh),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        }
                    }
                    1 -> {
                        val rOut = pt.size * 1.05f
                        val rIn = rOut * 0.28f
                        val star = Path().apply {
                            moveTo(px, py - rOut)
                            lineTo(px + rIn, py - rIn)
                            lineTo(px + rOut, py)
                            lineTo(px + rIn, py + rIn)
                            lineTo(px, py + rOut)
                            lineTo(px - rIn, py + rIn)
                            lineTo(px - rOut, py)
                            lineTo(px - rIn, py - rIn)
                            close()
                        }
                        rotate(degrees = t * 140f, pivot = Offset(px, py)) {
                            drawPath(star, col)
                        }
                    }
                    else -> {
                        drawCircle(col.copy(alpha = fade * 0.28f), radius = pt.size * 1.2f, center = Offset(px, py))
                        drawCircle(col, radius = pt.size * 0.52f, center = Offset(px, py))
                    }
                }
            }
        }

        val isWide = maxWidth >= 540.dp
        val isCompactHeight = maxHeight < 460.dp
        val cProg = countProgress.value
        val displayScore = (hud.score * cProg).toInt()
        val displayCredits = (hud.earnedCredits * cProg).toInt()
        val displayXp = (hud.earnedXp * cProg).toInt()
        val displayGems = (hud.earnedGems * cProg).toInt()
        val displayKills = (hud.kills * cProg).toInt()
        val displayHp = (hud.hpPercentLeft * cProg).toInt()
        val elapsedSecs = hud.stageElapsedSeconds.toInt().coerceAtLeast(0)

        Column(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = if (isCompactHeight) 4.dp else 10.dp)
                .widthIn(min = 320.dp, max = if (isWide) 568.dp else 432.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = cardScale.value
                    scaleY = cardScale.value
                }
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xF2151E22),
                            Color(0xF70D1216)
                        )
                    )
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            TacticalAmberBright.copy(alpha = 0.85f),
                            TacticalEmerald.copy(alpha = 0.65f),
                            TacticalCyan.copy(alpha = 0.55f)
                        )
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
                .verticalScroll(rememberScrollState())
                .testTag("stage_clear_card")
        ) {
            // Crisp top accent stripe
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                TacticalEmerald,
                                TacticalAmberBright,
                                TacticalCyan
                            )
                        )
                    )
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = if (isCompactHeight) 9.dp else 14.dp)
            ) {
                // Header + 3-Star Showcase: side-by-side on compact landscape, stacked on portrait/tall screens
                val headerContent: @Composable (Alignment.Horizontal) -> Unit = { align ->
                    Column(
                        horizontalAlignment = align,
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 2.dp else 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(TacticalEmerald.copy(alpha = 0.16f))
                                    .border(0.8.dp, TacticalEmerald.copy(alpha = 0.72f), RoundedCornerShape(20.dp))
                                    .padding(horizontal = 9.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = TacticalEmerald,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "CH ${hud.chapterNumber} • STAGE ${hud.stageNumber}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalBone,
                                        fontSize = 8.5.sp,
                                        letterSpacing = 1.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }

                            if (hud.isSandboxTestRun) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(TacticalCyan.copy(alpha = 0.16f))
                                        .border(0.8.dp, TacticalCyan.copy(alpha = 0.72f), RoundedCornerShape(20.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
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
                            } else if (hud.isNewBest) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(TacticalAmber.copy(alpha = 0.18f))
                                        .border(0.8.dp, TacticalAmberBright, RoundedCornerShape(20.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.EmojiEvents,
                                        contentDescription = null,
                                        tint = TacticalAmberBright,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.label_new_best),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TacticalAmberBright,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.status_stage_clear),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = TacticalBone,
                                fontSize = if (isWide) 23.sp else 21.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.8.sp
                            )
                        )

                        Text(
                            text = hud.stageName.ifBlank { stringResource(R.string.stage1_victory_subtitle) },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = TacticalAmberBright.copy(alpha = 0.88f),
                                fontSize = 9.5.sp,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                val starsShowcase: @Composable () -> Unit = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0..2) {
                            val earned = i < hud.earnedStars
                            val isCenter = i == 1
                            val starSize = if (isCompactHeight) {
                                if (isCenter) 30.dp else 24.dp
                            } else {
                                if (isCenter) 38.dp else 30.dp
                            }
                            val flash = starFlash[i].value
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(starSize + 6.dp)
                            ) {
                                if (earned && flash > 0.01f) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val r = size.minDimension * 0.5f * (0.68f + (1f - flash) * 0.6f)
                                        drawCircle(
                                            color = TacticalAmberBright.copy(alpha = flash * 0.72f),
                                            radius = r,
                                            style = Stroke(width = 2.2f * flash)
                                        )
                                    }
                                } else if (earned) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                listOf(
                                                    TacticalAmberBright.copy(alpha = 0.22f * crestPulse.value),
                                                    Color.Transparent
                                                )
                                            ),
                                            radius = size.minDimension * 0.46f
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (earned) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = null,
                                    tint = if (earned) TacticalAmberBright else TacticalBorder,
                                    modifier = Modifier
                                        .size(starSize)
                                        .graphicsLayer {
                                            scaleX = starScales[i].value
                                            scaleY = starScales[i].value
                                        }
                                )
                            }
                        }
                    }
                }

                if (isWide && isCompactHeight) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        headerContent(Alignment.Start)
                        starsShowcase()
                    }
                } else {
                    headerContent(Alignment.CenterHorizontally)
                    starsShowcase()
                }

                // Responsive Tactical Debrief Tiles: 4-across on wide/landscape, 2x2 on portrait
                val extraLoot = buildString {
                    if (hud.earnedGems > 0) append("+$displayGems GEM")
                    if (hud.earnedGearCount > 0) {
                        if (isNotEmpty()) append(" • ")
                        append("+${hud.earnedGearCount} GEAR")
                    }
                    if (isEmpty()) append("MISSION PAYOUT")
                }
                if (isWide) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TacticalDebriefTile(
                            label = stringResource(R.string.stage1_victory_score_label),
                            value = "$displayScore",
                            detail = if (hud.isNewBest) "NEW RECORD" else "BEST ${hud.bestScore}",
                            accent = Color(0xFFFFF0C2),
                            compact = isCompactHeight,
                            modifier = Modifier.weight(0.9f)
                        )
                        TacticalDebriefTile(
                            label = stringResource(R.string.stage1_victory_combat_label),
                            value = "$displayKills KILLS",
                            detail = "${hud.accuracyPercent}% ACC • x${hud.maxCombo}",
                            accent = TacticalEmerald,
                            compact = isCompactHeight,
                            modifier = Modifier.weight(1.0f)
                        )
                        TacticalDebriefTile(
                            label = stringResource(R.string.stage1_victory_survival_label),
                            value = formatStage1Clock(elapsedSecs),
                            detail = "$displayHp% HP LEFT",
                            accent = TacticalCyan,
                            compact = isCompactHeight,
                            modifier = Modifier.weight(0.88f)
                        )
                        TacticalDebriefTile(
                            label = stringResource(R.string.stage1_victory_rewards_label),
                            value = "+$displayCredits CR • +$displayXp XP",
                            detail = extraLoot,
                            accent = TacticalAmberBright,
                            compact = isCompactHeight,
                            modifier = Modifier.weight(1.22f)
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TacticalDebriefTile(
                                label = stringResource(R.string.stage1_victory_score_label),
                                value = "$displayScore",
                                detail = if (hud.isNewBest) "NEW RECORD" else "BEST ${hud.bestScore}",
                                accent = Color(0xFFFFF0C2),
                                compact = isCompactHeight,
                                modifier = Modifier.weight(1f)
                            )
                            TacticalDebriefTile(
                                label = stringResource(R.string.stage1_victory_combat_label),
                                value = "$displayKills KILLS",
                                detail = "${hud.accuracyPercent}% ACC • x${hud.maxCombo} COMBO",
                                accent = TacticalEmerald,
                                compact = isCompactHeight,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TacticalDebriefTile(
                                label = stringResource(R.string.stage1_victory_survival_label),
                                value = formatStage1Clock(elapsedSecs),
                                detail = "$displayHp% HP REMAINING",
                                accent = TacticalCyan,
                                compact = isCompactHeight,
                                modifier = Modifier.weight(1f)
                            )
                            TacticalDebriefTile(
                                label = stringResource(R.string.stage1_victory_rewards_label),
                                value = "+$displayCredits CR • +$displayXp XP",
                                detail = extraLoot,
                                accent = TacticalAmberBright,
                                compact = isCompactHeight,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Stage 1 Recon & Level-Up Telemetry Strip
                val exp = hud.stage1Exploration
                if (exp != null || hud.levelsGained > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (exp != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x880B1418))
                                    .border(0.8.dp, TacticalCyan.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                                    .testTag("stage1_victory_recon_pill")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Explore,
                                    contentDescription = null,
                                    tint = TacticalCyan,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = stringResource(
                                        R.string.stage1_victory_recon_summary,
                                        exp.discoveredCount,
                                        exp.totalSectors,
                                        exp.exploredPercent
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        letterSpacing = 0.4.sp
                                    )
                                )
                            }
                        }

                        if (hud.levelsGained > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(TacticalEmerald.copy(alpha = 0.18f))
                                    .border(0.9.dp, TacticalEmerald, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                                    .testTag("victory_level_up_badge")
                            ) {
                                Text(
                                    text = "${stringResource(R.string.victory_level_up)} LV.${hud.playerLevel}",
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalEmerald,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 9.sp,
                                        letterSpacing = 0.5.sp
                                    )
                                )
                            }
                        }
                    }
                }

                // Clean Action Deck (minimum 48.dp touch target height)
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(actionsAlpha.value)
                ) {
                    if (hud.hasNextStage && !hud.isSandboxTestRun) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = onRetry,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                border = BorderStroke(1.dp, TacticalBorder),
                                modifier = Modifier
                                    .weight(0.78f)
                                    .heightIn(min = 48.dp)
                                    .testTag("stage_clear_retry_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.action_retry),
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                )
                            }

                            Button(
                                onClick = onNextStage,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TacticalAmberBright,
                                    contentColor = TacticalBg
                                ),
                                modifier = Modifier
                                    .weight(1.45f)
                                    .heightIn(min = 48.dp)
                                    .testTag("next_stage_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.action_next_stage),
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.1.sp
                                    )
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!hud.hasNextStage || hud.isSandboxTestRun) {
                            OutlinedButton(
                                onClick = onRetry,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("stage_clear_retry_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.action_retry), maxLines = 1, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
                            }
                        }

                        OutlinedButton(
                            onClick = onStages,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            border = BorderStroke(1.dp, TacticalBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("stage_clear_stages_button")
                        ) {
                            Icon(Icons.Filled.GridView, contentDescription = null, tint = TacticalBone, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_stages), maxLines = 1, color = TacticalBone, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
                        }

                        OutlinedButton(
                            onClick = onOpenStore,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("stage_clear_store_button")
                        ) {
                            Icon(Icons.Filled.Storefront, contentDescription = null, tint = TacticalAmberBright, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_store), maxLines = 1, color = TacticalAmberBright, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
                        }

                        OutlinedButton(
                            onClick = onOpenEquipment,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("stage_clear_equipment_button")
                        ) {
                            Icon(Icons.Filled.Checkroom, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_equipment), maxLines = 1, color = TacticalCyan, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TacticalDebriefTile(
    label: String,
    value: String,
    detail: String,
    accent: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xB8090E11))
            .border(0.9.dp, TacticalBorder.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
            .padding(horizontal = if (compact) 9.dp else 11.dp, vertical = if (compact) 6.dp else 8.dp)
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalMuted,
                fontSize = if (compact) 8.sp else 8.5.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium.copy(
                color = accent,
                fontSize = if (compact) 13.5.sp else 15.sp,
                fontWeight = FontWeight.ExtraBold
            )
        )
        Text(
            text = detail,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalBone.copy(alpha = 0.74f),
                fontSize = if (compact) 8.sp else 8.5.sp,
                letterSpacing = 0.3.sp
            )
        )
    }
}
