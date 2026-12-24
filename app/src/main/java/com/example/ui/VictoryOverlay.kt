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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.EmojiEvents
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import kotlin.math.cos
import kotlin.math.sin

private data class VictoryParticleSpec(
    val xSeed: Float,
    val yOffset: Float,
    val speed: Float,
    val drift: Float,
    val size: Float,
    val isDiamond: Boolean,
    val colorIndex: Int
)

private fun formatVictoryClock(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mm = (safe / 60).toString().padStart(2, '0')
    val ss = (safe % 60).toString().padStart(2, '0')
    return "$mm:$ss"
}

/**
 * Cinematic stage-clear victory overlay with rotating sunlit crest rays,
 * rising golden confetti/sparks, staggered medal slams, animated stat count-up,
 * and a pulsing primary action deck.
 */
@Composable
fun StageClearOverlay(
    hud: HudSnapshot,
    onNextStage: () -> Unit,
    onOpenStore: () -> Unit,
    onOpenEquipment: () -> Unit,
    onStages: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backdropAlpha = remember { Animatable(0f) }
    val cardScale = remember { Animatable(0.86f) }
    val titleScale = remember { Animatable(0.55f) }
    val countProgress = remember { Animatable(0f) }
    val actionsAlpha = remember { Animatable(0f) }
    val actionsOffsetY = remember { Animatable(24f) }

    val starScales = remember { List(3) { Animatable(0f) } }
    val starFlash = remember { List(3) { Animatable(0f) } }

    LaunchedEffect(Unit) {
        launch {
            backdropAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            cardScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            delay(80)
            titleScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.58f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        // Staggered star slams with radial golden shockwaves
        for (i in 0..2) {
            launch {
                delay(280L + i * 180L)
                if (i < hud.earnedStars) {
                    launch {
                        starFlash[i].snapTo(1f)
                        starFlash[i].animateTo(0f, tween(480, easing = FastOutSlowInEasing))
                    }
                    starScales[i].animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.45f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                } else {
                    starScales[i].animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                }
            }
        }
        launch {
            delay(460)
            countProgress.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
        }
        launch {
            delay(680)
            launch { actionsAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing)) }
            launch { actionsOffsetY.animateTo(0f, tween(380, easing = FastOutSlowInEasing)) }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "victory_fx")
    val rayRotation = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ray_rotation"
    )
    val particlePhase = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )
    val pulseGlow = infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cta_pulse"
    )
    val sheenProgress = infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheen_sweep"
    )

    val particles = remember {
        List(34) { i ->
            val f = (i * 0.6180339f) % 1f
            val g = ((i * 1.4142135f) % 1f)
            VictoryParticleSpec(
                xSeed = f,
                yOffset = g,
                speed = 0.65f + (i % 5) * 0.14f,
                drift = ((i % 7) - 3) * 0.014f,
                size = 3.2f + (i % 4) * 2.1f,
                isDiamond = i % 2 == 0,
                colorIndex = i % 4
            )
        }
    }

    val titleText = when {
        !hud.hasNextStage -> stringResource(R.string.status_campaign_complete)
        hud.isChapterFinale -> stringResource(R.string.status_chapter_clear)
        else -> stringResource(R.string.status_stage_clear)
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .alpha(backdropAlpha.value)
            .windowInsetsPadding(WindowInsets.displayCutout)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // 1. Atmospheric radial backdrop, rotating victory sunburst rays & floating embers/confetti
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cw = size.width
            val ch = size.height
            val center = Offset(cw * 0.5f, ch * 0.44f)
            val maxR = maxOf(cw, ch) * 0.85f

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xD9192D1F),
                        Color(0xE009110E),
                        Color(0xED050807)
                    ),
                    center = center,
                    radius = maxR
                )
            )

            // Rotating warm golden-emerald victory god-rays behind the crest
            rotate(degrees = rayRotation.value, pivot = center) {
                val rayCount = 12
                for (i in 0 until rayCount) {
                    val startAng = (i * (360f / rayCount)) * (PI.toFloat() / 180f)
                    val spread = 0.11f
                    val p = Path().apply {
                        moveTo(center.x, center.y)
                        lineTo(
                            center.x + cos(startAng - spread) * maxR,
                            center.y + sin(startAng - spread) * maxR
                        )
                        lineTo(
                            center.x + cos(startAng + spread) * maxR,
                            center.y + sin(startAng + spread) * maxR
                        )
                        close()
                    }
                    drawPath(
                        path = p,
                        brush = Brush.radialGradient(
                            colors = listOf(
                                (if (i % 2 == 0) TacticalAmberBright else TacticalEmerald).copy(alpha = 0.15f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = maxR * 0.72f
                        )
                    )
                }
            }

            // Rising golden embers, emerald sparks & diamond confetti
            val phase = particlePhase.value
            for (pt in particles) {
                val t = (pt.yOffset + phase * pt.speed) % 1f
                val px = (pt.xSeed + sin((t + pt.yOffset) * 2f * PI.toFloat()) * 0.025f + pt.drift * t) * cw
                val py = (1.08f - t * 1.18f) * ch
                val fade = sin(t * PI.toFloat()).coerceIn(0f, 1f)
                val col = when (pt.colorIndex) {
                    0 -> TacticalAmberBright
                    1 -> TacticalEmerald
                    2 -> Color(0xFFC084FC)
                    else -> Color(0xFFFFF0C2)
                }.copy(alpha = fade * 0.75f)
                if (pt.isDiamond) {
                    val sz = pt.size * 1.25f
                    val diamond = Path().apply {
                        moveTo(px, py - sz)
                        lineTo(px + sz * 0.72f, py)
                        lineTo(px, py + sz)
                        lineTo(px - sz * 0.72f, py)
                        close()
                    }
                    rotate(degrees = t * 220f, pivot = Offset(px, py)) {
                        drawPath(diamond, col)
                    }
                } else {
                    drawCircle(col, radius = pt.size * 0.65f, center = Offset(px, py))
                }
            }
        }

        // 2. Hero Victory Card
        val isWide = maxWidth >= 560.dp
        val cProg = countProgress.value
        val displayScore = (hud.score * cProg).toInt()
        val displayCredits = (hud.earnedCredits * cProg).toInt()
        val displayXp = (hud.earnedXp * cProg).toInt()
        val displayGems = (hud.earnedGems * cProg).toInt()
        val displayKills = (hud.kills * cProg).toInt()
        val displayHp = (hud.hpPercentLeft * cProg).toInt()

        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(min = 320.dp, max = if (isWide) 548.dp else 450.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = cardScale.value
                    scaleY = cardScale.value
                }
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xF51A2420),
                            Color(0xF7101614)
                        )
                    )
                )
                .border(
                    width = 1.4.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            TacticalAmberBright.copy(alpha = 0.92f),
                            TacticalEmerald.copy(alpha = 0.72f),
                            TacticalAmber.copy(alpha = 0.65f)
                        )
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
                .verticalScroll(rememberScrollState())
                .testTag("stage_clear_card")
        ) {
            // Sweeping gold-emerald sheen bar across top rim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                TacticalEmerald,
                                TacticalAmberBright,
                                Color.White.copy(alpha = 0.9f),
                                TacticalAmber,
                                TacticalEmerald
                            )
                        )
                    )
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 11.dp)
            ) {
                // Header crest: Victory badge + flanking chevron bars + Title
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.graphicsLayer {
                        scaleX = titleScale.value
                        scaleY = titleScale.value
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(26.dp)
                                .height(1.5.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, TacticalAmberBright)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(TacticalAmber.copy(alpha = 0.18f))
                                .border(0.8.dp, TacticalAmberBright.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "CH ${hud.chapterNumber} • STAGE ${hud.stageNumber}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalAmberBright,
                                    fontSize = 8.5.sp,
                                    letterSpacing = 1.1.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        if (hud.isSandboxTestRun) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(TacticalCyan.copy(alpha = 0.18f))
                                    .border(0.8.dp, TacticalCyan.copy(alpha = 0.72f), RoundedCornerShape(20.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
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
                                    .background(TacticalEmerald.copy(alpha = 0.22f))
                                    .border(0.8.dp, TacticalEmerald, RoundedCornerShape(20.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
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
                        Box(
                            modifier = Modifier
                                .width(26.dp)
                                .height(1.5.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(TacticalAmberBright, Color.Transparent)
                                    )
                                )
                        )
                    }

                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFFFF3C4),
                                    TacticalAmberBright,
                                    TacticalEmerald
                                ),
                                start = Offset(sheenProgress.value * 260f - 120f, 0f),
                                end = Offset(sheenProgress.value * 260f + 120f, 40f)
                            ),
                            fontSize = if (isWide) 26.sp else 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.2.sp
                        )
                    )
                    if (hud.isChapterFinale && hud.chapterEndingTransmission.isNotBlank()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x660B151A))
                                .border(0.8.dp, TacticalCyan.copy(alpha = 0.38f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("chapter_ending_transmission")
                        ) {
                            Text(
                                text = hud.chapterEndingTransmission,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TacticalBone.copy(alpha = 0.88f),
                                    fontSize = 9.5.sp,
                                    lineHeight = 12.sp
                                )
                            )
                            if (hud.nextChapterHint.isNotBlank()) {
                                Text(
                                    text = hud.nextChapterHint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TacticalCyan,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.9.sp
                                    )
                                )
                            }
                        }
                    }
                }

                // Staggered 1–3 Star Medal Showcase with radial burst flashes
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0..2) {
                        val earned = i < hud.earnedStars
                        val isCenter = i == 1
                        val starSize = if (isCenter) 40.dp else 32.dp
                        val flash = starFlash[i].value
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(starSize + 14.dp)
                        ) {
                            if (earned && flash > 0.01f) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val r = size.minDimension * 0.5f * (0.65f + (1f - flash) * 0.72f)
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            listOf(
                                                TacticalAmberBright.copy(alpha = flash * 0.65f),
                                                Color.Transparent
                                            )
                                        ),
                                        radius = r
                                    )
                                    drawCircle(
                                        color = TacticalAmberBright.copy(alpha = flash * 0.85f),
                                        radius = r * 0.9f,
                                        style = Stroke(width = 2.5f * flash)
                                    )
                                }
                            } else if (earned) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            listOf(
                                                TacticalAmberBright.copy(alpha = 0.22f * pulseGlow.value),
                                                Color.Transparent
                                            )
                                        ),
                                        radius = size.minDimension * 0.48f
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
                                        rotationZ = if (earned) (1f - starScales[i].value) * -28f else 0f
                                    }
                            )
                        }
                    }
                }

                // Animated Telemetry & Loot Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val left = hud.stageTimeRemainingSeconds.toInt().coerceAtLeast(0)
                    val total = hud.stageDurationSeconds.toInt().coerceAtLeast(1)
                    VictoryStatChip("SCORE", "$displayScore", Color(0xFFFFF0C2), Modifier.weight(1.05f))
                    VictoryStatChip("CREDITS", "+$displayCredits", TacticalAmberBright, Modifier.weight(1.0f))
                    VictoryStatChip("XP", "+$displayXp", TacticalEmerald, Modifier.weight(0.85f))
                    if (hud.earnedGems > 0) {
                        VictoryStatChip("GEMS", "+$displayGems", TacticalCyan, Modifier.weight(0.8f))
                    }
                    if (hud.earnedGearCount > 0) {
                        VictoryStatChip("GEAR", "+${hud.earnedGearCount}", Color(0xFFC084FC), Modifier.weight(0.75f))
                    }
                    VictoryStatChip("KILLS", "$displayKills", TacticalEmerald, Modifier.weight(0.75f))
                    VictoryStatChip(stringResource(R.string.label_hp_left), "$displayHp%", TacticalBone, Modifier.weight(0.8f))
                    VictoryStatChip("TIME", "${formatVictoryClock(left)}/${formatVictoryClock(total)}", TacticalCyan, Modifier.weight(1.1f))
                }

                if (hud.levelsGained > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(TacticalEmerald.copy(alpha = 0.22f))
                            .border(1.dp, TacticalEmerald, RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 3.dp)
                            .testTag("victory_level_up_badge")
                    ) {
                        Text(
                            text = "${stringResource(R.string.victory_level_up)} LV.${hud.playerLevel} (+${hud.levelsGained})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TacticalEmerald,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                letterSpacing = 1.sp
                            )
                        )
                    }
                }

                // Slide-up Action Deck
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = actionsAlpha.value
                            translationY = actionsOffsetY.value
                        }
                ) {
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
                                .testTag("stage_clear_store_button")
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
                                .testTag("stage_clear_equipment_button")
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
                                .testTag("stage_clear_stages_button")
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
                            onClick = onRetry,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier
                                .weight(0.85f)
                                .heightIn(min = 48.dp)
                                .testTag("stage_clear_retry_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(stringResource(R.string.action_retry), maxLines = 1, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp))
                        }

                        if (hud.hasNextStage && !hud.isSandboxTestRun) {
                            val ctaBase = TacticalAmberBright
                            Button(
                                onClick = onNextStage,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ctaBase.copy(alpha = 0.88f + 0.12f * pulseGlow.value),
                                    contentColor = TacticalBg
                                ),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                                    .testTag("next_stage_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(19.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.action_next_stage),
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.1.sp
                                    )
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
private fun VictoryStatChip(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xC209110E))
            .border(0.8.dp, TacticalAmber.copy(alpha = 0.34f), RoundedCornerShape(8.dp))
            .padding(vertical = 5.dp, horizontal = 3.dp)
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalMuted,
                fontSize = 7.sp,
                letterSpacing = 0.5.sp
            )
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium.copy(
                color = valueColor,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        )
    }
}
