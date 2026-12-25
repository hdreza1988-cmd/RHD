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
import com.example.game.EnemyKind

/**
 * Pre-baked high-resolution (4x supersampled) pure 2D top-down sprite layers for
 * all 10 non-boss enemy archetypes shared across all 150 campaign stages and future stages.
 *
 * Visual craft matches the upgraded player operator reference: seamless 24x24 ripstop
 * fabric weave & brushed ballistic metal shaders, layered collars/neck wraps for crisp
 * head-to-shoulder separation, stitched seams, fabric folds, leather straps, brass hardware,
 * surface wear, ambient occlusion, and top-left rim highlights.
 *
 * Hostile palettes remain unmistakably distinct from the player operator (charcoal / olive /
 * warm brown / amber goggles): enemies use crimson, burnt terracotta, gunmetal, plum-slate,
 * slate-teal, charred russet + safety orange, hazard yellow + black, command navy + plasma
 * cyan, and oxide iron-red with sharp emissive hostile visors.
 *
 * Local sprite convention: enemy faces +X, left side is -Y, right side is +Y.
 */
internal object Stage1EnemySpriteCache {

    private const val BAKE_SCALE = 4f

    object Colors {
        const val OUTLINE = 0xFF0C0E12.toInt()
        const val DARK_STEEL = 0xFF1B2027.toInt()
        const val MID_STEEL = 0xFF39424E.toInt()
        const val HI_STEEL = 0xFF6B7888.toInt()
        const val RIM_STEEL = 0xFF98A6B6.toInt()
        const val LEATHER_DEEP = 0xFF2B1C12.toInt()
        const val LEATHER_BASE = 0xFF563722.toInt()
        const val LEATHER_HI = 0xFF835838.toInt()
        const val BRASS_DARK = 0xFF855D22.toInt()
        const val BRASS = 0xFFDAA94E.toInt()
        const val BRASS_HI = 0xFFF3D07E.toInt()

        // Rifleman (Crimson / Rust Raider)
        const val RIFLE_DEEP = 0xFF3E1115.toInt()
        const val RIFLE_BASE = 0xFF7B2228.toInt()
        const val RIFLE_MID = 0xFF982F33.toInt()
        const val RIFLE_HI = 0xFFBE4744.toInt()

        // Flanker (Burnt Terracotta / Desert Amber Skirmisher)
        const val FLANK_DEEP = 0xFF4A1E0A.toInt()
        const val FLANK_BASE = 0xFF964118.toInt()
        const val FLANK_MID = 0xFFBA5823.toInt()
        const val FLANK_HI = 0xFFE37834.toInt()

        // Heavy (Armored Gunmetal / Crimson Pauldrons Juggernaut)
        const val HEAVY_DEEP = 0xFF181C1F.toInt()
        const val HEAVY_BASE = 0xFF333B3D.toInt()
        const val HEAVY_MID = 0xFF495456.toInt()
        const val HEAVY_HI = 0xFF6A7779.toInt()

        // Mortar (Muted Plum-Slate / Olive Artillery Crew)
        const val MORTAR_DEEP = 0xFF251D29.toInt()
        const val MORTAR_BASE = 0xFF46394E.toInt()
        const val MORTAR_MID = 0xFF5B4B65.toInt()
        const val MORTAR_HI = 0xFF786685.toInt()

        // Sniper (Deep Slate-Teal Ghillie Cloak)
        const val SNIPER_DEEP = 0xFF112329.toInt()
        const val SNIPER_BASE = 0xFF244956.toInt()
        const val SNIPER_MID = 0xFF346273.toInt()
        const val SNIPER_HI = 0xFF4D8699.toInt()

        // Pyro (Charred Russet / Safety Orange Tanks)
        const val PYRO_DEEP = 0xFF3E1508.toInt()
        const val PYRO_BASE = 0xFF842E11.toInt()
        const val PYRO_MID = 0xFFAE421A.toInt()
        const val PYRO_HI = 0xFFDC5C27.toInt()
        const val TANK_ORANGE = 0xFFEA580C.toInt()
        const val TANK_ORANGE_HI = 0xFFFB923C.toInt()

        // Bomber (Hazard Yellow / Black Sapper)
        const val BOMB_DEEP = 0xFF3D2E05.toInt()
        const val BOMB_BASE = 0xFFCFA007.toInt()
        const val BOMB_YELLOW = 0xFFEAB308.toInt()
        const val BOMB_YELLOW_HI = 0xFFFDE047.toInt()

        // Shield Captain (Deep Command Navy / Sky-Plasma Officer)
        const val CAP_DEEP = 0xFF0C1A3B.toInt()
        const val CAP_BASE = 0xFF1B3A7B.toInt()
        const val CAP_MID = 0xFF2951A1.toInt()
        const val CAP_HI = 0xFF4270C8.toInt()

        // Rocketeer (Oxide Iron-Red Flak Trooper)
        const val ROCKET_DEEP = 0xFF350F11.toInt()
        const val ROCKET_BASE = 0xFF6B1E20.toInt()
        const val ROCKET_MID = 0xFF892B2B.toInt()
        const val ROCKET_HI = 0xFFAE3F3A.toInt()

        // Emissive visors & accents
        const val VISOR_RED = 0xFFFF3048.toInt()
        const val VISOR_AMBER = 0xFFFBBF24.toInt()
        const val VISOR_MAGENTA = 0xFFFF2E63.toInt()
        const val VISOR_CYAN = 0xFF7DD3FC.toInt()
    }

    data class SpriteLayer(
        val bitmap: Bitmap,
        val worldLeft: Float,
        val worldTop: Float,
        val worldWidth: Float,
        val worldHeight: Float
    )

    class EnemyModelSprites(
        val torso: SpriteLayer,
        val head: SpriteLayer,
        val backGear: SpriteLayer? = null
    ) {
        fun recycle() {
            torso.bitmap.recycle()
            head.bitmap.recycle()
            backGear?.bitmap?.recycle()
        }
    }

    class Bundle(
        val shadowSoft: SpriteLayer,
        val shadowCrisp: SpriteLayer,
        val shadowDrone: SpriteLayer,
        val boot: SpriteLayer,
        val glove: SpriteLayer,
        val droneChassis: SpriteLayer,
        val models: Map<EnemyKind, EnemyModelSprites>
    ) {
        fun recycle() {
            shadowSoft.bitmap.recycle()
            shadowCrisp.bitmap.recycle()
            shadowDrone.bitmap.recycle()
            boot.bitmap.recycle()
            glove.bitmap.recycle()
            droneChassis.bitmap.recycle()
            models.values.forEach { it.recycle() }
        }
    }

    @Volatile
    private var cached: Bundle? = null

