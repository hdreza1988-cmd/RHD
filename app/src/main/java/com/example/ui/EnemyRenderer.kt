package com.example.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.GameEngine
import com.example.ui.theme.EnemyFlankerColor
import com.example.ui.theme.EnemyHeavyColor
import com.example.ui.theme.EnemyMortarColor
import com.example.ui.theme.EnemyRifleColor
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun DrawScope.drawSpawnFlares(engine: GameEngine) {
    val useRestrained = engine.currentStageVisualConfig.useRestrainedActionFeedback
    val isDesertStage1 = com.example.game.StageVisualDefaults.usesStage1DesertEnvironment(engine.currentStage)
    val accentColor = if (isDesertStage1) Color(0xFFD99B4E) else engine.currentStage.mapTheme.accentHint
    val coreHighlight = if (isDesertStage1) Color(0xFFEBD09E) else Color.White.copy(alpha = 0.85f)
    for (fl in engine.spawnFlares) {
        if (fl.radius <= 1f || fl.maxLife <= 0f) continue
        val t = (fl.life / fl.maxLife).coerceIn(0f, 1f)
        if (useRestrained) {
            val pulse = 0.80f + 0.20f * sin(engine.worldTime * 9f)
            val ringR = fl.radius * (0.58f + (1f - t) * 0.42f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.14f * t),
                        Color.Transparent
                    ),
                    center = Offset(fl.x, fl.y),
                    radius = fl.radius
                ),
                radius = fl.radius,
                center = Offset(fl.x, fl.y)
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.42f * t * pulse),
                radius = ringR,
                center = Offset(fl.x, fl.y),
                style = Stroke(width = 2.0f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f), 0f))
            )
            drawCircle(
                color = coreHighlight.copy(alpha = 0.36f * t),
                radius = 3.2f * pulse,
                center = Offset(fl.x, fl.y)
            )
        } else {
            val pulse = 0.72f + 0.28f * sin(engine.worldTime * 14f)
            val ringR = fl.radius * (0.45f + (1f - t) * 0.65f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        TacticalCrimson.copy(alpha = 0.26f * t),
                        TacticalAmber.copy(alpha = 0.12f * t),
                        Color.Transparent
                    ),
                    center = Offset(fl.x, fl.y),
                    radius = fl.radius
                ),
                radius = fl.radius,
                center = Offset(fl.x, fl.y)
            )
            drawCircle(
                color = TacticalCrimson.copy(alpha = 0.75f * t * pulse),
                radius = ringR,
                center = Offset(fl.x, fl.y),
                style = Stroke(width = 2.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f))
            )
            drawCircle(
                color = Color(0xFFFFE5B4).copy(alpha = 0.85f * t),
                radius = 5.5f * pulse,
                center = Offset(fl.x, fl.y)
            )
        }
    }
}

internal fun DrawScope.drawPlayerRangeRing(engine: GameEngine) {
    val p = engine.player
    val range = engine.armoryState.effectiveRange(p.weapon)
    if (range <= 1f) return
    val hasTarget = engine.lockedEnemyId != null
    val ringColor = when {
        p.overchargeTimer > 0f -> TacticalCyan
        hasTarget -> TacticalAmberBright
        else -> Color(0xFFF3EFE6)
    }
    val alpha = if (hasTarget) 0.24f else 0.14f
    val dash = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
    drawCircle(
        color = ringColor.copy(alpha = alpha),
        radius = range,
        center = Offset(p.x, p.y),
        style = Stroke(width = 2.0f, pathEffect = dash)
    )
    // Subtle outer boundary wash so player immediately feels their firing limit
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color.Transparent,
            0.94f to Color.Transparent,
            1.0f to ringColor.copy(alpha = if (hasTarget) 0.08f else 0.04f),
            center = Offset(p.x, p.y),
            radius = range
        ),
        radius = range,
        center = Offset(p.x, p.y)
    )
}

private const val ENEMY_VISUAL_SCALE = 1.26f

