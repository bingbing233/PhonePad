package com.abeing.phonepad.hid

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

/** HID 连接状态，UI 据此展示不同的提示。 */
sealed interface HidStatus {
    data object Idle : HidStatus
    data object Unsupported : HidStatus          // 系统 < Android 9 或无 BLE/BT 硬件
    data object PermissionDenied : HidStatus
    data object BluetoothOff : HidStatus
    data object Registering : HidStatus
    data object Registered : HidStatus           // 已注册，等待主机连接
    data class Connected(val deviceName: String) : HidStatus
    data object Error : HidStatus
}

/**
 * 把本机注册为蓝牙 HID 游戏手柄，并以固定频率向已连接主机发送报告。
 *
 * 使用要点：
 *  - 需要 BLUETOOTH_CONNECT 运行时权限（Android 12+）
 *  - registerApp 要求应用处于前台且屏幕点亮
 *  - 系统全局只允许一个 HID 应用注册，进程被杀后注册自动失效
 *  - 由主机（电脑）发起配对与连接，手机端注册后开启"可被发现"即可
 */
class BluetoothHidController(private val context: Context) {

    private val appContext = context.applicationContext
    private val adapter: BluetoothAdapter? by lazy {
        (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }

    private val scope = CoroutineScope(Dispatchers.Default + Job())
    private val callbackExecutor = Executors.newSingleThreadExecutor()

    private var hidDevice: BluetoothHidDevice? = null
    private var proxyAttached = false
    private var connectedDevice: BluetoothDevice? = null
    private var sendJob: Job? = null

    @Volatile
    private var currentState: GamepadState = GamepadState()

    private val _status = MutableStateFlow<HidStatus>(HidStatus.Idle)
    val status: StateFlow<HidStatus> = _status.asStateFlow()

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            if (profile != BluetoothProfile.HID_DEVICE || proxy !is BluetoothHidDevice) {
                _status.value = HidStatus.Error
                return
            }
            proxyAttached = true
            hidDevice = proxy
            registerHidApp(proxy)
        }

        override fun onServiceDisconnected(profile: Int) {
            proxyAttached = false
            hidDevice = null
            stopSending()
            if (_status.value !is HidStatus.Unsupported && _status.value !is HidStatus.PermissionDenied) {
                _status.value = HidStatus.Idle
            }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        @SuppressLint("MissingPermission")
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            if (registered) {
                _status.value = HidStatus.Registered
                pluggedDevice?.let { onDeviceConnected(it) }
            } else {
                stopSending()
                connectedDevice = null
                _status.value = HidStatus.Idle
            }
        }

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> device?.let { onDeviceConnected(it) }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    stopSending()
                    connectedDevice = null
                    _status.value = HidStatus.Registered
                }
            }
        }

        override fun onVirtualCableUnplug(device: BluetoothDevice?) {
            stopSending()
            connectedDevice = null
            _status.value = HidStatus.Registered
        }
    }

    /** 由 UI 在每次交互时调用，更新待发送的手柄状态。 */
    fun updateState(state: GamepadState) {
        currentState = state
    }

    /**
     * 前台时调用：申请代理并注册 HID App。可重复调用，内部会去重。
     */
    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun start() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || adapter == null) {
            _status.value = HidStatus.Unsupported
            return
        }
        if (!hasConnectPermission()) {
            _status.value = HidStatus.PermissionDenied
            return
        }
        if (adapter?.isEnabled != true) {
            _status.value = HidStatus.BluetoothOff
            return
        }
        if (proxyAttached) {
            // 代理已就绪，重新注册即可（系统会在退后台后自动注销）
            hidDevice?.let { registerHidApp(it) }
            return
        }
        _status.value = HidStatus.Registering
        val ok = adapter?.getProfileProxy(appContext, serviceListener, BluetoothProfile.HID_DEVICE) == true
        if (!ok) _status.value = HidStatus.Error
    }

    /** 主动注销（如退出手柄页面）。 */
    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun stop() {
        stopSending()
        connectedDevice = null
        if (hasConnectPermission()) {
            hidDevice?.unregisterApp()
        }
        _status.value = HidStatus.Idle
    }

    fun release() {
        stopSending()
        if (proxyAttached) {
            adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hidDevice)
            proxyAttached = false
            hidDevice = null
        }
        callbackExecutor.shutdown()
        scope.coroutineContext[Job]?.cancel()
    }

    private fun hasConnectPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    private fun registerHidApp(device: BluetoothHidDevice) {
        _status.value = HidStatus.Registering
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "PhonePad Gamepad",
            "Virtual Xbox-style game controller",
            "PhonePad",
            BluetoothHidDevice.SUBCLASS1_NONE,
            HidReportDescriptor.DESCRIPTOR
        )
        // Qos 传 null 由系统使用默认值（文档允许）
        val registered = device.registerApp(sdp, null, null, callbackExecutor, hidCallback)
        if (!registered) _status.value = HidStatus.Error
    }

    @SuppressLint("MissingPermission")
    private fun onDeviceConnected(device: BluetoothDevice) {
        connectedDevice = device
        val name = try {
            @Suppress("MissingPermission")
            device.name ?: "未知设备"
        } catch (e: SecurityException) {
            "已配对设备"
        }
        _status.value = HidStatus.Connected(name)
        startSending()
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    private fun startSending() {
        if (sendJob?.isActive == true) return
        sendJob = scope.launch {
            while (isActive) {
                val device = connectedDevice
                val hid = hidDevice
                if (device != null && hid != null && hasConnectPermission()) {
                    @Suppress("MissingPermission")
                    hid.sendReport(device, HidReportDescriptor.REPORT_ID, currentState.toReport())
                }
                delay(SEND_INTERVAL_MS)
            }
        }
    }

    private fun stopSending() {
        sendJob?.cancel()
        sendJob = null
    }

    companion object {
        private const val SEND_INTERVAL_MS = 16L // 约 60Hz
    }
}
