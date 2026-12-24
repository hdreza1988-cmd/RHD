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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pre-baked high-resolution (4x supersampled) 2D top-down operator sprite layers
 * strictly for Chapter 1 — Stage 1.
 *
 * Each layer is rendered once into a transparent ARGB_8888 Bitmap using pure 2D
 * Canvas art (woven ripstop fabric micro-texture, stitched seams, subtle folds,
 * leather straps, buckles, and ambient crevice shading). Runtime rendering draws
 * cached bitmaps directly with zero per-frame allocations.
 *
 * Local sprite convention: character faces +X, left side is -Y, right side is +Y.
 */
internal object Stage1OperatorSpriteCache {

    // Palette: Coherent Charcoal, Olive, and Warm Brown tuned for high readability
    // against Stage 1 desert sand, weathered concrete, and sandstone flagstone.
    object Palette {
        // Charcoal (field jacket, helmet shell, armor trim, outlines)
        const val OUTLINE = 0xFF0E1115.toInt()
        const val CHARCOAL_DEEP = 0xFF191D22.toInt()
        const val CHARCOAL_BASE = 0xFF282E35.toInt()
        const val CHARCOAL_MID = 0xFF39414A.toInt()
        const val CHARCOAL_HI = 0xFF56606C.toInt()
        const val CHARCOAL_RIM = 0xFF707B88.toInt()

        // Olive (plate carrier vest, backpack body, helmet band, pouches)
        const val OLIVE_DEEP = 0xFF2A341C.toInt()
        const val OLIVE_BASE = 0xFF475731.toInt()
        const val OLIVE_MID = 0xFF5E7140.toInt()
        const val OLIVE_HI = 0xFF7C9256.toInt()

        // Warm Brown (leather straps, gloves, boots, bedroll, shemagh trim)
        const val BROWN_DEEP = 0xFF382214.toInt()
        const val BROWN_BASE = 0xFF633E24.toInt()
        const val BROWN_MID = 0xFF885835.toInt()
        const val BROWN_HI = 0xFFB07B4E.toInt()

        // Warm Sand-Brown Shemagh (collar separation between charcoal shoulders & head)
        const val SHEMAGH_DARK = 0xFF7B5B3E.toInt()
        const val SHEMAGH_BASE = 0xFFA9835B.toInt()
        const val SHEMAGH_HI = 0xFFCFA97D.toInt()

