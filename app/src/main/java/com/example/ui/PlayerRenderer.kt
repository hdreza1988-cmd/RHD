package com.example.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.game.GameEngine
import com.example.game.PlayerState
import com.example.game.WeaponType
import com.example.ui.theme.TacticalAmberBright
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalEmerald
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

// Tailored purple-suit cinema-inspired palette
private val CoatDeepShadow = Color(0xFF280D32)
private val CoatBase = Color(0xFF4B1D5A)
private val CoatHighlight = Color(0xFF6E3180)
private val CoatLapel = Color(0xFF33113E)
private val CoatTrim = Color(0xFF834196)
private val VestEmerald = Color(0xFF166F48)
private val VestHighlight = Color(0xFF249663)
private val ShirtIvory = Color(0xFFE3D9EC)
private val TieShadow = Color(0xFF1C2E2A)
private val GlovePurple = Color(0xFF361844)
private val GloveSheen = Color(0xFF5A2E6E)
private val TrouserDark = Color(0xFF241D2D)
private val ShoeDark = Color(0xFF151218)
private val ShoeHighlight = Color(0xFF342E3A)
private val SkinGrease = Color(0xFFEEE8DC)
private val SkinShadow = Color(0xFFCBBFA9)
private val EyeShadowDark = Color(0xFF252028)
private val GrinCrimson = Color(0xFFB31922)
private val HairShadow = Color(0xFF123B1B)
private val HairBase = Color(0xFF267237)
private val HairMid = Color(0xFF439E4D)
private val HairHighlight = Color(0xFF6AC866)
private val LapelFlower = Color(0xFFC82333)
private val LapelGold = Color(0xFFEAB308)
private val CardIvory = Color(0xFFF6F1E6)

