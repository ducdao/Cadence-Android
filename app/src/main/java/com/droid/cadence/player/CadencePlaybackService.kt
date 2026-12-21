package com.droid.cadence.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.droid.cadence.MainActivity
import com.droid.cadence.R

class CadencePlaybackService : Service() {

    private var mediaSession: MediaSession? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                sendMediaCommand(CMD_PAUSE)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Cadence::PlaybackWakeLock")?.apply {
            setReferenceCounted(false)
        }

        mediaSession = MediaSession(this, "CadenceSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { sendMediaCommand(CMD_PLAY) }
                override fun onPause() { sendMediaCommand(CMD_PAUSE) }
                override fun onSkipToNext() { sendMediaCommand(CMD_NEXT) }
                override fun onSkipToPrevious() { sendMediaCommand(CMD_PREV) }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                releaseWakeLockAndFocus()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_MEDIA_COMMAND -> {
                intent.getStringExtra(EXTRA_CMD)?.let { sendMediaCommand(it) }
                return START_STICKY
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Cadence"
        val artist = intent?.getStringExtra(EXTRA_ARTIST) ?: "Running Cadence"
        val targetBpm = intent?.getIntExtra(EXTRA_TARGET_BPM, 170) ?: 170
        val speed = intent?.getFloatExtra(EXTRA_SPEED, 1.0f) ?: 1.0f
        val isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true
        val manageAudioFocus = intent?.getBooleanExtra(EXTRA_MANAGE_AUDIO_FOCUS, false) ?: false
        val positionMs = intent?.getLongExtra(EXTRA_POSITION_MS, 0L) ?: 0L
        val durationMs = intent?.getLongExtra(EXTRA_DURATION_MS, 0L) ?: 0L

        if (isPlaying) {
            acquireWakeLock()
            if (manageAudioFocus) {
                requestLocalAudioFocus()
            } else {
                // Let WebView/Chromium own AudioFocus exclusively so service and WebView never fight over focus
                abandonLocalAudioFocus()
            }
        } else {
            releaseWakeLock()
            if (!manageAudioFocus) {
                abandonLocalAudioFocus()
            }
        }

        mediaSession?.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "$artist · $targetBpm BPM (${"%.2f×".format(speed)})")
                .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs)
                .build()
        )
        mediaSession?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS
                )
                .setState(
                    if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    positionMs,
                    if (isPlaying) speed else 0f
                )
                .build()
        )

        val notification = buildNotification(title, artist, targetBpm, speed, isPlaying)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        releaseWakeLockAndFocus()
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun sendMediaCommand(cmd: String) {
        sendBroadcast(Intent(ACTION_MEDIA_COMMAND).setPackage(packageName).putExtra(EXTRA_CMD, cmd))
    }

    private fun acquireWakeLock() {
        val wl = wakeLock
        if (wl != null && !wl.isHeld) {
            // Bounded 4-hour safety cap so a wake lock can never leak indefinitely
            runCatching { wl.acquire(4L * 60L * 60L * 1000L) }
        }
    }

    private fun requestLocalAudioFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (audioFocusRequest == null) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
            audioFocusRequest = req
            runCatching { am.requestAudioFocus(req) }
        }
    }

    private fun abandonLocalAudioFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioFocusRequest?.let { req ->
            runCatching { am?.abandonAudioFocusRequest(req) }
        }
        audioFocusRequest = null
    }

    private fun releaseWakeLock() {
        val wl = wakeLock
        if (wl != null && wl.isHeld) {
            runCatching { wl.release() }
        }
    }

    private fun releaseWakeLockAndFocus() {
        releaseWakeLock()
        abandonLocalAudioFocus()
    }

    private fun commandPendingIntent(cmd: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, CadencePlaybackService::class.java).apply {
            action = ACTION_MEDIA_COMMAND
            putExtra(EXTRA_CMD, cmd)
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNotification(
        title: String,
        artist: String,
        targetBpm: Int,
        speed: Float,
        isPlaying: Boolean
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_previous),
            "Previous",
            commandPendingIntent(CMD_PREV, 101)
        ).build()

        val playPauseAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            ),
            if (isPlaying) "Pause" else "Play",
            commandPendingIntent(if (isPlaying) CMD_PAUSE else CMD_PLAY, 102)
        ).build()

        val nextAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_next),
            "Next",
            commandPendingIntent(CMD_NEXT, 103)
        ).build()

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText("$artist · $targetBpm BPM (${"%.2f×".format(speed)})")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(openIntent)
            .setOngoing(isPlaying)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)

        mediaSession?.sessionToken?.let { token ->
            builder.setStyle(
                Notification.MediaStyle()
                    .setMediaSession(token)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        }
        return builder.build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.playback_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.playback_channel_description)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "cadence_playback_channel"
        private const val NOTIFICATION_ID = 4170
        const val ACTION_UPDATE = "com.droid.cadence.ACTION_UPDATE"
        const val ACTION_STOP = "com.droid.cadence.ACTION_STOP"
        const val ACTION_MEDIA_COMMAND = "com.droid.cadence.ACTION_MEDIA_COMMAND"
        const val EXTRA_TITLE = "title"
        const val EXTRA_ARTIST = "artist"
        const val EXTRA_TARGET_BPM = "target_bpm"
        const val EXTRA_SPEED = "speed"
        const val EXTRA_IS_PLAYING = "is_playing"
        const val EXTRA_MANAGE_AUDIO_FOCUS = "manage_audio_focus"
        const val EXTRA_POSITION_MS = "position_ms"
        const val EXTRA_DURATION_MS = "duration_ms"
        const val EXTRA_CMD = "cmd"
        const val CMD_PLAY = "play"
        const val CMD_PAUSE = "pause"
        const val CMD_NEXT = "next"
        const val CMD_PREV = "prev"

        fun updateNotification(
            context: Context,
            title: String,
            artist: String,
            targetBpm: Int,
            speed: Float,
            isPlaying: Boolean,
            positionMs: Long,
            durationMs: Long,
            manageAudioFocus: Boolean = false
        ) {
            val intent = Intent(context, CadencePlaybackService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_TARGET_BPM, targetBpm)
                putExtra(EXTRA_SPEED, speed)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
                putExtra(EXTRA_MANAGE_AUDIO_FOCUS, manageAudioFocus)
                putExtra(EXTRA_POSITION_MS, positionMs)
                putExtra(EXTRA_DURATION_MS, durationMs)
            }
            runCatching {
                context.startForegroundService(intent)
            }
        }

        fun stopService(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, CadencePlaybackService::class.java).apply {
                        action = ACTION_STOP
                    }
                )
            }
        }
    }
}
