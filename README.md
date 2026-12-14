<h1 align="center">iDroid — 天玑 9500 (MT6993) / Mali-G1-Ultra 适配版</h1>

<p align="center">
  基于 <a href="https://github.com/tiann/iDroid">tiann/iDroid</a> 的个人实验性分支，专注 <strong>联发科天玑 9500（MT6993）/ ARM Mali-G1-Ultra MC12</strong> 的 <strong>iPhone（iOS 27）</strong> 渲染性能、120 Hz 刷新率、相机管线与功耗优化。<br>
  <em>Experimental fork of <a href="https://github.com/tiann/iDroid">tiann/iDroid</a> for MediaTek Dimensity 9500 (MT6993) / ARM Mali-G1-Ultra MC12 (iPhone / iOS 27).</em>
</p>

<p align="center">
  <a href="https://github.com/520Yui940/iDroid/releases">下载适配版 APK (Pre-releases)</a> ·
  <a href="docs/gpu/mt6993-mali-g1-ultra.md">英文技术文档 & 编译/测试命令</a> ·
  <a href="docs/gpu/README.md">GPU 文档索引</a> ·
  <a href="https://github.com/tiann/iDroid">上游原版 iDroid</a>
</p>

---

## 本分支改了哪里（文件级对照）

GPU 运行时与着色器翻译改动（**WP-2 ~ WP-7**）均基于标准 Vulkan 能力探测启用，不硬编码特定机型；App 侧与宿主参数改动（**WP-1**、`UpdateCheck`、仅保留 iPhone 设备）面向本分支 APK 生效（`--frame-hint-cap N` 为可选命令行参数）。

