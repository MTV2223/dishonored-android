# Dishonored (PC DX9) — Android Compatibility Port Status

## 2026-12-21 — Maintenance patch 0.1.1 (FPS UI and thermal restore)

- Localized the launcher frame-rate choices as 120 / 90 / 60 / 30 fps in English and German.
- Fixed the thermal-cap recovery path: when the device cools down, Java now restores the selected FPS limit instead of sending native `0` (which means unlimited). The existing `THERMAL_STATUS_MODERATE` activation threshold is intentionally unchanged.
- Advanced Android app version to `versionCode = 2`, `versionName = 0.1.1`.
- This patch does **not** change APK signing or GitHub Actions build workflows. CI signing-key persistence remains a separate task; builds on fresh runners may still have different signatures.
- Static patch application is checked in CI; full Android build and on-device gameplay still require separate validation.

---

## Architecture & Engine Summary
- **Game**: Dishonored (2012, Arkane Studios / Bethesda Softworks, Unreal Engine 3, Win32 x86-32, Direct3D 9).
- **Package**: `ch.plum.dishonoredrecomp` (`arm64-v8a`, minSdk 29 / Android 10+, targetSdk 35, 16-KiB page aligned).
- **Dual-Mode Execution**:
  - **Clean-Room Lazy JIT (`./build.sh --lazy`, default release APK)**: Zero copyrighted game files, zero lifted symbols (`0` lifted symbols in `libdishonoredrecomp.so`, `tools/audit_clean_tree.py` PASS). Compiles Win32 x86-32 functions on-device via Cranelift ARM64 JIT (`jit/` -> `libacjit.a`) into a persistent ASLR-safe relocatable disk cache (`user/jit-cache/dshjit-v1-aarch64-*.bin`).
  - **Self-Build AOT (`./build.sh "/path/to/Dishonored"`)**: Offline ARM64 AOT cross-compiler (`jit/src/bin/dishonored_aot.rs`) compiles all 6 PE32 modules from the user's own PC copy into an ARM64 bundle embedded in `libdishonoredrecomp.so` (`95,537` functions compiled in `7.9 s`, `0` compile skips, `0` panics), with seamless on-device Lazy-JIT fallback for C++ EH3 and dynamically discovered targets.

## Target PE32 Modules (Loaded at Runtime from User's PC Copy)
| Module | Runtime Guest Base | Role |
|---|---|---|
| `Binaries/Win32/Dishonored.exe` | `0x00400000` (preferred) | Unreal Engine 3 game executable + statically linked Wwise & Scaleform GFx |
| `Binaries/Win32/binkw32.dll` | `0x18000000` | Bink Video decoder (intro/loading cutscenes + DirectSound audio) |
| `Binaries/Win32/PhysXLoader.dll` | `0x19000000` | NVIDIA PhysX 2.8 SDK loader |
| `Binaries/Win32/PhysXCooking.dll` | `0x19100000` | PhysX 2.8 mesh cooking |
| `Binaries/Win32/PhysXCore.dll` | `0x19200000` | PhysX 2.8 CPU physics simulation (4 worker threads; `cudart32_30_9.dll` cleanly returns `cudaErrorNoDevice` for CPU mode) |
| `Binaries/Win32/NxCharacter.dll` | `0x19600000` | PhysX 2.8 character controller |

## Key Engineering Fixes
- **Dynamic MSVC x86 C++ EH3 Detection (`runtime/src/eh.c`)**: Clean-room runtime detection of MSVC EH3 prologues (`6A FF 68 <thunk>` and `B8 <thunk> E8 ...`) so UE3 `try`/`catch` (`.PA_W`) blocks work cleanly without any hardcoded function tables.
- **Offline Steamworks SDK (`runtime/src/dishonored_shims.c`)**: Complete x86 `__thiscall` vtables for `ISteamUser`, `ISteamApps`, `ISteamFriends` (including `SetRichPresence` slot 36), `ISteamUserStats`, `ISteamUtils`, `ISteamRemoteStorage`, `ISteamMatchmaking`, `ISteamNetworking`, and `ISteamGameServer`, routing both Steam Remote Storage and local `SaveData` to accessible `Android/media/ch.plum.dishonoredrecomp/saves/`.
- **UE3 Color Grading LUT Anisotropy Fix (`android/native/jni_main.c`)**: Removed global `d3d9.samplerAnisotropy` override in `dxvk-dishonored.conf` (which bled across adjacent blue slices of UE3's 256×16 packed 2D LUT on Adreno, tinting dark shadows red); set `d3d9.floatEmulation = False`, `d3d9.invariantPosition = True`, `d3d9.maxFrameLatency = 2`, `dxvk.numCompilerThreads = 2`.
- **16:9 Widescreen Mode Enumeration (`gfx/dxvk9/android_wsi.cpp`)**: Exposed `960×540`, `1280×720`, `1600×900`, and `1920×1080` alongside legacy 4:3 modes so UE3 honors every launcher resolution setting without falling back to `1024×768`.
- **Automatic UE3 Localization Detection (`runtime/src/k32_core.c`)**: Automatically inspects `DishonoredGame/Localization/<LANG>` and selects the installed localization matching the user's launcher language (or the first populated language pack).
- **Persistent JIT Disk Cache (`jit/src/cache.rs`)**: `dshjit-v1-aarch64-*.bin` persists compiled ARM64 code across launches (`32,154` functions reloaded on warm launch).

## Verified Hardware Results (AYN Odin 3, Snapdragon 8 Elite / Adreno 830, Android 15)
- **Vulkan Driver**: System Vulkan (`Adreno830` auto-selected; Adreno 6xx auto-selects bundled Mesa Turnip via `libadrenotools`; Custom `.zip`/`.so` drivers supported via SAF).
- **Performance (Clean-Room Lazy JIT, 720p & 1080p)**:
  - Main Menu (real-time 3D Dunwall waterfront): **60.0 fps** (`4.3–5.8 ms` game+D3D time at 1080p).
  - Real 3D In-Game Gameplay (Dunwall Tower boat & dock): **60.0 fps locked** (`10.2–10.6 ms` game+D3D time, `6.0–6.5 ms` Present, `0` crashes, spotless visuals).
  - Warm JIT Cache Reload: **32,154 functions** (`55.2 MB`) restored from `dshjit-v1-aarch64-*.bin`.
- **Audio**: 48 kHz stereo float low-latency AAudio (`burst=96`, `buf=1440`), Wwise + Bink DirectSound mixing verified (`mix peak 0.30–0.95`).
- **Controls & Lifecycle**: Built-in XInput controller (`A`/`B`/`X`/`Y`/`Start`/sticks + native Xbox 360 HUD prompts), auto-hidden virtual `TouchPad` with menu tap-through, accessible saves in `Android/media/ch.plum.dishonoredrecomp/saves/`, Pause menu, and Home/Resume lifecycle verified.
