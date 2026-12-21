package com.droid.cadence.data.youtube

import com.droid.cadence.domain.model.BpmSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

interface CadenceHttpClient {
    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): String
    suspend fun postJson(url: String, jsonBody: String, headers: Map<String, String> = emptyMap()): String = ""
    suspend fun downloadToFile(url: String, destFile: File, headers: Map<String, String> = emptyMap()): Boolean = false
}

class HttpsUrlConnectionClient : CadenceHttpClient {
    override suspend fun get(url: String, headers: Map<String, String>): String =
        withContext(Dispatchers.IO) {
            require(url.startsWith("https://")) { "Only HTTPS endpoints are permitted" }
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                )
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.let { input ->
                    BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
                }.orEmpty()
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code while requesting $url")
                }
                body
            } finally {
                connection.disconnect()
            }
        }

    override suspend fun postJson(
        url: String,
        jsonBody: String,
        headers: Map<String, String>
    ): String = withContext(Dispatchers.IO) {
        require(url.startsWith("https://")) { "Only HTTPS endpoints are permitted" }
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 15_000
            doOutput = true
            instanceFollowRedirects = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
            )
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            connection.outputStream.use { out ->
                out.write(jsonBody.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.let { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code while posting to $url")
            }
            body
        } finally {
            connection.disconnect()
        }
    }

    override suspend fun downloadToFile(
        url: String,
        destFile: File,
        headers: Map<String, String>
    ): Boolean = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) return@withContext false
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15)")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            if (connection.responseCode !in 200..299) return@withContext false
            destFile.parentFile?.mkdirs()
            var total = 0L
            connection.inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        total += n
                        // Cap preview audio downloads at 3 MB for safety
                        if (total > 3L * 1024L * 1024L) break
                    }
                    output.flush()
                }
            }
            total > 1024L
        } catch (_: Exception) {
            runCatching { destFile.delete() }
            false
        } finally {
            connection.disconnect()
        }
    }
}

class YouTubePlaylistImporter(
    private val httpClient: CadenceHttpClient
) {
    suspend fun fetchPlaylist(rawInput: String, maxContinuationPages: Int = 4): ParsedPlaylist {
        val playlistId = YouTubePlaylistParser.extractPlaylistId(rawInput)
        val videoId = YouTubePlaylistParser.extractVideoId(rawInput)

        // If a playlist ID is present (and is not a personalized radio mix with an explicit videoId), try loading the playlist first
        if (playlistId != null && !(videoId != null && YouTubePlaylistParser.isPersonalizedRadioListId(playlistId))) {
            try {
                val playlistUrl = "https://www.youtube.com/playlist?list=$playlistId&hl=en"
                val html = httpClient.get(
                    playlistUrl,
                    headers = mapOf(
                        "User-Agent" to "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
                        "Cookie" to "CONSENT=YES+cb"
                    )
                )
                val parsed = YouTubePlaylistParser.parsePlaylistHtml(html, playlistId)
                val allTracks = parsed.tracks.toMutableList()
                val seenIds = allTracks.mapTo(mutableSetOf()) { it.videoId }

                // Follow continuation pages for large playlists (> 100 songs)
                var nextToken = parsed.continuationToken
                val apiKey = parsed.innertubeApiKey
                val clientVersion = parsed.clientVersion ?: "2.20260101.00.00"
                var pagesFetched = 0
                while (!nextToken.isNullOrBlank() && !apiKey.isNullOrBlank() && pagesFetched < maxContinuationPages) {
                    pagesFetched++
                    try {
                        val payload = JSONObject().apply {
                            put(
                                "context",
                                JSONObject().put(
                                    "client",
                                    JSONObject().apply {
                                        put("clientName", "WEB")
                                        put("clientVersion", clientVersion)
                                        put("hl", "en")
                                    }
                                )
                            )
                            put("continuation", nextToken)
                        }.toString()
                        val contJson = httpClient.postJson(
                            url = "https://www.youtube.com/youtubei/v1/browse?key=$apiKey",
                            jsonBody = payload
                        )
                        val (moreTracks, followingToken) = YouTubePlaylistParser.parseContinuationResponse(contJson, seenIds)
                        if (moreTracks.isEmpty()) break
                        allTracks.addAll(moreTracks)
                        nextToken = if (followingToken == nextToken) null else followingToken
                    } catch (_: Exception) {
                        break
                    }
                }

                if (allTracks.isNotEmpty()) {
                    return parsed.copy(
                        tracks = allTracks,
                        continuationToken = nextToken,
                        initialVideoId = videoId
                    )
                }
            } catch (e: Exception) {
                if (videoId == null) throw e
            }

            // Fallback: if URL also carried a videoId, import that song cleanly
            if (videoId != null) {
                val single = fetchSingleTrack(videoId)
                if (single != null) {
                    return ParsedPlaylist(
                        playlistId = "single_$videoId",
                        title = single.title,
                        tracks = listOf(single),
                        initialVideoId = videoId
                    )
                }
            }
            throw IllegalStateException(
                "No public tracks found in playlist $playlistId. Make sure the playlist is set to Public or Unlisted."
            )
        }

        val resolvedVideoId = videoId
            ?: throw IllegalArgumentException("Paste any YouTube or YouTube Music link (song, video, Shorts, youtu.be, or playlist).")
        val single = fetchSingleTrack(resolvedVideoId)
            ?: throw IllegalStateException("Could not read metadata for YouTube video $resolvedVideoId.")
        return ParsedPlaylist(
            playlistId = "single_$resolvedVideoId",
            title = single.title,
            tracks = listOf(single),
            initialVideoId = resolvedVideoId
        )
    }

    private suspend fun fetchSingleTrack(videoId: String): ParsedPlaylistTrack? {
        // 1. Prefer watch page ytInitialPlayerResponse (gives exact duration + works even when embedding is disabled)
        try {
            val watchHtml = httpClient.get(
                "https://www.youtube.com/watch?v=$videoId&hl=en",
                headers = mapOf(
                    "User-Agent" to "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
                    "Cookie" to "CONSENT=YES+cb"
                )
            )
            YouTubePlaylistParser.parseWatchPageVideoDetails(watchHtml, videoId)?.let { return it }
        } catch (_: Exception) {
            // Fall through to oEmbed
        }

        // 2. Fallback to YouTube oEmbed endpoint
        return try {
            val encoded = URLEncoder.encode("https://www.youtube.com/watch?v=$videoId", "UTF-8")
            val oEmbedJson = httpClient.get("https://www.youtube.com/oembed?url=$encoded&format=json")
            YouTubePlaylistParser.parseOEmbedTrack(oEmbedJson, videoId)
        } catch (_: Exception) {
            null
        }
    }
}

