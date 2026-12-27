package com.example

import android.app.Application
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.audio.AudioRouteMonitor
import com.example.audio.EqualizerEngine
import com.example.audio.MusicPlaybackController
import com.example.data.CadenceDatabase
import com.example.data.CadenceRepository
import com.example.data.DeviceMusicScanner
import com.example.perf.DevicePerformanceProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class CadenceAppContainer(application: Application) {
    val performanceProfile: DevicePerformanceProfile by lazy {
        DevicePerformanceProfile.detect(application)
    }

    val database: CadenceDatabase by lazy {
        CadenceDatabase.getInstance(application)
    }

    val audioRouteMonitor: AudioRouteMonitor by lazy {
        AudioRouteMonitor(application)
    }

    val equalizerEngine: EqualizerEngine by lazy {
        EqualizerEngine()
    }

    val repository: CadenceRepository by lazy {
        CadenceRepository(
            context = application,
            dao = database.cadenceDao(),
            scanner = DeviceMusicScanner(application)
        )
    }

    val playbackController: MusicPlaybackController by lazy {
        MusicPlaybackController(
            context = application,
            repository = repository,
            audioRouteMonitor = audioRouteMonitor,
            equalizerEngine = equalizerEngine,
            performanceProfile = performanceProfile
        )
    }

    val userProfileRepository: com.example.data.UserProfileRepository by lazy {
        com.example.data.UserProfileRepository(application)
    }
}

class CadenceApplication : Application(), ImageLoaderFactory {
    lateinit var container: CadenceAppContainer
        private set

    private val warmupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = CadenceAppContainer(this)
        warmupScope.launch {
            runCatching { container.database.openHelper.readableDatabase }
            runCatching { container.repository.setupCompleted.first() }
        }
    }

    override fun newImageLoader(): ImageLoader {
        val profile = container.performanceProfile
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(profile.coilMemoryCachePercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("cadence_art_cache"))
                    .maxSizeBytes(if (profile.reduceAnimations) 32L * 1024 * 1024 else 64L * 1024 * 1024)
                    .build()
            }
            .allowHardware(profile.enableHardwareBitmaps)
            .bitmapConfig(if (profile.reduceAnimations) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
            .crossfade(if (profile.enableCrossfade) 110 else 0)
            .respectCacheHeaders(false)
            .build()
    }
}
