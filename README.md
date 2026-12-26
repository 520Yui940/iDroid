<p align="center">
  <img src="assets/idroid-logo.svg" alt="iDroid" width="88" height="88">
</p>

<h1 align="center">iDroid — 天玑 9500（MT6993 / Mali-G1-Ultra）独立专版</h1>

<p align="center">
  <strong>简体中文</strong> · <a href="README.en.md">English</a>
</p>

<p align="center">
  面向天玑 9500（MT6993 / Mali-G1-Ultra MC12）与 12GB 内存机型的 <strong>iPhone（iOS 27）专用优化分支</strong>。<br>
  独立版本号（<code>R1 ~ R10</code>），与上游多系统主线解耦；并行包名 <code>dev.idroid.mt6993</code>，独立通信端口 <code>27062 / 27063</code>，可与官方版共存。
</p>

<p align="center">
  <a href="https://github.com/520Yui940/iDroid/releases/latest"><strong>下载最新版（天玑专版 R10）</strong></a> ·
  <a href="https://github.com/520Yui940/iDroid/releases/download/v0.8.2-mt6993/demo-v0.8.2-mt6993.mp4">实机演示视频</a> ·
  <a href="https://github.com/520Yui940/iDroid/releases/tag/v0.6-mt6993-wp8">经典留档（WP-8）</a> ·
  <a href="https://github.com/tiann/iDroid">上游项目</a>
</p>

---

> **测试环境与免责声明**
> - 本仓库改动仅在个人单机实测：**vivo X300 Pro（V2502DA）**，Android 17（API 37），12GB RAM，天玑 9500（MT6993），Mali-G1-Ultra MC12。
> - 不同机型、系统版本、内存容量与厂商温控策略（如壳温 42°C 左右触发的 PowerHAL 锁频）差异很大，**不保证在其他设备或同款不同系统上复现相同帧率或稳定性**。
> - 仅保留 iPhone（iOS 27）相关资产以精简包体；**Wi-Fi 桥接、相机等上游未完备问题未做额外修复**。
> - 本项目不包含任何苹果固件或闭源驱动补丁，所有改动均为开源代码（GPL-3.0-or-later），固件由应用直接从苹果服务器下载。

## 版本下载

> 为避免旧帖下载链接失效，历史 Tag 名称保持不变，页面统一采用独立的 **`R` 系列** 编号（与上游版本号解耦）；从任意旧版覆盖安装均不丢固件与数据。

| 版本 | 核心内容 | 入口 |
| :--- | :--- | :--- |
| **`天玑专版 R10`（推荐 / Latest）** | 干掉 300ms Home 键双击等待延迟（`#5143`）+ iOS App 冷启动暴速三件套：不可变系统路径缓存 + 64 分片 `ulock` 无锁快路径（`#5179`）+ Darwin `madvise`/`fcntl` 文件预读（`#5198`） | [前往下载](https://github.com/520Yui940/iDroid/releases/tag/mt6993-r10) |
| `天玑专版 R9` | 摘入上游 `#5020` **ARM Mali 专属 command pool 内存/映射防爆修复**（每 64 次动态渲染释放一次池内存，防止滑列表映射数暴涨掉帧或触发 65,530 上限崩溃） | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/mt6993-r9) |
| `天玑专版 R8` | 限制每进程空闲 GPU socket 池为 1（`#2668` 削减空闲线程与内存占用）+ 超时卡顿帧主动上报 ADPF 拉频并降低 `gpu-service` 锁竞争（`#2227`），90Hz 实测连续满帧零丢帧 | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/mt6993-r8) |
| `天玑专版 R7` | 新增启动前**机型自定义（关于本机）**，支持一键切换 iPhone 15 Pro Max / 16 Pro / 16 Pro Max / 17 Pro / 17 Pro Max / **18 Pro Max**（默认保持 iPhone 14 零副作用） | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/mt6993-r7) |
| `天玑专版 R6` | 联发科 PowerHAL ADPF 31 线程上限与真实刷新率建会话 + 自定义照片壁纸全链路修复（不闪退、主屏不洋红、自动清理旧坏快照） | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/v0.8.6-mt6993) |
| `天玑专版 R4` | 新增 iOS 原生真灵动岛开关（默认关）、安卓一键导入图片/文件（带一键清理）、APK 瘦身至 46.7 MB | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/v0.8.4-mt6993) |
| `天玑专版 R2` | 严格一致缩放（默认 `2× · 780×1688`）+ 含实机录屏附件 `demo-v0.8.2-mt6993.mp4` | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/v0.8.2-mt6993) |
| `经典留档 WP-8` | 早期经典版本，原样留档不动 | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/v0.6-mt6993-wp8) |

