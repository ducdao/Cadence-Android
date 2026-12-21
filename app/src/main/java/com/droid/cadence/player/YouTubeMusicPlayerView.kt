package com.droid.cadence.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale

/**
 * WebView subclass that keeps HTML5 media playback active when the Activity enters the background
 * or the user switches tabs, paired with CadencePlaybackService (mediaPlayback foreground service).
 */
class BackgroundCapableWebView(context: Context) : WebView(context) {
    @Volatile
    var keepPlayingInBackground: Boolean = true

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (keepPlayingInBackground && visibility != View.VISIBLE) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        if (keepPlayingInBackground && visibility != View.VISIBLE) {
            super.onVisibilityChanged(changedView, View.VISIBLE)
        } else {
            super.onVisibilityChanged(changedView, visibility)
        }
    }

    /**
     * Critical on Android 7–16 Chromium WebView: AwContents listens to onVisibilityAggregated(false)
     * during Activity.onStop() and calls WebContents.onHide(), which hard-pauses HTML5 media.
     * Keeping this aggregated state visible while audio is actively playing prevents background auto-stop.
     */
    override fun onVisibilityAggregated(isVisible: Boolean) {
        if (keepPlayingInBackground && !isVisible) {
            super.onVisibilityAggregated(true)
        } else {
            super.onVisibilityAggregated(isVisible)
        }
    }
}

class CadenceWebBridge(
    private val onPlaybackTelemetry: (positionSec: Int, durationSec: Int, playing: Boolean, appliedRate: Float) -> Unit,
    private val onTrackEnded: () -> Unit
) {
    @JavascriptInterface
    fun reportState(positionSec: Double, durationSec: Double, playing: Boolean, appliedRate: Double) {
        onPlaybackTelemetry(
            positionSec.toInt().coerceAtLeast(0),
            durationSec.toInt().coerceAtLeast(0),
            playing,
            appliedRate.toFloat()
        )
    }

    @JavascriptInterface
    fun reportEnded() {
        onTrackEnded()
    }
}

object YouTubeSpeedScript {

    /**
     * Prevents YouTube's mobile web player from pausing playback when the Android app moves
     * into the background or the screen locks (overrides Page Visibility API state).
     */
    fun buildBackgroundVisibilityShim(): String = """
        (function() {
          if (window.__cadenceBgShimInstalled) return;
          window.__cadenceBgShimInstalled = true;
          try {
            Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
            Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
            Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
            Object.defineProperty(document, 'webkitVisibilityState', { get: function() { return 'visible'; }, configurable: true });
          } catch (e) {}
          var blockEvent = function(e) {
            if (window.__cadenceShouldPlay) {
              window.__cadenceLastBgEvent = Date.now();
              e.stopImmediatePropagation();
            }
          };
          document.addEventListener('visibilitychange', blockEvent, true);
          document.addEventListener('webkitvisibilitychange', blockEvent, true);
          window.addEventListener('pagehide', blockEvent, true);
          window.addEventListener('blur', blockEvent, true);
        })();
    """.trimIndent()

