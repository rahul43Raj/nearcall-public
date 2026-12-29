package com.ankush.nearcall.core.calling

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.ankush.nearcall.core.model.AudioRoute
import com.ankush.nearcall.core.model.BluetoothAudioDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class BluetoothAudioRouter(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val _activeRoute = MutableStateFlow(AudioRoute.EARPIECE)
    val activeRoute: StateFlow<AudioRoute> = _activeRoute.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<BluetoothAudioDevice>>(emptyList())
    val pairedDevices: StateFlow<List<BluetoothAudioDevice>> = _pairedDevices.asStateFlow()

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshAudioDevices() {
        val devices = mutableListOf<BluetoothAudioDevice>()
        val commDevices = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audioManager.availableCommunicationDevices
        } else {
            emptyList()
        }

        val activeCommId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audioManager.communicationDevice?.id
        } else {
            null
        }

        commDevices.filter { isBluetoothOutputDevice(it.type) }.forEach { info ->
            val label = info.productName?.toString()?.ifBlank { "Bluetooth Audio" } ?: "Bluetooth Audio"
            devices.add(
                BluetoothAudioDevice(
                    id = "comm_${info.id}",
                    name = label,
                    addressMasked = maskAddress(info.address),
                    isConnected = true,
                    isActiveRoute = activeCommId == info.id,
                    deviceCategory = categoryForAudioDevice(info.type)
                )
            )
        }

        if (hasBluetoothPermission()) {
            val adapter = bluetoothManager?.adapter
            val connectedHeadsets = runCatching {
                bluetoothManager?.getConnectedDevices(BluetoothProfile.HEADSET).orEmpty()
            }.getOrDefault(emptyList()).map { it.address }.toSet()

            adapter?.bondedDevices.orEmpty()
                .filter { device ->
                    val major = device.bluetoothClass?.majorDeviceClass
                    major == BluetoothClass.Device.Major.AUDIO_VIDEO ||
                        connectedHeadsets.contains(device.address)
                }
                .forEach { btDevice ->
                    val label = btDevice.name?.ifBlank { "Paired Headset" } ?: "Paired Headset"
                    if (devices.none { it.name.equals(label, ignoreCase = true) }) {
                        val isConnected = connectedHeadsets.contains(btDevice.address)
                        devices.add(
                            BluetoothAudioDevice(
                                id = btDevice.address ?: label,
                                name = label,
                                addressMasked = maskAddress(btDevice.address),
                                isConnected = isConnected,
                                isActiveRoute = isConnected && _activeRoute.value == AudioRoute.BLUETOOTH,
                                deviceCategory = "Bluetooth Audio Accessory"
                            )
                        )
                    }
                }
        }

        _pairedDevices.value = devices
    }

    fun selectRoute(route: AudioRoute): Boolean {
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        return when (route) {
            AudioRoute.EARPIECE -> {
                routeToDeviceType(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE, speakerOn = false, scoOn = false)
                _activeRoute.value = AudioRoute.EARPIECE
                refreshAudioDevices()
                true
            }
            AudioRoute.SPEAKER -> {
                routeToDeviceType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, speakerOn = true, scoOn = false)
                _activeRoute.value = AudioRoute.SPEAKER
                refreshAudioDevices()
                true
            }
            AudioRoute.BLUETOOTH -> {
                val ok = routeToBluetooth()
                if (ok) {
                    _activeRoute.value = AudioRoute.BLUETOOTH
                }
                refreshAudioDevices()
                ok
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun routeToDeviceType(type: Int, speakerOn: Boolean, scoOn: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val target = audioManager.availableCommunicationDevices.firstOrNull { it.type == type }
            if (target != null) {
                audioManager.setCommunicationDevice(target)
                return
            }
            audioManager.clearCommunicationDevice()
        }
        if (!scoOn && audioManager.isBluetoothScoOn) {
            audioManager.stopBluetoothSco()
            audioManager.isBluetoothScoOn = false
        }
        audioManager.isSpeakerphoneOn = speakerOn
    }

    @Suppress("DEPRECATION")
    private fun routeToBluetooth(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val bt = audioManager.availableCommunicationDevices.firstOrNull { isBluetoothOutputDevice(it.type) }
            if (bt != null) {
                return audioManager.setCommunicationDevice(bt)
            }
        }
        return runCatching {
            audioManager.isSpeakerphoneOn = false
            audioManager.startBluetoothSco()
            audioManager.isBluetoothScoOn = true
            true
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    fun resetAfterCall() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                audioManager.stopBluetoothSco()
                audioManager.isBluetoothScoOn = false
                audioManager.isSpeakerphoneOn = false
            }
            audioManager.mode = AudioManager.MODE_NORMAL
        }
        _activeRoute.value = AudioRoute.EARPIECE
    }

    companion object {
        fun isBluetoothOutputDevice(type: Int): Boolean {
            return type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
        }

        fun categoryForAudioDevice(type: Int): String {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
            ) {
                "LE Audio Headset"
            } else {
                "Bluetooth Headset / Car Audio"
            }
        }

        fun maskAddress(address: String?): String {
            if (address.isNullOrBlank() || address.length < 5) return "Accessory"
            return "••:••:${address.takeLast(5)}"
        }
    }
}
