package com.example.ui

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.game.AdaptivePerformanceProfile
import com.example.game.GraphicsPreset
import kotlin.math.sin

/**
 * Zero-allocation world-space ground-hugging blowing wind and sand-drift particle layer
 * scoped exclusively to Chapter 1 — Stage 1.
 *
 * Renders directly over the desert terrain (underneath characters, obstacles, and telegraphs)
 * at a cohesive -11 degree wind angle matching [Stage1DesertEnvironmentRenderer]'s screen-space
 * atmospheric wisps. Frustum-culled and strictly scaled by [GraphicsPreset] and
 * [AdaptivePerformanceProfile.allowAmbientDust].
 */
internal object Stage1DesertGroundWindLayer {

    private const val WIND_ANGLE_DEG = -11f
    private const val WIND_COS = 0.981627f
    private const val WIND_SIN = -0.190809f

    private const val MAX_RIBBONS = 20
    private const val MAX_GRAINS = 64

    private data class WindRibbon(
        val baseX: Float,
        val baseY: Float,
        val length: Float,
        val thickness: Float,
        val speed: Float,
        val phase: Float,
        val waveAmp: Float,
        val alpha: Int
    )

    private data class SandGrain(
        val baseX: Float,
        val baseY: Float,
        val radius: Float,
        val speed: Float,
        val streakLen: Float,
        val phase: Float,
        val swayAmp: Float,
        val alpha: Int,
        val warmTint: Boolean
    )

    // Pre-allocated deterministic pools (zero per-frame allocations)
    private val ribbons: Array<WindRibbon> = Array(MAX_RIBBONS) { i ->
        val h1 = hashUnit(i * 17 + 3)
        val h2 = hashUnit(i * 31 + 11)
        val h3 = hashUnit(i * 43 + 7)
        WindRibbon(
            baseX = h1,
            baseY = h2,
            length = 220f + h3 * 240f,
            thickness = 22f + hashUnit(i * 53 + 19) * 30f,
            speed = 92f + h3 * 68f,
            phase = h1 * 6.283185f,
            waveAmp = 8f + h2 * 14f,
            alpha = (38 + (h3 * 28f).toInt()).coerceIn(32, 68)
        )
    }

    private val grains: Array<SandGrain> = Array(MAX_GRAINS) { i ->
        val h1 = hashUnit(i * 19 + 5)
        val h2 = hashUnit(i * 37 + 13)
        val h3 = hashUnit(i * 61 + 29)
        SandGrain(
            baseX = h1,
            baseY = h2,
            radius = 2.0f + h3 * 2.4f,
            speed = 138f + h3 * 124f,
            streakLen = 18f + hashUnit(i * 71 + 23) * 24f,
            phase = h2 * 6.283185f,
            swayAmp = 5f + h1 * 9f,
            alpha = (72 + (h3 * 54f).toInt()).coerceIn(64, 128),
            warmTint = (i % 3 != 0)
        )
    }

    // Reusable Canvas primitives
    private val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val shaderMatrix = Matrix()

