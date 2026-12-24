package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.example.game.BattlefieldTextureCache
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.EnemyEntity
import com.example.game.EnemyKind
import com.example.game.FloorZone
import com.example.game.GameEngine
import com.example.game.GraphicsPreset
import com.example.game.ObstacleStyle
import com.example.game.Pickup
import com.example.game.PickupKind
import com.example.game.RoomFloorKind
import com.example.game.ScorchDecal
import com.example.game.StageMapTheme
import com.example.ui.BattlefieldNativeRenderer
import com.example.ui.RoofVisibilityResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Automated asset integrity, theme uniqueness, contextual roof visibility, graphics preset,
 * and native Robolectric visual screenshot verification for the v1.7.0 top-down battlefield overhaul.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BattlefieldVisualVerificationTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun allTenBiomesUseUniqueRealPhotorealisticGroundAssets() {
        val seenResIds = mutableSetOf<Int>()
        for (theme in StageMapTheme.entries) {
            val spec = BattlefieldTextureCache.groundSpecFor(theme)
            assertTrue("Ground asset resId must be valid for $theme", spec.resId != 0)
            assertTrue(
                "Each chapter biome must map to a unique ground texture asset ($theme duplicated ${spec.resId})",
                seenResIds.add(spec.resId)
            )
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, spec.resId, opts)
            assertTrue("Ground texture ${spec.key} must decode real dimensions (got ${opts.outWidth}x${opts.outHeight})", opts.outWidth >= 256 && opts.outHeight >= 256)
        }
        assertEquals(10, seenResIds.size)
    }

    @Test
    fun allRequiredFloorWallRoofAndSharedMaterialAssetsDecode() {
        val resIds = BattlefieldTextureCache.allRequiredDrawableResIds()
        assertTrue("Expected at least 13 distinct bundled battlefield textures, found ${resIds.size}", resIds.size >= 13)
        for (resId in resIds) {
            val bmp = BitmapFactory.decodeResource(context.resources, resId)
            assertTrue("Asset resId=$resId failed to decode", bmp != null && bmp.width >= 256 && bmp.height >= 256)
            bmp?.recycle()
        }
        for (kind in RoomFloorKind.entries) {
            assertTrue(BattlefieldTextureCache.floorSpecFor(kind).resId != 0)
        }
        for (style in ObstacleStyle.entries) {
            assertTrue(BattlefieldTextureCache.wallSpecFor(style).resId != 0)
            assertTrue(BattlefieldTextureCache.roofSpecFor(style).resId != 0)
        }
    }

    @Test
    fun contextualRoofVisibilityRevealsOnlyWhenOccupiedAndRespectsMargins() {
        val zone = FloorZone(x = 500f, y = 400f, w = 420f, h = 280f, kind = RoomFloorKind.CONCRETE_BUNKER, label = "SEC-A")
        assertTrue(RoofVisibilityResolver.isRoofEligible(zone, StageMapTheme.DESERT_MILITARY))
        assertFalse(RoofVisibilityResolver.isRoofEligible(zone, StageMapTheme.DESERT_FRONTIER))

        // Unoccupied -> opaque roof canopy
        assertEquals(
            RoofVisibilityResolver.OPAQUE_ALPHA,
            RoofVisibilityResolver.targetAlphaFor(zone, 100f, 100f, emptyList(), emptyList()),
            0.001f
        )

        // Player inside sightline margin -> revealed interior
        assertEquals(
            RoofVisibilityResolver.REVEALED_ALPHA,
            RoofVisibilityResolver.targetAlphaFor(zone, 470f, 450f, emptyList(), emptyList()),
            0.001f
        )

        // Enemy inside footprint -> revealed interior
        val enemy = EnemyEntity(id = 1, kind = EnemyKind.RIFLEMAN, x = 620f, y = 520f, hp = 50f, maxHp = 50f, fireTimer = 1f)
        assertEquals(
            RoofVisibilityResolver.REVEALED_ALPHA,
            RoofVisibilityResolver.targetAlphaFor(zone, 100f, 100f, listOf(enemy), emptyList()),
            0.001f
        )

        // Pickup inside footprint -> revealed interior
        val pickup = Pickup(id = 1, x = 700f, y = 500f, kind = PickupKind.MEDKIT)
        assertEquals(
            RoofVisibilityResolver.REVEALED_ALPHA,
            RoofVisibilityResolver.targetAlphaFor(zone, 100f, 100f, emptyList(), listOf(pickup)),
            0.001f
        )

        // Distant enemy/pickup -> stays opaque
        val farEnemy = enemy.copy(x = 1200f, y = 1200f)
        val farPickup = pickup.copy(x = 1200f, y = 1200f)
        assertEquals(
            RoofVisibilityResolver.OPAQUE_ALPHA,
            RoofVisibilityResolver.targetAlphaFor(zone, 100f, 100f, listOf(farEnemy), listOf(farPickup)),
            0.001f
        )
    }

    @Test
    fun graphicsPresetsRemainDistinctWithoutSilentDowngrade() {
        val engine = GameEngine()
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        assertEquals(GraphicsPreset.LOW.showShadows, false)
        assertEquals(GraphicsPreset.MEDIUM.showShadows, true)
        assertEquals(GraphicsPreset.HIGH.showSunShafts, true)
        assertTrue(GraphicsPreset.ULTRA.ambientDustCount >= GraphicsPreset.HIGH.ambientDustCount)
        assertTrue(GraphicsPreset.HIGH.ambientDustCount > GraphicsPreset.MEDIUM.ambientDustCount)
    }

    @Test
    fun renderVisualVerificationScreenshotsForEightBiomesAndRoofReveal() {
        val outDir = File("build/visual-verification").apply { mkdirs() }
        val textures = BattlefieldTextureCache.loadForVerification(context, sampleSize = 2)

        val targets = listOf(
            "01_desert_outpost.png" to 0,
            "02_alien_jungle.png" to 15,
            "03_industrial_complex.png" to 30,
            "04_arctic_facility.png" to 45,
            "05_ruined_city.png" to 60,
            "06_secret_lab.png" to 75,
            "07_alien_dominion.png" to 120,
            "08_alien_mothership.png" to 135
        )

        for ((fileName, stageIndex) in targets) {
            val stage = CampaignData.getStage(stageIndex)
            val engine = GameEngine()
            engine.startStage(stage, Difficulty.VETERAN)
            engine.worldScale = 0.72f
            val camX = engine.worldWidth * 0.5f
            val camY = engine.worldHeight * 0.5f
            engine.player.x = camX - 180f
            engine.player.y = camY + 60f
            engine.player.aimAngle = -0.35f

            // Populate crisp combat scene elements so entity contrast is also verified
            engine.enemies.clear()
            engine.enemies.add(EnemyEntity(id = 101, kind = EnemyKind.RIFLEMAN, x = camX + 180f, y = camY - 80f, aimAngle = 2.7f, hp = 60f, maxHp = 60f, fireTimer = 1f))
            engine.enemies.add(EnemyEntity(id = 102, kind = EnemyKind.HEAVY, x = camX + 260f, y = camY + 90f, aimAngle = 3.0f, hp = 120f, maxHp = 120f, fireTimer = 1f))
            engine.enemies.add(EnemyEntity(id = 103, kind = EnemyKind.DRONE, x = camX + 40f, y = camY - 190f, aimAngle = 2.1f, hp = 45f, maxHp = 45f, fireTimer = 1f))
            engine.pickups.clear()
            engine.pickups.add(Pickup(id = 201, x = camX - 60f, y = camY + 140f, kind = PickupKind.MEDKIT))
            engine.pickups.add(Pickup(id = 202, x = camX + 110f, y = camY + 120f, kind = PickupKind.SHIELD))
            engine.scorchDecals.add(ScorchDecal(x = camX + 90f, y = camY - 20f, radius = 48f, emberLife = 2.2f))

            val file = File(outDir, fileName)
            val bmp = renderToPng(engine, textures, GraphicsPreset.ULTRA, file, camX, camY)
            assertTrue("$fileName must be non-empty", file.exists() && file.length() > 15_000L)
            val samples = IntArray(12) { idx ->
                bmp.getPixel((idx * 97 + 60) % bmp.width, (idx * 53 + 40) % bmp.height)
            }
            assertTrue("$fileName rendered too few unique colors (${samples.toSet().size})", samples.toSet().size >= 4)
            bmp.recycle()
        }

        // 09: Contextual roof reveal demo — place player directly inside one eligible FloorZone
        val demoEngine = GameEngine()
        demoEngine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        demoEngine.worldScale = 0.62f
        val eligibleZones = demoEngine.mapFloorZones.filter {
            RoofVisibilityResolver.isRoofEligible(it, demoEngine.currentStage.mapTheme)
        }
        assertTrue("Expected at least one roof-eligible FloorZone on Desert Outpost stage 0", eligibleZones.isNotEmpty())
        val insideZone = eligibleZones.first()
        demoEngine.enemies.clear()
        demoEngine.pickups.clear()
        demoEngine.player.x = insideZone.x + insideZone.w * 0.22f
        demoEngine.player.y = insideZone.y + insideZone.h * 0.55f
        val demoCamX = insideZone.x + insideZone.w * 0.65f
        val demoCamY = insideZone.y + insideZone.h * 0.55f

        val roofFile = File(outDir, "09_roof_reveal_demo.png")
        val roofBmp = renderToPng(demoEngine, textures, GraphicsPreset.ULTRA, roofFile, demoCamX, demoCamY)
        assertTrue("09_roof_reveal_demo.png must be non-empty", roofFile.exists() && roofFile.length() > 15_000L)
        roofBmp.recycle()

        // Render side-by-side opaque comparison with player moved outside all zones
        demoEngine.player.x = 40f
        demoEngine.player.y = 40f
        val opaqueFile = File(outDir, "10_roof_opaque_demo.png")
        val opaqueBmp = renderToPng(demoEngine, textures, GraphicsPreset.ULTRA, opaqueFile, demoCamX, demoCamY)
        assertTrue("10_roof_opaque_demo.png must be non-empty", opaqueFile.exists() && opaqueFile.length() > 15_000L)

        // Ensure pixel difference proves roof actually changed transparency!
        val checkBmp = BitmapFactory.decodeFile(roofFile.absolutePath)
        var diffPixels = 0
        for (y in 0 until 720 step 8) {
            for (x in 0 until 1280 step 8) {
                if (checkBmp.getPixel(x, y) != opaqueBmp.getPixel(x, y)) diffPixels++
            }
        }
        checkBmp.recycle()
        opaqueBmp.recycle()
        assertTrue("Expected contextual roof reveal to visibly change pixels (diffPixels=$diffPixels)", diffPixels > 120)
    }

    private fun renderToPng(
        engine: GameEngine,
        textures: com.example.game.BattlefieldTextures,
        preset: GraphicsPreset,
        outFile: File,
        camX: Float,
        camY: Float
    ): Bitmap {
        val bmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        BattlefieldNativeRenderer.renderVerificationFrame(canvas, 1280, 720, engine, textures, preset, camX, camY)
        FileOutputStream(outFile).use { stream ->
            bmp.compress(Bitmap.CompressFormat.PNG, 92, stream)
        }
        return bmp
    }
}
