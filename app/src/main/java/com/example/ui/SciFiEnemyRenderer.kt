package com.example.ui

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.StageMapTheme
import com.example.ui.SciFiEnemySpriteCache.Colors
import com.example.ui.Stage1EnemySpriteCache.SpriteLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Dedicated pure 2D 90-degree top-down renderer for the 10 fictional sci-fi enemy
 * archetypes. Uses ONLY the bespoke multi-layer sprites baked in [SciFiEnemySpriteCache]
 * with unique silhouette-specific animation routines per archetype (zero fallback to
 * humanoid soldier bodies, zero per-frame allocations).
 */
internal object SciFiEnemyRenderer {

    private const val RAD_TO_DEG = (180.0 / PI).toFloat()
    private const val SHADOW_UMBRA_X = 2.6f
    private const val SHADOW_UMBRA_Y = 3.2f
    private const val SHADOW_PENUMBRA_X = 6.2f
    private const val SHADOW_PENUMBRA_Y = 7.8f

    // Pre-allocated drawing primitives (zero per-frame allocations)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private val tmpPath = Path()
    private val shaderMatrix = Matrix()
    private val dashAuraEffect = DashPathEffect(floatArrayOf(14f, 11f), 0f)

    // Cached unit-space radial glow gradients tinted per archetype
    private val pulseGlowGrad = glowGrad(Colors.PULSE_HI, Colors.PULSE_MID)
    private val orbGlowGrad = glowGrad(Colors.ORB_HI, Colors.ORB_MID)
    private val sparkGlowGrad = glowGrad(Colors.SPARK_HI, Colors.SPARK_MID)
    private val glyphGlowGrad = glowGrad(Colors.GOLD_HI, Colors.GLYPH_MID)
    private val mistGlowGrad = glowGrad(Colors.MIST_HI, Colors.MIST_MID)
    private val bounceGlowGrad = glowGrad(Colors.BOUNCE_HI, Colors.BOUNCE_MID)
    private val arcGlowGrad = glowGrad(Colors.ARC_ICE, Colors.ARC_MID)
    private val splitGlowGrad = glowGrad(Colors.SPLIT_HI, Colors.SPLIT_MID)
    private val wispGlowGrad = glowGrad(Colors.WISP_HI, Colors.WISP_MID)
    private val novaGlowGrad = glowGrad(Colors.NOVA_HI, Colors.NOVA_MID)

