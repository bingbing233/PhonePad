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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.HidMode
import com.abeing.phonepad.ui.GamepadScreen
import com.abeing.phonepad.ui.HomeScreen
import com.abeing.phonepad.ui.TouchpadScreen
import com.abeing.phonepad.ui.theme.PhonePadTheme

/** 页面路由：主页选形态，点击后进入对应页面。 */
private enum class PhoneScreen { HOME, GAMEPAD, TOUCHPAD }

class MainActivity : ComponentActivity() {

    private lateinit var controller: BluetoothHidController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        controller = BluetoothHidController(this)

        // 注册放在 onResume：它一定在 onCreate 之后执行，避免 onCreate + onResume
        // 各调一次 start() 造成重复注册。权限由主页/手柄页申请，授权后 onResume 会重新触发。

        setContent {
            PhonePadTheme {
                var screen by remember { mutableStateOf(PhoneScreen.HOME) }
                when (screen) {
                    PhoneScreen.HOME -> HomeScreen(
                        controller,
                        onStartGamepad = {
                            controller.switchMode(HidMode.GAMEPAD)
                            screen = PhoneScreen.GAMEPAD
                        },
                        onStartTouchpad = {
                            controller.switchMode(HidMode.TOUCHPAD)
                            screen = PhoneScreen.TOUCHPAD
                        }
                    )
                    PhoneScreen.GAMEPAD -> GamepadScreen(
                        controller,
                        onBackToHome = { screen = PhoneScreen.HOME }
                    )
                    PhoneScreen.TOUCHPAD -> TouchpadScreen(
                        controller,
                        onBackToHome = { screen = PhoneScreen.HOME }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 系统会在应用退到后台后自动注销 HID，回到前台需重新注册
        if (::controller.isInitialized && hasBluetoothPermission()) {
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
