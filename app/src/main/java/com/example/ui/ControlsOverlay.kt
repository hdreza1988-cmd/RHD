package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.HudSnapshot
import com.example.game.MovementControlMode
import com.example.game.ShootingControlMode
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.hypot

@Composable
fun ControlsOverlay(
    hud: HudSnapshot,
    movementMode: MovementControlMode,
    shootingMode: ShootingControlMode,
    onMoveChange: (Float, Float) -> Unit,
    onFiringChange: (Boolean) -> Unit,
    onDash: () -> Unit,
    onGrenade: () -> Unit,
    onSwitchWeapon: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Ensure firing resets if switched away from MANUAL mid-hold
    DisposableEffect(shootingMode) {
        onDispose { onFiringChange(false) }
    }

    val isMinimalStage1 = com.example.game.StageVisualDefaults
        .resolve(hud.chapterNumber, hud.stageNumber)
        .useMinimalControls

    Box(modifier = modifier.fillMaxSize()) {
        // Full-screen touch layers for FLOATING_JOYSTICK and NO_JOYSTICK (behind buttons)
        when (movementMode) {
            MovementControlMode.FLOATING_JOYSTICK -> {
                FloatingJoystickSurface(
                    accentColor = TacticalBone,
                    knobColor = TacticalBone.copy(alpha = 0.88f),
                    radius = if (isMinimalStage1) 60.dp else 66.dp,
                    minimalStyle = isMinimalStage1,
                    onVectorChanged = onMoveChange,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("floating_move_surface")
                )
            }
            MovementControlMode.NO_JOYSTICK -> {
                DragMoveSurface(
                    onVectorChanged = onMoveChange,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("drag_move_surface")
                )
            }
            MovementControlMode.FIXED_JOYSTICK -> Unit
        }

        // Foreground HUD controls inside display cutout safe zone
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(
                    horizontal = if (isMinimalStage1) 18.dp else 24.dp,
                    vertical = if (isMinimalStage1) 12.dp else 18.dp
                )
        ) {
            // Fixed stationary bottom-left joystick
            if (movementMode == MovementControlMode.FIXED_JOYSTICK) {
                FixedVirtualJoystick(
                    label = "MOVE",
                    accentColor = TacticalBone,
                    knobColor = TacticalBone.copy(alpha = 0.85f),
                    size = if (isMinimalStage1) 122.dp else 136.dp,
                    minimalStyle = isMinimalStage1,
                    onVectorChanged = { x, y, _ -> onMoveChange(x, y) },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 4.dp, bottom = 2.dp)
                        .testTag("move_joystick")
                )
            }

            // Right thumb: Ergonomic tactical action cluster (+ hold-to-fire button in MANUAL mode)
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(if (isMinimalStage1) 10.dp else 12.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp, bottom = 2.dp)
            ) {
                if (shootingMode == ShootingControlMode.MANUAL) {
                    FireActionButton(
                        hasTargetLock = hud.hasTargetLock,
                        reloading = hud.isReloading,
                        reloadProgress = hud.reloadProgress,
                        reloadRemainingSeconds = hud.reloadRemainingSeconds,
                        minimalStyle = isMinimalStage1,
                        onFiringChange = onFiringChange
                    )
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(if (isMinimalStage1) 10.dp else 14.dp)
                ) {
                    WeaponSwitchButton(
                        weaponName = hud.weapon.shortName,
                        ammo = hud.ammo,
                        maxAmmo = hud.maxAmmo,
                        isReloading = hud.isReloading,
                        reloadProgress = hud.reloadProgress,
                        reloadRemainingSeconds = hud.reloadRemainingSeconds,
                        minimalStyle = isMinimalStage1,
                        onClick = onSwitchWeapon
                    )

                    DashActionButton(
                        readyRatio = hud.dashReadyRatio,
                        minimalStyle = isMinimalStage1,
                        onClick = onDash
                    )

                    GrenadeActionButton(
                        count = hud.grenades,
                        minimalStyle = isMinimalStage1,
                        onClick = onGrenade
                    )
                }
            }
        }
    }
}

