<p align="center">
  <img src="assets/idroid-logo.svg" alt="iDroid" width="88" height="88">
</p>

<h1 align="center">iDroid — Dimensity 9500 (MT6993) v0.12 Experimental Branch</h1>

<p align="center">
  <a href="README.md">简体中文</a> · <strong>English</strong>
</p>

<p align="center">
  <strong>⚠️ Experimental Branch</strong>: A slimmed, iPhone-only Dimensity 9500 (MT6993 / Mali-G1-Ultra MC12) build based on upstream <code>tiann/iDroid 0.12.0-385</code>.<br>
  Kept completely separate from the <strong>0.8 Stable Branch (<code>feat/mt6993-v0.8</code> / R1 ~ R10)</strong>. Uses parallel package <code>dev.idroid.mt6993</code> so you can install directly over existing builds without re-downloading iOS firmware, or downgrade back via <code>adb install -r -d</code>.
</p>

<p align="center">
  <a href="https://github.com/520Yui940/iDroid/releases/tag/mt6993-r11"><strong>Download Experimental (MT6993-R11 Pre-release)</strong></a> ·
  <a href="https://github.com/520Yui940/iDroid/tree/feat/mt6993-v0.8">0.8 Stable Branch (R10)</a> ·
  <a href="https://github.com/tiann/iDroid">Upstream Project</a>
</p>

---

> **Test Environment & Disclaimer**
> - Tested on a single device: **vivo X300 Pro (V2502DA)**, Android 17 (API 37), 12 GB RAM, MediaTek Dimensity 9500 (MT6993), Mali-G1-Ultra MC12.
> - Published as a **Pre-release** only; does not affect the 0.8 stable branch (`feat/mt6993-v0.8`) or the Latest Release (`MT6993-R10`).
> - Contains no Apple firmware or proprietary GPU driver patches. All changes are open source (**GPL-3.0-or-later**); firmware is downloaded directly from Apple servers by the app.

## What's New in `MT6993-R11` (Experimental)

### 1. Rebased on Upstream `0.12.0-385`
- **120 Hz / 90 Hz Verified Smoothness**: ~113 ms shader cache warm-start on vivo X300 Pro, MediaTek PowerHAL 31-thread ADPF cap active, **0.9–3.9 ms** median swap-to-picture latency, `0 dropped` / `0 waits for release`.
- **Built-in Sileo & Tweak Injection**: One-tap toggles in Settings → Device.
- **Native Upstream Upgrades**: 12 GB automatic Jetsam management, real GPS, ReplayKit H.264 recording, `jemalloc`, `SYNC_FD` explicit sync, and Material 3 Settings UI.

### 2. MT6993 Slimming & Customizations
- **Slimmed to 31.5 MB**: Stripped unused Adreno Turnip, PanVK, macOS, and Apple Watch blobs (33.9 MB uncompressed removed).
- **iPhone / iOS Only**: Locked to iPhone; removed MacBook Air, iPad, Apple Watch, Apple TV, and HomeView from Settings and search.
- **Pre-Boot Launcher Overlay**: Displays active iPhone model, Dynamic Island mode, and refresh rate with one-tap "Launch iOS" and "Settings" buttons before booting.
- **Custom iPhone Model**: Switch between `iPhone 14`, `15 Pro Max`, `16 Pro`, `16 Pro Max`, `17 Pro`, `17 Pro Max`, and **`18 Pro Max`** via native `--device-model` with automatic `MobileGestalt` refresh.
- **Expanded Refresh Rate Selector**: Choose **Auto / 120 Hz / 90 Hz / 60 Hz / 30 Hz** in Settings → Display → Refresh rate.
- **Full Parallel Isolation**: Package `dev.idroid.mt6993`, isolated ContentProvider authorities, and isolated GPU abstract socket `@dev.idroid.mt6993.gpu.*` for clean coexistence with official `dev.idroid.panel`.
- **Customized About Page**: Removed upstream beta updater toggle; links point to `520Yui940/iDroid` while retaining upstream `tiann/iDroid` attribution and GPL-3.0-or-later license.

## License & Attribution

Based on [tiann/iDroid](https://github.com/tiann/iDroid) under **GPL-3.0-or-later**.
