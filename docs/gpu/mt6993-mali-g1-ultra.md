# MediaTek MT6993 (Dimensity 9500) / ARM Mali-G1-Ultra Adaptation

This document tracks the experimental work on branch `feat/mt6993-mali-g1-ultra` targeting **MediaTek MT6993 (Dimensity 9500)** with **ARM Mali-G1-Ultra MC12** (Vulkan driver `v1.r54p1`).

> **Status:** Experimental personal fork branch based on `tiann/iDroid` (`591e8c9`). Patch numbers `0043–0049` in `gpu/patches/metal2vulkan/` and `0024–0025` in `gpu/patches/reims-vgpu/` continue from upstream's `#1353` sequence and will need renumbering when rebased onto newer upstream commits.

---

## Hardware & Driver Characteristics

- **SoC / GPU:** MediaTek Dimensity 9500 (`MT6993`), ARM `Mali-G1-Ultra MC12` (16-wide subgroup, tile-based deferred renderer)
- **Observed Vulkan capabilities / limits (`r54p1`):**
  - Exposes `VK_EXT_shader_tile_image` (`shaderTileImageColorReadAccess`, `shaderTileImageDepthReadAccess`, `shaderTileImageStencilReadAccess`), **without** `VK_EXT_attachment_feedback_loop_layout`
  - Exposes `VK_MEMORY_PROPERTY_LAZILY_ALLOCATED_BIT` memory type for `VK_IMAGE_USAGE_TRANSIENT_ATTACHMENT_BIT` attachments
  - `maxComputeSharedMemorySize` = **32 KiB** (`32768` bytes)
  - Lacks `VK_KHR_maintenance8` (runtime texel offsets)
  - MediaTek PowerHAL caps `APerformanceHint` (ADPF) sessions at **5 threads**
  - OEM display policy (OriginOS) caps non-game packages to 60 Hz unless marked `appCategory="game"` with `FIXED_SOURCE` frame-rate hints

---

## Scope & Activation Model

To be explicit about how each change activates:
- **WP-2 through WP-6 (GPU runtime & shader translator):** Capability-driven via standard Vulkan feature, memory-type, and limit queries — no SoC or vendor string checks.
- **WP-1 (Android app & `gpu-host`):** `android:appCategory="game"` and `FIXED_SOURCE` frame-rate hints apply unconditionally to all devices running the APK; `--frame-hint-cap N` is an opt-in `gpu-host` CLI flag.

---

## Implemented Changes

