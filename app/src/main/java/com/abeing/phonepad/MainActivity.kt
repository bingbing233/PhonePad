package com.abeing.phonepad

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.HidMode
import com.abeing.phonepad.ui.GamepadScreen
import com.abeing.phonepad.ui.TouchpadScreen
import com.abeing.phonepad.ui.theme.PhonePadTheme

class MainActivity : ComponentActivity() {

    private lateinit var controller: BluetoothHidController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        controller = BluetoothHidController(this)

        // 注册放在 onResume：它一定在 onCreate 之后执行，避免 onCreate + onResume
        // 各调一次 start() 造成重复注册。权限由 GamepadScreen 申请，授权后 onResume 会重新触发。

        setContent {
            PhonePadTheme {
                // 按 HID 设备形态路由：手柄 / 触控板
                val mode by controller.mode.collectAsState()
                when (mode) {
                    HidMode.GAMEPAD -> GamepadScreen(
                        controller,
                        onOpenTouchpad = { controller.switchMode(HidMode.TOUCHPAD) }
                    )
                    HidMode.TOUCHPAD -> TouchpadScreen(
                        controller,
                        onBackToGamepad = { controller.switchMode(HidMode.GAMEPAD) }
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
