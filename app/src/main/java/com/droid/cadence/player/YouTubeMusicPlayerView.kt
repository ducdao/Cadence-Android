package com.droid.cadence.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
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
    // Only keep Chromium visible in background while audio is actively playing;
    // leaving this true while paused can confuse Window surface lifecycle on Activity resume.
    @Volatile
    var keepPlayingInBackground: Boolean = false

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
    private val onTrackEnded: () -> Unit,
    private val onListenProgress: (scanId: String, progress: Float, elapsedMs: Int, audioLevel: Float, playbackRate: Float) -> Unit = { _, _, _, _, _ -> },
    private val onListenResult: (scanId: String, fluxCsv: String, frameRate: Double, avgPlaybackRate: Float) -> Unit = { _, _, _, _ -> },
    private val onListenFallback: (scanId: String, reason: String) -> Unit = { _, _ -> }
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

    @JavascriptInterface
    fun reportListenProgress(
        scanId: String,
        progress: Double,
        elapsedMs: Int,
        audioLevel: Double,
        playbackRate: Double
    ) {
        onListenProgress(
            scanId,
            progress.toFloat().coerceIn(0f, 1f),
            elapsedMs.coerceAtLeast(0),
            audioLevel.toFloat().coerceIn(0f, 1f),
            playbackRate.toFloat().coerceIn(0.5f, 2.0f)
        )
    }

    @JavascriptInterface
    fun reportListenResult(
        scanId: String,
        fluxCsv: String,
        frameRate: Double,
        avgPlaybackRate: Double
    ) {
        onListenResult(
            scanId,
            fluxCsv,
            frameRate,
            avgPlaybackRate.toFloat().coerceIn(0.5f, 2.0f)
        )
    }

    @JavascriptInterface
    fun reportListenFallback(scanId: String, reason: String) {
        onListenFallback(scanId, reason)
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
            '  width:100vw !important; height:100vh !important; object-fit:contain !important; } ' +
            'body.cadence-mini-mode .ytp-chrome-top, body.cadence-mini-mode .ytp-chrome-bottom, ' +
            'body.cadence-mini-mode .ytp-gradient-top, body.cadence-mini-mode .ytp-gradient-bottom, ' +
            'body.cadence-mini-mode .player-controls-content, body.cadence-mini-mode ytm-custom-control, ' +
            'body.cadence-mini-mode .ytp-spinner, body.cadence-mini-mode .ytp-bezel { display:none !important; }';
          (document.head || document.documentElement).appendChild(style);
        })();
    """.trimIndent()

    fun buildMiniModeScript(miniMode: Boolean): String = """
        (function() {
          window.__cadenceMiniMode = ${if (miniMode) "true" else "false"};
          if (document.body) {
            if (window.__cadenceMiniMode) {
              document.body.classList.add('cadence-mini-mode');
            } else {
              document.body.classList.remove('cadence-mini-mode');
            }
          }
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
                  var inTransition = !!window.__cadenceBgMode || (Date.now() - (window.__cadenceLastReparentAt || 0)) < 2500;
                  if (inTransition && v.paused && !v.ended) {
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
                    var inBgOrReparent = !!window.__cadenceBgMode ||
                      (Date.now() - (window.__cadenceLastBgEvent || 0)) < 3500 ||
                      (Date.now() - (window.__cadenceLastReparentAt || 0)) < 2500;
                    if (window.__cadenceShouldPlay && inBgOrReparent && !v.ended) {
                      setTimeout(function() {
                        if (window.__cadenceShouldPlay && v.paused && !v.ended) {
                          v.play().catch(function(){});
                        }
                      }, 120);
                    } else {
                      reportVideoState(v, true);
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
              var intervalMs = window.__cadenceBgMode ? 5000 : (window.__cadenceTelemetryEnabled === false ? 4000 : 2000);
              window.__cadenceTimer = setInterval(applyCadence, intervalMs);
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
          if (window.__cadenceTimer && window.__cadenceApplyFn) {
            clearInterval(window.__cadenceTimer);
            var intervalMs = window.__cadenceBgMode ? 5000 : (window.__cadenceTelemetryEnabled === false ? 4000 : 2000);
            window.__cadenceTimer = setInterval(window.__cadenceApplyFn, intervalMs);
          }
          ${if (enabled) """
          var v = document.querySelector('video');
          if (v && window.__cadenceShouldPlay && (Date.now() - (window.__cadenceLastReparentAt || 0)) < 2500 && v.paused && !v.ended) {
            v.play().catch(function(){});
          }
          if (window.__cadenceApplyFn) {
            window.__cadenceApplyFn();
          }
          """.trimIndent() else ""}
        })();
    """.trimIndent()

    fun buildReparentGuardScript(): String = """
        (function() {
          window.__cadenceLastReparentAt = Date.now();
        })();
    """.trimIndent()

    fun buildResumeAfterReparentScript(): String = """
        (function() {
          window.__cadenceLastReparentAt = Date.now();
          if (!window.__cadenceShouldPlay) return;
          var v = document.querySelector('video');
          if (v) {
            if (Math.abs(v.playbackRate - (window.__cadenceTargetRate || 1.0)) > 0.02) {
              v.playbackRate = window.__cadenceTargetRate || 1.0;
            }
            if (v.paused && !v.ended) {
              v.play().catch(function(){});
            }
          }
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

    /**
     * Stops any active Web Audio live BPM listening session without disturbing video playback.
     */
    fun buildLiveListenStopScript(): String = """
        (function() {
          var st = window.__cadenceListenState;
          if (!st) return;
          st.active = false;
          try { if (st.waitTimer) clearInterval(st.waitTimer); } catch (e) {}
          try { if (st.sampleTimer) clearInterval(st.sampleTimer); } catch (e) {}
          try {
            if (st.stream && typeof st.stream.getTracks === 'function') {
              var tracks = st.stream.getTracks();
              for (var i = 0; i < tracks.length; i++) {
                try { tracks[i].stop(); } catch (e) {}
              }
            }
          } catch (e) {}
          try { if (st.ctx && typeof st.ctx.close === 'function') st.ctx.close().catch(function(){}); } catch (e) {}
          window.__cadenceListenState = null;
        })();
    """.trimIndent()

    /**
     * Listens to the playing HTML5 <video> element via read-only video.captureStream() +
     * AudioContext AnalyserNode (NEVER createMediaElementSource, so audio output is never muted
     * or disrupted even on cross-origin progressive videos). Computes multi-band perceptual
     * spectral flux frames (~50 Hz) for [targetDurationMs] of audible audio and sends them to
     * CadenceBridge for on-device BPM estimation. Automatically triggers reportListenFallback if
     * Web Audio capture is unavailable or silent (CORS/MSE restriction).
     */
    fun buildLiveListenStartScript(scanId: String, targetDurationMs: Int = 15000): String {
        val safeId = scanId.replace("\\", "").replace("'", "")
        val safeDuration = targetDurationMs.coerceIn(4000, 35000)
        return buildLiveListenStopScript() + "\n" + """
            (function() {
              var scanId = '$safeId';
              var targetMs = $safeDuration;
              var st = { id: scanId, active: true, waitTimer: null, sampleTimer: null, ctx: null, stream: null };
              window.__cadenceListenState = st;

              function cleanup() {
                st.active = false;
                try { if (st.waitTimer) clearInterval(st.waitTimer); } catch (e) {}
                try { if (st.sampleTimer) clearInterval(st.sampleTimer); } catch (e) {}
                try {
                  if (st.stream && typeof st.stream.getTracks === 'function') {
                    var tracks = st.stream.getTracks();
                    for (var i = 0; i < tracks.length; i++) {
                      try { tracks[i].stop(); } catch (e) {}
                    }
                  }
                } catch (e) {}
                try { if (st.ctx && typeof st.ctx.close === 'function') st.ctx.close().catch(function(){}); } catch (e) {}
                if (window.__cadenceListenState === st) window.__cadenceListenState = null;
              }

              function fallback(reason) {
                if (!st.active) return;
                cleanup();
                if (window.CadenceBridge && typeof window.CadenceBridge.reportListenFallback === 'function') {
                  window.CadenceBridge.reportListenFallback(scanId, reason || 'unavailable');
                }
              }

              function startAnalyser(v) {
                if (!st.active) return;
                var AudioCtx = window.AudioContext || window.webkitAudioContext;
                if (!AudioCtx) {
                  fallback('no_audio_context');
                  return;
                }
                var stream = null;
                try {
                  if (typeof v.captureStream === 'function') {
                    stream = v.captureStream();
                  } else if (typeof v.mozCaptureStream === 'function') {
                    stream = v.mozCaptureStream();
                  }
                } catch (e) {
                  fallback('capture_security_error');
                  return;
                }
                if (!stream) {
                  fallback('capture_unsupported');
                  return;
                }
                st.stream = stream;

                var ctx = null;
                var analyser = null;
                try {
                  ctx = new AudioCtx();
                  st.ctx = ctx;
                  if (ctx.state === 'suspended' && typeof ctx.resume === 'function') {
                    ctx.resume().catch(function(){});
                  }
                  var src = ctx.createMediaStreamSource(stream);
                  analyser = ctx.createAnalyser();
                  analyser.fftSize = 1024;
                  analyser.smoothingTimeConstant = 0.0;
                  src.connect(analyser);
                } catch (e) {
                  fallback('web_audio_connect_failed');
                  return;
                }

                var binCount = analyser.frequencyBinCount;
                var dbBins = new Float32Array(binCount);
                var prevLog = new Float64Array(binCount);
                var binHz = (ctx.sampleRate || 44100) / 1024.0;
                var weights = new Float64Array(binCount);
                for (var k = 1; k < binCount; k++) {
                  var f = k * binHz;
                  weights[k] = (f < 40) ? 0.20 : (f < 260) ? 1.70 : (f < 1200) ? 0.75 : (f < 5500) ? 1.25 : 0.70;
                }

                var flux = [];
                var playingCheckMs = 0;
                var nonSilentFrames = 0;
                var audioStarted = false;
                var captureStartPerf = 0;
                var lastTickPerf = performance.now();
                var lastProgressSent = 0;
                var rateSum = 0;
                var rateCount = 0;

                st.sampleTimer = setInterval(function() {
                  if (!st.active) return;
                  var now = performance.now();
                  var dt = Math.min(100, Math.max(5, now - lastTickPerf));
                  lastTickPerf = now;

                  if (!v || v.paused || v.ended || v.readyState < 3) {
                    return;
                  }
                  if (ctx.state === 'suspended') {
                    ctx.resume().catch(function(){});
                  }

                  // Use unclipped float dB spectrum -> linear amplitude (avoids -30 dB clipping on loud EDM/pop mixes)
                  analyser.getFloatFrequencyData(dbBins);
                  var energySum = 0;
                  var frameFlux = 0;
                  for (var k = 1; k < binCount; k++) {
                    var db = dbBins[k];
                    var linMag = (isFinite(db) && db > -110.0) ? Math.pow(10.0, db / 20.0) : 0.0;
                    energySum += linMag;
                    // Scale linear amplitude to match AudioBpmAnalyzer's 512-point STFT scaling before log1p(25*mag)
                    var logMag = Math.log(1.0 + 25.0 * (linMag * 256.0));
                    var diff = logMag - prevLog[k];
                    if (diff > 0) frameFlux += diff * weights[k];
                    prevLog[k] = logMag;
                  }
                  var avgEnergy = energySum / Math.max(1, binCount - 1);
                  playingCheckMs += dt;
                  if (avgEnergy > 0.00015) {
                    nonSilentFrames++;
                  }

                  // Detect CORS-tainted or silent captureStream quickly (within 2.0s of active playback)
                  if (playingCheckMs >= 2000 && nonSilentFrames < 8) {
                    fallback('silent_web_audio');
                    return;
                  }

                  // Wait past silent intro before starting the timed capture window
                  if (!audioStarted) {
                    if (avgEnergy > 0.0006 || (playingCheckMs >= 1600 && nonSilentFrames >= 8)) {
                      audioStarted = true;
                      captureStartPerf = now;
                    } else {
                      return;
                    }
                  }

                  flux.push(frameFlux.toFixed(3));
                  var curRate = (v.playbackRate && isFinite(v.playbackRate)) ? v.playbackRate : 1.0;
                  rateSum += curRate;
                  rateCount++;

                  var elapsedMs = Math.max(0, Math.round(now - captureStartPerf));
                  var progress = Math.min(1.0, elapsedMs / targetMs);
                  var level = Math.min(1.0, Math.sqrt(avgEnergy * 18.0));

                  if (now - lastProgressSent >= 220) {
                    lastProgressSent = now;
                    if (window.CadenceBridge && typeof window.CadenceBridge.reportListenProgress === 'function') {
                      window.CadenceBridge.reportListenProgress(scanId, progress, elapsedMs, level, curRate);
                    }
                  }

                  if (elapsedMs >= targetMs && flux.length >= 140) {
                    var actualSec = Math.max(3.0, (now - captureStartPerf) / 1000.0);
                    var measuredFrameRate = flux.length / actualSec;
                    var avgRate = rateCount > 0 ? (rateSum / rateCount) : 1.0;
                    var csv = flux.join(',');
                    cleanup();
                    if (window.CadenceBridge && typeof window.CadenceBridge.reportListenResult === 'function') {
                      window.CadenceBridge.reportListenResult(scanId, csv, measuredFrameRate, avgRate);
                    }
                  }
                }, 20);
              }

              var waitStarted = Date.now();
              st.waitTimer = setInterval(function() {
                if (!st.active) return;
                var v = document.querySelector('video');
                if (v && !v.paused && !v.ended && v.readyState >= 3) {
                  clearInterval(st.waitTimer);
                  st.waitTimer = null;
                  startAnalyser(v);
                } else if (Date.now() - waitStarted > 9000) {
                  fallback('video_playback_timeout');
                }
              }, 120);
            })();
        """.trimIndent()
    }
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
    private var isMiniMode: Boolean = false
    private var webViewSleeping: Boolean = false
    private var hasEverAttached: Boolean = false
    private var pendingSleepRunnable: Runnable? = null
    private var pendingReparentResumeRunnable: Runnable? = null

    private var telemetryCallback: ((Int, Int, Boolean, Float) -> Unit)? = null
    private var endedCallback: (() -> Unit)? = null
    private var listenProgressCallback: ((String, Float, Int, Float, Float) -> Unit)? = null
    private var listenResultCallback: ((String, String, Double, Float) -> Unit)? = null
    private var listenFallbackCallback: ((String, String) -> Unit)? = null
    private var activeListenScanId: String? = null
    private var activeListenDurationMs: Int = 15000
    private var isPageLoading: Boolean = false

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
                },
                onListenProgress = { scanId, progress, elapsedMs, level, rate ->
                    webView.post { listenProgressCallback?.invoke(scanId, progress, elapsedMs, level, rate) }
                },
                onListenResult = { scanId, fluxCsv, frameRate, avgRate ->
                    webView.post {
                        if (activeListenScanId == scanId) activeListenScanId = null
                        listenResultCallback?.invoke(scanId, fluxCsv, frameRate, avgRate)
                    }
                },
                onListenFallback = { scanId, reason ->
                    webView.post {
                        if (activeListenScanId == scanId) activeListenScanId = null
                        listenFallbackCallback?.invoke(scanId, reason)
                    }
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
                isPageLoading = true
                view?.evaluateJavascript(
                    YouTubeSpeedScript.buildBackgroundVisibilityShim() + "\n" +
                        YouTubeSpeedScript.buildCleanPlayerCssScript(),
                    null
                )
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                isPageLoading = false
                val listenScript = activeListenScanId?.let { id ->
                    "\n" + YouTubeSpeedScript.buildLiveListenStartScript(id, activeListenDurationMs)
                }.orEmpty()
                view?.evaluateJavascript(
                    YouTubeSpeedScript.buildTelemetryEnabledScript(telemetryEnabled) + "\n" +
                        YouTubeSpeedScript.buildMiniModeScript(isMiniMode) + "\n" +
                        YouTubeSpeedScript.buildEnforcementScript(
                            rate = currentRate,
                            preservePitch = currentPitch,
                            shouldPlay = currentPlaying,
                            repeatOne = currentRepeatOne,
                            ensureUnmute = true,
                            audioSaverMode = currentAudioSaver
                        ) + listenScript,
                    null
                )
            }
        }
    }

    fun bindCallbacks(
        onTelemetry: (Int, Int, Boolean, Float) -> Unit,
        onEnded: () -> Unit,
        onListenProgress: (scanId: String, progress: Float, elapsedMs: Int, audioLevel: Float, playbackRate: Float) -> Unit = { _, _, _, _, _ -> },
        onListenResult: (scanId: String, fluxCsv: String, frameRate: Double, avgPlaybackRate: Float) -> Unit = { _, _, _, _ -> },
        onListenFallback: (scanId: String, reason: String) -> Unit = { _, _ -> }
    ) {
        telemetryCallback = onTelemetry
        endedCallback = onEnded
        listenProgressCallback = onListenProgress
        listenResultCallback = onListenResult
        listenFallbackCallback = onListenFallback
    }

    fun startLiveBpmListen(scanId: String, durationMs: Int = 15000) {
        activeListenScanId = scanId
        activeListenDurationMs = durationMs
        if (loadedVideoId != null && !isPageLoading) {
            wakeWebView()
            webView.evaluateJavascript(
                YouTubeSpeedScript.buildLiveListenStartScript(scanId, durationMs),
                null
            )
        }
    }

    fun stopLiveBpmListen() {
        val hadActive = activeListenScanId != null
        activeListenScanId = null
        if (hadActive && loadedVideoId != null) {
            webView.evaluateJavascript(YouTubeSpeedScript.buildLiveListenStopScript(), null)
        }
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
            isPageLoading = true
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
                pendingReparentResumeRunnable?.let { webView.removeCallbacks(it) }
                pendingReparentResumeRunnable = null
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
            if (currentPlaying || webViewSleeping) {
                wakeWebView()
            }
            webView.evaluateJavascript(YouTubeSpeedScript.buildBackgroundModeScript(false), null)
            webView.invalidate()
        }
    }

    fun onWindowResumed() {
        if (loadedVideoId != null) {
            if (currentPlaying) {
                wakeWebView()
            }
            webView.invalidate()
            webView.requestLayout()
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

        val desiredMiniMode = !interactive
        if (isMiniMode != desiredMiniMode) {
            isMiniMode = desiredMiniMode
            if (loadedVideoId != null && currentPlaying) {
                webView.evaluateJavascript(YouTubeSpeedScript.buildMiniModeScript(desiredMiniMode), null)
            }
        }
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
        val isReparent = hasEverAttached
        if (isReparent && currentPlaying && loadedVideoId != null) {
            webView.evaluateJavascript(YouTubeSpeedScript.buildReparentGuardScript(), null)
        }
        currentParent?.removeView(webView)
        container.addView(
            webView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        hasEverAttached = true
        if (currentPlaying) {
            wakeWebView()
            runCatching {
                webView.onResume()
                webView.resumeTimers()
            }
            if (isReparent && loadedVideoId != null) {
                // Chromium pauses HTML5 <video> inside onDetachedFromWindow() when moving between
                // Queue mini-player and Player stage; resume immediately + verify after 180ms.
                webView.evaluateJavascript(YouTubeSpeedScript.buildResumeAfterReparentScript(), null)
                pendingReparentResumeRunnable?.let { webView.removeCallbacks(it) }
                val resumeCheck = Runnable {
                    if (currentPlaying && loadedVideoId != null) {
                        webView.evaluateJavascript(YouTubeSpeedScript.buildResumeAfterReparentScript(), null)
                    }
                }
                pendingReparentResumeRunnable = resumeCheck
                webView.postDelayed(resumeCheck, 180L)
            }
        }
    }

    fun detachIfOwnedBy(container: ViewGroup) {
        if (webView.parent === container) {
            if (currentPlaying && loadedVideoId != null) {
                webView.evaluateJavascript(YouTubeSpeedScript.buildReparentGuardScript(), null)
            }
            container.removeView(webView)
        }
    }

    fun destroy() {
        pendingReparentResumeRunnable?.let { webView.removeCallbacks(it) }
        pendingReparentResumeRunnable = null
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.keepPlayingInBackground = false
        webView.loadUrl("about:blank")
        webView.destroy()
    }

    companion object {
        const val MINI_PLAYER_MIN_HEIGHT_DP = 160f
    }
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
 * Visible, unclipped foreground docked YouTube video stage (full-width x 160dp, native 1.0x scale)
 * above the bottom navigation bar on Queue/Library/Settings tabs. Keeps both width (>= 320dp) and
 * height (>= 160dp) above Chromium and YouTube mobile web's 200x140 visible-video threshold using
 * the exact same FrameLayout host configuration as the Player tab, preventing MSE audio dropouts.
 */
@Composable
fun YouTubeMiniPlayerStage(
    controller: RetainedYouTubeWebViewController,
    modifier: Modifier = Modifier
) {
    val hostRef = remember(controller) { arrayOfNulls<FrameLayout>(1) }
    AndroidView(
        modifier = modifier
            .fillMaxSize()
            .height(RetainedYouTubeWebViewController.MINI_PLAYER_MIN_HEIGHT_DP.dp),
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
