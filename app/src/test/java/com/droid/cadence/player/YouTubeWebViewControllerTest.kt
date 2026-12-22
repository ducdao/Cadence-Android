package com.droid.cadence.player

import android.app.Application
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.droid.cadence.ui.screen.CadenceApp
import com.droid.cadence.ui.state.CadenceViewModel
import com.droid.cadence.ui.state.FakeCadenceRepository
import com.droid.cadence.ui.state.FakeLocalAudioEngine
import com.droid.cadence.ui.state.FakeMetronomeController
import com.droid.cadence.ui.theme.CadenceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class YouTubeWebViewControllerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun detachFromQueueMiniPlayer_thenAttachToPlayerStage_whilePlaying_evaluatesResumeScript() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val controller = RetainedYouTubeWebViewController(context)
        val shadow = Shadows.shadowOf(controller.webView)

        val queueMiniFrame = FrameLayout(context)
        val playerFrame = FrameLayout(context)

        // Start playing on the Queue tab mini-player
        controller.attachTo(queueMiniFrame, interactive = false)
        controller.syncState(
            videoId = "dQw4w9WgXcQ",
            playlistId = "PL1234567890",
            rate = 1.33f,
            preservePitch = true,
            isPlaying = true,
            repeatOne = false,
            audioSaverMode = true
        )
        assertSame(queueMiniFrame, controller.webView.parent)

        // Switching to Player tab in Scaffold disposes bottomBar's mini-player first, then mounts Player stage
        controller.detachIfOwnedBy(queueMiniFrame)
        controller.attachTo(playerFrame, interactive = true)

        assertSame(playerFrame, controller.webView.parent)
        val lastJs = shadow.lastEvaluatedJavascript.orEmpty()
        assertTrue(
            "Expected JS resume script (v.play() + reparent guard) after reparenting to Player tab while playing, got: $lastJs",
            lastJs.contains("v.play()") && lastJs.contains("__cadenceLastReparentAt")
        )
    }

    @Test
    fun reparentingDirectlyBetweenStages_whilePlaying_evaluatesResumeScript() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val controller = RetainedYouTubeWebViewController(context)
        val shadow = Shadows.shadowOf(controller.webView)

        val playerFrame = FrameLayout(context)
        val queueMiniFrame = FrameLayout(context)

        controller.attachTo(playerFrame, interactive = true)
        controller.syncState(
            videoId = "abc12345678",
            playlistId = null,
            rate = 1.21f,
            preservePitch = true,
            isPlaying = true,
            repeatOne = true,
            audioSaverMode = true
        )

        // Move directly from Player tab to Queue mini-player while playing
        controller.attachTo(queueMiniFrame, interactive = false)

        assertSame(queueMiniFrame, controller.webView.parent)
        val lastJs = shadow.lastEvaluatedJavascript.orEmpty()
        assertTrue(
            "Expected JS resume script after direct reparent while playing, got: $lastJs",
            lastJs.contains("v.play()") && lastJs.contains("__cadenceLastReparentAt")
        )
    }

    @Test
    fun reparentingWhilePaused_doesNotEvaluatePlayResumeScript() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val controller = RetainedYouTubeWebViewController(context)
        val shadow = Shadows.shadowOf(controller.webView)

        val queueMiniFrame = FrameLayout(context)
        val playerFrame = FrameLayout(context)

        controller.attachTo(queueMiniFrame, interactive = false)
        controller.syncState(
            videoId = "abc12345678",
            playlistId = null,
            rate = 1.0f,
            preservePitch = true,
            isPlaying = false,
            repeatOne = false,
            audioSaverMode = true
        )
        // Clear any prior JS by recording current string before reparent
        val beforeJs = shadow.lastEvaluatedJavascript

        controller.detachIfOwnedBy(queueMiniFrame)
        controller.attachTo(playerFrame, interactive = true)

        assertSame(playerFrame, controller.webView.parent)
        val afterJs = shadow.lastEvaluatedJavascript
        assertEquals(
            "Should not inject resume JS when track is paused",
            beforeJs,
            afterJs
        )
        assertFalse(afterJs.orEmpty().contains("__cadenceLastReparentAt"))
    }

    @Test
    fun youtubeSpeedScript_pauseHandlerGuardsAgainstReparentDetachPause() {
        val script = YouTubeSpeedScript.buildEnforcementScript(
            rate = 1.25f,
            preservePitch = true,
            shouldPlay = true,
            repeatOne = false,
            ensureUnmute = false,
            audioSaverMode = true
        )
        assertTrue(
            "Expected YouTubeSpeedScript pause handler to auto-resume synthetic detach-pause during reparent window",
            script.contains("__cadenceLastReparentAt")
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun switchAcrossAllTabs_inCompose_keepsSameWebViewHostWithoutReparentingOrPausing() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val webViewController = RetainedYouTubeWebViewController(context)
        val vm = CadenceViewModel(
            repository = FakeCadenceRepository(),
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
                    webViewController = webViewController,
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Import YouTube playlist and start playing on the Queue tab
        vm.importYouTubePlaylist("https://youtube.com/playlist?list=PL1234567890")
        composeRule.waitUntil(3000) { vm.uiState.value.activeTrack != null }
        vm.togglePlayPause()
        composeRule.waitForIdle()
        assertTrue("Expected playback to be active on Queue tab", vm.uiState.value.isPlaying)
        val persistentHost = webViewController.webView.parent
        assertNotNull("WebView should be attached to persistent dock on Queue tab", persistentHost)

        // Switching across Player -> Library -> Settings -> Queue must NEVER detach or reparent the WebView
        listOf("nav_player", "nav_library", "nav_settings", "nav_queue").forEach { tabTag ->
            composeRule.onNodeWithTag(tabTag).performClick()
            composeRule.waitForIdle()
            assertTrue("Playback state must remain playing on $tabTag", vm.uiState.value.isPlaying)
            assertSame(
                "WebView must remain attached to the exact same host on $tabTag to prevent audio cutouts",
                persistentHost,
                webViewController.webView.parent
            )
        }
    }

    @Test
    fun liveListenScripts_useCaptureStreamNeverMediaElementSource_andReportCallbacks() {
        val startScript = YouTubeSpeedScript.buildLiveListenStartScript("scan_42", targetDurationMs = 15000)
        assertTrue(startScript.contains("v.captureStream"))
        assertTrue(
            "Must use unclipped getFloatFrequencyData to avoid -30 dB clipping on loud EDM/pop mixes",
            startScript.contains("getFloatFrequencyData")
        )
        assertFalse(
            "Must NOT use clipped getByteFrequencyData",
            startScript.contains("getByteFrequencyData")
        )
        assertFalse(
            "Must NOT use createMediaElementSource (it mutes cross-origin video playback)",
            startScript.contains("createMediaElementSource")
        )
        assertTrue(startScript.contains("reportListenProgress"))
        assertTrue(startScript.contains("reportListenResult"))
        assertTrue(startScript.contains("reportListenFallback"))

        val stopScript = YouTubeSpeedScript.buildLiveListenStopScript()
        assertTrue(stopScript.contains("__cadenceListenState"))
    }

    @Test
    fun startAndStopLiveBpmListen_evaluatesScriptsOnLoadedVideo() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val controller = RetainedYouTubeWebViewController(context)
        val shadow = Shadows.shadowOf(controller.webView)

        controller.syncState(
            videoId = "dQw4w9WgXcQ",
            playlistId = null,
            rate = 1.0f,
            preservePitch = true,
            isPlaying = true,
            repeatOne = false
        )
        // Simulate page finish so controller knows the new video DOM is loaded
        controller.webView.webViewClient.onPageFinished(controller.webView, "https://m.youtube.com/watch?v=dQw4w9WgXcQ")

        controller.startLiveBpmListen("scan_test_1", durationMs = 15000)
        val startJs = shadow.lastEvaluatedJavascript.orEmpty()
        assertTrue("Expected live listen start JS with scanId, got: $startJs", startJs.contains("scan_test_1"))
        assertTrue("Expected captureStream listener", startJs.contains("captureStream"))

        controller.stopLiveBpmListen()
        val stopJs = shadow.lastEvaluatedJavascript.orEmpty()
        assertTrue("Expected live listen stop JS", stopJs.contains("window.__cadenceListenState = null"))
    }

    @Test
    fun startLiveBpmListen_whileNavigatingToNextSong_waitsForOnPageFinishedBeforeListening() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val controller = RetainedYouTubeWebViewController(context)
        val shadow = Shadows.shadowOf(controller.webView)

        // Switching to a new video sets isPageLoading = true
        controller.syncState(
            videoId = "sSO-0fvKCQQ",
            playlistId = null,
            rate = 1.0f,
            preservePitch = true,
            isPlaying = true,
            repeatOne = false
        )
        controller.startLiveBpmListen("scan_next_song", durationMs = 15000)
        assertFalse(
            "Must wait for new song page to finish loading before injecting live listener",
            shadow.lastEvaluatedJavascript.orEmpty().contains("scan_next_song")
        )

        // Once the new song's page finishes loading, live listener is automatically injected
        controller.webView.webViewClient.onPageFinished(controller.webView, "https://m.youtube.com/watch?v=sSO-0fvKCQQ")
        val afterFinishJs = shadow.lastEvaluatedJavascript.orEmpty()
        assertTrue(
            "Expected live listener to inject automatically onPageFinished for new song, got: $afterFinishJs",
            afterFinishJs.contains("scan_next_song") && afterFinishJs.contains("getFloatFrequencyData")
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun webViewAncestors_onQueueAndPlayerTabs_keepNativeScaleAlphaAndNoOffscreenLayer() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val webViewController = RetainedYouTubeWebViewController(context)
        val vm = CadenceViewModel(
            repository = FakeCadenceRepository(),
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
                    webViewController = webViewController,
                    onCopyDroppedUri = {}
                )
            }
        }
        composeRule.waitForIdle()

        vm.importYouTubePlaylist("https://youtube.com/playlist?list=PL1234567890")
        composeRule.waitUntil(3000) { vm.uiState.value.activeTrack != null }
        vm.togglePlayPause()
        composeRule.waitForIdle()

        fun assertWebViewClean(stageName: String) {
            var v: View? = webViewController.webView
            assertNotNull("WebView must be attached on $stageName", v?.parent)
            while (v != null) {
                assertEquals("Expected alpha=1 on $stageName ancestor ${v.javaClass.simpleName}", 1f, v.alpha, 0.001f)
                assertEquals("Expected scaleX=1 on $stageName ancestor ${v.javaClass.simpleName}", 1f, v.scaleX, 0.001f)
                assertEquals("Expected scaleY=1 on $stageName ancestor ${v.javaClass.simpleName}", 1f, v.scaleY, 0.001f)
                assertEquals("Expected LAYER_TYPE_NONE on $stageName ancestor ${v.javaClass.simpleName}", View.LAYER_TYPE_NONE, v.layerType)
                v = v.parent as? View
            }
        }

        // Verify Queue mini-player host
        assertWebViewClean("Queue mini-player")

        // Switch to Player tab and verify Player stage host
        composeRule.onNodeWithTag("nav_player").performClick()
        composeRule.waitForIdle()
        assertWebViewClean("Player stage")
    }

    @Test
    fun keepPlayingInBackground_defaultsFalseOnColdLaunch_andTracksPlaybackState() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val controller = RetainedYouTubeWebViewController(context)
        assertFalse(
            "keepPlayingInBackground must default to false before playback so Activity surface lifecycle is never overridden on cold launch",
            controller.webView.keepPlayingInBackground
        )

        controller.syncState(
            videoId = "dQw4w9WgXcQ",
            playlistId = null,
            rate = 1.25f,
            preservePitch = true,
            isPlaying = true,
            repeatOne = false
        )
        assertTrue(controller.webView.keepPlayingInBackground)

        controller.syncState(
            videoId = "dQw4w9WgXcQ",
            playlistId = null,
            rate = 1.25f,
            preservePitch = true,
            isPlaying = false,
            repeatOne = false
        )
        assertFalse(controller.webView.keepPlayingInBackground)

        controller.onAppBackgrounded(isPlaying = false)
        controller.onAppForegrounded()
        controller.onWindowResumed()
        assertFalse(controller.webView.keepPlayingInBackground)
    }
}
