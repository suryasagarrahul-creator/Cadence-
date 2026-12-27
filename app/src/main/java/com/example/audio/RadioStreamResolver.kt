package com.example.audio

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.net.URL

data class ResolvedRadioStream(
    val streamUrl: String,
    val isHls: Boolean = false,
    val blockedCleartextRedirect: Boolean = false
)

/**
 * Resolves live radio URLs before handing them to ExoPlayer:
 * - Follows HTTPS redirect chains (Icecast/SHOUTcast/Triton/StreamTheWorld).
 * - Unwraps non-HLS playlist files (.pls, .m3u, .xspf) to their direct HTTPS audio URL.
 * - Keeps HLS playlists (.m3u8 / #EXT-X- / application/vnd.apple.mpegurl) intact and flags them
 *   so ExoPlayer selects HlsMediaSource immediately.
 * - Never hangs on infinite audio streams by only reading body bytes for playlist content types.
 */
object RadioStreamResolver {

    private const val MAX_PLAYLIST_BYTES = 16 * 1024
    private const val USER_AGENT = "CadenceMusicPlayer/1.0 (Linux; Android)"

    fun urlPathLower(url: String): String {
        val beforeHash = url.substringBefore('#')
        return beforeHash.substringBefore('?').lowercase()
    }

    fun isHlsUrl(url: String): Boolean {
        val path = urlPathLower(url)
        return path.endsWith(".m3u8")
    }

    fun isPlaylistUrl(url: String): Boolean {
        val path = urlPathLower(url)
        return path.endsWith(".pls") || path.endsWith(".m3u") || path.endsWith(".xspf")
    }

    fun isPlaylistContentType(contentType: String?): Boolean {
        val ct = contentType?.lowercase()?.substringBefore(';')?.trim().orEmpty()
        return ct in setOf(
            "audio/x-scpls",
            "audio/scpls",
            "application/pls+xml",
            "audio/x-mpegurl",
            "audio/mpegurl",
            "application/xspf+xml"
        )
    }

    fun isHlsContentType(contentType: String?): Boolean {
        val ct = contentType?.lowercase()?.substringBefore(';')?.trim().orEmpty()
        return ct == "application/vnd.apple.mpegurl" || ct == "application/x-mpegurl"
    }

