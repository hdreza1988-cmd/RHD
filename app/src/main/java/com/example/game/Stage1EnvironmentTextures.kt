package com.example.game

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Color
import android.graphics.LightingColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import com.example.R
import java.lang.ref.WeakReference

/**
 * Lazy-loaded, zero-per-frame-allocation 2D Canvas material paints dedicated
 * exclusively to Chapter 1 Stage 1's upgraded top-down desert environment.
 *
 * Stages 2..150 never allocate or decode these Stage 1 textures unless Stage 1 itself
 * is rendered.
 */
class Stage1EnvironmentTextures private constructor(
    val sandRipplePaint: Paint,
    val compactedDirtPaint: Paint,
    val sandstoneFlagstonePaint: Paint
) {
    companion object {
        @Volatile
        private var cachedContextRef: WeakReference<Context?> = WeakReference(null)
        @Volatile
        private var cachedInstance: Stage1EnvironmentTextures? = null

        fun getOrLoad(context: Context?): Stage1EnvironmentTextures {
            val existing = cachedInstance
            if (existing != null && (context == null || cachedContextRef.get() === context)) {
                return existing
            }
            synchronized(this) {
                val recheck = cachedInstance
                if (recheck != null && (context == null || cachedContextRef.get() === context)) {
                    return recheck
                }
                val created = build(context)
                cachedContextRef = WeakReference(context)
                cachedInstance = created
                return created
            }
        }

        fun clearCache() {
            synchronized(this) {
                cachedInstance = null
                cachedContextRef = WeakReference(null)
            }
        }

        private fun build(context: Context?): Stage1EnvironmentTextures {
            val sandBmp = decodeTile(
                context = context,
                resId = R.drawable.desert_stage1_sand_2d_1798138152424,
                fallbackArgb = 0xFFC5965E.toInt()
            )
            val dirtBmp = decodeTile(
                context = context,
                resId = R.drawable.desert_stage1_dirt_2d_1798138152164,
                fallbackArgb = 0xFF9F6F49.toInt()
            )
            val stoneBmp = decodeTile(
                context = context,
                resId = R.drawable.desert_stage1_stone_2d_1798138153561,
                fallbackArgb = 0xFF968A79.toInt()
            )

            return Stage1EnvironmentTextures(
                sandRipplePaint = buildTiledPaint(sandBmp, worldTileSize = 540f, multiplyArgb = 0xFFE8D3B2.toInt()),
                compactedDirtPaint = buildTiledPaint(dirtBmp, worldTileSize = 460f, multiplyArgb = 0xFFEAD4BE.toInt()),
                sandstoneFlagstonePaint = buildTiledPaint(stoneBmp, worldTileSize = 310f, multiplyArgb = 0xFFEAE0D0.toInt())
            )
        }

        private fun decodeTile(context: Context?, resId: Int, fallbackArgb: Int): Bitmap {
            if (context != null) {
                runCatching {
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = 2
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeResource(context.resources, resId, opts)
                }.getOrNull()?.let { return it }
            }
            return Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply {
                eraseColor(fallbackArgb)
                setPixel(2, 2, Color.argb(255, (Color.red(fallbackArgb) + 12).coerceAtMost(255), Color.green(fallbackArgb), Color.blue(fallbackArgb)))
            }
        }

        private fun buildTiledPaint(bmp: Bitmap, worldTileSize: Float, multiplyArgb: Int): Paint {
            val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            val matrix = Matrix().apply {
                setScale(worldTileSize / bmp.width.coerceAtLeast(1), worldTileSize / bmp.height.coerceAtLeast(1))
            }
            shader.setLocalMatrix(matrix)
            return Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.shader = shader
                colorFilter = LightingColorFilter(multiplyArgb, 0)
            }
        }
    }
}
