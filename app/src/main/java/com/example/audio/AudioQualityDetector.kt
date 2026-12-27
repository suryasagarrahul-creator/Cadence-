package com.example.audio

import android.media.AudioFormat
import androidx.media3.common.C
import androidx.media3.common.Format
import com.example.model.AudioQualityInfo
import com.example.model.AudioQualityTier
import com.example.model.Track
import java.util.Locale

/**
 * Classifies live ExoPlayer [Format] streams, device audio files, and URIs into
 * accurate Lossless / Hi-Res Lossless / High Quality / Standard metadata badges.
 */
object AudioQualityDetector {

    val losslessExtensions: Set<String> = setOf(
        "flac", "alac", "wav", "wave", "aiff", "aif", "aifc", "wv", "ape", "dsf", "dff", "pcm"
    )

    private val losslessMimeKeywords = listOf(
        "audio/flac",
        "audio/x-flac",
        "audio/alac",
        "audio/x-alac",
        "audio/wav",
        "audio/x-wav",
        "audio/wave",
        "audio/aiff",
        "audio/x-aiff",
        "audio/raw",
        "audio/x-pcm",
        "audio/lpcm",
        "audio/x-wavpack",
        "audio/x-ape",
        "audio/dsd",
        "audio/x-dsf",
        "audio/x-dff"
    )

    fun fromExoFormat(format: Format): AudioQualityInfo {
        val mime = format.sampleMimeType.orEmpty().lowercase(Locale.US)
        val codecs = format.codecs.orEmpty().lowercase(Locale.US)
        val sampleRate = format.sampleRate.takeIf { it > 0 } ?: 0
        val channels = format.channelCount.takeIf { it > 0 } ?: 2
        val bitDepth = when (format.pcmEncoding) {
            C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 32
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_16BIT_BIG_ENDIAN -> 16
            C.ENCODING_PCM_8BIT -> 8
            else -> if (isLosslessMime(mime, codecs)) 16 else 0
        }
        val rawBitrateKbps = when {
            format.averageBitrate > 0 -> format.averageBitrate / 1000
            format.bitrate > 0 -> format.bitrate / 1000
            format.peakBitrate > 0 -> format.peakBitrate / 1000
            isLosslessMime(mime, codecs) && sampleRate > 0 && bitDepth > 0 ->
                ((sampleRate.toLong() * bitDepth.toLong() * channels.toLong()) / 1000L)
                    .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            else -> 0
        }
        val codecLabel = resolveCodecLabel(mime, codecs)
        val tier = classifyTier(
            isLossless = isLosslessMime(mime, codecs),
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            bitrateKbps = rawBitrateKbps
        )
        return AudioQualityInfo(
            tier = tier,
            codecLabel = codecLabel,
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            bitrateKbps = rawBitrateKbps,
            channelCount = channels,
            isLiveMeasured = true
        )
    }

    fun fromMetadata(
        mimeType: String?,
        displayNameOrUri: String?,
        sampleRateHz: Int = 0,
        bitDepth: Int = 0,
        bitrateKbps: Int = 0,
        channelCount: Int = 2
    ): AudioQualityInfo {
        val mime = mimeType.orEmpty().lowercase(Locale.US)
        val ext = displayNameOrUri.orEmpty()
            .substringBefore('?')
            .substringAfterLast('.', "")
            .lowercase(Locale.US)
        val isLossless = isLosslessMime(mime, ext) || ext in losslessExtensions
        val codecLabel = when {
            ext == "flac" || mime.contains("flac") -> "FLAC"
            ext == "alac" || mime.contains("alac") -> "ALAC"
            ext == "wav" || ext == "wave" || mime.contains("wav") || mime.contains("raw") -> "WAV"
            ext == "aiff" || ext == "aif" || mime.contains("aiff") -> "AIFF"
            ext == "wv" || mime.contains("wavpack") -> "WV"
            ext == "ape" || mime.contains("ape") -> "APE"
            ext == "dsf" || ext == "dff" || mime.contains("dsd") -> "DSD"
            ext == "opus" || mime.contains("opus") -> "OPUS"
            ext == "ogg" || mime.contains("vorbis") -> "OGG"
            ext == "m4a" || ext == "aac" || mime.contains("mp4a") || mime.contains("aac") -> "AAC"
            ext == "mp3" || mime.contains("mpeg") -> "MP3"
            else -> resolveCodecLabel(mime, ext)
        }
        val effectiveBitDepth = if (bitDepth > 0) bitDepth else if (isLossless) 16 else 0
        val effectiveSampleRate = if (sampleRateHz > 0) sampleRateHz else 0
        val effectiveBitrate = when {
            bitrateKbps > 0 -> bitrateKbps
            isLossless && effectiveSampleRate > 0 && effectiveBitDepth > 0 ->
                ((effectiveSampleRate.toLong() * effectiveBitDepth.toLong() * channelCount.toLong()) / 1000L)
                    .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            else -> 0
        }
        return AudioQualityInfo(
            tier = classifyTier(isLossless, effectiveSampleRate, effectiveBitDepth, effectiveBitrate),
            codecLabel = codecLabel,
            sampleRateHz = effectiveSampleRate,
            bitDepth = effectiveBitDepth,
            bitrateKbps = effectiveBitrate,
            channelCount = channelCount,
            isLiveMeasured = false
        )
    }

