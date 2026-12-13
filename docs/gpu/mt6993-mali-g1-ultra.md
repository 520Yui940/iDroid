# MediaTek MT6993 (Dimensity 9500) / ARM Mali-G1-Ultra Adaptation

This document describes the experimental changes on branch `feat/mt6993-mali-g1-ultra` for improving smoothness, memory footprint, 120 Hz display retention, and camera pipeline coverage on **MediaTek MT6993 (Dimensity 9500)** with **ARM Mali-G1-Ultra MC12** (Vulkan driver `v1.r54p1`), while keeping every change capability-driven rather than vendor-hardcoded.

> **Status:** Experimental personal fork branch based on `tiann/iDroid`. Not an official upstream release.

---

## Hardware & Driver Characteristics

- **SoC / GPU:** MediaTek Dimensity 9500 (`MT6993`), ARM `Mali-G1-Ultra MC12` (16-wide subgroup, tile-based architecture)
- **Key Vulkan capabilities / limits observed on Mali-G1-Ultra:**
  - Supports `VK_EXT_shader_tile_image` (`shaderTileImageColorReadAccess`, `shaderTileImageDepthReadAccess`, `shaderTileImageStencilReadAccess`), **without** `VK_EXT_attachment_feedback_loop_layout`
  - Provides `VK_MEMORY_PROPERTY_LAZILY_ALLOCATED_BIT` memory type for `VK_IMAGE_USAGE_TRANSIENT_ATTACHMENT_BIT` attachments
  - `maxComputeSharedMemorySize` = **32 KiB** (32768 bytes)
  - MediaTek PowerHAL caps `APerformanceHint` (ADPF) sessions at **5 threads**
  - OEM display policy (e.g., OriginOS) may lock non-game packages to 60 Hz unless marked `appCategory="game"` with `FIXED_SOURCE` frame-rate requests

---

## Implemented Changes

### WP-1 — 120 Hz Fixed-Source Pacing & ADPF Thread Cap
- **Scope:** `app/AndroidManifest.xml`, `app/jni/display.c`, `app/src/dev/idroid/panel/PanelView.java`, `gpu/host/frame_hint.hpp`, `gpu/host/gpu-host.cpp`
- Marks the application with `android:appCategory="game"` and requests `FRAME_RATE_COMPATIBILITY_FIXED_SOURCE` on both `Surface` and `ASurfaceTransaction`, alongside `preferredRefreshRate` and `preferredDisplayModeId`.
- Adds `--frame-hint-cap N` to `gpu-host` so platforms with tighter ADPF thread limits (such as MediaTek PowerHAL's 5-thread limit) keep the highest-priority rendering threads in session without repeated refusal retries.

### WP-2 — Dynamic Rendering via `VK_EXT_shader_tile_image`
- **Scope:** `metal2vulkan` patch `0043`, `reims-vgpu` patch `0024`
- Unlocks Vulkan Dynamic Rendering when `VK_EXT_shader_tile_image` is available even if `VK_EXT_attachment_feedback_loop_layout` is absent, avoiding legacy `VkRenderPass` fallback overhead on Mali.

### WP-3 — `HostOvers` Digest & Narrowed `Coherence` Flushes
- **Scope:** `metal2vulkan` patch `0044`
- Tracks a 128-bit content digest in `HostOvers` to skip redundant `OverCause::HostMemory` uploads when backing memory has not changed.
- Narrows `Coherence` flush/invalidate ranges to reduce host-to-GPU memory bandwidth pressure.

### WP-4 & WP-4.2 Tune — Mali Transient Memoryless Attachments
- **Scope:** `metal2vulkan` patches `0045` and `0047`
- Maps `MTLStorageModeMemoryless` attachments to `VK_IMAGE_USAGE_TRANSIENT_ATTACHMENT_BIT` backed by `VK_MEMORY_PROPERTY_LAZILY_ALLOCATED_BIT` memory, keeping transient render targets in Mali on-chip tile memory instead of DRAM.
- Restricts deferred secondary command buffers (`VK_COMMAND_BUFFER_LEVEL_SECONDARY` used to defer `STORE_OP_DONT_CARE` resolution until `endEncoding`) strictly to genuine transient memoryless passes (`Texture::is_transient()`). Regular `CoreAnimation` / `backboardd` color passes (~1,700–2,100 passes/s during blur overlays) stay on fast primary command buffers, eliminating secondary-CB submission overhead on Mali.

### WP-5 — Camera Compute Pipeline Fixes & Refusal Diagnostics
- **Scope:** `metal2vulkan` patch `0046`, `reims-vgpu` patch `0025`
- **Formatless integer storage texture slice writes (`rwppCornerResponseShort`):** Admits `RuntimeFact::StorageTextureNumericType` on kernel texture identity domains, records per-slot `storage_numeric` in `KernelKey`, auto-probes formatless `Sint`, and selects the `Uint` variant at dispatch time.
- **32 KiB shared-memory overflow with emulated simdgroup (`H13FastBayerProc::generateImbMapPerThreadgroup`):** When a compute kernel's static threadgroup memory fits in `maxComputeSharedMemorySize` (32 KiB) and only `Tier::Emulated` simdgroup scratch pushes it over the limit (e.g. `32768 + 640 = 33408 > 32768` on 16-wide Mali), spills the per-lane scratch to `PrivateArena` (`PhysicalStorageBuffer`, `Aligned(4)`) with `UniformMemory` workgroup barriers/atomics. No runtime ABI or shader cache codec changes.
- **Render pipeline format logging:** Logs numeric color/depth/stencil `MTLPixelFormat` values on refused render pipelines (without guest names) to aid diagnosis.

---

## Verification Summary

- **Host test suite (`metal2vulkan` / `metal2vulkan-runtime`):**
  - `metal2vulkan-runtime`: 275/275 tests passing (0 new `tests::one_path` findings)
  - `the_scratch_must_fit_beside_the_threadgroup_memory`: verified on CPU SPIR-V interpreter (`W8`/`W16`/`W32`, `local=32/48/64`, forward & reverse orders) and validated with NDK `spirv-val --target-env vulkan1.2`
  - `integer_slice_write_admits_formatless_sint_and_uint_on_identity_domains`: both `Sint` and `Uint` variants validated with NDK `spirv-val`
  - `store_discard_tests` (2/2), `bgra_twin_tests` (3/3), `engine_imageblock` (17/17) passing
- **On-device live iOS verification (Mali-G1-Ultra):**
  - `rwppCornerResponseShort` pipeline refusals: **1 → 0**
  - `H13FastBayerProc::generateImbMapPerThreadgroup` pipeline refusals: **1 → 0** (0 `VK_ERROR_DEVICE_LOST`)
  - Identified exact remaining camera render refusal format: `fragmentTransformYUV` color attachment 0 = `MTLPixelFormat` **546** (`RGB10_420_2P_PACKED`)

---

## Known Remaining Gaps

1. **`fragmentTransformYUV` (`MTLPixelFormat` 546 / `RGB10_420_2P_PACKED`):** Apple's packed 10-bit 4:2:0 format is not currently supported as a render target in `metal2vulkan`.
2. **`StyleEngine::Apply` (`Feature::ArgumentBufferTextures`):** Photographic Styles filter requires argument-buffer texture support.
3. **Shader cache warm-up:** First-time camera launch compiles many compute pipelines (`cameracaptured`); once cached persistently under `files/gpu/.cache`, subsequent launches avoid cold-compile stutters.
