package com.droid.cadence.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Playlist
import com.droid.cadence.domain.model.RepeatMode
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.model.TrackSource
import org.json.JSONArray
import org.json.JSONObject

class CadenceDatabaseHelper(
    context: Context,
    dbName: String = DB_NAME
) : SQLiteOpenHelper(context, dbName, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE playlists (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                source_url TEXT,
                youtube_playlist_id TEXT,
                source TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                sort_order INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE tracks (
                id TEXT PRIMARY KEY,
                playlist_id TEXT NOT NULL,
                position INTEGER NOT NULL,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                source TEXT NOT NULL,
                video_id TEXT,
                local_file_path TEXT,
                duration_seconds INTEGER NOT NULL,
                original_bpm REAL,
                bpm_source TEXT NOT NULL,
                thumbnail_url TEXT,
                FOREIGN KEY(playlist_id) REFERENCES playlists(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE bpm_cache (
                cache_key TEXT PRIMARY KEY,
                bpm REAL NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE settings (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                target_bpm INTEGER NOT NULL,
                smart_harmonic_match INTEGER NOT NULL,
                preserve_pitch INTEGER NOT NULL,
                min_speed REAL NOT NULL,
                max_speed REAL NOT NULL,
                metronome_enabled INTEGER NOT NULL,
                repeat_mode TEXT NOT NULL DEFAULT 'REPEAT_ALL',
                audio_saver_mode INTEGER NOT NULL DEFAULT 1,
                cadence_presets TEXT NOT NULL DEFAULT '${CadenceSettings.DEFAULT_PRESETS_CSV}',
                bpm_scan_duration_seconds INTEGER NOT NULL DEFAULT ${CadenceSettings.DEFAULT_BPM_SCAN_DURATION_SECONDS}
            )
            """.trimIndent()
        )
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE settings ADD COLUMN repeat_mode TEXT NOT NULL DEFAULT 'REPEAT_ALL'")
        }
        if (oldVersion < 3) {
            // Clear cached BPMs from the legacy analyzer so tracks rescan with the upgraded Spectral Flux DSP engine
            db.delete("bpm_cache", null, null)
            db.execSQL("UPDATE tracks SET original_bpm = NULL, bpm_source = 'UNRESOLVED' WHERE bpm_source = 'ON_DEVICE_DSP'")
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE settings ADD COLUMN audio_saver_mode INTEGER NOT NULL DEFAULT 1")
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE settings ADD COLUMN cadence_presets TEXT NOT NULL DEFAULT '${CadenceSettings.DEFAULT_PRESETS_CSV}'")
        }
        if (oldVersion < 6) {
            db.execSQL("ALTER TABLE settings ADD COLUMN bpm_scan_duration_seconds INTEGER NOT NULL DEFAULT ${CadenceSettings.DEFAULT_BPM_SCAN_DURATION_SECONDS}")
        }
        if (oldVersion < 7) {
            db.execSQL("ALTER TABLE playlists ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0")
            val existingIds = mutableListOf<String>()
            db.query("playlists", arrayOf("id"), null, null, null, null, "created_at DESC").use { c ->
                while (c.moveToNext()) {
                    existingIds.add(c.getString(0))
                }
            }
            existingIds.forEachIndexed { idx, id ->
                val cv = ContentValues().apply { put("sort_order", idx) }
                db.update("playlists", cv, "id = ?", arrayOf(id))
            }
        }
        if (oldVersion < 8) {
            // Upgrade legacy default max_speed (1.60x) to 1.75x while preserving custom user settings
            db.execSQL("UPDATE settings SET max_speed = ${CadenceSettings.DEFAULT_MAX_SPEED} WHERE ABS(max_speed - 1.60) < 0.005")
        }
    }

    fun loadSettings(): CadenceSettings {
        val db = readableDatabase
        db.query("settings", null, "id = 1", null, null, null, null).use { c ->
            if (!c.moveToFirst()) return CadenceSettings()
            val repeatCol = c.getColumnIndex("repeat_mode")
            val repeatMode = if (repeatCol >= 0) {
                runCatching { RepeatMode.valueOf(c.getString(repeatCol)) }.getOrDefault(RepeatMode.REPEAT_ALL)
            } else {
                RepeatMode.REPEAT_ALL
            }
            val saverCol = c.getColumnIndex("audio_saver_mode")
            val audioSaver = if (saverCol >= 0) c.getInt(saverCol) != 0 else true
            val presetsCol = c.getColumnIndex("cadence_presets")
            val presets = if (presetsCol >= 0) {
                CadenceSettings.parsePresetsCsv(c.getString(presetsCol))
            } else {
                CadenceSettings.DEFAULT_CADENCE_PRESETS
            }
            val scanDurCol = c.getColumnIndex("bpm_scan_duration_seconds")
            val scanDuration = if (scanDurCol >= 0) {
                c.getInt(scanDurCol).coerceIn(
                    CadenceSettings.MIN_BPM_SCAN_DURATION_SECONDS,
                    CadenceSettings.MAX_BPM_SCAN_DURATION_SECONDS
                )
            } else {
                CadenceSettings.DEFAULT_BPM_SCAN_DURATION_SECONDS
            }
            return CadenceSettings(
                targetBpm = c.getInt(c.getColumnIndexOrThrow("target_bpm")),
                smartHarmonicMatch = c.getInt(c.getColumnIndexOrThrow("smart_harmonic_match")) != 0,
                preservePitch = c.getInt(c.getColumnIndexOrThrow("preserve_pitch")) != 0,
                minSpeed = c.getFloat(c.getColumnIndexOrThrow("min_speed")),
                maxSpeed = c.getFloat(c.getColumnIndexOrThrow("max_speed")),
                metronomeEnabled = c.getInt(c.getColumnIndexOrThrow("metronome_enabled")) != 0,
                repeatMode = repeatMode,
                audioSaverMode = audioSaver,
                cadencePresets = presets,
                bpmScanDurationSeconds = scanDuration
            )
        }
    }

    fun saveSettings(settings: CadenceSettings) {
        val values = ContentValues().apply {
            put("id", 1)
            put("target_bpm", settings.targetBpm)
            put("smart_harmonic_match", if (settings.smartHarmonicMatch) 1 else 0)
            put("preserve_pitch", if (settings.preservePitch) 1 else 0)
            put("min_speed", settings.minSpeed)
            put("max_speed", settings.maxSpeed)
            put("metronome_enabled", if (settings.metronomeEnabled) 1 else 0)
            put("repeat_mode", settings.repeatMode.name)
            put("audio_saver_mode", if (settings.audioSaverMode) 1 else 0)
            put("cadence_presets", CadenceSettings.formatPresetsCsv(settings.cadencePresets))
            put(
                "bpm_scan_duration_seconds",
                settings.bpmScanDurationSeconds.coerceIn(
                    CadenceSettings.MIN_BPM_SCAN_DURATION_SECONDS,
                    CadenceSettings.MAX_BPM_SCAN_DURATION_SECONDS
                )
            )
        }
        writableDatabase.insertWithOnConflict("settings", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadPlaylists(): List<Playlist> {
        val db = readableDatabase
        val result = mutableListOf<Playlist>()
        db.query("playlists", null, null, null, null, null, "sort_order ASC, created_at DESC").use { c ->
            val sortOrderCol = c.getColumnIndex("sort_order")
            while (c.moveToNext()) {
                val id = c.getString(c.getColumnIndexOrThrow("id"))
                val tracks = loadTracksForPlaylist(db, id)
                result.add(
                    Playlist(
                        id = id,
                        name = c.getString(c.getColumnIndexOrThrow("name")),
                        sourceUrl = c.getString(c.getColumnIndexOrThrow("source_url")),
                        youtubePlaylistId = c.getString(c.getColumnIndexOrThrow("youtube_playlist_id")),
                        source = TrackSource.valueOf(c.getString(c.getColumnIndexOrThrow("source"))),
                        createdAtMillis = c.getLong(c.getColumnIndexOrThrow("created_at")),
                        sortOrder = if (sortOrderCol >= 0) c.getInt(sortOrderCol) else result.size,
                        tracks = tracks
                    )
                )
            }
        }
        return result
    }

    private fun loadTracksForPlaylist(db: SQLiteDatabase, playlistId: String): List<Track> {
        val tracks = mutableListOf<Track>()
        db.query(
            "tracks",
            null,
            "playlist_id = ?",
            arrayOf(playlistId),
            null,
            null,
            "position ASC"
        ).use { c ->
            while (c.moveToNext()) {
                val bpmCol = c.getColumnIndexOrThrow("original_bpm")
                val bpm = if (c.isNull(bpmCol)) null else c.getDouble(bpmCol)
                tracks.add(
                    Track(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        playlistId = playlistId,
                        position = c.getInt(c.getColumnIndexOrThrow("position")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        artist = c.getString(c.getColumnIndexOrThrow("artist")),
                        source = TrackSource.valueOf(c.getString(c.getColumnIndexOrThrow("source"))),
                        videoId = c.getString(c.getColumnIndexOrThrow("video_id")),
                        localFilePath = c.getString(c.getColumnIndexOrThrow("local_file_path")),
                        durationSeconds = c.getInt(c.getColumnIndexOrThrow("duration_seconds")),
                        originalBpm = bpm,
                        bpmSource = BpmSource.valueOf(c.getString(c.getColumnIndexOrThrow("bpm_source"))),
                        thumbnailUrl = c.getString(c.getColumnIndexOrThrow("thumbnail_url"))
                    )
                )
            }
        }
        return tracks
    }

    fun upsertPlaylist(playlist: Playlist) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            var existingSortOrder: Int? = null
            db.query("playlists", arrayOf("sort_order"), "id = ?", arrayOf(playlist.id), null, null, null).use { c ->
                if (c.moveToFirst()) existingSortOrder = c.getInt(0)
            }
            val resolvedSortOrder = existingSortOrder ?: run {
                // Place newly imported playlists at the top (sort_order = 0) while keeping custom order of existing ones
                db.execSQL("UPDATE playlists SET sort_order = sort_order + 1")
                0
            }
            val pValues = ContentValues().apply {
                put("id", playlist.id)
                put("name", playlist.name)
                put("source_url", playlist.sourceUrl)
                put("youtube_playlist_id", playlist.youtubePlaylistId)
                put("source", playlist.source.name)
                put("created_at", playlist.createdAtMillis)
                put("sort_order", resolvedSortOrder)
            }
            db.insertWithOnConflict("playlists", null, pValues, SQLiteDatabase.CONFLICT_REPLACE)
            db.delete("tracks", "playlist_id = ?", arrayOf(playlist.id))
            playlist.tracks.forEachIndexed { index, track ->
                insertTrackRow(db, track.copy(playlistId = playlist.id, position = index))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun addTrackToPlaylist(track: Track) {
        insertTrackRow(writableDatabase, track)
    }

    private fun insertTrackRow(db: SQLiteDatabase, track: Track) {
        val values = ContentValues().apply {
            put("id", track.id)
            put("playlist_id", track.playlistId)
            put("position", track.position)
            put("title", track.title)
            put("artist", track.artist)
            put("source", track.source.name)
            put("video_id", track.videoId)
            put("local_file_path", track.localFilePath)
            put("duration_seconds", track.durationSeconds)
            if (track.originalBpm != null) put("original_bpm", track.originalBpm) else putNull("original_bpm")
            put("bpm_source", track.bpmSource.name)
            put("thumbnail_url", track.thumbnailUrl)
        }
        db.insertWithOnConflict("tracks", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun updateTrackBpm(trackId: String, bpm: Double, source: BpmSource) {
        val values = ContentValues().apply {
            put("original_bpm", bpm)
            put("bpm_source", source.name)
        }
        writableDatabase.update("tracks", values, "id = ?", arrayOf(trackId))
    }

    fun updateTrackOrder(playlistId: String, orderedTrackIds: List<String>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            orderedTrackIds.forEachIndexed { index, id ->
                val cv = ContentValues().apply { put("position", index) }
                db.update("tracks", cv, "id = ? AND playlist_id = ?", arrayOf(id, playlistId))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun updatePlaylistOrder(orderedPlaylistIds: List<String>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            orderedPlaylistIds.forEachIndexed { index, id ->
                val cv = ContentValues().apply { put("sort_order", index) }
                db.update("playlists", cv, "id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val cv = ContentValues().apply { put("name", trimmed) }
        writableDatabase.update("playlists", cv, "id = ?", arrayOf(playlistId))
    }

    fun deleteTrack(trackId: String) {
        writableDatabase.delete("tracks", "id = ?", arrayOf(trackId))
    }

    fun deletePlaylist(playlistId: String) {
        writableDatabase.delete("playlists", "id = ?", arrayOf(playlistId))
    }

    fun clearBpmCache() {
        writableDatabase.delete("bpm_cache", null, null)
    }

    fun clearAutoDetectedBpmsForPlaylist(playlistId: String) {
        writableDatabase.execSQL(
            "UPDATE tracks SET original_bpm = NULL, bpm_source = 'UNRESOLVED' WHERE playlist_id = ? AND bpm_source NOT IN ('USER_MANUAL', 'USER_TAP')",
            arrayOf(playlistId)
        )
    }

    fun getCachedBpm(key: String): Double? {
        readableDatabase.query("bpm_cache", arrayOf("bpm"), "cache_key = ?", arrayOf(key), null, null, null).use { c ->
            return if (c.moveToFirst()) c.getDouble(0) else null
        }
    }

    fun putCachedBpm(key: String, bpm: Double) {
        val cv = ContentValues().apply {
            put("cache_key", key)
            put("bpm", bpm)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("bpm_cache", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun exportSnapshotJson(): String {
        val root = JSONObject()
        val settings = loadSettings()
        root.put("version", 1)
        root.put(
            "settings",
            JSONObject().apply {
                put("targetBpm", settings.targetBpm)
                put("smartHarmonicMatch", settings.smartHarmonicMatch)
                put("preservePitch", settings.preservePitch)
                put("minSpeed", settings.minSpeed.toDouble())
                put("maxSpeed", settings.maxSpeed.toDouble())
                put("metronomeEnabled", settings.metronomeEnabled)
                put("repeatMode", settings.repeatMode.name)
                put("audioSaverMode", settings.audioSaverMode)
                put("cadencePresets", JSONArray(settings.cadencePresets))
                put("bpmScanDurationSeconds", settings.bpmScanDurationSeconds)
            }
        )
        val playlistsArr = JSONArray()
        loadPlaylists().forEach { pl ->
            val tracksArr = JSONArray()
            pl.tracks.forEach { t ->
                tracksArr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("position", t.position)
                        put("title", t.title)
                        put("artist", t.artist)
                        put("source", t.source.name)
                        put("videoId", t.videoId)
                        put("localFilePath", t.localFilePath)
                        put("durationSeconds", t.durationSeconds)
                        if (t.originalBpm != null) put("originalBpm", t.originalBpm)
                        put("bpmSource", t.bpmSource.name)
                        put("thumbnailUrl", t.thumbnailUrl)
                    }
                )
            }
            playlistsArr.put(
                JSONObject().apply {
                    put("id", pl.id)
                    put("name", pl.name)
                    put("sourceUrl", pl.sourceUrl)
                    put("youtubePlaylistId", pl.youtubePlaylistId)
                    put("source", pl.source.name)
                    put("createdAtMillis", pl.createdAtMillis)
                    put("sortOrder", pl.sortOrder)
                    put("tracks", tracksArr)
                }
            )
        }
        root.put("playlists", playlistsArr)
        return root.toString(2)
    }

    fun importSnapshotJson(json: String): Int {
        val root = JSONObject(json)
        root.optJSONObject("settings")?.let { s ->
            val presetsArr = s.optJSONArray("cadencePresets")
            val parsedPresets = if (presetsArr != null) {
                (0 until presetsArr.length()).mapNotNull { idx -> presetsArr.optInt(idx, -1).takeIf { it > 0 } }
            } else {
                CadenceSettings.DEFAULT_CADENCE_PRESETS
            }
            saveSettings(
                CadenceSettings(
                    targetBpm = s.optInt("targetBpm", 170),
                    smartHarmonicMatch = s.optBoolean("smartHarmonicMatch", true),
                    preservePitch = s.optBoolean("preservePitch", true),
                    minSpeed = s.optDouble("minSpeed", 0.70).toFloat(),
                    maxSpeed = s.optDouble("maxSpeed", CadenceSettings.DEFAULT_MAX_SPEED.toDouble()).toFloat(),
                    metronomeEnabled = s.optBoolean("metronomeEnabled", false),
                    repeatMode = runCatching { RepeatMode.valueOf(s.optString("repeatMode", "REPEAT_ALL")) }
                        .getOrDefault(RepeatMode.REPEAT_ALL),
                    audioSaverMode = s.optBoolean("audioSaverMode", true),
                    cadencePresets = CadenceSettings.sanitizePresets(parsedPresets),
                    bpmScanDurationSeconds = s.optInt(
                        "bpmScanDurationSeconds",
                        CadenceSettings.DEFAULT_BPM_SCAN_DURATION_SECONDS
                    ).coerceIn(
                        CadenceSettings.MIN_BPM_SCAN_DURATION_SECONDS,
                        CadenceSettings.MAX_BPM_SCAN_DURATION_SECONDS
                    )
                )
            )
        }
        val arr = root.optJSONArray("playlists") ?: return 0
        var imported = 0
        val importedIdsInOrder = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val plId = obj.optString("id").ifBlank { "imp_${System.currentTimeMillis()}_$i" }
            val tracksArr = obj.optJSONArray("tracks") ?: JSONArray()
            val tracks = mutableListOf<Track>()
            for (tIdx in 0 until tracksArr.length()) {
                val tObj = tracksArr.optJSONObject(tIdx) ?: continue
                tracks.add(
                    Track(
                        id = tObj.optString("id").ifBlank { "${plId}_t$tIdx" },
                        playlistId = plId,
                        position = tObj.optInt("position", tIdx),
                        title = tObj.optString("title", "Untitled"),
                        artist = tObj.optString("artist", "Unknown Artist"),
                        source = runCatching { TrackSource.valueOf(tObj.optString("source")) }
                            .getOrDefault(TrackSource.YOUTUBE_MUSIC),
                        videoId = tObj.optString("videoId").takeIf { it.isNotBlank() && it != "null" },
                        localFilePath = tObj.optString("localFilePath").takeIf { it.isNotBlank() && it != "null" },
                        durationSeconds = tObj.optInt("durationSeconds", 0),
                        originalBpm = if (tObj.has("originalBpm")) tObj.optDouble("originalBpm") else null,
                        bpmSource = runCatching { BpmSource.valueOf(tObj.optString("bpmSource")) }
                            .getOrDefault(BpmSource.UNRESOLVED),
                        thumbnailUrl = tObj.optString("thumbnailUrl").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
            upsertPlaylist(
                Playlist(
                    id = plId,
                    name = obj.optString("name", "Imported Playlist"),
                    sourceUrl = obj.optString("sourceUrl").takeIf { it.isNotBlank() && it != "null" },
                    youtubePlaylistId = obj.optString("youtubePlaylistId").takeIf { it.isNotBlank() && it != "null" },
                    source = runCatching { TrackSource.valueOf(obj.optString("source")) }
                        .getOrDefault(TrackSource.YOUTUBE_MUSIC),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                    sortOrder = obj.optInt("sortOrder", i),
                    tracks = tracks
                )
            )
            importedIdsInOrder.add(plId)
            imported++
        }
        if (importedIdsInOrder.size > 1) {
            updatePlaylistOrder(importedIdsInOrder)
        }
        return imported
    }

    companion object {
        private const val DB_NAME = "cadence.db"
        private const val DB_VERSION = 8
    }
}