    fun parsePlsStreamUrl(body: String): String? {
        val matches = mutableListOf<String>()
        body.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("file", ignoreCase = true)) {
                val eq = line.indexOf('=')
                if (eq > 4) {
                    val key = line.substring(0, eq).trim()
                    if (key.drop(4).all { it.isDigit() }) {
                        val value = line.substring(eq + 1).trim()
                        if (value.startsWith("https://", ignoreCase = true)) {
                            matches.add(value)
                        }
                    }
                }
            }
        }
        return matches.firstOrNull()
    }

    fun parseM3uStreamUrl(body: String): String? {
        if (body.contains("#EXT-X-", ignoreCase = true)) return null
        return body.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && !it.startsWith("#") && it.startsWith("https://", ignoreCase = true) }
    }

    fun parseXspfStreamUrl(body: String): String? {
        val regex = Regex("<location>\\s*(https://[^<\\s]+)\\s*</location>", RegexOption.IGNORE_CASE)
        return regex.find(body)?.groupValues?.getOrNull(1)?.trim()
            ?.replace("&amp;", "&")
    }

    fun unwrapPlaylistBody(body: String, url: String, contentType: String?): String? {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return null
        val path = urlPathLower(url)
        val ct = contentType?.lowercase().orEmpty()
        return when {
            trimmed.startsWith("[playlist]", ignoreCase = true) ||
                path.endsWith(".pls") ||
                ct.contains("scpls") ||
                ct.contains("pls+xml") -> parsePlsStreamUrl(trimmed)
            trimmed.contains("<location>", ignoreCase = true) ||
                path.endsWith(".xspf") ||
                ct.contains("xspf") -> parseXspfStreamUrl(trimmed)
            else -> parseM3uStreamUrl(trimmed)
        }
    }

    fun containsOnlyCleartextStream(body: String): Boolean {
        return Regex("http://[^\\s<]+", RegexOption.IGNORE_CASE).containsMatchIn(body)
    }

    fun resolveRedirectUrl(baseUrl: String, location: String): String? {
        val trimmed = location.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            URL(URL(baseUrl), trimmed).toString()
        }.getOrNull()
    }

    fun resolveRadioStream(
        initialUrl: String,
        client: OkHttpClient,
        maxHops: Int = 4
    ): ResolvedRadioStream {
        var current = initialUrl.trim()
        if (!current.startsWith("https://", ignoreCase = true)) {
            return ResolvedRadioStream(
                streamUrl = current,
                isHls = isHlsUrl(current),
                blockedCleartextRedirect = current.startsWith("http://", ignoreCase = true)
            )
        }

        val visited = mutableSetOf<String>()
        repeat(maxHops.coerceAtLeast(1) + 1) {
            if (!visited.add(current)) {
                return ResolvedRadioStream(streamUrl = current, isHls = isHlsUrl(current))
            }
            if (isHlsUrl(current)) {
                return ResolvedRadioStream(streamUrl = current, isHls = true)
            }

            val request = Request.Builder()
                .url(current)
                .get()
                .header("User-Agent", USER_AGENT)
                .header("Accept", "*/*")
                .build()

            val nextStep = runCatching {
                client.newCall(request).execute().use { response ->
                    val location = response.header("Location")
                    if (response.code in 300..399 && !location.isNullOrBlank()) {
                        val target = resolveRedirectUrl(current, location)
                        if (target.isNullOrBlank()) return@use null
                        if (target.startsWith("http://", ignoreCase = true)) {
                            return ResolvedRadioStream(
                                streamUrl = current,
                                isHls = false,
                                blockedCleartextRedirect = true
                            )
                        }
                        if (target.startsWith("https://", ignoreCase = true)) {
                            return@use target to false
                        }
                        return@use null
                    }

                    val contentType = response.header("Content-Type")
                    val ctLower = contentType?.lowercase()?.substringBefore(';')?.trim().orEmpty()
                    if (isHlsContentType(contentType)) {
                        return ResolvedRadioStream(streamUrl = current, isHls = true)
                    }

                    val shouldInspectBody = response.isSuccessful && (
                        isPlaylistUrl(current) ||
                            isPlaylistContentType(contentType) ||
                            ctLower.startsWith("text/")
                        )
                    if (!shouldInspectBody) {
                        return ResolvedRadioStream(
                            streamUrl = current,
                            isHls = isHlsUrl(current)
                        )
                    }

                    val bodySnippet = readBoundedUtf8(response)
                    if (bodySnippet.contains("#EXT-X-", ignoreCase = true)) {
                        return ResolvedRadioStream(streamUrl = current, isHls = true)
                    }
                    val unwrapped = unwrapPlaylistBody(bodySnippet, current, contentType)
                    if (!unwrapped.isNullOrBlank()) {
                        if (unwrapped.startsWith("http://", ignoreCase = true)) {
                            return ResolvedRadioStream(
                                streamUrl = current,
                                isHls = false,
                                blockedCleartextRedirect = true
                            )
                        }
                        return@use unwrapped to isHlsUrl(unwrapped)
                    }
                    if (containsOnlyCleartextStream(bodySnippet)) {
                        return ResolvedRadioStream(
                            streamUrl = current,
                            isHls = false,
                            blockedCleartextRedirect = true
                        )
                    }
                    null
                }
            }.getOrNull() ?: return ResolvedRadioStream(
                streamUrl = current,
                isHls = isHlsUrl(current)
            )

            val (targetUrl, knownHls) = nextStep
            if (knownHls) {
                return ResolvedRadioStream(streamUrl = targetUrl, isHls = true)
            }
            current = targetUrl
        }
        return ResolvedRadioStream(streamUrl = current, isHls = isHlsUrl(current))
    }

    private fun readBoundedUtf8(response: okhttp3.Response): String {
        val body = response.body ?: return ""
        val input = body.byteStream()
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(2048)
        var total = 0
        while (total < MAX_PLAYLIST_BYTES) {
            val read = input.read(buffer, 0, minOf(buffer.size, MAX_PLAYLIST_BYTES - total))
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toString(Charsets.UTF_8.name())
    }
}
