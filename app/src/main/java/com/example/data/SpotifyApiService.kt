package com.example.data

import android.util.Base64
import com.example.BuildConfig
import com.example.model.SpotifyTrackMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Real Spotify Web API + zero-key Spotify oEmbed integration.
 *
 * - Reads credentials exclusively from [BuildConfig.SPOTIFY_CLIENT_ID] and
 *   [BuildConfig.SPOTIFY_CLIENT_SECRET] (injected via `.env` / AI Studio Secrets).
 * - Never opens the external Spotify app and never relies on deprecated `preview_url`.
 * - Enforces [ContentSafetyFilter] and skips tracks marked `explicit = true`.
 * - Supports resolving pasted `open.spotify.com/track/...` links and `spotify:track:...` URIs
 *   using Spotify's public oEmbed endpoint even when API credentials are not configured.
 */
class SpotifyApiService(
    private val clientIdProvider: () -> String = { BuildConfig.SPOTIFY_CLIENT_ID },
    private val clientSecretProvider: () -> String = { BuildConfig.SPOTIFY_CLIENT_SECRET },
    private val httpClient: OkHttpClient = defaultClient()
) {
    private val tokenMutex = Mutex()
    private var cachedToken: String? = null
    private var tokenExpiresAtMs: Long = 0L

    val isConfigured: Boolean
        get() {
            val id = clientIdProvider().trim()
            val secret = clientSecretProvider().trim()
            return id.isNotBlank() &&
                secret.isNotBlank() &&
                id != PLACEHOLDER_CLIENT_ID &&
                secret != PLACEHOLDER_CLIENT_SECRET
        }

    suspend fun searchTracks(
        query: String,
        limit: Int = 12,
        market: String = "IN"
    ): Result<List<SpotifyTrackMetadata>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) return@withContext Result.success(emptyList())
        if (!isConfigured) {
            return@withContext Result.failure(IllegalStateException(MISSING_KEYS_MESSAGE))
        }
        val token = getAccessToken(forceRefresh = false)
            ?: return@withContext Result.failure(IllegalStateException("Unable to authenticate with Spotify API"))

        val safeMarket = normalizeMarket(market)
        val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
        val url = "https://api.spotify.com/v1/search?q=$encoded&type=track&limit=${limit.coerceIn(1, 25)}&market=$safeMarket"

        val firstAttempt = executeGet(url, token)
        val responseBody = if (firstAttempt.code == 401) {
            val refreshed = getAccessToken(forceRefresh = true)
                ?: return@withContext Result.failure(IllegalStateException("Spotify token expired"))
            val retry = executeGet(url, refreshed)
            if (retry.code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Spotify search failed (HTTP ${retry.code})"))
            }
            retry.body
        } else if (firstAttempt.code in 200..299) {
            firstAttempt.body
        } else {
            return@withContext Result.failure(IllegalStateException("Spotify search failed (HTTP ${firstAttempt.code})"))
        }

        runCatching { parseSearchTracksJson(responseBody) }
    }

    suspend fun fetchNewReleases(
        country: String = "IN",
        limit: Int = 12
    ): Result<List<SpotifyTrackMetadata>> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext Result.failure(IllegalStateException(MISSING_KEYS_MESSAGE))
        }
        val token = getAccessToken(forceRefresh = false)
            ?: return@withContext Result.failure(IllegalStateException("Unable to authenticate with Spotify API"))

        val safeCountry = normalizeMarket(country)
        val url = "https://api.spotify.com/v1/browse/new-releases?country=$safeCountry&limit=${limit.coerceIn(1, 20)}"
        val firstAttempt = executeGet(url, token)
        val body = if (firstAttempt.code == 401) {
            val refreshed = getAccessToken(forceRefresh = true)
                ?: return@withContext Result.failure(IllegalStateException("Spotify token expired"))
            val retry = executeGet(url, refreshed)
            if (retry.code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Spotify new releases failed (HTTP ${retry.code})"))
            }
            retry.body
        } else if (firstAttempt.code in 200..299) {
            firstAttempt.body
        } else {
            return@withContext Result.failure(IllegalStateException("Spotify new releases failed (HTTP ${firstAttempt.code})"))
        }

        runCatching { parseNewReleasesJson(body) }
    }

    suspend fun resolveSpotifyLink(rawInput: String): Result<SpotifyTrackMetadata> = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeSpotifyUrl(rawInput)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Enter a valid open.spotify.com track/album link or spotify:track: URI")
            )

        // When Spotify Web API keys are configured and this is a track link, prefer rich Web API metadata.
        val trackId = extractSpotifyTrackId(normalizedUrl)
        if (isConfigured && trackId != null) {
            val apiResult = fetchTrackById(trackId)
            if (apiResult.isSuccess) return@withContext apiResult
        }

        // Public zero-key Spotify oEmbed fallback for resolving title and official cover art.
        val encoded = URLEncoder.encode(normalizedUrl, "UTF-8")
        val oEmbedUrl = "https://open.spotify.com/oembed?url=$encoded"
        val request = Request.Builder()
            .url(oEmbedUrl)
            .header("Accept", "application/json")
            .get()
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Spotify link lookup failed (HTTP ${response.code})")
                }
                val body = response.body?.string().orEmpty()
                parseOEmbedJson(body, normalizedUrl)
            }
        }
    }

    private suspend fun fetchTrackById(trackId: String): Result<SpotifyTrackMetadata> {
        val token = getAccessToken(forceRefresh = false)
            ?: return Result.failure(IllegalStateException("Unable to authenticate with Spotify API"))
        val url = "https://api.spotify.com/v1/tracks/$trackId"
        val resp = executeGet(url, token)
        if (resp.code !in 200..299) {
            return Result.failure(IllegalStateException("Spotify track lookup failed (HTTP ${resp.code})"))
        }
        return runCatching {
            val obj = JSONObject(resp.body)
            parseSingleTrackObject(obj)?.copy(isLinkResolved = true)
                ?: throw IllegalStateException("Track was filtered or unavailable")
        }
    }

    private suspend fun getAccessToken(forceRefresh: Boolean): String? = tokenMutex.withLock {
        val now = System.currentTimeMillis()
        if (!forceRefresh && !cachedToken.isNullOrBlank() && now < tokenExpiresAtMs - 60_000L) {
            return@withLock cachedToken
        }
        val credentials = "${clientIdProvider().trim()}:${clientSecretProvider().trim()}"
        val basicAuth = Base64.encodeToString(credentials.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val formBody = FormBody.Builder()
            .add("grant_type", "client_credentials")
            .build()
        val request = Request.Builder()
            .url("https://accounts.spotify.com/api/token")
            .header("Authorization", "Basic $basicAuth")
            .post(formBody)
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val json = JSONObject(response.body?.string().orEmpty())
                val token = json.optString("access_token").takeIf { it.isNotBlank() } ?: return@use null
                val expiresInSec = json.optLong("expires_in", 3600L).coerceAtLeast(120L)
                cachedToken = token
                tokenExpiresAtMs = now + expiresInSec * 1000L
                token
            }
        }.getOrNull()
    }

    private data class RawResponse(val code: Int, val body: String)

    private fun executeGet(url: String, token: String): RawResponse {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .get()
            .build()
        return runCatching {
            httpClient.newCall(request).execute().use { response ->
                RawResponse(response.code, response.body?.string().orEmpty())
            }
        }.getOrElse {
            RawResponse(0, "")
        }
    }

    companion object {
        const val PLACEHOLDER_CLIENT_ID = "MY_SPOTIFY_CLIENT_ID"
        const val PLACEHOLDER_CLIENT_SECRET = "MY_SPOTIFY_CLIENT_SECRET"
        const val MISSING_KEYS_MESSAGE =
            "Add SPOTIFY_CLIENT_ID and SPOTIFY_CLIENT_SECRET in AI Studio Secrets for live Spotify search."

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()

        fun isSpotifyLink(rawInput: String): Boolean = normalizeSpotifyUrl(rawInput) != null

        fun normalizeSpotifyUrl(rawInput: String): String? {
            val trimmed = rawInput.trim()
            if (trimmed.isBlank()) return null

            if (trimmed.startsWith("spotify:", ignoreCase = true)) {
                val parts = trimmed.split(":")
                if (parts.size >= 3) {
                    val kind = parts[1].lowercase()
                    val id = parts[2].substringBefore('?').trim()
                    if (kind in setOf("track", "album", "playlist") && id.matches(Regex("[A-Za-z0-9]{10,40}"))) {
                        return "https://open.spotify.com/$kind/$id"
                    }
                }
                return null
            }

            return runCatching {
                val candidate = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                    trimmed
                } else if (trimmed.startsWith("open.spotify.com/")) {
                    "https://$trimmed"
                } else {
                    return null
                }
                val uri = URI(candidate)
                val host = uri.host?.lowercase() ?: return null
                if (host != "open.spotify.com" && host != "play.spotify.com") return null
                val path = uri.rawPath.orEmpty().trimEnd('/')
                if (!path.matches(Regex("(/intl-[a-z]{2})?/(track|album|playlist)/[A-Za-z0-9]{10,40}"))) {
                    return null
                }
                "https://open.spotify.com$path"
            }.getOrNull()
        }

        fun extractSpotifyTrackId(normalizedUrl: String): String? {
            val match = Regex("/track/([A-Za-z0-9]{10,40})").find(normalizedUrl)
            return match?.groupValues?.getOrNull(1)
        }

        fun parseSearchTracksJson(rawJson: String): List<SpotifyTrackMetadata> {
            if (rawJson.isBlank()) return emptyList()
            val root = JSONObject(rawJson)
            val items = root.optJSONObject("tracks")?.optJSONArray("items") ?: return emptyList()
            return buildList {
                for (i in 0 until items.length()) {
                    val obj = items.optJSONObject(i) ?: continue
                    val parsed = parseSingleTrackObject(obj) ?: continue
                    add(parsed)
                }
            }.distinctBy { it.id }
        }

        private fun parseSingleTrackObject(obj: JSONObject): SpotifyTrackMetadata? {
            if (obj.optBoolean("explicit", false)) return null
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val title = obj.optString("name").trim().takeIf { it.isNotBlank() } ?: return null
            val artistsArr = obj.optJSONArray("artists")
            val artist = buildList {
                if (artistsArr != null) {
                    for (j in 0 until artistsArr.length()) {
                        artistsArr.optJSONObject(j)?.optString("name")?.trim()
                            ?.takeIf { it.isNotBlank() }
                            ?.let(::add)
                    }
                }
            }.joinToString(", ").ifBlank { "Unknown Artist" }

            if (!ContentSafetyFilter.isTextSafe(title, artist)) return null

            val albumObj = obj.optJSONObject("album")
            val album = albumObj?.optString("name").orEmpty().ifBlank { "Single" }
            val releaseDate = albumObj?.optString("release_date")?.takeIf { it.isNotBlank() }
            val images = albumObj?.optJSONArray("images")
            val artworkUri = if (images != null && images.length() > 0) {
                images.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("https://") }
            } else {
                null
            }
            val spotifyUrl = obj.optJSONObject("external_urls")
                ?.optString("spotify")
                ?.takeIf { it.startsWith("https://open.spotify.com/") }

            return SpotifyTrackMetadata(
                id = "sp_trk_$id",
                title = title,
                artist = artist,
                album = album,
                durationMs = obj.optLong("duration_ms", 0L).coerceAtLeast(0L),
                artworkUri = artworkUri,
                releaseDate = releaseDate,
                popularity = obj.optInt("popularity", 0),
                spotifyUrl = spotifyUrl
            )
        }

        fun parseNewReleasesJson(rawJson: String): List<SpotifyTrackMetadata> {
            if (rawJson.isBlank()) return emptyList()
            val root = JSONObject(rawJson)
            val items = root.optJSONObject("albums")?.optJSONArray("items") ?: return emptyList()
            return buildList {
                for (i in 0 until items.length()) {
                    val obj = items.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val title = obj.optString("name").trim().takeIf { it.isNotBlank() } ?: continue
                    val artistsArr = obj.optJSONArray("artists")
                    val artist = buildList {
                        if (artistsArr != null) {
                            for (j in 0 until artistsArr.length()) {
                                artistsArr.optJSONObject(j)?.optString("name")?.trim()
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let(::add)
                            }
                        }
                    }.joinToString(", ").ifBlank { "Various Artists" }
                    if (!ContentSafetyFilter.isTextSafe(title, artist)) continue

                    val images = obj.optJSONArray("images")
                    val artworkUri = if (images != null && images.length() > 0) {
                        images.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("https://") }
                    } else {
                        null
                    }
                    val spotifyUrl = obj.optJSONObject("external_urls")
                        ?.optString("spotify")
                        ?.takeIf { it.startsWith("https://open.spotify.com/") }

                    add(
                        SpotifyTrackMetadata(
                            id = "sp_alb_$id",
                            title = title,
                            artist = artist,
                            album = obj.optString("album_type").replaceFirstChar { it.uppercase() }.ifBlank { "Release" },
                            artworkUri = artworkUri,
                            releaseDate = obj.optString("release_date").takeIf { it.isNotBlank() },
                            spotifyUrl = spotifyUrl,
                            isAlbumRelease = true
                        )
                    )
                }
            }.distinctBy { it.id }
        }

        fun parseOEmbedJson(rawJson: String, normalizedUrl: String): SpotifyTrackMetadata {
            val obj = JSONObject(rawJson)
            val rawTitle = obj.optString("title").trim().ifBlank { "Spotify Song" }
            val thumbnail = obj.optString("thumbnail_url").takeIf { it.startsWith("https://") }
            val author = obj.optString("author_name").trim().ifBlank { "Spotify" }
            if (!ContentSafetyFilter.isTextSafe(rawTitle, author)) {
                throw IllegalStateException("This track was blocked by Cadence family-safe filter")
            }
            val cleanId = normalizedUrl.substringAfterLast('/').ifBlank { rawTitle.hashCode().toString() }
            return SpotifyTrackMetadata(
                id = "sp_link_$cleanId",
                title = rawTitle,
                artist = author,
                album = if (normalizedUrl.contains("/album/")) "Spotify Album" else "Spotify Link",
                artworkUri = thumbnail,
                spotifyUrl = normalizedUrl,
                isAlbumRelease = normalizedUrl.contains("/album/"),
                isLinkResolved = true
            )
        }

        private fun normalizeMarket(code: String): String {
            val upper = code.trim().uppercase()
            return if (upper.matches(Regex("[A-Z]{2}"))) upper else "IN"
        }
    }
}
