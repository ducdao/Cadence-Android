package com.droid.cadence.data.youtube

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.droid.cadence.domain.model.BpmSource
import com.droid.cadence.player.YouTubeSpeedScript
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class YouTubePlaylistParserTest {

    @Test
    fun extractPlaylistId_handlesYouTubeMusicAndShareUrlsWithSiParam() {
        assertEquals(
            "PLCi-Z5AhVe7cgf1ItU6d1qQRAJh2g4dqe",
            YouTubePlaylistParser.extractPlaylistId(
                "https://youtube.com/playlist?list=PLCi-Z5AhVe7cgf1ItU6d1qQRAJh2g4dqe&si=H1F8n5MdbVqkfz9l"
            )
        )
        assertEquals(
            "PLFgquLnL59alCl_2TQvOiD5Vgm1hCaGSI",
            YouTubePlaylistParser.extractPlaylistId(
                "https://music.youtube.com/playlist?list=PLFgquLnL59alCl_2TQvOiD5Vgm1hCaGSI"
            )
        )
        assertEquals(
            "RDCLAK5uy_kmPRjHDECIcuVwnKsx2Ng7fyNgFKWNJFs",
            YouTubePlaylistParser.extractPlaylistId(
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=RDCLAK5uy_kmPRjHDECIcuVwnKsx2Ng7fyNgFKWNJFs&index=2"
            )
        )
        assertEquals(
            "PL1234567890abcdef",
            YouTubePlaylistParser.extractPlaylistId("PL1234567890abcdef")
        )
        assertNull(YouTubePlaylistParser.extractPlaylistId("https://example.com/not-a-playlist"))
    }

    @Test
    fun cleanTrackTitleAndQueries_handlesPipesVietnameseDiacriticsAndOfficialTags() {
        assertEquals(
            "Blinding Lights",
            YouTubePlaylistParser.cleanTrackTitleForBpmSearch("Blinding Lights (Official Audio)")
        )
        assertEquals(
            "BÍCH PHƯƠNG - Let's Du Dua",
            YouTubePlaylistParser.cleanTrackTitleForBpmSearch("BÍCH PHƯƠNG - Let's Du Dua (Official M/V)")
        )
        assertEquals(
            "PHƯƠNG MỸ CHI x DTAP - VŨ TRỤ CÓ ANH",
            YouTubePlaylistParser.cleanTrackTitleForBpmSearch(
                "PHƯƠNG MỸ CHI x DTAP - VŨ TRỤ CÓ ANH ft. Pháo | Official Music Video"
            )
        )
        assertEquals(
            "MIN",
            YouTubePlaylistParser.cleanArtistName("MIN OFFICIAL")
        )

        val queries = YouTubePlaylistParser.buildBpmSearchQueries(
            rawTitle = "MIN - TRÊN TÌNH BẠN DƯỚI TÌNH YÊU | OFFICIAL MUSIC VIDEO",
            rawArtist = "MIN OFFICIAL"
        )
        assertTrue(
            "Expected clean artist + song query, got $queries",
            queries.first().equals("MIN TRÊN TÌNH BẠN DƯỚI TÌNH YÊU", ignoreCase = true)
        )
    }

    @Test
    fun parsePlaylistFromHtml_extractsModernLockupViewModelAndContinuationToken() {
        val sampleHtml = """
            <html><body><script>
            ytcfg.set({"INNERTUBE_API_KEY":"AIzaSyTestKey123","clientVersion":"2.20261217.11.00"});
            var ytInitialData = {
              "metadata": {
                "playlistMetadataRenderer": {
                  "title": "Nhạc Việt"
                }
              },
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "itemSectionRenderer": {
                              "contents": [
                                {
                                  "lockupViewModel": {
                                    "contentId": "ZF3b1nK-TjM",
                                    "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
                                    "contentImage": {
                                      "thumbnailViewModel": {
                                        "image": {"sources": [{"url": "https://i.ytimg.com/vi/ZF3b1nK-TjM/hqdefault.jpg"}]},
                                        "overlays": [{
                                          "thumbnailBottomOverlayViewModel": {
                                            "badges": [{
                                              "thumbnailBadgeViewModel": {"text": "3:44"}
                                            }]
                                          }
                                        }]
                                      }
                                    },
                                    "metadata": {
                                      "lockupMetadataViewModel": {
                                        "title": {"content": "BÍCH PHƯƠNG - Let's Du Dua (Official M/V)"},
                                        "metadata": {
                                          "contentMetadataViewModel": {
                                            "metadataRows": [{
                                              "metadataParts": [{"text": {"content": "BÍCH PHƯƠNG"}}]
                                            }]
                                          }
                                        }
                                      }
                                    }
                                  }
                                },
                                {
                                  "continuationItemViewModel": {
                                    "continuationCommand": {
                                      "innertubeCommand": {
                                        "continuationCommand": {
                                          "token": "NEXT_PAGE_TOKEN_XYZ"
                                        }
                                      }
                                    }
                                  }
                                }
                              ]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            };
            </script></body></html>
        """.trimIndent()

        val parsed = YouTubePlaylistParser.parsePlaylistHtml(sampleHtml, "PLCi-Z5AhVe7cgf1ItU6d1qQRAJh2g4dqe")
        assertEquals("Nhạc Việt", parsed.title)
        assertEquals(1, parsed.tracks.size)
        assertEquals("ZF3b1nK-TjM", parsed.tracks[0].videoId)
        assertEquals("BÍCH PHƯƠNG - Let's Du Dua (Official M/V)", parsed.tracks[0].title)
        assertEquals("BÍCH PHƯƠNG", parsed.tracks[0].artist)
        assertEquals(224, parsed.tracks[0].durationSeconds)
        assertEquals("NEXT_PAGE_TOKEN_XYZ", parsed.continuationToken)
        assertEquals("AIzaSyTestKey123", parsed.innertubeApiKey)
    }

    @Test
    fun parsePlaylistFromHtml_stillSupportsLegacyPlaylistVideoRenderer() {
        val legacyHtml = """
            <html><body><script>var ytInitialData = {
              "metadata": {"playlistMetadataRenderer": {"title": "Tempo Run 10K Mix"}},
              "contents": {"items": [{
                "playlistVideoRenderer": {
                  "videoId": "fHI8X4OXluQ",
                  "title": {"runs": [{"text": "Blinding Lights (Official Audio)"}]},
                  "shortBylineText": {"runs": [{"text": "The Weeknd - Topic"}]},
                  "lengthSeconds": "200"
                }
              }]}
            };</script></body></html>
        """.trimIndent()

        val parsed = YouTubePlaylistParser.parsePlaylistHtml(legacyHtml, "PLLegacy")
        assertEquals("Tempo Run 10K Mix", parsed.title)
        assertEquals(1, parsed.tracks.size)
        assertEquals("The Weeknd", parsed.tracks[0].artist)
        assertEquals(200, parsed.tracks[0].durationSeconds)
    }

    @Test
    fun playlistImporter_followsContinuationPagination() = runTest {
        val page1Html = """
            <script>
            ytcfg.set({"INNERTUBE_API_KEY":"TESTKEY","clientVersion":"2.20261217.11.00"});
            var ytInitialData = {
              "metadata":{"playlistMetadataRenderer":{"title":"Nhạc Việt"}},
              "items":[
                {"lockupViewModel":{"contentId":"AAAAAAAAAAA","contentType":"LOCKUP_CONTENT_TYPE_VIDEO",
                  "metadata":{"lockupMetadataViewModel":{"title":{"content":"Track 1"},"metadata":{"contentMetadataViewModel":{"metadataRows":[{"metadataParts":[{"text":{"content":"Artist 1"}}]}]}}}}}},
                {"continuationItemViewModel":{"continuationCommand":{"innertubeCommand":{"continuationCommand":{"token":"PAGE2TOK"}}}}}
              ]
            };
            </script>
        """.trimIndent()
        val page2Json = """
            {"onResponseReceivedActions":[{"appendContinuationItemsAction":{"continuationItems":[
              {"lockupViewModel":{"contentId":"BBBBBBBBBBB","contentType":"LOCKUP_CONTENT_TYPE_VIDEO",
                "metadata":{"lockupMetadataViewModel":{"title":{"content":"Track 2"},"metadata":{"contentMetadataViewModel":{"metadataRows":[{"metadataParts":[{"text":{"content":"Artist 2"}}]}]}}}}}}
            ]}}]}
        """.trimIndent()

        val fakeClient = object : CadenceHttpClient {
            override suspend fun get(url: String, headers: Map<String, String>): String = page1Html
            override suspend fun postJson(url: String, jsonBody: String, headers: Map<String, String>): String = page2Json
        }

        val importer = YouTubePlaylistImporter(fakeClient)
        val result = importer.fetchPlaylist("https://youtube.com/playlist?list=PLCi-Z5AhVe7cgf1ItU6d1qQRAJh2g4dqe&si=abc")
        assertEquals("Nhạc Việt", result.title)
        assertEquals(2, result.tracks.size)
        assertEquals("AAAAAAAAAAA", result.tracks[0].videoId)
        assertEquals("BBBBBBBBBBB", result.tracks[1].videoId)
    }

    @Test
    fun remoteBpmLookup_fallsBackToPreviewAudioDspWhenDeezerBpmIsZero() = runTest {
        val fakeClient = object : CadenceHttpClient {
            override suspend fun get(url: String, headers: Map<String, String>): String = when {
                url.contains("api.deezer.com/search") ->
                    """{"data":[{"id":999,"title":"Vũ Trụ Có Anh"}]}"""
                url.contains("api.deezer.com/track/999") ->
                    """{"id":999,"bpm":0,"preview":"https://cdns-preview-x.dzcdn.net/stream/sample.mp3"}"""
                else -> "{}"
            }

            override suspend fun downloadToFile(url: String, destFile: File, headers: Map<String, String>): Boolean {
                destFile.writeBytes(ByteArray(2048))
                return true
            }
        }

        val service = RemoteBpmLookupService(fakeClient)
        val tmpDir = java.nio.file.Files.createTempDirectory("cadence_preview_test").toFile()
        try {
            val result = service.lookupBpm(
                title = "PHƯƠNG MỸ CHI x DTAP - VŨ TRỤ CÓ ANH ft. Pháo | Official Music Video",
                artist = "Phương Mỹ Chi",
                cacheDir = tmpDir,
                analyzeAudioFile = { 126.0 }
            )
            assertNotNull(result)
            assertEquals(126.0, result!!.bpm, 0.01)
            assertEquals(BpmSource.ON_DEVICE_DSP, result.source)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun extractVideoId_handlesAllYouTubeLinkFormatsAndShareText() {
        assertEquals("FkOt19CUC30", YouTubePlaylistParser.extractVideoId("https://youtu.be/FkOt19CUC30?si=xyz"))
        assertEquals("ZF3b1nK-TjM", YouTubePlaylistParser.extractVideoId("https://www.youtube.com/watch?v=ZF3b1nK-TjM"))
        assertEquals("ZF3b1nK-TjM", YouTubePlaylistParser.extractVideoId("https://music.youtube.com/watch?v=ZF3b1nK-TjM&feature=share"))
        assertEquals("abc123DEF45", YouTubePlaylistParser.extractVideoId("https://youtube.com/shorts/abc123DEF45?feature=share"))
        assertEquals("live9876543", YouTubePlaylistParser.extractVideoId("https://www.youtube.com/live/live9876543"))
        assertEquals("FkOt19CUC30", YouTubePlaylistParser.extractVideoId("Check this song out: https://youtu.be/FkOt19CUC30"))
        assertEquals("FkOt19CUC30", YouTubePlaylistParser.extractVideoId("FkOt19CUC30"))
    }

    @Test
    fun playlistImporter_importsSingleVideoAndRadioLinksViaWatchPageDetails() = runTest {
        val watchHtml = """
            <html><script>var ytInitialPlayerResponse = {
              "videoDetails": {
                "videoId": "FkOt19CUC30",
                "title": "BÍCH PHƯƠNG - Bùa Yêu (Official M/V)",
                "author": "BÍCH PHƯƠNG",
                "lengthSeconds": "269"
              }
            };</script></html>
        """.trimIndent()
        val fakeClient = object : CadenceHttpClient {
            override suspend fun get(url: String, headers: Map<String, String>): String = watchHtml
        }
        val importer = YouTubePlaylistImporter(fakeClient)

        val single = importer.fetchPlaylist("https://youtu.be/FkOt19CUC30?si=share123")
        assertEquals(1, single.tracks.size)
        assertEquals("FkOt19CUC30", single.tracks[0].videoId)
        assertEquals(269, single.tracks[0].durationSeconds)

        val radio = importer.fetchPlaylist("https://music.youtube.com/watch?v=FkOt19CUC30&list=RDAMVMFkOt19CUC30")
        assertEquals(1, radio.tracks.size)
        assertEquals("FkOt19CUC30", radio.tracks[0].videoId)
    }

    @Test
    fun youtubeSpeedScript_enablesLoopWhenRepeatOneIsTrue() {
        val repeatOn = YouTubeSpeedScript.buildEnforcementScript(
            rate = 1.25f,
            preservePitch = true,
            shouldPlay = true,
            repeatOne = true
        )
        assertTrue(repeatOn.contains("window.__cadenceRepeatOne = true;"))
        assertTrue(repeatOn.contains("v.loop = window.__cadenceRepeatOne;"))

        val repeatOff = YouTubeSpeedScript.buildEnforcementScript(
            rate = 1.25f,
            preservePitch = true,
            shouldPlay = true,
            repeatOne = false,
            ensureUnmute = true
        )
        assertTrue(repeatOff.contains("window.__cadenceRepeatOne = false;"))
        assertTrue(repeatOff.contains("window.__cadenceNeedsUnmute = true;"))
        assertTrue(repeatOff.contains("mp.unMute()"))
        assertTrue(repeatOff.contains("v.muted = false;"))
        assertTrue(repeatOff.contains("visibilitychange"))
        assertTrue(repeatOff.contains("visibilityState"))

        val bgOn = YouTubeSpeedScript.buildBackgroundModeScript(true)
        assertTrue(bgOn.contains("window.__cadenceBgMode = true;"))
        assertTrue(bgOn.contains("5000"))
        val bgOff = YouTubeSpeedScript.buildBackgroundModeScript(false)
        assertTrue(bgOff.contains("window.__cadenceBgMode = false;"))
        assertTrue(repeatOff.contains("setPlaybackQuality('small')"))
        assertTrue(repeatOff.contains("cadence-clean-player-css"))
        assertTrue(repeatOff.contains("!window.__cadenceBgMode && window.__cadenceTelemetryEnabled !== false && window.CadenceBridge"))
        assertTrue(YouTubeSpeedScript.buildTelemetryEnabledScript(false).contains("window.__cadenceTelemetryEnabled = false;"))
        assertTrue(YouTubeSpeedScript.buildTelemetryEnabledScript(true).contains("window.__cadenceTelemetryEnabled = true;"))
    }

    @Test
    fun selectBestDeezerAndItunes_skipsRemixesAndRejectsUnrelatedSongs() {
        val deezerJson = """
            {"data":[
              {"id":101,"title":"Bật Tình Yêu Lên (Remix)","artist":{"name":"Hòa Minzy"}},
              {"id":102,"title":"Bật Tình Yêu Lên","artist":{"name":"Hòa Minzy"}}
            ]}
        """.trimIndent()
        val chosen = YouTubePlaylistParser.selectBestDeezerTrackId(
            searchJson = deezerJson,
            targetTitle = "Bật Tình Yêu Lên - Hòa Minzy x Tăng Duy Tân | MV Lyrics",
            targetArtist = "Hòa Minzy"
        )
        assertEquals(102L, chosen)

        val itunesUnrelated = """
            {"results":[
              {"trackName":"Diệu Kỳ Việt Nam","artistName":"Bích Phương","previewUrl":"https://audio.itunes.apple.com/wrong.m4a"}
            ]}
        """.trimIndent()
        val preview = YouTubePlaylistParser.selectBestItunesPreviewUrl(
            searchJson = itunesUnrelated,
            targetTitle = "BÍCH PHƯƠNG - Let's Du Dua (Official M/V)",
            targetArtist = "BÍCH PHƯƠNG"
        )
        assertNull("Must reject unrelated song from iTunes fallback", preview)
    }

    @Test
    fun yoasobiMonster170Bpm_urlExtractionQueriesAndCjkMatchingWorkAccurately() {
        val url = "https://www.youtube.com/watch?v=dy90tA3TT1c"
        assertEquals("dy90tA3TT1c", YouTubePlaylistParser.extractVideoId(url))

        val title = "YOASOBI「怪物」Official Music Video　(YOASOBI - Monster)"
        val artist = "YOASOBI"
        val queries = YouTubePlaylistParser.buildBpmSearchQueries(title, artist)
        assertTrue("Expected CJK query 'YOASOBI 怪物' in $queries", queries.any { it.contains("怪物") })
        assertTrue("Expected bilingual query 'YOASOBI Monster' in $queries", queries.any { it.equals("YOASOBI Monster", ignoreCase = true) })

        // Real Deezer search response places unrelated track "夜に駆ける" first and "怪物" second
        val realDeezerJson = """
            {"data":[
              {"id":824731152,"title":"夜に駆ける","artist":{"name":"YOASOBI"}},
              {"id":1171495792,"title":"怪物","artist":{"name":"YOASOBI"}},
              {"id":1397614512,"title":"Into The Night","artist":{"name":"YOASOBI"}}
            ]}
        """.trimIndent()
        val chosenDeezerId = YouTubePlaylistParser.selectBestDeezerTrackId(realDeezerJson, title, artist)
        assertEquals("Must match 怪物 (1171495792), not 夜に駆ける", 1171495792L, chosenDeezerId)

        // Real iTunes search response for YOASOBI - Monster
        val realItunesJson = """
            {"results":[
              {"trackName":"Monster","artistName":"YOASOBI","previewUrl":"https://audio-ssl.itunes.apple.com/monster.m4a"},
              {"trackName":"Monster (YOASOBI 5th ANNIVERSARY DOME LIVE 2024)","artistName":"YOASOBI","previewUrl":"https://audio-ssl.itunes.apple.com/monster-live.m4a"}
            ]}
        """.trimIndent()
        val chosenPreview = YouTubePlaylistParser.selectBestItunesPreviewUrl(realItunesJson, title, artist)
        assertEquals("https://audio-ssl.itunes.apple.com/monster.m4a", chosenPreview)
    }

    @Test
    fun thuongNhauDenTheRemix140Bpm_extractsVideoIdAndPrefersRemixOverSlowBallad() {
        val url = "https://www.youtube.com/watch?v=sSO-0fvKCQQ"
        assertEquals("sSO-0fvKCQQ", YouTubePlaylistParser.extractVideoId(url))

        val title = "Thương Nhau Đến Thế Remix | Hot tiktok | DJ HYENA X GIA HUY | Tương Tư Anh Như Nắm Tro Tàn Remix Hot"
        val artist = "DJ HYENA"
        val queries = YouTubePlaylistParser.buildBpmSearchQueries(title, artist)
        assertTrue("Expected remix title in queries: $queries", queries.any { it.contains("Thương Nhau Đến Thế Remix", ignoreCase = true) })

        // Must prefer the remix variant over the slow non-remix original ballad
        val itunesJson = """
            {"results":[
              {"trackName":"Thương Nhau Đến Thế","artistName":"Gia Huy","previewUrl":"https://audio-ssl.itunes.apple.com/slow-ballad.m4a"},
              {"trackName":"Thương Nhau Đến Thế (Remix)","artistName":"Gia Huy","previewUrl":"https://audio-ssl.itunes.apple.com/remix-140.m4a"}
            ]}
        """.trimIndent()
        val chosen = YouTubePlaylistParser.selectBestItunesPreviewUrl(itunesJson, title, artist)
        assertEquals("https://audio-ssl.itunes.apple.com/remix-140.m4a", chosen)
    }
}