> **选包建议**：8GB / 12GB 内存机型直接下载 **`*-ultralite.apk`**（默认开启低内存精简模式）；16GB 及以上内存可选标准版。

## 想要流畅，这几步建议必做

1. **Liquid Glass 调到更透明（最左边那一档）**：大幅降低毛玻璃模糊与合成开销，滑屏和动画明显更顺。
2. **删掉左侧负一屏的小组件**：小组件扩展很吃内存，12GB 机型容易反复触发 OOM 杀进程并拖慢滑屏。
3. **不要常开性能监控悬浮窗（Perf HUD）**：测完帧率记得关掉，常开本身也会持续占用调度资源。
4. **别在 iOS 设置里改「显示缩放」**：如需调整清晰度/缩放，请在安卓侧 iDroid 设置里改；万一在 iOS 里误点了，强退重启一次 iDroid 会自动还原。
5. **尽量拔掉充电线、减少后台占用**：边充边玩容易提前撞到厂商温控墙导致 CPU/GPU 锁半频；启动前关闭安卓侧非必要后台可减少分页内存换页卡顿。

## 本专版核心优化与特性

本分支基于稳定的单系统 iOS 底座持续深度调优，并精准摘入多项上游核心修复（`#1587`、`#1735`、`#1815`、`#2227`、`#2668`、`#2806`、`#3003`、`#3227`、`#3501`、`#3854`、`#4069`、`#5020`、`#5143`、`#5179`、`#5198`），不引入多系统膨胀负担：

### GPU / 图形翻译补丁（纯开源，不动闭源驱动）
- **`metal2vulkan`**（`gpu/patches/metal2vulkan/0049..0056`）：
  - 通过 `VK_EXT_shader_tile_image` 解锁 Mali 动态渲染；
  - `HostOvers` 128-bit 摘要跳过未变更内存拷贝；
  - 使用 `TRANSIENT_ATTACHMENT` + `LAZILY_ALLOCATED` 无内存 Tile Scratch；
  - 修复相机计算管线 `StorageTextureNumericType` 与 simdgroup scratch；
  - 去重 Pass-start `ALL_COMMANDS` 屏障，并加入有界 `heap_image_requirements` 缓存；
  - 摘入上游 `#1587`：nearest 像素采样器运行时 `TexelOffset` 改为中心坐标偏移，绕开 Mali 缺少 `VK_KHR_maintenance8` 导致的 `PhotosPosterProvider`（自定义照片壁纸）与 `MobileNotes`（备忘录图片）`MPSLibrary` 编译崩溃；
  - 摘入上游 `#5020`：在 ARM Mali 闭源驱动上，command pool 每累计 64 次动态渲染就在下次 reset 时带 `RELEASE_RESOURCES` 释放池内存，防止长时间滑列表导致 `mmap` 映射数逼近 65,530 上限、越用越卡或崩溃。