    fun buildEnforcementScript(
        rate: Float,
        preservePitch: Boolean,
        shouldPlay: Boolean,
        repeatOne: Boolean = false,
        ensureUnmute: Boolean = false,
        audioSaverMode: Boolean = true
    ): String {
        val safeRate = String.format(Locale.US, "%.4f", rate.coerceIn(0.50f, 2.00f))
        val pitchJs = if (preservePitch) "true" else "false"
        val playJs = if (shouldPlay) "true" else "false"
        val repeatJs = if (repeatOne) "true" else "false"
        val saverJs = if (audioSaverMode) "true" else "false"
        val unmuteResetJs = if (ensureUnmute) {
            "window.__cadenceNeedsUnmute = true; window.__cadenceUnmuteStableTicks = 0;"
        } else {
            ""
        }
        return buildBackgroundVisibilityShim() + "\n" + """
            (function() {
              window.__cadenceTargetRate = $safeRate;
              window.__cadencePreservePitch = $pitchJs;
              window.__cadenceShouldPlay = $playJs;
              window.__cadenceRepeatOne = $repeatJs;
              window.__cadenceAudioSaver = $saverJs;
              $unmuteResetJs
              function applyAudioSaverQuality() {
                if (!window.__cadenceAudioSaver || window.__cadenceQualityAppliedFor === location.href) return;
                try {
                  var mp = document.getElementById('movie_player');
                  if (mp) {
                    if (typeof mp.setPlaybackQualityRange === 'function') {
                      mp.setPlaybackQualityRange('tiny', 'small');
                    }
                    if (typeof mp.setPlaybackQuality === 'function') {
                      mp.setPlaybackQuality('tiny');
                    }
                    window.__cadenceQualityAppliedFor = location.href;
                  }
                } catch (e) {}
              }
              function ensureUnmuted(v) {
                if (!window.__cadenceNeedsUnmute) return;
                try {
                  var unmuteBtns = document.querySelectorAll(
                    'button.ytp-unmute, .ytp-unmute, button.ytm-unmute-button, button[aria-label*="Unmute" i], button[aria-label*="unmute" i]'
                  );
                  var clickedBanner = false;
                  for (var i = 0; i < unmuteBtns.length; i++) {
                    var b = unmuteBtns[i];
                    if (b && b.offsetParent !== null) {
                      b.click();
                      clickedBanner = true;
                    }
                  }
                  if (v.muted || v.volume === 0 || clickedBanner) {
                    var mp = document.getElementById('movie_player');
                    if (mp) {
                      if (typeof mp.unMute === 'function') mp.unMute();
                      if (typeof mp.setVolume === 'function') mp.setVolume(100);
                    }
                    if (v.muted) v.muted = false;
                    if (v.volume === 0) v.volume = 1.0;
                  }
                  if (!v.paused && !v.muted && v.volume > 0 && !clickedBanner) {
                    window.__cadenceUnmuteStableTicks = (window.__cadenceUnmuteStableTicks || 0) + 1;
                    if (window.__cadenceUnmuteStableTicks >= 2) {
                      window.__cadenceNeedsUnmute = false;
                    }
                  }
                } catch (e) {}
              }
              function applyCadence() {
                var v = document.querySelector('video');
                if (!v) return;
                try {
                  if (v.loop !== window.__cadenceRepeatOne) {
                    v.loop = window.__cadenceRepeatOne;
                  }
                  if (v.preservesPitch !== window.__cadencePreservePitch) {
                    v.preservesPitch = window.__cadencePreservePitch;
                    v.webkitPreservesPitch = window.__cadencePreservePitch;
                    v.mozPreservesPitch = window.__cadencePreservePitch;
                  }
                  if (Math.abs(v.playbackRate - window.__cadenceTargetRate) > 0.02) {
                    v.playbackRate = window.__cadenceTargetRate;
                  }
                } catch (e) {}
                if (window.__cadenceShouldPlay) {
                  applyAudioSaverQuality();
                  ensureUnmuted(v);
                  if (window.__cadenceBgMode && v.paused && !v.ended) {
                    v.play().catch(function(){});
                  }
                }
                if (!v.__cadenceHooked) {
                  v.__cadenceHooked = true;
                  v.addEventListener('ratechange', function() {
                    if (Math.abs(v.playbackRate - window.__cadenceTargetRate) > 0.02) {
                      v.playbackRate = window.__cadenceTargetRate;
                    }
                  });
                  v.addEventListener('playing', function() {
                    if (window.__cadenceShouldPlay) {
                      applyAudioSaverQuality();
                      ensureUnmuted(v);
                    }
                  });
                  v.addEventListener('volumechange', function() {
                    if (window.__cadenceShouldPlay && window.__cadenceNeedsUnmute && (v.muted || v.volume === 0)) {
                      ensureUnmuted(v);
                    }
                  });
                  v.addEventListener('pause', function() {
                    var inBg = !!window.__cadenceBgMode || (Date.now() - (window.__cadenceLastBgEvent || 0)) < 3500;
                    if (window.__cadenceShouldPlay && inBg && !v.ended) {
                      setTimeout(function() {
                        if (window.__cadenceShouldPlay && v.paused && !v.ended) {
                          v.play().catch(function(){});
                        }
                      }, 160);
                    }
                  });
                  v.addEventListener('ended', function() {
                    if (window.__cadenceRepeatOne) {
                      try {
                        v.currentTime = 0;
                        v.playbackRate = window.__cadenceTargetRate;
                        v.muted = false;
                        v.play().catch(function(){});
                      } catch (e) {}
                    } else if (window.CadenceBridge) {
                      window.CadenceBridge.reportEnded();
                    }
                  });
                }
                // Skip JNI bridge telemetry while app is backgrounded or on non-Player tabs (Queue/Library/Settings)
                // to prevent unnecessary 2-second Compose full-tree recompositions while browsing the Queue
                if (!window.__cadenceBgMode && window.__cadenceTelemetryEnabled !== false && window.CadenceBridge && isFinite(v.duration)) {
                  var sec = Math.floor(v.currentTime || 0);
                  if (sec !== window.__cadenceLastReportedSec || v.paused !== window.__cadenceLastReportedPaused) {
                    window.__cadenceLastReportedSec = sec;
                    window.__cadenceLastReportedPaused = v.paused;
                    window.CadenceBridge.reportState(v.currentTime || 0, v.duration || 0, !v.paused, v.playbackRate || 1.0);
                  }
                }
              }
              window.__cadenceApplyFn = applyCadence;
              applyCadence();
              var vNow = document.querySelector('video');
              if (vNow) {
                if (window.__cadenceShouldPlay) {
                  applyAudioSaverQuality();
                  ensureUnmuted(vNow);
                  if (vNow.paused && !vNow.ended) {
                    vNow.play().catch(function(){});
                  }
                } else if (!window.__cadenceShouldPlay && !vNow.paused) {
                  vNow.pause();
                }
              }
              if (window.__cadenceTimer) {
                clearInterval(window.__cadenceTimer);
              }
              window.__cadenceTimer = setInterval(applyCadence, window.__cadenceBgMode ? 5000 : 2000);
            })();
        """.trimIndent()
    }

