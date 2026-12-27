package com.example.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.data.CadenceRepository
import com.example.model.AudioRouteType
import com.example.model.PlaybackProgressState
import com.example.model.PlaybackUiState
import com.example.model.RepeatModeState
import com.example.model.Track
import com.example.perf.DevicePerformanceProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.CookieHandler
import java.net.CookieManager
import java.net.CookiePolicy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class MusicPlaybackController(
    private val context: Context,
    private val repository: CadenceRepository,
    private val audioRouteMonitor: AudioRouteMonitor,
    private val equalizerEngine: EqualizerEngine,
    private val performanceProfile: DevicePerformanceProfile = DevicePerformanceProfile.Default
) {
    private val coroutineErrorHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) return@CoroutineExceptionHandler
        android.util.Log.e("MusicPlaybackCtrl", "Playback coroutine error", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + coroutineErrorHandler)
    private val audioManager = context.getSystemService(AudioManager::class.java)

    private var exoPlayer: ExoPlayer? = null
    private var onPlayerRecreatedListener: ((ExoPlayer) -> Unit)? = null
    private var serviceStarted = false
    private var volumeReceiverRegistered = false
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var resolveJob: Job? = null

    private var activeQueue: List<Track> = emptyList()
    private var lastTrackStartTimestampMs: Long = 0L
    private var lastRecordedTrack: Track? = null
    private var pendingRestoreTrackId: String? = null
    private var pendingRestorePositionMs: Long = 0L
    private val retriedHostAttempt = ConcurrentHashMap<String, Int>()

    private val audiusHosts = listOf(
        "https://api.audius.co",
        "https://discoveryprovider.audius.co",
        "https://discoveryprovider2.audius.co",
        "https://discoveryprovider3.audius.co"
    )

    private val resolvedStreamCache = ConcurrentHashMap<String, String>()
    private val resolvedHlsUrls = ConcurrentHashMap<String, Boolean>()
    private val redirectClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val _playbackState = MutableStateFlow(PlaybackUiState(mediaVolume = readMediaVolumeFraction()))
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private val _progressState = MutableStateFlow(PlaybackProgressState())
    val progressState: StateFlow<PlaybackProgressState> = _progressState.asStateFlow()

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == "android.media.VOLUME_CHANGED_ACTION") {
                refreshMediaVolume()
            }
        }
    }

    fun setOnPlayerRecreatedListener(listener: ((ExoPlayer) -> Unit)?) {
        onPlayerRecreatedListener = listener
    }

    fun connect() {
        registerVolumeReceiver()
        refreshMediaVolume()
    }

    private fun registerVolumeReceiver() {
        if (volumeReceiverRegistered) return
        runCatching {
            val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
            ContextCompat.registerReceiver(
                context,
                volumeReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            volumeReceiverRegistered = true
        }
    }

    private fun readMediaVolumeFraction(): Float {
        val manager = audioManager ?: return 0.75f
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (max <= 0) return 0.75f
        val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun refreshMediaVolume() {
        _playbackState.update { it.copy(mediaVolume = readMediaVolumeFraction()) }
    }

    fun setMediaVolume(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val manager = audioManager
        if (manager != null) {
            val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (max > 0) {
                val targetIndex = (clamped * max).roundToInt().coerceIn(0, max)
                runCatching {
                    manager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, 0)
                }
            }
        }
        exoPlayer?.volume = 1.0f
        _playbackState.update { it.copy(mediaVolume = clamped) }
    }

    @OptIn(UnstableApi::class)
    fun getOrCreatePlayer(): ExoPlayer {
        exoPlayer?.let { return it }

        runCatching {
            if (CookieHandler.getDefault() == null) {
                CookieHandler.setDefault(CookieManager(null, CookiePolicy.ACCEPT_ALL))
            }
        }

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
            .setDefaultRequestProperties(mapOf("Accept" to "*/*"))
            .setUserAgent("CadenceMusicPlayer/1.0 (Linux; Android)")

        val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                performanceProfile.exoMinBufferMs.coerceAtLeast(15_000),
                performanceProfile.exoMaxBufferMs.coerceAtLeast(45_000),
                performanceProfile.exoBufferForPlaybackMs,
                performanceProfile.exoBufferForRebufferMs
            )
            .build()

        val useFloatOutput = _playbackState.value.preferLosslessFloatOutput
        val preferredRenderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                ctx: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(ctx)
                    .setEnableFloatOutput(useFloatOutput || enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val player = runCatching {
            ExoPlayer.Builder(context, preferredRenderersFactory)
                .setLooper(Looper.getMainLooper())
                .setLoadControl(loadControl)
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .build()
        }.getOrElse {
            ExoPlayer.Builder(context, DefaultRenderersFactory(context))
                .setLooper(Looper.getMainLooper())
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                .setAudioAttributes(audioAttributes, true)
                .setHandleAudioBecomingNoisy(true)
                .build()
        }

        // Always keep internal player gain at full 100% so real hardware volume controls loudness.
        player.volume = 1.0f
        player.addListener(playerListener)
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(
                eventTime: AnalyticsListener.EventTime,
                audioSessionId: Int
            ) {
                runCatching { equalizerEngine.attachAudioSession(audioSessionId) }
            }

            override fun onAudioInputFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                format: Format,
                decoderReuseEvaluation: DecoderReuseEvaluation?
            ) {
                runCatching {
                    val measured = AudioQualityDetector.fromExoFormat(format)
                    _playbackState.update { it.copy(activeAudioQuality = measured) }
                }
            }
        })

        if (player.audioSessionId > 0) {
            runCatching { equalizerEngine.attachAudioSession(player.audioSessionId) }
        }

        exoPlayer = player
        onPlayerRecreatedListener?.invoke(player)
        startProgressLoop()
        return player
    }

    fun setLosslessPreferences(preferFloatOutput: Boolean, bypassEq: Boolean) {
        val prevFloat = _playbackState.value.preferLosslessFloatOutput
        _playbackState.update {
            it.copy(
                preferLosslessFloatOutput = preferFloatOutput,
                losslessBypassEq = bypassEq
            )
        }
        equalizerEngine.setLosslessBypassEq(bypassEq)
        // Rebuild ExoPlayer safely when float output mode changes while an instance is active,
        // and immediately rebind MediaSession to the replacement player so MediaSession never touches a released player.
        val existingPlayer = exoPlayer
        if (prevFloat != preferFloatOutput && existingPlayer != null) {
            val wasPlaying = runCatching { existingPlayer.isPlaying }.getOrDefault(false)
            val currentPos = runCatching { existingPlayer.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
            val currentIdx = _playbackState.value.currentIndex.coerceAtLeast(0)
            val snapshot = activeQueue
            runCatching { existingPlayer.release() }
            exoPlayer = null
            if (wasPlaying && snapshot.isNotEmpty()) {
                playQueueInternal(snapshot, currentIdx, currentPos)
            } else {
                val replacement = runCatching { getOrCreatePlayer() }.getOrNull()
                if (replacement != null && snapshot.isNotEmpty()) {
                    prepareQueuePaused(replacement, snapshot, currentIdx, currentPos)
                }
            }
        }
    }

    private fun prepareQueuePaused(
        player: ExoPlayer,
        tracks: List<Track>,
        startIndex: Int,
        startPositionMs: Long
    ) {
        val pairs = tracks.mapNotNull { track -> track.toMediaItemOrNull()?.let { track to it } }
        if (pairs.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, pairs.lastIndex)
        val effectiveTracks = pairs.map { it.first }
        val mediaItems = pairs.map { it.second }
        val safePos = if (effectiveTracks[safeIdx].source == com.example.model.TrackSource.LIVE_RADIO) {
            0L
        } else {
            startPositionMs.coerceAtLeast(0L)
        }
        activeQueue = effectiveTracks
        runCatching {
            player.volume = 1.0f
            player.playWhenReady = false
            player.setMediaItems(mediaItems, safeIdx, safePos)
            player.prepare()
        }
    }

    fun onServiceDestroyed() {
        serviceStarted = false
    }

    private fun ensurePlaybackServiceStarted() {
        if (serviceStarted) return
        serviceStarted = true
        val intent = Intent(context, PlaybackService::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }.onFailure {
            serviceStarted = false
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0, startPositionMs: Long = 0L) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        activeQueue = tracks
        val selected = tracks[safeIndex]
        retriedHostAttempt.remove(selected.id)
        pendingRestoreTrackId = null
        pendingRestorePositionMs = 0L

        val initialPos = if (selected.source == com.example.model.TrackSource.LIVE_RADIO) 0L else startPositionMs.coerceAtLeast(0L)
        val initialDur = if (selected.source == com.example.model.TrackSource.LIVE_RADIO) 0L else selected.durationMs
        _progressState.update { it.copy(positionMs = initialPos, durationMs = initialDur) }
        _playbackState.update {
            it.copy(
                currentTrack = selected,
                queue = tracks,
                currentIndex = safeIndex,
                positionMs = initialPos,
                durationMs = initialDur,
                mediaVolume = readMediaVolumeFraction(),
                playbackError = null,
                activeAudioQuality = AudioQualityDetector.inferFromTrack(selected)
            )
        }

        resolveJob?.cancel()
        if (needsStreamResolution(selected)) {
            resolveJob = scope.launch {
                if (selected.source == com.example.model.TrackSource.LIVE_RADIO) {
                    val resolution = resolveLiveRadioWithFallback(selected)
                    if (resolution.blockedCleartextRedirect) {
                        _playbackState.update {
                            it.copy(
                                isPlaying = false,
                                playbackError = "Station \"${selected.title}\" requires insecure HTTP and cannot stream. Tap Next for another station."
                            )
                        }
                        return@launch
                    }
                    resolvedStreamCache[selected.uriString] = resolution.streamUrl
                    resolvedHlsUrls[selected.uriString] = resolution.isHls
                    resolvedHlsUrls[resolution.streamUrl] = resolution.isHls
                    val updatedTracks = if (resolution.streamUrl != selected.uriString) {
                        tracks.mapIndexed { idx, item ->
                            if (idx == safeIndex) item.copy(uriString = resolution.streamUrl) else item
                        }
                    } else {
                        tracks
                    }
                    activeQueue = updatedTracks
                    playQueueInternal(updatedTracks, safeIndex, 0L)
                } else {
                    val resolvedUrl = resolveDirectStreamUrl(selected)
                    val updatedTracks = if (resolvedUrl != null && resolvedUrl != selected.uriString) {
                        tracks.mapIndexed { idx, item ->
                            if (idx == safeIndex) item.copy(uriString = resolvedUrl) else item
                        }
                    } else {
                        tracks
                    }
                    activeQueue = updatedTracks
                    playQueueInternal(updatedTracks, safeIndex, startPositionMs)
                }
            }
        } else {
            playQueueInternal(tracks, safeIndex, startPositionMs)
        }
    }

    private fun playQueueInternal(tracks: List<Track>, startIndex: Int, startPositionMs: Long = 0L) {
        val validTracks = tracks.filter { it.uriString.isNotBlank() }
        if (validTracks.isEmpty()) {
            _playbackState.update {
                it.copy(isPlaying = false, playbackError = "No playable stream URL available for this track.")
            }
            return
        }
        val mappedStart = tracks.getOrNull(startIndex)?.id?.let { id ->
            validTracks.indexOfFirst { it.id == id }.takeIf { it >= 0 }
        } ?: startIndex.coerceIn(0, validTracks.lastIndex)

        // Cap active ExoPlayer media items window to avoid binder/memory churn on huge catalogs
        val windowSize = 40
        val (windowTracks, windowStart) = if (validTracks.size > windowSize) {
            val from = (mappedStart - 5).coerceAtLeast(0).coerceAtMost(validTracks.size - windowSize)
            val sliced = validTracks.subList(from, from + windowSize)
            sliced to (mappedStart - from).coerceIn(0, sliced.lastIndex)
        } else {
            validTracks to mappedStart
        }

        val player = runCatching { getOrCreatePlayer() }.getOrElse { err ->
            _playbackState.update {
                it.copy(isPlaying = false, playbackError = "Unable to initialize audio player: ${err.localizedMessage ?: "error"}")
            }
            return
        }
        ensurePlaybackServiceStarted()
        recordCurrentListenSession(wasSkipped = false)

        // Pair Track and MediaItem 1:1 so activeQueue and ExoPlayer mediaItem indices never diverge.
        val playablePairs = windowTracks.mapNotNull { track ->
            track.toMediaItemOrNull()?.let { item -> track to item }
        }
        if (playablePairs.isEmpty()) {
            _playbackState.update {
                it.copy(isPlaying = false, playbackError = "No playable stream URL available for this track.")
            }
            return
        }
        val effectiveTracks = playablePairs.map { it.first }
        val mediaItems = playablePairs.map { it.second }
        val targetId = windowTracks.getOrNull(windowStart)?.id
        val effectiveStart = targetId?.let { id ->
            effectiveTracks.indexOfFirst { it.id == id }.takeIf { it >= 0 }
        } ?: windowStart.coerceIn(0, effectiveTracks.lastIndex)

        activeQueue = effectiveTracks
        val selected = effectiveTracks[effectiveStart]
        val safeStartPos = if (selected.source == com.example.model.TrackSource.LIVE_RADIO) {
            0L
        } else {
            startPositionMs.coerceAtLeast(0L)
        }
        runCatching {
            player.volume = 1.0f
            player.setMediaItems(mediaItems, effectiveStart, safeStartPos)
            player.prepare()
            player.playWhenReady = true
            player.play()
        }.onFailure { err ->
            _playbackState.update {
                it.copy(isPlaying = false, playbackError = "Playback error: ${err.localizedMessage ?: "unable to start audio"}")
            }
            return
        }

        lastRecordedTrack = selected
        lastTrackStartTimestampMs = System.currentTimeMillis()
        scope.launch {
            repository.recordTrackPlayed(selected, audioRouteMonitor.outputState.value.routeType)
        }
        val currentVol = readMediaVolumeFraction()
        val effectiveDur = if (selected.source == com.example.model.TrackSource.LIVE_RADIO) 0L else selected.durationMs
        _progressState.update { it.copy(positionMs = safeStartPos, durationMs = effectiveDur) }
        _playbackState.update {
            it.copy(
                currentTrack = selected,
                queue = effectiveTracks,
                currentIndex = effectiveStart,
                positionMs = safeStartPos,
                durationMs = effectiveDur,
                mediaVolume = currentVol,
                playbackError = if (currentVol <= 0.01f) {
                    "Media volume is muted. Raise volume to hear playback."
                } else {
                    null
                }
            )
        }
    }

    fun togglePlayPause() {
        val player = exoPlayer
        if (player == null) {
            if (activeQueue.isNotEmpty()) {
                val idx = _playbackState.value.currentIndex.coerceIn(0, activeQueue.lastIndex)
                val selected = activeQueue[idx]
                val resumePos = if (selected.id == pendingRestoreTrackId) pendingRestorePositionMs else 0L
                playQueue(activeQueue, idx, startPositionMs = resumePos)
            }
            return
        }
        if (player.isPlaying) {
            val current = _playbackState.value.currentTrack
            val pos = player.currentPosition.coerceAtLeast(0L)
            player.pause()
            if (current != null && current.source != com.example.model.TrackSource.LIVE_RADIO) {
                scope.launch { repository.saveLastPlayedPosition(current.id, pos) }
            }
        } else {
            if (player.mediaItemCount == 0 && activeQueue.isNotEmpty()) {
                val idx = _playbackState.value.currentIndex.coerceIn(0, activeQueue.lastIndex)
                val selected = activeQueue[idx]
                val resumePos = if (selected.id == pendingRestoreTrackId) pendingRestorePositionMs else 0L
                playQueue(activeQueue, idx, startPositionMs = resumePos)
            } else {
                ensurePlaybackServiceStarted()
                player.volume = 1.0f
                if (player.playbackState == Player.STATE_IDLE) {
                    player.prepare()
                }
                player.play()
                refreshMediaVolume()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val safePos = positionMs.coerceAtLeast(0L)
        runCatching { exoPlayer?.seekTo(safePos) }
        _progressState.update { it.copy(positionMs = safePos) }
    }

    fun skipNext() {
        val player = exoPlayer
        if (player == null || player.mediaItemCount == 0) {
            if (activeQueue.isNotEmpty()) {
                val nextIdx = (_playbackState.value.currentIndex + 1) % activeQueue.size
                playQueue(activeQueue, nextIdx)
            }
            return
        }
        val currentElapsed = runCatching { player.currentPosition }.getOrDefault(0L)
        recordCurrentListenSession(wasSkipped = currentElapsed in 1L..5_000L)
        if (player.hasNextMediaItem()) {
            val nextIdx = player.nextMediaItemIndex
            val nextTrack = activeQueue.getOrNull(nextIdx)
            if (nextTrack != null && needsStreamResolution(nextTrack)) {
                playQueue(activeQueue, nextIdx)
                return
            }
            runCatching {
                player.volume = 1.0f
                player.seekToNextMediaItem()
                player.prepare()
                player.play()
            }
        } else if (activeQueue.isNotEmpty()) {
            val firstTrack = activeQueue.first()
            if (needsStreamResolution(firstTrack)) {
                playQueue(activeQueue, 0)
                return
            }
            runCatching {
                player.volume = 1.0f
                player.seekToDefaultPosition(0)
                player.prepare()
                player.play()
            }
        }
    }

    fun skipPrevious() {
        val player = exoPlayer ?: return
        if (player.currentPosition > 3_500L) {
            runCatching { player.seekTo(0L) }
        } else if (player.hasPreviousMediaItem()) {
            val prevIdx = player.previousMediaItemIndex
            val prevTrack = activeQueue.getOrNull(prevIdx)
            if (prevTrack != null && needsStreamResolution(prevTrack)) {
                playQueue(activeQueue, prevIdx)
                return
            }
            runCatching {
                player.volume = 1.0f
                player.seekToPreviousMediaItem()
                player.prepare()
                player.play()
            }
        } else {
            runCatching { player.seekTo(0L) }
        }
    }

    fun toggleShuffle() {
        val player = runCatching { getOrCreatePlayer() }.getOrNull() ?: return
        val next = !player.shuffleModeEnabled
        runCatching { player.shuffleModeEnabled = next }
        _playbackState.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val player = runCatching { getOrCreatePlayer() }.getOrNull() ?: return
        val nextMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        runCatching { player.repeatMode = nextMode }
        _playbackState.update {
            it.copy(
                repeatMode = when (nextMode) {
                    Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                    Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                    else -> RepeatModeState.OFF
                }
            )
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _progressState.update { it.copy(sleepTimerRemainingMs = null) }
            _playbackState.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }
        val totalMs = minutes * 60_000L
        _progressState.update { it.copy(sleepTimerRemainingMs = totalMs) }
        _playbackState.update { it.copy(sleepTimerRemainingMs = totalMs) }
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (remaining > 0L) {
                delay(1_000L)
                remaining = (remaining - 1_000L).coerceAtLeast(0L)
                _progressState.update { it.copy(sleepTimerRemainingMs = remaining) }
            }
            exoPlayer?.pause()
            _progressState.update { it.copy(sleepTimerRemainingMs = null) }
            _playbackState.update { it.copy(sleepTimerRemainingMs = null) }
        }
    }

    fun clearPlaybackError() {
        _playbackState.update { it.copy(playbackError = null) }
    }

    fun restoreLastPlayedTrack(track: Track, positionMs: Long) {
        if (_playbackState.value.isPlaying) return
        val existingIdx = activeQueue.indexOfFirst { it.id == track.id }
        if (existingIdx >= 0) {
            activeQueue = activeQueue.mapIndexed { i, t -> if (i == existingIdx) track else t }
        } else {
            activeQueue = listOf(track) + activeQueue
        }
        val safePos = if (track.source == com.example.model.TrackSource.LIVE_RADIO) 0L else positionMs.coerceAtLeast(0L)
        val dur = if (track.source == com.example.model.TrackSource.LIVE_RADIO) 0L else track.durationMs
        pendingRestoreTrackId = track.id
        pendingRestorePositionMs = safePos
        _progressState.update { it.copy(positionMs = safePos, durationMs = dur) }
        _playbackState.update {
            it.copy(
                currentTrack = track,
                queue = activeQueue,
                currentIndex = activeQueue.indexOfFirst { item -> item.id == track.id }.coerceAtLeast(0),
                positionMs = safePos,
                durationMs = dur
            )
        }
    }

    fun seedInitialQueueIfEmpty(tracks: List<Track>) {
        if (activeQueue.isEmpty() && tracks.isNotEmpty() && _playbackState.value.currentTrack == null) {
            activeQueue = tracks
            val first = tracks.first()
            val dur = if (first.source == com.example.model.TrackSource.LIVE_RADIO) 0L else first.durationMs
            _progressState.update { it.copy(positionMs = 0L, durationMs = dur) }
            _playbackState.update {
                it.copy(
                    currentTrack = first,
                    queue = tracks,
                    currentIndex = 0,
                    durationMs = dur
                )
            }
        }
    }

    private fun recordCurrentListenSession(wasSkipped: Boolean) {
        val prev = lastRecordedTrack ?: return
        if (lastTrackStartTimestampMs <= 0L) return
        val delta = (System.currentTimeMillis() - lastTrackStartTimestampMs).coerceAtLeast(0L)
        lastTrackStartTimestampMs = 0L
        scope.launch {
            repository.recordTrackListenTime(prev, delta, wasSkipped)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            exoPlayer?.let { syncFromPlayer(it) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val player = exoPlayer ?: return
            val index = player.currentMediaItemIndex
            val track = activeQueue.getOrNull(index)
            if (track != null && track.id != lastRecordedTrack?.id) {
                recordCurrentListenSession(wasSkipped = false)
                lastRecordedTrack = track
                lastTrackStartTimestampMs = System.currentTimeMillis()
                val route: AudioRouteType = audioRouteMonitor.outputState.value.routeType
                scope.launch {
                    repository.recordTrackPlayed(track, route)
                }
            }
            _playbackState.update { it.copy(playbackError = null) }
            syncFromPlayer(player)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            exoPlayer?.let { syncFromPlayer(it) }
        }

        override fun onPlayerError(error: PlaybackException) {
            val current = _playbackState.value.currentTrack
            if (current != null && current.source == com.example.model.TrackSource.LIVE_RADIO) {
                val attempt = retriedHostAttempt.getOrDefault(current.id, 0)
                if (attempt < 1) {
                    retriedHostAttempt[current.id] = attempt + 1
                    resolvedStreamCache.remove(current.uriString)
                    resolvedHlsUrls.remove(current.uriString)
                    val idx = _playbackState.value.currentIndex.coerceIn(0, activeQueue.lastIndex.coerceAtLeast(0))
                    val snapshotQueue = activeQueue
                    val altUrl = current.externalUrl
                        ?.trim()
                        ?.takeIf { it.startsWith("https://", ignoreCase = true) && it != current.uriString }
                    resolveJob?.cancel()
                    resolveJob = scope.launch {
                        delay(800L)
                        if (_playbackState.value.currentTrack?.id != current.id || snapshotQueue.isEmpty()) {
                            return@launch
                        }
                        val targetTrack = if (altUrl != null) current.copy(uriString = altUrl) else current
                        val resolved = withContext(Dispatchers.IO) {
                            RadioStreamResolver.resolveRadioStream(targetTrack.uriString, redirectClient)
                        }
                        if (resolved.blockedCleartextRedirect) {
                            _playbackState.update {
                                it.copy(
                                    isPlaying = false,
                                    playbackError = "Station \"${current.title}\" requires insecure HTTP and cannot stream. Tap Next for another station."
                                )
                            }
                            return@launch
                        }
                        resolvedStreamCache[targetTrack.uriString] = resolved.streamUrl
                        resolvedHlsUrls[targetTrack.uriString] = resolved.isHls
                        resolvedHlsUrls[resolved.streamUrl] = resolved.isHls
                        val updatedQueue = snapshotQueue.mapIndexed { i, item ->
                            if (i == idx) item.copy(uriString = resolved.streamUrl) else item
                        }
                        activeQueue = updatedQueue
                        playQueueInternal(updatedQueue, idx, 0L)
                    }
                    return
                }
                _playbackState.update {
                    it.copy(
                        isPlaying = false,
                        playbackError = "Station \"${current.title}\" is offline or unreachable right now. Tap Next for another station."
                    )
                }
                return
            }
            if (current != null && current.id.startsWith("audius_")) {
                val attempt = retriedHostAttempt.getOrDefault(current.id, 0)
                if (attempt < audiusHosts.size) {
                    retriedHostAttempt[current.id] = attempt + 1
                    resolvedStreamCache.remove(current.uriString)
                    val fallbackHost = audiusHosts[attempt % audiusHosts.size]
                    val rawId = current.id.removePrefix("audius_")
                    val nextCandidateUrl = "$fallbackHost/v1/tracks/$rawId/stream?app_name=CadenceMusicPlayer"
                    val idx = _playbackState.value.currentIndex.coerceIn(0, activeQueue.lastIndex.coerceAtLeast(0))
                    if (activeQueue.isNotEmpty()) {
                        val updatedQueue = activeQueue.mapIndexed { i, t ->
                            if (i == idx) t.copy(uriString = nextCandidateUrl) else t
                        }
                        activeQueue = updatedQueue
                        resolveJob?.cancel()
                        resolveJob = scope.launch {
                            delay(500L)
                            if (_playbackState.value.currentTrack?.id != current.id || idx !in updatedQueue.indices) {
                                return@launch
                            }
                            val resolved = resolveDirectStreamUrl(updatedQueue[idx]) ?: nextCandidateUrl
                            val finalQueue = updatedQueue.mapIndexed { i, t ->
                                if (i == idx) t.copy(uriString = resolved) else t
                            }
                            activeQueue = finalQueue
                            playQueueInternal(finalQueue, idx)
                        }
                        return
                    }
                }
            }
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    playbackError = "Unable to stream \"${current?.title ?: "track"}\" (${error.errorCodeName}). Tap Next to skip."
                )
            }
        }
    }

    private fun isAudiusApiStreamUrl(url: String): Boolean {
        return url.contains("api.audius.co/v1/tracks/", ignoreCase = true) ||
            url.contains("discoveryprovider", ignoreCase = true)
    }

    private fun needsStreamResolution(track: Track): Boolean {
        if (track.source == com.example.model.TrackSource.LIVE_RADIO) {
            return !resolvedStreamCache.containsKey(track.uriString)
        }
        return isAudiusApiStreamUrl(track.uriString) &&
            !resolvedStreamCache.containsKey(track.uriString)
    }

    private suspend fun resolveLiveRadioWithFallback(track: Track): ResolvedRadioStream = withContext(Dispatchers.IO) {
        val primary = RadioStreamResolver.resolveRadioStream(track.uriString, redirectClient)
        if (!primary.blockedCleartextRedirect) {
            return@withContext primary
        }
        val altUrl = track.externalUrl
            ?.trim()
            ?.takeIf { it.startsWith("https://", ignoreCase = true) && it != track.uriString }
        if (altUrl != null) {
            val fallback = RadioStreamResolver.resolveRadioStream(altUrl, redirectClient)
            if (!fallback.blockedCleartextRedirect) {
                return@withContext fallback
            }
        }
        primary
    }

    private suspend fun resolveDirectStreamUrl(track: Track): String? {
        resolvedStreamCache[track.uriString]?.let { return it }
        val candidates = buildList {
            add(track.uriString)
            if (track.id.startsWith("audius_")) {
                val rawId = track.id.removePrefix("audius_")
                audiusHosts.forEach { host ->
                    val url = "$host/v1/tracks/$rawId/stream?app_name=CadenceMusicPlayer"
                    if (url != track.uriString) add(url)
                }
            }
        }
        return withContext(Dispatchers.IO) {
            for (candidate in candidates) {
                try {
                    // Use GET with Range: bytes=0-0 (and close body immediately) so Cloudflare/Audius nodes
                    // reliably return the 302 Location redirect header even if HEAD is rejected.
                    val request = Request.Builder()
                        .url(candidate)
                        .get()
                        .header("Range", "bytes=0-0")
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) CadenceMusicPlayer/1.0")
                        .build()
                    redirectClient.newCall(request).execute().use { response ->
                        val location = response.header("Location")
                        if (!location.isNullOrBlank() && location.startsWith("http")) {
                            resolvedStreamCache[track.uriString] = location
                            return@withContext location
                        }
                        if (response.isSuccessful) {
                            resolvedStreamCache[track.uriString] = candidate
                            return@withContext candidate
                        }
                    }
                } catch (_: Throwable) {
                }
            }
            null
        }
    }

    private fun syncFromPlayer(player: ExoPlayer) {
        val idx = player.currentMediaItemIndex
        val currentTrack = activeQueue.getOrNull(idx) ?: _playbackState.value.currentTrack
        val isLive = currentTrack?.source == com.example.model.TrackSource.LIVE_RADIO
        val duration = if (isLive) 0L else (player.duration.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L)
        val pos = if (isLive) 0L else player.currentPosition.coerceAtLeast(0L)
        _progressState.update { it.copy(positionMs = pos, durationMs = duration) }
        _playbackState.update {
            it.copy(
                currentTrack = currentTrack,
                queue = activeQueue,
                currentIndex = idx,
                isPlaying = player.isPlaying,
                positionMs = pos,
                durationMs = duration,
                mediaVolume = readMediaVolumeFraction(),
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = when (player.repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                    Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                    else -> RepeatModeState.OFF
                }
            )
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var lastEmittedPos = -1L
            var lastEmittedDur = -1L
            var lastSavedPosAtMs = 0L
            while (true) {
                val player = exoPlayer
                if (player != null && player.isPlaying) {
                    val current = _playbackState.value.currentTrack
                    val isLive = current?.source == com.example.model.TrackSource.LIVE_RADIO
                    if (!isLive) {
                        val pos = player.currentPosition.coerceAtLeast(0L)
                        val dur = player.duration.takeIf { it > 0L }
                            ?: _progressState.value.durationMs.takeIf { it > 0L }
                            ?: _playbackState.value.durationMs
                        if (kotlin.math.abs(pos - lastEmittedPos) >= 250L || dur != lastEmittedDur) {
                            lastEmittedPos = pos
                            lastEmittedDur = dur
                            _progressState.update {
                                it.copy(
                                    positionMs = pos,
                                    durationMs = dur
                                )
                            }
                        }
                        val now = System.currentTimeMillis()
                        if (current != null && now - lastSavedPosAtMs >= 10_000L) {
                            lastSavedPosAtMs = now
                            repository.saveLastPlayedPosition(current.id, pos)
                        }
                    }
                }
                delay(performanceProfile.progressPollIntervalMs.coerceAtLeast(350L))
            }
        }
    }

    private fun Track.toMediaItemOrNull(): MediaItem? {
        val effectiveUri = (resolvedStreamCache[uriString] ?: uriString).trim()
        if (effectiveUri.isBlank()) return null
        val parsedUri = runCatching { Uri.parse(effectiveUri) }.getOrNull() ?: return null
        val extras = Bundle().apply {
            putString("track_id", id)
        }
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setExtras(extras)
        if (!artworkUri.isNullOrBlank()) {
            runCatching { Uri.parse(artworkUri) }.getOrNull()?.let {
                metadataBuilder.setArtworkUri(it)
            }
        }
        val builder = MediaItem.Builder()
            .setMediaId(id)
            .setUri(parsedUri)
            .setMediaMetadata(metadataBuilder.build())
        val isHls = source == com.example.model.TrackSource.LIVE_RADIO && (
            RadioStreamResolver.isHlsUrl(effectiveUri) ||
                resolvedHlsUrls[uriString] == true ||
                resolvedHlsUrls[effectiveUri] == true
            )
        if (isHls) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        return builder.build()
    }

    fun release() {
        if (volumeReceiverRegistered) {
            runCatching { context.unregisterReceiver(volumeReceiver) }
            volumeReceiverRegistered = false
        }
        resolveJob?.cancel()
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        exoPlayer?.release()
        exoPlayer = null
    }
}
