package com.example.ui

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GraphicsPreset
import com.example.game.HudSnapshot
import com.example.game.MinimapViewportMath
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Compact corner local-tracking minimap for RHD 2D.
 *
 * - Always displays only a limited world window around the player (default ~2× gameplay viewport).
 * - Smoothly follows the player centered whenever away from world borders, clamping cleanly at edges.
 * - Keeps North at the top and renders only nearby terrain, landmarks, and entities.
 * - Tapping anywhere on the minimap (or its expand icon) opens [FullWorldMapOverlay].
 */
@Composable
fun Stage1TacticalMinimap(
    hud: HudSnapshot,
    modifier: Modifier = Modifier,
    graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    onExpandMap: () -> Unit = {}
) {
    val sbExp = hud.sandboxExploration
    val offscreenEnemies = hud.minimapBlips.count { !it.isPickup && it.isOffscreen }
    val showRichEffects = graphicsPreset != GraphicsPreset.LOW
    val pulseTransition = rememberInfiniteTransition(label = "stage1_minimap_pulse")
    val radarPulse = pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "offscreen_ping_pulse"
    )
    val a11yLabel = if (sbExp != null) {
        stringResource(R.string.minimap_local_desc, sbExp.discoveredCount, sbExp.totalCount)
    } else {
        stringResource(R.string.stage1_minimap_desc, offscreenEnemies)
    }

    Box(
        modifier = modifier
            .width(if (sbExp != null) 144.dp else 128.dp)
            .height(90.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xB30B1014))
            .border(0.9.dp, Color(0x52E2E8F0), RoundedCornerShape(10.dp))
            .clickable(
                onClickLabel = stringResource(R.string.minimap_expand_desc),
                role = Role.Button,
                onClick = onExpandMap
            )
            .semantics {
                contentDescription = a11yLabel
                role = Role.Button
            }
            .testTag("stage1_tactical_minimap")
    ) {
        // Local-tracking radar canvas (zero bitmaps allocated per frame)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (sbExp != null) Color(0xFF171D23) else Color(0xFF191612))
        ) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val localWin = MinimapViewportMath.computeLocalWindow(
                playerNormX = hud.playerNormX,
                playerNormY = hud.playerNormY,
                worldWidth = hud.worldWidth,
                worldHeight = hud.worldHeight,
                viewportWorldWidth = hud.viewportWorldWidth,
                viewportWorldHeight = hud.viewportWorldHeight,
                spanMultiplier = hud.localMinimapSpanMultiplier,
                canvasAspect = w / h
            )

            // World-space scrolling coordinate grid (moves smoothly as the player walks)
            if (showRichEffects) {
                val gridStep = 450f
                val gridCol = if (sbExp != null) Color(0x1ECBD5E1) else Color(0x26D4BA92)
                var gxWorld = ((localWin.left / gridStep).toInt() * gridStep)
                while (gxWorld <= localWin.right + gridStep) {
                    val sx = localWin.worldToLocalNormX(gxWorld) * w
                    if (sx >= 0f && sx <= w) {
                        drawLine(gridCol, Offset(sx, 0f), Offset(sx, h), strokeWidth = 0.9f)
                    }
                    gxWorld += gridStep
                }
                var gyWorld = ((localWin.top / gridStep).toInt() * gridStep)
                while (gyWorld <= localWin.bottom + gridStep) {
                    val sy = localWin.worldToLocalNormY(gyWorld) * h
                    if (sy >= 0f && sy <= h) {
                        drawLine(gridCol, Offset(0f, sy), Offset(w, sy), strokeWidth = 0.9f)
                    }
                    gyWorld += gridStep
                }
            }

            clipRect(0f, 0f, w, h) {
                // Nearby Sandbox region tints & leading routes (culled to local window)
                if (sbExp != null) {
                    for (z in sbExp.zones) {
                        if (!localWin.intersectsNormRect(
                                z.nx - z.nrx,
                                z.ny - z.nry,
                                z.nx + z.nrx,
                                z.ny + z.nry
                            )
                        ) continue
                        val cx = localWin.normToLocalNormX(z.nx) * w
                        val cy = localWin.normToLocalNormY(z.ny) * h
                        val zw = localWin.normWidthToLocal(z.nrx * 2f) * w
                        val zh = localWin.normHeightToLocal(z.nry * 2f) * h
                        drawOval(
                            color = Color(z.tintArgb),
                            topLeft = Offset(cx - zw * 0.5f, cy - zh * 0.5f),
                            size = Size(zw, zh)
                        )
                    }

                    // Main connecting trails (keep hidden secret trail off the local minimap)
                    for (p in sbExp.paths) {
                        if (p.isHiddenTrail) continue
                        val segMinX = minOf(p.nx1, p.nx2)
                        val segMaxX = maxOf(p.nx1, p.nx2)
                        val segMinY = minOf(p.ny1, p.ny2)
                        val segMaxY = maxOf(p.ny1, p.ny2)
                        if (!localWin.intersectsNormRect(segMinX, segMinY, segMaxX, segMaxY)) continue
                        drawLine(
                            color = Color(0x80E2E8F0),
                            start = Offset(
                                localWin.normToLocalNormX(p.nx1) * w,
                                localWin.normToLocalNormY(p.ny1) * h
                            ),
                            end = Offset(
                                localWin.normToLocalNormX(p.nx2) * w,
                                localWin.normToLocalNormY(p.ny2) * h
                            ),
                            strokeWidth = 2.2f,
                            cap = StrokeCap.Round
                        )
                    }

                    // Subtle nearby quadrant micro-landmarks
                    for (ml in sbExp.microLandmarks) {
                        if (!localWin.containsNorm(ml.nx, ml.ny, marginLocalNorm = 0.08f)) continue
                        val mx = localWin.normToLocalNormX(ml.nx) * w
                        val my = localWin.normToLocalNormY(ml.ny) * h
                        drawCircle(
                            color = Color(ml.accentArgb).copy(alpha = 0.55f),
                            radius = 2.4f,
                            center = Offset(mx, my)
                        )
                    }
                }

                // Compound floor zones (culled to local window)
                for (fz in hud.minimapFloors) {
                    if (!localWin.intersectsNormRect(fz.nx, fz.ny, fz.nx + fz.nw, fz.ny + fz.nh)) continue
                    drawRect(
                        color = Color(0x3638BDF8),
                        topLeft = Offset(
                            localWin.normToLocalNormX(fz.nx) * w,
                            localWin.normToLocalNormY(fz.ny) * h
                        ),
                        size = Size(
                            (localWin.normWidthToLocal(fz.nw) * w).coerceAtLeast(2f),
                            (localWin.normHeightToLocal(fz.nh) * h).coerceAtLeast(2f)
                        )
                    )
                }

                // Lanes & tracks (culled to local window)
                for (lane in hud.minimapLanes) {
                    if (!localWin.intersectsNormRect(lane.nx, lane.ny, lane.nx + lane.nw, lane.ny + lane.nh)) continue
                    drawRect(
                        color = Color(0x4AD9C59A),
                        topLeft = Offset(
                            localWin.normToLocalNormX(lane.nx) * w,
                            localWin.normToLocalNormY(lane.ny) * h
                        ),
                        size = Size(
                            (localWin.normWidthToLocal(lane.nw) * w).coerceAtLeast(2f),
                            (localWin.normHeightToLocal(lane.nh) * h).coerceAtLeast(2f)
                        )
                    )
                }

                // Solid cover obstacles (culled to local window)
                for (ob in hud.minimapObstacles) {
                    if (!localWin.intersectsNormRect(ob.nx, ob.ny, ob.nx + ob.nw, ob.ny + ob.nh)) continue
                    drawRoundRect(
                        color = Color(0x7ACBD5E1),
                        topLeft = Offset(
                            localWin.normToLocalNormX(ob.nx) * w,
                            localWin.normToLocalNormY(ob.ny) * h
                        ),
                        size = Size(
                            (localWin.normWidthToLocal(ob.nw) * w).coerceAtLeast(2f),
                            (localWin.normHeightToLocal(ob.nh) * h).coerceAtLeast(2f)
                        ),
                        cornerRadius = CornerRadius(1.2f, 1.2f)
                    )
                }

                // World boundary indicator (visible whenever local window reaches an edge)
                val bL = localWin.worldToLocalNormX(0f) * w
                val bT = localWin.worldToLocalNormY(0f) * h
                val bR = localWin.worldToLocalNormX(localWin.worldWidth) * w
                val bB = localWin.worldToLocalNormY(localWin.worldHeight) * h
                val boundaryCol = Color(0xB364B5F6)
                if (bL >= -1f && bL <= w + 1f) {
                    drawLine(boundaryCol, Offset(bL + 0.8f, maxOf(0f, bT)), Offset(bL + 0.8f, minOf(h, bB)), 2.2f)
                }
                if (bR >= -1f && bR <= w + 1f) {
                    drawLine(boundaryCol, Offset(bR - 0.8f, maxOf(0f, bT)), Offset(bR - 0.8f, minOf(h, bB)), 2.2f)
                }
                if (bT >= -1f && bT <= h + 1f) {
                    drawLine(boundaryCol, Offset(maxOf(0f, bL), bT + 0.8f), Offset(minOf(w, bR), bT + 0.8f), 2.2f)
                }
                if (bB >= -1f && bB <= h + 1f) {
                    drawLine(boundaryCol, Offset(maxOf(0f, bL), bB - 0.8f), Offset(minOf(w, bR), bB - 0.8f), 2.2f)
                }

                // Legacy Stage 1 Recon sectors (only nearby inside local window)
                val exp = hud.stage1Exploration
                if (exp != null) {
                    for (s in exp.sectors) {
                        if (!localWin.containsNorm(s.nx, s.ny, marginLocalNorm = 0.08f)) continue
                        val sx = localWin.normToLocalNormX(s.nx) * w
                        val sy = localWin.normToLocalNormY(s.ny) * h
                        val r = 4.0f
                        val diamond = Path().apply {
                            moveTo(sx, sy - r)
                            lineTo(sx + r, sy)
                            lineTo(sx, sy + r)
                            lineTo(sx - r, sy)
                            close()
                        }
                        if (s.discovered) {
                            drawPath(diamond, TacticalEmerald.copy(alpha = 0.92f))
                        } else {
                            drawPath(diamond, TacticalCyan.copy(alpha = 0.88f), style = Stroke(1.4f))
                        }
                    }
                }

                // Nearby Sandbox discovery points (only drawn when inside the local window)
                if (sbExp != null) {
                    val pulse = radarPulse.value
                    for (p in sbExp.pois) {
                        if (!localWin.containsNorm(p.nx, p.ny, marginLocalNorm = 0.09f)) continue
                        val sx = localWin.normToLocalNormX(p.nx) * w
                        val sy = localWin.normToLocalNormY(p.ny) * h
                        val accent = Color(p.accentArgb)
                        val r = if (p.discovered) 4.4f else 4.8f
                        if (!p.discovered && showRichEffects) {
                            drawCircle(
                                color = accent.copy(alpha = 0.28f * pulse),
                                radius = 9.0f,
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
                            drawPath(diamond, TacticalEmerald.copy(alpha = 0.95f))
                        } else {
                            drawPath(diamond, accent.copy(alpha = 0.95f), style = Stroke(1.6f))
                        }
                    }
                }

                // Live gameplay camera viewport rectangle projected into the local window
                val vL = localWin.normToLocalNormX(hud.cameraViewNormLeft) * w
                val vT = localWin.normToLocalNormY(hud.cameraViewNormTop) * h
                val vR = localWin.normToLocalNormX(hud.cameraViewNormRight) * w
                val vB = localWin.normToLocalNormY(hud.cameraViewNormBottom) * h
                val vw = (vR - vL).coerceAtLeast(4f)
                val vh = (vB - vT).coerceAtLeast(4f)
                drawRect(
                    color = TacticalCyan.copy(alpha = 0.09f),
                    topLeft = Offset(vL, vT),
                    size = Size(vw, vh)
                )
                drawRect(
                    color = TacticalCyan.copy(alpha = 0.36f),
                    topLeft = Offset(vL, vT),
                    size = Size(vw, vh),
                    style = Stroke(width = 1.0f)
                )
                val bLen = minOf(vw, vh) * 0.16f
                val bracketCol = TacticalCyan.copy(alpha = 0.90f)
                drawLine(bracketCol, Offset(vL, vT + bLen), Offset(vL, vT), 1.6f)
                drawLine(bracketCol, Offset(vL, vT), Offset(vL + bLen, vT), 1.6f)
                drawLine(bracketCol, Offset(vR - bLen, vT), Offset(vR, vT), 1.6f)
                drawLine(bracketCol, Offset(vR, vT), Offset(vR, vT + bLen), 1.6f)
                drawLine(bracketCol, Offset(vL, vB - bLen), Offset(vL, vB), 1.6f)
                drawLine(bracketCol, Offset(vL, vB), Offset(vL + bLen, vB), 1.6f)
                drawLine(bracketCol, Offset(vR - bLen, vB), Offset(vR, vB), 1.6f)
                drawLine(bracketCol, Offset(vR, vB), Offset(vR, vB - bLen), 1.6f)

                val px = (localWin.normToLocalNormX(hud.playerNormX) * w).coerceIn(5f, w - 5f)
                val py = (localWin.normToLocalNormY(hud.playerNormY) * h).coerceIn(5f, h - 5f)

                // Player orientation FOV cone
                if (showRichEffects) {
                    val coneRadius = maxOf(w, h) * 0.24f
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
                                TacticalCyan.copy(alpha = 0.36f),
                                TacticalAmberBright.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(px, py),
                            radius = coneRadius
                        )
                    )
                }

                // Nearby pickups & hostiles inside the local window
                val pulse = radarPulse.value
                for (b in hud.minimapBlips) {
                    if (!localWin.containsNorm(b.nx, b.ny, marginLocalNorm = 0.04f)) continue
                    val bx = (localWin.normToLocalNormX(b.nx) * w).coerceIn(3f, w - 3f)
                    val by = (localWin.normToLocalNormY(b.ny) * h).coerceIn(3f, h - 3f)
                    if (b.isPickup) {
                        drawCircle(TacticalEmerald, radius = 2.4f, center = Offset(bx, by))
                        continue
                    }
                    val pingColor = when {
                        b.isBoss -> TacticalAmberBright
                        b.isHeavyTank -> Color(0xFFFBBF24)
                        b.isArtillery || b.isPriorityTarget -> Color(0xFFF97316)
                        else -> TacticalCrimson
                    }
                    if (b.isOffscreen && showRichEffects) {
                        drawCircle(
                            color = pingColor.copy(alpha = 0.28f * pulse),
                            radius = if (b.isHeavyTank || b.isBoss) 7.6f else 6.0f,
                            center = Offset(bx, by)
                        )
                    }
                    drawCircle(
                        color = pingColor.copy(alpha = 0.94f),
                        radius = if (b.isHeavyTank || b.isBoss) 3.4f else 2.5f,
                        center = Offset(bx, by)
                    )
                }

                // Body-heading ring & high-contrast Player directional arrow
                val bodyDeg = (hud.playerBodyAngle * 180f / PI).toFloat()
                rotate(degrees = bodyDeg, pivot = Offset(px, py)) {
                    drawCircle(
                        color = TacticalAmber.copy(alpha = 0.50f),
                        radius = 5.0f,
                        center = Offset(px, py),
                        style = Stroke(width = 1.0f)
                    )
                }
                val aimDeg = (hud.playerAimAngle * 180f / PI).toFloat()
                rotate(degrees = aimDeg, pivot = Offset(px, py)) {
                    val arrow = Path().apply {
                        moveTo(px + 7.2f, py)
                        lineTo(px - 4.6f, py - 4.6f)
                        lineTo(px - 2.1f, py)
                        lineTo(px - 4.6f, py + 4.6f)
                        close()
                    }
                    drawPath(arrow, TacticalBg, style = Stroke(width = 2.4f))
                    drawPath(arrow, TacticalBone)
                }
            }
        }

        // Fixed North reference mark (top-left)
        Text(
            text = "N",
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalAmberBright.copy(alpha = 0.78f),
                fontSize = 7.5.sp,
                lineHeight = 8.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )

        // Compact overlaid badge: discovery count in Sandbox Lab, off-screen enemy count in combat
        val badgeColor = if (sbExp != null) {
            if (sbExp.discoveredCount >= sbExp.totalCount) TacticalEmerald else TacticalCyan
        } else if (offscreenEnemies > 0) {
            TacticalCrimson
        } else {
            TacticalEmerald
        }
        val badgeText = if (sbExp != null) {
            "${sbExp.discoveredCount}/${sbExp.totalCount}"
        } else if (offscreenEnemies > 0) {
            "OFF $offscreenEnemies"
        } else {
            "CLR"
        }
        val badgeTextColor = if (sbExp != null) {
            badgeColor
        } else if (offscreenEnemies > 0) {
            Color(0xFFFF9A9A)
        } else {
            TacticalEmerald
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color(0xCC0D1216))
                .border(0.7.dp, badgeColor.copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp)
                .semantics(mergeDescendants = true) {}
                .testTag(if (sbExp != null) "sandbox_minimap_discovery_badge" else "stage1_minimap_offscreen_count")
        ) {
            Box(
                modifier = Modifier
                    .size(4.5.dp)
                    .clip(RoundedCornerShape(2.5.dp))
                    .background(badgeColor)
            )
            Text(
                text = badgeText,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = badgeTextColor,
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp
                )
            )
        }

        // Subtle expand icon in bottom-right corner indicating the minimap opens the full world map
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .size(18.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color(0xC20B1014))
                .border(0.6.dp, Color(0x66E2E8F0), RoundedCornerShape(5.dp))
                .testTag("minimap_expand_icon")
        ) {
            Icon(
                imageVector = Icons.Filled.OpenInFull,
                contentDescription = null,
                tint = Color(0xFFE2E8F0),
                modifier = Modifier.size(11.dp)
            )
        }
    }
}