internal fun DrawScope.drawDistinctEnemy(e: EnemyEntity, worldTime: Float) {
    if (e.kind.isBoss) return

    // World-space telegraphs & auras rendered unscaled so range stays accurate
    if (e.kind == EnemyKind.SNIPER && e.chargeTimer > 0f) {
        val sx = e.x + cos(e.aimAngle) * (28f * ENEMY_VISUAL_SCALE)
        val sy = e.y + sin(e.aimAngle) * (28f * ENEMY_VISUAL_SCALE)
        val ex = e.x + cos(e.aimAngle) * 760f
        val ey = e.y + sin(e.aimAngle) * 760f
        val urgency = (1f - (e.chargeTimer / 0.85f)).coerceIn(0f, 1f)
        drawLine(
            color = Color(0xFFFF1E42).copy(alpha = 0.25f + 0.55f * urgency),
            start = Offset(sx, sy),
            end = Offset(ex, ey),
            strokeWidth = 1.8f + urgency * 2.2f
        )
        drawCircle(
            color = Color(0xFFFF4D6D).copy(alpha = 0.8f),
            radius = 5.5f + urgency * 5f,
            center = Offset(sx, sy)
        )
    } else if (e.kind == EnemyKind.SHIELD_CAPTAIN) {
        val pulse = 0.7f + 0.3f * sin(e.specialTimer + worldTime * 2f)
        drawCircle(
            color = Color(0xFF60A5FA).copy(alpha = 0.12f * pulse),
            radius = 128f,
            center = Offset(e.x, e.y),
            style = Stroke(width = 2.0f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f), 0f))
        )
    }

    val baseR = e.kind.radius / ENEMY_VISUAL_SCALE
    withTransform({
        translate(left = e.x, top = e.y)
        scale(scaleX = ENEMY_VISUAL_SCALE, scaleY = ENEMY_VISUAL_SCALE, pivot = Offset.Zero)
        translate(left = -e.x, top = -e.y)
    }) {
        when (e.kind) {
            EnemyKind.DRONE -> drawDroneEnemy(e, baseR, worldTime)
            EnemyKind.SNIPER -> drawSniperEnemy(e, baseR)
            EnemyKind.PYRO -> drawPyroEnemy(e, baseR)
            EnemyKind.BOMBER -> drawBomberEnemy(e, baseR, worldTime)
            EnemyKind.SHIELD_CAPTAIN -> drawShieldCaptainEnemy(e, baseR)
            EnemyKind.ROCKETEER -> drawRocketeerEnemy(e, baseR)
            EnemyKind.HEAVY -> drawStandardInfantry(e, baseR, EnemyHeavyColor, barrelLen = 36f, barrelW = 10f, heavyPads = true)
            EnemyKind.MORTAR -> drawMortarEnemy(e, baseR)
            EnemyKind.FLANKER -> drawFlankerEnemy(e, baseR)
            EnemyKind.RIFLEMAN -> drawStandardInfantry(e, baseR, EnemyRifleColor, barrelLen = 24f, barrelW = 6f, heavyPads = false)
            EnemyKind.PULSE, EnemyKind.ORB, EnemyKind.SPARK, EnemyKind.GLYPH, EnemyKind.MIST,
            EnemyKind.BOUNCE, EnemyKind.ARC, EnemyKind.SPLIT, EnemyKind.WISP, EnemyKind.NOVA -> {
                val sciCol = when (e.kind) {
                    EnemyKind.PULSE -> Color(0xFF14B8A6)
                    EnemyKind.ORB -> Color(0xFFA855F7)
                    EnemyKind.SPARK -> Color(0xFF06B6D4)
                    EnemyKind.GLYPH -> Color(0xFF6366F1)
                    EnemyKind.MIST -> Color(0xFF10B981)
                    EnemyKind.BOUNCE -> Color(0xFF84CC16)
                    EnemyKind.ARC -> Color(0xFF2563EB)
                    EnemyKind.SPLIT -> Color(0xFFF59E0B)
                    EnemyKind.WISP -> Color(0xFFF472B6)
                    else -> Color(0xFFEC4899)
                }
                drawStandardInfantry(e, baseR, sciCol, barrelLen = 26f, barrelW = 7f, heavyPads = e.kind == EnemyKind.NOVA)
            }
            EnemyKind.BOSS_L1, EnemyKind.BOSS_L2, EnemyKind.BOSS_L3 -> Unit
        }
    }
}

