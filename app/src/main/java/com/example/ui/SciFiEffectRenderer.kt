package com.example.ui

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.SciFiFieldEffect
import com.example.game.SciFiFieldKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure 2D top-down renderer for bounded fictional sci-fi area/ring/field effects:
 * - [SciFiFieldKind.PULSE_RING]: expanding astral-teal energy ring
 * - [SciFiFieldKind.GLYPH_FIELD]: delayed royal-indigo & gold ground sigil field
 * - [SciFiFieldKind.MIST_CLOUD]: drifting translucent emerald-jade energy cloud
 * - [SciFiFieldKind.NOVA_PULSE]: large magenta-white expanding shockwave pulse
 *
 * Uses cached unit-space gradients, reusable Paint/RectF/Matrix primitives (zero
 * per-frame heap allocations), and respects [GraphicsPreset] and
 * [AdaptivePerformanceProfile].
 */
internal object SciFiEffectRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private val shaderMatrix = Matrix()
    private val dashEffect = DashPathEffect(floatArrayOf(12f, 9f), 0f)

    // Cached unit-space radial gradients positioned via shaderMatrix (zero per-frame alloc)
    private val pulseRingGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x00000000, 0x00000000, 0x6214B8A6, 0x005EEAD4),
        floatArrayOf(0f, 0.72f, 0.90f, 1f),
        Shader.TileMode.CLAMP
    )
    private val glyphFillGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x526366F1, 0x264338CA, 0x00000000),
        floatArrayOf(0f, 0.68f, 1f),
        Shader.TileMode.CLAMP
    )
    private val mistCloudGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x6410B981, 0x38059669, 0x0010B981),
        floatArrayOf(0f, 0.56f, 1f),
        Shader.TileMode.CLAMP
    )
    private val novaWaveGrad = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0x00000000, 0x00000000, 0x70EC4899, 0x00FDF2F8),
        floatArrayOf(0f, 0.68f, 0.88f, 1f),
        Shader.TileMode.CLAMP
    )

    fun drawFieldsAndEffects(
        canvas: Canvas,
        engine: GameEngine,
        preset: GraphicsPreset = engine.graphicsPreset
    ) {
        val effects = engine.sciFiEffects
        if (effects.isEmpty()) return
        val allowGlow = preset.showDynamicLighting && engine.adaptiveProfile.bloomScale > 0.08f
        val bloomMult = (preset.bloomMultiplier * engine.adaptiveProfile.bloomScale).coerceIn(0.2f, 1.3f)
        val t = engine.worldTime

        for (i in 0 until effects.size) {
            val fx = effects[i]
            when (fx.kind) {
                SciFiFieldKind.PULSE_RING -> drawPulseRing(canvas, fx, t, allowGlow, bloomMult)
                SciFiFieldKind.GLYPH_FIELD -> drawGlyphField(canvas, fx, t, allowGlow, bloomMult)
                SciFiFieldKind.MIST_CLOUD -> drawMistCloud(canvas, fx, t, allowGlow, bloomMult)
                SciFiFieldKind.NOVA_PULSE -> drawNovaPulse(canvas, fx, t, allowGlow, bloomMult)
            }
        }
        fillPaint.alpha = 255
        strokePaint.alpha = 255
        strokePaint.pathEffect = null
    }

    private fun drawPulseRing(
        canvas: Canvas,
        fx: SciFiFieldEffect,
        worldTime: Float,
        allowGlow: Boolean,
        bloomMult: Float
    ) {
        val progress = (1f - fx.activeTimer / fx.activeDuration.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
        val fade = (1f - progress * 0.85f).coerceIn(0.12f, 1f)
        val r = fx.currentRadius.coerceAtLeast(8f)

        if (allowGlow) {
            drawScaledGrad(canvas, pulseRingGrad, fx.x, fx.y, r + 14f, fade * 0.72f * bloomMult)
        }
        // Dashed outer edge + crisp luminous perimeter ring
        strokePaint.pathEffect = dashEffect
        strokePaint.color = 0xFF14B8A6.toInt()
        strokePaint.alpha = (fade * 140f).toInt()
        strokePaint.strokeWidth = 6.5f
        canvas.drawCircle(fx.x, fx.y, r, strokePaint)
        strokePaint.pathEffect = null

        strokePaint.color = 0xFF5EEAD4.toInt()
        strokePaint.alpha = (fade * 235f).toInt()
        strokePaint.strokeWidth = 2.6f
        canvas.drawCircle(fx.x, fx.y, r, strokePaint)

        // Subtle inner secondary echo ring
        val innerR = (r - 12f).coerceAtLeast(4f)
        strokePaint.color = 0xFFCCFBF1.toInt()
        strokePaint.alpha = (fade * 110f * (0.7f + 0.3f * sin(worldTime * 12f + fx.phaseOffset))).toInt()
        strokePaint.strokeWidth = 1.4f
        canvas.drawCircle(fx.x, fx.y, innerR, strokePaint)
    }

    private fun drawGlyphField(
        canvas: Canvas,
        fx: SciFiFieldEffect,
        worldTime: Float,
        allowGlow: Boolean,
        bloomMult: Float
    ) {
        val r = fx.maxRadius
        if (fx.telegraphTimer > 0f) {
            val charge = (1f - fx.telegraphTimer / fx.telegraphDuration.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            if (allowGlow) {
                drawScaledGrad(canvas, glyphFillGrad, fx.x, fx.y, r, (0.28f + charge * 0.42f) * bloomMult)
            }
            // Outer warning ring
            strokePaint.pathEffect = dashEffect
            strokePaint.color = 0xFF6366F1.toInt()
            strokePaint.alpha = (120 + charge * 120).toInt()
            strokePaint.strokeWidth = 2.8f
            canvas.drawCircle(fx.x, fx.y, r, strokePaint)
            strokePaint.pathEffect = null

            // Growing radial fill sigil
            val innerR = r * charge
            fillPaint.color = 0xFF6366F1.toInt()
            fillPaint.alpha = (28 + charge * 56).toInt()
            canvas.drawCircle(fx.x, fx.y, innerR, fillPaint)

            // Rotating inscribed geometric hex-glyph lines
            canvas.save()
            canvas.translate(fx.x, fx.y)
            canvas.rotate(worldTime * 28f + fx.phaseOffset * 57f)
            strokePaint.color = 0xFFFDE047.toInt()
            strokePaint.alpha = (95 + charge * 155).toInt()
            strokePaint.strokeWidth = 1.9f
            canvas.drawCircle(0f, 0f, r * 0.86f, strokePaint)
            for (k in 0..2) {
                val a0 = k * (PI.toFloat() / 3f)
                val a1 = a0 + PI.toFloat()
                canvas.drawLine(cos(a0) * r * 0.86f, sin(a0) * r * 0.86f, cos(a1) * r * 0.86f, sin(a1) * r * 0.86f, strokePaint)
            }
            val sq = r * 0.50f * (0.65f + 0.35f * charge)
            rect.set(-sq, -sq, sq, sq)
            canvas.drawRect(rect, strokePaint)
            canvas.restore()
        } else {
            // Brief unmistakable active pulse flash
            val t = (fx.activeTimer / fx.activeDuration.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            if (allowGlow) {
                drawScaledGrad(canvas, glyphFillGrad, fx.x, fx.y, r * 1.12f, t * 0.92f * bloomMult)
            }
            fillPaint.color = 0xFFFDE047.toInt()
            fillPaint.alpha = (t * 140f).toInt()
            canvas.drawCircle(fx.x, fx.y, r * (0.94f + (1f - t) * 0.08f), fillPaint)
            strokePaint.color = 0xFFFFFFFF.toInt()
            strokePaint.alpha = (t * 235f).toInt()
            strokePaint.strokeWidth = 3.4f
            canvas.drawCircle(fx.x, fx.y, r, strokePaint)
        }
    }

    private fun drawMistCloud(
        canvas: Canvas,
        fx: SciFiFieldEffect,
        worldTime: Float,
        allowGlow: Boolean,
        bloomMult: Float
    ) {
        val alphaScale = if (fx.telegraphTimer > 0f) {
            0.35f + 0.45f * (1f - fx.telegraphTimer / fx.telegraphDuration.coerceAtLeast(0.01f))
        } else {
            (fx.activeTimer / 0.7f).coerceIn(0f, 1f)
        }
        val r = fx.maxRadius
        // Layered drifting translucent jade-emerald cloud lobes
        if (allowGlow) {
            drawScaledGrad(canvas, mistCloudGrad, fx.x, fx.y, r * 1.05f, alphaScale * 0.85f * bloomMult)
        }
        for (k in 0..2) {
            val a = worldTime * 0.75f + fx.phaseOffset + k * 2.094f
            val lx = fx.x + cos(a) * (r * 0.24f)
            val ly = fx.y + sin(a) * (r * 0.20f)
            val lr = r * (0.56f + 0.08f * sin(worldTime * 2.5f + k))
            fillPaint.color = 0xFF10B981.toInt()
            fillPaint.alpha = (alphaScale * 56f).toInt()
            canvas.drawCircle(lx, ly, lr, fillPaint)
        }
        // Subtle dashed boundary ring so player knows the exact hazard edge
        strokePaint.pathEffect = dashEffect
        strokePaint.color = 0xFFA7F3D0.toInt()
        strokePaint.alpha = (alphaScale * 135f).toInt()
        strokePaint.strokeWidth = 2.0f
        canvas.drawCircle(fx.x, fx.y, r, strokePaint)
        strokePaint.pathEffect = null
    }

    private fun drawNovaPulse(
        canvas: Canvas,
        fx: SciFiFieldEffect,
        worldTime: Float,
        allowGlow: Boolean,
        bloomMult: Float
    ) {
        val progress = (1f - fx.activeTimer / fx.activeDuration.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
        val fade = (1f - progress * 0.82f).coerceIn(0.14f, 1f)
        val r = fx.currentRadius.coerceAtLeast(12f)

        if (allowGlow) {
            drawScaledGrad(canvas, novaWaveGrad, fx.x, fx.y, r + 22f, fade * 0.85f * bloomMult)
        }
        // Broad magenta energy wave band
        strokePaint.color = 0xFFEC4899.toInt()
        strokePaint.alpha = (fade * 175f).toInt()
        strokePaint.strokeWidth = 14f * (0.65f + 0.35f * fade)
        canvas.drawCircle(fx.x, fx.y, r, strokePaint)

        // Bright white leading crest
        strokePaint.color = 0xFFFDF2F8.toInt()
        strokePaint.alpha = (fade * 245f).toInt()
        strokePaint.strokeWidth = 3.2f
        canvas.drawCircle(fx.x, fx.y, r + 2.5f, strokePaint)

        // Subtle trailing starlight dashed ring
        val echoR = (r - 20f).coerceAtLeast(6f)
        strokePaint.pathEffect = dashEffect
        strokePaint.color = 0xFFF472B6.toInt()
        strokePaint.alpha = (fade * 120f * (0.72f + 0.28f * sin(worldTime * 10f))).toInt()
        strokePaint.strokeWidth = 2.0f
        canvas.drawCircle(fx.x, fx.y, echoR, strokePaint)
        strokePaint.pathEffect = null
    }

    private fun drawScaledGrad(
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
}