@Composable
private fun FixedVirtualJoystick(
    label: String,
    accentColor: Color,
    knobColor: Color,
    size: Dp,
    minimalStyle: Boolean = false,
    onVectorChanged: (Float, Float, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { (size / 2).toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = label }
            .pointerInput(radiusPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    val center = Offset(radiusPx, radiusPx)
                    active = true

                    fun update(pos: Offset) {
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        val maxDist = radiusPx * 0.72f
                        if (maxDist <= 0f) return
                        val clamped = if (dist > maxDist && dist > 0f) {
                            Offset(delta.x / dist * maxDist, delta.y / dist * maxDist)
                        } else {
                            delta
                        }
                        knobOffset = clamped
                        onVectorChanged(
                            (clamped.x / maxDist).coerceIn(-1f, 1f),
                            (clamped.y / maxDist).coerceIn(-1f, 1f),
                            true
                        )
                    }

                    update(down.position)
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) break
                        change.consume()
                        update(change.position)
                    }
                    active = false
                    knobOffset = Offset.Zero
                    onVectorChanged(0f, 0f, false)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawJoystickGraphic(
                center = Offset(this.size.width / 2f, this.size.height / 2f),
                radius = this.size.width / 2f - 4f,
                knobOffset = knobOffset,
                accentColor = accentColor,
                knobColor = knobColor,
                active = active,
                minimalStyle = minimalStyle
            )
        }
    }
}

@Composable
private fun FloatingJoystickSurface(
    accentColor: Color,
    knobColor: Color,
    radius: Dp,
    minimalStyle: Boolean = false,
    onVectorChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { radius.toPx() }
    var anchor by remember { mutableStateOf<Offset?>(null) }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .pointerInput(radiusPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    val base = down.position
                    anchor = base
                    knobOffset = Offset.Zero
                    onVectorChanged(0f, 0f)

                    val pointerId = down.id
                    val maxDist = radiusPx * 0.72f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) break
                        change.consume()
                        val delta = change.position - base
                        val dist = hypot(delta.x, delta.y)
                        if (maxDist <= 0f) continue
                        val clamped = if (dist > maxDist && dist > 0f) {
                            Offset(delta.x / dist * maxDist, delta.y / dist * maxDist)
                        } else {
                            delta
                        }
                        knobOffset = clamped
                        onVectorChanged(
                            (clamped.x / maxDist).coerceIn(-1f, 1f),
                            (clamped.y / maxDist).coerceIn(-1f, 1f)
                        )
                    }
                    anchor = null
                    knobOffset = Offset.Zero
                    onVectorChanged(0f, 0f)
                }
            }
    ) {
        val currentAnchor = anchor
        if (currentAnchor != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawJoystickGraphic(
                    center = currentAnchor,
                    radius = radiusPx - 4f,
                    knobOffset = knobOffset,
                    accentColor = accentColor,
                    knobColor = knobColor,
                    active = true,
                    minimalStyle = minimalStyle
                )
            }
        }
    }
}

