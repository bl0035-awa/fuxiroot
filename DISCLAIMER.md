# 免责声明 / Disclaimer

## 中文

本软件（FuxiRoot）仅用于**你本人拥有并明确授权测试的设备**上的安全研究与学习。请勿用于任何未经授权的设备、系统或网络；使用者应自行确认所在司法辖区的法律与合规要求。

- 本软件通过内核漏洞获取**临时 root**，属于高风险操作。
- 竞态失败可能导致设备冻结、黑屏、无响应，通常需要长按电源键强制重启；在极少数情况下可能造成数据丢失或设备状态异常。
- 本软件本身不刷写 boot/系统分区、不格式化存储；但 root 之后安装、运行或授予权限的任何软件与操作，其后果由使用者自行承担。
- 临时 root 在完整重启后失效；应用不保证能够绕过任何安全检测、反作弊或企业设备策略。
- 第三方 Root 管理器、Zygisk 模块、LSPosed 模块及 Shizuku 的行为不受本应用控制；使用前请自行了解并遵守其许可与风险说明。
- 本软件按“现状”（AS IS）提供，不附带任何明示或暗示的担保，包括但不限于适销性、特定用途适用性和不侵权。作者与贡献者不对任何直接或间接损失负责。
- 第三方二进制（包括但不限于 GhostRoot 的 0073 利用器、fuxi 8550 内核 payload、Shizuku API）的版权与解释权归原作者所有；详见 `THIRD_PARTY_NOTICES.md`。

如不同意上述条款，请立即停止使用并卸载本软件。

## English

FuxiRoot is provided for security research and education on devices you own or are explicitly authorized to test. Do not use it on devices, systems, or networks you do not own or have permission to test. You are responsible for complying with the laws and policies applicable in your jurisdiction.

This software obtains **temporary root** through kernel vulnerabilities and is inherently high-risk. A failed race may freeze or hang the device; a force reboot via the power button is usually required, and data loss or device instability cannot be excluded. The software itself does not flash partitions, but anything you do with root privileges is entirely your responsibility. Temporary root disappears after a full reboot. No warranty of any kind is provided; use at your own risk.

Third-party components retain their own copyrights and licenses. See `THIRD_PARTY_NOTICES.md`.
