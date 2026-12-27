package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.game.ChapterSpec
import com.example.game.StageSpec
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import com.example.ui.theme.TacticalSurface
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared desaturation filter rendering locked chapters and stages strictly in black and white.
 */
internal val GrayscaleColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0f) }
)

internal val MonoBright = Color(0xFFD4D4D4)
internal val MonoMid = Color(0xFF9E9E9E)
internal val MonoDim = Color(0xFF5A5A5A)
internal val MonoDark = Color(0xFF262626)

/**
 * Animated tactical war-room backdrop featuring topographic contour rings,
 * faint coordinate grid, drifting embers/dust, and a corner radar sweep.
 */
@Composable
fun WarRoomMapBackdrop(
    accentColor: Color,
    chapterNumber: Int,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "war_room_fx")
    val radarAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_angle"
    )
    val driftPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift_phase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas
        val step = 56.dp.toPx()

        val gridColor = accentColor.copy(alpha = 0.045f)
        var gx = 0f
        while (gx < w) {
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
            gx += step
        }
        var gy = 0f
        while (gy < h) {
            drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            gy += step
        }

        val seed = chapterNumber * 0.65f
        val contourCenters = listOf(
            Offset(w * (0.22f + 0.04f * sin(seed)), h * (0.34f + 0.05f * cos(seed))),
            Offset(w * (0.78f - 0.05f * cos(seed)), h * (0.64f - 0.06f * sin(seed)))
        )
        contourCenters.forEachIndexed { idx, center ->
            for (ring in 1..4) {
                val baseR = (48f + ring * 38f + idx * 14f).dp.toPx()
                val path = Path()
                val segments = 48
                for (i in 0..segments) {
                    val a = (i.toFloat() / segments) * (2f * PI.toFloat())
                    val wobble = 1f + 0.14f * sin(a * 3f + seed + ring * 0.6f) +
                        0.08f * cos(a * 5f - seed)
                    val px = center.x + cos(a) * baseR * wobble
                    val py = center.y + sin(a) * baseR * 0.72f * wobble
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(
                    path = path,
                    color = accentColor.copy(alpha = (0.085f - ring * 0.015f).coerceAtLeast(0.02f)),
                    style = Stroke(width = 1.2f)
                )
            }
        }

        val radarCenter = Offset(w * 0.89f, h * 0.22f)
        val radarRadius = 116.dp.toPx()
        drawCircle(accentColor.copy(alpha = 0.09f), radarRadius, radarCenter, style = Stroke(1.4f))
        drawCircle(accentColor.copy(alpha = 0.06f), radarRadius * 0.66f, radarCenter, style = Stroke(1f))
        drawCircle(accentColor.copy(alpha = 0.05f), radarRadius * 0.33f, radarCenter, style = Stroke(1f))
        rotate(degrees = radarAngle, pivot = radarCenter) {
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to Color.Transparent,
                    0.82f to Color.Transparent,
                    1.0f to accentColor.copy(alpha = 0.22f),
                    center = radarCenter
                ),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = true,
                topLeft = Offset(radarCenter.x - radarRadius, radarCenter.y - radarRadius),
                size = Size(radarRadius * 2f, radarRadius * 2f)
            )
        }

        for (i in 0 until 18) {
            val baseX = ((i * 197 + chapterNumber * 43) % 1000) / 1000f
            val baseY = ((i * 313 + chapterNumber * 71) % 1000) / 1000f
            val px = ((baseX + driftPhase * (0.28f + (i % 3) * 0.08f)) % 1f) * w
            val py = ((baseY - driftPhase * (0.14f + (i % 2) * 0.05f) + 1f) % 1f) * h
            val r = (1.4f + (i % 3) * 0.8f).dp.toPx()
            val alpha = 0.14f + 0.14f * sin((driftPhase * 2f * PI + i).toFloat())
            drawCircle(
                color = accentColor.copy(alpha = alpha.coerceIn(0.05f, 0.30f)),
                radius = r,
                center = Offset(px, py)
            )
        }
    }
}

/**
 * Chapter card for the 4-card horizontal slider.
 * Active/unlocked/completed chapters render in full color; locked chapters render strictly in grayscale.
 * All cards remain clickable so selecting any card reveals that chapter's 15 stages below.
 */
