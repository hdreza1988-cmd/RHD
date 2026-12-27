package com.example.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import com.example.game.BattlefieldTextures
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.StageSpec

/**
 * Modular per-stage pure 2D environment renderer contract.
 *
 * Allows an individual campaign stage to receive custom top-down textures,
 * smooth terrain transitions, landmarks, foliage, architecture styling,
 * exploration visuals, and atmospheric passes while keeping all other
 * stages completely untouched.
 */
interface StageEnvironmentRenderer {
    val stageIdKey: String

    fun matches(stage: StageSpec): Boolean

    fun prepare(context: Context?)

    fun drawWorldTerrainLayer(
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
    )

    fun drawObstaclesLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ): Boolean = false

    fun drawObstacleDetailsLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    )

    fun drawWorldBorderLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset
    ): Boolean = false

    fun drawContextualRoofsLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        tex: BattlefieldTextures,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    )

    fun drawExplorationOverlayLayer(
        c: Canvas,
        context: Context?,
        engine: GameEngine,
        labelPaint: Paint,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    )

    fun drawCloudShadowsLayer(
        c: Canvas,
        engine: GameEngine,
        preset: GraphicsPreset,
        viewL: Float,
        viewT: Float,
        viewR: Float,
        viewB: Float
    ): Boolean = false

    fun drawScreenAtmosphereLayer(
        c: Canvas,
        cw: Float,
        ch: Float,
        engine: GameEngine,
        preset: GraphicsPreset
    )
}

/**
 * Campaign-wide visual pipeline registry.
 *
 * Empty sandbox arenas (including Chapter 1 — Stage 1) resolve to [SandboxStageRenderer].
 * Stages explicitly opting into the desert outpost override resolve to [Stage1DesertEnvironmentRenderer].
 * All other biome stages resolve to [UniversalBiomeEnvironmentRenderer].
 */
object StageVisualPipelineRegistry {
    private val registeredRenderers: List<StageEnvironmentRenderer> = listOf(
        SandboxStageRenderer,
        Stage1DesertEnvironmentRenderer,
        UniversalBiomeEnvironmentRenderer
    )

    fun rendererFor(stage: StageSpec): StageEnvironmentRenderer? {
        for (i in registeredRenderers.indices) {
            val renderer = registeredRenderers[i]
            if (renderer.matches(stage)) return renderer
        }
        return UniversalBiomeEnvironmentRenderer
    }

    fun hasCustomRenderer(stage: StageSpec): Boolean = true
}
