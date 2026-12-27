package com.example.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.WeaponType
import com.example.ui.Stage1OperatorSpriteCache.Palette
import com.example.ui.Stage1OperatorSpriteCache.SpriteLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure 2D 90-degree overhead layered tactical operator renderer scoped exclusively
 * to Chapter 1 — Stage 1 (`Stage1DesertEnvironmentRenderer.matches(engine.currentStage)`).
 *
 * Uses pre-baked 4x supersampled cached sprite layers from [Stage1OperatorSpriteCache],
 * articulated 2-bone IK arms, continuous hip-to-ankle legs, subtle secondary backpack/hem
 * motion, world-locked desert lighting matching Stage 1's SE cast shadows, and zero
 * per-frame object allocations.
 *
 * Stages 2–150 continue to use the untouched baseline [drawJokerPlayer].
 */
internal object Stage1OperatorRenderer {

    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val RAD_TO_DEG = (180.0 / PI).toFloat()

    // Desert sun vector matching Stage1DesertObstacleRenderer cast shadows (+SE)
    // Soft grounded contact umbra directly beneath boots/torso + subtle SE penumbra.
    private const val SHADOW_UMBRA_X = 1.6f
    private const val SHADOW_UMBRA_Y = 2.0f
    private const val SHADOW_PENUMBRA_X = 4.5f
    private const val SHADOW_PENUMBRA_Y = 5.6f
    private const val WORLD_SUN_LIGHT_ANGLE_RAD = -2.24f // NW warm afternoon sun

    // Reusable Canvas primitives (zero per-frame allocations)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private val tmpPath = Path()
    private val armPath = Path()
    private val armEdgePath = Path()
    private val armHighlightPath = Path()
    private val legPath = Path()
    private val shaderMatrix = android.graphics.Matrix()

    // Cached unit-space gradients positioned via shaderMatrix (zero per-frame allocations)
    private val laserColorArgb = 0xFFFBBF24.toInt()
    private val overchargeCyanArgb = 0xFF38BDF8.toInt()
    private val emeraldArgb = 0xFF22C55E.toInt()
    private val crimsonArgb = 0xFFEF4444.toInt()
    private val darkRingBgArgb = 0x8C0E1318.toInt()

