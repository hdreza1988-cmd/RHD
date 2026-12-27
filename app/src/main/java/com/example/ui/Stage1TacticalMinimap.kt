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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.HudSnapshot
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBone
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Compact corner tactical minimap exclusively for Chapter 1 — Stage 1.
 * Matches the 7:5 desert battlefield aspect ratio, renders the live camera viewport
 * frame, highlights off-screen enemy positions above fog-of-war, and clearly shows
 * the player's live position and directional orientation cone.
 */
@Composable
fun Stage1TacticalMinimap(
    hud: HudSnapshot,
    modifier: Modifier = Modifier
) {
    val sbExp = hud.sandboxExploration
    val offscreenEnemies = hud.minimapBlips.count { !it.isPickup && it.isOffscreen }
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
        "World map showing ${sbExp.discoveredCount} of ${sbExp.totalCount} discovered locations"
    } else {
        stringResource(R.string.stage1_minimap_desc, offscreenEnemies)
    }

    Box(
        modifier = modifier
            .width(if (sbExp != null) 140.dp else 126.dp)
            .height(90.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xAD0D1216))
            .border(0.9.dp, Color(0x5CE2E8F0), RoundedCornerShape(10.dp))
            .semantics { contentDescription = a11yLabel }
            .testTag("stage1_tactical_minimap")
    ) {
        // Aspect-matched Battlefield / Exploration World Radar Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (sbExp != null) Color(0xFF1E242B) else Color(0xFF191612))
        ) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

                // Subtle radar grid
                val gridCol = if (sbExp != null) Color(0x20CBD5E1) else Color(0x28D4BA92)
                for (i in 1..3) {
                    val gx = w * (i / 4f)
                    drawLine(gridCol, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                }
                for (j in 1..2) {
                    val gy = h * (j / 3f)
                    drawLine(gridCol, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                }

                // Expanded Sandbox Lab region tints & leading routes
                if (sbExp != null) {
                    for (z in sbExp.zones) {
                        val zw = z.nrx * 2f * w
                        val zh = z.nry * 2f * h
                        drawOval(
                            color = Color(z.tintArgb),
                            topLeft = Offset(z.nx * w - zw * 0.5f, z.ny * h - zh * 0.5f),
                            size = Size(zw, zh)
                        )
                    }
                    for (p in sbExp.paths) {
                        drawLine(
                            color = Color(0x70E2E8F0),
                            start = Offset(p.nx1 * w, p.ny1 * h),
                            end = Offset(p.nx2 * w, p.ny2 * h),
                            strokeWidth = 1.6f,
                            cap = StrokeCap.Round
                        )
                    }
                    // Clear inner world boundary line
                    drawRect(
                        color = Color(0x9064B5F6),
                        topLeft = Offset(0.5f, 0.5f),
                        size = Size((w - 1f).coerceAtLeast(1f), (h - 1f).coerceAtLeast(1f)),
                        style = Stroke(width = 1.2f)
                    )
                }

                // Compound floor zones
                for (fz in hud.minimapFloors) {
                    drawRect(
                        color = Color(0x3638BDF8),
                        topLeft = Offset(fz.nx * w, fz.ny * h),
                        size = Size((fz.nw * w).coerceAtLeast(2f), (fz.nh * h).coerceAtLeast(2f))
                    )
                }

                // Desert tracks & lanes
                for (lane in hud.minimapLanes) {
                    drawRect(
                        color = Color(0x4AD9C59A),
                        topLeft = Offset(lane.nx * w, lane.ny * h),
                        size = Size((lane.nw * w).coerceAtLeast(2f), (lane.nh * h).coerceAtLeast(2f))
                    )
                }

                // Solid cover obstacles
                for (ob in hud.minimapObstacles) {
                    drawRoundRect(
                        color = Color(0x7ACBD5E1),
                        topLeft = Offset(ob.nx * w, ob.ny * h),
                        size = Size((ob.nw * w).coerceAtLeast(1.8f), (ob.nh * h).coerceAtLeast(1.8f)),
                        cornerRadius = CornerRadius(1.2f, 1.2f)
                    )
                }

                // Stage 1 Fog-of-war cells (subtle so terrain & off-screen enemy pings remain legible)
                val exp = hud.stage1Exploration
                if (exp != null && exp.fogCols > 0 && exp.fogRows > 0 && exp.fogRevealed.size >= exp.fogCols * exp.fogRows) {
                    val cellW = w / exp.fogCols
                    val cellH = h / exp.fogRows
                    for (r in 0 until exp.fogRows) {
                        for (c in 0 until exp.fogCols) {
                            if (!exp.fogRevealed[r * exp.fogCols + c]) {
                                drawRect(
                                    color = Color(0x6C070B10),
                                    topLeft = Offset(c * cellW, r * cellH),
                                    size = Size(cellW + 0.5f, cellH + 0.5f)
                                )
                            }
                        }
                    }
                }

                // Recon Sector diamonds (legacy combat stage)
                if (exp != null) {
                    for (s in exp.sectors) {
                        val sx = (s.nx * w).coerceIn(5f, w - 5f)
                        val sy = (s.ny * h).coerceIn(5f, h - 5f)
                        val r = 3.2f
                        val diamond = Path().apply {
                            moveTo(sx, sy - r)
                            lineTo(sx + r, sy)
                            lineTo(sx, sy + r)
                            lineTo(sx - r, sy)
                            close()
                        }
                        if (s.discovered) {
                            drawPath(diamond, TacticalEmerald.copy(alpha = 0.9f))
                        } else {
                            drawPath(diamond, TacticalCyan.copy(alpha = 0.85f), style = Stroke(1.3f))
                        }
                    }
                }

                // Expanded Sandbox Lab POI diamonds (pulsing hint while undiscovered; emerald when found)
                if (sbExp != null) {
                    val pulse = radarPulse.value
                    for (p in sbExp.pois) {
                        val sx = (p.nx * w).coerceIn(5f, w - 5f)
                        val sy = (p.ny * h).coerceIn(5f, h - 5f)
                        val accent = Color(p.accentArgb)
                        val r = if (p.discovered) 3.4f else 3.8f
                        if (!p.discovered) {
                            drawCircle(
                                color = accent.copy(alpha = 0.25f * pulse),
                                radius = 7.2f,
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
                            drawPath(diamond, accent.copy(alpha = 0.92f), style = Stroke(1.4f))
                        }
                    }
                }

                // Live Camera Viewport Box (clearly separates on-screen vs off-screen world area)
                val vL = (hud.cameraViewNormLeft * w).coerceIn(0f, w)
                val vT = (hud.cameraViewNormTop * h).coerceIn(0f, h)
                val vR = (hud.cameraViewNormRight * w).coerceIn(vL + 4f, w)
                val vB = (hud.cameraViewNormBottom * h).coerceIn(vT + 4f, h)
                val vw = vR - vL
                val vh = vB - vT
                drawRect(
                    color = TacticalCyan.copy(alpha = 0.11f),
                    topLeft = Offset(vL, vT),
                    size = Size(vw, vh)
                )
                drawRect(
                    color = TacticalCyan.copy(alpha = 0.42f),
                    topLeft = Offset(vL, vT),
                    size = Size(vw, vh),
                    style = Stroke(width = 1.0f)
                )
                // Crisp L-brackets at camera viewport corners
                val bLen = minOf(vw, vh) * 0.24f
                val bracketCol = TacticalCyan.copy(alpha = 0.92f)
                drawLine(bracketCol, Offset(vL, vT + bLen), Offset(vL, vT), 1.8f)
                drawLine(bracketCol, Offset(vL, vT), Offset(vL + bLen, vT), 1.8f)
                drawLine(bracketCol, Offset(vR - bLen, vT), Offset(vR, vT), 1.8f)
                drawLine(bracketCol, Offset(vR, vT), Offset(vR, vT + bLen), 1.8f)
                drawLine(bracketCol, Offset(vL, vB - bLen), Offset(vL, vB), 1.8f)
                drawLine(bracketCol, Offset(vL, vB), Offset(vL + bLen, vB), 1.8f)
                drawLine(bracketCol, Offset(vR - bLen, vB), Offset(vR, vB), 1.8f)
                drawLine(bracketCol, Offset(vR, vB), Offset(vR, vB - bLen), 1.8f)

                val px = (hud.playerNormX * w).coerceIn(5f, w - 5f)
                val py = (hud.playerNormY * h).coerceIn(5f, h - 5f)

                // Player Orientation FOV Cone (clipped strictly inside map canvas)
                clipRect(0f, 0f, w, h) {
                    val coneRadius = maxOf(w, h) * 0.28f
                    val halfFovRad = 0.46f // ~52 deg total cone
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
                    // Crisp sightline forward tick
                    drawLine(
                        color = TacticalCyan.copy(alpha = 0.72f),
                        start = Offset(px, py),
                        end = Offset(px + cos(aim) * (coneRadius * 0.55f), py + sin(aim) * (coneRadius * 0.55f)),
                        strokeWidth = 1.2f,
                        cap = StrokeCap.Round
                    )
                }

                // Pickups & In-viewport / Off-screen Enemy Positions (drawn ABOVE fog & viewport box)
                val pulse = radarPulse.value
                for (b in hud.minimapBlips) {
                    val bx = (b.nx * w).coerceIn(4f, w - 4f)
                    val by = (b.ny * h).coerceIn(4f, h - 4f)
                    if (b.isPickup) {
                        drawCircle(TacticalEmerald, radius = 2.2f, center = Offset(bx, by))
                        continue
                    }

                    val pingColor = when {
                        b.isBoss -> TacticalAmberBright
                        b.isHeavyTank -> Color(0xFFFBBF24)
                        b.isArtillery || b.isPriorityTarget -> Color(0xFFF97316)
                        else -> TacticalCrimson
                    }

                    if (b.isOffscreen) {
                        // Outer radar ping halo so off-screen enemies read immediately
                        drawCircle(
                            color = pingColor.copy(alpha = 0.28f * pulse),
                            radius = if (b.isHeavyTank || b.isBoss) 8.2f else 6.6f,
                            center = Offset(bx, by)
                        )
                        drawCircle(
                            color = pingColor.copy(alpha = 0.85f * pulse),
                            radius = if (b.isHeavyTank || b.isBoss) 5.5f else 4.3f,
                            center = Offset(bx, by),
                            style = Stroke(width = 1.1f)
                        )

                        // Distinct shape per unit category for rapid tactical recognition
                        if (b.isHeavyTank || b.isBoss) {
                            val d = 3.8f
                            val diamond = Path().apply {
                                moveTo(bx, by - d)
                                lineTo(bx + d, by)
                                lineTo(bx, by + d)
                                lineTo(bx - d, by)
                                close()
                            }
                            drawPath(diamond, pingColor)
                        } else {
                            drawCircle(Color(0xFFFF6B6B), radius = 2.9f, center = Offset(bx, by))
                            drawCircle(Color.White.copy(alpha = 0.85f), radius = 1.1f, center = Offset(bx, by))
                        }

                        // Subtle directional bearing tick on the camera viewport perimeter pointing toward off-screen hostiles
                        val dx = bx - (vL + vw * 0.5f)
                        val dy = by - (vT + vh * 0.5f)
                        val dist = hypot(dx, dy)
                        if (dist > 2f) {
                            val ux = dx / dist
                            val uy = dy / dist
                            val ex = if (abs(ux) > 0.001f) (vw * 0.5f) / abs(ux) else Float.MAX_VALUE
                            val ey = if (abs(uy) > 0.001f) (vh * 0.5f) / abs(uy) else Float.MAX_VALUE
                            val edgeT = minOf(ex, ey)
                            val ix = (vL + vw * 0.5f + ux * edgeT).coerceIn(vL, vR)
                            val iy = (vT + vh * 0.5f + uy * edgeT).coerceIn(vT, vB)
                            val ang = atan2(dy, dx)
                            rotate(degrees = (ang * 180f / PI).toFloat(), pivot = Offset(ix, iy)) {
                                drawLine(
                                    color = pingColor.copy(alpha = 0.82f),
                                    start = Offset(ix - 2f, iy - 2f),
                                    end = Offset(ix + 1.8f, iy),
                                    strokeWidth = 1.3f,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = pingColor.copy(alpha = 0.82f),
                                    start = Offset(ix - 2f, iy + 2f),
                                    end = Offset(ix + 1.8f, iy),
                                    strokeWidth = 1.3f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    } else {
                        // In-viewport enemy blip: compact dot inside the camera bracket
                        drawCircle(
                            color = pingColor.copy(alpha = 0.92f),
                            radius = if (b.isHeavyTank || b.isBoss) 3.4f else 2.4f,
                            center = Offset(bx, by)
                        )
                    }
                }

                // Subtle body-direction tick when moving perpendicular to aim
                val bodyDeg = (hud.playerBodyAngle * 180f / PI).toFloat()
                rotate(degrees = bodyDeg, pivot = Offset(px, py)) {
                    drawCircle(
                        color = TacticalAmber.copy(alpha = 0.50f),
                        radius = 4.6f,
                        center = Offset(px, py),
                        style = Stroke(width = 1.0f)
                    )
                }

                // High-contrast Player Orientation Arrow/Chevron
                val aimDeg = (hud.playerAimAngle * 180f / PI).toFloat()
                rotate(degrees = aimDeg, pivot = Offset(px, py)) {
                    val arrow = Path().apply {
                        moveTo(px + 6.8f, py)
                        lineTo(px - 4.4f, py - 4.4f)
                        lineTo(px - 2.0f, py)
                        lineTo(px - 4.4f, py + 4.4f)
                        close()
                    }
                    drawPath(arrow, TacticalBg, style = Stroke(width = 2.4f))
                    drawPath(arrow, TacticalBone)
                }
        }

        // Subtle North reference mark without a header bar
        Text(
            text = "N",
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TacticalAmberBright.copy(alpha = 0.72f),
                fontSize = 7.sp,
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
                .background(Color(0xC20D1216))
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
    }
}
