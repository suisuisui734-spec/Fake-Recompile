# Architecture

## Current implementation

The first milestone is an Android ARM64 app that reports basic device identity, ABI support, and the Vulkan hardware-level feature exposed by Android's package manager.

## Planned component boundaries

- **Device layer:** SoC/vendor identification and capability reporting. Detection is heuristic and must not be treated as a definitive chipset database.
- **Graphics layer:** Vulkan instance/device enumeration and Mali driver diagnostics. A package-manager feature flag is not proof that a game workload is supported.
- **Runtime layer:** Versioned, license-compliant runtime payload management.
- **Compatibility layer:** Proton/Wine userspace integration, including prefix lifecycle and environment setup.
- **CPU translation:** Box64 integration for supported x86-64 userspace workloads. This is not a substitute for kernel or driver support.
- **Container layer:** Per-game filesystem, environment, storage permissions, and process lifecycle.

## Important constraints

Proton, Wine, Box64, graphics drivers, and Android's bionic/glibc environments have different ABI and dependency requirements. They cannot be made functional by simply copying binaries into an APK. Integration requires compatible builds, runtime extraction, process launching, filesystem setup, license review, and testing on real MediaTek/Mali devices.

## Next milestone

Add native Vulkan enumeration and a runtime manifest/installer design before introducing third-party runtime payloads.