    fun buildBackgroundModeScript(inBackground: Boolean): String = """
        (function() {
          window.__cadenceBgMode = ${if (inBackground) "true" else "false"};
          ${if (inBackground) "window.__cadenceLastBgEvent = Date.now();" else ""}
          if (window.__cadenceTimer && window.__cadenceApplyFn) {
            clearInterval(window.__cadenceTimer);
            window.__cadenceTimer = setInterval(window.__cadenceApplyFn, window.__cadenceBgMode ? 5000 : 2000);
          }
          if (window.__cadenceBgMode && window.__cadenceShouldPlay) {
            var v = document.querySelector('video');
            if (v && v.paused && !v.ended) {
              v.play().catch(function(){});
            }
          }
        })();
    """.trimIndent()

    fun buildTelemetryEnabledScript(enabled: Boolean): String = """
        (function() {
          window.__cadenceTelemetryEnabled = ${if (enabled) "true" else "false"};
        })();
    """.trimIndent()

    fun buildSeekScript(deltaSeconds: Int): String = """
        (function() {
          var v = document.querySelector('video');
          if (v && isFinite(v.currentTime)) {
            v.currentTime = Math.max(0, v.currentTime + ($deltaSeconds));
          }
        })();
    """.trimIndent()
}

/**
 * Single retained WebView host so switching tabs on phone or minimizing the app NEVER destroys
 * the active YouTube player or interrupts background audio.
 */
@Stable
@SuppressLint("SetJavaScriptEnabled")
class RetainedYouTubeWebViewController(context: Context) {

    val webView: BackgroundCapableWebView = BackgroundCapableWebView(context.applicationContext)
    private var loadedVideoId: String? = null
    private var currentRate: Float = 1.0f
    private var currentPitch: Boolean = true
    private var currentPlaying: Boolean = false
    private var currentRepeatOne: Boolean = false
    private var currentAudioSaver: Boolean = true
    private var telemetryEnabled: Boolean = true
    private var webViewSleeping: Boolean = false
    private var pendingSleepRunnable: Runnable? = null

