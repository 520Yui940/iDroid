<h1 align="center">iDroid — MT6993 / Mali-G1-Ultra Fork</h1>

<p align="center">
  Experimental fork of <a href="https://github.com/tiann/iDroid">tiann/iDroid</a> adapted for
  <strong>MediaTek Dimensity 9500 (MT6993) / ARM Mali-G1-Ultra MC12</strong>.<br>
  基于 <a href="https://github.com/tiann/iDroid">tiann/iDroid</a> 的联发科天玑 9500（MT6993）/ ARM Mali-G1-Ultra 实验性适配分支。
</p>

<p align="center">
  <a href="https://github.com/520Yui940/iDroid/releases">Download Fork APK (Pre-releases)</a> ·
  <a href="docs/gpu/mt6993-mali-g1-ultra.md">Technical Notes & Build/Test Commands</a> ·
  <a href="docs/gpu/README.md">GPU Docs</a> ·
  <a href="https://github.com/tiann/iDroid">Upstream iDroid</a>
</p>

---

## What Changed in This Fork / 改了哪里

All GPU/runtime changes (**WP-2 ~ WP-6**) are capability-driven via standard Vulkan queries (no SoC/vendor hardcoding). App/host changes (**WP-1**, **UpdateCheck**) apply to this fork's APK (`--frame-hint-cap N` is opt-in).