    // Feathered radial gradient stretched into soft wind ribbons via shaderMatrix (zero hard edges)
    private val ribbonGradient = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(0xFFFFF4DC.toInt(), 0xB8FAE5BC.toInt(), 0x42F4D7A8, 0x00F4D7A8),
        floatArrayOf(0f, 0.35f, 0.70f, 1f),
        Shader.TileMode.CLAMP
    )

    internal fun ribbonCount(preset: GraphicsPreset, adaptive: AdaptivePerformanceProfile): Int {
        if (preset == GraphicsPreset.LOW || !adaptive.allowAmbientDust) return 0
        val base = when (preset) {
            GraphicsPreset.LOW -> 0
            GraphicsPreset.MEDIUM -> 8
            GraphicsPreset.HIGH -> 14
            GraphicsPreset.ULTRA -> MAX_RIBBONS
        }
        return (base * adaptive.ambientDustMultiplier).toInt().coerceIn(0, MAX_RIBBONS)
    }

    internal fun grainCount(preset: GraphicsPreset, adaptive: AdaptivePerformanceProfile): Int {
        if (preset == GraphicsPreset.LOW || !adaptive.allowAmbientDust) return 0
        val base = when (preset) {
            GraphicsPreset.LOW -> 0
            GraphicsPreset.MEDIUM -> 22
            GraphicsPreset.HIGH -> 42
            GraphicsPreset.ULTRA -> MAX_GRAINS
        }
        return (base * adaptive.ambientDustMultiplier).toInt().coerceIn(0, MAX_GRAINS)
    }

    fun drawGroundWindAndDust(
        c: Canvas,
        worldTime: Float,
        worldWidth: Float,
        worldHeight: Float,
        preset: GraphicsPreset,
        adaptive: AdaptivePerformanceProfile,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        val rCount = ribbonCount(preset, adaptive)
        val gCount = grainCount(preset, adaptive)
        if (rCount == 0 && gCount == 0) return

        // Tile locally around the visible viewport so wind density stays even at any zoom or pan
        val tileW = (worldWidth * 0.62f).coerceIn(1100f, 2200f)
        val tileH = (worldHeight * 0.62f).coerceIn(900f, 1600f)
        val gustPulse = 0.80f + 0.20f * sin(worldTime * 0.85f)
        val alphaScale = when (preset) {
            GraphicsPreset.LOW -> 0f
            GraphicsPreset.MEDIUM -> 0.72f
            GraphicsPreset.HIGH -> 0.90f
            GraphicsPreset.ULTRA -> 1.0f
        } * gustPulse

        // 1. Soft ground-hugging sand-drift wind ribbons
        if (rCount > 0) {
            for (i in 0 until rCount) {
                val rb = ribbons[i]
                val rx = wrappedNear(rb.baseX * tileW + worldTime * rb.speed * WIND_COS, viewL - rb.length, tileW)
                val ry = wrappedNear(
                    rb.baseY * tileH + worldTime * rb.speed * WIND_SIN + sin(worldTime * 1.1f + rb.phase) * rb.waveAmp,
                    viewT - rb.thickness * 2f,
                    tileH
                )
                val marginX = rb.length * 0.65f
                val marginY = rb.thickness * 1.6f + rb.length * 0.2f
                if (rx + marginX < viewL || rx - marginX > viewR || ry + marginY < viewT || ry - marginY > viewB) {
                    continue
                }
                val halfL = rb.length * 0.5f
                val halfT = rb.thickness * 0.5f

                shaderMatrix.reset()
                shaderMatrix.setScale(halfL, halfT)
                ribbonGradient.setLocalMatrix(shaderMatrix)
                ribbonPaint.shader = ribbonGradient
                ribbonPaint.alpha = (rb.alpha * alphaScale).toInt().coerceIn(0, 74)

                c.save()
                c.translate(rx, ry)
                c.rotate(WIND_ANGLE_DEG)
                c.drawOval(-halfL, -halfT, halfL, halfT, ribbonPaint)
                c.restore()
            }
            ribbonPaint.shader = null
            ribbonPaint.alpha = 255
        }

        // 2. Skittering low desert dust grains & gust streaks
        if (gCount > 0) {
            val showStreaks = preset == GraphicsPreset.HIGH || preset == GraphicsPreset.ULTRA
            for (i in 0 until gCount) {
                val g = grains[i]
                val gx = wrappedNear(g.baseX * tileW + worldTime * g.speed * WIND_COS, viewL - 40f, tileW)
                val gy = wrappedNear(
                    g.baseY * tileH + worldTime * g.speed * WIND_SIN + sin(worldTime * 2.4f + g.phase) * g.swayAmp,
                    viewT - 40f,
                    tileH
                )
                if (gx + 44f < viewL || gx - 44f > viewR || gy + 44f < viewT || gy - 44f > viewB) continue

                val a = (g.alpha * alphaScale).toInt().coerceIn(0, 150)
                if (showStreaks) {
                    val sa = (a * 0.68f).toInt().coerceIn(10, 84)
                    streakPaint.color = (sa shl 24) or (if (g.warmTint) 0x00FFF2D2 else 0x00EED09A)
                    streakPaint.strokeWidth = g.radius * 0.85f
                    c.drawLine(
                        gx - WIND_COS * g.streakLen,
                        gy - WIND_SIN * g.streakLen,
                        gx,
                        gy,
                        streakPaint
                    )
                }
                grainPaint.color = (a shl 24) or (if (g.warmTint) 0x00FFF6E0 else 0x00F0D29C)
                c.drawCircle(gx, gy, g.radius, grainPaint)
            }
            grainPaint.alpha = 255
        }
    }

    private fun wrappedNear(raw: Float, anchorMin: Float, span: Float): Float {
        val shifted = raw - anchorMin
        val rem = shifted % span
        return anchorMin + (if (rem < 0f) rem + span else rem)
    }

    private fun hashUnit(seed: Int): Float {
        var x = seed * 374761393 + 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return ((x and 0x7FFFFFFF) / 2147483647f)
    }
}
