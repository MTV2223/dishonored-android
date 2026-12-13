# Dishonored — Android Compatibility Port (`arm64-v8a`)

**[Deutsch (README.de.md)](README.de.md)**

A clean-room Android (`arm64-v8a`) compatibility port of **Dishonored (PC, 2012, Unreal Engine 3, Direct3D 9)** running natively on Android via a Rust Cranelift x86-32 -> ARM64 JIT/AOT engine, Win32-to-POSIX runtime, DXVK Native 1.9.2b (D3D9 -> Vulkan), CPU PhysX 2.8, and low-latency AAudio.

> **Bring Your Own Game**: This repository and its prebuilt APKs contain **zero copyrighted game files, assets, or lifted game code**. You must supply your own legally owned PC copy of *Dishonored* (DX9).

## Screenshots (Captured on AYN Odin 3 — Snapdragon 8 Elite)

| Launcher | Main Menu (60 FPS) | 3D Gameplay — Dunwall Tower (60 FPS) |
|---|---|---|
| ![Launcher](docs/images/launcher.jpg) | ![Main Menu](docs/images/main-menu.jpg) | ![Dunwall Tower 3D Gameplay](docs/images/gameplay-dunwall.jpg) |

## Features
- **Dual-Mode Architecture**:
  - **Clean-Room Lazy JIT APK** (ready to install from GitHub Releases): Compiles Win32 x86-32 code on-device to ARM64 and caches it persistently (`dshjit-v1-*.bin`) for fast subsequent launches.
  - **Self-Build AOT APK** (`./build.sh "/path/to/Dishonored"`): Cross-compiles all 6 PC PE32 modules (`Dishonored.exe`, `binkw32.dll`, `PhysX*.dll`, `NxCharacter.dll` — ~95k functions in ~8s) ahead of time into ARM64 with automatic Lazy-JIT fallback.
- **60 FPS Real-Time 3D Graphics**: Direct3D 9 -> DXVK Native -> Vulkan with mobile GPU fixes (`USCALED`/`SSCALED` vertex emulation, UE3 2D LUT fix, selectable `540p / 720p / 900p / Native` resolution, `60 / 30 FPS` cap).
- **Flexible Vulkan Drivers**: Auto (bundled Mesa Turnip on Adreno 6xx, System Vulkan on Adreno 7xx/8xx & Mali), manual Turnip/System toggle, and **Custom Vulkan Driver import** (Adrenotools `.zip` or standalone `arm64-v8a` `.so` via Android file picker).
- **Native Gamepad + Touch Controls**: Full XInput controller support (Xbox 360 HUD prompts, triggers, rumble) plus an optional on-screen `TouchPad` with smart menu tap-through that auto-hides when a physical controller is connected.
- **Bilingual Launcher (EN / DE)** & automatic in-game localization detection matching your PC copy's installed language pack.
- **Accessible Saves & Diagnostics**: Saves stored in `Android/media/ch.plum.dishonoredrecomp/saves/` (`.nomedia` included); built-in **Clear JIT Cache**, **Copy Log (100 Lines)**, and **Export Log (GitHub)** via SAF.

## Quick Start (Prebuilt Lazy JIT APK)
1. Download `Dishonored-Android-0.1.0-lazy.apk` from [GitHub Releases](../../releases) and install it on your `arm64-v8a` Android 10+ device.
2. Copy your PC *Dishonored* installation folder (containing `Binaries/Win32/Dishonored.exe`, `DishonoredGame/`, and `Engine/`) — or a ZIP archive of it — to your device or SD card (~13 GB).
3. Open **Dishonored**, tap **Import Game Data**, and pick the folder or ZIP.
4. Tap **Play**. (The first launch compiles the JIT cache on-device; subsequent launches load 30,000+ cached functions directly from disk.)

## Building from Source (Docker)

### 1. Clean-Room Lazy JIT APK (no PC game files needed)
```sh
./build.sh --lazy
# Output: out/Dishonored-Android-0.1.0-lazy.apk + out/SHA256SUMS.txt
```

### 2. Self-Build AOT APK (maximum CPU performance, built locally from your own PC copy)
```sh
./build.sh "/path/to/Dishonored"
# or from a ZIP archive:
./build.sh "/path/to/Dishonored.zip"
# Output: out/Dishonored-Android-0.1.0-aot.apk + out/SHA256SUMS.txt
```

## Verified Hardware
- **AYN Odin 3 (Snapdragon 8 Elite / Adreno 830, Android 15)**:
  - **60.0 fps** locked in Main Menu (`4.3–5.8 ms` at 1080p) and real 3D Dunwall Tower gameplay (`10.2–10.6 ms` at 720p, Lazy JIT).
  - **48 kHz low-latency AAudio** (Wwise + Bink DirectSound).
  - **32,154 functions** restored from persistent JIT cache on warm launch; Pause menu, saves, and Home/Resume lifecycle verified.

## Legal & Notices
- See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
- *Dishonored* is a trademark of ZeniMax Media Inc. / Arkane Studios. This independent compatibility project is not affiliated with or endorsed by Bethesda Softworks, ZeniMax Media, or Arkane Studios.