| Stage | Exact Files / Patches | What It Changes / 解决的问题 |
|---|---|---|
| **WP-1** | `app/AndroidManifest.xml`, `app/jni/display.c`, `app/src/dev/idroid/panel/PanelView.java`, `gpu/host/frame_hint.hpp`, `gpu/host/gpu-host.cpp` | Marks `appCategory="game"` and requests `FIXED_SOURCE` 120 Hz on `Surface` / `ASurfaceTransaction` to prevent OEM 60 Hz caps; adds `--frame-hint-cap N` for MediaTek PowerHAL's 5-thread ADPF session cap. |
| **WP-2** | `gpu/patches/metal2vulkan/0043-*`, `gpu/patches/reims-vgpu/0024-*` | Unlocks Vulkan Dynamic Rendering via `VK_EXT_shader_tile_image` even when `VK_EXT_attachment_feedback_loop_layout` is absent (Mali `r54p1`). |
| **WP-3** | `gpu/patches/metal2vulkan/0044-*` | Adds a 128-bit digest in `HostOvers` to skip redundant `OverCause::HostMemory` copies and narrows `Coherence` flush/invalidate ranges. |
| **WP-4 / 4.2** | `gpu/patches/metal2vulkan/0045-*`, `0047-*` | Backs `MTLStorageModeMemoryless` with `TRANSIENT_ATTACHMENT` + `LAZILY_ALLOCATED` tile RAM on Mali, and restricts deferred secondary command buffers (`STORE_OP_DONT_CARE`) strictly to transient memoryless passes so regular CoreAnimation passes stay on fast primary command buffers. |
| **WP-5** | `gpu/patches/metal2vulkan/0046-*`, `gpu/patches/reims-vgpu/0025-*` | Fixes two `cameracaptured` compute refusals on Mali: formatless integer (`Sint`/`Uint`) storage texture slice writes (`rwppCornerResponseShort`) and 32 KiB shared-memory overflow from emulated simdgroup scratch via `PrivateArena` spill (`H13FastBayerProc::generateImbMapPerThreadgroup`); logs numeric attachment formats on refused render pipelines. |
| **WP-6** | `gpu/patches/metal2vulkan/0048-*` | Skips duplicate `ALL_COMMANDS → ALL_COMMANDS` pass-start memory barriers immediately after `PassHomeBarriers`, narrows attachment enter/leave transitions to `COLOR_ATTACHMENT_OUTPUT` / `EARLY\|LATE_FRAGMENT_TESTS` (unblocking Mali's Vertex/Tiler queue), and excludes `COMPUTE_SHADER` from `PassHomeBarriers` `src_stage_mask`. |
| **WP-7** | `gpu/patches/metal2vulkan/0049-*`, `gpu/host/display_out.hpp`, `gpu/host/gpu-host.cpp` | Caches `heap_image_requirements` (bounded 2,048-entry map) to avoid duplicate Mali Vulkan format/memory-requirement queries between `heap_texture_size_and_align` and `new_heap_texture`; paces hidden background `present()` calls to `500 ms` (`≤ 2 FPS`) when the Android app has no surface (waking immediately on resume), cutting background `backboardd` rendering by ~99%. |
| **Fork App** | `app/src/dev/idroid/panel/UpdateCheck.java` | Points in-app update checks to `520Yui940/iDroid` instead of upstream `tiann/iDroid`; Pre-release APKs use side-by-side package ID `dev.idroid.mt6993` (**iDroid MT6993**) so official `dev.idroid.panel` and its firmware stay untouched. |

## Measured on MT6993 / Mali-G1-Ultra (1260×2800 @ 120 Hz)

| Metric (`gpu-host.log`, live iOS) | Initial Baseline | WP-5.1 | **WP-6 / WP-7 + `512 MiB` / `5-thread` ADPF** |
|---|---|---|---|
| Session avg swap-to-picture median | `17.7 ms` | `15.1 ms` | **`8.9 ms`** (`6.0 ms` on light drags, peak **118 FPS / 0 dropped**) |
| 1% Low spike (`max_longest_ms` / `p99 delivery`) | `214.1 ms` / `197 ms` | `133.5 ms` | **`70.8 ms` / `53 ms`** (115 FPS swipe `p99 = 3–6 ms`) |
| Heavy `backboardd` burst GPU time | `907.8 ms/s` | `904.4 ms/s` (`23.4 ms` max @ `1,845` passes / `11,417` draws) | **`797.0 ms/s`** (`15.4 ms` max @ `2,807` passes / `23,311` draws, 83 FPS) |
| Background hidden (`no surface`) rendering | `11–40 CBs/s` (`54 mAh / 2 min`) | `11–40 CBs/s` | **`2 CBs in 8.20 s`** (`0.9 ms` CPU, `6.9 ms` GPU — **-99%**) |
| `cameracaptured` compute refusals (`rwppCornerResponseShort`, `H13FastBayerProc`) | `2` | `0` | **`0`** (`0` `VK_ERROR_DEVICE_LOST`) |

## Known Remaining Gaps / 已知未解决项

- `fragmentTransformYUV` (`MTLPixelFormat` 546 / `RGB10_420_2P_PACKED`) and `StyleEngine::Apply` (`Feature::ArgumentBufferTextures`) remain unsupported upstream.
- `cnnConvWinograd_8x8_3x3_32x32_256` (Camera MPS post-processing) requires `VK_KHR_maintenance8`, which Mali `r54p1` does not expose.
- Pre-release APKs repacked on Windows bundle upstream `v0.6` `libfwprep.so` / `libikernel.so` / `ISP.mediacapture` / `reims-graphics.bundle`:
  - `Back Ultra Wide Camera` is disabled for compatibility, and iOS language must be set manually in iOS Settings.
  - **Built-in iOS Screen Recording crashes after the 3-2-1 countdown** (`-[IOSurfaceSharedEventListener dispatchQueue]: unrecognized selector`, fixed upstream in PR `#1326` inside `reims-graphics.bundle`, which requires macOS/Apple SDK to rebuild) and can leave `mediaplaybackd` spinning at ~98% CPU (causing SoC temps to jump ~15 °C and triggering thermal throttling). **Workaround:** use Android's native screen recorder instead; if triggered accidentally, swipe away and restart iDroid MT6993.
  - **Files.app** local file persistence is an upstream `ikernel` / `fileproviderd` limitation.
  - **Battery tip:** For unplugged use, switching Refresh Rate to **60 Hz** in Settings (long-press app icon → Settings) significantly reduces GPU/CPU power draw.
- Full build/test/telemetry commands and patch details: **[docs/gpu/mt6993-mali-g1-ultra.md](docs/gpu/mt6993-mali-g1-ultra.md)**.

---

## About Upstream iDroid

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
