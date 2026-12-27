package com.example.data

import com.example.model.LiveChartEntry
import com.example.model.Track
import com.example.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

enum class TrendingFeedWindow(val label: String, val audiusTime: String?, val badgeLabel: String) {
    FRESH_WEEK("This Week", "week", "Weekly Hot"),
    UNDERGROUND("Fresh Drops", null, "Fresh Drop"),
    HOT_MONTH("This Month", "month", "Month Top"),
    ALL_TIME("All-Time", "allTime", "Classic Hit")
}

data class LiveFeedBundle(
    val charts: List<LiveChartEntry> = emptyList(),
    val radioStations: List<Track> = emptyList(),
    val freshDrops: List<Track> = emptyList()
)

/**
 * Aggregates real, zero-API-key live music update feeds:
 * 1. Apple Music RSS Charts (India / US / UK live rankings — metadata only, zero 30s previews).
 * 2. Radio Browser 24/7 Live FM streams (HTTPS full continuous audio played in-app via ExoPlayer).
 * 3. Audius Trending (This Week / This Month / All-Time / Underground) with failover & pagination.
 * 4. Dynamic Audius host discovery so streams stay connected to healthy live nodes.
 */
class LiveMusicFeedsService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    private val semaphore = Semaphore(6)

    @Volatile
    private var activeAudiusNode: String = "https://api.audius.co"

    @Volatile
    private var activeRadioHost: String? = null

    private val fallbackAudiusNodes = listOf(
        "https://api.audius.co",
        "https://discoveryprovider.audius.co",
        "https://discoveryprovider2.audius.co",
        "https://discoveryprovider3.audius.co"
    )

    private val radioBrowserHosts = listOf(
        "https://de1.api.radio-browser.info",
        "https://fr1.api.radio-browser.info",
        "https://nl1.api.radio-browser.info",
        "https://at1.api.radio-browser.info",
        "https://all.api.radio-browser.info"
    )

    suspend fun fetchLiveFeedBundle(
        regionCode: String = "in",
        window: TrendingFeedWindow = TrendingFeedWindow.FRESH_WEEK,
        onRadioStationsReady: (suspend (List<Track>) -> Unit)? = null
    ): LiveFeedBundle = coroutineScope {
        val nodeDeferred = async { discoverHealthyAudiusNode() }
        val chartsDeferred = async { fetchLiveCharts(regionCode) }
        val radioDeferred = async {
            val stations = fetchLiveRadioStations(regionCode)
            if (stations.isNotEmpty()) {
                onRadioStationsReady?.invoke(stations)
            }
            stations
        }

        val discoveredNode = nodeDeferred.await()
        if (!discoveredNode.isNullOrBlank()) {
            activeAudiusNode = discoveredNode
        }

        val freshDrops = fetchAudiusFreshDrops(
            baseNode = activeAudiusNode,
            window = window,
            offset = 0
        )
        LiveFeedBundle(
            charts = chartsDeferred.await(),
            radioStations = radioDeferred.await(),
            freshDrops = freshDrops
        )
    }

    suspend fun fetchLiveCharts(regionCode: String = "in"): List<LiveChartEntry> = withContext(Dispatchers.IO) {
        val safeRegion = regionCode.lowercase().takeIf { it in setOf("in", "us", "gb") } ?: "in"

        // Primary: Apple Marketing Tools v2 RSS (fast, clean JSON, daily live chart rankings)
        val v2Url = "https://rss.applemarketingtools.com/api/v2/$safeRegion/music/most-played/25/songs.json"
        val v2Body = executeGet(v2Url)
        if (!v2Body.isNullOrBlank()) {
            val parsed = parseAppleRssV2(v2Body, safeRegion)
            if (parsed.isNotEmpty()) return@withContext parsed
        }

        // Fallback: iTunes RSS top songs JSON (metadata only — never extracts preview audio URLs)
        val legacyUrl = "https://itunes.apple.com/$safeRegion/rss/topsongs/limit=25/json"
        val legacyBody = executeGet(legacyUrl)
        if (!legacyBody.isNullOrBlank()) {
            return@withContext parseLegacyItunesRss(legacyBody, safeRegion)
        }
        emptyList()
    }

    suspend fun fetchLiveRadioStations(regionCode: String = "in"): List<Track> = coroutineScope {
        val tags = if (regionCode.equals("in", ignoreCase = true)) {
            listOf(
                "tamil" to "Tamil FM",
                "malayalam" to "Malayalam FM",
                "hindi" to "Hindi FM",
                "punjabi" to "Punjabi FM",
                "kannada" to "Kannada FM",
                "telugu" to "Telugu FM",
                "kpop" to "K-Pop Live",
                "lofi" to "Lo-Fi Radio",
                "pop" to "Live Pop",
                "disco" to "Disco Radio"
            )
        } else {
            listOf(
                "pop" to "Live Pop",
                "indie" to "Indie FM",
                "afrobeats" to "Afrobeats FM",
                "disco" to "Disco Radio",
                "funk" to "Funk Radio",
                "lofi" to "Lo-Fi Radio",
                "electronic" to "Electronic FM",
                "kpop" to "K-Pop Live",
                "tamil" to "Tamil FM",
                "malayalam" to "Malayalam FM"
            )
        }
        val flacDeferred = async { fetchLosslessFlacStations(limit = 6) }
        val jobs = tags.map { (tag, label) ->
            async { fetchStationsByTag(tag, label, limit = 3) }
        }
        val flacStations = flacDeferred.await()
        (flacStations + jobs.flatMap { it.await() })
            .distinctBy { it.uriString }
            .distinctBy { it.id }
            .take(34)
    }

    private suspend fun fetchLosslessFlacStations(limit: Int): List<Track> = withContext(Dispatchers.IO) {
        val fetchLimit = (limit * 2).coerceAtLeast(10)
        val query = "/json/stations/search?codec=FLAC&hidebroken=true&is_https=true&order=clickcount&reverse=true&limit=$fetchLimit"
        queryRadioBrowser(query, "Lossless FLAC", limit)
    }

    private suspend fun fetchStationsByTag(tag: String, label: String, limit: Int): List<Track> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(tag, "UTF-8")
        val fetchLimit = (limit * 3).coerceAtLeast(10)
        val query = "/json/stations/search?tag=$encoded&hidebroken=true&is_https=true&order=clickcount&reverse=true&limit=$fetchLimit"
        queryRadioBrowser(query, label, limit)
    }

    private suspend fun queryRadioBrowser(query: String, label: String, limit: Int): List<Track> {
        val preferred = activeRadioHost
        val candidates = if (preferred != null) {
            listOf(preferred) + radioBrowserHosts.filterNot { it == preferred }
        } else {
            radioBrowserHosts
        }
        for (host in candidates) {
            val body = executeGet("$host$query")
            if (!body.isNullOrBlank()) {
                val parsed = parseRadioBrowserStations(body, label)
                if (parsed.isNotEmpty()) {
                    activeRadioHost = host
                    return parsed.take(limit)
                }
            }
        }
        return emptyList()
    }

    suspend fun fetchAudiusFreshDrops(
        baseNode: String = activeAudiusNode,
        window: TrendingFeedWindow = TrendingFeedWindow.FRESH_WEEK,
        offset: Int = 0
    ): List<Track> = coroutineScope {
        val safeOffset = offset.coerceAtLeast(0)
        val primaryDeferred = async {
            val path = when (window) {
                TrendingFeedWindow.UNDERGROUND ->
                    "/v1/tracks/trending/underground?limit=30&offset=$safeOffset&app_name=CadenceMusicPlayer"
                else ->
                    "/v1/tracks/trending?time=${window.audiusTime ?: "week"}&limit=32&offset=$safeOffset&app_name=CadenceMusicPlayer"
            }
            executeAudiusWithFailover(path, baseNode)?.let { (node, body) ->
                parseAudiusFreshTracks(body, node, window.badgeLabel)
            }.orEmpty()
        }

        val secondaryDeferred = async {
            val secondaryPath = when (window) {
                TrendingFeedWindow.FRESH_WEEK ->
                    "/v1/tracks/trending/underground?limit=20&offset=$safeOffset&app_name=CadenceMusicPlayer"
                TrendingFeedWindow.UNDERGROUND ->
                    "/v1/tracks/trending?time=week&limit=20&offset=$safeOffset&app_name=CadenceMusicPlayer"
                TrendingFeedWindow.HOT_MONTH ->
                    "/v1/tracks/trending?time=week&genre=Pop&limit=18&offset=$safeOffset&app_name=CadenceMusicPlayer"
                TrendingFeedWindow.ALL_TIME ->
                    "/v1/tracks/trending?time=month&genre=Electronic&limit=18&offset=$safeOffset&app_name=CadenceMusicPlayer"
            }
            val badge = when (window) {
                TrendingFeedWindow.FRESH_WEEK -> "Fresh Drop"
                TrendingFeedWindow.UNDERGROUND -> "Weekly Hot"
                TrendingFeedWindow.HOT_MONTH -> "Pop Hot"
                TrendingFeedWindow.ALL_TIME -> "Trending"
            }
            executeAudiusWithFailover(secondaryPath, baseNode)?.let { (node, body) ->
                parseAudiusFreshTracks(body, node, badge)
            }.orEmpty()
        }

        val primary = primaryDeferred.await()
        val secondary = secondaryDeferred.await()
        val combined = (primary + secondary).distinctBy { it.id }
        sortTrendingFreshFirst(combined).take(40)
    }

    private suspend fun executeAudiusWithFailover(
        pathAndQuery: String,
        preferredNode: String
    ): Pair<String, String>? = withContext(Dispatchers.IO) {
        val candidates = (listOf(preferredNode, activeAudiusNode) + fallbackAudiusNodes)
            .map { it.trimEnd('/') }
            .distinct()
            .take(3)
        for (node in candidates) {
            val body = executeGet("$node$pathAndQuery")
            if (!body.isNullOrBlank()) {
                activeAudiusNode = node
                return@withContext node to body
            }
        }
        null
    }

    private suspend fun discoverHealthyAudiusNode(): String? = withContext(Dispatchers.IO) {
        val body = executeGet("https://api.audius.co") ?: return@withContext null
        runCatching {
            val arr = JSONObject(body).optJSONArray("data") ?: return@runCatching null
            for (i in 0 until arr.length()) {
                val node = arr.optString(i).trimEnd('/')
                if (node.startsWith("https://")) return@runCatching node
            }
            null
        }.getOrNull()
    }

    private fun parseAppleRssV2(json: String, regionCode: String): List<LiveChartEntry> {
        val list = mutableListOf<LiveChartEntry>()
        runCatching {
            val results = JSONObject(json).optJSONObject("feed")?.optJSONArray("results") ?: return emptyList()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { "rss_${regionCode}_$i" }
                val title = obj.optString("name")
                val artist = obj.optString("artistName").ifBlank { "Artist" }
                if (title.isBlank()) continue
                val genres = obj.optJSONArray("genres")
                val genre = genres?.optJSONObject(0)?.optString("name").orEmpty().ifBlank { "Chart" }
                val art = obj.optString("artworkUrl100")
                    .takeIf { it.isNotBlank() }
                    ?.replace("100x100bb", "600x600bb")
                val releaseDate = obj.optString("releaseDate").takeIf { it.isNotBlank() }
                val url = obj.optString("url").takeIf { it.isNotBlank() }
                val entry = LiveChartEntry(
                    id = "chart_${regionCode}_$id",
                    title = title,
                    artist = artist,
                    album = obj.optString("collectionName").ifBlank { genre },
                    genre = genre,
                    artworkUri = art,
                    regionCode = regionCode.uppercase(),
                    rank = i + 1,
                    releaseDate = releaseDate,
                    externalUrl = url
                )
                if (ContentSafetyFilter.isChartEntrySafe(entry)) {
                    list.add(entry)
                }
            }
        }
        return list.distinctBy { it.id }
    }

    private fun parseLegacyItunesRss(json: String, regionCode: String): List<LiveChartEntry> {
        val list = mutableListOf<LiveChartEntry>()
        runCatching {
            val entries = JSONObject(json).optJSONObject("feed")?.optJSONArray("entry") ?: return emptyList()
            for (i in 0 until entries.length()) {
                val obj = entries.optJSONObject(i) ?: continue
                val title = obj.optJSONObject("im:name")?.optString("label").orEmpty()
                val artist = obj.optJSONObject("im:artist")?.optString("label").orEmpty().ifBlank { "Artist" }
                if (title.isBlank()) continue
                val id = obj.optJSONObject("id")?.optJSONObject("attributes")?.optString("im:id")
                    ?: "legacy_${regionCode}_$i"
                val genre = obj.optJSONObject("category")?.optJSONObject("attributes")?.optString("label")
                    .orEmpty().ifBlank { "Chart" }
                val images = obj.optJSONArray("im:image")
                val art = images?.optJSONObject((images.length() - 1).coerceAtLeast(0))?.optString("label")
                    ?.takeIf { it.isNotBlank() }
                val entry = LiveChartEntry(
                    id = "chart_${regionCode}_$id",
                    title = title,
                    artist = artist,
                    album = genre,
                    genre = genre,
                    artworkUri = art,
                    regionCode = regionCode.uppercase(),
                    rank = i + 1
                )
                if (ContentSafetyFilter.isChartEntrySafe(entry)) {
                    list.add(entry)
                }
            }
        }
        return list.distinctBy { it.id }
    }

    internal fun parseRadioBrowserStations(json: String, fallbackLabel: String): List<Track> {
        val directList = mutableListOf<Track>()
        val playlistList = mutableListOf<Track>()
        runCatching {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val uuid = obj.optString("stationuuid")
                val name = obj.optString("name").trim()
                val urlResolved = obj.optString("url_resolved").trim()
                val rawUrl = obj.optString("url").trim()
                val streamUrl = pickRadioStreamUrl(urlResolved, rawUrl) ?: continue
                val alternateUrl = when {
                    rawUrl != streamUrl && isSupportedRadioStreamUrl(rawUrl) -> rawUrl
                    urlResolved != streamUrl && isSupportedRadioStreamUrl(urlResolved) -> urlResolved
                    else -> null
                }
                val lastCheckOk = obj.optInt("lastcheckok", 1)
                if (uuid.isBlank() || name.isBlank() || lastCheckOk == 0) continue
                if (!ContentSafetyFilter.isTextSafe(name, fallbackLabel, obj.optString("tags"))) continue
                val codec = obj.optString("codec").uppercase().trim()
                if (codec.isNotBlank() && codec !in setOf("MP3", "AAC", "AAC+", "OGG", "OPUS", "FLAC", "M3U8", "HLS")) continue
                val bitrate = obj.optInt("bitrate", 0)
                val country = obj.optString("countrycode").ifBlank { "LIVE" }
                val favicon = obj.optString("favicon").trim().takeIf { it.startsWith("https://", ignoreCase = true) }
                val isFlac = codec == "FLAC" || fallbackLabel.contains("FLAC", true)
                val isHls = obj.optInt("hls", 0) == 1 ||
                    com.example.audio.RadioStreamResolver.isHlsUrl(streamUrl)
                val artistSubtitle = buildString {
                    append(if (isFlac) "Lossless FLAC" else fallbackLabel)
                    if (bitrate > 0) append(" • ${bitrate}kbps")
                    if (country.isNotBlank()) append(" • $country")
                }
                val mimeType = radioMimeTypeForCodec(codec, isFlac, isHls)
                val stationQuality = com.example.audio.AudioQualityDetector.fromMetadata(
                    mimeType = mimeType,
                    displayNameOrUri = codec.lowercase(),
                    bitrateKbps = bitrate
                )
                val accent = when {
                    isFlac -> 0xFF2EF29B
                    fallbackLabel.contains("Tamil", true) -> 0xFFFF6B9D
                    fallbackLabel.contains("Malayalam", true) -> 0xFF14B8A6
                    fallbackLabel.contains("Kannada", true) -> 0xFFF59E0B
                    fallbackLabel.contains("Telugu", true) -> 0xFFEC4899
                    fallbackLabel.contains("Hindi", true) -> 0xFFA855F7
                    fallbackLabel.contains("Lo-Fi", true) -> 0xFF6366F1
                    fallbackLabel.contains("Hip-Hop", true) -> 0xFFF97316
                    fallbackLabel.contains("Electronic", true) -> 0xFF2EE6D6
                    fallbackLabel.contains("Disco", true) -> 0xFFF59E0B
                    else -> 0xFF06B6D4
                }
                val track = Track(
                    id = "radio_$uuid",
                    title = name.take(42),
                    artist = artistSubtitle,
                    album = if (isFlac) "24/7 Lossless FLAC Radio" else "24/7 Live Radio",
                    genre = if (isFlac) "Lossless FLAC" else fallbackLabel,
                    durationMs = 0L,
                    uriString = streamUrl,
                    artworkUri = favicon,
                    source = TrackSource.LIVE_RADIO,
                    externalUrl = alternateUrl,
                    moodTag = if (isFlac) "FLAC" else if (isHls) "Live HLS" else "Live",
                    accentHex = accent,
                    audioQuality = stationQuality
                )
                if (com.example.audio.RadioStreamResolver.isPlaylistUrl(streamUrl)) {
                    playlistList.add(track)
                } else {
                    directList.add(track)
                }
            }
        }
        return directList + playlistList
    }

    internal fun isSupportedRadioStreamUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        val path = com.example.audio.RadioStreamResolver.urlPathLower(trimmed)
        val unsupported = listOf(".asx", ".wax", ".wma", ".wvx", ".ram", ".smil", ".ra")
        return unsupported.none { path.endsWith(it) }
    }

    internal fun pickRadioStreamUrl(urlResolved: String, rawUrl: String): String? {
        if (isSupportedRadioStreamUrl(urlResolved)) return urlResolved.trim()
        if (isSupportedRadioStreamUrl(rawUrl)) return rawUrl.trim()
        return null
    }

    internal fun radioMimeTypeForCodec(codec: String, isFlac: Boolean, isHls: Boolean): String {
        return when {
            isHls -> "application/vnd.apple.mpegurl"
            isFlac || codec == "FLAC" -> "audio/flac"
            codec == "OPUS" -> "audio/opus"
            codec == "OGG" -> "audio/ogg"
            codec == "AAC" || codec == "AAC+" -> "audio/aac"
            else -> "audio/mpeg"
        }
    }

    private fun parseAudiusFreshTracks(json: String, baseNode: String, moodFallback: String): List<Track> {
        val list = mutableListOf<Track>()
        runCatching {
            val data = JSONObject(json).optJSONArray("data") ?: return emptyList()
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val title = obj.optString("title")
                if (id.isBlank() || title.isBlank()) continue
                if (obj.optBoolean("is_stream_gated", false)) continue
                if (obj.optBoolean("is_delete", false)) continue
                if (obj.optBoolean("is_unlisted", false)) continue
                if (!ContentSafetyFilter.isAudiusJsonTrackSafe(obj)) continue

                val durationSec = obj.optLong("duration", 0L)
                if (durationSec in 1L..39L) continue
                val effectiveDurationSec = if (durationSec >= 40L) durationSec else 180L

                val user = obj.optJSONObject("user")
                val artist = user?.optString("name").orEmpty().ifBlank { "Artist" }
                val genre = obj.optString("genre").ifBlank { moodFallback }
                val playCount = obj.optInt("play_count", 0)
                val releaseDate = obj.optString("release_date").takeIf { it.isNotBlank() }
                val permalink = obj.optString("permalink").takeIf { it.isNotBlank() }
                val artworkObj = obj.optJSONObject("artwork")
                val artworkUrl = artworkObj?.optString("1000x1000")?.takeIf { it.isNotBlank() }
                    ?: artworkObj?.optString("480x480")?.takeIf { it.isNotBlank() }
                    ?: artworkObj?.optString("150x150")?.takeIf { it.isNotBlank() }
                    ?: user?.optJSONObject("profile_picture")?.optString("480x480")

                list.add(
                    Track(
                        id = "audius_$id",
                        title = title,
                        artist = artist,
                        album = moodFallback,
                        genre = genre,
                        durationMs = effectiveDurationSec * 1000L,
                        uriString = "$baseNode/v1/tracks/$id/stream?app_name=CadenceMusicPlayer",
                        artworkUri = artworkUrl,
                        source = TrackSource.AUDIUS_FULL,
                        externalUrl = permalink?.let { "https://audius.co$it" },
                        releaseDate = releaseDate,
                        playCountHint = playCount,
                        moodTag = moodFallback,
                        accentHex = if (moodFallback == "Fresh Drop") 0xFF2EF29B else 0xFF06B6D4
                    )
                )
            }
        }
        return list
    }

    private suspend fun executeGet(url: String): String? = semaphore.withPermit {
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "CadenceMusicPlayer/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        }.getOrNull()
    }
}

fun sortTrendingFreshFirst(tracks: List<Track>): List<Track> {
    return tracks
        .filter { ContentSafetyFilter.isTrackSafe(it) }
        .distinctBy { it.id }
        .sortedWith(
            compareByDescending<Track> { !it.artworkUri.isNullOrBlank() }
                .thenByDescending { it.releaseDate.orEmpty().take(10) }
                .thenByDescending { it.playCountHint }
        )
}
