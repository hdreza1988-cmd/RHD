package com.example

import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.game.CampaignData
import com.example.game.CampaignPage
import com.example.game.Difficulty
import com.example.game.GameScreen
import com.example.game.GameViewModel
import com.example.ui.CampaignSelectOverlay
import com.example.ui.theme.RhdTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class CampaignChapterCarouselRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `chapter selection page shows tall vertical cards, neighboring preview, statuses, and zero dashboard clutter`() {
        val ch1CompletedStars = (0 until 15).associateWith { 3 }

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                CampaignSelectOverlay(
                    selectedChapterIndex = 0,
                    selectedStage = CampaignData.getStage(0),
                    unlockedGlobalStage = 15, // Chapter 1 completed, Chapter 2 available, Chapter 3 locked
                    stageStars = ch1CompletedStars,
                    difficulty = Difficulty.VETERAN,
                    credits = 500,
                    ownedCount = 3,
                    campaignPage = CampaignPage.CHAPTERS,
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
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Full-screen chapter carousel page displayed
        composeRule.onNodeWithTag("chapter_selection_page").assertIsDisplayed()
        composeRule.onNodeWithTag("chapter_carousel_pager").assertIsDisplayed()

        // Focused chapter 1 card is tall & vertical (height > width) and neighbor chapter 2 is previewed
        val ch1Bounds = composeRule.onNodeWithTag("chapter_item_1").assertIsDisplayed().getUnclippedBoundsInRoot()
        val ch1H = ch1Bounds.bottom - ch1Bounds.top
        val ch1W = ch1Bounds.right - ch1Bounds.left
        assertTrue(
            "Expected tall vertical chapter card (height=$ch1H, width=$ch1W)",
            ch1H > ch1W
        )
        composeRule.onNodeWithTag("chapter_item_2").assertIsDisplayed()

        // Statuses: ch1 COMPLETED, ch2 AVAILABLE
        composeRule.onNodeWithTag("chapter_status_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNode(
            hasParent(hasTestTag("chapter_status_1")) and hasText("COMPLETED"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("chapter_status_2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNode(
            hasParent(hasTestTag("chapter_status_2")) and hasText("AVAILABLE"),
            useUnmergedTree = true
        ).assertIsDisplayed()

        // Clean interface: zero Store, Equipment, or Stage Selection UI on Chapter Selection page
        assertEquals(0, composeRule.onAllNodesWithTag("campaign_store_button").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("campaign_equipment_button").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("campaign_deploy_button").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("stage_selection_page").fetchSemanticsNodes().size)
    }

    @Test
    fun `locked chapter card displays lock emblem and locked status`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                CampaignSelectOverlay(
                    selectedChapterIndex = 1,
                    selectedStage = CampaignData.getStage(15),
                    unlockedGlobalStage = 0, // Only Chapter 1 unlocked; Chapter 2 is locked
                    stageStars = emptyMap(),
                    difficulty = Difficulty.VETERAN,
                    credits = 200,
                    ownedCount = 1,
                    campaignPage = CampaignPage.CHAPTERS,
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
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chapter_item_2").assertIsDisplayed()
        composeRule.onNodeWithTag("chapter_lock_icon_2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNode(
            hasParent(hasTestTag("chapter_status_2")) and hasText("LOCKED"),
            useUnmergedTree = true
        ).assertIsDisplayed()
        composeRule.onNodeWithText("02 / 10", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `swiping carousel navigates chapters without opening stage page`() {
        var lastSelectedChapter = 0
        var openStagesCalls = 0
        var page by mutableStateOf(CampaignPage.CHAPTERS)
        var selectedIdx by mutableIntStateOf(0)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                CampaignSelectOverlay(
                    selectedChapterIndex = selectedIdx,
                    selectedStage = CampaignData.getChapter(selectedIdx).stages.first(),
                    unlockedGlobalStage = 30,
                    stageStars = emptyMap(),
                    difficulty = Difficulty.VETERAN,
                    credits = 200,
                    ownedCount = 1,
                    campaignPage = page,
                    onSelectChapter = {
                        lastSelectedChapter = it
                        selectedIdx = it
                    },
                    onOpenChapterStages = {
                        openStagesCalls += 1
                        selectedIdx = it
                        page = CampaignPage.STAGES
                    },
                    onBackToChapters = { page = CampaignPage.CHAPTERS },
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

        // Controlled low-velocity swipe (~176dp) to advance cleanly by one page (Chapter 1 -> Chapter 2)
        composeRule.onNodeWithTag("chapter_carousel_pager")
            .performTouchInput {
                swipe(
                    start = Offset(width * 0.58f, height * 0.5f),
                    end = Offset(width * 0.36f, height * 0.5f),
                    durationMillis = 650L
                )
            }
        repeat(20) {
            composeRule.mainClock.advanceTimeBy(80L)
        }
        composeRule.waitForIdle()

        assertEquals(1, lastSelectedChapter)
        assertEquals(0, openStagesCalls)
        assertEquals(CampaignPage.CHAPTERS, page)
        composeRule.onNodeWithTag("chapter_selection_page").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("stage_selection_page").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("02 / 10", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `tapping chapter opens standalone stage page without carousel and header or system back returns to same chapter`() {
        var page by mutableStateOf(CampaignPage.CHAPTERS)
        var selectedIdx by mutableIntStateOf(1)
        var homeBackCalls = 0
        var openStagesCalls = 0
        var backToChaptersCalls = 0

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            RhdTheme {
                CampaignSelectOverlay(
                    selectedChapterIndex = selectedIdx,
                    selectedStage = CampaignData.getChapter(selectedIdx).stages.first(),
                    unlockedGlobalStage = 30,
                    stageStars = emptyMap(),
                    difficulty = Difficulty.VETERAN,
                    credits = 200,
                    ownedCount = 1,
                    campaignPage = page,
                    onSelectChapter = { selectedIdx = it },
                    onOpenChapterStages = {
                        openStagesCalls += 1
                        selectedIdx = it
                        page = CampaignPage.STAGES
                    },
                    onBackToChapters = {
                        backToChaptersCalls += 1
                        page = CampaignPage.CHAPTERS
                    },
                    onSelectStage = {},
                    onDeployStage = {},
                    onOpenStore = {},
                    onOpenEquipment = {},
                    onBack = { homeBackCalls += 1 },
                    isAuthenticated = false,
                    isLocalTestMode = true
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.onNodeWithTag("chapter_item_2").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        // Stage Selection page is open with existing controls and ZERO chapter carousel cards
        assertEquals(1, openStagesCalls)
        assertEquals(CampaignPage.STAGES, page)
        composeRule.onNodeWithTag("stage_selection_page").assertIsDisplayed()
        composeRule.onNodeWithTag("campaign_deploy_button").assertIsDisplayed()
        composeRule.onNodeWithTag("campaign_store_button").assertIsDisplayed()
        composeRule.onNodeWithTag("campaign_equipment_button").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("chapter_selection_page").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("chapter_carousel_pager").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("chapter_item_1").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("chapter_item_2").fetchSemanticsNodes().size)

        // Header Back returns to Chapter Selection preserving Chapter 2
        composeRule.onNodeWithTag("campaign_back_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        assertEquals(1, backToChaptersCalls)
        assertEquals(0, homeBackCalls)
        assertEquals(CampaignPage.CHAPTERS, page)
        assertEquals(1, selectedIdx)
        composeRule.onNodeWithTag("chapter_selection_page").assertIsDisplayed()
        composeRule.onNodeWithText("02 / 10", useUnmergedTree = true).assertIsDisplayed()

        // Re-enter Stage Selection and verify Android system Back also returns to Chapter Selection
        composeRule.onNodeWithTag("chapter_item_2").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        assertEquals(CampaignPage.STAGES, page)

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        assertEquals(2, backToChaptersCalls)
        assertEquals(0, homeBackCalls)
        assertEquals(CampaignPage.CHAPTERS, page)
        assertEquals(1, selectedIdx)
        composeRule.onNodeWithText("02 / 10", useUnmergedTree = true).assertIsDisplayed()
    }

    private fun awaitSandboxReady(vm: GameViewModel, timeoutMs: Long = 15_000L) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250))
            if (vm.profileLoaded.value && vm.screen.value == GameScreen.MENU && vm.isPlayUnlocked()) {
                return
            }
            Thread.sleep(25L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        assertTrue(
            "Timed out waiting for sandbox bootstrap. profileLoaded=${vm.profileLoaded.value}, screen=${vm.screen.value}",
            vm.profileLoaded.value && vm.screen.value == GameScreen.MENU && vm.isPlayUnlocked()
        )
    }

    @Test
    fun `viewModel openChapterStages and backToChapterSelection preserve selected chapter and stage`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val store = ViewModelStore()
        val vm = GameViewModel(
            application = app,
            repository = null,
            currentUserId = null,
            isLocalSandboxMode = true
        )
        store.put("carousel_vm", vm)
        try {
            awaitSandboxReady(vm)

            vm.openCampaign()
            assertEquals(GameScreen.CAMPAIGN, vm.screen.value)
            assertEquals(CampaignPage.CHAPTERS, vm.campaignPage.value)

            vm.openChapterStages(3)
            assertEquals(CampaignPage.STAGES, vm.campaignPage.value)
            assertEquals(3, vm.selectedChapterIndex.value)
            assertEquals(3, vm.selectedStage.value.chapterIndex)
            val expectedStageIdx = vm.selectedStage.value.globalIndex

            // Sandbox Stage Override allows selecting any locked stage for testing in debug sandbox mode
            val lockedStage = CampaignData.getChapter(3).stages[4]
            vm.selectStage(lockedStage)
            assertEquals(lockedStage.globalIndex, vm.selectedStage.value.globalIndex)

            vm.backToChapterSelection()
            assertEquals(CampaignPage.CHAPTERS, vm.campaignPage.value)
            assertEquals(3, vm.selectedChapterIndex.value)
            assertEquals(lockedStage.globalIndex, vm.selectedStage.value.globalIndex)

            // Reopening Campaign from Home resets cleanly to Chapter Selection
            vm.openChapterStages(2)
            assertEquals(CampaignPage.STAGES, vm.campaignPage.value)
            vm.openCampaign()
            assertEquals(CampaignPage.CHAPTERS, vm.campaignPage.value)
        } finally {
            store.clear()
        }
    }
}
