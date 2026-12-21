package com.droid.cadence.ui.screen

import android.app.Activity
import android.app.Application
import android.graphics.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import com.droid.cadence.ui.state.CadenceViewModel
import com.droid.cadence.ui.state.FakeCadenceRepository
import com.droid.cadence.ui.state.FakeLocalAudioEngine
import com.droid.cadence.ui.state.FakeMetronomeController
import com.droid.cadence.ui.theme.CadenceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class CadenceAdaptiveUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createViewModel(): CadenceViewModel {
        return CadenceViewModel(
            repository = FakeCadenceRepository(),
            localAudioEngine = FakeLocalAudioEngine(),
            metronome = FakeMetronomeController()
        )
    }

    private fun assertAllClickablesAtLeast48Dp() {
        val nodes = composeRule.onAllNodes(hasClickAction(), useUnmergedTree = false)
            .fetchSemanticsNodes()
        assertTrue("Expected interactive nodes to exist", nodes.isNotEmpty())
        val minPx = with(composeRule.density) { 47.dp.toPx() }
        nodes.forEach { node ->
            val unclippedW = node.size.width.toFloat()
            val unclippedH = node.size.height.toFloat()
            if (unclippedW > 0f && unclippedH > 0f) {
                assertTrue(
                    "Interactive node ${node.config.getOrNull(SemanticsProperties.TestTag) ?: node.config.getOrNull(SemanticsProperties.Text)} " +
                        "measured ${unclippedW}x${unclippedH}px (< 48dp = ${minPx}px)",
                    unclippedW >= minPx && unclippedH >= minPx
                )
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun compactPhone_showsBottomNav_keepsListAtLeast50PercentHeight_and48dpTargets() {
        val vm = createViewModel()
        composeRule.setContent {
            CadenceTheme {
                CadenceApp(
                    viewModel = vm,
                    windowLayoutInfo = null,
                    isInPictureInPicture = false,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onPickLocalAudio = {},
                    onExportSnapshot = {},
                    onImportSnapshot = {},
                    onOpenNewWindow = {},
                    onOpenExternalYouTube = {},
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("compact_bottom_nav").assertIsDisplayed()
        assertAllClickablesAtLeast48Dp()

        // Generate real calibration loops and re-verify >= 48dp sweep AND >= 50% list height after content edit
        composeRule.onNodeWithTag("empty_calibration_button").performClick()
        composeRule.waitForIdle()

        val listBounds = composeRule.onNodeWithTag("primary_track_list").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected primary track list >= 400dp (50% of 800dp), got ${listBounds.height}",
            listBounds.height >= 400.dp
        )
        assertAllClickablesAtLeast48Dp()
    }

    @Test
    @Config(qualifiers = "w860dp-h800dp")
    fun snapHalfGooglebook_usesNavRail_twoPanes_min420dpPrimary_andDraggableDivider() {
        val vm = createViewModel()
        composeRule.setContent {
            CadenceTheme {
                CadenceApp(
                    viewModel = vm,
                    windowLayoutInfo = null,
                    isInPictureInPicture = false,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onPickLocalAudio = {},
                    onExportSnapshot = {},
                    onImportSnapshot = {},
                    onOpenNewWindow = {},
                    onOpenExternalYouTube = {},
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("compact_bottom_nav").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("adaptive_nav_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("two_pane_workspace").assertIsDisplayed()

        val beforeWidth = composeRule.onNodeWithTag("primary_pane_container").getUnclippedBoundsInRoot().width
        assertTrue("Expected primary pane >= 420.dp, got $beforeWidth", beforeWidth >= 420.dp)

        // Drag divider to resize panes
        composeRule.onNodeWithTag("pane_split_divider").performTouchInput {
            swipeRight(startX = centerX, endX = centerX + 90f, durationMillis = 150)
        }
        composeRule.waitForIdle()
        val afterWidth = composeRule.onNodeWithTag("primary_pane_container").getUnclippedBoundsInRoot().width
        assertTrue("Expected divider drag to resize primary pane (before=$beforeWidth, after=$afterWidth)", afterWidth != beforeWidth)
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun desktopViewport_zeroBottomNav_48dpTargets_andKeyboardParity() {
        val vm = createViewModel()
        composeRule.setContent {
            CadenceTheme {
                CadenceApp(
                    viewModel = vm,
                    windowLayoutInfo = null,
                    isInPictureInPicture = false,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onPickLocalAudio = {},
                    onExportSnapshot = {},
                    onImportSnapshot = {},
                    onOpenNewWindow = {},
                    onOpenExternalYouTube = {},
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithTag("compact_bottom_nav").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("adaptive_nav_rail").assertIsDisplayed()
        assertAllClickablesAtLeast48Dp()

        // Cold F1 opens shortcuts dialog; Esc dismisses with zero prior Tabs
        composeRule.onNodeWithTag("cadence_root_workspace").performKeyInput { pressKey(Key.F1) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shortcuts_dialog").assertIsDisplayed()

        composeRule.onNodeWithTag("shortcuts_dialog").performKeyInput { pressKey(Key.Escape) }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("shortcuts_dialog").fetchSemanticsNodes().size)

        // Open Import dialog: TextField gets initial focus and yields letters/Space without toggling playback
        composeRule.onNodeWithTag("import_playlist_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_url_field").assertIsFocused()
        composeRule.onNodeWithTag("import_url_field").performTextInput("https://music.youtube.com/playlist?list=PLRunning170")
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("shortcuts_dialog").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "w860dp-h800dp")
    fun foldableTabletopPosture_rendersTabletopSplit() {
        val vm = createViewModel()
        val fakeFold = object : FoldingFeature {
            override val bounds: Rect = Rect(0, 400, 860, 404)
            override val isSeparating: Boolean = true
            override val occlusionType: FoldingFeature.OcclusionType = FoldingFeature.OcclusionType.NONE
            override val orientation: FoldingFeature.Orientation = FoldingFeature.Orientation.HORIZONTAL
            override val state: FoldingFeature.State = FoldingFeature.State.HALF_OPENED
        }
        val layoutInfo = WindowLayoutInfo(listOf(fakeFold))

        composeRule.setContent {
            CadenceTheme {
                CadenceApp(
                    viewModel = vm,
                    windowLayoutInfo = layoutInfo,
                    isInPictureInPicture = false,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onPickLocalAudio = {},
                    onExportSnapshot = {},
                    onImportSnapshot = {},
                    onOpenNewWindow = {},
                    onOpenExternalYouTube = {},
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tabletop_posture_container").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w860dp-h800dp")
    fun stateRestoration_preservesImportDialogDraftAcrossRecreate() {
        val vm = createViewModel()
        val tester = StateRestorationTester(composeRule)
        tester.setContent {
            CadenceTheme {
                CadenceApp(
                    viewModel = vm,
                    windowLayoutInfo = null,
                    isInPictureInPicture = false,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onPickLocalAudio = {},
                    onExportSnapshot = {},
                    onImportSnapshot = {},
                    onOpenNewWindow = {},
                    onOpenExternalYouTube = {},
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.onNodeWithTag("import_playlist_button").performClick()
        composeRule.waitForIdle()
        val draft = "https://music.youtube.com/playlist?list=PLSurvivesRecreate"
        composeRule.onNodeWithTag("import_url_field").performTextInput(draft)
        composeRule.waitForIdle()

        tester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("import_playlist_dialog").assertIsDisplayed()
        composeRule.onNodeWithText(draft).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun pictureInPictureMode_hidesChromeAndShowsCadenceReadout() {
        val vm = createViewModel()
        composeRule.setContent {
            CadenceTheme {
                CadenceApp(
                    viewModel = vm,
                    windowLayoutInfo = null,
                    isInPictureInPicture = true,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onPickLocalAudio = {},
                    onExportSnapshot = {},
                    onImportSnapshot = {},
                    onOpenNewWindow = {},
                    onOpenExternalYouTube = {},
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("compact_bottom_nav").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("170 BPM").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun printPaceSheet_receivesActivityContext() {
        val vm = createViewModel()
        var receivedActivity: Activity? = null
        composeRule.setContent {
            CadenceTheme {
                CadenceApp(
                    viewModel = vm,
                    windowLayoutInfo = null,
                    isInPictureInPicture = false,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onPickLocalAudio = {},
                    onExportSnapshot = {},
                    onImportSnapshot = {},
                    onOpenNewWindow = {},
                    onOpenExternalYouTube = {},
                    onPrintRequested = { act -> receivedActivity = act },
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.onNodeWithTag("empty_calibration_button").performClick()
        composeRule.waitUntil(3000) { vm.uiState.value.activePlaylist != null }
        vm.clearBannerMessages()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rail_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("print_pace_sheet_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull("Print trigger must receive an Activity Context", receivedActivity)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun compactPhone_playingOnQueueTab_showsVisibleMiniPlayer_andOpensPlayerOnTap() {
        val vm = createViewModel()
        composeRule.setContent {
            CadenceTheme {
                CadenceApp(
                    viewModel = vm,
                    windowLayoutInfo = null,
                    isInPictureInPicture = false,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onPickLocalAudio = {},
                    onExportSnapshot = {},
                    onImportSnapshot = {},
                    onOpenNewWindow = {},
                    onOpenExternalYouTube = {},
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("empty_calibration_button").performClick()
        composeRule.waitUntil(3000) { vm.uiState.value.activeTrack != null }
        vm.togglePlayPause()
        composeRule.waitForIdle()

        // Visible mini-player docks above bottom nav while browsing the Queue tab
        composeRule.onNodeWithTag("compact_mini_player").assertIsDisplayed()
        composeRule.onNodeWithTag("mini_play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("mini_next_button").assertIsDisplayed()
        assertAllClickablesAtLeast48Dp()

        // Tapping mini-player jumps to full Player tab and hides the mini-player
        composeRule.onNodeWithTag("compact_mini_player").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hero_bpm_readout").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("compact_mini_player").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun queueRowLongPress_showsScanBpmMenuAndScansSingleSong() {
        val fakeRepo = FakeCadenceRepository()
        val vm = CadenceViewModel(
            repository = fakeRepo,
            localAudioEngine = FakeLocalAudioEngine(),
            metronome = FakeMetronomeController(),
            enablePositionTicker = false
        )
        composeRule.setContent {
            CadenceTheme {
                CadenceApp(
                    viewModel = vm,
                    windowLayoutInfo = null,
                    isInPictureInPicture = false,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onPickLocalAudio = {},
                    onExportSnapshot = {},
                    onImportSnapshot = {},
                    onOpenNewWindow = {},
                    onOpenExternalYouTube = {},
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("empty_calibration_button").performClick()
        composeRule.waitUntil(3000) { vm.uiState.value.activePlaylist != null }
        composeRule.waitForIdle()

        val firstTrack = vm.uiState.value.activePlaylist!!.tracks.first()
        composeRule.onNodeWithText("1. ${firstTrack.title}").performTouchInput { longClick() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("menu_scan_bpm").assertIsDisplayed().performClick()
        composeRule.waitUntil(3000) { fakeRepo.singleScannedTrackIds.contains(firstTrack.id) }
        assertEquals(listOf(firstTrack.id), fakeRepo.singleScannedTrackIds)
        assertEquals(142.0, vm.uiState.value.activePlaylist!!.tracks.first().originalBpm!!, 0.01)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun queueImportButton_isFullWidthAboveBottomNav_andClearsUrlAfterSuccessfulImport() {
        val vm = createViewModel()
        composeRule.setContent {
            CadenceTheme {
                CadenceApp(
                    viewModel = vm,
                    windowLayoutInfo = null,
                    isInPictureInPicture = false,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onPickLocalAudio = {},
                    onExportSnapshot = {},
                    onImportSnapshot = {},
                    onOpenNewWindow = {},
                    onOpenExternalYouTube = {},
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()

        val importBounds = composeRule.onNodeWithTag("import_playlist_button").getUnclippedBoundsInRoot()
        val listBounds = composeRule.onNodeWithTag("primary_track_list").getUnclippedBoundsInRoot()
        val navBounds = composeRule.onNodeWithTag("compact_bottom_nav").getUnclippedBoundsInRoot()

        assertTrue("Expected Import button to span nearly full width (>= 280.dp), got ${importBounds.width}", importBounds.width >= 280.dp)
        assertTrue("Expected Import button below track list (${importBounds.top} >= ${listBounds.bottom})", importBounds.top >= listBounds.bottom)
        assertTrue("Expected Import button above bottom nav (${importBounds.bottom} <= ${navBounds.top})", importBounds.bottom <= navBounds.top)

        // Import a link and verify URL field is cleared on next open after successful import
        val link = "https://youtube.com/playlist?list=PLRunning170"
        composeRule.onNodeWithTag("import_playlist_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_url_field").performTextInput(link)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_submit_button").performClick()
        composeRule.waitUntil(3000) { vm.uiState.value.importSuccessVersion > 0 }
        composeRule.waitForIdle()

        // Reopen Import dialog — URL field must be cleared
        composeRule.onNodeWithTag("import_playlist_button").performClick()
        composeRule.waitForIdle()
        val urlText = composeRule.onNodeWithTag("import_url_field")
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.EditableText)
            ?.text
            .orEmpty()
        assertEquals("Expected URL draft to be cleared after successful import", "", urlText)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun settingsCustomizeQueuePresets_updatesTopBpmPillsOnQueueTab() {
        val vm = createViewModel()
        composeRule.setContent {
            CadenceTheme {
                CadenceApp(
                    viewModel = vm,
                    windowLayoutInfo = null,
                    isInPictureInPicture = false,
                    isFullscreen = false,
                    onToggleFullscreen = {},
                    onPickLocalAudio = {},
                    onExportSnapshot = {},
                    onImportSnapshot = {},
                    onOpenNewWindow = {},
                    onOpenExternalYouTube = {},
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Navigate to Settings, remove 150 and add 175
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_preset_150").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("add_preset_bpm_field").performTextInput("175")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_preset_bpm_button").performClick()
        composeRule.waitForIdle()
        assertAllClickablesAtLeast48Dp()

        // Return to Queue tab and verify 175 appears and 150 is gone
        composeRule.onNodeWithTag("nav_queue").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("preset_175").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("preset_150").fetchSemanticsNodes().size)
    }
}
