package com.droid.cadence.ui.screen

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Playlist
import com.droid.cadence.domain.model.RepeatMode
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.model.TrackSource
import com.droid.cadence.ui.icons.CadenceIcons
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
import org.robolectric.shadows.ShadowDialog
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

    private fun saveRootScreenshot(filename: String, includeDialog: Boolean = false) {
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
            if (includeDialog) {
                val dlg = ShadowDialog.getLatestDialog()
                val dialogView = dlg?.window?.decorView
                if (dialogView != null && dialogView.width > 0 && dialogView.height > 0) {
                    canvas.drawColor(android.graphics.Color.argb(115, 0, 0, 0))
                    canvas.save()
                    canvas.translate((w - dialogView.width) / 2f, (h - dialogView.height) / 2f)
                    dialogView.draw(canvas)
                    canvas.restore()
                }
            }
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
    @Config(qualifiers = "w412dp-h915dp-xxhdpi")
    fun captureBpmEditorAndImportDialogs() {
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
        composeRule.waitForIdle()

        // 1. Tap first song speed pill -> Edit / Tap Tempo BPM dialog
        composeRule.onNodeWithTag("speed_pill_t1").performClick()
        composeRule.waitForIdle()
        saveRootScreenshot("phone-bpm-editor.png", includeDialog = true)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-xxhdpi")
    fun captureImportDialog() {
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
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_library").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_playlist_button").performClick()
        composeRule.waitForIdle()
        saveRootScreenshot("phone-import-dialog.png", includeDialog = true)
    }

    @Test
    @Config(qualifiers = "w1000dp-h300dp-xhdpi")
    fun captureHeroBanner() {
        if (!shouldCapture()) return
        composeRule.setContent {
            CadenceTheme(darkTheme = false) {
                CadenceReadmeHeroBanner()
            }
        }
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(120L)
        ShadowLooper.runUiThreadTasks()
        saveRootScreenshot("cadence-banner.png")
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

    @Test
    @Config(qualifiers = "w360dp-h520dp-xxhdpi")
    fun captureInstallStepGuides() {
        if (!shouldCapture()) return
        var activeStep by mutableIntStateOf(1)
        composeRule.setContent {
            CadenceTheme(darkTheme = false) {
                InstallStepGuideCard(step = activeStep)
            }
        }
        composeRule.mainClock.autoAdvance = false

        val files = listOf(
            1 to "install-step-1-advanced-protection.png",
            2 to "install-step-2-unknown-apps.png",
            3 to "install-step-3-install-apk.png",
            4 to "install-step-4-play-protect.png"
        )
        for ((step, filename) in files) {
            activeStep = step
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.mainClock.advanceTimeBy(120L)
            ShadowLooper.runUiThreadTasks()
            saveRootScreenshot(filename)
        }
    }
}

@Composable
private fun InstallStepGuideCard(step: Int) {
    val highlightColor = Color(0xFFD84315)
    val highlightBg = Color(0xFFFFF3EE)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header badge + breadcrumb
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "STEP $step",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                val title = when (step) {
                    1 -> "Pause Advanced Protection"
                    2 -> "Allow Unknown Apps"
                    3 -> "Tap APK & Install"
                    else -> "Confirm Play Protect"
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            val breadcrumb = when (step) {
                1 -> "Settings › Security & privacy › Advanced Protection"
                2 -> "Settings › Apps › Special app access › Install unknown apps"
                3 -> "Files › Downloads › Cadence-1.8.2-DEBUG.apk"
                else -> "Google Play Protect prompt (if shown)"
            }
            Text(
                text = breadcrumb,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Simulated Android 16 screen card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (step) {
                    1 -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Advanced Protection",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "When enabled on Android 16+, Device protection blocks APK sideloading and grays out Install unknown apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = highlightBg,
                            border = BorderStroke(2.5.dp, highlightColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Device protection",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Pause or turn off temporarily",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = highlightColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Switch(checked = false, onCheckedChange = {})
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Skip this step if Advanced Protection is already off.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    2 -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Install unknown apps",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = CadenceIcons.Settings,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Files (or Chrome)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "App used to open the APK",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = highlightBg,
                            border = BorderStroke(2.5.dp, highlightColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Allow from this source",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Tap to toggle ON",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = highlightColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Switch(checked = true, onCheckedChange = {})
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "You can turn this back off after installing Cadence.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    3 -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = CadenceIcons.PulseWave,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Cadence-1.8.2-DEBUG.apk",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "12 MB · Downloads",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Cadence",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Do you want to install this app?",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = {}) {
                                        Text("Cancel")
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = CircleShape,
                                        border = BorderStroke(2.5.dp, highlightColor),
                                        color = highlightBg
                                    ) {
                                        Button(
                                            onClick = {},
                                            shape = CircleShape,
                                            modifier = Modifier.padding(3.dp)
                                        ) {
                                            Text("Install", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFFEBEE),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "!",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = highlightColor
                                )
                            }
                        }
                        Text(
                            text = "Unrecognized app",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Debug builds use a local signing key, so Google Play Protect may ask you to confirm.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider()
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = highlightBg,
                            border = BorderStroke(2.dp, highlightColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(shape = CircleShape, color = highlightColor) {
                                        Text(
                                            "1",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "Tap  More details ⌄",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(shape = CircleShape, color = highlightColor) {
                                        Text(
                                            "2",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "Tap  Install anyway",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = highlightColor
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = {},
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Got it (closes without installing)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CadenceReadmeHeroBanner() {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(36.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 44.dp, vertical = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(120.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = CadenceIcons.PulseWave,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(68.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Cadence",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = "170 BPM LOCK",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
                Text(
                    text = "Lock every song in your YouTube Music or local playlist to your exact running cadence — with vocal pitch preserved.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Material 3 Expressive", "Smart ½× Match", "Pitch Locked", "Adaptive Phone · Tablet · Desktop").forEach { tag ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.78f)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
