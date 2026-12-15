package com.abeing.phonepad

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.HidMode
import com.abeing.phonepad.ui.GamepadScreen
import com.abeing.phonepad.ui.HomeScreen
import com.abeing.phonepad.ui.KeyboardScreen
import com.abeing.phonepad.ui.PadMode
import com.abeing.phonepad.ui.PresenterScreen
import com.abeing.phonepad.ui.TouchpadScreen
import com.abeing.phonepad.ui.theme.PhonePadTheme

/** 页面路由：主页选形态，点击后进入对应页面。PPT 遥控与键盘共用 KEYBOARD 形态。 */
private enum class PhoneScreen { HOME, GAMEPAD, TOUCHPAD, KEYBOARD, PRESENTER }

class MainActivity : ComponentActivity() {

    private lateinit var controller: BluetoothHidController

    // 页面状态提升到 Activity 级：onResume 需要据此判断是否恢复 HID 注册
    private var screen by mutableStateOf(PhoneScreen.HOME)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        controller = BluetoothHidController(this)

        setContent {
            PhonePadTheme {
                // 主页只做展示，不自动连接蓝牙；选中模式后才注册对应形态。
                // 主页卡片：仅导航，授权与注册由 HomeScreen 的 startHid(mode) 完成。
                when (screen) {
                    PhoneScreen.HOME -> HomeScreen(
                        controller,
                        onStartGamepad = { screen = PhoneScreen.GAMEPAD },
                        onStartTouchpad = { screen = PhoneScreen.TOUCHPAD },
                        onStartKeyboard = { screen = PhoneScreen.KEYBOARD },
                        onStartPresenter = { screen = PhoneScreen.PRESENTER },
                        onNavigate = ::navigateTo
                    )
                    PhoneScreen.GAMEPAD -> GamepadScreen(
                        controller,
                        onBackToHome = { screen = PhoneScreen.HOME },
                        onNavigate = ::navigateTo
                    )
                    PhoneScreen.TOUCHPAD -> TouchpadScreen(
                        controller,
                        onBackToHome = { screen = PhoneScreen.HOME },
                        onNavigate = ::navigateTo
                    )
                    PhoneScreen.KEYBOARD -> KeyboardScreen(
                        controller,
                        onBackToHome = { screen = PhoneScreen.HOME },
                        onNavigate = ::navigateTo
                    )
                    PhoneScreen.PRESENTER -> PresenterScreen(
                        controller,
                        onBackToKeyboard = { screen = PhoneScreen.KEYBOARD },
                        onNavigate = ::navigateTo
                    )
                }
            }
        }
    }

    /**
     * 4 形态切换条统一入口：PPT 遥控复用 KEYBOARD 描述符，
     * 只有描述符会变化的切换才走 switchTo（重新注册），并已由顶栏弹过重新配对预警。
     */
    private fun navigateTo(mode: PadMode) {
        when (mode) {
            PadMode.GAMEPAD -> switchTo(HidMode.GAMEPAD)
            PadMode.TOUCHPAD -> switchTo(HidMode.TOUCHPAD)
            PadMode.KEYBOARD -> switchTo(HidMode.KEYBOARD)
            PadMode.PRESENTER -> {
                if (controller.mode.value != HidMode.KEYBOARD) switchTo(HidMode.KEYBOARD)
                else controller.start()
                screen = PhoneScreen.PRESENTER
            }
        }
    }

    /** 形态描述符切换：switchMode + start + 跳转目标页（此时代码已授权）。 */
    private fun switchTo(mode: HidMode) {
        controller.switchMode(mode)
        controller.start()
        screen = when (mode) {
            HidMode.GAMEPAD -> PhoneScreen.GAMEPAD
            HidMode.TOUCHPAD -> PhoneScreen.TOUCHPAD
            HidMode.KEYBOARD -> PhoneScreen.KEYBOARD
        }
    }

    override fun onResume() {
        super.onResume()
        // 仅当用户已进入某个模式页时才恢复注册：主页（含首次打开）不自动连接蓝牙。
        // 系统会在应用退到后台后自动注销 HID，回到模式页时在这里重新注册。
        if (::controller.isInitialized && hasBluetoothPermission() && screen != PhoneScreen.HOME) {
            controller.start()
        }
    }

    override fun onDestroy() {
        if (::controller.isInitialized) {
            controller.release()
        }
        super.onDestroy()
    }

    private fun hasBluetoothPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
}
