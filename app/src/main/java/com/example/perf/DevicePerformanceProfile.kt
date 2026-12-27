package com.example.perf

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.staticCompositionLocalOf

enum class PerformanceTier(
    val label: String,
    val summary: String
) {
    LOW_GLITCH_SMOOTH(
        label = "Smooth Mode",
        summary = "Reduced motion & lighter buffers for glitch-free playback"
    ),
    BALANCED(
        label = "Balanced Mode",
        summary = "Snappy animations with tuned streaming cache"
    ),
    HIGH_EXPRESSIVE(
        label = "Full Expressive",
        summary = "Rich spring motion, live pulses & maximum visual depth"
    )
}

data class DevicePerformanceProfile(
    val tier: PerformanceTier,
    val sdkInt: Int,
    val androidVersionLabel: String,
    val isLowRamDevice: Boolean,
    val memoryClassMb: Int,
    val cpuCores: Int,
    val reduceAnimations: Boolean,
    val enableCrossfade: Boolean,
    val enableHardwareBitmaps: Boolean,
    val enableLivePulses: Boolean,
    val enableHeavyShadows: Boolean,
    val coilMemoryCachePercent: Double,
    val progressPollIntervalMs: Long,
    val exoMinBufferMs: Int,
    val exoMaxBufferMs: Int,
    val exoBufferForPlaybackMs: Int,
    val exoBufferForRebufferMs: Int
) {
    fun withSmoothModeOverride(forceSmooth: Boolean): DevicePerformanceProfile {
        if (!forceSmooth || tier == PerformanceTier.LOW_GLITCH_SMOOTH) return this
        return copy(
            tier = PerformanceTier.LOW_GLITCH_SMOOTH,
            reduceAnimations = true,
            enableCrossfade = false,
            enableLivePulses = false,
            enableHeavyShadows = false,
            progressPollIntervalMs = 700L
        )
    }

    companion object {
        fun detect(context: Context): DevicePerformanceProfile {
            val am = context.getSystemService(ActivityManager::class.java)
            val isLowRam = am?.isLowRamDevice ?: false
            val memoryClassMb = am?.memoryClass ?: 256
            val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            val sdk = Build.VERSION.SDK_INT
            val releaseLabel = Build.VERSION.RELEASE?.takeIf { it.isNotBlank() } ?: "API $sdk"

            val tier = when {
                sdk <= Build.VERSION_CODES.Q || isLowRam || memoryClassMb <= 128 || cpuCores <= 4 ->
                    PerformanceTier.LOW_GLITCH_SMOOTH
                sdk <= Build.VERSION_CODES.S_V2 || memoryClassMb <= 256 || cpuCores <= 6 ->
                    PerformanceTier.BALANCED
                else ->
                    PerformanceTier.HIGH_EXPRESSIVE
            }

            return when (tier) {
                PerformanceTier.LOW_GLITCH_SMOOTH -> DevicePerformanceProfile(
                    tier = tier,
                    sdkInt = sdk,
                    androidVersionLabel = "Android $releaseLabel",
                    isLowRamDevice = isLowRam,
                    memoryClassMb = memoryClassMb,
                    cpuCores = cpuCores,
                    reduceAnimations = true,
                    enableCrossfade = false,
                    enableHardwareBitmaps = sdk >= Build.VERSION_CODES.P && !isLowRam,
                    enableLivePulses = false,
                    enableHeavyShadows = false,
                    coilMemoryCachePercent = 0.14,
                    progressPollIntervalMs = 700L,
                    exoMinBufferMs = 15_000,
                    exoMaxBufferMs = 35_000,
                    exoBufferForPlaybackMs = 1_500,
                    exoBufferForRebufferMs = 3_500
                )
                PerformanceTier.BALANCED -> DevicePerformanceProfile(
                    tier = tier,
                    sdkInt = sdk,
                    androidVersionLabel = "Android $releaseLabel",
                    isLowRamDevice = isLowRam,
                    memoryClassMb = memoryClassMb,
                    cpuCores = cpuCores,
                    reduceAnimations = false,
                    enableCrossfade = true,
                    enableHardwareBitmaps = true,
                    enableLivePulses = true,
                    enableHeavyShadows = false,
                    coilMemoryCachePercent = 0.20,
                    progressPollIntervalMs = 450L,
                    exoMinBufferMs = 20_000,
                    exoMaxBufferMs = 50_000,
                    exoBufferForPlaybackMs = 1_250,
                    exoBufferForRebufferMs = 2_500
                )
                PerformanceTier.HIGH_EXPRESSIVE -> DevicePerformanceProfile(
                    tier = tier,
                    sdkInt = sdk,
                    androidVersionLabel = "Android $releaseLabel",
                    isLowRamDevice = isLowRam,
                    memoryClassMb = memoryClassMb,
                    cpuCores = cpuCores,
                    reduceAnimations = false,
                    enableCrossfade = true,
                    enableHardwareBitmaps = true,
                    enableLivePulses = true,
                    enableHeavyShadows = true,
                    coilMemoryCachePercent = 0.25,
                    progressPollIntervalMs = 350L,
                    exoMinBufferMs = 25_000,
                    exoMaxBufferMs = 60_000,
                    exoBufferForPlaybackMs = 1_000,
                    exoBufferForRebufferMs = 2_000
                )
            }
        }

        val Default = DevicePerformanceProfile(
            tier = PerformanceTier.BALANCED,
            sdkInt = Build.VERSION_CODES.R,
            androidVersionLabel = "Android",
            isLowRamDevice = false,
            memoryClassMb = 256,
            cpuCores = 6,
            reduceAnimations = false,
            enableCrossfade = true,
            enableHardwareBitmaps = true,
            enableLivePulses = true,
            enableHeavyShadows = false,
            coilMemoryCachePercent = 0.20,
            progressPollIntervalMs = 450L,
            exoMinBufferMs = 20_000,
            exoMaxBufferMs = 50_000,
            exoBufferForPlaybackMs = 1_250,
            exoBufferForRebufferMs = 2_500
        )
    }
}

val LocalPerformanceProfile = staticCompositionLocalOf { DevicePerformanceProfile.Default }