        // Hardware & skin accents
        const val BRASS_DARK = 0xFF8B6224.toInt()
        const val BRASS_HI = 0xFFE3B14E.toInt()
        const val SKIN_SHADOW = 0xFF9F714C.toInt()
        const val SKIN_BASE = 0xFFC9986E.toInt()
        const val GOGGLE_LENS_DARK = 0xFF462E18.toInt()
        const val GOGGLE_LENS_AMBER = 0xFFB57A3A.toInt()
        const val GOGGLE_LENS_GLINT = 0xFFF2CFA0.toInt()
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
        val glove: SpriteLayer,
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
            glove.bitmap.recycle()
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
        val charcoalWeave = createRipstopTexture(Palette.CHARCOAL_BASE, Palette.CHARCOAL_MID, Palette.CHARCOAL_DEEP)
        val oliveWeave = createRipstopTexture(Palette.OLIVE_BASE, Palette.OLIVE_MID, Palette.OLIVE_DEEP)
        val charcoalShader = BitmapShader(charcoalWeave, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        val oliveShader = BitmapShader(oliveWeave, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)

        return Bundle(
            shadowSoft = bakeSoftShadow(halfW = 28f, halfH = 26f, alpha = 0x52, innerStop = 0.25f),
            shadowCrisp = bakeSoftShadow(halfW = 19f, halfH = 18f, alpha = 0x7A, innerStop = 0.35f),
            jacketHem = bakeJacketHem(charcoalShader),
            backpack = bakeBackpack(oliveShader, charcoalShader),
            torso = bakeTorso(charcoalShader, oliveShader),
            head = bakeHead(charcoalShader, oliveShader),
            bootLeft = bakeBoot(isLeft = true),
            bootRight = bakeBoot(isLeft = false),
            glove = bakeGlove(),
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
     * Generates a seamless 24x24 ripstop fabric weave bitmap for realistic micro-detail
     * across clothing and tactical nylon surfaces.
     */
    private fun createRipstopTexture(baseColor: Int, lightColor: Int, darkColor: Int): Bitmap {
        val sz = 24
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        for (y in 0 until sz) {
            for (x in 0 until sz) {
                val gridLine = (x % 6 == 0) || (y % 6 == 0)
                val diagWeave = ((x + y) % 2 == 0)
                val pixel = when {
                    x % 6 == 0 && y % 6 == 0 -> darkColor
                    gridLine -> blendArgb(baseColor, lightColor, 0.34f)
                    diagWeave -> blendArgb(baseColor, lightColor, 0.12f)
                    else -> blendArgb(baseColor, darkColor, 0.18f)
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
                    Color.argb(alpha, 14, 10, 7),
                    Color.argb((alpha * 0.62f).toInt(), 16, 11, 8),
                    Color.argb((alpha * 0.22f).toInt(), 16, 11, 8),
                    0x00100B08
                ),
                floatArrayOf(0f, innerStop, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(0f, 0f, halfW, p)
            c.restore()
        }
    }

    private fun bakeJacketHem(charcoalShader: BitmapShader): SpriteLayer {
        return bakeLayer(-22f, -18f, 26f, 36f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val hemPath = Path().apply {
                moveTo(-3f, -12.6f)
                cubicTo(-9.5f, -13.8f, -15.5f, -12.2f, -17.2f, -8.8f)
                quadTo(-18.2f, -4.4f, -15.6f, -1.8f)
                lineTo(-12.8f, -1.5f)
                lineTo(-12.8f, 1.5f)
                lineTo(-15.6f, 1.8f)
                quadTo(-18.2f, 4.4f, -17.2f, 8.8f)
                cubicTo(-15.5f, 12.2f, -9.5f, 13.8f, -3f, 12.6f)
                close()
            }
            // Textured charcoal coat tail base
            fill.shader = charcoalShader
            c.drawPath(hemPath, fill)
            fill.shader = null
            // Subtle directional shading so rear hem folds sit beneath backpack & torso
            fill.shader = LinearGradient(
                -4f, 0f, -17.5f, 0f,
                intArrayOf(0xAA101317.toInt(), 0x2220262D, 0x6612151A),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(hemPath, fill)
            fill.shader = null
            // Fold crease highlights
            stroke.color = 0x5575818F
            stroke.strokeWidth = 1.0f
            c.drawLine(-7.5f, -8.6f, -15.4f, -8.2f, stroke)
            c.drawLine(-7.5f, 8.6f, -15.4f, 8.2f, stroke)
            stroke.color = Palette.CHARCOAL_DEEP
            stroke.strokeWidth = 0.9f
            c.drawLine(-7.0f, -5.2f, -14.8f, -4.8f, stroke)
            c.drawLine(-7.0f, 5.2f, -14.8f, 4.8f, stroke)
            // Outer dark stitched border
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 1.25f
            c.drawPath(hemPath, stroke)
        }
    }

    private fun bakeBackpack(oliveShader: BitmapShader, charcoalShader: BitmapShader): SpriteLayer {
        return bakeLayer(-23f, -19f, 24f, 38f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val r = RectF()

            // Slim tactical comms whip antenna peeking slightly back-left (-Y, -X)
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 2.0f
            c.drawLine(-9.5f, -9.2f, -18.5f, -14.2f, stroke)
            stroke.color = Palette.CHARCOAL_HI
            stroke.strokeWidth = 0.9f
            c.drawLine(-9.5f, -9.2f, -18.5f, -14.2f, stroke)
            fill.color = Palette.BRASS_HI
            c.drawCircle(-18.5f, -14.2f, 0.9f, fill)

            // Side utility pouches flanking the pack (distinctive silhouette!)
            for (sign in floatArrayOf(-1f, 1f)) {
                val top = if (sign < 0f) -14.6f else 10.2f
                r.set(-14.6f, top, -6.4f, top + 4.4f)
                fill.color = Palette.BROWN_BASE
                c.drawRoundRect(r, 1.8f, 1.8f, fill)
                fill.color = 0x35000000
                c.drawRect(-14.4f, top + 2.2f, -6.6f, top + 4.2f, fill)
                stroke.color = Palette.BROWN_HI
                stroke.strokeWidth = 0.7f
                c.drawLine(-13.4f, top + 1.0f, -7.8f, top + 1.0f, stroke)
                stroke.color = Palette.OUTLINE
                stroke.strokeWidth = 1.0f
                c.drawRoundRect(r, 1.8f, 1.8f, stroke)
            }

            // Main compact olive rucksack body
            r.set(-16.2f, -10.8f, -4.4f, 10.8f)
            fill.color = 0x6A090B0E
            c.drawRoundRect(RectF(r.left - 1.0f, r.top + 1.2f, r.right + 0.8f, r.bottom + 1.4f), 3.6f, 3.6f, fill)

            fill.shader = oliveShader
            c.drawRoundRect(r, 3.5f, 3.5f, fill)
            fill.shader = null

            // Curved shading across top flap (sunlit left-front, deeper rear-right)
            fill.shader = LinearGradient(
                -5f, -10f, -16f, 10f,
                intArrayOf(0x40A2BC72, 0x00475731, 0x6A161D0E),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRoundRect(r, 3.5f, 3.5f, fill)
            fill.shader = null

            // Charcoal reinforced top flap panel across center
            val flap = RectF(-14.8f, -7.9f, -6.2f, 7.9f)
            fill.shader = charcoalShader
            c.drawRoundRect(flap, 2.2f, 2.2f, fill)
            fill.shader = null
            fill.color = 0x26758496
            c.drawRoundRect(RectF(flap.left + 0.8f, flap.top + 0.8f, flap.right - 0.8f, flap.top + 4.0f), 1.4f, 1.4f, fill)
            stroke.color = Palette.CHARCOAL_DEEP
            stroke.strokeWidth = 0.85f
            c.drawRoundRect(flap, 2.2f, 2.2f, stroke)

            // Diagonal flap seam stitches
            stroke.color = 0x6692A373
            stroke.strokeWidth = 0.7f
            c.drawLine(-13.8f, -6.4f, -7.2f, -6.4f, stroke)
            c.drawLine(-13.8f, 6.4f, -7.2f, 6.4f, stroke)

            // Rolled warm-brown/tan tactical tarp bedroll strapped across rear edge
            val bedroll = RectF(-18.8f, -8.8f, -14.2f, 8.8f)
            fill.shader = LinearGradient(
                -18.8f, 0f, -14.2f, 0f,
                intArrayOf(Palette.BROWN_DEEP, Palette.BROWN_HI, Palette.BROWN_BASE),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRoundRect(bedroll, 2.3f, 2.3f, fill)
            fill.shader = null
            // Subtle spiral roll creases on ends
            stroke.color = Palette.BROWN_DEEP
            stroke.strokeWidth = 0.65f
            c.drawLine(-17.8f, -6.5f, -15.2f, -6.5f, stroke)
            c.drawLine(-17.8f, 6.5f, -15.2f, 6.5f, stroke)
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 1.0f
            c.drawRoundRect(bedroll, 2.3f, 2.3f, stroke)

            // Dual warm-brown leather compression straps + gleaming brass buckles
            for (sy in floatArrayOf(-5.6f, 5.6f)) {
                fill.color = Palette.BROWN_BASE
                c.drawRect(-18.9f, sy - 1.25f, -4.6f, sy + 1.25f, fill)
                fill.color = Palette.BROWN_HI
                c.drawRect(-18.5f, sy - 1.0f, -4.8f, sy - 0.35f, fill)
                // Brass buckle housing
                fill.color = Palette.CHARCOAL_DEEP
                c.drawRoundRect(RectF(-13.6f, sy - 1.8f, -10.8f, sy + 1.8f), 0.7f, 0.7f, fill)
                fill.color = Palette.BRASS_HI
                c.drawRect(-13.0f, sy - 1.25f, -11.4f, sy + 1.25f, fill)
            }

            // Molded charcoal grab handle on top edge (+X side of pack)
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 2.4f
            c.drawLine(-5.6f, -3.6f, -5.6f, 3.6f, stroke)
            stroke.color = Palette.CHARCOAL_HI
            stroke.strokeWidth = 1.0f
            c.drawLine(-5.6f, -3.0f, -5.6f, 3.0f, stroke)

            // Subtle amber-brass IFF patch tab on upper-left lid for instant friend/player cue
            fill.color = Palette.BRASS_DARK
            c.drawRoundRect(RectF(-9.8f, -5.4f, -7.2f, -2.6f), 0.6f, 0.6f, fill)
            fill.color = Palette.BRASS_HI
            c.drawRect(-9.3f, -4.8f, -7.7f, -3.2f, fill)

            // Outer pack contour for clean contrast over any desert stone or sand
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 1.3f
            c.drawRoundRect(r, 3.5f, 3.5f, stroke)
        }
    }

    private fun bakeTorso(charcoalShader: BitmapShader, oliveShader: BitmapShader): SpriteLayer {
        return bakeLayer(-16f, -23f, 32f, 46f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            // Athletic broad-shouldered top-down silhouette with sculpted deltoids
            val bodyPath = Path().apply {
                moveTo(9.2f, -9.8f)
                cubicTo(11.4f, -15.4f, 6.8f, -19.8f, -0.4f, -19.6f)
                cubicTo(-7.0f, -19.4f, -10.8f, -15.2f, -10.4f, -8.5f)
                lineTo(-10.8f, 0f)
                lineTo(-10.4f, 8.5f)
                cubicTo(-10.8f, 15.2f, -7.0f, 19.4f, -0.4f, 19.6f)
                cubicTo(6.8f, 19.8f, 11.4f, 15.4f, 9.2f, 9.8f)
                cubicTo(11.8f, 4.4f, 11.8f, -4.4f, 9.2f, -9.8f)
                close()
            }

            // Base woven charcoal field jacket
            fill.shader = charcoalShader
            c.drawPath(bodyPath, fill)
            fill.shader = null

            // Sculpted shoulder volume shading
            fill.shader = RadialGradient(
                2.5f, -5.0f, 24f,
                intArrayOf(0x3D8A98A8, 0x00282E35, 0x7A0E1115),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(bodyPath, fill)
            fill.shader = null

            // Subtle fabric folds radiating from collar to shoulders
            stroke.color = 0x62111418
            stroke.strokeWidth = 1.25f
            c.drawLine(0.5f, -10.2f, -6.5f, -15.2f, stroke)
            c.drawLine(0.5f, 10.2f, -6.5f, 15.2f, stroke)
            c.drawLine(3.2f, -11.5f, 5.8f, -16.8f, stroke)
            c.drawLine(3.2f, 11.5f, 5.8f, 16.8f, stroke)
            stroke.color = 0x4E8E9AA6
            stroke.strokeWidth = 1.0f
            c.drawLine(-0.5f, -10.8f, -5.2f, -14.2f, stroke)
            c.drawLine(2.2f, -12.0f, 4.4f, -16.2f, stroke)

            // Olive tactical plate carrier vest across chest/upper back
            val vestPath = Path().apply {
                moveTo(9.8f, -8.8f)
                cubicTo(7.4f, -12.6f, -2.5f, -13.0f, -8.8f, -9.8f)
                lineTo(-9.4f, 0f)
                lineTo(-8.8f, 9.8f)
                cubicTo(-2.5f, 13.0f, 7.4f, 12.6f, 9.8f, 8.8f)
                cubicTo(11.4f, 4.0f, 11.4f, -4.0f, 9.8f, -8.8f)
                close()
            }
            fill.shader = oliveShader
            c.drawPath(vestPath, fill)
            fill.shader = null
            fill.shader = LinearGradient(
                9f, -11f, -9f, 11f,
                intArrayOf(0x389DB56A, 0x00475731, 0x5819220F),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(vestPath, fill)
            fill.shader = null

            // MOLLE webbing seams across vest shoulders
            stroke.color = 0x521C2512
            stroke.strokeWidth = 0.85f
            for (mx in floatArrayOf(-5.2f, -1.6f, 2.0f, 5.6f)) {
                c.drawLine(mx, -11.4f, mx, -6.2f, stroke)
                c.drawLine(mx, 6.2f, mx, 11.4f, stroke)
            }
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 1.1f
            c.drawPath(vestPath, stroke)

            // 3 compact front ammo/utility pouches peeking at chest edge (+X)
            for (py in floatArrayOf(-6.6f, -1.8f, 3.0f)) {
                val pr = RectF(7.4f, py, 11.6f, py + 3.6f)
                fill.color = if (py == -1.8f) Palette.BROWN_BASE else Palette.OLIVE_MID
                c.drawRoundRect(pr, 1.0f, 1.0f, fill)
                stroke.color = Palette.OUTLINE
                stroke.strokeWidth = 0.85f
                c.drawRoundRect(pr, 1.0f, 1.0f, stroke)
                // Tiny top snap tab
                fill.color = Palette.BRASS_HI
                c.drawCircle(9.8f, py + 1.8f, 0.5f, fill)
            }

            // Reinforced shoulder armor pauldrons / raglan seams + warm-brown IFF patch
            for (sign in floatArrayOf(-1f, 1f)) {
                val seamY = sign * 15.2f
                val patchR = RectF(-4.2f, seamY - 2.3f, 3.8f, seamY + 2.3f)
                fill.color = Palette.CHARCOAL_MID
                c.drawRoundRect(patchR, 1.8f, 1.8f, fill)
                stroke.color = Palette.CHARCOAL_HI
                stroke.strokeWidth = 0.7f
                c.drawLine(-3.0f, seamY - sign * 0.9f, 2.6f, seamY - sign * 0.9f, stroke)
                stroke.color = Palette.OUTLINE
                stroke.strokeWidth = 0.85f
                c.drawRoundRect(patchR, 1.8f, 1.8f, stroke)
            }
            // Muted brass-amber shoulder tab on left sleeve (-Y) for player identity
            fill.color = Palette.BROWN_BASE
            c.drawRoundRect(RectF(-1.4f, -17.3f, 1.8f, -13.9f), 0.7f, 0.7f, fill)
            fill.color = Palette.BRASS_HI
            c.drawRect(-0.6f, -16.6f, 1.0f, -14.6f, fill)

            // Warm-brown leather shoulder harness straps bridging front vest to backpack
            for (sy in floatArrayOf(-7.8f, 7.8f)) {
                fill.color = Palette.BROWN_BASE
                c.drawRoundRect(RectF(-9.8f, sy - 1.55f, 8.6f, sy + 1.55f), 0.8f, 0.8f, fill)
                fill.color = Palette.BROWN_HI
                c.drawRect(-9.2f, sy - 1.15f, 8.0f, sy - 0.35f, fill)
                // Brass buckle near collarbone
                fill.color = Palette.CHARCOAL_DEEP
                c.drawRoundRect(RectF(2.8f, sy - 1.9f, 5.4f, sy + 1.9f), 0.6f, 0.6f, fill)
                fill.color = Palette.BRASS_HI
                c.drawRect(3.4f, sy - 1.3f, 4.8f, sy + 1.3f, fill)
                stroke.color = Palette.OUTLINE
                stroke.strokeWidth = 0.8f
                c.drawRoundRect(RectF(-9.8f, sy - 1.55f, 8.6f, sy + 1.55f), 0.8f, 0.8f, stroke)
            }

            // Warm sand-brown desert shemagh scarf wrapping snugly around the neck
            val scarfRect = RectF(-6.2f, -9.8f, 8.2f, 9.8f)
            fill.shader = LinearGradient(
                -5f, -8f, 7f, 8f,
                intArrayOf(Palette.SHEMAGH_HI, Palette.SHEMAGH_BASE, Palette.SHEMAGH_DARK),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawOval(scarfRect, fill)
            fill.shader = null
            // Subtle woven scarf fold lines
            stroke.color = 0x7A4F351F
            stroke.strokeWidth = 1.0f
            c.drawArc(RectF(-5.2f, -8.8f, 7.0f, 8.8f), 130f, 100f, false, stroke)
            c.drawArc(RectF(-4.0f, -7.8f, 6.2f, 7.8f), -50f, 100f, false, stroke)
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 1.1f
            c.drawOval(scarfRect, stroke)

            // Crisp soft dark contour around outer shoulders
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 1.45f
            c.drawPath(bodyPath, stroke)

            // Subtle top-left rim edge for readability over dark concrete shadows
            stroke.color = 0x45A8B6C7
            stroke.strokeWidth = 1.0f
            c.drawArc(RectF(-10f, -19.2f, 10.6f, 0f), 195f, 130f, false, stroke)

            // Subtle AO shadow right under head footprint so head sits solidly above shoulders
            fill.shader = RadialGradient(
                0.5f, 0f, 10.5f,
                intArrayOf(0x880B0D10.toInt(), 0x380B0D10, 0x00000000),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(0.5f, 0f, 10.5f, fill)
            fill.shader = null
        }
    }

    private fun bakeHead(charcoalShader: BitmapShader, oliveShader: BitmapShader): SpriteLayer {
        return bakeLayer(-15f, -16f, 34f, 32f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }

            // Tiny sun-tanned brow/cheek glimpse beneath visor brim along +X
            val faceR = RectF(-4.0f, -7.6f, 12.6f, 7.6f)
            fill.shader = LinearGradient(
                2f, 0f, 12.6f, 0f,
                intArrayOf(Palette.SKIN_SHADOW, Palette.SKIN_BASE, Palette.SKIN_SHADOW),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawOval(faceR, fill)
            fill.shader = null
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 1.0f
            c.drawOval(faceR, stroke)

            // Comms tactical headset ear-cups on left (-Y) and right (+Y) temples
            for (sign in floatArrayOf(-1f, 1f)) {
                val earTop = if (sign < 0f) -12.6f else 8.2f
                val earR = RectF(-3.4f, earTop, 4.6f, earTop + 4.4f)
                fill.color = Palette.CHARCOAL_BASE
                c.drawRoundRect(earR, 2.0f, 2.0f, fill)
                fill.color = Palette.OLIVE_BASE
                c.drawRoundRect(RectF(-2.0f, earTop + 1.0f, 3.2f, earTop + 3.4f), 1.0f, 1.0f, fill)
                stroke.color = Palette.OUTLINE
                stroke.strokeWidth = 1.05f
                c.drawRoundRect(earR, 2.0f, 2.0f, stroke)
            }
            // Slim boom mic arm curving forward along right cheek (+Y)
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 2.0f
            c.drawLine(3.2f, 10.6f, 11.4f, 6.4f, stroke)
            stroke.color = Palette.CHARCOAL_HI
            stroke.strokeWidth = 0.8f
            c.drawLine(3.2f, 10.6f, 11.4f, 6.4f, stroke)
            fill.color = Palette.CHARCOAL_DEEP
            c.drawCircle(11.4f, 6.4f, 1.25f, fill)

            // Prominent curved operator cap/helmet visor brim pointing +X (instant facing cue!)
            val brimPath = Path().apply {
                moveTo(7.4f, -8.2f)
                cubicTo(13.8f, -6.8f, 16.4f, -3.2f, 16.6f, 0f)
                cubicTo(16.4f, 3.2f, 13.8f, 6.8f, 7.4f, 8.2f)
                quadTo(9.4f, 0f, 7.4f, -8.2f)
                close()
            }
            fill.color = Palette.CHARCOAL_DEEP
            c.drawPath(brimPath, fill)
            fill.shader = LinearGradient(
                9f, -6f, 16f, 6f,
                intArrayOf(Palette.CHARCOAL_HI, Palette.CHARCOAL_BASE, Palette.CHARCOAL_DEEP),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(brimPath, fill)
            fill.shader = null
            // Stitched curved visor ribs
            stroke.color = 0x5575818F
            stroke.strokeWidth = 0.75f
            c.drawArc(RectF(6.8f, -6.6f, 14.8f, 6.6f), -60f, 120f, false, stroke)
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 1.15f
            c.drawPath(brimPath, stroke)

            // Main sculpted matte-charcoal tactical helmet / field cap dome
            val dome = Path().apply {
                moveTo(8.8f, -7.8f)
                cubicTo(6.2f, -11.4f, -2.2f, -11.6f, -7.8f, -9.2f)
                cubicTo(-11.4f, -6.4f, -11.8f, 6.4f, -7.8f, 9.2f)
                cubicTo(-2.2f, 11.6f, 6.2f, 11.4f, 8.8f, 7.8f)
                cubicTo(10.6f, 3.4f, 10.6f, -3.4f, 8.8f, -7.8f)
                close()
            }
            fill.shader = charcoalShader
            c.drawPath(dome, fill)
            fill.shader = null

            // Olive tactical cover band crossing the crown
            c.save()
            c.clipPath(dome)
            val bandRect = RectF(-4.8f, -12f, 3.4f, 12f)
            fill.shader = oliveShader
            c.drawRect(bandRect, fill)
            fill.shader = null
            stroke.color = 0x661C2412
            stroke.strokeWidth = 0.9f
            c.drawLine(-4.8f, -12f, -4.8f, 12f, stroke)
            c.drawLine(3.4f, -12f, 3.4f, 12f, stroke)
            // Soft dome volume highlight (top-left warm light)
            fill.shader = RadialGradient(
                1.5f, -3.5f, 14.5f,
                intArrayOf(0x52B0BCCB, 0x00282E35, 0x720E1115),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(dome, fill)
            fill.shader = null
            c.restore()

            // Stitched helmet panel seams across the crown
            stroke.color = 0x6613171B
            stroke.strokeWidth = 0.9f
            c.drawLine(-10.8f, 0f, 9.8f, 0f, stroke)
            c.drawLine(-2.2f, -10.8f, -2.2f, 10.8f, stroke)
            // Subtle warm-brass IFF rear helmet marker for instant 360° tracking
            fill.color = Palette.BRASS_DARK
            c.drawRoundRect(RectF(-10.2f, -2.8f, -7.8f, 2.8f), 0.7f, 0.7f, fill)
            fill.color = Palette.BRASS_HI
            c.drawRect(-9.7f, -2.0f, -8.3f, 2.0f, fill)

            // Warm-brown leather goggle strap wrapping smoothly around the helmet
            fill.color = Palette.BROWN_BASE
            c.drawRoundRect(RectF(4.2f, -10.4f, 6.2f, 10.4f), 0.9f, 0.9f, fill)
            fill.color = Palette.BROWN_HI
            c.drawRect(4.5f, -10.0f, 5.2f, 10.0f, fill)

            // Amber-tinted tactical dust goggles resting prominently across the brow
            for (gy in floatArrayOf(-4.5f, 4.5f)) {
                val frame = RectF(5.2f, gy - 3.3f, 9.4f, gy + 3.3f)
                fill.color = Palette.CHARCOAL_DEEP
                c.drawRoundRect(frame, 1.5f, 1.5f, fill)
                val lens = RectF(6.0f, gy - 2.4f, 8.7f, gy + 2.4f)
                fill.shader = LinearGradient(
                    lens.left, lens.top, lens.right, lens.bottom,
                    intArrayOf(Palette.GOGGLE_LENS_GLINT, Palette.GOGGLE_LENS_AMBER, Palette.GOGGLE_LENS_DARK),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawRoundRect(lens, 1.0f, 1.0f, fill)
                fill.shader = null
                // Tiny crisp sky glint slash on lens
                stroke.color = 0xB8FFF3DA.toInt()
                stroke.strokeWidth = 0.75f
                c.drawLine(6.4f, gy - 1.5f, 7.2f, gy + 0.3f, stroke)
                stroke.color = Palette.OUTLINE
                stroke.strokeWidth = 0.85f
                c.drawRoundRect(frame, 1.5f, 1.5f, stroke)
            }
            // Goggle nose bridge clasp
            fill.color = Palette.CHARCOAL_MID
            c.drawRect(6.5f, -1.2f, 8.4f, 1.2f, fill)

            // Outer helmet rim outline + subtle top-left sunlit catch edge
            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 1.35f
            c.drawPath(dome, stroke)
            stroke.color = 0x62C8D5E4
            stroke.strokeWidth = 0.9f
            c.drawArc(RectF(-10.8f, -10.8f, 9.6f, 10.8f), 192f, 118f, false, stroke)
        }
    }

    private fun bakeBoot(isLeft: Boolean): SpriteLayer {
        return bakeLayer(-8.5f, -5.0f, 18.5f, 10.0f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val sign = if (isLeft) -1f else 1f
            // Charcoal rubber lugged sole footprint peeking around boot edge
            val sole = RectF(-7.2f, -3.6f + sign * 0.2f, 8.2f, 3.6f + sign * 0.2f)
            fill.color = Palette.CHARCOAL_DEEP
            c.drawRoundRect(sole, 3.4f, 3.4f, fill)

            // Warm-brown leather combat boot upper
            val upper = RectF(-6.3f, -2.9f + sign * 0.1f, 7.1f, 2.9f + sign * 0.1f)
            fill.shader = LinearGradient(
                -6f, -3f, 7f, 3f,
                intArrayOf(Palette.BROWN_BASE, Palette.BROWN_HI, Palette.BROWN_DEEP),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRoundRect(upper, 2.7f, 2.7f, fill)
            fill.shader = null

            // Reinforced charcoal toe cap scuff guard
            val toe = RectF(2.8f, -2.6f + sign * 0.1f, 7.2f, 2.6f + sign * 0.1f)
            fill.color = Palette.CHARCOAL_BASE
            c.drawRoundRect(toe, 2.5f, 2.5f, fill)
            fill.color = 0x558B97A5
            c.drawOval(RectF(4.0f, -1.6f, 6.2f, 0.8f), fill)

            // Lace ridges across vamp
            stroke.color = Palette.BROWN_DEEP
            stroke.strokeWidth = 0.7f
            c.drawLine(-1.2f, -1.6f, -1.2f, 1.6f, stroke)
            c.drawLine(0.6f, -1.5f, 0.6f, 1.5f, stroke)
            c.drawLine(2.2f, -1.3f, 2.2f, 1.3f, stroke)

            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 1.0f
            c.drawRoundRect(sole, 3.4f, 3.4f, stroke)
        }
    }

    private fun bakeGlove(): SpriteLayer {
        return bakeLayer(-5.8f, -5.8f, 11.6f, 11.6f) { c ->
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
            }
            // Warm-brown tactical leather glove palm
            fill.shader = RadialGradient(
                -0.8f, -1.0f, 4.8f,
                intArrayOf(Palette.BROWN_HI, Palette.BROWN_BASE, Palette.BROWN_DEEP),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(0f, 0f, 4.4f, fill)
            fill.shader = null

            // Charcoal armored knuckle guard strip
            val guard = RectF(-1.4f, -3.2f, 1.8f, 3.2f)
            fill.color = Palette.CHARCOAL_BASE
            c.drawRoundRect(guard, 1.2f, 1.2f, fill)
            fill.color = Palette.CHARCOAL_HI
            c.drawCircle(-0.2f, -1.5f, 0.85f, fill)
            c.drawCircle(-0.2f, 1.5f, 0.85f, fill)
            c.drawCircle(0.1f, 0f, 0.9f, fill)

            stroke.color = Palette.OUTLINE
            stroke.strokeWidth = 1.05f
            c.drawCircle(0f, 0f, 4.4f, stroke)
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
