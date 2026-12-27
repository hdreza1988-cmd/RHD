package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.game.WeaponType

/**
 * Pre-baked high-resolution (4x supersampled) 2D top-down operator sprite layers
 * for RHD 2D.
 *
 * Designed for crisp silhouette readability at mobile gameplay scale:
 * - Sculpted tapered athletic torso separating shoulders, chest rig, waist, arms, and striding legs
 * - Compact beveled olive/charcoal rucksack with warm-brown bedroll cleanly behind the shoulders
 * - Distinctive peaked field cap & brow visor silhouette with unmistakable facing direction
 * - Cohesive charcoal, muted olive, warm brown, and restrained amber accents with soft tonal
 *   separation instead of heavy black outlines
 * - Subtle woven material variation without noisy tiny patterns
 *
 * Local sprite convention: character faces +X, left side is -Y, right side is +Y.
 */
internal object Stage1OperatorSpriteCache {

    object Palette {
        // Restrained deep slate/umber contour (replaces harsh heavy black outlines)
        const val OUTLINE = 0xD614191F.toInt()
        const val EDGE_SUBTLE = 0x85181F26.toInt()

        // Charcoal (field jacket, patrol cap crown, armor plates, trousers)
        const val CHARCOAL_DEEP = 0xFF1D232A.toInt()
        const val CHARCOAL_BASE = 0xFF2E3741.toInt()
        const val CHARCOAL_MID = 0xFF424E5B.toInt()
        const val CHARCOAL_HI = 0xFF5D6C7C.toInt()
        const val CHARCOAL_RIM = 0xFF8898AA.toInt()

        // Muted Olive (chest rig, rucksack body, cap crown strip, ear-cups)
        const val OLIVE_DEEP = 0xFF344224.toInt()
        const val OLIVE_BASE = 0xFF526638.toInt()
        const val OLIVE_MID = 0xFF6D8349.toInt()
        const val OLIVE_HI = 0xFF8BA264.toInt()

        // Warm Brown (leather straps, gloves, boots, bedroll, collar trim)
        const val BROWN_DEEP = 0xFF472C19.toInt()
        const val BROWN_BASE = 0xFF73482B.toInt()
        const val BROWN_MID = 0xFF98623D.toInt()
        const val BROWN_HI = 0xFFBD8455.toInt()

        // Warm Sand-Brown Collar Wrap (clear head-to-torso separation)
        const val SHEMAGH_DARK = 0xFF7D5D3F.toInt()
        const val SHEMAGH_BASE = 0xFFB0875C.toInt()
        const val SHEMAGH_HI = 0xFFD4AF84.toInt()

        // Restrained Amber & Hardware accents
        const val BRASS_DARK = 0xFF8C5A1B.toInt()
        const val BRASS_HI = 0xFFEAAB48.toInt()
        const val SKIN_SHADOW = 0xFF996C48.toInt()
        const val SKIN_BASE = 0xFFC59369.toInt()
        const val GOGGLE_LENS_DARK = 0xFF543518.toInt()
        const val GOGGLE_LENS_AMBER = 0xFFD4882E.toInt()
        const val GOGGLE_LENS_GLINT = 0xFFF7D79C.toInt()
    }

    /**
     * World-unit dimensions matching each baked bitmap's exact logical bounds so
     * layers align seamlessly around `(0, 0)` with zero gaps.
     */
    data class SpriteLayer(
        val bitmap: Bitmap,
        val worldLeft: Float,
        val worldTop: Float,
        val worldWidth: Float,
        val worldHeight: Float
    )

    class Bundle internal constructor(
        val shadowSoft: SpriteLayer,
        val shadowCrisp: SpriteLayer,
        val jacketHem: SpriteLayer,
        val backpack: SpriteLayer,
        val torso: SpriteLayer,
        val head: SpriteLayer,
        val bootLeft: SpriteLayer,
        val bootRight: SpriteLayer,
        val gloveLeft: SpriteLayer,
        val gloveRight: SpriteLayer,
        val weapons: Map<WeaponType, SpriteLayer>,
        val fabricWeaveShader: BitmapShader,
        val oliveWeaveShader: BitmapShader
    ) {
        fun recycle() {
            shadowSoft.bitmap.recycle()
            shadowCrisp.bitmap.recycle()
            jacketHem.bitmap.recycle()
            backpack.bitmap.recycle()
            torso.bitmap.recycle()
            head.bitmap.recycle()
            bootLeft.bitmap.recycle()
            bootRight.bitmap.recycle()
            gloveLeft.bitmap.recycle()
            gloveRight.bitmap.recycle()
        }
    }

    private const val SUPERSAMPLE = 4f