private fun DrawScope.drawStandardInfantry(
    e: EnemyEntity,
    r: Float,
    baseColor: Color,
    barrelLen: Float,
    barrelW: Float,
    heavyPads: Boolean
) {
    val deg = (e.aimAngle * 180f / PI).toFloat()
    val stride = sin(e.walkPhase) * 6f

    drawCircle(Color(0x6616110C), radius = r * 1.1f, center = Offset(e.x + 6f, e.y + 8f))

    rotate(degrees = deg, pivot = Offset(e.x, e.y)) {
        if (e.muzzleFlashTimer > 0f) {
            val mc = Offset(e.x + barrelLen + 6f, e.y + 6f)
            drawCircle(
                brush = Brush.radialGradient(listOf(TacticalAmberBright.copy(alpha = 0.55f), Color.Transparent), mc, 48f),
                radius = 48f,
                center = mc
            )
        }
        drawOval(Color(0xFF1E1A18), Offset(e.x - 4f + stride, e.y - r * 0.65f), Size(12f, 7f))
        drawOval(Color(0xFF1E1A18), Offset(e.x - 4f - stride, e.y + r * 0.3f), Size(12f, 7f))
        drawRoundRect(
            color = if (e.hitFlash > 0.1f) Color.White else baseColor,
            topLeft = Offset(e.x - r * 0.5f, e.y - r * 0.85f),
            size = Size(r, r * 1.7f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        if (heavyPads) {
            drawRoundRect(Color(0xFF2D332B), Offset(e.x - 8f, e.y - r * 0.98f), Size(16f, 10f), CornerRadius(3f, 3f))
            drawRoundRect(Color(0xFF2D332B), Offset(e.x - 8f, e.y + r * 0.58f), Size(16f, 10f), CornerRadius(3f, 3f))
        }
        drawRoundRect(
            color = Color(0xFF1A1D20),
            topLeft = Offset(e.x + 2f, e.y + 3f),
            size = Size(barrelLen, barrelW),
            cornerRadius = CornerRadius(2f, 2f)
        )
        drawCircle(
            color = if (e.hitFlash > 0.1f) Color.White else Color(0xFF2B2420),
            radius = r * 0.58f,
            center = Offset(e.x, e.y)
        )
        drawArc(
            color = TacticalCrimson,
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = true,
            topLeft = Offset(e.x - r * 0.38f, e.y - r * 0.38f),
            size = Size(r * 0.8f, r * 0.76f)
        )
        if (e.muzzleFlashTimer > 0f) {
            drawCircle(TacticalAmberBright, radius = 9.5f, center = Offset(e.x + barrelLen + 5f, e.y + 6f))
            drawCircle(Color.White, radius = 4.5f, center = Offset(e.x + barrelLen + 4f, e.y + 6f))
        }
    }
}

private fun DrawScope.drawFlankerEnemy(e: EnemyEntity, r: Float) {
    val deg = (e.aimAngle * 180f / PI).toFloat()
    val stride = sin(e.walkPhase) * 8f

    if (e.chargeTimer > 0f) {
        drawCircle(
            brush = Brush.radialGradient(listOf(TacticalAmber.copy(alpha = 0.35f), Color.Transparent), Offset(e.x, e.y), r * 1.9f),
            radius = r * 1.9f,
            center = Offset(e.x, e.y)
        )
    }
    drawCircle(Color(0x6016110C), radius = r, center = Offset(e.x + 5f, e.y + 7f))

    rotate(degrees = deg, pivot = Offset(e.x, e.y)) {
        drawOval(Color(0xFF1E1A18), Offset(e.x - 4f + stride, e.y - r * 0.6f), Size(11f, 6f))
        drawOval(Color(0xFF1E1A18), Offset(e.x - 4f - stride, e.y + r * 0.25f), Size(11f, 6f))
        // Sleek swept triangle scout shoulders
        val body = Path().apply {
            moveTo(e.x + r * 0.65f, e.y)
            lineTo(e.x - r * 0.55f, e.y - r * 0.92f)
            lineTo(e.x - r * 0.32f, e.y)
            lineTo(e.x - r * 0.55f, e.y + r * 0.92f)
            close()
        }
        drawPath(body, if (e.hitFlash > 0.1f) Color.White else EnemyFlankerColor)
        drawRoundRect(Color(0xFF1B1F23), Offset(e.x + 3f, e.y - 8f), Size(18f, 4.5f), CornerRadius(2f, 2f))
        drawRoundRect(Color(0xFF1B1F23), Offset(e.x + 3f, e.y + 3.5f), Size(18f, 4.5f), CornerRadius(2f, 2f))
        drawCircle(if (e.hitFlash > 0.1f) Color.White else Color(0xFF282018), radius = r * 0.50f, center = Offset(e.x, e.y))
        drawArc(
            color = TacticalAmberBright,
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = true,
            topLeft = Offset(e.x - 6f, e.y - 6f),
            size = Size(13f, 12f)
        )
    }
}

private fun DrawScope.drawMortarEnemy(e: EnemyEntity, r: Float) {
    val deg = (e.aimAngle * 180f / PI).toFloat()
    drawCircle(Color(0x6616110C), radius = r * 1.15f, center = Offset(e.x + 6f, e.y + 8f))

    rotate(degrees = deg, pivot = Offset(e.x, e.y)) {
        // Backpack artillery tube
        drawRoundRect(Color(0xFF474E42), Offset(e.x - r * 0.95f, e.y - 10f), Size(14f, 20f), CornerRadius(4f, 4f))
        drawCircle(Color(0xFF1B1F1D), radius = 6f, center = Offset(e.x - r * 0.72f, e.y))
        drawRoundRect(
            color = if (e.hitFlash > 0.1f) Color.White else EnemyMortarColor,
            topLeft = Offset(e.x - r * 0.45f, e.y - r * 0.8f),
            size = Size(r * 0.95f, r * 1.6f),
            cornerRadius = CornerRadius(7f, 7f)
        )
        drawCircle(if (e.hitFlash > 0.1f) Color.White else Color(0xFF232229), radius = r * 0.56f, center = Offset(e.x, e.y))
        drawArc(
            color = TacticalAmber,
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = true,
            topLeft = Offset(e.x - r * 0.36f, e.y - r * 0.36f),
            size = Size(r * 0.76f, r * 0.72f)
        )
    }
}

private fun DrawScope.drawSniperEnemy(e: EnemyEntity, r: Float) {
    val deg = (e.aimAngle * 180f / PI).toFloat()

    drawCircle(Color(0x6016110C), radius = r * 1.05f, center = Offset(e.x + 6f, e.y + 8f))
    rotate(degrees = deg, pivot = Offset(e.x, e.y)) {
        // Long slate-teal cloak shoulders
        drawRoundRect(
            color = if (e.hitFlash > 0.1f) Color.White else Color(0xFF284B58),
            topLeft = Offset(e.x - r * 0.55f, e.y - r * 0.85f),
            size = Size(r * 1.05f, r * 1.7f),
            cornerRadius = CornerRadius(7f, 7f)
        )
        // Extended rail sniper barrel
        drawRoundRect(Color(0xFF14181D), Offset(e.x + 2f, e.y + 3f), Size(44f, 5f), CornerRadius(2f, 2f))
        drawRect(Color(0xFFFF2E63), Offset(e.x + 22f, e.y + 4f), Size(12f, 3f))
        drawCircle(if (e.hitFlash > 0.1f) Color.White else Color(0xFF1E323A), radius = r * 0.54f, center = Offset(e.x, e.y))
        drawCircle(Color(0xFFFF2E63), radius = 4f, center = Offset(e.x + 6f, e.y))
    }
}

private fun DrawScope.drawPyroEnemy(e: EnemyEntity, r: Float) {
    val deg = (e.aimAngle * 180f / PI).toFloat()
    drawCircle(Color(0x6616110C), radius = r * 1.12f, center = Offset(e.x + 6f, e.y + 8f))

    rotate(degrees = deg, pivot = Offset(e.x, e.y)) {
        // Twin pressurized orange fuel cylinders on back
        drawRoundRect(Color(0xFFEA580C), Offset(e.x - r * 0.92f, e.y - 12f), Size(12f, 9f), CornerRadius(4f, 4f))
        drawRoundRect(Color(0xFFEA580C), Offset(e.x - r * 0.92f, e.y + 3f), Size(12f, 9f), CornerRadius(4f, 4f))
        drawRoundRect(Color(0xFFFFEDD5), Offset(e.x - r * 0.72f, e.y - 10f), Size(3f, 5f), CornerRadius(1f, 1f))
        drawRoundRect(Color(0xFFFFEDD5), Offset(e.x - r * 0.72f, e.y + 5f), Size(3f, 5f), CornerRadius(1f, 1f))

        drawRoundRect(
            color = if (e.hitFlash > 0.1f) Color.White else Color(0xFF9A3412),
            topLeft = Offset(e.x - r * 0.45f, e.y - r * 0.85f),
            size = Size(r * 0.95f, r * 1.7f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        // Flamethrower nozzle with pilot flame
        drawRoundRect(Color(0xFF1F2326), Offset(e.x + 4f, e.y + 2f), Size(28f, 8f), CornerRadius(2f, 2f))
        drawCircle(Color(0xFFF97316), radius = 4.5f, center = Offset(e.x + 33f, e.y + 6f))
        drawCircle(if (e.hitFlash > 0.1f) Color.White else Color(0xFF3E2723), radius = r * 0.56f, center = Offset(e.x, e.y))
        drawArc(
            color = Color(0xFFFBBF24),
            startAngle = -55f,
            sweepAngle = 110f,
            useCenter = true,
            topLeft = Offset(e.x - 8f, e.y - 7f),
            size = Size(16f, 14f)
        )
    }
}

private fun DrawScope.drawBomberEnemy(e: EnemyEntity, r: Float, worldTime: Float) {
    val deg = (e.aimAngle * 180f / PI).toFloat()
    val blink = 0.5f + 0.5f * sin(e.chargeTimer * 2f + worldTime * 14f)

    // Pulsing warning blast halo
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFACC15).copy(alpha = 0.25f * blink), Color(0xFFEF4444).copy(alpha = 0.12f * blink), Color.Transparent),
            center = Offset(e.x, e.y),
            radius = r * 2.1f
        ),
        radius = r * 2.1f,
        center = Offset(e.x, e.y)
    )
    drawCircle(Color(0x6016110C), radius = r, center = Offset(e.x + 5f, e.y + 7f))

    rotate(degrees = deg, pivot = Offset(e.x, e.y)) {
        // Hazard yellow-black sapper vest
        drawRoundRect(
            color = if (e.hitFlash > 0.1f) Color.White else Color(0xFFEAB308),
            topLeft = Offset(e.x - r * 0.52f, e.y - r * 0.85f),
            size = Size(r * 1.05f, r * 1.7f),
            cornerRadius = CornerRadius(7f, 7f)
        )
        drawRect(Color(0xFF18181B), Offset(e.x - 4f, e.y - r * 0.85f), Size(6f, r * 1.7f))
        // Ticking satchel core
        drawCircle(Color(0xFF18181B), radius = r * 0.58f, center = Offset(e.x, e.y))
        drawCircle(
            color = if (blink > 0.55f) Color(0xFFEF4444) else Color(0xFFFACC15),
            radius = 6f,
            center = Offset(e.x + 2f, e.y)
        )
    }
}

