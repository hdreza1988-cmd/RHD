package com.example.game

import androidx.compose.runtime.Immutable
import kotlin.math.max
import kotlin.math.min

/**
 * World-space rectangular window shown inside the compact local tracking minimap.
 * Always keeps the player centered unless clamped against one or more world boundaries.
 */
@Immutable
data class LocalMapWindow(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val worldWidth: Float,
    val worldHeight: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(1f)
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f

    val normLeft: Float get() = (left / worldWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val normTop: Float get() = (top / worldHeight.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val normRight: Float get() = (right / worldWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val normBottom: Float get() = (bottom / worldHeight.coerceAtLeast(1f)).coerceIn(0f, 1f)

    fun worldToLocalNormX(wx: Float): Float = (wx - left) / width
    fun worldToLocalNormY(wy: Float): Float = (wy - top) / height

    fun normToLocalNormX(nx: Float): Float = (nx * worldWidth - left) / width
    fun normToLocalNormY(ny: Float): Float = (ny * worldHeight - top) / height

    fun normWidthToLocal(nw: Float): Float = (nw * worldWidth) / width
    fun normHeightToLocal(nh: Float): Float = (nh * worldHeight) / height

    fun containsNorm(nx: Float, ny: Float, marginLocalNorm: Float = 0f): Boolean {
        val lx = normToLocalNormX(nx)
        val ly = normToLocalNormY(ny)
        return lx >= -marginLocalNorm && lx <= 1f + marginLocalNorm &&
            ly >= -marginLocalNorm && ly <= 1f + marginLocalNorm
    }

    fun intersectsNormRect(nLeft: Float, nTop: Float, nRight: Float, nBottom: Float): Boolean {
        return nRight >= normLeft && nLeft <= normRight &&
            nBottom >= normTop && nTop <= normBottom
    }
}

/**
 * Aspect-preserving fitted screen rectangle for drawing the entire world inside a container.
 */
@Immutable
data class FittedMapRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
    val centerX: Float get() = left + width * 0.5f
    val centerY: Float get() = top + height * 0.5f
}

/**
 * Pure coordinate & clamping helpers shared by the local tracking minimap,
 * full-world map overlay, and unit tests.
 */
object MinimapViewportMath {
    const val DEFAULT_LOCAL_SPAN_MULTIPLIER = 2.0f
    const val MIN_LOCAL_SPAN_MULTIPLIER = 1.25f
    const val MAX_LOCAL_SPAN_MULTIPLIER = 6.0f

    const val FULL_MAP_MIN_ZOOM = 1.0f
    const val FULL_MAP_MAX_ZOOM = 4.5f

    /**
     * Computes the world-space window visible inside the local tracking minimap.
     *
     * - Starts from [spanMultiplier] × ([viewportWorldWidth] × [viewportWorldHeight])
     *   (default 2.0× gameplay viewport width and height).
     * - When [canvasAspect] > 0, expands the shorter axis if needed so aspect ratio matches
     *   the minimap canvas with zero distortion while guaranteeing at least the requested
     *   minimum span in both directions.
     * - Centers on the player, then clamps tightly to `[0..worldWidth] × [0..worldHeight]`.
     */
    fun computeLocalWindow(
        playerNormX: Float,
        playerNormY: Float,
        worldWidth: Float,
        worldHeight: Float,
        viewportWorldWidth: Float,
        viewportWorldHeight: Float,
        spanMultiplier: Float = DEFAULT_LOCAL_SPAN_MULTIPLIER,
        canvasAspect: Float = 0f
    ): LocalMapWindow {
        val safeWorldW = worldWidth.coerceAtLeast(1f)
        val safeWorldH = worldHeight.coerceAtLeast(1f)
        val safeSpan = spanMultiplier.coerceIn(MIN_LOCAL_SPAN_MULTIPLIER, MAX_LOCAL_SPAN_MULTIPLIER)
        val safeViewW = viewportWorldWidth.coerceAtLeast(1f)
        val safeViewH = viewportWorldHeight.coerceAtLeast(1f)

        var targetW = safeViewW * safeSpan
        var targetH = safeViewH * safeSpan

        if (canvasAspect.isFinite() && canvasAspect > 0.1f) {
            val currentAspect = targetW / targetH
            if (currentAspect > canvasAspect) {
                // Target is wider than canvas: expand height so full requested width remains visible.
                targetH = targetW / canvasAspect
            } else if (currentAspect < canvasAspect) {
                // Target is taller than canvas: expand width so full requested height remains visible.
                targetW = targetH * canvasAspect
            }
        }

        val winW = min(targetW, safeWorldW)
        val winH = min(targetH, safeWorldH)

        val playerX = (playerNormX.coerceIn(0f, 1f)) * safeWorldW
        val playerY = (playerNormY.coerceIn(0f, 1f)) * safeWorldH

        val maxLeft = (safeWorldW - winW).coerceAtLeast(0f)
        val maxTop = (safeWorldH - winH).coerceAtLeast(0f)

        val left = (playerX - winW * 0.5f).coerceIn(0f, maxLeft)
        val top = (playerY - winH * 0.5f).coerceIn(0f, maxTop)

        return LocalMapWindow(
            left = left,
            top = top,
            right = left + winW,
            bottom = top + winH,
            worldWidth = safeWorldW,
            worldHeight = safeWorldH
        )
    }

    /**
     * Fits the full `[worldWidth × worldHeight]` rectangle inside `[containerW × containerH]`
     * preserving the exact world aspect ratio.
     */
    fun computeFittedMapRect(
        containerW: Float,
        containerH: Float,
        worldWidth: Float,
        worldHeight: Float,
        paddingPx: Float = 0f
    ): FittedMapRect {
        val availW = (containerW - paddingPx * 2f).coerceAtLeast(1f)
        val availH = (containerH - paddingPx * 2f).coerceAtLeast(1f)
        val worldAspect = worldWidth.coerceAtLeast(1f) / worldHeight.coerceAtLeast(1f)
        val availAspect = availW / availH

        val fittedW: Float
        val fittedH: Float
        if (worldAspect >= availAspect) {
            fittedW = availW
            fittedH = availW / worldAspect
        } else {
            fittedH = availH
            fittedW = availH * worldAspect
        }
        val left = (containerW - fittedW) * 0.5f
        val top = (containerH - fittedH) * 0.5f
        return FittedMapRect(left = left, top = top, width = fittedW, height = fittedH)
    }

    /**
     * Clamps pan offsets (in screen pixels relative to the centered fitted rect)
     * so the full map never drifts completely out of view.
     */
    fun clampPanOffset(
        panX: Float,
        panY: Float,
        fittedWidth: Float,
        fittedHeight: Float,
        zoom: Float,
        containerWidth: Float,
        containerHeight: Float
    ): Pair<Float, Float> {
        val z = zoom.coerceIn(FULL_MAP_MIN_ZOOM, FULL_MAP_MAX_ZOOM)
        val maxPanX = max(0f, (fittedWidth * z - containerWidth) * 0.5f + if (z > 1.05f) 48f else 0f)
        val maxPanY = max(0f, (fittedHeight * z - containerHeight) * 0.5f + if (z > 1.05f) 48f else 0f)
        return panX.coerceIn(-maxPanX, maxPanX) to panY.coerceIn(-maxPanY, maxPanY)
    }

    /**
     * Computes the pan offset (in screen pixels) that places normalized world point
     * `(normX, normY)` at the center of the container at the given [zoom].
     */
    fun computeRecenterPan(
        normX: Float,
        normY: Float,
        fittedWidth: Float,
        fittedHeight: Float,
        zoom: Float,
        containerWidth: Float,
        containerHeight: Float
    ): Pair<Float, Float> {
        val z = zoom.coerceIn(FULL_MAP_MIN_ZOOM, FULL_MAP_MAX_ZOOM)
        val desiredX = -(normX.coerceIn(0f, 1f) - 0.5f) * fittedWidth * z
        val desiredY = -(normY.coerceIn(0f, 1f) - 0.5f) * fittedHeight * z
        return clampPanOffset(
            panX = desiredX,
            panY = desiredY,
            fittedWidth = fittedWidth,
            fittedHeight = fittedHeight,
            zoom = z,
            containerWidth = containerWidth,
            containerHeight = containerHeight
        )
    }
}
