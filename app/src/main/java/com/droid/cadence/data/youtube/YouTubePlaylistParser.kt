package com.droid.cadence.data.youtube

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

data class ParsedPlaylistTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSeconds: Int,
    val thumbnailUrl: String?
)

data class ParsedPlaylist(
    val playlistId: String,
    val title: String,
    val tracks: List<ParsedPlaylistTrack>,
    val continuationToken: String? = null,
    val innertubeApiKey: String? = null,
    val clientVersion: String? = null,
    val initialVideoId: String? = null
)

data class DeezerTrackDetails(
    val bpm: Double?,
    val previewUrl: String?
)

object YouTubePlaylistParser {

    private val listParamRegex = Regex("[?&]list=([A-Za-z0-9_-]{10,})")
    private val rawPlaylistIdRegex = Regex("^(PL|RD|OL|UU|FL|LL)[A-Za-z0-9_-]{8,}$")
    private val videoIdParamRegex = Regex("(?:[?&]v=|youtu\\.be/|/shorts/|/live/|/embed/|/v/)([A-Za-z0-9_-]{11})")
    private val rawVideoIdRegex = Regex("^[A-Za-z0-9_-]{11}$")
    private val urlInTextRegex = Regex("https?://\\S+")
    private val apiKeyRegex = Regex("\"INNERTUBE_API_KEY\"\\s*:\\s*\"([^\"]+)\"")
    private val clientVersionRegex = Regex("\"clientVersion\"\\s*:\\s*\"([^\"]+)\"")

    private val pipeSuffixRegex = Regex("\\s*\\|.*$")
    private val noiseParensRegex = Regex(
        "\\s*[\\(\\[](?:official\\s*(?:music\\s*)?(?:video|audio|m/?v|lyric\\s*video|visualizer)|m/?v|lyrics?|hd|4k|hq|audio|explicit|live|prod\\.?\\s*by[^\\)\\]]*|ft\\.?[^\\)\\]]*|feat\\.?[^\\)\\]]*|vietnamese\\s*version|remaster(?:ed)?\\s*\\d*)[\\)\\]]",
        RegexOption.IGNORE_CASE
    )
    private val trailingNoiseRegex = Regex(
        "\\s*[-–—]\\s*(?:remaster(?:ed)?\\s*\\d*|official\\s*(?:audio|video|m/?v)|lyric\\s*video|track\\s*\\d+).*$",
        RegexOption.IGNORE_CASE
    )
    private val bareNoiseRegex = Regex(
        "\\b(?:official\\s*(?:music\\s*)?(?:video|audio|m/?v|lyric\\s*video|visualizer)|lyric\\s*video)\\b",
        RegexOption.IGNORE_CASE
    )
    private val cjkQuotedTitleRegex = Regex("[「『【]([^」』】]+)[」』】]")
    private val parenContentRegex = Regex("[\\(\\[]([^\\)\\]]+)[\\)\\]]")
    private val featRegex = Regex("\\s+(?:feat\\.?|ft\\.?)\\s+.*$", RegexOption.IGNORE_CASE)
    private val hashtagRegex = Regex("\\s*#[\\p{L}\\p{N}_]+")

