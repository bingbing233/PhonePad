# PhonePad

把你的 Android 手机变成电脑的蓝牙外设 —— **Xbox 风格游戏手柄**、**触控板（鼠标）** 与 **键盘** 三合一。

无需 root、无需在电脑上装驱动，利用 Android 9+ 的 `BluetoothHidDevice` API 将手机注册为标准蓝牙 HID 设备，Windows / Linux / macOS 直接免驱识别。

## 功能特性

### 🎮 手柄模式
- Xbox 非对称布局：左摇杆 + 十字键 | 肩键 + 系统键 | ABXY 四色面键 + 右摇杆
- 双虚拟摇杆（归一化输出，松手自动回中）、连体十字键（Hat switch）
- LB / RB 肩键，LT / RT 扳机（数字模式），VIEW / MENU / Xbox 西瓜键
- 10 字节 HID 报告：4 轴 + 2 模拟扳机 + 16 按键 + D-pad + Consumer Home/Back
- 固定 60Hz 上报频率，输入延迟低
- 一键全屏，隐藏系统栏，按键间距自动拉大

### 🖱️ 触控板模式
- 单指滑动移动光标，灵敏度可调（0.3x ~ 2.5x）
- 点按 = 左键，双指点按 = 右键
- 双指上下滑动 = 滚轮
- 长按后拖动 = 左键拖拽
- 增量累积 + 事件驱动实时发送（有变化立即上报，无变化低频待机），慢速滑动不丢精度、光标跟手延迟低

### ⌨️ 键盘模式
- 屏幕 QWERTY 键盘直发 HID 键码，不依赖手机输入法（中文输入法环境也能正常打字）
- 数字行 + QWERTY 三行 + 常用标点（[ ] ; ' , . / - =），Shift 锁定后字母大写、标点变上档符号
- 完整功能键：F1-F12、方向键、Home/End/PgUp/PgDn、Esc/Tab/Caps/Del/Backspace
- Ctrl / Alt / Shift / Win 点击锁定为按住状态，可组合任意按键
- 一键 Ctrl+Alt+Del
- 事件驱动发送：按下→抬起成对入队逐个上报，无事件时低频待机

### 📳 通用
- 按键按下/抬起均有震动反馈（抬起更轻），摇杆仅在方向跨入新扇区（45°）时震动一次，强度随偏离量变化，固定方向保持不震；开关状态持久化
- 手柄 ↔ 触控板 ↔ 键盘实时切换（注销后自动以新描述符重注册）；各模式页顶栏内置快速切换条
- 主页实时显示连接状态；已连接时可一键「断开连接」（HID 注册保持，主机重连无需重新注册）

## 系统要求

| 项目 | 要求 |
|---|---|
| 手机端 | Android 9（API 28）+，需支持经典蓝牙 |
| 最低安装版本 | Android 7（API 24），低版本仅能查看界面 |
| 电脑端 | 支持蓝牙的 Windows / Linux / macOS |
| 权限 | Android 12+ 需授予 `BLUETOOTH_CONNECT` / `BLUETOOTH_SCAN` |

## 使用方法

1. 手机安装本 App，横屏打开进入主页 —— **打开时不自动连接蓝牙**
2. 点击任意形态卡片：首次使用会请求蓝牙权限并弹「可被发现」（300 秒），确认后即以该形态注册
3. 在电脑的蓝牙设置中搜索手机蓝牙名，点击配对
4. 配对成功后显示「已连接：设备名」，即可开始使用
5. 顶栏的「主页」按钮可随时返回重新选择形态；各模式页顶栏还有**三形态切换条**（🎮 / 🖱 / ⌨️），点击直接切换无需回主页，「全屏」按钮隐藏系统栏

> 提示：
> - App 必须保持前台且屏幕点亮，退到后台系统会自动注销 HID，回到前台自动重新注册
> - 切换手柄 / 触控板 / 键盘形态后，部分主机需要删除配对重新连接才能恢复（macOS 尤其严格）
> - 系统全局只允许一个 HID 应用注册，若注册失败可能是被其他 App 占用

## 项目结构

```
app/src/main/java/com/abeing/phonepad/
├── MainActivity.kt              # 入口，横屏固定，按 HidMode 路由两个页面
├── hid/                         # 蓝牙 HID 核心层
│   ├── BluetoothHidController.kt   # HID 注册生命周期 + 状态机 + 60Hz 发送循环
│   ├── HidReportDescriptor.kt      # 手柄 HID Report Descriptor（Report ID 1）
│   ├── HidMouseDescriptor.kt       # 鼠标 HID Report Descriptor（Report ID 2）
│   ├── HidKeyboardDescriptor.kt    # 键盘 HID Report Descriptor（Report ID 3）+ 键码映射
│   ├── GamepadState.kt             # 手柄状态 → 10 字节报告打包
│   ├── MouseState.kt               # 鼠标状态 → 4 字节报告打包
│   └── KeyboardState.kt            # 键盘状态 → 8 字节报告打包
└── ui/                          # Compose UI 层
    ├── HomeScreen.kt            # 主页：手柄/触控板/键盘选择卡片 + 共享启动授权逻辑
    ├── GamepadScreen.kt         # Xbox 风格手柄界面
    ├── TouchpadScreen.kt        # 触控板界面 + 手势识别
    ├── KeyboardScreen.kt        # 键盘界面：输入框 + 特殊按键面板
    ├── VirtualJoystick.kt       # 纯 Canvas 虚拟摇杆
    ├── HapticController.kt      # 震动反馈 + LocalHaptic 注入
    └── theme/                   # 主题 / 颜色 / 字体
```

## 技术要点

- **HID 注册**：通过 `BluetoothHidDevice.registerApp()` 传入 SDP 信息与 Report Descriptor；注册成功与否以 `onAppStatusChanged` 回调为准（与 `registerApp` 返回值无关），内部用 `appRegistered` / `registrationPending` 双标志防止重复注册
- **双形态切换**：切换模式时先 `unregisterApp()`，在回调 `registered=false` 后以新描述符自动重注册
- **发送策略**：手柄为状态上报（UI 每次交互更新 `GamepadState`，协程按 16ms 间隔轮询发送）；鼠标为增量上报（`synchronized` 累积 + 取走清零）；键盘为事件上报（按下/抬起成对入队逐个发送）
- **坐标处理**：屏幕 Y 轴向上为正，HID 摇杆 Y 轴向上为负，打包时取反

## 构建

```bash
# Android Studio 打开项目后直接 Run，或命令行：
./gradlew assembleDebug
```

- Kotlin + Jetpack Compose（Material3），Compose BOM 统一版本
- `compileSdk 36` / `minSdk 24` / `targetSdk 36`

## License

仅供学习与个人使用。