| 阶段 | 修改的文件 / 补丁 | 解决的问题 |
|---|---|---|
| **WP-1** | `app/AndroidManifest.xml`、`app/jni/display.c`、`PanelView.java`、`gpu/host/frame_hint.hpp`、`gpu-host.cpp` | 标记 `appCategory="game"` 并在 `Surface` / `ASurfaceTransaction` 请求 `FIXED_SOURCE` 120 Hz，避免 OEM 强锁 60 Hz；为 `gpu-host` 新增 `--frame-hint-cap N` 以适配天玑 PowerHAL 5 线程 ADPF 上限。 |
| **WP-2** | `gpu/patches/metal2vulkan/0043-*`、`gpu/patches/reims-vgpu/0024-*` | 在缺少 `VK_EXT_attachment_feedback_loop_layout` 的驱动（Mali `r54p1`）上，通过 `VK_EXT_shader_tile_image` 解锁 Vulkan Dynamic Rendering。 |
| **WP-3** | `gpu/patches/metal2vulkan/0044-*` | 在 `HostOvers` 中加入 128-bit 内容摘要以跳过未变化的 `HostMemory` 重复拷贝，并收窄 `Coherence` flush/invalidate 范围以降低显存带宽。 |
| **WP-4 / 4.2** | `gpu/patches/metal2vulkan/0045-*`、`0047-*` | 将 `MTLStorageModeMemoryless` 映射到 Mali 的 `TRANSIENT_ATTACHMENT` + `LAZILY_ALLOCATED` 片上 Tile 内存；将延迟副命令缓冲（`STORE_OP_DONT_CARE`）严格限定在真正的 transient memoryless pass 上，常规 CoreAnimation pass 保持走高速主命令缓冲。 |
| **WP-5** | `gpu/patches/metal2vulkan/0046-*`、`gpu/patches/reims-vgpu/0025-*` | 修复 Mali 上两条 `cameracaptured` 计算管线拒绝：`rwppCornerResponseShort`（无格式整型 `Sint`/`Uint` 存储纹理切片写入）与 `H13FastBayerProc::generateImbMapPerThreadgroup`（模拟 simdgroup 草稿溢出 32 KiB 共享内存，溢出到 `PrivateArena`）；为被拒渲染管线补充数字附件格式日志。 |
| **WP-6** | `gpu/patches/metal2vulkan/0048-*` | 跳过紧跟 `PassHomeBarriers` 之后的重复 `ALL_COMMANDS → ALL_COMMANDS` pass 起始全局内存屏障；将附件进出布局转换收窄到 `COLOR_ATTACHMENT_OUTPUT` / `EARLY\|LATE_FRAGMENT_TESTS`（不再阻塞 Mali Vertex/Tiler 队列），并在 `PassHomeBarriers` 源阶段排除 `COMPUTE_SHADER`。 |
| **WP-7** | `gpu/patches/metal2vulkan/0049-*`、`gpu/host/display_out.hpp`、`gpu/host/gpu-host.cpp` | 为 `heap_image_requirements` 增加 2,048 条有界缓存，避免重复查询 Mali 驱动；当 App 切到后台无画面（`the app has no surface`）时自动将 `present()` 限频至 `500 ms`（≤ 2 FPS）并在切回前台时 0 ms 秒醒，实测后台渲染功耗下降约 **99%**。 |
| **WP-8** | `gpu/host/frame_hint.hpp`、`gpu/host/gpu-host.cpp`、`app/src/dev/idroid/panel/CameraLink.java` | 动态解析 Android API 35 `reportActualWorkDuration2`（CPU+GPU 时长上报）与 API 36 `createSessionUsingConfig(graphicsPipeline=true)` + `notifyWorkloadSpike(cpu+gpu)`，解决天玑 GED 在离屏 Vulkan 短滑时把 Mali-G1-Ultra 锁死在 `390 MHz` 偷懒的问题（0.45 秒内拉升至 `1352 MHz / STACK 884 MHz`，滑完立刻回落 `26 MHz`）；为 `CameraLink` 预览流探测并显式设置 `CONTROL_AE_TARGET_FPS_RANGE`（优先 `[30, 30]`），避免 Camera2 默认 `[5, 30]` 在室内把相机取景器砍到 10 FPS。 |
| **Fork App** | `UpdateCheck.java`、`Device.java`、`Gpu.java`、`PerfHud.java`、`values*/strings.xml` | 应用内更新源改指本仓库 `520Yui940/iDroid`（不拉原版覆盖）；设备列表仅保留 **iPhone 14（iOS 27.2.1）** 并裁掉 macOS/Watch 驱动包；设置页新增 **120 Hz** 刷新率选项（自动 / 120 Hz / 60 Hz / 30 Hz）与 **内置性能悬浮窗**（FPS / 帧耗时 / 可用内存 / 电池温度）；预发布 APK 使用独立包名 `dev.idroid.mt6993`（**iDroid MT6993**），可与官方 `dev.idroid.panel` 并存不覆盖旧固件。 |

## 真机实测数据（天玑 9500 / Mali-G1-Ultra，1260×2800 @ 120 Hz）

| 实测指标（`gpu-host.log`） | 初始基线 | WP-5.1 | **WP-6 / WP-7 + `512 MiB` / `5 线程` ADPF** |
|---|---|---|---|
| 全程平均帧中位延迟 (`avg_median_ms`) | `17.7 ms` | `15.1 ms` | **`8.9 ms`**（轻滑 `6.0 ms`，峰值 **118 FPS / 0 掉帧**） |
| 1% Low 极端尖峰 (`max_longest` / `p99 delivery`) | `214.1 ms` / `197 ms` | `133.5 ms` | **`70.8 ms` / `53 ms`**（115 FPS 滑动段 `p99 = 3–6 ms`） |
| 重负载 `backboardd` 渲染吞吐 | `907.8 ms/s` | `904.4 ms/s`（峰值 `23.4 ms` @ `1,845` pass / `11,417` draw） | **`797.0 ms/s`**（峰值 `15.4 ms` @ `2,807` pass / `23,311` draw，83 FPS） |
| 切后台无画面渲染（`no surface`） | `11–40 CBs/s`（2 分钟掉 `54 mAh`） | `11–40 CBs/s` | **8.20 秒仅 `2` 帧**（CPU `0.9 ms`、GPU `6.9 ms` —— **-99%**） |
| 短滑 GPU DVFS 响应（`/proc/gpufreqv2`） | 短滑 1.5 s 锁在 `390 MHz`（`95%` 占用） | 同左 | **WP-8：0.45 s 内拉至 `1352 MHz / STACK 884 MHz`**，滑完立刻回落 `26 MHz`（电池 `32.2°C`） |
| 相机计算管线拒绝（`rwppCornerResponseShort`、`H13FastBayerProc`） | `2` | `0` | **`0`**（0 次 `VK_ERROR_DEVICE_LOST`） |