internal fun DrawScope.drawJokerPlayer(engine: GameEngine, deathAnimProgress: Float) {
    val p = engine.player
    val isDead = engine.isGameOver || engine.isPlayerDying
    val isVictory = engine.isPlayerCelebrating || engine.isStageClear
    val victoryT = if (isVictory) engine.victoryAnimProgress.coerceIn(0f, 1f) else 0f
    val deathT = if (isDead) deathAnimProgress.coerceIn(0f, 1f) else 0f
    val visualScale = (p.radius / 20f).coerceAtLeast(1f)

    val effRange = engine.armoryState.effectiveRange(p.weapon)
    val bodyDeg = (p.bodyAngle * 180f / PI).toFloat()
    val aimDeg = (p.aimAngle * 180f / PI).toFloat()
    val weaponRotDelta = aimDeg - bodyDeg

    // 1. Tactical laser sight (fades cleanly on death)
    if (deathT < 0.35f) {
        val laserFade = (1f - deathT / 0.35f).coerceIn(0f, 1f)
        val laserLen = if (engine.lockedEnemyId != null) {
            engine.lockedEnemyDistance.coerceIn(30f, effRange)
        } else {
            (effRange * 0.42f).coerceAtMost(190f)
        }
        val startX = p.x + cos(p.aimAngle) * (28f * visualScale)
        val startY = p.y + sin(p.aimAngle) * (28f * visualScale)
        val endX = p.x + cos(p.aimAngle) * laserLen
        val endY = p.y + sin(p.aimAngle) * laserLen
        val laserColor = if (p.overchargeTimer > 0f) TacticalCyan else TacticalAmberBright
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    laserColor.copy(alpha = 0.62f * laserFade),
                    laserColor.copy(alpha = (if (engine.lockedEnemyId != null) 0.32f else 0f) * laserFade)
                ),
                start = Offset(startX, startY),
                end = Offset(endX, endY)
            ),
            start = Offset(startX, startY),
            end = Offset(endX, endY),
            strokeWidth = 2.4f
        )
    }

    // 2. Animation state curves
    val moveBlend = if (isDead) 0f else p.moveBlend.coerceIn(0f, 1f)
    val idleBreath = if (isDead) 0f else sin(p.idlePhase * 2.3f)
    val idleSway = if (isDead) 0f else sin(p.idlePhase * 1.35f)
    val walkCycle = sin(p.walkPhase)
    val walkBob = abs(walkCycle) * moveBlend

    val shootT = if (isDead) 0f else (p.shootAnimTimer / 0.24f).coerceIn(0f, 1f)
    val shootKick = sin(shootT * PI.toFloat()).coerceAtLeast(0f)

    val collectT = if (isDead) 0f else (p.collectAnimTimer / 0.62f).coerceIn(0f, 1f)
    val collectArc = sin(collectT * PI.toFloat()).coerceAtLeast(0f)

    val hurtT = if (isDead) 0f else (p.hurtAnimTimer / 0.44f).coerceIn(0f, 1f)
    val hurtImpulse = sin(hurtT * PI.toFloat()).coerceAtLeast(0f)
    val hurtShake = sin(hurtT * 24f) * hurtT * 2.5f

    // Smooth flinch offset during damage or dramatic slide backward during death
    val flinchDist = if (isDead) {
        sin(minOf(deathT, 0.45f) / 0.45f * (PI.toFloat() * 0.5f)) * 13.5f * visualScale
    } else {
        hurtImpulse * 6.4f * visualScale
    }
    val cx = p.x + p.hurtDirX * flinchDist + hurtShake
    val cy = p.y + p.hurtDirY * flinchDist * 0.85f

    // 3. Death crimson pool gently blooming under the fallen coat
    if (deathT > 0.2f) {
        val poolT = ((deathT - 0.2f) / 0.8f).coerceIn(0f, 1f)
        val poolR = (16f + poolT * 26f) * visualScale
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xA6480A10),
                    Color(0x706E121B),
                    Color.Transparent
                ),
                center = Offset(cx - 4f * visualScale, cy + 3f * visualScale),
                radius = poolR
            ),
            radius = poolR,
            center = Offset(cx - 4f * visualScale, cy + 3f * visualScale)
        )
    }

    // 4. Overcharge glowing aura
    if (!isDead && p.overchargeTimer > 0f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(TacticalCyan.copy(alpha = 0.36f), Color.Transparent),
                center = Offset(cx, cy),
                radius = p.radius + 38f
            ),
            radius = p.radius + 38f,
            center = Offset(cx, cy)
        )
    }

    // 5. Victory celebration aura + orbiting fanned playing cards
    if (!isDead && isVictory) {
        val vPulse = 0.65f + 0.35f * sin(p.idlePhase * 3.2f)
        val haloR = (p.radius + 46f) + vPulse * 14f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    TacticalAmberBright.copy(alpha = 0.36f * vPulse),
                    TacticalEmerald.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = haloR
            ),
            radius = haloR,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = TacticalAmberBright.copy(alpha = 0.72f * vPulse),
            radius = p.radius + 16f + (victoryT * 28f),
            center = Offset(cx, cy),
            style = Stroke(width = 3.0f)
        )
        drawCircle(
            color = TacticalEmerald.copy(alpha = 0.60f),
            radius = p.radius + 26f + sin(p.idlePhase * 2.2f) * 6f,
            center = Offset(cx, cy),
            style = Stroke(width = 2.0f)
        )
        repeat(5) { i ->
            val ang = p.idlePhase * 1.9f + i * (2f * PI.toFloat() / 5f)
            val orbitR = p.radius + 20f + (1f - (1f - victoryT) * (1f - victoryT)) * 16f
            val cardX = cx + cos(ang) * orbitR
            val cardY = cy + sin(ang) * orbitR
            withTransform({
                translate(left = cardX, top = cardY)
                rotate(degrees = (ang * 180f / PI.toFloat()) + 90f, pivot = Offset.Zero)
            }) {
                drawPlayingCard(scale = 0.92f)
            }
        }
    }

    // 5b. Reward collection celebration halo + orbiting sparkle diamonds
    if (!isDead && collectT > 0.01f) {
        val rewardAccent = when (p.collectAnimKind) {
            1 -> TacticalEmerald
            2 -> TacticalCyan
            4 -> Color(0xFFC084FC)
            else -> TacticalAmberBright
        }
        val expand = 1f - collectT
        val ringR = p.radius + 8f + expand * 34f
        drawCircle(
            color = rewardAccent.copy(alpha = collectT * 0.78f),
            radius = ringR,
            center = Offset(cx, cy),
            style = Stroke(width = 3.2f * collectT + 1f)
        )
        repeat(4) { i ->
            val ang = p.idlePhase * 3.8f + i * (PI.toFloat() * 0.5f)
            val orbitR = p.radius + 12f + expand * 18f
            val sx = cx + cos(ang) * orbitR
            val sy = cy + sin(ang) * orbitR
            val sz = 4.6f * collectT + 1.2f
            drawDiamond(Offset(sx, sy), sz, rewardAccent.copy(alpha = (collectT * 1.15f).coerceAtMost(1f)))
        }
    }

    // 6. Taking-damage crimson shock arc around outer rim
    if (!isDead && hurtT > 0.02f) {
        val arcR = p.radius + 9f + (1f - hurtT) * 14f
        drawArc(
            color = TacticalCrimson.copy(alpha = hurtT * 0.85f),
            startAngle = aimDeg + 110f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(cx - arcR, cy - arcR),
            size = Size(arcR * 2f, arcR * 2f),
            style = Stroke(width = 3.8f * hurtT + 1f, cap = StrokeCap.Round)
        )
    }

    // 7. Live reload progress ring
    if (!isDead && p.reloadTimer > 0f) {
        val totalReload = engine.armoryState.effectiveReloadTime(p.weapon).coerceAtLeast(0.1f)
        val progress = (1f - p.reloadTimer / totalReload).coerceIn(0f, 1f)
        val ringR = p.radius + 14f
        drawCircle(
            color = TacticalBg.copy(alpha = 0.55f),
            radius = ringR,
            center = Offset(cx, cy),
            style = Stroke(width = 4.2f)
        )
        drawArc(
            color = TacticalAmberBright,
            startAngle = -90f,
            sweepAngle = 360f * progress,
            useCenter = false,
            topLeft = Offset(cx - ringR, cy - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = 4.2f, cap = StrokeCap.Round)
        )
    }

    // 8. Soft grounded cast shadow (scales slightly with bounce & collapse)
    val shadowOffset = if (isDead) 3f + (1f - deathT) * 5f else 6.5f + collectArc * 4f
    val shadowScale = 1f + walkBob * 0.05f + collectArc * 0.14f + deathT * 0.24f
    drawOval(
        color = Color(0x66120D09),
        topLeft = Offset(
            cx - p.radius * 1.18f * shadowScale + shadowOffset * 0.6f,
            cy - p.radius * 1.04f * shadowScale + shadowOffset
        ),
        size = Size(
            p.radius * 2.36f * shadowScale,
            p.radius * 2.08f * shadowScale
        )
    )

    // 9. Character body transform (rotation, twist, bounce, death sprawl)
    val torsoTwist = when {
        isDead -> deathT * 54f
        isVictory -> sin(p.idlePhase * 2.1f) * 14f + sin(victoryT * PI.toFloat()) * 360f
        else -> (walkCycle * 6.5f * moveBlend) - (shootKick * 4.8f) - (hurtImpulse * 11f) + (idleSway * 2.2f * (1f - moveBlend))
    }
    val bodyScale = visualScale * when {
        isDead -> 1f + sin(minOf(deathT, 0.3f) / 0.3f * PI.toFloat()) * 0.05f - deathT * 0.04f
        isVictory -> 1f + abs(sin(p.idlePhase * 2.4f)) * 0.09f + sin(victoryT * PI.toFloat()) * 0.08f
        else -> 1f + walkBob * 0.038f + collectArc * 0.095f - hurtImpulse * 0.04f
    }
    val shoulderBreath = 1f + idleBreath * 0.032f * (1f - moveBlend) + collectArc * 0.04f - hurtImpulse * 0.05f

    withTransform({
        translate(left = cx, top = cy)
        rotate(degrees = bodyDeg + torsoTwist, pivot = Offset.Zero)
        scale(scaleX = bodyScale, scaleY = bodyScale * shoulderBreath, pivot = Offset.Zero)
    }) {
        // Dynamic light bloom on shot
        val gunX = 4f - p.recoilOffset - shootKick * 2.4f
        if (!isDead && p.muzzleFlashTimer > 0f) {
            val muzzleLen = weaponMuzzleOffset(p.weapon)
            val muzzleCenter = Offset(gunX + muzzleLen + 6f, 8f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (p.overchargeTimer > 0f) TacticalCyan else TacticalAmberBright).copy(alpha = 0.62f),
                        Color.Transparent
                    ),
                    center = muzzleCenter,
                    radius = 74f
                ),
                radius = 74f,
                center = muzzleCenter
            )
        }

        // --- LEGS & OXFORD DRESS SHOES ---
        val leftStride = if (isDead) 5f + deathT * 6f else (walkCycle * 8.5f * moveBlend) + 1.5f * (1f - moveBlend)
        val rightStride = if (isDead) -4f - deathT * 5f else (-walkCycle * 8.5f * moveBlend) - 2.0f * (1f - moveBlend)
        val leftShoeY = if (isDead) -11f - deathT * 5f else -10.5f
        val rightShoeY = if (isDead) 8f + deathT * 7f else 6.5f
        drawOxfordShoe(Offset(leftStride - 2f, leftShoeY), moveBlend * max(0f, walkCycle))
        drawOxfordShoe(Offset(rightStride - 2f, rightShoeY), moveBlend * max(0f, -walkCycle))

        // Tailored trouser legs peeking above shoes
        drawRoundRect(
            color = TrouserDark,
            topLeft = Offset(leftStride - 7f, leftShoeY - 0.5f),
            size = Size(10.5f, 7.2f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        drawRoundRect(
            color = TrouserDark,
            topLeft = Offset(rightStride - 7f, rightShoeY + 0.3f),
            size = Size(10.5f, 7.2f),
            cornerRadius = CornerRadius(3f, 3f)
        )

        // --- SPLIT TAILORED PURPLE COATTAILS ---
        val tailLen = 22f + moveBlend * 7f + shootKick * 3.2f + (if (p.dashTimer > 0f) 7f else 0f) + deathT * 5f
        val tailFlutter = sin(p.idlePhase * 2.1f) * (1.8f + moveBlend * 2.4f) * (1f - deathT)
        val walkTailSwing = walkCycle * 3.6f * moveBlend
        val deathSpread = deathT * 10.5f

        val coatTailBrush = Brush.linearGradient(
            colors = listOf(CoatBase, CoatDeepShadow),
            start = Offset(0f, 0f),
            end = Offset(-tailLen, 0f)
        )

        // Upper (left) coattail
        val upperTail = Path().apply {
            moveTo(-2f, -15f)
            quadraticTo(-tailLen * 0.55f, -17f - deathSpread * 0.6f + tailFlutter, -tailLen, -12.5f - deathSpread + tailFlutter + walkTailSwing)
            quadraticTo(-tailLen * 0.72f, -3.5f - deathSpread * 0.25f, -5f, -2.5f)
            close()
        }
        drawPath(upperTail, brush = coatTailBrush)
        drawPath(upperTail, color = CoatTrim.copy(alpha = 0.28f), style = Stroke(width = 1.1f))

        // Lower (right) coattail
        val lowerTail = Path().apply {
            moveTo(-2f, 15f)
            quadraticTo(-tailLen * 0.55f, 17f + deathSpread * 0.6f - tailFlutter, -tailLen, 12.5f + deathSpread - tailFlutter + walkTailSwing)
            quadraticTo(-tailLen * 0.72f, 3.5f + deathSpread * 0.25f, -5f, 2.5f)
            close()
        }
        drawPath(lowerTail, brush = coatTailBrush)
        drawPath(lowerTail, color = CoatTrim.copy(alpha = 0.28f), style = Stroke(width = 1.1f))

        // --- TAILORED SHOULDERS, VEST & LAPELS ---
        val hitMix = (p.hitFlash * 0.52f).coerceIn(0f, 0.55f)
        val coatMain = blendColor(CoatBase, Color.White, hitMix * 0.32f)
        val coatTop = blendColor(CoatHighlight, Color(0xFFFFD6D6), hitMix * 0.28f)

        // Natural sculpted oval shoulder silhouette
        val torsoPath = Path().apply {
            moveTo(9f, -10.5f)
            cubicTo(11f, -16.5f, 4f, -19.2f, -3f, -18.2f)
            cubicTo(-9.5f, -17.2f, -11.5f, -10.5f, -11.5f, 0f)
            cubicTo(-11.5f, 10.5f, -9.5f, 17.2f, -3f, 18.2f)
            cubicTo(4f, 19.2f, 11f, 16.5f, 9f, 10.5f)
            cubicTo(11.8f, 4.5f, 11.8f, -4.5f, 9f, -10.5f)
            close()
        }
        drawPath(
            path = torsoPath,
            brush = Brush.radialGradient(
                colors = listOf(coatTop, coatMain, CoatDeepShadow),
                center = Offset(2f, -5f),
                radius = 25f
            )
        )
        // Tailored shoulder seam stitching & crisp outer edge
        drawPath(
            path = torsoPath,
            color = if (hurtT > 0.1f) TacticalCrimson.copy(alpha = hurtT * 0.9f) else CoatDeepShadow.copy(alpha = 0.85f),
            style = Stroke(width = if (hurtT > 0.1f) 2.1f else 1.4f, join = StrokeJoin.Round)
        )
        // Collar ridge wrapping behind neck
        drawArc(
            color = CoatLapel,
            startAngle = 115f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(-11.5f, -12.5f),
            size = Size(23f, 25f),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
        )

        // Subtle emerald waistcoat & lilac shirt peeking inside the open jacket front
        val vestV = Path().apply {
            moveTo(10.8f, -6.2f)
            lineTo(3.2f, 0f)
            lineTo(10.8f, 6.2f)
            quadraticTo(12.2f, 0f, 10.8f, -6.2f)
            close()
        }
        drawPath(vestV, VestEmerald)
        // Tiny shirt collar highlight + dark tie strip
        drawPath(
            Path().apply {
                moveTo(9.4f, -3.4f)
                lineTo(11.6f, 0f)
                lineTo(9.4f, 3.4f)
                close()
            },
            ShirtIvory.copy(alpha = 0.9f)
        )
        drawLine(TieShadow, Offset(6.2f, 0f), Offset(10.6f, 0f), strokeWidth = 1.6f, cap = StrokeCap.Round)

        // Sharp notched purple lapels
        val leftLapel = Path().apply {
            moveTo(2.5f, -10.8f)
            lineTo(10.4f, -6.2f)
            lineTo(5.6f, -11.5f)
            lineTo(0.8f, -8.5f)
            close()
        }
        drawPath(leftLapel, CoatLapel)
        val rightLapel = Path().apply {
            moveTo(2.5f, 10.8f)
            lineTo(10.4f, 6.2f)
            lineTo(5.6f, 11.5f)
            lineTo(0.8f, 8.5f)
            close()
        }
        drawPath(rightLapel, CoatLapel)

        // Iconic tiny crimson lapel flower on left lapel (-Y)
        drawCircle(LapelFlower, radius = 2.4f, center = Offset(6.2f, -10.1f))
        drawCircle(LapelGold, radius = 0.85f, center = Offset(6.2f, -10.1f))

        // Shoulder seam ridges for natural fabric depth
        drawLine(CoatTrim.copy(alpha = 0.45f), Offset(-4f, -15.2f), Offset(4f, -14.8f), strokeWidth = 1.2f, cap = StrokeCap.Round)
        drawLine(CoatTrim.copy(alpha = 0.45f), Offset(-4f, 15.2f), Offset(4f, 14.8f), strokeWidth = 1.2f, cap = StrokeCap.Round)

        // --- WEAPON (either held cleanly or slipped loose on death) ---
        val weaponShiftX = if (isDead) deathT * 11f else 0f
        val weaponShiftY = if (isDead) deathT * 15f else 0f
        val weaponDropRot = if (isDead) deathT * 38f else 0f
        withTransform({
            translate(left = gunX + weaponShiftX, top = 8.0f + weaponShiftY)
            rotate(degrees = weaponDropRot + weaponRotDelta, pivot = Offset.Zero)
        }) {
            drawWeaponSilhouette(p.weapon, p.overchargeTimer > 0f && !isDead)
        }

        // --- ARMS, SHIRT CUFFS & PURPLE LEATHER GLOVES ---
        // Right firing arm (+Y side)
        val rightArmEnd = if (isDead) {
            Offset(4f + deathT * 6f, 20f + deathT * 9f)
        } else {
            Offset(gunX + 8.5f, 9.2f)
        }
        drawCoatArm(
            shoulder = Offset(2f, 15.0f),
            hand = rightArmEnd,
            coatColor = coatMain,
            hitAlpha = hitMix * 0.25f
        )

        // Left support / flourish arm (-Y side)
        val isSidearm = p.weapon == WeaponType.PISTOL || p.weapon == WeaponType.REVOLVER
        val supportX = if (isSidearm) gunX + 8.0f else gunX + 14.5f
        val supportY = if (isSidearm) 6.0f else 4.2f
        val leftArmEnd = when {
            isDead -> Offset(2f + deathT * 5f, -21f - deathT * 9f)
            collectT > 0.02f -> {
                // Jaunty theatrical wave/card-flick outward during reward collection!
                Offset(
                    x = supportX * (1f - collectArc) + 16.5f * collectArc,
                    y = supportY * (1f - collectArc) + (-20.5f) * collectArc
                )
            }
            hurtT > 0.05f -> Offset(gunX + 7.5f, -4.5f - hurtImpulse * 6.5f)
            else -> Offset(supportX, supportY + walkCycle * 1.1f * moveBlend)
        }
        drawCoatArm(
            shoulder = Offset(2f, -15.0f),
            hand = leftArmEnd,
            coatColor = coatMain,
            hitAlpha = hitMix * 0.25f
        )

        // Flourished playing card on collect animation!
        if (!isDead && collectT > 0.08f) {
            val cardPos = Offset(leftArmEnd.x + 5.5f, leftArmEnd.y - 3.5f)
            withTransform({
                translate(left = cardPos.x, top = cardPos.y)
                rotate(degrees = -22f + sin(collectT * 12f) * 16f, pivot = Offset.Zero)
            }) {
                drawPlayingCard(scale = 0.9f + collectArc * 0.25f)
            }
        }

        // Two fallen playing cards drifting to rest beside the coat on death
        if (deathT > 0.35f) {
            val cT = ((deathT - 0.35f) / 0.65f).coerceIn(0f, 1f)
            val flutter = sin(cT * PI.toFloat()) * 4f
            withTransform({
                translate(left = 10f + cT * 14f, top = -14f - cT * 10f - flutter)
                rotate(degrees = cT * 62f + 12f, pivot = Offset.Zero)
            }) {
                drawPlayingCard(scale = 0.85f)
            }
            withTransform({
                translate(left = -12f - cT * 11f, top = 16f + cT * 9f + flutter * 0.5f)
                rotate(degrees = -cT * 48f - 20f, pivot = Offset.Zero)
            }) {
                drawPlayingCard(scale = 0.78f)
            }
        }

        // --- HEAD, CHALK FACE, GRIN & WAVY GREEN HAIR ---
        val headTilt = when {
            isDead -> -deathT * 26f
            collectT > 0.05f -> collectArc * 10f
            hurtT > 0.05f -> -hurtImpulse * 14f
            shootT > 0.05f -> -shootKick * 2.5f
            else -> idleSway * 3.5f * (1f - moveBlend) + walkCycle * 2.5f * moveBlend
        }
        val headShiftX = if (isDead) -deathT * 2.5f else -hurtImpulse * 2.2f + shootKick * 0.8f

        withTransform({
            translate(left = headShiftX, top = 0f)
            rotate(degrees = headTilt, pivot = Offset.Zero)
        }) {
            // Subtle neck shadow
            drawOval(SkinShadow, Offset(-4f, -6.2f), Size(10f, 12.4f))

            // Face base (chalk-white greasepaint) peaking slightly forward along +X
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(SkinGrease, SkinShadow),
                    center = Offset(3.5f, -1.5f),
                    radius = 12f
                ),
                topLeft = Offset(-8.5f, -10.1f),
                size = Size(20.6f, 20.2f)
            )

            // Subtle smoky dark eye-shadow sockets peeking just ahead of the brow hair
            drawOval(EyeShadowDark.copy(alpha = 0.78f), Offset(6.6f, -5.8f), Size(3.6f, 3.8f))
            drawOval(EyeShadowDark.copy(alpha = 0.78f), Offset(6.6f, 2.0f), Size(3.6f, 3.8f))
            // Tiny glint in eyes
            drawCircle(Color(0xFFD6CEBE), radius = 0.7f, center = Offset(8.6f, -3.9f))
            drawCircle(Color(0xFFD6CEBE), radius = 0.7f, center = Offset(8.6f, 3.9f))

            // Iconic crimson grin curving cleanly along the leading edge (+X)
            val grinWidth = 5.4f + collectArc * 1.4f - hurtImpulse * 1.0f
            val grinPath = Path().apply {
                moveTo(9.2f, -grinWidth)
                quadraticTo(
                    12.6f + collectArc * 0.9f - hurtImpulse * 1.4f,
                    0f,
                    9.2f,
                    grinWidth
                )
            }
            drawPath(
                grinPath,
                color = GrinCrimson,
                style = Stroke(width = 1.9f + collectArc * 0.4f, cap = StrokeCap.Round)
            )

            // Sculpted, wavy swept-back emerald-green hair covering crown & temples
            val hairMain = Path().apply {
                moveTo(6.2f, -9.2f)
                cubicTo(3.5f, -12.6f, -5.2f, -12.8f, -10.4f, -8.5f)
                cubicTo(-13.8f, -4.5f, -14.2f, 4.5f, -10.4f, 8.5f)
                cubicTo(-5.2f, 12.8f, 3.5f, 12.6f, 6.2f, 9.2f)
                // Organic jagged widow's-peak brow line facing +X
                quadraticTo(4.0f, 5.4f, 5.8f, 2.4f)
                quadraticTo(7.4f, 0f, 5.8f, -2.4f)
                quadraticTo(4.0f, -5.4f, 6.2f, -9.2f)
                close()
            }
            drawPath(
                path = hairMain,
                brush = Brush.radialGradient(
                    colors = listOf(HairMid, HairBase, HairShadow),
                    center = Offset(-2.5f, -3.5f),
                    radius = 15.5f
                )
            )
            // Organic swept-back wave locks & crest highlights
            val lockOffsets = floatArrayOf(-6.8f, -3.2f, 0.4f, 3.8f, 7.0f)
            for (i in lockOffsets.indices) {
                val ly = lockOffsets[i]
                val sway = sin(p.idlePhase * 2.1f + i * 0.8f) * 0.7f * (1f - deathT)
                val lockPath = Path().apply {
                    moveTo(3.5f - abs(ly) * 0.18f, ly * 0.88f)
                    quadraticTo(
                        -2.8f,
                        ly * 1.06f + sway,
                        -10.8f + abs(ly) * 0.3f,
                        ly * 0.82f + sway
                    )
                }
                drawPath(
                    path = lockPath,
                    color = if (i % 2 == 0) HairHighlight.copy(alpha = 0.65f) else HairShadow.copy(alpha = 0.52f),
                    style = Stroke(width = if (i % 2 == 0) 2.1f else 1.7f, cap = StrokeCap.Round)
                )
            }
            // Soft outer hair silhouette rim
            drawPath(
                hairMain,
                color = HairShadow.copy(alpha = 0.6f),
                style = Stroke(width = 1.0f, join = StrokeJoin.Round)
            )
        }

        // --- MUZZLE FLASH & SMOKE CURL ---
        if (!isDead) {
            val muzzleX = gunX + weaponMuzzleOffset(p.weapon)
            if (p.muzzleFlashTimer > 0f) {
                val flashColor = if (p.overchargeTimer > 0f) TacticalCyan else TacticalAmberBright
                val flashSize = when (p.weapon) {
                    WeaponType.REMINGTON_870, WeaponType.SPAS_12, WeaponType.BARRETT_M82, WeaponType.RPG7 -> 28f
                    else -> 21f
                }
                val flashPath = Path().apply {
                    moveTo(muzzleX, 8f)
                    lineTo(muzzleX + flashSize, 8f - flashSize * 0.45f)
                    lineTo(muzzleX + flashSize * 0.66f, 8f)
                    lineTo(muzzleX + flashSize, 8f + flashSize * 0.45f)
                    close()
                }
                drawPath(flashPath, flashColor)
                drawCircle(Color.White, radius = 5.5f, center = Offset(muzzleX + 1.5f, 8f))
            } else if (shootT > 0.06f) {
                // Fading muzzle smoke puff after shot
                val puffAlpha = (shootT * 0.32f).coerceIn(0f, 0.3f)
                val drift = (1f - shootT) * 14f
                drawCircle(
                    color = Color(0xFFD6CFC4).copy(alpha = puffAlpha),
                    radius = 3.5f + drift * 0.35f,
                    center = Offset(muzzleX + 3f + drift, 8f - drift * 0.25f)
                )
            }
        }
    }
}

