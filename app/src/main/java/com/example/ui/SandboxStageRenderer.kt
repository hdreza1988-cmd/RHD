package com.example.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.game.BattlefieldTextures
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.SandboxDecorItem
import com.example.game.SandboxDecorKind
import com.example.game.SandboxMicroLandmark
import com.example.game.SandboxPoiRuntime
import com.example.game.SandboxWorldData
import com.example.game.SandboxZoneId
import com.example.game.StageSpec
import com.example.game.StageVisualDefaults
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure 2D top-down region-culled renderer for the expanded Sandbox Lab exploration world
 * (default 8400x5400 across 7x6 = 42 spatial chunks).
 *
 * Performance guarantees:
 * - Zero full-world bitmap allocations (pure vector Canvas + cached Paint/Path/RectF objects).
 * - Owner-chunk spatial partitioning with viewport + margin culling so only visible regions draw.
 * - Zero per-frame heap allocations inside drawing loops.
 * - Scales decorative density, sway animations, ripples, and glow rings with [GraphicsPreset]
 *   and [GameEngine.adaptiveProfile].
 */
object SandboxStageRenderer : StageEnvironmentRenderer {
    override val stageIdKey: String = "SANDBOX_EMPTY_LAB"

    private const val MINOR_GRID = 150f
    private const val MAJOR_GRID = 600f
    private const val BORDER_THICKNESS = 18f
    private const val CHUNK_CULL_MARGIN = 280f

    // Lightweight read-only telemetry for automated verification & profiling
    @Volatile var lastVisibleChunkCount: Int = 0
        private set
    @Volatile var lastTotalChunkCount: Int = 0
        private set
    @Volatile var lastDrawnDecorCount: Int = 0
        private set
    @Volatile var lastTotalDecorCount: Int = 0
        private set