@Composable
private fun DragMoveSurface(
    onVectorChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val maxPullPx = with(density) { 54.dp.toPx() }
    val followAnchorPx = with(density) { 86.dp.toPx() }

    Box(
        modifier = modifier
            .pointerInput(maxPullPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    var anchor = down.position
                    onVectorChanged(0f, 0f)

                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) break
                        change.consume()
                        val delta = change.position - anchor
                        val dist = hypot(delta.x, delta.y)
                        // Shift anchor smoothly behind thumb so quick reversals feel effortless
                        if (dist > followAnchorPx && dist > 0f) {
                            val pullBack = dist - followAnchorPx
                            anchor = Offset(
                                anchor.x + delta.x / dist * pullBack,
                                anchor.y + delta.y / dist * pullBack
                            )
                        }
                        val effDelta = change.position - anchor
                        val effDist = hypot(effDelta.x, effDelta.y)
                        if (effDist > 6f && maxPullPx > 0f) {
                            val scale = (effDist / maxPullPx).coerceIn(0f, 1f)
                            onVectorChanged(
                                (effDelta.x / effDist) * scale,
                                (effDelta.y / effDist) * scale
                            )
                        } else {
                            onVectorChanged(0f, 0f)
                        }
                    }
                    onVectorChanged(0f, 0f)
                }
            }
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawJoystickGraphic(
    center: Offset,
    radius: Float,
    knobOffset: Offset,
    accentColor: Color,
    knobColor: Color,
    active: Boolean,
    minimalStyle: Boolean = false
) {
    if (radius <= 1f) return
    drawCircle(
        color = if (minimalStyle) {
            Color(0xFF0D1216).copy(alpha = if (active) 0.56f else 0.34f)
        } else {
            TacticalBg.copy(alpha = if (active) 0.56f else 0.34f)
        },
        radius = radius,
        center = center
    )
    drawCircle(
        color = accentColor.copy(
            alpha = if (minimalStyle) {
                if (active) 0.68f else 0.28f
            } else {
                if (active) 0.78f else 0.36f
            }
        ),
        radius = radius,
        center = center,
        style = Stroke(width = if (minimalStyle) (if (active) 2.5f else 1.4f) else (if (active) 3.5f else 2f))
    )
    if (!minimalStyle) {
        val tick = 10f
        drawLine(accentColor.copy(alpha = 0.28f), Offset(center.x, center.y - radius + 6f), Offset(center.x, center.y - radius + 6f + tick), 2f)
        drawLine(accentColor.copy(alpha = 0.28f), Offset(center.x, center.y + radius - 6f), Offset(center.x, center.y + radius - 6f - tick), 2f)
        drawLine(accentColor.copy(alpha = 0.28f), Offset(center.x - radius + 6f, center.y), Offset(center.x - radius + 6f + tick, center.y), 2f)
        drawLine(accentColor.copy(alpha = 0.28f), Offset(center.x + radius - 6f, center.y), Offset(center.x + radius - 6f - tick, center.y), 2f)
    }

    val kCenter = center + knobOffset
    drawCircle(
        color = knobColor.copy(alpha = if (active) 0.88f else if (minimalStyle) 0.44f else 0.48f),
        radius = radius * 0.33f,
        center = kCenter
    )
    drawCircle(
        color = TacticalBg.copy(alpha = 0.30f),
        radius = radius * 0.12f,
        center = kCenter
    )
}

