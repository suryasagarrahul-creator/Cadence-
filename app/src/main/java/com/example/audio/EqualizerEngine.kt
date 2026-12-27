package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.example.model.EarphoneType
import com.example.model.EqBandState
import com.example.model.EqPreset
import com.example.model.EqualizerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class EqualizerEngine {

    private val dspScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val hardwareApplyPending = AtomicBoolean(false)
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var currentSessionId: Int = 0

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    val genrePresets: List<EqPreset> = listOf(
        EqPreset(
            id = "earphone_auto",
            name = "Earphone Tuned",
            description = "Calibrated for active earphone type",
            bandOffsetsMb = listOf(0, 0, 0, 0, 0),
            bassBoost = 250,
            virtualizer = 300
        ),
        EqPreset(
            id = "flat",
            name = "Studio Flat",
            description = "Pure uncolored master curve",
            bandOffsetsMb = listOf(0, 0, 0, 0, 0),
            bassBoost = 0,
            virtualizer = 0
        ),
        EqPreset(
            id = "bass_boost",
            name = "Deep Bass",
            description = "Sub-bass punch without mud",
            bandOffsetsMb = listOf(550, 350, -50, 100, 150),
            bassBoost = 680,
            virtualizer = 200
        ),
        EqPreset(
            id = "vocal",
            name = "Crystal Vocal",
            description = "Forward midrange & crisp diction",
            bandOffsetsMb = listOf(-150, 50, 400, 450, 200),
            bassBoost = 100,
            virtualizer = 250
        ),
        EqPreset(
            id = "acoustic",
            name = "Warm Acoustic",
            description = "Rich strings, brass & natural decay",
            bandOffsetsMb = listOf(200, 300, 150, 250, 300),
            bassBoost = 180,
            virtualizer = 400
        ),
        EqPreset(
            id = "electronic",
            name = "Club / Electronic",
            description = "Crisp V-curve highs & tight kick",
            bandOffsetsMb = listOf(450, 200, -150, 300, 500),
            bassBoost = 550,
            virtualizer = 450
        ),
        EqPreset(
            id = "late_night",
            name = "Late Night",
            description = "Gentle warmth at low volume",
            bandOffsetsMb = listOf(250, 150, 100, -100, -150),
            bassBoost = 220,
            virtualizer = 180
        )
    )

    fun attachAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        dspScope.launch {
            kotlinx.coroutines.delay(180L)
            attachAudioSessionInternal(audioSessionId)
        }
    }

    @Synchronized
    private fun attachAudioSessionInternal(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
        releaseEffectsInternal()
        currentSessionId = audioSessionId

        var hardwareSuccess = false
        val discoveredBands = mutableListOf<EqBandState>()

        try {
            val eq = Equalizer(0, audioSessionId)
            val numBands = eq.numberOfBands.toInt().coerceIn(1, 10)
            val minMb = eq.bandLevelRange[0].toInt()
            val maxMb = eq.bandLevelRange[1].toInt()
            val currentUiBands = _state.value.bands

            for (i in 0 until numBands) {
                val freqHz = (eq.getCenterFreq(i.toShort()) / 1000).coerceAtLeast(20)
                val existingLevel = currentUiBands.getOrNull(i)?.levelMb ?: 0
                val clamped = existingLevel.coerceIn(minMb, maxMb)
                eq.setBandLevel(i.toShort(), clamped.toShort())
                discoveredBands.add(
                    EqBandState(
                        index = i,
                        centerFreqHz = freqHz,
                        levelMb = clamped,
                        minMb = minMb,
                        maxMb = maxMb
                    )
                )
            }
            val effectsActive = _state.value.isEnabled && !_state.value.losslessBypassEq
            eq.enabled = effectsActive
            equalizer = eq
            hardwareSuccess = true
        } catch (_: Throwable) {
            equalizer = null
        }

        try {
            val bb = BassBoost(0, audioSessionId)
            if (bb.strengthSupported) {
                bb.setStrength(_state.value.bassBoostStrength.coerceIn(0, 1000).toShort())
            }
            bb.enabled = _state.value.isEnabled && !_state.value.losslessBypassEq && _state.value.bassBoostStrength > 0
            bassBoost = bb
        } catch (_: Throwable) {
            bassBoost = null
        }

        try {
            val virt = Virtualizer(0, audioSessionId)
            if (virt.strengthSupported) {
                virt.setStrength(_state.value.virtualizerStrength.coerceIn(0, 1000).toShort())
            }
            virt.enabled = _state.value.isEnabled && !_state.value.losslessBypassEq && _state.value.virtualizerStrength > 0
            virtualizer = virt
        } catch (_: Throwable) {
            virtualizer = null
        }

        _state.update { current ->
            current.copy(
                bands = if (discoveredBands.isNotEmpty()) discoveredBands else current.bands,
                hardwareAttached = hardwareSuccess
            )
        }
    }

    fun setEnabled(enabled: Boolean) {
        _state.update { it.copy(isEnabled = enabled) }
        applyHardwareState()
    }

    fun setAutoSwitch(enabled: Boolean) {
        _state.update { it.copy(autoSwitchByOutput = enabled) }
    }

    fun setLosslessBypassEq(bypass: Boolean) {
        _state.update { it.copy(losslessBypassEq = bypass) }
        applyHardwareState()
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        _state.update { current ->
            val updatedBands = current.bands.map { band ->
                if (band.index == bandIndex) {
                    band.copy(levelMb = levelMb.coerceIn(band.minMb, band.maxMb))
                } else {
                    band
                }
            }
            current.copy(
                bands = updatedBands,
                activePresetId = "custom"
            )
        }
        applyHardwareState()
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _state.update { it.copy(bassBoostStrength = clamped, activePresetId = "custom") }
        applyHardwareState()
    }

    fun setVirtualizer(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _state.update { it.copy(virtualizerStrength = clamped, activePresetId = "custom") }
        applyHardwareState()
    }

    fun applyEarphoneType(
        earphoneType: EarphoneType,
        savedBandLevels: List<Int>? = null,
        savedBass: Int? = null,
        savedVirtualizer: Int? = null,
        savedPresetId: String? = null,
        savedEnabled: Boolean? = null
    ) {
        val targetBands = savedBandLevels ?: earphoneType.defaultBandsMb
        val targetBass = savedBass ?: earphoneType.defaultBassBoost
        val targetVirt = savedVirtualizer ?: earphoneType.defaultVirtualizer
        val targetPreset = savedPresetId ?: "earphone_auto"
        val targetEnabled = savedEnabled ?: _state.value.isEnabled

        _state.update { current ->
            val remapped = current.bands.mapIndexed { idx, band ->
                val rawLevel = targetBands.getOrElse(idx) {
                    targetBands.lastOrNull() ?: 0
                }
                band.copy(levelMb = rawLevel.coerceIn(band.minMb, band.maxMb))
            }
            current.copy(
                isEnabled = targetEnabled,
                bands = remapped,
                bassBoostStrength = targetBass.coerceIn(0, 1000),
                virtualizerStrength = targetVirt.coerceIn(0, 1000),
                activePresetId = targetPreset,
                activeEarphoneType = earphoneType
            )
        }
        applyHardwareState()
    }

    fun applyPreset(preset: EqPreset) {
        if (preset.id == "earphone_auto") {
            applyEarphoneType(_state.value.activeEarphoneType)
            return
        }
        _state.update { current ->
            val remapped = current.bands.mapIndexed { idx, band ->
                val level = preset.bandOffsetsMb.getOrElse(idx) { 0 }
                band.copy(levelMb = level.coerceIn(band.minMb, band.maxMb))
            }
            current.copy(
                isEnabled = true,
                bands = remapped,
                bassBoostStrength = preset.bassBoost,
                virtualizerStrength = preset.virtualizer,
                activePresetId = preset.id
            )
        }
        applyHardwareState()
    }

    private fun applyHardwareState() {
        if (hardwareApplyPending.compareAndSet(false, true)) {
            dspScope.launch {
                while (hardwareApplyPending.getAndSet(false)) {
                    applyHardwareStateInternal()
                }
            }
        }
    }

    @Synchronized
    private fun applyHardwareStateInternal() {
        val current = _state.value
        val effectsActive = current.isEnabled && !current.losslessBypassEq
        try {
            equalizer?.let { eq ->
                eq.enabled = effectsActive
                if (effectsActive) {
                    current.bands.forEach { band ->
                        if (band.index < eq.numberOfBands) {
                            eq.setBandLevel(
                                band.index.toShort(),
                                band.levelMb.coerceIn(band.minMb, band.maxMb).toShort()
                            )
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }

        try {
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    bb.setStrength(current.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
                bb.enabled = effectsActive && current.bassBoostStrength > 0
            }
        } catch (_: Throwable) {
        }

        try {
            virtualizer?.let { virt ->
                if (virt.strengthSupported) {
                    virt.setStrength(current.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
                virt.enabled = effectsActive && current.virtualizerStrength > 0
            }
        } catch (_: Throwable) {
        }
    }

    fun releaseEffects() {
        dspScope.launch {
            releaseEffectsInternal()
        }
    }

    @Synchronized
    private fun releaseEffectsInternal() {
        try {
            equalizer?.release()
        } catch (_: Throwable) {
        }
        try {
            bassBoost?.release()
        } catch (_: Throwable) {
        }
        try {
            virtualizer?.release()
        } catch (_: Throwable) {
        }
        equalizer = null
        bassBoost = null
        virtualizer = null
        currentSessionId = 0
    }
}
