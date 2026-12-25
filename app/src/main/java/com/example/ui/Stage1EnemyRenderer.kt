package com.example.ui

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.GraphicsPreset
import com.example.game.StageMapTheme
import com.example.ui.Stage1EnemySpriteCache.Colors
import com.example.ui.Stage1EnemySpriteCache.SpriteLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure 2D 90-degree top-down enemy renderer shared as the default across all 150 campaign
 * stages and future stages.
 *
 * Uses 4x supersampled cached sprites from [Stage1EnemySpriteCache] and
 * [Stage1DesertTankSpriteCache], articulated 2-bone IK arms with shaded sleeves,
 * decoupled lower/upper body animation, smooth bounded turn-lag secondary motion,
 * deterministic 4-variant cosmetic wear, biome-harmonized ambient weathering filters,
 * subtle terrain-aware dust wisps, NW-to-SE directional lighting, and zero per-frame
 * allocations.
 */
internal object Stage1EnemyRenderer {

    private const val RAD_TO_DEG = (180.0 / PI).toFloat()
    private const val SHADOW_UMBRA_X = 2.4f
    private const val SHADOW_UMBRA_Y = 3.0f
    private const val SHADOW_PENUMBRA_X = 5.8f
    private const val SHADOW_PENUMBRA_Y = 7.4f

    // Pre-allocated Canvas primitives (zero per-frame allocations)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val tmpPath = Path()
    private val shaderMatrix = Matrix()

    // Cached effects & color filters (4 deterministic cosmetic variants per biome + hit flash)
    private val dashAuraEffect = DashPathEffect(floatArrayOf(14f, 11f), 0f)
    private val hitFlashFilter = PorterDuffColorFilter(0x52FFF5EB, PorterDuff.Mode.SRC_ATOP)
    private val variantFilters = arrayOf<PorterDuffColorFilter?>(
        null,                                                               // 0: crisp base raider
        PorterDuffColorFilter(0x28D6B88A, PorterDuff.Mode.SRC_ATOP),        // 1: warm desert sand dust
        PorterDuffColorFilter(0x2A1A181C, PorterDuff.Mode.SRC_ATOP),        // 2: dark scorch / soot wear
        PorterDuffColorFilter(0x24A85B32, PorterDuff.Mode.SRC_ATOP)         // 3: sun-bleached iron rust
    )
    // Pre-allocated biome x variant weathering filter table (zero runtime allocation)
    private val biomeVariantFilters: Array<Array<PorterDuffColorFilter?>> = Array(StageMapTheme.entries.size) { tIdx ->
        val theme = StageMapTheme.entries[tIdx]
        val baseTint = when (theme) {
            StageMapTheme.DESERT_MILITARY -> 0x00000000
            StageMapTheme.DESERT_FRONTIER -> 0x1CC87E4E
            StageMapTheme.ALIEN_JUNGLE -> 0x1A2E5E42
            StageMapTheme.INDUSTRIAL_COMPLEX -> 0x1C3A322E
            StageMapTheme.ARCTIC_RESEARCH -> 0x22C8E4F8
            StageMapTheme.RUINED_CITY -> 0x1C5A5854
            StageMapTheme.SECRET_LABORATORY -> 0x1A486C84
            StageMapTheme.MOUNTAIN_FORTRESS -> 0x1C506276
            StageMapTheme.ALIEN_DOMINION -> 0x1E52427A
            StageMapTheme.ALIEN_MOTHERSHIP -> 0x20683A4E
        }
        if (theme == StageMapTheme.DESERT_MILITARY) {
            variantFilters
        } else {
            Array(4) { v ->
                when (v) {
                    0 -> PorterDuffColorFilter(baseTint, PorterDuff.Mode.SRC_ATOP)
                    1 -> {
                        val a = ((baseTint ushr 24) + 0x10).coerceAtMost(0x34)
                        PorterDuffColorFilter((a shl 24) or (baseTint and 0x00FFFFFF), PorterDuff.Mode.SRC_ATOP)
                    }
                    2 -> PorterDuffColorFilter(0x2815171C, PorterDuff.Mode.SRC_ATOP) // soot / shadow wear
                    else -> {
                        val rgb = when (theme) {
                            StageMapTheme.ARCTIC_RESEARCH -> 0xE2F2FF
                            StageMapTheme.ALIEN_JUNGLE -> 0x5C8558
                            StageMapTheme.ALIEN_DOMINION -> 0x7A62B8
                            StageMapTheme.ALIEN_MOTHERSHIP -> 0xA85872
                            else -> 0x9E6B48
                        }
                        PorterDuffColorFilter(0x1E000000 or rgb, PorterDuff.Mode.SRC_ATOP)
                    }
                }
            }
        }
    }

    private fun biomeFilterFor(theme: StageMapTheme, variant: Int): PorterDuffColorFilter? =
        biomeVariantFilters[theme.ordinal][variant and 3]

    private val variantTreadColors = intArrayOf(
        0xFF202220.toInt(), 0xFF2B2721.toInt(), 0xFF18191B.toInt(), 0xFF29201D.toInt()
    )
    private val variantDustColors = intArrayOf(
        0xFFCFB48A.toInt(), 0xFFD9BE93.toInt(), 0xFFB89E79.toInt(), 0xFFCBA67E.toInt()
    )

    private fun dustColorFor(theme: StageMapTheme, variant: Int): Int = when (theme) {
        StageMapTheme.DESERT_MILITARY -> variantDustColors[variant]
        StageMapTheme.DESERT_FRONTIER -> 0xFFB8835B.toInt()
        StageMapTheme.ALIEN_JUNGLE -> 0xFF4A6B52.toInt()
        StageMapTheme.INDUSTRIAL_COMPLEX -> 0xFF5A524D.toInt()
        StageMapTheme.ARCTIC_RESEARCH -> 0xFFDCEBF5.toInt()
        StageMapTheme.RUINED_CITY -> 0xFF7D7872.toInt()
        StageMapTheme.SECRET_LABORATORY -> 0xFF6B8494.toInt()
        StageMapTheme.MOUNTAIN_FORTRESS -> 0xFF728091.toInt()
        StageMapTheme.ALIEN_DOMINION -> 0xFF5F5685.toInt()
        StageMapTheme.ALIEN_MOTHERSHIP -> 0xFF6E4C5C.toInt()
    }