    private val bgOutsidePaint = Paint().apply {
        color = 0xFF12161B.toInt()
        style = Paint.Style.FILL
    }
    private val groundBasePaint = Paint().apply {
        color = 0xFF303740.toInt()
        style = Paint.Style.FILL
    }
    private val altPanelPaint = Paint().apply {
        color = 0xFF343C46.toInt()
        style = Paint.Style.FILL
    }
    private val minorGridPaint = Paint().apply {
        color = Color.argb(20, 210, 224, 240)
        style = Paint.Style.STROKE
        strokeWidth = 1.0f
    }
    private val majorGridPaint = Paint().apply {
        color = Color.argb(42, 176, 204, 232)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val hiddenTrailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        pathEffect = DashPathEffect(floatArrayOf(24f, 30f), 0f)
    }
    private val poiDashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
        pathEffect = DashPathEffect(floatArrayOf(18f, 14f), 0f)
    }
    private val borderOuterPaint = Paint().apply {
        color = 0xFF1A212A.toInt()
        style = Paint.Style.STROKE
        strokeWidth = BORDER_THICKNESS
    }
    private val borderInnerAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 100, 181, 246)
        style = Paint.Style.STROKE
        strokeWidth = 2.8f
    }
    private val cornerTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(225, 144, 202, 249)
        style = Paint.Style.STROKE
        strokeWidth = 5.0f
        strokeCap = Paint.Cap.SQUARE
    }
    private val subLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 15f
        isFakeBoldText = true
    }

    private val tempRect = RectF()
    private val tempPath = Path()

    override fun matches(stage: StageSpec): Boolean =
        StageVisualDefaults.usesSandboxEmptyEnvironment(stage)

    override fun prepare(context: Context?) {
        // Pure vector region-culled world requires no bitmap caches or disk decoding.
    }

    override fun drawWorldTerrainLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        labelPaint: Paint,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        val w = engine.worldWidth
        val h = engine.worldHeight
        val worldData = engine.sandboxExploration?.worldData
            ?: SandboxWorldData.getOrBuild(w, h, engine.currentStage.mapSeed)
        val trimTier = engine.adaptiveProfile.trimTier
        val effectivePresetOrd = (preset.ordinal - if (trimTier >= 2) 1 else 0).coerceAtLeast(0)
        val allowMotion = preset.ordinal >= GraphicsPreset.HIGH.ordinal && trimTier < 2
        val allowGlow = preset.ordinal >= GraphicsPreset.MEDIUM.ordinal && trimTier < 3
        val t = engine.worldTime

        // 1. Calm void outside world boundaries + base playable surface
        c.drawRect(viewL - 64f, viewT - 64f, viewR + 64f, viewB + 64f, bgOutsidePaint)
        val clipL = viewL.coerceAtLeast(0f)
        val clipT = viewT.coerceAtLeast(0f)
        val clipR = viewR.coerceAtMost(w)
        val clipB = viewB.coerceAtMost(h)
        if (clipR <= clipL || clipB <= clipT) return
        c.drawRect(clipL, clipT, clipR, clipB, groundBasePaint)

        // 2. Subtle alternating 600px architectural panels for immediate speed/distance perception
        val colStart = floor(clipL / MAJOR_GRID).toInt().coerceAtLeast(0)
        val colEnd = ceil(clipR / MAJOR_GRID).toInt()
        val rowStart = floor(clipT / MAJOR_GRID).toInt().coerceAtLeast(0)
        val rowEnd = ceil(clipB / MAJOR_GRID).toInt()
        for (row in rowStart..rowEnd) {
            val top = row * MAJOR_GRID
            if (top >= h) break
            val bottom = min(top + MAJOR_GRID, h)
            for (col in colStart..colEnd) {
                if ((row + col) and 1 != 0) continue
                val left = col * MAJOR_GRID
                if (left >= w) break
                val right = min(left + MAJOR_GRID, w)
                c.drawRect(left, top, right, bottom, altPanelPaint)
            }
        }

        // 3. Soft regional biome washes (frustum culled)
        for (i in worldData.zoneRegions.indices) {
            val zr = worldData.zoneRegions[i]
            if (zr.cx + zr.rx < viewL || zr.cx - zr.rx > viewR || zr.cy + zr.ry < viewT || zr.cy - zr.ry > viewB) {
                continue
            }
            fillPaint.color = zr.outerColorArgb
            tempRect.set(zr.cx - zr.rx, zr.cy - zr.ry, zr.cx + zr.rx, zr.cy + zr.ry)
            c.drawOval(tempRect, fillPaint)

            val irx = zr.rx * 0.62f
            val iry = zr.ry * 0.62f
            fillPaint.color = zr.innerColorArgb
            tempRect.set(zr.cx - irx, zr.cy - iry, zr.cx + irx, zr.cy + iry)
            c.drawOval(tempRect, fillPaint)
        }

        // 4. Clean reference grid scaled by graphics preset
        if (effectivePresetOrd >= GraphicsPreset.MEDIUM.ordinal) {
            var x = max(0f, floor(clipL / MINOR_GRID) * MINOR_GRID)
            while (x <= clipR && x <= w) {
                c.drawLine(x, clipT, x, clipB, minorGridPaint)
                x += MINOR_GRID
            }
            var y = max(0f, floor(clipT / MINOR_GRID) * MINOR_GRID)
            while (y <= clipB && y <= h) {
                c.drawLine(clipL, y, clipR, y, minorGridPaint)
                y += MINOR_GRID
            }
        }
        var mx = max(0f, floor(clipL / MAJOR_GRID) * MAJOR_GRID)
        while (mx <= clipR + MAJOR_GRID && mx <= w) {
            c.drawLine(mx, clipT, mx, clipB, majorGridPaint)
            mx += MAJOR_GRID
        }
        var my = max(0f, floor(clipT / MAJOR_GRID) * MAJOR_GRID)
        while (my <= clipB + MAJOR_GRID && my <= h) {
            c.drawLine(clipL, my, clipR, my, majorGridPaint)
            my += MAJOR_GRID
        }

        // 5. Western Natural Passage shallow stream ribbon (culled by rough X bounds)
        val sp = worldData.streamPoints
        if (sp.size >= 4 && viewL < w * 0.29f && viewR > w * 0.04f) {
            drawStream(c, sp, allowMotion, t)
        }

        // 6. Intentional leading causeways & discreet hidden trails
        for (i in worldData.paths.indices) {
            val seg = worldData.paths[i]
            val pad = seg.width * 0.7f + 24f
            val minX = min(seg.x1, seg.x2) - pad
            val maxX = max(seg.x1, seg.x2) + pad
            val minY = min(seg.y1, seg.y2) - pad
            val maxY = max(seg.y1, seg.y2) + pad
            if (maxX < viewL || minX > viewR || maxY < viewT || minY > viewB) continue

            if (seg.isHiddenTrail) {
                hiddenTrailPaint.color = withAlpha(seg.fillArgb, 130)
                hiddenTrailPaint.strokeWidth = seg.width * 0.62f
                c.drawLine(seg.x1, seg.y1, seg.x2, seg.y2, hiddenTrailPaint)
                if (effectivePresetOrd >= GraphicsPreset.MEDIUM.ordinal) {
                    hiddenTrailPaint.color = withAlpha(seg.edgeArgb, 95)
                    hiddenTrailPaint.strokeWidth = 3.0f
                    c.drawLine(seg.x1, seg.y1, seg.x2, seg.y2, hiddenTrailPaint)
                }
            } else {
                // Soft outer shoulder
                strokePaint.color = withAlpha(seg.edgeArgb, 75)
                strokePaint.strokeWidth = seg.width + 18f
                c.drawLine(seg.x1, seg.y1, seg.x2, seg.y2, strokePaint)
                // Main road bed
                strokePaint.color = seg.fillArgb
                strokePaint.strokeWidth = seg.width
                c.drawLine(seg.x1, seg.y1, seg.x2, seg.y2, strokePaint)
                // Centerline subtle clue
                if (effectivePresetOrd >= GraphicsPreset.MEDIUM.ordinal) {
                    hiddenTrailPaint.color = withAlpha(seg.edgeArgb, 110)
                    hiddenTrailPaint.strokeWidth = 2.6f
                    c.drawLine(seg.x1, seg.y1, seg.x2, seg.y2, hiddenTrailPaint)
                }
            }
        }

        // 7. Directional chevron trail clues pointing beyond the camera view
        for (i in worldData.trailClues.indices) {
            val (tx, ty, deg) = worldData.trailClues[i]
            if (tx + 50f < viewL || tx - 50f > viewR || ty + 50f < viewT || ty - 50f > viewB) continue
            c.save()
            c.translate(tx, ty)
            c.rotate(deg)
            val pulse = if (allowMotion) 0.55f + 0.35f * sin(t * 2.2f + i * 0.9f) else 0.72f
            strokePaint.color = Color.argb((pulse * 125).toInt(), 210, 232, 250)
            strokePaint.strokeWidth = 3.0f
            c.drawLine(-10f, -14f, 8f, 0f, strokePaint)
            c.drawLine(-10f, 14f, 8f, 0f, strokePaint)
            c.restore()
        }

        // 8. Chunk-culled deterministic decorative scenery (zero double-drawing, zero allocation)
        val cw = worldData.chunkWidth
        val ch = worldData.chunkHeight
        val c0 = floor((viewL - CHUNK_CULL_MARGIN) / cw).toInt().coerceIn(0, worldData.chunkCols - 1)
        val c1 = floor((viewR + CHUNK_CULL_MARGIN) / cw).toInt().coerceIn(0, worldData.chunkCols - 1)
        val r0 = floor((viewT - CHUNK_CULL_MARGIN) / ch).toInt().coerceIn(0, worldData.chunkRows - 1)
        val r1 = floor((viewB + CHUNK_CULL_MARGIN) / ch).toInt().coerceIn(0, worldData.chunkRows - 1)

        var visChunks = 0
        var drawnItems = 0
        for (row in r0..r1) {
            for (col in c0..c1) {
                visChunks++
                val bucket = worldData.chunks[worldData.chunkIndex(col, row)]
                for (i in bucket.indices) {
                    val d = bucket[i]
                    if (d.minPresetOrdinal > effectivePresetOrd) continue
                    val pad = max(d.rx, d.ry) + 12f
                    if (d.x + pad < viewL || d.x - pad > viewR || d.y + pad < viewT || d.y - pad > viewB) {
                        continue
                    }
                    drawDecorItem(c, d, allowMotion, t)
                    drawnItems++
                }
            }
        }
        lastVisibleChunkCount = visChunks
        lastTotalChunkCount = worldData.chunks.size
        lastDrawnDecorCount = drawnItems
        lastTotalDecorCount = worldData.totalDecorCount

        // 9. Diagonal quadrant micro-landmarks
        for (i in worldData.microLandmarks.indices) {
            val lm = worldData.microLandmarks[i]
            val pad = lm.radius + 48f
            if (lm.x + pad < viewL || lm.x - pad > viewR || lm.y + pad < viewT || lm.y - pad > viewB) continue
            drawMicroLandmark(c, lm, allowMotion, t)
        }

        // 10. Player Spawn Compass Hub (Central Starting Area)
        val sx = engine.activeMap.playerSpawnX
        val sy = engine.activeMap.playerSpawnY
        if (sx + 240f >= viewL && sx - 240f <= viewR && sy + 240f >= viewT && sy - 240f <= viewB) {
            drawCentralSpawnCompass(c, sx, sy, allowGlow, t)
        }

        // 11. Five iconic region landmarks & optional discoverable POI rings
        val exp = engine.sandboxExploration
        if (exp != null) {
            for (i in exp.pois.indices) {
                val poi = exp.pois[i]
                val cullR = poi.spec.discoverRadius + 240f
                if (poi.x + cullR < viewL || poi.x - cullR > viewR || poi.y + cullR < viewT || poi.y - cullR > viewB) {
                    continue
                }
                drawLandmarkFoundation(c, poi, effectivePresetOrd, allowMotion, allowGlow, t)
            }
        }
    }

    private fun drawStream(c: Canvas, sp: FloatArray, allowMotion: Boolean, t: Float) {
        tempPath.reset()
        tempPath.moveTo(sp[0], sp[1])
        var i = 2
        while (i + 3 < sp.size) {
            val midX = (sp[i] + sp[i + 2]) * 0.5f
            val midY = (sp[i + 1] + sp[i + 3]) * 0.5f
            tempPath.quadTo(sp[i], sp[i + 1], midX, midY)
            i += 2
        }
        tempPath.lineTo(sp[sp.size - 2], sp[sp.size - 1])

        // Damp mossy bank
        strokePaint.color = 0x70233B2E
        strokePaint.strokeWidth = 112f
        c.drawPath(tempPath, strokePaint)
        // Shallow pebble bed
        strokePaint.color = 0x8035565B.toInt()
        strokePaint.strokeWidth = 76f
        c.drawPath(tempPath, strokePaint)
        // Cool stream water
        strokePaint.color = 0x9C2B7B8C.toInt()
        strokePaint.strokeWidth = 48f
        c.drawPath(tempPath, strokePaint)

        if (allowMotion) {
            val shimmerA = (60 + 28 * sin(t * 2.0f)).toInt()
            hiddenTrailPaint.color = Color.argb(shimmerA, 186, 230, 253)
            hiddenTrailPaint.strokeWidth = 4.5f
            c.drawPath(tempPath, hiddenTrailPaint)
        }
    }

    private fun drawCentralSpawnCompass(
        c: Canvas,
        sx: Float,
        sy: Float,
        allowGlow: Boolean,
        t: Float
    ) {
        // Paved octagonal-feeling survey pad
        fillPaint.color = 0xFF3E4956.toInt()
        c.drawCircle(sx, sy, 146f, fillPaint)
        strokePaint.color = Color.argb(95, 100, 181, 246)
        strokePaint.strokeWidth = 3.2f
        c.drawCircle(sx, sy, 146f, strokePaint)

        if (allowGlow) {
            val pulse = 0.22f + 0.08f * sin(t * 1.6f)
            fillPaint.color = Color.argb((pulse * 255).toInt(), 100, 181, 246)
            c.drawCircle(sx, sy, 86f, fillPaint)
        }

        strokePaint.color = Color.argb(140, 144, 202, 249)
        strokePaint.strokeWidth = 2.6f
        c.drawCircle(sx, sy, 68f, strokePaint)

        strokePaint.color = Color.argb(120, 226, 238, 250)
        strokePaint.strokeWidth = 1.8f
        c.drawCircle(sx, sy, 22f, strokePaint)
        // Cardinal compass arms inviting player outward in all four directions
        c.drawLine(sx - 122f, sy, sx - 32f, sy, strokePaint)
        c.drawLine(sx + 32f, sy, sx + 122f, sy, strokePaint)
        c.drawLine(sx, sy - 122f, sx, sy - 32f, strokePaint)
        c.drawLine(sx, sy + 32f, sx, sy + 122f, strokePaint)
        // Small North accent pointer triangle
        tempPath.reset()
        tempPath.moveTo(sx, sy - 134f)
        tempPath.lineTo(sx - 10f, sy - 114f)
        tempPath.lineTo(sx + 10f, sy - 114f)
        tempPath.close()
        fillPaint.color = 0xCC93C5FD.toInt()
        c.drawPath(tempPath, fillPaint)
    }

    private fun drawDecorItem(c: Canvas, d: SandboxDecorItem, allowMotion: Boolean, t: Float) {
        val sway = if (allowMotion && (d.kind == SandboxDecorKind.SHRUB_DRY || d.kind == SandboxDecorKind.SHRUB_GREEN || d.kind == SandboxDecorKind.GRASS_TUFT || d.kind == SandboxDecorKind.REED_CLUSTER)) {
            sin(t * 1.45f + d.swayPhase) * 2.2f
        } else 0f

        c.save()
        c.translate(d.x + sway, d.y)
        c.rotate(d.rotationDeg)
        when (d.kind) {
            SandboxDecorKind.GROUND_OVAL -> {
                fillPaint.color = d.colorArgb
                tempRect.set(-d.rx, -d.ry, d.rx, d.ry)
                c.drawOval(tempRect, fillPaint)
            }
            SandboxDecorKind.GRAVEL_CLUSTER -> {
                fillPaint.color = d.colorArgb
                c.drawCircle(-d.rx * 0.4f, -d.ry * 0.2f, 4.2f, fillPaint)
                c.drawCircle(d.rx * 0.35f, d.ry * 0.3f, 3.6f, fillPaint)
                c.drawCircle(0f, -d.ry * 0.45f, 3.0f, fillPaint)
                c.drawCircle(-d.rx * 0.1f, d.ry * 0.35f, 2.8f, fillPaint)
            }
            SandboxDecorKind.FLAGSTONE -> {
                fillPaint.color = 0x3A000000
                tempRect.set(-d.rx + 3f, -d.ry + 4f, d.rx + 3f, d.ry + 4f)
                c.drawRoundRect(tempRect, 4f, 4f, fillPaint)
                fillPaint.color = d.colorArgb
                tempRect.set(-d.rx, -d.ry, d.rx, d.ry)
                c.drawRoundRect(tempRect, 4f, 4f, fillPaint)
                strokePaint.color = withAlpha(d.secondaryArgb, 85)
                strokePaint.strokeWidth = 1.4f
                c.drawRoundRect(tempRect, 4f, 4f, strokePaint)
            }
            SandboxDecorKind.RUIN_WALL_LOW -> {
                fillPaint.color = 0x4C000000
                tempRect.set(-d.rx + 6f, -d.ry + 7f, d.rx + 6f, d.ry + 7f)
                c.drawRoundRect(tempRect, 4f, 4f, fillPaint)
                fillPaint.color = d.colorArgb
                tempRect.set(-d.rx, -d.ry, d.rx, d.ry)
                c.drawRoundRect(tempRect, 4f, 4f, fillPaint)
                fillPaint.color = withAlpha(d.secondaryArgb, 130)
                tempRect.set(-d.rx + 4f, -d.ry + 2f, d.rx - 4f, -d.ry + 6f)
                c.drawRect(tempRect, fillPaint)
            }
            SandboxDecorKind.FALL_PILLAR -> {
                fillPaint.color = 0x46000000
                tempRect.set(-d.rx + 4f, -d.ry + 5f, d.rx + 4f, d.ry + 5f)
                c.drawRoundRect(tempRect, 8f, 8f, fillPaint)
                fillPaint.color = d.colorArgb
                tempRect.set(-d.rx, -d.ry, d.rx, d.ry)
                c.drawRoundRect(tempRect, 8f, 8f, fillPaint)
                strokePaint.color = withAlpha(d.secondaryArgb, 110)
                strokePaint.strokeWidth = 1.6f
                c.drawLine(-d.rx * 0.45f, -d.ry, -d.rx * 0.45f, d.ry, strokePaint)
                c.drawLine(d.rx * 0.15f, -d.ry, d.rx * 0.15f, d.ry, strokePaint)
            }
            SandboxDecorKind.SHRUB_DRY, SandboxDecorKind.SHRUB_GREEN -> {
                // Soft contact shadow
                fillPaint.color = 0x40000000
                c.drawCircle(4f, 5f, d.rx * 0.92f, fillPaint)
                // Irregular three-lobe top-down bush silhouette
                fillPaint.color = d.colorArgb
                c.drawCircle(-d.rx * 0.28f, -d.ry * 0.15f, d.rx * 0.62f, fillPaint)
                c.drawCircle(d.rx * 0.30f, -d.ry * 0.12f, d.rx * 0.56f, fillPaint)
                c.drawCircle(0f, d.ry * 0.26f, d.rx * 0.58f, fillPaint)
                // Subtle sunward canopy highlight
                fillPaint.color = withAlpha(d.secondaryArgb, if (d.kind == SandboxDecorKind.SHRUB_GREEN) 75 else 65)
                c.drawCircle(-d.rx * 0.18f, -d.ry * 0.22f, d.rx * 0.34f, fillPaint)
            }
            SandboxDecorKind.GRASS_TUFT, SandboxDecorKind.REED_CLUSTER -> {
                strokePaint.color = d.colorArgb
                strokePaint.strokeWidth = if (d.kind == SandboxDecorKind.REED_CLUSTER) 3.0f else 2.4f
                c.drawLine(0f, 0f, -d.rx * 0.6f, -d.ry * 0.65f, strokePaint)
                c.drawLine(0f, 0f, 0f, -d.ry * 0.85f, strokePaint)
                c.drawLine(0f, 0f, d.rx * 0.6f, -d.ry * 0.55f, strokePaint)
                if (d.kind == SandboxDecorKind.REED_CLUSTER) {
                    fillPaint.color = 0xCC92400E.toInt()
                    c.drawCircle(0f, -d.ry * 0.85f, 3.2f, fillPaint)
                }
            }
            SandboxDecorKind.ROCK_SLATE, SandboxDecorKind.ROCK_SANDSTONE -> {
                fillPaint.color = 0x48000000
                tempRect.set(-d.rx + 4f, -d.ry + 6f, d.rx + 4f, d.ry + 6f)
                c.drawOval(tempRect, fillPaint)
                fillPaint.color = d.colorArgb
                tempRect.set(-d.rx, -d.ry, d.rx, d.ry)
                c.drawOval(tempRect, fillPaint)
                fillPaint.color = withAlpha(d.secondaryArgb, 85)
                tempRect.set(-d.rx * 0.68f, -d.ry * 0.65f, d.rx * 0.2f, d.ry * 0.15f)
                c.drawOval(tempRect, fillPaint)
            }
            SandboxDecorKind.CRYSTAL_SHARD -> {
                fillPaint.color = withAlpha(d.colorArgb, 60)
                c.drawCircle(0f, 0f, d.rx * 1.45f, fillPaint)
                tempPath.reset()
                tempPath.moveTo(d.rx, 0f)
                tempPath.lineTo(0f, -d.ry)
                tempPath.lineTo(-d.rx * 0.85f, 0f)
                tempPath.lineTo(0f, d.ry)
                tempPath.close()
                fillPaint.color = d.colorArgb
                c.drawPath(tempPath, fillPaint)
                strokePaint.color = d.secondaryArgb
                strokePaint.strokeWidth = 1.6f
                c.drawPath(tempPath, strokePaint)
            }
            SandboxDecorKind.SOLAR_PANEL_PROP -> {
                fillPaint.color = 0x48000000
                tempRect.set(-d.rx + 5f, -d.ry + 6f, d.rx + 5f, d.ry + 6f)
                c.drawRoundRect(tempRect, 4f, 4f, fillPaint)
                fillPaint.color = d.colorArgb
                tempRect.set(-d.rx, -d.ry, d.rx, d.ry)
                c.drawRoundRect(tempRect, 4f, 4f, fillPaint)
                strokePaint.color = withAlpha(d.secondaryArgb, 130)
                strokePaint.strokeWidth = 1.5f
                c.drawRoundRect(tempRect, 4f, 4f, strokePaint)
                c.drawLine(-d.rx * 0.33f, -d.ry, -d.rx * 0.33f, d.ry, strokePaint)
                c.drawLine(d.rx * 0.33f, -d.ry, d.rx * 0.33f, d.ry, strokePaint)
                c.drawLine(-d.rx, 0f, d.rx, 0f, strokePaint)
            }
            SandboxDecorKind.WAYSTONE_MARKER -> {
                fillPaint.color = 0x42000000
                c.drawCircle(2f, 3f, d.rx, fillPaint)
                fillPaint.color = d.colorArgb
                c.drawCircle(0f, 0f, d.rx, fillPaint)
                val glowAlpha = if (allowMotion) (110 + 45 * sin(t * 2.1f + d.swayPhase)).toInt() else 140
                fillPaint.color = withAlpha(d.secondaryArgb, glowAlpha)
                c.drawCircle(0f, 0f, d.rx * 0.45f, fillPaint)
            }
            SandboxDecorKind.SALT_CRACK_HEX -> {
                strokePaint.color = d.colorArgb
                strokePaint.strokeWidth = 2.0f
                tempPath.reset()
                for (k in 0..5) {
                    val a = k * (PI / 3.0)
                    val px = cos(a).toFloat() * d.rx
                    val py = sin(a).toFloat() * d.ry
                    if (k == 0) tempPath.moveTo(px, py) else tempPath.lineTo(px, py)
                }
                tempPath.close()
                c.drawPath(tempPath, strokePaint)
            }
        }
        c.restore()
    }

    private fun drawMicroLandmark(
        c: Canvas,
        lm: SandboxMicroLandmark,
        allowMotion: Boolean,
        t: Float
    ) {
        when (lm.style) {
            0 -> { // NE Solar Pylon Pad
                fillPaint.color = 0x522B3B48
                c.drawCircle(lm.x, lm.y, lm.radius, fillPaint)
                strokePaint.color = withAlpha(lm.accentArgb, 110)
                strokePaint.strokeWidth = 2.5f
                c.drawCircle(lm.x, lm.y, lm.radius * 0.72f, strokePaint)
                c.drawCircle(lm.x, lm.y, lm.radius * 0.25f, strokePaint)
            }
            1 -> { // NW Quartz Outcrop Shelf
                fillPaint.color = 0x48475569
                tempRect.set(lm.x - lm.radius, lm.y - lm.radius * 0.72f, lm.x + lm.radius, lm.y + lm.radius * 0.72f)
                c.drawOval(tempRect, fillPaint)
                strokePaint.color = withAlpha(lm.accentArgb, 100)
                strokePaint.strokeWidth = 3.0f
                tempRect.set(lm.x - lm.radius * 0.65f, lm.y - lm.radius * 0.45f, lm.x + lm.radius * 0.65f, lm.y + lm.radius * 0.45f)
                c.drawOval(tempRect, strokePaint)
            }
            2 -> { // SE Dry Salt Basin
                fillPaint.color = 0x38D6C7A8
                tempRect.set(lm.x - lm.radius, lm.y - lm.radius * 0.78f, lm.x + lm.radius, lm.y + lm.radius * 0.78f)
                c.drawOval(tempRect, fillPaint)
                strokePaint.color = 0x4AE2D5B5
                strokePaint.strokeWidth = 2.2f
                c.drawOval(tempRect, strokePaint)
            }
            else -> { // SW Mossy Tarn
                fillPaint.color = 0x4E234E3C
                c.drawCircle(lm.x, lm.y, lm.radius * 0.85f, fillPaint)
                fillPaint.color = 0x8A1F6E7A.toInt()
                c.drawCircle(lm.x, lm.y, lm.radius * 0.52f, fillPaint)
                if (allowMotion) {
                    val rr = lm.radius * (0.20f + ((t * 0.14f) % 0.30f))
                    strokePaint.color = Color.argb(95, 186, 230, 253)
                    strokePaint.strokeWidth = 1.8f
                    c.drawCircle(lm.x, lm.y, rr, strokePaint)
                }
            }
        }
    }

    private fun drawLandmarkFoundation(
        c: Canvas,
        poi: SandboxPoiRuntime,
        effectivePresetOrd: Int,
        allowMotion: Boolean,
        allowGlow: Boolean,
        t: Float
    ) {
        val x = poi.x
        val y = poi.y
        val r = poi.spec.discoverRadius
        val accent = poi.spec.accentArgb

        when (poi.spec.zone) {
            SandboxZoneId.CENTRAL_PLAZA -> {
                // Origin Survey Spire footprint directly north of spawn
                fillPaint.color = 0xFF3E4B5A.toInt()
                c.drawCircle(x, y, 86f, fillPaint)
                strokePaint.color = withAlpha(accent, 145)
                strokePaint.strokeWidth = 3.0f
                c.drawCircle(x, y, 86f, strokePaint)
                strokePaint.color = 0x99E2E8F0.toInt()
                strokePaint.strokeWidth = 2.0f
                c.drawCircle(x, y, 38f, strokePaint)
            }
            SandboxZoneId.NORTHERN_LANDMARK -> {
                // Massive overhead brushed-slate Helios Radar Dish silhouette
                fillPaint.color = 0x4A000000
                c.drawCircle(x + 12f, y + 14f, 186f, fillPaint)
                fillPaint.color = 0xFF283A47.toInt()
                c.drawCircle(x, y, 184f, fillPaint)
                strokePaint.color = withAlpha(accent, 160)
                strokePaint.strokeWidth = 4.0f
                c.drawCircle(x, y, 184f, strokePaint)
                fillPaint.color = 0xFF334E5E.toInt()
                c.drawCircle(x, y, 128f, fillPaint)
                strokePaint.color = withAlpha(accent, 115)
                strokePaint.strokeWidth = 2.2f
                c.drawCircle(x, y, 128f, strokePaint)
                c.drawCircle(x, y, 66f, strokePaint)
                // Three dish structural trusses
                for (k in 0..2) {
                    val a = (k * 120f + 30f) * (PI / 180.0)
                    c.drawLine(x, y, x + cos(a).toFloat() * 176f, y + sin(a).toFloat() * 176f, strokePaint)
                }
                if (allowMotion) {
                    val sweep = (t * 0.55f)
                    strokePaint.color = withAlpha(accent, 215)
                    strokePaint.strokeWidth = 4.2f
                    c.drawLine(x, y, x + cos(sweep) * 168f, y + sin(sweep) * 168f, strokePaint)
                }
                fillPaint.color = accent
                c.drawCircle(x, y, 16f, fillPaint)
            }
            SandboxZoneId.EASTERN_RUINS -> {
                // Sunstone circular courtyard & amber monolith ring
                fillPaint.color = 0xFF5D462B.toInt()
                c.drawCircle(x, y, 188f, fillPaint)
                strokePaint.color = withAlpha(accent, 120)
                strokePaint.strokeWidth = 4.0f
                c.drawCircle(x, y, 188f, strokePaint)
                fillPaint.color = 0xFF705535.toInt()
                c.drawCircle(x, y, 112f, fillPaint)
                strokePaint.color = 0xB8FCD34D.toInt()
                strokePaint.strokeWidth = 2.6f
                c.drawCircle(x, y, 112f, strokePaint)
                // Radial cracked sandstone mosaic lines
                for (k in 0 until 8) {
                    val a = k * (PI / 4.0)
                    c.drawLine(
                        x + cos(a).toFloat() * 44f,
                        y + sin(a).toFloat() * 44f,
                        x + cos(a).toFloat() * 178f,
                        y + sin(a).toFloat() * 178f,
                        strokePaint
                    )
                }
                fillPaint.color = accent
                c.drawCircle(x, y, 22f, fillPaint)
            }
            SandboxZoneId.WESTERN_PASSAGE -> {
                // Mossglen timber footbridge deck spanning the stream
                fillPaint.color = 0x42000000
                tempRect.set(x - 108f + 5f, y - 54f + 6f, x + 108f + 5f, y + 54f + 6f)
                c.drawRoundRect(tempRect, 10f, 10f, fillPaint)
                fillPaint.color = 0xFF6B4E35.toInt()
                tempRect.set(x - 108f, y - 54f, x + 108f, y + 54f)
                c.drawRoundRect(tempRect, 10f, 10f, fillPaint)
                strokePaint.color = 0xFF423020.toInt()
                strokePaint.strokeWidth = 2.2f
                var px = x - 86f
                while (px <= x + 86f) {
                    c.drawLine(px, y - 52f, px, y + 52f, strokePaint)
                    px += 22f
                }
                strokePaint.color = withAlpha(accent, 175)
                strokePaint.strokeWidth = 4.2f
                c.drawLine(x - 104f, y - 52f, x + 104f, y - 52f, strokePaint)
                c.drawLine(x - 104f, y + 52f, x + 104f, y + 52f, strokePaint)
            }
            SandboxZoneId.SOUTHERN_HIDDEN -> {
                // Sunken Basalt Basin & bioluminescent pool with concentric ripples
                fillPaint.color = 0xFF211C38.toInt()
                c.drawCircle(x, y, 178f, fillPaint)
                strokePaint.color = withAlpha(accent, 125)
                strokePaint.strokeWidth = 4.5f
                c.drawCircle(x, y, 178f, strokePaint)
                fillPaint.color = 0xB8184E77.toInt()
                c.drawCircle(x, y, 118f, fillPaint)
                fillPaint.color = 0x8A38BDF8.toInt()
                c.drawCircle(x, y, 68f, fillPaint)
                if (allowMotion) {
                    val wave1 = 22f + ((t * 28f) % 92f)
                    val wave2 = 22f + (((t + 1.6f) * 28f) % 92f)
                    strokePaint.color = withAlpha(0xFFC4B5FD.toInt(), ((1f - wave1 / 114f) * 180f).toInt().coerceIn(0, 200))
                    strokePaint.strokeWidth = 2.2f
                    c.drawCircle(x, y, wave1, strokePaint)
                    strokePaint.color = withAlpha(0xFF5EEAD4.toInt(), ((1f - wave2 / 114f) * 165f).toInt().coerceIn(0, 200))
                    c.drawCircle(x, y, wave2, strokePaint)
                }
                fillPaint.color = 0xFFE9D5FF.toInt()
                c.drawCircle(x, y, 14f, fillPaint)
            }
        }

        // Subtle outer discovery ring clue (undiscovered pulses gently; discovered turns steady emerald)
        val ringColor = if (poi.discovered) 0xFF4ADE80.toInt() else accent
        if (allowGlow) {
            val haloAlpha = if (poi.discovered) 28 else (26 + 18 * sin(t * 2.0f)).toInt()
            fillPaint.color = withAlpha(ringColor, haloAlpha)
            c.drawCircle(x, y, r, fillPaint)
        }

        if (poi.discovered) {
            strokePaint.color = withAlpha(ringColor, 130)
            strokePaint.strokeWidth = 2.6f
            c.drawCircle(x, y, r, strokePaint)
        } else {
            val pulseAlpha = if (allowMotion) (125 + 65 * sin(t * 2.5f)).toInt() else 160
            poiDashPaint.color = withAlpha(ringColor, pulseAlpha)
            c.drawCircle(x, y, r, poiDashPaint)
        }

        if (effectivePresetOrd >= GraphicsPreset.MEDIUM.ordinal) {
            subLabelPaint.color = withAlpha(if (poi.discovered) 0xFFBBF7D0.toInt() else 0xFFE2E8F0.toInt(), 185)
            c.drawText(poi.spec.name, x, y + r + 24f, subLabelPaint)
        }
    }

    override fun drawObstaclesLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ): Boolean = true // Zero blocking obstacles across the exploration sandbox

    override fun drawObstacleDetailsLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        // Pure ground-level open exploration world
    }

    override fun drawWorldBorderLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset
    ): Boolean {
        val w = engine.worldWidth
        val h = engine.worldHeight
        val half = BORDER_THICKNESS * 0.5f

        tempRect.set(-half, -half, w + half, h + half)
        c.drawRect(tempRect, borderOuterPaint)

        tempRect.set(2f, 2f, w - 2f, h - 2f)
        c.drawRect(tempRect, borderInnerAccentPaint)

        val tick = 96f
        // Top-left
        c.drawLine(0f, 0f, tick, 0f, cornerTickPaint)
        c.drawLine(0f, 0f, 0f, tick, cornerTickPaint)
        // Top-right
        c.drawLine(w - tick, 0f, w, 0f, cornerTickPaint)
        c.drawLine(w, 0f, w, tick, cornerTickPaint)
        // Bottom-left
        c.drawLine(0f, h - tick, 0f, h, cornerTickPaint)
        c.drawLine(0f, h, tick, h, cornerTickPaint)
        // Bottom-right
        c.drawLine(w - tick, h, w, h, cornerTickPaint)
        c.drawLine(w, h - tick, w, h, cornerTickPaint)
        return true
    }

    override fun drawContextualRoofsLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        // No roofs
    }

    override fun drawExplorationOverlayLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        labelPaint: Paint,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ) {
        // No dark fog-of-war shroud over the open exploration world
    }

    override fun drawCloudShadowsLayer(
        c: Canvas,
        engine: GameEngine,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ): Boolean = true

    override fun drawScreenAtmosphereLayer(
        c: Canvas,
        cw: Float,
        ch: Float,
        engine: GameEngine,
        preset: GraphicsPreset
    ) {
        // Keep colors crisp and neutral without heavy full-screen tinting
    }

    private fun withAlpha(argb: Int, alpha: Int): Int =
        (argb and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)
}
