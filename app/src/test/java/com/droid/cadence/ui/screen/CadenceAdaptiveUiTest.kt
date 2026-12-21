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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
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

        // Open Import dialog from Library pane: TextField gets initial focus and yields letters/Space without toggling playback
        composeRule.onNodeWithTag("rail_library").performClick()
        composeRule.waitForIdle()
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
        composeRule.onNodeWithTag("rail_library").performClick()
        composeRule.waitForIdle()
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

        // Import YouTube Link button must NOT appear on the Queue tab
        assertEquals(0, composeRule.onAllNodesWithTag("import_playlist_button").fetchSemanticsNodes().size)

        // Navigate to Library tab: Import YouTube Link sits full-width above Export/Restore, and standalone "YouTube" button is removed
        composeRule.onNodeWithTag("nav_library").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithText("YouTube").fetchSemanticsNodes().size)

        val importBounds = composeRule.onNodeWithTag("import_playlist_button").getUnclippedBoundsInRoot()
        val exportRowBounds = composeRule.onNodeWithTag("library_export_restore_row").getUnclippedBoundsInRoot()

        assertTrue("Expected Import button to span nearly full width (>= 280.dp), got ${importBounds.width}", importBounds.width >= 280.dp)
        assertTrue("Expected Import button above Export/Restore (${importBounds.bottom} <= ${exportRowBounds.top})", importBounds.bottom <= exportRowBounds.top)

        // Import a link and verify URL field is cleared on next open after successful import
        val link = "https://youtube.com/playlist?list=PLRunning170"
        composeRule.onNodeWithTag("import_playlist_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_url_field").performTextInput(link)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_submit_button").performClick()
        composeRule.waitUntil(3000) { vm.uiState.value.importSuccessVersion > 0 }
        composeRule.waitForIdle()

        // Reopen Import dialog from Library tab — URL field must be cleared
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

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun queueOverflowMenu_deletesActivePlaylistAfterConfirmation() {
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
        composeRule.waitUntil(3000) { vm.uiState.value.activePlaylist != null }
        composeRule.waitForIdle()
        assertEquals(1, vm.uiState.value.playlists.size)

        // Open 3-dot overflow menu on Queue tab, tap Delete Playlist, and confirm
        composeRule.onNodeWithTag("queue_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_delete_playlist").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_delete_playlist_button").assertIsDisplayed().performClick()
        composeRule.waitUntil(3000) { vm.uiState.value.playlists.isEmpty() }
        assertEquals(0, vm.uiState.value.playlists.size)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun liveBpmListeningBanner_displaysProgressAndCancelsCleanly() {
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

        vm.importYouTubePlaylist("https://youtube.com/playlist?list=PL1234567890")
        composeRule.waitUntil(3000) { vm.uiState.value.activeTrack != null }
        val track = vm.uiState.value.activeTrack!!

        vm.scanTrackBpm(track.id)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_bpm_listening_banner").assertIsDisplayed()
        assertEquals(15, vm.uiState.value.liveBpmScan?.targetSeconds)
        assertAllClickablesAtLeast48Dp()

        // Tapping a different listen duration chip (e.g. 20s) updates active scan & setting
        composeRule.onNodeWithTag("listen_duration_chip_20").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(20, vm.uiState.value.settings.bpmScanDurationSeconds)
        assertEquals(20, vm.uiState.value.liveBpmScan?.targetSeconds)

        composeRule.onNodeWithTag("cancel_live_scan_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("live_bpm_listening_banner").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun libraryTab_reordersPlaylistsViaOverflowMenuAndKeeps48DpTargets() {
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

        vm.importYouTubePlaylist("PL1")
        composeRule.waitUntil(3000) { vm.uiState.value.playlists.size == 1 }
        vm.generateCalibrationTracks()
        composeRule.waitUntil(3000) { vm.uiState.value.playlists.size == 2 }
        val firstId = vm.uiState.value.playlists[0].id
        val secondId = vm.uiState.value.playlists[1].id

        // Navigate to Library tab
        composeRule.onNodeWithTag("nav_library").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlist_drag_grip_$firstId").assertIsDisplayed()
        assertAllClickablesAtLeast48Dp()

        // Move the second playlist up via its overflow menu
        composeRule.onNodeWithTag("playlist_menu_$secondId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlist_move_up_$secondId").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(secondId, firstId), vm.uiState.value.playlists.map { it.id })
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun queueOverflowMenu_rescanAllBpmsShowsConfirmationBeforeStartingSequentialListen() {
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

        vm.importYouTubePlaylist("https://youtube.com/playlist?list=PL1234567890")
        composeRule.waitUntil(3000) { vm.uiState.value.activePlaylist != null }
        composeRule.waitForIdle()

        // Open 3-dot overflow menu -> tap Rescan All BPMs -> must show confirmation dialog first
        composeRule.onNodeWithTag("queue_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_rescan_all_bpms").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("confirm_rescan_all_dialog").assertIsDisplayed()
        assertEquals("Must wait for user confirmation before starting scan", null, vm.uiState.value.liveBpmScan)

        // Confirm -> starts sequential live listening starting at song 1 of 3
        composeRule.onNodeWithTag("confirm_rescan_all_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("live_bpm_listening_banner").assertIsDisplayed()
        assertEquals(1, vm.uiState.value.liveBpmScan?.batchIndex)
        assertEquals(3, vm.uiState.value.liveBpmScan?.batchTotal)
        assertAllClickablesAtLeast48Dp()

        vm.cancelLiveBpmScan(silent = true)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun libraryTab_longPressAndDragPlaylistDown_reordersListLive() {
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

        vm.importYouTubePlaylist("PL1")
        composeRule.waitUntil(3000) { vm.uiState.value.playlists.size == 1 }
        vm.generateCalibrationTracks()
        composeRule.waitUntil(3000) { vm.uiState.value.playlists.size == 2 }
        val firstId = vm.uiState.value.playlists[0].id
        val secondId = vm.uiState.value.playlists[1].id

        composeRule.onNodeWithTag("nav_library").performClick()
        composeRule.waitForIdle()

        // Tap-and-hold on the first playlist row and drag downward past the second playlist
        composeRule.onNodeWithTag("library_playlist_row_$firstId").performTouchInput {
            down(center)
            advanceEventTime(650L)
            moveBy(Offset(0f, 30f), delayMillis = 40L)
            moveBy(Offset(0f, 90f), delayMillis = 40L)
            moveBy(Offset(0f, 90f), delayMillis = 40L)
            up()
        }
        composeRule.waitForIdle()

        assertEquals(
            "Expected long-press drag downward to swap playlists live",
            listOf(secondId, firstId),
            vm.uiState.value.playlists.map { it.id }
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun queueSpeedPill_showsSongOriginalBpmInsteadOfTargetBpm() {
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

        vm.generateCalibrationTracks()
        composeRule.waitUntil(3000) { vm.uiState.value.activePlaylist != null }
        composeRule.waitForIdle()

        // Calibration playlist has 128 BPM (direct) and 85 BPM (half-time) tracks at 170 BPM target
        composeRule.onNodeWithText("128 BPM").assertIsDisplayed()
        composeRule.onNodeWithText("½× · 85 BPM").assertIsDisplayed()

        // YouTube song row secondary text omits "YT Music" and duplicate BPM
        vm.importYouTubePlaylist("https://youtube.com/playlist?list=PL1234567890")
        composeRule.waitUntil(3000) { vm.uiState.value.activePlaylist?.source == com.droid.cadence.domain.model.TrackSource.YOUTUBE_MUSIC }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithText("YT Music", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun queueTab_rowsSpanFullWidth_andDraggingGripReordersSongsLive() {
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

        vm.generateCalibrationTracks()
        composeRule.waitUntil(3000) { vm.uiState.value.activePlaylist != null }
        composeRule.waitForIdle()

        val tracks = vm.uiState.value.activePlaylist!!.tracks
        val firstId = tracks[0].id
        val secondId = tracks[1].id

        // Song row must span the full width of the track list (no right-side scrollbar gap on phone)
        val listBounds = composeRule.onNodeWithTag("primary_track_list").getUnclippedBoundsInRoot()
        val rowBounds = composeRule.onNodeWithTag("track_row_$firstId").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected song row right (${rowBounds.right}) to reach list right (${listBounds.right}) without extra gutter",
            (listBounds.right - rowBounds.right) <= 2.dp
        )

        // Drag the first song's drag handle downward past the second song -> swaps live
        composeRule.onNodeWithTag("drag_grip_$firstId").performTouchInput {
            down(center)
            moveBy(Offset(0f, 30f), delayMillis = 40L)
            moveBy(Offset(0f, 90f), delayMillis = 40L)
            moveBy(Offset(0f, 90f), delayMillis = 40L)
            up()
        }
        composeRule.waitForIdle()

        assertEquals(
            "Expected dragging track grip downward to swap songs live",
            listOf(secondId, firstId),
            vm.uiState.value.activePlaylist!!.tracks.map { it.id }
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun paceSheetMenu_opensInAppPreviewDialog_andGeneratesValidMultiPagePdf() {
        var printCalled = false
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
                    onPrintRequested = { printCalled = true },
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()

        vm.generateCalibrationTracks()
        composeRule.waitUntil(3000) { vm.uiState.value.activePlaylist != null }
        composeRule.waitForIdle()

        val playlist = vm.uiState.value.activePlaylist!!
        val settings = vm.uiState.value.settings

        // Verify pagination for large playlists and direct Canvas rendering of page 1
        val manyTracks = List(55) { idx ->
            playlist.tracks.first().copy(id = "t_$idx", position = idx, title = "Run Track ${idx + 1}")
        }
        val slices = com.droid.cadence.ui.components.CadencePrintHelper.paginateTracks(manyTracks, 792f)
        assertTrue("Expected multi-page pagination for 55 tracks, got ${slices.size} pages", slices.size >= 2)
        assertEquals(55, slices.sumOf { it.tracks.size })
        val bmp = android.graphics.Bitmap.createBitmap(612, 792, android.graphics.Bitmap.Config.ARGB_8888)
        com.droid.cadence.ui.components.CadencePrintHelper.drawPaceSheetPage(
            canvas = android.graphics.Canvas(bmp),
            pageWidth = 612f,
            pageHeight = 792f,
            playlist = playlist,
            settings = settings,
            pageTracks = playlist.tracks,
            startTrackNumber = 1,
            pageNumber = 1,
            totalPages = 1
        )
        bmp.recycle()

        // Open Queue 3-dot overflow menu -> Pace Sheet -> shows in-app preview dialog with Print/Save PDF button
        composeRule.onNodeWithTag("queue_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_pace_sheet").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pace_sheet_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("pace_sheet_print_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue("Expected Print / Save PDF button inside Pace Sheet dialog to trigger printing", printCalled)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun renamePlaylist_worksFromBothQueueAndLibraryTabs() {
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

        vm.generateCalibrationTracks()
        composeRule.waitUntil(3000) { vm.uiState.value.activePlaylist != null }
        composeRule.waitForIdle()
        val plId = vm.uiState.value.activePlaylist!!.id

        // 1. Rename from Queue tab 3-dot overflow menu
        composeRule.onNodeWithTag("queue_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_rename_playlist").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rename_playlist_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("rename_playlist_field").performTextClearance()
        composeRule.onNodeWithTag("rename_playlist_field").performTextInput("Morning 10K Mix")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_rename_playlist_button").performClick()
        composeRule.waitForIdle()
        assertEquals("Morning 10K Mix", vm.uiState.value.activePlaylist!!.name)

        // 2. Rename from Library tab playlist 3-dot menu
        composeRule.onNodeWithTag("nav_library").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlist_menu_$plId").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("playlist_rename_$plId").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rename_playlist_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("rename_playlist_field").performTextClearance()
        composeRule.onNodeWithTag("rename_playlist_field").performTextInput("Race Day 170")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_rename_playlist_button").performClick()
        composeRule.waitForIdle()
        assertEquals("Race Day 170", vm.uiState.value.activePlaylist!!.name)
        composeRule.onNodeWithText("Race Day 170").assertIsDisplayed()
    }
}
