# Runtime integration plan

## Selected stack

- **CPU translation:** Box64, built and tested for Android ARM64.
- **Windows compatibility:** Proton-derived runtime, not a desktop Linux Proton archive copied unchanged.
- **Graphics translation:** DXVK for D3D9/10/11 and VKD3D-Proton for D3D12, only where the Android Vulkan driver exposes the capabilities required by the selected build.
- **Device target:** MediaTek SoCs with Mali GPUs; support is capability-based, not a blanket guarantee for every MediaTek device.

## Important engineering constraint

Upstream desktop Proton is not an Android-ready payload. It expects a Linux userspace, filesystem layout, libraries, process model, and integration scripts that Android does not provide. A usable Android build needs an Android-compatible Wine/Proton fork or a porting layer, a compatible Box64 build, graphics translation libraries, and tested runtime setup. Do not download a random desktop Proton release and label it Android-compatible.

## Runtime directory contract

The app inspects these app-private directories:

- `files/runtimes/box64/bin/box64`
- `files/runtimes/proton/proton`
- `files/runtimes/proton/files/bin/wine`
- `files/runtimes/dxvk/x64/dxgi.dll`
- `files/runtimes/dxvk/x64/d3d11.dll`
- `files/runtimes/vkd3d/x64/d3d12.dll`

The current implementation only validates payload presence. It does not download, extract, execute, or claim these runtimes are installed.

## Upstream projects and licensing

- Box64: https://github.com/ptitSeb/box64
- Proton: https://github.com/ValveSoftware/Proton
- DXVK: https://github.com/doitsujin/dxvk
- VKD3D-Proton: https://github.com/HansKristian-Work/vkd3d-proton

Before bundling or redistributing any binary, pin an exact upstream revision, review its license and notices, record build provenance, and produce a reproducible Android-targeted build. Device validation must cover Mali driver versions and Vulkan extensions.

## Next implementation gates

1. Build Box64 for Android arm64-v8a and verify execution in an Android app-private filesystem.
2. Select and pin an Android-compatible Wine/Proton integration base.
3. Implement payload installation with archive path traversal protection and SHA-256 verification.
4. Implement per-game prefix lifecycle and process supervision.
5. Validate Direct3D translation on real MediaTek/Mali devices.
