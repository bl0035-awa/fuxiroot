# Contributing / 参与贡献

感谢你愿意改进 FuxiRoot。提交 Issue 或 Pull Request 前，请先阅读下面的约定。

## 先读这些

- [README.md](README.md)：项目功能、支持范围、构建与使用步骤；
- [DISCLAIMER.md](DISCLAIMER.md)：高风险与责任限制；
- [GitHub Pages](https://bl0035-awa.github.io/fuxiroot/)：项目主页；
- 现有 Issue 与 Pull Request，避免重复提交。

FuxiRoot 仅支持 **Xiaomi 13（fuxi / 2211133C）+ Android 16（SDK 36）+ HyperOS OS3 + 已验证的 5.15.178 / 5.15.194 内核**。其他设备的兼容性请求请先在 Issue 中讨论；不要在未经授权的设备上测试。

参与贡献即表示你同意你的贡献按本项目的 [MIT License](LICENSE) 发布，并保留现有的第三方归属说明。

## 开发环境与构建

需要：

- Windows PowerShell
- JDK 17+（已验证 JDK 21）
- Android SDK：`platforms/android-35`、`build-tools/35.0.1`
- Python 3

```powershell
pwsh ./build.ps1
```

默认使用 `%LOCALAPPDATA%\Android\Sdk`；如 SDK 路径不同，按 README 修改 `build.ps1` 中的 `$sdk`。

- 官方发布签名密钥不在仓库中。未设置 `FUXIROOT_KEYSTORE` 时，脚本会生成一个仅用于本地自测的密钥，不要将其当作官方升级包。
- 不要提交 `*.keystore`、`*.jks`、签名口令、APK、个人日志或其他凭据/敏感材料。
- 官方 APK 只通过 GitHub Releases 分发。

## 开发约定

- 保持现有硬性兼容性检测与每次提权前的风险确认；不要为未经测试的机型、内核或 Android/HyperOS 版本放宽检测。
- 修改兼容性检测、免责声明或安全相关逻辑前，请先开 Issue 讨论。
- UI 文案保持中文；遵循现有 `android:Theme.Material`（无 AndroidX）风格，避免无故引入新依赖。
- 保持改动聚焦。不要在同一 PR 中混入无关重构、格式重排或版本号修改。
- 修改日志功能时，不要记录设备账号、密钥、口令或完整个人数据。

## 测试要求

涉及 root 链路、payload 或兼容性检测的改动，必须在真实 fuxi 设备上验证，并在 PR 中写明：

- 设备型号、Android / HyperOS 版本、内核串；
- Root 管理器与版本、Shizuku 状态；
- 测试步骤和结果；若设备或硬件条件不足以验证，请明确标注“未在真机验证”。

UI 改动请附修改前后的截图。失败重试请遵循 README 的失败处理说明：出现已知竞态失败后先完整重启，不要在同一启动中连续尝试。

## 提交 Issue

请尽量附上：

- App 版本（例如 v1.2 / versionCode 3）；
- 设备、系统、内核、Root 管理器和 Shizuku 版本；
- 从“关于 → 导出日志”获取的相关日志（请先移除个人信息）；
- 复现步骤、预期结果与实际结果。

安全漏洞或利用细节请不要直接发到公开 Issue；请优先使用 GitHub 的私密漏洞报告（如仓库已启用）或直接联系维护者。

## 提交 Pull Request

- 从 `main` 创建分支，每个 PR 只解决一个问题；
- 标题和描述说明“改了什么、为什么改、如何验证”；
- 关联相关 Issue；
- 不要附带 APK 或签名材料；
- 确认没有修改 `docs/` 中的 GitHub Pages 站点可访问性，且没有引入任何私有/敏感信息。站点源文件在 `docs/`，直接提交静态页面即可，不需要额外的构建步骤。

## 站点与文档

GitHub Pages 站点由 `main` 分支的 `docs/` 目录提供，包含 `index.html`、`style.css` 和截图。更新时请保持与 README 一致，检查移动端显示，并避免在公开页面放入任何非公开材料。

## 许可

本项目的源码采用 [MIT License](LICENSE)；第三方组件、payload 与 Shizuku 的许可归属见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。提交贡献时请确保你有权按这些条款提供相应内容。
