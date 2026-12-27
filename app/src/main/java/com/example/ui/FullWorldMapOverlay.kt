package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import com.example.R
import com.example.game.GraphicsPreset
import com.example.game.HudSnapshot
import com.example.game.MinimapViewportMath
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Expandable full-world tactical map overlay for RHD 2D.
 *
 * - Displays the entire world (8400 × 5400 in Sandbox Lab) preserving exact aspect ratio.
 * - Shows live player position & facing direction, gameplay camera viewport frame,
 *   and all five landmark locations with clear discovered vs undiscovered states.
 * - Supports pinch-to-zoom, drag/pan, double-tap zoom toggle, and recenter-on-player.
 * - Blocks all underlying gameplay touches while open; closing returns immediately to the local minimap.
 */
@Composable
fun FullWorldMapOverlay(
    hud: HudSnapshot,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH
) {
    BackHandler { onClose() }

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val sbExp = hud.sandboxExploration
    val showRichEffects = graphicsPreset != GraphicsPreset.LOW

    var zoom by remember { mutableFloatStateOf(MinimapViewportMath.FULL_MAP_MIN_ZOOM) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var containerW by remember { mutableFloatStateOf(1f) }
    var containerH by remember { mutableFloatStateOf(1f) }
    var lastFittedW by remember { mutableFloatStateOf(1f) }
    var lastFittedH by remember { mutableFloatStateOf(1f) }
    val recenterPulse = remember { Animatable(0f) }
    var recenterCount by remember { mutableStateOf(0) }

    val pulseTransition = rememberInfiniteTransition(label = "full_map_pulse")
    val poiPulse = pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "full_map_poi_pulse"
    )

    val fitToWorld: () -> Unit = {
        zoom = MinimapViewportMath.FULL_MAP_MIN_ZOOM
        panX = 0f
        panY = 0f
    }

    val recenterOnPlayer: () -> Unit = {
        val targetZoom = if (zoom < 1.25f) 1.6f else zoom
        zoom = targetZoom.coerceIn(
            MinimapViewportMath.FULL_MAP_MIN_ZOOM,
            MinimapViewportMath.FULL_MAP_MAX_ZOOM
        )
        val (rx, ry) = MinimapViewportMath.computeRecenterPan(
            normX = hud.playerNormX,
            normY = hud.playerNormY,
            fittedWidth = lastFittedW,
            fittedHeight = lastFittedH,
            zoom = zoom,
            containerWidth = containerW,
            containerHeight = containerH
        )
        panX = rx
        panY = ry
        recenterCount += 1
        scope.launch {
            recenterPulse.snapTo(1f)
            recenterPulse.animateTo(0f, tween(650, easing = FastOutSlowInEasing))
        }
    }

    // Consume every tap/drag on the backdrop so zero gestures leak to gameplay controls.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xEB070B0F))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("full_world_map_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top bar: concise title, discovery counter, optional FIT reset, recenter, and close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.full_map_title),
                        maxLines = 1,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = TacticalBone,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp,
                            fontSize = 14.sp
                        )
                    )
                    if (sbExp != null) {
                        val badgeColor = if (sbExp.discoveredCount >= sbExp.totalCount) TacticalEmerald else TacticalCyan
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xCC0D141A))
                                .border(0.8.dp, badgeColor.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("full_map_discovery_badge")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor)
                            )
                            Text(
                                text = "${sbExp.discoveredCount}/${sbExp.totalCount}",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }
                    if (zoom > 1.05f) {
                        val fitDesc = stringResource(R.string.full_map_fit_desc)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xCC111922))
                                .border(0.8.dp, Color(0x66CBD5E1), RoundedCornerShape(6.dp))
                                .clickable(onClick = fitToWorld)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .semantics { contentDescription = fitDesc }
                                .testTag("full_map_fit_button")
                        ) {
                            Text(
                                text = "${stringResource(R.string.full_map_fit_label)} (${String.format("%.1f", zoom)}×)",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TacticalBone,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = recenterOnPlayer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xCC111922))
                            .border(0.9.dp, TacticalCyan.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .testTag("full_map_recenter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = stringResource(R.string.full_map_recenter_desc),
                            tint = TacticalCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xCC161B22))
                            .border(0.9.dp, Color(0x70E2E8F0), RoundedCornerShape(10.dp))
                            .testTag("full_map_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.full_map_close_desc),
                            tint = TacticalBone,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Interactive aspect-locked full-world map viewport
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0E1318))
                    .border(1.dp, Color(0x45E2E8F0), RoundedCornerShape(12.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, pan, gestureZoom, _ ->
                            val prevZoom = zoom
                            val nextZoom = (prevZoom * gestureZoom).coerceIn(
                                MinimapViewportMath.FULL_MAP_MIN_ZOOM,
                                MinimapViewportMath.FULL_MAP_MAX_ZOOM
                            )
                            val scaleFactor = if (prevZoom > 0.001f) nextZoom / prevZoom else 1f
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val focusX = centroid.x - cx - panX
                            val focusY = centroid.y - cy - panY
                            val rawPanX = panX - focusX * (scaleFactor - 1f) + pan.x
                            val rawPanY = panY - focusY * (scaleFactor - 1f) + pan.y
                            val (clampedX, clampedY) = MinimapViewportMath.clampPanOffset(
                                panX = rawPanX,
                                panY = rawPanY,
                                fittedWidth = lastFittedW,
                                fittedHeight = lastFittedH,
                                zoom = nextZoom,
                                containerWidth = size.width.toFloat(),
                                containerHeight = size.height.toFloat()
                            )
                            zoom = nextZoom
                            panX = clampedX
                            panY = clampedY
                        }
                    }
                    .pointerInput(hud.playerNormX, hud.playerNormY) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (zoom > 1.25f) {
                                    fitToWorld()
                                } else {
                                    recenterOnPlayer()
                                }
                            }
                        )
                    }
                    .testTag("full_map_canvas_container")
            ) {
                val cw = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val ch = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                val padPx = with(density) { 14.dp.toPx() }
                val fitted = MinimapViewportMath.computeFittedMapRect(
                    containerW = cw,
                    containerH = ch,
                    worldWidth = hud.worldWidth,
                    worldHeight = hud.worldHeight,
                    paddingPx = padPx
                )
                containerW = cw
                containerH = ch
                lastFittedW = fitted.width
                lastFittedH = fitted.height

                val mapW = fitted.width * zoom
                val mapH = fitted.height * zoom
                val mapLeft = cw * 0.5f - mapW * 0.5f + panX
                val mapTop = ch * 0.5f - mapH * 0.5f + panY

                val southernFound = sbExp?.pois?.any { it.id == "southern_hidden" && it.discovered } == true
                val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("full_map_canvas")
                ) {
                    clipRect(0f, 0f, size.width, size.height) {
                        // World terrain plate
                        drawRect(
                            color = if (sbExp != null) Color(0xFF192027) else Color(0xFF1A1712),
                            topLeft = Offset(mapLeft, mapTop),
                            size = Size(mapW, mapH)
                        )

                        // Subtle coordinate grid aligned to the 8400×5400 world
                        if (showRichEffects) {
                            val gridCol = Color(0x20CBD5E1)
                            for (i in 1..6) {
                                val gx = mapLeft + mapW * (i / 7f)
                                drawLine(gridCol, Offset(gx, mapTop), Offset(gx, mapTop + mapH), 1f)
                            }
                            for (j in 1..5) {
                                val gy = mapTop + mapH * (j / 6f)
                                drawLine(gridCol, Offset(mapLeft, gy), Offset(mapLeft + mapW, gy), 1f)
                            }
                        }

                        // Sandbox regions, trails, and micro-landmarks
                        if (sbExp != null) {
                            for (z in sbExp.zones) {
                                val zw = z.nrx * 2f * mapW
                                val zh = z.nry * 2f * mapH
                                drawOval(
                                    color = Color(z.tintArgb),
                                    topLeft = Offset(mapLeft + z.nx * mapW - zw * 0.5f, mapTop + z.ny * mapH - zh * 0.5f),
                                    size = Size(zw, zh)
                                )
                            }

                            for (p in sbExp.paths) {
                                val start = Offset(mapLeft + p.nx1 * mapW, mapTop + p.ny1 * mapH)
                                val end = Offset(mapLeft + p.nx2 * mapW, mapTop + p.ny2 * mapH)
                                if (p.isHiddenTrail) {
                                    if (southernFound) {
                                        drawLine(
                                            color = Color(0x88A78BFA),
                                            start = start,
                                            end = end,
                                            strokeWidth = 2.0f,
                                            cap = StrokeCap.Round,
                                            pathEffect = dashEffect
                                        )
                                    }
                                } else {
                                    drawLine(
                                        color = Color(0x8AE2E8F0),
                                        start = start,
                                        end = end,
                                        strokeWidth = 2.6f,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }

                            for (ml in sbExp.microLandmarks) {
                                val mx = mapLeft + ml.nx * mapW
                                val my = mapTop + ml.ny * mapH
                                drawCircle(
                                    color = Color(ml.accentArgb).copy(alpha = 0.50f),
                                    radius = 3.6f,
                                    center = Offset(mx, my)
                                )
                            }
                        }

                        // World boundary border & corner ticks
                        drawRect(
                            color = Color(0x9964B5F6),
                            topLeft = Offset(mapLeft, mapTop),
                            size = Size(mapW, mapH),
                            style = Stroke(width = 1.8f)
                        )

                        // Compound floors, lanes, and obstacles (for non-sandbox stages)
                        for (fz in hud.minimapFloors) {
                            drawRect(
                                color = Color(0x3638BDF8),
                                topLeft = Offset(mapLeft + fz.nx * mapW, mapTop + fz.ny * mapH),
                                size = Size((fz.nw * mapW).coerceAtLeast(2f), (fz.nh * mapH).coerceAtLeast(2f))
                            )
                        }
                        for (lane in hud.minimapLanes) {
                            drawRect(
                                color = Color(0x4AD9C59A),
                                topLeft = Offset(mapLeft + lane.nx * mapW, mapTop + lane.ny * mapH),
                                size = Size((lane.nw * mapW).coerceAtLeast(2f), (lane.nh * mapH).coerceAtLeast(2f))
                            )
                        }
                        for (ob in hud.minimapObstacles) {
                            drawRect(
                                color = Color(0x7ACBD5E1),
                                topLeft = Offset(mapLeft + ob.nx * mapW, mapTop + ob.ny * mapH),
                                size = Size((ob.nw * mapW).coerceAtLeast(2f), (ob.nh * mapH).coerceAtLeast(2f))
                            )
                        }

                        // All 5 Sandbox Landmark POI markers (clear found vs unfound distinction)
                        if (sbExp != null) {
                            val pulse = poiPulse.value
                            for (p in sbExp.pois) {
                                val sx = mapLeft + p.nx * mapW
                                val sy = mapTop + p.ny * mapH
                                val accent = Color(p.accentArgb)
                                val r = if (p.discovered) 8.5f else 9.0f
                                if (showRichEffects) {
                                    drawCircle(
                                        color = (if (p.discovered) TacticalEmerald else accent).copy(
                                            alpha = if (p.discovered) 0.22f else 0.26f * pulse
                                        ),
                                        radius = 16f,
                                        center = Offset(sx, sy)
                                    )
                                }
                                val diamond = Path().apply {
                                    moveTo(sx, sy - r)
                                    lineTo(sx + r, sy)
                                    lineTo(sx, sy + r)
                                    lineTo(sx - r, sy)
                                    close()
                                }
                                if (p.discovered) {
                                    drawPath(diamond, TacticalEmerald)
                                    drawPath(diamond, Color(0xFF0A1412), style = Stroke(width = 1.6f))
                                } else {
                                    drawPath(diamond, Color(0xCC0D141A))
                                    drawPath(diamond, accent, style = Stroke(width = 2.2f))
                                }
                            }
                        }

                        // Live gameplay camera viewport rectangle
                        val vL = mapLeft + hud.cameraViewNormLeft * mapW
                        val vT = mapTop + hud.cameraViewNormTop * mapH
                        val vR = mapLeft + hud.cameraViewNormRight * mapW
                        val vB = mapTop + hud.cameraViewNormBottom * mapH
                        val vw = (vR - vL).coerceAtLeast(8f)
                        val vh = (vB - vT).coerceAtLeast(8f)
                        drawRect(
                            color = TacticalCyan.copy(alpha = 0.14f),
                            topLeft = Offset(vL, vT),
                            size = Size(vw, vh)
                        )
                        drawRect(
                            color = TacticalCyan.copy(alpha = 0.52f),
                            topLeft = Offset(vL, vT),
                            size = Size(vw, vh),
                            style = Stroke(width = 1.3f)
                        )
                        val bLen = minOf(vw, vh) * 0.24f
                        val bracketCol = TacticalCyan
                        drawLine(bracketCol, Offset(vL, vT + bLen), Offset(vL, vT), 2.2f)
                        drawLine(bracketCol, Offset(vL, vT), Offset(vL + bLen, vT), 2.2f)
                        drawLine(bracketCol, Offset(vR - bLen, vT), Offset(vR, vT), 2.2f)
                        drawLine(bracketCol, Offset(vR, vT), Offset(vR, vT + bLen), 2.2f)
                        drawLine(bracketCol, Offset(vL, vB - bLen), Offset(vL, vB), 2.2f)
                        drawLine(bracketCol, Offset(vL, vB), Offset(vL + bLen, vB), 2.2f)
                        drawLine(bracketCol, Offset(vR - bLen, vB), Offset(vR, vB), 2.2f)
                        drawLine(bracketCol, Offset(vR, vB), Offset(vR, vB - bLen), 2.2f)

                        // Player FOV cone & directional arrow
                        val px = mapLeft + hud.playerNormX * mapW
                        val py = mapTop + hud.playerNormY * mapH
                        if (recenterPulse.value > 0.01f && recenterCount > 0) {
                            val t = 1f - recenterPulse.value
                            drawCircle(
                                color = TacticalCyan.copy(alpha = recenterPulse.value * 0.85f),
                                radius = 14f + t * 34f,
                                center = Offset(px, py),
                                style = Stroke(width = 2.4f)
                            )
                        }
                        if (showRichEffects) {
                            val coneRadius = (minOf(vw, vh) * 0.85f).coerceIn(22f, 64f)
                            val halfFovRad = 0.44f
                            val aim = hud.playerAimAngle
                            val conePath = Path().apply {
                                moveTo(px, py)
                                lineTo(px + cos(aim - halfFovRad) * coneRadius, py + sin(aim - halfFovRad) * coneRadius)
                                lineTo(px + cos(aim) * coneRadius * 1.06f, py + sin(aim) * coneRadius * 1.06f)
                                lineTo(px + cos(aim + halfFovRad) * coneRadius, py + sin(aim + halfFovRad) * coneRadius)
                                close()
                            }
                            drawPath(
                                path = conePath,
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        TacticalCyan.copy(alpha = 0.42f),
                                        TacticalAmberBright.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    center = Offset(px, py),
                                    radius = coneRadius
                                )
                            )
                        }
                        val aimDeg = (hud.playerAimAngle * 180f / PI).toFloat()
                        rotate(degrees = aimDeg, pivot = Offset(px, py)) {
                            val arrow = Path().apply {
                                moveTo(px + 10.5f, py)
                                lineTo(px - 6.8f, py - 6.6f)
                                lineTo(px - 3.0f, py)
                                lineTo(px - 6.8f, py + 6.6f)
                                close()
                            }
                            drawPath(arrow, TacticalBg, style = Stroke(width = 3.0f))
                            drawPath(arrow, TacticalBone)
                        }
                    }
                }

                // Clean compact landmark labels positioned near each POI marker
                if (sbExp != null) {
                    val labelOffsetY = with(density) { 12.dp.roundToPx() }
                    val halfLabelW = with(density) { 54.dp.roundToPx() }
                    for (p in sbExp.pois) {
                        val sx = (mapLeft + p.nx * mapW).roundToInt()
                        val sy = (mapTop + p.ny * mapH).roundToInt()
                        // Place label above for bottom landmark, below otherwise to stay cleanly inside world bounds
                        val offsetY = if (p.ny > 0.78f) sy - labelOffsetY - with(density) { 14.dp.roundToPx() } else sy + labelOffsetY
                        val offsetX = (sx - halfLabelW).coerceIn(4, (cw.roundToInt() - halfLabelW * 2 - 4).coerceAtLeast(4))
                        val labelColor = if (p.discovered) TacticalEmerald else Color(p.accentArgb)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .offset { IntOffset(offsetX, offsetY.coerceIn(4, (ch.roundToInt() - 24).coerceAtLeast(4))) }
                                .size(width = 108.dp, height = 16.dp)
                                .testTag("full_map_poi_label_${p.id}")
                        ) {
                            Text(
                                text = p.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = labelColor.copy(alpha = 0.94f),
                                    fontSize = 8.5.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xB8080D12))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                // Fixed North indicator inside top-center of map viewport
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xBA0B1014))
                        .border(0.6.dp, TacticalAmberBright.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "N",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TacticalAmberBright,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                }

                // Compact world dimension label in bottom-right corner
                Text(
                    text = "${hud.worldWidth.roundToInt()}×${hud.worldHeight.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color(0x99CBD5E1),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            // Minimal bottom legend strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)
            ) {
                MapLegendItem(
                    color = TacticalBone,
                    isDiamond = false,
                    filled = true,
                    label = stringResource(R.string.full_map_legend_you)
                )
                MapLegendItem(
                    color = TacticalCyan,
                    isDiamond = false,
                    filled = false,
                    label = stringResource(R.string.full_map_legend_camera)
                )
                if (sbExp != null) {
                    MapLegendItem(
                        color = TacticalEmerald,
                        isDiamond = true,
                        filled = true,
                        label = stringResource(R.string.full_map_legend_found)
                    )
                    MapLegendItem(
                        color = TacticalAmberBright,
                        isDiamond = true,
                        filled = false,
                        label = stringResource(R.string.full_map_legend_undiscovered)
                    )
                }
            }
        }
    }
}

@Composable
private fun MapLegendItem(
    color: Color,
    isDiamond: Boolean,
    filled: Boolean,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(modifier = Modifier.size(9.dp)) {
            val w = size.width
            val h = size.height
            if (isDiamond) {
                val p = Path().apply {
                    moveTo(w * 0.5f, 0.5f)
                    lineTo(w - 0.5f, h * 0.5f)
                    lineTo(w * 0.5f, h - 0.5f)
                    lineTo(0.5f, h * 0.5f)
                    close()
                }
                if (filled) drawPath(p, color) else drawPath(p, color, style = Stroke(1.5f))
            } else if (filled) {
                drawCircle(color = color, radius = minOf(w, h) * 0.42f)
            } else {
                drawRect(
                    color = color,
                    topLeft = Offset(1f, 1.5f),
                    size = Size(w - 2f, h - 3f),
                    style = Stroke(1.4f)
                )
            }
        }
        Text(
            text = label,
            maxLines = 1,
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color(0xC8CBD5E1),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp
            )
        )
    }
}
