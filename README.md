<p align="center">
  <img src="assets/idroid-logo.svg" alt="iDroid" width="88" height="88">
</p>

<h1 align="center">iDroid — 天玑 9500（MT6993 / Mali-G1-Ultra）实验适配版</h1>

<p align="center">
  基于上游 <a href="https://github.com/tiann/iDroid">tiann/iDroid</a>（v0.8 底座）的个人实验构建，针对天玑 9500 / Mali-G1-Ultra MC12 与 12GB 内存机型优化。<br>
  并行包名 <code>dev.idroid.mt6993</code>，独立通信端口 <code>27062 / 27063</code>，可与官方 <code>dev.idroid.panel</code> 共存。
</p>

<p align="center">
  <a href="https://github.com/520Yui940/iDroid/releases/latest"><strong>下载最新版（v0.8.6-mt6993）</strong></a> ·
  <a href="https://github.com/520Yui940/iDroid/releases/download/v0.8.2-mt6993/demo-v0.8.2-mt6993.mp4">实机演示视频</a> ·
  <a href="https://github.com/520Yui940/iDroid/releases/tag/v0.6-mt6993-wp8">旧版留档（v0.6 WP-8）</a> ·
  <a href="https://github.com/tiann/iDroid">上游主仓库</a>
</p>

---

> **测试环境与免责声明**
> - 本仓库改动仅在个人单机实测：**vivo X300 Pro（V2502DA）**，Android 17（API 37），12GB RAM，天玑 9500（MT6993），Mali-G1-Ultra MC12。
> - 不同机型、系统版本、内存容量与厂商温控策略（如壳温 42°C 左右触发的 PowerHAL 锁频）差异很大，**不保证在其他设备或同款不同系统上复现相同帧率或稳定性**。
> - 仅保留 iPhone（iOS 27）相关资产以精简包体；**Wi-Fi 桥接、相机等上游未完备问题未做额外修复**。
> - 本项目不包含任何苹果固件或闭源驱动补丁，所有改动均为开源代码（GPL-3.0-or-later），固件由应用直接从苹果服务器下载。

## 版本下载

