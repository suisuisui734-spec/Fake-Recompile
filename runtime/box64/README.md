# Box64 Android ARM64 payload

This workflow builds the **official ptitSeb/box64** source for Android bionic ARM64 using the Android NDK. It pins upstream revision `0df733f7490ced7ddbf7639df9ebbd1ac6f0bf6f` so the build is reproducible.

## Build profile

- Android NDK r26b, API 31
- `ANDROID=1`, `ARM_DYNAREC=1`, `BAD_SIGNAL=1`
- Release build; no ARM64EC path
- Separate `.tar.zst` payload; Box64 is not embedded in the APK

## Output layout

The GitHub Actions artifact publishes two separate files:

- `box64-android-arm64.tar.zst` containing `bin/box64`
- `package/manifest.json`, supplied separately to `RuntimeInstaller.install(...)`

The manifest follows Fake-Recompile runtime schema v1 and marks the Box64 executable as executable. The Android app's installer verifies its size and SHA-256 before activation.

## Important limitations

A successful cross-build only proves that the ARM64 Android binary was produced. It does **not** prove that Android permits execution from the app's runtime directory, that Box64 can locate all required bionic/system libraries in the app sandbox, or that a Windows game can launch. Those require runtime integration and device tests.

The payload currently contains Box64 only. Proton/Wine, x86_64 guest libraries, DXVK, and VKD3D-Proton are separate integration milestones. Do not label this artifact as a complete PC-game runtime.

Upstream: https://github.com/ptitSeb/box64
