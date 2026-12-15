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
import android.util.Log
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
import kotlin.math.roundToInt

/** HID 设备形态：手柄 / 触控板（鼠标）/ 键盘。切换时注销当前注册并以新描述符重注册。 */
enum class HidMode { GAMEPAD, TOUCHPAD, KEYBOARD }

/** UI 侧的形态短名（注意：PPT 遥控复用键盘描述符，实际生效描述符以 [DescriptorInfo] 为准）。 */
val HidMode.displayName: String
    get() = when (this) {
        HidMode.GAMEPAD -> "手柄"
        HidMode.TOUCHPAD -> "触控板"
        HidMode.KEYBOARD -> "键盘"
    }

/**
 * 当前在蓝牙上真实生效的 HID 描述符信息。
 * 只在系统回调确认注册成功后更新，注销后清空——UI 显示它即等于显示
 * 电脑侧实际看到/正在使用的设备与报告格式。
 */
data class DescriptorInfo(
    val mode: HidMode,
    val sdpName: String,      // 主机蓝牙列表里看到的设备名，如 "PhonePad Gamepad"
    val descriptorSize: Int,  // 描述符字节数
    val reportId: Int,        // 报告 ID
    val reportSize: Int,      // 报告字节数
) {
    /** 紧凑展示：如 "手柄(Report 1 · 10B)"。 */
    val shortLabel: String
        get() = "${mode.displayName}(Report $reportId · ${reportSize}B)"
}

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

    // 由 onAppStatusChanged 回调维护，是判断是否已注册的唯一可信来源。
    @Volatile
    private var appRegistered = false
    // registerApp 请求是否已发出（含等待回调期间），用于防止重复注册。
    @Volatile
    private var registrationPending = false

    // 当前设备形态。注册时以该值为准选择描述符与 SDP 信息。
    private val _mode = MutableStateFlow(HidMode.GAMEPAD)
    val mode: StateFlow<HidMode> = _mode.asStateFlow()

    // 本次 registerApp 使用的描述符信息（发出注册请求时记录）。
    @Volatile
    private var pendingDescriptorInfo: DescriptorInfo? = null

    // 蓝牙上真实生效的描述符：仅在 onAppStatusChanged(registered=true) 后更新，
    // 注销/断开/停止时清空。UI 以它为准展示"电脑现在到底看到的是什么设备"。
    private val _activeDescriptor = MutableStateFlow<DescriptorInfo?>(null)
    val activeDescriptor: StateFlow<DescriptorInfo?> = _activeDescriptor.asStateFlow()

    // 模式切换：注销完成后（onAppStatusChanged registered=false）以此标志触发重注册。
    @Volatile
    private var switchPending = false

    // 注册看门狗：registerApp 之后系统的 onAppStatusChanged 回调可能永远不来
    //（部分机型在切换描述符重注册时会静默失败），若不清掉 registrationPending，
    // start() 的去重逻辑会拦掉所有重试，UI 将永远停在"注册中"。
    private var watchdogJob: Job? = null
    private var registerAttempts = 0

    /** 本次进程内是否成功注册过（用于判断是否还需要弹「可被发现」窗）。 */
    var hasRegisteredBefore = false
        private set

    // ---- 触控板（鼠标）输入累积 ----
    private val mouseLock = Any()
    private var mouseLeft = false
    private var mouseRight = false
    private var mousePendingDx = 0f
    private var mousePendingDy = 0f
    private var mousePendingWheel = 0f

    /** 触控板：设置左右键按下状态。 */
    fun setMouseButtons(left: Boolean, right: Boolean) {
        synchronized(mouseLock) {
            mouseLeft = left
            mouseRight = right
        }
    }

    /** 触控板：累积光标位移（像素 × 灵敏度）。 */
    fun addMouseDelta(dx: Float, dy: Float) {
        synchronized(mouseLock) {
            mousePendingDx += dx
            mousePendingDy += dy
        }
    }

    /** 触控板：累积滚轮增量（正值=向上滚）。 */
    fun addMouseWheel(delta: Float) {
        synchronized(mouseLock) {
            mousePendingWheel += delta
        }
    }

    // 上一次成功发出的鼠标报告。null 表示需要强制发送（刚重连/刚切换模式）。
    // 仅在发送协程内读写，无需加锁。
    private var lastSentMouseState: MouseState? = null

    /** 取走并清零累积的鼠标输入，保留小数余量到下一帧。 */
    private fun takeMouseReport(): MouseState {
        synchronized(mouseLock) {
            val dx = mousePendingDx.roundToInt().coerceIn(-127, 127)
            val dy = mousePendingDy.roundToInt().coerceIn(-127, 127)
            val wheel = mousePendingWheel.roundToInt().coerceIn(-127, 127)
            mousePendingDx -= dx
            mousePendingDy -= dy
            mousePendingWheel -= wheel
            return MouseState(
                left = mouseLeft,
                right = mouseRight,
                dx = dx,
                dy = dy,
                wheel = wheel,
            )
        }
    }

    // ---- 键盘输入：事件队列（按下/抬起各为一个完整报告状态） ----
    private val kbLock = Any()
    private val kbQueue = ArrayDeque<KeyboardState>()

    /**
     * 键盘：发送一次完整的键盘事件序列。
     * downState 为按下时的状态（含修饰键与按下的键码），upState 为抬起后的状态
     * （通常保留仍被长按的修饰键、清空键码）。
     */
    fun sendKeyboardEvent(downState: KeyboardState, upState: KeyboardState) {
        synchronized(kbLock) {
            kbQueue.addLast(downState)
            kbQueue.addLast(upState)
        }
    }

    /** 键盘：长按型按键（Ctrl/Shift/Alt/Win）按下/抬起时更新修饰键状态。 */
    fun sendKeyboardModifiers(modifiers: Int) {
        synchronized(kbLock) {
            kbQueue.addLast(KeyboardState(modifiers))
        }
    }

    private fun pollKeyboard(): KeyboardState? {
        synchronized(kbLock) {
            return if (kbQueue.isEmpty()) null else kbQueue.removeFirst()
        }
    }

    private fun clearKeyboardQueue() {
        synchronized(kbLock) {
            kbQueue.clear()
        }
    }

    @Volatile
    private var currentState: GamepadState = GamepadState()

    private val _status = MutableStateFlow<HidStatus>(HidStatus.Idle)
    val status: StateFlow<HidStatus> = _status.asStateFlow()

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        @RequiresApi(Build.VERSION_CODES.P)
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            Log.w(TAG, "onServiceConnected: profile=$profile, proxy=${proxy?.javaClass?.simpleName}")
            if (profile != BluetoothProfile.HID_DEVICE || proxy !is BluetoothHidDevice) {
                Log.e(TAG, "onServiceConnected: 不是 HID_DEVICE proxy，profile=$profile")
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
            appRegistered = false
            registrationPending = false
            _activeDescriptor.value = null
            stopSending()
            if (_status.value !is HidStatus.Unsupported && _status.value !is HidStatus.PermissionDenied) {
                _status.value = HidStatus.Idle
            }
        }
    }

    private val hidCallback = @RequiresApi(Build.VERSION_CODES.P)
    object : BluetoothHidDevice.Callback() {
        @SuppressLint("MissingPermission")
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            Log.w(TAG, "onAppStatusChanged: registered=$registered, device=$pluggedDevice")
            appRegistered = registered
            registrationPending = false
            watchdogJob?.cancel()
            if (registered) {
                registerAttempts = 0
                hasRegisteredBefore = true
                // 注册确认：此刻蓝牙上生效的就是本次请求的描述符
                _activeDescriptor.value = pendingDescriptorInfo
                Log.w(TAG, "onAppStatusChanged: 描述符生效 ${_activeDescriptor.value?.shortLabel}")
                _status.value = HidStatus.Registered
                pluggedDevice?.let { onDeviceConnected(it) }
            } else {
                stopSending()
                connectedDevice = null
                _activeDescriptor.value = null
                if (switchPending) {
                    // 模式切换：注销完成。先稍等协议栈清理旧 SDP 记录，
                    // 立即重注册在部分机型上会被静默吞掉（回调永不来）。
                    Log.w(TAG, "onAppStatusChanged: 模式切换注销完成，延时重注册 mode=${_mode.value}")
                    switchPending = false
                    appRegistered = false
                    registrationPending = false
                    scope.launch {
                        delay(SWITCH_REREGISTER_DELAY_MS)
                        hidDevice?.let { registerHidApp(it) }
                    }
                } else {
                    _status.value = HidStatus.Idle
                }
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
     * 切换设备形态（手柄 ↔ 触控板）。
     * 若当前已注册，先注销；系统回调 registered=false 后自动以新描述符重注册。
     * 注意：描述符变化后部分主机需要重新配对才能恢复连接。
     */
    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun switchMode(newMode: HidMode) {
        if (newMode == _mode.value) return
        Log.w(TAG, "switchMode: ${_mode.value} -> $newMode")
        _mode.value = newMode
        stopSending()
        connectedDevice = null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val hid = hidDevice ?: return
        if (!hasConnectPermission()) {
            _status.value = HidStatus.PermissionDenied
            return
        }
        if (appRegistered || registrationPending) {
            // 已注册或注册请求进行中：都先注销。
            // 注册中切换尤其重要：否则回调到来时仍以旧模式的描述符注册，
            // 导致 UI 显示触控板、实际注册的却是手柄。
            switchPending = true
            registrationPending = false
            appRegistered = false
            try {
                @Suppress("MissingPermission")
                hid.unregisterApp()
            } catch (e: Exception) {
                Log.w(TAG, "switchMode: unregisterApp 异常（可能尚未注册成功），等待看门狗兜底", e)
            }
        } else if (!registrationPending) {
            // 未注册（如刚切回前台）：直接以新模式注册
            registerHidApp(hid)
        }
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
        // 去重核心：已经注册成功、注册请求进行中、或模式切换注销进行中，都不要再发起，
        // 否则第二次 registerApp 会打断第一次的注册/切换流程。
        if (appRegistered || registrationPending || switchPending) {
            Log.w(TAG, "start: 注册或切换进行中，跳过 (registered=$appRegistered, pending=$registrationPending, switch=$switchPending)")
            return
        }
        if (proxyAttached) {
            // 代理已就绪，直接注册
            hidDevice?.let { registerHidApp(it) }
            return
        }
        _status.value = HidStatus.Registering
        val ok = adapter?.getProfileProxy(appContext, serviceListener, BluetoothProfile.HID_DEVICE) == true
        if (!ok) _status.value = HidStatus.Error
    }

    /**
     * 主动断开与当前主机的 HID 连接（虚拟电缆由主机侧断开）。
     * 断开后配对仍在，部分主机会自动重连；注册保持，无需重新注册。
     */
    @SuppressLint("MissingPermission")
    fun disconnect() {
        val device = connectedDevice ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return
        try {
            hidDevice?.disconnect(device)
            Log.w(TAG, "disconnect: 请求断开 $device")
        } catch (e: Exception) {
            Log.w(TAG, "disconnect 失败", e)
        }
    }

    /** 主动注销（如退出手柄页面）。 */
    @RequiresApi(Build.VERSION_CODES.P)
    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun stop() {
        stopSending()
        watchdogJob?.cancel()
        connectedDevice = null
        appRegistered = false
        registrationPending = false
        switchPending = false
        registerAttempts = 0
        _activeDescriptor.value = null
        if (hasConnectPermission()) {
            hidDevice?.unregisterApp()
        }
        _status.value = HidStatus.Idle
    }

    fun release() {
        stopSending()
        watchdogJob?.cancel()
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
        if (appRegistered || registrationPending) {
            Log.w(TAG, "registerHidApp: 已注册或注册中，跳过")
            return
        }
        _status.value = HidStatus.Registering
        registrationPending = true
        val isTouchpad = _mode.value == HidMode.TOUCHPAD
        val isKeyboard = _mode.value == HidMode.KEYBOARD
        val descriptor = when (_mode.value) {
            HidMode.TOUCHPAD -> HidMouseDescriptor.DESCRIPTOR
            HidMode.KEYBOARD -> HidKeyboardDescriptor.DESCRIPTOR
            else -> HidReportDescriptor.DESCRIPTOR
        }
        val sdpName = when (_mode.value) {
            HidMode.TOUCHPAD -> "PhonePad Touchpad"
            HidMode.KEYBOARD -> "PhonePad Keyboard"
            else -> "PhonePad Gamepad"
        }
        val reportId = when (_mode.value) {
            HidMode.TOUCHPAD -> HidMouseDescriptor.REPORT_ID
            HidMode.KEYBOARD -> HidKeyboardDescriptor.REPORT_ID
            else -> HidReportDescriptor.REPORT_ID
        }
        val reportSize = when (_mode.value) {
            HidMode.TOUCHPAD -> HidMouseDescriptor.REPORT_SIZE
            HidMode.KEYBOARD -> HidKeyboardDescriptor.REPORT_SIZE
            else -> HidReportDescriptor.REPORT_SIZE
        }
        pendingDescriptorInfo = DescriptorInfo(
            mode = _mode.value,
            sdpName = sdpName,
            descriptorSize = descriptor.size,
            reportId = reportId,
            reportSize = reportSize,
        )
        val sdp = BluetoothHidDeviceAppSdpSettings(
            sdpName,
            when (_mode.value) {
                HidMode.TOUCHPAD -> "Virtual Bluetooth touchpad (mouse)"
                HidMode.KEYBOARD -> "Virtual Bluetooth keyboard"
                else -> "Virtual Xbox-style game controller"
            },
            "PhonePad",
            when (_mode.value) {
                HidMode.TOUCHPAD -> BluetoothHidDevice.SUBCLASS1_MOUSE
                HidMode.KEYBOARD -> BluetoothHidDevice.SUBCLASS1_KEYBOARD
                else -> BluetoothHidDevice.SUBCLASS1_NONE
            },
            descriptor
        )
        // Qos 传 null 由系统使用默认值（文档允许）
        val accepted = try {
            device.registerApp(sdp, null, null, callbackExecutor, hidCallback)
        } catch (e: SecurityException) {
            Log.e(TAG, "registerApp 抛出 SecurityException", e)
            registrationPending = false
            _status.value = HidStatus.PermissionDenied
            return
        }
        Log.w(TAG, "registerApp accepted=$accepted, mode=${_mode.value}, descriptorSize=${descriptor.size}")
        // 关键：AOSP 文档明确说明注册成功与否由 onAppStatusChanged 回调决定，
        // 与该方法返回值无关。返回 false 时不能立即判 Error，否则会覆盖掉
        // 紧随其后的 registered=true 回调所设置的正确状态。这里保持 Registering，
        // 由回调来落地最终状态；若系统始终不回调，退后台再回前台会重新尝试。
        if (!accepted) {
            Log.w(TAG, "registerApp 返回 false，等待 onAppStatusChanged 回调确认最终状态")
        }
        armRegisterWatchdog()
    }

    /**
     * 注册看门狗：超时未收到 onAppStatusChanged(registered=true) 则重试，
     * 重试次数用尽判定失败。没有它，部分机型切换描述符重注册时系统回调
     * 永远不来，registrationPending 卡死为 true，UI 会永远停在"注册中"。
     */
    private fun armRegisterWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            delay(REGISTER_TIMEOUT_MS)
            if (!registrationPending && !switchPending) return@launch
            registerAttempts++
            Log.w(TAG, "注册超时无回调，重试第 $registerAttempts 次 (pending=$registrationPending, switch=$switchPending)")
            if (registerAttempts >= MAX_REGISTER_ATTEMPTS) {
                registrationPending = false
                switchPending = false
                _status.value = HidStatus.Error
                return@launch
            }
            registrationPending = false
            // 先清掉可能残留的半注册状态，再以当前 mode 的描述符重试
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && hasConnectPermission()) {
                try {
                    @Suppress("MissingPermission")
                    hidDevice?.unregisterApp()
                } catch (_: Exception) {
                }
            }
            delay(SWITCH_REREGISTER_DELAY_MS)
            switchPending = false
            hidDevice?.let { registerHidApp(it) }
        }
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
                    when (_mode.value) {
                        HidMode.GAMEPAD -> {
                            hid.sendReport(
                                device,
                                HidReportDescriptor.REPORT_ID,
                                currentState.toReport()
                            )
                            delay(GAMEPAD_SEND_INTERVAL_MS)
                        }
                        HidMode.TOUCHPAD -> {
                            // 事件驱动发送：位移/滚轮/按键任一变化立即上报，
                            // 光标跟手性远好于固定 60Hz 轮询；无变化进入低频待机。
                            // lastSentMouseState 为 null（刚重连/切模式）时强制发一次，
                            // 让主机拿到当前真实状态。
                            val state = takeMouseReport()
                            if (state != lastSentMouseState) {
                                val ok = hid.sendReport(
                                    device,
                                    HidMouseDescriptor.REPORT_ID,
                                    state.toReport()
                                )
                                if (ok) lastSentMouseState = state
                                else Log.w(TAG, "sendReport(mouse) 失败：主机可能已断开或协议栈异常")
                                delay(MOUSE_ACTIVE_DELAY_MS)
                            } else {
                                delay(MOUSE_IDLE_DELAY_MS)
                            }
                        }
                        HidMode.KEYBOARD -> {
                            // 事件驱动：UI 入队「按下→抬起」事件序列，逐个发送；
                            // 队列空则低频待机。发送失败丢弃该帧即可（下一事件自愈）。
                            val state = pollKeyboard()
                            if (state != null) {
                                val ok = hid.sendReport(
                                    device,
                                    HidKeyboardDescriptor.REPORT_ID,
                                    state.toReport()
                                )
                                Log.d(
                                    TAG,
                                    "kb report: mods=0x${state.modifiers.toString(16)}, " +
                                        "keys=${state.keys.joinToString(",") { "0x${it.toString(16)}" }}, ok=$ok"
                                )
                                if (!ok) Log.w(TAG, "sendReport(keyboard) 失败：主机可能已断开或协议栈异常")
                                delay(KEY_ACTIVE_DELAY_MS)
                            } else {
                                delay(KEY_IDLE_DELAY_MS)
                            }
                        }
                    }
                } else {
                    delay(GAMEPAD_SEND_INTERVAL_MS)
                }
            }
        }
    }

    private fun stopSending() {
        sendJob?.cancel()
        sendJob = null
        // 断连/切模式后主机侧状态未知，下次连接强制先发一份当前状态
        lastSentMouseState = null
        // 清掉残留的键盘事件队列，避免重连后把旧按键倾倒给主机
        clearKeyboardQueue()
    }

    companion object {
        private const val TAG = "PhonePadHid"

        /** 手柄模式固定发送间隔（约 60Hz）。 */
        private const val GAMEPAD_SEND_INTERVAL_MS = 16L

        /** 鼠标模式有变化时的发送间隔（事件驱动，上限约 250Hz，实际由手势事件频率决定）。 */
        private const val MOUSE_ACTIVE_DELAY_MS = 4L

        /** 鼠标模式无变化时的待机轮询间隔。 */
        private const val MOUSE_IDLE_DELAY_MS = 15L

        /** 键盘模式有事件时的发送间隔（事件驱动，节流防刷爆蓝牙通道）。 */
        private const val KEY_ACTIVE_DELAY_MS = 4L

        /** 键盘模式队列空时的待机轮询间隔。 */
        private const val KEY_IDLE_DELAY_MS = 20L

        /** 注册看门狗超时：超过该时间未收到系统回调即判定本次注册无响应。 */
        private const val REGISTER_TIMEOUT_MS = 6_000L

        /** 注销后延迟重注册的间隔：给协议栈时间清理旧 SDP 记录。 */
        private const val SWITCH_REREGISTER_DELAY_MS = 500L

        /** 看门狗最大重试次数（含首次），超过后置为 Error。 */
        private const val MAX_REGISTER_ATTEMPTS = 3
    }
}
