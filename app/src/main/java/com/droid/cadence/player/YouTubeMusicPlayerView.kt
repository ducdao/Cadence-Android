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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

    /**
     * Injects a lightweight stylesheet that hides m.youtube.com's 48dp topbar, comments, and
     * related-video shelves and pins the HTML5 video player full-bleed (100vw x 100vh).
     * This guarantees 100% of the <video> surface stays inside the WebView viewport even in
     * compact/mini-player layouts, preventing Chromium IntersectionObserver/compositor stalls
     * that previously made audio cut out unless maximized.
     */
    fun buildCleanPlayerCssScript(): String = """
        (function() {
          if (document.getElementById('cadence-clean-player-css')) return;
          var style = document.createElement('style');
          style.id = 'cadence-clean-player-css';
          style.textContent =
            'html, body { margin:0 !important; padding:0 !important; overflow:hidden !important; background:#000 !important; width:100vw !important; height:100vh !important; } ' +
            'ytm-mobile-topbar-renderer, .mobile-topbar-header, ytm-single-column-watch-next-results-renderer, ' +
            'ytm-pivot-bar-renderer, ytm-companion-slot, ytm-mealbar-promo-renderer, ytm-promoted-sparkles-web-renderer, ' +
            'ytm-app > header, #header-bar, .related-chips-slot-wrapper, ytm-item-section-renderer { display:none !important; } ' +
            '#player-container-id, .player-container, #player, .html5-video-player { ' +
            '  position:fixed !important; top:0 !important; left:0 !important; right:0 !important; bottom:0 !important; ' +
            '  width:100vw !important; height:100vh !important; max-width:100vw !important; max-height:100vh !important; ' +
            '  margin:0 !important; padding:0 !important; z-index:99999 !important; background:#000 !important; } ' +
            'video.html5-main-video, video { ' +
            '  position:fixed !important; top:0 !important; left:0 !important; ' +
            '  width:100vw !important; height:100vh !important; object-fit:contain !important; }';
          (document.head || document.documentElement).appendChild(style);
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
        return buildBackgroundVisibilityShim() + "\n" + buildCleanPlayerCssScript() + "\n" + """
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
                      mp.setPlaybackQualityRange('small', 'medium');
                    }
                    if (typeof mp.setPlaybackQuality === 'function') {
                      mp.setPlaybackQuality('small');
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
                    reportVideoState(v, true);
                  });
                  v.addEventListener('waiting', function() {
                    reportVideoState(v, true);
                  });
                  v.addEventListener('volumechange', function() {
                    if (window.__cadenceShouldPlay && window.__cadenceNeedsUnmute && (v.muted || v.volume === 0)) {
                      ensureUnmuted(v);
                    }
                  });
                  v.addEventListener('pause', function() {
                    reportVideoState(v, true);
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
                    reportVideoState(v, true);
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
                reportVideoState(v, false);
              }
              function reportVideoState(v, force) {
                // Skip JNI bridge telemetry while app is backgrounded or on non-Player tabs (Queue/Library/Settings)
                // to prevent unnecessary 2-second Compose full-tree recompositions while browsing the Queue
                if (!window.__cadenceBgMode && window.__cadenceTelemetryEnabled !== false && window.CadenceBridge && isFinite(v.duration)) {
                  var sec = Math.floor(v.currentTime || 0);
                  var active = !v.paused && !v.ended && v.readyState >= 3;
                  if (force || sec !== window.__cadenceLastReportedSec || active !== window.__cadenceLastReportedActive) {
                    window.__cadenceLastReportedSec = sec;
                    window.__cadenceLastReportedActive = active;
                    window.CadenceBridge.reportState(v.currentTime || 0, v.duration || 0, active, v.playbackRate || 1.0);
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
        // Use LAYER_TYPE_NONE so the hardware-accelerated Window composites Chromium's GL video
        // directly without allocating an extra offscreen FBO texture copy on every video frame.
        runCatching {
            webView.setLayerType(View.LAYER_TYPE_NONE, null)
        }
        webView.setBackgroundColor(android.graphics.Color.BLACK)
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
                view?.evaluateJavascript(
                    YouTubeSpeedScript.buildBackgroundVisibilityShim() + "\n" +
                        YouTubeSpeedScript.buildCleanPlayerCssScript(),
                    null
                )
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
        interactive: Boolean = true
    ) {
        val desiredFocusability = if (interactive) {
            ViewGroup.FOCUS_AFTER_DESCENDANTS
        } else {
            ViewGroup.FOCUS_BLOCK_DESCENDANTS
        }
        if (container.descendantFocusability != desiredFocusability) {
            container.descendantFocusability = desiredFocusability
        }
        container.clipChildren = false
        container.clipToOutline = false

        // Always keep WebView at native 1.0x scale and MATCH_PARENT (zero GPU FBO rescaling overhead).
        // Clean full-bleed player CSS ensures 100% of <video> fills the container cleanly at every size.
        if (webView.scaleX != 1f) webView.scaleX = 1f
        if (webView.scaleY != 1f) webView.scaleY = 1f

        val currentParent = webView.parent as? ViewGroup
        if (currentParent === container) {
            val lp = webView.layoutParams
            if (lp == null || lp.width != ViewGroup.LayoutParams.MATCH_PARENT || lp.height != ViewGroup.LayoutParams.MATCH_PARENT) {
                webView.layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            return
        }
        currentParent?.removeView(webView)
        container.addView(
            webView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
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
        const val MINI_PLAYER_WIDTH_DP = 128f
        const val MINI_PLAYER_HEIGHT_DP = 72f
    }
}

private class NonInteractiveMiniFrame(context: Context) : FrameLayout(context) {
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
    // Do NOT apply Compose .clip(RoundedCornerShape) to AndroidView(WebView):
    // software/offscreen rounded clipping on a hardware-composited HTML5 video surface causes
    // CPU-GPU sync stalls and audio dropouts unless fullscreen.
    val stageModifier = if (isFullscreen) {
        modifier.fillMaxSize()
    } else {
        modifier
            .aspectRatio(16f / 9f)
            .heightIn(min = 180.dp, max = 320.dp)
    }

    Box(
        modifier = stageModifier,
        contentAlignment = Alignment.Center
    ) {
        val hostRef = remember(controller) { arrayOfNulls<FrameLayout>(1) }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                FrameLayout(ctx).also { frame ->
                    hostRef[0] = frame
                    controller.attachTo(frame, interactive = true)
                }
            },
            update = { frame ->
                hostRef[0] = frame
                controller.attachTo(frame, interactive = true)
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
 * Visible, unclipped foreground mini-player video stage (128x72dp 16:9, native 1.0x scale)
 * docked above the bottom navigation bar on Queue/Library/Settings tabs. Combined with
 * full-bleed player CSS, 100% of the <video> surface stays visible with zero offscreen FBO
 * scaling or rounded-clip compositor stalls.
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
            .height(RetainedYouTubeWebViewController.MINI_PLAYER_HEIGHT_DP.dp),
        factory = { ctx ->
            NonInteractiveMiniFrame(ctx).also { frame ->
                hostRef[0] = frame
                controller.attachTo(frame, interactive = false)
            }
        },
        update = { frame ->
            hostRef[0] = frame
            controller.attachTo(frame, interactive = false)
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
                controller.attachTo(frame, interactive = false)
            }
        },
        update = { frame ->
            hostRef[0] = frame
            controller.attachTo(frame, interactive = false)
        }
    )
    DisposableEffect(controller) {
        onDispose {
            hostRef[0]?.let { controller.detachIfOwnedBy(it) }
        }
    }
}
