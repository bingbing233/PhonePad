package com.abeing.phonepad.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.HidStatus

/**
 * 主页：选择进入手柄或触控板页面。
 * 点击卡片即切换 HID 设备形态并导航；蓝牙授权/启动逻辑在主页也可直接操作。
 */
@Composable
fun HomeScreen(
    controller: BluetoothHidController,
    onStartGamepad: () -> Unit,
    onStartTouchpad: () -> Unit,
) {
    val hidStatus by controller.status.collectAsState(initial = HidStatus.Idle)
    val startHid = rememberHidStartAction(controller)

    val connected = hidStatus is HidStatus.Connected
    val statusText = when (val s = hidStatus) {
        is HidStatus.Connected -> "已连接：${s.deviceName}"
        HidStatus.Registered -> "已注册 · 请在电脑蓝牙设置中搜索本机配对"
        HidStatus.Registering -> "正在注册…"
        HidStatus.BluetoothOff -> "蓝牙未开启"
        HidStatus.PermissionDenied -> "缺少蓝牙权限，点击下方按钮授权"
        HidStatus.Unsupported -> "设备不支持蓝牙 HID（需 Android 9+）"
        HidStatus.Error -> "注册失败，请重试"
        HidStatus.Idle -> "尚未启动"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0D1012), Color(0xFF161A1D), Color(0xFF0D1012))
                )
            )
    ) {
        // 顶部 Xbox 绿环境光
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(XboxGreen.copy(alpha = 0.18f), Color.Transparent)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "PhonePad",
                color = XboxGreenLite,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            StatusBanner(text = statusText, connected = connected)

            if (!connected) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { startHid() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = XboxGreen,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text("启动 / 授权蓝牙")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ModeCard(
                    title = "游戏手柄",
                    subtitle = "Xbox 布局 · 摇杆 / 十字键 / 扳机",
                    glyph = "🎮",
                    modifier = Modifier.weight(1f),
                    onClick = onStartGamepad
                )
                ModeCard(
                    title = "触控板",
                    subtitle = "光标 / 滚轮 / 左右键 / 拖拽",
                    glyph = "🖱",
                    modifier = Modifier.weight(1f),
                    onClick = onStartTouchpad
                )
            }
        }
    }
}

/** 主页模式卡片：深灰立体卡 + Xbox 绿描边，点击进入对应页面。 */
@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    glyph: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .shadow(10.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF23282C), Color(0xFF15181B))))
            .border(1.dp, XboxGreenLite.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            .pointerInput(Unit) { detectTapGestures { onClick() } }
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = glyph, fontSize = 44.sp)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                color = Color(0xFF9AA29D),
                fontSize = 12.sp
            )
        }
    }
}

/**
 * 共享的「授权 + 可被发现 + 启动 HID」动作。
 *  - Android 12+：先请求 BLUETOOTH_CONNECT/SCAN，授权后弹系统「可被发现」
 *  - Android 11 及以下：直接弹「可被发现」
 *  - 可被发现只影响电脑搜索到手机，注册 HID 仍在前台完成
 */
@Composable
internal fun rememberHidStartAction(controller: BluetoothHidController): () -> Unit {
    val context = LocalContext.current

    val discoverableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val duration = result.resultCode
        if (duration > 0) {
            Toast.makeText(context, "可被发现 $duration 秒 · 请在电脑上搜索手机蓝牙名", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(context, "未开启可被发现，电脑可能搜不到手机", Toast.LENGTH_LONG).show()
        }
        controller.start()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE)
                    as? android.bluetooth.BluetoothManager)?.adapter
            if (adapter?.isEnabled == true) {
                discoverableLauncher.launch(
                    Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                        putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
                    }
                )
            } else {
                Toast.makeText(context, "请先开启手机蓝牙", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "需要蓝牙权限才能模拟外设", Toast.LENGTH_SHORT).show()
        }
    }

    return {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE)
                as? android.bluetooth.BluetoothManager)?.adapter
        when {
            adapter?.isEnabled != true ->
                Toast.makeText(context, "请先开启手机蓝牙", Toast.LENGTH_SHORT).show()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_SCAN
                    )
                )
            else ->
                discoverableLauncher.launch(
                    Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                        putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
                    }
                )
        }
    }
}
