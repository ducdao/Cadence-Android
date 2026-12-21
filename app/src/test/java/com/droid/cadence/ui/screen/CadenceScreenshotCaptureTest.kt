package com.droid.cadence.ui.screen

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Playlist
import com.droid.cadence.domain.model.RepeatMode
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.model.TrackSource
import com.droid.cadence.ui.state.CadenceViewModel
import com.droid.cadence.ui.state.FakeCadenceRepository
import com.droid.cadence.ui.state.FakeLocalAudioEngine
import com.droid.cadence.ui.state.FakeMetronomeController
import com.droid.cadence.ui.theme.CadenceTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CadenceScreenshotCaptureTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun shouldCapture(): Boolean =
        System.getenv("CAPTURE_SCREENSHOTS") == "true" || System.getProperty("captureScreenshots") == "true"

    private fun outputDir(): File {
        val dir = File(System.getenv("SCREENSHOT_OUT_DIR") ?: System.getProperty("screenshotOutDir") ?: "../docs/screenshots")
        dir.mkdirs()
        return dir
    }

    private fun saveRootScreenshot(filename: String) {
        composeRule.mainClock.advanceTimeBy(280L)
        ShadowLooper.runUiThreadTasks()
        lateinit var bitmap: Bitmap
        composeRule.runOnIdle {
            val rootView = composeRule.activity.window.decorView.findViewById<android.view.View>(android.R.id.content)
            val w = rootView.width.coerceAtLeast(1)
            val h = rootView.height.coerceAtLeast(1)
            bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            rootView.draw(canvas)
        }
        val outFile = File(outputDir(), filename)
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
    }

    private fun createPopulatedViewModel(): CadenceViewModel {
        val repo = FakeCadenceRepository().apply {
            settings = CadenceSettings(
                targetBpm = 170,
                smartHarmonicMatch = true,
                preservePitch = true,
                repeatMode = RepeatMode.REPEAT_ALL,
                audioSaverMode = true
            )
            val plId = "pl_tempo_run"
            playlists.add(
                Playlist(
                    id = plId,
                    name = "170 BPM Tempo Run",
                    sourceUrl = "https://music.youtube.com/playlist?list=PLCadenceRun170",
                    youtubePlaylistId = "PLCadenceRun170",
                    source = TrackSource.LOCAL_AUDIO,
                    tracks = listOf(
                        Track("t1", plId, 0, "Midnight Stride", "Neon Pulse", TrackSource.LOCAL_AUDIO, null, "/tmp/t1.wav", 214, 128.0, BpmSource.ON_DEVICE_DSP),
                        Track("t2", plId, 1, "Half-Time Horizon", "Sub Bass Collective", TrackSource.LOCAL_AUDIO, null, "/tmp/t2.wav", 198, 85.0, BpmSource.ON_DEVICE_DSP),
                        Track("t3", plId, 2, "City Lights Sprint", "Velo Synth", TrackSource.LOCAL_AUDIO, null, "/tmp/t3.wav", 225, 140.0, BpmSource.REMOTE_API),
                        Track("t4", plId, 3, "Cadence Lock", "Pace Lab", TrackSource.LOCAL_AUDIO, null, "/tmp/t4.wav", 192, 170.0, BpmSource.REMOTE_API),
                        Track("t5", plId, 4, "Negative Split", "Trackstar", TrackSource.LOCAL_AUDIO, null, "/tmp/t5.wav", 240, 152.0, BpmSource.ON_DEVICE_DSP),
                        Track("t6", plId, 5, "Finish Kick", "Runners High", TrackSource.LOCAL_AUDIO, null, "/tmp/t6.wav", 206, 118.0, BpmSource.USER_TAP)
                    )
                )
            )
        }
        val audio = FakeLocalAudioEngine().apply {
            positionMs = 68_000
            durMs = 214_000
        }
        return CadenceViewModel(
            repository = repo,
            localAudioEngine = audio,
            metronome = FakeMetronomeController(),
            enablePositionTicker = false
        )
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xxhdpi")
    fun capturePhoneScreenshots() {
        if (!shouldCapture()) return
        val vm = createPopulatedViewModel()
        composeRule.setContent {
            CadenceTheme(darkTheme = false) {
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
        composeRule.waitUntil(3000) { vm.uiState.value.activeTrack != null }
        vm.togglePlayPause()
        vm.seekBySeconds(52)
        vm.clearBannerMessages()
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(300L)

        // 1. Queue Tab (with visible Now-Playing Mini-Player + full-width Import button)
        saveRootScreenshot("phone-queue.png")

        // 2. Player Tab (Expressive 170 BPM Hero Card + Playback Controls)
        composeRule.onNodeWithTag("nav_player").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(350L)
        ShadowLooper.runUiThreadTasks()
        saveRootScreenshot("phone-player.png")

        // 3. Settings Tab (Cadence Engine + Audio-Saver + Mini-Player)
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(350L)
        ShadowLooper.runUiThreadTasks()
        saveRootScreenshot("phone-settings.png")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    fun captureTabletDesktopScreenshot() {
        if (!shouldCapture()) return
        val vm = createPopulatedViewModel()
        composeRule.setContent {
            CadenceTheme(darkTheme = false) {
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
        composeRule.waitUntil(3000) { vm.uiState.value.activeTrack != null }
        vm.togglePlayPause()
        vm.seekBySeconds(52)
        vm.clearBannerMessages()
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(300L)

        saveRootScreenshot("tablet-desktop.png")
    }
}
