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
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.HidMode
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
    onStartKeyboard: () -> Unit,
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
                    onClick = { startHid(null) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = XboxGreen,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text("启动 / 授权蓝牙")
                }
            } else {
                // 已连接：显示主动断开按钮（注册保持，断开后主机重连无需重新注册）
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { controller.disconnect() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color(0xFFE5484D)
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.border(
                        1.dp,
                        Color(0xFFE5484D).copy(alpha = 0.6f),
                        RoundedCornerShape(24.dp)
                    )
                ) {
                    Text("断开连接")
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
                    onClick = {
                        onStartGamepad()
                        startHid(HidMode.GAMEPAD)
                    }
                )
                ModeCard(
                    title = "触控板",
                    subtitle = "光标 / 滚轮 / 左右键 / 拖拽",
                    glyph = "🖱",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onStartTouchpad()
                        startHid(HidMode.TOUCHPAD)
                    }
                )
                ModeCard(
                    title = "键盘",
                    subtitle = "打字 / 方向键 / 组合键",
                    glyph = "⌨️",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onStartKeyboard()
                        startHid(HidMode.KEYBOARD)
                    }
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
 * 三形态快速切换条：手柄 / 触控板 / 键盘。
 * 各模式页顶栏使用，点击非当前形态直接切换（switchMode + 导航），无需回主页。
 */
@Composable
internal fun ModeSwitcher(
    current: HidMode,
    onSelect: (HidMode) -> Unit,
) {
    data class Item(val mode: HidMode, val glyph: String, val label: String)
    val items = listOf(
        Item(HidMode.GAMEPAD, "🎮", "手柄"),
        Item(HidMode.TOUCHPAD, "🖱", "触控板"),
        Item(HidMode.KEYBOARD, "⌨️", "键盘"),
    )
    Row(
        modifier = Modifier
            .background(Color(0xFF171B1E), RoundedCornerShape(18.dp))
            .border(1.dp, XboxGreenLite.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            val selected = item.mode == current
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        if (selected) Brush.verticalGradient(listOf(XboxGreen, Color(0xFF0C5E0C)))
                        else SolidColor(Color.Transparent)
                    )
                    .clickable { if (!selected) onSelect(item.mode) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = item.glyph, fontSize = 12.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = item.label,
                        color = if (selected) Color.White else Color(0xFF9AA29D),
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

/**
 * 共享的「授权 + 可被发现 + 启动 HID」动作，返回 lambda 参数为待激活形态：
 *  - mode == null：仅授权并启动（保持当前形态，手动「启动」按钮用）
 *  - mode != null：授权链路走完后 switchMode(mode) 再启动（主页卡片选择形态用）
 *  - 首次使用（从未注册过）会弹系统「可被发现」窗方便电脑配对；注册过则静默直接启动
 */
@Composable
internal fun rememberHidStartAction(controller: BluetoothHidController): (HidMode?) -> Unit {
    val context = LocalContext.current
    // 待激活形态：授权弹窗关闭后再 switchMode + start，避免注册了错误形态
    var pendingMode by remember { mutableStateOf<HidMode?>(null) }

    fun proceed(mode: HidMode?) {
        if (mode != null) controller.switchMode(mode)
        controller.start()
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val duration = result.resultCode
        if (duration > 0) {
            Toast.makeText(context, "可被发现 $duration 秒 · 请在电脑上搜索手机蓝牙名", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(context, "未开启可被发现，电脑可能搜不到手机", Toast.LENGTH_LONG).show()
        }
        proceed(pendingMode)
        pendingMode = null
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
                pendingMode = null
                Toast.makeText(context, "请先开启手机蓝牙", Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingMode = null
            Toast.makeText(context, "需要蓝牙权限才能模拟外设", Toast.LENGTH_SHORT).show()
        }
    }

    return { mode ->
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE)
                as? android.bluetooth.BluetoothManager)?.adapter
        val hasPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        when {
            adapter?.isEnabled != true ->
                Toast.makeText(context, "请先开启手机蓝牙", Toast.LENGTH_SHORT).show()
            !hasPerm -> {
                pendingMode = mode
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.BLUETOOTH_SCAN
                    )
                )
            }
            mode == null || controller.hasRegisteredBefore ->
                // 手动启动按钮，或本进程已注册过（退后台被系统注销等）：直接启动，不再弹可被发现
                proceed(mode)
            else -> {
                // 首次使用：弹「可被发现」方便电脑搜索配对
                pendingMode = mode
                discoverableLauncher.launch(
                    Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                        putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
                    }
                )
            }
        }
    }
}