@Composable
private fun FireActionButton(
    hasTargetLock: Boolean,
    reloading: Boolean,
    reloadProgress: Float,
    reloadRemainingSeconds: Float,
    minimalStyle: Boolean = false,
    onFiringChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val desc = stringResource(R.string.action_fire)
    val ringColor = when {
        pressed -> TacticalAmberBright
        reloading -> TacticalAmber
        hasTargetLock -> TacticalCrimson
        else -> if (minimalStyle) TacticalBone.copy(alpha = 0.82f) else TacticalAmber
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(if (minimalStyle) 76.dp else 82.dp)
            .clip(CircleShape)
            .background(
                if (pressed) TacticalCrimson.copy(alpha = 0.80f)
                else if (minimalStyle) Color(0x940D1216)
                else TacticalBg.copy(alpha = 0.78f)
            )
            .border(
                width = if (minimalStyle) (if (pressed) 2.dp else 1.1.dp) else (if (pressed) 3.dp else 2.5.dp),
                color = ringColor,
                shape = CircleShape
            )
            .semantics { contentDescription = desc }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    pressed = true
                    onFiringChange(true)
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) break
                        change.consume()
                    }
                    pressed = false
                    onFiringChange(false)
                }
            }
            .testTag("manual_fire_button")
    ) {
        if (reloading) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                if (size.width > 1f && size.height > 1f) {
                    drawArc(
                        color = TacticalAmberBright,
                        startAngle = -90f,
                        sweepAngle = 360f * reloadProgress.coerceIn(0f, 1f),
                        useCenter = false,
                        style = Stroke(width = if (minimalStyle) 3.5f else 5f, cap = StrokeCap.Round)
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.GpsFixed,
                contentDescription = null,
                tint = if (pressed) TacticalBone else if (reloading) TacticalMuted else ringColor,
                modifier = Modifier.size(if (minimalStyle) 32.dp else 30.dp)
            )
            if (!minimalStyle || reloading) {
                Text(
                    text = if (reloading) "${"%.1f".format(reloadRemainingSeconds)}s" else "FIRE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (pressed) TacticalBone else if (reloading) TacticalAmberBright else ringColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (minimalStyle) 9.sp else 10.sp,
                        letterSpacing = if (minimalStyle) 0.4.sp else 1.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun DashActionButton(
    readyRatio: Float,
    minimalStyle: Boolean = false,
    onClick: () -> Unit
) {
    val isReady = readyRatio >= 0.99f
    val desc = stringResource(R.string.action_dash)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(if (minimalStyle) 52.dp else 58.dp)
            .clip(CircleShape)
            .background(if (minimalStyle) Color(0x880D1216) else TacticalBg.copy(alpha = 0.68f))
            .clickable(onClick = onClick)
            .testTag("dash_button")
            .semantics { contentDescription = desc }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = if (minimalStyle) Color(0x45E2E8F0) else TacticalBorder.copy(alpha = 0.6f),
                radius = size.minDimension / 2f - 2.5f,
                style = Stroke(width = if (minimalStyle) 2.2f else 4f)
            )
            drawArc(
                color = if (isReady) TacticalCyan else TacticalCyan.copy(alpha = 0.55f),
                startAngle = -90f,
                sweepAngle = 360f * readyRatio,
                useCenter = false,
                style = Stroke(width = if (minimalStyle) 3f else 5f, cap = StrokeCap.Round)
            )
        }
        Icon(
            imageVector = Icons.Filled.Bolt,
            contentDescription = null,
            tint = if (isReady) TacticalCyan else TacticalMuted,
            modifier = Modifier.size(if (minimalStyle) 23.dp else 26.dp)
        )
    }
}

@Composable
private fun GrenadeActionButton(
    count: Int,
    minimalStyle: Boolean = false,
    onClick: () -> Unit
) {
    val available = count > 0
    val desc = stringResource(R.string.action_grenade)
    Box(modifier = Modifier.size(if (minimalStyle) 54.dp else 62.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(if (minimalStyle) Color(0x880D1216) else TacticalBg.copy(alpha = 0.72f))
                .border(
                    width = if (minimalStyle) 1.dp else 2.dp,
                    color = if (available) {
                        if (minimalStyle) TacticalAmber.copy(alpha = 0.72f) else TacticalAmber
                    } else {
                        if (minimalStyle) Color(0x45E2E8F0) else TacticalBorder
                    },
                    shape = CircleShape
                )
                .clickable(enabled = available, onClick = onClick)
                .testTag("grenade_button")
                .semantics { contentDescription = desc }
        ) {
            Icon(
                imageVector = Icons.Filled.LocalFireDepartment,
                contentDescription = null,
                tint = if (available) TacticalAmber else TacticalMuted,
                modifier = Modifier.size(if (minimalStyle) 24.dp else 27.dp)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(if (minimalStyle) 19.dp else 22.dp)
                .clip(CircleShape)
                .background(if (available) TacticalAmber else TacticalSurfaceElevated)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (available) TacticalBg else TacticalMuted,
                    fontSize = if (minimalStyle) 10.sp else 11.sp
                )
            )
        }
    }
}

