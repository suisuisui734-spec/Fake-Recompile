# GameNative backend integration

## Scope and source

The reference project is [utkarshdalal/GameNative](https://github.com/utkarshdalal/GameNative). It is an Android application, not a separate server API. Its runtime, game catalog, storefront clients, controller stack, graphics path and native Winlator-derived code execute on-device.

GameNative is licensed under GNU GPL-3.0. Any source copied or adapted from it must retain its copyright notices and license terms. A distributed combined/modified application must satisfy the applicable GPL-3.0 source and notice obligations. This repository must not silently copy proprietary runtime payloads, game files, account credentials or third-party assets.

## Target architecture

Fake-Recompile keeps its compact APK-Recompile-style screen and adopts backend boundaries inspired by GameNative:

- Catalog: persistent game records referencing user-selected SAF URIs.
- Runtime engine: versioned Wine/Proton and Box64 implementations behind an interface.
- Prefix/container: per-game prefix lifecycle, storage mapping and environment configuration.
- Graphics: Vulkan device/extension discovery and independent DXVK/VKD3D compatibility checks.
- Launch lifecycle: readiness, preparation, process start, monitoring, stop and diagnostics.
- Input: one mapping pipeline for Android touch and physical controllers.
- Integrations: optional store adapters, isolated from the local executable launch path.

## Implemented in this milestone

- SQLite game catalog with validation, parameterized queries and transaction-safe writes.
- Runtime engine contract and explicit launch state model.
- Serialized launch coordinator with stop requests and main-thread state notifications.

## Not implemented yet

- A concrete Android-compatible Wine/Proton + Box64 process adapter.
- The native executable loader and SELinux/W^X handling required by modern Android versions.
- Prefix creation, Wine registry/configuration and filesystem mount mapping.
- Vulkan capability enumeration and Mali-specific graphics selection.
- DXVK/VKD3D deployment into prefixes.
- Process exit monitoring, crash recovery, controller injection and storefront authentication/download APIs.

The UI must keep the launch action disabled until a real engine adapter passes runtime and device tests. A successful APK build alone does not prove that a Windows game can launch.