    private fun glowGrad(inner: Int, mid: Int): RadialGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(
            (0x90 shl 24) or (inner and 0x00FFFFFF),
            (0x44 shl 24) or (mid and 0x00FFFFFF),
            0x00000000
        ),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
    )

    fun visualScaleFor(kind: EnemyKind): Float = when (kind) {
        EnemyKind.PULSE -> 1.46f
        EnemyKind.ORB -> 1.44f
        EnemyKind.SPARK -> 1.42f
        EnemyKind.GLYPH -> 1.46f
        EnemyKind.MIST -> 1.50f
        EnemyKind.BOUNCE -> 1.42f
        EnemyKind.ARC -> 1.42f
        EnemyKind.SPLIT -> 1.40f
        EnemyKind.WISP -> 1.40f
        EnemyKind.NOVA -> 1.58f
        else -> 1.42f
    }

    fun draw(
        canvas: Canvas,
        e: EnemyEntity,
        worldTime: Float,
        tier: Int,
        activeFilter: PorterDuffColorFilter?,
        @Suppress("UNUSED_PARAMETER") theme: StageMapTheme
    ) {
        val sprites = SciFiEnemySpriteCache.getSprites()[e.kind] ?: return
        val scale = visualScaleFor(e.kind)
        val isHit = e.hitFlash > 0.22f
        val speed = hypot(e.vx, e.vy)
        val moveBlend = (speed / 72f).coerceIn(0f, 1f)
        val aimDeg = e.aimAngle * RAD_TO_DEG

        // 1. World-space charging telegraphs
        drawTelegraphs(canvas, e, worldTime, scale)

        // 2. Archetype-specific floating/grounded contact shadow
        val hoverY = when (e.kind) {
            EnemyKind.ORB -> sin(worldTime * 3.8f + e.id * 1.1f) * 3.2f
            EnemyKind.GLYPH -> sin(worldTime * 2.6f + e.id * 0.9f) * 2.6f
            EnemyKind.WISP -> sin(worldTime * 5.2f + e.id * 1.7f) * 3.8f
            EnemyKind.SPLIT -> sin(worldTime * 3.2f + e.id * 0.7f) * 2.0f
            else -> 0f
        }
        if (tier >= 1) {
            drawLayer(
                canvas, sprites.shadow,
                e.x + SHADOW_PENUMBRA_X * scale * 0.62f,
                e.y + SHADOW_PENUMBRA_Y * scale * 0.62f,
                scale * (1.02f - hoverY * 0.012f),
                if (e.kind == EnemyKind.ORB || e.kind == EnemyKind.ARC) aimDeg else 0f,
                alpha = if (hoverY != 0f) 0x8E else 0xB8
            )
        }
        drawLayer(
            canvas, sprites.shadow,
            e.x + SHADOW_UMBRA_X * scale * 0.50f,
            e.y + SHADOW_UMBRA_Y * scale * 0.50f,
            scale * (0.86f - hoverY * 0.010f),
            if (e.kind == EnemyKind.ORB || e.kind == EnemyKind.ARC) aimDeg else 0f,
            alpha = if (hoverY != 0f) 0x9C else 0xD2
        )

        // 3. Dispatch to bespoke archetype body & animation
        canvas.save()
        canvas.translate(e.x, e.y + hoverY)
        canvas.scale(scale, scale)

        when (e.kind) {
            EnemyKind.PULSE -> drawPulse(canvas, e, worldTime, sprites, activeFilter, isHit, tier, aimDeg)
            EnemyKind.ORB -> drawOrb(canvas, e, worldTime, sprites, activeFilter, isHit, tier, aimDeg)
            EnemyKind.SPARK -> drawSpark(canvas, e, worldTime, sprites, activeFilter, isHit, tier, aimDeg, moveBlend)
            EnemyKind.GLYPH -> drawGlyph(canvas, e, worldTime, sprites, activeFilter, isHit, tier, aimDeg)
            EnemyKind.MIST -> drawMist(canvas, e, worldTime, sprites, activeFilter, isHit, tier, aimDeg, moveBlend)
            EnemyKind.BOUNCE -> drawBounce(canvas, e, worldTime, sprites, activeFilter, isHit, tier, aimDeg, speed)
            EnemyKind.ARC -> drawArc(canvas, e, worldTime, sprites, activeFilter, isHit, tier, aimDeg, moveBlend)
            EnemyKind.SPLIT -> drawSplit(canvas, e, worldTime, sprites, activeFilter, isHit, tier, aimDeg)
            EnemyKind.WISP -> drawWisp(canvas, e, worldTime, sprites, activeFilter, isHit, tier, aimDeg, moveBlend)
            EnemyKind.NOVA -> drawNova(canvas, e, worldTime, sprites, activeFilter, isHit, tier, aimDeg)
            else -> Unit
        }

        canvas.restore()

        // 4. Clean status rings (burn / slow)
        drawStatusOverlay(canvas, e, worldTime, scale)
    }

    private fun drawTelegraphs(canvas: Canvas, e: EnemyEntity, worldTime: Float, scale: Float) {
        when (e.kind) {
            EnemyKind.PULSE -> if (e.chargeTimer > 0f) {
                val charge = (1f - e.chargeTimer / 0.72f).coerceIn(0f, 1f)
                strokePaint.pathEffect = dashAuraEffect
                strokePaint.color = Colors.PULSE_HI
                strokePaint.alpha = (110 + charge * 135).toInt()
                strokePaint.strokeWidth = 2.8f
                canvas.drawCircle(e.x, e.y, 44f + (1f - charge) * 44f, strokePaint)
                strokePaint.pathEffect = null
                strokePaint.alpha = 255
            }
            EnemyKind.NOVA -> if (e.chargeTimer > 0f) {
                val charge = (1f - e.chargeTimer / 1.55f).coerceIn(0f, 1f)
                strokePaint.pathEffect = dashAuraEffect
                strokePaint.color = Colors.NOVA_MID
                strokePaint.alpha = (96 + charge * 150).toInt()
                strokePaint.strokeWidth = 3.4f
                canvas.drawCircle(e.x, e.y, 64f + (1f - charge) * 86f, strokePaint)
                strokePaint.pathEffect = null
                strokePaint.color = Colors.NOVA_HI
                strokePaint.alpha = (charge * 195f).toInt()
                strokePaint.strokeWidth = 2.2f
                canvas.drawCircle(e.x, e.y, 38f * scale + charge * 22f, strokePaint)
                strokePaint.alpha = 255
            }
            EnemyKind.GLYPH -> if (e.fireTimer in 0f..0.65f) {
                val pulse = 0.55f + 0.45f * sin(worldTime * 16f + e.id)
                strokePaint.color = Colors.GOLD_MID
                strokePaint.alpha = (pulse * 145f).toInt()
                strokePaint.strokeWidth = 1.9f
                canvas.drawCircle(e.x, e.y, 30f * scale, strokePaint)
                strokePaint.alpha = 255
            }
            else -> Unit
        }
    }

    // 1. PULSE — Hexagonal titanium acoustic resonator + breathing 3-vane ring + glowing seafoam cap
    private fun drawPulse(
        canvas: Canvas, e: EnemyEntity, worldTime: Float,
        s: SciFiEnemySpriteCache.ArchetypeSprites, filter: PorterDuffColorFilter?,
        isHit: Boolean, tier: Int, aimDeg: Float
    ) {
        val charging = e.chargeTimer > 0f
        val pulseFreq = if (charging) 18f else 4.2f
        val breath = sin(worldTime * pulseFreq + e.id * 1.1f)
        val vaneScale = 1f + breath * (if (charging) 0.14f else 0.08f)
        val vaneRot = aimDeg + sin(worldTime * 2.2f + e.id) * 14f

        if (tier >= 1 && !isHit) {
            drawRadialGlow(canvas, pulseGlowGrad, 0f, 0f, if (charging) 34f else 26f, if (charging) 180 else 95)
        }
        drawLayerFiltered(canvas, s.baseBody, 0f, 0f, 1f + breath * 0.025f, aimDeg, filter)
        s.dynamicPart?.let { vanes ->
            drawLayerFiltered(canvas, vanes, 0f, 0f, vaneScale, vaneRot, filter)
        }
        s.crownOrCap?.let { cap ->
            val capScale = 1f + abs(breath) * (if (charging) 0.24f else 0.10f)
            drawLayerFiltered(canvas, cap, 0f, 0f, capScale, 0f, filter)
        }
    }

    // 2. ORB — Porcelain teardrop talon cradle + orbiting moonlet ring around captive violet sphere
    private fun drawOrb(
        canvas: Canvas, e: EnemyEntity, worldTime: Float,
        s: SciFiEnemySpriteCache.ArchetypeSprites, filter: PorterDuffColorFilter?,
        isHit: Boolean, tier: Int, aimDeg: Float
    ) {
        val pulse = 0.7f + 0.3f * sin(worldTime * 5.6f + e.id)
        val bank = sin(worldTime * 2.9f + e.id) * 5.5f
        canvas.rotate(aimDeg + bank)

        if (tier >= 1 && !isHit) {
            drawRadialGlow(canvas, orbGlowGrad, 11.5f, 0f, 20f + pulse * 6f, (105 + pulse * 80).toInt())
        }
        drawLayerFiltered(canvas, s.baseBody, 0f, 0f, 1f, 0f, filter)
        s.dynamicPart?.let { ring ->
            val ringDeg = (worldTime * 115f + e.id * 48f) % 360f
            drawLayerFiltered(canvas, ring, 11.5f, 0f, 0.94f + pulse * 0.08f, ringDeg, filter)
        }
    }

    // 3. SPARK — Triangular carbon hull + oversized twin copper Tesla coils with live crackling arc
    private fun drawSpark(
        canvas: Canvas, e: EnemyEntity, worldTime: Float,
        s: SciFiEnemySpriteCache.ArchetypeSprites, filter: PorterDuffColorFilter?,
        isHit: Boolean, tier: Int, aimDeg: Float, moveBlend: Float
    ) {
        val jitterX = sin(worldTime * 46f + e.id * 3f) * (0.45f + moveBlend * 0.35f)
        val jitterY = cos(worldTime * 52f + e.id * 2f) * (0.45f + moveBlend * 0.35f)
        canvas.translate(jitterX, jitterY)
        canvas.rotate(aimDeg)

        val firing = e.muzzleFlashTimer > 0f || e.fireTimer < 0.25f
        if (tier >= 1 && !isHit) {
            drawRadialGlow(canvas, sparkGlowGrad, 19.5f, 0f, if (firing) 24f else 17f, if (firing) 195 else 105)
        }
        drawLayerFiltered(canvas, s.baseBody, 0f, 0f, 1f, 0f, filter)

        // Live crackling cyan zigzag lightning arc leaping between twin copper coil tips
        if (!isHit) {
            val tipX = 20.5f
            val yTop = -14.2f
            val yBot = 14.2f
            val seg = 4
            tmpPath.reset()
            tmpPath.moveTo(tipX, yTop)
            for (i in 1 until seg) {
                val t = i.toFloat() / seg
                val y = yTop + (yBot - yTop) * t
                val jag = sin(worldTime * 38f + i * 7.3f + e.id * 2.1f) * (if (firing) 5.8f else 3.2f)
                tmpPath.lineTo(tipX + jag, y)
            }
            tmpPath.lineTo(tipX, yBot)

            strokePaint.color = Colors.SPARK_MID
            strokePaint.alpha = if (firing) 235 else 165
            strokePaint.strokeWidth = if (firing) 3.4f else 2.2f
            canvas.drawPath(tmpPath, strokePaint)
            strokePaint.color = Colors.SPARK_HI
            strokePaint.alpha = if (firing) 255 else 210
            strokePaint.strokeWidth = if (firing) 1.5f else 1.0f
            canvas.drawPath(tmpPath, strokePaint)
            strokePaint.alpha = 255
        }
    }

    // 4. GLYPH — Royal indigo diamond velvet mantle + 4 detached floating orbiting rune tablets
    private fun drawGlyph(
        canvas: Canvas, e: EnemyEntity, worldTime: Float,
        s: SciFiEnemySpriteCache.ArchetypeSprites, filter: PorterDuffColorFilter?,
        isHit: Boolean, tier: Int, aimDeg: Float
    ) {
        val breath = 1f + sin(worldTime * 2.6f + e.id) * 0.03f
        val orbitDeg = (worldTime * 48f + e.id * 45f) % 360f
        if (tier >= 1 && !isHit) {
            drawRadialGlow(canvas, glyphGlowGrad, 0f, 0f, 30f, 92)
        }
        drawLayerFiltered(canvas, s.baseBody, 0f, 0f, breath, aimDeg, filter)
        s.dynamicPart?.let { tablets ->
            drawLayerFiltered(canvas, tablets, 0f, 0f, 1.02f + sin(worldTime * 4f + e.id) * 0.05f, orbitDeg, filter)
        }
    }

    // 5. MIST — Bulbous olive hazmat turtle shell + 3 glossy emerald domes + venting vapor puffs
    private fun drawMist(
        canvas: Canvas, e: EnemyEntity, worldTime: Float,
        s: SciFiEnemySpriteCache.ArchetypeSprites, filter: PorterDuffColorFilter?,
        isHit: Boolean, tier: Int, aimDeg: Float, moveBlend: Float
    ) {
        val waddleDeg = sin(e.walkPhase) * 6.5f * moveBlend
        canvas.rotate(aimDeg + waddleDeg)
        val breath = 1f + sin(worldTime * 3.0f + e.id) * 0.03f

        drawLayerFiltered(canvas, s.baseBody, 0f, 0f, breath, 0f, filter)
        if (!isHit) {
            if (tier >= 1) {
                val p = 0.65f + 0.35f * sin(worldTime * 4.5f + e.id)
                drawRadialGlow(canvas, mistGlowGrad, -6.5f, 0f, 20f, (p * 115f).toInt())
            }
            // 3 soft drifting emerald mist puffs venting from front brass diffuser nozzle
            for (k in 0..2) {
                val phase = ((worldTime * 1.45f + k * 0.33f + e.id * 0.19f) % 1f)
                val px = 24.5f + phase * 14f
                val py = sin(worldTime * 4f + k * 2.1f + e.id) * (2.5f + phase * 4.5f)
                val r = 2.6f + phase * 4.6f
                fillPaint.color = if (k == 0) Colors.MIST_HI else Colors.MIST_MID
                fillPaint.alpha = ((1f - phase) * 145f).toInt().coerceIn(0, 150)
                canvas.drawCircle(px, py, r, fillPaint)
            }
            fillPaint.alpha = 255
        }
    }

    // 6. BOUNCE — Stationary aimed gunmetal gyro-core + rapidly spinning 4-pad acid-lime bumper
    private fun drawBounce(
        canvas: Canvas, e: EnemyEntity, worldTime: Float,
        s: SciFiEnemySpriteCache.ArchetypeSprites, filter: PorterDuffColorFilter?,
        isHit: Boolean, tier: Int, aimDeg: Float, speed: Float
    ) {
        val spinSpeed = 145f + speed * 1.4f
        val wheelDeg = (worldTime * spinSpeed + e.id * 53f) % 360f
        if (tier >= 1 && !isHit) {
            drawRadialGlow(canvas, bounceGlowGrad, 0f, 0f, 26f, 88)
        }
        s.dynamicPart?.let { bumper ->
            drawLayerFiltered(canvas, bumper, 0f, 0f, 1f, wheelDeg, filter)
        }
        drawLayerFiltered(canvas, s.baseBody, 0f, 0f, 1f, aimDeg, filter)
    }

    // 7. ARC — Sleek cobalt arrow duelist + sweeping chrome crescent scythe-wings
    private fun drawArc(
        canvas: Canvas, e: EnemyEntity, worldTime: Float,
        s: SciFiEnemySpriteCache.ArchetypeSprites, filter: PorterDuffColorFilter?,
        isHit: Boolean, tier: Int, aimDeg: Float, moveBlend: Float
    ) {
        val attacking = e.muzzleFlashTimer > 0f
        val swingDeg = if (attacking) {
            28f
        } else {
            sin(worldTime * (4.2f + moveBlend * 3.8f) + e.id * 1.3f) * 11f
        }
        canvas.rotate(aimDeg)
        if (tier >= 1 && !isHit) {
            drawRadialGlow(canvas, arcGlowGrad, 6f, 0f, if (attacking) 32f else 22f, if (attacking) 160 else 78)
        }
        s.dynamicPart?.let { wings ->
            drawLayerFiltered(canvas, wings, 0f, 0f, if (attacking) 1.09f else 1f, swingDeg, filter)
        }
        drawLayerFiltered(canvas, s.baseBody, if (attacking) 2.2f else 0f, 0f, 1f, 0f, filter)
    }

    // 8. SPLIT — Continuously rotating 3-pointed faceted amber quartz tri-star prism
    private fun drawSplit(
        canvas: Canvas, e: EnemyEntity, worldTime: Float,
        s: SciFiEnemySpriteCache.ArchetypeSprites, filter: PorterDuffColorFilter?,
        isHit: Boolean, tier: Int, aimDeg: Float
    ) {
        val rotDeg = (aimDeg + worldTime * 54f + e.id * 40f) % 360f
        val pulse = 1f + sin(worldTime * 5.2f + e.id) * 0.045f
        if (tier >= 1 && !isHit) {
            drawRadialGlow(canvas, splitGlowGrad, 0f, 0f, 29f, 108)
        }
        drawLayerFiltered(canvas, s.baseBody, 0f, 0f, pulse, rotDeg, filter)
        if (!isHit) {
            val glint = 0.6f + 0.4f * sin(worldTime * 9.5f + e.id)
            fillPaint.color = Colors.SPLIT_HI
            fillPaint.alpha = (glint * 210f).toInt()
            canvas.drawCircle(0f, 0f, 3.2f + glint * 1.8f, fillPaint)
            fillPaint.alpha = 255
        }
    }

    // 9. WISP — Delicate gold-caged rose-pearl lantern + rapidly fluttering moth petal wings
    private fun drawWisp(
        canvas: Canvas, e: EnemyEntity, worldTime: Float,
        s: SciFiEnemySpriteCache.ArchetypeSprites, filter: PorterDuffColorFilter?,
        isHit: Boolean, tier: Int, aimDeg: Float, moveBlend: Float
    ) {
        val flapSpeed = 12.5f + moveBlend * 5.5f
        val wingScaleY = 0.68f + 0.34f * abs(sin(worldTime * flapSpeed + e.id * 1.5f))
        canvas.rotate(aimDeg)
        if (!isHit) {
            // Trailing gentle rose-pearl glowing motes behind lantern
            for (k in 0..2) {
                val trailPhase = (worldTime * 2.2f + k * 0.33f) % 1f
                val mx = -10f - k * 7.5f - trailPhase * 5f
                val my = sin(worldTime * 6f + k * 1.9f + e.id) * 4.5f
                fillPaint.color = if (k == 0) Colors.WISP_HI else Colors.WISP_MID
                fillPaint.alpha = ((1f - trailPhase * 0.7f) * 165f).toInt()
                canvas.drawCircle(mx, my, 2.2f - k * 0.45f, fillPaint)
            }
            fillPaint.alpha = 255
            if (tier >= 1) {
                drawRadialGlow(canvas, wispGlowGrad, 0f, 0f, 26f, 118)
            }
        }
        s.dynamicPart?.let { wings ->
            canvas.save()
            canvas.scale(1f, wingScaleY)
            drawLayerFiltered(canvas, wings, 0f, 0f, 1f, 0f, filter)
            canvas.restore()
        }
        drawLayerFiltered(canvas, s.baseBody, 0f, 0f, 1f + sin(worldTime * 6f + e.id) * 0.04f, 0f, filter)
    }

    // 10. NOVA — Wide obsidian 6-petal dreadnought crown + blazing supernova furnace core
    private fun drawNova(
        canvas: Canvas, e: EnemyEntity, worldTime: Float,
        s: SciFiEnemySpriteCache.ArchetypeSprites, filter: PorterDuffColorFilter?,
        isHit: Boolean, tier: Int, aimDeg: Float
    ) {
        val charging = e.chargeTimer > 0f
        val spinRate = if (charging) 130f else 28f
        val petalDeg = (worldTime * spinRate + e.id * 30f) % 360f
        val pulse = 1f + sin(worldTime * (if (charging) 15f else 3.4f) + e.id) * (if (charging) 0.08f else 0.035f)
        if (tier >= 1 && !isHit) {
            drawRadialGlow(canvas, novaGlowGrad, 0f, 0f, if (charging) 40f else 32f, if (charging) 215 else 120)
        }
        s.dynamicPart?.let { petals ->
            drawLayerFiltered(canvas, petals, 0f, 0f, pulse, petalDeg, filter)
        }
        drawLayerFiltered(canvas, s.baseBody, 0f, 0f, 1f + (pulse - 1f) * 0.5f, aimDeg - petalDeg * 0.35f, filter)
        if (!isHit) {
            fillPaint.color = 0xFFFFFFFF.toInt()
            fillPaint.alpha = if (charging) 250 else 185
            canvas.drawCircle(0f, 0f, if (charging) 5.8f else 3.6f, fillPaint)
            fillPaint.alpha = 255
        }
    }

    private fun drawStatusOverlay(canvas: Canvas, e: EnemyEntity, worldTime: Float, scale: Float) {
        if (e.burnTimer > 0f) {
            val flicker = 0.7f + 0.3f * sin(worldTime * 19f + e.id)
            strokePaint.color = 0xFFF97316.toInt()
            strokePaint.alpha = (flicker * 165).toInt()
            strokePaint.strokeWidth = 2.6f
            canvas.drawCircle(e.x, e.y, 20f * scale, strokePaint)
            strokePaint.alpha = 255
        }
        if (e.slowTimer > 0f) {
            strokePaint.color = 0xFF38BDF8.toInt()
            strokePaint.alpha = 140
            strokePaint.strokeWidth = 2.2f
            canvas.drawCircle(e.x, e.y, 22f * scale, strokePaint)
            strokePaint.alpha = 255
        }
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

    private fun drawRadialGlow(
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
}
