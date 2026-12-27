package com.example.model

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable

enum class TrackSource(val label: String) {
    AUDIUS_FULL("Full Song"),
    LIVE_RADIO("Live FM"),
    ITUNES_PREVIEW("30s Preview"),
    DEVICE_LOCAL("On Phone")
}

enum class AudioQualityTier(val badgeLabel: String) {
    HI_RES_LOSSLESS("Hi-Res Lossless"),
    LOSSLESS("Lossless"),
    HIGH_QUALITY("HD Audio"),
    STANDARD("Standard"),
    UNKNOWN("Auto")
}

@Immutable
data class AudioQualityInfo(
    val tier: AudioQualityTier = AudioQualityTier.UNKNOWN,
    val codecLabel: String = "",
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val bitrateKbps: Int = 0,
    val channelCount: Int = 2,
    val isLiveMeasured: Boolean = false
) {
    val isLossless: Boolean
        get() = tier == AudioQualityTier.LOSSLESS || tier == AudioQualityTier.HI_RES_LOSSLESS

    val formattedSpec: String
        get() = buildList {
            if (bitDepth > 0 && isLossless) add("${bitDepth}-bit")
            if (sampleRateHz > 0) {
                val khz = sampleRateHz / 1000f
                val label = if (khz % 1f == 0f) "${khz.toInt()} kHz" else String.format("%.1f kHz", khz)
                add(label)
            }
            if (codecLabel.isNotBlank() && codecLabel != "STREAM" && codecLabel != "LIVE") add(codecLabel)
            if (!isLossless && bitrateKbps > 0) add("$bitrateKbps kbps")
        }.joinToString(" / ")

    val compactBadgeText: String
        get() = when {
            tier == AudioQualityTier.HI_RES_LOSSLESS -> "HI-RES • ${codecLabel.ifBlank { "LOSSLESS" }}"
            tier == AudioQualityTier.LOSSLESS -> "LOSSLESS • ${codecLabel.ifBlank { "FLAC" }}"
            tier == AudioQualityTier.HIGH_QUALITY -> "HD • ${codecLabel.ifBlank { "AUDIO" }}"
            tier == AudioQualityTier.STANDARD && bitrateKbps > 0 -> "${codecLabel.ifBlank { "AUDIO" }} ${bitrateKbps}k"
            codecLabel.isNotBlank() && codecLabel != "STREAM" && codecLabel != "LIVE" -> codecLabel
            else -> "AUTO"
        }
}

@Immutable
data class LiveChartEntry(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val artworkUri: String?,
    val regionCode: String,
    val rank: Int,
    val releaseDate: String? = null,
    val externalUrl: String? = null
)

enum class LiveRegionOption(val code: String, val shortLabel: String, val fullLabel: String) {
    INDIA("in", "IN", "India"),
    US("us", "US", "United States"),
    UK("gb", "UK", "United Kingdom")
}

@Immutable
data class LiveSyncStatus(
    val isSyncing: Boolean = false,
    val autoSyncEnabled: Boolean = true,
    val regionCode: String = "in",
    val lastSyncedEpochMs: Long = 0L,
    val newTracksAddedCount: Int = 0,
    val lastError: String? = null
)

@Immutable
data class SpotifyTrackMetadata(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long = 0L,
    val artworkUri: String? = null,
    val releaseDate: String? = null,
    val popularity: Int = 0,
    val spotifyUrl: String? = null,
    val isAlbumRelease: Boolean = false,
    val isLinkResolved: Boolean = false
)

@Immutable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val uriString: String,
    @DrawableRes val artworkResId: Int? = null,
    val artworkUri: String? = null,
    val source: TrackSource = TrackSource.DEVICE_LOCAL,
    val externalUrl: String? = null,
    val releaseDate: String? = null,
    val playCountHint: Int = 0,
    val moodTag: String = "Music",
    val accentHex: Long = 0xFF2EE6D6,
    val audioQuality: AudioQualityInfo? = null
) {
    val isBuiltIn: Boolean get() = source != TrackSource.DEVICE_LOCAL
    val isPreviewOnly: Boolean get() = source == TrackSource.ITUNES_PREVIEW
    val isLossless: Boolean get() = audioQuality?.isLossless == true
}

@Immutable
data class OnlinePlaylist(
    val id: String,
    val title: String,
    val curator: String,
    val description: String,
    val genre: String,
    val artworkUri: String?,
    val trackCount: Int,
    val tracks: List<Track> = emptyList(),
    val isAudiusPlaylist: Boolean = true,
    val accentHex: Long = 0xFF2EE6D6
)

enum class AudioRouteType(val shortLabel: String, val fullLabel: String) {
    BLUETOOTH_EARBUDS("Bluetooth", "Bluetooth Earbuds"),
    WIRED_EARPHONES("Wired", "Wired Earphones"),
    USB_AUDIO("USB-C DAC", "USB-C Wired Audio"),
    PHONE_SPEAKER("Speaker", "Phone Speaker")
}