    private var telemetryCallback: ((Int, Int, Boolean, Float) -> Unit)? = null
    private var endedCallback: (() -> Unit)? = null

    init {
        // CRITICAL: Never let Android waive/downgrade the WebView renderer process priority when
        // switching tabs, occluded, or backgrounded (default waivedWhenNotVisible=true causes audio dropouts).
        runCatching {
            webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        }
        // Dedicated hardware layer isolates WebView compositing from Compose Surface/LazyColumn redraws
        runCatching {
            webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        webView.isHorizontalScrollBarEnabled = false
        webView.isVerticalScrollBarEnabled = false
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportZoom(false)
            userAgentString =
                "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        }
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(
            CadenceWebBridge(
                onPlaybackTelemetry = { pos, dur, playing, applied ->
                    webView.post { telemetryCallback?.invoke(pos, dur, playing, applied) }
                },
                onTrackEnded = {
                    webView.post { endedCallback?.invoke() }
                }
            ),
            "CadenceBridge"
        )
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val host = request?.url?.host ?: return true
                val allowed = host.endsWith("youtube.com") ||
                    host.endsWith("google.com") ||
                    host.endsWith("youtu.be")
                return !allowed
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                view?.evaluateJavascript(YouTubeSpeedScript.buildBackgroundVisibilityShim(), null)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.evaluateJavascript(
                    YouTubeSpeedScript.buildTelemetryEnabledScript(telemetryEnabled) + "\n" +
                        YouTubeSpeedScript.buildEnforcementScript(
                            rate = currentRate,
                            preservePitch = currentPitch,
                            shouldPlay = currentPlaying,
                            repeatOne = currentRepeatOne,
                            ensureUnmute = true,
                            audioSaverMode = currentAudioSaver
                        ),
                    null
                )
            }
        }
    }

    fun bindCallbacks(
        onTelemetry: (Int, Int, Boolean, Float) -> Unit,
        onEnded: () -> Unit
    ) {
        telemetryCallback = onTelemetry
        endedCallback = onEnded
    }

    fun syncState(
        videoId: String?,
        playlistId: String?,
        rate: Float,
        preservePitch: Boolean,
        isPlaying: Boolean,
        repeatOne: Boolean,
        audioSaverMode: Boolean = true
    ) {
        val videoChanged = loadedVideoId != videoId
        val playStarted = !currentPlaying && isPlaying
        val paramsChanged = kotlin.math.abs(currentRate - rate) > 0.005f ||
            currentPitch != preservePitch ||
            currentPlaying != isPlaying ||
            currentRepeatOne != repeatOne ||
            currentAudioSaver != audioSaverMode

        currentRate = rate
        currentPitch = preservePitch
        currentPlaying = isPlaying
        currentRepeatOne = repeatOne
        currentAudioSaver = audioSaverMode
        webView.keepPlayingInBackground = isPlaying

        if (videoId.isNullOrBlank()) {
            if (loadedVideoId != null) {
                loadedVideoId = null
                webView.loadUrl("about:blank")
                sleepWebViewSoon()
            }
            return
        }

        if (isPlaying || videoChanged) {
            wakeWebView()
        }

        // Load direct video watch URL so Cadence controls queue order, Repeat 1, and per-track BPM cleanly
        val url = "https://m.youtube.com/watch?v=$videoId"

        if (videoChanged) {
            loadedVideoId = videoId
            webView.loadUrl(url)
        } else if (paramsChanged) {
            webView.evaluateJavascript(
                YouTubeSpeedScript.buildEnforcementScript(
                    rate = rate,
                    preservePitch = preservePitch,
                    shouldPlay = isPlaying,
                    repeatOne = repeatOne,
                    ensureUnmute = playStarted,
                    audioSaverMode = audioSaverMode
                ),
                null
            )
            if (!isPlaying) {
                // Suspend Chromium WebView timers once paused to drop idle CPU/battery draw to ~0%
                sleepWebViewSoon()
            }
        }
    }

    private fun wakeWebView() {
        pendingSleepRunnable?.let { webView.removeCallbacks(it) }
        pendingSleepRunnable = null
        if (webViewSleeping) {
            webViewSleeping = false
            runCatching {
                webView.onResume()
                webView.resumeTimers()
            }
        }
    }

    private fun sleepWebViewSoon() {
        pendingSleepRunnable?.let { webView.removeCallbacks(it) }
        val r = Runnable {
            if (!currentPlaying && !webViewSleeping) {
                webViewSleeping = true
                runCatching {
                    webView.onPause()
                    webView.pauseTimers()
                }
            }
        }
        pendingSleepRunnable = r
        webView.postDelayed(r, 350L)
    }

    fun onAppBackgrounded(isPlaying: Boolean) {
        webView.keepPlayingInBackground = isPlaying
        if (isPlaying && loadedVideoId != null) {
            wakeWebView()
            runCatching {
                webView.onResume()
                webView.resumeTimers()
            }
            webView.evaluateJavascript(YouTubeSpeedScript.buildBackgroundModeScript(true), null)
        } else {
            sleepWebViewSoon()
        }
    }

    fun onAppForegrounded() {
        if (loadedVideoId != null) {
            webView.evaluateJavascript(YouTubeSpeedScript.buildBackgroundModeScript(false), null)
        }
    }

    fun setTelemetryEnabled(enabled: Boolean) {
        if (telemetryEnabled == enabled) return
        telemetryEnabled = enabled
        if (loadedVideoId != null) {
            webView.evaluateJavascript(YouTubeSpeedScript.buildTelemetryEnabledScript(enabled), null)
        }
    }

    fun seekBy(deltaSeconds: Int) {
        if (loadedVideoId != null) {
            webView.evaluateJavascript(YouTubeSpeedScript.buildSeekScript(deltaSeconds), null)
        }
    }

    fun attachTo(
        container: ViewGroup,
        interactive: Boolean = true,
        miniScaled: Boolean = false
    ) {
        val desiredFocusability = if (interactive) {
            ViewGroup.FOCUS_AFTER_DESCENDANTS
        } else {
            ViewGroup.FOCUS_BLOCK_DESCENDANTS
        }
        if (container.descendantFocusability != desiredFocusability) {
            container.descendantFocusability = desiredFocusability
        }
        container.clipChildren = true

        val density = container.resources.displayMetrics.density
        val desiredScale = if (miniScaled) MINI_PLAYER_WIDTH_DP / FULL_VIEWPORT_WIDTH_DP else 1f
        val desiredW = if (miniScaled) (FULL_VIEWPORT_WIDTH_DP * density).toInt() else ViewGroup.LayoutParams.MATCH_PARENT
        val desiredH = if (miniScaled) (FULL_VIEWPORT_HEIGHT_DP * density).toInt() else ViewGroup.LayoutParams.MATCH_PARENT

        if (webView.pivotX != 0f) webView.pivotX = 0f
        if (webView.pivotY != 0f) webView.pivotY = 0f
        if (webView.scaleX != desiredScale) webView.scaleX = desiredScale
        if (webView.scaleY != desiredScale) webView.scaleY = desiredScale

        val currentParent = webView.parent as? ViewGroup
        if (currentParent === container) {
            val lp = webView.layoutParams
            if (lp == null || lp.width != desiredW || lp.height != desiredH) {
                webView.layoutParams = FrameLayout.LayoutParams(desiredW, desiredH)
            }
            return
        }
        currentParent?.removeView(webView)
        container.addView(webView, FrameLayout.LayoutParams(desiredW, desiredH))
        if (currentPlaying) {
            wakeWebView()
            runCatching {
                webView.onResume()
                webView.resumeTimers()
            }
        }
    }

    fun detachIfOwnedBy(container: ViewGroup) {
        if (webView.parent === container) {
            container.removeView(webView)
        }
    }

    fun destroy() {
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.keepPlayingInBackground = false
        webView.loadUrl("about:blank")
        webView.destroy()
    }

    companion object {
        const val FULL_VIEWPORT_WIDTH_DP = 320f
        const val FULL_VIEWPORT_HEIGHT_DP = 180f
        const val MINI_PLAYER_WIDTH_DP = 112f
        const val MINI_PLAYER_HEIGHT_DP = 63f
    }
}

