# Idea Touchpad Gestures

[English](#english) | [简体中文](#简体中文)

**Use Windows Precision Touchpad three-finger swipes to run IntelliJ IDEA actions.**

[![Install now](https://img.shields.io/badge/INSTALL_NOW-Download_v0.2.1-176B5B?style=for-the-badge)](#installation)
[![Platform](https://img.shields.io/badge/Windows_11-x64-0078D4?style=flat-square)](#compatibility)
[![IntelliJ IDEA](https://img.shields.io/badge/IntelliJ_IDEA-2026.3.x-FE315D?style=flat-square)](#compatibility)

> [!IMPORTANT]
> This is an early public build for Windows 11 x64 and IntelliJ IDEA 2026.3.x.
> The packaged native DLL is not code-signed. Read [Compatibility](#compatibility)
> and [Known limitations](#known-limitations) before installing.

![Three-finger touchpad gestures mapped to IntelliJ IDEA actions](assets/readme/hero.svg)

The workflow illustration remains readable on mobile and does not depict a fabricated
IDE screenshot.

## English

<a id="installation"></a>

### Installation

#### Prerequisites

- Windows 11 on an x64 laptop with a Microsoft Precision Touchpad.
- IntelliJ IDEA 2026.3.x, verified against `2026.3.0.1` build `263.7307.353`.
- Permission to install a plugin from disk with the bundled Windows x64 JNI DLL.

#### 1-minute install

1. Download `idea-touchpad-gestures-0.2.1.zip` from
   [GitHub Releases](https://github.com/18156581728/idea-touchpad-gestures/releases/tag/v0.2.1).
2. In IntelliJ IDEA, open **Settings | Plugins**.
3. Open the gear menu and choose **Install Plugin from Disk**.
4. Select the ZIP and restart IntelliJ IDEA.
5. Open **Settings | Tools | Touchpad Gestures**.

Expected result: the status is **Running**, the native backend is **WinRT**, and the
device reports three-finger support.

If Windows also consumes the same swipe, open **Windows Settings | Bluetooth & devices |
Touchpad | Three-finger gestures** and set the conflicting system action to **Nothing**.

#### Minimal usage example

Swipe three fingers across the touchpad while IntelliJ IDEA is in the foreground:

| Gesture | Default IDE action |
| --- | --- |
| Swipe left | Navigate Back |
| Swipe right | Navigate Forward |
| Swipe down | Hide Active Tool Window |
| Swipe up | Show Tool Window Chooser |

Choose a different registered IntelliJ IDEA action in **Settings | Tools | Touchpad
Gestures**. A completed gesture invokes at most one action. Inertia does not repeat it.

#### Build from source

The repository includes the verified Windows x64 DLL, so a clean checkout can build the
plugin without compiling C++. Use JetBrains Runtime 25 or another JDK 25:

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2026.3\jbr"
.\gradlew.bat check verifyPluginStructure verifyReleaseArtifacts
```

Expected result:

```text
BUILD SUCCESSFUL
```

The installable ZIP is written to `build\distributions\`. To rebuild the native backend,
install Visual Studio 2022 C++ build tools, Windows SDK 10.0.26100 or newer, CMake 3.28+,
and C++/WinRT, then run:

```powershell
.\scripts\build-native.ps1 -Preset windows-x64-ninja-release -JavaHome $env:JAVA_HOME
```

### The problem

Windows IDE users often switch between code navigation and tool windows while their hand
is already on the touchpad. IntelliJ IDEA keymaps support keyboard shortcuts and basic
mouse clicks or wheel combinations, but not arbitrary three-finger swipes. Windows system
gestures can switch applications, but they cannot invoke an arbitrary IDE action.

This project connects the Windows Precision Touchpad gesture stream to IntelliJ IDEA's
registered `ActionManager` actions. It is designed for developers who want touch-first
navigation without changing how ordinary scrolling, clicking, or context menus work.

### Why this project exists

The project combines two otherwise separate layers:

- A C++20/C++/WinRT JNI backend receives foreground three-finger gestures through
  `TouchpadGesturesController`.
- A Kotlin state machine filters travel, direction, cancellation, cooldown, duplicates,
  and finger-count changes before an IDE action is invoked.

The plugin exposes the current IDE action catalog instead of accepting scripts, shell
commands, or arbitrary class names.

### Key features

- Three-finger left, right, up, and down recognition.
- Per-gesture enable/disable and action selection from the live IDE action catalog.
- Travel threshold, direction ratio, cooldown, foreground-only mode, and reset controls.
- One action per completed gesture, with duplicate-frame and inertia protection.
- Device capability, native version, status, recent-event, and result diagnostics.
- Local `.tpg` settings import and export.
- Safe startup degradation when the DLL, architecture, API, or device is unavailable.
- No network calls and no raw-coordinate logging by default.

### Compatibility

| Dimension | Supported public beta |
| --- | --- |
| OS | Windows 11 |
| Architecture | x64 only |
| IDE | IntelliJ IDEA 2026.3.x |
| Touchpad | Microsoft Precision Touchpad |
| Gestures | Three-finger LEFT, RIGHT, UP, DOWN |
| Native backend | C++20, Win32, C++/WinRT, JNI |

Microsoft marks parts of the Precision Touchpad API as pre-release. Future Windows or
IDE updates can change behavior. The plugin checks capabilities at runtime and reports an
unavailable or failed state instead of silently crashing the IDE.

### Verification status

Verified locally on 2026-11-28:

- Windows 11 x64 with a Synaptics Precision Touchpad.
- IntelliJ IDEA `2026.3.0.1`, build `263.7307.353`, JetBrains Runtime 25.
- 17 Kotlin/JVM tests and 1 native GoogleTest passed.
- `check`, `verifyPluginStructure`, and `verifyReleaseArtifacts` passed.
- The packaged x64 DLL has PE machine `0x8664`; the ZIP contains `core.jar`,
  `touchpad_bridge.dll`, and `plugin.xml`.
- Three-finger gestures were manually confirmed to execute mapped IDE actions on the
  development laptop.

The public build has not been validated across a broad touchpad hardware matrix.

### Known limitations

- Windows x64 only; ARM64 packaging is not part of this release.
- IntelliJ IDEA 2026.3.x only.
- Two-finger horizontal swipes are not implemented.
- Four-finger and combined gesture sequences are not implemented.
- Windows system three-finger gestures may need to be disabled to avoid input conflicts.
- The native DLL and plugin ZIP are not code-signed.
- Recognition accuracy, conflicts, and behavior outside IntelliJ IDEA have been tested
  mainly on one laptop model.
- The gesture input API is still marked as pre-release by Microsoft.

### Comparison

Comparison scope: Windows 11 x64 developer laptops, checked on 2026-11-28. This table
describes public product behavior visible in the linked primary sources; it is not a
benchmark.

| Capability | Idea Touchpad Gestures | JetBrains Gestures | IDEA keymap + Windows gestures |
| --- | --- | --- | --- |
| Input | Windows Precision Touchpad three-finger swipe | macOS-oriented touchpad swipe | Keyboard, basic mouse shortcuts, or OS-defined system gestures |
| Invoke arbitrary registered IDE action | Yes | Fixed IDE gesture behaviors | No |
| User-selectable per-gesture mapping | Yes | Partial, within documented gesture behaviors | Keymap only for supported input events |
| Windows 11 support | Yes, x64 | Official setup references macOS permissions and System Settings | Yes, but actions are limited to IDEA keymap or Windows system behavior |
| Local source available | Yes | Marketplace plugin | IDE and operating-system behavior |

Sources:

- [JetBrains Gestures plugin](https://plugins.jetbrains.com/plugin/28664-gestures)
- [IntelliJ IDEA keyboard and mouse shortcuts](https://www.jetbrains.com/help/idea/2026.3/configuring-keyboard-and-mouse-shortcuts.html)
- [Microsoft Precision Touchpad Input](https://learn.microsoft.com/en-us/windows/win32/input-precisiontouchpad/precision-touchpad-portal)

Use this project when you specifically need configurable Windows three-finger swipes to
IDE actions. Use the platform keymap or the operating system's features when a fixed
system behavior is enough.

### Architecture

```text
Windows Precision Touchpad
        |
        v
C++/WinRT TouchpadGesturesController
        |
        v
Windows x64 JNI session
        |
        v
Kotlin gesture state machine
  threshold / direction / cancel / cooldown
        |
        v
Settings mapping -> IntelliJ ActionManager
```

Native callbacks copy events into a bounded pipeline. Action execution moves to the IDE
thread and checks that the selected action is currently available.

### Privacy and security

- Touchpad events are processed locally.
- The plugin does not make network requests or upload gesture traces.
- Detailed diagnostics and coordinate logging are opt-in.
- Only actions already registered in the current IDE can be selected.
- The plugin does not execute scripts, shell commands, or external programs.
- The native library is loaded from plugin resources, not resolved through `PATH`.

See [SECURITY.md](SECURITY.md) for vulnerability reporting.

### Contributing and support

Bug reports are most useful when they include the Windows build, IDE build, touchpad
model, gesture direction, expected action, and redacted diagnostic output. Do not attach
your IDE configuration directory or logs containing personal paths.

Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request. Hardware test
reports for additional Precision Touchpad models are especially valuable.

If this plugin improves your navigation workflow, consider starring the repository so
other Windows IntelliJ IDEA users can discover it.

### Attribution and license

This is an independent community project and is not affiliated with or endorsed by
JetBrains or Microsoft.

The implementation was written for this repository. Windows API behavior follows the
public Microsoft Precision Touchpad documentation. Native tests use GoogleTest v1.17.0
under BSD-3-Clause; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

Licensed under the [MIT License](LICENSE).

## 简体中文

**在 Windows Precision 触摸板上使用三指滑动执行 IntelliJ IDEA Action。**

[![立即安装](https://img.shields.io/badge/立即安装-下载_v0.2.1-176B5B?style=for-the-badge)](#installation)

> [!IMPORTANT]
> 当前是面向 Windows 11 x64 和 IntelliJ IDEA 2026.3.x 的早期公开版本。
> 插件中的原生 DLL 尚未代码签名。安装前请阅读“兼容性”和“已知限制”。

### 安装

#### 环境要求

- Windows 11 x64 笔记本。
- Microsoft Precision 触摸板。
- IntelliJ IDEA 2026.3.x；当前验证版本为 `2026.3.0.1`，Build `263.7307.353`。

#### 一分钟安装

1. 从 [GitHub Releases](https://github.com/18156581728/idea-touchpad-gestures/releases/tag/v0.2.1)
   下载 `idea-touchpad-gestures-0.2.1.zip`。
2. 在 IntelliJ IDEA 中打开 **Settings | Plugins**。
3. 点击齿轮菜单，选择 **Install Plugin from Disk**。
4. 选择 ZIP 并重启 IntelliJ IDEA。
5. 打开 **Settings | Tools | Touchpad Gestures**。

成功结果：状态显示 **Running**，原生后端显示 **WinRT**，设备报告支持三指手势。

如果 Windows 系统占用了相同方向的滑动，请打开 **Windows 设置 | 蓝牙和其他设备 |
触摸板 | 三指手势**，将冲突的系统动作设置为“无操作”。

#### 最小使用示例

当 IntelliJ IDEA 位于前台时，用三根手指在触摸板上滑动：

| 手势 | 默认 IDE Action |
| --- | --- |
| 左滑 | Navigate Back |
| 右滑 | Navigate Forward |
| 下滑 | 收起当前工具窗口 |
| 上滑 | 打开工具窗口选择器 |

可在 **Settings | Tools | Touchpad Gestures** 中选择任意已注册的 IDEA Action。
每个完成的手势最多执行一次，惯性不会重复触发。

#### 从源码构建

仓库已包含验证过的 Windows x64 DLL，因此干净检出后无需重新编译 C++。请使用
JetBrains Runtime 25 或 JDK 25：

```powershell
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA 2026.3\jbr"
.\gradlew.bat check verifyPluginStructure verifyReleaseArtifacts
```

成功时会输出：

```text
BUILD SUCCESSFUL
```

安装包位于 `build\distributions\`。如需重新编译原生后端，请安装 Visual Studio 2022
C++ 生成工具、Windows SDK 10.0.26100 或更新版本、CMake 3.28+ 和 C++/WinRT，然后运行：

```powershell
.\scripts\build-native.ps1 -Preset windows-x64-ninja-release -JavaHome $env:JAVA_HOME
```

### 项目解决什么问题

Windows 开发者在代码导航和工具窗口之间切换时，手通常已经放在触摸板上。IntelliJ
IDEA Keymap 支持键盘快捷键以及基础鼠标点击、滚轮组合，但不能直接把任意三指滑动
映射为 Action。Windows 系统三指手势只能执行系统预定义操作。

本项目把 Windows Precision 触摸板的全局三指手势接入 IntelliJ IDEA 的
`ActionManager`，同时保留普通滚动、点击和右键菜单原有行为。

### 主要功能

- 识别三指左、右、上、下滑动。
- 每个手势可独立启停，并选择当前 IDE 中已注册的 Action。
- 可调触发距离、方向比例、冷却时间和前台限制。
- 单次手势只执行一次；过滤重复帧和惯性事件。
- 显示设备能力、原生版本、运行状态、最近事件和执行结果。
- 支持 `.tpg` 配置导入和导出。
- DLL、架构、API 或设备不可用时安全降级。
- 默认不联网、不记录原始触点坐标。

### 兼容性

| 维度 | 当前公开 Beta 支持范围 |
| --- | --- |
| 系统 | Windows 11 |
| 架构 | 仅 x64 |
| IDE | IntelliJ IDEA 2026.3.x |
| 触摸板 | Microsoft Precision Touchpad |
| 手势 | 三指左、右、上、下 |
| 原生后端 | C++20、Win32、C++/WinRT、JNI |

Microsoft 仍将部分 Precision 触摸板 API 标记为预发布。Windows 或 IDE 后续更新可能改变
行为。插件会在运行时检测能力，不可用时显示失败状态，而不是让 IDE 无提示退出。

### 验证状态

2026-11-28 在本地重新验证：

- Windows 11 x64 与 Synaptics Precision 触摸板。
- IntelliJ IDEA `2026.3.0.1`，Build `263.7307.353`，JetBrains Runtime 25。
- 17 项 Kotlin/JVM 测试和 1 项原生 GoogleTest 全部通过。
- `check`、`verifyPluginStructure`、`verifyReleaseArtifacts` 全部通过。
- DLL 为 x64 PE；ZIP 包含 `core.jar`、`touchpad_bridge.dll` 和 `plugin.xml`。
- 已在开发笔记本上手工确认三指手势能够执行映射的 IDE Action。

当前尚未覆盖广泛的触摸板硬件矩阵。

### 已知限制

- 仅支持 Windows x64，不包含 ARM64 安装包。
- 仅支持 IntelliJ IDEA 2026.3.x。
- 未实现双指横向滑动。
- 未实现四指手势和组合手势。
- Windows 系统三指手势可能抢占输入，需要手动关闭冲突动作。
- 原生 DLL 和插件 ZIP 尚未代码签名。
- 主要在单台笔记本上验证识别率、系统冲突和其他运行场景。
- Microsoft 仍将相关手势输入 API 标记为预发布。

### 方案对比

对比范围：Windows 11 x64 开发笔记本，信息核对日期为 2026-11-28。下表仅描述公开
产品行为，不是性能基准。

| 能力 | Idea Touchpad Gestures | JetBrains Gestures | IDEA Keymap + Windows 手势 |
| --- | --- | --- | --- |
| 输入 | Windows Precision 三指滑动 | 面向 macOS 的触摸板滑动 | 键盘、基础鼠标快捷键或系统手势 |
| 执行任意已注册 IDE Action | 支持 | 仅限官方手势行为 | 不支持 |
| 每个手势自定义映射 | 支持 | 在官方手势行为范围内部分支持 | 仅支持 Keymap 可识别的输入 |
| Windows 11 | 支持，x64 | 官方设置流程指向 macOS 权限和系统设置 | 支持，但受 IDEA Keymap 或系统动作限制 |
| 本地源码 | 支持 | Marketplace 插件 | IDE 与操作系统功能 |

来源：

- [JetBrains Gestures 插件](https://plugins.jetbrains.com/plugin/28664-gestures)
- [IntelliJ IDEA 键盘和鼠标快捷键](https://www.jetbrains.com/help/idea/2026.3/configuring-keyboard-and-mouse-shortcuts.html)
- [Microsoft Precision Touchpad Input](https://learn.microsoft.com/en-us/windows/win32/input-precisiontouchpad/precision-touchpad-portal)

如果你需要把 Windows 三指滑动映射到任意 IDE Action，本项目适合；如果固定系统行为
已经足够，使用 IDEA Keymap 或 Windows 自带手势更简单。

### 架构

```text
Windows Precision 触摸板
        |
        v
C++/WinRT TouchpadGesturesController
        |
        v
Windows x64 JNI 会话
        |
        v
Kotlin 手势状态机
  距离 / 方向 / 取消 / 冷却
        |
        v
设置映射 -> IntelliJ ActionManager
```

原生回调只把事件复制到有界处理链。执行 Action 时会切回 IDE 线程，并检查目标 Action
在当前上下文是否可用。

### 隐私与安全

- 触摸板事件只在本机处理。
- 插件不发送网络请求，不上传触点轨迹。
- 详细诊断和坐标日志默认关闭，需要用户主动开启。
- 只能选择当前 IDE 已注册的 Action。
- 不执行脚本、Shell 命令或外部程序。
- 原生库从插件资源加载，不从 `PATH` 任意解析。

安全问题请按 [SECURITY.md](SECURITY.md) 中的方式报告。

### 参与贡献与支持

提交问题时请提供 Windows Build、IDE Build、触摸板型号、手势方向、预期 Action 和
已脱敏的诊断结果。请勿上传包含个人路径或敏感信息的完整日志和 IDE 配置目录。

提交 Pull Request 前请阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。欢迎提供更多 Precision
触摸板型号的硬件测试结果。

如果这个项目改善了你的导航流程，欢迎 Star，让更多 Windows IntelliJ IDEA 用户发现它。

### 来源与许可证

本项目是独立社区项目，与 JetBrains 或 Microsoft 没有隶属关系，也不代表其官方认可。

实现代码为本仓库原创。Windows API 行为依据 Microsoft Precision Touchpad 公开文档；
原生测试使用 BSD-3-Clause 许可的 GoogleTest v1.17.0，详见
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

本项目采用 [MIT License](LICENSE)。
