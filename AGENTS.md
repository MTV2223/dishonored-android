# Dishonored — Android Compatibility Port (`arm64-v8a`)

## Architecture
- **Engine**: Unreal Engine 3 (Win32 x86-32, Direct3D 9, Arkane Studios, 2012).
- **Dual-Mode Editions**:
  - **Clean-Room Lazy JIT (`./build.sh --lazy`, default GitHub Release APK)**: Contains ZERO copyrighted game files or lifted code. Uses a clean-room Rust Cranelift x86-32 -> ARM64 JIT (`jit/` -> `libacjit.a`) with persistent ASLR-safe disk cache (`user/jit-cache/`), dynamic MSVC x86 C++ EH3 prologue detection (`runtime/src/eh.c`), and direct PE32 module loading for `Dishonored.exe` plus its 5 bundled Win32 DLLs (`binkw32.dll`, `PhysXLoader.dll`, `PhysXCooking.dll`, `PhysXCore.dll`, `NxCharacter.dll`).
  - **Self-Build AOT (`./build.sh "/path/to/Dishonored"`)**: Offline ARM64 AOT cross-compilation (`jit/src/bin/dishonored_aot.rs`) of all 6 PE32 modules from the user's own PC copy into an ARM64 bundle linked into `libdishonoredrecomp.so`, with automatic on-device Lazy-JIT fallback for C++ EH3 and dynamically discovered targets.
- **Graphics**: Direct3D 9 -> DXVK Native 1.9.2b (`gfx/dxvk9/`, `gfx/d3d9/`) -> Vulkan (`ANativeWindow` on Android, Xlib on Linux host) with mobile GPU fixes (`USCALED`/`SSCALED` vertex format emulation, `AC_SYNC_QUERY`, `d3d9.floatEmulation = True`, Adreno 6xx Auto-Turnip via `libadrenotools`, Adreno 7xx/8xx & Mali on System, plus Custom Vulkan Driver import via SAF).
- **Physics**: Native CPU PhysX 2.8 via the game's own `PhysXLoader.dll` + `PhysXCooking.dll` + `PhysXCore.dll` + `NxCharacter.dll` with `cudart32_30_9.dll` returning `cudaErrorNoDevice` (`38`) for clean CPU fallback.
- **Audio**: Statically linked Wwise + `binkw32.dll` -> DirectSound 8 (`runtime/src/ac_dsound.c`, 48 kHz stereo 16-bit) -> AAudio on Android.
- **Input**: Native XInput (`XINPUT1_3.dll`) for physical/Bluetooth gamepads and optional on-screen `TouchPad` with smart menu tap-through, plus DirectInput 8 and Win32 mouse/keyboard.
- **Steam**: Clean-room offline `steam_api.dll` (`runtime/src/dishonored_shims.c`) storing saves in accessible `Android/media/ch.plum.dishonoredrecomp/saves/` (`.nomedia` created automatically).
- **Localization**: Automatic UE3 localization detection (`runtime/src/k32_core.c`) matching the populated `DishonoredGame/Localization/<LANG>` folder; Android launcher UI localized in English (`res/values/strings.xml`, default) and German (`res/values-de/strings.xml`).

## Key Directories
- `jit/` — Clean-room Rust Cranelift x86-32 -> ARM64/x86-64 Lazy JIT (`libacjit.a`) and offline AOT compiler (`dishonored-aot`).
- `runtime/` — Win32-to-POSIX runtime (`dishonored_shims.c`, `eh.c`, `k32_*.c`, `fc2_msvcrt.c`, `ac_dsound.c`, `user32.c`, `xinput.c`, `dinput8.c`, `net.c`).
- `gfx/` — D3D9 bridge (`gfx/d3d9/`) and DXVK Native Android WSI & shader pipeline (`gfx/dxvk9/`).
- `android/` — Android app (`ch.plum.dishonoredrecomp`), JNI glue (`android/native/jni_main.c`), Vulkan driver loader (`vk_driver.cpp`), SAF importer (`GameImporter.java`), launcher (`Launcher.java`), virtual gamepad (`TouchPad.java`), custom driver manager (`CustomDriverManager.java`), and GitHub log exporter (`LogExporter.java`).
- `host/` — Linux x86-64 debug host (`achost`).
- `tools/` — Clean-tree audit (`audit_clean_tree.py`), dependency fetcher (`fetch_deps.sh`), Lazy-JIT build (`build_lazy_all.sh`), Self-Build AOT (`build_all.sh`).

## Repository Rules
- **Never commit copyrighted game files or build outputs**: `ref/`, `gen/`, `work/`, `third_party/`, `out/`, `jit/target/`, `*.apk`, `*.so`, `*.keystore` are gitignored.
- **Clean-tree audit**: Run `python3 tools/audit_clean_tree.py` before every release; it must pass with 0 findings.
- **Launcher localization (EN/DE)**: Every user-facing launcher string (including importer progress and errors) must live in `res/values/strings.xml` (EN) and `res/values-de/strings.xml` (DE); never hardcode single-language UI strings in Java.