private class NonInteractiveMiniFrame(context: Context) : FrameLayout(context) {
    init {
        clipChildren = true
        clipToPadding = true
    }

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = true

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent?): Boolean = false
}

@Composable
fun YouTubeMusicWebPlayerStage(
    controller: RetainedYouTubeWebViewController,
    isFullscreen: Boolean,
    modifier: Modifier = Modifier
) {
    val containerModifier = if (isFullscreen) {
        modifier.fillMaxSize()
    } else {
        modifier
            .heightIn(min = 180.dp, max = 300.dp)
            .clip(RoundedCornerShape(20.dp))
    }

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center
    ) {
        val hostRef = remember(controller) { arrayOfNulls<FrameLayout>(1) }
        AndroidView(
            modifier = if (isFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier.aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
            },
            factory = { ctx ->
                FrameLayout(ctx).also { frame ->
                    hostRef[0] = frame
                    controller.attachTo(frame, interactive = true, miniScaled = false)
                }
            },
            update = { frame ->
                hostRef[0] = frame
                controller.attachTo(frame, interactive = true, miniScaled = false)
            }
        )
        DisposableEffect(controller) {
            onDispose {
                hostRef[0]?.let { controller.detachIfOwnedBy(it) }
            }
        }
    }
}

/**
 * Visible, un-occluded foreground mini-player video stage (112x63dp 16:9) docked above the
 * bottom navigation bar on Queue/Library/Settings tabs. Keeps the WebView at full 320x180dp
 * layout dimensions scaled cleanly on the GPU so Android/Chromium never occludes or throttles
 * the active YouTube audio/video compositor while browsing the queue.
 */
