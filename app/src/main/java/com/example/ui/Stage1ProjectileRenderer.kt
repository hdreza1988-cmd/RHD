package com.example.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.game.Bullet
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure 2D 90-degree overhead stylized projectile renderer scoped exclusively
 * to Chapter 1 — Stage 1 (`Stage1DesertEnvironmentRenderer.matches(engine.currentStage)`).
 *
 * Provides readable team distinction (Player warm gold / ice-cyan vs. Hostile
 * crimson / vermilion / coral-magenta), smooth directional fading light trails,
 * restrained team-tinted glows, a bounded zero-allocation cosmetic ember pool,
 * and full compliance with [GraphicsPreset] and [AdaptivePerformanceProfile].
 *
 * Stages 2–150 continue using the untouched baseline [drawBullets].
 */
internal object Stage1ProjectileRenderer {

    private const val RAD_TO_DEG = (180.0 / PI).toFloat()
    private const val MAX_SPARKS = 48

    // Reusable Canvas primitives (zero per-frame allocations)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()
    private val tmpPath = Path()
    private val shaderMatrix = Matrix()

    // Player team palette (warm sun-gold / ivory / precision cyan)
    private const val PLAYER_GOLD_CORE = 0xFFFFFBEB.toInt()
    private const val PLAYER_GOLD_MID = 0xFFFBBF24.toInt()
    private const val PLAYER_CYAN_CORE = 0xFFF0F9FF.toInt()
    private const val PLAYER_CYAN_MID = 0xFF38BDF8.toInt()
    private const val PLAYER_EMBER_MID = 0xFFF59E0B.toInt()

    // Enemy team palette (unmistakable hostile crimson / vermilion / rose-magenta)
    private const val ENEMY_CRIMSON_CORE = 0xFFFFE4E6.toInt()
    private const val ENEMY_CRIMSON_MID = 0xFFFF3B30.toInt()
    private const val ENEMY_RAIL_MID = 0xFFFF1E56.toInt()
    private const val ENEMY_PLASMA_MID = 0xFFF43F5E.toInt()
    private const val ENEMY_FLAME_OUTER = 0xFFEA580C.toInt()

    // Cached unit-space linear trail gradients (1f -> 0f from head to tail)
    private val trailGoldGrad = LinearGradient(
        1f, 0f, 0f, 0f,
        intArrayOf(0xE8FBBF24.toInt(), 0x5CEAB308, 0x00F59E0B),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP
    )
    private val trailCyanGrad = LinearGradient(
        1f, 0f, 0f, 0f,
        intArrayOf(0xEA38BDF8.toInt(), 0x627DD3FC, 0x0038BDF8),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP
    )
    private val trailEnemyRedGrad = LinearGradient(
        1f, 0f, 0f, 0f,
        intArrayOf(0xECFF3B30.toInt(), 0x66DC2626, 0x00991B1B),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP
    )
    private val trailEnemyRailGrad = LinearGradient(
        1f, 0f, 0f, 0f,
        intArrayOf(0xF2FF1E56.toInt(), 0x70E11D48, 0x009F1239),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP
    )
    private val trailRocketEnemyGrad = LinearGradient(
        1f, 0f, 0f, 0f,
        intArrayOf(0xEBFF453A.toInt(), 0x75EA580C, 0x007F1D1D),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP
    )
    private val trailRocketPlayerGrad = LinearGradient(
        1f, 0f, 0f, 0f,
        intArrayOf(0xECFEF08A.toInt(), 0x7AEAB308, 0x00F59E0B),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP
    )

