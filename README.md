<p align="center">
  <img src="assets/idroid-logo.svg" alt="iDroid" width="88" height="88">
</p>

<h1 align="center">iDroid — 天玑 9500（MT6993）v0.12 实验分支</h1>

<p align="center">
  <strong>简体中文</strong> · <a href="README.en.md">English</a>
</p>

<p align="center">
  <strong>⚠️ 实验性分支（Experimental）</strong>：基于上游 <code>tiann/iDroid 0.12.0-385</code> 底座构建的天玑 9500（MT6993 / Mali-G1-Ultra MC12）精简定制版。<br>
  与 <strong>0.8 稳定分支（<code>feat/mt6993-v0.8</code> / R1 ~ R10）</strong> 彻底隔离；并行包名 <code>dev.idroid.mt6993</code>，可直接覆盖安装并复用已有 iOS 固件，也可随时 <code>adb install -r -d</code> 回退稳定版。
</p>

<p align="center">
  <a href="https://github.com/520Yui940/iDroid/releases/tag/mt6993-r11"><strong>下载实验版（MT6993-R11 Pre-release）</strong></a> ·
  <a href="https://github.com/520Yui940/iDroid/tree/feat/mt6993-v0.8">返回 0.8 稳定分支（R10）</a> ·
  <a href="https://github.com/tiann/iDroid">上游项目</a>
</p>

---

> **测试环境与免责声明**
> - 本实验分支仅在个人单机实测：**vivo X300 Pro（V2502DA）**，Android 17（API 37），12GB RAM，天玑 9500（MT6993），Mali-G1-Ultra MC12。
> - 本分支以 **Pre-release（预发布）** 形式独立维护，不影响 0.8 稳定分支（`feat/mt6993-v0.8`）与正式 Latest Release（`MT6993-R10`）。
> - 本项目不包含任何苹果固件或闭源驱动补丁，所有改动均为开源代码（GPL-3.0-or-later），固件由应用直接从苹果服务器下载。

## 实验版 `MT6993-R11` 核心变化（相对 0.8 稳定版）

### 1. 升级至上游 `0.12.0-385` 新底座（已原生合入全部天玑/Mali 核心修复）
- **120 Hz / 90 Hz 实测满帧**：vivo X300 Pro 实测着色器预热仅 ~113 ms，ADPF 严格遵守联发科 31 线程上限，swap-to-picture 中位延迟 **0.9 ~ 3.9 ms**，`0 dropped` / `0 waits for release`；
- **内置 Sileo + Tweak 注入开关**：设置 → 设备内一键开启/关闭越狱环境与插件注入；
- **原生功能补齐**：12GB 内存自动 Jetsam 回收、真实 GPS 定位、ReplayKit H.264 录屏、`jemalloc` 内存分配器、`SYNC_FD` 显式同步、全新 Material 3 设置界面。

### 2. 天玑 9500（MT6993）专版精简与定制
- **极致瘦身至 31.5 MB**：剔除高通 Adreno Turnip、PanVK、macOS、Apple Watch 等天玑 9500 用不到的非 iPhone 资产（共裁减 33.9 MB 未压缩体积）；
- **仅保留 iPhone / iOS**：锁定单系统 iPhone，彻底移除设置与搜索里的 MacBook Air / iPad / Apple Watch / Apple TV / HomeView 选项；
- **开屏独立启动页**：启动前先展示 `iDroid MT6993` 启动面板（实时显示当前机型、灵动岛与帧率档位），可一键「启动 iOS」或「进入设置」；
- **机型自定义（关于本机）**：支持一键切换 `iPhone 14` / `15 Pro Max` / `16 Pro` / `16 Pro Max` / `17 Pro` / `17 Pro Max` / **`18 Pro Max`**，通过原生 `--device-model` 自动刷新 `MobileGestalt` 缓存；
- **刷新率档位补齐**：设置 → 显示 → 刷新率支持 **自动 / 120 Hz / 90 Hz / 60 Hz / 30 Hz**；
- **并行隔离**：包名 `dev.idroid.mt6993`、独立 ContentProvider Authorities 与独立 GPU 抽象套接字 `@dev.idroid.mt6993.gpu.*`，与官方 `dev.idroid.panel` 共存互不干扰；
- **关于页与仓库指向**：移除指向上游官方包的 Beta 更新开关，源码、Releases 与问题反馈统一指向本仓库（保留上游 `tiann/iDroid` 致谢与 GPL-3.0 协议）。

## 致谢与协议

本项目基于 [tiann/iDroid](https://github.com/tiann/iDroid) 进行天玑 9500 实验性适配，遵循原项目 **GPL-3.0-or-later** 开源协议。
