package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.example.game.BattlefieldTextureCache
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.StageVisualConfig
import com.example.game.StageVisualDefaults
import com.example.ui.SandboxStageRenderer
import com.example.ui.Stage1OperatorRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CameraZoomComparisonTest {

    private fun renderPhoneFrame(
        context: Context,
        engine: GameEngine,
        width: Int,
        height: Int
    ): Bitmap {
        val tex = BattlefieldTextureCache.getOrLoad(context)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 20f
        }
        val scale = engine.worldScale.coerceAtLeast(0.1f)
        val camX = engine.cameraX
        val camY = engine.cameraY
        val halfW = (width * 0.5f) / scale
        val halfH = (height * 0.5f) / scale
        val viewL = camX - halfW
        val viewT = camY - halfH
        val viewR = camX + halfW
        val viewB = camY + halfH

        canvas.drawColor(0xFF0E1115.toInt())
        canvas.save()
        canvas.translate(width * 0.5f, height * 0.5f)
        canvas.scale(scale, scale)
        canvas.translate(-camX, -camY)
        SandboxStageRenderer.drawWorldTerrainLayer(
            c = canvas,
            context = context,
            engine = engine,
            tex = tex,
            preset = GraphicsPreset.HIGH,
            labelPaint = labelPaint,
            viewL = viewL,
            viewT = viewT,
            viewR = viewR,
            viewB = viewB
        )
        Stage1OperatorRenderer.drawOperatorPlayer(
            canvas = canvas,
            engine = engine,
            deathAnimProgress = 0f,
            graphicsPreset = GraphicsPreset.HIGH
        )
        SandboxStageRenderer.drawWorldBorderLayer(
            c = canvas,
            context = context,
            engine = engine,
            tex = tex,
            preset = GraphicsPreset.HIGH
        )
        canvas.restore()
        return bmp
    }

    @Test
    fun `renders before 1_15x and after 1_38x comparison frames and verifies 20pct zoom with preserved physics and touch`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val w = 1280
        val h = 720
        val density = 2.0f

        val engine = GameEngine()
        engine.updateViewport(w.toFloat(), h.toFloat(), density)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)

        // Confirm default is exact 1.38x (20% closer than 1.15x) on unchanged 8400x5400 world
        assertEquals(1.38f, engine.stageCameraZoomMultiplier(), 0.0001f)
        assertEquals(8400f, engine.worldWidth, 0.01f)
        assertEquals(5400f, engine.worldHeight, 0.01f)

        val scaleAfter = engine.worldScale
        val radiusAfter = engine.player.radius

        // Capture AFTER (1.38x)
        val afterBmp = renderPhoneFrame(context, engine, w, h)
        val afterVisChunks = SandboxStageRenderer.lastVisibleChunkCount

        // Measure movement distance over 1.0s at 1.38x
        val startX = engine.player.x
        engine.moveInputX = 1f
        engine.moveInputY = 0f
        repeat(60) { engine.step(1f / 60f) }
        val distAfter = engine.player.x - startX

        // Reset to BEFORE (1.15x) on same spawn point
        engine.stage1CameraZoomMultiplier = 1.15f
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val scaleBefore = engine.worldScale
        val radiusBefore = engine.player.radius
        val beforeBmp = renderPhoneFrame(context, engine, w, h)
        val beforeVisChunks = SandboxStageRenderer.lastVisibleChunkCount

        val startXBefore = engine.player.x
        engine.moveInputX = 1f
        engine.moveInputY = 0f
        repeat(60) { engine.step(1f / 60f) }
        val distBefore = engine.player.x - startXBefore

        // Exact 1.20x world rendering scale increase (1.38 / 1.15)
        assertEquals(1.20f, scaleAfter / scaleBefore, 0.001f)
        // Collision size & movement speed unchanged
        assertEquals(radiusBefore, radiusAfter, 0.0001f)
        assertEquals(distBefore, distAfter, 0.05f)

        // Save comparison PNGs for visual inspection
        val outDir = File("build/reports/camera_zoom_compare").apply { mkdirs() }
        FileOutputStream(File(outDir, "before_1_15x.png")).use { beforeBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileOutputStream(File(outDir, "after_1_38x.png")).use { afterBmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println(
            "ZOOM_COMPARE scaleBefore=${"%.4f".format(scaleBefore)} scaleAfter=${"%.4f".format(scaleAfter)} " +
                "ratio=${"%.4f".format(scaleAfter / scaleBefore)} " +
                "viewBefore=${"%.0f".format(w / scaleBefore)}x${"%.0f".format(h / scaleBefore)} " +
                "viewAfter=${"%.0f".format(w / scaleAfter)}x${"%.0f".format(h / scaleAfter)} " +
                "chunksBefore=$beforeVisChunks chunksAfter=$afterVisChunks " +
                "dist1s=${"%.2f".format(distAfter)} radius=${"%.1f".format(radiusAfter)} " +
                "outDir=${outDir.absolutePath}"
        )

        beforeBmp.recycle()
        afterBmp.recycle()
    }

    @Test
    fun `camera zoom is configurable per future stage, applied once, and maintains touch accuracy across corners`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2.0f)
        val stage1 = CampaignData.getStage(0)
        val prevOverride = StageVisualDefaults.resolve(stage1)

        try {
            // Confirm default 1.38x is applied strictly once across repeated calls
            engine.startStage(stage1, Difficulty.VETERAN)
            val expectedBase = (720f / 720f).coerceIn(0.75f, 1.85f) * 1.04f
            val onceScale = expectedBase * 1.38f
            assertEquals(onceScale, engine.worldScale, 0.001f)
            engine.updateViewport(1280f, 720f, 2.0f)
            engine.startStage(stage1, Difficulty.VETERAN)
            assertEquals(onceScale, engine.worldScale, 0.001f)

            // Verify touch round-trip at 9 screen grid points both centered and clamped at SE corner
            val screenPoints = listOf(
                0f to 0f, 640f to 0f, 1280f to 0f,
                0f to 360f, 640f to 360f, 1280f to 360f,
                0f to 720f, 640f to 720f, 1280f to 720f
            )
            for ((sx, sy) in screenPoints) {
                val wx = engine.screenToWorldX(sx)
                val wy = engine.screenToWorldY(sy)
                assertEquals(sx, engine.worldToScreenX(wx), 0.1f)
                assertEquals(sy, engine.worldToScreenY(wy), 0.1f)
            }

            // Drive camera to SE corner and confirm clamping + touch accuracy
            engine.player.x = engine.worldWidth
            engine.player.y = engine.worldHeight
            repeat(60) { engine.step(1f / 60f) }
            val halfW = (1280f * 0.5f) / engine.worldScale
            val halfH = (720f * 0.5f) / engine.worldScale
            assertTrue(engine.cameraX <= engine.worldWidth - halfW + 0.05f)
            assertTrue(engine.cameraY <= engine.worldHeight - halfH + 0.05f)
            for ((sx, sy) in screenPoints) {
                val wx = engine.screenToWorldX(sx)
                val wy = engine.screenToWorldY(sy)
                assertEquals(sx, engine.worldToScreenX(wx), 0.1f)
                assertEquals(sy, engine.worldToScreenY(wy), 0.1f)
            }

            // Verify future stage per-stage override works independently
            StageVisualDefaults.registerOverride(
                chapterNumber = 1,
                stageNumber = 1,
                config = prevOverride.copy(cameraZoomMultiplier = 1.50f)
            )
            engine.startStage(stage1, Difficulty.VETERAN)
            assertEquals(1.50f, engine.stageCameraZoomMultiplier(), 0.0001f)
            assertEquals(expectedBase * 1.50f, engine.worldScale, 0.001f)
        } finally {
            StageVisualDefaults.registerOverride(
                chapterNumber = 1,
                stageNumber = 1,
                config = prevOverride
            )
        }
    }
}
