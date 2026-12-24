package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.game.CampaignData
import com.example.game.CampaignPage
import com.example.game.Difficulty
import com.example.game.StageSpec
import com.example.ui.CampaignSelectOverlay
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class StageHexNetworkRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `all 15 hexagonal stages render in staggered snake honeycomb without clipping or overlapping briefing dock`() {
        val stars = mapOf(0 to 3, 1 to 2, 2 to 1)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                CampaignSelectOverlay(
                    selectedChapterIndex = 0,
                    selectedStage = CampaignData.getStage(0),
                    unlockedGlobalStage = 4, // 01-03 completed, 04 unlocked, 05 frontier boss L1, 06-15 locked
                    stageStars = stars,
                    difficulty = Difficulty.VETERAN,
                    credits = 300,
                    ownedCount = 2,
                    campaignPage = CampaignPage.STAGES,
                    onSelectChapter = {},
                    onSelectStage = {},
                    onDeployStage = {},
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onBack = {},
                    isAuthenticated = false,
                    isLocalTestMode = true
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        val gridBounds = composeRule.onNodeWithTag("stage_grid").assertIsDisplayed().getUnclippedBoundsInRoot()
        val dockBounds = composeRule.onNodeWithTag("mission_briefing_dock").assertIsDisplayed().getUnclippedBoundsInRoot()

        val bounds = (1..15).map { s ->
            val b = composeRule.onNodeWithTag("stage_tile_1_$s").assertIsDisplayed().getUnclippedBoundsInRoot()
            // Every hexagon fits cleanly inside stage_grid and strictly above MissionBriefingDock
            assertTrue("Stage $s bottom (${b.bottom}) overlaps dock top (${dockBounds.top})", b.bottom <= dockBounds.top)
            assertTrue("Stage $s top (${b.top}) above grid top (${gridBounds.top})", b.top >= gridBounds.top)
            b
        }

        fun centerX(idx: Int) = (bounds[idx].left + bounds[idx].right).value / 2f
        fun centerY(idx: Int) = (bounds[idx].top + bounds[idx].bottom).value / 2f

        // Row 1 (01..05): left-to-right strictly increasing X
        for (i in 0 until 4) {
            assertTrue("Row 1 should increase L->R: stage ${i + 1} vs ${i + 2}", centerX(i) < centerX(i + 1))
        }
        // Row 2 (06..10): right-to-left strictly decreasing X
        for (i in 5 until 9) {
            assertTrue("Row 2 should flow R->L: stage ${i + 1} vs ${i + 2}", centerX(i) > centerX(i + 1))
        }
        // Row 3 (11..15): left-to-right strictly increasing X
        for (i in 10 until 14) {
            assertTrue("Row 3 should increase L->R: stage ${i + 1} vs ${i + 2}", centerX(i) < centerX(i + 1))
        }

        // Row 2 must be staggered horizontally relative to Row 1 and Row 3 (true honeycomb)
        assertTrue(
            "Expected Row 2 stage 10 X (${centerX(9)}) staggered right of Row 1 stage 01 X (${centerX(0)})",
            centerX(9) > centerX(0) + 10f
        )
        assertTrue(
            "Expected Row 2 stage 06 X (${centerX(5)}) staggered right of Row 1 stage 05 X (${centerX(4)})",
            centerX(5) > centerX(4) + 10f
        )

        // Vertical separation: Row 1 < Row 2 < Row 3 with zero overlap
        assertTrue("Row 1 bottom overlaps Row 2 top", bounds[0].bottom <= bounds[9].top)
        assertTrue("Row 2 bottom overlaps Row 3 top", bounds[9].bottom <= bounds[10].top)
        assertTrue("Row 1 Y != Row 2 Y", centerY(0) < centerY(5))
        assertTrue("Row 2 Y != Row 3 Y", centerY(5) < centerY(10))

        // No chapter carousel cards leak onto Stage Selection page
        assertEquals(0, composeRule.onAllNodesWithTag("chapter_selection_page").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("chapter_carousel_pager").fetchSemanticsNodes().size)
    }

    @Test
    fun `hexagonal nodes display selected, frontier, completed, boss, and locked states distinctly`() {
        val stars = mapOf(0 to 3, 1 to 2, 2 to 1, 3 to 3)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                CampaignSelectOverlay(
                    selectedChapterIndex = 0,
                    selectedStage = CampaignData.getStage(1), // Stage 02 manually selected
                    unlockedGlobalStage = 4, // Stage 05 (Boss L1) is progression frontier
                    stageStars = stars,
                    difficulty = Difficulty.VETERAN,
                    credits = 300,
                    ownedCount = 2,
                    campaignPage = CampaignPage.STAGES,
                    onSelectChapter = {},
                    onSelectStage = {},
                    onDeployStage = {},
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onBack = {},
                    isAuthenticated = true,
                    isLocalTestMode = false
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        // Selected stage 02 is distinct from frontier stage 05
        composeRule.onNodeWithTag("stage_selected_1_2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("stage_frontier_1_5", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("stage_selected_1_5", useUnmergedTree = true).fetchSemanticsNodes().size)

        // Mission briefing dock displays the mission type badge
        composeRule.onNodeWithTag("mission_type_chip", useUnmergedTree = true).assertIsDisplayed()

        // Completed markers for 01..04
        for (s in 1..4) {
            composeRule.onNodeWithTag("stage_completed_1_$s", useUnmergedTree = true).assertIsDisplayed()
        }

        // Boss markers for S05 (L1), S10 (L2), S15 (B3)
        composeRule.onNodeWithTag("stage_boss_1_5", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("stage_boss_1_10", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("stage_boss_1_15", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("B3", useUnmergedTree = true).assertIsDisplayed()

        // Locked stages 06..15 disabled & show lock icons
        for (s in 6..15) {
            composeRule.onNodeWithTag("stage_tile_1_$s").assertIsNotEnabled()
            composeRule.onNodeWithTag("stage_lock_1_$s", useUnmergedTree = true).assertIsDisplayed()
        }
    }

    @Test
    fun `tapping locked stage does nothing, selecting unlocked updates briefing and deploy, and back preserves chapter`() {
        var page by mutableStateOf(CampaignPage.STAGES)
        var selectedChapter by mutableIntStateOf(1)
        var selectedStage by mutableStateOf(CampaignData.getChapter(1).stages[0])
        var deployedStage: StageSpec? = null
        var backToChaptersCalls = 0
        val unlockedGlobal = 18 // Chapter 2: stages 01..04 unlocked (global 15..18), 05..15 locked

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                CampaignSelectOverlay(
                    selectedChapterIndex = selectedChapter,
                    selectedStage = selectedStage,
                    unlockedGlobalStage = unlockedGlobal,
                    stageStars = mapOf(15 to 3),
                    difficulty = Difficulty.VETERAN,
                    credits = 450,
                    ownedCount = 3,
                    campaignPage = page,
                    onSelectChapter = { selectedChapter = it },
                    onOpenChapterStages = {
                        selectedChapter = it
                        page = CampaignPage.STAGES
                    },
                    onBackToChapters = {
                        backToChaptersCalls += 1
                        page = CampaignPage.CHAPTERS
                    },
                    onSelectStage = { selectedStage = it },
                    onDeployStage = { deployedStage = it },
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onBack = {},
                    isAuthenticated = true,
                    isLocalTestMode = false
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        // Initial briefing shows Chapter 2 Stage 01
        composeRule.onNodeWithText("CH 02 • STAGE 01", useUnmergedTree = true).assertIsDisplayed()

        // Tapping locked stage 06 must NOT change selection
        composeRule.onNodeWithTag("stage_tile_2_6").assertIsNotEnabled().performClick()
        composeRule.mainClock.advanceTimeBy(200L)
        assertEquals(CampaignData.getChapter(1).stages[0].globalIndex, selectedStage.globalIndex)
        composeRule.onNodeWithText("CH 02 • STAGE 01", useUnmergedTree = true).assertIsDisplayed()

        // Tapping unlocked stage 03 selects it and updates MissionBriefingDock immediately
        composeRule.onNodeWithTag("stage_tile_2_3").performClick()
        composeRule.mainClock.advanceTimeBy(250L)
        composeRule.waitForIdle()
        assertEquals(CampaignData.getChapter(1).stages[2].globalIndex, selectedStage.globalIndex)
        composeRule.onNodeWithText("CH 02 • STAGE 03", useUnmergedTree = true).assertIsDisplayed()

        // Deploy launches exact selected stage
        composeRule.onNodeWithTag("campaign_deploy_button").assertIsDisplayed().performClick()
        assertEquals(CampaignData.getChapter(1).stages[2].globalIndex, deployedStage?.globalIndex)

        // Back button returns to Chapter Selection preserving Chapter 2
        composeRule.onNodeWithTag("campaign_back_button").performClick()
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        assertEquals(1, backToChaptersCalls)
        assertEquals(CampaignPage.CHAPTERS, page)
        assertEquals(1, selectedChapter)
        composeRule.onNodeWithTag("chapter_selection_page").assertIsDisplayed()
        composeRule.onNodeWithText("02 / 10", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w640dp-h360dp-land")
    fun `compact landscape layout fits all 15 hexagonal nodes and briefing dock without clipping`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                CampaignSelectOverlay(
                    selectedChapterIndex = 0,
                    selectedStage = CampaignData.getStage(0),
                    unlockedGlobalStage = 14, // All 15 stages unlocked for full visual density test
                    stageStars = (0 until 14).associateWith { 2 },
                    difficulty = Difficulty.VETERAN,
                    credits = 200,
                    ownedCount = 1,
                    campaignPage = CampaignPage.STAGES,
                    onSelectChapter = {},
                    onSelectStage = {},
                    onDeployStage = {},
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onBack = {},
                    isAuthenticated = false,
                    isLocalTestMode = true
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()

        val dockBounds = composeRule.onNodeWithTag("mission_briefing_dock").assertIsDisplayed().getUnclippedBoundsInRoot()
        for (s in 1..15) {
            val b = composeRule.onNodeWithTag("stage_tile_1_$s").assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue("Compact stage $s bottom (${b.bottom}) overlaps dock top (${dockBounds.top})", b.bottom <= dockBounds.top)
        }
    }
}