@Composable
fun ChapterSliderCard(
    chapter: ChapterSpec,
    selected: Boolean,
    unlocked: Boolean,
    clearedCount: Int,
    stars: Int,
    stageStars: Map<Int, Int>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allCleared = unlocked && clearedCount == chapter.stages.size
    val bossIndices = chapter.stages.mapIndexedNotNull { idx, st -> if (st.isBossStage) idx else null }
    val progressFraction = clearedCount.toFloat() / chapter.stages.size.toFloat()

    val borderColor by animateColorAsState(
        targetValue = when {
            unlocked && selected -> chapter.accentColor
            allCleared -> TacticalEmerald
            unlocked -> chapter.accentColor.copy(alpha = 0.48f)
            selected -> MonoBright
            else -> MonoDim.copy(alpha = 0.8f)
        },
        label = "chapter_card_border"
    )
    val accentTint = when {
        allCleared -> TacticalEmerald
        unlocked -> chapter.accentColor
        else -> MonoMid
    }
    val statusText = when {
        allCleared -> stringResource(R.string.campaign_cleared)
        unlocked -> stringResource(R.string.campaign_active)
        else -> stringResource(R.string.campaign_locked)
    }
    val statusBg = when {
        allCleared -> TacticalEmerald.copy(alpha = 0.28f)
        unlocked -> chapter.accentColor.copy(alpha = 0.26f)
        else -> MonoDark.copy(alpha = 0.90f)
    }
    val statusFg = when {
        allCleared -> TacticalEmerald
        unlocked -> chapter.accentColor
        else -> MonoBright.copy(alpha = 0.85f)
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(if (unlocked) Color(0xFF141B22) else Color(0xFF111111))
            .border(
                width = if (selected) 2.2.dp else 1.2.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp)
            )
            .drawBehind {
                if (selected) {
                    val len = 10.dp.toPx()
                    val stroke = 3f
                    val c = if (unlocked) chapter.accentColor else MonoBright
                    drawLine(c, Offset(0f, len), Offset(0f, 0f), stroke)
                    drawLine(c, Offset(0f, 0f), Offset(len, 0f), stroke)
                    drawLine(c, Offset(size.width - len, 0f), Offset(size.width, 0f), stroke)
                    drawLine(c, Offset(size.width, 0f), Offset(size.width, len), stroke)
                    drawLine(c, Offset(0f, size.height - len), Offset(0f, size.height), stroke)
                    drawLine(c, Offset(0f, size.height), Offset(len, size.height), stroke)
                    drawLine(c, Offset(size.width - len, size.height), Offset(size.width, size.height), stroke)
                    drawLine(c, Offset(size.width, size.height - len), Offset(size.width, size.height), stroke)
                }
            }
            .clickable(onClick = onClick)
            .testTag("chapter_item_${chapter.number}")
    ) {
        // Chapter map artwork: full color when unlocked/completed, black-and-white when locked
        Image(
            painter = painterResource(id = chapter.mapBackgroundRes),
            contentDescription = "${chapter.title} map preview",
            contentScale = ContentScale.Crop,
            colorFilter = if (unlocked) null else GrayscaleColorFilter,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (unlocked) (if (selected) 0.82f else 0.65f) else (if (selected) 0.56f else 0.42f))
        )

        // Contrast scrim: subtle colored tint for active, strict monochrome black/gray for locked
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (unlocked) {
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0x880B0F13),
                                0.48f to chapter.accentColor.copy(alpha = if (selected) 0.16f else 0.06f),
                                1.0f to Color(0xEB0A0E12)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xAA0C0C0C),
                                0.48f to Color(0x66141414),
                                1.0f to Color(0xF0080808)
                            )
                        )
                    }
                )
        )

        // Card content
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            // Top row: chapter code + status pill / lock
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = chapter.code,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (unlocked) (if (selected) chapter.accentColor else TacticalBone) else MonoBright.copy(alpha = 0.85f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.8.sp
                        )
                    )
                    if (allCleared) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = stringResource(R.string.campaign_cleared),
                            tint = TacticalEmerald,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(statusBg)
                        .border(
                            width = 0.8.dp,
                            color = if (unlocked) accentTint.copy(alpha = 0.65f) else MonoDim,
                            shape = RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    if (!unlocked) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = stringResource(R.string.campaign_locked),
                            tint = MonoBright.copy(alpha = 0.85f),
                            modifier = Modifier.size(8.dp)
                        )
                    }
                    Text(
                        text = statusText,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = statusFg,
                            fontWeight = FontWeight.Bold,
                            fontSize = 7.5.sp,
                            letterSpacing = 0.5.sp
                        )
                    )
                }
            }

            // Bottom block: title + progress bar + counts & boss diamonds
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = chapter.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = if (unlocked) TacticalBone else MonoBright.copy(alpha = 0.82f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.5.sp
                    )
                )

                // Progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (unlocked) Color(0xAA080B0E) else MonoDark)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                            .background(if (unlocked) accentTint else MonoMid)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Boss diamonds (S05, S10, S15)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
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
                                        color = if (unlocked) bossColor.copy(alpha = 0.8f) else MonoDim,
                                        shape = RoundedCornerShape(1.5.dp)
                                    )
                            )
                        }
                        Text(
                            text = "$clearedCount/15",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (unlocked) TacticalBone.copy(alpha = 0.9f) else MonoMid,
                                fontSize = 8.5.sp
                            ),
                            modifier = Modifier.padding(start = 3.dp)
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
                            modifier = Modifier.size(10.dp)
                        )
                        Text(
                            text = "$stars/45",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (unlocked && stars > 0) TacticalAmberBright else MonoMid,
                                fontSize = 8.5.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

private const val SQRT3 = 1.7320508f

/**
 * Full-bleed regular flat-top hexagon silhouette for Model 16 × Model 18 holographic mission nodes.
 * Given box ratio W:H = 2:sqrt(3), vertices sit flush at (±rx, 0) and (±0.5*rx, ±ry),
 * maximizing usable interior space for artwork, stage numbers, badges, and stars.
 */
private val FlatTopHexShape: Shape = GenericShape { size, _ ->
    val cx = size.width / 2f
    val cy = size.height / 2f
    val rx = size.width / 2f
    val ry = size.height / 2f
    moveTo(cx + rx, cy)
    lineTo(cx + rx * 0.5f, cy + ry)
    lineTo(cx - rx * 0.5f, cy + ry)
    lineTo(cx - rx, cy)
    lineTo(cx - rx * 0.5f, cy - ry)
    lineTo(cx + rx * 0.5f, cy - ry)
    close()
}

private fun buildFlatTopHexPath(center: Offset, rx: Float, ry: Float): Path {
    return Path().apply {
        moveTo(center.x + rx, center.y)
        lineTo(center.x + rx * 0.5f, center.y + ry)
        lineTo(center.x - rx * 0.5f, center.y + ry)
        lineTo(center.x - rx, center.y)
        lineTo(center.x - rx * 0.5f, center.y - ry)
        lineTo(center.x + rx * 0.5f, center.y - ry)
        close()
    }
}

private fun flatTopHexVertices(center: Offset, rx: Float, ry: Float): List<Offset> = listOf(
    Offset(center.x + rx, center.y),
    Offset(center.x + rx * 0.5f, center.y + ry),
    Offset(center.x - rx * 0.5f, center.y + ry),
    Offset(center.x - rx, center.y),
    Offset(center.x - rx * 0.5f, center.y - ry),
    Offset(center.x + rx * 0.5f, center.y - ry)
)

/**
 * Distance from the center of a full-bleed flat-top hexagon with half-extents (rx, ry)
 * to its perimeter along unit direction (ux, uy).
 */
private fun hexEdgeDistance(rx: Float, ry: Float, ux: Float, uy: Float): Float {
    val nx = abs(ux) / rx.coerceAtLeast(1e-3f)
    val ny = abs(uy) / ry.coerceAtLeast(1e-3f)
    // Boundary constraints matching FlatTopHexShape:
    //   1) ny <= 1
    //   2) nx + 0.5 * ny <= 1
    val tY = if (ny > 1e-4f) 1f / ny else Float.MAX_VALUE
    val denom = nx + 0.5f * ny
    val tDiag = if (denom > 1e-4f) 1f / denom else Float.MAX_VALUE
    return min(tY, tDiag)
}

/**
 * Interactive 3-row × 5-column staggered hexagonal mission network (Model 16 × Model 18)
 * displaying all 15 combat stages of the active chapter in a snake progression path:
 *   Row 1: Stages 01–05 (left → right)
 *   Row 2: Stages 06–10 (right → left, staggered right by half a column)
 *   Row 3: Stages 11–15 (left → right)
 */
@Composable
fun TacticalStageMap(
    chapter: ChapterSpec,
    selectedStage: StageSpec,
    unlockedGlobalStage: Int,
    stageStars: Map<Int, Int>,
    onSelectStage: (StageSpec) -> Unit,
    isStageOverrideActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val rows = 3
    val cols = 5
    val density = LocalDensity.current

    // Single shared lightweight animation drives frontier beacon, selected pulse, and Stage 15 boss aura
    val infiniteTransition = rememberInfiniteTransition(label = "hex_network_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                // Subtle Model 16 holographic blueprint corner reticles & center axis line
                val frameColor = chapter.accentColor.copy(alpha = 0.22f)
                val bLen = 12.dp.toPx()
                val stroke = 1.4.dp.toPx()
                drawLine(frameColor, Offset(0f, bLen), Offset(0f, 0f), stroke)
                drawLine(frameColor, Offset(0f, 0f), Offset(bLen, 0f), stroke)
                drawLine(frameColor, Offset(size.width - bLen, 0f), Offset(size.width, 0f), stroke)
                drawLine(frameColor, Offset(size.width, 0f), Offset(size.width, bLen), stroke)
                drawLine(frameColor, Offset(0f, size.height - bLen), Offset(0f, size.height), stroke)
                drawLine(frameColor, Offset(0f, size.height), Offset(bLen, size.height), stroke)
                drawLine(frameColor, Offset(size.width - bLen, size.height), Offset(size.width, size.height), stroke)
                drawLine(frameColor, Offset(size.width, size.height - bLen), Offset(size.width, size.height), stroke)
            }
            .testTag("stage_grid")
    ) {
        val availW = maxWidth
        val availH = maxHeight
        val padH = 10.dp
        val padV = if (availH < 175.dp) 2.dp else 5.dp
        val innerW = (availW - padH * 2).coerceAtLeast(240.dp)
        val innerH = (availH - padV * 2).coerceAtLeast(136.dp)

        // Reserve subtle breathing space around each hexagon so selected/boss glow never clips
        val vGapDp = when {
            availH < 175.dp -> 4.dp
            availH < 210.dp -> 6.dp
            else -> 8.dp
        }
        val minHGapDp = 6.dp
        val maxHGapDp = 36.dp

        val maxHexHByHeight = (innerH - vGapDp * (rows - 1) - 4.dp) / rows.toFloat()
        val maxHexWByWidth = (innerW - minHGapDp * 4.5f - 8.dp) / 5.5f
        val maxHexHByWidth = maxHexWByWidth * (SQRT3 / 2f)

        val rawHexH = min(maxHexHByHeight.value, maxHexHByWidth.value)
        val hexH = (if (rawHexH >= 48f) rawHexH else rawHexH.coerceAtLeast(42f)).dp
        val hexW = (hexH.value * (2f / SQRT3)).dp
        val hGapDp = (((innerW - hexW * 5.5f) / 4.5f).value)
            .coerceIn(minHGapDp.value, maxHGapDp.value).dp

        val hexWPx = with(density) { hexW.toPx() }
        val hexHPx = with(density) { hexH.toPx() }
        val hGapPx = with(density) { hGapDp.toPx() }
        val vGapPx = with(density) { vGapDp.toPx() }
        val pitchX = hexWPx + hGapPx
        val pitchY = hexHPx + vGapPx

        val gridWidthPx = hexWPx * 5f + hGapPx * 4f + pitchX * 0.5f
        val gridHeightPx = hexHPx * 3f + vGapPx * 2f

        val availWPx = with(density) { availW.toPx() }
        val availHPx = with(density) { availH.toPx() }
        val originX = (availWPx - gridWidthPx) / 2f
        val originY = ((availHPx - gridHeightPx) / 2f).coerceAtLeast(0f)

        // Compute snake-path centers for all 15 stages:
        // Row 0: 01–05 (L -> R)
        // Row 1: 06–10 (R -> L, staggered right by +0.5 * pitchX)
        // Row 2: 11–15 (L -> R)
        val nodeCenters = remember(chapter.number, availWPx, availHPx) {
            List(chapter.stages.size) { stageIdx ->
                val r = stageIdx / cols
                val inRow = stageIdx % cols
                val col = if (r == 1) (cols - 1 - inRow) else inRow
                val staggerX = if (r == 1) pitchX * 0.5f else 0f
                Offset(
                    x = originX + staggerX + col * pitchX + hexWPx / 2f,
                    y = originY + r * pitchY + hexHPx / 2f
                )
            }
        }

        // Layer 1: Background holographic honeycomb lattice + clean edge-to-edge snake progression routes
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val rx = hexWPx / 2f
            val ry = hexHPx / 2f

            // Faint Model 16 decorative guide hex outlines in empty outer corners for network cohesion
            val ghostColor = chapter.accentColor.copy(alpha = 0.055f)
            val ghostCenters = listOf(
                Offset(originX - pitchX * 0.5f + rx, originY + ry),
                Offset(originX + pitchX * 5.0f + rx, originY + pitchY * 2f + ry)
            )
            ghostCenters.forEach { gc ->
                if (gc.x - rx > -hexWPx * 0.4f && gc.x + rx < size.width + hexWPx * 0.4f) {
                    drawPath(
                        path = buildFlatTopHexPath(gc, rx * 0.88f, ry * 0.88f),
                        color = ghostColor,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }

            // Faint tactical rail lines behind each row (gives Model 16 grid alignment feel)
            val rowRailColor = chapter.accentColor.copy(alpha = 0.06f)
            for (r in 0 until rows) {
                val ryCenter = originY + r * pitchY + ry
                drawLine(
                    color = rowRailColor,
                    start = Offset(originX * 0.4f, ryCenter),
                    end = Offset(size.width - originX * 0.4f, ryCenter),
                    strokeWidth = 1f
                )
            }

            val dash = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
            val edgeGapPx = 2.5.dp.toPx()

            // Connect consecutive stages 01 -> 02 -> ... -> 15 strictly edge-to-edge
            for (i in 0 until chapter.stages.size - 1) {
                val from = nodeCenters[i]
                val to = nodeCenters[i + 1]
                val dx = to.x - from.x
                val dy = to.y - from.y
                val dist = sqrt(dx * dx + dy * dy)
                if (dist <= 1f) continue
                val ux = dx / dist
                val uy = dy / dist

                val startDist = hexEdgeDistance(rx, ry, ux, uy) + edgeGapPx
                val endDist = hexEdgeDistance(rx, ry, -ux, -uy) + edgeGapPx
                if (startDist + endDist >= dist) continue

                val startPt = Offset(from.x + ux * startDist, from.y + uy * startDist)
                val endPt = Offset(to.x - ux * endDist, to.y - uy * endDist)

                val fromStage = chapter.stages[i]
                val toStage = chapter.stages[i + 1]
                val segmentUnlocked = toStage.globalIndex <= unlockedGlobalStage
                val segmentCleared = (stageStars[fromStage.globalIndex] ?: 0) > 0 && segmentUnlocked
                val isToFrontier = toStage.globalIndex == unlockedGlobalStage

                val lineColor = when {
                    segmentCleared -> chapter.accentColor.copy(alpha = 0.92f)
                    isToFrontier -> chapter.accentColor.copy(alpha = 0.48f + 0.34f * pulse)
                    segmentUnlocked -> chapter.accentColor.copy(alpha = 0.44f)
                    else -> MonoDim.copy(alpha = 0.56f)
                }

                // Soft holographic glow underlay for cleared/active segments
                if (segmentCleared || isToFrontier) {
                    drawLine(
                        color = chapter.accentColor.copy(alpha = if (segmentCleared) 0.28f else 0.14f * pulse),
                        start = startPt,
                        end = endPt,
                        strokeWidth = if (segmentCleared) 8.dp.toPx() else 5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Primary tactical route conduit
                drawLine(
                    color = lineColor,
                    start = startPt,
                    end = endPt,
                    strokeWidth = if (segmentCleared) 2.4.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = if (segmentUnlocked) null else dash
                )

                // Crisp endpoint socket pips cleanly anchoring to hexagon edges
                val pipRadius = if (segmentCleared) 2.3.dp.toPx() else 1.8.dp.toPx()
                drawCircle(color = lineColor, radius = pipRadius, center = startPt)
                drawCircle(color = lineColor, radius = pipRadius, center = endPt)

                // Subtle directional chevron midpoint tick on unlocked segments
                if (segmentCleared || isToFrontier) {
                    val mid = Offset((startPt.x + endPt.x) / 2f, (startPt.y + endPt.y) / 2f)
                    val perpX = -uy
                    val perpY = ux
                    val chevLen = 3.2.dp.toPx()
                    val chevPath = Path().apply {
                        moveTo(mid.x - ux * chevLen + perpX * chevLen * 0.75f, mid.y - uy * chevLen + perpY * chevLen * 0.75f)
                        lineTo(mid.x + ux * chevLen * 0.6f, mid.y + uy * chevLen * 0.6f)
                        lineTo(mid.x - ux * chevLen - perpX * chevLen * 0.75f, mid.y - uy * chevLen - perpY * chevLen * 0.75f)
                    }
                    drawPath(
                        path = chevPath,
                        color = lineColor.copy(alpha = 0.95f),
                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }

        // Layer 2: All 15 interactive hexagonal mission nodes positioned at exact snake coordinates
        chapter.stages.forEachIndexed { idx, stage ->
            val center = nodeCenters[idx]
            val unlocked = stage.globalIndex <= unlockedGlobalStage
            val testAccess = !unlocked && isStageOverrideActive
            val canSelect = unlocked || testAccess
            val stars = stageStars[stage.globalIndex] ?: 0
            val isFrontier = stage.globalIndex == unlockedGlobalStage
            val isSelected = stage.globalIndex == selectedStage.globalIndex
            val z = when {
                isSelected && canSelect -> 3f
                isFrontier -> 2f
                stage.isBossStage && unlocked -> 1.5f
                else -> 1f
            }

            StageMapNode(
                stage = stage,
                accentColor = chapter.accentColor,
                unlocked = unlocked,
                testAccess = testAccess,
                isSelected = isSelected,
                isFrontier = isFrontier,
                frontierPulse = pulse,
                stars = stars,
                compact = hexH < 64.dp,
                onClick = { if (canSelect) onSelectStage(stage) },
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (center.x - hexWPx / 2f).roundToInt(),
                            y = (center.y - hexHPx / 2f).roundToInt()
                        )
                    }
                    .requiredSize(width = hexW, height = hexH)
                    .zIndex(z)
            )
        }
    }
}

@Composable
private fun StageMapNode(
    stage: StageSpec,
    accentColor: Color,
    unlocked: Boolean,
    testAccess: Boolean,
    isSelected: Boolean,
    isFrontier: Boolean,
    frontierPulse: Float,
    stars: Int,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canInteract = unlocked || testAccess
    val isCompleted = unlocked && stars > 0
    val isFinalBoss = stage.isBossStage && stage.bossLevel >= 3
    val bossColor = when (stage.bossLevel) {
        1 -> TacticalAmberBright
        2 -> Color(0xFFF97316)
        else -> TacticalCrimson
    }
    val nodeBorderColor = when {
        testAccess && isSelected -> TacticalCyan
        testAccess -> TacticalCyan.copy(alpha = 0.44f)
        !unlocked -> MonoDim.copy(alpha = 0.72f)
        isSelected -> accentColor
        isFinalBoss -> bossColor.copy(alpha = 0.78f + 0.22f * frontierPulse)
        stage.isBossStage -> bossColor.copy(alpha = 0.90f)
        isFrontier -> TacticalCyan.copy(alpha = 0.56f + 0.44f * frontierPulse)
        isCompleted -> TacticalEmerald.copy(alpha = 0.85f)
        else -> accentColor.copy(alpha = 0.50f)
    }

    val stateLabel = when {
        testAccess && isSelected -> "Test Access, Selected"
        testAccess -> "Locked, Test Access"
        !unlocked -> "Locked"
        isSelected && isFrontier -> "Selected, Next"
        isSelected -> "Selected"
        isFrontier -> "Next"
        isCompleted -> "Completed, $stars stars"
        else -> "Unlocked"
    }
    val a11yDesc = buildString {
        append("Stage ${stage.stageNumber.toString().padStart(2, '0')}")
        if (stage.stageName.isNotBlank()) append(", ${stage.stageName}")
        append(", ${stage.missionType.title}")
        if (stage.isBossStage) {
            append(if (stage.bossName.isNotBlank()) ", Boss ${stage.bossName}" else ", Boss Level ${stage.bossLevel}")
        }
        append(", $stateLabel")
    }

    val nodeScale = when {
        isSelected && canInteract -> if (compact) 1.04f else 1.07f
        isFinalBoss && unlocked -> if (compact) 1.02f else 1.03f
        else -> 1f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = nodeScale
                scaleY = nodeScale
            }
            .drawBehind {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val rx = size.width / 2f
                val ry = size.height / 2f

                // Outer holographic glow halo for Selected, Frontier, and unlocked Boss stages
                if ((canInteract && isSelected) || (unlocked && (isFrontier || isFinalBoss))) {
                    val glowColor = when {
                        testAccess && isSelected -> TacticalCyan
                        isSelected -> accentColor
                        isFinalBoss -> bossColor
                        else -> TacticalCyan
                    }
                    val glowAlpha = when {
                        isSelected -> 0.24f + 0.18f * frontierPulse
                        isFinalBoss -> 0.20f + 0.16f * frontierPulse
                        else -> 0.14f + 0.14f * frontierPulse
                    }
                    drawPath(
                        path = buildFlatTopHexPath(Offset(cx, cy), rx * 1.13f, ry * 1.13f),
                        color = glowColor.copy(alpha = glowAlpha),
                        style = Stroke(width = if (isSelected) 3.4.dp.toPx() else 2.dp.toPx())
                    )
                    // Secondary expanding beacon ring for Frontier & Stage 15 Final Boss
                    if (unlocked && (isFrontier || isFinalBoss)) {
                        val ringScale = 1.08f + frontierPulse * 0.10f
                        drawPath(
                            path = buildFlatTopHexPath(Offset(cx, cy), rx * ringScale, ry * ringScale),
                            color = glowColor.copy(alpha = (1f - frontierPulse) * 0.45f),
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }
                }
            }
            .clip(FlatTopHexShape)
            .background(if (unlocked) Color(0xFF0A1016) else Color(0xFF0E0E10))
            .clickable(
                enabled = canInteract,
                role = Role.Button,
                onClick = onClick
            )
            .drawWithContent {
                drawContent()
                val cx = size.width / 2f
                val cy = size.height / 2f
                val rx = size.width / 2f
                val ry = size.height / 2f

                // Primary hexagonal border stroke
                val borderW = when {
                    isSelected && canInteract -> 2.4.dp.toPx()
                    isFinalBoss && unlocked -> 2.0.dp.toPx()
                    isFrontier || (stage.isBossStage && unlocked) -> 1.7.dp.toPx()
                    isCompleted -> 1.5.dp.toPx()
                    testAccess -> 1.4.dp.toPx()
                    else -> 1.1.dp.toPx()
                }
                drawPath(
                    path = buildFlatTopHexPath(Offset(cx, cy), rx - borderW / 2f, ry - borderW / 2f),
                    color = nodeBorderColor,
                    style = Stroke(width = borderW, join = StrokeJoin.Miter)
                )

                // Inner precision hairline hexagon (Model 16 holographic bevel)
                val innerTint = when {
                    testAccess && isSelected -> TacticalCyan.copy(alpha = 0.55f)
                    testAccess -> TacticalCyan.copy(alpha = 0.22f)
                    !unlocked -> MonoDim.copy(alpha = 0.28f)
                    isSelected -> accentColor.copy(alpha = 0.55f)
                    isFinalBoss -> bossColor.copy(alpha = 0.52f)
                    stage.isBossStage -> bossColor.copy(alpha = 0.36f)
                    isCompleted -> TacticalEmerald.copy(alpha = 0.36f)
                    else -> accentColor.copy(alpha = 0.20f)
                }
                drawPath(
                    path = buildFlatTopHexPath(Offset(cx, cy), rx * 0.87f, ry * 0.87f),
                    color = innerTint,
                    style = Stroke(width = 0.85.dp.toPx())
                )

                // Subtle illuminated corner vertex pips on Selected or Final Boss hexagons
                if ((canInteract && isSelected) || (unlocked && isFinalBoss)) {
                    val pipC = when {
                        testAccess && isSelected -> TacticalCyan
                        isSelected -> accentColor
                        else -> bossColor
                    }
                    val verts = flatTopHexVertices(Offset(cx, cy), rx - 2.dp.toPx(), ry - 2.dp.toPx())
                    val pipR = if (isSelected) 2.2.dp.toPx() else 1.8.dp.toPx()
                    verts.forEach { pt ->
                        drawCircle(color = pipC, radius = pipR, center = pt)
                    }
                }
            }
            .semantics {
                contentDescription = a11yDesc
                stateDescription = stateLabel
                if (!canInteract) {
                    disabled()
                } else {
                    selected = isSelected
                }
            }
            .testTag("stage_tile_${stage.chapterNumber}_${stage.stageNumber}")
    ) {
        // Stage unique map artwork cropped inside the hexagon (grayscale when locked)
        Image(
            painter = painterResource(id = stage.mapBackgroundRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = if (unlocked) null else GrayscaleColorFilter,
            modifier = Modifier
                .fillMaxSize()
                .alpha(
                    when {
                        !unlocked -> 0.32f
                        isSelected -> 0.82f
                        isFrontier -> 0.70f
                        isCompleted -> 0.66f
                        else -> 0.56f
                    }
                )
        )

        // Balanced dark atmospheric scrim ensuring crisp stage number and star readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    when {
                        !unlocked -> Brush.verticalGradient(
                            listOf(Color(0xC20A0A0C), Color(0xE8070709))
                        )
                        isSelected -> Brush.verticalGradient(
                            listOf(
                                accentColor.copy(alpha = 0.28f),
                                Color(0x8A081018),
                                Color(0xD8070C12)
                            )
                        )
                        isFinalBoss -> Brush.verticalGradient(
                            listOf(
                                bossColor.copy(alpha = 0.30f),
                                Color(0x94140709),
                                Color(0xE00A0608)
                            )
                        )
                        stage.isBossStage -> Brush.verticalGradient(
                            listOf(
                                bossColor.copy(alpha = 0.22f),
                                Color(0x96100C0D),
                                Color(0xDC080A0D)
                            )
                        )
                        isFrontier -> Brush.verticalGradient(
                            listOf(
                                TacticalCyan.copy(alpha = 0.16f + 0.10f * frontierPulse),
                                Color(0x8E071016),
                                Color(0xD4060B10)
                            )
                        )
                        isCompleted -> Brush.verticalGradient(
                            listOf(
                                TacticalEmerald.copy(alpha = 0.18f),
                                Color(0x90091210),
                                Color(0xD6070D0C)
                            )
                        )
                        else -> Brush.verticalGradient(
                            listOf(
                                TacticalSurface.copy(alpha = 0.32f),
                                Color(0x96091016),
                                Color(0xD8060A0F)
                            )
                        )
                    }
                )
        )

        // Invisible state-marker anchors kept inside hexagon bounds for reliable UI test assertions
        if (isSelected && canInteract) {
            Box(modifier = Modifier.size(1.dp).align(Alignment.Center).testTag("stage_selected_${stage.chapterNumber}_${stage.stageNumber}"))
        }
        if (isCompleted) {
            Box(modifier = Modifier.size(1.dp).align(Alignment.Center).testTag("stage_completed_${stage.chapterNumber}_${stage.stageNumber}"))
        }
        if (isFrontier) {
            Box(modifier = Modifier.size(1.dp).align(Alignment.Center).testTag("stage_frontier_${stage.chapterNumber}_${stage.stageNumber}"))
        }

        // Top badge slot: Boss emblem (L1/L2/L3), Frontier NEXT beacon, or Emerald check for Completed
        when {
            stage.isBossStage -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (compact) 4.dp else 5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (unlocked) bossColor.copy(alpha = if (isFinalBoss) 0.34f else 0.24f)
                            else MonoDark.copy(alpha = 0.90f)
                        )
                        .border(
                            width = 0.7.dp,
                            color = if (unlocked) bossColor.copy(alpha = 0.90f) else MonoDim.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(3.dp)
                        )
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                        .testTag("stage_boss_${stage.chapterNumber}_${stage.stageNumber}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = if (unlocked) bossColor else MonoMid.copy(alpha = 0.72f),
                        modifier = Modifier.size(if (compact) 7.dp else 8.dp)
                    )
                    Text(
                        text = if (isFinalBoss) "B3" else "L${stage.bossLevel}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (unlocked) bossColor else MonoMid.copy(alpha = 0.72f),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (compact) 7.sp else 7.5.sp,
                            letterSpacing = 0.4.sp
                        )
                    )
                }
            }
            isFrontier -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (compact) 4.dp else 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(TacticalCyan.copy(alpha = 0.48f + 0.52f * frontierPulse))
                    )
                    Text(
                        text = stringResource(R.string.campaign_next),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 6.5.sp else 7.sp,
                            letterSpacing = 0.6.sp
                        )
                    )
                }
            }
            isCompleted -> {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = stringResource(R.string.campaign_status_completed),
                    tint = TacticalEmerald,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (compact) 4.dp else 5.dp)
                        .size(if (compact) 10.dp else 12.dp)
                )
            }
            unlocked -> {
                Text(
                    text = stage.missionType.tacticalTag,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TacticalBone.copy(alpha = 0.72f),
                        fontWeight = FontWeight.Bold,
                        fontSize = if (compact) 6.5.sp else 7.sp,
                        letterSpacing = 0.5.sp
                    ),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (compact) 4.dp else 5.dp)
                )
            }
        }

        // Center content: Lock + muted number (Locked) OR bright stage number (Unlocked)
        if (!unlocked) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = if (stage.isBossStage) 6.dp else 0.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = stringResource(R.string.campaign_locked),
                    tint = when {
                        testAccess && isSelected -> TacticalCyan
                        testAccess -> TacticalCyan.copy(alpha = 0.78f)
                        else -> MonoBright.copy(alpha = 0.65f)
                    },
                    modifier = Modifier
                        .size(if (compact) 12.dp else 14.dp)
                        .testTag("stage_lock_${stage.chapterNumber}_${stage.stageNumber}")
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = stage.stageNumber.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = when {
                            testAccess && isSelected -> TacticalBone
                            testAccess -> TacticalCyan.copy(alpha = 0.85f)
                            else -> MonoBright.copy(alpha = 0.62f)
                        },
                        fontSize = if (compact) 8.5.sp else 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                )
            }
        } else {
            Text(
                text = stage.stageNumber.toString().padStart(2, '0'),
                style = MaterialTheme.typography.titleLarge.copy(
                    color = when {
                        isSelected -> TacticalBone
                        isFinalBoss -> Color(0xFFFFE4E6)
                        else -> TacticalBone.copy(alpha = 0.94f)
                    },
                    fontSize = when {
                        compact && isSelected -> 14.5.sp
                        compact -> 13.5.sp
                        isSelected -> 17.5.sp
                        else -> 16.sp
                    },
                    fontWeight = if (isSelected || stage.isBossStage) FontWeight.ExtraBold else FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(
                        top = if (stage.isBossStage || isFrontier || isCompleted) 4.dp else 0.dp,
                        bottom = if (compact) 5.dp else 7.dp
                    )
            )

            // Bottom star row (0–3 stars) tucked inside the flat lower hexagon edge
            Row(
                horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (compact) 4.dp else 5.5.dp)
            ) {
                for (i in 1..3) {
                    Icon(
                        imageVector = if (i <= stars) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = null,
                        tint = if (i <= stars) TacticalAmberBright else MonoBright.copy(alpha = 0.42f),
                        modifier = Modifier.size(if (compact) 8.5.dp else 10.dp)
                    )
                }
            }
        }
    }
}