data class BpmLookupResult(
    val bpm: Double,
    val source: BpmSource
)

class RemoteBpmLookupService(
    private val httpClient: CadenceHttpClient
) {
    suspend fun lookupBpm(
        title: String,
        artist: String,
        cacheDir: File? = null,
        analyzeAudioFile: ((String) -> Double?)? = null
    ): BpmLookupResult? {
        val queries = YouTubePlaylistParser.buildBpmSearchQueries(title, artist)
        var fallbackPreviewUrl: String? = null

        // 1. Query Deezer public API for direct BPM metadata (and capture 30s MP3 preview URL if BPM is 0)
        for (query in queries) {
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val searchBody = httpClient.get("https://api.deezer.com/search?q=$encoded&limit=8")
                val trackId = YouTubePlaylistParser.selectBestDeezerTrackId(searchBody, title, artist) ?: continue
                val trackBody = httpClient.get("https://api.deezer.com/track/$trackId")
                val details = YouTubePlaylistParser.parseDeezerTrackDetails(trackBody)
                if (details.bpm != null) {
                    return BpmLookupResult(details.bpm, BpmSource.REMOTE_API)
                }
                if (fallbackPreviewUrl == null && details.previewUrl != null) {
                    fallbackPreviewUrl = details.previewUrl
                }
                // Stop searching once we have a solid match with a preview stream
                if (fallbackPreviewUrl != null) break
            } catch (_: Exception) {
                // Try next query variant
            }
        }

        // 2. If Deezer had no preview, try iTunes Search API for a 30s M4A preview
        if (fallbackPreviewUrl == null && cacheDir != null && analyzeAudioFile != null) {
            for (query in queries.take(3)) {
                try {
                    val encoded = URLEncoder.encode(query, "UTF-8")
                    val itunesBody = httpClient.get(
                        "https://itunes.apple.com/search?media=music&entity=song&limit=8&term=$encoded"
                    )
                    val preview = YouTubePlaylistParser.selectBestItunesPreviewUrl(itunesBody, title, artist)
                    if (preview != null) {
                        fallbackPreviewUrl = preview
                        break
                    }
                } catch (_: Exception) {
                    // Continue
                }
            }
        }

        // 3. Analyze the legal 30-second audio preview on-device using our DSP AudioBpmAnalyzer
        if (fallbackPreviewUrl != null && cacheDir != null && analyzeAudioFile != null) {
            val ext = if (fallbackPreviewUrl.contains(".m4a", ignoreCase = true)) "m4a" else "mp3"
            val tempFile = File(cacheDir, "bpm_preview_${UUID.randomUUID()}.$ext")
            try {
                val ok = httpClient.downloadToFile(fallbackPreviewUrl, tempFile)
                if (ok) {
                    val detected = analyzeAudioFile(tempFile.absolutePath)
                    if (detected != null && detected in 40.0..240.0) {
                        return BpmLookupResult(detected, BpmSource.ON_DEVICE_DSP)
                    }
                }
            } finally {
                runCatching { tempFile.delete() }
            }
        }

        return null
    }
}
