package com.lokamusic.player.audio

import android.content.Context
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import com.lokamusic.player.model.ActiveAudioOutputInfo
import com.lokamusic.player.model.AppSettings
import com.lokamusic.player.model.AudioOutputMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AudioEngineController {

    private val _activeOutputInfo = MutableStateFlow(
        ActiveAudioOutputInfo(
            isFfmpegAvailable = safeIsFfmpegAvailable()
        )
    )
    val activeOutputInfo: StateFlow<ActiveAudioOutputInfo> = _activeOutputInfo.asStateFlow()

    @Volatile
    private var settingsChangeListener: ((rebuildEngine: Boolean) -> Unit)? = null

    fun registerServiceListener(listener: (rebuildEngine: Boolean) -> Unit) {
        settingsChangeListener = listener
    }

    fun unregisterServiceListener() {
        settingsChangeListener = null
    }

    fun notifySettingsChanged(rebuildEngine: Boolean) {
        settingsChangeListener?.invoke(rebuildEngine)
    }

    @OptIn(UnstableApi::class)
    fun safeIsFfmpegAvailable(): Boolean {
        return try {
            FfmpegLibrary.isAvailable()
        } catch (_: Throwable) {
            false
        }
    }

    fun refreshDeviceInfo(context: Context, settings: AppSettings) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val devices = try {
            am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        } catch (_: Throwable) {
            emptyArray()
        }

        val activeDevice = pickPrimaryOutputDevice(devices)
        val deviceName = activeDevice?.productName?.toString()?.takeIf { it.isNotBlank() }
            ?: deviceTypeLabel(activeDevice?.type)
        val typeLabel = deviceTypeLabel(activeDevice?.type)
        val sampleRates = activeDevice?.sampleRates
            ?.filter { it > 0 }
            ?.distinct()
            ?.sorted()
            ?: emptyList()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && activeDevice != null) {
            applyUsbBitPerfectIfSupported(am, activeDevice, settings)
        }

        _activeOutputInfo.value = _activeOutputInfo.value.copy(
            deviceName = deviceName,
            deviceTypeLabel = typeLabel,
            supportedSampleRatesHz = sampleRates,
            isFfmpegAvailable = safeIsFfmpegAvailable()
        )
    }

    @OptIn(UnstableApi::class)
    fun updateAudioTrackState(
        sampleRateHz: Int,
        encoding: Int,
        channelConfig: Int,
        offload: Boolean
    ) {
        val channels = Integer.bitCount(channelConfig).takeIf { it > 0 }
        _activeOutputInfo.value = _activeOutputInfo.value.copy(
            activeSampleRateHz = sampleRateHz.takeIf { it > 0 },
            activeEncodingLabel = formatPcmEncoding(encoding),
            activeChannels = channels,
            isOffloadActive = offload
        )
    }

    fun updateActiveDecoder(decoderName: String?) {
        _activeOutputInfo.value = _activeOutputInfo.value.copy(
            activeDecoderName = decoderName?.takeIf { it.isNotBlank() }
        )
    }

    fun resetPlaybackStreamState() {
        _activeOutputInfo.value = _activeOutputInfo.value.copy(
            activeSampleRateHz = null,
            activeEncodingLabel = null,
            activeChannels = null,
            isOffloadActive = false,
            activeDecoderName = null
        )
    }

    private fun pickPrimaryOutputDevice(devices: Array<AudioDeviceInfo>): AudioDeviceInfo? {
        if (devices.isEmpty()) return null
        val priority = listOf(
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_HDMI,
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        )
        for (type in priority) {
            devices.firstOrNull { it.type == type }?.let { return it }
        }
        return devices.firstOrNull()
    }

    private fun deviceTypeLabel(type: Int?): String {
        return when (type) {
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB DAC / Audio"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Headset Kabel"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET -> "Bluetooth Audio"
            AudioDeviceInfo.TYPE_HDMI -> "HDMI / Display"
            else -> "Speaker Perangkat"
        }
    }

    private fun formatPcmEncoding(encoding: Int): String {
        return when (encoding) {
            C.ENCODING_PCM_8BIT -> "8-bit PCM"
            C.ENCODING_PCM_16BIT -> "16-bit PCM"
            C.ENCODING_PCM_24BIT, AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24-bit PCM"
            C.ENCODING_PCM_32BIT -> "32-bit PCM"
            C.ENCODING_PCM_FLOAT -> "32-bit Float"
            AudioFormat.ENCODING_MP3 -> "MP3 Offload"
            AudioFormat.ENCODING_AAC_LC, AudioFormat.ENCODING_AAC_HE_V1, AudioFormat.ENCODING_AAC_HE_V2 -> "AAC Offload"
            AudioFormat.ENCODING_OPUS -> "Opus Offload"
            else -> "PCM / Compressed"
        }
    }

    private fun applyUsbBitPerfectIfSupported(
        am: AudioManager,
        device: AudioDeviceInfo,
        settings: AppSettings
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val isUsb = device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            device.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        if (!isUsb) return

        val mediaAttrs = PlatformAudioAttributes.Builder()
            .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
            .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        try {
            if (settings.bitPerfectUsbDac && settings.audioOutputMode == AudioOutputMode.HI_RES_AUTO) {
                val supported = am.getSupportedMixerAttributes(device)
                val bitPerfect = supported.firstOrNull {
                    it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
                }
                if (bitPerfect != null) {
                    am.setPreferredMixerAttributes(mediaAttrs, device, bitPerfect)
                }
            } else {
                am.clearPreferredMixerAttributes(mediaAttrs, device)
            }
        } catch (_: Throwable) {
        }
    }
}