private fun DrawScope.drawOxfordShoe(topLeft: Offset, liftFactor: Float) {
    val scale = 1f + liftFactor * 0.14f
    val w = 13.5f * scale
    val h = 6.8f * scale
    drawOval(ShoeDark, Offset(topLeft.x - (w - 13.5f) * 0.5f, topLeft.y - (h - 6.8f) * 0.5f), Size(w, h))
    // Subtle polished toe cap sheen
    drawOval(
        ShoeHighlight.copy(alpha = 0.72f),
        Offset(topLeft.x + w * 0.54f, topLeft.y + h * 0.18f),
        Size(w * 0.32f, h * 0.52f)
    )
}

private fun DrawScope.drawCoatArm(
    shoulder: Offset,
    hand: Offset,
    coatColor: Color,
    hitAlpha: Float
) {
    // Purple jacket sleeve
    drawLine(
        color = blendColor(coatColor, Color.White, hitAlpha),
        start = shoulder,
        end = hand,
        strokeWidth = 8.4f,
        cap = StrokeCap.Round
    )
    // Sleeve top fold highlight
    drawLine(
        color = CoatHighlight.copy(alpha = 0.42f),
        start = Offset(shoulder.x, shoulder.y - 1.5f),
        end = Offset(hand.x - 1f, hand.y - 1.2f),
        strokeWidth = 2.6f,
        cap = StrokeCap.Round
    )
    // Crisp dress shirt cuff peek right behind glove
    val dx = hand.x - shoulder.x
    val dy = hand.y - shoulder.y
    val len = max(1f, kotlin.math.hypot(dx, dy))
    val cuffCenter = Offset(hand.x - dx / len * 3.8f, hand.y - dy / len * 3.8f)
    drawCircle(ShirtIvory.copy(alpha = 0.85f), radius = 3.5f, center = cuffCenter)
    // Purple leather glove
    drawCircle(GlovePurple, radius = 4.3f, center = hand)
    drawCircle(GloveSheen.copy(alpha = 0.65f), radius = 1.6f, center = Offset(hand.x + 1f, hand.y - 1f))
}

