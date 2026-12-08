# Fake Recompile — MediaTek

An Android ARM64 compatibility-layer research project focused on MediaTek devices, especially Mali GPUs.

## Project status

This repository starts as an engineering prototype. It does **not** yet contain a working Proton distribution, Box64 runtime, x86-64 translation stack, or game compatibility implementation. Those components require separately sourced, license-compliant binaries and device testing.

## Initial targets

- Android ARM64 application
- MediaTek hardware identification
- Vulkan capability discovery (including Mali devices)
- Runtime/container management architecture
- Future Proton + Box64 integration, subject to upstream compatibility and licensing
- Explicit capability reporting; no claim of native recompilation

## Build

Open the project in Android Studio with Android SDK 35 installed, then build the `:app` module.

## Repository layout

- `app/`: Android application
- `docs/`: architecture and integration notes
- `native/`: future JNI/native integration boundary

## Safety and licensing

Runtime binaries and third-party projects must be obtained from their official upstream sources and distributed only in accordance with their licenses. Device-specific performance claims require reproducible testing.