@Composable
private fun WeaponSwitchButton(
    weaponName: String,
    ammo: Int,
    maxAmmo: Int,
    isReloading: Boolean,
    reloadProgress: Float,
    reloadRemainingSeconds: Float,
    minimalStyle: Boolean = false,
    onClick: () -> Unit
) {
    val desc = stringResource(R.string.action_reload)
    val needsReload = ammo < maxAmmo && !isReloading
    val lowAmmo = ammo <= (maxAmmo / 5).coerceAtLeast(1)
    val fillRatio = if (isReloading) {
        reloadProgress.coerceIn(0f, 1f)
    } else {
        (ammo.toFloat() / maxAmmo.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    }
    val barColor = when {
        isReloading -> TacticalAmberBright
        lowAmmo -> TacticalCrimson
        else -> TacticalEmerald
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .heightIn(min = if (minimalStyle) 48.dp else 56.dp)
            .widthIn(min = if (minimalStyle) 84.dp else 96.dp)
            .clip(RoundedCornerShape(if (minimalStyle) 10.dp else 12.dp))
            .background(if (minimalStyle) Color(0x8A0D1216) else TacticalBg.copy(alpha = 0.76f))
            .border(
                width = if (minimalStyle) 0.9.dp else 1.5.dp,
                color = if (isReloading) TacticalAmber else if (minimalStyle) Color(0x52E2E8F0) else TacticalBorder,
                shape = RoundedCornerShape(if (minimalStyle) 10.dp else 12.dp)
            )
            .clickable(enabled = needsReload, onClick = onClick)
            .padding(horizontal = if (minimalStyle) 9.dp else 12.dp, vertical = if (minimalStyle) 4.dp else 6.dp)
            .testTag("weapon_reload_button")
            .semantics { contentDescription = desc }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = weaponName,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = TacticalAmberBright,
                    fontSize = if (minimalStyle) 11.5.sp else 13.sp
                )
            )
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = if (needsReload) TacticalAmberBright else TacticalMuted,
                modifier = Modifier.size(if (minimalStyle) 13.dp else 15.dp)
            )
        }
        val rPct = (reloadProgress.coerceIn(0f, 1f) * 100f).toInt().coerceIn(0, 100)
        Text(
            text = if (isReloading) "RLD ${"%.1f".format(reloadRemainingSeconds)}s • $rPct%" else "$ammo/$maxAmmo",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold,
                color = if (isReloading) TacticalAmberBright else if (lowAmmo) TacticalCrimson else TacticalBone,
                fontSize = if (isReloading) 10.sp else if (minimalStyle) 11.sp else 12.sp
            )
        )
        Spacer(modifier = Modifier.height(if (minimalStyle) 2.dp else 3.dp))
        Box(
            modifier = Modifier
                .width(if (minimalStyle) 64.dp else 74.dp)
                .height(if (isReloading) 4.5.dp else 3.dp)
                .clip(RoundedCornerShape(2.5.dp))
                .background(if (minimalStyle) Color(0xFF192026) else TacticalSurface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fillRatio)
                    .background(barColor)
            )
        }
    }
}