## 已知问题与使用建议

- **切勿点击 iOS 内置屏幕录制**：本分支 Windows 重打包的 APK 沿用了上游 `v0.6` 的 `reims-graphics.bundle`（缺少需 macOS 编译的 PR `#1326` 修复），录屏 3-2-1 倒数结束后会触发 `-[IOSurfaceSharedEventListener dispatchQueue]: unrecognized selector` 导致重启，并可能使 `mediaplaybackd` 卡入 ~98% 单核死循环导致发热降频。**请使用安卓自带录屏**；如误触，从最近任务划掉重启 App 即可恢复。
- **文件管理器（Files.app）**：本地文件无法保留属于上游 `ikernel` / `fileproviderd` 限制。
- **上游未支持的 3 项 GPU 特性**：`fragmentTransformYUV`（`MTLPixelFormat 546`）、`StyleEngine::Apply`（`ArgumentBufferTextures`）、以及相机 MPS 后处理 `cnnConvWinograd_8x8_3x3_32x32_256`（需要 Mali `r54p1` 未暴露的 `VK_KHR_maintenance8`）。
- **首次进入 iOS 切中文**：因随包 `libfwprep.so` 为 `v0.6`（不含自动同步系统语言命令），请在 iOS 里进入 **Settings → General → Language & Region** 手动添加简体中文。
- **不插电省电 & 稳帧建议**：长按桌面 **iDroid MT6993** 图标 → **设置 → 刷新率切 `60 Hz`**（必要时将显示质量降一档），可把前台 GPU/CPU 功耗大致减半，并显著减少桌面文件夹重模糊动画掉帧。
- 详细英文技术说明、可复现编译/单测/遥测命令见 **[docs/gpu/mt6993-mali-g1-ultra.md](docs/gpu/mt6993-mali-g1-ultra.md)**。

---

## About Upstream iDroid / 关于上游原版 iDroid

iDroid runs an unmodified iOS system on Android — up to the Home Screen and apps — natively
on your phone's arm64 CPU, inside an ordinary app, without root or flashing. There is no CPU
emulation and no hypervisor: a small program, `ikernel`, stands in for Apple's XNU kernel.

> **Work in progress.** Expect rough edges and missing features. iDroid contains no Apple
> software: the app downloads the firmware directly from Apple's servers onto your device.

## Demo

<p align="center">
  <a href="https://youtube.com/shorts/Af5EwiU-crM">
    <img src="https://img.youtube.com/vi/Af5EwiU-crM/maxresdefault.jpg" alt="iOS 27.2 running on Android in an ordinary app" width="600">
  </a>
</p>

<p align="center">
  <a href="https://youtube.com/shorts/Af5EwiU-crM">Watch on YouTube Shorts: iOS 27.2 running on Android in an ordinary app</a>
  · Interactive preview at <a href="https://idroid.run/">idroid.run</a>
</p>

## What it can do

- **Ordinary app, no flashing or root.** Your Android system and data stay untouched.
  Switching away keeps iOS running in the background; force-stopping or uninstalling the app
  shuts it down cleanly.
- **Native speed.** iOS code runs directly on your phone's CPU with no instruction
  translation. After initial setup, iOS boots to the Home Screen in under a minute.