    private val sunShadeGrad = LinearGradient(
        1f, 0f, -1f, 0f,
        intArrayOf(0x1EFFE4B5, 0x00000000, 0x1E120D08),
        floatArrayOf(0f, 0.50f, 1f),
        Shader.TileMode.CLAMP
    )
    private val sleeveShadeGrad = LinearGradient(
        0f, 0f, 1f, 0f,
        intArrayOf(Palette.CHARCOAL_BASE, 0xFF3A4450.toInt(), Palette.CHARCOAL_MID),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
    )
    private val laserAmberGrad = LinearGradient(
        0f, 0f, 1f, 0f,
        intArrayOf(0x9EFBBF24.toInt(), 0x00FBBF24),
        null, Shader.TileMode.CLAMP
    )
    private val laserAmberLockGrad = LinearGradient(
        0f, 0f, 1f, 0f,
        intArrayOf(0x9EFBBF24.toInt(), 0x52FBBF24),
        null, Shader.TileMode.CLAMP
    )
    private val laserCyanGrad = LinearGradient(
        0f, 0f, 1f, 0f,
        intArrayOf(0x9E38BDF8.toInt(), 0x0038BDF8),
        null, Shader.TileMode.CLAMP
    )
    private val laserCyanLockGrad = LinearGradient(
        0f, 0f, 1f, 0f,
        intArrayOf(0x9E38BDF8.toInt(), 0x5238BDF8),
        null, Shader.TileMode.CLAMP
    )
    private val deathPoolGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xA0480A10.toInt(), 0x666E121B, 0x00000000),
        null, Shader.TileMode.CLAMP
    )
    private val muzzleBloomAmberGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x99FBBF24.toInt(), 0x00000000),
        null, Shader.TileMode.CLAMP
    )
    private val muzzleBloomCyanGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x9938BDF8.toInt(), 0x00000000),
        null, Shader.TileMode.CLAMP
    )
    private val muzzleBounceAmberGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x42FBBF24, 0x00000000),
        null, Shader.TileMode.CLAMP
    )
    private val muzzleBounceCyanGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x4238BDF8, 0x00000000),
        null, Shader.TileMode.CLAMP
    )
    private val overchargeAuraGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x5C38BDF8, 0x00000000),
        null, Shader.TileMode.CLAMP
    )
    private val victoryAuraGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x52FBBF24, 0x3022C55E, 0x00000000),
        null, Shader.TileMode.CLAMP
    )

    // Pre-allocated IK result pair (avoids allocating Offset every frame)
    private var ikElbowX = 0f
    private var ikElbowY = 0f

    // Lightweight visual-only secondary motion state (never affects gameplay or saves)
    private var lastWorldTime = -1f
    private var lastAimAngle = 0f
    private var smoothTurnLagDeg = 0f
    private var smoothReloadBlend = 0f
    private var lastReloadProgress = 0f

    fun clearCache() {
        Stage1OperatorSpriteCache.clearCache()
    }

    /** Reset secondary visual-only motion tracking (useful for deterministic screenshot tests). */
    fun resetVisualMotion() {
        lastWorldTime = -1f
        lastAimAngle = 0f
        smoothTurnLagDeg = 0f
        smoothReloadBlend = 0f
        lastReloadProgress = 0f
    }

    fun drawOperatorPlayer(
        canvas: Canvas,
        engine: GameEngine,
        deathAnimProgress: Float,
        graphicsPreset: GraphicsPreset = engine.graphicsPreset
    ) {
        val p = engine.player
        val isDead = engine.isGameOver || engine.isPlayerDying
        val isVictory = engine.isPlayerCelebrating || engine.isStageClear
        val victoryT = if (isVictory) engine.victoryAnimProgress.coerceIn(0f, 1f) else 0f
        val deathT = if (isDead) deathAnimProgress.coerceIn(0f, 1f) else 0f
        val baseScale = (p.radius / 20f).coerceAtLeast(1f)
        val visualScale = baseScale * engine.stage1PlayerVisualScaleMultiplier
        val effRange = engine.armoryState.effectiveRange(p.weapon)
        val heldWeapon = engine.resolvedHeldWeaponVisual()

        val tier = presetTier(graphicsPreset, engine)
        val sprites = Stage1OperatorSpriteCache.getOrBuild()

        val reloadProgress = if (!isDead && p.reloadTimer > 0f) {
            val totalReload = engine.armoryState.effectiveReloadTime(p.weapon).coerceAtLeast(0.1f)
            (1f - p.reloadTimer / totalReload).coerceIn(0f, 1f)
        } else -1f

        val targetReloadPose = if (reloadProgress >= 0f) {
            reloadPoseBlendCurve(reloadProgress)
        } else 0f

        // Smooth visual-only turn lag & reload pose blend (never affects gameplay timing)
        val nowTime = engine.worldTime
        val isFirstOrJump = isDead || lastWorldTime < 0f || nowTime < lastWorldTime || nowTime - lastWorldTime > 0.35f
        val dtVisual = if (isFirstOrJump) 0f else (nowTime - lastWorldTime).coerceIn(0.001f, 0.05f)
        val turnLagDeg = if (isFirstOrJump) {
            smoothTurnLagDeg = 0f
            smoothReloadBlend = targetReloadPose
            lastReloadProgress = if (reloadProgress >= 0f) reloadProgress else 0f
            lastWorldTime = nowTime
            lastAimAngle = p.aimAngle
            0f
        } else {
            val angDelta = shortestAngleDelta(lastAimAngle, p.aimAngle)
            val rawLag = (-angDelta / dtVisual * 0.42f).coerceIn(-6.5f, 6.5f)
            val decay = (dtVisual * 9.5f).coerceAtMost(1f)
            smoothTurnLagDeg += (rawLag - smoothTurnLagDeg) * decay
            val reloadSlew = (dtVisual * 12.5f).coerceAtMost(1f)
            smoothReloadBlend += (targetReloadPose - smoothReloadBlend) * reloadSlew
            if (reloadProgress >= 0f) {
                lastReloadProgress = reloadProgress
            } else if (smoothReloadBlend < 0.01f) {
                lastReloadProgress = 0f
            }
            lastWorldTime = nowTime
            lastAimAngle = p.aimAngle
            smoothTurnLagDeg
        }
        val reloadBlend = if (isDead) 0f else smoothReloadBlend.coerceIn(0f, 1f)
        val reloadPhase = if (reloadProgress >= 0f) reloadProgress else lastReloadProgress

        // 1. Tactical laser sight (fades cleanly on death and softens when weapon is lowered for reload)
        if (deathT < 0.35f && reloadBlend < 0.88f) {
            val laserFade = (1f - deathT / 0.35f).coerceIn(0f, 1f) * (1f - reloadBlend).coerceIn(0f, 1f)
            val laserLen = if (engine.lockedEnemyId != null) {
                engine.lockedEnemyDistance.coerceIn(30f, effRange)
            } else {
                (effRange * 0.42f).coerceAtMost(190f)
            }
            val muzzleDist = (5.0f + operatorWeaponMuzzleOffset(heldWeapon)) * visualScale
            val startX = p.x + cos(p.aimAngle) * muzzleDist
            val startY = p.y + sin(p.aimAngle) * muzzleDist
            val endX = p.x + cos(p.aimAngle) * laserLen
            val endY = p.y + sin(p.aimAngle) * laserLen
            val grad = if (p.overchargeTimer > 0f) {
                if (engine.lockedEnemyId != null) laserCyanLockGrad else laserCyanGrad
            } else {
                if (engine.lockedEnemyId != null) laserAmberLockGrad else laserAmberGrad
            }
            val dx = endX - startX
            val dy = endY - startY
            val len = hypot(dx, dy).coerceAtLeast(1f)
            shaderMatrix.reset()
            shaderMatrix.setScale(len, 1f)
            shaderMatrix.postRotate(p.aimAngle * RAD_TO_DEG)
            shaderMatrix.postTranslate(startX, startY)
            grad.setLocalMatrix(shaderMatrix)
            strokePaint.shader = grad
            strokePaint.alpha = (255 * laserFade).toInt().coerceIn(0, 255)
            strokePaint.strokeWidth = 2.4f
            canvas.drawLine(startX, startY, endX, endY, strokePaint)
            strokePaint.shader = null
            strokePaint.alpha = 255
        }

        // 2. Animation state curves (preserved identically to baseline gameplay timing)
        val moveBlend = if (isDead) 0f else p.moveBlend.coerceIn(0f, 1f)
        val idleBreath = if (isDead) 0f else sin(p.idlePhase * 2.25f)
        val idleSway = if (isDead) 0f else sin(p.idlePhase * 1.35f)
        val walkCycle = sin(p.walkPhase)
        val walkCounter = cos(p.walkPhase)
        val walkBob = abs(walkCycle) * moveBlend

        // Smoothstep recoil recovery: immediate crisp punch on firing frame, silky blend back to neutral
        val shootDuration = (0.16f + p.weapon.recoilShake * 0.015f).coerceIn(0.16f, 0.28f)
        val rawShootT = if (isDead) 0f else (p.shootAnimTimer / shootDuration).coerceIn(0f, 1f)
        val shootEase = rawShootT * rawShootT * (3f - 2f * rawShootT)
        val weaponRecoilWeight = when (p.weapon) {
            WeaponType.BARRETT_M82, WeaponType.RPG7 -> 1.24f
            WeaponType.REMINGTON_870, WeaponType.SPAS_12 -> 1.18f
            WeaponType.PISTOL, WeaponType.UZI, WeaponType.MP5 -> 0.84f
            else -> 1.0f
        }
        val shootKick = (shootEase * weaponRecoilWeight).coerceIn(0f, 1.24f)

        val collectT = if (isDead) 0f else (p.collectAnimTimer / 0.62f).coerceIn(0f, 1f)
        val collectArc = sin(collectT * PI.toFloat()).coerceAtLeast(0f)

        val hurtT = if (isDead) 0f else (p.hurtAnimTimer / 0.44f).coerceIn(0f, 1f)
        val hurtImpulse = sin(hurtT * PI.toFloat()).coerceAtLeast(0f)
        val hurtShake = sin(hurtT * 16f) * hurtT * 1.4f

        val flinchDist = if (isDead) {
            sin(min(deathT, 0.45f) / 0.45f * (PI.toFloat() * 0.5f)) * 13.0f * visualScale
        } else {
            hurtImpulse * 6.0f * visualScale
        }
        val cx = p.x + p.hurtDirX * flinchDist + hurtShake
        val cy = p.y + p.hurtDirY * flinchDist * 0.85f

        // 3. Death crimson pool gently blooming under fallen operator
        if (deathT > 0.2f) {
            val poolT = ((deathT - 0.2f) / 0.8f).coerceIn(0f, 1f)
            val poolR = (16f + poolT * 24f) * visualScale
            shaderMatrix.reset()
            shaderMatrix.setScale(poolR, poolR)
            shaderMatrix.postTranslate(cx - 3f * visualScale, cy + 3f * visualScale)
            deathPoolGrad.setLocalMatrix(shaderMatrix)
            fillPaint.shader = deathPoolGrad
            canvas.drawCircle(cx - 3f * visualScale, cy + 3f * visualScale, poolR, fillPaint)
            fillPaint.shader = null
        }

        // 4. Status rings & halos (Overcharge, Victory, Collect, Hurt, Reload)
        drawStatusEffects(
            c = canvas,
            cx = cx,
            cy = cy,
            radius = p.radius,
            idlePhase = p.idlePhase,
            aimAngleDeg = p.aimAngle * RAD_TO_DEG,
            isDead = isDead,
            isVictory = isVictory,
            victoryT = victoryT,
            overcharged = p.overchargeTimer > 0f,
            collectT = collectT,
            collectKind = p.collectAnimKind,
            hurtT = hurtT,
            reloadProgress = reloadProgress
        )

        // 5. Grounded desert contact shadow (tight under-body umbra + SE desert penumbra)
        val shadowScale = visualScale * (1f + walkBob * 0.035f + collectArc * 0.08f + deathT * 0.18f)
        val penX = (if (isDead) 2.2f + (1f - deathT) * 3.0f else SHADOW_PENUMBRA_X + collectArc * 2.2f) * visualScale
        val penY = (if (isDead) 2.6f + (1f - deathT) * 3.6f else SHADOW_PENUMBRA_Y + collectArc * 2.8f) * visualScale
        val umbX = (if (isDead) 1.4f + (1f - deathT) * 1.0f else SHADOW_UMBRA_X + collectArc * 0.9f) * visualScale
        val umbY = (if (isDead) 1.6f + (1f - deathT) * 1.2f else SHADOW_UMBRA_Y + collectArc * 1.1f) * visualScale
        if (tier >= 1) {
            canvas.save()
            canvas.translate(cx + penX, cy + penY)
            canvas.scale(shadowScale, shadowScale)
            drawSprite(canvas, sprites.shadowSoft, bitmapPaint)
            canvas.restore()
        }
        canvas.save()
        canvas.translate(cx + umbX, cy + umbY)
        canvas.scale(shadowScale * 0.96f, shadowScale * 0.96f)
        drawSprite(canvas, sprites.shadowCrisp, bitmapPaint)
        canvas.restore()

        // 6. Compute decoupled lower-body vs upper-body orientation
        val legHeading = p.bodyAngle
        val torsoHeading = p.aimAngle
        val torsoDeg = torsoHeading * RAD_TO_DEG
        val legDeg = legHeading * RAD_TO_DEG

        val bodyScale = visualScale * when {
            isDead -> 1f + sin(min(deathT, 0.3f) / 0.3f * PI.toFloat()) * 0.04f - deathT * 0.04f
            isVictory -> 1f + abs(sin(p.idlePhase * 2.4f)) * 0.06f + sin(victoryT * PI.toFloat()) * 0.06f
            else -> 1f + walkBob * 0.032f + collectArc * 0.075f - hurtImpulse * 0.035f - reloadBlend * 0.025f
        }
        val shoulderBreath = 1f + idleBreath * 0.030f * (1f - moveBlend) + collectArc * 0.035f - hurtImpulse * 0.04f - reloadBlend * 0.03f
        val torsoTwistDeg = when {
            isDead -> deathT * 52f
            isVictory -> sin(p.idlePhase * 2.1f) * 12f + sin(victoryT * PI.toFloat()) * 360f
            else -> (walkCycle * 5.2f * moveBlend) - (shootKick * 3.8f) - (hurtImpulse * 7.2f) - (reloadBlend * 11.5f) + (idleSway * 1.8f * (1f - moveBlend))
        }

        // 7. LOWER BODY LAYER (legs & combat boots follow movement heading smoothly)
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(legDeg + (if (isDead) deathT * 18f else 0f))
        canvas.scale(bodyScale, bodyScale)
        drawLowerBodyLayer(
            c = canvas,
            sprites = sprites,
            walkCycle = walkCycle,
            walkCounter = walkCounter,
            moveBlend = moveBlend,
            isDead = isDead,
            deathT = deathT,
            showDetail = tier >= 1
        )
        canvas.restore()

        // 8. UPPER BODY LAYER (jacket hem, backpack, torso, IK arms, weapon, helmet, sun lighting)
        val reloadTuckKick = if (reloadBlend > 0.05f && reloadPhase in 0.68f..0.90f) {
            sin(((reloadPhase - 0.68f) / 0.22f) * PI.toFloat()) * 1.6f * reloadBlend
        } else 0f
        val gunRecoilX = 3.8f - (p.recoilOffset * 0.65f + shootKick * 3.8f) * (1f - reloadBlend * 0.72f) - reloadTuckKick
        val weaponMountY = 8.6f
        val isDashing = p.dashTimer > 0f
        val hitMix = (p.hitFlash * 0.55f).coerceIn(0f, 0.55f)
        val muzzleMax = if (p.weapon == WeaponType.RPG7) 0.14f else 0.065f
        val flashRatio = if (!isDead && p.muzzleFlashTimer > 0f) (p.muzzleFlashTimer / muzzleMax).coerceIn(0.15f, 1f) else 0f
        val muzzleFlashActive = flashRatio > 0f
        val torsoRecoilBackX = -shootKick * 1.9f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(torsoDeg + torsoTwistDeg)
        canvas.translate(torsoRecoilBackX, 0f)
        canvas.scale(bodyScale, bodyScale * shoulderBreath)

        // Muzzle light bloom beneath/around gun barrel (tight local desert bounce)
        if (muzzleFlashActive && tier >= 1) {
            val muzzleLen = operatorWeaponMuzzleOffset(heldWeapon)
            val mx = gunRecoilX + muzzleLen + 5f
            val my = weaponMountY
            val bloomGrad = if (p.overchargeTimer > 0f) muzzleBloomCyanGrad else muzzleBloomAmberGrad
            val bloomR = 19f + flashRatio * 6f
            shaderMatrix.reset()
            shaderMatrix.setScale(bloomR, bloomR)
            shaderMatrix.postTranslate(mx, my)
            bloomGrad.setLocalMatrix(shaderMatrix)
            fillPaint.shader = bloomGrad
            fillPaint.alpha = (flashRatio * 112f).toInt().coerceIn(0, 140)
            canvas.drawCircle(mx, my, bloomR, fillPaint)
            fillPaint.alpha = 255
            fillPaint.shader = null
        }

        // Layer 8a: Field jacket rear hem with subtle secondary flutter & turn drag
        val hemFlutter = if (isDead) 0f else sin(p.idlePhase * 2.2f) * (0.7f + moveBlend * 1.1f)
        val hemLagX = if (isDead) -deathT * 1.8f else -(moveBlend * 1.3f + (if (isDashing) 2.8f else 0f) + shootKick * 0.6f)
        val hemRot = if (isDead) deathT * 5f else (walkCycle * 3.2f * moveBlend + hemFlutter + turnLagDeg * 0.55f)
        canvas.save()
        canvas.translate(hemLagX, hemFlutter * 0.4f)
        canvas.rotate(hemRot)
        drawSprite(canvas, sprites.jacketHem, bitmapPaint)
        canvas.restore()

        // Layer 8b: Compact tactical backpack (secondary bounce, sway & turn drag)
        val packLagX = if (isDead) -deathT * 1.4f else -0.6f - (moveBlend * 1.15f + (if (isDashing) 2.2f else 0f) + shootKick * 0.9f - idleBreath * 0.25f * (1f - moveBlend))
        val packSwayY = if (isDead) 0f else (walkCounter * 0.8f * moveBlend + idleSway * 0.2f * (1f - moveBlend))
        val packRot = if (isDead) deathT * 4.5f else (walkCycle * 2.1f * moveBlend + turnLagDeg * 0.62f)
        // Shoulder anchor bridging straps aligned to torso harness (±6.4f) so ZERO gap appears during sway
        fillPaint.color = Palette.BROWN_DEEP
        canvas.drawRect(-10.0f, -7.5f, -3.5f, -5.3f, fillPaint)
        canvas.drawRect(-10.0f, 5.3f, -3.5f, 7.5f, fillPaint)
        fillPaint.color = Palette.BROWN_BASE
        canvas.drawRect(-9.7f, -7.1f, -3.8f, -5.7f, fillPaint)
        canvas.drawRect(-9.7f, 5.7f, -3.8f, 7.1f, fillPaint)
        canvas.save()
        canvas.translate(packLagX, packSwayY)
        canvas.rotate(packRot)
        drawSprite(canvas, sprites.backpack, bitmapPaint)
        canvas.restore()

        // Layer 8c: Sculpted charcoal field jacket, olive plate carrier & warm-brown shemagh
        drawSprite(canvas, sprites.torso, bitmapPaint)

        // Subtle hurt/hit tint on chest rig (stays cleanly inside vest bounds with zero shoulder seam)
        if (hurtT > 0.1f) {
            fillPaint.shader = null
            fillPaint.color = (crimsonArgb and 0x00FFFFFF) or ((hurtT * 0.28f * 255).toInt() shl 24)
            rect.set(-5.6f, -9.8f, 8.4f, 9.8f)
            canvas.drawRoundRect(rect, 5.5f, 5.5f, fillPaint)
        }

        // Layer 8d: Pre-baked cohesive 2D held-item artwork tucked cleanly against right shoulder
        val weaponShiftX = if (isDead) deathT * 11f else -4.2f * reloadBlend
        val weaponShiftY = if (isDead) deathT * 14f else -4.4f * reloadBlend
        val weaponRotDeg = if (isDead) deathT * 36f else (-30f * reloadBlend - shootKick * 2.4f * (1f - reloadBlend))
        val weaponScale = if (isDead) 1f else (1f - 0.13f * reloadBlend)
        val weaponPivotX = gunRecoilX + weaponShiftX
        val weaponPivotY = weaponMountY + weaponShiftY
        canvas.save()
        canvas.translate(weaponPivotX, weaponPivotY)
        canvas.rotate(weaponRotDeg)
        canvas.scale(weaponScale, weaponScale)
        drawCachedWeapon(canvas, sprites, heldWeapon, p.overchargeTimer > 0f && !isDead)
        canvas.restore()

        // Layer 8e: Continuous anatomical IK sleeves + stylized top-down tactical gloves
        // Offset gloves onto right grip cheek & left handguard cheek so the weapon's top rail & optic stay crisp
        val gripRad = weaponRotDeg * (PI / 180.0).toFloat()
        val gripCos = cos(gripRad)
        val gripSin = sin(gripRad)
        val localGripX = operatorRightGripX(heldWeapon) * weaponScale
        val localGripY = operatorRightGripY(heldWeapon) * weaponScale
        val rightShoulderX = 0.8f
        val rightShoulderY = 10.6f
        val rightHandX = if (isDead) 5f + deathT * 6f else weaponPivotX + localGripX * gripCos - localGripY * gripSin
        val rightHandY = if (isDead) 19f + deathT * 8f else weaponPivotY + localGripX * gripSin + localGripY * gripCos
        drawArticulatedArm(
            c = canvas,
            sprites = sprites,
            sx = rightShoulderX,
            sy = rightShoulderY,
            hx = rightHandX,
            hy = rightHandY,
            bendSign = 1f,
            isLeft = false,
            weaponRotDeg = weaponRotDeg,
            gripAlignBlend = if (isDead) 0f else 0.50f,
            showDetail = tier >= 1
        )

        val leftShoulderX = 1.0f
        val leftShoulderY = -10.6f
        val normalSupportX = operatorLeftSupportX(heldWeapon) * weaponScale
        val normalSupportY = operatorLeftSupportY(heldWeapon) * weaponScale
        val forendX = weaponPivotX + normalSupportX * gripCos - normalSupportY * gripSin
        val forendY = weaponPivotY + normalSupportX * gripSin + normalSupportY * gripCos
        val magwellX = weaponPivotX + (10.4f * weaponScale) * gripCos
        val magwellY = weaponPivotY + (10.4f * weaponScale) * gripSin

        // Two-beat magazine-swap hand path during reload, blended seamlessly with reloadBlend
        val reloadLeftX: Float
        val reloadLeftY: Float
        val showSpareMag: Boolean
        when {
            reloadPhase < 0.30f -> {
                val t = (reloadPhase / 0.30f).coerceIn(0f, 1f)
                val s = t * t * (3f - 2f * t)
                reloadLeftX = forendX * (1f - s) + (-1.2f) * s
                reloadLeftY = forendY * (1f - s) + (-6.8f) * s
                showSpareMag = t > 0.55f
            }
            reloadPhase < 0.66f -> {
                val t = ((reloadPhase - 0.30f) / 0.36f).coerceIn(0f, 1f)
                val s = t * t * (3f - 2f * t)
                reloadLeftX = (-1.2f) * (1f - s) + magwellX * s
                reloadLeftY = (-6.8f) * (1f - s) + (magwellY - 1.5f) * s
                showSpareMag = true
            }
            reloadPhase < 0.86f -> {
                val t = ((reloadPhase - 0.66f) / 0.20f).coerceIn(0f, 1f)
                val rackPull = sin(t * PI.toFloat()) * 2.6f
                reloadLeftX = magwellX - rackPull * gripCos
                reloadLeftY = magwellY - 1.0f - rackPull * gripSin
                showSpareMag = t < 0.32f
            }
            else -> {
                val t = ((reloadPhase - 0.86f) / 0.14f).coerceIn(0f, 1f)
                val s = t * t * (3f - 2f * t)
                reloadLeftX = magwellX * (1f - s) + forendX * s
                reloadLeftY = (magwellY - 1.0f) * (1f - s) + forendY * s
                showSpareMag = false
            }
        }

        val leftHandX: Float
        val leftHandY: Float
        when {
            isDead -> {
                leftHandX = 3f + deathT * 4f
                leftHandY = -21f - deathT * 8f
            }
            collectT > 0.02f -> {
                leftHandX = forendX * (1f - collectArc) + 14.0f * collectArc
                leftHandY = forendY * (1f - collectArc) + (-13.5f) * collectArc
            }
            hurtT > 0.05f -> {
                leftHandX = gunRecoilX + 8.5f
                leftHandY = -2.2f - hurtImpulse * 5.0f
            }
            reloadBlend > 0.01f -> {
                val idleForendY = forendY + walkCycle * 0.75f * moveBlend
                leftHandX = forendX * (1f - reloadBlend) + reloadLeftX * reloadBlend
                leftHandY = idleForendY * (1f - reloadBlend) + reloadLeftY * reloadBlend
            }
            else -> {
                leftHandX = forendX
                leftHandY = forendY + walkCycle * 0.75f * moveBlend
            }
        }

        if (!isDead && reloadBlend > 0.35f && showSpareMag) {
            canvas.save()
            canvas.translate(leftHandX + 2.2f, leftHandY + 0.6f)
            canvas.rotate(weaponRotDeg + 28f)
            fillPaint.color = Palette.OUTLINE
            rect.set(-3.2f, -2.0f, 3.2f, 2.0f)
            canvas.drawRoundRect(rect, 0.9f, 0.9f, fillPaint)
            fillPaint.color = 0xFF282E34.toInt()
            rect.set(-2.4f, -1.3f, 2.4f, 1.3f)
            canvas.drawRoundRect(rect, 0.6f, 0.6f, fillPaint)
            fillPaint.color = Palette.BRASS_HI
            canvas.drawRect(1.0f, -1.0f, 2.3f, 1.0f, fillPaint)
            canvas.restore()
        }

        val leftGripBlend = if (isDead || collectT > 0.02f || hurtT > 0.05f || reloadBlend > 0.1f) 0f else 0.36f
        drawArticulatedArm(
            c = canvas,
            sprites = sprites,
            sx = leftShoulderX,
            sy = leftShoulderY,
            hx = leftHandX,
            hy = leftHandY,
            bendSign = -1f,
            isLeft = true,
            weaponRotDeg = weaponRotDeg,
            gripAlignBlend = leftGripBlend,
            showDetail = tier >= 1
        )

        // Layer 8f: Sleek head, peaked patrol cap & amber visor (collar, chest rig & shoulders stay separated)
        val headScale = 0.94f
        val headTiltDeg = when {
            isDead -> -deathT * 24f
            collectT > 0.05f -> collectArc * 8f
            hurtT > 0.05f -> -hurtImpulse * 12f
            else -> (idleSway * 2.5f * (1f - moveBlend) + walkCycle * 1.8f * moveBlend - turnLagDeg * 0.35f - shootKick * 3.2f - reloadBlend * 8.5f)
        }
        val headShiftX = if (isDead) {
            -deathT * 2.0f
        } else {
            0.5f - hurtImpulse * 1.4f - shootKick * 0.7f + reloadBlend * 0.6f + idleBreath * 0.25f * (1f - moveBlend)
        }
        canvas.save()
        canvas.translate(headShiftX, 0f)
        canvas.rotate(headTiltDeg)
        canvas.scale(headScale, headScale)
        drawSprite(canvas, sprites.head, bitmapPaint)
        canvas.restore()

        // Layer 8g: World-locked subtle directional shading strictly clipped to torso contour (HIGH/ULTRA)
        if (tier >= 2) {
            val localSunAngle = WORLD_SUN_LIGHT_ANGLE_RAD - (torsoHeading + torsoTwistDeg * (PI / 180.0).toFloat())
            canvas.save()
            tmpPath.reset()
            rect.set(-6.6f, -13.6f, 9.2f, 13.6f)
            tmpPath.addRoundRect(rect, 7.6f, 7.6f, Path.Direction.CW)
            canvas.clipPath(tmpPath)
            shaderMatrix.reset()
            shaderMatrix.setScale(13.0f, 13.0f)
            shaderMatrix.postRotate(localSunAngle * RAD_TO_DEG)
            sunShadeGrad.setLocalMatrix(shaderMatrix)
            fillPaint.shader = sunShadeGrad
            canvas.drawRect(-8f, -15f, 11f, 15f, fillPaint)
            fillPaint.shader = null
            canvas.restore()
        }

        // Layer 8h: Subtle muzzle-flash bounce light across operator visor & right shoulder (ULTRA)
        if (muzzleFlashActive && tier >= 3) {
            val bounceGrad = if (p.overchargeTimer > 0f) muzzleBounceCyanGrad else muzzleBounceAmberGrad
            shaderMatrix.reset()
            shaderMatrix.setScale(12.5f, 12.5f)
            shaderMatrix.postTranslate(12f, weaponMountY)
            bounceGrad.setLocalMatrix(shaderMatrix)
            fillPaint.shader = bounceGrad
            fillPaint.alpha = (flashRatio * 130f).toInt().coerceIn(0, 150)
            canvas.drawCircle(12f, weaponMountY, 12.5f, fillPaint)
            fillPaint.alpha = 255
            fillPaint.shader = null
        }

        // Hit-flash white overlay clipped to torso contour
        if (hitMix > 0.04f) {
            fillPaint.color = Color.argb((hitMix * 90).toInt().coerceIn(0, 90), 255, 240, 225)
            rect.set(-6.6f, -13.6f, 9.2f, 13.6f)
            canvas.drawRoundRect(rect, 7.6f, 7.6f, fillPaint)
        }

        // Layer 8i: Stylized multi-jet tactical muzzle flash & fading barrel wisp (aligned with held weapon barrel)
        if (!isDead) {
            val muzzleLocalX = operatorWeaponMuzzleOffset(heldWeapon)
            if (flashRatio > 0f) {
                val flashCol = if (p.overchargeTimer > 0f) overchargeCyanArgb else laserColorArgb
                val baseFlashSize = when (p.weapon) {
                    WeaponType.REMINGTON_870, WeaponType.SPAS_12, WeaponType.BARRETT_M82, WeaponType.RPG7 -> 18.5f
                    WeaponType.MINIGUN, WeaponType.M249 -> 15.5f
                    else -> 13.5f
                }
                val flashSize = baseFlashSize * (0.60f + 0.40f * flashRatio)
                val sideWing = flashSize * 0.50f

                canvas.save()
                canvas.translate(weaponPivotX, weaponPivotY)
                canvas.rotate(weaponRotDeg)
                canvas.scale(weaponScale, weaponScale)

                // Outer stylized compensator flash star (forward crown + two angled side brake ports)
                tmpPath.reset()
                tmpPath.moveTo(muzzleLocalX - 1.2f, 0f)
                tmpPath.lineTo(muzzleLocalX + sideWing * 0.36f, -sideWing)
                tmpPath.lineTo(muzzleLocalX + flashSize * 0.36f, -flashSize * 0.16f)
                tmpPath.lineTo(muzzleLocalX + flashSize, 0f)
                tmpPath.lineTo(muzzleLocalX + flashSize * 0.36f, flashSize * 0.16f)
                tmpPath.lineTo(muzzleLocalX + sideWing * 0.36f, sideWing)
                tmpPath.close()
                fillPaint.color = flashCol
                fillPaint.alpha = (flashRatio * 195f).toInt().coerceIn(55, 210)
                canvas.drawPath(tmpPath, fillPaint)

                // Hot inner flash core aligned with bore
                tmpPath.reset()
                tmpPath.moveTo(muzzleLocalX + 0.5f, 0f)
                tmpPath.lineTo(muzzleLocalX + flashSize * 0.32f, -flashSize * 0.11f)
                tmpPath.lineTo(muzzleLocalX + flashSize * 0.66f, 0f)
                tmpPath.lineTo(muzzleLocalX + flashSize * 0.32f, flashSize * 0.11f)
                tmpPath.close()
                fillPaint.color = Color.WHITE
                fillPaint.alpha = (flashRatio * 215f).toInt().coerceIn(85, 225)
                canvas.drawPath(tmpPath, fillPaint)
                canvas.drawCircle(muzzleLocalX + 1.8f, 0f, 2.2f * (0.65f + 0.35f * flashRatio), fillPaint)
                fillPaint.alpha = 255
                canvas.restore()
            } else if (rawShootT > 0.08f && reloadBlend < 0.25f) {
                val puffAlpha = (rawShootT * 0.30f * 255).toInt().coerceIn(0, 76)
                val drift = (1f - rawShootT) * 13.5f
                fillPaint.color = (puffAlpha shl 24) or 0x00D8D0C4
                canvas.drawCircle(weaponPivotX + muzzleLocalX + 2.5f + drift, weaponPivotY - drift * 0.18f, 2.6f + drift * 0.26f, fillPaint)
            }
        }

        canvas.restore()
    }

    /**
     * Renders the exact top-down 2D operator silhouette holding [weapon] at `(centerX, centerY)`
     * using the shared baked sprite layers and IK grip alignment for UI comparison panels.
     */
    fun drawCosmeticOperatorPreview(
        canvas: Canvas,
        weapon: WeaponType,
        centerX: Float,
        centerY: Float,
        visualScale: Float,
        aimAngleRad: Float = 0f,
        bodyAngleRad: Float = aimAngleRad,
        graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH
    ) {
        val tier = when (graphicsPreset) {
            GraphicsPreset.LOW -> 0
            GraphicsPreset.MEDIUM -> 1
            GraphicsPreset.HIGH -> 2
            GraphicsPreset.ULTRA -> 3
        }
        val sprites = Stage1OperatorSpriteCache.getOrBuild()
        val torsoDeg = aimAngleRad * RAD_TO_DEG
        val legDeg = bodyAngleRad * RAD_TO_DEG

        // Grounded contact shadow
        if (tier >= 1) {
            canvas.save()
            canvas.translate(centerX + SHADOW_PENUMBRA_X * visualScale, centerY + SHADOW_PENUMBRA_Y * visualScale)
            canvas.scale(visualScale, visualScale)
            drawSprite(canvas, sprites.shadowSoft, bitmapPaint)
            canvas.restore()
        }
        canvas.save()
        canvas.translate(centerX + SHADOW_UMBRA_X * visualScale, centerY + SHADOW_UMBRA_Y * visualScale)
        canvas.scale(visualScale * 0.96f, visualScale * 0.96f)
        drawSprite(canvas, sprites.shadowCrisp, bitmapPaint)
        canvas.restore()

        // Lower body
        canvas.save()
        canvas.translate(centerX, centerY)
        canvas.rotate(legDeg)
        canvas.scale(visualScale, visualScale)
        drawLowerBodyLayer(
            c = canvas,
            sprites = sprites,
            walkCycle = 0f,
            walkCounter = 1f,
            moveBlend = 0f,
            isDead = false,
            deathT = 0f,
            showDetail = tier >= 1
        )
        canvas.restore()

        // Upper body + held item + IK hands + headgear
        val weaponPivotX = 3.8f
        val weaponPivotY = 8.6f
        canvas.save()
        canvas.translate(centerX, centerY)
        canvas.rotate(torsoDeg)
        canvas.scale(visualScale, visualScale)

        drawSprite(canvas, sprites.jacketHem, bitmapPaint)

        fillPaint.shader = null
        fillPaint.color = Palette.BROWN_DEEP
        canvas.drawRect(-10.0f, -7.5f, -3.5f, -5.3f, fillPaint)
        canvas.drawRect(-10.0f, 5.3f, -3.5f, 7.5f, fillPaint)
        fillPaint.color = Palette.BROWN_BASE
        canvas.drawRect(-9.7f, -7.1f, -3.8f, -5.7f, fillPaint)
        canvas.drawRect(-9.7f, 5.7f, -3.8f, 7.1f, fillPaint)
        canvas.save()
        canvas.translate(-0.6f, 0f)
        drawSprite(canvas, sprites.backpack, bitmapPaint)
        canvas.restore()

        drawSprite(canvas, sprites.torso, bitmapPaint)

        canvas.save()
        canvas.translate(weaponPivotX, weaponPivotY)
        drawCachedWeapon(canvas, sprites, weapon, overcharged = false)
        canvas.restore()

        val rightHandX = weaponPivotX + operatorRightGripX(weapon)
        val rightHandY = weaponPivotY + operatorRightGripY(weapon)
        drawArticulatedArm(
            c = canvas,
            sprites = sprites,
            sx = 0.8f,
            sy = 10.6f,
            hx = rightHandX,
            hy = rightHandY,
            bendSign = 1f,
            isLeft = false,
            weaponRotDeg = 0f,
            gripAlignBlend = 0.50f,
            showDetail = tier >= 1
        )

        val leftHandX = weaponPivotX + operatorLeftSupportX(weapon)
        val leftHandY = weaponPivotY + operatorLeftSupportY(weapon)
        drawArticulatedArm(
            c = canvas,
            sprites = sprites,
            sx = 1.0f,
            sy = -10.6f,
            hx = leftHandX,
            hy = leftHandY,
            bendSign = -1f,
            isLeft = true,
            weaponRotDeg = 0f,
            gripAlignBlend = 0.36f,
            showDetail = tier >= 1
        )

        canvas.save()
        canvas.translate(0.5f, 0f)
        canvas.scale(0.94f, 0.94f)
        drawSprite(canvas, sprites.head, bitmapPaint)
        canvas.restore()

        if (tier >= 2) {
            val localSunAngle = WORLD_SUN_LIGHT_ANGLE_RAD - aimAngleRad
            canvas.save()
            tmpPath.reset()
            rect.set(-6.6f, -13.6f, 9.2f, 13.6f)
            tmpPath.addRoundRect(rect, 7.6f, 7.6f, Path.Direction.CW)
            canvas.clipPath(tmpPath)
            shaderMatrix.reset()
            shaderMatrix.setScale(13.0f, 13.0f)
            shaderMatrix.postRotate(localSunAngle * RAD_TO_DEG)
            sunShadeGrad.setLocalMatrix(shaderMatrix)
            fillPaint.shader = sunShadeGrad
            canvas.drawRect(-8f, -15f, 11f, 15f, fillPaint)
            fillPaint.shader = null
            canvas.restore()
        }

        canvas.restore()
    }

    private fun operatorRightGripX(weapon: WeaponType): Float = when (weapon) {
        WeaponType.PISTOL, WeaponType.REVOLVER -> 3.2f
        WeaponType.UZI, WeaponType.MP5, WeaponType.P90 -> 4.2f
        WeaponType.MINIGUN -> 3.8f
        else -> 4.6f
    }

    private fun operatorRightGripY(weapon: WeaponType): Float =
        if (weapon == WeaponType.MINIGUN) 2.6f else 1.6f

    private fun operatorLeftSupportX(weapon: WeaponType): Float = when (weapon) {
        WeaponType.PISTOL, WeaponType.REVOLVER -> 5.4f
        WeaponType.UZI -> 11.4f
        WeaponType.P90 -> 13.8f
        WeaponType.MP5 -> 15.0f
        WeaponType.MINIGUN -> 11.6f
        else -> 16.4f
    }

    private fun operatorLeftSupportY(weapon: WeaponType): Float =
        if (weapon == WeaponType.MINIGUN) -4.2f else -2.2f

    private fun reloadPoseBlendCurve(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return when {
            p < 0.14f -> {
                val t = p / 0.14f
                t * t * (3f - 2f * t)
            }
            p > 0.86f -> {
                val t = (1f - p) / 0.14f
                t * t * (3f - 2f * t)
            }
            else -> 1f
        }
    }

    private fun drawLowerBodyLayer(
        c: Canvas,
        sprites: Stage1OperatorSpriteCache.Bundle,
        walkCycle: Float,
        walkCounter: Float,
        moveBlend: Float,
        isDead: Boolean,
        deathT: Float,
        showDetail: Boolean
    ) {
        val leftStride = if (isDead) 5f + deathT * 5f else (walkCycle * 13.4f * moveBlend) + 3.6f * (1f - moveBlend)
        val rightStride = if (isDead) -4f - deathT * 4f else (-walkCycle * 13.4f * moveBlend) - 2.8f * (1f - moveBlend)
        val flareY = 1.4f * moveBlend
        val leftY = if (isDead) -10.5f - deathT * 4.5f else -7.6f - flareY
        val rightY = if (isDead) 8.5f + deathT * 5.0f else 7.6f + flareY

        val leftLift = if (isDead) 0f else moveBlend * max(0f, walkCounter)
        val rightLift = if (isDead) 0f else moveBlend * max(0f, -walkCounter)

        // Draw grounded boots beneath trouser ankles
        drawBootAt(c, sprites.bootLeft, leftStride, leftY, leftLift)
        drawBootAt(c, sprites.bootRight, rightStride, rightY, rightLift)

        // Continuous tapered charcoal trouser leg capsules from hip socket directly into ankle (zero gaps)
        drawTrouserLeg(c, hipX = -1.0f, hipY = -5.8f, ankleX = leftStride - 1.2f, ankleY = leftY, showDetail = showDetail)
        drawTrouserLeg(c, hipX = -1.0f, hipY = 5.8f, ankleX = rightStride - 1.2f, ankleY = rightY, showDetail = showDetail)
    }

    private fun drawBootAt(c: Canvas, boot: SpriteLayer, x: Float, y: Float, lift: Float) {
        val scale = 1f + lift * 0.08f
        // Grounded boot contact shadow directly beneath sole
        fillPaint.shader = null
        fillPaint.color = 0x44100B06
        rect.set(x - 6.4f + lift * 1.1f, y - 3.3f + lift * 1.3f, x + 6.8f + lift * 1.1f, y + 3.7f + lift * 1.3f)
        c.drawOval(rect, fillPaint)
        c.save()
        c.translate(x, y)
        c.scale(scale, scale)
        drawSprite(c, boot, bitmapPaint)
        c.restore()
    }

    private fun drawTrouserLeg(
        c: Canvas,
        hipX: Float,
        hipY: Float,
        ankleX: Float,
        ankleY: Float,
        showDetail: Boolean
    ) {
        val dx = ankleX - hipX
        val dy = ankleY - hipY
        val len = hypot(dx, dy).coerceAtLeast(0.5f)
        val ux = dx / len
        val uy = dy / len
        val nx = -uy
        val ny = ux

        val rHip = 3.45f
        val rKnee = 2.85f
        val rAnkle = 2.25f
        val midX = (hipX + ankleX) * 0.5f
        val midY = (hipY + ankleY) * 0.5f

        legPath.reset()
        legPath.moveTo(hipX + nx * rHip, hipY + ny * rHip)
        legPath.quadTo(midX + nx * rKnee, midY + ny * rKnee, ankleX + nx * rAnkle, ankleY + ny * rAnkle)
        legPath.lineTo(ankleX - nx * rAnkle, ankleY - ny * rAnkle)
        legPath.quadTo(midX - nx * rKnee, midY - ny * rKnee, hipX - nx * rHip, hipY - ny * rHip)
        legPath.close()

        fillPaint.shader = null
        fillPaint.color = Palette.CHARCOAL_BASE
        c.drawPath(legPath, fillPaint)

        if (showDetail) {
            strokePaint.color = Palette.CHARCOAL_MID
            strokePaint.strokeWidth = 1.6f
            c.drawLine(hipX + nx * 0.6f, hipY + ny * 0.6f, ankleX + nx * 0.4f, ankleY + ny * 0.4f, strokePaint)
        }

        // Open-hip contour along outer & inner leg edges (no cut-line across hip!)
        armEdgePath.reset()
        armEdgePath.moveTo(hipX + nx * rHip, hipY + ny * rHip)
        armEdgePath.quadTo(midX + nx * rKnee, midY + ny * rKnee, ankleX + nx * rAnkle, ankleY + ny * rAnkle)
        armEdgePath.moveTo(ankleX - nx * rAnkle, ankleY - ny * rAnkle)
        armEdgePath.quadTo(midX - nx * rKnee, midY - ny * rKnee, hipX - nx * rHip, hipY - ny * rHip)
        strokePaint.color = Palette.EDGE_SUBTLE
        strokePaint.strokeWidth = 0.8f
        c.drawPath(armEdgePath, strokePaint)
    }

    /**
     * Draws a continuous tapered anatomical sleeve + stylized tactical glove using
     * analytical 2-bone IK (deltoid shoulder root -> tapered bicep -> folded elbow ->
     * tapered forearm -> stylized glove silhouette). Open-shoulder contour prevents
     * overlapping circles or cut lines at the torso junction.
     */
    private fun drawArticulatedArm(
        c: Canvas,
        sprites: Stage1OperatorSpriteCache.Bundle,
        sx: Float,
        sy: Float,
        hx: Float,
        hy: Float,
        bendSign: Float,
        isLeft: Boolean,
        weaponRotDeg: Float,
        gripAlignBlend: Float,
        showDetail: Boolean
    ) {
        val rawReach = hypot(hx - sx, hy - sy)
        val upperLen = if (isLeft) 9.4f else 8.2f
        val foreLen = if (isLeft) max(8.8f, rawReach * 0.68f) else 7.6f
        solveElbowIk(sx, sy, hx, hy, upperLen, foreLen, bendSign)
        val ex = ikElbowX
        val ey = ikElbowY

        val ux = ex - sx
        val uy = ey - sy
        val ulen = hypot(ux, uy).coerceAtLeast(0.5f)
        val udx = ux / ulen
        val udy = uy / ulen
        val unx = -udy
        val uny = udx

        val fx = hx - ex
        val fy = hy - ey
        val flen = hypot(fx, fy).coerceAtLeast(0.5f)
        val fdx = fx / flen
        val fdy = fy / flen
        val fnx = -fdy
        val fny = fdx

        // Smooth bisector normal at elbow
        val bx = unx + fnx
        val by = uny + fny
        val blen = hypot(bx, by)
        val enx = if (blen > 0.1f) bx / blen else fnx
        val eny = if (blen > 0.1f) by / blen else fny

        val rS = 4.45f
        val rB = 3.55f
        val rE = 3.05f
        val rF = 2.65f
        val rW = 2.15f

        val wristX = hx - fdx * 2.2f
        val wristY = hy - fdy * 2.2f
        val uMidX = sx + udx * (ulen * 0.44f)
        val uMidY = sy + udy * (ulen * 0.44f)
        val fMidX = ex + fdx * (flen * 0.52f)
        val fMidY = ey + fdy * (flen * 0.52f)

        // Tangent-continuous elbow transition anchors eliminate polygonal miter corners at the bend
        val eSpanU = min(2.6f, ulen * 0.34f)
        val eSpanF = min(2.6f, flen * 0.34f)
        val ePreOutX = ex - udx * eSpanU + unx * rE
        val ePreOutY = ey - udy * eSpanU + uny * rE
        val ePostOutX = ex + fdx * eSpanF + fnx * rE
        val ePostOutY = ey + fdy * eSpanF + fny * rE
        val eApexOutX = ex + enx * (rE * 1.18f)
        val eApexOutY = ey + eny * (rE * 1.18f)

        val rEi = rE * 0.90f
        val ePreInX = ex - udx * eSpanU - unx * rEi
        val ePreInY = ey - udy * eSpanU - uny * rEi
        val ePostInX = ex + fdx * eSpanF - fnx * rEi
        val ePostInY = ey + fdy * eSpanF - fny * rEi
        val eApexInX = ex - enx * (rEi * 0.96f)
        val eApexInY = ey - eny * (rEi * 0.96f)

        // Rounded deltoid shoulder bell root overlapping cleanly into torso pocket
        val sOutX = sx + unx * rS
        val sOutY = sy + uny * rS
        val sInX = sx - unx * (rS * 0.88f)
        val sInY = sy - uny * (rS * 0.88f)
        val sCapX = sx - udx * 2.6f
        val sCapY = sy - udy * 2.6f

        armPath.reset()
        armPath.moveTo(sOutX, sOutY)
        armPath.quadTo(uMidX + unx * rB, uMidY + uny * rB, ePreOutX, ePreOutY)
        armPath.quadTo(eApexOutX, eApexOutY, ePostOutX, ePostOutY)
        armPath.quadTo(fMidX + fnx * rF, fMidY + fny * rF, wristX + fnx * rW, wristY + fny * rW)
        armPath.lineTo(wristX - fnx * rW, wristY - fny * rW)
        armPath.quadTo(fMidX - fnx * rF, fMidY - fny * rF, ePostInX, ePostInY)
        armPath.quadTo(eApexInX, eApexInY, ePreInX, ePreInY)
        armPath.quadTo(uMidX - unx * (rB * 0.92f), uMidY - uny * (rB * 0.92f), sInX, sInY)
        armPath.quadTo(sCapX, sCapY, sOutX, sOutY)
        armPath.close()

        // Smooth sleeve shading flowing continuously from torso charcoal into sunlit forearm
        val armDx = wristX - sx
        val armDy = wristY - sy
        val armSpan = hypot(armDx, armDy).coerceAtLeast(1f)
        val armAngDeg = atan2(armDy, armDx) * RAD_TO_DEG
        shaderMatrix.reset()
        shaderMatrix.setScale(armSpan, 1f)
        shaderMatrix.postRotate(armAngDeg)
        shaderMatrix.postTranslate(sx, sy)
        sleeveShadeGrad.setLocalMatrix(shaderMatrix)
        fillPaint.alpha = 255
        fillPaint.shader = sleeveShadeGrad
        c.drawPath(armPath, fillPaint)
        fillPaint.shader = null

        if (showDetail) {
            c.save()
            c.clipPath(armPath)
            // Soft upper sleeve highlight ridge following the natural arm bend
            armHighlightPath.reset()
            armHighlightPath.moveTo(sx + 0.2f, sy - 0.8f)
            armHighlightPath.quadTo(ex + enx * 0.6f, ey + eny * 0.6f - 0.4f, wristX, wristY - 0.4f)
            strokePaint.color = 0x3C92A3B6
            strokePaint.strokeWidth = 1.35f
            c.drawPath(armHighlightPath, strokePaint)

            // Subtle curved fabric drape folds at inner elbow crease
            strokePaint.color = 0x42101418
            strokePaint.strokeWidth = 0.75f
            armHighlightPath.reset()
            armHighlightPath.moveTo(ex - enx * 1.4f - udx * 0.9f, ey - eny * 1.4f - udy * 0.9f)
            armHighlightPath.quadTo(ex - udx * 0.2f, ey - udy * 0.2f, ex + enx * 1.4f, ey + eny * 1.4f)
            c.drawPath(armHighlightPath, strokePaint)
            armHighlightPath.reset()
            armHighlightPath.moveTo(ex - enx * 1.2f + fdx * 1.0f, ey - eny * 1.2f + fdy * 1.0f)
            armHighlightPath.quadTo(ex + fdx * 0.6f, ey + fdy * 0.6f, ex + enx * 1.1f + fdx * 0.9f, ey + eny * 1.1f + fdy * 0.9f)
            c.drawPath(armHighlightPath, strokePaint)
            c.restore()
        }

        // Open-shoulder contour: wrap deltoid back-curve smoothly into outer sleeve without cutting across torso!
        armEdgePath.reset()
        armEdgePath.moveTo((sCapX + sOutX) * 0.5f, (sCapY + sOutY) * 0.5f)
        armEdgePath.quadTo(sOutX, sOutY, (sOutX + uMidX + unx * rB) * 0.5f, (sOutY + uMidY + uny * rB) * 0.5f)
        armEdgePath.quadTo(uMidX + unx * rB, uMidY + uny * rB, ePreOutX, ePreOutY)
        armEdgePath.quadTo(eApexOutX, eApexOutY, ePostOutX, ePostOutY)
        armEdgePath.quadTo(fMidX + fnx * rF, fMidY + fny * rF, wristX + fnx * rW, wristY + fny * rW)
        armEdgePath.moveTo(wristX - fnx * rW, wristY - fny * rW)
        armEdgePath.quadTo(fMidX - fnx * rF, fMidY - fny * rF, ePostInX, ePostInY)
        armEdgePath.quadTo(eApexInX, eApexInY, ePreInX, ePreInY)
        armEdgePath.quadTo(uMidX - unx * (rB * 0.92f), uMidY - uny * (rB * 0.92f), sInX, sInY)
        strokePaint.color = Palette.EDGE_SUBTLE
        strokePaint.strokeWidth = 0.8f
        c.drawPath(armEdgePath, strokePaint)

        // Stylized sculpted left/right tactical glove silhouette aligned with forearm & weapon grip
        val foreDeg = atan2(fy, fx) * RAD_TO_DEG
        val gloveDeg = foreDeg + shortestAngleDeg(foreDeg, weaponRotDeg) * gripAlignBlend
        c.save()
        c.translate(hx, hy)
        c.rotate(gloveDeg)
        drawSprite(c, if (isLeft) sprites.gloveLeft else sprites.gloveRight, bitmapPaint)
        c.restore()
    }

    private fun solveElbowIk(
        sx: Float,
        sy: Float,
        hx: Float,
        hy: Float,
        l1: Float,
        l2: Float,
        bendSign: Float
    ) {
        val dx = hx - sx
        val dy = hy - sy
        val rawDist = hypot(dx, dy).coerceAtLeast(0.01f)
        val maxReach = (l1 + l2) * 0.985f
        val minReach = abs(l1 - l2) + 0.5f
        val d = rawDist.coerceIn(minReach, maxReach)

        val baseAngle = atan2(dy, dx)
        val cosAngle = ((l1 * l1 + d * d - l2 * l2) / (2f * l1 * d)).coerceIn(-1f, 1f)
        val offsetAngle = acos(cosAngle) * bendSign
        val shoulderAngle = baseAngle + offsetAngle
        ikElbowX = sx + cos(shoulderAngle) * l1
        ikElbowY = sy + sin(shoulderAngle) * l1
    }

    private fun drawStatusEffects(
        c: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        idlePhase: Float,
        aimAngleDeg: Float,
        isDead: Boolean,
        isVictory: Boolean,
        victoryT: Float,
        overcharged: Boolean,
        collectT: Float,
        collectKind: Int,
        hurtT: Float,
        reloadProgress: Float
    ) {
        if (!isDead && overcharged) {
            val r = radius + 36f
            shaderMatrix.reset()
            shaderMatrix.setScale(r, r)
            shaderMatrix.postTranslate(cx, cy)
            overchargeAuraGrad.setLocalMatrix(shaderMatrix)
            fillPaint.shader = overchargeAuraGrad
            c.drawCircle(cx, cy, r, fillPaint)
            fillPaint.shader = null
        }

        if (!isDead && isVictory) {
            val vPulse = 0.65f + 0.35f * sin(idlePhase * 3.2f)
            val haloR = radius + 44f + vPulse * 12f
            shaderMatrix.reset()
            shaderMatrix.setScale(haloR, haloR)
            shaderMatrix.postTranslate(cx, cy)
            victoryAuraGrad.setLocalMatrix(shaderMatrix)
            fillPaint.shader = victoryAuraGrad
            fillPaint.alpha = (255 * vPulse).toInt().coerceIn(0, 255)
            c.drawCircle(cx, cy, haloR, fillPaint)
            fillPaint.alpha = 255
            fillPaint.shader = null
            strokePaint.color = (((0.72f * vPulse) * 255).toInt() shl 24) or 0x00FBBF24
            strokePaint.strokeWidth = 2.8f
            c.drawCircle(cx, cy, radius + 16f + victoryT * 24f, strokePaint)
            strokePaint.color = 0x9922C55E.toInt()
            strokePaint.strokeWidth = 2.0f
            c.drawCircle(cx, cy, radius + 25f + sin(idlePhase * 2.2f) * 5f, strokePaint)
            // Orbiting tactical brass chevrons (cohesive with operator aesthetic)
            fillPaint.color = Palette.BRASS_HI
            repeat(4) { i ->
                val ang = idlePhase * 1.9f + i * (PI.toFloat() * 0.5f)
                val ox = cx + cos(ang) * (radius + 22f + victoryT * 10f)
                val oy = cy + sin(ang) * (radius + 22f + victoryT * 10f)
                drawDiamond(c, ox, oy, 4.2f, Palette.BRASS_HI)
            }
        }

        if (!isDead && collectT > 0.01f) {
            val accent = when (collectKind) {
                1 -> emeraldArgb
                2 -> overchargeCyanArgb
                4 -> 0xFFC084FC.toInt()
                else -> laserColorArgb
            }
            val expand = 1f - collectT
            val ringR = radius + 8f + expand * 34f
            strokePaint.color = (accent and 0x00FFFFFF) or ((collectT * 0.78f * 255).toInt() shl 24)
            strokePaint.strokeWidth = 3.0f * collectT + 1f
            c.drawCircle(cx, cy, ringR, strokePaint)
            val dAlpha = ((collectT * 1.1f).coerceAtMost(1f) * 255).toInt() shl 24
            val dCol = (accent and 0x00FFFFFF) or dAlpha
            repeat(4) { i ->
                val ang = idlePhase * 3.8f + i * (PI.toFloat() * 0.5f)
                val sx = cx + cos(ang) * (radius + 12f + expand * 18f)
                val sy = cy + sin(ang) * (radius + 12f + expand * 18f)
                drawDiamond(c, sx, sy, 4.2f * collectT + 1.1f, dCol)
            }
        }

        if (!isDead && hurtT > 0.02f) {
            val arcR = radius + 9f + (1f - hurtT) * 13f
            strokePaint.color = (crimsonArgb and 0x00FFFFFF) or ((hurtT * 0.85f * 255).toInt() shl 24)
            strokePaint.strokeWidth = 3.6f * hurtT + 1f
            rect.set(cx - arcR, cy - arcR, cx + arcR, cy + arcR)
            c.drawArc(rect, aimAngleDeg + 110f, 140f, false, strokePaint)
        }

        if (reloadProgress >= 0f) {
            val ringR = radius + 14f
            strokePaint.color = darkRingBgArgb
            strokePaint.strokeWidth = 4.2f
            c.drawCircle(cx, cy, ringR, strokePaint)
            strokePaint.color = laserColorArgb
            strokePaint.strokeWidth = 4.2f
            rect.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR)
            c.drawArc(rect, -90f, 360f * reloadProgress, false, strokePaint)
        }
    }

    private fun drawDiamond(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        tmpPath.reset()
        tmpPath.moveTo(cx, cy - r)
        tmpPath.lineTo(cx + r * 0.78f, cy)
        tmpPath.lineTo(cx, cy + r)
        tmpPath.lineTo(cx - r * 0.78f, cy)
        tmpPath.close()
        fillPaint.color = color
        c.drawPath(tmpPath, fillPaint)
    }

    internal fun operatorWeaponMuzzleOffset(weapon: WeaponType): Float = when (weapon) {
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

    private fun drawCachedWeapon(
        c: Canvas,
        sprites: Stage1OperatorSpriteCache.Bundle,
        weapon: WeaponType,
        overcharged: Boolean
    ) {
        val layer = sprites.weapons[weapon]
        if (layer != null) {
            drawSprite(c, layer, bitmapPaint)
        }
        if (overcharged) {
            val accentX = when (weapon) {
                WeaponType.PISTOL, WeaponType.REVOLVER -> 19.8f
                WeaponType.BARRETT_M82 -> 14.5f
                WeaponType.RPG7 -> 30.6f
                WeaponType.MINIGUN -> 29.6f
                else -> 8.8f
            }
            fillPaint.shader = null
            fillPaint.color = overchargeCyanArgb
            c.drawCircle(accentX, 0f, 1.35f, fillPaint)
        }
    }

    private fun drawSprite(c: Canvas, layer: SpriteLayer, paint: Paint) {
        rect.set(
            layer.worldLeft,
            layer.worldTop,
            layer.worldLeft + layer.worldWidth,
            layer.worldTop + layer.worldHeight
        )
        c.drawBitmap(layer.bitmap, null, rect, paint)
    }

    private fun presetTier(preset: GraphicsPreset, engine: GameEngine): Int {
        val base = when (preset) {
            GraphicsPreset.LOW -> 0
            GraphicsPreset.MEDIUM -> 1
            GraphicsPreset.HIGH -> 2
            GraphicsPreset.ULTRA -> 3
        }
        return if (!engine.adaptiveProfile.allowCloudShadows && base > 1) base - 1 else base
    }

    private fun shortestAngleDelta(from: Float, to: Float): Float {
        var diff = (to - from) % TWO_PI
        if (diff > PI.toFloat()) diff -= TWO_PI
        if (diff < -PI.toFloat()) diff += TWO_PI
        return diff
    }

    private fun shortestAngleDeg(fromDeg: Float, toDeg: Float): Float {
        var diff = (toDeg - fromDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }
}