private fun DrawScope.drawPlayingCard(scale: Float) {
    val w = 7.6f * scale
    val h = 10.6f * scale
    drawRoundRect(
        color = Color(0x44000000),
        topLeft = Offset(-w * 0.5f + 1.2f, -h * 0.5f + 1.6f),
        size = Size(w, h),
        cornerRadius = CornerRadius(1.4f, 1.4f)
    )
    drawRoundRect(
        color = CardIvory,
        topLeft = Offset(-w * 0.5f, -h * 0.5f),
        size = Size(w, h),
        cornerRadius = CornerRadius(1.4f, 1.4f)
    )
    drawRoundRect(
        color = Color(0xFF474038),
        topLeft = Offset(-w * 0.5f, -h * 0.5f),
        size = Size(w, h),
        cornerRadius = CornerRadius(1.4f, 1.4f),
        style = Stroke(width = 0.7f)
    )
    drawDiamond(Offset.Zero, 2.1f * scale, GrinCrimson)
}

private fun DrawScope.drawDiamond(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius * 0.78f, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius * 0.78f, center.y)
        close()
    }
    drawPath(path, color)
}

private fun weaponMuzzleOffset(weapon: WeaponType): Float = when (weapon) {
    WeaponType.PISTOL, WeaponType.REVOLVER -> 22f
    WeaponType.UZI -> 21f
    WeaponType.MP5, WeaponType.P90 -> 26f
    WeaponType.REMINGTON_870, WeaponType.SPAS_12 -> 32f
    WeaponType.BARRETT_M82 -> 42f
    WeaponType.RPG7 -> 39f
    WeaponType.MINIGUN -> 36f
    WeaponType.M249 -> 34f
    else -> 32f
}

