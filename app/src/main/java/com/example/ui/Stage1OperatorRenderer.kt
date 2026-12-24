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
    // Tight umbra directly anchors boots/hips so enlarged operator never looks floating.
    private const val SHADOW_UMBRA_X = 2.4f
    private const val SHADOW_UMBRA_Y = 3.0f
    private const val SHADOW_PENUMBRA_X = 5.4f
    private const val SHADOW_PENUMBRA_Y = 6.8f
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
            val muzzleDist = (5.0f + operatorWeaponMuzzleOffset(p.weapon)) * visualScale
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
        val gunRecoilX = 5.0f - (p.recoilOffset * 0.65f + shootKick * 3.8f) * (1f - reloadBlend * 0.72f) - reloadTuckKick
        val weaponMountY = 10.6f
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
            val muzzleLen = operatorWeaponMuzzleOffset(p.weapon)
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
        val hemFlutter = if (isDead) 0f else sin(p.idlePhase * 2.2f) * (0.9f + moveBlend * 1.4f)
        val hemLagX = if (isDead) -deathT * 2f else -(moveBlend * 1.8f + (if (isDashing) 3.8f else 0f) + shootKick * 0.8f)
        val hemRot = if (isDead) deathT * 6f else (walkCycle * 3.8f * moveBlend + hemFlutter + turnLagDeg * 0.65f)
        canvas.save()
        canvas.translate(hemLagX, hemFlutter * 0.45f)
        canvas.rotate(hemRot)
        drawSprite(canvas, sprites.jacketHem, bitmapPaint)
        canvas.restore()

        // Layer 8b: Compact tactical backpack (secondary bounce, sway & turn drag)
        val packLagX = if (isDead) -deathT * 1.5f else -1.5f - (moveBlend * 1.45f + (if (isDashing) 2.6f else 0f) + shootKick * 1.1f - idleBreath * 0.35f * (1f - moveBlend))
        val packSwayY = if (isDead) 0f else (walkCounter * 0.95f * moveBlend + idleSway * 0.25f * (1f - moveBlend))
        val packRot = if (isDead) deathT * 5f else (walkCycle * 2.4f * moveBlend + turnLagDeg * 0.72f)
        // Shoulder anchor bridging straps so ZERO gap ever appears during secondary sway
        fillPaint.color = Palette.BROWN_DEEP
        canvas.drawRect(-12.5f, -9.2f, -3.5f, -6.0f, fillPaint)
        canvas.drawRect(-12.5f, 6.0f, -3.5f, 9.2f, fillPaint)
        canvas.save()
        canvas.translate(packLagX, packSwayY)
        canvas.rotate(packRot)
        drawSprite(canvas, sprites.backpack, bitmapPaint)
        canvas.restore()

        // Layer 8c: Sculpted charcoal field jacket, olive plate carrier & warm-brown shemagh
        drawSprite(canvas, sprites.torso, bitmapPaint)

        // Subtle hurt/hit flash rim on torso
        if (hurtT > 0.1f) {
            strokePaint.color = (crimsonArgb and 0x00FFFFFF) or ((hurtT * 0.85f * 255).toInt() shl 24)
            strokePaint.strokeWidth = 2.0f
            rect.set(-10.5f, -19.2f, 10.8f, 19.2f)
            canvas.drawRoundRect(rect, 11f, 11f, strokePaint)
        }

        // Layer 8d: Weapon silhouette (aligned ahead of firing pocket, smoothly tucked downward/inward during reload)
        val weaponShiftX = if (isDead) deathT * 11f else -4.6f * reloadBlend
        val weaponShiftY = if (isDead) deathT * 14f else -5.4f * reloadBlend
        val weaponRotDeg = if (isDead) deathT * 36f else (-30f * reloadBlend - shootKick * 2.4f * (1f - reloadBlend))
        val weaponScale = if (isDead) 1f else (1f - 0.13f * reloadBlend)
        val weaponPivotX = gunRecoilX + weaponShiftX
        val weaponPivotY = weaponMountY + weaponShiftY
        val isTwoHanded = p.weapon != WeaponType.PISTOL && p.weapon != WeaponType.REVOLVER
        canvas.save()
        canvas.translate(weaponPivotX, weaponPivotY)
        canvas.rotate(weaponRotDeg)
        canvas.scale(weaponScale, weaponScale)
        drawDesertWeaponSilhouette(canvas, p.weapon, p.overchargeTimer > 0f && !isDead, showHighlight = tier >= 1)
        canvas.restore()

        // Layer 8e: Articulated 2-bone IK arms + armored warm-brown tactical gloves
        // Keep right firing glove locked directly onto the rotated/lowered weapon grip
        val gripRad = weaponRotDeg * (PI / 180.0).toFloat()
        val gripCos = cos(gripRad)
        val gripSin = sin(gripRad)
        val localGripX = 7.2f * weaponScale
        val rightShoulderX = 2.6f
        val rightShoulderY = 14.2f
        val rightHandX = if (isDead) 5f + deathT * 6f else weaponPivotX + localGripX * gripCos
        val rightHandY = if (isDead) 20f + deathT * 8f else weaponPivotY + localGripX * gripSin
        drawArticulatedArm(
            c = canvas,
            sprites = sprites,
            sx = rightShoulderX,
            sy = rightShoulderY,
            hx = rightHandX,
            hy = rightHandY,
            bendSign = 1f,
            showDetail = tier >= 1
        )

        val leftShoulderX = 3.2f
        val leftShoulderY = -13.6f
        val normalSupportX = (if (isTwoHanded) 13.8f else 8.6f) * weaponScale
        val normalSupportY = if (isTwoHanded) -2.4f else -2.8f
        val forendX = weaponPivotX + normalSupportX * gripCos - normalSupportY * gripSin
        val forendY = weaponPivotY + normalSupportX * gripSin + normalSupportY * gripCos
        val magwellX = weaponPivotX + (10.5f * weaponScale) * gripCos
        val magwellY = weaponPivotY + (10.5f * weaponScale) * gripSin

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

        drawArticulatedArm(
            c = canvas,
            sprites = sprites,
            sx = leftShoulderX,
            sy = leftShoulderY,
            hx = leftHandX,
            hy = leftHandY,
            bendSign = -1f,
            showDetail = tier >= 1
        )

        // Layer 8f: Head, tactical field cap/helmet, amber brow goggles & comms headset
        // Scaled to 0.78x so shoulders, olive plate carrier, leather straps & shemagh collar read cleanly!
        val headScale = 0.78f
        val headTiltDeg = when {
            isDead -> -deathT * 24f
            collectT > 0.05f -> collectArc * 8f
            hurtT > 0.05f -> -hurtImpulse * 12f
            else -> (idleSway * 2.5f * (1f - moveBlend) + walkCycle * 1.8f * moveBlend - turnLagDeg * 0.35f - shootKick * 3.2f - reloadBlend * 8.5f)
        }
        val headShiftX = if (isDead) {
            -deathT * 2.0f
        } else {
            1.2f - hurtImpulse * 1.6f - shootKick * 0.8f + reloadBlend * 0.75f + idleBreath * 0.3f * (1f - moveBlend)
        }
        canvas.save()
        canvas.translate(headShiftX, 0f)
        canvas.rotate(headTiltDeg)
        canvas.scale(headScale, headScale)
        drawSprite(canvas, sprites.head, bitmapPaint)
        canvas.restore()

        // Layer 8g: World-locked desert sun subtle directional shading strictly clipped to torso contour (HIGH/ULTRA)
        if (tier >= 2) {
            val localSunAngle = WORLD_SUN_LIGHT_ANGLE_RAD - (torsoHeading + torsoTwistDeg * (PI / 180.0).toFloat())
            canvas.save()
            tmpPath.reset()
            rect.set(-10.2f, -17.6f, 10.4f, 17.6f)
            tmpPath.addRoundRect(rect, 10.5f, 10.5f, Path.Direction.CW)
            canvas.clipPath(tmpPath)
            shaderMatrix.reset()
            shaderMatrix.setScale(16f, 16f)
            shaderMatrix.postRotate(localSunAngle * RAD_TO_DEG)
            sunShadeGrad.setLocalMatrix(shaderMatrix)
            fillPaint.shader = sunShadeGrad
            canvas.drawRect(-12f, -19f, 12f, 19f, fillPaint)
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
            rect.set(-10.5f, -18.5f, 10.8f, 18.5f)
            canvas.drawRoundRect(rect, 10.5f, 10.5f, fillPaint)
        }

        // Layer 8i: Stylized multi-jet tactical muzzle flash & fading barrel wisp (aligned with weapon barrel)
        if (!isDead) {
            val muzzleLocalX = operatorWeaponMuzzleOffset(p.weapon)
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
        val leftStride = if (isDead) 5f + deathT * 5f else (walkCycle * 9.8f * moveBlend) + 2.2f * (1f - moveBlend)
        val rightStride = if (isDead) -4f - deathT * 4f else (-walkCycle * 9.8f * moveBlend) - 2.2f * (1f - moveBlend)
        val leftY = if (isDead) -10.5f - deathT * 4.5f else -8.8f
        val rightY = if (isDead) 8.5f + deathT * 5.0f else 8.8f

        val leftLift = if (isDead) 0f else moveBlend * max(0f, walkCounter)
        val rightLift = if (isDead) 0f else moveBlend * max(0f, -walkCounter)

        // Draw boots beneath trouser ankles
        drawBootAt(c, sprites.bootLeft, leftStride, leftY, leftLift)
        drawBootAt(c, sprites.bootRight, rightStride, rightY, rightLift)

        // Continuous charcoal trouser leg capsules from hip socket directly into ankle (zero gaps!)
        drawTrouserLeg(c, hipX = -1.5f, hipY = -7.0f, ankleX = leftStride - 1.5f, ankleY = leftY, showDetail = showDetail)
        drawTrouserLeg(c, hipX = -1.5f, hipY = 7.0f, ankleX = rightStride - 1.5f, ankleY = rightY, showDetail = showDetail)
    }

    private fun drawBootAt(c: Canvas, boot: SpriteLayer, x: Float, y: Float, lift: Float) {
        val scale = 1f + lift * 0.12f
        // Grounded boot contact shadow right beneath sole to prevent any floating illusion
        fillPaint.shader = null
        fillPaint.color = 0x52100B06
        rect.set(x - 6.2f + lift * 1.4f, y - 3.6f + lift * 1.6f, x + 6.4f + lift * 1.4f, y + 4.4f + lift * 1.6f)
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
        // Outer dark silhouette seam
        strokePaint.color = Palette.OUTLINE
        strokePaint.strokeWidth = 9.4f
        c.drawLine(hipX, hipY, ankleX, ankleY, strokePaint)
        // Charcoal tactical cargo trouser fill
        strokePaint.color = Palette.CHARCOAL_BASE
        strokePaint.strokeWidth = 7.0f
        c.drawLine(hipX, hipY, ankleX, ankleY, strokePaint)
        if (showDetail) {
            // Subtle knee fold / highlight stripe
            strokePaint.color = Palette.CHARCOAL_MID
            strokePaint.strokeWidth = 2.6f
            c.drawLine(hipX, hipY - 1.0f, ankleX, ankleY - 0.8f, strokePaint)
        }
    }

    /**
     * Draws a continuous two-segment articulated arm using analytical 2-bone IK
     * (upper sleeve -> elbow bend -> forearm -> cuff -> armored glove) so arms
     * always connect solidly to both shoulder socket and weapon grip with zero gaps.
     */
    private fun drawArticulatedArm(
        c: Canvas,
        sprites: Stage1OperatorSpriteCache.Bundle,
        sx: Float,
        sy: Float,
        hx: Float,
        hy: Float,
        bendSign: Float,
        showDetail: Boolean
    ) {
        val upperLen = 8.9f
        val foreLen = 8.6f
        solveElbowIk(sx, sy, hx, hy, upperLen, foreLen, bendSign)
        val ex = ikElbowX
        val ey = ikElbowY

        // Outer dark contour for crisp arm separation against torso & terrain
        strokePaint.color = Palette.OUTLINE
        strokePaint.strokeWidth = 7.9f
        c.drawLine(sx, sy, ex, ey, strokePaint)
        c.drawLine(ex, ey, hx, hy, strokePaint)

        // Charcoal ripstop sleeve body
        strokePaint.color = Palette.CHARCOAL_BASE
        strokePaint.strokeWidth = 5.7f
        c.drawLine(sx, sy, ex, ey, strokePaint)
        strokePaint.color = Palette.CHARCOAL_MID
        strokePaint.strokeWidth = 5.2f
        c.drawLine(ex, ey, hx, hy, strokePaint)

        if (showDetail) {
            // Sleeve top ridge fold highlight
            strokePaint.color = 0x5A7E8B99
            strokePaint.strokeWidth = 1.8f
            c.drawLine(sx + 0.3f, sy - 0.8f, ex + 0.25f, ey - 0.7f, strokePaint)
            c.drawLine(ex + 0.25f, ey - 0.7f, hx, hy - 0.6f, strokePaint)

            // Warm-brown leather elbow reinforcement patch
            fillPaint.color = Palette.BROWN_BASE
            c.drawCircle(ex, ey, 2.3f, fillPaint)
            strokePaint.color = Palette.OUTLINE
            strokePaint.strokeWidth = 0.7f
            c.drawCircle(ex, ey, 2.3f, strokePaint)
        }

        // Wrist cuff strap right behind gloved hand
        val dx = hx - ex
        val dy = hy - ey
        val len = max(1f, hypot(dx, dy))
        val cuffX = hx - (dx / len) * 3.4f
        val cuffY = hy - (dy / len) * 3.4f
        fillPaint.color = Palette.BROWN_DEEP
        c.drawCircle(cuffX, cuffY, 3.2f, fillPaint)

        // Cached armored knuckle tactical glove aligned with forearm
        val foreDeg = atan2(dy, dx) * RAD_TO_DEG
        c.save()
        c.translate(hx, hy)
        c.rotate(foreDeg)
        drawSprite(c, sprites.glove, bitmapPaint)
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

    private fun drawDesertWeaponSilhouette(
        c: Canvas,
        weapon: WeaponType,
        overcharged: Boolean,
        showHighlight: Boolean
    ) {
        val gunOutline = Palette.OUTLINE
        val gunMetal = 0xFF20252A.toInt()
        val gunHighlight = 0xFF535E6B.toInt()
        val woodAccent = Palette.BROWN_MID
        val oliveTrim = Palette.OLIVE_BASE
        val trimAccent = if (overcharged) overchargeCyanArgb else Palette.BRASS_HI

        strokePaint.color = gunOutline
        strokePaint.strokeWidth = 1.6f

        when (weapon) {
            WeaponType.PISTOL -> {
                rect.set(3.5f, -2.5f, 21.5f, 2.5f)
                fillPaint.color = gunMetal
                c.drawRoundRect(rect, 1.3f, 1.3f, fillPaint)
                c.drawRoundRect(rect, 1.3f, 1.3f, strokePaint)
                if (showHighlight) {
                    fillPaint.color = gunHighlight
                    c.drawRect(6f, -1.7f, 18.5f, -0.3f, fillPaint)
                    fillPaint.color = trimAccent
                    c.drawRect(18.5f, -1.3f, 20.4f, 1.3f, fillPaint)
                }
            }
            WeaponType.REVOLVER -> {
                rect.set(4.5f, -2.3f, 22.5f, 2.3f)
                fillPaint.color = 0xFF8E969E.toInt()
                c.drawRoundRect(rect, 1.3f, 1.3f, fillPaint)
                c.drawRoundRect(rect, 1.3f, 1.3f, strokePaint)
                fillPaint.color = 0xFF3A4149.toInt()
                c.drawCircle(9.5f, 0f, 3.0f, fillPaint)
                if (showHighlight) {
                    fillPaint.color = 0xFFD4DBE2.toInt()
                    c.drawRect(13f, -1.2f, 21.5f, 0.2f, fillPaint)
                }
            }
            WeaponType.UZI, WeaponType.MP5, WeaponType.P90 -> {
                rect.set(0f, -3.2f, 25.5f, 3.2f)
                fillPaint.color = gunMetal
                c.drawRoundRect(rect, 1.6f, 1.6f, fillPaint)
                c.drawRoundRect(rect, 1.6f, 1.6f, strokePaint)
                fillPaint.color = oliveTrim
                c.drawRect(8f, -1.8f, 14f, 1.8f, fillPaint)
                if (showHighlight) {
                    fillPaint.color = gunHighlight
                    c.drawRect(3.5f, -2.3f, 21.5f, -1.0f, fillPaint)
                }
            }
            WeaponType.REMINGTON_870, WeaponType.SPAS_12 -> {
                rect.set(-4f, -3.0f, 7f, 3.0f)
                fillPaint.color = woodAccent
                c.drawRoundRect(rect, 1.8f, 1.8f, fillPaint)
                rect.set(4f, -3.2f, 32f, 3.2f)
                fillPaint.color = gunMetal
                c.drawRoundRect(rect, 1.6f, 1.6f, fillPaint)
                c.drawRoundRect(rect, 1.6f, 1.6f, strokePaint)
                fillPaint.color = if (weapon == WeaponType.SPAS_12) 0xFF56606B.toInt() else woodAccent
                c.drawRect(14f, -2.6f, 23f, 2.6f, fillPaint)
            }
            WeaponType.BARRETT_M82 -> {
                rect.set(-5f, -3.4f, 40f, 3.4f)
                fillPaint.color = gunMetal
                c.drawRoundRect(rect, 1.5f, 1.5f, fillPaint)
                c.drawRoundRect(rect, 1.5f, 1.5f, strokePaint)
                rect.set(7f, -4.2f, 21f, -1.2f)
                fillPaint.color = oliveTrim
                c.drawRoundRect(rect, 1.0f, 1.0f, fillPaint)
                fillPaint.color = trimAccent
                c.drawRect(37f, -4.4f, 41.5f, 4.4f, fillPaint)
            }
            WeaponType.RPG7 -> {
                rect.set(-8f, -4.0f, 30f, 4.0f)
                fillPaint.color = oliveTrim
                c.drawRoundRect(rect, 2.4f, 2.4f, fillPaint)
                c.drawRoundRect(rect, 2.4f, 2.4f, strokePaint)
                tmpPath.reset()
                tmpPath.moveTo(29f, -5.0f)
                tmpPath.lineTo(41f, 0f)
                tmpPath.lineTo(29f, 5.0f)
                tmpPath.close()
                fillPaint.color = Palette.BROWN_DEEP
                c.drawPath(tmpPath, fillPaint)
            }
            WeaponType.MINIGUN -> {
                rect.set(-2f, -5.5f, 18f, 5.5f)
                fillPaint.color = gunMetal
                c.drawRoundRect(rect, 2.6f, 2.6f, fillPaint)
                fillPaint.color = gunHighlight
                c.drawRect(16f, -4.4f, 35f, -2.2f, fillPaint)
                fillPaint.color = 0xFF333B42.toInt()
                c.drawRect(16f, -1.1f, 35f, 1.1f, fillPaint)
                fillPaint.color = gunHighlight
                c.drawRect(16f, 2.2f, 35f, 4.4f, fillPaint)
                fillPaint.color = trimAccent
                c.drawRect(28f, -4.9f, 32f, 4.9f, fillPaint)
            }
            WeaponType.M249 -> {
                rect.set(-3f, -3.9f, 33f, 3.9f)
                fillPaint.color = gunMetal
                c.drawRoundRect(rect, 1.8f, 1.8f, fillPaint)
                c.drawRoundRect(rect, 1.8f, 1.8f, strokePaint)
                fillPaint.color = oliveTrim
                c.drawRect(8f, 2.6f, 17f, 7.6f, fillPaint)
                fillPaint.color = trimAccent
                c.drawRect(10f, -1.8f, 17.5f, 1.0f, fillPaint)
            }
            WeaponType.AK47 -> {
                rect.set(-4f, -2.8f, 6.5f, 2.8f)
                fillPaint.color = woodAccent
                c.drawRoundRect(rect, 1.6f, 1.6f, fillPaint)
                rect.set(4f, -3.0f, 32f, 3.0f)
                fillPaint.color = gunMetal
                c.drawRoundRect(rect, 1.5f, 1.5f, fillPaint)
                c.drawRoundRect(rect, 1.5f, 1.5f, strokePaint)
                fillPaint.color = woodAccent
                c.drawRect(14.5f, -2.5f, 23.5f, 2.5f, fillPaint)
            }
            else -> {
                rect.set(-2f, -3.2f, 32f, 3.2f)
                fillPaint.color = gunMetal
                c.drawRoundRect(rect, 1.6f, 1.6f, fillPaint)
                c.drawRoundRect(rect, 1.6f, 1.6f, strokePaint)
                if (showHighlight) {
                    fillPaint.color = gunHighlight
                    c.drawRect(5f, -2.2f, 25f, -0.6f, fillPaint)
                }
                fillPaint.color = trimAccent
                c.drawRect(10f, -1.4f, 16.5f, 1.3f, fillPaint)
            }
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
}