enum class EarphoneType(
    val label: String,
    val subtitle: String,
    val routeCategory: AudioRouteType,
    val defaultBandsMb: List<Int>,
    val defaultBassBoost: Int,
    val defaultVirtualizer: Int
) {
    BT_TWS_EARBUDS(
        label = "Bluetooth TWS Earbuds",
        subtitle = "AirPods, Galaxy Buds, true wireless",
        routeCategory = AudioRouteType.BLUETOOTH_EARBUDS,
        defaultBandsMb = listOf(300, 150, -100, 250, 400),
        defaultBassBoost = 350,
        defaultVirtualizer = 300
    ),
    BT_ANC_HEADPHONES(
        label = "Bluetooth Over-Ear ANC",
        subtitle = "Wireless noise-canceling cans",
        routeCategory = AudioRouteType.BLUETOOTH_EARBUDS,
        defaultBandsMb = listOf(200, -150, 100, 350, 450),
        defaultBassBoost = 200,
        defaultVirtualizer = 450
    ),
    BT_NECKBAND_SPORT(
        label = "Bluetooth Sport / Neckband",
        subtitle = "Punchy commute & workout tuning",
        routeCategory = AudioRouteType.BLUETOOTH_EARBUDS,
        defaultBandsMb = listOf(450, 250, -150, 200, 350),
        defaultBassBoost = 500,
        defaultVirtualizer = 250
    ),
    WIRED_IEM(
        label = "Wired In-Ear Monitor (IEM)",
        subtitle = "Sealed silicone/foam canal fit",
        routeCategory = AudioRouteType.WIRED_EARPHONES,
        defaultBandsMb = listOf(150, 50, 0, 200, 250),
        defaultBassBoost = 180,
        defaultVirtualizer = 350
    ),
    WIRED_OPEN_EARBUDS(
        label = "Wired Open Earbuds",
        subtitle = "3.5mm open-fit buds (+sub-bass)",
        routeCategory = AudioRouteType.WIRED_EARPHONES,
        defaultBandsMb = listOf(550, 300, 50, 150, 200),
        defaultBassBoost = 550,
        defaultVirtualizer = 250
    ),
    WIRED_STUDIO_HEADPHONES(
        label = "Wired Over-Ear Studio",
        subtitle = "Neutral reference & wide stage",
        routeCategory = AudioRouteType.WIRED_EARPHONES,
        defaultBandsMb = listOf(100, 0, 0, 100, 150),
        defaultBassBoost = 100,
        defaultVirtualizer = 500
    ),
    USB_C_DAC(
        label = "USB-C Hi-Res DAC",
        subtitle = "Lossless wired dongle / IEM",
        routeCategory = AudioRouteType.USB_AUDIO,
        defaultBandsMb = listOf(100, 50, 50, 150, 200),
        defaultBassBoost = 120,
        defaultVirtualizer = 400
    ),
    PHONE_SPEAKER(
        label = "Phone Speaker",
        subtitle = "Clarity boost & distortion guard",
        routeCategory = AudioRouteType.PHONE_SPEAKER,
        defaultBandsMb = listOf(-250, 150, 350, 400, 250),
        defaultBassBoost = 0,
        defaultVirtualizer = 150
    )
}

@Immutable
data class AudioOutputState(
    val routeType: AudioRouteType = AudioRouteType.PHONE_SPEAKER,
    val deviceName: String = "Built-in Speaker",
    val deviceKey: String = "speaker_default",
    val isExternalConnected: Boolean = false,
    val availableRoutes: List<String> = emptyList(),
    val suggestedEarphoneType: EarphoneType = EarphoneType.PHONE_SPEAKER,
    val maxSampleRateHz: Int = 48_000,
    val supports24BitOrHigher: Boolean = false,
    val supportsLosslessOutput: Boolean = true,
    val losslessOutputSummary: String = "48 kHz internal DAC"
)

@Immutable
data class EqBandState(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int,
    val minMb: Int = -1500,
    val maxMb: Int = 1500
) {
    val labelHz: String
        get() = if (centerFreqHz >= 1000) {
            val khz = centerFreqHz / 1000f
            if (khz % 1f == 0f) "${khz.toInt()}kHz" else String.format("%.1fkHz", khz)
        } else {
            "${centerFreqHz}Hz"
        }

    val gainDbText: String
        get() {
            val db = levelMb / 100f
            return if (db >= 0f) String.format("+%.1fdB", db) else String.format("%.1fdB", db)
        }
}

@Immutable
data class EqPreset(
    val id: String,
    val name: String,
    val description: String,
    val bandOffsetsMb: List<Int>,
    val bassBoost: Int,
    val virtualizer: Int
)

@Immutable
data class EqualizerState(
    val isEnabled: Boolean = true,
    val bands: List<EqBandState> = defaultBands(),
    val bassBoostStrength: Int = 250,
    val virtualizerStrength: Int = 300,
    val activePresetId: String = "earphone_auto",
    val activeEarphoneType: EarphoneType = EarphoneType.PHONE_SPEAKER,
    val autoSwitchByOutput: Boolean = true,
    val hardwareAttached: Boolean = false,
    val losslessBypassEq: Boolean = false
) {
    companion object {
        fun defaultBands(): List<EqBandState> = listOf(
            EqBandState(0, 60, 0),
            EqBandState(1, 230, 0),
            EqBandState(2, 910, 0),
            EqBandState(3, 3600, 0),
            EqBandState(4, 14000, 0)
        )
    }
}

@Immutable
data class SpeedDialSlot(
    val slotIndex: Int,
    val track: Track
)

@Immutable
data class RecommendedTrack(
    val track: Track,
    val reason: String,
    val badge: String,
    val score: Int
)

@Immutable
data class SmartMix(
    val id: String,
    val title: String,
    val subtitle: String,
    val reason: String,
    val tracks: List<Track>,
    val accentHex: Long
)

enum class RepeatModeState {
    OFF, ALL, ONE
}

@Immutable
data class PlaybackProgressState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val sleepTimerRemainingMs: Long? = null
)

@Immutable
data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val sleepTimerRemainingMs: Long? = null,
    val mediaVolume: Float = 0.75f,
    val playbackError: String? = null,
    val activeAudioQuality: AudioQualityInfo = AudioQualityInfo(),
    val preferLosslessFloatOutput: Boolean = true,
    val losslessBypassEq: Boolean = false
)