- **Hardware-accelerated graphics (up to 120 FPS).** On supported GPUs, Metal runs on your
  phone's GPU via Vulkan at up to your screen's refresh rate; otherwise iOS falls back to
  CPU rendering.
- **Full-screen touch, gestures, keys, and sound.** Displays edge-to-edge around camera
  cutouts, supports iOS edge swipes (Home, Control Center) and Android volume keys, and
  plays iOS audio through your speaker.
- **Internet access.** iOS apps share your Android device's outbound network connection,
  while internal listening services stay confined to loopback.
- **Install `.ipa` apps.** Share an `.ipa` file to iDroid or open it with *"Install in
  iOS"* to install unencrypted builds onto the Home Screen. (App Store downloads are
  encrypted and will not run.)

## How it works

Android phones and iPhones share the arm64 architecture, so iDroid replaces only the kernel:

- **`ikernel` plays XNU.** Every system call iOS makes is intercepted via `seccomp` and
  answered by `ikernel` (BSD calls, Mach IPC, IOKit, and more).
- **Real processes.** Each iOS process runs as a Linux process inside the app's sandbox,
  sharing kernel state through shared memory.
- **Metal on your GPU.** On supported GPUs, Metal is translated to Vulkan through
  [reims-vgpu](https://github.com/steelbrain/reims-vgpu) and `metal2vulkan`, with CPU
  rendering as fallback.
- **Hardware described, not emulated.** The display, touch, volume keys, speaker, and motion
  sensors (accelerometer, gyroscope, magnetometer, with device motion and which way up the
  phone is held, so the screen turns with it) are exposed directly to iOS as its own devices.

For technical details, see [docs/architecture.md](docs/architecture.md) and
[gpu/README.md](gpu/README.md).

## Requirements

The in-app setup guide checks your device automatically. See
[KNOWN-ISSUES.md](KNOWN-ISSUES.md) for current device and GPU compatibility.

| Requirement | Details |
| --- | --- |
| **Processor** | arm64 with LSE atomics |
| **Kernel** | Linux 4.19+ without pointer authentication. With it, Linux 5.13+ or a kernel with PAC key control backported (e.g. Android 5.10 GKI). |
| **Memory** | 6 GB RAM for iOS, 8 GB recommended. Support for 4 GB is experimental. Enable memory expansion if available. |
| **Free storage** | 50 GB free (less when using a local IPSW file) |
| **GPU** | Optional. Vulkan hardware rendering needs Android 11 or later and a supported GPU. Otherwise iOS draws on the CPU. |
| **Firmware** | iOS 27.2.1 for iPhone 14, downloaded from Apple's servers during setup (Apple's software, under Apple's license; complying with that license is up to you) |

## Getting started

1. Download the latest `iDroid-*.apk` from
   [Releases](https://github.com/tiann/iDroid/releases/latest), install it, and open it.
2. Follow the first-run setup guide:
   - **Check device:** checks processor, kernel, memory, storage, and GPU.
   - **Allow processes:** lifts Android's child-process ("phantom process") limit
     (Developer options on Android 13+, ADB on Android 12) and allows background running.
   - **Get firmware:** downloads the required firmware (~11 GB, resumable) from Apple's
     servers, or lets you pick a local IPSW file already on your phone.
   - **Prepare:** unpacks and prepares the firmware on the phone (about two minutes).
3. **Boot iOS.** The first boot takes a few minutes at the Apple logo, like setting up a
   newly restored iPhone. Later boots take under a minute and go straight to the Home Screen
   (there is no lock screen, and the side button does not lock).

### Running in Docker

You can also run iDroid on an `arm64` Linux host (Linux 5.13+) or an Apple Silicon Mac
(via OrbStack, Docker Desktop, or Colima) with at least 8 GB of RAM available to Docker
(on macOS, allocate at least 8 GB to the Docker VM) and ~40 GB free disk:

```sh
docker run --rm -it \
  --platform linux/arm64 \
  --security-opt seccomp=unconfined \
  -p 127.0.0.1:8080:8080 \
  -v idroid-data:/data \
  ghcr.io/tiann/idroid:latest
```

The image contains no Apple firmware: on first start, it downloads the required iOS
firmware (~11 GB) from Apple's servers into the `idroid-data` volume and prepares the
rootfs; subsequent runs reuse that volume. Once booted, open http://127.0.0.1:8080 for the
interactive web viewer. See [Dockerfile](Dockerfile) and
[docker-compose.yml](docker-compose.yml) to build locally or mount optional guest
components.

### Troubleshooting & bug reports

Read [KNOWN-ISSUES.md](KNOWN-ISSUES.md) before opening an issue. To share logs for a bug
report, long-press iDroid's icon → **Settings** → **Share logs** right after the problem
(before reopening the app, as each boot overwrites the log) and attach the ZIP to a
[bug report](https://github.com/tiann/iDroid/issues/new/choose).

## Documentation

Want to build iDroid from source, inspect how it works, or contribute?

| Document | Contents |
| --- | --- |
| [docs/building.md](docs/building.md) | Building from source, deploying from a computer, and host-side firmware setup |
| [docs/development.md](docs/development.md) | Running tests, `ikernel` options, remote panel/audio tools, and debugging |
| [docs/architecture.md](docs/architecture.md) | System internals, Android app details, host links, and repository layout |
| [gpu/README.md](gpu/README.md) | Hardware rendering, GPU build, tests, and frame-rate benchmarks |
| [docs/gpu/README.md](docs/gpu/README.md) | GPU engineering notes and driver workarounds |
| [KNOWN-ISSUES.md](KNOWN-ISSUES.md) | Known issues, device requirements, and GPU support status |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Licensing rules, DCO sign-off, and clean-room policy |

## Legal

iDroid is an independent project, not affiliated with or endorsed by Apple or Google.
iOS and iPhone are trademarks of Apple Inc.; Android is a trademark of Google LLC.

This repository contains no firmware and no code of Apple's. `kernel/gen/` holds names of
system calls and MIG routines taken from the tables in Apple's open-source XNU;
`gpu/bundle/compat/` declares a few calls and records as those sources give them, and names
one class of the firmware's IOGPU framework, for the link.

The Android robot in the app's icon and boot picture is reproduced or modified from work
created and shared by Google and used according to terms described in the
[Creative Commons 3.0 Attribution License](https://creativecommons.org/licenses/by/3.0/).
The apple is the project's own drawing.

## License

Copyright (C) 2026 the iDroid authors (each commit's author, in the git history).

iDroid is free software: you can redistribute it and/or modify it under the terms of the
GNU General Public License as published by the Free Software Foundation, either version 3
of the License, or (at your option) any later version ([LICENSE](LICENSE)). It is
distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the
implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. Each source file
names its license on its first line (`SPDX-License-Identifier`).

As section 7(e) of the GPL allows, the license grants no rights under trademark law to the
name "iDroid" or to the project's picture: a changed version takes a name and an icon of its
own ([TRADEMARKS.md](TRADEMARKS.md)).

Other people's work in the repository and in the app stays under its own license:

- `gpu/patches/` holds changes to `reims-vgpu` and `metal2vulkan`, which are their authors'
  under the GNU GPL (version 2 or later) or LGPL (version 3 or later); the patches, and
  `gpu/bundle/compat/` that the bundle's build uses, carry those licenses
  (`GPL-2.0-or-later OR LGPL-3.0-or-later`). The app carries the two built from their
  sources at the commits `gpu/sources.lock` pins, with these patches.
- `tools/fwprep/aea/` is blacktop's, under the MIT license
  ([its LICENSE](tools/fwprep/aea/LICENSE)).

Contributions are under the license of the files they change, signed off under the
Developer Certificate of Origin: [CONTRIBUTING.md](CONTRIBUTING.md).
