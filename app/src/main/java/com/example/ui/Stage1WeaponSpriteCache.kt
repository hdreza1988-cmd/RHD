package com.example.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.game.WeaponType
import com.example.ui.Stage1OperatorSpriteCache.Palette
import com.example.ui.Stage1OperatorSpriteCache.SpriteLayer
import java.util.EnumMap

/**
 * Pre-baked high-resolution (4x supersampled) 2D top-down weapon artwork cache
 * shared directly between RHD 2D's catalog thumbnails and the operator's in-game
 * held-item renderer.
 *
 * Visual language matches the operator's charcoal, muted olive, warm brown,
 * and restrained amber palette while separating the weapon cleanly from sleeves
 * and gloves via brushed cool-slate steel bevels, subtle cast contact shadows,
 * olive/wood furniture accents, and crisp readable 2D silhouettes at mobile zoom.
 *
 * Local sprite convention: weapon faces +X, rear stock at -X, left side at -Y, right side at +Y.
 */
internal object Stage1WeaponSpriteCache {

    const val DEFAULT_SUPERSAMPLE = 4f

    // Distinct brushed steel tones (noticeably brighter & cooler than matte charcoal jacket fabric)
    private const val STEEL_DEEP = 0xFF1F262E.toInt()
    private const val STEEL_BODY = 0xFF35404B.toInt()
    private const val STEEL_MID = 0xFF526273.toInt()
    private const val STEEL_HIGHLIGHT = 0xFF8396A8.toInt()
    private const val STEEL_BRIGHT = 0xFFB0C2D4.toInt()
    private const val NICKEL_BODY = 0xFF7B8794.toInt()
    private const val NICKEL_HI = 0xFFD4DEE8.toInt()
    private const val WEAPON_CONTOUR = 0xAD12171D.toInt()
    private const val WEAPON_SHADOW = 0x52090C10.toInt()

    @Volatile
    private var sharedLayers: Map<WeaponType, SpriteLayer>? = null

    @Volatile
    private var sharedComposeBitmaps: Map<WeaponType, ImageBitmap>? = null

    fun getSharedLayers(): Map<WeaponType, SpriteLayer> {
        sharedLayers?.let { return it }
        synchronized(this) {
            sharedLayers?.let { return it }
            val map = EnumMap<WeaponType, SpriteLayer>(WeaponType::class.java)
            for (weapon in WeaponType.entries) {
                map[weapon] = bakeWeapon(weapon, DEFAULT_SUPERSAMPLE)
            }
            sharedLayers = map
            return map
        }
    }

    fun sharedLayer(weapon: WeaponType): SpriteLayer =
        getSharedLayers().getValue(weapon)

    fun sharedLayerByAssetId(assetId: String): SpriteLayer? =
        WeaponType.fromCosmeticAssetId(assetId)?.let { sharedLayer(it) }

    fun sharedImageBitmap(weapon: WeaponType): ImageBitmap {
        val current = sharedComposeBitmaps
        if (current != null) return current.getValue(weapon)
        synchronized(this) {
            sharedComposeBitmaps?.let { return it.getValue(weapon) }
            val layers = getSharedLayers()
            val images = EnumMap<WeaponType, ImageBitmap>(WeaponType::class.java)
            for (entry in WeaponType.entries) {
                images[entry] = layers.getValue(entry).bitmap.asImageBitmap()
            }
            sharedComposeBitmaps = images
            return images.getValue(weapon)
        }
    }

    fun sharedImageBitmapByAssetId(assetId: String): ImageBitmap? =
        WeaponType.fromCosmeticAssetId(assetId)?.let { sharedImageBitmap(it) }

    fun buildAll(supersample: Float): Map<WeaponType, SpriteLayer> {
        if (supersample == DEFAULT_SUPERSAMPLE) {
            return getSharedLayers()
        }
        val map = EnumMap<WeaponType, SpriteLayer>(WeaponType::class.java)
        for (weapon in WeaponType.entries) {
            map[weapon] = bakeWeapon(weapon, supersample)
        }
        return map
    }

