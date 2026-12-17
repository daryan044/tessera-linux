<div align="center">

<img src="docs/tessera-icon.png" width="120" alt="Tessera 图标">

# Tessera 简体中文版

### 在手机上运行真正的 Linux 桌面应用，像安装普通 App 一样简单。

Firefox、GIMP、VS Code、LibreOffice，以及 Debian **和 Flathub** 上的所有应用，都能在 Android 上运行。每个应用都有自己的图标、自己的窗口，并在最近任务里有自己的卡片；它们运行在手机的 GPU 上，并使用手机本身的配色。无需折腾终端，无需 VNC，也不用照着教程一步步敲命令。

[English README](README.en.md)

[![Build](https://github.com/daryan044/tessera-linux/actions/workflows/build.yml/badge.svg)](https://github.com/daryan044/tessera-linux/actions/workflows/build.yml)
[![License: GPL v3](https://img.shields.io/badge/license-GPLv3-blue.svg)](LICENSE)
![Android 7+](https://img.shields.io/badge/Android-7%2B-3DDC84?logo=android&logoColor=white)
![Root optional](https://img.shields.io/badge/root-optional-8EE3B8)
![Flathub](https://img.shields.io/badge/Flathub-2%2C800%2B%20apps-4A86CF?logo=flathub&logoColor=white)
![GPU](https://img.shields.io/badge/GPU-OpenGL%204.6%20%2B%20Vulkan-E2231A)

**[⬇ 下载 Tessera 0.9.0 简体中文版 APK](https://github.com/lc234c/tessera-linux-zh_cn/releases/download/v0.9.0-zh-CN/tessera-v0.9.0-zh-CN.apk)**
· [▶ 1 分钟演示视频](https://github.com/daryan044/tessera-linux/releases/download/v0.4.0/tessera-demo.mp4)
· [所有版本](https://github.com/lc234c/tessera-linux-zh_cn/releases)

</div>

---

> **关于本仓库：** 这是 [daryan044/tessera-linux](https://github.com/daryan044/tessera-linux) 的简体中文分支。在保留原有功能的基础上，为界面增加了简体中文翻译（固定显示中文），并把 `third_party/termux-x11` 源码直接内嵌进仓库，克隆即可构建。APK 使用 Android 调试证书签名，如手机已安装官方版需先卸载再安装。

<table>
<tr>
<td width="33%" valign="top">

**📦 Android 上的 Flathub**<br>
把 2,800+ 个 Flathub 应用装进手机应用商店。无需 root、无需 bubblewrap、无需 user namespace，而且依然使用 GPU。

</td>
<td width="33%" valign="top">

**🎨 为 Linux 打造的 Material You**<br>
GTK、libadwaita、Qt、LibreOffice 和 Firefox 会实时采用壁纸配色并跟随深色模式，无需重启。

</td>
<td width="33%" valign="top">

**🚀 桌面级 GPU**<br>
基于自研 Turnip + Zink 构建，在 Adreno 上提供 OpenGL 4.6 与 Vulkan。glxgears 约 240 fps。

</td>
</tr>
<tr>
<td valign="top">

**🪟 一个 Linux 应用，就是一个 Android 应用**<br>
每个 Linux 应用及其每个窗口都有独立的最近任务卡片，还能固定到桌面。

</td>
<td valign="top">

**🔒 每个应用独立沙箱**<br>
文件夹、网络、声音、USB、root 权限逐项授权，chroot 模式下由内核强制执行。

</td>
<td valign="top">

**🖱️ 把手机当成电脑触控板**<br>
通过蓝牙（或 root 下的 USB）与电脑配对，手机就是触控板和键盘；也可以把 Linux 应用投屏到电视。

</td>
</tr>
<tr>
<td valign="top">

**🖥️ 还能变出一整个桌面**<br>
一键进入完整 Linux 桌面：可移动和吸附的窗口、Material 程序坞与开始菜单、你的壁纸和配色。

</td>
<td valign="top">

**🔍 找到任意应用**<br>
在 Linux 应用列表顶部使用 Android 风格的搜索框，输入时全屏显示结果。

</td>
<td valign="top">

**📁 文件与任务管理**<br>
横跨 Android 与 Linux 的文件管理器，以及能实时查看每个应用 CPU 和内存占用的任务管理器。

</td>
</tr>
</table>

## 截图

<table>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/apps.png" width="200" alt="以启动器形式展示你的 Linux 应用，支持搜索和桌面按钮"><br><sub>你的 Linux 应用、搜索与桌面</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/store-flathub.png" width="200" alt="Debian 或 Flathub，一键切换"><br><sub>Debian 或 Flathub，一键切换</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/store-app.png" width="200" alt="Flathub 应用，点击即可安装"><br><sub>Flathub 应用，点击即可安装</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/panel.png" width="200" alt="LibreOffice 上方的窗口面板"><br><sub>LibreOffice 上方的窗口面板</sub></td>
</tr>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/scale.png" width="200" alt="按应用保存的实时缩放"><br><sub>按应用保存的实时缩放</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/tasks.png" width="200" alt="任务管理器与会话"><br><sub>任务管理器与会话</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/files.png" width="200" alt="文件：Android 与 Linux"><br><sub>文件：Android 与 Linux</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/setup.png" width="200" alt="安装设置：PRoot 或 chroot"><br><sub>安装设置：PRoot 或 chroot</sub></td>
</tr>
</table>

**桌面**：采用手机配色的窗口、程序坞和开始菜单、桌面图标，Flathub 应用也一视同仁。

<table>
<tr>
<td align="center" width="25%"><img src="docs/screenshots/desktop.png" width="200" alt="并排窗口：游戏和来自 Flathub 的 mpv"><br><sub>并排窗口（Flathub 的 mpv）</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/desktop-start.png" width="200" alt="开始菜单"><br><sub>开始菜单</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/desktop-files.png" width="200" alt="适应手机屏幕最大化的文件管理器"><br><sub>手机放不下？最大化</sub></td>
<td align="center" width="25%"><img src="docs/screenshots/desktop-sheet.png" width="200" alt="桌面应用的设置面板，和普通应用一样"><br><sub>像普通应用一样打开</sub></td>
</tr>
</table>

**把手机主题带到 Linux 应用上。** 同样的应用在深色模式下，Tessera 主题化前后对比（GTK 3 的 Nemo 与 LibreOffice Impress）：

<table>
<tr>
<td align="center" width="25%"><img src="docs/look/before/nemo-dark.png" width="200" alt="Nemo，主题化前"><br><sub>Nemo，主题化前</sub></td>
<td align="center" width="25%"><img src="docs/look/after/nemo-dark.png" width="200" alt="Nemo，主题化后"><br><sub>Nemo，主题化后</sub></td>
<td align="center" width="25%"><img src="docs/look/before/libreoffice-impress-dark.png" width="200" alt="Impress，主题化前"><br><sub>Impress，主题化前</sub></td>
<td align="center" width="25%"><img src="docs/look/after/libreoffice-impress-dark.png" width="200" alt="Impress，主题化后"><br><sub>Impress，主题化后</sub></td>
</tr>
</table>

## 为什么选择 Tessera

以前在手机上运行 Linux，通常意味着安装终端 App、照着论坛帖子敲一堆命令、用 VNC 查看器把整个桌面缩小到手机屏幕上，而且一出问题就得从头再来。Tessera 把这一切变成了一个应用启动器：

1. **打开 Tessera，点“安装”。** 它会下载 Debian 13（带摘要校验）并完成配置。
2. **从商店挑选应用。** 包括 Debian 近 2,000 款桌面应用，以及一键可用的 **Flathub 2,800+ 款应用**，带图标、截图、分类和搜索。安装会在后台进行。
3. **点击应用。** 它会像普通 Android 应用一样，在自己的窗口里打开。

就是这么简单。下面所有的功能都会自动完成。

## 它的不同之处

### 🐚 完整的 Linux shell，就像 Termux *(同时集成 AnLinux 和 Andronix)*
Tessera 不只用于图形窗口应用。它的 **终端** 是手机上的完整 Linux shell，用法和 Termux 一样：`apt install` 安装 Debian 约 60,000 个软件包中的任意一个，`ssh` 连接服务器，使用 `git`、`python`、`node`、`gcc`、`rust`、`vim`、`tmux`、`htop`，运行服务器和脚本、编译代码。**Root shell** 则提供同样能力的 root 环境。

AnLinux 和 Andronix 需要把脚本粘贴进 Termux 才能得到完整发行版，图形界面还得靠 VNC 查看器。Tessera 用一个 App 搞定所有事情：

| | Termux | AnLinux / Andronix | Tessera |
|---|---|---|---|
| 带真实 shell 的终端 | ✅ | 通过 Termux | ✅ 内置，带扩展按键，双指缩放 |
| 完整 Linux 发行版（Debian、glibc） | ❌ 自带包集合 | ✅ 通过脚本，运行在 PRoot | ✅ 一键，PRoot **或 chroot**，或使用你自己的 Droidspaces 容器 |
| 无需 root | ✅ | ✅ | ✅ |
| 带 root 的真正 chroot，内核级沙箱 | ❌ | 部分支持 | ✅ |
| 图形界面应用 | X11 插件 | 通过 VNC 显示整个桌面 | ✅ 每个应用独立 Android 窗口 |
| GPU 加速 | 手动配置 | ❌ | ✅ 内置 OpenGL 4.6 + Vulkan |
| Flathub 应用 | ❌ | ❌ | ✅ |
| 应用商店、按应用授权 | ❌ | ❌ | ✅ |

在 Termux 会话或 Andronix 发行版里能做的事，在 Tessera 终端里都能做，底层是同样的 Linux。唯一没有照搬的是 Termux 自己的插件，比如 Termux:API 的手机传感器和短信命令。

### 📦 在手机上运行 Flathub，而且无需 root
Flatpak 通常依赖 **bubblewrap**，而 bubblewrap 又依赖 **user namespaces**，Android 内核并没有这个特性，所以 `flatpak run` 在手机上根本跑不起来。Tessera 依然能运行 Flathub 应用：
- **Flatpak 负责安装，Tessera 负责运行。** `flatpak` 照常下载应用和运行时；随后 Tessera 自行构建每个应用的文件系统：运行时挂载到 `/usr`，应用放到 `/app`，运行时的 GL 驱动放在它期望的位置。PRoot 模式下通过路径转换实现，**完全不需要 root**；chroot 模式下使用私有 mount namespace；Droidspaces 模式下则在所选容器内每次启动的私有 mount namespace 中完成。
- **完整集成，不是旁路方案。** Flathub 应用拥有和 Debian 应用相同的窗口、最近任务卡片、键盘、声音、剪贴板、主题和按应用权限。
- **同样能用 GPU。** Tessera 自研的 Turnip 驱动会加载进 Flathub 运行时：在 Adreno 上提供 OpenGL 4.6，已用 Flathub 的 mpv 验证。
- **VS Code 等 Electron 应用。** 像 VS Code、1Password 这类由厂商单独发布的 Electron 应用也能安装和启动：Tessera 会模拟它们所需的 bubblewrap 和 zypak 步骤。
- **进度看得见。** 安装过程显示 flatpak 自己的进度、它引入的每个运行时和下载速度；Flathub 应用也能像普通应用一样从主屏幕卸载。
- **可选，且一键开启。** 商店支持在 **Debian** 和 **Flathub** 之间切换；首次使用时点一下按钮即可安装 flatpak 并添加 Flathub。2,800+ 款 arm64 应用，带截图。

### 🎨 看起来像 Android 应用的 Linux 应用
Linux 应用在手机上通常还停留在 2010 年的桌面风格。Tessera 会用**你手机的 Material You 配色**（取自壁纸）给它们主题化，并**实时跟随深色模式**：把 Android 切到深色，所有已打开的 Linux 应用会在几秒内变暗，无需重启。
- **GTK 3** 使用重新着色的 adw-gtk3；**GTK 4 / libadwaita** 由 Tessera 自带的设置 portal 处理；**Qt** 使用其 GTK 主题；**LibreOffice** 使用现代 GTK 前端；**Firefox** 和 Chromium 系应用也会跟随明暗模式。
- 所有应用都用**白色圆角指针**（Bibata）替代 X 自带的尖锐黑色箭头。
- 主题可按应用关闭：长按任意应用打开 **外观与图形** 即可将其排除。

### 🖥️ 想要桌面时，就给你一整个桌面
搜索栏旁的**桌面按钮**能打开 Linux 桌面，入口和其他应用一样（安装、权限、图形设置）。窗口可以移动、吸附到半屏和最小化，风格取自 addy-dclxvi 的 Circela xfwm4 主题并用手机配色重绘：标题栏与应用本身一致、按钮尺寸适合手指点按，后面是你自己的壁纸。悬浮的 Material 程序坞（横屏时位于左侧）包含带搜索的开始菜单、每个已打开窗口的按钮（长按可最大化、吸附或关闭）和时钟。从开始菜单打开的应用运行在桌面之内，并遵循桌面的权限。它的文件按钮和文件夹图标会打开完整的文件管理器 Thunar，应用里的“打开文件夹”也会跳转到这里。桌面使用 xfwm4，第一次打开时会自动安装。

### 🧩 你的主屏幕你做主，还支持小部件
长按主屏幕可以进入 **编辑布局**、**主屏幕设置** 和 **小部件**。你可以把图标拖成任意顺序，选择每行显示几个以及图标大小，按名称、最近使用或分类排序，隐藏应用，还能给任意图标单独设置颜色。

提供四类小部件，既可用于 Tessera 主屏幕，也可添加到手机桌面：**应用**、**运行中的应用**（点击可跳到对应窗口）、**本机状态**（内存和存储圆环）和**快捷命令**。每个小部件都有各自的设置；在 Android 12 及以上，手机桌面上的小部件会采用壁纸配色。

### 🔍 按应用实时缩放
在窗口面板中滑入并拖动 **缩放**：拖动过程中应用就会按新尺寸重新布局，从紧凑小尺寸到便于触控的大尺寸，并为下次打开记住设置。

**屏幕看起来模糊？** 在同一页面就能解决。选择你喜欢的尺寸并重启应用，它就会按手机原生分辨率绘制，并由应用自己放大界面（GTK、Qt 和 Firefox），而不是被拉伸，文字和视频更清晰、不闪烁。之后滑块依然实时生效；新的尺寸默认持续到应用关闭，也可以选择永久应用或仅在本次会话应用。

### 📁 真正的文件管理器
**文件** 标签页可以并排浏览手机存储和整个 Linux 系统：复制、移动、压缩、解压、编辑文本、修改权限、用 Android 或 Linux 应用打开文件，也可以以 root 身份浏览。

### 📥 从文件安装：.deb、.flatpak、AppImage
对于两个商店里都没有的应用，先下载文件，然后在**文件**中点击它（商店、安装记录页面和菜单中都有**从文件安装**入口，会带你到下载目录）：

- **.deb**：apt 会连同依赖一起安装。
- **.flatpak**：厂商自行发布的构建，不在 Flathub 上。flatpak 会安装它，运行时从 Flathub 获取，之后它会像普通 Flathub 应用一样出现在你的应用列表中。
- **AppImage**：Tessera 会把它一次性解压到 Linux 中，并用自己的图标和权限加入应用列表。无需 FUSE，也不用每次启动都加 `--appimage-extract-and-run`。必须是 arm64（aarch64）版本，不是的话 Tessera 会提示。

### 🔗 从任意 Android 应用“在 Linux 中打开”
Tessera 已接入 Android 的**打开方式**和**分享**菜单：你可以从任意应用发送照片、文档或链接，然后选择对应的 Linux 应用，或在**所有应用**中任意挑选。文件会被复制到 Linux 主目录下的 `From-Android`。在 Android 12 及以上，点击网页链接会交给默认浏览器，因此要把链接发到 Linux 请使用**分享**。

### 📲 反过来：从任意 Linux 应用“在 Android 中打开”
在 Linux 应用里点击网页链接会打开 Android 的**打开方式**：可以选择手机上的浏览器和应用，也可以选**在 Linux 中打开**。电话号码、邮箱地址和地图链接会交给手机处理。Linux 应用在打开文件时也会列出**在 Android 中打开**，因此 Linux 里的 PDF 或照片可以直接交给 Android 应用。如果希望链接留在 Linux 中，请到 设置 → **在手机上打开链接**。

### 🎵 Linux 播放器接入手机媒体控制
支持 MPRIS 的 Linux 音乐或视频播放器（VLC、mpv、大多数 Spotify 客户端等）会出现在 Android 原生播放器的位置：通知栏、锁屏和耳机按键。播放、暂停、切歌都能控制播放器。此外，授予 **麦克风** 权限后，应用可以录制手机的声音，插入的 USB 音频接口也包括在内。

### 📊 任务管理器
列出所有 Linux 进程、每个应用的实时 CPU 和内存占用，应用卡片上直接提供两步确认的**结束任务**。它能看见 Tessera 运行的一切，包括它自己的 X 服务器和 root 辅助进程，甚至上一次运行残留的进程。

**会话**页面用仪表显示每个运行中应用的 CPU 和内存、使用 GPU 时的标记，以及整机 GPU 仪表。应用输出位于标题栏的**日志**中。

### 🪟 每个 Linux 应用都是真正的 Android 应用
- 每个应用都有**自己的窗口**和**自己的最近任务卡片**，带名称和图标；上滑即可关闭。
- 会打开多个窗口的应用（比如浏览器的第二个窗口、设置对话框）会得到**每个窗口一张最近任务卡片**。
- 可以把 Linux 应用**固定到手机桌面**，和普通 Android 应用放在一起。
- 不需要在小小的 VNC 画面里操作桌面：应用会铺满屏幕，以可读的尺寸显示。

### ⌨️ 原生体验，而非勉强模拟
- 在 Linux 应用中点击文本框时，**Android 键盘会自动弹出**，离开时自动收起。Tessera 通过应用的辅助功能事件来判断。
- **剪贴板双向互通**，Linux 和 Android 应用之间可以互相复制粘贴。
- **声音**通过 Android 按应用播放。
- **触控就是触控**：在 Firefox 中用双指滚动和缩放，也可以在应用侧边菜单中切换到触控板或鼠标模式，此时**长按即右键**。
- 每个窗口都有侧边菜单（从边缘滑入），补足手机缺少的按键：右键、Esc、Enter、Tab、Ctrl+C、Alt+Tab、F11。
- **游戏操控**：在游戏侧边菜单中开启，提供映射 WASD 的虚拟摇杆、鼠标视角区域，以及按住生效的射击、奔跑、跳跃、换弹按钮，让原本需要键鼠的第一人称游戏也能触屏畅玩。

### 🚀 骁龙手机上的真正 GPU 加速
- Tessera 自带 Mesa 构建：**Turnip**（面向 Adreno GPU 的 Vulkan 驱动，直接对接 Android 的 GPU 驱动接口）以及基于它的 **Zink**（OpenGL）。应用无需配置即可获得 **OpenGL 4.6 与 Vulkan**；在 Adreno 740 上 glxgears 约 240 fps。
- **全分辨率下同样快**：帧通过共享内存以整块方式无撕裂地送到屏幕。在 1440×2994 下，glxgears 从 70 提升到 166 fps，glmark2 从 71 提升到 159。
- **Firefox 用上 GPU**：Tessera 会在 GPU 会话中开启它的 GPU 绘制，滚动和视频更流畅，视频播放与声音保持同步。
- **按应用修复图形问题**：长按应用图标（**外观与图形**）可以关闭其 GPU，或按现象启用驱动问题规避方案（“修复黑色色块”“修复闪烁”等）。
- **Flathub 应用同样适用**：同一套驱动会加载进 Flathub 运行时。

### 🔒 每个应用独立沙箱
- 每个应用都运行在独立容器中，**只获得被授予的权限**：指定文件夹（只读或读写）、网络、声音、显示、设备等。一切都可以在应用页面中修改。
- 三种引擎，应用页面会如实告诉你每种引擎能强制执行哪些权限：
  - **PRoot 模式**：适用于任何手机，无需 root，隔离为尽力而为。
  - **Chroot 模式**（Magisk、KernelSU 及其分支如 SukiSU，或 APatch）：通过内核 namespace 和普通用户执行所有权限限制，速度也更快。
  - **Droidspaces 模式** *(需要 root)*：在你自己创建的容器中运行应用，详见[下方](#-使用-droidspaces-运行你自己的容器新功能实验性)。

### 🧊 使用 Droidspaces 运行你自己的容器 *(新功能，实验性)*
已经在用 [Droidspaces](https://github.com/ravindu644/Droidspaces-OSS) 运行 Linux 容器？在安装设置中选中它，Tessera 就能像运行自己的容器一样运行其中的应用：每个应用独立 Android 窗口、独立的最近任务卡片、主题、声音、GPU 和按应用权限。
- **Debian、Ubuntu 及其衍生版**：Debian、Ubuntu、Kali、Mint 等基于它们的系统。安装设置会识别容器类型，并阻止 Tessera 暂不支持的容器（Arch 在[路线图](docs/ROADMAP.md#phase-8-droidspaces-containers)中）。如果容器缺少 Tessera 启动器需要的工具，点**安装 util-linux** 即可补上。
- **每个容器有各自的应用。** 应用标签页只列出所选容器里的内容，包括它自己的菜单项，不会混入其他位置安装的应用。
- **使用正确的软件源。** 商店会读取容器自己的软件源：对应版本的 Debian 源、Ubuntu 及其衍生版的 Ubuntu 源、Kali 的 Debian testing 源。当某个衍生版缺少所需软件包时，会以低优先级使用 Debian 13 的源补缺，绝不会替换系统已有的软件包。
- **容器内也能用 Flathub**，使用容器自己的 Flathub 配置。
- 它**不如 chroot 模式安全**：容器中的其他部分可以访问所有应用的窗口，应用也能看到容器里的全部设备。对于不信任的应用请使用 chroot 模式。详见 [docs/DROIDSPACES.md](docs/DROIDSPACES.md)。

### 📺 投屏到电视，把手机当触控板
- 通过有线或无线显示把应用投送到电视或显示器，并选择适合的分辨率。
- 手机变成 **Material 3 触控板**：移动、轻点点击、按住拖动、双指滚动或右键，手指下方还有会亮起的点阵。需要输入文字时键盘依然会自动弹出。

### 🔌 USB 设备、移动硬盘与刷机工具 *(实验性)*
- 把 USB 设备授权给应用后，Tessera 会请求 Android 权限并在启动时把它交给应用。应用在内部照常通过 libusb 使用它，即使是在 Android 通常完全禁止应用访问 USB 的 PRoot 模式下也可以。
- **全部 USB** 适用于 fastboot、adb、heimdall、EDL 等工具：chroot 模式下总线是实时共享的，因此手机重启进入 fastboot 后即使设备号变了也依然可见。
- **USB 移动硬盘和 SD 卡**会出现在 Linux 文件管理器查找的位置。
- **对本机执行 adb** *(权限项，默认关闭，需要 root)*：Linux 应用可以像电脑一样对这台手机运行 adb。

### 🖱️ 把手机当成电脑触控板
- 通过蓝牙与电脑配对，或用 USB 连接（需要 root），手机就能变成那台电脑的**触控板和键盘**，电脑端不需要安装任何软件。

### 🧰 周边功能一应俱全
- **终端**与 **Root shell**：完整的 Linux shell，[类似 Termux](#-完整的-linux-shell就像-termux-同时集成-anlinux-和-andronix)，带扩展按键和双指缩放。
- **快捷方式**：把你自己的命令做成图标，可在终端或窗口中运行，并可选择以 root 身份运行。内置 Claude Code，首次运行时会自动安装。
- **各种方式安装的应用都会显示**：在终端里用 apt 安装的、下载的 .deb，全部列出。
- **缺少库？** 当应用因为缺少库、程序、Python 模块或 GObject typelib 而停止时，Tessera 会说明缺少什么，找到包含它的 Debian 软件包，安装后重新打开应用。
- **使用你网络的 DNS**：Linux 使用 Android 的 DNS 服务器，因此只允许自家解析器的 VPN 和网络也能正常工作。也可以在配置编辑器中自定义并持久保存。
- **备份与恢复**：安装设置可以把整个 Linux 系统（包括应用和主目录）保存为一个文件，重装后直接恢复，不必重新下载所有内容。
- **新版本提醒**：Tessera 每天检查一次发布版本，有新版本时会告知更新内容。它不会自动下载或安装，也可以关闭。
- **低功耗模式**：为慢速手机和平板准备，关闭 Tessera 栏后方的模糊效果。
- **按应用合成**：针对在应当透明的地方画出黑块的 GTK 4 应用。长按应用图标 → 外观与图形。
- **按应用选择触控或鼠标**：每个应用都会记住其窗口面板中选择的输入模式。
- **为应用设置按键**：主屏幕图标通过 intent 启动应用，按键映射工具也能发送该 intent，详见 [FAQ](#faq)。
- **启动器支持预测性返回**：返回滑动时页面会缩小并跟随手指。
- **配置编辑器**：无需终端即可编辑 .bashrc、apt 源、hosts 等文件。
- **后台持续运行**：前台服务维持会话运行，安装设置可一键解除 Android 的后台进程限制（需要 root），或显示对应的 adb 命令。
- **Material 3 Expressive** 设计，支持动态配色、模糊效果，以及自定义标签页、固定项和收藏。
- **懂 Tessera 工作原理的帮助**：首次运行有引导；应用出问题时，Claude Code 快捷方式会获得 Tessera 的架构说明、已知故障模式以及刚刚关闭的应用输出——容器无法读取 Android 日志，所以 Tessera 会主动收集。安装设置 → **复制诊断信息** 可以把同样的内容放到剪贴板，供其他助手使用。还会帮你起草错误报告，是否发布完全由你决定。

## 快速上手

**系统要求：** Android 7 或更高版本、arm64 手机（提供 32 位 ARM 和 x86_64 构建，但未测试）、几 GB 可用存储空间。GPU 加速需要骁龙（Adreno）GPU。Root 为可选项。已在小米 13 Ultra 和三星 Galaxy S26 Ultra（均为 Android 16）上测试；chroot 模式在 Magisk 和 SukiSU 下测试通过。

1. 下载 APK：[tessera-v0.9.0-zh-CN.apk](https://github.com/lc234c/tessera-linux-zh_cn/releases/download/v0.9.0-zh-CN/tessera-v0.9.0-zh-CN.apk)
   （测试版，该 APK 使用调试证书签名；如需自行构建请见下文）。
2. 打开 Tessera，进入**安装设置**并安装 Debian。被询问时允许它解除后台进程限制，以免 Android 停止你的应用。
3. 打开**商店**，安装一个应用，然后点击它。

Tessera 无法上架 Google Play：它故意以 Android 9 的 API 级别为目标，因为更新的级别禁止从应用存储目录运行程序，而 Linux 正需要放在那里（Termux 也做出了同样的取舍）。

## 当前状态

| 功能 | 状态 |
|---|---|
| Debian 安装、终端、后台服务 | ✅ 可用 |
| 图形应用独立窗口、每个窗口一张最近任务卡片 | ✅ 可用 |
| 声音、双向剪贴板、自动键盘 | ✅ 可用 |
| Firefox、VS Code、HandBrake | ✅ 可用，支持 GPU 加速 |
| 商店、安装管理、通过 apt 或 .deb 安装的应用 | ✅ 可用 |
| 0.8.0 新增：.flatpak 文件、AppImage、备份恢复、在 Android 中打开、媒体控制、麦克风、合成、更新提醒 | 🧪 新功能；已完成构建和单元测试，尚未在真机上确认 |
| PRoot 模式下的 GPU 加速（Turnip + Zink） | ✅ 在 Adreno 740 上可用 |
| 带 root 的 chroot 模式 | ✅ 在 Magisk 和 SukiSU（自 0.5.5 起支持 KernelSU 分支）下可用，含 GPU |
| Droidspaces 容器（Debian、Ubuntu、Kali、Mint…） | 🧪 新功能；Debian 和 Flathub 应用已在 Kali 容器中验证；Ubuntu 尚未运行；Arch 和本机 adb 尚未测试 |
| Flathub 应用（商店安装、启动、GPU） | ✅ PRoot 和 chroot 下可用；Droidspaces 下已在 Kali 容器中验证 |
| 桌面（xfwm4、程序坞、开始菜单、壁纸） | ✅ 可用 |
| Material You 主题、实时深色模式（GTK、libadwaita、Qt、LibreOffice、Firefox） | ✅ 可用 |
| 按应用实时缩放、白色指针、窗口面板 | ✅ 可用 |
| 文件标签页、任务管理器 | ✅ 可用 |
| 游戏操控（摇杆、鼠标视角、按住按钮） | ✅ 可用；已用 Flathub 的 AntWare 测试 |
| 投屏到电视并把手机当触控板 | ✅ 可用 |
| 把手机当电脑触控板（USB、蓝牙） | ✅ 可用 |
| PRoot 应用的 USB 设备、刷机工具的全部 USB | 🧪 实验性 |

逐项详情见 [docs/ROADMAP.md](docs/ROADMAP.md)。

## 工作原理

```mermaid
flowchart LR
    subgraph Android["Tessera (Android app)"]
        UI["启动器、商店、安装设置<br/>(Jetpack Compose, Material 3)"]
        SM["会话管理器<br/>每个应用一个容器"]
        X["Termux:X11（我们的分支）<br/>每个应用一个 X 服务器，每个 X 窗口一个 Android 窗口"]
        UI --> SM --> X
    end
    subgraph Box["容器"]
        Deb["Debian 13"]
        App["Linux 应用"]
        Mesa["Mesa: Turnip + Zink"]
        App --> Mesa
    end
    subgraph Flat["Flathub 应用（独立根目录）"]
        Rt["运行时位于 /usr"]
        FApp["应用位于 /app"]
    end
    Box -. "共享会话：<br/>X socket、D-Bus、声音、主题" .- Flat
    FApp --> Mesa
    SM -- "PRoot（无需 root）<br/>或 chroot + namespace（需要 root）" --> Box
    App -- "X11 socket" --> X
    Mesa -- "/dev/kgsl-3d0" --> GPU["Adreno GPU"]
```

- **容器：** PRoot 针对 Android 从源码编译并随 APK 分发；chroot 模式使用私有 mount namespace（未授予网络时还使用 network namespace）、最小化的 /dev 和普通用户。
- **显示：** 每个应用拥有独立的 X 服务器和 display，应用之间看不到彼此的窗口。一个小型窗口管理器让应用保持全屏；Tessera 跟踪窗口，为每个窗口分配独立的 Android 任务。
- **Flathub 应用：** Debian 的 flatpak 负责安装；Tessera 在独立根目录中运行它们（运行时在 /usr，应用在 /app），与会话辅助程序并存，共享 X socket、D-Bus 和声音，不使用 bubblewrap。Droidspaces 则在所选容器内为每个应用创建私有 mount namespace 来构建这套根目录；该代码路径已实现，但仍需真机测试。
- **主题：** 每个会话一套主题（按 Android Material 配色重新着色的 adw-gtk3）、xsettingsd，以及会话总线上的小型设置 portal；Android 配色变化时实时重写。
- **图形：** Zink 的帧以图像形式送达 X 服务器（Kopper 与 Vulkan 的软件呈现路径），因为 Android 没有为它们提供共享缓冲区路径。
- **权限**来自按应用的清单（[见下文](#应用清单），用户在应用设置中修改，并与应用分开存储。

## 应用清单

每个启动器条目都是一个清单：启动什么，以及可以访问什么。

```json
{
  "id": "gimp",
  "name": "GIMP",
  "category": "Graphics",
  "gui": true,
  "exec": ["/usr/bin/gimp"],
  "permissions": {
    "display": true,
    "network": false,
    "devices": ["/dev/dri/renderD128"],
    "filesystem": [
      { "path": "/storage/emulated/0/Pictures", "mountAt": "/home/user/Pictures", "readOnly": false }
    ]
  }
}
```

商店安装时会根据应用的 desktop 文件自动写入清单，并配置适合其分类的权限。带有 `"desktop": true` 的清单表示整个桌面：它的 `exec` 是窗口管理器，从开始菜单打开的应用都运行在它内部（参见 `apps/desktop.json`）。

## 构建

需要 JDK 17 和带有 NDK 29.0.14206865 与 CMake 3.31.6 的 Android SDK。

```
scripts/proot/build.sh                # 一次：编译 PRoot 到 app/src/main/jniLibs
scripts/x11/build-native.sh           # 一次，在 Linux 或 WSL 上：X 服务器 + xkb 数据到 build/x11
sudo scripts/gpu/build-mesa.sh        # 可选，在 Linux 或 WSL 上：GPU 驱动
sudo scripts/usb/build-usb.sh         # 可选，在 Linux 或 WSL 上：USB 桥接
scripts/theme/build-theme.sh          # 可选，任意有 curl 的环境：Linux 应用的 GTK 主题
./gradlew assembleDebug testDebugUnitTest
```

本分支已将 `third_party/termux-x11` 源码直接内嵌进仓库，无需再执行 `git submodule update --init`。原生部分需要 Linux 主机（WSL 也可以）；应用本身可在 Windows、macOS 或 Linux 上构建。缺少可选部分时，只是没有 GPU 加速或 USB 桥接。原生部分详情见 [docs/native-binaries.md](docs/native-binaries.md)。

Debug 构建比 Release 慢很多（可调式的应用不会启用 Compose 优化）。如果要在手机上用 Debug 构建测试性能，`./gradlew assembleProfile` 会构建一个使用调试密钥签名的 Release 版本，可以直接覆盖安装 Debug 构建并保留数据。

Release 构建（`./gradlew assembleRelease`）使用项目根目录下的 `keystore.properties` 中的密钥（`storeFile`、`storePassword`、`keyAlias`、`keyPassword`，切勿提交）或 `TESSERA_KEYSTORE*` 环境变量签名；两者都没有时使用调试密钥。GitHub Actions（[build.yml](.github/workflows/build.yml)）会在每次推送时从源码构建所有内容，并且仅当配置了 `TESSERA_KEYSTORE_BASE64`、`TESSERA_KEYSTORE_PASSWORD`、`TESSERA_KEY_ALIAS` 和 `TESSERA_KEY_PASSWORD` 密钥时，才会为 `v*` 标签发布 Release；否则需要手动签名并发布。

## FAQ

**需要 root 吗？** 不需要。所有功能都能在 PRoot 模式下使用。Root 只是额外提供 chroot 模式，它可以正确强制执行权限，运行也更快。

**它能替代 Termux、AnLinux 或 Andronix 吗？** 就 Linux shell 和 Linux 应用而言，可以：终端是完整的 Debian shell（apt、ssh、git、编译器、服务器），PRoot 像 AnLinux 和 Andronix 一样无需 root，有了 root 还能得到真正的 chroot。图形应用会在独立窗口中打开，而不是 VNC 桌面。它没有的是 Termux 自己的插件，比如 Termux:API。

**哪些应用可以运行？** Debian 目录中的桌面应用、Flathub 的 arm64 应用，以及你用 apt 或 .deb 安装的任何 arm64 内容。VS Code 这类 Electron 应用也能运行。

**Flatpak 依赖 bubblewrap，这里怎么运行 Flathub？** Flatpak 只负责安装；Tessera 自己运行应用，用 PRoot 或 mount namespace 替代 bubblewrap 构建每个应用的文件系统（运行时在 /usr，应用在 /app）。Droidspaces 在按应用的 namespace 中做同样的事。这也意味着没有 Flatpak 沙箱：改由 Tessera 自己的按应用权限来管控。

**为什么不上架 Google Play？** Play 要求更新的 target API 级别，而这些级别禁止从应用存储目录运行程序，这正是 Linux 所需要的。F-Droid 没有这种限制。

**在 KernelSU 或 SukiSU 下使用 chroot 模式，安装报错 “inaccessible or not found” 或下载后停止。** 这些都是 0.5.4 及更早版本的问题，请升级到 0.5.5。这些故障可能导致系统没有 DNS 服务器，0.5.5 也会在下次启动任何内容时自动修复。

**可以用按键启动应用吗（Key Mapper 等）？** 可以。添加一个向 **activity** 发送 intent 的动作：action 为 `com.daryan.tessera.LAUNCH_APP`，package 为 `com.daryan.tessera`，class 为 `com.daryan.tessera.MainActivity`，并附加字符串 extra `app_id`，值为应用的 id。id 可以在 安装设置 → 复制诊断信息 中每个应用名称旁找到；Flathub 应用为 `flathub-` 加小写的 Flathub id（如 `flathub-org.kde.konsole`），AppImage 为 `appimage-` 加其名称。

**Linux 应用能通过 USB 音频接口录音吗？** 通过声音的麦克风权限可以：接口插入时由 Android 录音，应用将它视为 PulseAudio 输入（双声道）。不能作为原始 ALSA 设备使用：Android 不开放这些设备，因此应用的 ALSA 设备列表为空；请在应用中选择 PulseAudio。

**应用在后台被停止。** Android 12 及更高版本限制后台进程。安装设置会显示该限制是否开启，并可一键解除（需要 root），或提供对应的 adb 命令。

**开启 GPU 后应用绘制异常。** 长按图标，打开外观与图形，尝试与现象相符的修复选项，或关闭该应用的 GPU。

**应用启动不了又不知道原因。** 错误通常记录在 Android 日志中，而容器无法读取它，所以 Tessera 会保存最近关闭应用的输出以及工作原理说明。打开 Claude Code 快捷方式即可读取两者，也可以用 安装设置 → 复制诊断信息 粘贴给任意 AI。如果不希望保留任何内容，可以在安装设置中关闭；这些文件不会自行离开手机，其中会包含你的应用和文件夹名称。

## 致谢

感谢每一位报告问题或提出需求的人，是你们塑造了 Tessera。0.8.0 特别感谢：[ @gaussandhisgun](https://github.com/gaussandhisgun)（桌面鼠标支持、合成、低功耗模式、MPRIS、跨 Linux 与 Android 打开链接和文件）、[@imhemish](https://github.com/imhemish)（.flatpak 文件）、[@Vikranttiw](https://github.com/Vikranttiw)（AppImage）、[@ClockGen](https://github.com/ClockGen)（备份与恢复）、[@fouadd123](https://github.com/fouadd123)（为应用设置按键）、[@Leeroyy42](https://github.com/Leeroyy42)（声音输入）、[@rajnishrtx6090](https://github.com/rajnishrtx6090)（Adreno 710）、[@PankajGautam04](https://github.com/PankajGautam04)（Angelfish）、[@gaetanolip](https://github.com/gaetanolip)（Chrome）、[@ThierryTouin](https://github.com/ThierryTouin) 与 [@dezzezer](https://github.com/dezzezer)（Flathub 上的 VSCodium 和 Electron 应用），以及 [@FinallyCanuck](https://github.com/FinallyCanuck)（Pixel Tablet 安装）。

## 许可证

Copyright (C) 2026 Daryan Kamaran Karim

本程序是自由软件：你可以根据自由软件基金会发布的 GNU 通用公共许可证第 3 版或（你选择的）任何更新版本的条款重新分发和/或修改它。详见 [LICENSE](LICENSE)。

本程序分发时希望它有用，但不提供任何担保，甚至不包括对适销性或特定用途适用性的默示担保。

### 第三方组件

| 组件 | 许可证 | 用途 |
|---|---|---|
| [PRoot](https://github.com/termux/proot)（Termux 分支） | GPL-2.0-or-later | 容器引擎，由 `scripts/proot/build.sh` 构建 |
| [talloc](https://talloc.samba.org) | LGPL-3.0-or-later | PRoot 依赖（`scripts/proot/talloc-compat.c` 改编自 Samba） |
| [Termux:X11](https://github.com/termux/termux-x11)（[我们的分支](https://github.com/daryan044/termux-x11)） | GPL-3.0 | X 服务器与图形窗口 |
| [Mesa](https://mesa3d.org) | MIT | GPU 驱动（Turnip、Zink），由 `scripts/gpu/build-mesa.sh` 构建 |
| [libusb](https://libusb.info) | LGPL-2.1-or-later | PRoot 应用的 USB 支持，由 `scripts/usb/build-usb.sh` 构建 |
| [adw-gtk3](https://github.com/lassekongo83/adw-gtk3) | LGPL-2.1 | Linux 应用的 GTK 3 主题，由 `scripts/theme/build-theme.sh` 打包 |
| [Bibata Cursor](https://github.com/ful1e5/Bibata_Cursor) | GPL-3.0 | 白色指针，由 `scripts/theme/build-theme.sh` 打包 |
| [Flatpak](https://flatpak.org) / [Flathub](https://flathub.org) | LGPL-2.1-or-later / 按应用 | Flathub 应用（安装在容器内，不随 APK 分发） |
| [Termux terminal-emulator / terminal-view](https://github.com/termux/termux-app) | Apache-2.0 | 终端 |
| [Haze](https://github.com/chrisbanes/haze) | Apache-2.0 | 背景模糊 |
| AndroidX、Jetpack Compose、Material 3 | Apache-2.0 | UI |
| kotlinx.serialization | Apache-2.0 | 清单存储 |
| [XZ for Java](https://tukaani.org/xz/java.html) | 0BSD | 读取 .tar.xz 主题压缩包 |

---

原项目在开发过程中使用了 Claude Opus 5.5。
