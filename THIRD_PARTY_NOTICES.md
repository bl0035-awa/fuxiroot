# Third-Party Notices

FuxiRoot is derived from and redistributes components from the following projects. Their original copyrights and licenses remain in effect.

## GhostRoot

- Repository: https://github.com/FUVL2021/ghostroot
- License: MIT (see `LICENSE`)
- Copyright: GhostRoot contributors
- Used for: shell-domain acquisition, 0073 implementation, fuxi 8550 root flow, initial UI structure, and the native libraries listed below.

### `libfuxi8550.so`

- Author: 御坂114514
- Included in GhostRoot as `app/lib/arm64-v8a/libfuxi8550.so` (MD5 `142355ab39b9205f2cb673afd430fa3c`).
- Description: fuxi / SM8550 kernel privilege-escalation payload. The upstream project states that the payload targets SM8550 devices and contains hard-coded kernel symbol offsets. It is included here for research and reproduction only. Copyright and interpretation rights belong to the original author. If the author requests its removal, the maintainers will remove it promptly.

### `libghostroot.so`

- From GhostRoot (CVE-2026-0073 wireless-debugging channel component)
- Copyright belongs to the GhostRoot contributors / original author.

## Shizuku

- Project: https://github.com/RikkaApps/Shizuku
- License: Apache License 2.0
- Files included: `app/libs/shizuku-api-13.1.5.jar`, `app/libs/shizuku-aidl-13.1.5.jar`, `app/libs/shizuku-provider-13.1.5.jar`
- Used for: the Shizuku shell-domain bridge. The application supports any Shizuku-compatible ADB-mode service; the service itself is a separate app supplied by the user.

## Other projects (not bundled)

The following projects are referenced or used by the test device but are not part of this APK:

- SukiSU Nova / KernelSU — Root manager implementation and kernel modules.
- OnyxZygisk — Zygisk implementation for KernelSU late-load.
- LSPosed — Xposed framework.

Please refer to their respective repositories and licenses.

## Built-in Android resources

This project uses only standard Android framework resources and the Shizuku jars listed above. No AndroidX support libraries are bundled.