    fun getOrBuild(): Bundle {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val built = buildBundle()
            cached = built
            return built
        }
    }

    fun clearCache() {
        synchronized(this) {
            cached?.recycle()
            cached = null
        }
    }

    private fun buildBundle(): Bundle {
        val steelShader = createBrushedMetalShader(Colors.MID_STEEL, Colors.HI_STEEL, Colors.DARK_STEEL)
        val darkSteelShader = createBrushedMetalShader(0xFF282F38.toInt(), 0xFF424C59.toInt(), 0xFF15191F.toInt())
        val models = HashMap<EnemyKind, EnemyModelSprites>(10)

        models[EnemyKind.RIFLEMAN] = EnemyModelSprites(
            torso = bakeRiflemanTorso(darkSteelShader),
            head = bakeRiflemanHead(),
            backGear = bakeCompactPack(Colors.DARK_STEEL, Colors.RIFLE_DEEP, Colors.RIFLE_HI, Colors.BRASS, isCaptain = false)
        )
        models[EnemyKind.FLANKER] = EnemyModelSprites(
            torso = bakeFlankerTorso(darkSteelShader),
            head = bakeFlankerHead(),
            backGear = bakeFlankerScarf()
        )
        models[EnemyKind.HEAVY] = EnemyModelSprites(
            torso = bakeHeavyTorso(steelShader, darkSteelShader),
            head = bakeHeavyHead(steelShader),
            backGear = bakeHeavyAmmoPack(steelShader)
        )
        models[EnemyKind.MORTAR] = EnemyModelSprites(
            torso = bakeMortarTorso(),
            head = bakeMortarHead(),
            backGear = bakeMortarTubePack(steelShader)
        )
        models[EnemyKind.SNIPER] = EnemyModelSprites(
            torso = bakeSniperTorso(),
            head = bakeSniperHead(),
            backGear = bakeSniperCapeTail()
        )
        models[EnemyKind.PYRO] = EnemyModelSprites(
            torso = bakePyroTorso(),
            head = bakePyroHead(darkSteelShader),
            backGear = bakePyroFuelTanks()
        )
        models[EnemyKind.BOMBER] = EnemyModelSprites(
            torso = bakeBomberTorso(),
            head = bakeBomberHead(),
            backGear = bakeBomberSatchelPack()
        )
        models[EnemyKind.SHIELD_CAPTAIN] = EnemyModelSprites(
            torso = bakeShieldCaptainTorso(steelShader),
            head = bakeShieldCaptainHead(darkSteelShader),
            backGear = bakeCompactPack(Colors.CAP_DEEP, Colors.CAP_BASE, Colors.VISOR_CYAN, Colors.BRASS_HI, isCaptain = true)
        )
        models[EnemyKind.ROCKETEER] = EnemyModelSprites(
            torso = bakeRocketeerTorso(darkSteelShader),
            head = bakeRocketeerHead(darkSteelShader),
            backGear = bakeRocketeerWarheadPack(steelShader)
        )

        return Bundle(
            shadowSoft = bakeRadialShadow(radius = 28f, centerAlpha = 0x72, midAlpha = 0x30),
            shadowCrisp = bakeRadialShadow(radius = 19f, centerAlpha = 0x94, midAlpha = 0x48),
            shadowDrone = bakeRadialShadow(radius = 20f, centerAlpha = 0x58, midAlpha = 0x22),
            boot = bakeBoot(),
            glove = bakeGlove(),
            droneChassis = bakeDroneChassis(steelShader, darkSteelShader),
            models = models
        )
    }

    /**
     * Seamless 24x24 diagonal ripstop fabric weave matching [Stage1OperatorSpriteCache].
     */
    private fun createRipstopShader(baseColor: Int, lightColor: Int, darkColor: Int): BitmapShader {
        val sz = 24
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        for (y in 0 until sz) {
            for (x in 0 until sz) {
                val gridLine = (x % 6 == 0) || (y % 6 == 0)
                val diagWeave = ((x + y) % 2 == 0)
                val pixel = when {
                    x % 6 == 0 && y % 6 == 0 -> darkColor
                    gridLine -> blendArgb(baseColor, lightColor, 0.34f)
                    diagWeave -> blendArgb(baseColor, lightColor, 0.13f)
                    else -> blendArgb(baseColor, darkColor, 0.19f)
                }
                bmp.setPixel(x, y, pixel)
            }
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    /**
     * Seamless 24x24 brushed ballistic metal grain for armor plates, pauldrons, and hulls.
     */
    private fun createBrushedMetalShader(baseColor: Int, lightColor: Int, darkColor: Int): BitmapShader {
        val sz = 24
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        for (y in 0 until sz) {
            val streak = ((y * 17 + 5) % 11)
            for (x in 0 until sz) {
                val h = ((x * 13 + y * 7) % 19)
                val pixel = when {
                    streak == 0 && h < 12 -> blendArgb(baseColor, lightColor, 0.28f)
                    streak == 3 && h > 9 -> blendArgb(baseColor, darkColor, 0.26f)
                    y % 4 == 0 && (x + y) % 3 == 0 -> blendArgb(baseColor, lightColor, 0.14f)
                    (x + y * 2) % 9 == 0 -> blendArgb(baseColor, darkColor, 0.14f)
                    else -> baseColor
                }
                bmp.setPixel(x, y, pixel)
            }
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    /**
     * Heavy woven canvas / quilted ballistic texture for mortar ponchos, packs, and pouches.
     */
    private fun createCanvasShader(baseColor: Int, lightColor: Int, darkColor: Int): BitmapShader {
        val sz = 16
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        for (y in 0 until sz) {
            for (x in 0 until sz) {
                val bx = (x / 2) % 2
                val by = (y / 2) % 2
                val pixel = when {
                    bx == by && (x % 2 == 0) -> blendArgb(baseColor, lightColor, 0.22f)
                    bx != by && (y % 2 == 0) -> blendArgb(baseColor, darkColor, 0.22f)
                    else -> baseColor
                }
                bmp.setPixel(x, y, pixel)
            }
        }
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun bakeLayer(
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        draw: (Canvas) -> Unit
    ): SpriteLayer {
        val pw = (width * BAKE_SCALE).toInt().coerceAtLeast(8)
        val ph = (height * BAKE_SCALE).toInt().coerceAtLeast(8)
        val bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(BAKE_SCALE, BAKE_SCALE)
        c.translate(-left, -top)
        draw(c)
        return SpriteLayer(bmp, left, top, width, height)
    }

    private fun newFill() = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun newStroke() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun bakeRadialShadow(radius: Float, centerAlpha: Int, midAlpha: Int): SpriteLayer {
        val pad = radius + 2.5f
        return bakeLayer(-pad, -pad, pad * 2f, pad * 2f) { c ->
            val p = newFill()
            p.shader = RadialGradient(
                0f, 0f, radius,
                intArrayOf(
                    (centerAlpha shl 24) or 0x00100B07,
                    (midAlpha shl 24) or 0x00140E09,
                    (midAlpha / 3 shl 24) or 0x00140E09,
                    0x00000000
                ),
                floatArrayOf(0f, 0.48f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(0f, 0f, radius, p)
        }
    }

    private fun bakeBoot(): SpriteLayer = bakeLayer(-8.5f, -5.5f, 17.5f, 11f) { c ->
        val f = newFill()
        val s = newStroke()
        // Lugged rubber sole silhouette
        val sole = RectF(-6.8f, -3.7f, 7.6f, 3.7f)
        f.color = 0xFF141315.toInt()
        c.drawRoundRect(sole, 3.0f, 3.0f, f)
        // Tread notch peeks along sole edge
        f.color = 0xFF282628.toInt()
        for (tx in floatArrayOf(-4.5f, -1.5f, 1.5f, 4.5f)) {
            c.drawRect(tx, -3.8f, tx + 1.2f, -3.1f, f)
            c.drawRect(tx, 3.1f, tx + 1.2f, 3.8f, f)
        }
        // Weathered dark leather combat boot upper
        val upper = RectF(-5.8f, -2.9f, 6.4f, 2.9f)
        f.shader = LinearGradient(
            -5.5f, -2.8f, 6.5f, 2.8f,
            intArrayOf(0xFF3E3430.toInt(), 0xFF5D4D45.toInt(), 0xFF2A211E.toInt()),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(upper, 2.3f, 2.3f, f)
        f.shader = null
        // Steel-scuffed reinforced toe cap
        f.color = 0xFF2B2C30.toInt()
        c.drawRoundRect(RectF(2.4f, -2.5f, 6.5f, 2.5f), 2.1f, 2.1f, f)
        f.color = 0x559AA3AD
        c.drawOval(RectF(3.3f, -1.6f, 5.4f, 0.6f), f)
        // Boot lace ridges
        s.color = 0xFF231C19.toInt()
        s.strokeWidth = 0.7f
        for (lx in floatArrayOf(-1.2f, 0.5f, 2.0f)) {
            c.drawLine(lx, -1.5f, lx, 1.5f, s)
        }
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.0f
        c.drawRoundRect(sole, 3.0f, 3.0f, s)
    }

    private fun bakeGlove(): SpriteLayer = bakeLayer(-5.8f, -5.8f, 11.6f, 11.6f) { c ->
        val f = newFill()
        val s = newStroke()
        // Textured tactical leather palm
        f.shader = RadialGradient(
            -0.8f, -1.0f, 4.6f,
            intArrayOf(0xFF6B584C.toInt(), 0xFF3D312B.toInt(), 0xFF201815.toInt()),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(RectF(-4.0f, -3.9f, 4.0f, 3.9f), 2.4f, 2.4f, f)
        f.shader = null
        // Molded armored knuckle guard plate
        val guard = RectF(-1.4f, -3.0f, 1.9f, 3.0f)
        f.color = 0xFF292E35.toInt()
        c.drawRoundRect(guard, 1.1f, 1.1f, f)
        f.color = 0xFF83909F.toInt()
        for (ky in floatArrayOf(-1.7f, 0f, 1.7f)) {
            c.drawCircle(0.3f, ky, 0.78f, f)
        }
        // Cuff seam
        s.color = 0x80121010.toInt()
        s.strokeWidth = 0.75f
        c.drawLine(-2.6f, -3.2f, -2.6f, 3.2f, s)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.05f
        c.drawRoundRect(RectF(-4.0f, -3.9f, 4.0f, 3.9f), 2.4f, 2.4f, s)
    }

    private fun drawShoulderTorsoBase(
        c: Canvas,
        weave: BitmapShader,
        shoulderW: Float,
        depth: Float,
        vestShader: BitmapShader?,
        vestColor: Int,
        vestHi: Int,
        strapColor: Int,
        strapHi: Int,
        accentStripe: Int,
        collarDark: Int,
        collarBase: Int,
        collarHi: Int,
        heavyPauldrons: Boolean = false,
        pauldronColor: Int = Colors.HEAVY_BASE,
        pauldronHi: Int = Colors.HEAVY_HI,
        rimColor: Int = 0x48A6B4C4
    ) {
        val f = newFill()
        val s = newStroke()
        // Sculpted athletic deltoid silhouette
        val bp = Path().apply {
            moveTo(depth * 0.88f, -shoulderW * 0.50f)
            cubicTo(depth * 1.10f, -shoulderW * 0.80f, depth * 0.62f, -shoulderW * 1.03f, -0.4f, -shoulderW)
            cubicTo(-depth * 0.68f, -shoulderW * 0.98f, -depth * 1.04f, -shoulderW * 0.78f, -depth * 0.98f, -shoulderW * 0.42f)
            lineTo(-depth * 1.02f, 0f)
            lineTo(-depth * 0.98f, shoulderW * 0.42f)
            cubicTo(-depth * 1.04f, shoulderW * 0.78f, -depth * 0.68f, shoulderW * 0.98f, -0.4f, shoulderW)
            cubicTo(depth * 0.62f, shoulderW * 1.03f, depth * 1.10f, shoulderW * 0.80f, depth * 0.88f, shoulderW * 0.50f)
            cubicTo(depth * 1.12f, shoulderW * 0.22f, depth * 1.12f, -shoulderW * 0.22f, depth * 0.88f, -shoulderW * 0.50f)
            close()
        }
        f.shader = weave
        c.drawPath(bp, f)
        f.shader = null

        // Volumetric NW highlight & SE shadow across sculpted shoulders
        f.shader = RadialGradient(
            2.2f, -shoulderW * 0.26f, shoulderW * 1.28f,
            intArrayOf(0x40FFFFFF, 0x00000000, 0x7608090C),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(bp, f)
        f.shader = null

        // Radiating fabric fold creases & subtle catch highlights
        s.color = 0x5C0D0F14
        s.strokeWidth = 1.15f
        c.drawLine(0.6f, -shoulderW * 0.50f, -depth * 0.62f, -shoulderW * 0.78f, s)
        c.drawLine(0.6f, shoulderW * 0.50f, -depth * 0.62f, shoulderW * 0.78f, s)
        c.drawLine(depth * 0.30f, -shoulderW * 0.58f, depth * 0.56f, -shoulderW * 0.84f, s)
        c.drawLine(depth * 0.30f, shoulderW * 0.58f, depth * 0.56f, shoulderW * 0.84f, s)
        s.color = 0x42FFFFFF
        s.strokeWidth = 0.85f
        c.drawLine(-0.3f, -shoulderW * 0.55f, -depth * 0.50f, -shoulderW * 0.72f, s)
        c.drawLine(depth * 0.18f, -shoulderW * 0.62f, depth * 0.44f, -shoulderW * 0.82f, s)

        // Shaped ballistic vest / chest plate carrier
        val vestPath = Path().apply {
            moveTo(depth * 0.90f, -shoulderW * 0.46f)
            cubicTo(depth * 0.68f, -shoulderW * 0.66f, -depth * 0.25f, -shoulderW * 0.68f, -depth * 0.78f, -shoulderW * 0.52f)
            lineTo(-depth * 0.84f, 0f)
            lineTo(-depth * 0.78f, shoulderW * 0.52f)
            cubicTo(-depth * 0.25f, shoulderW * 0.68f, depth * 0.68f, shoulderW * 0.66f, depth * 0.90f, shoulderW * 0.46f)
            cubicTo(depth * 1.06f, shoulderW * 0.20f, depth * 1.06f, -shoulderW * 0.20f, depth * 0.90f, -shoulderW * 0.46f)
            close()
        }
        if (vestShader != null) {
            f.shader = vestShader
        } else {
            f.color = vestColor
        }
        c.drawPath(vestPath, f)
        f.shader = null
        // Beveled vest shading gradient
        f.shader = LinearGradient(
            depth * 0.8f, -shoulderW * 0.55f, -depth * 0.8f, shoulderW * 0.55f,
            intArrayOf((vestHi and 0x00FFFFFF) or 0x42000000, 0x00000000, 0x5E090B0E),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(vestPath, f)
        f.shader = null
        // Subtle MOLLE webbing stitch lines across vest shoulders
        s.color = 0x50101216
        s.strokeWidth = 0.8f
        for (frac in floatArrayOf(-0.5f, -0.15f, 0.20f, 0.52f)) {
            val mx = depth * frac
            c.drawLine(mx, -shoulderW * 0.59f, mx, -shoulderW * 0.31f, s)
            c.drawLine(mx, shoulderW * 0.31f, mx, shoulderW * 0.59f, s)
        }
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.05f
        c.drawPath(vestPath, s)

        // Shoulder harness straps + beveled brass buckles
        for (sy in floatArrayOf(-shoulderW * 0.39f, shoulderW * 0.39f)) {
            f.color = strapColor
            c.drawRoundRect(RectF(-depth * 0.80f, sy - 1.65f, depth * 0.78f, sy + 1.65f), 0.8f, 0.8f, f)
            f.color = strapHi
            c.drawRect(-depth * 0.75f, sy - 1.25f, depth * 0.72f, sy - 0.40f, f)
            // Buckle clasp
            f.color = Colors.DARK_STEEL
            c.drawRoundRect(RectF(depth * 0.16f, sy - 2.0f, depth * 0.44f, sy + 2.0f), 0.6f, 0.6f, f)
            f.color = accentStripe
            c.drawRect(depth * 0.22f, sy - 1.35f, depth * 0.38f, sy + 1.35f, f)
            s.color = Colors.OUTLINE
            s.strokeWidth = 0.75f
            c.drawRoundRect(RectF(-depth * 0.80f, sy - 1.65f, depth * 0.78f, sy + 1.65f), 0.8f, 0.8f, s)
        }

        // Layered shoulder armor / raglan seam panels
        if (heavyPauldrons) {
            for (sign in floatArrayOf(-1f, 1f)) {
                val pyTop = if (sign < 0f) -shoulderW * 1.06f else shoulderW * 0.46f
                val pr = RectF(-9.0f, pyTop, 9.0f, pyTop + shoulderW * 0.60f)
                f.color = pauldronColor
                c.drawRoundRect(pr, 3.4f, 3.4f, f)
                f.shader = LinearGradient(
                    -8f, pyTop, 8f, pyTop + shoulderW * 0.60f,
                    intArrayOf((pauldronHi and 0x00FFFFFF) or 0x55000000, 0x00000000, 0x5E090B0E),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawRoundRect(pr, 3.4f, 3.4f, f)
                f.shader = null
                // Bold unit stripe across center of pauldron
                f.color = accentStripe
                c.drawRect(-7.2f, pyTop + shoulderW * 0.23f, 7.2f, pyTop + shoulderW * 0.37f, f)
                // Edge bevel & corner steel rivets
                s.color = 0x48FFFFFF
                s.strokeWidth = 0.8f
                c.drawLine(-7.2f, pyTop + 1.2f, 7.2f, pyTop + 1.2f, s)
                f.color = Colors.RIM_STEEL
                for (rx in floatArrayOf(-5.8f, 5.8f)) {
                    c.drawCircle(rx, pyTop + 2.3f, 0.9f, f)
                    c.drawCircle(rx, pyTop + shoulderW * 0.60f - 2.3f, 0.9f, f)
                }
                s.color = Colors.OUTLINE
                s.strokeWidth = 1.25f
                c.drawRoundRect(pr, 3.4f, 3.4f, s)
            }
        } else {
            for (sign in floatArrayOf(-1f, 1f)) {
                val seamY = sign * shoulderW * 0.77f
                val pad = RectF(-4.2f, seamY - 2.3f, 3.8f, seamY + 2.3f)
                f.color = vestColor
                c.drawRoundRect(pad, 1.6f, 1.6f, f)
                s.color = (vestHi and 0x00FFFFFF) or 0x66000000
                s.strokeWidth = 0.7f
                c.drawLine(-3.0f, seamY - sign * 0.8f, 2.6f, seamY - sign * 0.8f, s)
                s.color = Colors.OUTLINE
                s.strokeWidth = 0.85f
                c.drawRoundRect(pad, 1.6f, 1.6f, s)
            }
        }

        // Layered collar / neck wrap / gorget for crisp separation between shoulders & head
        val collarR = RectF(-6.0f, -shoulderW * 0.50f, 7.2f, shoulderW * 0.50f)
        f.shader = LinearGradient(
            -5f, -7f, 6f, 7f,
            intArrayOf(collarHi, collarBase, collarDark),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawOval(collarR, f)
        f.shader = null
        s.color = 0x6E100E0C
        s.strokeWidth = 0.9f
        c.drawArc(RectF(-5.0f, -shoulderW * 0.44f, 6.2f, shoulderW * 0.44f), 130f, 100f, false, s)
        c.drawArc(RectF(-3.8f, -shoulderW * 0.38f, 5.4f, shoulderW * 0.38f), -50f, 100f, false, s)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.05f
        c.drawOval(collarR, s)

        // Clean outer silhouette contour + crisp NW rim highlight
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.5f
        c.drawPath(bp, s)
        s.color = rimColor
        s.strokeWidth = 0.95f
        c.drawArc(RectF(-depth, -shoulderW + 0.5f, depth, 0f), 195f, 128f, false, s)

        // Grounded ambient occlusion directly under helmet
        f.shader = RadialGradient(
            0.4f, 0f, 10.2f,
            intArrayOf(0x9007080B.toInt(), 0x3807080B, 0x00000000),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(0.4f, 0f, 10.2f, f)
        f.shader = null
    }

    private fun drawHelmetDome(
        c: Canvas,
        shellDark: Int,
        shellBase: Int,
        shellHi: Int,
        visorColor: Int,
        radiusX: Float = 9.6f,
        radiusY: Float = 8.9f,
        visorSweep: Float = 88f,
        hasBrim: Boolean = false,
        stripeColor: Int = 0,
        shellShader: BitmapShader? = null,
        hasEarCups: Boolean = false,
        rearMarkerColor: Int = 0,
        splitVisor: Boolean = false
    ) {
        val f = newFill()
        val s = newStroke()

        if (hasEarCups) {
            for (sign in floatArrayOf(-1f, 1f)) {
                val earTop = if (sign < 0f) -radiusY - 2.3f else radiusY - 1.5f
                val earR = RectF(-3.0f, earTop, 3.8f, earTop + 3.8f)
                f.color = Colors.DARK_STEEL
                c.drawRoundRect(earR, 1.7f, 1.7f, f)
                f.color = shellBase
                c.drawRoundRect(RectF(-1.8f, earTop + 0.9f, 2.6f, earTop + 2.9f), 0.9f, 0.9f, f)
                s.color = Colors.OUTLINE
                s.strokeWidth = 0.95f
                c.drawRoundRect(earR, 1.7f, 1.7f, s)
            }
        }

        if (hasBrim) {
            val brim = Path().apply {
                moveTo(radiusX * 0.60f, -radiusY * 0.74f)
                cubicTo(radiusX * 1.26f, -radiusY * 0.58f, radiusX * 1.44f, -2.5f, radiusX * 1.46f, 0f)
                cubicTo(radiusX * 1.44f, 2.5f, radiusX * 1.26f, radiusY * 0.58f, radiusX * 0.60f, radiusY * 0.74f)
                quadTo(radiusX * 0.82f, 0f, radiusX * 0.60f, -radiusY * 0.74f)
                close()
            }
            f.shader = LinearGradient(
                radiusX * 0.6f, -radiusY * 0.5f, radiusX * 1.4f, radiusY * 0.5f,
                intArrayOf(shellHi, shellBase, shellDark),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(brim, f)
            f.shader = null
            s.color = 0x4AFFFFFF
            s.strokeWidth = 0.7f
            c.drawArc(RectF(radiusX * 0.55f, -radiusY * 0.58f, radiusX * 1.32f, radiusY * 0.58f), -58f, 116f, false, s)
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.1f
            c.drawPath(brim, s)
        }

        val dome = RectF(-radiusX, -radiusY, radiusX, radiusY)
        if (shellShader != null) {
            f.shader = shellShader
            c.drawOval(dome, f)
            f.shader = null
        }
        f.shader = RadialGradient(
            radiusX * 0.14f, -radiusY * 0.30f, radiusX * 1.42f,
            intArrayOf(
                if (shellShader != null) (shellHi and 0x00FFFFFF) or 0x6E000000 else shellHi,
                if (shellShader != null) (shellBase and 0x00FFFFFF) or 0x48000000 else shellBase,
                if (shellShader != null) (shellDark and 0x00FFFFFF) or 0xAA000000.toInt() else shellDark
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawOval(dome, f)
        f.shader = null

        c.save()
        val clip = Path().apply { addOval(dome, Path.Direction.CW) }
        c.clipPath(clip)
        if (stripeColor != 0) {
            f.color = stripeColor
            c.drawRect(-radiusX, -2.3f, radiusX * 0.66f, 2.3f, f)
            s.color = 0x44000000
            s.strokeWidth = 0.7f
            c.drawLine(-radiusX, -2.3f, radiusX * 0.66f, -2.3f, s)
            c.drawLine(-radiusX, 2.3f, radiusX * 0.66f, 2.3f, s)
        }
        // Subtle stitched panel seams across helmet crown
        s.color = 0x560C0E12
        s.strokeWidth = 0.8f
        c.drawLine(-radiusX * 0.2f, -radiusY, -radiusX * 0.2f, radiusY, s)
        if (stripeColor == 0) {
            c.drawLine(-radiusX, 0f, radiusX * 0.58f, 0f, s)
        }
        c.restore()

        // Optional rear IFF helmet tab for instant 360° silhouette tracking
        if (rearMarkerColor != 0) {
            f.color = Colors.DARK_STEEL
            c.drawRoundRect(RectF(-radiusX * 0.94f, -2.3f, -radiusX * 0.66f, 2.3f), 0.7f, 0.7f, f)
            f.color = rearMarkerColor
            c.drawRect(-radiusX * 0.88f, -1.6f, -radiusX * 0.72f, 1.6f, f)
        }

        // Bold emissive hostile visor slit facing +X (instant threat & direction cue)
        val visorRect = RectF(-radiusX * 0.36f, -radiusY * 0.68f, radiusX * 0.97f, radiusY * 0.68f)
        if (splitVisor) {
            for (angle in floatArrayOf(-visorSweep * 0.44f, 6f)) {
                val seg = visorSweep * 0.38f
                s.color = Colors.OUTLINE
                s.strokeWidth = 4.2f
                c.drawArc(visorRect, angle, seg, false, s)
                s.color = visorColor
                s.strokeWidth = 2.5f
                c.drawArc(visorRect, angle + 2f, seg - 4f, false, s)
                s.color = 0xC8FFFFFF.toInt()
                s.strokeWidth = 0.8f
                c.drawArc(visorRect, angle + 4f, seg * 0.38f, false, s)
            }
        } else {
            s.color = Colors.OUTLINE
            s.strokeWidth = 4.2f
            c.drawArc(visorRect, -visorSweep * 0.5f, visorSweep, false, s)
            s.color = visorColor
            s.strokeWidth = 2.5f
            c.drawArc(visorRect, -visorSweep * 0.46f, visorSweep * 0.92f, false, s)
            s.color = 0xB8FFFFFF.toInt()
            s.strokeWidth = 0.85f
            c.drawArc(visorRect, -visorSweep * 0.36f, visorSweep * 0.36f, false, s)
        }

        // Helmet contour + crisp NW catch rim
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.35f
        c.drawOval(dome, s)
        s.color = 0x58D0DCE8
        s.strokeWidth = 0.85f
        c.drawArc(RectF(-radiusX + 0.6f, -radiusY + 0.6f, radiusX - 0.6f, radiusY - 0.6f), 192f, 114f, false, s)
    }

    private fun bakeCompactPack(
        dark: Int,
        base: Int,
        tabColor: Int,
        buckleColor: Int,
        isCaptain: Boolean
    ): SpriteLayer = bakeLayer(-20f, -15f, 20f, 30f) { c ->
        val f = newFill()
        val s = newStroke()
        // Side utility pouches flanking the pack
        for (sign in floatArrayOf(-1f, 1f)) {
            val top = if (sign < 0f) -12.0f else 8.2f
            val pr = RectF(-14.6f, top, -7.0f, top + 3.8f)
            f.color = dark
            c.drawRoundRect(pr, 1.4f, 1.4f, f)
            s.color = 0x45FFFFFF
            s.strokeWidth = 0.65f
            c.drawLine(-13.4f, top + 0.9f, -8.2f, top + 0.9f, s)
            s.color = Colors.OUTLINE
            s.strokeWidth = 0.95f
            c.drawRoundRect(pr, 1.4f, 1.4f, s)
        }
        // Main rucksack shell with directional shading
        val r = RectF(-16.2f, -8.8f, -5.2f, 8.8f)
        f.color = base
        c.drawRoundRect(r, 2.8f, 2.8f, f)
        f.shader = LinearGradient(
            -5f, -8.5f, -16f, 8.5f,
            intArrayOf(0x36FFFFFF, 0x00000000, 0x62080A0D),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(r, 2.8f, 2.8f, f)
        f.shader = null
        // Top flap panel
        val flap = RectF(-14.6f, -6.5f, -6.6f, 6.5f)
        f.color = dark
        c.drawRoundRect(flap, 1.8f, 1.8f, f)
        s.color = 0x55A0ACB8
        s.strokeWidth = 0.7f
        c.drawLine(-13.6f, -5.2f, -7.6f, -5.2f, s)
        c.drawLine(-13.6f, 5.2f, -7.6f, 5.2f, s)
        // Compression straps & brass buckles
        for (sy in floatArrayOf(-4.5f, 4.5f)) {
            f.color = Colors.LEATHER_BASE
            c.drawRect(-16.0f, sy - 1.1f, -5.5f, sy + 1.1f, f)
            f.color = buckleColor
            c.drawRect(-12.2f, sy - 1.3f, -10.5f, sy + 1.3f, f)
        }
        // Center indicator core / IFF patch
        if (isCaptain) {
            f.color = Colors.DARK_STEEL
            c.drawCircle(-10.8f, 0f, 3.0f, f)
            f.color = tabColor
            c.drawCircle(-10.8f, 0f, 1.9f, f)
            // Short officer command antenna
            s.color = Colors.OUTLINE
            s.strokeWidth = 2.0f
            c.drawLine(-8.0f, -7.2f, -17.5f, -12.8f, s)
            s.color = Colors.RIM_STEEL
            s.strokeWidth = 0.9f
            c.drawLine(-8.0f, -7.2f, -17.5f, -12.8f, s)
            f.color = tabColor
            c.drawCircle(-17.5f, -12.8f, 1.1f, f)
        } else {
            f.color = tabColor
            c.drawRect(-12.8f, -2.0f, -8.8f, 2.0f, f)
        }
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.25f
        c.drawRoundRect(r, 2.8f, 2.8f, s)
    }

    // 1. RIFLEMAN — Crimson/Rust Raider with ballistic chest rig, ammo pouches, bandana & field helmet
    private fun bakeRiflemanTorso(darkSteelShader: BitmapShader): SpriteLayer = bakeLayer(-17f, -23f, 34f, 46f) { c ->
        val weave = createRipstopShader(Colors.RIFLE_BASE, Colors.RIFLE_HI, Colors.RIFLE_DEEP)
        drawShoulderTorsoBase(
            c, weave,
            shoulderW = 16.8f, depth = 9.8f,
            vestShader = darkSteelShader,
            vestColor = Colors.DARK_STEEL, vestHi = Colors.HI_STEEL,
            strapColor = Colors.LEATHER_BASE, strapHi = Colors.LEATHER_HI,
            accentStripe = Colors.BRASS,
            collarDark = 0xFF3A1616.toInt(), collarBase = 0xFF6B2828.toInt(), collarHi = 0xFF9E4442.toInt()
        )
        val f = newFill()
        val s = newStroke()
        // Red hostile shoulder band on left sleeve (-Y)
        f.color = Colors.RIFLE_HI
        c.drawRoundRect(RectF(-1.8f, -16.8f, 2.0f, -13.6f), 0.7f, 0.7f, f)
        // 3 stitched chest ammo pouches with brass snap buttons
        for (py in floatArrayOf(-6.2f, -1.7f, 2.8f)) {
            val pr = RectF(5.6f, py, 10.6f, py + 3.4f)
            f.color = if (py == -1.7f) Colors.LEATHER_BASE else 0xFF5A2524.toInt()
            c.drawRoundRect(pr, 0.8f, 0.8f, f)
            f.color = Colors.BRASS_HI
            c.drawCircle(8.4f, py + 1.7f, 0.55f, f)
            s.color = Colors.OUTLINE
            s.strokeWidth = 0.8f
            c.drawRoundRect(pr, 0.8f, 0.8f, s)
        }
    }

    private fun bakeRiflemanHead(): SpriteLayer = bakeLayer(-15f, -14f, 30f, 28f) { c ->
        drawHelmetDome(
            c,
            shellDark = 0xFF1A1214.toInt(),
            shellBase = 0xFF362426.toInt(),
            shellHi = 0xFF5E4345.toInt(),
            visorColor = Colors.VISOR_RED,
            radiusX = 9.5f, radiusY = 8.7f,
            visorSweep = 88f,
            hasBrim = true,
            stripeColor = Colors.RIFLE_HI,
            hasEarCups = true,
            rearMarkerColor = Colors.VISOR_RED
        )
    }

    // 2. FLANKER — Swept terracotta delta skirmisher with diagonal bandolier & dual-tail fluttering scarf
    private fun bakeFlankerTorso(darkSteelShader: BitmapShader): SpriteLayer = bakeLayer(-18f, -24f, 36f, 48f) { c ->
        val f = newFill()
        val s = newStroke()
        val weave = createRipstopShader(Colors.FLANK_BASE, Colors.FLANK_HI, Colors.FLANK_DEEP)
        val swept = Path().apply {
            moveTo(11.8f, 0f)
            cubicTo(8.5f, -8.5f, 3.8f, -15.5f, -0.8f, -16.8f)
            lineTo(-9.2f, -18.2f)
            cubicTo(-8.2f, -10f, -6.2f, -4f, -6.2f, 0f)
            cubicTo(-6.2f, 4f, -8.2f, 10f, -9.2f, 18.2f)
            lineTo(-0.8f, 16.8f)
            cubicTo(3.8f, 15.5f, 8.5f, 8.5f, 11.8f, 0f)
            close()
        }
        f.shader = weave
        c.drawPath(swept, f)
        f.shader = null

        // Volumetric shading & fabric folds
        f.shader = RadialGradient(
            3f, -5f, 22f,
            intArrayOf(0x3CFFE0B5, 0x00000000, 0x701A0B05),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(swept, f)
        f.shader = null

        // Swept high-visibility burnt-amber aero shoulder stripes
        s.color = Colors.FLANK_HI
        s.strokeWidth = 3.0f
        c.drawLine(4.5f, -11.5f, -5.8f, -15.6f, s)
        c.drawLine(4.5f, 11.5f, -5.8f, 15.6f, s)
        s.color = 0x55FFF0D8
        s.strokeWidth = 0.8f
        c.drawLine(4.2f, -12.2f, -5.2f, -16.1f, s)

        // Compact recon chest harness + diagonal bandolier with brass SMG mags
        val rig = RectF(-4.8f, -7.8f, 6.8f, 7.8f)
        f.shader = darkSteelShader
        c.drawRoundRect(rig, 2.5f, 2.5f, f)
        f.shader = null
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.0f
        c.drawRoundRect(rig, 2.5f, 2.5f, s)

        // Crossed diagonal leather bandolier
        s.color = Colors.LEATHER_BASE
        s.strokeWidth = 3.0f
        c.drawLine(-4.2f, -8.5f, 6.2f, 7.5f, s)
        f.color = Colors.BRASS
        for (i in 0..2) {
            val t = i * 0.34f + 0.16f
            val bx = -4.2f + 10.4f * t
            val by = -8.5f + 16.0f * t
            c.drawCircle(bx, by, 1.05f, f)
        }

        // Wrapped terracotta neck cowl
        val cowl = RectF(-5.2f, -7.6f, 6.6f, 7.6f)
        f.shader = LinearGradient(
            -4f, -7f, 6f, 7f,
            intArrayOf(Colors.FLANK_HI, Colors.FLANK_BASE, Colors.FLANK_DEEP),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawOval(cowl, f)
        f.shader = null
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.0f
        c.drawOval(cowl, s)

        s.color = Colors.OUTLINE
        s.strokeWidth = 1.45f
        c.drawPath(swept, s)
        // AO under head
        f.shader = RadialGradient(
            0.5f, 0f, 9.2f,
            intArrayOf(0x8808090C.toInt(), 0x3008090C, 0x00000000),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(0.5f, 0f, 9.2f, f)
    }

    private fun bakeFlankerScarf(): SpriteLayer = bakeLayer(-24f, -13f, 24f, 26f) { c ->
        val f = newFill()
        val s = newStroke()
        val weave = createRipstopShader(Colors.FLANK_HI, 0xFFFCA868.toInt(), Colors.FLANK_BASE)
        val p = Path().apply {
            moveTo(-2.5f, -5.8f)
            cubicTo(-9.5f, -7.5f, -15.8f, -10.5f, -21.2f, -9.2f)
            lineTo(-16.5f, -2.5f)
            lineTo(-19.5f, 0.8f)
            lineTo(-15.5f, 3.6f)
            lineTo(-20.2f, 7.6f)
            cubicTo(-13.5f, 7.8f, -7.5f, 6.2f, -2.5f, 5.6f)
            close()
        }
        f.shader = weave
        c.drawPath(p, f)
        f.shader = null
        // Fold creases and trim hem
        s.color = Colors.FLANK_DEEP
        s.strokeWidth = 0.9f
        c.drawLine(-4.5f, -2.2f, -15.2f, -3.6f, s)
        c.drawLine(-4.5f, 2.2f, -15.2f, 3.2f, s)
        s.color = 0x80FDE047.toInt()
        s.strokeWidth = 0.8f
        c.drawLine(-19.0f, -8.4f, -14.8f, -2.5f, s)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.15f
        c.drawPath(p, s)
    }

    private fun bakeFlankerHead(): SpriteLayer = bakeLayer(-14f, -13f, 28f, 26f) { c ->
        val f = newFill()
        val s = newStroke()
        // Sleek swept aero-hood silhouette
        val hoodTail = Path().apply {
            moveTo(-2f, -7.4f)
            lineTo(-11.2f, -3.6f)
            lineTo(-11.8f, 0f)
            lineTo(-11.2f, 3.6f)
            lineTo(-2f, 7.4f)
            close()
        }
        f.color = Colors.FLANK_DEEP
        c.drawPath(hoodTail, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.0f
        c.drawPath(hoodTail, s)
        drawHelmetDome(
            c,
            shellDark = 0xFF28160E.toInt(),
            shellBase = 0xFF4F2E1C.toInt(),
            shellHi = 0xFF7D4D32.toInt(),
            visorColor = Colors.VISOR_AMBER,
            radiusX = 8.6f, radiusY = 7.9f,
            visorSweep = 112f,
            stripeColor = Colors.FLANK_HI
        )
    }

    // 3. HEAVY — Broad armored gunmetal juggernaut with bolted pauldrons, gorget & brass ammo belt
    private fun bakeHeavyTorso(steelShader: BitmapShader, darkSteelShader: BitmapShader): SpriteLayer =
        bakeLayer(-20f, -28f, 40f, 56f) { c ->
            val weave = createRipstopShader(Colors.HEAVY_BASE, Colors.HEAVY_HI, Colors.HEAVY_DEEP)
            drawShoulderTorsoBase(
                c, weave,
                shoulderW = 20.0f, depth = 12.2f,
                vestShader = darkSteelShader,
                vestColor = Colors.DARK_STEEL, vestHi = Colors.HI_STEEL,
                strapColor = Colors.HEAVY_DEEP, strapHi = Colors.MID_STEEL,
                accentStripe = Colors.RIFLE_HI,
                collarDark = 0xFF14181B.toInt(), collarBase = 0xFF2C3438.toInt(), collarHi = 0xFF536066.toInt(),
                heavyPauldrons = true,
                pauldronColor = Colors.HEAVY_BASE,
                pauldronHi = Colors.RIM_STEEL
            )
            val f = newFill()
            val s = newStroke()
            // Reinforced front ceramic trauma plate with steel vents
            val plate = RectF(4.8f, -8.5f, 12.2f, 8.5f)
            f.shader = steelShader
            c.drawRoundRect(plate, 2.2f, 2.2f, f)
            f.shader = null
            f.color = Colors.RIFLE_HI
            c.drawRect(8.5f, -7.2f, 10.6f, -3.0f, f)
            c.drawRect(8.5f, 3.0f, 10.6f, 7.2f, f)
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.0f
            c.drawRoundRect(plate, 2.2f, 2.2f, s)
            // Corner bolts
            f.color = Colors.RIM_STEEL
            for (by in floatArrayOf(-6.8f, 6.8f)) {
                c.drawCircle(6.2f, by, 0.8f, f)
                c.drawCircle(11.0f, by, 0.8f, f)
            }
        }

    private fun bakeHeavyAmmoPack(steelShader: BitmapShader): SpriteLayer = bakeLayer(-22f, -15f, 20f, 30f) { c ->
        val f = newFill()
        val s = newStroke()
        val r = RectF(-19.0f, -12.0f, -6.4f, 12.0f)
        f.shader = steelShader
        c.drawRoundRect(r, 3.0f, 3.0f, f)
        f.shader = null
        // Darker recessed center feed chute
        f.color = Colors.HEAVY_DEEP
        c.drawRoundRect(RectF(-17.4f, -9.8f, -8.2f, 9.8f), 2.0f, 2.0f, f)
        // Exposed linked brass heavy autocannon rounds
        for (y in -8..8 step 3) {
            f.color = Colors.BRASS_DARK
            c.drawRect(-16.2f, y - 0.9f, -9.4f, y + 0.9f, f)
            f.color = Colors.BRASS_HI
            c.drawRect(-15.6f, y - 0.55f, -10.2f, y + 0.1f, f)
        }
        // Steel cross-brace
        f.color = Colors.MID_STEEL
        c.drawRect(-13.8f, -11.5f, -11.6f, 11.5f, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.35f
        c.drawRoundRect(r, 3.0f, 3.0f, s)
    }

    private fun bakeHeavyHead(steelShader: BitmapShader): SpriteLayer = bakeLayer(-15f, -15f, 30f, 30f) { c ->
        val f = newFill()
        val s = newStroke()
        // Side ballistic ear-armor cheeks
        for (sign in floatArrayOf(-1f, 1f)) {
            val top = if (sign < 0f) -12.2f else 8.2f
            val er = RectF(-4.2f, top, 5.2f, top + 4.0f)
            f.color = Colors.HEAVY_DEEP
            c.drawRoundRect(er, 1.5f, 1.5f, f)
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.0f
            c.drawRoundRect(er, 1.5f, 1.5f, s)
        }
        drawHelmetDome(
            c,
            shellDark = 0xFF15191C.toInt(),
            shellBase = 0xFF333B40.toInt(),
            shellHi = 0xFF6B777F.toInt(),
            visorColor = Colors.VISOR_RED,
            radiusX = 10.8f, radiusY = 10.2f,
            visorSweep = 78f,
            hasBrim = true,
            stripeColor = Colors.RIFLE_HI,
            shellShader = steelShader,
            rearMarkerColor = Colors.VISOR_RED
        )
        // Heavy brow blast shield bar riveted across front crown
        f.color = Colors.DARK_STEEL
        c.drawRoundRect(RectF(5.0f, -6.2f, 8.2f, 6.2f), 1.4f, 1.4f, f)
        f.color = Colors.RIM_STEEL
        c.drawCircle(6.6f, -4.6f, 0.7f, f)
        c.drawCircle(6.6f, 4.6f, 0.7f, f)
    }

    // 4. MORTAR — Quilted desert artillery specialist with copper-clamped tube, bipod & twin brass shells
    private fun bakeMortarTorso(): SpriteLayer = bakeLayer(-18f, -25f, 36f, 50f) { c ->
        val weave = createRipstopShader(Colors.MORTAR_BASE, Colors.MORTAR_HI, Colors.MORTAR_DEEP)
        val canvasTex = createCanvasShader(0xFF4F4634.toInt(), 0xFF6E6148.toInt(), 0xFF332C20.toInt())
        drawShoulderTorsoBase(
            c, weave,
            shoulderW = 17.8f, depth = 10.8f,
            vestShader = canvasTex,
            vestColor = 0xFF4A4332.toInt(), vestHi = 0xFF7D6F55.toInt(),
            strapColor = 0xFF2B222D.toInt(), strapHi = 0xFF534557.toInt(),
            accentStripe = Colors.VISOR_AMBER,
            collarDark = 0xFF2D251C.toInt(), collarBase = 0xFF5A4B37.toInt(), collarHi = 0xFF8C7759.toInt()
        )
        val f = newFill()
        val s = newStroke()
        // Stitched quilted artillery shoulder pads
        for (sy in floatArrayOf(-18.2f, 10.6f)) {
            val pad = RectF(-7.8f, sy, 7.6f, sy + 7.6f)
            f.color = 0xFF6D5B42.toInt()
            c.drawRoundRect(pad, 2.8f, 2.8f, f)
            f.shader = LinearGradient(
                -7f, sy, 7f, sy + 7.6f,
                intArrayOf(0x38FFE7B8, 0x00000000, 0x441B140C),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRoundRect(pad, 2.8f, 2.8f, f)
            f.shader = null
            s.color = 0xFF382E20.toInt()
            s.strokeWidth = 0.9f
            c.drawLine(-2.8f, sy + 0.8f, -2.8f, sy + 6.8f, s)
            c.drawLine(2.2f, sy + 0.8f, 2.2f, sy + 6.8f, s)
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.2f
            c.drawRoundRect(pad, 2.8f, 2.8f, s)
        }
        // Brass HE mortar shell primer loops across chest edge
        f.color = Colors.BRASS
        for (py in floatArrayOf(-6.4f, -3.1f, 0.2f, 3.5f)) {
            c.drawRoundRect(RectF(5.5f, py, 9.2f, py + 2.1f), 0.7f, 0.7f, f)
        }
    }

    private fun bakeMortarTubePack(steelShader: BitmapShader): SpriteLayer = bakeLayer(-28f, -18f, 26f, 36f) { c ->
        val f = newFill()
        val s = newStroke()

        // Folded olive bipod legs splayed at rear corners
        s.color = Colors.OUTLINE
        s.strokeWidth = 4.6f
        c.drawLine(-9.5f, -5.5f, -24.0f, -13.8f, s)
        c.drawLine(-9.5f, 2.5f, -23.0f, -2.6f, s)
        s.color = 0xFF626B54.toInt()
        s.strokeWidth = 2.4f
        c.drawLine(-9.5f, -5.5f, -24.0f, -13.8f, s)
        c.drawLine(-9.5f, 2.5f, -23.0f, -2.6f, s)

        // Canvas side satchel holding twin brass-tipped HE shells (+Y)
        val satchel = RectF(-18.4f, 4.2f, -6.2f, 15.6f)
        f.color = 0xFF6E5A3F.toInt()
        c.drawRoundRect(satchel, 2.5f, 2.5f, f)
        for (sy in floatArrayOf(7.2f, 12.0f)) {
            f.color = 0xFF3E4838.toInt()
            c.drawCircle(-12.3f, sy, 2.4f, f)
            f.color = Colors.BRASS_HI
            c.drawCircle(-12.3f, sy, 1.35f, f)
        }
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.2f
        c.drawRoundRect(satchel, 2.5f, 2.5f, s)

        // Oversized steel artillery launch tube with copper clamps & deep recessed bore
        val tube = RectF(-22.4f, -12.8f, -5.6f, 6.4f)
        f.shader = steelShader
        c.drawRoundRect(tube, 4.4f, 4.4f, f)
        f.shader = null
        f.shader = LinearGradient(
            tube.left, tube.top, tube.left, tube.bottom,
            intArrayOf(0x45B4BCA9, 0x00000000, 0x62151914),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(tube, 4.4f, 4.4f, f)
        f.shader = null
        // Copper clamp bands with bolt glint
        f.color = 0xFFC58547.toInt()
        c.drawRect(-21.2f, -9.4f, -6.6f, -7.2f, f)
        c.drawRect(-21.2f, 0.6f, -6.6f, 2.8f, f)
        f.color = Colors.BRASS_HI
        c.drawCircle(-18.8f, -8.3f, 0.7f, f)
        c.drawCircle(-18.8f, 1.7f, 0.7f, f)
        // Recessed bore + specular steel rim
        f.color = 0xFF0E1110.toInt()
        c.drawCircle(-14.2f, -3.2f, 5.7f, f)
        s.color = 0xFFAAB49E.toInt()
        s.strokeWidth = 1.55f
        c.drawCircle(-14.2f, -3.2f, 5.7f, s)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.4f
        c.drawRoundRect(tube, 4.4f, 4.4f, s)
    }

    private fun bakeMortarHead(): SpriteLayer = bakeLayer(-16f, -16f, 32f, 32f) { c ->
        val f = newFill()
        val s = newStroke()
        // Stitched wide desert artillery boonie brim
        val brim = RectF(-12.6f, -12.0f, 12.6f, 12.0f)
        f.shader = RadialGradient(
            1f, -2f, 14f,
            intArrayOf(0xFF7B694E.toInt(), 0xFF564937.toInt(), 0xFF332B20.toInt()),
            floatArrayOf(0f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawOval(brim, f)
        f.shader = null
        s.color = 0x45FFF1D0
        s.strokeWidth = 0.75f
        c.drawOval(RectF(-11.2f, -10.6f, 11.2f, 10.6f), s)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.25f
        c.drawOval(brim, s)

        drawHelmetDome(
            c,
            shellDark = Colors.MORTAR_DEEP,
            shellBase = 0xFF473D52.toInt(),
            shellHi = 0xFF7D6C8F.toInt(),
            visorColor = Colors.VISOR_AMBER,
            radiusX = 9.2f, radiusY = 8.8f,
            visorSweep = 76f
        )

        // Twin brass-rimmed rangefinder binocular lenses facing +X
        for (gy in floatArrayOf(-3.3f, 3.3f)) {
            f.color = 0xFF2B241E.toInt()
            c.drawCircle(7.4f, gy, 2.7f, f)
            f.color = Colors.BRASS
            c.drawCircle(7.4f, gy, 2.1f, f)
            f.color = Colors.VISOR_AMBER
            c.drawCircle(8.0f, gy, 1.35f, f)
            f.color = 0xDDFFFFFF.toInt()
            c.drawCircle(8.5f, gy - 0.5f, 0.55f, f)
        }
        // Radio comms cup & indicator LED
        f.color = Colors.DARK_STEEL
        c.drawRoundRect(RectF(-3.2f, -11.0f, 2.8f, -7.8f), 1.2f, 1.2f, f)
        f.color = Colors.VISOR_AMBER
        c.drawCircle(-1.2f, -9.4f, 0.95f, f)
    }

    // 5. SNIPER — Asymmetric draped slate-teal ghillie cloak mantle + magenta optic monocle
    private fun bakeSniperTorso(): SpriteLayer = bakeLayer(-17f, -23f, 34f, 46f) { c ->
        val f = newFill()
        val s = newStroke()
        val weave = createRipstopShader(Colors.SNIPER_BASE, Colors.SNIPER_HI, Colors.SNIPER_DEEP)
        drawShoulderTorsoBase(
            c, weave,
            shoulderW = 16.2f, depth = 9.8f,
            vestShader = null,
            vestColor = Colors.SNIPER_DEEP, vestHi = Colors.SNIPER_HI,
            strapColor = 0xFF394C52.toInt(), strapHi = 0xFF5E7A82.toInt(),
            accentStripe = Colors.VISOR_MAGENTA,
            collarDark = 0xFF102026.toInt(), collarBase = 0xFF21404B.toInt(), collarHi = 0xFF3D7080.toInt()
        )
        // Draped asymmetric ghillie scrim strips across shoulders for stealth silhouette
        val scrim = Path().apply {
            moveTo(-7.5f, -16.8f)
            lineTo(3.8f, -14.8f)
            lineTo(-1.0f, -10.0f)
            lineTo(-8.5f, -11.4f)
            close()
        }
        f.color = 0xFF1B3A44.toInt()
        c.drawPath(scrim, f)
        s.color = Colors.SNIPER_HI
        s.strokeWidth = 1.0f
        c.drawLine(-5.5f, -15.2f, 1.8f, -14.0f, s)
        s.color = Colors.OUTLINE
        s.strokeWidth = 0.95f
        c.drawPath(scrim, s)
    }

    private fun bakeSniperCapeTail(): SpriteLayer = bakeLayer(-26f, -17f, 25f, 34f) { c ->
        val f = newFill()
        val s = newStroke()
        val weave = createRipstopShader(Colors.SNIPER_BASE, Colors.SNIPER_HI, Colors.SNIPER_DEEP)
        val cape = Path().apply {
            moveTo(-1.5f, -13.2f)
            lineTo(-20.2f, -12.0f)
            lineTo(-16.0f, -6.0f)
            lineTo(-24.2f, -1.6f)
            lineTo(-17.4f, 4.6f)
            lineTo(-22.0f, 11.2f)
            lineTo(-1.5f, 13.0f)
            close()
        }
        f.shader = weave
        c.drawPath(cape, f)
        f.shader = null
        f.shader = LinearGradient(
            -3f, -12f, -22f, 12f,
            intArrayOf(0x289AD2E6, 0x00000000, 0x5C071115),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(cape, f)
        f.shader = null
        // Ghillie foliage / camo strips stitched across tail
        f.color = Colors.SNIPER_HI
        c.drawRect(-15.5f, -7.8f, -5.8f, -4.6f, f)
        c.drawRect(-16.8f, 3.8f, -6.8f, 6.8f, f)
        f.color = 0xFF1A2D33.toInt()
        c.drawRect(-20.0f, -3.2f, -11.5f, -0.4f, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.25f
        c.drawPath(cape, s)
    }

    private fun bakeSniperHead(): SpriteLayer = bakeLayer(-15f, -14f, 30f, 28f) { c ->
        val f = newFill()
        val s = newStroke()
        // Pointed draped recon hood backing
        val hood = Path().apply {
            moveTo(-1f, -9.2f)
            lineTo(-12.5f, -5.2f)
            lineTo(-13.8f, 0f)
            lineTo(-12.5f, 5.2f)
            lineTo(-1f, 9.2f)
            close()
        }
        f.color = Colors.SNIPER_DEEP
        c.drawPath(hood, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.05f
        c.drawPath(hood, s)
        drawHelmetDome(
            c,
            shellDark = Colors.SNIPER_DEEP,
            shellBase = Colors.SNIPER_BASE,
            shellHi = Colors.SNIPER_HI,
            visorColor = Colors.VISOR_MAGENTA,
            radiusX = 9.5f, radiusY = 8.5f,
            visorSweep = 56f,
            hasBrim = true
        )
        // Asymmetric precision laser rangefinder eye (+Y right side)
        f.color = Colors.DARK_STEEL
        c.drawCircle(7.8f, 3.4f, 2.2f, f)
        f.color = Colors.VISOR_MAGENTA
        c.drawCircle(8.4f, 3.4f, 1.2f, f)
        f.color = 0xEEFFFFFF.toInt()
        c.drawCircle(8.8f, 3.0f, 0.45f, f)
    }

    // 6. PYRO — Charred russet quilted hazmat suit + respirator cowl + twin pressurized orange tanks
    private fun bakePyroTorso(): SpriteLayer = bakeLayer(-18f, -24f, 36f, 48f) { c ->
        val f = newFill()
        val s = newStroke()
        val weave = createRipstopShader(Colors.PYRO_BASE, Colors.PYRO_HI, Colors.PYRO_DEEP)
        drawShoulderTorsoBase(
            c, weave,
            shoulderW = 17.8f, depth = 10.6f,
            vestShader = null,
            vestColor = Colors.PYRO_DEEP, vestHi = Colors.PYRO_HI,
            strapColor = 0xFF332620.toInt(), strapHi = 0xFF61493E.toInt(),
            accentStripe = Colors.TANK_ORANGE_HI,
            collarDark = 0xFF1F120D.toInt(), collarBase = 0xFF42281F.toInt(), collarHi = 0xFF6E4335.toInt(),
            heavyPauldrons = true,
            pauldronColor = 0xFF4C2214.toInt(),
            pauldronHi = Colors.TANK_ORANGE_HI
        )
        // Brass chest pressure gauge & valve pipe
        f.color = Colors.DARK_STEEL
        c.drawCircle(7.4f, 0f, 3.0f, f)
        f.color = Colors.TANK_ORANGE_HI
        c.drawCircle(7.4f, 0f, 1.8f, f)
        s.color = Colors.OUTLINE
        s.strokeWidth = 0.85f
        c.drawCircle(7.4f, 0f, 3.0f, s)
    }

    private fun bakePyroFuelTanks(): SpriteLayer = bakeLayer(-23f, -16f, 20f, 32f) { c ->
        val f = newFill()
        val s = newStroke()
        // Steel manifold bridge tying twin cylinders together
        f.color = Colors.DARK_STEEL
        c.drawRect(-15.5f, -5.0f, -10.5f, 5.0f, f)
        for (ty in floatArrayOf(-11.8f, 2.4f)) {
            val tank = RectF(-19.8f, ty, -6.2f, ty + 9.4f)
            f.shader = LinearGradient(
                tank.left, tank.top, tank.left, tank.bottom,
                intArrayOf(0xFFFDBA74.toInt(), Colors.TANK_ORANGE, 0xFF8C2E0E.toInt()),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRoundRect(tank, 4.4f, 4.4f, f)
            f.shader = null
            // Reflective safety white/cream pressure stripe
            f.color = 0xFFFFEDD5.toInt()
            c.drawRect(-14.6f, ty + 0.9f, -11.4f, ty + 8.5f, f)
            // Steel retaining bands & top valve cap
            f.color = Colors.DARK_STEEL
            c.drawRect(-17.8f, ty + 0.4f, -16.8f, ty + 9.0f, f)
            c.drawCircle(-7.6f, ty + 4.7f, 1.7f, f)
            f.color = Colors.BRASS_HI
            c.drawCircle(-7.6f, ty + 4.7f, 0.85f, f)
            // Glossy lengthwise highlight streak
            s.color = 0x62FFFFFF
            s.strokeWidth = 1.0f
            c.drawLine(-17.0f, ty + 2.2f, -8.5f, ty + 2.2f, s)
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.3f
            c.drawRoundRect(tank, 4.4f, 4.4f, s)
        }
    }

    private fun bakePyroHead(darkSteelShader: BitmapShader): SpriteLayer = bakeLayer(-14f, -14f, 28f, 28f) { c ->
        drawHelmetDome(
            c,
            shellDark = 0xFF24140F.toInt(),
            shellBase = 0xFF4C2B21.toInt(),
            shellHi = 0xFF805040.toInt(),
            visorColor = Colors.VISOR_AMBER,
            radiusX = 9.7f, radiusY = 9.2f,
            visorSweep = 108f,
            shellShader = darkSteelShader,
            rearMarkerColor = Colors.TANK_ORANGE_HI
        )
        val f = newFill()
        // Side respirator filter canisters
        for (sy in floatArrayOf(-7.6f, 7.6f)) {
            f.color = Colors.DARK_STEEL
            c.drawCircle(5.4f, sy, 2.2f, f)
            f.color = Colors.TANK_ORANGE
            c.drawCircle(5.8f, sy, 1.1f, f)
        }
    }

    // 7. BOMBER — Hazard yellow-black chevron sapper with crossed bandolier & blasting satchel
    private fun bakeBomberTorso(): SpriteLayer = bakeLayer(-17f, -23f, 34f, 46f) { c ->
        val f = newFill()
        val s = newStroke()
        val weave = createRipstopShader(Colors.BOMB_YELLOW, Colors.BOMB_YELLOW_HI, Colors.BOMB_DEEP)
        drawShoulderTorsoBase(
            c, weave,
            shoulderW = 16.0f, depth = 9.5f,
            vestShader = null,
            vestColor = 0xFF1A1A1E.toInt(), vestHi = 0xFF3A3A44.toInt(),
            strapColor = Colors.BOMB_DEEP, strapHi = Colors.BOMB_YELLOW,
            accentStripe = Colors.BOMB_YELLOW_HI,
            collarDark = 0xFF17171B.toInt(), collarBase = 0xFF2E2E35.toInt(), collarHi = 0xFF52525E.toInt()
        )
        // High-contrast hazard diagonal chevrons across chest straps
        s.color = Colors.BOMB_YELLOW_HI
        s.strokeWidth = 1.6f
        for (sx in floatArrayOf(-4.2f, -0.8f, 2.6f)) {
            c.drawLine(sx, -8.5f, sx + 1.8f, -5.0f, s)
            c.drawLine(sx, 8.5f, sx + 1.8f, 5.0f, s)
        }
        // Small red armed wire LED peeking on left chest
        f.color = 0xFFEF4444.toInt()
        c.drawCircle(6.2f, -3.5f, 1.15f, f)
    }

    private fun bakeBomberSatchelPack(): SpriteLayer = bakeLayer(-19f, -12f, 18f, 24f) { c ->
        val f = newFill()
        val s = newStroke()
        val pack = RectF(-15.8f, -8.6f, -5.4f, 8.6f)
        f.color = 0xFF222228.toInt()
        c.drawRoundRect(pack, 2.6f, 2.6f, f)
        // Hazard yellow warning bands
        f.color = Colors.BOMB_YELLOW
        c.drawRect(-14.2f, -6.5f, -7.0f, -3.5f, f)
        c.drawRect(-14.2f, 3.5f, -7.0f, 6.5f, f)
        // Coiled blasting wire across center
        s.color = 0xFFEF4444.toInt()
        s.strokeWidth = 1.1f
        c.drawLine(-13.8f, -1.5f, -7.6f, 1.5f, s)
        s.color = Colors.BOMB_YELLOW_HI
        s.strokeWidth = 0.8f
        c.drawLine(-13.8f, 1.5f, -7.6f, -1.5f, s)
        s.color = Colors.OUTLINE
        s.strokeWidth = 1.2f
        c.drawRoundRect(pack, 2.6f, 2.6f, s)
    }

    private fun bakeBomberHead(): SpriteLayer = bakeLayer(-14f, -14f, 28f, 28f) { c ->
        drawHelmetDome(
            c,
            shellDark = 0xFF151519.toInt(),
            shellBase = 0xFF2E2E35.toInt(),
            shellHi = 0xFF565661.toInt(),
            visorColor = Colors.VISOR_RED,
            radiusX = 8.8f, radiusY = 8.3f,
            visorSweep = 74f,
            stripeColor = Colors.BOMB_YELLOW,
            rearMarkerColor = Colors.VISOR_RED
        )
    }

    // 8. SHIELD CAPTAIN — Command navy heavy officer cuirass, gold-trimmed pauldrons & plasma visor
    private fun bakeShieldCaptainTorso(steelShader: BitmapShader): SpriteLayer =
        bakeLayer(-19f, -27f, 38f, 54f) { c ->
            val weave = createRipstopShader(Colors.CAP_BASE, Colors.CAP_HI, Colors.CAP_DEEP)
            drawShoulderTorsoBase(
                c, weave,
                shoulderW = 19.2f, depth = 11.4f,
                vestShader = steelShader,
                vestColor = Colors.CAP_DEEP, vestHi = Colors.CAP_HI,
                strapColor = 0xFF2C3B54.toInt(), strapHi = Colors.BRASS,
                accentStripe = Colors.BRASS_HI,
                collarDark = 0xFF0A142D.toInt(), collarBase = 0xFF1A356B.toInt(), collarHi = 0xFF4772BA.toInt(),
                heavyPauldrons = true,
                pauldronColor = Colors.CAP_DEEP,
                pauldronHi = Colors.CAP_HI,
                rimColor = 0x5889C4FF
            )
            val f = newFill()
            val s = newStroke()
            // Officer gold braided chest chevrons & plasma shield emitter core
            s.color = Colors.BRASS_HI
            s.strokeWidth = 1.4f
            c.drawLine(5.8f, -5.2f, 9.2f, 0f, s)
            c.drawLine(5.8f, 5.2f, 9.2f, 0f, s)
            f.color = Colors.VISOR_CYAN
            c.drawCircle(6.8f, -5.8f, 1.3f, f)
            c.drawCircle(6.8f, 5.8f, 1.3f, f)
        }

    private fun bakeShieldCaptainHead(darkSteelShader: BitmapShader): SpriteLayer =
        bakeLayer(-15f, -15f, 30f, 30f) { c ->
            drawHelmetDome(
                c,
                shellDark = Colors.CAP_DEEP,
                shellBase = 0xFF1E2B42.toInt(),
                shellHi = 0xFF4B648F.toInt(),
                visorColor = Colors.VISOR_CYAN,
                radiusX = 10.2f, radiusY = 9.5f,
                visorSweep = 94f,
                hasBrim = true,
                stripeColor = Colors.BRASS_HI,
                shellShader = darkSteelShader,
                hasEarCups = true,
                rearMarkerColor = Colors.VISOR_CYAN
            )
        }

    // 9. ROCKETEER — Oxide iron-red flak trooper with reinforced right blast pauldron & spare warheads
    private fun bakeRocketeerTorso(darkSteelShader: BitmapShader): SpriteLayer =
        bakeLayer(-18f, -24f, 36f, 48f) { c ->
            val weave = createRipstopShader(Colors.ROCKET_BASE, Colors.ROCKET_HI, Colors.ROCKET_DEEP)
            drawShoulderTorsoBase(
                c, weave,
                shoulderW = 17.8f, depth = 10.6f,
                vestShader = darkSteelShader,
                vestColor = Colors.ROCKET_DEEP, vestHi = Colors.ROCKET_HI,
                strapColor = Colors.LEATHER_BASE, strapHi = Colors.LEATHER_HI,
                accentStripe = Colors.VISOR_AMBER,
                collarDark = 0xFF280D0E.toInt(), collarBase = 0xFF521E1F.toInt(), collarHi = 0xFF823434.toInt(),
                heavyPauldrons = true,
                pauldronColor = 0xFF4B2121.toInt(),
                pauldronHi = Colors.ROCKET_HI
            )
            // Extra heat-shield blast plate on right shoulder (+Y) behind rocket tube
            val f = newFill()
            val s = newStroke()
            val shield = RectF(-7.6f, 10.8f, 6.2f, 18.2f)
            f.color = 0xFF2E3236.toInt()
            c.drawRoundRect(shield, 2.2f, 2.2f, f)
            f.color = Colors.VISOR_AMBER
            c.drawRect(-6.0f, 13.8f, 4.4f, 15.6f, f)
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.15f
            c.drawRoundRect(shield, 2.2f, 2.2f, s)
        }

    private fun bakeRocketeerWarheadPack(steelShader: BitmapShader): SpriteLayer =
        bakeLayer(-22f, -15f, 20f, 30f) { c ->
            val f = newFill()
            val s = newStroke()
            val r = RectF(-18.6f, -11.4f, -6.2f, 11.4f)
            f.shader = steelShader
            c.drawRoundRect(r, 2.8f, 2.8f, f)
            f.shader = null
            for (wy in floatArrayOf(-5.6f, 5.6f)) {
                // Spare olive HE warhead body
                val body = RectF(-16.8f, wy - 3.2f, -7.8f, wy + 3.2f)
                f.color = 0xFF526242.toInt()
                c.drawRoundRect(body, 1.6f, 1.6f, f)
                // Caution band + steel nose cone glint
                f.color = Colors.VISOR_AMBER
                c.drawRect(-12.8f, wy - 2.9f, -10.2f, wy + 2.9f, f)
                f.color = 0xFFEF4444.toInt()
                c.drawCircle(-8.2f, wy, 1.7f, f)
                s.color = Colors.OUTLINE
                s.strokeWidth = 0.85f
                c.drawRoundRect(body, 1.6f, 1.6f, s)
            }
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.25f
            c.drawRoundRect(r, 2.8f, 2.8f, s)
        }

    private fun bakeRocketeerHead(darkSteelShader: BitmapShader): SpriteLayer =
        bakeLayer(-14f, -14f, 28f, 28f) { c ->
            drawHelmetDome(
                c,
                shellDark = 0xFF241817.toInt(),
                shellBase = 0xFF422F2C.toInt(),
                shellHi = 0xFF70534E.toInt(),
                visorColor = Colors.VISOR_AMBER,
                radiusX = 9.5f, radiusY = 9.0f,
                hasBrim = true,
                stripeColor = Colors.ROCKET_HI,
                shellShader = darkSteelShader,
                hasEarCups = true,
                rearMarkerColor = Colors.VISOR_AMBER
            )
            // Flip-down amber rangefinder monocle on right side (+Y)
            val f = newFill()
            f.color = Colors.DARK_STEEL
            c.drawRoundRect(RectF(6.8f, 1.6f, 10.6f, 5.2f), 1.0f, 1.0f, f)
            f.color = Colors.VISOR_AMBER
            c.drawRect(8.4f, 2.3f, 10.0f, 4.5f, f)
        }

    // 10. DRONE — Beveled brushed-metal quad-rotor fuselage with armored intake vents & ducted guards
    private fun bakeDroneChassis(steelShader: BitmapShader, darkSteelShader: BitmapShader): SpriteLayer =
        bakeLayer(-26f, -26f, 52f, 52f) { c ->
            val f = newFill()
            val s = newStroke()

            // Protective carbon-steel quad-rotor arm struts
            s.color = Colors.OUTLINE
            s.strokeWidth = 7.8f
            c.drawLine(-14f, -14f, 14f, 14f, s)
            c.drawLine(-14f, 14f, 14f, -14f, s)
            s.color = 0xFF3E4B5A.toInt()
            s.strokeWidth = 4.6f
            c.drawLine(-14f, -14f, 14f, 14f, s)
            s.color = 0xFF74879C.toInt()
            s.strokeWidth = 1.4f
            c.drawLine(-13f, -13f, 13f, 13f, s)
            s.color = 0xFF3E4B5A.toInt()
            s.strokeWidth = 4.6f
            c.drawLine(-14f, 14f, 14f, -14f, s)

            // Integrated outer rotor duct rings with riveted mounting brackets
            for (rx in floatArrayOf(-14f, 14f)) {
                for (ry in floatArrayOf(-14f, 14f)) {
                    s.color = Colors.OUTLINE
                    s.strokeWidth = 3.2f
                    c.drawCircle(rx, ry, 9.6f, s)
                    s.color = 0xFF4A5869.toInt()
                    s.strokeWidth = 1.6f
                    c.drawCircle(rx, ry, 9.6f, s)
                }
            }

            // Octagonal brushed-armor central fuselage
            val hull = Path().apply {
                moveTo(12.2f, -5.0f)
                lineTo(5.6f, -11.6f)
                lineTo(-5.6f, -11.6f)
                lineTo(-12.2f, -5.0f)
                lineTo(-12.2f, 5.0f)
                lineTo(-5.6f, 11.6f)
                lineTo(5.6f, 11.6f)
                lineTo(12.2f, 5.0f)
                close()
            }
            f.shader = steelShader
            c.drawPath(hull, f)
            f.shader = null
            f.shader = RadialGradient(
                2.5f, -3.5f, 16f,
                intArrayOf(0x4AD4E2F0, 0x00000000, 0x7211161C),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(hull, f)
            f.shader = null

            // Inner recessed armored core plate + cooling exhaust louvers
            val core = RectF(-7.2f, -7.2f, 7.2f, 7.2f)
            f.shader = darkSteelShader
            c.drawRoundRect(core, 2.4f, 2.4f, f)
            f.shader = null
            f.color = 0xFF14181E.toInt()
            for (vy in floatArrayOf(-5.2f, -3.0f, 3.0f, 5.2f)) {
                c.drawRect(-10.4f, vy - 0.7f, -6.8f, vy + 0.7f, f)
            }

            // Crimson hostile chevron stripes & micro rivets
            f.color = Colors.VISOR_RED
            c.drawRect(-9.2f, -1.7f, -5.8f, 1.7f, f)
            c.drawRect(6.2f, -1.7f, 9.6f, 1.7f, f)
            f.color = Colors.RIM_STEEL
            for (pt in floatArrayOf(-4.8f, 4.8f)) {
                c.drawCircle(pt, -8.8f, 0.75f, f)
                c.drawCircle(pt, 8.8f, 0.75f, f)
            }

            // Rear micro whip antenna
            s.color = Colors.OUTLINE
            s.strokeWidth = 1.6f
            c.drawLine(-8.0f, -6.8f, -16.5f, -9.2f, s)
            s.color = Colors.RIM_STEEL
            s.strokeWidth = 0.75f
            c.drawLine(-8.0f, -6.8f, -16.5f, -9.2f, s)

            s.color = Colors.OUTLINE
            s.strokeWidth = 1.45f
            c.drawPath(hull, s)
            s.color = 0x52D8E6F4
            s.strokeWidth = 0.85f
            c.drawLine(-5.2f, -11.0f, 5.2f, -11.0f, s)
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
