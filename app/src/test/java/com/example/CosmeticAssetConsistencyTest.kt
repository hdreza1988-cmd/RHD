package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Looper
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.game.BattlefieldTextureCache
import com.example.game.CampaignData
import com.example.game.Difficulty
import com.example.game.GameEngine
import com.example.game.GameScreen
import com.example.game.GameViewModel
import com.example.game.GraphicsPreset
import com.example.game.MissionType
import com.example.game.WeaponType
import com.example.ui.SandboxCosmeticPreviewOverlay
import com.example.ui.SandboxStageRenderer
import com.example.ui.Stage1GameHud
import com.example.ui.Stage1OperatorRenderer
import com.example.ui.Stage1OperatorSpriteCache
import com.example.ui.Stage1WeaponSpriteCache
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CosmeticAssetConsistencyTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun outDir(): File = File("build/reports/cosmetic_consistency").apply { mkdirs() }

    private fun savePng(bmp: Bitmap, name: String) {
        FileOutputStream(File(outDir(), name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun withSandboxVm(block: (GameViewModel) -> Unit) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val store = androidx.lifecycle.ViewModelStore()
        val vm = GameViewModel(
            application = app,
            repository = null,
            currentUserId = null,
            isLocalSandboxMode = true
        )
        store.put("cosmetic_test_vm", vm)
        try {
            val deadline = System.currentTimeMillis() + 15_000L
            while (System.currentTimeMillis() < deadline) {
                shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(250))
                if (vm.profileLoaded.value && vm.screen.value == GameScreen.MENU && vm.isPlayUnlocked()) {
                    break
                }
                Thread.sleep(25L)
            }
            assertTrue(
                "Timed out waiting for sandbox VM: profileLoaded=${vm.profileLoaded.value}, screen=${vm.screen.value}",
                vm.profileLoaded.value && vm.screen.value == GameScreen.MENU && vm.isPlayUnlocked()
            )
            block(vm)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `all 15 weapons have unique stable cosmeticAssetId and exact shared backing sprite`() {
        val weapons = WeaponType.entries
        assertEquals(15, weapons.size)

        val seenIds = mutableSetOf<String>()
        val operatorBundle = Stage1OperatorSpriteCache.getOrBuild()

        for (weapon in weapons) {
            assertTrue("cosmeticAssetId must not be blank for $weapon", weapon.cosmeticAssetId.isNotBlank())
            assertTrue("cosmeticAssetId must be unique: ${weapon.cosmeticAssetId}", seenIds.add(weapon.cosmeticAssetId))
            assertEquals(weapon, WeaponType.fromCosmeticAssetId(weapon.cosmeticAssetId))

            val catalogLayer = Stage1WeaponSpriteCache.sharedLayer(weapon)
            val heldLayer = operatorBundle.weapons[weapon]
            assertNotNull("Operator bundle must contain $weapon", heldLayer)
            assertSame(
                "Catalog and in-game held-item sprite must share the exact same Bitmap for $weapon",
                catalogLayer.bitmap,
                heldLayer!!.bitmap
            )
            assertFalse("Shared sprite bitmap must not be recycled", catalogLayer.bitmap.isRecycled)

            val sharedImg = Stage1WeaponSpriteCache.sharedImageBitmapByAssetId(weapon.cosmeticAssetId)
            assertNotNull("Shared ImageBitmap must resolve by cosmeticAssetId", sharedImg)
            assertEquals(catalogLayer.bitmap.width, sharedImg!!.width)
            assertEquals(catalogLayer.bitmap.height, sharedImg.height)
        }

        // Clearing operator cache must keep shared weapon bitmaps intact for Compose catalog tiles
        Stage1OperatorSpriteCache.clearCache()
        for (weapon in weapons) {
            assertFalse(
                "Shared weapon sprite must survive clearCache(): $weapon",
                Stage1WeaponSpriteCache.sharedLayer(weapon).bitmap.isRecycled
            )
        }
        val rebuiltBundle = Stage1OperatorSpriteCache.getOrBuild()
        for (weapon in weapons) {
            assertSame(
                Stage1WeaponSpriteCache.sharedLayer(weapon).bitmap,
                rebuiltBundle.weapons[weapon]?.bitmap
            )
        }
        assertNull(WeaponType.fromCosmeticAssetId("nonexistent_asset"))
    }

    @Test
    fun `sandbox cosmetic preview unlocks all 15 items freely without altering progression combat stats zoom or collision`() {
        withSandboxVm { vm ->
            val initialCredits = vm.engine.armoryState.credits
            val initialUnlocked = vm.engine.armoryState.unlockedWeapons.toSet()
            val initialEquipped = vm.engine.armoryState.equippedWeapon
            assertEquals(WeaponType.PISTOL, initialEquipped)
            assertFalse(WeaponType.RPG7.name in initialUnlocked)
            assertFalse(WeaponType.MINIGUN.name in initialUnlocked)
            assertFalse(WeaponType.BARRETT_M82.name in initialUnlocked)

            val baseDamage = vm.engine.armoryState.effectiveDamage(initialEquipped)
            val baseMag = vm.engine.armoryState.effectiveMagSize(initialEquipped)
            val baseReload = vm.engine.armoryState.effectiveReloadTime(initialEquipped)
            val baseFireInterval = vm.engine.armoryState.effectiveFireInterval(initialEquipped)

            vm.deployStage(CampaignData.getStage(0))
            assertEquals(GameScreen.PLAYING, vm.screen.value)
            assertTrue(vm.engine.canUseSandboxCosmeticPreview())
            assertEquals(1.38f, vm.engine.stageCameraZoomMultiplier(), 0.0001f)
            assertEquals(26f, vm.engine.player.radius, 0.0001f)

            for (weapon in WeaponType.entries) {
                vm.selectSandboxCosmeticWeapon(weapon)
                assertEquals(weapon, vm.engine.resolvedHeldWeaponVisual())
                assertEquals(weapon, vm.hud.value.activeHeldVisualWeapon)
                assertEquals(weapon.cosmeticAssetId, vm.hud.value.activeCosmeticAssetId)

                // Progression, credits, campaign unlocks, combat weapon, stats, zoom & collision stay untouched
                assertEquals(initialCredits, vm.engine.armoryState.credits)
                assertEquals(initialUnlocked, vm.engine.armoryState.unlockedWeapons)
                assertEquals(initialEquipped, vm.engine.armoryState.equippedWeapon)
                assertEquals(initialEquipped, vm.engine.player.weapon)
                assertEquals(baseDamage, vm.engine.armoryState.effectiveDamage(initialEquipped), 0.0001f)
                assertEquals(baseMag, vm.engine.armoryState.effectiveMagSize(initialEquipped))
                assertEquals(baseReload, vm.engine.armoryState.effectiveReloadTime(initialEquipped), 0.0001f)
                assertEquals(baseFireInterval, vm.engine.armoryState.effectiveFireInterval(initialEquipped), 0.0001f)
                assertEquals(1.38f, vm.engine.stageCameraZoomMultiplier(), 0.0001f)
                assertEquals(26f, vm.engine.player.radius, 0.0001f)
            }

            // Resetting returns to equipped weapon cleanly
            vm.selectSandboxCosmeticWeapon(null)
            assertNull(vm.hud.value.cosmeticPreviewWeapon)
            assertEquals(initialEquipped, vm.engine.resolvedHeldWeaponVisual())

            // Opening cosmetic overlay pauses movement & firing inputs; closing restores them
            val playerXBefore = vm.engine.player.x
            vm.openCosmeticPreview()
            assertTrue(vm.isCosmeticPreviewOpen.value)
            vm.updateMoveStick(1f, 0f)
            vm.setFiring(true)
            repeat(10) { vm.tickFrame(0.05f) }
            assertEquals(playerXBefore, vm.engine.player.x, 0.0001f)
            assertEquals(0f, vm.engine.moveInputX, 0.0001f)
            assertFalse(vm.engine.isFiringInput)

            vm.closeCosmeticPreview()
            assertFalse(vm.isCosmeticPreviewOpen.value)
            vm.updateMoveStick(1f, 0f)
            vm.tickFrame(0.05f)
            assertTrue("Movement resumes after closing cosmetic preview", vm.engine.player.x > playerXBefore)
        }

        // Non-Sandbox stages preserve normal unlock restrictions and disallow cosmetic override
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        val nonSandboxStage = CampaignData.getStage(0).copy(
            missionType = MissionType.ELIMINATION
        )
        engine.startStage(nonSandboxStage, Difficulty.VETERAN)
        assertFalse(engine.canUseSandboxCosmeticPreview())
        engine.setSandboxCosmeticWeapon(WeaponType.MINIGUN)
        assertNull(engine.sandboxCosmeticWeapon)
        assertEquals(engine.player.weapon, engine.resolvedHeldWeaponVisual())
        assertNull(engine.buildHudSnapshot().cosmeticPreviewWeapon)
    }

    @Test
    fun `hud shows sandbox cosmetic button with 48dp touch target only in sandbox mode`() {
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        val sandboxHud = engine.buildHudSnapshot()
        var openedCount = 0

        composeRule.setContent {
            RhdTheme {
                var isSandbox by remember { mutableStateOf(true) }
                val activeHud = if (isSandbox) sandboxHud else sandboxHud.copy(missionType = MissionType.ELIMINATION)
                Stage1GameHud(
                    hud = activeHud,
                    graphicsPreset = GraphicsPreset.HIGH,
                    onPause = { isSandbox = false },
                    onOpenCosmeticPreview = { openedCount++ }
                )
            }
        }
        composeRule.waitForIdle()

        val cosmeticBtn = composeRule.onNodeWithTag("hud_sandbox_cosmetic_button", useUnmergedTree = true)
        cosmeticBtn.assertIsDisplayed()
        cosmeticBtn.assertWidthIsAtLeast(48.dp)
        cosmeticBtn.assertHeightIsAtLeast(48.dp)
        cosmeticBtn.performClick()
        assertEquals(1, openedCount)

        // Switching to non-Sandbox mission hides the Sandbox cosmetic button
        composeRule.onNodeWithTag("hud_pause_button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithTag("hud_sandbox_cosmetic_button", useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun `tap all 15 catalog cards individually verify selection asset change scrolling and inspection screenshot capture`() {
        var previewWeapon by mutableStateOf<WeaponType?>(null)
        var closeCalls = 0
        var hostView: View? = null

        composeRule.setContent {
            hostView = LocalView.current
            RhdTheme {
                SandboxCosmeticPreviewOverlay(
                    equippedWeapon = WeaponType.PISTOL,
                    previewWeapon = previewWeapon,
                    graphicsPreset = GraphicsPreset.HIGH,
                    onSelectWeapon = { previewWeapon = it },
                    onClose = { closeCalls++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sandbox_cosmetic_overlay", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("cosmetic_comparison_panel", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("cosmetic_catalog_list", useUnmergedTree = true).assertIsDisplayed()

        // Tap and verify ALL 15 catalog entry cards individually
        val allWeapons = WeaponType.entries
        assertEquals(15, allWeapons.size)

        for ((index, weapon) in allWeapons.withIndex()) {
            composeRule.onNodeWithTag("cosmetic_catalog_list", useUnmergedTree = true)
                .performScrollToKey(weapon.cosmeticAssetId)
            composeRule.waitForIdle()

            val cardNode = composeRule.onNodeWithTag("cosmetic_item_${weapon.cosmeticAssetId}", useUnmergedTree = true)
            cardNode.assertIsDisplayed()
            cardNode.performClick()
            composeRule.waitForIdle()

            assertEquals("Card $index (${weapon.displayName}) must be selected immediately", weapon, previewWeapon)
            composeRule.onNodeWithTag("cosmetic_active_weapon_name", useUnmergedTree = true)
                .assertTextEquals(weapon.displayName)
            composeRule.onNodeWithTag("cosmetic_active_asset_id", useUnmergedTree = true)
                .assertTextEquals(weapon.cosmeticAssetId)
        }

        // Capture inspection screenshots for selected previews (e.g. M4A1 and last card MINIGUN)
        composeRule.onNodeWithTag("cosmetic_catalog_list", useUnmergedTree = true)
            .performScrollToKey(WeaponType.M4A1.cosmeticAssetId)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cosmetic_item_${WeaponType.M4A1.cosmeticAssetId}", useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            val view = hostView!!
            val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            savePng(bmp, "comparison_overlay_m4a1.png")
            bmp.recycle()
        }

        // Scroll to and select the very last card (MINIGUN)
        val lastWeapon = allWeapons.last()
        composeRule.onNodeWithTag("cosmetic_catalog_list", useUnmergedTree = true)
            .performScrollToKey(lastWeapon.cosmeticAssetId)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cosmetic_item_${lastWeapon.cosmeticAssetId}", useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()
        assertEquals(lastWeapon, previewWeapon)

        composeRule.runOnIdle {
            val view = hostView!!
            val bmp = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            savePng(bmp, "comparison_overlay_minigun.png")
            bmp.recycle()
        }

        // Close button invokes callback
        composeRule.onNodeWithTag("cosmetic_close_button", useUnmergedTree = true).performClick()
        assertEquals(1, closeCalls)
    }

    @Test
    fun `renders all 15 catalog sprites beside in-game held operator and 1_38x sandbox frame`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tex = BattlefieldTextureCache.getOrLoad(context)
        val weapons = WeaponType.entries

        // 1. All 15 entries: Catalog Thumbnail Asset beside In-Game Top-Down Operator
        val cols = 3
        val rows = 5
        val cellW = 460
        val cellH = 210
        val sheet = Bitmap.createBitmap(cols * cellW, rows * cellH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xFF0E1318.toInt())

        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF141B22.toInt() }
        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F1418.toInt() }
        val sandTilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCDB48D.toInt() }
        val slateTilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1F2730.toInt() }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF2E3B4A.toInt()
            strokeWidth = 2f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF1F5F9.toInt()
            textSize = 18f
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF94A3B8.toInt()
            textSize = 13f
        }
        val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        weapons.forEachIndexed { idx, weapon ->
            val col = idx % cols
            val row = idx / cols
            val ox = col * cellW + 10f
            val oy = row * cellH + 10f
            val cw = cellW - 20f
            val ch = cellH - 20f

            val cardRect = RectF(ox, oy, ox + cw, oy + ch)
            canvas.drawRoundRect(cardRect, 12f, 12f, cardBgPaint)
            canvas.drawRoundRect(cardRect, 12f, 12f, borderPaint)

            canvas.drawText(weapon.displayName, ox + 14f, oy + 26f, titlePaint)
            canvas.drawText(weapon.cosmeticAssetId, ox + 14f, oy + 44f, subPaint)

            // Left half: Catalog shared bitmap (identical aspect fit to WeaponBlueprintIcon)
            val leftRect = RectF(ox + 14f, oy + 56f, ox + cw * 0.48f, oy + ch - 14f)
            canvas.drawRoundRect(leftRect, 8f, 8f, tilePaint)
            canvas.drawRoundRect(leftRect, 8f, 8f, borderPaint)

            val sharedLayer = Stage1WeaponSpriteCache.sharedLayer(weapon)
            val aspect = (sharedLayer.worldWidth / sharedLayer.worldHeight.coerceAtLeast(1f)).coerceAtLeast(0.5f)
            val fitScale = min((leftRect.width() * 0.84f) / aspect, leftRect.height() * 0.62f)
            val drawW = aspect * fitScale
            val drawH = fitScale
            val dst = RectF(
                leftRect.centerX() - drawW * 0.5f,
                leftRect.centerY() - drawH * 0.5f,
                leftRect.centerX() + drawW * 0.5f,
                leftRect.centerY() + drawH * 0.5f
            )
            val src = Rect(0, 0, sharedLayer.bitmap.width, sharedLayer.bitmap.height)
            canvas.drawBitmap(sharedLayer.bitmap, src, dst, spritePaint)

            // Right half: In-game top-down operator holding that exact cosmetic asset
            val rightRect = RectF(ox + cw * 0.52f, oy + 56f, ox + cw - 14f, oy + ch - 14f)
            canvas.save()
            canvas.clipRect(rightRect)
            canvas.drawRect(rightRect.left, rightRect.top, rightRect.centerX(), rightRect.bottom, sandTilePaint)
            canvas.drawRect(rightRect.centerX(), rightRect.top, rightRect.right, rightRect.bottom, slateTilePaint)
            Stage1OperatorRenderer.drawCosmeticOperatorPreview(
                canvas = canvas,
                weapon = weapon,
                centerX = rightRect.centerX(),
                centerY = rightRect.centerY(),
                visualScale = 1.65f,
                aimAngleRad = if (idx % 2 == 0) 0f else (-PI / 8.0).toFloat(),
                bodyAngleRad = if (idx % 2 == 0) 0f else (-PI / 8.0).toFloat(),
                graphicsPreset = GraphicsPreset.HIGH
            )
            canvas.restore()
            canvas.drawRoundRect(rightRect, 8f, 8f, borderPaint)
        }

        savePng(sheet, "all_15_catalog_vs_held.png")
        sheet.recycle()

        // 2. Full 1280x720 1.38x Sandbox gameplay frame with cosmetic override (RPG7 over PISTOL)
        val engine = GameEngine()
        engine.updateViewport(1280f, 720f, 2f)
        engine.startStage(CampaignData.getStage(0), Difficulty.VETERAN)
        engine.setSandboxCosmeticWeapon(WeaponType.RPG7)
        assertEquals(WeaponType.PISTOL, engine.player.weapon)
        assertEquals(WeaponType.RPG7, engine.resolvedHeldWeaponVisual())
        assertEquals(1.38f, engine.stageCameraZoomMultiplier(), 0.0001f)
        Stage1OperatorRenderer.resetVisualMotion()

        val w = 1280
        val h = 720
        val gameplayBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val gCanvas = Canvas(gameplayBmp)
        val gLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 20f
        }
        val scale = engine.worldScale.coerceAtLeast(0.1f)
        val camX = engine.cameraX
        val camY = engine.cameraY
        val halfW = (w * 0.5f) / scale
        val halfH = (h * 0.5f) / scale

        gCanvas.drawColor(0xFF0E1115.toInt())
        gCanvas.save()
        gCanvas.translate(w * 0.5f, h * 0.5f)
        gCanvas.scale(scale, scale)
        gCanvas.translate(-camX, -camY)
        SandboxStageRenderer.drawWorldTerrainLayer(
            c = gCanvas,
            context = context,
            engine = engine,
            tex = tex,
            preset = GraphicsPreset.HIGH,
            labelPaint = gLabelPaint,
            viewL = camX - halfW,
            viewT = camY - halfH,
            viewR = camX + halfW,
            viewB = camY + halfH
        )
        Stage1OperatorRenderer.drawOperatorPlayer(gCanvas, engine, 0f, GraphicsPreset.HIGH)
        SandboxStageRenderer.drawWorldBorderLayer(gCanvas, context, engine, tex, GraphicsPreset.HIGH)
        gCanvas.restore()

        val hudTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            setShadowLayer(3f, 1f, 1f, 0xCC000000.toInt())
        }
        gCanvas.drawText(
            "SANDBOX 1.38x ZOOM • EQUIPPED=${engine.player.weapon.displayName} • COSMETIC PREVIEW=${engine.resolvedHeldWeaponVisual().displayName}",
            24f,
            34f,
            hudTagPaint
        )
        savePng(gameplayBmp, "sandbox_gameplay_zoom_preview.png")
        gameplayBmp.recycle()
    }
}
