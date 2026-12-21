package com.droid.cadence.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import com.droid.cadence.domain.model.AudioOutputDevice

interface LocalAudioEngine {
    fun playFile(
        filePath: String,
        speed: Float,
        preservePitch: Boolean,
        onPrepared: (durationMs: Int) -> Unit,
        onCompletion: () -> Unit,
        onError: (String) -> Unit
    )
    fun pause()
    fun resume()
    fun stop()
    fun seekTo(positionMs: Int)
    fun updateTempo(speed: Float, preservePitch: Boolean)
    fun currentPositionMs(): Int
    fun durationMs(): Int
    fun isPlaying(): Boolean
    fun listOutputDevices(): List<AudioOutputDevice>
    fun selectOutputDevice(deviceId: Int?): Boolean
    fun release()
}

class AndroidLocalAudioEngine(
    private val context: Context
) : LocalAudioEngine {

    private var mediaPlayer: MediaPlayer? = null
    private var prepared: Boolean = false
    private var currentPath: String? = null
    private var preferredDeviceId: Int? = null

    override fun playFile(
        filePath: String,
        speed: Float,
        preservePitch: Boolean,
        onPrepared: (durationMs: Int) -> Unit,
        onCompletion: () -> Unit,
        onError: (String) -> Unit
    ) {
        stop()
        val player = MediaPlayer()
        mediaPlayer = player
        currentPath = filePath
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            applyPreferredDevice(player)
            player.setDataSource(filePath)
            player.setOnPreparedListener { mp ->
                prepared = true
                applyTempoParams(mp, speed, preservePitch)
                mp.start()
                onPrepared(mp.duration.coerceAtLeast(0))
            }
            player.setOnCompletionListener {
                onCompletion()
            }
            player.setOnErrorListener { _, what, extra ->
                prepared = false
                onError("Local audio playback error ($what / $extra)")
                true
            }
            player.prepareAsync()
        } catch (e: Exception) {
            prepared = false
            onError(e.message ?: "Unable to open audio file")
        }
    }

    override fun pause() {
        val mp = mediaPlayer ?: return
        if (prepared && mp.isPlaying) {
            runCatching { mp.pause() }
        }
    }

    override fun resume() {
        val mp = mediaPlayer ?: return
        if (prepared && !mp.isPlaying) {
            runCatching { mp.start() }
        }
    }

    override fun stop() {
        prepared = false
        currentPath = null
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
    }

    override fun seekTo(positionMs: Int) {
        val mp = mediaPlayer ?: return
        if (prepared) {
            runCatching { mp.seekTo(positionMs.coerceAtLeast(0)) }
        }
    }

    override fun updateTempo(speed: Float, preservePitch: Boolean) {
        val mp = mediaPlayer ?: return
        if (prepared) {
            applyTempoParams(mp, speed, preservePitch)
        }
    }

    override fun currentPositionMs(): Int {
        val mp = mediaPlayer ?: return 0
        return if (prepared) runCatching { mp.currentPosition }.getOrDefault(0) else 0
    }

    override fun durationMs(): Int {
        val mp = mediaPlayer ?: return 0
        return if (prepared) runCatching { mp.duration }.getOrDefault(0) else 0
    }

    override fun isPlaying(): Boolean {
        val mp = mediaPlayer ?: return false
        return prepared && runCatching { mp.isPlaying }.getOrDefault(false)
    }

    override fun listOutputDevices(): List<AudioOutputDevice> {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return emptyList()
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter {
                it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
            .map { info ->
                AudioOutputDevice(
                    id = info.id,
                    name = info.productName?.toString()?.takeIf { it.isNotBlank() } ?: labelForType(info.type),
                    typeLabel = labelForType(info.type)
                )
            }
            .distinctBy { it.id }
    }

    override fun selectOutputDevice(deviceId: Int?): Boolean {
        preferredDeviceId = deviceId
        val mp = mediaPlayer ?: return true
        return applyPreferredDevice(mp)
    }

    override fun release() {
        stop()
    }

    private fun applyPreferredDevice(player: MediaPlayer): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val targetId = preferredDeviceId
        if (targetId == null) {
            return runCatching { player.setPreferredDevice(null) }.getOrDefault(false)
        }
        val match = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.id == targetId }
        return runCatching { player.setPreferredDevice(match) }.getOrDefault(false)
    }

    private fun applyTempoParams(mp: MediaPlayer, speed: Float, preservePitch: Boolean) {
        val clampedSpeed = speed.coerceIn(0.50f, 2.00f)
        val params = PlaybackParams().apply {
            this.speed = clampedSpeed
            this.pitch = if (preservePitch) 1.0f else clampedSpeed
        }
        runCatching { mp.playbackParams = params }
    }

    private fun labelForType(type: Int): String = when {
        type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
        type == AudioDeviceInfo.TYPE_WIRED_HEADSET || type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
        type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET) -> "Bluetooth Audio"
        type == AudioDeviceInfo.TYPE_USB_HEADSET || type == AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Audio"
        else -> "Audio Output"
    }
}
