package com.example.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.model.AudioOutputState
import com.example.model.AudioRouteType
import com.example.model.EarphoneType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AudioRouteMonitor(context: Context) {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _outputState = MutableStateFlow(detectCurrentOutput())
    val outputState: StateFlow<AudioOutputState> = _outputState.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refreshOutputRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refreshOutputRoute()
        }
    }

    init {
        runCatching { audioManager?.registerAudioDeviceCallback(deviceCallback, mainHandler) }
        refreshOutputRoute()
    }

    fun refreshOutputRoute() {
        _outputState.value = detectCurrentOutput()
    }

    fun release() {
        runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
    }

    private fun detectCurrentOutput(): AudioOutputState {
        val devices = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        }.getOrDefault(emptyArray())
        val availableLabels = mutableListOf<String>()

        var bluetoothDevice: AudioDeviceInfo? = null
        var wiredDevice: AudioDeviceInfo? = null
        var usbDevice: AudioDeviceInfo? = null
        var speakerDevice: AudioDeviceInfo? = null

        for (device in devices) {
            when (device.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_HEARING_AID -> {
                    if (bluetoothDevice == null) bluetoothDevice = device
                    availableLabels.add("Bluetooth: ${safeName(device, "Wireless Earbuds")}")
                }
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> {
                    if (bluetoothDevice == null) bluetoothDevice = device
                }
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> {
                    if (wiredDevice == null) wiredDevice = device
                    availableLabels.add("Wired: ${safeName(device, "3.5mm Earphones")}")
                }
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_ACCESSORY -> {
                    if (usbDevice == null) usbDevice = device
                    availableLabels.add("USB-C: ${safeName(device, "USB Audio")}")
                }
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> {
                    speakerDevice = device
                    availableLabels.add("Phone Speaker")
                }
            }
        }

        // Priority on Android media routing: Bluetooth A2DP/BLE -> USB Audio -> Wired Headset -> Speaker
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val commDevice = runCatching { audioManager?.communicationDevice }.getOrNull()
            if (commDevice != null && commDevice.type == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                bluetoothDevice = commDevice
            }
        }

        return when {
            bluetoothDevice != null -> {
                val name = safeName(bluetoothDevice, "Bluetooth Earbuds")
                val suggested = inferBluetoothEarphoneType(name)
                val maxRate = bluetoothDevice.sampleRates.maxOrNull() ?: 48_000
                val hiBit = AudioQualityDetector.supports24BitOrHigher(bluetoothDevice.encodings)
                val rateLabel = "${maxRate / 1000} kHz"
                AudioOutputState(
                    routeType = AudioRouteType.BLUETOOTH_EARBUDS,
                    deviceName = name,
                    deviceKey = "bt_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                    isExternalConnected = true,
                    availableRoutes = availableLabels.distinct(),
                    suggestedEarphoneType = suggested,
                    maxSampleRateHz = maxRate,
                    supports24BitOrHigher = hiBit,
                    supportsLosslessOutput = false,
                    losslessOutputSummary = "Wireless Bluetooth ($rateLabel) • Codec may compress lossless"
                )
            }
            usbDevice != null -> {
                val name = safeName(usbDevice, "USB-C Earphones")
                val maxRate = usbDevice.sampleRates.maxOrNull()?.takeIf { it > 0 } ?: 96_000
                val hiBit = AudioQualityDetector.supports24BitOrHigher(usbDevice.encodings)
                val rateLabel = "${maxRate / 1000} kHz"
                val bitLabel = if (hiBit) "24/32-bit" else "16-bit"
                AudioOutputState(
                    routeType = AudioRouteType.USB_AUDIO,
                    deviceName = name,
                    deviceKey = "usb_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                    isExternalConnected = true,
                    availableRoutes = availableLabels.distinct(),
                    suggestedEarphoneType = EarphoneType.USB_C_DAC,
                    maxSampleRateHz = maxRate,
                    supports24BitOrHigher = hiBit,
                    supportsLosslessOutput = true,
                    losslessOutputSummary = "USB-C DAC Ready • Up to $bitLabel / $rateLabel"
                )
            }
            wiredDevice != null -> {
                val isMicHeadset = wiredDevice.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
                val fallback = if (isMicHeadset) "Wired Earphones" else "Wired Headphones"
                val name = safeName(wiredDevice, fallback)
                val maxRate = wiredDevice.sampleRates.maxOrNull()?.takeIf { it > 0 } ?: 48_000
                val hiBit = AudioQualityDetector.supports24BitOrHigher(wiredDevice.encodings)
                val rateLabel = "${maxRate / 1000} kHz"
                val bitLabel = if (hiBit) "24-bit" else "16-bit"
                AudioOutputState(
                    routeType = AudioRouteType.WIRED_EARPHONES,
                    deviceName = name,
                    deviceKey = "wired_${wiredDevice.type}",
                    isExternalConnected = true,
                    availableRoutes = availableLabels.distinct(),
                    suggestedEarphoneType = if (isMicHeadset) {
                        EarphoneType.WIRED_IEM
                    } else {
                        EarphoneType.WIRED_STUDIO_HEADPHONES
                    },
                    maxSampleRateHz = maxRate,
                    supports24BitOrHigher = hiBit,
                    supportsLosslessOutput = true,
                    losslessOutputSummary = "Wired Lossless Ready • $bitLabel / $rateLabel"
                )
            }
            else -> {
                val name = speakerDevice?.let { safeName(it, "Phone Speaker") } ?: "Phone Speaker"
                val maxRate = speakerDevice?.sampleRates?.maxOrNull()?.takeIf { it > 0 } ?: 48_000
                val hiBit = speakerDevice?.let { AudioQualityDetector.supports24BitOrHigher(it.encodings) } ?: false
                val rateLabel = "${maxRate / 1000} kHz"
                AudioOutputState(
                    routeType = AudioRouteType.PHONE_SPEAKER,
                    deviceName = name,
                    deviceKey = "speaker_default",
                    isExternalConnected = false,
                    availableRoutes = availableLabels.distinct().ifEmpty { listOf("Phone Speaker") },
                    suggestedEarphoneType = EarphoneType.PHONE_SPEAKER,
                    maxSampleRateHz = maxRate,
                    supports24BitOrHigher = hiBit,
                    supportsLosslessOutput = true,
                    losslessOutputSummary = "Internal DAC • $rateLabel${if (hiBit) " Hi-Res" else ""}"
                )
            }
        }
    }

    private fun safeName(device: AudioDeviceInfo, fallback: String): String {
        val raw = device.productName?.toString()?.trim().orEmpty()
        return if (raw.isBlank() || raw.equals(Build.MODEL, ignoreCase = true)) fallback else raw
    }

    private fun inferBluetoothEarphoneType(name: String): EarphoneType {
        val lower = name.lowercase()
        return when {
            lower.contains("wh-") || lower.contains("qc") || lower.contains("studio") ||
                lower.contains("headphone") || lower.contains("over") || lower.contains("max") ->
                EarphoneType.BT_ANC_HEADPHONES
            lower.contains("sport") || lower.contains("neck") || lower.contains("beats flex") ||
                lower.contains("bullets") ->
                EarphoneType.BT_NECKBAND_SPORT
            else -> EarphoneType.BT_TWS_EARBUDS
        }
    }
}