    @Volatile
    private var cachedBundle: Bundle? = null

    fun getOrBuild(): Bundle {
        cachedBundle?.let { return it }
        synchronized(this) {
            cachedBundle?.let { return it }
            val built = buildBundle()
            cachedBundle = built
            return built
        }
    }

    fun clearCache() {
        synchronized(this) {
            cachedBundle?.recycle()
            cachedBundle = null
        }
    }

    private fun buildBundle(): Bundle {
        val charcoalWeave = createSubtleTextileTexture(Palette.CHARCOAL_BASE, Palette.CHARCOAL_MID, Palette.CHARCOAL_DEEP)
        val oliveWeave = createSubtleTextileTexture(Palette.OLIVE_BASE, Palette.OLIVE_MID, Palette.OLIVE_DEEP)
        val charcoalShader = BitmapShader(charcoalWeave, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        val oliveShader = BitmapShader(oliveWeave, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)

        return Bundle(
            shadowSoft = bakeSoftShadow(halfW = 24.5f, halfH = 20.5f, alpha = 0x42, innerStop = 0.24f),
            shadowCrisp = bakeSoftShadow(halfW = 15.5f, halfH = 14.0f, alpha = 0x62, innerStop = 0.36f),
            jacketHem = bakeJacketHem(charcoalShader),
            backpack = bakeBackpack(oliveShader, charcoalShader),
            torso = bakeTorso(charcoalShader, oliveShader),
            head = bakeHead(charcoalShader, oliveShader),
            bootLeft = bakeBoot(isLeft = true),
            bootRight = bakeBoot(isLeft = false),
            gloveLeft = bakeGlove(isLeft = true),
            gloveRight = bakeGlove(isLeft = false),
            weapons = Stage1WeaponSpriteCache.buildAll(SUPERSAMPLE),
            fabricWeaveShader = charcoalShader,
            oliveWeaveShader = oliveShader
        )
    }

    private fun bakeLayer(
        worldLeft: Float,
        worldTop: Float,
        worldWidth: Float,
        worldHeight: Float,
        draw: (Canvas) -> Unit
    ): SpriteLayer {
        val pxW = (worldWidth * SUPERSAMPLE).toInt().coerceAtLeast(8)
        val pxH = (worldHeight * SUPERSAMPLE).toInt().coerceAtLeast(8)
        val bmp = Bitmap.createBitmap(pxW, pxH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(SUPERSAMPLE, SUPERSAMPLE)
        canvas.translate(-worldLeft, -worldTop)
        draw(canvas)
        return SpriteLayer(bmp, worldLeft, worldTop, worldWidth, worldHeight)
    }

    /**
     * Generates a gentle matte textile weave tile with low-contrast tonal variation
     * so garments look tactile without introducing tiny noisy grid patterns.
     */
    private fun createSubtleTextileTexture(baseColor: Int, lightColor: Int, darkColor: Int): Bitmap {
        val sz = 16
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        for (y in 0 until sz) {
            for (x in 0 until sz) {
                val twill = ((x + y * 2) % 4 == 0)
                val cross = ((x * 2 - y + sz) % 8 == 0)
                val pixel = when {
                    twill -> blendArgb(baseColor, lightColor, 0.09f)
                    cross -> blendArgb(baseColor, darkColor, 0.08f)
                    else -> baseColor
                }
                bmp.setPixel(x, y, pixel)
            }
        }
        return bmp
    }

    private fun bakeSoftShadow(halfW: Float, halfH: Float, alpha: Int, innerStop: Float): SpriteLayer {
        val pad = 4f
        return bakeLayer(-(halfW + pad), -(halfH + pad), (halfW + pad) * 2f, (halfH + pad) * 2f) { c ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            c.save()
            c.scale(1f, halfH / halfW)
            p.shader = RadialGradient(
                0f, 0f, halfW,
                intArrayOf(
                    Color.argb(alpha, 12, 9, 7),
                    Color.argb((alpha * 0.58f).toInt(), 14, 10, 8),
                    Color.argb((alpha * 0.18f).toInt(), 14, 10, 8),
                    0x000E0A08
                ),
                floatArrayOf(0f, innerStop, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(0f, 0f, halfW, p)
            c.restore()
        }
    }

    private fun bakeJacketHem(charcoalShader: BitmapShader): SpriteLayer {
        // Slim tailored lower coat tail so striding legs & boots remain clearly visible
        return bakeLayer(-16f, -14f, 18f, 28f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val hemPath = Path().apply {
                moveTo(-2.5f, -9.8f)
                cubicTo(-6.8f, -10.8f, -10.8f, -9.6f, -12.0f, -6.6f)
                quadTo(-12.6f, -3.4f, -10.6f, -1.5f)
                lineTo(-8.4f, -1.2f)
                lineTo(-8.4f, 1.2f)
                lineTo(-10.6f, 1.5f)
                quadTo(-12.6f, 3.4f, -12.0f, 6.6f)
                cubicTo(-10.8f, 9.6f, -6.8f, 10.8f, -2.5f, 9.8f)
                close()
            }
            fill.shader = charcoalShader
            c.drawPath(hemPath, fill)
            fill.shader = null
            fill.shader = LinearGradient(
                -3f, 0f, -12.2f, 0f,
                intArrayOf(0x98101419.toInt(), 0x201E252D, 0x56101419),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(hemPath, fill)
            fill.shader = null

            // Clean dual hem crease folds
            stroke.color = 0x487B8998
            stroke.strokeWidth = 0.9f
            c.drawLine(-5.5f, -6.8f, -10.8f, -6.2f, stroke)
            c.drawLine(-5.5f, 6.8f, -10.8f, 6.2f, stroke)

            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.95f
            c.drawPath(hemPath, stroke)
        }
    }

    private fun bakeBackpack(oliveShader: BitmapShader, charcoalShader: BitmapShader): SpriteLayer {
        // Compact beveled rucksack strictly narrower than shoulders (±9.2 vs ±16.8) and
        // resting cleanly behind the back (-7.6..-19.8) so its silhouette stays unmistakable.
        return bakeLayer(-22.5f, -12.5f, 17f, 25f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            // Soft contact shadow directly underneath pack edges
            val shadowPath = Path().apply {
                moveTo(-8.0f, -8.8f)
                cubicTo(-12.5f, -9.8f, -17.2f, -8.8f, -18.5f, -5.8f)
                lineTo(-18.5f, 7.6f)
                cubicTo(-16.8f, 10.2f, -12.0f, 10.6f, -7.8f, 9.6f)
                close()
            }
            fill.color = 0x480A0D11
            c.drawPath(shadowPath, fill)
            fill.alpha = 255

            // Compact beveled olive rucksack shell
            val packPath = Path().apply {
                moveTo(-8.0f, -8.4f)
                cubicTo(-11.8f, -9.2f, -16.2f, -8.4f, -17.6f, -5.6f)
                quadTo(-18.4f, 0f, -17.6f, 5.6f)
                cubicTo(-16.2f, 8.4f, -11.8f, 9.2f, -8.0f, 8.4f)
                quadTo(-7.2f, 0f, -8.0f, -8.4f)
                close()
            }
            fill.alpha = 255
            fill.shader = oliveShader
            c.drawPath(packPath, fill)
            fill.shader = null

            // NW directional volume shading across the olive body
            fill.shader = LinearGradient(
                -7.5f, -8.5f, -18.0f, 8.5f,
                intArrayOf(0x42A8BE78, 0x00526638, 0x5E1C2512),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(packPath, fill)
            fill.shader = null

            // Sculpted charcoal reinforced upper lid panel (clean tonal contrast)
            val flapRect = RectF(-15.2f, -6.2f, -8.8f, 6.2f)
            fill.alpha = 255
            fill.shader = charcoalShader
            c.drawRoundRect(flapRect, 2.2f, 2.2f, fill)
            fill.shader = null
            fill.shader = LinearGradient(
                -9.2f, -6.0f, -14.8f, 6.0f,
                intArrayOf(0x388494A6, 0x002E3741, 0x48101418),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRoundRect(flapRect, 2.2f, 2.2f, fill)
            fill.shader = null
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.75f
            c.drawRoundRect(flapRect, 2.2f, 2.2f, stroke)

            // Warm-brown rolled field tarp / bedroll strapped neatly across rear edge
            val bedroll = RectF(-19.8f, -6.8f, -15.6f, 6.8f)
            fill.alpha = 255
            fill.shader = LinearGradient(
                -19.8f, 0f, -15.6f, 0f,
                intArrayOf(Palette.BROWN_DEEP, Palette.BROWN_HI, Palette.BROWN_BASE),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRoundRect(bedroll, 2.1f, 2.1f, fill)
            fill.shader = null
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.8f
            c.drawRoundRect(bedroll, 2.1f, 2.1f, stroke)

            // Dual clean warm-brown compression straps + restrained amber-brass clasps
            for (sy in floatArrayOf(-4.2f, 4.2f)) {
                fill.color = Palette.BROWN_BASE
                c.drawRoundRect(RectF(-19.6f, sy - 1.15f, -8.2f, sy + 1.15f), 0.6f, 0.6f, fill)
                fill.color = Palette.BROWN_HI
                c.drawRect(-19.0f, sy - 0.85f, -8.5f, sy - 0.25f, fill)
                // Restrained amber buckle clasp
                fill.color = Palette.CHARCOAL_DEEP
                c.drawRoundRect(RectF(-14.2f, sy - 1.55f, -11.6f, sy + 1.55f), 0.6f, 0.6f, fill)
                fill.color = Palette.BRASS_HI
                c.drawRect(-13.6f, sy - 1.0f, -12.2f, sy + 1.0f, fill)
            }

            // Crisp dark-slate top grab loop
            stroke.color = Palette.CHARCOAL_HI
            stroke.strokeWidth = 1.2f
            c.drawLine(-8.6f, -2.6f, -8.6f, 2.6f, stroke)

            // Subtle sunlit top-left rim & restrained perimeter contour
            stroke.color = 0x449CB472
            stroke.strokeWidth = 0.8f
            c.drawLine(-9.2f, -8.1f, -16.2f, -7.8f, stroke)
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.8f
            c.drawPath(packPath, stroke)
        }
    }

    private fun bakeTorso(charcoalShader: BitmapShader, oliveShader: BitmapShader): SpriteLayer {
        // Organic anatomical shoulder-to-waist silhouette:
        // Compact rounded shoulder sockets (±13.6f) sit cleanly under the sleeve deltoid domes (±15.1f)
        // so NO pointed torso corners poke out behind bent or flinching arms.
        return bakeLayer(-11f, -18f, 24f, 36f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            val bodyPath = Path().apply {
                moveTo(8.0f, -6.4f)
                // Front-left chest flowing smoothly into rounded deltoid pocket (-Y)
                cubicTo(7.8f, -10.8f, 4.4f, -13.6f, 0.8f, -13.6f)
                // Back shoulder curving gracefully into waist (-X) with zero sharp wing
                cubicTo(-2.8f, -13.6f, -6.0f, -10.8f, -6.4f, -6.4f)
                quadTo(-7.1f, 0f, -6.4f, 6.4f)
                cubicTo(-6.0f, 10.8f, -2.8f, 13.6f, 0.8f, 13.6f)
                // Right deltoid pocket (+Y) into chest front (+X)
                cubicTo(4.4f, 13.6f, 7.8f, 10.8f, 8.0f, 6.4f)
                cubicTo(9.6f, 3.0f, 9.6f, -3.0f, 8.0f, -6.4f)
                close()
            }

            // Base layer: Charcoal tactical field jacket
            fill.alpha = 255
            fill.shader = charcoalShader
            c.drawPath(bodyPath, fill)
            fill.shader = null

            // Sculpted NW-to-SE directional volume shading across shoulders & chest
            fill.shader = RadialGradient(
                2.0f, -4.4f, 17.5f,
                intArrayOf(0x428899AA, 0x002E3741, 0x5C0F1318),
                floatArrayOf(0f, 0.54f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(bodyPath, fill)
            fill.shader = null

            // Curved natural raglan drape folds transitioning shoulders smoothly toward arms
            stroke.color = 0x4A11151B
            stroke.strokeWidth = 0.95f
            val foldPath = Path()
            foldPath.moveTo(0.8f, -8.4f)
            foldPath.quadTo(-1.8f, -10.4f, -3.6f, -12.0f)
            c.drawPath(foldPath, stroke)
            foldPath.reset()
            foldPath.moveTo(0.8f, 8.4f)
            foldPath.quadTo(-1.8f, 10.4f, -3.6f, 12.0f)
            c.drawPath(foldPath, stroke)
            foldPath.reset()
            foldPath.moveTo(2.4f, -8.8f)
            foldPath.quadTo(3.8f, -10.8f, 4.4f, -12.2f)
            c.drawPath(foldPath, stroke)
            foldPath.reset()
            foldPath.moveTo(2.4f, 8.8f)
            foldPath.quadTo(3.8f, 10.8f, 4.4f, 12.2f)
            c.drawPath(foldPath, stroke)

            // Subtle fabric highlight ridge on NW shoulder drape
            stroke.color = 0x4294A4B5
            stroke.strokeWidth = 0.8f
            foldPath.reset()
            foldPath.moveTo(-0.2f, -8.8f)
            foldPath.quadTo(-2.0f, -10.2f, -3.4f, -11.4f)
            c.drawPath(foldPath, stroke)

            // Subtle contoured olive shoulder tab tucked smoothly on upper chest/deltoid yoke
            val patchPath = Path().apply {
                moveTo(-0.8f, -12.2f)
                quadTo(0.6f, -12.6f, 2.2f, -12.1f)
                lineTo(1.8f, -10.1f)
                quadTo(0.5f, -10.4f, -0.6f, -10.1f)
                close()
            }
            fill.color = Palette.OLIVE_MID
            c.drawPath(patchPath, fill)
            fill.color = Palette.BRASS_HI
            c.drawRect(0.0f, -11.7f, 1.0f, -10.6f, fill)

            // Mid layer: Muted olive tactical chest rig / plate carrier (clean contoured vest yoke)
            val vestPath = Path().apply {
                moveTo(8.3f, -6.0f)
                cubicTo(6.0f, -9.4f, -1.2f, -9.8f, -5.6f, -7.2f)
                quadTo(-6.4f, 0f, -5.6f, 7.2f)
                cubicTo(-1.2f, 9.8f, 6.0f, 9.4f, 8.3f, 6.0f)
                cubicTo(9.7f, 2.8f, 9.7f, -2.8f, 8.3f, -6.0f)
                close()
            }
            fill.alpha = 255
            fill.shader = oliveShader
            c.drawPath(vestPath, fill)
            fill.shader = null
            fill.shader = LinearGradient(
                8.2f, -9.2f, -6.2f, 9.2f,
                intArrayOf(0x3CA4BC6F, 0x00526638, 0x521C2512),
                floatArrayOf(0f, 0.46f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(vestPath, fill)
            fill.shader = null

            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.8f
            c.drawPath(vestPath, stroke)

            // Clean contoured front utility chest pouch
            val chestRigFlap = RectF(6.0f, -4.8f, 9.6f, 4.8f)
            fill.color = Palette.OLIVE_MID
            c.drawRoundRect(chestRigFlap, 1.5f, 1.5f, fill)
            fill.color = 0x361D2413
            c.drawRect(8.0f, -4.5f, 9.5f, 4.5f, fill)
            fill.alpha = 255
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.7f
            c.drawRoundRect(chestRigFlap, 1.5f, 1.5f, stroke)

            // Warm-brown leather shoulder harness straps bridging front vest to backpack
            for (sy in floatArrayOf(-6.4f, 6.4f)) {
                val strapRect = RectF(-6.8f, sy - 1.3f, 7.2f, sy + 1.3f)
                fill.color = Palette.BROWN_BASE
                c.drawRoundRect(strapRect, 0.7f, 0.7f, fill)
                fill.color = Palette.BROWN_HI
                c.drawRect(-6.4f, sy - 0.95f, 6.8f, sy - 0.25f, fill)
                // Collarbone amber-brass clasp
                fill.color = Palette.CHARCOAL_DEEP
                c.drawRoundRect(RectF(2.8f, sy - 1.55f, 4.8f, sy + 1.55f), 0.55f, 0.55f, fill)
                fill.color = Palette.BRASS_HI
                c.drawRect(3.2f, sy - 0.95f, 4.4f, sy + 0.95f, fill)
                stroke.color = Palette.EDGE_SUBTLE
                stroke.strokeWidth = 0.65f
                c.drawRoundRect(strapRect, 0.7f, 0.7f, stroke)
            }

            // Warm sand-brown collar scarf / shemagh cleanly separating head from vest & shoulders
            val scarfRect = RectF(-5.4f, -8.8f, 6.8f, 8.8f)
            fill.alpha = 255
            fill.shader = LinearGradient(
                -4.8f, -7.6f, 6.2f, 7.6f,
                intArrayOf(Palette.SHEMAGH_HI, Palette.SHEMAGH_BASE, Palette.SHEMAGH_DARK),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawOval(scarfRect, fill)
            fill.shader = null
            stroke.color = 0x6252361F
            stroke.strokeWidth = 0.85f
            c.drawArc(RectF(-4.4f, -7.4f, 5.6f, 7.4f), 135f, 95f, false, stroke)
            c.drawArc(RectF(-3.2f, -6.4f, 5.2f, 6.4f), -45f, 95f, false, stroke)
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.75f
            c.drawOval(scarfRect, stroke)

            // Soft under-head contact shadow so head reads cleanly above collar
            fill.shader = RadialGradient(
                0.5f, 0f, 7.6f,
                intArrayOf(0x70090C10, 0x2A090C10, 0x00000000),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(0.5f, 0f, 7.6f, fill)
            fill.shader = null

            // Subtle front/back contour ONLY (leaves deltoid shoulders open to blend smoothly into sleeves!)
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.8f
            // Front chest contour
            foldPath.reset()
            foldPath.moveTo(7.3f, -8.0f)
            foldPath.cubicTo(9.4f, -3.6f, 9.4f, 3.6f, 7.3f, 8.0f)
            c.drawPath(foldPath, stroke)
            // Rear waist contour
            foldPath.reset()
            foldPath.moveTo(-6.0f, -7.8f)
            foldPath.quadTo(-7.1f, 0f, -6.0f, 7.8f)
            c.drawPath(foldPath, stroke)
        }
    }

    private fun bakeHead(charcoalShader: BitmapShader, oliveShader: BitmapShader): SpriteLayer {
        // Sleek cranial proportions (-8.2..+12.4 X, ±7.8 Y) so collar scarf, chest rig,
        // and continuous shoulders read with natural human scale.
        return bakeLayer(-10.5f, -10.5f, 25f, 21f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            // Slim sun-tanned jaw/cheek edge peeking cleanly beneath peaked visor (+X)
            val faceRect = RectF(-1.5f, -4.8f, 9.2f, 4.8f)
            fill.shader = LinearGradient(
                3f, 0f, 9.2f, 0f,
                intArrayOf(Palette.SKIN_SHADOW, Palette.SKIN_BASE, Palette.SKIN_SHADOW),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawOval(faceRect, fill)
            fill.shader = null
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.7f
            c.drawOval(faceRect, stroke)

            // Contoured slim comms ear-cups tucked close to temples
            for (sign in floatArrayOf(-1f, 1f)) {
                val earTop = if (sign < 0f) -7.7f else 5.3f
                val earRect = RectF(-2.2f, earTop, 2.8f, earTop + 2.4f)
                fill.color = Palette.CHARCOAL_BASE
                c.drawRoundRect(earRect, 1.2f, 1.2f, fill)
                fill.color = Palette.OLIVE_MID
                c.drawRoundRect(RectF(-1.2f, earTop + 0.55f, 1.9f, earTop + 1.85f), 0.6f, 0.6f, fill)
                stroke.color = Palette.EDGE_SUBTLE
                stroke.strokeWidth = 0.65f
                c.drawRoundRect(earRect, 1.2f, 1.2f, stroke)
            }
            // Subtle slim boom mic toward right jaw (+Y)
            stroke.color = Palette.CHARCOAL_HI
            stroke.strokeWidth = 0.85f
            c.drawLine(2.2f, 6.4f, 7.8f, 3.8f, stroke)
            fill.color = Palette.CHARCOAL_DEEP
            c.drawCircle(7.8f, 3.8f, 0.85f, fill)

            // Sharp peaked tactical cap visor brim pointing forward (+X)
            val brimPath = Path().apply {
                moveTo(5.0f, -5.2f)
                cubicTo(9.6f, -4.1f, 12.0f, -1.7f, 12.2f, 0f)
                cubicTo(12.0f, 1.7f, 9.6f, 4.1f, 5.0f, 5.2f)
                quadTo(6.6f, 0f, 5.0f, -5.2f)
                close()
            }
            fill.alpha = 255
            fill.shader = LinearGradient(
                5.8f, -4.4f, 12.2f, 4.4f,
                intArrayOf(Palette.CHARCOAL_HI, Palette.CHARCOAL_BASE, Palette.CHARCOAL_DEEP),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(brimPath, fill)
            fill.shader = null
            stroke.color = 0x5295A7B8
            stroke.strokeWidth = 0.65f
            c.drawArc(RectF(4.6f, -4.2f, 11.0f, 4.2f), -52f, 104f, false, stroke)
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.75f
            c.drawPath(brimPath, stroke)

            // Sleek tapered patrol cap crown
            val crownPath = Path().apply {
                moveTo(6.0f, -4.8f)
                cubicTo(4.0f, -7.0f, -1.2f, -7.2f, -5.4f, -5.8f)
                cubicTo(-7.8f, -4.0f, -8.0f, 4.0f, -5.4f, 5.8f)
                cubicTo(-1.2f, 7.2f, 4.0f, 7.0f, 6.0f, 4.8f)
                cubicTo(7.2f, 2.2f, 7.2f, -2.2f, 6.0f, -4.8f)
                close()
            }
            fill.alpha = 255
            fill.shader = charcoalShader
            c.drawPath(crownPath, fill)
            fill.shader = null

            // Clipped broad muted-olive center hood panel + soft NW crown shading
            c.save()
            c.clipPath(crownPath)
            val centerStrip = RectF(-8.2f, -3.0f, 6.8f, 3.0f)
            fill.shader = oliveShader
            c.drawRect(centerStrip, fill)
            fill.shader = null
            stroke.color = 0x581B2311
            stroke.strokeWidth = 0.7f
            c.drawLine(-8.0f, -3.0f, 6.8f, -3.0f, stroke)
            c.drawLine(-8.0f, 3.0f, 6.8f, 3.0f, stroke)

            fill.shader = RadialGradient(
                1.2f, -2.8f, 10.6f,
                intArrayOf(0x52B4C4D4, 0x002E3741, 0x62101418),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(crownPath, fill)
            fill.shader = null
            c.restore()

            // Restrained warm-amber rear IFF pip
            fill.color = Palette.BRASS_DARK
            c.drawRoundRect(RectF(-7.8f, -1.7f, -6.0f, 1.7f), 0.5f, 0.5f, fill)
            fill.color = Palette.BRASS_HI
            c.drawRect(-7.3f, -1.1f, -6.4f, 1.1f, fill)

            // Warm-brown leather goggle strap wrapping temples cleanly
            fill.color = Palette.BROWN_BASE
            c.drawRoundRect(RectF(2.8f, -7.2f, 4.3f, 7.2f), 0.7f, 0.7f, fill)
            fill.color = Palette.BROWN_HI
            c.drawRect(3.0f, -6.8f, 3.6f, 6.8f, fill)

            // Cohesive amber-tinted brow visor / tactical goggles resting above brim
            val visorFrame = RectF(3.6f, -5.2f, 6.8f, 5.2f)
            fill.color = Palette.CHARCOAL_DEEP
            c.drawRoundRect(visorFrame, 1.4f, 1.4f, fill)

            val visorLens = RectF(4.2f, -4.5f, 6.2f, 4.5f)
            fill.shader = LinearGradient(
                visorLens.left, visorLens.top, visorLens.right, visorLens.bottom,
                intArrayOf(Palette.GOGGLE_LENS_GLINT, Palette.GOGGLE_LENS_AMBER, Palette.GOGGLE_LENS_DARK),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRoundRect(visorLens, 1.1f, 1.1f, fill)
            fill.shader = null

            stroke.color = 0xAAFFF4DB.toInt()
            stroke.strokeWidth = 0.7f
            c.drawLine(4.6f, -3.2f, 5.5f, -0.7f, stroke)
            c.drawLine(4.6f, 1.4f, 5.4f, 3.2f, stroke)
            fill.color = Palette.CHARCOAL_MID
            c.drawRect(4.0f, -0.8f, 6.4f, 0.8f, fill)
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.7f
            c.drawRoundRect(visorFrame, 1.4f, 1.4f, stroke)

            // Soft top-left crown rim highlight + restrained outer edge contour
            stroke.color = 0x5CCAD8E6
            stroke.strokeWidth = 0.8f
            c.drawArc(RectF(-7.8f, -7.2f, 6.8f, 7.2f), 192f, 122f, false, stroke)
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.8f
            c.drawPath(crownPath, stroke)
        }
    }

    private fun bakeBoot(isLeft: Boolean): SpriteLayer {
        // Asymmetrical anatomical left/right combat boot silhouette (narrower heel, curved arch, sculpted toe box)
        return bakeLayer(-8.0f, -4.5f, 17.5f, 9.0f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val inner = if (isLeft) 1f else -1f // inner arch/big-toe side

            val solePath = Path().apply {
                moveTo(-6.0f, -2.1f)
                cubicTo(-3.2f, -2.8f + inner * 0.4f, 2.0f, -3.1f, 6.2f, -2.4f)
                cubicTo(7.8f, -1.6f, 7.8f, 1.6f, 6.2f, 2.4f)
                cubicTo(2.0f, 3.1f, -3.2f, 2.8f + inner * 0.4f, -6.0f, 2.1f)
                quadTo(-6.9f, 0f, -6.0f, -2.1f)
                close()
            }
            fill.color = Palette.CHARCOAL_DEEP
            c.drawPath(solePath, fill)

            val upperPath = Path().apply {
                moveTo(-5.3f, -1.75f)
                cubicTo(-2.8f, -2.35f + inner * 0.35f, 1.8f, -2.6f, 5.5f, -2.0f)
                cubicTo(6.9f, -1.25f, 6.9f, 1.25f, 5.5f, 2.0f)
                cubicTo(1.8f, 2.6f, -2.8f, 2.35f + inner * 0.35f, -5.3f, 1.75f)
                quadTo(-6.0f, 0f, -5.3f, -1.75f)
                close()
            }
            fill.alpha = 255
            fill.shader = LinearGradient(
                -5.5f, -2.4f, 6.5f, 2.4f,
                intArrayOf(Palette.BROWN_BASE, Palette.BROWN_HI, Palette.BROWN_DEEP),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(upperPath, fill)
            fill.shader = null

            // Sculpted charcoal toe cap clipped cleanly inside upper boot
            c.save()
            c.clipPath(upperPath)
            fill.color = Palette.CHARCOAL_BASE
            c.drawOval(RectF(2.2f, -2.7f, 7.6f, 2.7f), fill)
            fill.color = 0x5293A3B3
            c.drawOval(RectF(3.4f, -1.4f, 5.6f, 0.5f), fill)
            c.restore()

            // Subtle dual lace bars
            stroke.color = Palette.BROWN_DEEP
            stroke.strokeWidth = 0.6f
            c.drawLine(-0.6f, -1.2f, -0.6f, 1.2f, stroke)
            c.drawLine(1.2f, -1.1f, 1.2f, 1.1f, stroke)

            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.75f
            c.drawPath(solePath, stroke)
        }
    }

    private fun bakeGlove(isLeft: Boolean): SpriteLayer {
        // Stylized sculpted top-down tactical glove silhouette (cuff notch + arched metacarpals +
        // wrapped grip thumb + tapered fingers) instead of a circular dot.
        return bakeLayer(-6.5f, -5.5f, 13.0f, 11.0f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            // Inner grip thumb sits on +Y for left support hand and -Y for right firing hand
            val thumbDir = if (isLeft) 1f else -1f

            // Tactical cuff wrap leading out of forearm (-X)
            val cuffPath = Path().apply {
                moveTo(-4.8f, -2.1f)
                lineTo(-2.0f, -2.35f)
                lineTo(-2.0f, 2.35f)
                lineTo(-4.8f, 2.1f)
                quadTo(-5.3f, 0f, -4.8f, -2.1f)
                close()
            }
            fill.color = Palette.BROWN_DEEP
            c.drawPath(cuffPath, fill)

            // Contoured glove palm & wrapped finger silhouette (+X)
            val palmPath = Path().apply {
                moveTo(-2.6f, -2.35f)
                cubicTo(-0.4f, -2.85f, 2.0f, -2.65f, 3.8f, -1.45f)
                cubicTo(4.45f, -0.55f, 4.45f, 0.55f, 3.8f, 1.45f)
                cubicTo(2.0f, 2.65f, -0.4f, 2.85f, -2.6f, 2.35f)
                quadTo(-3.1f, 0f, -2.6f, -2.35f)
                close()
            }

            // Anatomical wrapped thumb tucked along weapon side
            val thumbPath = Path().apply {
                moveTo(-1.2f, thumbDir * 1.4f)
                cubicTo(0.4f, thumbDir * 3.9f, 2.6f, thumbDir * 3.65f, 3.5f, thumbDir * 2.05f)
                cubicTo(2.8f, thumbDir * 1.3f, 1.0f, thumbDir * 1.0f, -1.2f, thumbDir * 1.4f)
                close()
            }
            fill.color = Palette.BROWN_MID
            c.drawPath(thumbPath, fill)
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.6f
            c.drawPath(thumbPath, stroke)

            fill.alpha = 255
            fill.shader = RadialGradient(
                0.3f, -0.7f, 4.6f,
                intArrayOf(Palette.BROWN_HI, Palette.BROWN_MID, Palette.BROWN_BASE),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(palmPath, fill)
            fill.shader = null

            // Contoured charcoal knuckle guard shield (sleek beveled trapezoid)
            val guardPath = Path().apply {
                moveTo(-0.5f, -2.1f)
                lineTo(1.5f, -1.75f)
                lineTo(1.8f, 1.75f)
                lineTo(-0.5f, 2.1f)
                quadTo(-0.9f, 0f, -0.5f, -2.1f)
                close()
            }
            fill.color = Palette.CHARCOAL_BASE
            c.drawPath(guardPath, fill)
            c.drawLine(0.35f, -1.45f, 0.5f, 1.45f, stroke.apply {
                color = Palette.CHARCOAL_HI
                strokeWidth = 0.85f
            })

            // Subtle finger wrap separation lines
            stroke.color = 0x583B2212
            stroke.strokeWidth = 0.55f
            c.drawLine(2.1f, -0.7f, 3.8f, -0.55f, stroke)
            c.drawLine(2.1f, 0.7f, 3.8f, 0.55f, stroke)

            // Soft outer contour
            stroke.color = Palette.EDGE_SUBTLE
            stroke.strokeWidth = 0.7f
            c.drawPath(palmPath, stroke)
            c.drawPath(cuffPath, stroke)
        }
    }

    private fun blendArgb(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        val ar = Color.red(a); val ag = Color.green(a); val ab = Color.blue(a)
        val br = Color.red(b); val bg = Color.green(b); val bb = Color.blue(b)
        return Color.argb(
            255,
            (ar + (br - ar) * k).toInt().coerceIn(0, 255),
            (ag + (bg - ag) * k).toInt().coerceIn(0, 255),
            (ab + (bb - ab) * k).toInt().coerceIn(0, 255)
        )
    }
}