@Composable
fun TacticalMinimap(
    hud: HudSnapshot,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(84.dp)
            .clip(CircleShape)
            .background(TacticalBg.copy(alpha = 0.72f))
            .border(1.5.dp, TacticalBorder, CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = size.width
            val h = size.height
            for (fz in hud.minimapFloors) {
                drawRect(
                    color = Color(0x3638BDF8),
                    topLeft = Offset(fz.nx * w, fz.ny * h),
                    size = Size((fz.nw * w).coerceAtLeast(2f), (fz.nh * h).coerceAtLeast(2f))
                )
            }
            if (hud.minimapLanes.isNotEmpty()) {
                for (lane in hud.minimapLanes) {
                    drawRect(
                        color = TacticalBorder.copy(alpha = 0.62f),
                        topLeft = Offset(lane.nx * w, lane.ny * h),
                        size = Size((lane.nw * w).coerceAtLeast(2f), (lane.nh * h).coerceAtLeast(2f))
                    )
                }
            } else {
                drawLine(
                    color = TacticalBorder.copy(alpha = 0.45f),
                    start = Offset(0f, h * 0.5f),
                    end = Offset(w, h * 0.5f),
                    strokeWidth = 2f
                )
                drawLine(
                    color = TacticalBorder.copy(alpha = 0.45f),
                    start = Offset(w * 0.5f, 0f),
                    end = Offset(w * 0.5f, h),
                    strokeWidth = 2f
                )
            }
            for (ob in hud.minimapObstacles) {
                drawRect(
                    color = Color(0x66CBD5E1),
                    topLeft = Offset(ob.nx * w, ob.ny * h),
                    size = Size((ob.nw * w).coerceAtLeast(1.5f), (ob.nh * h).coerceAtLeast(1.5f))
                )
            }
            val exp = hud.stage1Exploration
            if (exp != null && exp.fogCols > 0 && exp.fogRows > 0 && exp.fogRevealed.size >= exp.fogCols * exp.fogRows) {
                val cellW = w / exp.fogCols
                val cellH = h / exp.fogRows
                for (r in 0 until exp.fogRows) {
                    for (c in 0 until exp.fogCols) {
                        if (!exp.fogRevealed[r * exp.fogCols + c]) {
                            drawRect(
                                color = Color(0x88070B12),
                                topLeft = Offset(c * cellW, r * cellH),
                                size = Size(cellW + 0.6f, cellH + 0.6f)
                            )
                        }
                    }
                }
            }

            drawCircle(
                color = TacticalAmber.copy(alpha = 0.22f),
                radius = w * 0.3f,
                style = Stroke(1.2f)
            )

            if (exp != null) {
                for (s in exp.sectors) {
                    val sx = (s.nx * w).coerceIn(4f, w - 4f)
                    val sy = (s.ny * h).coerceIn(4f, h - 4f)
                    val r = 3.2f
                    val diamond = Path().apply {
                        moveTo(sx, sy - r)
                        lineTo(sx + r, sy)
                        lineTo(sx, sy + r)
                        lineTo(sx - r, sy)
                        close()
                    }
                    if (s.discovered) {
                        drawPath(diamond, TacticalEmerald)
                    } else {
                        drawPath(diamond, TacticalCyan.copy(alpha = 0.85f), style = Stroke(1.4f))
                    }
                }
            }

            for (b in hud.minimapBlips) {
                val bx = (b.nx * w).coerceIn(4f, w - 4f)
                val by = (b.ny * h).coerceIn(4f, h - 4f)
                when {
                    b.isPickup -> drawCircle(TacticalEmerald, radius = 2.6f, center = Offset(bx, by))
                    b.isBoss -> drawCircle(TacticalAmberBright, radius = 5f, center = Offset(bx, by))
                    b.isPriorityTarget -> drawCircle(TacticalAmber, radius = 4.4f, center = Offset(bx, by))
                    else -> drawCircle(TacticalCrimson, radius = 3.2f, center = Offset(bx, by))
                }
            }

            val px = (hud.playerNormX * w).coerceIn(6f, w - 6f)
            val py = (hud.playerNormY * h).coerceIn(6f, h - 6f)
            rotate(degrees = (hud.playerAimAngle * 180f / PI).toFloat(), pivot = Offset(px, py)) {
                val tri = Path().apply {
                    moveTo(px + 6f, py)
                    lineTo(px - 4f, py - 4f)
                    lineTo(px - 2f, py)
                    lineTo(px - 4f, py + 4f)
                    close()
                }
                drawPath(tri, TacticalBone)
            }
        }
    }
}