private fun DrawScope.drawDroneEnemy(e: EnemyEntity, r: Float, worldTime: Float) {
    val hoverOffset = sin(worldTime * 6f + e.id) * 3.5f

    // Ground drop shadow offset below hovering drone
    drawCircle(Color(0x450F1418), radius = r * 0.9f, center = Offset(e.x + 12f, e.y + 18f))

    val cx = e.x
    val cy = e.y + hoverOffset
    val rotorDist = r * 0.98f
    val rotorPositions = listOf(
        Offset(cx - rotorDist * 0.72f, cy - rotorDist * 0.72f),
        Offset(cx + rotorDist * 0.72f, cy - rotorDist * 0.72f),
        Offset(cx - rotorDist * 0.72f, cy + rotorDist * 0.72f),
        Offset(cx + rotorDist * 0.72f, cy + rotorDist * 0.72f)
    )

    // Cross arms
    drawLine(Color(0xFF334155), rotorPositions[0], rotorPositions[3], strokeWidth = 4.5f, cap = StrokeCap.Round)
    drawLine(Color(0xFF334155), rotorPositions[1], rotorPositions[2], strokeWidth = 4.5f, cap = StrokeCap.Round)

    // Spinning rotor discs
    for (rp in rotorPositions) {
        drawCircle(Color(0x6638BDF8), radius = 9.5f, center = rp)
        drawCircle(Color(0xFF0F172A), radius = 9.5f, center = rp, style = Stroke(1.5f))
        val bladeDeg = (e.specialTimer * 57f) % 360f
        rotate(bladeDeg, pivot = rp) {
            drawLine(Color(0xFFE0F2FE), Offset(rp.x - 7f, rp.y), Offset(rp.x + 7f, rp.y), strokeWidth = 2f)
        }
    }

    // Central armored chassis & glowing plasma eye
    drawCircle(if (e.hitFlash > 0.1f) Color.White else Color(0xFF475569), radius = r * 0.62f, center = Offset(cx, cy))
    drawCircle(Color(0xFF0F172A), radius = r * 0.40f, center = Offset(cx, cy))
    drawCircle(TacticalCyan, radius = r * 0.24f, center = Offset(cx, cy))
}