    private fun bakeLayer(
        supersample: Float,
        worldLeft: Float,
        worldTop: Float,
        worldWidth: Float,
        worldHeight: Float,
        draw: (Canvas) -> Unit
    ): SpriteLayer {
        val pxW = (worldWidth * supersample).toInt().coerceAtLeast(8)
        val pxH = (worldHeight * supersample).toInt().coerceAtLeast(8)
        val bmp = Bitmap.createBitmap(pxW, pxH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(supersample, supersample)
        canvas.translate(-worldLeft, -worldTop)
        draw(canvas)
        return SpriteLayer(bmp, worldLeft, worldTop, worldWidth, worldHeight)
    }

    private fun bakeWeapon(weapon: WeaponType, supersample: Float): SpriteLayer {
        return when (weapon) {
            WeaponType.PISTOL -> bakeLayer(supersample, -3.5f, -5.5f, 28.0f, 11.0f) { c -> drawPistol(c) }
            WeaponType.REVOLVER -> bakeLayer(supersample, -3.5f, -5.5f, 28.5f, 11.0f) { c -> drawRevolver(c) }
            WeaponType.MP5 -> bakeLayer(supersample, -5.5f, -6.5f, 34.5f, 13.0f) { c -> drawMp5(c) }
            WeaponType.UZI -> bakeLayer(supersample, -4.0f, -6.0f, 27.5f, 12.0f) { c -> drawUzi(c) }
            WeaponType.P90 -> bakeLayer(supersample, -6.0f, -6.5f, 35.0f, 13.0f) { c -> drawP90(c) }
            WeaponType.REMINGTON_870 -> bakeLayer(supersample, -7.0f, -6.5f, 41.5f, 13.0f) { c -> drawShotgun(c, tactical = false) }
            WeaponType.SPAS_12 -> bakeLayer(supersample, -7.0f, -6.5f, 41.5f, 13.0f) { c -> drawShotgun(c, tactical = true) }
            WeaponType.AK47 -> bakeLayer(supersample, -7.0f, -6.5f, 41.5f, 13.0f) { c -> drawAk47(c) }
            WeaponType.FAMAS -> bakeLayer(supersample, -7.0f, -6.5f, 41.5f, 13.0f) { c -> drawFamas(c) }
            WeaponType.M14 -> bakeLayer(supersample, -7.0f, -6.5f, 41.5f, 13.0f) { c -> drawM14(c) }
            WeaponType.M249 -> bakeLayer(supersample, -6.5f, -6.5f, 43.5f, 15.5f) { c -> drawM249(c) }
            WeaponType.BARRETT_M82 -> bakeLayer(supersample, -7.5f, -6.5f, 52.0f, 13.0f) { c -> drawBarrett(c) }
            WeaponType.RPG7 -> bakeLayer(supersample, -10.5f, -7.0f, 52.5f, 14.0f) { c -> drawRpg7(c) }
            WeaponType.MINIGUN -> bakeLayer(supersample, -5.0f, -8.5f, 43.5f, 17.0f) { c -> drawMinigun(c) }
            WeaponType.M4A1 -> bakeLayer(supersample, -7.0f, -6.5f, 41.5f, 13.0f) { c -> drawM4Carbine(c) }
        }
    }

    private fun newFillPaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun newStrokePaint(width: Float = 0.9f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = WEAPON_CONTOUR
        strokeWidth = width
    }

    private fun drawDropShadow(c: Canvas, body: Path) {
        val sp = newFillPaint()
        sp.color = WEAPON_SHADOW
        c.save()
        c.translate(0.9f, 1.55f)
        c.drawPath(body, sp)
        c.restore()
    }

    private fun fillSteelBody(c: Canvas, body: Path, topY: Float, botY: Float) {
        val fill = newFillPaint()
        fill.alpha = 255
        fill.shader = LinearGradient(
            0f, topY, 0f, botY,
            intArrayOf(STEEL_MID, STEEL_BODY, STEEL_DEEP),
            floatArrayOf(0f, 0.56f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(body, fill)
    }

    private fun drawOpticBlock(c: Canvas, left: Float, top: Float, right: Float, bot: Float, oliveTrim: Boolean = false) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.7f)
        val body = RectF(left, top, right, bot)
        fill.color = if (oliveTrim) Palette.OLIVE_BASE else STEEL_DEEP
        c.drawRoundRect(body, 0.7f, 0.7f, fill)
        // Brushed top bevel
        fill.color = if (oliveTrim) Palette.OLIVE_MID else STEEL_MID
        c.drawRoundRect(RectF(left + 0.35f, top + 0.25f, right - 0.35f, (top + bot) * 0.55f), 0.45f, 0.45f, fill)
        // Warm amber lens reticle glint
        fill.color = Palette.GOGGLE_LENS_AMBER
        c.drawRoundRect(RectF(right - 1.5f, top + 0.45f, right - 0.35f, bot - 0.45f), 0.35f, 0.35f, fill)
        fill.color = Palette.GOGGLE_LENS_GLINT
        c.drawCircle(right - 0.85f, top + (bot - top) * 0.36f, 0.42f, fill)
        c.drawRoundRect(body, 0.7f, 0.7f, stroke)
    }

    private fun drawPistol(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.85f)
        val body = Path().apply {
            moveTo(2.4f, -1.95f)
            lineTo(20.6f, -2.05f)
            lineTo(22.1f, -1.35f)
            lineTo(22.1f, 1.35f)
            lineTo(20.6f, 2.05f)
            lineTo(2.4f, 2.25f)
            quadTo(0.8f, 0f, 2.4f, -1.95f)
            close()
        }
        drawDropShadow(c, body)
        // Olive tactical polymer lower frame rim peeking on left/right
        fill.color = Palette.OLIVE_BASE
        c.drawPath(body, fill)

        val slide = RectF(2.8f, -1.75f, 21.3f, 1.75f)
        fill.alpha = 255
        fill.shader = LinearGradient(
            0f, -1.75f, 0f, 1.75f,
            intArrayOf(STEEL_HIGHLIGHT, STEEL_BODY, STEEL_DEEP),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(slide, 0.7f, 0.7f, fill)
        fill.shader = null

        // Rear serrations, tactical olive beavertail frame & crisp amber sight pips
        stroke.color = 0x5512171D
        stroke.strokeWidth = 0.6f
        for (x in floatArrayOf(4.2f, 5.5f, 6.8f)) {
            c.drawLine(x, -1.45f, x, 1.45f, stroke)
        }
        fill.color = Palette.CHARCOAL_DEEP
        c.drawRoundRect(RectF(8.8f, -0.75f, 13.6f, 0.75f), 0.35f, 0.35f, fill) // ejection port
        fill.color = Palette.BRASS_HI
        c.drawCircle(19.6f, 0f, 0.68f, fill)
        c.drawRect(3.1f, -1.35f, 3.8f, -0.65f, fill)
        c.drawRect(3.1f, 0.65f, 3.8f, 1.35f, fill)
        fill.color = STEEL_BRIGHT
        c.drawRect(14.0f, -1.25f, 18.6f, -0.55f, fill)

        stroke.color = WEAPON_CONTOUR
        stroke.strokeWidth = 0.85f
        c.drawPath(body, stroke)
    }

    private fun drawRevolver(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.85f)
        val body = Path().apply {
            moveTo(2.0f, -1.8f)
            lineTo(6.8f, -2.5f)
            lineTo(11.8f, -2.65f)
            lineTo(13.2f, -1.65f)
            lineTo(22.2f, -1.55f)
            lineTo(22.2f, 1.55f)
            lineTo(13.2f, 1.65f)
            lineTo(11.8f, 2.65f)
            lineTo(6.8f, 2.5f)
            lineTo(2.0f, 1.8f)
            close()
        }
        drawDropShadow(c, body)
        // Warm walnut revolver butt peeking cleanly behind frame
        fill.color = Palette.BROWN_MID
        c.drawRoundRect(RectF(0.6f, -1.7f, 5.0f, 2.0f), 0.9f, 0.9f, fill)

        fill.alpha = 255
        fill.shader = LinearGradient(
            0f, -2.6f, 0f, 2.6f,
            intArrayOf(NICKEL_HI, NICKEL_BODY, STEEL_BODY),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(body, fill)
        fill.shader = null

        // Distinct dark fluted six-shot cylinder + ventilated barrel rib
        fill.color = STEEL_DEEP
        c.drawRoundRect(RectF(7.2f, -2.65f, 12.2f, 2.65f), 1.1f, 1.1f, fill)
        fill.color = NICKEL_HI
        c.drawRect(7.8f, -1.85f, 11.6f, -0.95f, fill)
        c.drawRect(13.5f, -0.75f, 21.5f, 0.25f, fill)
        fill.color = Palette.BRASS_HI
        c.drawRect(20.2f, -0.55f, 21.6f, 0.55f, fill)

        c.drawPath(body, stroke)
    }

    private fun drawMp5(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.85f)
        val body = Path().apply {
            moveTo(-3.2f, -2.1f)
            lineTo(2.5f, -2.95f)
            lineTo(12.2f, -2.9f)
            lineTo(19.6f, -2.45f)
            lineTo(20.2f, -1.55f)
            lineTo(25.2f, -1.55f)
            lineTo(26.4f, -1.85f)
            lineTo(26.4f, 1.85f)
            lineTo(25.2f, 1.55f)
            lineTo(20.2f, 1.55f)
            lineTo(19.6f, 2.45f)
            lineTo(12.2f, 2.9f)
            lineTo(2.5f, 2.95f)
            lineTo(-3.2f, 2.1f)
            close()
        }
        drawDropShadow(c, body)
        fillSteelBody(c, body, -3.0f, 3.0f)

        // Compact olive contoured foregrip shroud
        fill.color = Palette.OLIVE_BASE
        c.drawRoundRect(RectF(11.8f, -2.45f, 19.3f, 2.45f), 0.9f, 0.9f, fill)
        fill.color = Palette.OLIVE_MID
        c.drawRoundRect(RectF(12.3f, -2.1f, 18.8f, 0.4f), 0.6f, 0.6f, fill)

        // Upper cocking tube & metallic highlight rail + micro red-dot
        fill.color = STEEL_HIGHLIGHT
        c.drawRect(3.2f, -1.75f, 24.4f, -0.55f, fill)
        drawOpticBlock(c, 5.4f, -1.55f, 9.6f, 1.55f, oliveTrim = false)

        c.drawPath(body, stroke)
    }