    // Cached unit-space restrained glow radial gradients
    private val glowGoldGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x5CFBBF24, 0x20F59E0B, 0x00000000),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
    )
    private val glowCyanGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x6038BDF8, 0x2438BDF8, 0x00000000),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
    )
    private val glowEnemyCrimsonGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x64FF3B30, 0x26DC2626, 0x00000000),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
    )
    private val glowEnemyFlameGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x5CEB5E28, 0x24DC2626, 0x00000000),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    // Cached sci-fi projectile glow gradients (zero per-frame alloc)
    private val glowVioletOrbGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x70A855F7, 0x286B21A8, 0x00000000),
        floatArrayOf(0f, 0.56f, 1f),
        Shader.TileMode.CLAMP
    )
    private val glowSparkCyanGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x7206B6D4, 0x280E7490, 0x00000000),
        floatArrayOf(0f, 0.54f, 1f),
        Shader.TileMode.CLAMP
    )
    private val glowBounceLimeGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x6E84CC16, 0x264D7C0F, 0x00000000),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    private val glowArcCobaltGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x6A3B82F6, 0x221D4ED8, 0x00000000),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    private val glowSplitPrismGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x74F59E0B, 0x28B45309, 0x00000000),
        floatArrayOf(0f, 0.56f, 1f),
        Shader.TileMode.CLAMP
    )
    private val glowWispPearlGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x78F472B6, 0x28BE185D, 0x00000000),
        floatArrayOf(0f, 0.56f, 1f),
        Shader.TileMode.CLAMP
    )

    // Bounded fixed-capacity cosmetic trail spark ring pool (zero heap allocations)
    private val spActive = BooleanArray(MAX_SPARKS)
    private val spX = FloatArray(MAX_SPARKS)
    private val spY = FloatArray(MAX_SPARKS)
    private val spVx = FloatArray(MAX_SPARKS)
    private val spVy = FloatArray(MAX_SPARKS)
    private val spLife = FloatArray(MAX_SPARKS)
    private val spMaxLife = FloatArray(MAX_SPARKS)
    private val spSize = FloatArray(MAX_SPARKS)
    private val spColor = IntArray(MAX_SPARKS)
    private var sparkCursor = 0
    private var lastSparkWorldTime = -1f

    fun clearCache() {
        resetEffects()
    }

    /** Reset bounded cosmetic projectile spark pool (e.g., deterministic screenshot tests). */
    fun resetEffects() {
        for (i in 0 until MAX_SPARKS) {
            spActive[i] = false
            spLife[i] = 0f
        }
        sparkCursor = 0
        lastSparkWorldTime = -1f
    }

    fun drawStage1Projectiles(
        canvas: Canvas,
        engine: GameEngine,
        preset: GraphicsPreset = engine.graphicsPreset
    ) {
        val adaptive = engine.adaptiveProfile
        val bloomMult = (preset.bloomMultiplier * adaptive.bloomScale).coerceIn(0f, 1.35f)
        val allowGlow = preset.showDynamicLighting && bloomMult > 0.05f
        val allowTrails = preset.showBulletTrails
        val allowSparks = allowTrails && allowGlow && adaptive.allowAmbientDust

        // Advance and draw bounded cosmetic spark wisps behind active bullets
        if (allowSparks) {
            advanceSparks(engine.worldTime)
        }

        val bullets = engine.bullets
        for (i in 0 until bullets.size) {
            val b = bullets[i]
            drawProjectile(canvas, b, engine.worldTime, allowTrails, allowGlow, bloomMult, allowSparks)
        }

        if (allowSparks) {
            drawActiveSparks(canvas)
        }
    }

    private fun drawProjectile(
        canvas: Canvas,
        b: Bullet,
        worldTime: Float,
        allowTrails: Boolean,
        allowGlow: Boolean,
        bloomMult: Float,
        allowSparks: Boolean
    ) {
        val spd = hypot(b.vx, b.vy).coerceAtLeast(1f)
        val dirX = b.vx / spd
        val dirY = b.vy / spd
        val angDeg = atan2(dirY, dirX) * RAD_TO_DEG
        val distFromOrigin = hypot(b.x - b.originX, b.y - b.originY)

        when (b.colorType) {
            5 -> {
                // Enemy Pyro incendiary jet: crimson-orange teardrop flame plume
                val glowR = b.radius * (1.45f + bloomMult * 0.18f)
                if (allowGlow) {
                    drawGlow(canvas, glowEnemyFlameGrad, b.x, b.y, glowR, (0.48f * bloomMult).coerceIn(0.18f, 0.72f))
                }
                canvas.save()
                canvas.translate(b.x, b.y)
                canvas.rotate(angDeg)
                fillPaint.color = ENEMY_FLAME_OUTER
                fillPaint.alpha = 200
                rect.set(-b.radius * 1.45f, -b.radius * 0.95f, b.radius * 1.05f, b.radius * 0.95f)
                canvas.drawOval(rect, fillPaint)
                fillPaint.color = ENEMY_CRIMSON_MID
                fillPaint.alpha = 225
                canvas.drawCircle(b.radius * 0.1f, 0f, b.radius * 0.78f, fillPaint)
                fillPaint.color = 0xFFFEF08A.toInt()
                fillPaint.alpha = 245
                canvas.drawCircle(b.radius * 0.35f, 0f, b.radius * 0.38f, fillPaint)
                fillPaint.alpha = 255
                canvas.restore()
            }

            6 -> {
                // Enemy Drone plasma orb (crimson-rose threat halo, distinct from cyan shields/player)
                val pulse = 0.90f + 0.10f * sin(worldTime * 22f + b.x * 0.05f)
                if (allowGlow) {
                    drawGlow(canvas, glowEnemyCrimsonGrad, b.x, b.y, b.radius * 1.70f * pulse, (0.50f * bloomMult).coerceIn(0.20f, 0.72f))
                }
                if (allowTrails) {
                    val tLen = min(22f, if (distFromOrigin > 1f) distFromOrigin else 18f)
                    drawTrail(canvas, b.x - dirX * tLen, b.y - dirY * tLen, b.x, b.y, b.radius * 1.15f, trailEnemyRailGrad, 145)
                }
                strokePaint.color = ENEMY_PLASMA_MID
                strokePaint.strokeWidth = 2.4f
                canvas.drawCircle(b.x, b.y, b.radius * 1.02f, strokePaint)
                fillPaint.color = ENEMY_PLASMA_MID
                canvas.drawCircle(b.x, b.y, b.radius * 0.76f, fillPaint)
                fillPaint.color = ENEMY_CRIMSON_CORE
                canvas.drawCircle(b.x, b.y, b.radius * 0.42f, fillPaint)
            }

            8 -> {
                // Enemy Shield Captain shockwave pulse orb (distinct hostile crimson double ring)
                if (allowGlow) {
                    drawGlow(canvas, glowEnemyCrimsonGrad, b.x, b.y, b.radius * 1.60f, (0.48f * bloomMult).coerceIn(0.20f, 0.70f))
                }
                if (allowTrails) {
                    val tLen = min(24f, if (distFromOrigin > 1f) distFromOrigin else 18f)
                    drawTrail(canvas, b.x - dirX * tLen, b.y - dirY * tLen, b.x, b.y, b.radius * 1.25f, trailEnemyRailGrad, 138)
                }
                strokePaint.color = ENEMY_CRIMSON_CORE
                strokePaint.strokeWidth = 2.6f
                canvas.drawCircle(b.x, b.y, b.radius * 1.15f, strokePaint)
                strokePaint.color = ENEMY_PLASMA_MID
                strokePaint.strokeWidth = 1.8f
                canvas.drawCircle(b.x, b.y, b.radius * 0.78f, strokePaint)
                fillPaint.color = ENEMY_CRIMSON_MID
                canvas.drawCircle(b.x, b.y, b.radius * 0.42f, fillPaint)
            }

            7 -> {
                // Enemy Rocketeer homing micro-missile (crimson flame wake + dark warhead)
                val tLen = min(40f, if (distFromOrigin > 1f) distFromOrigin + 12f else 32f)
                val tx = b.x - dirX * tLen
                val ty = b.y - dirY * tLen
                if (allowGlow) {
                    drawGlow(canvas, glowEnemyFlameGrad, b.x, b.y, b.radius * 1.85f, (0.50f * bloomMult).coerceIn(0.20f, 0.72f))
                }
                if (allowTrails) {
                    drawTrail(canvas, tx, ty, b.x, b.y, b.radius * 1.22f, trailRocketEnemyGrad, 175)
                }
                canvas.save()
                canvas.translate(b.x, b.y)
                canvas.rotate(angDeg)
                fillPaint.color = 0xFF23252A.toInt()
                rect.set(-b.radius * 1.2f, -b.radius * 0.68f, b.radius * 1.1f, b.radius * 0.68f)
                canvas.drawRoundRect(rect, 3f, 3f, fillPaint)
                fillPaint.color = ENEMY_CRIMSON_MID
                canvas.drawCircle(b.radius * 0.5f, 0f, b.radius * 0.50f, fillPaint)
                fillPaint.color = 0xFFFEF08A.toInt()
                canvas.drawCircle(-b.radius * 1.05f, 0f, b.radius * 0.45f, fillPaint)
                canvas.restore()
                if (allowSparks && ((b.x.toInt() + b.y.toInt()) and 3) == 0) {
                    spawnSpark(b.x - dirX * 8f, b.y - dirY * 8f, -dirX * 36f, -dirY * 36f, 0.16f, 2.4f, ENEMY_CRIMSON_MID)
                }
            }

            9 -> {
                // Player SPAS-12 Dragon's Breath pellet (warm molten gold-amber team palette)
                val tLen = min(22f, distFromOrigin.coerceAtLeast(8f))
                if (allowGlow) {
                    drawGlow(canvas, glowGoldGrad, b.x, b.y, b.radius * 1.60f, (0.46f * bloomMult).coerceIn(0.18f, 0.70f))
                }
                if (allowTrails) {
                    drawTrail(canvas, b.x - dirX * tLen, b.y - dirY * tLen, b.x, b.y, b.radius * 1.15f, trailGoldGrad, 165)
                }
                fillPaint.color = PLAYER_EMBER_MID
                canvas.drawCircle(b.x, b.y, b.radius * 1.08f, fillPaint)
                fillPaint.color = PLAYER_GOLD_CORE
                canvas.drawCircle(b.x, b.y, b.radius * 0.52f, fillPaint)
            }

            10 -> {
                // Player RPG-7 HE warhead rocket (olive/brass casing + warm golden exhaust cone)
                val tLen = min(46f, distFromOrigin.coerceAtLeast(12f))
                val tx = b.x - dirX * tLen
                val ty = b.y - dirY * tLen
                if (allowGlow) {
                    drawGlow(canvas, glowGoldGrad, b.x, b.y, b.radius * 1.95f, (0.52f * bloomMult).coerceIn(0.20f, 0.75f))
                }
                if (allowTrails) {
                    drawTrail(canvas, tx, ty, b.x, b.y, b.radius * 1.35f, trailRocketPlayerGrad, 185)
                }
                canvas.save()
                canvas.translate(b.x, b.y)
                canvas.rotate(angDeg)
                fillPaint.color = 0xFF3E4836.toInt()
                rect.set(-b.radius * 1.3f, -b.radius * 0.72f, b.radius * 1.15f, b.radius * 0.72f)
                canvas.drawRoundRect(rect, 3f, 3f, fillPaint)
                fillPaint.color = PLAYER_GOLD_MID
                canvas.drawCircle(b.radius * 0.6f, 0f, b.radius * 0.45f, fillPaint)
                fillPaint.color = PLAYER_GOLD_CORE
                canvas.drawCircle(-b.radius * 1.2f, 0f, b.radius * 0.48f, fillPaint)
                canvas.restore()
                if (allowSparks && ((b.x.toInt() + b.y.toInt()) and 3) == 0) {
                    spawnSpark(b.x - dirX * 9f, b.y - dirY * 9f, -dirX * 40f, -dirY * 40f, 0.17f, 2.5f, PLAYER_GOLD_MID)
                }
            }

            11 -> {
                // Sci-Fi ORB: slow large glowing violet energy orb with rotating inner halo
                val pulse = 0.90f + 0.10f * sin(worldTime * 8f + b.x * 0.03f)
                if (allowGlow) {
                    drawGlow(canvas, glowVioletOrbGrad, b.x, b.y, b.radius * 2.05f * pulse, (0.65f * bloomMult).coerceIn(0.22f, 0.85f))
                }
                strokePaint.color = 0xFFA855F7.toInt()
                strokePaint.strokeWidth = 2.8f
                canvas.drawCircle(b.x, b.y, b.radius * 1.04f, strokePaint)
                fillPaint.color = 0xFF7E22CE.toInt()
                canvas.drawCircle(b.x, b.y, b.radius * 0.78f, fillPaint)
                fillPaint.color = 0xFFE9D5FF.toInt()
                canvas.drawCircle(b.x, b.y, b.radius * 0.42f, fillPaint)
                canvas.save()
                canvas.translate(b.x, b.y)
                canvas.rotate(worldTime * 150f + b.age * 180f)
                rect.set(-b.radius * 1.24f, -b.radius * 1.24f, b.radius * 1.24f, b.radius * 1.24f)
                strokePaint.color = 0xFFE9D5FF.toInt()
                strokePaint.strokeWidth = 1.6f
                canvas.drawArc(rect, -45f, 90f, false, strokePaint)
                canvas.drawArc(rect, 135f, 90f, false, strokePaint)
                canvas.restore()
            }

            12 -> {
                // Sci-Fi SPARK: crackling cyan zigzag energy bolt with jagged polyline tail
                if (allowGlow) {
                    drawGlow(canvas, glowSparkCyanGrad, b.x, b.y, b.radius * 2.1f, (0.68f * bloomMult).coerceIn(0.24f, 0.85f))
                }
                val perpX = -dirY
                val perpY = dirX
                tmpPath.reset()
                tmpPath.moveTo(b.x, b.y)
                for (seg in 1..4) {
                    val back = seg * 8.5f
                    val jitter = sin(worldTime * 36f + seg * 2.3f + b.zigzagPhase) * 6.5f
                    tmpPath.lineTo(b.x - dirX * back + perpX * jitter, b.y - dirY * back + perpY * jitter)
                }
                strokePaint.color = 0xFF06B6D4.toInt()
                strokePaint.strokeWidth = 4.2f
                canvas.drawPath(tmpPath, strokePaint)
                strokePaint.color = 0xFFCFFAFE.toInt()
                strokePaint.strokeWidth = 1.8f
                canvas.drawPath(tmpPath, strokePaint)
                fillPaint.color = 0xFFCFFAFE.toInt()
                canvas.drawCircle(b.x, b.y, b.radius * 0.72f, fillPaint)
            }

            13 -> {
                // Sci-Fi BOUNCE: acid-lime faceted kinetic sphere with ricochet ring pips
                if (allowGlow) {
                    drawGlow(canvas, glowBounceLimeGrad, b.x, b.y, b.radius * 1.85f, (0.60f * bloomMult).coerceIn(0.22f, 0.82f))
                }
                if (allowTrails) {
                    val tLen = min(28f, distFromOrigin.coerceAtLeast(10f))
                    drawTrail(canvas, b.x - dirX * tLen, b.y - dirY * tLen, b.x, b.y, b.radius * 0.9f, trailCyanGrad, 95)
                }
                strokePaint.color = 0xFFECFCCB.toInt()
                strokePaint.strokeWidth = 2.4f
                canvas.drawCircle(b.x, b.y, b.radius * 1.08f, strokePaint)
                fillPaint.color = 0xFF65A30D.toInt()
                canvas.drawCircle(b.x, b.y, b.radius * 0.82f, fillPaint)
                fillPaint.color = 0xFFECFCCB.toInt()
                canvas.drawCircle(b.x, b.y, b.radius * 0.40f, fillPaint)
            }

            14 -> {
                // Sci-Fi ARC: wide cobalt-ice curved crescent energy blade sweep
                if (allowGlow) {
                    val gx = b.x + dirX * b.radius * 0.65f
                    val gy = b.y + dirY * b.radius * 0.65f
                    drawGlow(canvas, glowArcCobaltGrad, gx, gy, b.radius * 1.15f, (0.62f * bloomMult).coerceIn(0.22f, 0.82f))
                }
                canvas.save()
                canvas.translate(b.x, b.y)
                canvas.rotate(angDeg)
                val r = b.radius
                rect.set(-r, -r, r, r)
                strokePaint.color = 0xFF2563EB.toInt()
                strokePaint.strokeWidth = 10.5f
                canvas.drawArc(rect, -46f, 92f, false, strokePaint)
                strokePaint.color = 0xFF93C5FD.toInt()
                strokePaint.strokeWidth = 5.4f
                canvas.drawArc(rect, -44f, 88f, false, strokePaint)
                strokePaint.color = 0xFFFFFFFF.toInt()
                strokePaint.strokeWidth = 2.0f
                canvas.drawArc(rect, -40f, 80f, false, strokePaint)
                canvas.restore()
            }

            15 -> {
                // Sci-Fi SPLIT: amber-gold tri-prism diamond shard
                if (allowGlow) {
                    drawGlow(canvas, glowSplitPrismGrad, b.x, b.y, b.radius * 1.95f, (0.62f * bloomMult).coerceIn(0.22f, 0.82f))
                }
                canvas.save()
                canvas.translate(b.x, b.y)
                canvas.rotate(angDeg)
                val r = b.radius
                tmpPath.reset()
                tmpPath.moveTo(r * 1.35f, 0f)
                tmpPath.lineTo(-r * 0.65f, -r * 0.92f)
                tmpPath.lineTo(-r * 0.30f, 0f)
                tmpPath.lineTo(-r * 0.65f, r * 0.92f)
                tmpPath.close()
                fillPaint.color = 0xFFF59E0B.toInt()
                canvas.drawPath(tmpPath, fillPaint)
                strokePaint.color = 0xFFFEF08A.toInt()
                strokePaint.strokeWidth = 1.6f
                canvas.drawPath(tmpPath, strokePaint)
                fillPaint.color = 0xFFFFFFFF.toInt()
                canvas.drawCircle(r * 0.25f, 0f, r * 0.32f, fillPaint)
                canvas.restore()
            }

            16 -> {
                // Sci-Fi WISP: soft luminous pearl-rose homing light mote
                val pulse = 0.88f + 0.12f * sin(worldTime * 11f + b.age * 8f)
                if (allowGlow) {
                    drawGlow(canvas, glowWispPearlGrad, b.x, b.y, b.radius * 2.4f * pulse, (0.72f * bloomMult).coerceIn(0.25f, 0.90f))
                }
                if (allowTrails) {
                    val tLen = min(30f, distFromOrigin.coerceAtLeast(10f))
                    drawTrail(canvas, b.x - dirX * tLen, b.y - dirY * tLen, b.x, b.y, b.radius * 1.1f, trailEnemyRailGrad, 120)
                }
                fillPaint.color = 0xFFF472B6.toInt()
                canvas.drawCircle(b.x, b.y, b.radius * 0.88f * pulse, fillPaint)
                fillPaint.color = 0xFFFFF1F2.toInt()
                canvas.drawCircle(b.x, b.y, b.radius * 0.48f, fillPaint)
                if (allowSparks && ((b.x.toInt() + b.y.toInt()) and 7) == 0) {
                    spawnSpark(b.x, b.y, -dirX * 18f, -dirY * 18f, 0.22f, 2.2f, 0xFFF472B6.toInt())
                }
            }

            else -> {
                // Ballistic rounds, Heavy Tank AP shells, Sniper Rail Bolts (strictly differentiated by b.fromPlayer)
                val isCyanPlayer = b.fromPlayer && (b.colorType == 3 || b.colorType == 4)
                val isHeavyTankShell = !b.fromPlayer && b.colorType == 2
                val isEnemyRail = !b.fromPlayer && b.colorType == 4

                val rawTrailLen = when {
                    b.colorType == 4 -> 64f
                    isHeavyTankShell -> 48f
                    b.fromPlayer && b.colorType == 3 -> 40f
                    b.fromPlayer -> 34f
                    else -> 32f
                }
                val trailLen = if (b.fromPlayer) {
                    min(rawTrailLen, distFromOrigin.coerceAtLeast(8f))
                } else {
                    if (distFromOrigin > 1f) min(rawTrailLen, distFromOrigin + 12f) else rawTrailLen * 0.78f
                }
                val tx = b.x - dirX * trailLen
                val ty = b.y - dirY * trailLen

                val trailGrad = when {
                    isCyanPlayer -> trailCyanGrad
                    b.fromPlayer -> trailGoldGrad
                    isEnemyRail -> trailEnemyRailGrad
                    else -> trailEnemyRedGrad
                }
                val glowGrad = when {
                    isCyanPlayer -> glowCyanGrad
                    b.fromPlayer -> glowGoldGrad
                    else -> glowEnemyCrimsonGrad
                }
                val midColor = when {
                    isCyanPlayer -> PLAYER_CYAN_MID
                    b.fromPlayer -> PLAYER_GOLD_MID
                    isEnemyRail -> ENEMY_RAIL_MID
                    else -> ENEMY_CRIMSON_MID
                }
                val coreColor = when {
                    isCyanPlayer -> PLAYER_CYAN_CORE
                    b.fromPlayer -> PLAYER_GOLD_CORE
                    else -> ENEMY_CRIMSON_CORE
                }

                // 1. Restrained ambient projectile glow
                if (allowGlow) {
                    val glowR = b.radius * (if (isHeavyTankShell || b.colorType == 4) 1.95f else 1.60f)
                    drawGlow(canvas, glowGrad, b.x, b.y, glowR, (0.44f * bloomMult).coerceIn(0.16f, 0.68f))
                }

                // 2. Fading directional gradient light trail
                if (allowTrails) {
                    val softWidth = b.radius * (if (isHeavyTankShell) 1.85f else 1.65f)
                    drawTrail(canvas, tx, ty, b.x, b.y, softWidth, trailGrad, 155)
                }

                // 3. Sharp crisp tracer beam & team-readable head silhouette
                strokePaint.color = midColor
                strokePaint.alpha = 232
                strokePaint.strokeWidth = b.radius * (if (isHeavyTankShell) 1.35f else 1.05f)
                val coreTailLen = trailLen * 0.56f
                canvas.drawLine(b.x - dirX * coreTailLen, b.y - dirY * coreTailLen, b.x, b.y, strokePaint)
                strokePaint.alpha = 255

                canvas.save()
                canvas.translate(b.x, b.y)
                canvas.rotate(angDeg)
                if (isHeavyTankShell) {
                    // Heavy armored tank shell with dark sabot ring & hot crimson-gold core
                    fillPaint.color = 0xFF272424.toInt()
                    rect.set(-b.radius * 1.25f, -b.radius * 0.72f, b.radius * 1.05f, b.radius * 0.72f)
                    canvas.drawRoundRect(rect, 3f, 3f, fillPaint)
                    fillPaint.color = ENEMY_CRIMSON_MID
                    canvas.drawCircle(b.radius * 0.25f, 0f, b.radius * 0.58f, fillPaint)
                    fillPaint.color = coreColor
                    canvas.drawCircle(b.radius * 0.45f, 0f, b.radius * 0.30f, fillPaint)
                } else {
                    // Crisp elongated 2D tracer slug
                    val tipLen = b.radius * (if (b.colorType == 4) 1.85f else 1.35f)
                    fillPaint.color = midColor
                    rect.set(-tipLen * 0.9f, -b.radius * 0.72f, tipLen, b.radius * 0.72f)
                    canvas.drawOval(rect, fillPaint)
                    fillPaint.color = coreColor
                    rect.set(-tipLen * 0.35f, -b.radius * 0.40f, tipLen * 0.85f, b.radius * 0.40f)
                    canvas.drawOval(rect, fillPaint)
                }
                canvas.restore()

                // 4. Occasional micro-spark for heavy/high-velocity rounds when pool has headroom
                if (allowSparks && (isHeavyTankShell || b.colorType == 4) && ((b.x.toInt() + b.y.toInt()) and 7) == 0) {
                    spawnSpark(
                        b.x - dirX * 6f,
                        b.y - dirY * 6f,
                        -dirX * 34f,
                        -dirY * 34f,
                        0.13f,
                        1.9f,
                        midColor
                    )
                }
            }
        }
    }

    private fun drawTrail(
        canvas: Canvas,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        width: Float,
        grad: LinearGradient,
        alpha: Int
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val len = hypot(dx, dy)
        if (len < 1f) return
        val deg = atan2(dy, dx) * RAD_TO_DEG
        shaderMatrix.reset()
        shaderMatrix.setScale(len, 1f)
        shaderMatrix.postRotate(deg)
        shaderMatrix.postTranslate(x0, y0)
        grad.setLocalMatrix(shaderMatrix)
        trailPaint.shader = grad
        trailPaint.alpha = alpha.coerceIn(0, 255)
        trailPaint.strokeWidth = width
        canvas.drawLine(x0, y0, x1, y1, trailPaint)
        trailPaint.shader = null
        trailPaint.alpha = 255
    }

    private fun drawGlow(
        canvas: Canvas,
        grad: RadialGradient,
        cx: Float,
        cy: Float,
        radius: Float,
        alphaScale: Float
    ) {
        val r = radius.coerceAtLeast(1f)
        shaderMatrix.reset()
        shaderMatrix.setScale(r, r)
        shaderMatrix.postTranslate(cx, cy)
        grad.setLocalMatrix(shaderMatrix)
        fillPaint.shader = grad
        fillPaint.alpha = (alphaScale * 255f).toInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, r, fillPaint)
        fillPaint.shader = null
        fillPaint.alpha = 255
    }

    private fun spawnSpark(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        life: Float,
        size: Float,
        color: Int
    ) {
        val idx = sparkCursor
        sparkCursor = (sparkCursor + 1) % MAX_SPARKS
        spActive[idx] = true
        spX[idx] = x
        spY[idx] = y
        spVx[idx] = vx
        spVy[idx] = vy
        spLife[idx] = life
        spMaxLife[idx] = life
        spSize[idx] = size
        spColor[idx] = color
    }

    private fun advanceSparks(worldTime: Float) {
        val dt = if (lastSparkWorldTime < 0f || worldTime < lastSparkWorldTime || worldTime - lastSparkWorldTime > 0.35f) {
            lastSparkWorldTime = worldTime
            0f
        } else {
            val delta = (worldTime - lastSparkWorldTime).coerceIn(0f, 0.05f)
            lastSparkWorldTime = worldTime
            delta
        }
        if (dt <= 0f) return
        for (i in 0 until MAX_SPARKS) {
            if (!spActive[i]) continue
            spLife[i] -= dt
            if (spLife[i] <= 0f) {
                spActive[i] = false
                continue
            }
            spX[i] += spVx[i] * dt
            spY[i] += spVy[i] * dt
        }
    }

    private fun drawActiveSparks(canvas: Canvas) {
        for (i in 0 until MAX_SPARKS) {
            if (!spActive[i]) continue
            val t = (spLife[i] / spMaxLife[i].coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            fillPaint.color = spColor[i]
            fillPaint.alpha = (t * 130f).toInt().coerceIn(0, 255)
            canvas.drawCircle(spX[i], spY[i], spSize[i] * (0.4f + 0.6f * t), fillPaint)
        }
        fillPaint.alpha = 255
    }
}
