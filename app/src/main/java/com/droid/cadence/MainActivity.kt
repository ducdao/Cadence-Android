package com.droid.cadence

import android.app.assist.AssistContent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import android.view.Menu
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import com.droid.cadence.data.local.CadenceDatabaseHelper
import com.droid.cadence.data.local.DefaultCadenceRepository
import com.droid.cadence.data.youtube.HttpsUrlConnectionClient
import com.droid.cadence.data.youtube.RemoteBpmLookupService
import com.droid.cadence.data.youtube.YouTubePlaylistImporter
import com.droid.cadence.domain.model.Track
import com.droid.cadence.player.AndroidLiveAudioBpmScanner
import com.droid.cadence.player.AndroidLocalAudioEngine
import com.droid.cadence.player.AndroidMetronomeController
import com.droid.cadence.player.CadencePlaybackService
import com.droid.cadence.player.RetainedYouTubeWebViewController
import com.droid.cadence.ui.screen.CadenceApp
import com.droid.cadence.ui.state.CadenceViewModel
import com.droid.cadence.ui.theme.CadenceTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private val repository by lazy {
        val http = HttpsUrlConnectionClient()
        DefaultCadenceRepository(
            context = applicationContext,
            db = CadenceDatabaseHelper(applicationContext),
            playlistImporter = YouTubePlaylistImporter(http),
            bpmLookupService = RemoteBpmLookupService(http)
        )
    }

    private val viewModel: CadenceViewModel by viewModels {
        CadenceViewModel.Factory(
            repository = repository,
            localAudioEngine = AndroidLocalAudioEngine(applicationContext),
            metronome = AndroidMetronomeController(),
            liveAudioScanner = AndroidLiveAudioBpmScanner(applicationContext),
            onForegroundServiceUpdate = { title, artist, targetBpm, speed, playing, posMs, durMs, manageFocus ->
                CadencePlaybackService.updateNotification(
                    context = applicationContext,
                    title = title,
                    artist = artist,
                    targetBpm = targetBpm,
                    speed = speed,
                    isPlaying = playing,
                    positionMs = posMs,
                    durationMs = durMs,
                    manageAudioFocus = manageFocus
                )
            },
            onForegroundServiceStop = {
                CadencePlaybackService.stopService(applicationContext)
            }
        )
    }

    private val windowLayoutInfoFlow = MutableStateFlow<WindowLayoutInfo?>(null)
    private val isInPipState = mutableStateOf(false)
    private val isFullscreenState = mutableStateOf(false)
    // Deferred until after Frame 1 commits so Chromium WebView init never blocks Activity startup or races with Surface creation
    private val webViewControllerState = mutableStateOf<RetainedYouTubeWebViewController?>(null)

    private var connectivityCallback: ConnectivityManager.NetworkCallback? = null

    private val mediaCommandReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.getStringExtra(CadencePlaybackService.EXTRA_CMD)) {
                CadencePlaybackService.CMD_PLAY -> if (!viewModel.uiState.value.isPlaying) viewModel.togglePlayPause()
                CadencePlaybackService.CMD_PAUSE -> viewModel.pausePlayback()
                CadencePlaybackService.CMD_NEXT -> viewModel.playNextTrack()
                CadencePlaybackService.CMD_PREV -> viewModel.playPreviousTrack()
            }
        }
    }

    private val pickLocalAudioLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importLocalAudioUris(uris)
        }
    }

    private val exportSnapshotLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                try {
                    val json = viewModel.exportSnapshotJson()
                    withContext(Dispatchers.IO) {
                        contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                            out.flush()
                        }
                    }
                    viewModel.showTransientMessage("Exported playlist & BPM snapshot.")
                } catch (e: Exception) {
                    viewModel.showErrorMessage(e.message ?: "Failed to export snapshot.")
                }
            }
        }
    }

    private val importSnapshotLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                try {
                    val json = withContext(Dispatchers.IO) {
                        contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.orEmpty()
                    if (json.isNotBlank()) {
                        viewModel.importSnapshotJson(json)
                    }
                } catch (e: Exception) {
                    viewModel.showErrorMessage(e.message ?: "Failed to read snapshot.")
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        super.onCreate(savedInstanceState)

        // Initialize PiP state from the actual Activity state (never hardcoded false)
        isInPipState.value = isInPictureInPictureMode

        addOnPictureInPictureModeChangedListener { info ->
            isInPipState.value = info.isInPictureInPictureMode
        }

        // Guard launch-intent handling so configuration changes / recreate() never re-import
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
        addOnNewIntentListener { newIntent ->
            if (newIntent.action == Intent.ACTION_MAIN) {
                // Relaunching from home screen should always show the main Cadence UI, never a stale fullscreen black box
                isFullscreenState.value = false
            }
            handleIncomingIntent(newIntent)
        }

        lifecycleScope.launch {
            WindowInfoTracker.getOrCreate(this@MainActivity)
                .windowLayoutInfo(this@MainActivity)
                .collect { info ->
                    windowLayoutInfoFlow.value = info
                }
        }

        registerNetworkMonitor()
        ContextCompat.registerReceiver(
            this,
            mediaCommandReceiver,
            IntentFilter(CadencePlaybackService.ACTION_MEDIA_COMMAND),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        setContent {
            val layoutInfo by windowLayoutInfoFlow.collectAsState()
            val darkTheme = isSystemInDarkTheme()
            val expandedPlayer = isFullscreenState.value
            LaunchedEffect(expandedPlayer, darkTheme) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
                val lightIcons = expandedPlayer || darkTheme
                controller.isAppearanceLightStatusBars = !lightIcons
                controller.isAppearanceLightNavigationBars = !lightIcons
            }
            CadenceTheme {
                CadenceApp(
                    viewModel = viewModel,
                    windowLayoutInfo = layoutInfo,
                    isInPictureInPicture = isInPipState.value,
                    isFullscreen = isFullscreenState.value,
                    onToggleFullscreen = ::toggleFullscreenMode,
                    onPickLocalAudio = { pickLocalAudioLauncher.launch(arrayOf("audio/*")) },
                    onExportSnapshot = { exportSnapshotLauncher.launch("cadence-playlists.json") },
                    onImportSnapshot = { importSnapshotLauncher.launch(arrayOf("application/json", "text/*")) },
                    onOpenNewWindow = ::launchAdjacentWindow,
                    onOpenExternalYouTube = ::openTrackInYouTubeMusic,
                    webViewController = webViewControllerState.value,
                    onCopyDroppedUri = { uri ->
                        viewModel.importLocalAudioUris(listOf(uri))
                    }
                )
            }
        }

        // Warm up the retained WebView AFTER the first Compose frame has been posted to ViewRootImpl
        window.decorView.post {
            if (!isFinishing && !isDestroyed && webViewControllerState.value == null) {
                webViewControllerState.value = RetainedYouTubeWebViewController(applicationContext)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.setAppForegroundState(true)
        if (!viewModel.uiState.value.isPlaying) {
            isFullscreenState.value = false
        }
        webViewControllerState.value?.onAppForegrounded()
    }

    override fun onResume() {
        super.onResume()
        // Force a fresh HardwareRenderer paint pass after returning from Recents or cold launch
        window.decorView.post {
            window.decorView.invalidate()
            webViewControllerState.value?.onWindowResumed()
        }
    }

    override fun onStop() {
        val playing = viewModel.uiState.value.isPlaying
        viewModel.setAppForegroundState(false)
        webViewControllerState.value?.onAppBackgrounded(isPlaying = playing)
        super.onStop()
        if (playing) {
            window.decorView.post {
                webViewControllerState.value?.onAppBackgrounded(isPlaying = viewModel.uiState.value.isPlaying)
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(mediaCommandReceiver) }
        unregisterNetworkMonitor()
        if (isFinishing) {
            runCatching { webViewControllerState.value?.destroy() }
            webViewControllerState.value = null
        }
        super.onDestroy()
    }

    override fun onProvideKeyboardShortcuts(
        data: MutableList<KeyboardShortcutGroup>,
        menu: Menu?,
        deviceId: Int
    ) {
        val playbackGroup = KeyboardShortcutGroup(
            "Cadence Playback",
            listOf(
                KeyboardShortcutInfo("Play / Pause", KeyEvent.KEYCODE_SPACE, 0),
                KeyboardShortcutInfo("Seek -10s", KeyEvent.KEYCODE_J, 0),
                KeyboardShortcutInfo("Seek +10s", KeyEvent.KEYCODE_L, 0),
                KeyboardShortcutInfo("Cycle Repeat Mode", KeyEvent.KEYCODE_R, 0),
                KeyboardShortcutInfo("Target BPM +5", KeyEvent.KEYCODE_DPAD_UP, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo("Target BPM -5", KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.META_CTRL_ON)
            )
        )
        val libraryGroup = KeyboardShortcutGroup(
            "Playlist & Workspace",
            listOf(
                KeyboardShortcutInfo("Import YouTube Music Playlist", KeyEvent.KEYCODE_I, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo("Add Local Audio Files", KeyEvent.KEYCODE_O, KeyEvent.META_CTRL_ON),
                KeyboardShortcutInfo("Show Keyboard Shortcuts", KeyEvent.KEYCODE_F1, 0)
            )
        )
        data.add(playbackGroup)
        data.add(libraryGroup)
    }

    override fun onProvideAssistContent(outContent: AssistContent) {
        super.onProvideAssistContent(outContent)
        val playlistUrl = viewModel.uiState.value.activePlaylist?.sourceUrl
        if (!playlistUrl.isNullOrBlank() && playlistUrl.startsWith("https://")) {
            outContent.webUri = playlistUrl.toUri()
        }
    }

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming == null) return
        when (incoming.action) {
            Intent.ACTION_SEND -> {
                val shared = incoming.getStringExtra(Intent.EXTRA_TEXT)
                if (!shared.isNullOrBlank()) {
                    viewModel.importYouTubePlaylist(shared)
                }
            }
            Intent.ACTION_VIEW -> {
                val data = incoming.data ?: return
                if (data.scheme == "https" || data.scheme == "http") {
                    viewModel.importYouTubePlaylist(data.toString())
                } else {
                    viewModel.importLocalAudioUris(listOf(data))
                }
            }
        }
    }

    private fun toggleFullscreenMode() {
        isFullscreenState.value = !isFullscreenState.value
        // Always keep the system status bar and bottom gesture navigation bar visible
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.show(WindowInsetsCompat.Type.systemBars())
    }

    private fun launchAdjacentWindow() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            )
        }
        runCatching { startActivity(intent) }
    }

    private fun openTrackInYouTubeMusic(track: Track) {
        val videoId = track.videoId ?: return
        val url = "https://music.youtube.com/watch?v=$videoId"
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        }
    }

    private fun registerNetworkMonitor() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val activeCaps = cm.getNetworkCapabilities(cm.activeNetwork)
        val hasNet = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        viewModel.setOfflineState(!hasNet)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                runOnUiThread { viewModel.setOfflineState(false) }
            }

            override fun onLost(network: Network) {
                runOnUiThread { viewModel.setOfflineState(true) }
            }
        }
        connectivityCallback = callback
        runCatching { cm.registerDefaultNetworkCallback(callback) }
    }

    private fun unregisterNetworkMonitor() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        connectivityCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        connectivityCallback = null
    }
}