@Composable
fun YouTubeMiniPlayerStage(
    controller: RetainedYouTubeWebViewController,
    modifier: Modifier = Modifier
) {
    val hostRef = remember(controller) { arrayOfNulls<FrameLayout>(1) }
    AndroidView(
        modifier = modifier
            .width(RetainedYouTubeWebViewController.MINI_PLAYER_WIDTH_DP.dp)
            .height(RetainedYouTubeWebViewController.MINI_PLAYER_HEIGHT_DP.dp)
            .clip(RoundedCornerShape(12.dp)),
        factory = { ctx ->
            NonInteractiveMiniFrame(ctx).also { frame ->
                hostRef[0] = frame
                controller.attachTo(frame, interactive = false, miniScaled = true)
            }
        },
        update = { frame ->
            hostRef[0] = frame
            controller.attachTo(frame, interactive = false, miniScaled = true)
        }
    )
    DisposableEffect(controller) {
        onDispose {
            hostRef[0]?.let { controller.detachIfOwnedBy(it) }
        }
    }
}

/**
 * Full-size 16:9 (320x180dp) host used solely in Picture-in-Picture mode.
 */
@Composable
fun BackgroundYouTubeHost(
    controller: RetainedYouTubeWebViewController
) {
    val hostRef = remember(controller) { arrayOfNulls<FrameLayout>(1) }
    AndroidView(
        modifier = Modifier
            .width(320.dp)
            .height(180.dp),
        factory = { ctx ->
            FrameLayout(ctx).also { frame ->
                hostRef[0] = frame
                controller.attachTo(frame, interactive = false, miniScaled = false)
            }
        },
        update = { frame ->
            hostRef[0] = frame
            controller.attachTo(frame, interactive = false, miniScaled = false)
        }
    )
    DisposableEffect(controller) {
        onDispose {
            hostRef[0]?.let { controller.detachIfOwnedBy(it) }
        }
    }
}