    fun extractPlaylistId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val urlToken = urlInTextRegex.find(trimmed)?.value ?: trimmed
        listParamRegex.find(urlToken)?.groupValues?.getOrNull(1)?.let { return it }
        if (rawPlaylistIdRegex.matches(trimmed)) return trimmed
        return null
    }

    fun extractVideoId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val urlToken = urlInTextRegex.find(trimmed)?.value ?: trimmed
        videoIdParamRegex.find(urlToken)?.groupValues?.getOrNull(1)?.let { return it }
        if (rawVideoIdRegex.matches(trimmed)) return trimmed
        return null
    }

    fun isPersonalizedRadioListId(playlistId: String): Boolean {
        return playlistId.startsWith("RD") || playlistId == "LM" || playlistId == "WL" || playlistId == "LL"
    }

    fun parseWatchPageVideoDetails(html: String, videoId: String): ParsedPlaylistTrack? {
        val jsonStr = extractJsonObjectAfterMarker(html, "var ytInitialPlayerResponse = ")
            ?: extractJsonObjectAfterMarker(html, "ytInitialPlayerResponse = ")
            ?: return null
        return try {
            val root = JSONObject(jsonStr)
            val details = root.optJSONObject("videoDetails") ?: return null
            val title = details.optString("title").takeIf { it.isNotBlank() } ?: return null
            val rawAuthor = details.optString("author", "Unknown Artist")
            val durationSeconds = details.optString("lengthSeconds").toIntOrNull() ?: 0
            val thumb = details.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
                ?.let { arr -> if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url") else null }
            ParsedPlaylistTrack(
                videoId = details.optString("videoId").takeIf { it.length == 11 } ?: videoId,
                title = normalizeUnicode(title),
                artist = cleanArtistName(rawAuthor).ifBlank { "Unknown Artist" },
                durationSeconds = durationSeconds,
                thumbnailUrl = thumb
            )
        } catch (_: Exception) {
            null
        }
    }

    fun normalizeUnicode(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFC)

    fun cleanTrackTitleForBpmSearch(rawTitle: String): String {
        var cleaned = normalizeUnicode(rawTitle).replace('\u3000', ' ').trim()
        cleaned = pipeSuffixRegex.replace(cleaned, "")
        cleaned = noiseParensRegex.replace(cleaned, "")
        cleaned = trailingNoiseRegex.replace(cleaned, "")
        cleaned = bareNoiseRegex.replace(cleaned, "")
        cleaned = featRegex.replace(cleaned, "")
        cleaned = hashtagRegex.replace(cleaned, "")
        return cleaned.replace(Regex("\\s+"), " ").trim()
    }

    fun cleanArtistName(rawArtist: String): String {
        return normalizeUnicode(rawArtist)
            .replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*VEVO$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+Official$", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    /**
     * Builds ordered search queries for BPM lookup from a YouTube title + channel name.
     * Handles formats like "ARTIST - Song Title (Official M/V)" and "Song Title - Artist | Official MV".
     */
    fun buildBpmSearchQueries(rawTitle: String, rawArtist: String): List<String> {
        val cleanTitle = cleanTrackTitleForBpmSearch(rawTitle)
        val cleanArtist = cleanArtistName(rawArtist)
        val noParensTitle = cleanTitle.replace(Regex("\\s*[\\(\\[][^\\)\\]]*[\\)\\]]"), "").trim()
        val queries = LinkedHashSet<String>()

        // Handle Japanese/CJK quoted titles (e.g. "YOASOBI「怪物」... (YOASOBI - Monster)")
        val cjkQuoted = cjkQuotedTitleRegex.find(noParensTitle)?.groupValues?.getOrNull(1)?.trim()
        if (!cjkQuoted.isNullOrBlank()) {
            if (cleanArtist.isNotBlank() && !cleanArtist.equals("Unknown Artist", ignoreCase = true)) {
                queries.add("$cleanArtist $cjkQuoted")
            }
            queries.add(cjkQuoted)
        }

        // Extract bilingual/alternate title inside parentheses (e.g. "(YOASOBI - Monster)")
        for (match in parenContentRegex.findAll(cleanTitle)) {
            val inside = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (inside.length < 2) continue
            val innerDash = inside.split(Regex("\\s+[-–—]\\s+"), limit = 2)
            if (innerDash.size == 2) {
                val left = innerDash[0].trim()
                val right = innerDash[1].trim()
                if (left.isNotBlank() && right.isNotBlank()) {
                    queries.add("$left $right")
                }
            } else if (cleanArtist.isNotBlank() && !cleanArtist.equals("Unknown Artist", ignoreCase = true)) {
                if (!inside.lowercase().contains(cleanArtist.lowercase())) {
                    queries.add("$cleanArtist $inside")
                } else {
                    queries.add(inside)
                }
            } else {
                queries.add(inside)
            }
        }

        // If title contains "A - B", one side is typically artist and the other is song
        val dashParts = noParensTitle.split(Regex("\\s+[-–—]\\s+"), limit = 2)
        if (dashParts.size == 2) {
            val left = dashParts[0].trim()
            val right = dashParts[1].trim()
            val artistLower = cleanArtist.lowercase()
            val leftMatchesArtist = artistLower.isNotBlank() &&
                (left.lowercase().contains(artistLower) || artistLower.contains(left.lowercase()))
            val rightMatchesArtist = artistLower.isNotBlank() &&
                (right.lowercase().contains(artistLower) || artistLower.contains(right.lowercase()))

            when {
                leftMatchesArtist && right.isNotBlank() -> {
                    queries.add("$cleanArtist $right")
                    queries.add(right)
                }
                rightMatchesArtist && left.isNotBlank() -> {
                    queries.add("$cleanArtist $left")
                    queries.add(left)
                }
                else -> {
                    queries.add("$left $right")
                    if (cleanArtist.isNotBlank() && !cleanArtist.equals("Unknown Artist", ignoreCase = true)) {
                        queries.add("$cleanArtist $right")
                        queries.add("$cleanArtist $left")
                    }
                    queries.add(right)
                    queries.add(left)
                }
            }
        } else {
            if (cleanArtist.isNotBlank() && !cleanArtist.equals("Unknown Artist", ignoreCase = true)) {
                if (!noParensTitle.lowercase().contains(cleanArtist.lowercase())) {
                    queries.add("$cleanArtist $noParensTitle")
                }
            }
            queries.add(noParensTitle)
        }

        if (cleanTitle.isNotBlank() && cleanTitle != noParensTitle) {
            queries.add(cleanTitle)
        }
        return queries.filter { it.isNotBlank() }.take(5)
    }

    fun parsePlaylistHtml(html: String, playlistId: String): ParsedPlaylist {
        val apiKey = apiKeyRegex.find(html)?.groupValues?.getOrNull(1)
        val clientVer = clientVersionRegex.find(html)?.groupValues?.getOrNull(1)

        val jsonStr = extractJsonObjectAfterMarker(html, "var ytInitialData = ")
            ?: extractJsonObjectAfterMarker(html, "ytInitialData = ")
            ?: extractJsonObjectAfterMarker(html, "window[\"ytInitialData\"] = ")
            ?: return ParsedPlaylist(playlistId, "YouTube Music Playlist", emptyList(), null, apiKey, clientVer)

        return try {
            val root = JSONObject(jsonStr)
            val title = root.optJSONObject("metadata")
                ?.optJSONObject("playlistMetadataRenderer")
                ?.optString("title")
                ?.takeIf { it.isNotBlank() }
                ?: root.optJSONObject("header")
                    ?.optJSONObject("playlistHeaderRenderer")
                    ?.optJSONObject("title")
                    ?.optString("simpleText")
                    ?.takeIf { it.isNotBlank() }
                ?: root.optJSONObject("header")
                    ?.optJSONObject("pageHeaderRenderer")
                    ?.optString("pageTitle")
                    ?.takeIf { it.isNotBlank() }
                ?: "YouTube Music Playlist"

            val tracks = mutableListOf<ParsedPlaylistTrack>()
            val seenIds = mutableSetOf<String>()
            val continuations = mutableListOf<String>()
            collectTracksAndContinuations(root, tracks, seenIds, continuations)
            ParsedPlaylist(
                playlistId = playlistId,
                title = normalizeUnicode(title),
                tracks = tracks,
                continuationToken = continuations.firstOrNull(),
                innertubeApiKey = apiKey,
                clientVersion = clientVer
            )
        } catch (_: Exception) {
            ParsedPlaylist(playlistId, "YouTube Music Playlist", emptyList(), null, apiKey, clientVer)
        }
    }

    fun parseContinuationResponse(jsonStr: String, seenIds: MutableSet<String>): Pair<List<ParsedPlaylistTrack>, String?> {
        return try {
            val root = JSONObject(jsonStr)
            val tracks = mutableListOf<ParsedPlaylistTrack>()
            val continuations = mutableListOf<String>()
            collectTracksAndContinuations(root, tracks, seenIds, continuations)
            tracks to continuations.firstOrNull()
        } catch (_: Exception) {
            emptyList<ParsedPlaylistTrack>() to null
        }
    }

    fun parseOEmbedTrack(jsonStr: String, videoId: String): ParsedPlaylistTrack? {
        return try {
            val obj = JSONObject(jsonStr)
            val title = obj.optString("title").takeIf { it.isNotBlank() } ?: return null
            val artist = cleanArtistName(obj.optString("author_name", "Unknown Artist"))
            val thumb = obj.optString("thumbnail_url").takeIf { it.isNotBlank() }
            ParsedPlaylistTrack(
                videoId = videoId,
                title = normalizeUnicode(title),
                artist = artist.ifBlank { "Unknown Artist" },
                durationSeconds = 0,
                thumbnailUrl = thumb
            )
        } catch (_: Exception) {
            null
        }
    }

    fun parseDeezerTopTrackId(searchJson: String): Long? =
        selectBestDeezerTrackId(searchJson, targetTitle = "", targetArtist = "")

    private val undesiredVariantKeywords = listOf(
        "remix", "sped up", "speed up", "slowed", "nightcore", "karaoke",
        "instrumental", "8d", "lofi", "lo-fi", "mashup", "cover", "piano version", "acoustic"
    )
    private val tempoAlteringVariantKeywords = listOf(
        "remix", "sped up", "speed up", "slowed", "nightcore", "vinahouse"
    )

    private fun foldForMatch(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFKC)
        val stripped = Normalizer.normalize(decomposed, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return Normalizer.normalize(stripped, Normalizer.Form.NFC)
            .replace("đ", "d")
            .replace("Đ", "d")
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun tokenSet(text: String): Set<String> =
        foldForMatch(text)
            .split(' ')
            .filter { tok ->
                tok.length >= 2 || tok.any { ch -> Character.UnicodeScript.of(ch.code) != Character.UnicodeScript.LATIN }
            }
            .toSet()

    fun selectBestDeezerTrackId(
        searchJson: String,
        targetTitle: String,
        targetArtist: String
    ): Long? {
        return try {
            val data = JSONObject(searchJson).optJSONArray("data") ?: return null
            if (data.length() == 0) return null
            if (targetTitle.isBlank()) {
                val id = data.optJSONObject(0)?.optLong("id", -1L) ?: -1L
                return if (id > 0L) id else null
            }

            val cleanTargetTitle = foldForMatch(cleanTrackTitleForBpmSearch(targetTitle))
            val targetTitleTokens = tokenSet(cleanTrackTitleForBpmSearch(targetTitle))
            val targetArtistTokens = tokenSet(cleanArtistName(targetArtist))
            val targetFull = "$cleanTargetTitle ${foldForMatch(targetArtist)}"

            var bestId: Long? = null
            var bestScore = Double.NEGATIVE_INFINITY

            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val id = item.optLong("id", -1L)
                if (id <= 0L) continue
                val candTitle = item.optString("title", "")
                val candArtist = item.optJSONObject("artist")?.optString("name", "") ?: ""
                val candTitleFold = foldForMatch(candTitle)
                val candTokens = tokenSet(candTitle) + tokenSet(candArtist)

                val titleOverlap = if (targetTitleTokens.isEmpty()) 0.0 else {
                    targetTitleTokens.count { it in candTokens }.toDouble() / targetTitleTokens.size.toDouble()
                }
                val artistOverlap = if (targetArtistTokens.isEmpty()) 0.0 else {
                    targetArtistTokens.count { it in candTokens }.toDouble() / targetArtistTokens.size.toDouble()
                }
                val nonEmptySubstringMatch = candTitleFold.isNotEmpty() && cleanTargetTitle.isNotEmpty() &&
                    (cleanTargetTitle.contains(candTitleFold) || candTitleFold.contains(cleanTargetTitle))
                // Reject completely unrelated matches (never treat empty strings as matching)
                if (titleOverlap < 0.34 && !nonEmptySubstringMatch) {
                    continue
                }

                var penalty = 0.0
                for (kw in undesiredVariantKeywords) {
                    if (candTitleFold.contains(kw) && !targetFull.contains(kw)) {
                        penalty += 2.5
                    }
                }
                // Conversely, if target is a remix/sped-up/nightcore version, penalize non-variant ballads
                for (kw in tempoAlteringVariantKeywords) {
                    if (targetFull.contains(kw) && !candTitleFold.contains(kw)) {
                        penalty += 2.0
                    }
                }
                val rankBonus = (data.length() - i) * 0.04
                val score = titleOverlap * 3.0 + artistOverlap * 1.5 + rankBonus - penalty
                if (score > bestScore) {
                    bestScore = score
                    bestId = id
                }
            }
            bestId
        } catch (_: Exception) {
            null
        }
    }

    fun parseDeezerTrackBpm(trackJson: String): Double? =
        parseDeezerTrackDetails(trackJson).bpm

    fun parseDeezerTrackDetails(trackJson: String): DeezerTrackDetails {
        return try {
            val obj = JSONObject(trackJson)
            val rawBpm = obj.optDouble("bpm", 0.0)
            val bpm = if (rawBpm in 40.0..240.0) rawBpm else null
            val preview = obj.optString("preview")
                .takeIf { it.startsWith("https://") }
            DeezerTrackDetails(bpm = bpm, previewUrl = preview)
        } catch (_: Exception) {
            DeezerTrackDetails(null, null)
        }
    }

    fun parseItunesPreviewUrl(searchJson: String): String? =
        selectBestItunesPreviewUrl(searchJson, targetTitle = "", targetArtist = "")

    fun selectBestItunesPreviewUrl(
        searchJson: String,
        targetTitle: String,
        targetArtist: String
    ): String? {
        return try {
            val results = JSONObject(searchJson).optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            if (targetTitle.isBlank()) {
                for (i in 0 until results.length()) {
                    val p = results.optJSONObject(i)?.optString("previewUrl").orEmpty()
                    if (p.startsWith("https://")) return p
                }
                return null
            }

            val cleanTargetTitle = foldForMatch(cleanTrackTitleForBpmSearch(targetTitle))
            val targetTitleTokens = tokenSet(cleanTrackTitleForBpmSearch(targetTitle))
            val targetArtistTokens = tokenSet(cleanArtistName(targetArtist))
            val targetFull = foldForMatch("$targetTitle $targetArtist")

            var bestPreview: String? = null
            var bestScore = Double.NEGATIVE_INFINITY

            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val preview = item.optString("previewUrl")
                if (!preview.startsWith("https://")) continue
                val candTitle = item.optString("trackName", "")
                val candArtist = item.optString("artistName", "")
                val candTitleFold = foldForMatch(candTitle)
                val candTokens = tokenSet(candTitle) + tokenSet(candArtist)

                val titleOverlap = if (targetTitleTokens.isEmpty()) 0.0 else {
                    targetTitleTokens.count { it in candTokens }.toDouble() / targetTitleTokens.size.toDouble()
                }
                val artistOverlap = if (targetArtistTokens.isEmpty()) 0.0 else {
                    targetArtistTokens.count { it in candTokens }.toDouble() / targetArtistTokens.size.toDouble()
                }
                val nonEmptySubstringMatch = candTitleFold.isNotEmpty() && cleanTargetTitle.isNotEmpty() &&
                    (cleanTargetTitle.contains(candTitleFold) || candTitleFold.contains(cleanTargetTitle))
                // Strictly require real title overlap (or bilingual substring match with matching artist)
                if (titleOverlap < 0.45 && !(nonEmptySubstringMatch && artistOverlap >= 0.5)) continue

                var penalty = 0.0
                for (kw in undesiredVariantKeywords) {
                    if (candTitleFold.contains(kw) && !targetFull.contains(kw)) {
                        penalty += 2.5
                    }
                }
                for (kw in tempoAlteringVariantKeywords) {
                    if (targetFull.contains(kw) && !candTitleFold.contains(kw)) {
                        penalty += 2.0
                    }
                }
                val score = titleOverlap * 3.0 + artistOverlap * 1.5 - penalty
                if (score > bestScore) {
                    bestScore = score
                    bestPreview = preview
                }
            }
            bestPreview
        } catch (_: Exception) {
            null
        }
    }

    private fun collectTracksAndContinuations(
        node: Any?,
        out: MutableList<ParsedPlaylistTrack>,
        seenIds: MutableSet<String>,
        continuations: MutableList<String>
    ) {
        when (node) {
            is JSONObject -> {
                val pvr = node.optJSONObject("playlistVideoRenderer")
                if (pvr != null) {
                    parsePlaylistVideoRenderer(pvr)?.let { track ->
                        if (seenIds.add(track.videoId)) out.add(track)
                    }
                }
                val lvm = node.optJSONObject("lockupViewModel")
                if (lvm != null) {
                    parseLockupViewModel(lvm)?.let { track ->
                        if (seenIds.add(track.videoId)) out.add(track)
                    }
                }
                val contCmd = node.optJSONObject("continuationCommand")
                if (contCmd != null) {
                    val token = contCmd.optString("token")
                        .takeIf { it.isNotBlank() }
                        ?: contCmd.optJSONObject("innertubeCommand")
                            ?.optJSONObject("continuationCommand")
                            ?.optString("token")
                            ?.takeIf { it.isNotBlank() }
                    if (token != null && token !in continuations) {
                        continuations.add(token)
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "playlistVideoRenderer" && key != "lockupViewModel") {
                        collectTracksAndContinuations(node.opt(key), out, seenIds, continuations)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectTracksAndContinuations(node.opt(i), out, seenIds, continuations)
                }
            }
        }
    }

    private fun parseLockupViewModel(lvm: JSONObject): ParsedPlaylistTrack? {
        val contentType = lvm.optString("contentType")
        if (contentType.isNotBlank() && contentType != "LOCKUP_CONTENT_TYPE_VIDEO") return null
        val videoId = lvm.optString("contentId").takeIf { it.length == 11 } ?: return null
        val meta = lvm.optJSONObject("metadata")
            ?.optJSONObject("lockupMetadataViewModel")
            ?: return null
        val title = meta.optJSONObject("title")?.optString("content")?.takeIf { it.isNotBlank() } ?: return null

        val rows = meta.optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")
        val rawArtist = rows?.optJSONObject(0)
            ?.optJSONArray("metadataParts")
            ?.optJSONObject(0)
            ?.optJSONObject("text")
            ?.optString("content")
            ?: "Unknown Artist"

        val thumbModel = lvm.optJSONObject("contentImage")?.optJSONObject("thumbnailViewModel")
        val thumbSources = thumbModel?.optJSONObject("image")?.optJSONArray("sources")
        val thumbUrl = thumbSources?.let { arr ->
            if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url") else null
        }

        var durationSeconds = 0
        val overlays = thumbModel?.optJSONArray("overlays")
        if (overlays != null) {
            for (i in 0 until overlays.length()) {
                val badges = overlays.optJSONObject(i)
                    ?.optJSONObject("thumbnailBottomOverlayViewModel")
                    ?.optJSONArray("badges") ?: continue
                for (b in 0 until badges.length()) {
                    val text = badges.optJSONObject(b)
                        ?.optJSONObject("thumbnailBadgeViewModel")
                        ?.optString("text")
                    val parsedSec = parseColonDuration(text)
                    if (parsedSec > 0) {
                        durationSeconds = parsedSec
                        break
                    }
                }
                if (durationSeconds > 0) break
            }
        }

        return ParsedPlaylistTrack(
            videoId = videoId,
            title = normalizeUnicode(title),
            artist = cleanArtistName(rawArtist).ifBlank { "Unknown Artist" },
            durationSeconds = durationSeconds,
            thumbnailUrl = thumbUrl
        )
    }

    private fun parsePlaylistVideoRenderer(pvr: JSONObject): ParsedPlaylistTrack? {
        val videoId = pvr.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        val title = extractRunsText(pvr.optJSONObject("title")) ?: return null
        val rawArtist = extractRunsText(pvr.optJSONObject("shortBylineText")) ?: "Unknown Artist"
        val durationSeconds = pvr.optString("lengthSeconds").toIntOrNull()
            ?: parseColonDuration(extractRunsText(pvr.optJSONObject("lengthText")))
        val thumb = pvr.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?.let { arr -> if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url") else null }
        return ParsedPlaylistTrack(
            videoId = videoId,
            title = normalizeUnicode(title),
            artist = cleanArtistName(rawArtist).ifBlank { "Unknown Artist" },
            durationSeconds = durationSeconds,
            thumbnailUrl = thumb
        )
    }

    private fun extractRunsText(obj: JSONObject?): String? {
        if (obj == null) return null
        obj.optString("simpleText").takeIf { it.isNotBlank() }?.let { return it }
        val runs = obj.optJSONArray("runs") ?: return null
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text") ?: "")
        }
        return sb.toString().takeIf { it.isNotBlank() }
    }

    private fun parseColonDuration(text: String?): Int {
        if (text.isNullOrBlank()) return 0
        val parts = text.trim().split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }
    }

    internal fun extractJsonObjectAfterMarker(source: String, marker: String): String? {
        val markerIdx = source.indexOf(marker)
        if (markerIdx < 0) return null
        val start = source.indexOf('{', markerIdx + marker.length)
        if (start < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until source.length) {
            val c = source[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return source.substring(start, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }
}