### WP-1 — 120 Hz Fixed-Source Pacing & ADPF Thread Cap (`ced4b37`)
- **Files:** `app/AndroidManifest.xml`, `app/jni/display.c`, `app/src/dev/idroid/panel/PanelView.java`, `gpu/host/frame_hint.hpp`, `gpu/host/gpu-host.cpp`
- Marks the APK `android:appCategory="game"` and requests `FRAME_RATE_COMPATIBILITY_FIXED_SOURCE` on both `Surface` and `ASurfaceTransaction`, alongside `preferredRefreshRate` and `preferredDisplayModeId`.
- Adds `--frame-hint-cap N` to `gpu-host` so platforms with tighter ADPF session thread caps (e.g. MediaTek PowerHAL's 5-thread cap) keep the top rendering threads in session without repeated refusal retries.

### WP-2 — Dynamic Rendering via `VK_EXT_shader_tile_image` (`e4386ab`)
- **Patches:** `metal2vulkan/0043`, `reims-vgpu/0024`
- Unlocks Vulkan Dynamic Rendering when `VK_EXT_shader_tile_image` is available even without `VK_EXT_attachment_feedback_loop_layout`, avoiding legacy `VkRenderPass` fallback overhead on Mali.

### WP-3 — `HostOvers` Digest & Narrowed `Coherence` Flushes (`08ad162`)
- **Patch:** `metal2vulkan/0044`
- Computes a 128-bit content digest in `HostOvers` to skip redundant `OverCause::HostMemory` copies when host-backed memory is unchanged, and narrows `Coherence` flush/invalidate ranges.

### WP-4 & WP-4.2 Tune — Mali Transient Memoryless Attachments (`bae044b`, `17a1a4c`)
- **Patches:** `metal2vulkan/0045`, `metal2vulkan/0047`
- Maps `MTLStorageModeMemoryless` attachments to `VK_IMAGE_USAGE_TRANSIENT_ATTACHMENT_BIT` + `VK_MEMORY_PROPERTY_LAZILY_ALLOCATED_BIT` (Mali on-chip tile RAM).
- Restricts deferred secondary command buffers (`VK_COMMAND_BUFFER_LEVEL_SECONDARY` for deferred `STORE_OP_DONT_CARE`) strictly to genuine transient memoryless passes (`Texture::is_transient()`), keeping high-frequency CoreAnimation passes on fast primary command buffers.

### WP-5 — Camera Compute Pipeline Fixes & Refusal Diagnostics (`b4eb15a`)
- **Patches:** `metal2vulkan/0046`, `reims-vgpu/0025`
- **Formatless integer storage texture slice writes (`rwppCornerResponseShort`):** Admits `RuntimeFact::StorageTextureNumericType` on kernel texture identity domains, adds per-slot `storage_numeric` to `KernelKey`, auto-probes formatless `Sint`, and selects the `Uint` variant at dispatch time.
- **32 KiB shared-memory overflow with emulated simdgroup (`H13FastBayerProc::generateImbMapPerThreadgroup`):** Spills `Tier::Emulated` per-lane scratch to `PrivateArena` (`PhysicalStorageBuffer`, `Aligned(4)`, `UniformMemory` workgroup barriers/atomics) when static threadgroup memory alone fits within `maxComputeSharedMemorySize` (32 KiB) and only emulated scratch overflows (`32768 + 640 = 33408 > 32768` on 16-wide Mali). No runtime ABI or shader cache codec changes.
- **Render pipeline refusal diagnostics:** Appends numeric `MTLPixelFormat` attachment IDs (no guest names) to refused render pipeline logs.

### WP-6 — Eliminate Duplicate Pass-Start `ALL_COMMANDS` Barriers & Narrow Attachment Stages (`fcb7547`)
- **Patch:** `metal2vulkan/0048`
- Tracks `Building::clean_after_barrier` (set only when `PassHomeBarriers` emits a full `-> ALL_COMMANDS` barrier with no trailing copies, and automatically cleared on every `Building::current()` call). Consecutive render passes skip the duplicate `ALL_COMMANDS -> ALL_COMMANDS` global memory barrier at pass start and emit only a `NONE -> attachment` layout transition.
- Narrows attachment enter/leave layout transitions to exact `COLOR_ATTACHMENT_OUTPUT` / `EARLY_FRAGMENT_TESTS | LATE_FRAGMENT_TESTS` stages (so entering a pass no longer blocks Mali's Vertex/Tiler queue) and excludes `COMPUTE_SHADER` from `PassHomeBarriers` `src_stage_mask`.

### WP-7 — Background Hidden-Surface Pacing & `heap_image_requirements` Cache
- **Files / Patch:** `gpu/host/display_out.hpp`, `gpu/host/gpu-host.cpp`, `metal2vulkan/0049`
- **Background power fix:** When the Android app has no surface (`!display_out_->showing()` after having been shown at least once), `gpu-host` paces hidden `present()` calls to `500 ms` (`≤ 2 FPS`) via a condition variable (`showing_changed_`) that wakes immediately (`0 ms`) when the user returns to the foreground. Prevents `backboardd` from spinning `11–40 CBs/s` in the background.
- **Heap requirements cache:** Adds a bounded 2,048-entry `Core::heap_req_cache` in `metal2vulkan-runtime` so `Device::new_heap_texture` reuses the `VkMemoryRequirements` already queried by `heap_texture_size_and_align` instead of issuing duplicate Vulkan driver queries.

### WP-8 — API 35/36 ADPF GPU/Spike Hints & Camera 30 FPS Preview Floor
- **Files:** `gpu/host/frame_hint.hpp`, `gpu/host/gpu-host.cpp`, `app/src/dev/idroid/panel/CameraLink.java`
- **GPU DVFS wake-up (`frame_hint.hpp`):** Dynamically resolves Android API 35 `APerformanceHint_reportActualWorkDuration2` (`AWorkDuration` with CPU+GPU durations) and API 36 `APerformanceHint_createSessionUsingConfig` (`ASessionCreationConfig_setGraphicsPipeline(true)`) + `APerformanceHint_notifyWorkloadSpike(cpu=true, gpu=true)` from `libandroid.so`, with automatic fallback to API 33/34 sessions. On Dimensity 9500 (Android 17 / API 37), `notifyWorkloadSpike(cpu+gpu)` returns `0` and ramps Mali-G1-Ultra from `390 MHz` to `1352 MHz / STACK 884 MHz` within `0.45 s` on short swipes (dropping back to `26 MHz` when idle).
- **Camera preview 30 FPS lock (`CameraLink.java`):** Probes `CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES` and explicitly sets `CONTROL_AE_TARGET_FPS_RANGE` on `TEMPLATE_PREVIEW` (preferring `[30, 30]`, falling back to the highest lower bound with `upper >= 30`), preventing Camera2 HAL's default `[5, 30]` AE range from dropping indoor preview to 10 FPS.

---

## Reproducible Build & Test Commands

### 1. Apply patches and run host unit tests
```bash
# From repo root, after preparing work/src/{metal2vulkan,reims-vgpu} via scripts/gpu-sources.sh
cd work/src/metal2vulkan

# Runtime unit tests (on Windows, 1 pre-existing stage.rs:410 test fails; skip it or run full suite on Linux)
cargo test -p metal2vulkan-runtime --lib -- --skip stage::tests:: --skip tests::one_path

# Targeted WP-4 / WP-5 translator & SPIR-V validation tests
cargo test -p metal2vulkan --lib the_scratch_must_fit_beside_the_threadgroup_memory
cargo test -p metal2vulkan --lib integer_slice_write_admits_formatless_sint_and_uint_on_identity_domains
cargo test -p metal2vulkan --lib engine_imageblock
```

### 2. Cross-compile `libreims_vgpu.so` & `libreims_vgpu_compile.so` (ARM64 Android, API 30+)
```bash
cd work/src/reims-vgpu
export RVG_COMMITTED_METALLIBS=1
# Set CC_aarch64_linux_android / CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER to NDK aarch64-linux-android30-clang
cargo build --release --target aarch64-linux-android -p reims-vgpu-c
cargo build --release --target aarch64-linux-android --bin reims-vgpu-compile
llvm-strip -o libreims_vgpu.so target/aarch64-linux-android/release/libreims_vgpu_c.so
llvm-strip -o libreims_vgpu_compile.so target/aarch64-linux-android/release/reims-vgpu-compile
```

### 3. Extract on-device telemetry from `gpu-host.log` (no root needed on debuggable builds)
```bash
adb shell "run-as dev.idroid.mt6993 sh -c '
  grep \"the frame hint:\" files/gpu-host.log | grep -oE \"took [0-9.]+ ms\" | awk \"{s+=\\\$2; n++; if(\\\$2>m)m=\\\$2} END {printf \\\"hint_samples=%d avg_median_ms=%.1f max_median_ms=%.1f\\\\n\\\", n, (n?s/n:0), m}\"
  grep \"the GPU:.*backboardd\" files/gpu-host.log | grep -oE \"[0-9.]+ ms of the GPU\" | awk \"{s+=\\\$1; n++; if(\\\$1>m)m=\\\$1} END {printf \\\"bb_gpu_samples=%d avg_gpu_ms_per_s=%.1f max_gpu_ms_per_s=%.1f\\\\n\\\", n, (n?s/n:0), m}\"
'"
```

---

## Verification Results

### Host Tests (Windows x86_64, `nightly-2026-11-03`)
- **WP-5 (`b4eb15a`):** `cargo test -p metal2vulkan-runtime --lib` (unfiltered) → `275 passed`; `the_scratch_must_fit_beside_the_threadgroup_memory` (CPU SPIR-V interpreter `W8/W16/W32`, `local=32/48/64`, + NDK `spirv-val --target-env vulkan1.2`) passed; `integer_slice_write_admits_formatless_sint_and_uint_on_identity_domains` (`Sint` & `Uint` via NDK `spirv-val`) passed; `engine_imageblock` 17/17 passed.
- **WP-6 (`0048`):** `cargo test -p metal2vulkan-runtime --lib -- --skip stage::tests:: --skip tests::one_path` → `272 passed, 1 failed (pre-existing Windows stage.rs:410), 2 ignored, 4 filtered`.

### On-Device Live iOS Telemetry (MT6993 / Mali-G1-Ultra `r54p1`, 1260×2800 @ 120 Hz)
- **Camera compute refusals (WP-5):** `rwppCornerResponseShort` `1 → 0`; `H13FastBayerProc::generateImbMapPerThreadgroup` `1 → 0` (0 `VK_ERROR_DEVICE_LOST`).
- **Display pacing (WP-1):** Up to **118 FPS** (`0 dropped`) on light UI drags.
- **Render-pass barrier narrowing & 1% Low tuning (WP-6 / WP-7 + `--surface-ram 512 --frame-hint-cap 5`):**
  - Session average swap-to-picture median latency: **`17.7 ms`** (initial baseline) → **`15.1 ms`** (WP-5.1, 57 samples) → **`11.2 ms`** (WP-6, 100 samples) → **`8.9 ms`** (with `512 MiB` surface RAM + `5`-thread ADPF cap; **`6.0 ms`** on light drags).
  - 1% Low spikes (`max_longest_ms` / `p99 delivery`): **`214.1 ms` / `197 ms`** (at `1024 MiB` / `32` threads) → **`70.8 ms` / `53 ms`** (115 FPS swipe `p99 = 3–6 ms`).
  - Heavy `backboardd` burst throughput: WP-5.1 hit `904.4 ms/s` (longest `23.4 ms`) at `1,845 render passes / 11,417 draws / 162 compute encoders`; WP-6 ran `2,807 render passes / 23,311 draws / 1,049 compute encoders` in **`797.0 ms/s`** (longest `15.4 ms`, 83 FPS).
- **Background hidden-surface pacing (WP-7):**
  - While backgrounded (`the app has no surface`), `backboardd` dropped from **`11–40 CBs/s`** (`54.1 mAh` in 1m 52s) to **`2 CBs in 8.20 s`** (`0.9 ms` CPU, `6.9 ms` GPU — **~99% reduction**), resuming immediately to `83 FPS` (`p99 = 4 ms`) on foreground return.

---

## Known Remaining Gaps

1. **`fragmentTransformYUV` (`MTLPixelFormat` 546 / `RGB10_420_2P_PACKED`):** Apple's packed 10-bit 4:2:0 format is not currently supported as a render target in `metal2vulkan`.
2. **`StyleEngine::Apply` (`Feature::ArgumentBufferTextures`):** Photographic Styles filter requires argument-buffer texture support.
3. **`cnnConvWinograd_8x8_3x3_32x32_256` (`Feature::Maintenance8`):** Camera MPS neural post-processing uses runtime texel offsets requiring `VK_KHR_maintenance8`, which Mali `r54p1` does not expose.
4. **Packaged `v0.6` native/guest binaries in Windows-repacked APKs:** Pre-release APKs repacked on Windows without a Go / Apple Mach-O cross-toolchain bundle upstream `v0.6` `libfwprep.so`, `libikernel.so`, `ISP.mediacapture`, and `reims-graphics.bundle`:
   - `Back Ultra Wide Camera` is disabled in `GuestFiles.java` for compatibility, and iOS system language must be set manually in iOS Settings.
   - **iOS built-in Screen Recording** aborts `backboardd` after the 3-2-1 countdown (`-[IOSurfaceSharedEventListener dispatchQueue]: unrecognized selector`, fixed upstream in PR `#1326` / `0022-bundle-...patch`, which requires rebuilding the iOS Mach-O `reims-graphics.bundle` on macOS). Triggering this crash can also leave `mediaplaybackd` stuck in a ~98% single-core CPU spin loop (`+15 °C` SoC jump and thermal throttling until the app is restarted). Use Android's built-in screen recorder instead, and swipe away/restart the app if triggered.
   - **Files.app** local persistence is an upstream `ikernel` / `fileproviderd` limitation.
5. **Unplugged power tip:** On 120 Hz + `appCategory="game"`, OEM game schedulers keep mid-core floors elevated even during light UI activity. Switching **Refresh Rate → 60 Hz** in iDroid Settings cuts GPU work roughly in half for unplugged sessions.