    private fun drawUzi(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.85f)
        val body = Path().apply {
            moveTo(-1.8f, -2.35f)
            lineTo(14.8f, -2.65f)
            lineTo(15.6f, -1.65f)
            lineTo(20.2f, -1.6f)
            lineTo(21.4f, -1.85f)
            lineTo(21.4f, 1.85f)
            lineTo(20.2f, 1.6f)
            lineTo(15.6f, 1.65f)
            lineTo(14.8f, 2.65f)
            lineTo(-1.8f, 2.35f)
            close()
        }
        drawDropShadow(c, body)
        fillSteelBody(c, body, -2.6f, 2.6f)

        fill.color = Palette.OLIVE_MID
        c.drawRoundRect(RectF(8.6f, -2.2f, 14.5f, 2.2f), 0.6f, 0.6f, fill)
        fill.color = STEEL_HIGHLIGHT
        c.drawRect(0.2f, -1.9f, 14.2f, -0.6f, fill)
        // Charging knob + front amber blade
        fill.color = Palette.BRASS_HI
        c.drawRoundRect(RectF(4.2f, -1.2f, 6.8f, 1.2f), 0.45f, 0.45f, fill)
        c.drawRect(13.2f, -0.75f, 14.4f, 0.75f, fill)

        c.drawPath(body, stroke)
    }

    private fun drawP90(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.85f)
        val body = Path().apply {
            moveTo(-4.2f, -2.65f)
            cubicTo(1.5f, -3.25f, 12.0f, -3.2f, 18.8f, -2.55f)
            lineTo(20.6f, -1.6f)
            lineTo(25.8f, -1.6f)
            lineTo(25.8f, 1.6f)
            lineTo(20.6f, 1.6f)
            lineTo(18.8f, 2.55f)
            cubicTo(12.0f, 3.2f, 1.5f, 3.25f, -4.2f, 2.65f)
            close()
        }
        drawDropShadow(c, body)
        // Olive/charcoal P90 polymer chassis
        fill.color = Palette.OLIVE_BASE
        c.drawPath(body, fill)
        fill.color = Palette.OLIVE_MID
        c.drawRoundRect(RectF(-3.0f, -2.4f, 17.5f, 0.5f), 0.8f, 0.8f, fill)

        // Distinct translucent amber-bronze horizontal top magazine strip
        fill.color = Palette.BROWN_MID
        c.drawRoundRect(RectF(1.5f, -1.7f, 16.5f, 1.7f), 0.65f, 0.65f, fill)
        fill.color = Palette.BRASS_HI
        c.drawRect(3.0f, -0.85f, 14.5f, 0.85f, fill)
        drawOpticBlock(c, 16.0f, -1.55f, 19.6f, 1.55f, oliveTrim = false)

        c.drawPath(body, stroke)
    }

    private fun drawM4Carbine(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.9f)

        // Cohesive sculpted silhouette: tapered stock + stepped receiver + tactical handguard + gas block + fluted barrel + compensator
        val body = Path().apply {
            moveTo(-4.8f, -2.35f)
            lineTo(2.4f, -3.05f)
            lineTo(12.6f, -2.95f)
            lineTo(22.6f, -2.55f)
            lineTo(23.2f, -1.65f)
            lineTo(29.8f, -1.55f)
            lineTo(30.4f, -1.95f)
            lineTo(32.3f, -1.95f)
            lineTo(32.3f, 1.95f)
            lineTo(30.4f, 1.95f)
            lineTo(29.8f, 1.55f)
            lineTo(23.2f, 1.65f)
            lineTo(22.6f, 2.55f)
            lineTo(12.6f, 2.95f)
            lineTo(2.4f, 3.05f)
            lineTo(-4.8f, 2.35f)
            close()
        }
        drawDropShadow(c, body)
        fillSteelBody(c, body, -3.0f, 3.0f)

        // Olive ergonomic cheek pad on buttstock (keeps stock distinct from charcoal shoulder sleeve!)
        fill.color = Palette.OLIVE_MID
        c.drawRoundRect(RectF(-4.1f, -1.9f, 1.4f, 1.9f), 0.7f, 0.7f, fill)
        fill.color = Palette.OLIVE_HI
        c.drawRect(-3.6f, -1.4f, 1.0f, -0.35f, fill)

        // Subtle side magazine-well / dust-cover flare peeking slightly right of receiver (+Y)
        fill.color = STEEL_DEEP
        c.drawRoundRect(RectF(6.8f, 1.8f, 11.4f, 3.55f), 0.6f, 0.6f, fill)
        fill.color = Palette.BRASS_DARK
        c.drawRect(7.6f, 2.4f, 10.6f, 3.2f, fill)

        // Muted olive ventilated tactical handguard shroud aligned for support glove
        fill.color = Palette.OLIVE_BASE
        c.drawRoundRect(RectF(12.4f, -2.45f, 22.4f, 2.45f), 0.85f, 0.85f, fill)
        fill.color = Palette.OLIVE_MID
        c.drawRoundRect(RectF(12.8f, -2.1f, 22.0f, 0.5f), 0.55f, 0.55f, fill)
        stroke.color = 0x5A1A2210
        stroke.strokeWidth = 0.6f
        for (vx in floatArrayOf(14.5f, 17.0f, 19.5f)) {
            c.drawLine(vx, -1.9f, vx, 1.9f, stroke)
        }

        // Brushed upper rail highlight running continuously down barrel spine
        fill.color = STEEL_HIGHLIGHT
        c.drawRect(2.6f, -1.65f, 29.8f, -0.45f, fill)
        fill.color = STEEL_BRIGHT
        c.drawRect(23.5f, -1.1f, 29.4f, -0.45f, fill)

        // Tactical reflex optic housing with warm amber lens glint
        drawOpticBlock(c, 5.8f, -1.75f, 10.8f, 1.75f, oliveTrim = false)

        // Stepped forward sight post + muzzle crown band
        fill.color = STEEL_DEEP
        c.drawRect(22.6f, -2.15f, 24.4f, 2.15f, fill)
        fill.color = Palette.BRASS_HI
        c.drawRect(23.1f, -0.7f, 24.0f, 0.7f, fill)
        fill.color = STEEL_HIGHLIGHT
        c.drawRect(30.4f, -1.7f, 31.8f, -0.5f, fill)

        stroke.color = WEAPON_CONTOUR
        stroke.strokeWidth = 0.9f
        c.drawPath(body, stroke)
    }

    private fun drawAk47(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.9f)

        val body = Path().apply {
            moveTo(-4.8f, -2.3f)
            lineTo(2.4f, -2.95f)
            lineTo(12.6f, -2.9f)
            lineTo(22.4f, -2.45f)
            lineTo(23.0f, -1.55f)
            lineTo(30.0f, -1.5f)
            lineTo(32.2f, -1.85f)
            lineTo(32.2f, 1.85f)
            lineTo(30.0f, 1.5f)
            lineTo(23.0f, 1.55f)
            lineTo(22.4f, 2.45f)
            lineTo(12.6f, 2.9f)
            lineTo(2.4f, 2.95f)
            lineTo(-4.8f, 2.3f)
            close()
        }
        drawDropShadow(c, body)
        fillSteelBody(c, body, -3.0f, 3.0f)

        // Warm hardwood laminate stock & contoured handguard (high warmth contrast vs charcoal sleeves)
        fill.alpha = 255
        fill.shader = LinearGradient(
            0f, -2.4f, 0f, 2.4f,
            intArrayOf(Palette.BROWN_HI, Palette.BROWN_MID, Palette.BROWN_DEEP),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(RectF(-4.4f, -2.15f, 2.5f, 2.15f), 0.7f, 0.7f, fill)
        c.drawRoundRect(RectF(12.6f, -2.35f, 22.0f, 2.35f), 0.8f, 0.8f, fill)
        fill.shader = null

        // Brushed stamped top dust-cover rib + curved bakelite mag flare + brass bolt tab
        fill.color = Palette.BROWN_MID
        c.drawRoundRect(RectF(7.0f, 1.9f, 11.8f, 3.7f), 0.7f, 0.7f, fill)
        fill.color = STEEL_HIGHLIGHT
        c.drawRect(3.2f, -1.6f, 11.8f, -0.3f, fill)
        c.drawRect(23.0f, -1.1f, 30.0f, -0.3f, fill)
        fill.color = Palette.BRASS_HI
        c.drawRect(7.4f, 1.4f, 10.6f, 2.7f, fill) // warm brass bolt/selector tab
        c.drawRect(22.4f, -0.7f, 23.8f, 0.7f, fill)

        c.drawPath(body, stroke)
    }

    private fun drawFamas(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.9f)
        val body = Path().apply {
            moveTo(-5.2f, -2.75f)
            lineTo(22.0f, -2.7f)
            lineTo(23.2f, -1.55f)
            lineTo(31.8f, -1.55f)
            lineTo(31.8f, 1.55f)
            lineTo(23.2f, 1.55f)
            lineTo(22.0f, 2.7f)
            lineTo(-5.2f, 2.75f)
            close()
        }
        drawDropShadow(c, body)
        fillSteelBody(c, body, -2.75f, 2.75f)

        // Olive bullpup cheek-rest rear + iconic stepped carry handle bridge
        fill.color = Palette.OLIVE_BASE
        c.drawRoundRect(RectF(-4.6f, -2.25f, 3.2f, 2.25f), 0.7f, 0.7f, fill)
        fill.color = STEEL_HIGHLIGHT
        c.drawRoundRect(RectF(2.8f, -1.75f, 19.8f, 1.75f), 0.6f, 0.6f, fill)
        drawOpticBlock(c, 8.2f, -1.45f, 13.0f, 1.45f, oliveTrim = true)
        fill.color = STEEL_BRIGHT
        c.drawRect(23.6f, -1.0f, 31.2f, -0.25f, fill)

        c.drawPath(body, stroke)
    }

    private fun drawM14(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.9f)
        val body = Path().apply {
            moveTo(-5.0f, -2.35f)
            lineTo(2.8f, -3.05f)
            lineTo(21.4f, -2.65f)
            lineTo(22.4f, -1.55f)
            lineTo(30.4f, -1.5f)
            lineTo(32.2f, -1.9f)
            lineTo(32.2f, 1.9f)
            lineTo(30.4f, 1.5f)
            lineTo(22.4f, 1.55f)
            lineTo(21.4f, 2.65f)
            lineTo(2.8f, 3.05f)
            lineTo(-5.0f, 2.35f)
            close()
        }
        drawDropShadow(c, body)
        // Olive tactical EBR chassis + steel fluted marksman barrel
        fillSteelBody(c, body, -3.0f, 3.0f)
        fill.color = Palette.OLIVE_BASE
        c.drawRoundRect(RectF(-4.4f, -2.15f, 21.0f, 2.15f), 0.8f, 0.8f, fill)
        fill.color = Palette.OLIVE_HI
        c.drawRect(-3.6f, -1.75f, 20.2f, -0.6f, fill)

        // Long DMR optical scope + warm amber lens
        drawOpticBlock(c, 5.2f, -1.8f, 14.8f, 1.8f, oliveTrim = false)
        fill.color = STEEL_BRIGHT
        c.drawRect(22.8f, -1.05f, 30.8f, -0.25f, fill)

        c.drawPath(body, stroke)
    }

    private fun drawShotgun(c: Canvas, tactical: Boolean) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.9f)
        val body = Path().apply {
            moveTo(-4.8f, -2.35f)
            lineTo(2.8f, -3.05f)
            lineTo(12.6f, -2.95f)
            lineTo(22.8f, -2.65f)
            lineTo(23.5f, -1.9f)
            lineTo(31.8f, -1.9f)
            lineTo(31.8f, 1.9f)
            lineTo(23.5f, 1.9f)
            lineTo(22.8f, 2.65f)
            lineTo(12.6f, 2.95f)
            lineTo(2.8f, 3.05f)
            lineTo(-4.8f, 2.35f)
            close()
        }
        drawDropShadow(c, body)
        fillSteelBody(c, body, -3.0f, 3.0f)

        val trimColor = if (tactical) Palette.OLIVE_BASE else Palette.BROWN_MID
        val trimHi = if (tactical) Palette.OLIVE_HI else Palette.BROWN_HI

        // Stock & pump forend
        fill.color = trimColor
        c.drawRoundRect(RectF(-4.4f, -2.15f, 2.8f, 2.15f), 0.7f, 0.7f, fill)
        c.drawRoundRect(RectF(12.8f, -2.45f, 22.4f, 2.45f), 0.8f, 0.8f, fill)
        fill.color = trimHi
        c.drawRect(13.4f, -2.0f, 21.8f, -0.55f, fill)

        // Ribbed pump / ventilated SPAS shield + wide 12ga barrel highlight + brass shell port
        stroke.color = 0x5A12171D
        stroke.strokeWidth = 0.65f
        for (px in floatArrayOf(14.8f, 16.8f, 18.8f, 20.8f)) {
            c.drawLine(px, -2.0f, px, 2.0f, stroke)
        }
        fill.color = STEEL_HIGHLIGHT
        c.drawRect(3.6f, -1.55f, 30.8f, -0.4f, fill)
        fill.color = Palette.BRASS_HI
        c.drawRect(7.4f, 1.55f, 10.6f, 2.75f, fill)
        c.drawCircle(30.6f, 0f, 0.7f, fill)

        stroke.color = WEAPON_CONTOUR
        stroke.strokeWidth = 0.9f
        c.drawPath(body, stroke)
    }

    private fun drawM249(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.9f)
        val body = Path().apply {
            moveTo(-4.2f, -2.5f)
            lineTo(3.2f, -3.5f)
            lineTo(20.8f, -3.2f)
            lineTo(25.8f, -2.45f)
            lineTo(26.4f, -1.65f)
            lineTo(33.8f, -1.75f)
            lineTo(33.8f, 1.75f)
            lineTo(26.4f, 1.65f)
            lineTo(25.8f, 2.45f)
            lineTo(20.8f, 3.2f)
            lineTo(3.2f, 3.5f)
            lineTo(-4.2f, 2.5f)
            close()
        }
        drawDropShadow(c, body)
        // Olive 100-round ammo box + brass belt feed entering receiver right side
        val drumBox = RectF(7.2f, 2.2f, 16.4f, 6.8f)
        fill.color = Palette.OLIVE_BASE
        c.drawRoundRect(drumBox, 1.1f, 1.1f, fill)
        fill.color = Palette.OLIVE_HI
        c.drawRect(8.0f, 2.8f, 15.6f, 4.0f, fill)
        c.drawRoundRect(drumBox, 1.1f, 1.1f, stroke)

        fillSteelBody(c, body, -3.5f, 3.5f)
        // Top feed cover + brass cartridge links peeking across feed tray
        fill.color = Palette.BRASS_HI
        c.drawRect(9.2f, 0.2f, 14.5f, 3.1f, fill)
        fill.color = Palette.OLIVE_MID
        c.drawRoundRect(RectF(17.5f, -2.6f, 25.4f, 2.6f), 0.7f, 0.7f, fill)
        fill.color = STEEL_HIGHLIGHT
        c.drawRect(3.8f, -2.0f, 32.8f, -0.55f, fill)
        drawOpticBlock(c, 5.4f, -1.8f, 10.2f, 1.8f, oliveTrim = false)

        c.drawPath(body, stroke)
    }

    private fun drawBarrett(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.9f)
        val body = Path().apply {
            moveTo(-5.8f, -2.6f)
            lineTo(2.8f, -3.3f)
            lineTo(20.6f, -2.85f)
            lineTo(21.8f, -1.7f)
            lineTo(38.0f, -1.65f)
            lineTo(41.8f, -3.1f)
            lineTo(41.8f, 3.1f)
            lineTo(38.0f, 1.65f)
            lineTo(21.8f, 1.7f)
            lineTo(20.6f, 2.85f)
            lineTo(2.8f, 3.3f)
            lineTo(-5.8f, 2.6f)
            close()
        }
        drawDropShadow(c, body)
        fillSteelBody(c, body, -3.3f, 3.3f)

        // Olive padded cheek stock & fluted handguard shroud
        fill.color = Palette.OLIVE_BASE
        c.drawRoundRect(RectF(-5.2f, -2.2f, 2.0f, 2.2f), 0.7f, 0.7f, fill)
        c.drawRoundRect(RectF(12.2f, -2.45f, 20.4f, 2.45f), 0.7f, 0.7f, fill)

        // High-magnification optical scope with amber objective & ocular glints
        drawOpticBlock(c, 6.2f, -2.0f, 18.8f, 2.0f, oliveTrim = false)
        fill.color = STEEL_BRIGHT
        c.drawRect(22.2f, -1.1f, 38.2f, -0.25f, fill)
        fill.color = Palette.BRASS_HI
        c.drawRect(38.4f, -2.5f, 41.2f, -1.2f, fill)
        c.drawRect(38.4f, 1.2f, 41.2f, 2.5f, fill)

        c.drawPath(body, stroke)
    }

    private fun drawRpg7(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.9f)
        val body = Path().apply {
            moveTo(-9.0f, -3.6f)
            lineTo(-5.8f, -2.65f)
            lineTo(28.5f, -2.75f)
            lineTo(31.2f, -4.3f)
            lineTo(39.8f, 0f)
            lineTo(31.2f, 4.3f)
            lineTo(28.5f, 2.75f)
            lineTo(-5.8f, 2.65f)
            lineTo(-9.0f, 3.6f)
            close()
        }
        drawDropShadow(c, body)
        fill.alpha = 255
        fill.shader = LinearGradient(
            0f, -3.6f, 0f, 3.6f,
            intArrayOf(Palette.OLIVE_HI, Palette.OLIVE_BASE, Palette.OLIVE_DEEP),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(body, fill)
        fill.shader = null

        // Hardwood center heat guard + dark sculpted HEAT warhead nose + brass band
        fill.color = Palette.BROWN_MID
        c.drawRoundRect(RectF(4.2f, -3.45f, 17.0f, 3.45f), 1.0f, 1.0f, fill)
        fill.color = Palette.BROWN_HI
        c.drawRect(4.8f, -2.9f, 16.4f, -0.8f, fill)

        val warhead = Path().apply {
            moveTo(28.6f, -2.75f)
            lineTo(31.2f, -4.3f)
            lineTo(39.8f, 0f)
            lineTo(31.2f, 4.3f)
            lineTo(28.6f, 2.75f)
            close()
        }
        fill.color = STEEL_BODY
        c.drawPath(warhead, fill)
        fill.color = STEEL_HIGHLIGHT
        c.drawRect(29.0f, -1.8f, 34.4f, -0.6f, fill)
        fill.color = Palette.BRASS_HI
        c.drawRect(29.8f, -3.4f, 31.4f, 3.4f, fill)
        // Rear venturi ring bevel & optic bracket
        fill.color = STEEL_MID
        c.drawRect(-8.8f, -3.2f, -7.2f, 3.2f, fill)
        drawOpticBlock(c, 8.2f, -3.6f, 12.6f, -1.6f, oliveTrim = false)

        c.drawPath(body, stroke)
    }

    private fun drawMinigun(c: Canvas) {
        val fill = newFillPaint()
        val stroke = newStrokePaint(0.9f)
        val housing = RectF(-2.8f, -4.8f, 16.4f, 4.8f)
        val shadowPath = Path().apply {
            addRoundRect(housing, 2.3f, 2.3f, Path.Direction.CW)
            addRect(16.0f, -3.7f, 35.6f, 3.7f, Path.Direction.CW)
        }
        drawDropShadow(c, shadowPath)

        // Multi-barrel rotary cluster
        for (by in floatArrayOf(-2.8f, 0f, 2.8f)) {
            fill.color = if (by == 0f) STEEL_BODY else STEEL_MID
            c.drawRoundRect(RectF(15.6f, by - 1.1f, 35.8f, by + 1.1f), 0.55f, 0.55f, fill)
            c.drawRoundRect(RectF(15.6f, by - 1.1f, 35.8f, by + 1.1f), 0.55f, 0.55f, stroke)
        }
        // Brass & steel rotary barrel clamp collar
        fill.color = STEEL_DEEP
        c.drawRoundRect(RectF(27.6f, -4.2f, 31.6f, 4.2f), 0.9f, 0.9f, fill)
        fill.color = Palette.BRASS_HI
        c.drawRect(28.5f, -3.7f, 30.6f, 3.7f, fill)

        // Motor drive housing with olive ammo chute trim & top chainsaw-style grab bar
        fillSteelBody(c, Path().apply { addRoundRect(housing, 2.3f, 2.3f, Path.Direction.CW) }, -4.8f, 4.8f)
        fill.color = Palette.OLIVE_MID
        c.drawRoundRect(RectF(1.2f, -3.6f, 12.2f, 3.6f), 1.2f, 1.2f, fill)
        fill.color = STEEL_HIGHLIGHT
        c.drawRoundRect(RectF(7.8f, -5.8f, 15.2f, -3.6f), 0.9f, 0.9f, fill)
        c.drawRoundRect(housing, 2.3f, 2.3f, stroke)
    }
}
