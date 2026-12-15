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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.abeing.phonepad.hid.BluetoothHidController
import com.abeing.phonepad.hid.HidMode
import com.abeing.phonepad.hid.HidStatus
import com.abeing.phonepad.ui.theme.PadColors
import com.abeing.phonepad.ui.theme.PadFont
import com.abeing.phonepad.ui.theme.PadShapes
import com.abeing.phonepad.ui.theme.PadSpace

/**
 * 主页：连接状态是唯一主指标，四张形态卡按使用频率分主次。
 * 点击卡片内 CTA 即切换 HID 设备形态并导航；蓝牙授权/启动逻辑由 rememberHidStartAction 承担。
 */
@Composable
fun HomeScreen(
    controller: BluetoothHidController,
    onStartGamepad: () -> Unit,
    onStartTouchpad: () -> Unit,
    onStartKeyboard: () -> Unit,
    onStartPresenter: () -> Unit,
    onNavigate: (PadMode) -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = remember { HapticController(context) }
    val hidStatus by controller.status.collectAsState(initial = HidStatus.Idle)
    val startHid = rememberHidStartAction(controller)

    val connected = hidStatus is HidStatus.Connected
    val statusText = statusLabel(hidStatus)
    val statusHint = when (hidStatus) {
        is HidStatus.Connected -> "蓝牙 HID 已注册，电脑可接收输入"
        HidStatus.Registered -> "请在电脑蓝牙设置中搜索手机蓝牙名配对"
        HidStatus.Registering -> "正在向系统注册 HID 设备"
        else -> "选择形态后启动蓝牙并允许被发现"
    }

    PhonePadScaffold(
        current = null,
        controller = controller,
        haptic = haptic,
        onHome = {},
        onNavigate = onNavigate,
        onRequestStart = { startHid(null) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = PadSpace.TopBar + PadSpace.S3,
                    start = PadSpace.S3,
                    end = PadSpace.S3,
                    bottom = PadSpace.S3
                ),
            verticalArrangement = Arrangement.spacedBy(PadSpace.S2)
        ) {
            // 连接状态主区：玻璃承载层 + 实色 CTA
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PadSpace.S4, vertical = PadSpace.S3),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PhonePad · 翠影玻璃",
                            color = PadColors.TextPrimary,
                            fontSize = PadFont.H1,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(PadSpace.S1))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PadSpace.S2)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(PadShapes.Pill)
                                    .background(
                                        if (connected) PadColors.Success else PadColors.Idle
                                    )
                            )
                            Text(
                                text = statusText,
                                color = PadColors.TextPrimary,
                                fontSize = PadFont.H2,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = statusHint,
                            color = PadColors.TextSecondary,
                            fontSize = PadFont.Micro
                        )
                    }
                    BlindKey(
                        label = if (connected) "断开连接" else "启动蓝牙并允许被发现",
                        modifier = Modifier.heightIn(min = PadSpace.TouchMin),
                        fontSize = PadFont.Body,
                        labelColor = if (connected) PadColors.Danger else PadColors.TextPrimary,
                        onTap = {
                            if (connected) controller.disconnect() else startHid(null)
                        }
                    )
                }
            }

            // 4 张形态卡：主卡 1.4 份宽，其余 1 份
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(PadSpace.S2)
            ) {
                ModeCard(
                    index = "形态 01",
                    title = "游戏手柄",
                    subtitle = "Xbox 布局，摇杆·十字键·扳机",
                    primary = true,
                    modifier = Modifier.weight(1.4f),
                    onStart = { onStartGamepad(); startHid(HidMode.GAMEPAD) }
                )
                ModeCard(
                    index = "形态 02",
                    title = "触控板",
                    subtitle = "光标·滚轮·拖拽",
                    modifier = Modifier.weight(1f),
                    onStart = { onStartTouchpad(); startHid(HidMode.TOUCHPAD) }
                )
                ModeCard(
                    index = "形态 03",
                    title = "键盘",
                    subtitle = "QWERTY·功能键·组合键",
                    modifier = Modifier.weight(1f),
                    onStart = { onStartKeyboard(); startHid(HidMode.KEYBOARD) }
                )
                ModeCard(
                    index = "形态 04",
                    title = "PPT 遥控",
                    subtitle = "翻页·黑白屏·放映控制",
                    modifier = Modifier.weight(1f),
                    onStart = {
                        onStartPresenter()
                        // 复用键盘描述符：翻页键就是键盘按键，无需单独注册新形态
                        startHid(HidMode.KEYBOARD)
                    }
                )
            }
        }
    }
}

/** 四态状态文案，与 StatusCapsule 保持同一口径。 */
internal fun statusLabel(status: HidStatus): String = when (status) {
    HidStatus.Idle -> "尚未启动"
    HidStatus.Unsupported -> "设备不支持蓝牙 HID"
    HidStatus.PermissionDenied -> "缺少蓝牙权限"
    HidStatus.BluetoothOff -> "蓝牙未开启"
    HidStatus.Registering -> "正在注册 HID"
    HidStatus.Registered -> "已就绪，请在电脑蓝牙设置中配对"
    is HidStatus.Connected -> "已连接：${status.deviceName}"
    HidStatus.Error -> "连接已断开"
}

/** 形态卡：玻璃承载层 + 实色 CTA，主卡标题 22sp、次卡 16sp。 */
@Composable
private fun ModeCard(
    index: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onStart: () -> Unit,
) {
    GlassPanel(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(PadSpace.S3),
            verticalArrangement = Arrangement.spacedBy(PadSpace.S2)
        ) {
            Text(text = index, color = PadColors.TextSecondary, fontSize = PadFont.Micro)
            Text(
                text = title,
                color = PadColors.TextPrimary,
                fontSize = if (primary) PadFont.H1 else PadFont.H2,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = PadColors.TextSecondary,
                fontSize = PadFont.Micro,
                modifier = Modifier.weight(1f)
            )
            BlindKey(
                label = "启动$title",
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = PadSpace.TouchMin),
                fontSize = PadFont.Caption,
                selected = primary,
                onTap = onStart
            )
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
