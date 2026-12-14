package com.abeing.phonepad

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.ui.GamepadScreen
import com.abeing.phonepad.ui.theme.PhonePadTheme

class MainActivity : ComponentActivity() {

    private lateinit var controller: BluetoothHidController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        controller = BluetoothHidController(this)

        // 前台即尝试注册；权限在 GamepadScreen 中申请，授权后会再次触发 start
        if (hasBluetoothPermission()) {
            controller.start()
        }

        setContent {
            PhonePadTheme {
                GamepadScreen(controller)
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