private fun DrawScope.drawWeaponSilhouette(weapon: WeaponType, overcharged: Boolean) {
    val gunMetal = Color(0xFF21262B)
    val gunHighlight = Color(0xFF49525C)
    val woodAccent = Color(0xFF7B4A2A)
    val trimAccent = if (overcharged) TacticalCyan else TacticalAmberBright

    when (weapon) {
        WeaponType.PISTOL -> {
            drawRoundRect(gunMetal, Offset(4f, -2.6f), Size(18f, 5.2f), CornerRadius(1.4f, 1.4f))
            drawRect(gunHighlight, Offset(6f, -1.8f), Size(12f, 1.6f))
        }
        WeaponType.REVOLVER -> {
            // Iconic long polished magnum silhouette
            drawRoundRect(Color(0xFF9EA6AE), Offset(5f, -2.4f), Size(18f, 4.8f), CornerRadius(1.4f, 1.4f))
            drawCircle(Color(0xFF3E444A), radius = 3.2f, center = Offset(9.5f, 0f))
            drawRect(Color(0xFFD6DCE2), Offset(13f, -1.3f), Size(9f, 1.5f))
        }
        WeaponType.UZI, WeaponType.MP5, WeaponType.P90 -> {
            drawRoundRect(gunMetal, Offset(0f, -3.4f), Size(26f, 6.6f), CornerRadius(1.8f, 1.8f))
            drawRect(trimAccent.copy(alpha = 0.75f), Offset(9f, -1.5f), Size(6f, 2.8f))
            drawRect(gunHighlight, Offset(4f, -2.4f), Size(18f, 1.4f))
        }
        WeaponType.REMINGTON_870, WeaponType.SPAS_12 -> {
            drawRoundRect(woodAccent, Offset(-4f, -3.2f), Size(11f, 6.2f), CornerRadius(2f, 2f))
            drawRoundRect(gunMetal, Offset(4f, -3.4f), Size(28f, 6.8f), CornerRadius(1.8f, 1.8f))
            drawRect(if (weapon == WeaponType.SPAS_12) Color(0xFF56606B) else woodAccent, Offset(14f, -2.8f), Size(9f, 5.4f))
        }
        WeaponType.BARRETT_M82 -> {
            drawRoundRect(gunMetal, Offset(-5f, -3.6f), Size(45f, 7.2f), CornerRadius(1.6f, 1.6f))
            drawRoundRect(gunHighlight, Offset(7f, -4.4f), Size(14f, 3.2f), CornerRadius(1f, 1f))
            drawRect(trimAccent, Offset(37f, -4.6f), Size(5f, 9.2f))
        }
        WeaponType.RPG7 -> {
            drawRoundRect(Color(0xFF4A5A3E), Offset(-8f, -4.2f), Size(38f, 8.4f), CornerRadius(2.5f, 2.5f))
            val warhead = Path().apply {
                moveTo(29f, -5.2f)
                lineTo(41f, 0f)
                lineTo(29f, 5.2f)
                close()
            }
            drawPath(warhead, Color(0xFF2B3526))
        }
        WeaponType.MINIGUN -> {
            drawRoundRect(gunMetal, Offset(-2f, -5.8f), Size(20f, 11.6f), CornerRadius(3f, 3f))
            drawRect(gunHighlight, Offset(16f, -4.6f), Size(19f, 2.2f))
            drawRect(Color(0xFF333B42), Offset(16f, -1.1f), Size(19f, 2.2f))
            drawRect(gunHighlight, Offset(16f, 2.4f), Size(19f, 2.2f))
            drawRect(trimAccent.copy(alpha = 0.85f), Offset(28f, -5.2f), Size(4f, 10.4f))
        }
        WeaponType.M249 -> {
            drawRoundRect(gunMetal, Offset(-3f, -4.2f), Size(36f, 8.2f), CornerRadius(2f, 2f))
            drawRect(Color(0xFF4B5E42), Offset(8f, 2.8f), Size(9f, 5.2f))
            drawRect(trimAccent.copy(alpha = 0.7f), Offset(10f, -2f), Size(8f, 3f))
        }
        WeaponType.AK47 -> {
            drawRoundRect(woodAccent, Offset(-4f, -2.9f), Size(10f, 5.8f), CornerRadius(1.8f, 1.8f))
            drawRoundRect(gunMetal, Offset(4f, -3.2f), Size(28f, 6.4f), CornerRadius(1.6f, 1.6f))
            drawRect(woodAccent, Offset(15f, -2.8f), Size(9f, 5.4f))
        }
        else -> {
            drawRoundRect(gunMetal, Offset(-2f, -3.3f), Size(34f, 6.6f), CornerRadius(1.8f, 1.8f))
            drawRect(gunHighlight, Offset(6f, -2.2f), Size(20f, 1.8f))
            drawRect(trimAccent.copy(alpha = 0.75f), Offset(10f, -1.4f), Size(7f, 2.8f))
        }
    }
}

private fun blendColor(a: Color, b: Color, t: Float): Color {
    val k = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * k,
        green = a.green + (b.green - a.green) * k,
        blue = a.blue + (b.blue - a.blue) * k,
        alpha = a.alpha + (b.alpha - a.alpha) * k
    )
}