| 版本 | 适用建议 | 入口 |
| :--- | :--- | :--- |
| **`v0.8.6-mt6993`（推荐 / Latest）** | 联发科 PowerHAL ADPF 31 线程上限与真实刷新率建会话（`#4069`/`#3854`）+ 修复 P3 广色域快照导致自定义照片壁纸洋红/全零（`#1815` + 自动清理坏快照） | [前往下载](https://github.com/520Yui940/iDroid/releases/tag/v0.8.6-mt6993) |
| `v0.8.5-mt6993` | 修复 Mali 无 `VK_KHR_maintenance8` 导致自定义照片壁纸保存失败与备忘录图片闪退（摘入上游 `#1587` 运行时 `TexelOffset` 中心偏移下降） | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/v0.8.5-mt6993) |
| `v0.8.4-mt6993` | 新增 iOS 原生真灵动岛开关（默认关）、照片壁纸无 HEVC 保存修复、安卓一键导入图片/文件（带一键清理），APK 瘦身至 46.7 MB | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/v0.8.4-mt6993) |
| `v0.8.3-mt6993` | 摘入 `#3003` Mali ADPF、`#1735/#3227` IPA 修复与 `27062` 端口隔离 | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/v0.8.3-mt6993) |
| `v0.8.2-mt6993` | 含实机录屏附件 `demo-v0.8.2-mt6993.mp4` | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/v0.8.2-mt6993) |
| `v0.6-mt6993-wp8` | 早期 v0.6 底座经典版，原样留档不动 | [查看版本](https://github.com/520Yui940/iDroid/releases/tag/v0.6-mt6993-wp8) |

> **选包建议**：8GB / 12GB 内存机型直接下载 **`*-ultralite.apk`**（默认开启低内存精简模式）；16GB 及以上内存可选标准版。

## 想要流畅，这几步建议必做

1. **Liquid Glass 调到更透明（最左边那一档）**：大幅降低毛玻璃模糊与合成开销，滑屏和动画明显更顺。
2. **删掉左侧负一屏的小组件**：小组件扩展很吃内存，12GB 机型容易反复触发 OOM 杀进程并拖慢滑屏。
3. **不要常开性能监控悬浮窗（Perf HUD）**：测完帧率记得关掉，常开本身也会持续占用调度资源。
4. **别在 iOS 设置里改「显示缩放」**：如需调整清晰度/缩放，请在安卓侧 iDroid 设置里改；万一在 iOS 里误点了，强退重启一次 iDroid 会自动还原。
5. **尽量拔掉充电线、减少后台占用**：边充边玩容易提前撞到厂商温控墙导致 CPU/GPU 锁半频；启动前关闭安卓侧非必要后台可减少分页内存换页卡顿。

## 相比上游 v0.8 的主要改动

### GPU / 图形翻译补丁（纯开源，不动闭源驱动）
- **`metal2vulkan`**（`gpu/patches/metal2vulkan/0049..0055`）：
  - 通过 `VK_EXT_shader_tile_image` 解锁 Mali 动态渲染；
  - `HostOvers` 128-bit 摘要跳过未变更内存拷贝；
  - 使用 `TRANSIENT_ATTACHMENT` + `LAZILY_ALLOCATED` 无内存 Tile Scratch；
  - 修复相机计算管线 `StorageTextureNumericType` 与 simdgroup scratch；
  - 去重 Pass-start `ALL_COMMANDS` 屏障，并加入有界 `heap_image_requirements` 缓存；
  - 摘入上游 `#1587`：nearest 像素采样器运行时 `TexelOffset` 改为中心坐标偏移，绕开 Mali 缺少 `VK_KHR_maintenance8` 导致的 `PhotosPosterProvider`（自定义照片壁纸）与 `MobileNotes`（备忘录图片）`MPSLibrary` 编译崩溃。
- **`reims-vgpu` & `gpu-host`**（`gpu/patches/reims-vgpu/0028..0030`、`gpu/host/gpu-host.cpp`、`gpu/host/frame_hint.hpp`）：
  - 暴露线程安全 FFI 绕过 Ring-0 直通 `RGFX_CMD_HEAP_TEXTURE_SIZE_AND_ALIGN`（`536`）查询（将该查询耗时从 ~70–166 ms/s 降至 ~1–3 ms/s）；
  - 接入 Android API 35/36 ADPF（`createSessionUsingConfig` / `reportActualWorkDuration2` / `notifyWorkloadSpike`），摘入上游 `#3003`（`mali-event-hand` / `ImageReader-*` 分级）、`#4069`（联发科 PowerHAL 31 线程上限，规避 `size >= 32` 静默丢弃）与 `#3854`（按真实刷新率周期锚定建会话目标）；
  - 后台隐藏窗口降频节流。

### Android 应用层改动（`app/src/dev/idroid/panel/`）
- 默认 `2×（780×1688）` 严格一致缩放（遵循上游 `#1388`），恢复设置页缩放与清晰度切换，并在开机前自动清理 `IOMobileGraphicsFamily.plist` 防止 iOS 显示缩放误触卡死；
- 默认 90Hz 刷新率（设置支持 60 / 90 / 120 Hz），新增启动前配置页与可开关的性能 HUD；
- **Ultra-Lite 模式**：禁用 7 个无用常驻后台（`geod`、`mobilerepaird`、`replayd`、`safetyalertsd`、`sleepd`、`momentsd`、`tipsd`）；
- 摘入上游 `#3501` **iOS 原生真灵动岛**（默认「关闭（最流畅）」，设置页可一键切「仅实时活动 / 常显」）；
- 摘入上游 `#2806` + `#1815` **相册照片壁纸全链路修复**（无 HEVC 编码器时自动以 PNG/JPEG 保存；`_FBSSnapshot` 走标准 8-bit 色域避免 P3 双平面 `b3a8` 生成全零 ASTC 导致 Mali 渲染洋红主屏，并在开机前自动清理旧的全零 `.atx` 坏快照）；
- 新增 **安卓一键导入图片 / 文件到 iOS**（设置页纯 Java 文件选择器复制到 iOS「文件 → 我的 iPhone」，带一键清理；**需保留 iOS 自带「文件」App**）；
- 摘入上游 `#1735`（支持 `./Payload/` 前缀砸壳 IPA）与 `#3227`（中央目录读取，支持 TrollDecrypt 砸壳包）；
- 并行包名 `dev.idroid.mt6993` + 独立 GPU socket（`@dev.idroid.mt6993.gpu`）+ 独立通信端口（`27062 / 27063`），与官方包彻底隔离。

## 致谢与协议

本仓库为 [tiann/iDroid](https://github.com/tiann/iDroid) 的社区实验分支，遵循原项目 **GPL-3.0-or-later** 开源协议。技术架构与构建说明见 [docs/architecture.md](docs/architecture.md) 与 [gpu/README.md](gpu/README.md)。
