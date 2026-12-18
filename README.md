# FuxiRoot

**面向 Xiaomi 13（fuxi / 2211133C）的 GhostRoot 式本机临时 Root 工具。**

FuxiRoot 在手机本机通过 **Shizuku（ADB 模式）** 获取 `shell` 域，执行 fuxi 8550 内核提权 payload，然后优先用 **SukiSU Nova**（随机名 `ksud`）或 **官方 KernelSU** 加载内核模块。整个过程无需电脑运行提权流程；重启手机后 root 自动消失。

> 仅用于你本人拥有设备的安全研究与学习。请勿用于未经授权的设备。

**项目主页：** [bl0035-awa.github.io/fuxiroot](https://bl0035-awa.github.io/fuxiroot/) · **参与贡献：** [CONTRIBUTING.md](CONTRIBUTING.md)

> **高风险警告（必看）**
> 使用或允许他人使用本工具可能导致手机**变砖、无法开机或数据全部丢失**。仅限本人拥有并可承担数据损失的设备使用；请勿转借或替他人操作。无论实际使用者是谁，因使用、误用、转借、代操作或他人使用本工具造成的全部风险与后果均由实际使用者自行承担；在适用法律允许的最大范围内，作者、维护者、贡献者及发布者不承担任何责任，也不提供数据恢复、维修或赔偿。详见 [DISCLAIMER.md](DISCLAIMER.md)。

[![FuxiRoot 主界面](docs/screenshot-main.png)](docs/screenshot-main.png)

[![FuxiRoot 关于页](docs/screenshot-about.png)](docs/screenshot-about.png)

**下载：** [GitHub Releases · FuxiRoot v1.2](https://github.com/bl0035-awa/fuxiroot/releases/latest)

APK：`FuxiRoot-1.2.apk`（SHA-256：`962A3169CFBB3E1A1B76D4B9568DF63A73E54653E38DA6DBB5ED3B46A8C6A691`）

> **v1.2 签名密钥已更换。** v1.0/v1.1 的签名密钥曾随源码公开，已退役；v1.2 使用新的私有发布密钥（不进入仓库，签名证书 SHA-256：`2E:76:6B:C1:DB:9F:DC:1B:E5:8E:09:D1:01:A9:C8:72:9F:26:04:37:49:F3:31:64:0A:53:36:07:F4:D8:A4:43`）。因为签名不同，安装 v1.2 前需要先卸载 v1.0/v1.1；卸载会清除应用数据与 Shizuku 授权。旧密钥无法升级 v1.2。

**v1.2 更新：** 主界面右上角新增设置图标，打开类似 InstallerX 风格的“关于”页：GitHub 源码、开放源代码许可、获取更新，以及运行日志导出。日志现在边运行边落盘，即使 OnyxZygisk 触发软重启导致 App 被杀死，也能导出最近日志。

## 当前验证环境

| 项目 | 值 |
|---|---|
| 机型 | Xiaomi 13 / fuxi / 2211133C |
| 系统 | HyperOS OS3.0.310.0.WMCCNXM，Android 16 |
| 内核 | `5.15.194-android13-8-00019-gf4321180a397-ab15212794` |
| 安全补丁 | 2026-10-01 |
| Root 管理器 | SukiSU Nova v3.0.0-r1（35058） |
| 实测结果 | Shizuku → fuxi 8550 → SukiSU Nova LKM（565248 字节）加载成功 |

已验证的 fuxi 内核快照：

- `5.15.178-android13-8-00021-g6f2f96be86b9-ab13729987`
- `5.15.194-android13-8-00019-gf4321180a397-ab15212794`

其他机型、其他内核或 HyperOS 4 / Android 17 不支持。App 内也会就此做硬校验，避免用错内存偏移。

## 机型与版本硬检测

App 启动时、以及每次真正开始提权前都会重复检测以下四项：

| 检测项 | 要求 |
|---|---|
| 设备 | `Build.DEVICE` 必须是 `fuxi` |
| 型号 | `Build.MODEL` 必须是 `2211133C`（Xiaomi 13） |
| Android | 必须为 Android 16（SDK 36） |
| HyperOS | `ro.mi.os.version.name` 以 `OS3` 开头，且 `ro.mi.os.version.code=3` |
| 内核 | 必须是上表中的精确 5.15.178 / 5.15.194 内核串 |

检测失败时：

- 主界面“兼容性检测”显示不通过原因；
- 状态栏显示“不兼容 …；已禁用提权”；
- “一键获取 Root”按钮被禁用；
- 即使绕过 UI，后台提权逻辑也会再次调用同一检测并中止。

已在 K50（rubens / Android 14 / HyperOS 2）上验证：界面显示“兼容性检测：不通过 — 设备不是 fuxi”，按钮 `enabled=false`。

## 设置/关于页与日志导出

主界面右上角的齿轮图标打开“关于”页：

- **查看源代码**：打开本项目的 GitHub 仓库；
- **开放源代码许可**：打开仓库中的第三方许可说明；
- **获取更新**：打开 GitHub Releases；
- **导出日志**：通过系统分享面板把最近日志导出/发送。

运行日志从 v1.2 起在每条日志产生时立即追加到应用私有文件 `fuxiroot_runtime.log`，不再只依赖一次运行结束后的统一保存。因此软重启或进程被杀后，仍可在下次打开关于页时导出。

## 为什么需要 Shizuku？

本 App 支持两条 shell 域通道：

1. **0073 / 无线调试**（CVE-2026-0073）：需要开启无线调试；
2. **Shizuku（ADB 模式）**：通过已有 Shizuku 服务借用 `uid=2000 shell` 域。

在本文验证机的 2026-10-01 安全补丁上，0073 在 TLS 阶段被服务端拒绝（`CERTIFICATE_UNKNOWN`）。因此当前固件**需要先启动 Shizuku 并授权 FuxiRoot**，App 在 0073 失败后会自动进入 Shizuku 通道并询问是否继续。

> 重装 App、清除 App 数据或撤销 Shizuku 授权后，需要重新在 Shizuku 中允许 FuxiRoot。  
> 本 App 不启动 Shizuku 服务本身；Shizuku 的 ADB 模式可以用电脑启动，也可以在支持本机无线调试激活的 Shizuku 客户端里启动。

## 使用步骤

1. 安装/保持已安装的 Root 管理器：**SukiSU Nova**（优先）或官方 KernelSU。
2. 启动 Shizuku（ADB 模式），并在 Shizuku 中允许 **FuxiRoot**。
3. 打开 FuxiRoot；在“Root 管理器”下拉框中选择管理器（默认优先 SukiSU Nova）。
4. 点击 **一键获取 Root**，在弹出的“高风险操作 · 请确认”中点击 **我已了解，继续**。取消不会触发任何提权操作。
   - 如无线调试开启，会先尝试 0073；失败后提示是否使用 Shizuku，选 **用 Shizuku**。
   - 之后自动定位所选管理器的 `ksud`（支持 SukiSU Nova 的随机文件名）、推送 fuxi payload 并执行提权。
5. 提权成功后：
   - SukiSU Nova / KernelSU 内核模块加载；
   - `ksud late-load` 会执行模块的 late-load / service 脚本；
   - OnyxZygisk 等 Zygisk 模块会**自动触发框架软重启**，App 可能随之中断，这是正常现象；
   - 等系统恢复后，打开 **SukiSU Nova** 查看 root 状态。
6. 完整重启会清除临时 root；SELinux 恢复 Enforcing。需要时重新启动 Shizuku 后再次运行本 App。

### 失败处理

fuxi 8550 的提权链存在竞态；出现以下情况代表本轮失败，**先完整重启手机**再重试，不要在同一启动里连续运行：

- 日志出现 `one-shot PI state alive`
- 日志出现 `atomic credential transaction verification failed`
- 内核卡死 / 黑屏 / 无响应（长按电源键强制重启）

本 App 目前不做自动重启和自动重试；每次失败后手动重启。

## 实现说明

- **管理器识别**
  - 优先匹配 `SukiSU Nova`（`com.sukisu.nova`）；
  - 扫描管理器 APK 的 `lib/arm64` 目录，同时支持 `libksud.so` 和包含 `userspace/ksud/src` 标记的随机名 ksud（SukiSU Nova 即属于后者）；
  - 向 `late-load` 显式传 `--package-name <pkg>`；
  - 支持官方 KernelSU / ReSukiSU / SukiSU Ultra；启动前可在下拉框切换。
- **验证**：提取 `ksud` 并执行后，App 会等待并检查 `/proc/modules` 中的 `kernelsu`，只有 LKM 真正加载才报告完成。
- **日志轮询**：提权进程在后台启动并重定向日志，App 每 2 秒轮询一次，避免等待被后台守护进程继承的 stdout 管道。
- **精确内核检查**：只允许上表中的两个 fuxi 内核串。
- **免责声明与确认**：首次启动显示完整高风险与责任限制声明；主界面常驻红色高风险提示；每次提权前再弹一次确认框，明确他人使用/转借导致变砖或数据全部丢失时，作者、维护者、贡献者及发布者不承担责任。
- **明文单 dex**：相对上游 GhostRoot 移除了加密双 dex 壳，便于审计和自定义构建。

## 构建

需要：

- Windows PowerShell
- JDK 17+（已验证 JDK 21）
- Android SDK：`platforms/android-35`、`build-tools/35.0.1`
- Python 3（用于组装 APK）

默认使用 `%LOCALAPPDATA%\Android\Sdk`。如果 SDK 路径不同，修改 `build.ps1` 中的 `$sdk`。

```powershell
# 本地开发构建：不设置环境变量时会自动生成 fuxiroot.keystore（被 .gitignore 忽略）
pwsh ./build.ps1

# 发布构建：使用与仓库分离的私有密钥
$env:FUXIROOT_KEYSTORE = 'D:\secure\fuxiroot-release.keystore'
$env:FUXIROOT_KS_PASS  = '...'
$env:FUXIROOT_KEY_ALIAS = 'fuxiroot'
pwsh ./build.ps1
```

产出 `FuxiRoot-1.2.apk`。**官方发布签名密钥不在仓库中**；没有设置 `FUXIROOT_KEYSTORE` 时生成的本地密钥只能用于自测，无法作为官方 APK 的升级包。旧 v1.0/v1.1 的公开 keystore 已从当前文件树移除并退役。

## 项目结构

```text
app/
  AndroidManifest.xml
  res/                         # 布局（含关于页）、字符串、主题、图标
  libs/                        # Shizuku 13.1.5 客户端 API/AIDL/Provider jar
  lib/arm64-v8a/               # 随 App 打包的 libghostroot.so、libfuxi8550.so
  src/io/github/os2tapshare/fuxiroot/
    MainActivity.java          # UI、通道选择、root 流程、管理器检测
    AboutActivity.java         # 关于页、日志导出
    ShizukuAdapter.java        # 通过 Shizuku 执行 shell；随机名 ksud 支持入口在 MainActivity
    ShizukuBridge.java
    Adb0073*.java              # 0073 通道（可能被新补丁修复）
    DisclaimerActivity.java
    ShellTerminalActivity.java
build.ps1                      # Windows 构建脚本
tools/add_apk_entries.py       # 把 classes.dex 与 native 库加入 aapt2 产物
native/                        # 上游 0073 参考实现（C）
docs/                          # GitHub Pages 站点（index.html/style.css）与截图
CONTRIBUTING.md                # 贡献指南
```

## 已知限制

- 仅支持 Xiaomi 13 / fuxi 上表中两个内核；**不支持 HyperOS 4 / Android 17**。
- 当前固件的 0073 通道被安全补丁拦截；没有 Shizuku 授权时无法取得 shell 域。
- 临时 root 在完整重启后消失；这不是持久 root。
- Root 成功会触发 OnyxZygisk 的框架软重启，App 可能来不及在界面上打印“完成”。请在系统恢复后打开 SukiSU Nova 确认 root。
- LSPosed / OnyxZygisk 等模块**不属于本 App 的一部分**，由 SukiSU Nova / KernelSU 管理；若软重启后模块未激活，请在管理器中重启模块服务。
- 本 App 只负责临时 root，不提供反作弊或应用列表隐藏；隐藏功能由 SukiSU 管理器提供。
- 未解锁 BL，不写分区、不刷 boot；所有内容仅在内存/临时文件与用户数据目录中。

## v1.2 变更

- 主界面右上角新增设置图标；新增“关于”页（GitHub 源码/许可/更新、日志导出）。
- 日志实时落盘，软重启/进程被杀后可导出。

## v1.1 变更

- 首次启动免责声明加强：明确列出**变砖、无法开机、数据全部丢失**，以及**他人/第三方使用或转借时作者不承担责任**。
- 主界面新增常驻高风险警告条。
- 每次点击“一键获取 Root”前弹出高风险确认框；取消不执行提权。
- 新增机型（fuxi / 2211133C）、Android 16（SDK 36）、HyperOS OS3、精确内核四项硬检测，并在 UI 与后台逻辑双重校验。
- 已在 fuxi 上验证检测通过；在 K50（Android 14 / HyperOS 2）上验证不兼容并禁用按钮。

免责声明页截图：[docs/screenshot-disclaimer.png](docs/screenshot-disclaimer.png)

## 参与贡献

欢迎提交问题、修复与文档改进。开始前请阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。项目主页是 [bl0035-awa.github.io/fuxiroot](https://bl0035-awa.github.io/fuxiroot/)；站点源文件在 `docs/`。

## 致谢与来源

- [FUVL2021/GhostRoot](https://github.com/FUVL2021/ghostroot)（MIT）：本 App 的界面、0073/Shizuku 双通道和 root 流程基础；
- **御坂114514**：`libfuxi8550.so` 内核提权 payload 原作者（由 GhostRoot 原样收录）；
- [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku)（Apache-2.0）：Shizuku API jar；
- SukiSU Nova、OnyxZygisk、LSPosed 原作者及贡献者；
- 原 GhostRoot 05.15.178 与 fuxi-temp-root 社区中的验证工作。

## 许可

本项目源码以 MIT 许可发布，详见 [LICENSE](LICENSE)；第三方组件与 payload 归属见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。使用前请阅读 [DISCLAIMER.md](DISCLAIMER.md)。
