<p align="center">
  <img src="assets/idroid-logo.svg" alt="iDroid" width="88" height="88">
</p>

<h1 align="center">iDroid — Dimensity 9500 (MT6993 / Mali-G1-Ultra) Dedicated Edition</h1>

<p align="center">
  <a href="README.md">简体中文</a> · <strong>English</strong>
</p>

<p align="center">
  A dedicated <strong>iPhone (iOS 27)</strong> optimization branch tailored for MediaTek Dimensity 9500 (MT6993 / Mali-G1-Ultra MC12) and 12 GB RAM devices.<br>
  Independent release numbering (<code>R1 ~ R10</code>), decoupled from upstream's multi-OS mainline; parallel package <code>dev.idroid.mt6993</code> with isolated ports <code>27062 / 27063</code>, coexisting cleanly with official builds.
</p>

<p align="center">
  <a href="https://github.com/520Yui940/iDroid/releases/latest"><strong>Download Latest (MT6993 R10)</strong></a> ·
  <a href="https://github.com/520Yui940/iDroid/releases/download/v0.8.2-mt6993/demo-v0.8.2-mt6993.mp4">On-Device Demo Video</a> ·
  <a href="https://github.com/520Yui940/iDroid/releases/tag/v0.6-mt6993-wp8">Classic Archive (WP-8)</a> ·
  <a href="https://github.com/tiann/iDroid">Upstream Project</a>
</p>

---

> **Test Environment & Disclaimer**
> - All changes in this repository were tested on a single personal device only: **vivo X300 Pro (V2502DA)**, Android 17 (API 37), 12 GB RAM, MediaTek Dimensity 9500 (MT6993), Mali-G1-Ultra MC12.
> - Frame rates and stability vary significantly across devices, OS builds, RAM sizes, and OEM thermal policies (such as PowerHAL frequency throttling around ~42°C skin temperature); **identical results are not guaranteed on other devices or firmware versions**.
> - Only iPhone (iOS 27) assets are bundled to keep APK size compact; **upstream gaps such as Wi-Fi bridging and camera support are not additionally modified**.
> - This project ships zero Apple firmware or proprietary driver blobs. All changes are open-source (GPL-3.0-or-later), and firmware is downloaded directly from Apple's servers by the app.

## Downloads

> To keep all previously shared download URLs intact, legacy Git tag names are preserved while releases use the independent **`R`-series** numbering. Upgrading over any earlier build keeps your firmware and guest data intact.