- **`reims-vgpu` & `gpu-host`**（`gpu/patches/reims-vgpu/0028..0030`、`gpu/host/gpu-host.cpp`、`gpu/host/frame_hint.hpp`）：
  - 暴露线程安全 FFI 绕过 Ring-0 直通 `RGFX_CMD_HEAP_TEXTURE_SIZE_AND_ALIGN`（`536`）查询（将该查询耗时从 ~70–166 ms/s 降至 ~1–3 ms/s）；
  - 接入 Android API 35/36 ADPF（`createSessionUsingConfig` / `reportActualWorkDuration2` / `notifyWorkloadSpike`），摘入上游 `#3003`（`mali-event-hand` / `ImageReader-*` 分级）、`#4069`（联发科 PowerHAL 31 线程上限，规避 `size >= 32` 静默丢弃）、`#3854`（按真实刷新率周期锚定建会话目标）、`#2227`（超时卡顿帧主动上报 ADPF 抢先拉频 + `gpu-service` 锁外唤醒）与 `#2668`（单进程空闲 plain GPU socket 池上限压至 1）；
  - 后台隐藏窗口降频节流。

### Android 应用层改动（`app/src/dev/idroid/panel/`）
- 默认 `2×（780×1688）` 严格一致缩放（遵循上游 `#1388`），恢复设置页缩放与清晰度切换，并在开机前自动清理 `IOMobileGraphicsFamily.plist` 防止 iOS 显示缩放误触卡死；
- 默认 90Hz 刷新率（设置支持 60 / 90 / 120 Hz），新增启动前配置页与可开关的性能 HUD；
- **Ultra-Lite 模式**：禁用 7 个无用常驻后台（`geod`、`mobilerepaird`、`replayd`、`safetyalertsd`、`sleepd`、`momentsd`、`tipsd`）；
- 摘入上游 `#3501` **iOS 原生真灵动岛**（默认「关闭（最流畅）」，设置页可一键切「仅实时活动 / 常显」）；
- 新增 **机型自定义（关于本机）**：设置页一键切换 `iPhone 15 Pro Max` / `16 Pro` / `16 Pro Max` / `17 Pro` / `17 Pro Max` / `18 Pro Max`（同步改 `sysctl` 与 IOKit 节点并自动刷新 `MobileGestalt` 缓存）；
- **内核冷启动与交互优化**（`#5143` / `#5179` / `#5198`）：开启 `SBDisableHomeButtonDoublePress` 干掉 300ms Home 键延迟；iOS 解锁不可变系统路径缓存 `g_sys_cache` + 64 分片 `ulock` 无锁快路径；真正落实 Darwin `madvise` 与 `fcntl(F_RDADVISE/F_SPECULATIVE_READ/F_RDAHEAD)` 文件预读；
- 摘入上游 `#2806` + `#1815` **相册照片壁纸全链路修复**（无 HEVC 编码器时自动以 PNG/JPEG 保存；`_FBSSnapshot` 走标准 8-bit 色域避免 P3 双平面 `b3a8` 生成全零 ASTC 导致 Mali 渲染洋红主屏，并在开机前自动清理旧的全零 `.atx` 坏快照）；
- 新增 **安卓一键导入图片 / 文件到 iOS**（设置页纯 Java 文件选择器复制到 iOS「文件 → 我的 iPhone」，带一键清理；**需保留 iOS 自带「文件」App**）；
- 摘入上游 `#1735`（支持 `./Payload/` 前缀砸壳 IPA）与 `#3227`（中央目录读取，支持 TrollDecrypt 砸壳包）；
- 并行包名 `dev.idroid.mt6993` + 独立 GPU socket（`@dev.idroid.mt6993.gpu`）+ 独立通信端口（`27062 / 27063`），与官方包彻底隔离。

## 致谢与协议

本项目基于 [tiann/iDroid](https://github.com/tiann/iDroid) 进行天玑 9500 独立适配，遵循原项目 **GPL-3.0-or-later** 开源协议。技术架构与构建说明见 [docs/architecture.md](docs/architecture.md) 与 [gpu/README.md](gpu/README.md)。