    // Cached unit-space gradients positioned via shaderMatrix
    private val sniperBeamGrad = LinearGradient(
        0f, 0f, 1f, 0f,
        intArrayOf(0xD8FF2E63.toInt(), 0x99FF1E42.toInt(), 0x10FF1E42),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP
    )
    private val muzzleAmberGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xCCFDE047.toInt(), 0x66F97316, 0x00000000),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP
    )
    private val muzzleOrangeGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xCCFB923C.toInt(), 0x77EA580C, 0x00000000),
        floatArrayOf(0f, 0.50f, 1f),
        Shader.TileMode.CLAMP
    )
    private val bomberGlowGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x66EF4444, 0x26FACC15, 0x00000000),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    private val bossAuraL2Grad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x46F97316, 0x1CF97316, 0x00000000),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    private val bossAuraL3Grad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x52EF4444, 0x22DC2626, 0x00000000),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    private val droneScanGrad = LinearGradient(
        0f, 0f, 1f, 0f,
        intArrayOf(0x44FF3048, 0x18FF3048, 0x00000000),
        floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP
    )
    private val bounceAmberGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x40FBBF24, 0x00000000),
        null, Shader.TileMode.CLAMP
    )
    private val mortarSmokeGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xD8EFE2CA.toInt(), 0x82D8C7A8.toInt(), 0x00D8C7A8),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )

    private val muzzleCrimsonGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xD8FF3864.toInt(), 0x72E11D48, 0x00000000),
        floatArrayOf(0f, 0.50f, 1f),
        Shader.TileMode.CLAMP
    )

    // Pre-allocated IK result coordinates
    private var ikElbowX = 0f
    private var ikElbowY = 0f

    // Bounded 64-slot cosmetic firing recoil & smooth turn-lag ring (zero per-frame heap allocations)
    private const val RECOIL_SLOTS = 64
    private const val ENEMY_RECOIL_DURATION = 0.22f
    private const val TANK_RECOIL_DURATION = 0.28f
    private val recoilIds = IntArray(RECOIL_SLOTS) { -1 }
    private val recoilStartTime = FloatArray(RECOIL_SLOTS) { -1f }
    private val recoilLastFlash = FloatArray(RECOIL_SLOTS)
    private val recoilLastSeen = FloatArray(RECOIL_SLOTS)
    private val lastAimAngles = FloatArray(RECOIL_SLOTS)
    private val smoothTurnLagDeg = FloatArray(RECOIL_SLOTS)

    fun clearCache() {
        Stage1EnemySpriteCache.clearCache()
        Stage1DesertTankSpriteCache.clearCache()
        SciFiEnemySpriteCache.clearCache()
        resetVisualMotion()
    }

    /** Reset bounded enemy firing recoil & turn-lag history (used by deterministic screenshot tests). */
    fun resetVisualMotion() {
        for (i in 0 until RECOIL_SLOTS) {
            recoilIds[i] = -1
            recoilStartTime[i] = -1f
            recoilLastFlash[i] = 0f
            recoilLastSeen[i] = -1f
            lastAimAngles[i] = 0f
            smoothTurnLagDeg[i] = 0f
        }
    }

    private fun sampleTurnLagDeg(e: EnemyEntity, worldTime: Float): Float {
        var slot = (e.id and (RECOIL_SLOTS - 1))
        for (probe in 0 until 4) {
            val idx = (slot + probe) and (RECOIL_SLOTS - 1)
            if (recoilIds[idx] == e.id || recoilIds[idx] == -1 || worldTime - recoilLastSeen[idx] > 1.5f) {
                slot = idx
                break
            }
        }
        val dt = (worldTime - recoilLastSeen[slot]).coerceIn(0f, 0.25f)
        if (recoilIds[slot] != e.id || worldTime < recoilLastSeen[slot] || worldTime - recoilLastSeen[slot] > 0.5f) {
            lastAimAngles[slot] = e.aimAngle
            smoothTurnLagDeg[slot] = 0f
            return 0f
        }
        var dAngle = (e.aimAngle - lastAimAngles[slot])
        while (dAngle > PI.toFloat()) dAngle -= (2.0 * PI).toFloat()
        while (dAngle < -PI.toFloat()) dAngle += (2.0 * PI).toFloat()
        lastAimAngles[slot] = e.aimAngle
        val targetLag = (-dAngle * RAD_TO_DEG * 1.4f).coerceIn(-10f, 10f)
        val alpha = (dt * 12f).coerceIn(0.08f, 1f)
        val blended = smoothTurnLagDeg[slot] + (targetLag - smoothTurnLagDeg[slot]) * alpha
        smoothTurnLagDeg[slot] = blended * (1f - (dt * 5.5f).coerceIn(0f, 0.65f))
        return smoothTurnLagDeg[slot]
    }

    private fun sampleEnemyRecoilAndFlash(
        e: EnemyEntity,
        worldTime: Float,
        flashMax: Float,
        recoilDuration: Float
    ): Pair<Float, Float> {
        val flashRatio = if (e.muzzleFlashTimer > 0f) {
            (e.muzzleFlashTimer / flashMax).coerceIn(0.18f, 1f)
        } else 0f

        var slot = (e.id and (RECOIL_SLOTS - 1))
        var chosen = slot
        for (probe in 0 until 4) {
            val idx = (slot + probe) and (RECOIL_SLOTS - 1)
            if (recoilIds[idx] == e.id || recoilIds[idx] == -1 || worldTime - recoilLastSeen[idx] > 1.5f) {
                chosen = idx
                break
            }
        }
        slot = chosen
        if (recoilIds[slot] != e.id || worldTime < recoilLastSeen[slot] || worldTime - recoilLastSeen[slot] > 0.5f) {
            recoilIds[slot] = e.id
            recoilStartTime[slot] = if (e.muzzleFlashTimer > 0f) worldTime else -1f
            recoilLastFlash[slot] = e.muzzleFlashTimer
        } else if (e.muzzleFlashTimer > 0f && e.muzzleFlashTimer > recoilLastFlash[slot] + 0.012f) {
            recoilStartTime[slot] = worldTime
        }
        recoilLastFlash[slot] = e.muzzleFlashTimer
        recoilLastSeen[slot] = worldTime

        val startT = recoilStartTime[slot]
        val decayRecoil = if (startT >= 0f) {
            val age = (worldTime - startT).coerceAtLeast(0f)
            if (age < recoilDuration) {
                val u = 1f - age / recoilDuration
                u * u
            } else 0f
        } else 0f

        val recoilStrength = kotlin.math.max(flashRatio, decayRecoil).coerceIn(0f, 1f)
        return recoilStrength to flashRatio
    }

    /** Deterministic 0..3 cosmetic variant derived from stable enemy ID. */
    fun cosmeticVariant(enemyId: Int): Int = ((enemyId * 2654435761L) ushr 28).toInt() and 3

    /**
     * Collision-aligned Stage 1 visual scale calibrated against the enlarged 1.30x player
     * (player shoulder span ~66 world units) while keeping footprints matched to [EnemyKind.radius].
     */
    fun visualScaleFor(kind: EnemyKind): Float = when (kind) {
        EnemyKind.RIFLEMAN -> 1.54f
        EnemyKind.FLANKER -> 1.38f
        EnemyKind.SNIPER -> 1.50f
        EnemyKind.BOMBER -> 1.48f
        EnemyKind.PYRO -> 1.58f
        EnemyKind.MORTAR -> 1.60f
        EnemyKind.ROCKETEER -> 1.64f
        EnemyKind.HEAVY -> 1.74f
        EnemyKind.SHIELD_CAPTAIN -> 1.72f
        EnemyKind.DRONE -> 1.30f
        EnemyKind.PULSE -> 1.56f
        EnemyKind.ORB -> 1.52f
        EnemyKind.SPARK -> 1.48f
        EnemyKind.GLYPH -> 1.54f
        EnemyKind.MIST -> 1.60f
        EnemyKind.BOUNCE -> 1.50f
        EnemyKind.ARC -> 1.50f
        EnemyKind.SPLIT -> 1.54f
        EnemyKind.WISP -> 1.44f
        EnemyKind.NOVA -> 1.70f
        EnemyKind.BOSS_L1 -> 1.18f
        EnemyKind.BOSS_L2 -> 1.32f
        EnemyKind.BOSS_L3 -> 1.48f
    }

    fun drawStage1Enemy(
        canvas: Canvas,
        e: EnemyEntity,
        worldTime: Float,
        graphicsPreset: GraphicsPreset,
        allowCloudShadows: Boolean = true,
        theme: StageMapTheme = StageMapTheme.DESERT_MILITARY
    ) {
        val tier = presetTier(graphicsPreset, allowCloudShadows)
        val variant = cosmeticVariant(e.id)
        if (e.kind.isBoss) {
            drawStage1TankBoss(canvas, e, worldTime, tier, variant, theme)
            return
        }

        val bundle = Stage1EnemySpriteCache.getOrBuild()
        val scale = visualScaleFor(e.kind)

        // 1. World-space unscaled telegraphs & tactical auras
        drawWorldTelegraphs(canvas, e, worldTime, scale, tier)

        // 2. Drone uses its own hovering quad-rotor renderer
        if (e.kind == EnemyKind.DRONE) {
            drawStage1Drone(canvas, e, worldTime, scale, tier, variant, bundle, theme)
            return
        }

        val model = if (e.kind.isSciFi) {
            SciFiEnemySpriteCache.getModels()[e.kind] ?: bundle.models.getValue(EnemyKind.RIFLEMAN)
        } else {
            bundle.models[e.kind] ?: bundle.models.getValue(EnemyKind.RIFLEMAN)
        }
        val speed = hypot(e.vx, e.vy)
        val moveBlend = (speed / 72f).coerceIn(0f, 1f)
        val isHit = e.hitFlash > 0.22f

        // Per-archetype idle & stride motion profiles
        val idleBreath = sin(worldTime * 2.15f + e.id * 1.37f)
        val strideSin = sin(e.walkPhase)
        val strideCos = cos(e.walkPhase)
        val walkBob = abs(strideSin) * moveBlend

        // Normalized cosmetic flash + smooth 220ms body recoil & recovery + turning lag
        val turnLagDeg = sampleTurnLagDeg(e, worldTime)
        val flashMax = if (e.kind == EnemyKind.MORTAR) 0.10f else 0.08f
        val (recoilImpulse, flashRatio) = sampleEnemyRecoilAndFlash(e, worldTime, flashMax, ENEMY_RECOIL_DURATION)
        val isMortarBracing = e.kind == EnemyKind.MORTAR && e.fireTimer in 0f..0.82f
        val isMortarFiring = e.kind == EnemyKind.MORTAR && (e.fireTimer >= 3.05f || e.muzzleFlashTimer > 0f)
        val strideAmp = when {
            isMortarBracing || isMortarFiring -> 2.8f
            e.kind == EnemyKind.FLANKER -> 11.2f
            e.kind == EnemyKind.BOMBER -> 10.2f
            e.kind == EnemyKind.HEAVY || e.kind == EnemyKind.SHIELD_CAPTAIN -> 7.0f
            e.kind == EnemyKind.SNIPER -> 6.0f
            else -> 8.8f
        } * moveBlend
        val stanceHalfW = when {
            isMortarBracing -> 8.6f
            e.kind == EnemyKind.HEAVY || e.kind == EnemyKind.SHIELD_CAPTAIN -> 8.8f
            e.kind == EnemyKind.PYRO || e.kind == EnemyKind.ROCKETEER -> 7.8f
            e.kind == EnemyKind.FLANKER -> 6.2f
            else -> 7.0f
        }

        // Subtle sprint / march dust wisps beneath boots on MEDIUM+ presets
        if (tier >= 1 && moveBlend > 0.25f) {
            drawGroundDustWisps(canvas, e, worldTime, scale, variant, moveBlend, strideSin, theme)
        }

        // 3. Soft dual-layer NW->SE desert contact shadows
        if (tier >= 1) {
            drawLayer(
                canvas, bundle.shadowSoft,
                e.x + SHADOW_PENUMBRA_X * scale * 0.65f,
                e.y + SHADOW_PENUMBRA_Y * scale * 0.65f,
                scale * (0.98f + walkBob * 0.04f),
                0f,
                alpha = if (allowCloudShadows) 0xCC else 0xA8
            )
        }
        drawLayer(
            canvas, bundle.shadowCrisp,
            e.x + SHADOW_UMBRA_X * scale * 0.55f,
            e.y + SHADOW_UMBRA_Y * scale * 0.55f,
            scale * (0.94f + moveBlend * 0.06f),
            0f,
            alpha = 0xE6
        )

        // Subtle ground bounce glow on HIGH/ULTRA when firing
        if (tier >= 2 && flashRatio > 0f && e.kind != EnemyKind.SNIPER) {
            val gx = e.x + cos(e.aimAngle) * 24f * scale
            val gy = e.y + sin(e.aimAngle) * 24f * scale
            val bounceAlpha = (flashRatio * (if (tier >= 3) 96f else 62f)).toInt()
            drawRadialGrad(canvas, bounceAmberGrad, gx, gy, 22f * scale, bounceAlpha)
        }

        // 4. Lower body (decoupled along e.bodyAngle — continuous legs + cached boots)
        val bodyDeg = e.bodyAngle * RAD_TO_DEG
        val activeFilter = if (isHit) hitFlashFilter else biomeFilterFor(theme, variant)
        canvas.save()
        canvas.translate(e.x, e.y)
        canvas.scale(scale, scale)

        canvas.save()
        canvas.rotate(bodyDeg)
        val leftX = -strideSin * strideAmp
        val rightX = strideSin * strideAmp
        val leftLift = (-strideCos).coerceAtLeast(0f) * moveBlend
        val rightLift = strideCos.coerceAtLeast(0f) * moveBlend

        drawLeg(canvas, -3.5f, -stanceHalfW, leftX, -stanceHalfW, variant, isHit)
        drawLeg(canvas, -3.5f, stanceHalfW, rightX, stanceHalfW, variant, isHit)
        drawLayerFiltered(canvas, bundle.boot, leftX + 1.0f, -stanceHalfW, 1.0f + leftLift * 0.05f, 0f, activeFilter)
        drawLayerFiltered(canvas, bundle.boot, rightX + 1.0f, stanceHalfW, 1.0f + rightLift * 0.05f, 0f, activeFilter)
        canvas.restore()

        // 5. Upper body (oriented along e.aimAngle, with smooth recoil reaction & recovery)
        val aimDeg = e.aimAngle * RAD_TO_DEG
        val breathScale = 1f + idleBreath * 0.018f + walkBob * 0.025f
        val leanFwd = when {
            isMortarBracing -> 1.8f
            isMortarFiring -> -1.4f
            e.kind == EnemyKind.FLANKER -> 2.4f * moveBlend
            e.kind == EnemyKind.BOMBER -> 2.2f * moveBlend
            e.kind == EnemyKind.SHIELD_CAPTAIN -> 1.2f
            else -> 0.8f * moveBlend
        }
        val bodyTwistDeg = when (e.kind) {
            EnemyKind.FLANKER -> sin(e.walkPhase) * 4.5f * moveBlend
            EnemyKind.BOMBER -> sin(worldTime * 18f + e.id) * 2.8f
            EnemyKind.HEAVY -> sin(e.walkPhase) * 2.2f * moveBlend
            EnemyKind.MORTAR -> if (isMortarBracing) -6.5f else sin(e.walkPhase) * 2.6f * moveBlend
            else -> sin(e.walkPhase) * 3.0f * moveBlend
        } - recoilImpulse * 2.8f

        val recoilWeight = when (e.kind) {
            EnemyKind.HEAVY, EnemyKind.ROCKETEER, EnemyKind.SNIPER -> 3.1f
            EnemyKind.PYRO, EnemyKind.SHIELD_CAPTAIN -> 2.2f
            else -> 2.6f
        }
        val recoilKick = recoilImpulse * recoilWeight + (if (isMortarFiring && recoilImpulse < 0.1f) 1.8f else 0f)

        canvas.save()
        canvas.rotate(aimDeg + bodyTwistDeg)
        canvas.translate(leanFwd - recoilKick * 0.42f, 0f)

        // 5a. Secondary-motion back gear (scarf / ghillie cape / fuel tanks / mortar tube / ammo pack)
        model.backGear?.let { gear ->
            val flutter = when (e.kind) {
                EnemyKind.FLANKER -> sin(worldTime * 14f + e.id * 0.9f) * (5.5f + 5.5f * moveBlend)
                EnemyKind.SNIPER -> sin(worldTime * 5.2f + e.id * 1.1f) * (3.2f + 4.8f * moveBlend)
                EnemyKind.MORTAR -> if (isMortarBracing) 4.0f else sin(e.walkPhase) * 2.2f * moveBlend
                EnemyKind.PULSE, EnemyKind.NOVA -> sin(worldTime * 4.5f + e.id) * 3.0f
                EnemyKind.GLYPH -> sin(worldTime * 3.0f + e.id) * 6.5f
                EnemyKind.WISP -> sin(worldTime * 6.0f + e.id) * 8.0f
                EnemyKind.ORB -> sin(worldTime * 3.8f + e.id) * 5.0f
                else -> sin(e.walkPhase) * 2.4f * moveBlend
            } - recoilImpulse * 2.4f + turnLagDeg * 0.72f
            val swayY = if (e.kind == EnemyKind.SNIPER || e.kind == EnemyKind.FLANKER) 0f else sin(e.walkPhase) * 0.9f * moveBlend
            val gearShiftX = (if (isMortarFiring) -1.8f else if (isMortarBracing) 0.8f else 0f) - recoilImpulse * 0.9f
            drawLayerFiltered(canvas, gear, -0.5f + gearShiftX, swayY, breathScale, flutter, activeFilter)

            // Subtle cosmetic shell-loading glint & stylized launch flash + smoke over Mortar tube bore (-14.2, -3.2)
            if (isMortarBracing && !isHit) {
                val pulse = 0.55f + 0.45f * sin(worldTime * 14f + e.id)
                fillPaint.color = Colors.VISOR_AMBER
                fillPaint.alpha = (pulse * 220f).toInt()
                canvas.drawCircle(-14.2f + gearShiftX, -3.2f + swayY, 2.2f + pulse * 1.4f, fillPaint)
                fillPaint.alpha = 255
            } else if (isMortarFiring && !isHit) {
                val tFire = ((e.fireTimer - 3.05f) / 0.55f).coerceIn(0f, 1f)
                val puffFade = kotlin.math.max(flashRatio, tFire).coerceIn(0f, 1f)
                if (flashRatio > 0f) {
                    drawMuzzleBurst(canvas, -14.2f + gearShiftX, -3.2f + swayY, 15.5f, flashRatio, muzzleOrangeGrad, tier, rotDeg = -145f)
                } else {
                    drawRadialGrad(canvas, muzzleOrangeGrad, -14.2f + gearShiftX, -3.2f + swayY, 14.0f * puffFade, (puffFade * 195f).toInt())
                }
                drawRadialGrad(canvas, mortarSmokeGrad, -18.5f + gearShiftX, -5.8f + swayY, 10.5f + (1f - puffFade) * 6.0f, (puffFade * 215f).toInt())
                drawRadialGrad(canvas, mortarSmokeGrad, -12.0f + gearShiftX, -1.6f + swayY, 8.2f + (1f - puffFade) * 4.5f, (puffFade * 185f).toInt())
            }
        }

        // 5b. Torso layer (4x supersampled ripstop weave + armor plates + collar + AO)
        drawLayerFiltered(canvas, model.torso, 0f, 0f, breathScale, 0f, activeFilter)

        // Subtle deterministic cosmetic shoulder / vest stripe wear
        if (!isHit && variant > 0) {
            drawCosmeticWearMark(canvas, e.kind, variant, theme)
        }

        // 5c. Articulated arms, gloves & distinct archetype weapon
        drawArchetypeArmsAndWeapon(canvas, e, worldTime, recoilKick, flashRatio, bundle.glove, activeFilter, isHit, tier)

        // 5d. Helmet / head dome with emissive hostile visor facing +X (proportioned cleanly to torso)
        val headBob = idleBreath * 0.45f
        val headSwayDeg = when (e.kind) {
            EnemyKind.BOMBER -> sin(worldTime * 15f + e.id) * 4.5f
            else -> sin(worldTime * 1.6f + e.id) * 2.0f * (1f - moveBlend * 0.5f)
        } - recoilImpulse * 3.2f - turnLagDeg * 0.35f
        drawLayerFiltered(canvas, model.head, headBob - recoilKick * 0.28f, 0f, 0.84f, headSwayDeg, activeFilter)

        canvas.restore() // aim
        canvas.restore() // translate/scale

        // 6. Subtle status overlay tints (stun / burn / slow) kept clean & pure 2D
        drawStatusOverlay(canvas, e, worldTime, scale)
    }

    private fun drawWorldTelegraphs(
        canvas: Canvas,
        e: EnemyEntity,
        worldTime: Float,
        scale: Float,
        tier: Int
    ) {
        when (e.kind) {
            EnemyKind.SNIPER -> if (e.chargeTimer > 0f) {
                val cosA = cos(e.aimAngle)
                val sinA = sin(e.aimAngle)
                // Offset laser origin to match the right-hand rail rifle barrel tip (local x=39, y=5.2)
                val sx = e.x + cosA * (39.5f * scale) - sinA * (5.2f * scale)
                val sy = e.y + sinA * (39.5f * scale) + cosA * (5.2f * scale)
                val ex = sx + cosA * 760f
                val ey = sy + sinA * 760f
                val urgency = (1f - (e.chargeTimer / 0.85f)).coerceIn(0f, 1f)
                val len = hypot(ex - sx, ey - sy).coerceAtLeast(1f)
                shaderMatrix.reset()
                shaderMatrix.setScale(len, 1f)
                shaderMatrix.postRotate(e.aimAngle * RAD_TO_DEG)
                shaderMatrix.postTranslate(sx, sy)
                sniperBeamGrad.setLocalMatrix(shaderMatrix)
                strokePaint.shader = sniperBeamGrad
                strokePaint.alpha = ((0.35f + 0.65f * urgency) * 255).toInt()
                strokePaint.strokeWidth = 1.9f + urgency * 2.4f
                canvas.drawLine(sx, sy, ex, ey, strokePaint)
                strokePaint.shader = null
                strokePaint.alpha = 255

                fillPaint.color = 0xFFFF3864.toInt()
                canvas.drawCircle(sx, sy, 4.6f + urgency * 4.4f, fillPaint)
                fillPaint.color = 0xFFFFFFFF.toInt()
                canvas.drawCircle(sx, sy, 2.0f + urgency * 1.4f, fillPaint)
            }
            EnemyKind.SHIELD_CAPTAIN -> {
                val pulse = 0.72f + 0.28f * sin(e.specialTimer + worldTime * 2.4f)
                strokePaint.color = Colors.VISOR_CYAN
                strokePaint.alpha = (pulse * 52f).toInt()
                strokePaint.strokeWidth = 2.0f
                strokePaint.pathEffect = dashAuraEffect
                canvas.drawCircle(e.x, e.y, 128f, strokePaint)
                strokePaint.pathEffect = null
                strokePaint.alpha = 255
            }
            EnemyKind.BOMBER -> {
                val blink = 0.5f + 0.5f * sin(worldTime * 16f + e.id)
                val auraR = (if (tier >= 1) 34f else 28f) * (0.92f + 0.08f * blink)
                drawRadialGrad(canvas, bomberGlowGrad, e.x, e.y, auraR, ((0.36f + 0.26f * blink) * 255).toInt())
            }
            EnemyKind.PULSE -> if (e.chargeTimer > 0f) {
                val charge = (1f - e.chargeTimer / 0.72f).coerceIn(0f, 1f)
                strokePaint.pathEffect = dashAuraEffect
                strokePaint.color = SciFiEnemySpriteCache.Colors.PULSE_HI
                strokePaint.alpha = (110 + charge * 135).toInt()
                strokePaint.strokeWidth = 2.6f
                canvas.drawCircle(e.x, e.y, 44f + (1f - charge) * 44f, strokePaint)
                strokePaint.pathEffect = null
                strokePaint.alpha = 255
            }
            EnemyKind.NOVA -> if (e.chargeTimer > 0f) {
                val charge = (1f - e.chargeTimer / 1.55f).coerceIn(0f, 1f)
                strokePaint.pathEffect = dashAuraEffect
                strokePaint.color = SciFiEnemySpriteCache.Colors.NOVA_MID
                strokePaint.alpha = (90 + charge * 155).toInt()
                strokePaint.strokeWidth = 3.2f
                canvas.drawCircle(e.x, e.y, 62f + (1f - charge) * 86f, strokePaint)
                strokePaint.pathEffect = null
                strokePaint.color = SciFiEnemySpriteCache.Colors.NOVA_HI
                strokePaint.alpha = (charge * 185f).toInt()
                strokePaint.strokeWidth = 2.0f
                canvas.drawCircle(e.x, e.y, 38f + charge * 26f, strokePaint)
                strokePaint.alpha = 255
            }
            else -> Unit
        }
    }

    private fun drawStage1Drone(
        canvas: Canvas,
        e: EnemyEntity,
        worldTime: Float,
        scale: Float,
        tier: Int,
        variant: Int,
        bundle: Stage1EnemySpriteCache.Bundle,
        theme: StageMapTheme
    ) {
        val (droneRecoil, droneFlash) = sampleEnemyRecoilAndFlash(e, worldTime, 0.08f, ENEMY_RECOIL_DURATION)
        val hoverY = sin(worldTime * 6.0f + e.id) * 4.0f
        val isHit = e.hitFlash > 0.22f
        val filter = if (isHit) hitFlashFilter else biomeFilterFor(theme, variant)
        val speed = hypot(e.vx, e.vy)
        val bankScaleX = (1f - (speed / 950f).coerceIn(0f, 0.07f))

        // Soft offset drop shadow floating beneath drone
        drawLayer(
            canvas, bundle.shadowDrone,
            e.x + 11f * scale,
            e.y + 15f * scale,
            scale * (0.96f - hoverY * 0.015f),
            0f,
            alpha = if (tier >= 1) 0xA8 else 0x80
        )

        val cx = e.x
        val cy = e.y + hoverY

        // Subtle forward optical scan cone on HIGH+
        if (tier >= 2) {
            val coneLen = 78f * scale
            tmpPath.reset()
            tmpPath.moveTo(cx, cy)
            val spread = 0.28f
            tmpPath.lineTo(cx + cos(e.aimAngle - spread) * coneLen, cy + sin(e.aimAngle - spread) * coneLen)
            tmpPath.lineTo(cx + cos(e.aimAngle + spread) * coneLen, cy + sin(e.aimAngle + spread) * coneLen)
            tmpPath.close()
            shaderMatrix.reset()
            shaderMatrix.setScale(coneLen, 1f)
            shaderMatrix.postRotate(e.aimAngle * RAD_TO_DEG)
            shaderMatrix.postTranslate(cx, cy)
            droneScanGrad.setLocalMatrix(shaderMatrix)
            fillPaint.shader = droneScanGrad
            canvas.drawPath(tmpPath, fillPaint)
            fillPaint.shader = null
        }

        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)

        // Rotated quad-rotor chassis with subtle firing pulse recoil & movement banking
        val chassisDeg = (e.aimAngle * RAD_TO_DEG)
        canvas.save()
        canvas.rotate(chassisDeg)
        canvas.scale(bankScaleX, 1f)
        canvas.translate(-droneRecoil * 2.1f, 0f)
        drawLayerFiltered(canvas, bundle.droneChassis, 0f, 0f, 1.0f + droneRecoil * 0.04f, 0f, filter)

        // 4 spinning translucent rotor blur discs + counter-rotating blades
        val bladeBaseDeg = (worldTime * 720f + e.id * 45f) % 360f
        var idx = 0
        for (rx in floatArrayOf(-14f, 14f)) {
            for (ry in floatArrayOf(-14f, 14f)) {
                val sign = if (idx % 2 == 0) 1f else -1f
                fillPaint.color = 0x5238BDF8
                canvas.drawCircle(rx, ry, 8.6f, fillPaint)
                strokePaint.color = Colors.OUTLINE
                strokePaint.strokeWidth = 1.2f
                canvas.drawCircle(rx, ry, 8.6f, strokePaint)

                canvas.save()
                canvas.translate(rx, ry)
                canvas.rotate(bladeBaseDeg * sign)
                strokePaint.color = 0xDDE0F2FE.toInt()
                strokePaint.strokeWidth = 1.8f
                canvas.drawLine(-6.8f, 0f, 6.8f, 0f, strokePaint)
                canvas.rotate(90f)
                strokePaint.color = 0x77E0F2FE
                strokePaint.strokeWidth = 1.2f
                canvas.drawLine(-6.4f, 0f, 6.4f, 0f, strokePaint)
                canvas.restore()

                fillPaint.color = Colors.MID_STEEL
                canvas.drawCircle(rx, ry, 2.3f, fillPaint)
                fillPaint.color = Colors.RIM_STEEL
                canvas.drawCircle(rx, ry, 0.9f, fillPaint)
                idx++
            }
        }

        // Subtle alternating wingtip navigation LEDs
        val ledPulse = 0.55f + 0.45f * sin(worldTime * 9f + e.id)
        fillPaint.color = if (variant % 2 == 0) Colors.VISOR_RED else Colors.VISOR_AMBER
        fillPaint.alpha = (ledPulse * 235f).toInt()
        canvas.drawCircle(-11.5f, -5.0f, 1.25f, fillPaint)
        canvas.drawCircle(-11.5f, 5.0f, 1.25f, fillPaint)
        fillPaint.alpha = 255

        // Stylized hostile plasma discharge cross-flash when drone fires
        if (droneFlash > 0f) {
            for (k in 0..3) {
                val shotDeg = k * 90f
                canvas.save()
                canvas.rotate(shotDeg)
                drawMuzzleBurst(canvas, 17f, 0f, 8.0f, droneFlash, muzzleCrimsonGrad, tier, coreColor = 0xFFFFE4E6.toInt())
                canvas.restore()
            }
        }

        // Glowing central hostile optical lens
        fillPaint.color = Colors.OUTLINE
        canvas.drawCircle(2.5f, 0f, 5.2f, fillPaint)
        fillPaint.color = Colors.VISOR_RED
        canvas.drawCircle(3.2f, 0f, 3.1f + droneFlash * 0.9f, fillPaint)
        fillPaint.color = 0xEEFFFFFF.toInt()
        canvas.drawCircle(4.0f, -0.8f, 1.0f + droneFlash * 0.4f, fillPaint)
        canvas.restore()

        canvas.restore()
        drawStatusOverlay(canvas, e, worldTime, scale)
    }

    private fun drawLeg(
        canvas: Canvas,
        hipX: Float,
        hipY: Float,
        footX: Float,
        footY: Float,
        variant: Int,
        isHit: Boolean
    ) {
        val pantColor = if (isHit) {
            0xFF6B655E.toInt()
        } else when (variant) {
            1 -> 0xFF42382E.toInt()
            2 -> 0xFF262629.toInt()
            3 -> 0xFF3E2D28.toInt()
            else -> 0xFF303034.toInt()
        }
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 8.4f
        canvas.drawLine(hipX, hipY, footX, footY, strokePaint)
        strokePaint.color = pantColor
        strokePaint.strokeWidth = 6.0f
        canvas.drawLine(hipX, hipY, footX, footY, strokePaint)
    }

    private fun drawCosmeticWearMark(canvas: Canvas, kind: EnemyKind, variant: Int, theme: StageMapTheme) {
        if (kind == EnemyKind.BOMBER || kind == EnemyKind.DRONE) return
        val accent = when (variant) {
            1 -> if (theme == StageMapTheme.ARCTIC_RESEARCH) 0x56E0F2FE else 0x4CE5D2B2 // frost / sand scuff
            2 -> 0x58101014 // soot streak
            else -> if (theme == StageMapTheme.ALIEN_DOMINION) 0x4C9B7EDE else 0x4AD97706 // faded rank stripe
        }
        fillPaint.color = accent
        canvas.drawRect(-3.0f, -13.6f, 3.6f, -10.6f, fillPaint)
        if (variant == 2) {
            canvas.drawRect(-5.2f, 9.6f, 2.0f, 12.6f, fillPaint)
        } else if (variant == 3) {
            // Subtle twin shoulder chevron ticks for veteran raiders
            canvas.drawRect(-2.2f, 10.2f, 4.0f, 12.8f, fillPaint)
            fillPaint.color = 0x62FDE68A
            canvas.drawRect(-0.5f, -12.9f, 1.2f, -11.2f, fillPaint)
        }
    }

    private fun drawArchetypeArmsAndWeapon(
        canvas: Canvas,
        e: EnemyEntity,
        worldTime: Float,
        recoil: Float,
        flashRatio: Float,
        glove: SpriteLayer,
        filter: PorterDuffColorFilter?,
        isHit: Boolean,
        tier: Int
    ) {
        val sleeveColor = if (isHit) 0xFF8C857D.toInt() else sleeveColorFor(e.kind)
        when (e.kind) {
            EnemyKind.FLANKER -> {
                // Dual agile desert SMGs held naturally forward
                val alt = sin(e.walkPhase) * 1.3f
                drawArmIK(canvas, 1.5f, -12.6f, 13.8f - recoil * 0.55f + alt, -9.2f, 7.6f, 7.8f, -1f, sleeveColor)
                drawArmIK(canvas, 1.5f, 12.6f, 13.8f - recoil * 0.55f - alt, 9.2f, 7.6f, 7.8f, 1f, sleeveColor)
                drawCompactSmg(canvas, 9.5f - recoil * 0.55f + alt, -9.2f)
                drawCompactSmg(canvas, 9.5f - recoil * 0.55f - alt, 9.2f)
                drawLayerFiltered(canvas, glove, 13.8f - recoil * 0.55f + alt, -9.2f, 0.78f, 0f, filter)
                drawLayerFiltered(canvas, glove, 13.8f - recoil * 0.55f - alt, 9.2f, 0.78f, 0f, filter)
                if (flashRatio > 0f) {
                    drawMuzzleBurst(canvas, 25.5f - recoil * 0.55f + alt, -9.2f, 12.5f, flashRatio, muzzleAmberGrad, tier)
                    drawMuzzleBurst(canvas, 25.5f - recoil * 0.55f - alt, 9.2f, 12.5f, flashRatio, muzzleAmberGrad, tier)
                }
            }
            EnemyKind.HEAVY -> {
                // Heavy braced rotary autocannon + ammo drum (arms tucked cleanly beside torso)
                drawArmIK(canvas, 2.5f, -15.2f, 15.2f - recoil, 4.2f, 10.6f, 11.4f, -1f, sleeveColor)
                drawArmIK(canvas, 1.0f, 15.2f, 9.2f - recoil, 9.6f, 7.4f, 7.6f, 1f, sleeveColor)
                drawHeavyAutocannon(canvas, -recoil)
                drawLayerFiltered(canvas, glove, 15.2f - recoil, 4.2f, 0.88f, 0f, filter)
                drawLayerFiltered(canvas, glove, 9.2f - recoil, 9.6f, 0.88f, 0f, filter)
                if (flashRatio > 0f) {
                    drawMuzzleBurst(canvas, 34f - recoil, 7.2f, 18.5f, flashRatio, muzzleAmberGrad, tier)
                }
            }
            EnemyKind.SNIPER -> {
                // Long high-contrast anti-materiel rail rifle
                drawArmIK(canvas, 2.0f, -12.6f, 19.2f - recoil, 3.6f, 11.0f, 11.4f, -1f, sleeveColor)
                drawArmIK(canvas, 1.0f, 12.6f, 8.8f - recoil, 7.2f, 7.2f, 7.4f, 1f, sleeveColor)
                drawSniperRailRifle(canvas, -recoil, e.chargeTimer > 0f)
                drawLayerFiltered(canvas, glove, 19.2f - recoil, 3.6f, 0.80f, 0f, filter)
                drawLayerFiltered(canvas, glove, 8.8f - recoil, 7.2f, 0.80f, 0f, filter)
                if (flashRatio > 0f) {
                    drawMuzzleBurst(canvas, 40f - recoil, 5.2f, 17f, flashRatio, muzzleCrimsonGrad, tier, coreColor = 0xFFFFE4E6.toInt())
                }
            }
            EnemyKind.PYRO -> {
                // Wide pressurized flamethrower nozzle + flickering pilot flame + fire jet surge
                drawArmIK(canvas, 2.0f, -13.6f, 16.0f - recoil * 0.55f, 4.6f, 10.6f, 11.0f, -1f, sleeveColor)
                drawArmIK(canvas, 1.0f, 13.6f, 9.2f - recoil * 0.55f, 8.8f, 7.2f, 7.2f, 1f, sleeveColor)
                drawFlamethrower(canvas, worldTime, -recoil * 0.55f, flashRatio)
                drawLayerFiltered(canvas, glove, 16.0f - recoil * 0.55f, 4.6f, 0.86f, 0f, filter)
                drawLayerFiltered(canvas, glove, 9.2f - recoil * 0.55f, 8.8f, 0.86f, 0f, filter)
            }
            EnemyKind.BOMBER -> {
                // Pumping arms cradling a blinking ticking satchel charge
                val blink = 0.5f + 0.5f * sin(worldTime * 16f + e.id)
                drawArmIK(canvas, 1.5f, -12.6f, 11.0f, -5.0f, 7.6f, 7.4f, -1f, sleeveColor)
                drawArmIK(canvas, 1.5f, 12.6f, 11.0f, 5.0f, 7.6f, 7.4f, 1f, sleeveColor)
                drawSatchelBomb(canvas, blink)
                drawLayerFiltered(canvas, glove, 11.0f, -5.0f, 0.80f, 0f, filter)
                drawLayerFiltered(canvas, glove, 11.0f, 5.0f, 0.80f, 0f, filter)
            }
            EnemyKind.SHIELD_CAPTAIN -> {
                // Curved front translucent plasma riot shield (arm tucked inside rim) + shock baton + pulse flash
                val pulseShift = recoil * 0.55f
                drawArmIK(canvas, 2.0f, -14.2f, 15.2f + pulseShift, -6.2f, 7.8f, 7.6f, -1f, sleeveColor)
                drawArmIK(canvas, 1.5f, 14.2f, 13.2f - recoil * 0.4f, 10.6f, 7.6f, 7.6f, 1f, sleeveColor)
                drawShockBaton(canvas, worldTime)
                drawLayerFiltered(canvas, glove, 15.2f + pulseShift, -6.2f, 0.86f, 0f, filter)
                drawLayerFiltered(canvas, glove, 13.2f - recoil * 0.4f, 10.6f, 0.86f, 0f, filter)
                drawEnergyRiotShield(canvas, worldTime, tier)
                if (flashRatio > 0f) {
                    drawMuzzleBurst(canvas, 24.5f + pulseShift, 0f, 15f, flashRatio, muzzleCrimsonGrad, tier, coreColor = 0xFFFFE4E6.toInt())
                }
            }
            EnemyKind.ROCKETEER -> {
                // Oversized shoulder-mounted rocket launcher on right shoulder
                drawArmIK(canvas, 2.0f, -13.6f, 14.8f - recoil, 5.0f, 10.8f, 11.2f, -1f, sleeveColor)
                drawArmIK(canvas, 1.0f, 13.6f, 8.8f - recoil, 9.6f, 7.4f, 7.4f, 1f, sleeveColor)
                drawRocketLauncher(canvas, -recoil)
                drawLayerFiltered(canvas, glove, 14.8f - recoil, 5.0f, 0.84f, 0f, filter)
                drawLayerFiltered(canvas, glove, 8.8f - recoil, 9.6f, 0.84f, 0f, filter)
                if (flashRatio > 0f) {
                    drawMuzzleBurst(canvas, 32f - recoil, 8.6f, 19.5f, flashRatio, muzzleOrangeGrad, tier)
                    drawMuzzleBurst(canvas, -16f - recoil, 8.6f, 13.5f, flashRatio * 0.72f, muzzleAmberGrad, tier, rotDeg = 180f) // backblast!
                }
            }
            EnemyKind.MORTAR -> {
                val isBracing = e.fireTimer in 0f..0.82f
                val isFiring = e.fireTimer >= 3.05f || e.muzzleFlashTimer > 0f
                if (isBracing || isFiring) {
                    // Left hand braces forward carbine while right hand reaches back to drop shell in mortar tube
                    drawArmIK(canvas, 1.5f, -13.6f, 12.6f - recoil * 0.25f, 3.2f, 9.8f, 10.0f, -1f, sleeveColor)
                    val handBackX = (if (isFiring) -9.5f else -7.2f) - recoil * 0.35f
                    val handBackY = if (isFiring) 1.5f else -3.5f
                    drawArmIK(canvas, -1.0f, 13.6f, handBackX, handBackY, 10.8f, 10.6f, 1f, sleeveColor)
                    drawDesertRifle(canvas, 21f, -1.5f - recoil * 0.25f, isMortarCarbine = true)
                    drawLayerFiltered(canvas, glove, 12.6f - recoil * 0.25f, 3.2f, 0.84f, 0f, filter)
                    drawLayerFiltered(canvas, glove, handBackX, handBackY, 0.84f, 0f, filter)
                    if (isBracing && !isHit) {
                        // Small brass mortar shell visible in loading hand
                        fillPaint.color = 0xFF475140.toInt()
                        canvas.drawCircle(handBackX - 1.5f, handBackY, 2.4f, fillPaint)
                        fillPaint.color = Colors.BRASS
                        canvas.drawCircle(handBackX - 1.5f, handBackY, 1.2f, fillPaint)
                    }
                } else {
                    // Compact spotter carbine march pose (rear launch tube + bipod on backGear)
                    drawArmIK(canvas, 2.0f, -13.4f, 15.2f - recoil, 3.8f, 10.2f, 10.4f, -1f, sleeveColor)
                    drawArmIK(canvas, 1.0f, 13.4f, 8.6f - recoil, 7.0f, 7.0f, 7.0f, 1f, sleeveColor)
                    drawDesertRifle(canvas, 22f, -recoil, isMortarCarbine = true)
                    drawLayerFiltered(canvas, glove, 15.2f - recoil, 3.8f, 0.82f, 0f, filter)
                    drawLayerFiltered(canvas, glove, 8.6f - recoil, 7.0f, 0.82f, 0f, filter)
                }
            }
            else -> if (e.kind.isSciFi) {
                drawSciFiEmitterArms(canvas, e, worldTime, recoil, flashRatio, sleeveColor, glove, filter)
            } else { // RIFLEMAN
                drawArmIK(canvas, 2.0f, -13.0f, 16.0f - recoil, 3.8f, 10.4f, 10.6f, -1f, sleeveColor)
                drawArmIK(canvas, 1.0f, 13.0f, 8.4f - recoil, 6.8f, 7.0f, 7.0f, 1f, sleeveColor)
                drawDesertRifle(canvas, 26f, -recoil, isMortarCarbine = false)
                drawLayerFiltered(canvas, glove, 16.0f - recoil, 3.8f, 0.82f, 0f, filter)
                drawLayerFiltered(canvas, glove, 8.4f - recoil, 6.8f, 0.82f, 0f, filter)
                if (flashRatio > 0f) {
                    drawMuzzleBurst(canvas, 30f - recoil, 5.4f, 14.5f, flashRatio, muzzleAmberGrad, tier)
                }
            }
        }
    }

    private fun drawSciFiEmitterArms(
        canvas: Canvas,
        e: EnemyEntity,
        worldTime: Float,
        recoil: Float,
        flashRatio: Float,
        sleeveColor: Int,
        glove: SpriteLayer,
        filter: PorterDuffColorFilter?
    ) {
        val accent = SciFiEnemySpriteCache.accentColorFor(e.kind)
        val pulse = 0.65f + 0.35f * sin(worldTime * 8f + e.id * 1.1f)
        val bob = sin(worldTime * 4.5f + e.id) * 0.9f
        val hx = 14.8f - recoil * 0.65f + bob * 0.5f

        drawArmIK(canvas, 1.8f, -13.0f, hx - 1.5f, -7.2f, 9.4f, 9.6f, -1f, sleeveColor)
        drawArmIK(canvas, 1.8f, 13.0f, hx + 1.2f, 7.2f, 9.4f, 9.6f, 1f, sleeveColor)

        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 1.2f
        when (e.kind) {
            EnemyKind.PULSE -> {
                // Wide twin-prong tuning fork resonator
                fillPaint.color = Colors.DARK_STEEL
                rect.set(hx - 4f, -8.5f, hx + 8f, -5.0f); canvas.drawRoundRect(rect, 1.6f, 1.6f, fillPaint)
                rect.set(hx - 4f, 5.0f, hx + 8f, 8.5f); canvas.drawRoundRect(rect, 1.6f, 1.6f, fillPaint)
                strokePaint.color = accent; strokePaint.strokeWidth = 2.0f
                canvas.drawLine(hx + 7f, -6.5f, hx + 7f, 6.5f, strokePaint)
                fillPaint.color = accent; fillPaint.alpha = (pulse * 220f + flashRatio * 35f).toInt().coerceAtMost(255)
                canvas.drawCircle(hx + 8.5f, 0f, 3.2f + pulse * 1.4f, fillPaint)
            }
            EnemyKind.ORB -> {
                // Forward orb-cradle staff holding glowing violet sphere
                fillPaint.color = Colors.DARK_STEEL
                rect.set(hx - 6f, -1.8f, hx + 11f, 1.8f); canvas.drawRoundRect(rect, 1.2f, 1.2f, fillPaint)
                fillPaint.color = SciFiEnemySpriteCache.Colors.ORB_MID
                canvas.drawCircle(hx + 13.5f, 0f, 4.6f + pulse * 0.9f, fillPaint)
                fillPaint.color = accent
                canvas.drawCircle(hx + 14.2f, -0.8f, 2.2f, fillPaint)
            }
            EnemyKind.SPARK -> {
                // Twin jagged cyan Tesla emitter prongs
                fillPaint.color = Colors.DARK_STEEL
                rect.set(hx - 3f, -6.4f, hx + 10.5f, -3.2f); canvas.drawRoundRect(rect, 1.1f, 1.1f, fillPaint)
                rect.set(hx - 3f, 3.2f, hx + 10.5f, 6.4f); canvas.drawRoundRect(rect, 1.1f, 1.1f, fillPaint)
                strokePaint.color = accent; strokePaint.strokeWidth = 1.6f
                canvas.drawLine(hx + 9.5f, -4.5f, hx + 12.2f, 0f, strokePaint)
                canvas.drawLine(hx + 12.2f, 0f, hx + 9.5f, 4.5f, strokePaint)
            }
            EnemyKind.GLYPH -> {
                // Floating diamond rune projector wand
                val rx = hx + 9.5f
                canvas.save(); canvas.translate(rx, 0f); canvas.rotate(worldTime * 95f + e.id * 35f)
                fillPaint.color = SciFiEnemySpriteCache.Colors.GLYPH_MID
                rect.set(-4.2f, -4.2f, 4.2f, 4.2f); canvas.drawRect(rect, fillPaint)
                fillPaint.color = accent
                rect.set(-2.0f, -2.0f, 2.0f, 2.0f); canvas.drawRect(rect, fillPaint)
                canvas.restore()
            }
            EnemyKind.MIST -> {
                // Wide pressurized emerald vapor diffuser nozzle
                fillPaint.color = Colors.DARK_STEEL
                rect.set(hx - 5f, -4.5f, hx + 10f, 4.5f); canvas.drawRoundRect(rect, 2.0f, 2.0f, fillPaint)
                fillPaint.color = SciFiEnemySpriteCache.Colors.MIST_MID
                canvas.drawRect(hx + 8f, -5.8f, hx + 12.5f, 5.8f, fillPaint)
                fillPaint.color = accent; fillPaint.alpha = 180
                canvas.drawCircle(hx + 14.5f, 0f, 2.8f + pulse * 1.6f, fillPaint)
            }
            EnemyKind.BOUNCE -> {
                // Kinetic deflector dish & charged lime sphere
                strokePaint.color = Colors.HI_STEEL; strokePaint.strokeWidth = 2.8f
                rect.set(hx + 2f, -8.5f, hx + 12f, 8.5f)
                canvas.drawArc(rect, -75f, 150f, false, strokePaint)
                fillPaint.color = SciFiEnemySpriteCache.Colors.BOUNCE_MID
                canvas.drawCircle(hx + 10.5f, 0f, 3.6f, fillPaint)
                fillPaint.color = accent
                canvas.drawCircle(hx + 11.2f, -0.8f, 1.5f, fillPaint)
            }
            EnemyKind.ARC -> {
                // Curved cobalt energy glaive emitter
                strokePaint.color = Colors.OUTLINE; strokePaint.strokeWidth = 4.6f
                rect.set(hx - 2f, -12f, hx + 13f, 12f)
                canvas.drawArc(rect, -62f, 124f, false, strokePaint)
                strokePaint.color = SciFiEnemySpriteCache.Colors.ARC_MID; strokePaint.strokeWidth = 2.8f
                canvas.drawArc(rect, -60f, 120f, false, strokePaint)
                strokePaint.color = accent; strokePaint.strokeWidth = 1.2f
                canvas.drawArc(rect, -55f, 110f, false, strokePaint)
            }
            EnemyKind.SPLIT -> {
                // Tri-faceted amber prism splitter cannon
                tmpPath.reset()
                tmpPath.moveTo(hx - 3f, -6.5f)
                tmpPath.lineTo(hx + 13f, 0f)
                tmpPath.lineTo(hx - 3f, 6.5f)
                tmpPath.close()
                fillPaint.color = Colors.DARK_STEEL; canvas.drawPath(tmpPath, fillPaint)
                fillPaint.color = SciFiEnemySpriteCache.Colors.SPLIT_MID
                canvas.drawCircle(hx + 4.5f, 0f, 3.2f, fillPaint)
                fillPaint.color = accent
                canvas.drawCircle(hx + 12f, 0f, 2.2f, fillPaint)
            }
            EnemyKind.WISP -> {
                // Luminous orbiting beacon lantern
                val ox = hx + 9.5f + cos(worldTime * 6f + e.id) * 2.2f
                val oy = sin(worldTime * 6f + e.id) * 4.0f
                fillPaint.color = SciFiEnemySpriteCache.Colors.WISP_MID
                canvas.drawCircle(ox, oy, 3.8f + pulse * 0.8f, fillPaint)
                fillPaint.color = accent
                canvas.drawCircle(ox, oy, 1.9f, fillPaint)
            }
            EnemyKind.NOVA -> {
                // Heavy flared star-core pulse cannon
                fillPaint.color = Colors.DARK_STEEL
                rect.set(hx - 6f, -6.2f, hx + 11.5f, 6.2f); canvas.drawRoundRect(rect, 2.4f, 2.4f, fillPaint)
                fillPaint.color = SciFiEnemySpriteCache.Colors.NOVA_MID
                canvas.drawRect(hx + 6.5f, -7.8f, hx + 12.5f, 7.8f, fillPaint)
                fillPaint.color = accent; fillPaint.alpha = (pulse * 220f + flashRatio * 35f).toInt().coerceAtMost(255)
                canvas.drawCircle(hx + 13.5f, 0f, 4.4f + pulse * 1.4f, fillPaint)
            }
            else -> Unit
        }
        fillPaint.alpha = 255
        strokePaint.alpha = 255

        drawLayerFiltered(canvas, glove, hx - 1.5f, -7.2f, 0.80f, 0f, filter)
        drawLayerFiltered(canvas, glove, hx + 1.2f, 7.2f, 0.80f, 0f, filter)
    }

    private fun sleeveColorFor(kind: EnemyKind): Int = if (kind.isSciFi) {
        SciFiEnemySpriteCache.sleeveColorFor(kind)
    } else when (kind) {
        EnemyKind.RIFLEMAN -> Colors.RIFLE_BASE
        EnemyKind.FLANKER -> Colors.FLANK_BASE
        EnemyKind.HEAVY -> Colors.HEAVY_BASE
        EnemyKind.MORTAR -> Colors.MORTAR_BASE
        EnemyKind.SNIPER -> Colors.SNIPER_BASE
        EnemyKind.PYRO -> Colors.PYRO_BASE
        EnemyKind.BOMBER -> Colors.BOMB_YELLOW
        EnemyKind.SHIELD_CAPTAIN -> Colors.CAP_BASE
        EnemyKind.ROCKETEER -> Colors.ROCKET_BASE
        else -> Colors.MID_STEEL
    }

    private fun drawDesertRifle(canvas: Canvas, len: Float, rx: Float, isMortarCarbine: Boolean) {
        val y = 5.4f
        rect.set(rx + 2f, y - 2.3f, rx + len, y + 2.3f)
        fillPaint.color = Colors.DARK_STEEL
        canvas.drawRoundRect(rect, 1.2f, 1.2f, fillPaint)
        // Warm polymer/wood handguard contrast
        fillPaint.color = if (isMortarCarbine) 0xFF564A37.toInt() else 0xFF7B4A28.toInt()
        canvas.drawRect(rx + 8f, y - 2.0f, rx + len * 0.62f, y + 2.0f, fillPaint)
        // Steel top rail & barrel tip
        fillPaint.color = Colors.HI_STEEL
        canvas.drawRect(rx + 5f, y - 0.8f, rx + len - 3f, y + 0.8f, fillPaint)
        fillPaint.color = Colors.OUTLINE
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 1.0f
        canvas.drawRoundRect(rect, 1.2f, 1.2f, strokePaint)
    }

    private fun drawCompactSmg(canvas: Canvas, sx: Float, y: Float) {
        rect.set(sx, y - 2.0f, sx + 15.5f, y + 2.0f)
        fillPaint.color = Colors.DARK_STEEL
        canvas.drawRoundRect(rect, 1.0f, 1.0f, fillPaint)
        fillPaint.color = Colors.FLANK_HI
        canvas.drawRect(sx + 3f, y - 1.5f, sx + 7.5f, y + 1.5f, fillPaint)
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 0.9f
        canvas.drawRoundRect(rect, 1.0f, 1.0f, strokePaint)
    }

    private fun drawHeavyAutocannon(canvas: Canvas, rx: Float) {
        val y = 7.2f
        // Underslung brass ammo drum
        fillPaint.color = 0xFF282D30.toInt()
        canvas.drawCircle(rx + 12f, y + 4.8f, 4.4f, fillPaint)
        fillPaint.color = Colors.BRASS
        canvas.drawCircle(rx + 12f, y + 4.8f, 2.2f, fillPaint)
        // Thick rotary gun housing & shroud
        rect.set(rx + 1f, y - 4.0f, rx + 26f, y + 4.0f)
        fillPaint.color = Colors.DARK_STEEL
        canvas.drawRoundRect(rect, 1.8f, 1.8f, fillPaint)
        fillPaint.color = Colors.MID_STEEL
        canvas.drawRect(rx + 25f, y - 2.8f, rx + 33f, y + 2.8f, fillPaint)
        fillPaint.color = Colors.HI_STEEL
        canvas.drawRect(rx + 8f, y - 1.2f, rx + 31f, y + 0.6f, fillPaint)
        fillPaint.color = Colors.RIFLE_HI
        canvas.drawRect(rx + 14f, y - 3.6f, rx + 18f, y + 3.6f, fillPaint)
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 1.1f
        canvas.drawRoundRect(rect, 1.8f, 1.8f, strokePaint)
    }

    private fun drawSniperRailRifle(canvas: Canvas, rx: Float, charging: Boolean) {
        val y = 5.2f
        rect.set(rx - 2f, y - 2.6f, rx + 39f, y + 2.6f)
        fillPaint.color = 0xFF1A2229.toInt()
        canvas.drawRoundRect(rect, 1.2f, 1.2f, fillPaint)
        // Optic scope
        rect.set(rx + 8f, y - 4.6f, rx + 18f, y - 1.2f)
        fillPaint.color = Colors.MID_STEEL
        canvas.drawRoundRect(rect, 1.2f, 1.2f, fillPaint)
        // Glowing magenta rail strip
        fillPaint.color = if (charging) 0xFFFF758F.toInt() else Colors.VISOR_MAGENTA
        canvas.drawRect(rx + 19f, y - 0.9f, rx + 37f, y + 0.9f, fillPaint)
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 1.0f
        rect.set(rx - 2f, y - 2.6f, rx + 39f, y + 2.6f)
        canvas.drawRoundRect(rect, 1.2f, 1.2f, strokePaint)
    }

    private fun drawFlamethrower(canvas: Canvas, worldTime: Float, rx: Float, flashRatio: Float) {
        val y = 7.0f
        // Fuel supply hose from rear orange tanks
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 4.2f
        canvas.drawLine(-8f, 8.5f, rx + 6f, y + 2.5f, strokePaint)
        strokePaint.color = Colors.TANK_ORANGE
        strokePaint.strokeWidth = 2.2f
        canvas.drawLine(-8f, 8.5f, rx + 6f, y + 2.5f, strokePaint)

        // Wide emitter barrel
        rect.set(rx + 2f, y - 3.6f, rx + 27f, y + 3.6f)
        fillPaint.color = Colors.DARK_STEEL
        canvas.drawRoundRect(rect, 1.6f, 1.6f, fillPaint)
        fillPaint.color = Colors.TANK_ORANGE_HI
        canvas.drawRect(rx + 19f, y - 3.2f, rx + 24f, y + 3.2f, fillPaint)
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 1.0f
        canvas.drawRoundRect(rect, 1.6f, 1.6f, strokePaint)

        // Live flickering pilot flame + stylized directional firing flame jet
        val surge = flashRatio * 10.5f
        val flicker = 2.9f + sin(worldTime * 22f) * 1.1f
        if (flashRatio > 0f) {
            drawRadialGrad(canvas, muzzleOrangeGrad, rx + 31f + surge * 0.35f, y, 10f + surge * 0.42f, (flashRatio * 125f).toInt())
        }
        fillPaint.color = 0xFFFF5722.toInt()
        fillPaint.alpha = 225
        rect.set(rx + 26f, y - (flicker + surge * 0.22f), rx + 33f + surge, y + (flicker + surge * 0.22f))
        canvas.drawOval(rect, fillPaint)
        fillPaint.color = 0xFFFDE047.toInt()
        fillPaint.alpha = 245
        rect.set(rx + 27f, y - (flicker * 0.55f + surge * 0.10f), rx + 31.5f + surge * 0.58f, y + (flicker * 0.55f + surge * 0.10f))
        canvas.drawOval(rect, fillPaint)
        fillPaint.alpha = 255
    }

    private fun drawSatchelBomb(canvas: Canvas, blink: Float) {
        rect.set(8.0f, -6.2f, 16.5f, 6.2f)
        fillPaint.color = 0xFF202026.toInt()
        canvas.drawRoundRect(rect, 2.2f, 2.2f, fillPaint)
        fillPaint.color = Colors.BOMB_YELLOW
        canvas.drawRect(9.5f, -5.2f, 15.0f, -3.2f, fillPaint)
        canvas.drawRect(9.5f, 3.2f, 15.0f, 5.2f, fillPaint)
        fillPaint.color = if (blink > 0.55f) 0xFFEF4444.toInt() else 0xFFFDE047.toInt()
        canvas.drawCircle(12.2f, 0f, 2.7f + blink * 0.6f, fillPaint)
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 1.0f
        canvas.drawRoundRect(rect, 2.2f, 2.2f, strokePaint)
    }

    private fun drawShockBaton(canvas: Canvas, worldTime: Float) {
        val pulse = 0.7f + 0.3f * sin(worldTime * 14f)
        rect.set(13.5f, 9.2f, 27.5f, 12.6f)
        fillPaint.color = Colors.DARK_STEEL
        canvas.drawRoundRect(rect, 1.2f, 1.2f, fillPaint)
        fillPaint.color = Colors.VISOR_CYAN
        fillPaint.alpha = (pulse * 255).toInt()
        canvas.drawCircle(27.5f, 10.9f, 2.4f, fillPaint)
        fillPaint.alpha = 255
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 0.9f
        canvas.drawRoundRect(rect, 1.2f, 1.2f, strokePaint)
    }

    private fun drawEnergyRiotShield(canvas: Canvas, worldTime: Float, tier: Int) {
        val pulse = 0.85f + 0.15f * sin(worldTime * 6f)
        val r = 21.5f
        rect.set(-r, -r, r, r)
        if (tier >= 1) {
            strokePaint.color = 0xFF38BDF8.toInt()
            strokePaint.alpha = (pulse * 96f).toInt()
            strokePaint.strokeWidth = 7.8f
            canvas.drawArc(rect, -58f, 116f, false, strokePaint)
        }
        strokePaint.color = 0xFF38BDF8.toInt()
        strokePaint.alpha = 210
        strokePaint.strokeWidth = 4.4f
        canvas.drawArc(rect, -55f, 110f, false, strokePaint)
        strokePaint.color = 0xFFE0F2FE.toInt()
        strokePaint.alpha = 245
        strokePaint.strokeWidth = 1.9f
        canvas.drawArc(rect, -52f, 104f, false, strokePaint)
        strokePaint.alpha = 255
    }

    private fun drawRocketLauncher(canvas: Canvas, rx: Float) {
        val y = 8.6f
        rect.set(rx - 14f, y - 4.8f, rx + 29f, y + 4.8f)
        fillPaint.color = 0xFF2B2D28.toInt()
        canvas.drawRoundRect(rect, 2.2f, 2.2f, fillPaint)
        // Flared rear exhaust cone
        fillPaint.color = 0xFF1A1B19.toInt()
        canvas.drawRoundRect(RectF(rx - 16.5f, y - 5.8f, rx - 11f, y + 5.8f), 1.6f, 1.6f, fillPaint)
        // Amber caution stripe
        fillPaint.color = Colors.VISOR_AMBER
        canvas.drawRect(rx + 8f, y - 4.4f, rx + 14.5f, y + 4.4f, fillPaint)
        // Glowing red loaded warhead tip
        fillPaint.color = 0xFFEF4444.toInt()
        canvas.drawCircle(rx + 30.2f, y, 3.6f, fillPaint)
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 1.1f
        canvas.drawRoundRect(rect, 2.2f, 2.2f, strokePaint)
    }

    // -------------------------------------------------------------------------
    // Upgraded pure 2D Armored Tank Bosses (BOSS_L1 / BOSS_L2 / BOSS_L3)
    // -------------------------------------------------------------------------
    private fun drawStage1TankBoss(
        canvas: Canvas,
        e: EnemyEntity,
        worldTime: Float,
        tier: Int,
        variant: Int,
        theme: StageMapTheme = StageMapTheme.DESERT_MILITARY
    ) {
        val lvl = e.kind.bossLevel.coerceIn(1, 3)
        val scale = visualScaleFor(e.kind)
        val bundle = Stage1DesertTankSpriteCache.getOrBuild()
        val model = bundle.models[lvl] ?: bundle.models.getValue(1)
        val isHit = e.hitFlash > 0.22f
        val activeFilter = if (isHit) hitFlashFilter else biomeFilterFor(theme, variant)
        val accentColor = model.accentColor

        val hullW = 92f * scale
        val hullH = 56f * scale

        // Ground danger aura for L2/L3 dreadnoughts
        if (tier >= 1 && lvl >= 2) {
            val pulse = 0.78f + 0.22f * sin(worldTime * 4.8f)
            val grad = if (lvl == 3) bossAuraL3Grad else bossAuraL2Grad
            drawRadialGrad(canvas, grad, e.x, e.y, e.kind.radius * 1.48f, (pulse * 255).toInt())
        }

        // Tread dust plumes & subtle exhaust haze when tank rolls across terrain
        val speed = hypot(e.vx, e.vy)
        if (tier >= 1 && speed > 8f) {
            drawTankDustTrail(canvas, e, worldTime, hullW, hullH, variant, theme)
        }

        val bodyDeg = e.bodyAngle * RAD_TO_DEG
        val turretDeg = e.aimAngle * RAD_TO_DEG

        // Grounded dual-layer feathered NW->SE desert cast shadow
        if (tier >= 1) {
            drawLayer(
                canvas, bundle.shadowSoft,
                e.x + 8.5f * scale, e.y + 10.5f * scale,
                scale * 1.01f, bodyDeg, alpha = 0xC6
            )
        }
        drawLayer(
            canvas, bundle.shadowCrisp,
            e.x + 4.0f * scale, e.y + 5.0f * scale,
            scale * 0.99f, bodyDeg, alpha = 0xDC
        )

        // Animated caterpillar tracks + sprockets rendered directly beneath pre-baked camo hull
        canvas.save()
        canvas.translate(e.x, e.y)
        canvas.scale(scale, scale)
        canvas.rotate(bodyDeg)

        val treadColor = variantTreadColors[variant]
        val treadOffset = ((e.walkPhase * 4.6f) % 8f).let { if (it < 0f) it + 8f else it }
        for (side in floatArrayOf(-1f, 1f)) {
            val ty = if (side < 0f) -35.5f else 22.0f
            val treadH = 13.5f
            rect.set(-48.5f, ty, 45.5f, ty + treadH)
            fillPaint.color = treadColor
            canvas.drawRoundRect(rect, 3.5f, 3.5f, fillPaint)

            // Animated alternating metallic steel cleats
            var cx = -47.0f + treadOffset
            var idx = 0
            while (cx < 42.5f) {
                fillPaint.color = if (idx % 2 == 0) 0xFF565A56.toInt() else 0xFF3E413E.toInt()
                canvas.drawRect(cx, ty + 1.4f, cx + 3.2f, ty + treadH - 1.4f, fillPaint)
                cx += 8.0f
                idx++
            }
            // Front drive sprocket & rear idler hub shadows
            fillPaint.color = 0xFF282B2D.toInt()
            canvas.drawRect(40.5f, ty + 0.8f, 44.5f, ty + treadH - 0.8f, fillPaint)
            canvas.drawRect(-47.5f, ty + 0.8f, -43.5f, ty + treadH - 0.8f, fillPaint)

            strokePaint.color = Colors.OUTLINE
            strokePaint.strokeWidth = 1.6f
            canvas.drawRoundRect(rect, 3.5f, 3.5f, strokePaint)
        }

        // Pre-baked 4x supersampled desert-camo weathered hull + mudguards + stowage + engine grates
        drawLayerFiltered(canvas, model.hull, 0f, 0f, 1.0f, 0f, activeFilter)

        // Subtle animated exhaust vent glow pulse on rear armor edge
        val exhaustPulse = 0.72f + 0.28f * sin(worldTime * 11f)
        fillPaint.color = 0xFFF97316.toInt()
        fillPaint.alpha = (exhaustPulse * 205).toInt()
        canvas.drawRect(-49f, -15f, -45.5f, -8f, fillPaint)
        canvas.drawRect(-49f, 8f, -45.5f, 15f, fillPaint)
        fillPaint.alpha = 255
        canvas.restore()

        // Rotating composite-armor turret & smooth-recovering rifled cannon battery + subtle hull kick
        val (tankRecoilRatio, tankFlashRatio) = sampleEnemyRecoilAndFlash(e, worldTime, 0.08f, TANK_RECOIL_DURATION)
        val barrelRecoil = tankRecoilRatio * 6.4f
        canvas.save()
        canvas.translate(e.x, e.y)
        canvas.scale(scale, scale)
        canvas.rotate(turretDeg)
        canvas.translate(-tankRecoilRatio * 1.3f, 0f)

        val barrelLen = 46f + (lvl - 1) * 5.5f
        if (tankFlashRatio > 0f) {
            when (lvl) {
                1 -> drawMuzzleBurst(canvas, 14f + barrelLen - barrelRecoil, 0f, 26f, tankFlashRatio, muzzleAmberGrad, tier)
                2 -> {
                    drawMuzzleBurst(canvas, 14f + barrelLen - barrelRecoil, -7.7f, 21f, tankFlashRatio, muzzleAmberGrad, tier)
                    drawMuzzleBurst(canvas, 14f + barrelLen - barrelRecoil, 7.7f, 21f, tankFlashRatio, muzzleAmberGrad, tier)
                }
                else -> {
                    drawMuzzleBurst(canvas, 14f + barrelLen + 5f - barrelRecoil, 0.0f, 28f, tankFlashRatio, muzzleAmberGrad, tier)
                    drawMuzzleBurst(canvas, 14f + barrelLen - 5f - barrelRecoil, -12.4f, 19f, tankFlashRatio * 0.85f, muzzleOrangeGrad, tier)
                    drawMuzzleBurst(canvas, 14f + barrelLen - 5f - barrelRecoil, 12.4f, 19f, tankFlashRatio * 0.85f, muzzleOrangeGrad, tier)
                }
            }
        }

        when (lvl) {
            1 -> drawTankBarrel(canvas, 14f - barrelRecoil, -4.6f, barrelLen, 9.2f)
            2 -> {
                drawTankBarrel(canvas, 14f - barrelRecoil, -11.6f, barrelLen, 7.8f)
                drawTankBarrel(canvas, 14f - barrelRecoil, 3.8f, barrelLen, 7.8f)
            }
            else -> {
                drawTankBarrel(canvas, 14f - barrelRecoil, -16.0f, barrelLen - 5f, 7.2f)
                drawTankBarrel(canvas, 14f - barrelRecoil, -4.6f, barrelLen + 5f, 9.2f)
                drawTankBarrel(canvas, 14f - barrelRecoil, 8.8f, barrelLen - 5f, 7.2f)
            }
        }

        // Subtle turret contact shadow onto hull roof
        fillPaint.color = 0x52120D08
        canvas.drawCircle(2.5f, 3.5f, 22.5f, fillPaint)

        // Pre-baked 4x supersampled sloped composite turret
        drawLayerFiltered(canvas, model.turret, 0f, 0f, 1.0f, 0f, activeFilter)

        // Whip radio antenna with subtle sway
        val antSway = sin(worldTime * 4.5f + e.id) * 1.6f
        strokePaint.color = 0xFFA3A8AE.toInt()
        strokePaint.strokeWidth = 1.25f
        canvas.drawLine(-20f, -14f, -34f, -24f + antSway, strokePaint)
        fillPaint.color = accentColor
        canvas.drawCircle(-34f, -24f + antSway, 1.8f, fillPaint)

        // Bolted commander cupola hatch with periscope blocks + pulsing core
        fillPaint.color = 0xFF1A1D21.toInt()
        canvas.drawCircle(-5f, 0f, 9.6f, fillPaint)
        strokePaint.color = 0xFF5D6670.toInt()
        strokePaint.strokeWidth = 1.15f
        canvas.drawCircle(-5f, 0f, 9.6f, strokePaint)
        fillPaint.color = 0xFF3E454D.toInt()
        canvas.drawRect(-12.2f, -1.6f, -9.8f, 1.6f, fillPaint)
        canvas.drawRect(-0.2f, -1.6f, 2.2f, 1.6f, fillPaint)
        val corePulse = if (lvl >= 2) 0.85f + 0.15f * sin(worldTime * 6f) else 1f
        fillPaint.color = accentColor
        canvas.drawCircle(-5f, 0f, (if (lvl >= 2) 5.2f else 3.8f) * corePulse, fillPaint)
        fillPaint.color = 0xEEFFFFFF.toInt()
        canvas.drawCircle(-3.6f, -1.5f, 1.6f, fillPaint)

        canvas.restore()
        drawStatusOverlay(canvas, e, worldTime, scale)
    }

    private fun drawTankBarrel(canvas: Canvas, x: Float, y: Float, len: Float, h: Float) {
        rect.set(x, y, x + len, y + h)
        fillPaint.color = 0xFF282C30.toInt()
        canvas.drawRoundRect(rect, 2.0f, 2.0f, fillPaint)
        // Desert-weathered mid-barrel thermal sleeve & top steel specular crease
        fillPaint.color = 0xFF5A564C.toInt()
        canvas.drawRect(x + 8f, y + 0.6f, x + len * 0.66f, y + h - 0.6f, fillPaint)
        fillPaint.color = 0x56FFFFFF
        canvas.drawRect(x + 3f, y + h * 0.18f, x + len - 7f, y + h * 0.36f, fillPaint)
        // Bulged bore evacuator / fume extractor cylinder
        val evX = x + len * 0.50f
        fillPaint.color = 0xFF393D40.toInt()
        canvas.drawRoundRect(RectF(evX, y - 1.5f, evX + 9.5f, y + h + 1.5f), 1.8f, 1.8f, fillPaint)
        // Slotted muzzle brake & soot-darkened bore face
        fillPaint.color = 0xFF222528.toInt()
        canvas.drawRoundRect(RectF(x + len - 7.5f, y - 1.8f, x + len + 1.2f, y + h + 1.8f), 1.2f, 1.2f, fillPaint)
        fillPaint.color = 0xFF0E1012.toInt()
        canvas.drawRect(x + len - 5.2f, y - 0.8f, x + len - 2.6f, y + h + 0.8f, fillPaint)
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 1.35f
        canvas.drawRoundRect(rect, 2.0f, 2.0f, strokePaint)
    }

    // -------------------------------------------------------------------------
    // Helpers (zero per-frame allocations)
    // -------------------------------------------------------------------------
    private fun drawGroundDustWisps(
        canvas: Canvas,
        e: EnemyEntity,
        worldTime: Float,
        scale: Float,
        variant: Int,
        moveBlend: Float,
        strideSin: Float,
        theme: StageMapTheme = StageMapTheme.DESERT_MILITARY
    ) {
        val backX = -cos(e.bodyAngle)
        val backY = -sin(e.bodyAngle)
        val sideX = -backY
        val sideY = backX
        dustPaint.color = dustColorFor(theme, variant)
        for (i in 0..1) {
            val phase = ((worldTime * 3.2f + e.id * 0.7f + i * 0.5f) % 1f)
            val dist = (8f + phase * 18f) * scale
            val lat = (if (i == 0) -6.5f else 6.5f) * scale + strideSin * 2.5f
            val r = (3.4f + phase * 5.2f) * scale
            dustPaint.alpha = ((1f - phase) * moveBlend * 92f).toInt().coerceIn(0, 110)
            canvas.drawCircle(e.x + backX * dist + sideX * lat, e.y + backY * dist + sideY * lat, r, dustPaint)
        }
        dustPaint.alpha = 255
    }

    private fun drawTankDustTrail(
        canvas: Canvas,
        e: EnemyEntity,
        worldTime: Float,
        hullW: Float,
        hullH: Float,
        variant: Int,
        theme: StageMapTheme = StageMapTheme.DESERT_MILITARY
    ) {
        val backX = -cos(e.bodyAngle)
        val backY = -sin(e.bodyAngle)
        val sideX = -backY
        val sideY = backX
        dustPaint.color = dustColorFor(theme, variant)
        for (side in floatArrayOf(-1f, 1f)) {
            val lat = side * hullH * 0.54f
            for (i in 0..1) {
                val p = ((worldTime * 2.6f + i * 0.5f + e.id * 0.2f) % 1f)
                val dist = hullW * 0.54f + p * 26f
                dustPaint.alpha = ((1f - p) * 84f).toInt().coerceIn(0, 90)
                canvas.drawCircle(
                    e.x + backX * dist + sideX * lat,
                    e.y + backY * dist + sideY * lat,
                    6.5f + p * 11f,
                    dustPaint
                )
            }
        }
        dustPaint.alpha = 255
    }

    private fun drawStatusOverlay(canvas: Canvas, e: EnemyEntity, worldTime: Float, scale: Float) {
        if (e.burnTimer > 0f) {
            val flicker = 0.7f + 0.3f * sin(worldTime * 19f + e.id)
            strokePaint.color = 0xFFF97316.toInt()
            strokePaint.alpha = (flicker * 165).toInt()
            strokePaint.strokeWidth = 2.6f
            canvas.drawCircle(e.x, e.y, 19f * scale, strokePaint)
            strokePaint.alpha = 255
        }
        if (e.slowTimer > 0f) {
            strokePaint.color = 0xFF38BDF8.toInt()
            strokePaint.alpha = 140
            strokePaint.strokeWidth = 2.2f
            canvas.drawCircle(e.x, e.y, 21f * scale, strokePaint)
            strokePaint.alpha = 255
        }
    }

    private fun drawMuzzleBurst(
        canvas: Canvas,
        x: Float,
        y: Float,
        radius: Float,
        fade: Float,
        grad: RadialGradient,
        tier: Int,
        rotDeg: Float = 0f,
        coreColor: Int = 0xFFFFFFFF.toInt()
    ) {
        val r = radius * (if (tier >= 2) 0.78f else 0.64f)
        drawRadialGrad(canvas, grad, x, y, r, (fade * 120f).toInt())

        val spike = radius * (0.56f + 0.28f * fade)
        val wing = spike * 0.50f
        canvas.save()
        canvas.translate(x, y)
        if (rotDeg != 0f) canvas.rotate(rotDeg)
        tmpPath.reset()
        tmpPath.moveTo(-1f, 0f)
        tmpPath.lineTo(wing * 0.34f, -wing)
        tmpPath.lineTo(spike * 0.34f, -spike * 0.16f)
        tmpPath.lineTo(spike, 0f)
        tmpPath.lineTo(spike * 0.34f, spike * 0.16f)
        tmpPath.lineTo(wing * 0.34f, wing)
        tmpPath.close()
        fillPaint.color = if (grad === muzzleCrimsonGrad) 0xFFFF3864.toInt() else 0xFFFB923C.toInt()
        fillPaint.alpha = (fade * 185f).toInt().coerceIn(45, 200)
        canvas.drawPath(tmpPath, fillPaint)

        fillPaint.color = coreColor
        fillPaint.alpha = (fade * 210f).toInt().coerceIn(70, 220)
        canvas.drawCircle(1.8f, 0f, (radius * 0.17f).coerceIn(2.0f, 5.0f), fillPaint)
        fillPaint.alpha = 255
        canvas.restore()
    }

    private fun drawArmIK(
        canvas: Canvas,
        shX: Float,
        shY: Float,
        handX: Float,
        handY: Float,
        upperLen: Float,
        lowerLen: Float,
        bendSign: Float,
        sleeveColor: Int
    ) {
        solveTwoBoneIK(shX, shY, handX, handY, upperLen, lowerLen, bendSign)
        strokePaint.color = Colors.OUTLINE
        strokePaint.strokeWidth = 6.9f
        canvas.drawLine(shX, shY, ikElbowX, ikElbowY, strokePaint)
        canvas.drawLine(ikElbowX, ikElbowY, handX, handY, strokePaint)
        strokePaint.color = sleeveColor
        strokePaint.strokeWidth = 4.9f
        canvas.drawLine(shX, shY, ikElbowX, ikElbowY, strokePaint)
        canvas.drawLine(ikElbowX, ikElbowY, handX, handY, strokePaint)
        // Subtle elbow crease seam & NW sleeve fold highlight for connected volume
        strokePaint.color = 0x38000000
        strokePaint.strokeWidth = 1.0f
        canvas.drawCircle(ikElbowX, ikElbowY, 2.0f, fillPaint.apply { color = 0x22000000 })
        strokePaint.color = 0x2EFFFFFF
        strokePaint.strokeWidth = 1.55f
        canvas.drawLine(shX, shY, ikElbowX, ikElbowY, strokePaint)
        strokePaint.color = 0x1EFFFFFF
        strokePaint.strokeWidth = 1.15f
        canvas.drawLine(ikElbowX, ikElbowY, handX, handY, strokePaint)
    }

    private fun solveTwoBoneIK(
        ax: Float, ay: Float, bx: Float, by: Float,
        len1: Float, len2: Float, bendSign: Float
    ) {
        val dx = bx - ax
        val dy = by - ay
        val d = hypot(dx, dy).coerceIn(0.01f, (len1 + len2) * 0.995f)
        val baseAngle = kotlin.math.atan2(dy, dx)
        val cosA = ((len1 * len1 + d * d - len2 * len2) / (2f * len1 * d)).coerceIn(-1f, 1f)
        val elbowAngle = baseAngle + bendSign * acos(cosA)
        ikElbowX = ax + cos(elbowAngle) * len1
        ikElbowY = ay + sin(elbowAngle) * len1
    }

    private fun drawLayer(
        canvas: Canvas,
        layer: SpriteLayer,
        cx: Float,
        cy: Float,
        scale: Float,
        rotDeg: Float,
        alpha: Int = 255
    ) {
        bitmapPaint.colorFilter = null
        bitmapPaint.alpha = alpha
        canvas.save()
        canvas.translate(cx, cy)
        if (rotDeg != 0f) canvas.rotate(rotDeg)
        if (scale != 1f) canvas.scale(scale, scale)
        rect.set(layer.worldLeft, layer.worldTop, layer.worldLeft + layer.worldWidth, layer.worldTop + layer.worldHeight)
        canvas.drawBitmap(layer.bitmap, null, rect, bitmapPaint)
        canvas.restore()
        bitmapPaint.alpha = 255
    }

    private fun drawLayerFiltered(
        canvas: Canvas,
        layer: SpriteLayer,
        cx: Float,
        cy: Float,
        scale: Float,
        rotDeg: Float,
        filter: PorterDuffColorFilter?
    ) {
        bitmapPaint.colorFilter = filter
        bitmapPaint.alpha = 255
        canvas.save()
        canvas.translate(cx, cy)
        if (rotDeg != 0f) canvas.rotate(rotDeg)
        if (scale != 1f) canvas.scale(scale, scale)
        rect.set(layer.worldLeft, layer.worldTop, layer.worldLeft + layer.worldWidth, layer.worldTop + layer.worldHeight)
        canvas.drawBitmap(layer.bitmap, null, rect, bitmapPaint)
        canvas.restore()
        bitmapPaint.colorFilter = null
    }

    private fun drawRadialGrad(
        canvas: Canvas,
        grad: RadialGradient,
        cx: Float,
        cy: Float,
        radius: Float,
        alpha: Int
    ) {
        val r = radius.coerceAtLeast(1f)
        shaderMatrix.reset()
        shaderMatrix.setScale(r, r)
        shaderMatrix.postTranslate(cx, cy)
        grad.setLocalMatrix(shaderMatrix)
        fillPaint.shader = grad
        fillPaint.alpha = alpha.coerceIn(0, 255)
        canvas.drawCircle(cx, cy, r, fillPaint)
        fillPaint.shader = null
        fillPaint.alpha = 255
    }

    private fun presetTier(preset: GraphicsPreset, allowCloudShadows: Boolean): Int {
        val base = when (preset) {
            GraphicsPreset.LOW -> 0
            GraphicsPreset.MEDIUM -> 1
            GraphicsPreset.HIGH -> 2
            GraphicsPreset.ULTRA -> 3
        }
        return if (!allowCloudShadows) min(base, 1) else base
    }
}