| Release | Highlights | Link |
| :--- | :--- | :--- |
| **`MT6993 R10` (Recommended / Latest)** | Removes 300 ms Home double-press delay (`#5143`) + iOS cold-launch speedup suite: immutable system path cache + 64-stripe lock-free `ulock` fast paths (`#5179`) + Darwin `madvise`/`fcntl` readahead (`#5198`) | [Download](https://github.com/520Yui940/iDroid/releases/tag/mt6993-r10) |
| `MT6993 R9` | Backports upstream `#5020` **ARM Mali command pool memory release** (releases pool memory after every 64 dynamic renderings to prevent VMA/mapping bloat, progressive slowdown, and 65,530 `max_map_count` crashes during long scrolling) | [View](https://github.com/520Yui940/iDroid/releases/tag/mt6993-r9) |
| `MT6993 R8` | Caps idle plain GPU socket pool to 1 per process (`#2668`) + reports stalled presents to ADPF and reduces `gpu-service` lock contention (`#2227`) for sustained 90 FPS with zero drops | [View](https://github.com/520Yui940/iDroid/releases/tag/mt6993-r8) |
| `MT6993 R7` | Added pre-launch **Custom iPhone Model** selector (Settings > About): iPhone 15 Pro Max / 16 Pro / 16 Pro Max / 17 Pro / 17 Pro Max / **18 Pro Max** (defaults to iPhone 14 with zero side effects) | [View](https://github.com/520Yui940/iDroid/releases/tag/mt6993-r7) |
| `MT6993 R6` | MediaTek PowerHAL 31-thread ADPF cap & real refresh-target session creation + full custom photo wallpaper pipeline fix (no crash, no magenta home screen, auto-prune zero ATX snapshots) | [View](https://github.com/520Yui940/iDroid/releases/tag/v0.8.6-mt6993) |
| `MT6993 R4` | Native iOS Dynamic Island toggle (off by default), one-tap Android-to-iOS file/photo import with cleanup, APK slimmed to 46.7 MB | [View](https://github.com/520Yui940/iDroid/releases/tag/v0.8.4-mt6993) |
| `MT6993 R2` | Strict scale consistency (default `2× · 780×1688`) + includes on-device demo recording `demo-v0.8.2-mt6993.mp4` | [View](https://github.com/520Yui940/iDroid/releases/tag/v0.8.2-mt6993) |
| `Classic WP-8` | Early classic build, archived untouched | [View](https://github.com/520Yui940/iDroid/releases/tag/v0.6-mt6993-wp8) |

> **Which APK to choose**: For 8 GB / 12 GB RAM devices, download **`*-ultralite.apk`** (enables low-memory daemon trimming by default); 16 GB+ RAM devices can use the standard APK.

## Recommended Settings for Best Smoothness

1. **Set Liquid Glass transparency to the leftmost (most transparent) level**: Significantly cuts glass blur & compositing load for smoother scrolling and animations.
2. **Remove widgets from the Today View (leftmost screen)**: Widget extensions consume heavy RAM and frequently trigger OOM churn on 12 GB devices.
3. **Do not leave the Performance HUD overlay running permanently**: Turn it off after benchmarking to avoid continuous scheduling overhead.
4. **Do not change Display Zoom inside iOS Settings**: Adjust resolution/scale from the Android-side iDroid Settings instead; if toggled accidentally in iOS, force-closing and relaunching iDroid auto-restores it.
5. **Unplug charger and close unnecessary Android background apps**: Charging raises thermal headroom quickly and triggers OEM PowerHAL half-clocking; freeing RAM reduces swap stutter.

## Key Optimizations & Features

This branch stays on a lean, tuned single-OS iOS base and surgically backports high-value upstream fixes (`#1587`, `#1735`, `#1815`, `#2227`, `#2668`, `#2806`, `#3003`, `#3227`, `#3501`, `#3854`, `#4069`, `#5020`, `#5143`, `#5179`, `#5198`) without multi-OS bloat:

### GPU & Translation Patches (100% Open-Source, No Driver Blobs)
- **`metal2vulkan`** (`gpu/patches/metal2vulkan/0049..0056`):
  - Enables Mali dynamic rendering via `VK_EXT_shader_tile_image`;
  - 128-bit `HostOvers` digest skips unchanged memory copies;
  - `TRANSIENT_ATTACHMENT` + `LAZILY_ALLOCATED` memoryless tile scratch;
  - Fixes camera compute pipeline `StorageTextureNumericType` and simdgroup scratch;
  - Deduplicates pass-start `ALL_COMMANDS` barriers and adds bounded `heap_image_requirements` caching;
  - Backports upstream `#1587`: lowers runtime `TexelOffset` on nearest pixel samplers via centered coordinates, avoiding `VK_KHR_maintenance8` refusals that crashed `PhotosPosterProvider` (custom photo wallpapers) and `MobileNotes` (Notes image OCR) in `MPSLibrary`;
  - Backports upstream `#5020`: releases command pool memory (`RELEASE_RESOURCES`) on ARM's proprietary Mali driver after every 64 dynamic renderings, preventing `mmap` count bloat toward Linux's 65,530 limit during sustained UI scrolling.
- **`reims-vgpu` & `gpu-host`** (`gpu/patches/reims-vgpu/0028..0030`, `gpu/host/gpu-host.cpp`, `gpu/host/frame_hint.hpp`):
  - Exposes a thread-safe FFI bypassing Ring-0 for `RGFX_CMD_HEAP_TEXTURE_SIZE_AND_ALIGN` (`536`) queries (cutting query time from ~70–166 ms/s down to ~1–3 ms/s);
  - Integrates Android API 35/36 ADPF (`createSessionUsingConfig` / `reportActualWorkDuration2` / `notifyWorkloadSpike`), backporting `#3003` (`mali-event-hand` / `ImageReader-*` thread ranking), `#4069` (MediaTek PowerHAL 31-thread cap to avoid `size >= 32` silent drops), `#3854` (anchoring session creation to the real panel refresh target), `#2227` (reporting stalled presents to ADPF + out-of-lock notifications in `gpu-service`), and `#2668` (capping per-process idle plain GPU sockets to 1);
  - Throttles hidden background windows.

### Android App Layer (`app/src/dev/idroid/panel/`)
- Default `2× (780×1688)` strict scale consistency (following `#1388`), restored Settings zoom/quality controls, and boot-time `IOMobileGraphicsFamily.plist` auto-heal;
- Default 90 Hz refresh rate (60 / 90 / 120 Hz configurable), pre-launch Settings screen, and toggleable Performance HUD;
- **Ultra-Lite mode**: disables 7 idle background daemons (`geod`, `mobilerepaird`, `replayd`, `safetyalertsd`, `sleepd`, `momentsd`, `tipsd`);
- Backports `#3501` **Native iOS Dynamic Island** (default **Off** for best performance; 3-way toggle: Off / Live Activities / Always);
- Adds **Custom iPhone Model** selector (Settings > About): switch between `iPhone 15 Pro Max` / `16 Pro` / `16 Pro Max` / `17 Pro` / `17 Pro Max` / `18 Pro Max` (updates `sysctl` + IOKit properties and auto-refreshes `MobileGestalt` cache);
- **Kernel Cold-Launch & Responsiveness Suite** (`#5143` / `#5179` / `#5198`): enables `SBDisableHomeButtonDoublePress` to remove the 300 ms Home button delay; enables iOS immutable system path caching (`g_sys_cache`) + 64-stripe `ulock` fast paths; honors Darwin `madvise` and `fcntl(F_RDADVISE/F_SPECULATIVE_READ/F_RDAHEAD)` readahead hints;
- Backports `#2806` + `#1815` **Full Photo Wallpaper Pipeline Fix** (PNG/JPEG fallback without HEVC encoder; standard 8-bit gamut for `_FBSSnapshot` so P3 2-plane `b3a8` doesn't produce all-zero ASTC snapshots decoded as solid magenta on Mali; automatic boot-time cleanup of previously cached zero `.atx` files);
- Adds **One-Tap Android → iOS File/Photo Import** (pure Java file picker copying into iOS Files → *On My iPhone*, with one-tap cleanup; **requires keeping the stock iOS Files app**);
- Backports `#1735` (`./Payload/` IPA prefix handling) and `#3227` (ZIP central-directory reader for TrollDecrypt IPAs);
- Parallel package `dev.idroid.mt6993` + isolated GPU socket (`@dev.idroid.mt6993.gpu`) + isolated ports (`27062 / 27063`).

## Credits & License

Based on [tiann/iDroid](https://github.com/tiann/iDroid) and licensed under **GPL-3.0-or-later**. See [docs/architecture.md](docs/architecture.md) and [gpu/README.md](gpu/README.md) for architecture and build documentation.
