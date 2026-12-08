# GameNative backend integration

## Scope and source

The reference project is [utkarshdalal/GameNative](https://github.com/utkarshdalal/GameNative). It is an Android application, not a separate server API. Its runtime, game catalog, storefront clients, controller stack, graphics path and native Winlator-derived code execute on-device.

GameNative is licensed under GNU GPL-3.0. Any source copied or adapted from it must retain its copyright notices and license terms. A distributed combined/modified application must satisfy the applicable GPL-3.0 source and notice obligations. This repository must not silently copy proprietary runtime payloads, game files, account credentials or third-party assets.

## Target architecture

Fake-Recompile keeps its compact APK-Recompile-style screen and adopts backend boundaries inspired by GameNative:

- Catalog: persistent game records referencing user-selected SAF URIs.
- Runtime inventory: verifies Box64 is a 64-bit little-endian AArch64 ELF and the Proton Wine/wineboot guest binaries are 64-bit little-endian x86-64 ELF.
- Runtime engine: ARM64 Box64 host, x86-64 Proton/Wine guest, and versioned runtime payloads behind explicit interfaces.
- Prefix/container: isolated per-game prefix workspace and explicit Wine initialization state.
- Graphics: Android Vulkan feature reporting, followed by future Vulkan extension/driver inspection and Mali-specific graphics selection.
- Launch lifecycle: readiness, preparation, process start, monitoring, stop and diagnostics.
- Input: one mapping pipeline for Android touch and physical controllers.
- Integrations: optional store adapters, isolated from the local executable launch path.

## Implemented in this milestone

- SQLite game catalog with validation, parameterized queries and transaction-safe writes.
- Runtime engine contract and explicit launch state model.
- Android linker-based command executor for bounded ARM64 setup commands and a managed long-running process controller. The execution chain is system linker64 → ARM64 Box64 → x86-64 Wine guest.
- Proton runtime layout validation and Box64/Wine command factory with a dedicated guest-library search path.
- Wine prefix initialization command planning through Box64 and `wineboot --init`, followed by registry verification.
- Serialized launch coordinator with stop requests, executor-shutdown handling and main-thread state notifications.
- Runtime inventory checks for required component files and AArch64 ELF headers.
- Per-game prefix workspace creation, inspection and deletion. A newly created workspace is not reported as a Wine-initialized prefix.
- Android device compatibility report using supported ABIs, API level and Vulkan hardware feature declarations.
- Native Vulkan probe for physical-device names, vendor/device IDs, driver/API versions, queue families, memory heaps, selected extensions and GPU features.
- Structured Mali/GPU diagnostics that report observed capabilities without claiming DXVK/VKD3D compatibility.
- Validated runtime command descriptors and a fail-closed executor contract for Android's app-private no-exec constraints.
- Wine prefix initialization orchestration through `wineboot --init`, with registry-file verification and bounded timeout.
- SAF executable validation for .exe display names and current read access.
- GameBackend composition facade joining catalog, prefix, runtime inventory, diagnostics and optional launch coordinator.
- Unit tests for runtime ELF validation and game-record validation.

## Not implemented yet

- A concrete Android-compatible Wine/Proton + Box64 process adapter.
- End-to-end device validation of the linker64 → Box64 → x86-64 Wine chain, including the actual runtime library layout and Android SELinux policy on supported MediaTek devices.
- Actual wineboot prefix initialization, Wine registry/configuration and filesystem mapping.
- Vulkan instance/device/extension enumeration and Mali-specific graphics selection.
- DXVK/VKD3D deployment and per-game graphics configuration.
- Process exit monitoring, crash recovery, controller injection and storefront authentication/download APIs.
- Real-device validation on MediaTek/Mali hardware.

The UI must keep the launch action disabled until a real engine adapter passes runtime and device tests. A successful APK build alone does not prove that a Windows game can launch. This milestone is backend infrastructure, not a complete GameNative port.