    fun inferFromTrack(track: Track): AudioQualityInfo {
        track.audioQuality?.let { return it }
        val ext = track.uriString.substringBefore('?').substringAfterLast('.', "").lowercase(Locale.US)
        val genreOrArtist = "${track.genre} ${track.artist} ${track.title}".lowercase(Locale.US)
        if (ext in losslessExtensions || genreOrArtist.contains("lossless") || genreOrArtist.contains("flac")) {
            return fromMetadata(
                mimeType = if (genreOrArtist.contains("flac")) "audio/flac" else null,
                displayNameOrUri = track.uriString.ifBlank { track.title }
            )
        }
        return AudioQualityInfo(
            tier = AudioQualityTier.UNKNOWN,
            codecLabel = if (track.source.name == "LIVE_RADIO") "LIVE" else "STREAM",
            isLiveMeasured = false
        )
    }

    fun isTrackLossless(track: Track): Boolean {
        val info = inferFromTrack(track)
        return info.tier == AudioQualityTier.LOSSLESS || info.tier == AudioQualityTier.HI_RES_LOSSLESS
    }

    fun isLosslessMime(mime: String, codecHint: String = ""): Boolean {
        val m = mime.lowercase(Locale.US)
        val c = codecHint.lowercase(Locale.US)
        return losslessMimeKeywords.any { m.startsWith(it) || m.contains(it) } ||
            c.contains("flac") || c.contains("alac") || c.contains("pcm") || c.contains("dsd")
    }

    fun classifyTier(
        isLossless: Boolean,
        sampleRateHz: Int,
        bitDepth: Int,
        bitrateKbps: Int
    ): AudioQualityTier {
        return when {
            isLossless && (sampleRateHz > 48_000 || bitDepth >= 24) -> AudioQualityTier.HI_RES_LOSSLESS
            isLossless -> AudioQualityTier.LOSSLESS
            bitrateKbps >= 256 -> AudioQualityTier.HIGH_QUALITY
            bitrateKbps > 0 -> AudioQualityTier.STANDARD
            else -> AudioQualityTier.UNKNOWN
        }
    }

    fun resolveCodecLabel(mime: String, codecs: String): String {
        val combined = "$mime $codecs".lowercase(Locale.US)
        return when {
            combined.contains("flac") -> "FLAC"
            combined.contains("alac") -> "ALAC"
            combined.contains("wavpack") || combined.contains("wv") -> "WV"
            combined.contains("ape") -> "APE"
            combined.contains("dsf") || combined.contains("dff") || combined.contains("dsd") -> "DSD"
            combined.contains("aiff") -> "AIFF"
            combined.contains("wav") -> "WAV"
            combined.contains("raw") || combined.contains("lpcm") || combined.contains("pcm") -> "PCM"
            combined.contains("opus") -> "OPUS"
            combined.contains("vorbis") -> "OGG"
            combined.contains("mp4a") || combined.contains("aac") -> "AAC"
            combined.contains("mpeg") || combined.contains("mp3") -> "MP3"
            else -> "AUDIO"
        }
    }

    fun supports24BitOrHigher(encodings: IntArray): Boolean {
        return encodings.any { enc ->
            enc == AudioFormat.ENCODING_PCM_24BIT_PACKED ||
                enc == AudioFormat.ENCODING_PCM_32BIT ||
                enc == AudioFormat.ENCODING_PCM_FLOAT
        }
    }
}
