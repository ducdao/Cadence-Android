package com.droid.cadence.data.local

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.droid.cadence.data.youtube.CadenceHttpClient
import com.droid.cadence.data.youtube.RemoteBpmLookupService
import com.droid.cadence.data.youtube.YouTubePlaylistImporter
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.domain.model.CadenceSettings
import com.droid.cadence.domain.model.Playlist
import com.droid.cadence.domain.model.RepeatMode
import com.droid.cadence.domain.model.Track
import com.droid.cadence.domain.model.TrackSource
import com.droid.cadence.domain.tempo.CalibrationWavGenerator
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class CadenceDatabaseTest {

    private lateinit var context: Context
    private lateinit var db: CadenceDatabaseHelper
    private lateinit var repo: DefaultCadenceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = CadenceDatabaseHelper(context, "test_cadence_${System.nanoTime()}.db")
        val fakeHttp = object : CadenceHttpClient {
            override suspend fun get(url: String, headers: Map<String, String>): String = "{}"
        }
        repo = DefaultCadenceRepository(
            context = context,
            db = db,
            playlistImporter = YouTubePlaylistImporter(fakeHttp),
            bpmLookupService = RemoteBpmLookupService(fakeHttp)
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun settingsAndPlaylists_roundTripThroughSqliteAndJsonSnapshot() {
        val customSettings = CadenceSettings(
            targetBpm = 176,
            smartHarmonicMatch = true,
            preservePitch = true,
            minSpeed = 0.75f,
            maxSpeed = 1.55f,
            metronomeEnabled = true,
            repeatMode = RepeatMode.REPEAT_ONE,
            audioSaverMode = true,
            cadencePresets = listOf(155, 168, 175, 185),
            bpmScanDurationSeconds = 20
        )
        db.saveSettings(customSettings)
        assertEquals(customSettings, db.loadSettings())

        val playlist = Playlist(
            id = "pl_1",
            name = "Tempo Run Mix",
            sourceUrl = "https://music.youtube.com/playlist?list=PLTestRun123",
            youtubePlaylistId = "PLTestRun123",
            source = TrackSource.YOUTUBE_MUSIC,
            tracks = listOf(
                Track("t1", "pl_1", 0, "Stride Song", "Artist A", TrackSource.YOUTUBE_MUSIC, "abc12345678", null, 210, 142.0, BpmSource.REMOTE_API),
                Track("t2", "pl_1", 1, "Groove Beat", "Artist B", TrackSource.YOUTUBE_MUSIC, "def12345678", null, 195, 86.0, BpmSource.USER_MANUAL)
            )
        )
        db.upsertPlaylist(playlist)

        val loaded = db.loadPlaylists()
        assertEquals(1, loaded.size)
        assertEquals(2, loaded[0].tracks.size)
        assertEquals(142.0, loaded[0].tracks[0].originalBpm!!, 0.01)

        // Export JSON snapshot and import into a clean second DB
        val json = db.exportSnapshotJson()
        val db2 = CadenceDatabaseHelper(context, "test_cadence_restore_${System.nanoTime()}.db")
        try {
            val count = db2.importSnapshotJson(json)
            assertEquals(1, count)
            assertEquals(176, db2.loadSettings().targetBpm)
            assertEquals(listOf(155, 168, 175, 185), db2.loadSettings().cadencePresets)
            assertEquals(20, db2.loadSettings().bpmScanDurationSeconds)
            assertEquals(2, db2.loadPlaylists()[0].tracks.size)
        } finally {
            db2.close()
        }
    }

    @Test
    fun generateCalibrationPlaylist_writesRealWavFilesAndAnalyzesBpm() = runTest {
        val playlist = repo.generateCalibrationPlaylist()
        assertEquals(4, playlist.tracks.size)
        playlist.tracks.forEach { track ->
            val file = File(track.localFilePath!!)
            assertTrue("Expected WAV file to exist: ${file.path}", file.exists())
            assertTrue("Expected non-empty WAV file", file.length() > 1000L)
            assertNotNull("Expected DSP-analyzed BPM for ${track.title}", track.originalBpm)
        }
    }

    @Test
    fun copyUriToAppStorageAndImport_copiesAllBytesIntoAppFilesDir() = runTest {
        val srcFile = File(context.cacheDir, "external_runner_134.wav")
        val pcm = CalibrationWavGenerator.generateDrumLoopPcm(bpm = 134.0, durationSeconds = 10)
        CalibrationWavGenerator.writeMonoPcmWav(srcFile, pcm, sampleRate = 22050)
        val srcSize = srcFile.length()
        assertTrue(srcSize > 0L)

        val (_, track) = repo.copyUriToAppStorageAndImport(Uri.fromFile(srcFile), null)
        val saved = File(track.localFilePath!!)
        assertTrue(saved.exists())
        assertTrue(saved.absolutePath.startsWith(context.filesDir.absolutePath))
        assertEquals(srcSize, saved.length())
        assertNotNull(track.originalBpm)
        assertTrue("Expected ~134 BPM, got ${track.originalBpm}", track.originalBpm!! in 132.0..136.0)
    }

    @Test
    fun updatePlaylistOrder_persistsCustomLibraryOrderAcrossReloadsAndSnapshots() {
        val p1 = Playlist("pl_a", "Warmup Mix", source = TrackSource.YOUTUBE_MUSIC, createdAtMillis = 1000L)
        val p2 = Playlist("pl_b", "Tempo 170", source = TrackSource.YOUTUBE_MUSIC, createdAtMillis = 2000L)
        val p3 = Playlist("pl_c", "Cooldown", source = TrackSource.LOCAL_AUDIO, createdAtMillis = 3000L)
        db.upsertPlaylist(p1)
        db.upsertPlaylist(p2)
        db.upsertPlaylist(p3)

        // Newly inserted playlists sit at the top: [p3, p2, p1]
        assertEquals(listOf("pl_c", "pl_b", "pl_a"), db.loadPlaylists().map { it.id })

        // Reorder to [pl_a, pl_c, pl_b] and verify persistence
        db.updatePlaylistOrder(listOf("pl_a", "pl_c", "pl_b"))
        assertEquals(listOf("pl_a", "pl_c", "pl_b"), db.loadPlaylists().map { it.id })

        // Rename playlist and verify persistence
        db.renamePlaylist("pl_b", "  Race Day 175  ")
        assertEquals("Race Day 175", db.loadPlaylists().first { it.id == "pl_b" }.name)

        // Verify JSON export/import preserves custom playlist order
        val snapshot = db.exportSnapshotJson()
        val db2 = CadenceDatabaseHelper(context, "test_order_restore_${System.nanoTime()}.db")
        try {
            assertEquals(3, db2.importSnapshotJson(snapshot))
            assertEquals(listOf("pl_a", "pl_c", "pl_b"), db2.loadPlaylists().map { it.id })
        } finally {
            db2.close()
        }
    }
}