private fun DrawScope.drawShieldCaptainEnemy(e: EnemyEntity, r: Float) {
    val deg = (e.aimAngle * 180f / PI).toFloat()
    drawCircle(Color(0x6616110C), radius = r * 1.15f, center = Offset(e.x + 7f, e.y + 9f))

    rotate(degrees = deg, pivot = Offset(e.x, e.y)) {
        drawRoundRect(
            color = if (e.hitFlash > 0.1f) Color.White else Color(0xFF1E3A8A),
            topLeft = Offset(e.x - r * 0.55f, e.y - r * 0.88f),
            size = Size(r * 1.1f, r * 1.76f),
            cornerRadius = CornerRadius(9f, 9f)
        )
        drawCircle(if (e.hitFlash > 0.1f) Color.White else Color(0xFF1E293B), radius = r * 0.56f, center = Offset(e.x, e.y))
        drawArc(
            color = Color(0xFF93C5FD),
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = true,
            topLeft = Offset(e.x - 9f, e.y - 8f),
            size = Size(18f, 16f)
        )

        // Glowing curved front directional energy riot shield
        drawArc(
            color = Color(0xFF38BDF8).copy(alpha = 0.42f),
            startAngle = -58f,
            sweepAngle = 116f,
            useCenter = false,
            topLeft = Offset(e.x - r - 7f, e.y - r - 7f),
            size = Size((r + 7f) * 2f, (r + 7f) * 2f),
            style = Stroke(width = 9f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color(0xFFE0F2FE),
            startAngle = -55f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(e.x - r - 7f, e.y - r - 7f),
            size = Size((r + 7f) * 2f, (r + 7f) * 2f),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawRocketeerEnemy(e: EnemyEntity, r: Float) {
    val deg = (e.aimAngle * 180f / PI).toFloat()
    drawCircle(Color(0x6616110C), radius = r * 1.12f, center = Offset(e.x + 6f, e.y + 8f))

    rotate(degrees = deg, pivot = Offset(e.x, e.y)) {
        drawRoundRect(
            color = if (e.hitFlash > 0.1f) Color.White else Color(0xFF7F1D1D),
            topLeft = Offset(e.x - r * 0.50f, e.y - r * 0.85f),
            size = Size(r, r * 1.7f),
            cornerRadius = CornerRadius(7f, 7f)
        )
        // Oversized shoulder-mounted anti-armor rocket launcher tube
        drawRoundRect(Color(0xFF27272A), Offset(e.x - 16f, e.y + 6f), Size(46f, 12f), CornerRadius(3f, 3f))
        drawRect(TacticalAmber, Offset(e.x + 10f, e.y + 7f), Size(8f, 10f))
        drawCircle(Color(0xFFEF4444), radius = 4.5f, center = Offset(e.x + 31f, e.y + 12f))
        drawCircle(if (e.hitFlash > 0.1f) Color.White else Color(0xFF2C2523), radius = r * 0.56f, center = Offset(e.x, e.y))
        drawArc(
            color = TacticalAmberBright,
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = true,
            topLeft = Offset(e.x - r * 0.36f, e.y - r * 0.36f),
            size = Size(r * 0.76f, r * 0.72f)
        )
    }
}
